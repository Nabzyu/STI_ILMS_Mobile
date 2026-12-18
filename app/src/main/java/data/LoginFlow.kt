package com.example.stismartlib.data

import com.example.stismartlib.data.models.ActivationAvailability
import com.example.stismartlib.data.models.LoginChallenge
import com.example.stismartlib.data.models.LoginStep
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.network.dto.LoginData
import com.example.stismartlib.network.dto.LoginRequest
import com.example.stismartlib.ui.auth.normalizeSchoolId

const val DEVICE_SWITCH_REQUIRED = "DEVICE_SWITCH_REQUIRED"

/**
 * Turns a successful `/auth/login` or `/auth/login/verify` payload into the next step.
 * Throws [ApiException] when the payload cannot be used.
 */
fun interpretLoginData(data: LoginData, requestedSchoolId: String): LoginStep {
    if (data.otpRequired == true) {
        val challengeId = data.challengeId?.takeIf { it.isNotBlank() }
            ?: throw ApiException("The server returned an incomplete login response.", "INVALID_LOGIN_RESPONSE")
        return LoginStep.CodeRequired(
            LoginChallenge(
                challengeId = challengeId,
                emailHint = data.emailHint?.takeIf { it.isNotBlank() } ?: "your school email",
                expiresInSeconds = data.expiresIn ?: 600,
                resendAfterSeconds = data.resendAfter ?: 60,
            ),
        )
    }
    if (data.deviceSwitchRequired == true) {
        data.switchToken?.takeIf { it.isNotBlank() }?.let { return LoginStep.DeviceSwitchRequired(it) }
        throw ApiException(
            "This account is signed in on another device. Sign out there, or switch devices from the library website.",
            DEVICE_SWITCH_REQUIRED,
        )
    }
    val token = data.token?.takeIf { it.isNotBlank() }
        ?: throw ApiException("The server returned an invalid access token.", "INVALID_TOKEN_RESPONSE")
    val user = data.user ?: throw ApiException("The server returned an incomplete login response.", "INVALID_LOGIN_RESPONSE")
    val accountId = user.accountId ?: user.id
        ?: throw ApiException("The server returned an incomplete login response.", "INVALID_LOGIN_RESPONSE")
    val schoolId = user.schoolId?.takeIf { it.isNotBlank() } ?: requestedSchoolId
    return LoginStep.Authenticated(
        token = token,
        accountId = accountId,
        schoolId = schoolId,
        fullName = user.fullName?.takeIf { it.isNotBlank() } ?: schoolId,
        role = user.role.orEmpty(),
        refreshToken = data.refreshToken?.takeIf { it.isNotBlank() },
        expiresInSeconds = data.expiresIn,
        mustChangePassword = data.mustChangePassword == true,
    )
}

/** Mirrors the web `RegistrationPage`: disabled → unavailable; enabled but no open semester → closed. */
fun activationAvailability(enabled: Boolean?, open: Boolean?): ActivationAvailability = when {
    enabled != true -> ActivationAvailability.Unavailable
    open == true -> ActivationAvailability.Open
    else -> ActivationAvailability.Closed
}

private const val PORTAL_USER = "user"

/** Tells the server this is the phone app, so it can issue a refresh token and recognise a known device. */
const val CLIENT_MOBILE = "mobile"

/**
 * Sign-in body: the live server accepts `portal` alone (probe 2026-11-12); a `login_as` role guess can cost a
 * sign-in attempt. [deviceSessionId] pairs with the stored device cookie so a known phone skips the emailed code;
 * old servers ignore `client` and `device_session_id`.
 */
fun loginRequestFor(schoolId: String, password: String, deviceSessionId: String? = null): LoginRequest =
    LoginRequest(
        schoolId = normalizeSchoolId(schoolId),
        password = password,
        portal = PORTAL_USER,
        client = CLIENT_MOBILE,
        deviceSessionId = deviceSessionId,
    )
