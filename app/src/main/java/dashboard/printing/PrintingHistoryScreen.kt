package com.example.stismartlib.ui.dashboard.printing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import com.example.stismartlib.data.LiveRefresh
import com.example.stismartlib.data.PRINT_CASH_NOTICE
import com.example.stismartlib.data.printShowsCashNotice
import com.example.stismartlib.ui.components.linkInk
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RotateCcw
import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.RetainedDialogItem
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentTargetKey
import com.example.stismartlib.data.models.PrintReceipt
import com.example.stismartlib.data.models.PrintRequest
import com.example.stismartlib.data.orNullOnFailure
import com.example.stismartlib.data.printCanRequestRefund
import com.example.stismartlib.data.printPayTarget
import com.example.stismartlib.data.retainSelectedDialogItem
import com.example.stismartlib.ui.dashboard.account.loadUnpaidPaymentOptions
import com.example.stismartlib.ui.dashboard.payments.PaymentActionSection
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.ElmsEmptyState
import com.example.stismartlib.ui.components.ElmsLoadingBlock
import com.example.stismartlib.ui.components.ElmsPullRefresh
import com.example.stismartlib.ui.components.ElmsSectionCard
import com.example.stismartlib.ui.components.PageHeader
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.files.shareImagePng
import com.example.stismartlib.ui.files.sharePdf
import com.example.stismartlib.ui.format.formatPeso
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun PrintingHistoryScreen(
    onBack: () -> Unit,
    onOpenPaymentResult: (String) -> Unit = {},
    onOpenTransactions: (String?) -> Unit = {},
) {
    val repository = rememberLibraryRepository()
    val history = repository.printHistory
    val receipts = repository.printReceipts
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cancellingId by remember { mutableStateOf<String?>(null) }
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var selectedReceipt by remember { mutableStateOf<PrintReceipt?>(null) }
    var refreshError by remember { mutableStateOf<String?>(null) }
    var reviewingId by rememberSaveable { mutableStateOf<String?>(null) }
    var refundingId by rememberSaveable { mutableStateOf<String?>(null) }
    var refundActionBusy by remember { mutableStateOf(false) }
    var acceptedMessage by remember { mutableStateOf<String?>(null) }
    val loading = repository.isLoading && history.isEmpty() && receipts.isEmpty()
    // printHistoryError is written only by loadPrintHistory, and receipts imply requests, so empty history is what a failed load looks like.
    val loadError = repository.printHistoryError.takeIf { history.isEmpty() && refreshError == null }
    // A failed load says nothing about the list, so the empty state stays hidden while a banner explains the failure.
    val loadFailed = history.isEmpty() && (loadError != null || refreshError != null)

    LaunchedEffect(Unit) {
        loadHistoryAndReceipts(repository)
    }

    // Options load for eligible rows only, four at a time, and rerun when the set of payable rows changes (D-00c).
    val payTargetIds = history.toList().mapNotNull(::printPayTarget)
    LaunchedEffect(repository.session.accountId, payTargetIds) {
        loadUnpaidPaymentOptions(repository, payTargetIds.map { PaymentTargetKey(PaymentKind.Printing, it) })
    }

    val currentReviewRequest by remember(history, reviewingId) {
        derivedStateOf { reviewingId?.let { id -> history.firstOrNull { it.id == id } } }
    }
    val retainedReviewRequest = remember { RetainedDialogItem<PrintRequest>() }
    val activeReviewRequest = retainSelectedDialogItem(
        selectedId = reviewingId,
        current = currentReviewRequest,
        previous = retainedReviewRequest.value,
        idOf = PrintRequest::id,
    )
    retainedReviewRequest.value = activeReviewRequest
    activeReviewRequest?.let { request ->
        ConfirmFinalPriceDialog(
            request = request,
            onDismiss = { reviewingId = null },
            onAccepted = { message ->
                acceptedMessage = message
                reviewingId = null
            },
        )
    }

    val currentRefundRequest by remember(history, refundingId) {
        derivedStateOf { refundingId?.let { id -> history.firstOrNull { it.id == id } } }
    }
    val retainedRefundRequest = remember { RetainedDialogItem<PrintRequest>() }
    val activeRefundRequest = retainSelectedDialogItem(
        selectedId = refundingId,
        current = currentRefundRequest,
        previous = retainedRefundRequest.value,
        idOf = PrintRequest::id,
    )
    retainedRefundRequest.value = activeRefundRequest
    activeRefundRequest?.let { request ->
        PrintRefundRequestDialog(
            request = request,
            onDismiss = { refundingId = null },
            onSubmitted = { message ->
                acceptedMessage = message
                refundingId = null
            },
        )
    }

    // Live refresh reloads the list only; the web syncs payments on open and pull to refresh (Pitfall 5).
    LiveRefresh(
        accountId = repository.session.accountId,
        everyMs = 30_000L,
        enabled = repository.session.isAuthenticated,
    ) { repository.loadPrintHistory() }

    selectedReceipt?.let { receipt ->
        AlertDialog(
            onDismissRequest = { selectedReceipt = null },
            title = { Text(receipt.receiptNumber.ifBlank { "Print receipt" }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("File: ${receipt.fileName}")
                    Text("Amount: ₱${"%.2f".format(receipt.amountReceived)}")
                    Text("Type: ${receipt.printType.ifBlank { "—" }} · ${receipt.paperSize.ifBlank { "—" }}")
                    Text("Copies: ${receipt.copies} · Pages: ${receipt.pageCount}")
                    Text("Received: ${receipt.receivedAt}")
                    if (receipt.receivedBy.isNotBlank()) {
                        Text("Received by: ${receipt.receivedBy}")
                    }
                    if (receipt.verificationCode.isNotBlank()) {
                        Text("Code: ${receipt.verificationCode}")
                    }
                    if (receipt.status.isNotBlank()) {
                        Text("Status: ${receipt.status}")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = selectedReceipt ?: return@TextButton
                        downloadingId = target.id
                        actionError = null
                        scope.launch {
                            try {
                                val bytes = repository.loadPrintReceiptPdf(target.id)
                                sharePdf(context, bytes, "print-receipt-${target.id}.pdf", "Share receipt PDF")
                            } catch (error: Exception) {
                                actionError = userFacingMessage(error, "Unable to download the receipt.")
                            } finally {
                                downloadingId = null
                            }
                        }
                    },
                ) {
                    Text(if (downloadingId == receipt.id) "Preparing…" else "Share PDF")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedReceipt = null }) { Text("Close") }
            },
        )
    }

    ElmsPullRefresh(
        onRefresh = {
            repository.refreshPrintHistory()
            orNullOnFailure { repository.loadPrintReceipts() }
        },
        onRefreshError = { refreshError = it },
    ) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PageHeader(
                eyebrow = "Online service",
                title = "Print history",
                description = "Requests, invoices and payment receipts. Cancel while Pending and Unpaid.",
            )
        }
        acceptedMessage?.let { message ->
            item { ElmsBanner(message = message, tone = ElmsBannerTone.Success) }
        }
        if (refreshError != null) {
            item { ElmsBanner(message = refreshError.orEmpty(), tone = ElmsBannerTone.Error) }
        }
        if (loadError != null) {
            item { ElmsBanner(message = loadError, tone = ElmsBannerTone.Error) }
        }
        actionError?.let { message ->
            item { ElmsBanner(message = message, tone = ElmsBannerTone.Error) }
        }
        repository.printActionError?.let { message ->
            item { ElmsBanner(message = message, tone = ElmsBannerTone.Error) }
        }
        item {
            Text(
                "Requests",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        when {
            loading -> item { ElmsLoadingBlock() }
            loadFailed -> Unit
            history.isEmpty() -> item {
                ElmsEmptyState(
                    title = "No print requests",
                    description = "Requests you submit will appear here.",
                )
            }
            else -> items(history, key = { it.id }) { request ->
                val invoiceKey = "invoice-${request.id}"
                PrintQueueCard(
                    request = request,
                    footer = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrintReviewBlock(request, onReview = { reviewingId = request.id })
                            if (printShowsCashNotice(request)) {
                                Text(cashNoticeText(), color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
                            }
                            printPayTarget(request)?.let { targetId ->
                                PaymentActionSection(
                                    kind = PaymentKind.Printing,
                                    targetId = targetId,
                                    title = request.fileName,
                                    allowNew = true,
                                    onOpenPaymentResult = onOpenPaymentResult,
                                )
                            }
                            request.localPaymentId?.let { paymentId ->
                                PortalButton(
                                    text = "View payment",
                                    onClick = { onOpenPaymentResult(paymentId) },
                                    variant = PortalButtonVariant.Secondary,
                                    leadingIcon = Lucide.ArrowRight,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (request.printReceiptId != null) {
                                PortalButton(
                                    text = "View transaction",
                                    onClick = { onOpenTransactions(request.receiptNumber) },
                                    variant = PortalButtonVariant.Secondary,
                                    leadingIcon = Lucide.ArrowRight,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            PortalButton(
                                text = if (downloadingId == invoiceKey) "Preparing…" else "Share invoice PDF",
                                variant = PortalButtonVariant.Secondary,
                                modifier = Modifier.fillMaxWidth(),
                                enabled = downloadingId == null,
                                onClick = {
                                    actionError = null
                                    downloadingId = invoiceKey
                                    scope.launch {
                                        try {
                                            val bytes = repository.loadPrintInvoicePdf(request.id)
                                            sharePdf(context, bytes, "print-invoice-${request.id}.pdf", "Share invoice PDF")
                                        } catch (error: Exception) {
                                            actionError = userFacingMessage(error, "Unable to download the invoice.")
                                        } finally {
                                            downloadingId = null
                                        }
                                    }
                                },
                            )
                            if (printCanRequestRefund(request)) {
                                PortalButton(
                                    text = "Request refund",
                                    onClick = { refundingId = request.id },
                                    variant = PortalButtonVariant.Secondary,
                                    leadingIcon = Lucide.RotateCcw,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            request.openRefundId?.let { openId ->
                                val holdMsg = if (request.openRefundStatus.equals("Approved", ignoreCase = true)) {
                                    "Refund approved — awaiting payout. Your print job remains paused."
                                } else {
                                    "Refund requested — your print job is paused while the Librarian reviews your request."
                                }
                                ElmsBanner(
                                    message = holdMsg,
                                    tone = ElmsBannerTone.Warning,
                                    actionLabel = if (request.openRefundStatus.equals("Requested", ignoreCase = true) && !refundActionBusy) {
                                        "Cancel refund request"
                                    } else {
                                        null
                                    },
                                    onAction = if (request.openRefundStatus.equals("Requested", ignoreCase = true) && !refundActionBusy) {
                                        {
                                            refundActionBusy = true
                                            actionError = null
                                            scope.launch {
                                                try {
                                                    repository.cancelPrintingRefund(openId)
                                                    acceptedMessage = "Refund request cancelled. Your print job can now proceed."
                                                } catch (cancelled: CancellationException) {
                                                    throw cancelled
                                                } catch (error: Exception) {
                                                    actionError = userFacingMessage(error, "Unable to cancel refund request.")
                                                } finally {
                                                    refundActionBusy = false
                                                }
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                )
                            }
                            if (request.latestRefundStatus.equals("Completed", ignoreCase = true) && request.latestRefundId != null) {
                                val refundId = request.latestRefundId
                                val refNum = request.latestRefundNumber?.let { " ($it)" }.orEmpty()
                                val refundedAmt = formatPeso(request.refundedAmount ?: request.totalCost)
                                val methodLabel = request.latestRefundMethod ?: "library counter"
                                ElmsBanner(
                                    message = "Refund completed$refNum · $refundedAmt returned via $methodLabel.",
                                    tone = ElmsBannerTone.Success,
                                )
                                val refundPdfKey = "refund-pdf-$refundId"
                                PortalButton(
                                    text = if (downloadingId == refundPdfKey) "Preparing PDF…" else "Download refund record (PDF)",
                                    variant = PortalButtonVariant.Secondary,
                                    leadingIcon = Lucide.Download,
                                    enabled = downloadingId == null,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        downloadingId = refundPdfKey
                                        actionError = null
                                        scope.launch {
                                            try {
                                                val bytes = repository.loadPrintingRefundPdf(refundId)
                                                val name = (request.latestRefundNumber ?: "printing-refund").replace(Regex("[^A-Za-z0-9-]+"), "-") + ".pdf"
                                                sharePdf(context, bytes, name, "Share refund record PDF")
                                            } catch (cancelled: CancellationException) {
                                                throw cancelled
                                            } catch (error: Exception) {
                                                actionError = userFacingMessage(error, "Unable to download refund record PDF.")
                                            } finally {
                                                downloadingId = null
                                            }
                                        }
                                    },
                                )
                                if (request.latestRefundHasProof) {
                                    val refundProofKey = "refund-proof-$refundId"
                                    PortalButton(
                                        text = if (downloadingId == refundProofKey) "Preparing PNG…" else "Download GCash refund proof",
                                        variant = PortalButtonVariant.Secondary,
                                        leadingIcon = Lucide.Download,
                                        enabled = downloadingId == null,
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = {
                                            downloadingId = refundProofKey
                                            actionError = null
                                            scope.launch {
                                                try {
                                                    val bytes = repository.loadPrintingRefundProofPng(refundId)
                                                    val name = (request.latestRefundNumber ?: "printing-refund").replace(Regex("[^A-Za-z0-9-]+"), "-") + "-proof.png"
                                                    shareImagePng(context, bytes, name, "Share GCash refund proof")
                                                } catch (cancelled: CancellationException) {
                                                    throw cancelled
                                                } catch (error: Exception) {
                                                    actionError = userFacingMessage(error, "Unable to download GCash refund proof.")
                                                } finally {
                                                    downloadingId = null
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                            if (request.canCancel) {
                                PortalButton(
                                    text = if (cancellingId == request.id) "Cancelling…" else "Cancel request",
                                    variant = PortalButtonVariant.Ghost,
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = cancellingId == null,
                                    onClick = {
                                        actionError = null
                                        cancellingId = request.id
                                        scope.launch {
                                            try {
                                                repository.cancelPrint(request.id)
                                            } catch (error: Exception) {
                                                actionError = userFacingMessage(
                                                    error,
                                                    "Unable to cancel the print request.",
                                                )
                                            } finally {
                                                cancellingId = null
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    },
                )
            }
        }
        item {
            Text(
                transactionsFooter(linkInk()) { onOpenTransactions(null) },
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Text(
                "Receipts",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                "Paid print jobs with verification details",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
            )
        }
        when {
            loadFailed && receipts.isEmpty() -> Unit
            receipts.isEmpty() -> item {
                ElmsEmptyState(
                    title = "No receipts yet",
                    description = "Receipts appear after a print payment is recorded.",
                )
            }
            else -> items(receipts, key = { it.id }) { receipt ->
                ElmsSectionCard(contentPadding = 12.dp) {
                    Text(
                        receipt.receiptNumber.ifBlank { "Receipt #${receipt.id}" },
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        receipt.fileName,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "₱${"%.2f".format(receipt.amountReceived)} · ${receipt.receivedAt}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    PortalButton(
                        text = "View receipt",
                        onClick = { selectedReceipt = receipt },
                        variant = PortalButtonVariant.Secondary,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = downloadingId == null,
                    )
                }
            }
        }
    }
    }
}

/** Sync then load history (web order, D-04), then receipts. Failures surface through the repository error fields. */
private suspend fun loadHistoryAndReceipts(repository: LibraryRepository) {
    orNullOnFailure { repository.refreshPrintHistory() }
    orNullOnFailure { repository.loadPrintReceipts() }
}

private fun cashNoticeText() = buildAnnotatedString {
    val bold = "Pay cash at library counter"
    val start = PRINT_CASH_NOTICE.indexOf(bold)
    append(PRINT_CASH_NOTICE)
    if (start >= 0) addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, start + bold.length)
}

private const val TRANSACTIONS_FOOTER = "Your online and onsite payment records are in Transactions."

private fun transactionsFooter(linkColor: Color, onOpen: () -> Unit) = buildAnnotatedString {
    append(TRANSACTIONS_FOOTER)
    val start = TRANSACTIONS_FOOTER.indexOf("Transactions")
    addLink(
        LinkAnnotation.Clickable(
            tag = "transactions",
            styles = TextLinkStyles(SpanStyle(color = linkColor, fontWeight = FontWeight.SemiBold)),
        ) { onOpen() },
        start,
        TRANSACTIONS_FOOTER.length - 1,
    )
}
