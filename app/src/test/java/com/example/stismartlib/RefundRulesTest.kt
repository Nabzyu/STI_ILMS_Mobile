package com.example.stismartlib

import com.example.stismartlib.data.REFUND_EXPLANATION_HINT
import com.example.stismartlib.data.REFUND_NOT_ALLOWED_FALLBACK
import com.example.stismartlib.data.REFUND_REASONS
import com.example.stismartlib.data.canReviewRefund
import com.example.stismartlib.data.formatPaymentStatus
import com.example.stismartlib.data.models.MoneyOutRecord
import com.example.stismartlib.data.models.PaymentRecord
import com.example.stismartlib.data.models.RefundRequest
import com.example.stismartlib.data.moneyOutKeepsPaymentApplied
import com.example.stismartlib.data.moneyOutStatusLabel
import com.example.stismartlib.data.refundAmountError
import com.example.stismartlib.data.refundAmountParam
import com.example.stismartlib.data.refundCanWithdraw
import com.example.stismartlib.data.refundReasonNoteVisible
import com.example.stismartlib.data.refundDecisionNote
import com.example.stismartlib.data.refundExplanationValid
import com.example.stismartlib.data.refundMinimumNote
import com.example.stismartlib.data.refundPaymentSubtitle
import com.example.stismartlib.data.refundReasonLabel
import com.example.stismartlib.data.refundRequestPayloadFingerprint
import com.example.stismartlib.data.resolveRefundRequestKey
import com.example.stismartlib.data.sanitizeRefundExplanation
import com.example.stismartlib.data.toPaymentRecord
import com.example.stismartlib.data.toRefundOptions
import com.example.stismartlib.network.dto.PaymentDto
import com.example.stismartlib.network.dto.RefundRequestOptionsDto
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** PAY-06: refund DTO mapping, status precedence and the web's validation boundaries. */
class RefundRulesTest {
    private fun refund(state: String) = MoneyOutRecord("r-$state", state, 100, 1, 101, null, "REF", null)

    private fun payment(vararg states: String, refundStatus: String? = null) = PaymentRecord(
        paymentId = "p",
        state = "Succeeded",
        refundStatus = refundStatus,
        refunds = states.map(::refund),
    )

    @Test
    fun paymentJsonMapsRefundFieldsInServerOrder() {
        val json = """
            {"paymentId":"p","state":"Succeeded","refundRequestAllowed":true,"refundRequestReason":null,
             "refundRequests":[
               {"id":"a","reference":"RR-1","version":2,"state":"PendingReview","status":"Pending review",
                "requestedPrincipalCentavos":1000,"requestedFeeCentavos":15,"approvedTotalCentavos":1015,
                "reasonCode":"DUPLICATE","reason":"Paid twice","reviewNote":"ok"},
               {"id":"b","reference":"RR-2","state":"Withdrawn","status":"Withdrawn",
                "requestedPrincipalCentavos":500,"requestedFeeCentavos":0},
               {"id":" ","reference":"RR-3"}],
             "refunds":[{"id":"m1","state":"Processing","principalCentavos":1000,"feeCentavos":15,"totalCentavos":1015,
                         "decision":"Restore","reference":"MO-1"}]}
        """.trimIndent()

        val record = Gson().fromJson(json, PaymentDto::class.java).toPaymentRecord()

        assertTrue(record.refundRequestAllowed)
        assertNull(record.refundRequestReason)
        assertEquals(listOf("a", "b"), record.refundRequests.map { it.id })
        assertEquals(1015L, record.refundRequests[0].requestedTotalCentavos)
        assertEquals(1015L, record.refundRequests[0].approvedTotalCentavos)
        assertEquals(2, record.refundRequests[0].version)
        assertNull(record.refundRequests[1].approvedTotalCentavos)
        assertEquals(0, record.refundRequests[1].version)
        assertEquals(listOf("m1"), record.refunds.map { it.id })
        assertEquals("Restore", record.refunds[0].decision)
    }

    @Test
    fun paymentJsonWithoutRefundKeysShowsNoRefundUi() {
        val record = Gson().fromJson("""{"paymentId":"p","state":"Succeeded"}""", PaymentDto::class.java).toPaymentRecord()

        assertFalse(record.refundRequestAllowed)
        assertNull(record.refundRequestReason)
        assertTrue(record.refundRequests.isEmpty())
        assertTrue(record.refunds.isEmpty())
    }

