package com.example.stismartlib.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.stismartlib.data.models.PageFinding
import com.example.stismartlib.data.models.PrintBill
import com.example.stismartlib.data.models.PrintPaperOption
import com.example.stismartlib.data.models.PrintQuote
import com.example.stismartlib.data.models.PrintReceipt
import com.example.stismartlib.data.models.PrintRequest
import com.example.stismartlib.data.models.PrintStatus
import com.example.stismartlib.data.models.PrintingRefund
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.network.dto.AcceptPriceBody
import com.example.stismartlib.network.dto.PageFindingDto
import com.example.stismartlib.network.dto.PrintPricingDto
import com.example.stismartlib.network.dto.PrintQuoteDto
import com.example.stismartlib.network.dto.PrintQuotePricingDto
import com.example.stismartlib.network.dto.PrintReceiptDto
import com.example.stismartlib.network.dto.PrintRequestDto
import com.example.stismartlib.network.dto.PrintingRefundDto
import com.example.stismartlib.network.dto.PrintingRefundRequestBody
import com.example.stismartlib.network.dto.isTruthy
import com.example.stismartlib.ui.feedback.sanitizeApiMessage
import java.math.BigDecimal
import java.util.UUID
import com.example.stismartlib.ui.feedback.userFacingMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody

private const val MAX_PRINT_DOCUMENT_BYTES = 4 * 1024 * 1024
internal const val MAX_PRINT_COPIES = 100
internal const val PRINT_SERVICE_KIND = "Print"
internal const val PHOTOCOPY_SERVICE_KIND = "Photocopy"
internal const val MAX_PHOTOCOPY_PAGES = 500
internal const val PRINT_REVIEW_REQUIRED = "PRINT_REVIEW_REQUIRED"

/** Like the web form: a paper size is offered only when it has both a Monochrome and a Colored rate. */
internal fun paperOptionsFrom(rows: List<PrintPricingDto>): List<PrintPaperOption> {
    fun rate(paper: String, type: String) =
        rows.firstOrNull { it.paperSize == paper && it.printType == type }?.pricePerPage
    return rows.filter { it.printType == "Monochrome" }
        .mapNotNull { it.paperSize?.takeIf(String::isNotBlank) }
        .distinct()
        .mapNotNull { paper ->
            val mono = rate(paper, "Monochrome") ?: return@mapNotNull null
            val color = rate(paper, "Colored") ?: return@mapNotNull null
            PrintPaperOption(paper, mono, color)
        }
}

/** The submit fields the deployed web form sends, in its order. */
internal fun printSubmitFields(
    copies: Int,
    printType: String,
    paperSize: String,
    quote: PrintQuote,
    notes: String,
    preferredPaymentMethod: String = "Online",
    serviceKind: String = PRINT_SERVICE_KIND,
): Map<String, String> = linkedMapOf(
    "service_kind" to serviceKind,
    "number_of_copies" to copies.toString(),
    "print_type" to printType,
    "paper_size" to paperSize,
    "page_count" to quote.pageCount.toString(),
    "analysis_id" to quote.analysisId,
    "document_sha256" to quote.documentSha256,
    "settings_version" to quote.settingsVersion,
    "request_key" to quote.requestKey,
    // JavaScript's String(2) is "2", not "2.0"; keep the server's number form.
    "quoted_cost" to BigDecimal(quote.calculatedCost.toString()).stripTrailingZeros().toPlainString(),
    "paper_brand_stock_id" to quote.paperBrandStockId,
    "quoted_mono_rate" to quote.monoRate,
    "quoted_color_rate" to quote.colorRate,
    "optional_notes" to notes.trim(),
    "payment_method" to normalizePreferredPaymentMethod(preferredPaymentMethod),
)

/** The signed-in account's print requests, receipts and the print service status. */
class PrintingRepository(private val auth: AuthSessionRepository) {
    val printHistory = mutableStateListOf<PrintRequest>()
    var printHistoryError by mutableStateOf<String?>(null)
        private set
    val printReceipts = mutableStateListOf<PrintReceipt>()
    val printPaperOptions = mutableStateListOf<PrintPaperOption>()

    var printServiceAccepting by mutableStateOf(true)
        private set
    var printUnavailableReason by mutableStateOf<String?>(null)
        private set
    var printDocxAutoCountAvailable by mutableStateOf(true)
        private set
    var isPrintSubmitting by mutableStateOf(false)
        private set
    var printActionError by mutableStateOf<String?>(null)
        private set

