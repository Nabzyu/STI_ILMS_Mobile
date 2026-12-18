package com.example.stismartlib

import com.example.stismartlib.ui.auth.CHANGE_PASSWORD_FALLBACK
import com.example.stismartlib.ui.auth.changePasswordError
import com.example.stismartlib.ui.auth.newPasswordError
import com.example.stismartlib.ui.auth.passwordFormError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** D-06: the web ChangePasswordPage's local checks, run before any request. */
class ChangePasswordRulesTest {
    private val webMessage = "Use at least 8 characters and matching passwords."

    @Test
    fun emptyCurrentPasswordIsAskedFor() {
        assertEquals("Enter your current password.", changePasswordError("", "new-pass-123", "new-pass-123"))
    }

    @Test
    fun shortOrMismatchedUsesTheWebMessage() {
        assertEquals(webMessage, changePasswordError("old", "short12", "short12"))
        assertEquals(webMessage, changePasswordError("old", "new-pass-123", "new-pass-124"))
    }

    @Test
    fun validInputPasses() {
        assertNull(changePasswordError("old", "new-pass-123", "new-pass-123"))
        // 36 two-byte characters = 72 bytes: still allowed.
        val atLimit = "é".repeat(36)
        assertNull(changePasswordError("old", atLimit, atLimit))
    }

    @Test
    fun overSeventyTwoBytesUsesTheExistingRule() {
        val tooLong = "é".repeat(37)
        assertEquals(newPasswordError(tooLong, tooLong), changePasswordError("old", tooLong, tooLong))
        assertEquals("Use a shorter password (at most 72 characters).", changePasswordError("old", tooLong, tooLong))
    }

    @Test
    fun unknownErrorUsesTheWebFallback() {
        assertEquals(
            "Your password could not be changed. Try again.",
            passwordFormError(RuntimeException("boom"), CHANGE_PASSWORD_FALLBACK),
        )
    }
}
