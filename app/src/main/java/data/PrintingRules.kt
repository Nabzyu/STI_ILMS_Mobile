package com.example.stismartlib.data

import com.example.stismartlib.data.models.PageFinding
import com.example.stismartlib.data.models.PrintBill
import com.example.stismartlib.data.models.PrintRequest
import com.example.stismartlib.data.models.PrintStatus
import java.math.BigDecimal
import java.math.RoundingMode

/** Peso cost to centavos through the decimal string, never Double multiplication (0.1 * 100 is not 10). */
fun printCostCentavos(cost: Double): Long =
    BigDecimal(cost.toString()).movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()

/** The `amount` the server compares with its own calculated_cost on accept-price (D-03). */
fun acceptPriceAmountParam(request: PrintRequest): String =
    formatQuoteAmountParam(printCostCentavos(request.totalCost))

const val PRINT_CASH_NOTICE =
    "Selected payment: Pay cash at library counter. Present this request to library staff to settle in cash."

private const val REVIEW_PENDING = "Pending"
private const val REVIEW_AWAITING = "Awaiting confirmation"

private fun PrintRequest.isCancelled() = status == PrintStatus.CANCELLED
private fun PrintRequest.isUnpaidOrPartial() =
    paymentStatus.equals("Unpaid", ignoreCase = true) || paymentStatus.equals("Partially Paid", ignoreCase = true)

/** Pay is offered only once pricing is settled and money is still owed (web `StudentPrintingPage` row rule). */
fun printPayEligible(request: PrintRequest): Boolean {
    val review = request.pricingReviewState
    return (review == null || review.equals("Ready", ignoreCase = true)) &&
        request.isUnpaidOrPartial() && !request.isCancelled()
}

/** The "Due" amount shown beside the total: only for Partially Paid rows. */
fun printDueAmount(request: PrintRequest): Double? =
    if (request.paymentStatus.equals("Partially Paid", ignoreCase = true)) request.balance ?: request.totalCost else null

fun printReviewHeading(request: PrintRequest): String? {
    if (request.isCancelled()) return null
    return when {
        request.pricingReviewState.equals(REVIEW_PENDING, ignoreCase = true) -> "Waiting for staff page review"
        request.pricingReviewState.equals(REVIEW_AWAITING, ignoreCase = true) -> "Final price ready for your confirmation"
        else -> null
    }
}

fun printShowsCashNotice(request: PrintRequest): Boolean =
    printPayEligible(request) && request.preferredPaymentMethod.equals("Cash", ignoreCase = true)

fun normalizePreferredPaymentMethod(raw: String): String =
    if (raw.trim().equals("Cash", ignoreCase = true)) "Cash" else "Online"

/** Web `StudentPrintingPage` rule: borrowers can request a refund only while Pending, paid > 0, and no open refund. */
fun printCanRequestRefund(request: PrintRequest): Boolean {
    val hasPaid = request.amountPaid > 0.0 ||
        request.paymentStatus.equals("Paid", ignoreCase = true) ||
        request.paymentStatus.equals("Partially Paid", ignoreCase = true)
    return request.status == PrintStatus.PENDING &&
        hasPaid &&
        request.openRefundId == null &&
        !request.paymentStatus.equals("Refunded", ignoreCase = true)
}

/** Validates borrower printing refund inputs (matching web `PrintRefundRequestDialog`); returns null when valid. */
fun validatePrintingRefundInput(
    method: String,
    reason: String,
    gcashName: String = "",
    gcashMobile: String = "",
): String? {
    val normalizedMethod = method.trim()
    if (normalizedMethod != "Cash" && normalizedMethod != "GCash") {
        return "Choose Cash or GCash for your refund."
    }
    val trimmedReason = reason.trim()
    if (trimmedReason.length < 10) return "Explain why you are requesting a refund (at least 10 characters)."
    if (trimmedReason.length > 1000) return "Keep your refund reason under 1,000 characters."
    if (normalizedMethod == "GCash") {
        val trimmedName = gcashName.trim()
        if (trimmedName.isEmpty() || trimmedName.length > 120) return "Enter the GCash account name."
        val cleanMobile = normalizePhMobile(gcashMobile)
        if (!isValidPhMobile(cleanMobile)) {
            return "Enter an 11-digit mobile number starting with 09 (e.g., 09171234567)."
        }
    }
    return null
}

/** The payment target id for a row; ids that are not positive integers (previews) cannot be paid. */
fun printPayTargetId(request: PrintRequest): Int? = request.id.toIntOrNull()?.takeIf { it > 0 }

/** The id the Pay action targets: eligible rows with a numeric id and no Cash preference notice (D-04, D-00c). */
fun printPayTarget(request: PrintRequest): Int? =
    if (printPayEligible(request) && !printShowsCashNotice(request)) printPayTargetId(request) else null

/** Page numbers matching [flag] in server order, or "None" (web `PrintAnalysisSummary`). */
fun pageListText(pages: List<PageFinding>, flag: (PageFinding) -> Boolean): String =
    pages.filter(flag).joinToString(", ") { it.page.toString() }.ifEmpty { "None" }

const val PRINT_REVIEW_NOTE = "Staff will verify the pages. You\u2019ll review and accept the final price before paying."

/** Label and value rows of the web `PrintAnalysisSummary`; [review] relabels the total as an estimate. */
fun printBillRows(bill: PrintBill, review: Boolean): List<Pair<String, String>> = listOf(
    "Monochrome pages" to "${bill.monoPages} \u00d7 ${formatCentavos(bill.monoRateCentavos)} \u00d7 ${bill.copies}",
    "Colored pages" to "${bill.colorPages} \u00d7 ${formatCentavos(bill.colorRateCentavos)} \u00d7 ${bill.copies}",
    "Page subtotal" to formatCentavos(bill.baseCentavos),
    "Image-page additions" to formatCentavos(bill.imageCentavos),
    (if (review) "Estimated total" else "Total") to formatCentavos(bill.totalCentavos),
)
