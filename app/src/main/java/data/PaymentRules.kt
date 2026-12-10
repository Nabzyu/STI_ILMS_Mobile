package com.example.stismartlib.data

import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentOptions
import com.example.stismartlib.data.models.PaymentRecord
import com.example.stismartlib.data.models.PaymentTransaction
import com.example.stismartlib.data.models.TransactionFilter
import com.example.stismartlib.data.models.TransactionMeta
import com.example.stismartlib.ui.format.formatPeso
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.net.URI
import java.util.Locale

/** Exact hosted checkout allowlist from web `payments-api.ts:33-37` (D-02). */
val ALLOWED_CHECKOUT_HOSTS: Set<String> = setOf("dev.xen.to", "checkout-staging.xendit.co")

/** Exact error message from web `payments-api.ts:35` when a checkout URL fails verification. */
const val UNVERIFIED_CHECKOUT_URL_MESSAGE =
    "This checkout address could not be verified. Contact the library."

private const val MAX_CHECKOUT_URL_LENGTH = 2048
private val PARTIAL_AMOUNT_REGEX = Regex("^(0|[1-9]\\d{0,7})(\\.\\d{1,2})?$")
private val PAYMENT_UUID_REGEX = Regex("^[a-f\\d]{8}(-[a-f\\d]{4}){3}-[a-f\\d]{12}$", RegexOption.IGNORE_CASE)
private val CLOSED_PAYMENT_STATES = setOf("Succeeded", "Expired", "Cancelled")
private val OPEN_PAYMENT_STATES = setOf("Active", "Prepared", "Creating", "Review")
private val AUTO_CHECKABLE_STATES = setOf("Active", "Prepared", "Creating")

/**
 * Validates a server-returned hosted checkout URL before opening Chrome Custom Tabs (D-02, PAY-02).
 * Accepts only `https://` URLs on [ALLOWED_CHECKOUT_HOSTS] with no userinfo, explicit port, or `#` fragment.
 */
fun validateProviderCheckoutUrl(raw: String?): String? {
    val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_CHECKOUT_URL_LENGTH } ?: return null
    if (trimmed.contains('#')) return null
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    if (!uri.scheme.equals("https", ignoreCase = true)) return null
    val host = uri.host?.lowercase(Locale.US) ?: return null
    if (host !in ALLOWED_CHECKOUT_HOSTS) return null
    if (uri.rawUserInfo != null || uri.rawAuthority?.contains('@') == true) return null
    if (uri.port != -1 || uri.rawAuthority?.contains(':') == true) return null
    if (uri.rawFragment != null) return null
    return uri.toASCIIString()
}

/** Navigation decision after `POST /user/payments/checkout` or `POST /user/payments/{id}/resume` (D-04). */
sealed interface CheckoutNavigationAction {
    data class OpenCustomTab(val paymentId: String, val verifiedUrl: String) : CheckoutNavigationAction
    data class OpenResultOnly(val paymentId: String) : CheckoutNavigationAction
    data class StayWithError(val message: String) : CheckoutNavigationAction
    data object StayUpdated : CheckoutNavigationAction
}

/** Matches web `payment-navigation.ts:15-24` branching for checkout and resume results (D-04). */
fun resolveCheckoutAction(payment: PaymentRecord): CheckoutNavigationAction {
    val rawUrl = payment.checkoutUrl
    if (rawUrl != null && rawUrl.isNotEmpty()) {
        val verified = validateProviderCheckoutUrl(rawUrl)
            ?: return CheckoutNavigationAction.StayWithError(UNVERIFIED_CHECKOUT_URL_MESSAGE)
        if (payment.paymentId.isBlank()) {
            return CheckoutNavigationAction.StayWithError(UNVERIFIED_CHECKOUT_URL_MESSAGE)
        }
        return CheckoutNavigationAction.OpenCustomTab(payment.paymentId, verified)
    }
    if (
        payment.practiceCheckout &&
        (payment.state == "Active" || payment.state == "Succeeded") &&
        payment.paymentId.isNotBlank()
    ) {
        return CheckoutNavigationAction.OpenResultOnly(payment.paymentId)
    }
    return CheckoutNavigationAction.StayUpdated
}