    @Test
    fun refundOperationStatesOutrankEveryOtherLabel() {
        assertEquals("Refund needs review", formatPaymentStatus(payment("Processing", "Review")))
        assertEquals("Refund processing", formatPaymentStatus(payment("Processing")))
        assertEquals("Refund review", formatPaymentStatus(payment("Draft")))
        assertEquals("Refund needs review", formatPaymentStatus(payment("Review", refundStatus = "Refunded")))
        assertEquals("Refunded", formatPaymentStatus(payment("Succeeded", refundStatus = "Refunded")))
        assertEquals("Paid", formatPaymentStatus(payment()))
    }

    @Test
    fun amountParamFollowsTheWebAmountPattern() {
        assertEquals("15.50", refundAmountParam(true, "", 1550))
        assertEquals("15.50", refundAmountParam(false, "15.50", 1550))
        assertNull(refundAmountParam(false, "15.51", 1550))
        assertNull(refundAmountParam(false, "0.00", 1550))
        assertEquals("0.01", refundAmountParam(false, "0.01", 1550))
        assertNull(refundAmountParam(false, "01.00", 1550))
        assertNull(refundAmountParam(false, "1.234", 1550))
        assertNull(refundAmountParam(true, "", 0))
        assertNull(refundAmountParam(false, "", 1550))
    }

    @Test
    fun explanationIsSanitizedBeforeCounting() {
        assertEquals("Line one line two", sanitizeRefundExplanation("  Line one\nline\ttwo  "))
        assertFalse(refundExplanationValid("a".repeat(9)))
        assertTrue(refundExplanationValid("a".repeat(10)))
        assertTrue(refundExplanationValid("a".repeat(500)))
        assertFalse(refundExplanationValid("a".repeat(501)))
        assertFalse(refundExplanationValid("   " + "a".repeat(9) + "\n\n"))
        assertTrue(refundExplanationValid("a\nb\tc d e f g h"))
    }

    @Test
    fun minimumNoteShowsOnlyBelowTen() {
        assertEquals("3 / 10 minimum characters. ", refundMinimumNote("abc"))
        assertEquals("9 / 10 minimum characters. ", refundMinimumNote("a".repeat(9)))
        assertEquals("", refundMinimumNote("a".repeat(10)))
        assertEquals(
            "Use at least 10 characters. A reason alone does not cancel a charge or confirm a book return.",
            REFUND_EXPLANATION_HINT,
        )
    }

    @Test
    fun reasonsMatchTheWebOrderAndLabels() {
        assertEquals(
            listOf("REQUESTED_BY_CUSTOMER", "DUPLICATE", "INCORRECT_CHARGE", "OTHER"),
            REFUND_REASONS.map { it.first },
        )
        assertEquals("Cancel unstarted printing / requested cancellation", refundReasonLabel("REQUESTED_BY_CUSTOMER"))
        assertEquals("Duplicate payment or overpayment", refundReasonLabel("DUPLICATE"))
        assertEquals("Incorrect fine / found or returned book", refundReasonLabel("INCORRECT_CHARGE"))
        assertEquals("Other", refundReasonLabel("OTHER"))
        assertNull(refundReasonLabel("NOPE"))
    }

    @Test
    fun reviewNeedsEveryInput() {
        val text = "a".repeat(10)
        assertTrue(canReviewRefund(true, "OTHER", text, "15.50"))
        assertFalse(canReviewRefund(false, "OTHER", text, "15.50"))
        assertFalse(canReviewRefund(true, "", text, "15.50"))
        assertFalse(canReviewRefund(true, "NOPE", text, "15.50"))
        assertFalse(canReviewRefund(true, "OTHER", "short", "15.50"))
        assertFalse(canReviewRefund(true, "OTHER", text, null))
    }

    @Test
    fun moneyOutCopyMatchesTheWeb() {
        val labels = mapOf(
            "Draft" to "Ready to review", "Processing" to "Processing", "Succeeded" to "Refunded",
            "Failed" to "Failed", "Review" to "Needs review", "Cancelled" to "Review cancelled",
            "Reversed" to "Transfer reversed", "Anything" to "Needs review",
        )
        labels.forEach { (state, label) -> assertEquals(state, label, moneyOutStatusLabel(state)) }
        assertEquals("The refunded part of the bill becomes unpaid after confirmation.", refundDecisionNote("Restore"))
        assertEquals("The refunded part of the charge is cancelled after confirmation.", refundDecisionNote("Cancel"))
        assertEquals("The refunded part of the charge is cancelled after confirmation.", refundDecisionNote(null))
        assertTrue(moneyOutKeepsPaymentApplied("Processing"))
        assertTrue(moneyOutKeepsPaymentApplied("Review"))
        assertFalse(moneyOutKeepsPaymentApplied("Draft"))
        assertFalse(moneyOutKeepsPaymentApplied("Succeeded"))
    }

