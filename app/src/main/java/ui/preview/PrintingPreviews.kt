package com.example.stismartlib.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.stismartlib.data.models.PageFinding
import com.example.stismartlib.data.models.PrintBill
import com.example.stismartlib.data.models.PrintRequest
import com.example.stismartlib.data.models.PrintStatus
import com.example.stismartlib.ui.components.PortalScreen
import com.example.stismartlib.ui.dashboard.printing.ConfirmFinalPriceDialog
import com.example.stismartlib.ui.dashboard.printing.PrintAnalysisSummary

// Printing payment previews (Phase 16). Fictional rows only; ids are numeric so Pay can render.

/** Rows whose Pay action reads seeded options (Unpaid Ready, Partially Paid, both pay-later rows). */
internal val PreviewPayablePrintIds = listOf(301, 302, 306, 307)

private val PreviewBill = PrintBill(
    monoPages = 3, colorPages = 2, pageCount = 5, baseCentavos = 2200L, imageCentavos = 300L,
    totalCentavos = 2500L, monoRateCentavos = 200L, colorRateCentavos = 500L, copies = 2,
)

private val PreviewFindings = listOf(
    PageFinding(page = 1, hasImage = false, hasGraphics = false, hasColor = false),
    PageFinding(page = 2, hasImage = true, hasGraphics = false, hasColor = false),
    PageFinding(page = 3, hasImage = false, hasGraphics = true, hasColor = false),
    PageFinding(page = 4, hasImage = false, hasGraphics = false, hasColor = true),
    PageFinding(page = 5, hasImage = false, hasGraphics = false, hasColor = true),
)

private val PreviewAwaitingRequest = previewPrintRow(
    id = 304, fileName = "capstone-draft.pdf", total = 25.0, review = "Awaiting confirmation",
).copy(pricingSnapshot = PreviewBill, pageFindings = PreviewFindings, rowVersion = 3)

private fun previewPrintRow(
    id: Int,
    fileName: String,
    total: Double,
    payment: String = "Unpaid",
    status: PrintStatus = PrintStatus.PENDING,
    review: String? = "Ready",
) = PrintRequest(
    id = id.toString(),
    fileName = fileName,
    copies = 1,
    printType = "Black & white",
    isColored = false,
    note = "A4",
    totalCost = total,
    amountPaid = 0.0,
    status = status,
    dateSubmitted = "2026-12-09",
    paymentStatus = payment,
    pageCount = 4,
    pricingReviewState = review,
    rowVersion = 1,
)

private const val PreviewAgreedDate = "2026-12-20T00:00:00.000Z"
private const val PreviewApprovedAt = "2026-12-08T03:00:00.000Z"

/** One row per state the printing history can show. */
internal fun previewPrintRequests(): List<PrintRequest> = listOf(
    previewPrintRow(301, "thesis-chapter-1.pdf", 12.0),
    previewPrintRow(302, "research-paper.docx", 120.0, payment = "Partially Paid", status = PrintStatus.PRINTING)
        .copy(amountPaid = 50.0, balance = 70.0),
    previewPrintRow(303, "survey-forms.pdf", 18.0, review = "Pending"),
    PreviewAwaitingRequest,
    previewPrintRow(305, "reflection-paper.pdf", 6.0).copy(preferredPaymentMethod = "Cash"),
    previewPrintRow(306, "lab-manual.pdf", 40.0).copy(
        balance = 40.0, deferredReason = "Allowance arrives next week.", agreedPaymentDate = PreviewAgreedDate,
        deferredApprovedAt = PreviewApprovedAt, deferredVersion = 2,
    ),
    previewPrintRow(307, "case-study.pdf", 30.0).copy(
        balance = 30.0, deferredReason = "Allowance arrives next week.", agreedPaymentDate = PreviewAgreedDate,
        deferredApprovedAt = PreviewApprovedAt, deferredVersion = 2, payLaterAccepted = true,
    ),
    previewPrintRow(308, "lab-report.pdf", 15.0, payment = "Paid", status = PrintStatus.COMPLETED).copy(
        amountPaid = 15.0, localPaymentId = "44444444-4444-4444-8444-444444444444",
        printReceiptId = 88, receiptNumber = "PRN-0088",
    ),
    previewPrintRow(309, "old-notes.pdf", 9.0, status = PrintStatus.CANCELLED),
)

@Composable
private fun ConfirmDialogBody(darkTheme: Boolean) {
    PreviewApp(seedSampleData = false, darkTheme = darkTheme) {
        ConfirmFinalPriceDialog(request = PreviewAwaitingRequest, onDismiss = {}, onAccepted = {})
    }
}

@Preview(name = "Confirm final price", showBackground = true, showSystemUi = true)
@Composable
private fun ConfirmFinalPriceDialogPreview() = ConfirmDialogBody(false)

@Preview(name = "Confirm final price · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun ConfirmFinalPriceDialogDarkPreview() = ConfirmDialogBody(true)

@Composable
private fun SummaryBody(darkTheme: Boolean) {
    PreviewApp(seedSampleData = false, darkTheme = darkTheme) {
        PortalScreen {
            PrintAnalysisSummary(PreviewBill, PreviewFindings, review = true, modifier = Modifier.padding(16.dp))
        }
    }
}

@Preview(name = "Print price breakdown", showBackground = true, showSystemUi = true)
@Composable
private fun PrintAnalysisSummaryPreview() = SummaryBody(false)

@Preview(name = "Print price breakdown · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun PrintAnalysisSummaryDarkPreview() = SummaryBody(true)