/**
 * Parses a decimal peso input string into integer centavos without `Double` drift (D-06, PAY-01).
 * Returns centavos iff [raw] matches `^(0|[1-9]\d{0,7})(\.\d{1,2})?$` and is within `1L..balanceCentavos`.
 */
fun parsePartialAmountCentavos(raw: String, balanceCentavos: Long): Long? {
    if (balanceCentavos <= 0L) return null
    if (!PARTIAL_AMOUNT_REGEX.matches(raw)) return null
    val parts = raw.split('.')
    val pesos = parts[0].toLongOrNull() ?: return null
    if (pesos > Long.MAX_VALUE / 100L) return null
    val fractional = if (parts.size == 2) parts[1].padEnd(2, '0').toLongOrNull() ?: return null else 0L
    val centavos = pesos * 100L + fractional
    return centavos.takeIf { it in 1L..balanceCentavos }
}

/** Formats positive centavos as a canonical decimal string accepted by `/user/payments/quote`. */
fun formatQuoteAmountParam(centavos: Long): String =
    "${centavos / 100L}.${(centavos % 100L).toString().padStart(2, '0')}"

/** Formats centavos using the app's exact peso formatter (e.g. `₱1,234.50`). */
fun formatCentavos(centavos: Long): String = formatPeso(centavos / 100.0)

fun isClosedPaymentState(state: String?): Boolean = state in CLOSED_PAYMENT_STATES

fun isOpenPaymentState(state: String?): Boolean = state in OPEN_PAYMENT_STATES

fun isAutoCheckableState(state: String?): Boolean = state in AUTO_CHECKABLE_STATES

/**
 * Matches web `PaymentAction.tsx:110`: allows `options == null` when [allowNew] is true and there is no
 * zero-remaining `Succeeded` payment so the UI renders `"Pay"` with `enabled = options != null` while loading.
 */
fun canStartNewPayment(allowNew: Boolean, options: PaymentOptions?, payment: PaymentRecord?): Boolean =
    allowNew &&
        options?.paymentAllowed != false &&
        options?.balanceCentavos != 0L &&
        !(payment?.state == "Succeeded" && payment.remainingCentavos == 0L)

fun hasGcashMethod(options: PaymentOptions?): Boolean =
    options?.methods?.any { it.channelCode == "GCASH" } == true

/** True when tapping `"Pay"` opens `PaymentReviewDialog`; otherwise opens `OnsitePaymentInfoDialog` (D-05). */
fun canOpenReviewDialog(options: PaymentOptions?): Boolean =
    options != null && options.enabled && options.paymentAllowed && hasGcashMethod(options)

/** True when `PaymentStatusPanel` offers `"Continue payment"` (D-11). */
fun canResumePayment(payment: PaymentRecord): Boolean =
    !payment.cancellationPending && (payment.state == "Active" || payment.state == "Prepared")

/** Exact status copy from web `payments-api.ts:16-25` (D-00). */
fun formatPaymentStatus(payment: PaymentRecord): String {
    // Web `paymentStatus`: a refund operation in flight outranks every other label.
    val refundStates = payment.refunds.map { it.state }
    when {
        "Review" in refundStates -> return "Refund needs review"
        "Processing" in refundStates -> return "Refund processing"
        "Draft" in refundStates -> return "Refund review"
    }
    if (!payment.refundStatus.isNullOrBlank()) return payment.refundStatus
    if (payment.localPreview && payment.state == "Succeeded") return "Payment successful"
    if (payment.cancellationPending) return "Waiting for cancellation"
    return when (payment.state) {
        "Quoted" -> "Ready to review"
        "Prepared" -> "Ready to continue"
        "Creating" -> "Waiting for confirmation"
        "Active" -> "Payment in progress"
        "Succeeded" -> if (payment.remainingCentavos > 0L) "Partially paid" else "Paid"
        "Expired" -> "Expired"
        "Cancelled" -> "Cancelled"
        "Review" -> "Needs review"
        else -> "Waiting for confirmation"
    }
}