    @Test
    fun amountErrorAndFallbackCopy() {
        assertEquals("Enter an amount greater than ₱0.00 up to ₱15.50.", refundAmountError(1550))
        assertEquals("This payment cannot be refunded.", REFUND_NOT_ALLOWED_FALLBACK)
    }

    @Test
    fun paymentSubtitleUsesDescriptionAndShortCode() {
        val id = "1a2b3c4d-0000-4000-8000-000000000000"
        assertEquals("Printing request #42 · PAY-1A2B3C4D", refundPaymentSubtitle("Printing request #42", id))
        assertEquals("Library payment · PAY-1A2B3C4D", refundPaymentSubtitle("  ", id))
        assertEquals("Library payment · PAY-1A2B3C4D", refundPaymentSubtitle(null, id))
    }

    private fun request(state: String) = RefundRequest("id", "RR-1", 1, state, state, null, 100L, null, "OTHER", "reason", null)

    @Test
    fun onlyPendingReviewCanBeWithdrawn() {
        assertTrue(refundCanWithdraw(request("PendingReview")))
        listOf("Approved", "Rejected", "Withdrawn", "").forEach { assertFalse(it, refundCanWithdraw(request(it))) }
    }

    @Test
    fun notRefundableNoteShowsOnlyForSucceededPaymentsWithAReason() {
        val base = PaymentRecord(paymentId = "p", state = "Succeeded", refundRequestAllowed = false, refundRequestReason = "Window ended.")
        assertTrue(refundReasonNoteVisible(base))
        assertFalse(refundReasonNoteVisible(base.copy(refundRequestAllowed = true)))
        assertFalse(refundReasonNoteVisible(base.copy(refundRequestReason = null)))
        assertFalse(refundReasonNoteVisible(base.copy(refundRequestReason = "  ")))
        assertFalse(refundReasonNoteVisible(base.copy(refundRequestReason = "NullPointerException at com.example.Service")))
        assertFalse(refundReasonNoteVisible(base.copy(state = "Pending")))
    }

    @Test
    fun refundMappersStripUnsafeServerTextAndPreserveValidCopy() {
        val unsafePaymentJson = """
            {"paymentId":"p","state":"Succeeded","refundRequestAllowed":false,
             "refundRequestReason":"<html><body>502 Bad Gateway</body></html>",
             "refundRequests":[
               {"id":"a","reference":"RR-1","version":1,"state":"Rejected","status":"Rejected",
                "requestedPrincipalCentavos":1000,"requestedFeeCentavos":0,
                "reasonCode":"OTHER","reason":"Asked for refund",
                "reviewNote":"SQL error in stack trace at com.example.RefundService"}]}
        """.trimIndent()
        val unsafePayment = Gson().fromJson(unsafePaymentJson, PaymentDto::class.java).toPaymentRecord()
        assertNull(unsafePayment.refundRequestReason)
        assertNull(unsafePayment.refundRequests.single().reviewNote)

        val safePaymentJson = """
            {"paymentId":"p","state":"Succeeded","refundRequestAllowed":false,
             "refundRequestReason":"  Pending library review  ",
             "refundRequests":[
               {"id":"a","reference":"RR-1","version":1,"state":"Approved","status":"Approved",
                "requestedPrincipalCentavos":1000,"requestedFeeCentavos":0,
                "reasonCode":"OTHER","reason":"Asked for refund",
                "reviewNote":"  Library desk approved  "}]}
        """.trimIndent()
        val safePayment = Gson().fromJson(safePaymentJson, PaymentDto::class.java).toPaymentRecord()
        assertEquals("Pending library review", safePayment.refundRequestReason)
        assertEquals("Library desk approved", safePayment.refundRequests.single().reviewNote)

        val unsafeOptions = Gson().fromJson(
            """{"refundRequestAllowed":false,"refundRequestReason":"Traceback: SQL exception {internal}","refundableCentavos":0}""",
            RefundRequestOptionsDto::class.java,
        ).toRefundOptions()
        assertFalse(unsafeOptions.allowed)
        assertNull(unsafeOptions.reason)

        val safeOptions = Gson().fromJson(
            """{"refundRequestAllowed":false,"refundRequestReason":"The refund window has ended.","refundableCentavos":0}""",
            RefundRequestOptionsDto::class.java,
        ).toRefundOptions()
        assertEquals("The refund window has ended.", safeOptions.reason)
    }

