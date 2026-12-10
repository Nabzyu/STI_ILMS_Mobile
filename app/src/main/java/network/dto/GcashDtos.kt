package com.example.stismartlib.network.dto

data class GcashReceiverConfigDto(
    val enabled: Boolean? = null,
    val accountName: String? = null,
    val mobileNumber: String? = null,
    val hasQrImage: Boolean? = null,
    val qrUpdatedAt: String? = null,
    val instructions: String? = null,
)

data class GcashSubmissionDto(
    val submissionId: String? = null,
    val kind: String? = null,
    val targetId: Int? = null,
    val description: String? = null,
    val amountPhp: Double? = null,
    val amountCentavos: Long? = null,
    val gcashReference: String? = null,
    val senderMobile: String? = null,
    val reviewStatus: String? = null,
    val reviewedByName: String? = null,
    val reviewedAt: String? = null,
    val reviewNote: String? = null,
    val version: Int? = null,
    val receiptId: Long? = null,
    val receiptNumber: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

data class MockGcashCheckoutDto(
    val checkoutId: String? = null,
    val direction: String? = null,
    val kind: String? = null,
    val targetId: Int? = null,
    val gcashReference: String? = null,
    val amountPhp: Double? = null,
    val amountCentavos: Long? = null,
    val senderMaskedMobile: String? = null,
    val recipientLabel: String? = null,
    val status: String? = null,
    val submissionId: String? = null,
    val receiptId: Long? = null,
    val createdAt: String? = null,
    val sentAt: String? = null,
)

/** Response data for `GET api/v1/user/payments/gcash-options`. Intentionally omits `mockDemoAccounts` PIN hints. */
data class GcashOptionsDto(
    val kind: String? = null,
    val targetId: Int? = null,
    val description: String? = null,
    val assessedCentavos: Long? = null,
    val paidCentavos: Long? = null,
    val remainingCentavos: Long? = null,
    val feeCentavos: Long? = null,
    val paymentAllowed: Boolean? = null,
    val blockedReason: String? = null,
    val activeSubmission: GcashSubmissionDto? = null,
    val receiver: GcashReceiverConfigDto? = null,
    val checkoutMode: String? = null,
    val mockAutoVerify: Boolean? = null,
    val pendingMockCheckout: MockGcashCheckoutDto? = null,
)

data class GcashReferenceCheckRequest(val gcashReference: String)

data class GcashReferenceCheckDto(
    val valid: Boolean? = null,
    val reference: String? = null,
    val available: Boolean? = null,
    val status: String? = null,
    val message: String? = null,
)

/** Request body for `POST api/v1/user/payments/mock-gcash/pay`. PIN is sent in-memory only and never persisted. */
data class MockGcashPayRequest(
    val kind: String,
    val targetId: Int,
    val mobileNumber: String,
    val pin: String,
    val requestKey: String,
)

data class MockGcashSendResultDto(
    val checkout: MockGcashCheckoutDto? = null,
    val submissionId: String? = null,
)

data class ReceiptDeliveryDto(
    val deliveryId: String? = null,
    val receiptKind: String? = null,
    val receiptId: String? = null,
    val sentByName: String? = null,
    val deliveryChannel: String? = null,
    val emailStatus: String? = null,
    val messageNote: String? = null,
    val hasStaffProofImage: Boolean? = null,
    val recordNumber: String? = null,
    val amountPhp: Double? = null,
    val paymentMethod: String? = null,
    val gcashReference: String? = null,
    val sentAt: String? = null,
)
