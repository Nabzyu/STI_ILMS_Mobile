package com.example.stismartlib.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.stismartlib.data.models.AvatarApprovalStatus
import com.example.stismartlib.data.models.ProfileAvatar
import com.example.stismartlib.data.models.UserProfile
import com.example.stismartlib.data.models.UserType
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.network.dto.ProfileAvatarDto
import com.example.stismartlib.network.dto.ProfileMeDto
import com.example.stismartlib.network.dto.ProfileUpdateRequest
import com.example.stismartlib.session.SessionStorage
import com.example.stismartlib.ui.feedback.userFacingMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/** The signed-in account's profile and avatar; writes the changed identity back through [auth]. */
class ProfileRepository(
    private val auth: AuthSessionRepository,
    private val sessionStore: SessionStorage,
) {
    var profile by mutableStateOf<UserProfile?>(null)
        private set
    var profileAvatar by mutableStateOf<ProfileAvatar?>(null)
        private set
    var isProfileSaving by mutableStateOf(false)
        private set
    var isAvatarUploading by mutableStateOf(false)
        private set
    var profileActionError by mutableStateOf<String?>(null)
        private set

    /** Preview / demo seed; not used by production API flows. */
    fun applyPreviewProfile(userProfile: UserProfile, avatar: ProfileAvatar? = null) {
        profile = userProfile
        profileAvatar = avatar
        auth.session = auth.session.copy(
            userName = userProfile.fullName.ifBlank { auth.session.userName },
            schoolId = userProfile.schoolId.ifBlank { auth.session.schoolId },
            userType = UserType.fromServerRole(userProfile.role).takeIf {
                userProfile.role.isNotBlank()
            } ?: auth.session.userType,
        )
    }

    suspend fun loadProfile() = withContext(Dispatchers.IO) {
        auth.tracked(fetch = { ApiClient.unwrap(ApiClient.api.profileMe()).toUserProfile() }) { profile = it }
    }

    suspend fun loadProfileAvatar() = withContext(Dispatchers.IO) {
        auth.tracked(fetch = { ApiClient.unwrap(ApiClient.api.profileAvatarMe()).toProfileAvatar() }) {
            profileAvatar = it
        }
    }

    suspend fun refreshProfileScreen() = withContext(Dispatchers.IO) {
        val epoch = auth.beginLoad()
        auth.lastError = null
        try {
            loadProfile()
            loadProfileAvatar()
        } catch (error: ApiException) {
            auth.lastError = userFacingMessage(error, "Unable to load your profile.")
            throw error
        } finally {
            auth.endLoad(epoch)
        }
    }

    suspend fun saveProfile(
        firstName: String,
        lastName: String,
        programStrand: String?,
        yearGradeLevel: String?,
    ) = withContext(Dispatchers.IO) {
        isProfileSaving = true
        profileActionError = null
        val accountId = auth.session.accountId
        try {
            ApiClient.unwrap(
                ApiClient.api.updateProfileMe(
                    ProfileUpdateRequest(
                        firstName = firstName.trim(),
                        lastName = lastName.trim(),
                        programStrand = programStrand?.trim()?.takeIf { it.isNotEmpty() },
                        yearGradeLevel = yearGradeLevel?.trim()?.takeIf { it.isNotEmpty() },
                    ),
                ),
            )
            // PATCH /profile/me returns { id, changed_fields }, not the full profile.
            loadProfile()
            // A sign-out (or another account's sign-in) during the save must not get this account's name.
            synchronized(auth.sessionWriteLock) {
                if (!auth.session.isStillSignedInAs(accountId)) return@withContext
                val updated = profile
                    ?: throw ApiException("Profile saved, but the updated details could not be loaded.")
                val stored = sessionStore.getSession() ?: return@withContext
                val displayName = updated.fullName.ifBlank {
                    listOf(updated.firstName, updated.lastName)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                }.ifBlank { stored.fullName }
                sessionStore.save(
                    token = stored.token,
                    accountId = stored.accountId,
                    schoolId = updated.schoolId.ifBlank { stored.schoolId },
                    fullName = displayName,
                    role = updated.role.ifBlank { stored.role },
                )
                auth.session = auth.session.copy(
                    userName = displayName,
                    schoolId = updated.schoolId.ifBlank { auth.session.schoolId },
                )
            }
        } catch (error: ApiException) {
            profileActionError = userFacingMessage(error, "Unable to update your profile.")
            throw error
        } finally {
            isProfileSaving = false
        }
    }

    suspend fun uploadProfileAvatar(imageBytes: ByteArray, mimeType: String, fileName: String) =
        withContext(Dispatchers.IO) {
            isAvatarUploading = true
            profileActionError = null
            try {
                val mediaType = mimeType.toMediaTypeOrNull() ?: "image/jpeg".toMediaType()
                val body = imageBytes.toRequestBody(mediaType)
                val part = MultipartBody.Part.createFormData("image", fileName, body)
                ApiClient.unwrap(ApiClient.api.uploadProfileAvatarMe(part))
                // Upload returns { status: "Pending" }; reload for signed URL / rejection state.
                loadProfileAvatar()
            } catch (error: ApiException) {
                profileActionError = userFacingMessage(error, "Unable to upload your photo.")
                throw error
            } finally {
                isAvatarUploading = false
            }
        }

    private fun ProfileMeDto.toUserProfile(): UserProfile {
        val composed = listOf(firstName, lastName).filter { !it.isNullOrBlank() }.joinToString(" ")
        return UserProfile(
            accountId = accountId ?: id ?: 0,
            schoolId = schoolId.orEmpty(),
            firstName = firstName.orEmpty(),
            lastName = lastName.orEmpty(),
            fullName = fullName?.takeIf { it.isNotBlank() } ?: composed,
            email = email.orEmpty(),
            role = role.orEmpty(),
            programStrand = programStrand.orEmpty(),
            yearGradeLevel = yearGradeLevel.orEmpty(),
            status = (accountStatus ?: status).orEmpty(),
        )
    }

    private fun ProfileAvatarDto.toProfileAvatar(): ProfileAvatar {
        val raw = resolvedStatus().orEmpty()
        val mapped = when {
            raw.isBlank() && resolvedUrl().isNullOrBlank() -> AvatarApprovalStatus.NONE
            raw.contains("pend", ignoreCase = true) -> AvatarApprovalStatus.PENDING
            raw.contains("reject", ignoreCase = true) ||
                raw.contains("denied", ignoreCase = true) -> AvatarApprovalStatus.REJECTED
            raw.contains("approv", ignoreCase = true) ||
                raw.equals("active", ignoreCase = true) -> AvatarApprovalStatus.APPROVED
            !resolvedUrl().isNullOrBlank() -> AvatarApprovalStatus.APPROVED
            else -> AvatarApprovalStatus.UNKNOWN
        }
        return ProfileAvatar(
            status = mapped,
            imageUrl = resolvedUrl(),
            rejectionReason = resolvedRejectionReason(),
            note = message,
        )
    }

    /** Part of the one facade reset that runs when a session ends. */
    internal fun clear() {
        profile = null
        profileAvatar = null
        isProfileSaving = false
        isAvatarUploading = false
        profileActionError = null
    }
}
