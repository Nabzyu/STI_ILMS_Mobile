package com.example.stismartlib.ui.auth

import com.example.stismartlib.network.ApiException
import com.example.stismartlib.ui.feedback.sanitizeApiMessage
import com.example.stismartlib.ui.feedback.userFacingMessage

/** The web disables the request button for one minute after a reset link request succeeds. */
const val RESET_LINK_WAIT_SECONDS = 60

/** The web's fallback when a reset link request fails without a usable server message. */
const val RESET_LINK_FALLBACK = "Password recovery is unavailable. Please try again."

/** Button text of the Forgot password form, as the web PasswordRecoveryPage. */
fun resetLinkButtonLabel(isBusy: Boolean, isWaiting: Boolean): String = when {
    isBusy -> "Sending request…"
    isWaiting -> "Wait one minute before requesting again"
    else -> "Send reset link"
}

/** Blank check only, Student/Employee ID or email (D-03); the text is the server's. */
fun resetLinkIdentifierError(identifier: String): String? =
    if (identifier.isBlank()) "Enter your Student or Employee ID or registered school email." else null

/**
 * Error copy shared by the Forgot password and Change password forms. The web shows the server's own
 * validation text on AUTH_VALIDATION_FAILED, where [userFacingMessage] would say "Please check the highlighted fields.".
 */
fun passwordFormError(error: Throwable, fallback: String): String =
    if (error is ApiException && error.code == "AUTH_VALIDATION_FAILED") {
        sanitizeApiMessage(error.message) ?: fallback
    } else {
        userFacingMessage(error, fallback)
    }

/** The web's fallback when a password change fails without a usable server message. */
const val CHANGE_PASSWORD_FALLBACK = "Your password could not be changed. Try again."

/** The web ChangePasswordPage's local check (D-06), plus the existing 72-byte limit. */
fun changePasswordError(current: String, password: String, confirmation: String): String? = when {
    current.isEmpty() -> "Enter your current password."
    password.length < 8 || password != confirmation -> "Use at least 8 characters and matching passwords."
    // Only the 72-byte rule can still fire here.
    else -> newPasswordError(password, confirmation)
}
