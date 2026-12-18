package com.example.stismartlib

import com.example.stismartlib.data.StatusTone
import com.example.stismartlib.data.resolveStatusTone
import com.example.stismartlib.data.statusBadgeLabel
import org.junit.Assert.assertEquals
import org.junit.Test

class StatusToneTest {
    private fun assertAll(expected: StatusTone, vararg keys: String) =
        keys.forEach { assertEquals(it, expected, resolveStatusTone(it)) }

    @Test fun errorSetMapsToError() = assertAll(
        StatusTone.Error, "overdue", "blocked", "unpaid", "not_cleared", "failed", "lost", "damaged",
        "for_repair", "mismatch", "rejected", "reversed", "out_of_stock", "empty", "urgent",
    )

    @Test fun warningSetMapsToWarning() = assertAll(
        StatusTone.Warning, "due_today", "low_stock", "accruing", "pending", "queued", "printing",
        "partially_paid", "reserved", "refund_pending", "refund_needs_review", "needs_review", "preparing",
        "awaiting_handover", "waiting_for_a_copy", "pending_pickup", "in_request_queue", "processing",
        "fair", "important", "upcoming",
    )

    @Test fun successSetMapsToSuccess() = assertAll(
        StatusTone.Success, "available", "in_stock", "cleared", "paid", "completed", "collected", "claimed",
        "ready_for_pickup", "ready", "published", "open", "good", "resolved", "verified", "approved", "qr_ready",
    )

    @Test fun infoSetMapsToInfo() = assertAll(
        StatusTone.Info, "active", "borrowed", "scheduled", "in_progress", "inside", "available_for_viewing",
        "issued", "recorded",
    )

    @Test fun neutralSetAndUnknownMapToNeutral() {
        assertAll(StatusTone.Neutral, "returned", "cancelled", "waived", "normal", "closed", "something new", "")
        assertEquals(StatusTone.Neutral, resolveStatusTone(null))
    }

    @Test fun normalisationMatchesTheWeb() {
        assertEquals(StatusTone.Error, resolveStatusTone("  OVERDUE "))
        assertEquals(StatusTone.Success, resolveStatusTone("Ready for pickup"))
        assertEquals(StatusTone.Warning, resolveStatusTone("due-today"))
        assertEquals(StatusTone.Error, resolveStatusTone("Not  cleared"))
        assertEquals(StatusTone.Warning, resolveStatusTone("Partially Paid"))
    }

    @Test fun labelReplacesUnderscores() {
        assertEquals("ready for pickup", statusBadgeLabel("ready_for_pickup"))
        assertEquals("Unpaid", statusBadgeLabel(" Unpaid "))
    }
}
