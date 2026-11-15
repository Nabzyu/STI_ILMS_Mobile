package com.example.stismartlib.data

import com.example.stismartlib.network.ApiException
import com.example.stismartlib.network.dto.LoginData
import com.example.stismartlib.network.dto.LoginRequest
import com.example.stismartlib.ui.auth.normalizeSchoolId

/** Emailed-code challenge returned by `/auth/login` for Student and Faculty accounts. */
data class LoginChallenge(
    val challengeId: String,
    val emailHint: String,
    val expiresInSeconds: Int,
    val resendAfterSeconds: Int,
)

/** What a sign-in step produced: either a code to enter, or a usable session. */
sealed interface LoginStep {
    data class CodeRequired(val challenge: LoginChallenge) : LoginStep
    data class Authenticated(
        val token: String,
        val accountId: Int,
        val schoolId: String,
        val fullName: String,
        val role: String,
    ) : LoginStep

    /** Another session for this account is still live; [switchToken] ends it and signs in here. */
    data class DeviceSwitchRequired(val switchToken: String) : LoginStep
}

/** Result the login screen acts on. */
sealed interface LoginOutcome {
    data object SignedIn : LoginOutcome
    data class CodeRequired(val challenge: LoginChallenge) : LoginOutcome
    data class DeviceSwitchRequired(val switchToken: String) : LoginOutcome
}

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
    )
}

/** Password recovery in progress; `message` is the server's neutral "if an account matches…" text. */
data class PasswordResetChallenge(
    val challengeId: String,
    val message: String?,
)

/** Student account activation state, from `GET /auth/roster-registration`. */
enum class ActivationAvailability { Open, Closed, Unavailable }

/** Mirrors the web `RegistrationPage`: disabled → unavailable; enabled but no open semester → closed. */
fun activationAvailability(enabled: Boolean?, open: Boolean?): ActivationAvailability = when {
    enabled != true -> ActivationAvailability.Unavailable
    open == true -> ActivationAvailability.Open
    else -> ActivationAvailability.Closed
}

private const val PORTAL_USER = "user"

/** Sign-in body: the live server accepts `portal` alone (probe 2026-11-12); a `login_as` role guess can cost a sign-in attempt. */
fun loginRequestFor(schoolId: String, password: String): LoginRequest =
    LoginRequest(schoolId = normalizeSchoolId(schoolId), password = password, portal = PORTAL_USER)
