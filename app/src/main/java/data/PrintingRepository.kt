package com.example.stismartlib.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.stismartlib.data.models.PrintQuote
import com.example.stismartlib.data.models.PrintReceipt
import com.example.stismartlib.data.models.PrintRequest
import com.example.stismartlib.data.models.PrintStatus
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.network.dto.PrintReceiptDto
import com.example.stismartlib.network.dto.PrintRequestDto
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

/** The signed-in account's print requests, receipts and the print service status. */
class PrintingRepository(private val auth: AuthSessionRepository) {
    val printHistory = mutableStateListOf<PrintRequest>()
    var printHistoryError by mutableStateOf<String?>(null)
        private set
    val printReceipts = mutableStateListOf<PrintReceipt>()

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

    suspend fun quotePrint(
        fileBytes: ByteArray,
        fileName: String,
        mimeType: String,
        copies: Int,
        printType: String,
        paperSize: String,
    ): PrintQuote = withContext(Dispatchers.IO) {
        if (fileBytes.size > MAX_PRINT_DOCUMENT_BYTES) {
            throw ApiException("The document must not exceed 4 MB.")
        }
        if (copies !in 1..MAX_PRINT_COPIES) {
            throw ApiException("Enter a whole number from 1 to 100 copies.")
        }
        val document = fileBytes.toDocumentPart(fileName, mimeType)
        val quote = ApiClient.unwrap(
            ApiClient.api.quotePrint(
                document = document,
                numberOfCopies = copies.toFormBody(),
                printType = printType.toFormBody(),
                paperSize = paperSize.toFormBody(),
            ),
        )
        val pageCount = quote.pageCount ?: throw ApiException("Unable to read the document page count.")
        val sha = quote.documentSha256?.takeIf { it.isNotBlank() }
            ?: throw ApiException("Unable to verify the document for quoting.")
        PrintQuote(
            pageCount = pageCount,
            totalSheets = quote.totalSheets ?: (pageCount * copies),
            calculatedCost = quote.calculatedCost ?: 0.0,
            documentSha256 = sha,
            printableFileName = quote.printableFileName,
        )
    }

    suspend fun submitPrint(
        fileBytes: ByteArray,
        fileName: String,
        mimeType: String,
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
            if (fileBytes.size > MAX_PRINT_DOCUMENT_BYTES) {
                throw ApiException("The document must not exceed 4 MB.")
            }
            val document = fileBytes.toDocumentPart(fileName, mimeType)
            val notesBody = notes.trim().takeIf { it.isNotEmpty() }?.toFormBody()
            ApiClient.unwrap(
                ApiClient.api.submitPrintRequest(
                    document = document,
                    numberOfCopies = copies.toFormBody(),
                    pageCount = quote.pageCount.toFormBody(),
                    documentSha256 = quote.documentSha256.toFormBody(),
                    quotedCost = quote.calculatedCost.toString().toFormBody(),
                    printType = printType.toFormBody(),
                    paperSize = paperSize.toFormBody(),
                    optionalNotes = notesBody,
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

    /** Moved out of the facade's sign-out reset; the facade calls this from clearFeatureData(). */
    internal fun clear() {
        printHistory.clear()
        printHistoryError = null
        printReceipts.clear()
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
            amountPaid = if (paymentStatus.equals("Paid", ignoreCase = true)) cost else 0.0,
            status = status,
            dateSubmitted = formatDate(createdAt) ?: "—",
            paymentStatus = paymentStatus.orEmpty(),
            pageCount = pageCount ?: 0,
        )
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
