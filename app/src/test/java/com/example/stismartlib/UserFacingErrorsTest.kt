package com.example.stismartlib

import com.example.stismartlib.network.ApiException
import com.example.stismartlib.ui.feedback.userFacingMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.IOException

class UserFacingErrorsTest {
    @Test
    fun invalidCredentials() {
        val msg = userFacingMessage(ApiException("x", "INVALID_CREDENTIALS"))
        assertEquals("Invalid Student ID / Employee ID or password.", msg)
    }

    @Test
    fun jwtRequired() {
        val msg = userFacingMessage(
            ApiException("A valid Bearer token is required.", "JWT_REQUIRED"),
            fallback = "Unable to load.",
        )
        assertFalse(msg.contains("Bearer", ignoreCase = true))
        // Sign-in copy follows PR #1 (`sessionEndedMessage`).
        assertEquals("Please sign in again to continue.", msg)
    }

    @Test
    fun routeNotFound() {
        val msg = userFacingMessage(
            ApiException("Route not found.", "REQUEST_FAILED"),
            fallback = "Unable to load.",
        )
        assertEquals("This feature is not available right now.", msg)
    }

    @Test
    fun ioException() {
        assertEquals(
            "Unable to reach the library service. Check your internet connection and try again.",
            userFacingMessage(IOException("failed to connect")),
        )
    }

    @Test
    fun renewalKeyConflict() {
        assertEquals(
            "This renewal could not be completed. Close this window and try again.",
            userFacingMessage(ApiException("This request key is already in use.", "RENEWAL_REQUEST_KEY_CONFLICT")),
        )
    }

    @Test
    fun renewalRateLimitedKeepsServerCopy() {
        val message = "Too many renewal requests. Please wait 15 minutes."
        assertEquals(message, userFacingMessage(ApiException(message, "RENEWAL_RATE_LIMITED")))
    }

    @Test
    fun libraryClosedKeepsServerCopy() {
        val message = "The library is currently closed (Sunday). Student and faculty accounts are in view-only mode " +
            "and cannot submit borrowing, check-in, reservation, or printing transactions until the library reopens."
        assertEquals(message, userFacingMessage(ApiException(message, "LIBRARY_CLOSED_VIEW_ONLY")))
    }

    @Test
    fun refundAndPrintReviewCodesShowTheServerSentences() {
        val expected = mapOf(
            "MONEY_OUT_SETUP_REQUIRED" to "Refunds and transfers are not enabled for this installation.",
            "REFUND_REQUEST_CONFLICT" to "This request was already used. Open the saved refund request.",
            "REFUND_REQUEST_PENDING" to "A refund request for this bill is already pending.",
            "REFUND_REQUEST_REJECTED" to "Contact the librarian about the rejected request before submitting again.",
            "REFUND_REQUEST_LIMIT" to "Contact the librarian before making more refund requests today.",
            "REFUND_QUOTE_CHANGED" to "The refundable amount changed. Review the updated total first.",
            "REFUND_REQUEST_CHANGED" to "This request changed. Refresh before continuing.",
            "REFUND_PAYMENT_UNAVAILABLE" to "Choose a confirmed online payment.",
            "PRINT_REVIEW_REQUIRED" to "This price changed. Refresh and review it again.",
        )
        expected.forEach { (code, sentence) ->
            assertEquals(code, sentence, userFacingMessage(ApiException("raw server text", code)))
        }
    }

    @Test
    fun unmappedRefundWindowSentencePassesThrough() {
        val message = "The refund window has ended."
        assertEquals(message, userFacingMessage(ApiException(message, "REFUND_REQUEST_UNAVAILABLE")))
    }
}

