package com.example.stismartlib.ui.feedback

import com.example.stismartlib.network.ApiException
import com.example.stismartlib.network.SESSION_IDLE_CODE
import com.example.stismartlib.network.SessionEndingCodes
import java.io.IOException


/** Set when an account whose role is not Student or Faculty signs in or is restored. */
const val UNSUPPORTED_ACCOUNT_CODE = "ACCOUNT_ROLE_NOT_SUPPORTED"

/** Client-side reason: the password was changed in the app, which signs the account out everywhere (D-07). */
const val PASSWORD_CHANGED_CODE = "PASSWORD_CHANGED"

/** One copy for both paths (sign-in and launch). */
const val UNSUPPORTED_ACCOUNT_MESSAGE =
    "This app is for students and faculty only. Please use the library website."

/**
 * Maps exceptions to user-safe copy. Never exposes stack traces, raw HTTP bodies,
 * SQL, internal paths, or server codes.
 */
fun userFacingMessage(
    error: Throwable,
    fallback: String = "Something went wrong. Please try again.",
): String {
    return when (error) {
        is ApiException -> when (error.code) {
            "INVALID_CREDENTIALS" ->
                "Invalid Student ID / Employee ID or password." + remainingAttemptsSuffix(error.message)
            "LOGIN_PAUSED" ->
                pausedMessage(error.message)
                    ?: "Too many wrong attempts. Sign-in is paused for 10 minutes."
            "TOO_MANY_LOGIN_ATTEMPTS" ->
                "Too many requests. Please wait a few minutes and try again."
            "ACCOUNT_DEACTIVATED" ->
                "Your account is currently deactivated. Please coordinate with the campus librarian."
            UNSUPPORTED_ACCOUNT_CODE ->
                UNSUPPORTED_ACCOUNT_MESSAGE
            "LOGIN_EMAIL_MISSING" ->
                "Your school email is not linked to this account. Please contact the librarian."
            "LOGIN_CHANGED" ->
                "Your account access changed. Please start sign-in again."
            "LOGIN_CODE_WAIT" ->
                "Please wait a minute before requesting another login code."
            "LOGIN_CODE_INVALID" ->
                "The code is incorrect, expired or already used. Use the newest code or start sign-in again."
            "LOGIN_CODE_PAUSED" ->
                "Three incorrect codes were entered. Wait 10 minutes before signing in again."
            "PASSWORD_UNCHANGED" ->
                "Choose a password different from your current password."
            "RECOVERY_RATE_LIMITED" ->
                "Too many code requests. Please wait 15 minutes."
            "ROSTER_CODE_INVALID" ->
                "The code is incorrect, expired or already used. Request a new code or contact the library."
            "ROSTER_REGISTRATION_CLOSED" ->
                "Account activation is paused until the next semester starts."
            "ROSTER_NOT_FOUND" ->
                "This User ID is not on the active Student or Faculty roster. Contact the library or registrar."
            "ROSTER_ROLE_AMBIGUOUS" ->
                "This User ID appears on more than one active roster. Please contact the library to activate your account."
            "ACCOUNT_ALREADY_EXISTS" ->
                "An account for this User ID already exists. Sign in instead."
            "STUDENT_ID_INVALID" ->
                "Enter a valid Student ID."
            "TITLE_BORROW_LIMIT_REACHED" ->
                "You have reached the maximum borrowable copies allowed for this book."
            "SERVICE_CHARGES_RETIRED" ->
                "Service charges are no longer created in the library system."
            "PRINT_REFUND_HOLD" ->
                "This print job is paused while a refund request is active."
            "PRINT_REFUND_RATE_LIMIT" ->
                "Please wait a moment before sending another refund request."
            "MOCK_GCASH_RATE_LIMIT" ->
                "Please wait a moment before trying another practice GCash payment."
            "PAYMENT_PROOF_INVALID" ->
                "Choose a PNG or JPEG image."
            "PAYMENT_PROOF_TOO_LARGE" ->
                "The image must not exceed 3 MB."
            "ROSTER_PASSWORD_INVALID" ->
                "Use a password of at least 8 characters and enter it twice."
            "DEVICE_SWITCH_EXPIRED" ->
                "This sign-in changed or timed out. Sign in again to continue."
            "DEVICE_ORIGIN" ->
                "Sign-in from the app is not available right now. Please use the library website."
            "RENEWAL_REQUEST_KEY_CONFLICT" ->
                "This renewal could not be completed. Close this window and try again."
            "PAYMENT_RATE_LIMIT" ->
                "Wait a moment before reviewing another payment."
            "GCASH_UNAVAILABLE" ->
                "GCash payments are temporarily unavailable."
            "ONLINE_PAYMENTS_UNAVAILABLE" ->
                "Online payments are currently unavailable. You can pay at the library."
            "ONLINE_CHECKOUT_PAUSED" ->
                "New online payments are paused. Existing payments can still be checked."
            "ONLINE_CHECKOUT_UNAVAILABLE" ->
                "This service needs the connected payment checkout."
            "PAYMENT_METHOD_UNAVAILABLE" ->
                "Online payments are available through GCash only."
            "PAYMENT_QUOTE_EXPIRED" ->
                "Review the current amount and payment method again."
            "PAYMENT_QUOTE_CHANGED" ->
                "The balance or fee changed. Review the new total before continuing."
            "PAYMENT_ALREADY_ACTIVE" ->
                "A payment is already being prepared for this bill. Open its existing payment review."
            "PAYMENT_RETRY_CONFLICT" ->
                "This retry key belongs to another payment."
            "PAYMENT_CHANNEL_LIMIT" ->
                "This amount is outside the selected method’s limits. Choose another method or pay cash."
            "FINE_STILL_ACCRUING" ->
                "Return the overdue book before paying its changing fine."
            "PAYMENT_NOT_FOUND" ->
                "This payment record is unavailable."
            "PAYMENT_TARGET_NOT_FOUND" ->
                "This bill or fine is unavailable."
            "ONLINE_REFUND_REQUIRED" ->
                "This payment was captured. The library must review a provider refund."
            "PAYMENT_CONFIRMATION_PENDING" ->
                "Payment confirmation is still pending."
            "PAYMENT_PROVIDER_UNAVAILABLE" ->
                "Payment provider is temporarily unavailable."
            "PAYMENT_EVIDENCE_MISMATCH" ->
                "This payment needs library review."
            "MONEY_OUT_SETUP_REQUIRED" ->
                "Refunds and transfers are not enabled for this installation."
            "REFUND_REQUEST_CONFLICT" ->
                "This request was already used. Open the saved refund request."
            "REFUND_REQUEST_PENDING" ->
                "A refund request for this bill is already pending."
            "REFUND_REQUEST_REJECTED" ->
                "Contact the librarian about the rejected request before submitting again."
            "REFUND_REQUEST_LIMIT" ->
                "Contact the librarian before making more refund requests today."
            "REFUND_QUOTE_CHANGED" ->
                "The refundable amount changed. Review the updated total first."
            "REFUND_REQUEST_CHANGED" ->
                "This request changed. Refresh before continuing."
            "REFUND_PAYMENT_UNAVAILABLE" ->
                "Choose a confirmed online payment."
            "PRINT_REVIEW_REQUIRED" ->
                "This price changed. Refresh and review it again."
            in SessionEndingCodes, SESSION_IDLE_CODE ->
                sessionEndedMessage(error.code)
            "JWT_ROLE_FORBIDDEN" ->
                "You do not have access to this action."
            "AUTH_VALIDATION_FAILED" ->
                "Please check the highlighted fields."
            else -> otherApiMessage(error, fallback)
        }
        is IOException ->
            "Unable to reach the library service. Check your internet connection and try again."
        else -> fallback
    }
}