    suspend fun loadPrintServiceStatus() = withContext(Dispatchers.IO) {
        val status = ApiClient.unwrap(ApiClient.api.printServiceStatus())
        printServiceAccepting = status.isAccepting()
        printUnavailableReason = status.unavailableReason
        printDocxAutoCountAvailable = status.docxAutoCountAvailable != false
    }

    suspend fun loadPrintHistory() = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = { ApiClient.unwrap(ApiClient.api.printRequests()).map { it.toPrintRequest() } },
            setError = { printHistoryError = it },
            fallback = "Your print requests could not be loaded.",
        ) { rows ->
            printHistory.replaceAllAtomically(rows)
        }
    }

    suspend fun loadPrintReceipts() = withContext(Dispatchers.IO) {
        auth.tracked(fetch = { ApiClient.unwrap(ApiClient.api.printReceipts()).map { it.toPrintReceipt() } }) { rows ->
            printReceipts.clear()
            printReceipts.addAll(rows)
        }
    }

    suspend fun loadPrintReceiptPdf(receiptId: String): ByteArray = withContext(Dispatchers.IO) {
        val id = receiptId.toIntOrNull()
            ?: throw ApiException("This receipt could not be downloaded.")
        try {
            downloadPdf { ApiClient.api.printReceiptPdf(id) }
        } catch (error: ApiException) {
            printActionError = userFacingMessage(error, "Unable to download the receipt.")
            throw error
        }
    }

    suspend fun loadPrintInvoicePdf(requestId: String): ByteArray = withContext(Dispatchers.IO) {
        val id = requestId.toIntOrNull()
            ?: throw ApiException("This invoice could not be downloaded.")
        downloadPdf { ApiClient.api.printInvoicePdf(id) }
    }

    /** Paper sizes and rates come from the server's printing settings, as on the web form. */
    suspend fun loadPrintPricing() = withContext(Dispatchers.IO) {
        val rows = ApiClient.unwrap(ApiClient.api.printPricing())
        printPaperOptions.clear()
        printPaperOptions.addAll(paperOptionsFrom(rows))
    }

    /**
     * Quotes a Print job. Pass [cachedAnalysisId] from an earlier quote of the same file and paper
     * size to skip re-uploading the document.
     */
    suspend fun quotePrint(
        fileBytes: ByteArray,
        fileName: String,
        mimeType: String,
        copies: Int,
        printType: String,
        paperSize: String,
        cachedAnalysisId: String? = null,
    ): PrintQuote = withContext(Dispatchers.IO) {
        if (fileBytes.size > MAX_PRINT_DOCUMENT_BYTES) {
            throw ApiException("The document must not exceed 4 MB.")
        }
        if (copies !in 1..MAX_PRINT_COPIES) {
            throw ApiException("Enter a whole number from 1 to 100 copies.")
        }
        val analysisId = cachedAnalysisId?.takeIf { it.isNotBlank() }
        val quote = ApiClient.unwrap(
            ApiClient.api.quotePrint(
                document = if (analysisId == null) fileBytes.toDocumentPart(fileName, mimeType) else null,
                analysisId = analysisId?.toFormBody(),
                serviceKind = PRINT_SERVICE_KIND.toFormBody(),
                numberOfCopies = copies.toFormBody(),
                printType = printType.toFormBody(),
                paperSize = paperSize.toFormBody(),
                // The web form always sends its "original pages" field; Print quotes ignore it.
                pageCount = 1.toFormBody(),
            ),
        )
        quote.toPrintQuote(copies)
    }

    /** Quotes a Photocopy job, as the web form does: no document, the patron's count of original pages. */
    suspend fun quotePhotocopy(
        originalPages: Int,
        copies: Int,
        printType: String,
        paperSize: String,
    ): PrintQuote = withContext(Dispatchers.IO) {
        if (originalPages !in 1..MAX_PHOTOCOPY_PAGES) throw ApiException("Enter between 1 and 500 pages.")
        if (copies !in 1..MAX_PRINT_COPIES) throw ApiException("Enter a whole number from 1 to 100 copies.")
        ApiClient.unwrap(
            ApiClient.api.quotePrint(
                document = null,
                analysisId = null,
                serviceKind = PHOTOCOPY_SERVICE_KIND.toFormBody(),
                numberOfCopies = copies.toFormBody(),
                printType = printType.toFormBody(),
                paperSize = paperSize.toFormBody(),
                pageCount = originalPages.toFormBody(),
            ),
        ).toPrintQuote(copies)
    }

    private fun PrintQuoteDto.toPrintQuote(copies: Int): PrintQuote {
        val quote = this
        val pageCount = quote.pageCount ?: throw ApiException("Unable to read the document page count.")
        return PrintQuote(
            pageCount = pageCount,
            totalSheets = quote.totalSheets ?: (pageCount * copies),
            calculatedCost = quote.calculatedCost ?: 0.0,
            documentSha256 = quote.documentSha256.orEmpty(),
            printableFileName = quote.printableFileName,
            analysisId = quote.analysisId.orEmpty(),
            settingsVersion = quote.settingsVersion.orEmpty(),
            paperBrandStockId = quote.paperBrandStockId?.takeIf { it.isNotBlank() } ?: "0",
            monoRate = quote.pricing?.monoRate.orEmpty(),
            colorRate = quote.pricing?.colorRate.orEmpty(),
            needsReview = isTruthy(quote.needsReview),
            requestKey = UUID.randomUUID().toString(),
            pricing = quote.pricing?.toPrintBill(),
            pages = quote.pages.orEmpty().mapNotNull { it.toPageFinding() },
        )
    }

    suspend fun submitPrint(
        copies: Int,
        printType: String,
        paperSize: String,
        quote: PrintQuote,
        notes: String,
        preferredPaymentMethod: String = "Online",
        serviceKind: String = PRINT_SERVICE_KIND,
    ) = withContext(Dispatchers.IO) {
        isPrintSubmitting = true
        printActionError = null
        try {
            if (!printServiceAccepting) {
                throw ApiException(
                    printUnavailableReason?.takeIf { it.isNotBlank() }
                        ?: "The printing service is not accepting requests right now.",
                )
            }
            ApiClient.unwrap(
                ApiClient.api.submitPrintRequest(
                    printSubmitFields(copies, printType, paperSize, quote, notes, preferredPaymentMethod, serviceKind)
                        .mapValues { (_, value) -> value.toFormBody() },
                ),
            )
            reloadAfterWrite { loadPrintHistory() }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            printActionError = userFacingMessage(error, "Unable to submit the print request.")
            throw error
        } finally {
            isPrintSubmitting = false
        }
    }

    suspend fun cancelPrint(requestId: String) = withContext(Dispatchers.IO) {
        printActionError = null
        val id = requestId.toIntOrNull()
            ?: throw ApiException("This print request could not be cancelled.")
        try {
            ApiClient.unwrap(ApiClient.api.cancelPrintRequest(id))
            reloadAfterWrite { loadPrintHistory() }
        } catch (error: ApiException) {
            printActionError = userFacingMessage(error, "Unable to cancel the print request.")
            throw error
        }
    }

    /** Confirm final price (D-03): version and amount come from the server row; reloads even when refused, like the web. */
    suspend fun acceptPrice(request: PrintRequest) = withContext(Dispatchers.IO) {
        val (id, version) = writeTarget(request, request.rowVersion)
        try {
            ApiClient.unwrap(
                ApiClient.api.acceptPrintPrice(id, AcceptPriceBody(version, acceptPriceAmountParam(request))),
            )
        } finally {
            reloadAfterWrite { loadPrintHistory() }
        }
    }

    /** Submits a record-only printing refund request (`POST api/v1/printing/requests/{id}/refund-request`). */
    suspend fun requestPrintingRefund(
        requestId: String,
        refundMethod: String,
        reason: String,
        recipientGcashName: String? = null,
        recipientGcashMobile: String? = null,
        requestKey: String,
    ): PrintingRefund = withContext(Dispatchers.IO) {
        if (!auth.session.isAuthenticated) throw ApiException("Sign-in is required.", httpStatus = 401)
        val id = requestId.toIntOrNull()?.takeIf { it > 0 }
            ?: throw ApiException("This print request is unavailable.")
        if (!isValidPaymentUuid(requestKey)) throw ApiException("Refresh and try requesting your refund again.")
        val normalizedMethod = refundMethod.trim()
        val cleanName = recipientGcashName?.trim().orEmpty()
        val cleanMobile = normalizePhMobile(recipientGcashMobile.orEmpty())
        validatePrintingRefundInput(normalizedMethod, reason, cleanName, cleanMobile)?.let { throw ApiException(it) }
        val body = PrintingRefundRequestBody(
            refundMethod = normalizedMethod,
            reason = reason.trim(),
            recipientGcashName = if (normalizedMethod == "GCash") cleanName else null,
            recipientGcashMobile = if (normalizedMethod == "GCash") cleanMobile else null,
            requestKey = requestKey,
        )
        val saved = ApiClient.unwrap(ApiClient.api.requestPrintingRefund(id, body)).toPrintingRefund()
        reloadAfterWrite { loadPrintHistory() }
        saved
    }

    /** Cancels a borrower's open printing refund request while Requested (`POST api/v1/printing/refunds/{refundId}/cancel`). */
    suspend fun cancelPrintingRefund(refundId: String): PrintingRefund = withContext(Dispatchers.IO) {
        if (!auth.session.isAuthenticated) throw ApiException("Sign-in is required.", httpStatus = 401)
        if (!isValidPaymentUuid(refundId)) throw ApiException("Choose a valid refund request.")
        val cancelled = ApiClient.unwrap(ApiClient.api.cancelPrintingRefund(refundId)).toPrintingRefund()
        reloadAfterWrite { loadPrintHistory() }
        cancelled
    }

    suspend fun loadPrintingRefundPdf(refundId: String): ByteArray = withContext(Dispatchers.IO) {
        if (!auth.session.isAuthenticated) throw ApiException("Sign-in is required.", httpStatus = 401)
        if (!isValidPaymentUuid(refundId)) throw ApiException("Choose a valid refund record.")
        downloadPdf { ApiClient.api.printingRefundPdf(refundId, download = 1) }
    }

    suspend fun loadPrintingRefundProofPng(refundId: String): ByteArray = withContext(Dispatchers.IO) {
        if (!auth.session.isAuthenticated) throw ApiException("Sign-in is required.", httpStatus = 401)
        if (!isValidPaymentUuid(refundId)) throw ApiException("Choose a valid refund record.")
        downloadBinaryImage("Could not download the GCash refund proof image.") {
            ApiClient.api.printingRefundProofImage(refundId, download = 1)
        }
    }

    /** Fails before any HTTP call when signed out or when the row lacks the id or version the write needs (D-00a, D-00b). */
    private fun writeTarget(request: PrintRequest, version: Int?): Pair<Int, Int> {
        if (!auth.session.isAuthenticated) throw ApiException("Sign-in is required.", httpStatus = 401)
        val id = request.id.toIntOrNull()
        if (id == null || version == null) {
            throw ApiException("This print request changed. Refresh and try again.")
        }
        return id to version
    }

    /** Moved out of the facade's sign-out reset; the facade calls this from clearFeatureData(). */
    internal fun clear() {
        printHistory.clear()
        printHistoryError = null
        printReceipts.clear()
        printPaperOptions.clear()
        printActionError = null
        printServiceAccepting = true
        printUnavailableReason = null
        printDocxAutoCountAvailable = true
        isPrintSubmitting = false
    }

    private fun PrintReceiptDto.toPrintReceipt(): PrintReceipt {
        return PrintReceipt(
            id = (printReceiptId ?: 0).toString(),
            receiptNumber = receiptNumber.orEmpty(),
            verificationCode = verificationCode.orEmpty(),
            fileName = fileName.orEmpty().ifBlank { "Print receipt" },
            amountReceived = amountReceived ?: 0.0,
            printType = printType.orEmpty(),
            paperSize = paperSize.orEmpty(),
            copies = numberOfCopies ?: 1,
            pageCount = pageCount ?: 0,
            receivedAt = formatDate(receivedAt) ?: "—",
            receivedBy = receivedBy.orEmpty(),
            status = receiptStatus.orEmpty(),
        )
    }

    private fun PrintRequestDto.toPrintRequest(): PrintRequest {
        val status = when (jobStatus?.lowercase()) {
            "printing" -> PrintStatus.PRINTING
            "ready for pickup" -> PrintStatus.READY
            "completed" -> PrintStatus.COMPLETED
            "cancelled" -> PrintStatus.CANCELLED
            else -> PrintStatus.PENDING
        }
        val cost = calculatedCost ?: 0.0
        return PrintRequest(
            id = (requestId ?: 0).toString(),
            fileName = fileName.orEmpty(),
            copies = numberOfCopies ?: 1,
            printType = printType.orEmpty(),
            isColored = printType?.contains("color", ignoreCase = true) == true,
            note = paperSize.orEmpty(),
            totalCost = cost,
            amountPaid = amountPaid ?: if (paymentStatus.equals("Paid", ignoreCase = true)) cost else 0.0,
            status = status,
            dateSubmitted = formatDate(createdAt) ?: "—",
            paymentStatus = paymentStatus.orEmpty(),
            pageCount = pageCount ?: 0,
            rowVersion = rowVersion,
            pricingReviewState = pricingReviewState?.takeIf { it.isNotBlank() },
            serviceKind = serviceKind?.takeIf { it.isNotBlank() },
            outputMode = outputMode?.takeIf { it.isNotBlank() },
            pricingSnapshot = pricingSnapshot?.toPrintBill(),
            pageFindings = pageFindings.orEmpty().mapNotNull { it.toPageFinding() },
            balance = balance,
            preferredPaymentMethod = preferredPaymentMethod?.takeIf { it.isNotBlank() } ?: "Online",
            pendingGcashSubmissionId = pendingGcashSubmissionId?.takeIf { it.isNotBlank() },
            openRefundId = openRefundId?.takeIf { it.isNotBlank() },
            openRefundStatus = openRefundStatus?.takeIf { it.isNotBlank() },
            latestRefundId = latestRefundId?.takeIf { it.isNotBlank() },
            latestRefundStatus = latestRefundStatus?.takeIf { it.isNotBlank() },
            latestRefundNumber = latestRefundNumber?.takeIf { it.isNotBlank() },
            latestRefundMethod = latestRefundMethod?.takeIf { it.isNotBlank() },
            latestRefundHasProof = latestRefundHasProof == true,
            refundedAmount = refundedAmount,
            localPaymentId = localPaymentId?.takeIf { it.isNotBlank() },
            printReceiptId = printReceiptId,
            receiptNumber = receiptNumber?.takeIf { it.isNotBlank() },
            documentsExpiredAt = documentsExpiredAt?.takeIf { it.isNotBlank() },
        )
    }

    private fun PrintingRefundDto.toPrintingRefund(): PrintingRefund = PrintingRefund(
        refundId = refundId.orEmpty(),
        refundNumber = refundNumber?.takeIf { it.isNotBlank() },
        requestId = requestId ?: 0,
        refundMethod = refundMethod.orEmpty(),
        refundAmountPhp = refundAmountPhp ?: 0.0,
        reason = sanitizeApiMessage(reason).orEmpty(),
        recipientGcashName = recipientGcashName?.takeIf { it.isNotBlank() },
        recipientGcashMobileMasked = recipientGcashMobileMasked?.takeIf { it.isNotBlank() },
        refundStatus = refundStatus.orEmpty(),
        reviewNote = sanitizeApiMessage(reviewNote),
        completionNote = sanitizeApiMessage(completionNote),
        gcashRefundReference = gcashRefundReference?.takeIf { it.isNotBlank() },
        hasProofImage = hasProofImage == true,
        version = version ?: 1,
        createdAt = createdAt?.takeIf { it.isNotBlank() },
        updatedAt = updatedAt?.takeIf { it.isNotBlank() },
    )

    private fun PrintQuotePricingDto.toPrintBill(): PrintBill? {
        val total = totalCentavos ?: return null
        fun rate(value: String?) = value?.toBigDecimalOrNull()?.toLong() ?: 0L
        return PrintBill(
            monoPages = monoPages ?: 0,
            colorPages = colorPages ?: 0,
            pageCount = pageCount ?: 0,
            baseCentavos = baseCentavos ?: 0L,
            imageCentavos = imageCentavos ?: 0L,
            totalCentavos = total,
            monoRateCentavos = rate(monoRate),
            colorRateCentavos = rate(colorRate),
            copies = copies ?: 1,
        )
    }

    private fun PageFindingDto.toPageFinding(): PageFinding? {
        val number = page ?: return null
        return PageFinding(number, hasImage == true, hasGraphics == true, hasColor == true)
    }

    private fun ByteArray.toDocumentPart(fileName: String, mimeType: String): MultipartBody.Part {
        val mediaType = mimeType.toMediaTypeOrNull() ?: "application/pdf".toMediaType()
        val body = toRequestBody(mediaType)
        return MultipartBody.Part.createFormData("document", fileName, body)
    }

    private fun String.toFormBody(): RequestBody =
        toRequestBody("text/plain".toMediaType())

    private fun Int.toFormBody(): RequestBody = toString().toFormBody()
}
