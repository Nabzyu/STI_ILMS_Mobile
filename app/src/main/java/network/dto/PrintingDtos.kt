package com.example.stismartlib.network.dto

import com.google.gson.annotations.SerializedName

data class PrintServiceStatusDto(
    @SerializedName(value = "accepting_requests", alternate = ["acceptingRequests"])
    val acceptingRequests: Any? = null,
    @SerializedName(value = "unavailable_reason", alternate = ["unavailableReason"])
    val unavailableReason: String? = null,
    @SerializedName(value = "docx_auto_count_available", alternate = ["docxAutoCountAvailable"])
    val docxAutoCountAvailable: Boolean? = null,
) {
    fun isAccepting(): Boolean = isTruthy(acceptingRequests)
}

/** The server sends flags as booleans, 0/1 or "true"/"1". */
internal fun isTruthy(value: Any?): Boolean = when (value) {
    is Boolean -> value
    is Number -> value.toInt() != 0
    is String -> value.equals("true", ignoreCase = true) || value == "1"
    else -> false
}

data class PrintQuoteDto(
    @SerializedName(value = "page_count", alternate = ["pageCount"])
    val pageCount: Int? = null,
    @SerializedName(value = "total_sheets", alternate = ["totalSheets"])
    val totalSheets: Int? = null,
    @SerializedName(value = "calculated_cost", alternate = ["calculatedCost"])
    val calculatedCost: Double? = null,
    @SerializedName(value = "document_sha256", alternate = ["documentSha256"])
    val documentSha256: String? = null,
    @SerializedName(value = "printable_file_name", alternate = ["printableFileName"])
    val printableFileName: String? = null,
    // Strings so the submit echoes the server's values exactly, whether it sent numbers or text.
    @SerializedName(value = "analysis_id", alternate = ["analysisId"])
    val analysisId: String? = null,
    @SerializedName(value = "settings_version", alternate = ["settingsVersion"])
    val settingsVersion: String? = null,
    @SerializedName(value = "paper_brand_stock_id", alternate = ["paperBrandStockId"])
    val paperBrandStockId: String? = null,
    val pricing: PrintQuotePricingDto? = null,
    @SerializedName(value = "needs_review", alternate = ["needsReview"])
    val needsReview: Any? = null,
    val pages: List<PageFindingDto>? = null,
)

/** The web `PrintBill`; also the shape of a request's `pricing_snapshot`. */
data class PrintQuotePricingDto(
    val monoRate: String? = null,
    val colorRate: String? = null,
    val monoPages: Int? = null,
    val colorPages: Int? = null,
    val images: List<Int>? = null,
    val pageCount: Int? = null,
    val coloredPages: List<Int>? = null,
    val baseCentavos: Long? = null,
    val imageCentavos: Long? = null,
    val totalCentavos: Long? = null,
    val copies: Int? = null,
)

data class PageFindingDto(
    val page: Int? = null,
    val hasImage: Boolean? = null,
    val hasGraphics: Boolean? = null,
    val hasColor: Boolean? = null,
)

/** One row of the server's printing price list: a paper size and print type with its page rate. */
data class PrintPricingDto(
    @SerializedName(value = "paper_size", alternate = ["paperSize"])
    val paperSize: String? = null,
    @SerializedName(value = "print_type", alternate = ["printType"])
    val printType: String? = null,
    @SerializedName(value = "price_per_page", alternate = ["pricePerPage"])
    val pricePerPage: Double? = null,
)

data class PrintReceiptDto(
    @SerializedName(value = "print_receipt_id", alternate = ["printReceiptId"])
    val printReceiptId: Int? = null,
    @SerializedName(value = "request_id", alternate = ["requestId"])
    val requestId: Int? = null,
    @SerializedName(value = "receipt_number", alternate = ["receiptNumber"])
    val receiptNumber: String? = null,
    @SerializedName(value = "verification_code", alternate = ["verificationCode"])
    val verificationCode: String? = null,
    @SerializedName(value = "receipt_status", alternate = ["receiptStatus"])
    val receiptStatus: String? = null,
    @SerializedName(value = "student_name", alternate = ["studentName"])
    val studentName: String? = null,
    @SerializedName(value = "school_id", alternate = ["schoolId"])
    val schoolId: String? = null,
    @SerializedName(value = "file_name", alternate = ["fileName"])
    val fileName: String? = null,
    @SerializedName(value = "page_count", alternate = ["pageCount"])
    val pageCount: Int? = null,
    @SerializedName(value = "number_of_copies", alternate = ["numberOfCopies"])
    val numberOfCopies: Int? = null,
    @SerializedName(value = "total_sheets", alternate = ["totalSheets"])
    val totalSheets: Int? = null,
    @SerializedName(value = "print_type", alternate = ["printType"])
    val printType: String? = null,
    @SerializedName(value = "paper_size", alternate = ["paperSize"])
    val paperSize: String? = null,
    @SerializedName(value = "amount_received", alternate = ["amountReceived"])
    val amountReceived: Double? = null,
    @SerializedName(value = "payment_method", alternate = ["paymentMethod"])
    val paymentMethod: String? = null,
    @SerializedName(value = "received_by", alternate = ["receivedBy"])
    val receivedBy: String? = null,
    @SerializedName(value = "received_at", alternate = ["receivedAt"])
    val receivedAt: String? = null,
)