/** Exact hero heading copy from web `PaymentResultPage.tsx:16-20, 67` (D-00, D-10). */
fun formatPaymentResultHeading(payment: PaymentRecord?, error: String?): String {
    if (payment != null) {
        if (!payment.refundStatus.isNullOrBlank()) {
            return if (payment.refundStatus == "Refunded") "Payment refunded" else "Payment partially refunded"
        }
        if (payment.state == "Succeeded") return "Payment complete"
        return when (payment.state) {
            "Expired" -> "Checkout expired"
            "Cancelled" -> "Payment cancelled"
            "Review" -> "Payment needs review"
            else -> "Payment in progress"
        }
    }
    return if (!error.isNullOrBlank()) "Payment unavailable" else "Checking your payment"
}

/** Exact service label from web `PaymentResultPage.tsx:67, 72` (`forSubtitle = true` uses `"Printing bill"`). */
fun formatPaymentServiceLabel(kind: PaymentKind?, forSubtitle: Boolean = false): String = when (kind) {
    PaymentKind.Printing -> if (forSubtitle) "Printing bill" else "Printing"
    PaymentKind.PrintingRefund -> "Printing refund"
    PaymentKind.LostBook -> "Replacement charge"
    PaymentKind.Other -> "Library service"
    PaymentKind.Fine, null -> "Library fine"
}

/** Exact channel label from web `PaymentResultPage.tsx:72`. */
fun formatPaymentChannelLabel(channelCode: String?): String = when (channelCode) {
    "GCASH" -> "GCash"
    "QRPH" -> "QRPh"
    else -> channelCode.orEmpty()
}

/** Matches web `PaymentResultPage.tsx:38` canonical UUID validation before any API call. */
fun isValidPaymentUuid(raw: String): Boolean = PAYMENT_UUID_REGEX.matches(raw)

/** Matches web `PaymentAction.tsx:17` condition for showing `"Balance after payment"`. */
fun shouldShowBalanceAfterPayment(payment: PaymentRecord): Boolean =
    payment.kind == PaymentKind.Fine && (!payment.localPreview || payment.state == "Quoted")

/** Matches web `PaymentAction.tsx:17` remaining-balance computation in `PaymentSummary`. */
fun balanceAfterPaymentCentavos(payment: PaymentRecord): Long =
    if (payment.localPreview) maxOf(0L, payment.remainingCentavos - payment.principalCentavos) else payment.remainingCentavos

/**
 * Runs up to [maxChecks] foreground status checks spaced [delayMs] apart while [isPending] holds (D-10).
 * Always rethrows [CancellationException] and exits immediately once [isPending] turns false.
 */
suspend fun runPaymentAutoChecks(
    maxChecks: Int = 4,
    delayMs: Long = 15_000L,
    isPending: () -> Boolean,
    check: suspend () -> Unit,
    pause: suspend (Long) -> Unit = { delay(it) },
) {
    var checksRun = 0
    while (checksRun < maxChecks && isPending()) {
        pause(delayMs)
        if (!isPending()) break
        checksRun++
        try {
            check()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Callers record check errors on state; continue up to maxChecks if still pending.
        }
    }
}

private const val DEFAULT_TRANSACTIONS_LIMIT = 12
private const val MAX_TRANSACTIONS_SEARCH = 120
private val TRANSACTION_CHANNELS = setOf("all", "Online", "Onsite")
private val TRANSACTION_STATUS_FILTERS = setOf("all", "paid", "pending", "other")
private val TRANSACTION_SUCCESS_STATUSES = setOf("Issued", "Succeeded", "Verified", "Completed")

/** Page count for the Transactions list; at least 1, Long arithmetic, limit falls back to 12. */
fun transactionPageCount(total: Int?, limit: Int?): Int {
    val size = (limit?.takeIf { it > 0 } ?: DEFAULT_TRANSACTIONS_LIMIT).toLong()
    val rows = (total ?: 0).coerceAtLeast(0).toLong()
    return maxOf(1L, (rows + size - 1L) / size).toInt()
}

