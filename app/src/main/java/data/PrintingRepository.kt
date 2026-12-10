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
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.network.dto.AcceptPriceBody
import com.example.stismartlib.network.dto.AcknowledgePayLaterBody
import com.example.stismartlib.network.dto.PageFindingDto
import com.example.stismartlib.network.dto.PrintPricingDto
import com.example.stismartlib.network.dto.PrintQuotePricingDto
import com.example.stismartlib.network.dto.PrintReceiptDto
import com.example.stismartlib.network.dto.PrintRequestDto
import com.example.stismartlib.network.dto.isTruthy
import java.math.BigDecimal
import java.util.UUID
import com.example.stismartlib.ui.feedback.sanitizeApiMessage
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
private const val PRINT_SERVICE_KIND = "Print"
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
): Map<String, String> = linkedMapOf(
    "service_kind" to PRINT_SERVICE_KIND,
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
            printHistory.clear()
            printHistory.addAll(rows)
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
        val pageCount = quote.pageCount ?: throw ApiException("Unable to read the document page count.")
        PrintQuote(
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
                    printSubmitFields(copies, printType, paperSize, quote, notes)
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

    /** Acknowledge a staff-approved pay-later agreement (D-02); the student never starts pay later. */
    suspend fun acknowledgePayLater(request: PrintRequest) = withContext(Dispatchers.IO) {
        val (id, version) = writeTarget(request, request.deferredVersion)
        try {
            ApiClient.unwrap(ApiClient.api.acknowledgePayLater(id, AcknowledgePayLaterBody(version)))
        } finally {
            reloadAfterWrite { loadPrintHistory() }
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
            deferredVersion = deferredVersion,
            serviceKind = serviceKind?.takeIf { it.isNotBlank() },
            outputMode = outputMode?.takeIf { it.isNotBlank() },
            pricingSnapshot = pricingSnapshot?.toPrintBill(),
            pageFindings = pageFindings.orEmpty().mapNotNull { it.toPageFinding() },
            balance = balance,
            preferredPaymentMethod = preferredPaymentMethod?.takeIf { it.isNotBlank() } ?: "Online",
            localPaymentId = localPaymentId?.takeIf { it.isNotBlank() },
            deferredReason = sanitizeApiMessage(deferredReason),
            agreedPaymentDate = agreedPaymentDate?.takeIf { it.isNotBlank() },
            deferredApprovedAt = deferredApprovedAt?.takeIf { it.isNotBlank() },
            deferredAcknowledgedAt = deferredAcknowledgedAt?.takeIf { it.isNotBlank() },
            deferredRevokedAt = deferredRevokedAt?.takeIf { it.isNotBlank() },
            payLaterAccepted = payLaterAccepted == true,
            printReceiptId = printReceiptId,
            receiptNumber = receiptNumber?.takeIf { it.isNotBlank() },
            documentsExpiredAt = documentsExpiredAt?.takeIf { it.isNotBlank() },
        )
    }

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