data class PrintRequestDto(
    @SerializedName(value = "request_id", alternate = ["requestId"])
    val requestId: Int? = null,
    @SerializedName(value = "file_name", alternate = ["fileName"])
    val fileName: String? = null,
    @SerializedName(value = "number_of_copies", alternate = ["numberOfCopies"])
    val numberOfCopies: Int? = null,
    @SerializedName(value = "print_type", alternate = ["printType"])
    val printType: String? = null,
    @SerializedName(value = "paper_size", alternate = ["paperSize"])
    val paperSize: String? = null,
    @SerializedName(value = "page_count", alternate = ["pageCount"])
    val pageCount: Int? = null,
    @SerializedName(value = "calculated_cost", alternate = ["calculatedCost"])
    val calculatedCost: Double? = null,
    @SerializedName(value = "payment_status", alternate = ["paymentStatus"])
    val paymentStatus: String? = null,
    @SerializedName(value = "job_status", alternate = ["jobStatus"])
    val jobStatus: String? = null,
    @SerializedName(value = "created_at", alternate = ["createdAt"])
    val createdAt: String? = null,
    @SerializedName(value = "row_version", alternate = ["rowVersion"])
    val rowVersion: Int? = null,
    @SerializedName(value = "pricing_review_state", alternate = ["pricingReviewState"])
    val pricingReviewState: String? = null,
    @SerializedName(value = "service_kind", alternate = ["serviceKind"])
    val serviceKind: String? = null,
    @SerializedName(value = "output_mode", alternate = ["outputMode"])
    val outputMode: String? = null,
    @SerializedName(value = "pricing_snapshot", alternate = ["pricingSnapshot"])
    val pricingSnapshot: PrintQuotePricingDto? = null,
    @SerializedName(value = "page_findings", alternate = ["pageFindings"])
    val pageFindings: List<PageFindingDto>? = null,
    @SerializedName(value = "amount_paid", alternate = ["amountPaid"])
    val amountPaid: Double? = null,
    val balance: Double? = null,
    @SerializedName(value = "preferred_payment_method", alternate = ["preferredPaymentMethod"])
    val preferredPaymentMethod: String? = null,
    @SerializedName(value = "pending_gcash_submission_id", alternate = ["pendingGcashSubmissionId"])
    val pendingGcashSubmissionId: String? = null,
    @SerializedName(value = "open_refund_id", alternate = ["openRefundId"])
    val openRefundId: String? = null,
    @SerializedName(value = "open_refund_status", alternate = ["openRefundStatus"])
    val openRefundStatus: String? = null,
    @SerializedName(value = "latest_refund_id", alternate = ["latestRefundId"])
    val latestRefundId: String? = null,
    @SerializedName(value = "latest_refund_status", alternate = ["latestRefundStatus"])
    val latestRefundStatus: String? = null,
    @SerializedName(value = "latest_refund_number", alternate = ["latestRefundNumber"])
    val latestRefundNumber: String? = null,
    @SerializedName(value = "latest_refund_method", alternate = ["latestRefundMethod"])
    val latestRefundMethod: String? = null,
    @SerializedName(value = "latest_refund_has_proof", alternate = ["latestRefundHasProof"])
    val latestRefundHasProof: Boolean? = null,
    @SerializedName(value = "refunded_amount", alternate = ["refundedAmount"])
    val refundedAmount: Double? = null,
    // The server sends this one in camelCase.
    @SerializedName(value = "localPaymentId", alternate = ["local_payment_id"])
    val localPaymentId: String? = null,
    @SerializedName(value = "print_receipt_id", alternate = ["printReceiptId"])
    val printReceiptId: Int? = null,
    @SerializedName(value = "receipt_number", alternate = ["receiptNumber"])
    val receiptNumber: String? = null,
    @SerializedName(value = "documents_expired_at", alternate = ["documentsExpiredAt"])
    val documentsExpiredAt: String? = null,
)

/** Non-null members only: Gson omits null members but always writes these, so the body has exactly these keys. */
data class AcceptPriceBody(val version: Int, val amount: String)

/** Request body for `POST api/v1/printing/requests/{requestId}/refund-request`. */
data class PrintingRefundRequestBody(
    val refundMethod: String,
    val reason: String,
    val recipientGcashName: String? = null,
    val recipientGcashMobile: String? = null,
    val requestKey: String,
)

/** Response data for printing refund request/cancel endpoints (`main` migration 093). */
data class PrintingRefundDto(
    val refundId: String? = null,
    val refundNumber: String? = null,
    val requestId: Int? = null,
    val refundMethod: String? = null,
    val refundAmountPhp: Double? = null,
    val reason: String? = null,
    val recipientGcashName: String? = null,
    val recipientGcashMobileMasked: String? = null,
    val refundStatus: String? = null,
    val reviewNote: String? = null,
    val completionNote: String? = null,
    val gcashRefundReference: String? = null,
    val hasProofImage: Boolean? = null,
    val version: Int? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)
