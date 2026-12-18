package com.example.stismartlib.data

import com.example.stismartlib.data.models.PaymentRecord
import com.example.stismartlib.data.models.RefundRequest
import com.example.stismartlib.ui.feedback.sanitizeApiMessage

/** Refund reason codes and labels from web `RefundRequestDialog.tsx`, in the web's order. */
val REFUND_REASONS: List<Pair<String, String>> = listOf(
    "REQUESTED_BY_CUSTOMER" to "Cancel unstarted printing / requested cancellation",
    "DUPLICATE" to "Duplicate payment or overpayment",
    "INCORRECT_CHARGE" to "Incorrect fine / found or returned book",
    "OTHER" to "Other",
)

const val REFUND_EXPLANATION_HINT =
    "Use at least 10 characters. A reason alone does not cancel a charge or confirm a book return."

const val REFUND_NOT_ALLOWED_FALLBACK = "This payment cannot be refunded."

private const val REFUND_EXPLANATION_MIN = 10
private const val REFUND_EXPLANATION_MAX = 500
private val CONTROL_CHARACTERS = Regex("[\\u0000-\\u001F]")

fun refundReasonLabel(code: String): String? = REFUND_REASONS.firstOrNull { it.first == code }?.second

/** Each control character becomes one space, then the ends are trimmed; this is what is counted and sent. */
fun sanitizeRefundExplanation(raw: String): String = raw.replace(CONTROL_CHARACTERS, " ").trim()

fun refundExplanationValid(raw: String): Boolean =
    sanitizeRefundExplanation(raw).length in REFUND_EXPLANATION_MIN..REFUND_EXPLANATION_MAX

/** Web note shown while the explanation is under the minimum; empty once it is long enough. */
fun refundMinimumNote(raw: String): String {
    val length = sanitizeRefundExplanation(raw).length
    return if (length < REFUND_EXPLANATION_MIN) "$length / $REFUND_EXPLANATION_MIN minimum characters. " else ""
}

fun refundAmountError(refundableCentavos: Long): String =
    "Enter an amount greater than ₱0.00 up to ${formatCentavos(refundableCentavos)}."

/**
 * The `amount` query and body value: the full refundable amount, or the typed part amount when it is valid
 * (web pattern, 0.01 up to [refundableCentavos]). Null means the input cannot be sent.
 */
fun refundAmountParam(full: Boolean, partInput: String, refundableCentavos: Long): String? {
    if (full) return refundableCentavos.takeIf { it > 0L }?.let(::formatQuoteAmountParam)
    return partInput.takeIf { parsePartialAmountCentavos(it, refundableCentavos) != null }
}

fun canReviewRefund(allowed: Boolean, reasonCode: String, explanation: String, amountParam: String?): Boolean =
    allowed && refundReasonLabel(reasonCode) != null && refundExplanationValid(explanation) && amountParam != null

/** Web `RefundReview.tsx` status label for one refund operation. */
fun moneyOutStatusLabel(state: String): String = when (state) {
    "Draft" -> "Ready to review"
    "Processing" -> "Processing"
    "Succeeded" -> "Refunded"
    "Failed" -> "Failed"
    "Review" -> "Needs review"
    "Cancelled" -> "Review cancelled"
    "Reversed" -> "Transfer reversed"
    else -> "Needs review"
}

fun refundDecisionNote(decision: String?): String =
    if (decision == "Restore") {
        "The refunded part of the bill becomes unpaid after confirmation."
    } else {
        "The refunded part of the charge is cancelled after confirmation."
    }

/** While a refund is Processing or Review the payment stays applied (web `RefundReview.tsx`). */
fun moneyOutKeepsPaymentApplied(state: String): Boolean = state == "Processing" || state == "Review"

/** Step 1 subtitle: the payment description (or "Library payment") and its short PAY- code. */
fun refundPaymentSubtitle(description: String?, paymentId: String): String =
    "${description?.takeIf { it.isNotBlank() } ?: "Library payment"} · PAY-${paymentId.take(8).uppercase()}"

/** Only a request still waiting for the librarian can be withdrawn. */
fun refundCanWithdraw(request: RefundRequest): Boolean = request.state == "PendingReview"

/** The "why not refundable" note shows for a succeeded payment the server will not refund. */
fun refundReasonNoteVisible(payment: PaymentRecord): Boolean =
    payment.state == "Succeeded" && !payment.refundRequestAllowed && sanitizeApiMessage(payment.refundRequestReason) != null

/**
 * Canonical fingerprint of the refund request body bound to a `requestKey` (WR-02).
 * Length-prefixes each field so delimiter characters inside [explanation] cannot collide with another payload.
 */
fun refundRequestPayloadFingerprint(
    paymentId: String,
    principalCentavos: Long,
    expectedTotalCentavos: Long,
    reasonCode: String,
    explanation: String,
): String = listOf(
    paymentId.trim(),
    principalCentavos.toString(),
    expectedTotalCentavos.toString(),
    reasonCode.trim(),
    sanitizeRefundExplanation(explanation),
).joinToString("|") { "${it.length}:$it" }

/**
 * Returns the `requestKey` to send for [payloadFingerprint] and the new `keyedPayload` to store (WR-02).
 * Keeps [currentKey] on the first submit and identical retries so the server returns the saved request;
 * calls [mintKey] only when a previously submitted payload changed (for example after "Edit request").
 */
fun resolveRefundRequestKey(
    currentKey: String,
    keyedPayload: String?,
    payloadFingerprint: String,
    mintKey: () -> String,
): Pair<String, String> {
    val nextKey = if (keyedPayload != null && keyedPayload != payloadFingerprint) mintKey() else currentKey
    return nextKey to payloadFingerprint
}