/** Unknown channel or status becomes "all"; search is cut to the web's 120-character limit and not trimmed. */
fun normalizedTransactionFilter(filter: TransactionFilter): TransactionFilter = TransactionFilter(
    channel = filter.channel.takeIf { it in TRANSACTION_CHANNELS } ?: "all",
    search = filter.search.take(MAX_TRANSACTIONS_SEARCH),
    status = filter.status.takeIf { it in TRANSACTION_STATUS_FILTERS } ?: "all",
)

/** Which server PDF a receipt id or payment record maps to (D-08). */
sealed interface ReceiptPdfTarget {
    data class PrintReceipt(val receiptId: Int) : ReceiptPdfTarget
    data class FineReceipt(val receiptId: Long) : ReceiptPdfTarget
    data class ServiceChargeReceipt(val receiptId: Long) : ReceiptPdfTarget
    data class PaymentRecordPdf(val paymentId: String) : ReceiptPdfTarget
}

/**
 * Routes by kind and server receipt id; with no receipt id only a Succeeded Printing [payment] with a valid UUID
 * gets the payment record PDF (the server serves it for Printing GCash attempts only). Null means no download.
 */
fun receiptPdfTarget(kind: PaymentKind?, receiptId: Long?, payment: PaymentRecord?): ReceiptPdfTarget? {
    val id = receiptId?.takeIf { it > 0L }
    if (id != null) {
        return when (kind) {
            PaymentKind.Printing -> id.takeIf { it <= Int.MAX_VALUE }?.let { ReceiptPdfTarget.PrintReceipt(it.toInt()) }
            PaymentKind.Other -> ReceiptPdfTarget.ServiceChargeReceipt(id)
            PaymentKind.Fine, PaymentKind.LostBook -> ReceiptPdfTarget.FineReceipt(id)
            PaymentKind.PrintingRefund, null -> null
        }
    }
    return if (kind == PaymentKind.Printing && payment?.state == "Succeeded" && isValidPaymentUuid(payment.paymentId)) {
        ReceiptPdfTarget.PaymentRecordPdf(payment.paymentId)
    } else {
        null
    }
}

fun transactionReceiptTarget(row: PaymentTransaction): ReceiptPdfTarget? =
    receiptPdfTarget(row.kind, row.receiptId, row.payment)

/** Row title: previews get the service name, everything else the server description. */
fun transactionTitle(row: PaymentTransaction): String {
    if (row.payment?.localPreview != true) return row.description
    return when (row.kind) {
        PaymentKind.Printing -> "Printing payment"
        PaymentKind.PrintingRefund -> "Printing refund"
        PaymentKind.LostBook -> "Replacement charge"
        PaymentKind.Other -> "Library service payment"
        PaymentKind.Fine -> "Library fine payment"
        null -> row.description
    }
}

fun transactionStatusLabel(row: PaymentTransaction): String = when {
    row.payment != null -> formatPaymentStatus(row.payment)
    row.meta is TransactionMeta.GcashSubmission -> when (row.status) {
        "Pending" -> "GCash awaiting review"
        "Verified" -> "Verified & recorded"
        "Rejected" -> "Returned for correction"
        else -> row.status
    }
    row.meta is TransactionMeta.MockGcashCheckout -> when (row.status) {
        "ReceiptGenerated" -> "Receipt ready"
        "SentToAdmin" -> "GCash awaiting review"
        "Settled" -> "Paid"
        else -> row.status
    }
    row.meta is TransactionMeta.PrintingRefund -> when (row.status) {
        "Requested" -> "Refund requested"
        "Approved" -> "Refund approved"
        "Completed" -> "Refund completed"
        "Rejected" -> "Refund rejected"
        "Cancelled" -> "Refund cancelled"
        else -> row.status
    }
    row.status == "Issued" -> "Payment received"
    row.status == "Verified" -> "Verified & recorded"
    else -> row.status
}

fun transactionStatusIsSuccess(row: PaymentTransaction): Boolean = row.status in TRANSACTION_SUCCESS_STATUSES

fun transactionFeeNote(row: PaymentTransaction): String =
    if (row.feeCentavos > 0L) "Includes ${formatCentavos(row.feeCentavos)} transaction fee" else "No online transaction fee"

fun transactionsCountLabel(total: Int): String = "$total matching transaction${if (total == 1) "" else "s"}"