/** Copy for the login screen after a session ended without the user signing out. */
fun sessionEndedMessage(code: String): String = when (code) {
    SESSION_IDLE_CODE ->
        "You were signed out after 10 minutes of inactivity. Please sign in again."
    "SESSION_EXPIRED" ->
        "Your session has ended. Please sign in again."
    "ACCOUNT_ACCESS_REVOKED" ->
        "Your account access changed or you signed in on another device. Please sign in again."
    "ACCOUNT_DEACTIVATED" ->
        "Your account is currently deactivated. Please coordinate with the campus librarian."
    UNSUPPORTED_ACCOUNT_CODE ->
        UNSUPPORTED_ACCOUNT_MESSAGE
    // Fixed string, equal to the server's success message today.
    PASSWORD_CHANGED_CODE ->
        "Password changed. Sign in with your new password."
    else ->
        "Please sign in again to continue."
}

/** "Wrong credentials. 2 attempts remaining." → " 2 attempts remaining." */
private fun remainingAttemptsSuffix(raw: String?): String {
    val count = raw?.let { Regex("""(\d+) attempts? remaining""").find(it) }?.groupValues?.get(1)
        ?.toIntOrNull() ?: return ""
    return if (count == 1) " 1 attempt remaining." else " $count attempts remaining."
}

/** Keeps the server's "Try again in N minutes." wording, which is the only part that varies. */
private fun pausedMessage(raw: String?): String? {
    val minutes = raw?.let { Regex("""(\d+) minutes?""").find(it) }?.groupValues?.get(1)?.toIntOrNull()
        ?: return null
    val unit = if (minutes == 1) "minute" else "minutes"
    return "Too many wrong attempts. Sign-in is paused. Try again in $minutes $unit."
}

/** Non-sign-in wording kept from the October feature work (`kind-rosalind`). */
private fun otherApiMessage(error: ApiException, fallback: String): String {
    val lower = error.message.orEmpty().lowercase()
    return when {
        lower.contains("route not found") -> "This feature is not available right now."
        lower.contains("invalid book id") -> "This book could not be reserved."
        lower.contains("invalid reservation id") -> "This reservation could not be updated."
        else -> sanitizeApiMessage(error.message) ?: fallback
    }
}

/** Light filter for developer / dump-like strings. Returns null when unsafe. */
fun sanitizeApiMessage(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val lower = raw.lowercase()
    val looksInternal =
        lower.contains("exception") ||
            lower.contains("stack") ||
            lower.contains("sql") ||
            lower.contains("at com.") ||
            lower.contains("traceback") ||
            lower.contains("bearer") ||
            lower.contains("unauthorized") ||
            lower.contains("authorization") ||
            lower.contains("{") ||
            lower.contains("</") ||
            Regex("""\b(500|502|503|504)\b""").containsMatchIn(raw)
    return if (looksInternal) null else raw.trim()
}
