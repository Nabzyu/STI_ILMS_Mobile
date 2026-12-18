package com.example.stismartlib.data.models

/** Payment charge category matching backend `payments.validation.ts` `PaymentKind`. */
enum class PaymentKind(val apiValue: String) {
    Fine("Fine"),
    LostBook("LostBook"),
    Other("Other"),
    Printing("Printing"),
    PrintingRefund("PrintingRefund"),
    ;

    companion object {
        fun fromApi(raw: String?): PaymentKind? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            return entries.firstOrNull { it.apiValue.equals(trimmed, ignoreCase = true) }
        }
    }
}

/** Cache key identifying one payable charge on `FinesScreen` or `PrintingServiceScreen`. */
data class PaymentTargetKey(
    val kind: PaymentKind,
    val targetId: Int,
)

/** Enabled payment method and limits returned in `PaymentOptions.methods`. */
data class PaymentMethod(
    val channelCode: String,
    val displayName: String,
    val minTotalCentavos: Long,
    val maxTotalCentavos: Long,
)

/** Domain representation of a server payment attempt/record. */
data class PaymentRecord(
    val paymentId: String,
    val kind: PaymentKind? = null,
    val targetId: Int = 0,
    val principalCentavos: Long = 0L,
    val feeCentavos: Long = 0L,
    val totalCentavos: Long = 0L,
    val remainingCentavos: Long = 0L,
    val channelCode: String = "GCASH",
    val state: String = "",
    val isSample: Boolean = false,
    val localPreview: Boolean = false,
    val practiceCheckout: Boolean = false,
    val demoWallet: Boolean = false,
    val checkoutUrl: String? = null,
    val cancellationPending: Boolean = false,
    val refundReview: Boolean = false,
    val receiptId: Long? = null,
    val description: String? = null,
    val payerName: String? = null,
    val schoolId: String? = null,
    val createdAt: String? = null,
    val expiresAt: String? = null,
    val reviewCode: String? = null,
    val refundStatus: String? = null,
    val refundedCentavos: Long = 0L,
    val refundableCentavos: Long? = null,
    val refundEligible: Boolean = true,
    val refundRequestAllowed: Boolean = false,
    val refundRequestReason: String? = null,
    val refundRequests: List<RefundRequest> = emptyList(),
    val refunds: List<MoneyOutRecord> = emptyList(),
)

/** A student's refund request; [requestedTotalCentavos] is principal plus fee as the server reported them. */
data class RefundRequest(
    val id: String,
    val reference: String,
    val version: Int,
    val state: String,
    val status: String,
    val createdAt: String?,
    val requestedTotalCentavos: Long,
    val approvedTotalCentavos: Long?,
    val reasonCode: String,
    val reason: String,
    val reviewNote: String?,
)

/** One refund operation recorded against a payment. */
data class MoneyOutRecord(
    val id: String,
    val state: String,
    val principalCentavos: Long,
    val feeCentavos: Long,
    val totalCentavos: Long,
    val decision: String?,
    val reference: String,
    val createdAt: String?,
)

/** Payment availability, limits, and active attempt for a single charge. */
data class PaymentOptions(
    val enabled: Boolean,
    val isSample: Boolean,
    val localPreview: Boolean,
    val demoWalletEnabled: Boolean,
    val paymentAllowed: Boolean,
    val balanceCentavos: Long,
    val methods: List<PaymentMethod>,
    val active: PaymentRecord?,
)

/** Per-row UI state for loaded payment options in `PaymentRepository`. */
data class PaymentOptionsState(
    val options: PaymentOptions? = null,
    val loading: Boolean = false,
    val error: String? = null,
)

/** Summary counters returned by `GET api/v1/user/payments/transactions`. */
data class TransactionSummary(
    val totalRecords: Int = 0,
    val paidCount: Int = 0,
    val paidCentavos: Long = 0L,
    val pendingCount: Int = 0,
    val pendingCentavos: Long = 0L,
    val returnedCount: Int = 0,
)

/** Polymorphic metadata attached to non-gateway `transactions` rows on Dec 7–11 `main`. */
sealed interface TransactionMeta {
    data class GcashSubmission(
        val submissionId: String,
        val reviewStatus: String,
        val reviewNote: String?,
        val gcashReference: String?,
    ) : TransactionMeta

    data class MockGcashCheckout(
        val checkoutId: String,
        val kind: PaymentKind?,
        val targetId: Int?,
        val status: String,
        val gcashReference: String?,
    ) : TransactionMeta

    data class PrintingRefund(
        val refundId: String,
        val requestId: Int?,
        val refundStatus: String,
    ) : TransactionMeta

    data class PrintRequest(
        val requestId: Int?,
        val jobStatus: String?,
        val paymentStatus: String?,
        val preferredMethod: String?,
    ) : TransactionMeta

    data class OpenCharge(
        val chargeKind: PaymentKind?,
        val targetId: Int?,
        val paymentStatus: String?,
    ) : TransactionMeta
}

/** One Transactions row; amounts stay centavos (D-08). [payment] is null for onsite and record-only rows. */
data class PaymentTransaction(
    val id: String,
    val channel: String,
    val kind: PaymentKind?,
    val description: String,
    val reference: String,
    val method: String,
    val status: String,
    val date: String?,
    val amountCentavos: Long,
    val principalCentavos: Long,
    val feeCentavos: Long,
    val receiptId: Long?,
    val payment: PaymentRecord?,
    val receiptDeliveryId: String? = null,
    val receiptSentAt: String? = null,
    val hasStaffProofImage: Boolean = false,
    val meta: TransactionMeta? = null,
)

/** Channel ("all", "Online", "Onsite"), status ("all", "paid", "pending", "other"), and search text. */
data class TransactionFilter(
    val channel: String = "all",
    val search: String = "",
    val status: String = "all",
) {
    val key: String get() = "$channel|$status|$search"
}

/** Server refund quote for one amount; the device never computes fee or total. */
data class RefundQuote(val principalCentavos: Long, val feeCentavos: Long, val totalCentavos: Long)

/** Refund eligibility for one payment; [quote] is null until the server has priced an amount. */
data class RefundOptions(
    val allowed: Boolean,
    val reason: String?,
    val refundableCentavos: Long,
    val quote: RefundQuote?,
)
