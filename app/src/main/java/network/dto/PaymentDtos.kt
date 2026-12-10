package com.example.stismartlib.network.dto

import com.google.gson.JsonElement

/** Payment method advertised by `GET api/v1/user/payments/options`. */
data class PaymentMethodDto(
    val channelCode: String? = null,
    val displayName: String? = null,
    val minTotalCentavos: Long? = null,
    val maxTotalCentavos: Long? = null,
)

/** Payment record returned by `/user/payments/{quote,checkout,:id,:id/check,:id/resume,:id/cancel}` and `options.active`. */
data class PaymentDto(
    val paymentId: String? = null,
    val kind: String? = null,
    val targetId: Int? = null,
    val principalCentavos: Long? = null,
    val feeCentavos: Long? = null,
    val totalCentavos: Long? = null,
    val remainingCentavos: Long? = null,
    val channelCode: String? = null,
    val state: String? = null,
    val isSample: Boolean? = null,
    val localPreview: Boolean? = null,
    val practiceCheckout: Boolean? = null,
    val demoWallet: Boolean? = null,
    val checkoutUrl: String? = null,
    val cancellationPending: Boolean? = null,
    val refundReview: Boolean? = null,
    val receiptId: Long? = null,
    val description: String? = null,
    val payerName: String? = null,
    val schoolId: String? = null,
    val createdAt: String? = null,
    val expiresAt: String? = null,
    val reviewCode: String? = null,
    val refundStatus: String? = null,
    val refundedCentavos: Long? = null,
    val refundableCentavos: Long? = null,
    val refundEligible: Boolean? = null,
    val refundRequestAllowed: Boolean? = null,
    val refundRequestReason: String? = null,
    val refundRequests: List<RefundRequestDto>? = null,
    val refunds: List<MoneyOutRecordDto>? = null,
)

/**
 * Response data for `GET api/v1/user/payments/options`.
 * Intentionally omits `demoAccounts` (D-01 / PAY-02) so wallet credentials are never parsed or surfaced.
 */
data class PaymentOptionsDto(
    val enabled: Boolean? = null,
    val isSample: Boolean? = null,
    val localPreview: Boolean? = null,
    val demoWalletEnabled: Boolean? = null,
    val paymentAllowed: Boolean? = null,
    val balanceCentavos: Long? = null,
    val methods: List<PaymentMethodDto>? = null,
    val active: PaymentDto? = null,
)

/**
 * Request body for `POST api/v1/user/payments/quote`.
 * Matches `payments.validation.ts` exact 4 allowed keys; default Gson omits `amount` when `null`
 * so full-balance quotes never send `"amount": null`.
 */
data class PaymentQuoteRequest(
    val kind: String,
    val targetId: Int,
    val channelCode: String = "GCASH",
    val amount: String? = null,
)

/** Request body for `POST api/v1/user/payments/checkout` (exact 2 allowed keys). */
data class PaymentCheckoutRequest(
    val quoteId: String,
    val requestKey: String,
)

/** Response data for `POST api/v1/user/payments/sync`. */
data class PaymentSyncDto(
    val checked: Int? = null,
    val failed: Int? = null,
)

/** Summary counters returned by `GET api/v1/user/payments/transactions`. */
data class TransactionSummaryDto(
    val totalRecords: Int? = null,
    val paidCount: Int? = null,
    val paidCentavos: Long? = null,
    val pendingCount: Int? = null,
    val pendingCentavos: Long? = null,
    val returnedCount: Int? = null,
)

/**
 * One row of `GET api/v1/user/payments/transactions` (online, onsite, GCash submission, mock checkout, refund, open charge).
 * [payment] stays [JsonElement] so Gson accepts JSON `null` (`JsonNull`) as well as either a legacy `PaymentDto` or
 * polymorphic metadata objects returned on `main`.
 */
data class TransactionDto(
    val id: String? = null,
    val channel: String? = null,
    val kind: String? = null,
    val description: String? = null,
    val reference: String? = null,
    val method: String? = null,
    val status: String? = null,
    val date: String? = null,
    val amountCentavos: Long? = null,
    val principalCentavos: Long? = null,
    val feeCentavos: Long? = null,
    val receiptId: Long? = null,
    val receiptDeliveryId: String? = null,
    val receiptSentAt: String? = null,
    val hasStaffProofImage: Boolean? = null,
    val payment: JsonElement? = null,
)

data class TransactionsPaginationDto(
    val page: Int? = null,
    val limit: Int? = null,
    val total: Int? = null,
)

/** Response data for `GET api/v1/user/payments/transactions`. */
data class TransactionsPageDto(
    val items: List<TransactionDto>? = null,
    val summary: TransactionSummaryDto? = null,
    val pagination: TransactionsPaginationDto? = null,
)

/** Server-computed refund quote; the device never derives fee or total. */
data class RefundQuoteDto(
    val principalCentavos: Long? = null,
    val feeCentavos: Long? = null,
    val totalCentavos: Long? = null,
)

/** Response data for `GET api/v1/user/payments/{paymentId}/refund-options`. */
data class RefundRequestOptionsDto(
    val refundRequestAllowed: Boolean? = null,
    val refundRequestReason: String? = null,
    val refundableCentavos: Long? = null,
    val principalCentavos: Long? = null,
    val feeCentavos: Long? = null,
    val quote: RefundQuoteDto? = null,
)

/** One student refund request on a payment (`refundRequests`) and the reply of create and withdraw. */
data class RefundRequestDto(
    val id: String? = null,
    val paymentId: String? = null,
    val reference: String? = null,
    val version: Int? = null,
    val state: String? = null,
    val status: String? = null,
    val createdAt: String? = null,
    val requestedPrincipalCentavos: Long? = null,
    val requestedFeeCentavos: Long? = null,
    val approvedTotalCentavos: Long? = null,
    val reasonCode: String? = null,
    val reason: String? = null,
    val reviewNote: String? = null,
)

/** One refund (money-out) operation on a payment (`refunds`). */
data class MoneyOutRecordDto(
    val id: String? = null,
    val state: String? = null,
    val principalCentavos: Long? = null,
    val feeCentavos: Long? = null,
    val totalCentavos: Long? = null,
    val decision: String? = null,
    val reference: String? = null,
    val createdAt: String? = null,
)

/**
 * Request body for `POST api/v1/user/payments/{paymentId}/refund-requests`. The server accepts exactly these
 * five keys; no nullable members, so Gson always emits all of them and nothing else.
 */
data class RefundRequestBody(
    val amount: String,
    val reasonCode: String,
    val reason: String,
    val requestKey: String,
    val expectedTotalCentavos: Long,
)

/** Request body for `POST api/v1/user/payments/refund-requests/{requestId}/withdraw` (exactly one key). */
data class WithdrawRefundBody(val version: Int)
