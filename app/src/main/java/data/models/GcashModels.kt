package com.example.stismartlib.data.models

/** Checkout mode configured on `gcash_payment_settings` (`main` migration 094). */
enum class GcashCheckoutMode(val apiValue: String) {
    MockWallet("MockWallet"),
    ManualReceipt("ManualReceipt"),
    Both("Both"),
    ;

    companion object {
        fun fromApi(raw: String?): GcashCheckoutMode =
            entries.firstOrNull { it.apiValue.equals(raw?.trim(), ignoreCase = true) } ?: Both
    }
}

/** Library GCash receiving account details returned inside `GcashOptions`. */
data class GcashReceiverConfig(
    val enabled: Boolean = false,
    val accountName: String = "STI College Ormoc Library",
    val mobileNumber: String? = null,
    val hasQrImage: Boolean = false,
    val qrUpdatedAt: String? = null,
    val instructions: String? = null,
)

/** One borrower GCash receipt submission (`gcash_payment_submissions`). */
data class GcashSubmission(
    val submissionId: String,
    val kind: PaymentKind?,
    val targetId: Int,
    val description: String,
    val amountPhp: Double,
    val amountCentavos: Long,
    val gcashReference: String,
    val senderMobile: String?,
    val reviewStatus: String,
    val reviewedByName: String?,
    val reviewedAt: String?,
    val reviewNote: String?,
    val version: Int,
    val receiptId: Long?,
    val receiptNumber: String?,
    val createdAt: String?,
    val updatedAt: String?,
)

/** One two-way practice/mock GCash checkout (`mock_gcash_checkouts`). */
data class MockGcashCheckout(
    val checkoutId: String,
    val direction: String,
    val kind: PaymentKind?,
    val targetId: Int?,
    val gcashReference: String,
    val amountPhp: Double,
    val amountCentavos: Long,
    val senderMaskedMobile: String,
    val recipientLabel: String,
    val status: String,
    val submissionId: String?,
    val receiptId: Long?,
    val createdAt: String?,
    val sentAt: String?,
)

/** Authoritative bill balance, receiver config, and active submission from `GET api/v1/user/payments/gcash-options`. */
data class GcashOptions(
    val kind: PaymentKind,
    val targetId: Int,
    val description: String,
    val assessedCentavos: Long,
    val paidCentavos: Long,
    val remainingCentavos: Long,
    val feeCentavos: Long,
    val paymentAllowed: Boolean,
    val blockedReason: String?,
    val activeSubmission: GcashSubmission?,
    val receiver: GcashReceiverConfig,
    val checkoutMode: GcashCheckoutMode = GcashCheckoutMode.Both,
    val mockAutoVerify: Boolean = false,
    val pendingMockCheckout: MockGcashCheckout? = null,
)

/** Per-row UI state for loaded GCash options in `PaymentRepository`. */
data class GcashOptionsState(
    val options: GcashOptions? = null,
    val loading: Boolean = false,
    val error: String? = null,
)

/** Duplicate-reference preflight result from `POST api/v1/user/payments/gcash-reference-check`. */
data class GcashReferenceCheck(
    val valid: Boolean,
    val reference: String,
    val available: Boolean,
    val status: String,
    val message: String,
)

/** Admin/staff-sent payment or refund proof receipt (`payment_receipt_deliveries`). */
data class ReceiptDelivery(
    val deliveryId: String,
    val receiptKind: String,
    val receiptId: String,
    val sentByName: String?,
    val deliveryChannel: String,
    val emailStatus: String,
    val messageNote: String?,
    val hasStaffProofImage: Boolean,
    val recordNumber: String?,
    val amountPhp: Double?,
    val paymentMethod: String?,
    val gcashReference: String?,
    val sentAt: String?,
)