    @Test
    fun requestKeyIsReusedForIdenticalRetryAndMintedWhenPayloadChanges() {
        var minted = 0
        val mint = { "key-${++minted}" }
        val paymentId = "11111111-2222-3333-4444-555555555555"

        val firstPayload = refundRequestPayloadFingerprint(
            paymentId = paymentId,
            principalCentavos = 1550L,
            expectedTotalCentavos = 1565L,
            reasonCode = "DUPLICATE",
            explanation = "Paid twice by mistake",
        )
        // First submit keeps the initial key and binds the payload.
        val (k1, p1) = resolveRefundRequestKey("initial-key", null, firstPayload, mint)
        assertEquals("initial-key", k1)
        assertEquals(firstPayload, p1)
        assertEquals(0, minted)

        // Identical retry (even with control chars/whitespace that sanitize identically) reuses the key.
        val retryPayload = refundRequestPayloadFingerprint(
            paymentId = paymentId,
            principalCentavos = 1550L,
            expectedTotalCentavos = 1565L,
            reasonCode = "DUPLICATE",
            explanation = "  Paid twice\nby mistake  ",
        )
        val (k2, p2) = resolveRefundRequestKey(k1, p1, retryPayload, mint)
        assertEquals("initial-key", k2)
        assertEquals(p1, p2)
        assertEquals(0, minted)

        // Editing the amount mints a fresh key.
        val editedAmountPayload = refundRequestPayloadFingerprint(
            paymentId = paymentId,
            principalCentavos = 1000L,
            expectedTotalCentavos = 1010L,
            reasonCode = "DUPLICATE",
            explanation = "Paid twice by mistake",
        )
        val (k3, p3) = resolveRefundRequestKey(k2, p2, editedAmountPayload, mint)
        assertEquals("key-1", k3)
        assertEquals(editedAmountPayload, p3)

        // Retrying the edited amount reuses key-1.
        val (k3Retry, _) = resolveRefundRequestKey(k3, p3, editedAmountPayload, mint)
        assertEquals("key-1", k3Retry)
        assertEquals(1, minted)

        // Editing the reason code mints a fresh key.
        val editedReasonPayload = refundRequestPayloadFingerprint(
            paymentId = paymentId,
            principalCentavos = 1000L,
            expectedTotalCentavos = 1010L,
            reasonCode = "OTHER",
            explanation = "Paid twice by mistake",
        )
        val (k4, p4) = resolveRefundRequestKey(k3, p3, editedReasonPayload, mint)
        assertEquals("key-2", k4)

        // Editing the explanation mints a fresh key.
        val editedExplanationPayload = refundRequestPayloadFingerprint(
            paymentId = paymentId,
            principalCentavos = 1000L,
            expectedTotalCentavos = 1010L,
            reasonCode = "OTHER",
            explanation = "Printed wrong file by mistake",
        )
        val (k5, p5) = resolveRefundRequestKey(k4, p4, editedExplanationPayload, mint)
        assertEquals("key-3", k5)

        // Changing expectedTotalCentavos after re-quote mints a fresh key.
        val requotedTotalPayload = refundRequestPayloadFingerprint(
            paymentId = paymentId,
            principalCentavos = 1000L,
            expectedTotalCentavos = 1020L,
            reasonCode = "OTHER",
            explanation = "Printed wrong file by mistake",
        )
        val (k6, _) = resolveRefundRequestKey(k5, p5, requotedTotalPayload, mint)
        assertEquals("key-4", k6)

        // Delimiter characters inside explanation do not collide with adjacent fields.
        val fpA = refundRequestPayloadFingerprint("p", 10L, 10L, "OTHER", "a|b")
        val fpB = refundRequestPayloadFingerprint("p", 10L, 10L, "OTHER|a", "b")
        assertFalse(fpA == fpB)
    }
}
