package com.example.stismartlib.network

/** Server codes meaning the stored session can no longer be used; the user must sign in again. */
val SessionEndingCodes: Set<String> = setOf(
    "SESSION_EXPIRED",
    "SESSION_UPGRADE_REQUIRED",
    "JWT_REQUIRED",
    "JWT_INVALID",
    "ACCOUNT_ACCESS_REVOKED",
    "ACCOUNT_DEACTIVATED",
)

/** Sign-in endpoints: sent without a bearer token, and their errors never end a session. */
fun isAuthHandshakePath(encodedPath: String): Boolean =
    encodedPath.endsWith("/auth/refresh") ||
        encodedPath.endsWith("/auth/refresh/revoke") ||
        encodedPath.endsWith("/auth/login") ||
        encodedPath.endsWith("/auth/login/verify") ||
        encodedPath.endsWith("/auth/login/resend") ||
        encodedPath.endsWith("/auth/device/switch") ||
        encodedPath.endsWith("/auth/register") ||
        encodedPath.contains("/auth/account-activation") ||
        encodedPath.contains("/auth/roster-registration") ||
        encodedPath.contains("/auth/password-recovery/")

/**
 * Picks the error code for a failed response. A 401 without a code means a wrong password on
 * sign-in, but an ended session anywhere else (`/auth/activity` sends a bare 401 when it is too late).
 */
fun resolveErrorCode(serverCode: String?, httpStatus: Int, isAuthHandshake: Boolean): String =
    serverCode?.takeIf { it.isNotBlank() } ?: when (httpStatus) {
        429 -> "TOO_MANY_LOGIN_ATTEMPTS"
        401 -> if (isAuthHandshake) "INVALID_CREDENTIALS" else "SESSION_EXPIRED"
        else -> "REQUEST_FAILED"
    }

fun endsSession(code: String, isAuthHandshake: Boolean): Boolean =
    !isAuthHandshake && code in SessionEndingCodes

/** 403 on every protected route while the library's temporary password is unchanged (D-11). It does not end the session. */
const val PASSWORD_CHANGE_REQUIRED_CODE = "PASSWORD_CHANGE_REQUIRED"

/** Client-side reason: the app saw no interaction for 10 minutes and signed the user out itself. */
const val SESSION_IDLE_CODE = "SESSION_IDLE"

private val DEVICE_COOKIE_PREFIXES = listOf("__Host-library-device-", "library-device-")

/** The device cookie (`name=value`) a sign-in reply sets; a cleared (empty) one is skipped. */
fun deviceCookieFromSetCookie(setCookieHeaders: List<String>): String? =
    setCookieHeaders.firstNotNullOfOrNull { header ->
        header.substringBefore(';').trim().takeIf { pair ->
            DEVICE_COOKIE_PREFIXES.any { pair.startsWith(it) } && pair.substringAfter('=', "").isNotBlank()
        }
    }

/** The `device_session_id` the server pairs with a device [cookie]: the part of its name after the prefix. */
fun deviceSessionIdOf(cookie: String): String = cookie.substringBefore('=').substringAfter("library-device-")

private val ACCESS_TOKEN_COOKIES = setOf("__Host-library-token", "library-token")

/**
 * The server now sends the JWT only as an httpOnly `Set-Cookie` and still accepts it as a bearer
 * token. Returns that JWT from the reply's `Set-Cookie` values; a cleared (empty) cookie gives null.
 */
fun accessTokenFromSetCookie(setCookieHeaders: List<String>): String? =
    setCookieHeaders.firstNotNullOfOrNull { header ->
        val pair = header.substringBefore(';').trim()
        pair.substringAfter('=', "").takeIf { pair.substringBefore('=') in ACCESS_TOKEN_COOKIES && it.isNotBlank() }
    }
