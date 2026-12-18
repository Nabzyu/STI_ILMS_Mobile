package com.example.stismartlib.ui.dashboard.payments

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Printer
import com.composables.icons.lucide.Receipt
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.ArrowRight
import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.LiveRefresh
import com.example.stismartlib.data.RetainedDialogItem
import com.example.stismartlib.data.StatusTone
import com.example.stismartlib.data.formatCentavos
import com.example.stismartlib.data.formatPaymentChannelLabel
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentTransaction
import com.example.stismartlib.data.models.TransactionFilter
import com.example.stismartlib.data.models.TransactionMeta
import com.example.stismartlib.data.refundReasonNoteVisible
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.data.retainSelectedDialogItem
import com.example.stismartlib.data.transactionFeeNote
import com.example.stismartlib.data.transactionReceiptTarget
import com.example.stismartlib.data.transactionStatusIsSuccess
import com.example.stismartlib.data.transactionStatusLabel
import com.example.stismartlib.data.transactionTitle
import com.example.stismartlib.data.transactionsCountLabel
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsEmptyState
import com.example.stismartlib.ui.components.ElmsLoadingBlock
import com.example.stismartlib.ui.components.ElmsPillTab
import com.example.stismartlib.ui.components.ElmsPullRefresh
import com.example.stismartlib.ui.components.LoadMoreFooter
import com.example.stismartlib.ui.components.PageHeader
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.PortalField
import com.example.stismartlib.ui.components.SectionCard
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.components.rememberLoadMoreState
import com.example.stismartlib.ui.feedback.sanitizeApiMessage
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.files.shareImagePng
import com.example.stismartlib.ui.files.sharePdf
import com.example.stismartlib.ui.format.formatManilaDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TRANSACTIONS_SEARCH_DEBOUNCE_MS = 250L
private const val TRANSACTIONS_REFRESH_MS = 30_000L
private const val TRANSACTIONS_SEARCH_MAX = 120

/** Keeps letters, digits and hyphens so a server reference cannot steer the cache file path (T-16-11). */
internal fun transactionPdfFileName(reference: String): String {
    val base = reference.replace(Regex("[^A-Za-z0-9-]+"), "-").replace(Regex("-{2,}"), "-").trim('-')
    return base.ifEmpty { "payment-record" } + ".pdf"
}

/** True when a chip or search narrows the list; drives the empty-state copy. */
internal fun transactionsFiltered(filter: TransactionFilter): Boolean =
    filter.channel != "all" || filter.status != "all" || filter.search.isNotEmpty()

/** The repository records a user-facing message in transactionsError, so a failed load only needs swallowing here. */
private suspend fun reloadTransactions(
    repository: LibraryRepository,
    filter: TransactionFilter = repository.transactionsFilter,
    syncFirst: Boolean = false,
    pages: Int = 1,
) {
    try {
        repository.loadTransactions(filter, pages, syncFirst)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // shown through repository.transactionsError
    }
}

@Composable
fun TransactionsScreen(
    onOpenPaymentResult: (String) -> Unit,
    onOpenPrinting: () -> Unit,
    onOpenFines: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val repository = rememberLibraryRepository()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loadMore = rememberLoadMoreState()
    val filter = repository.transactionsFilter
    var searchText by rememberSaveable { mutableStateOf(filter.search) }
    var loaded by remember { mutableStateOf(!repository.session.isAuthenticated) }
    var downloadingRowId by remember { mutableStateOf<String?>(null) }
    var downloadError by remember { mutableStateOf<Pair<String, String>?>(null) }
    // The id survives rotation so the dialog (and its requestKey) is not dropped mid-request.
    var refundForId by rememberSaveable { mutableStateOf<String?>(null) }

    // The repository also refuses signed out, so previews keep their seeded rows.
    LaunchedEffect(repository.session.accountId) {
        if (!repository.session.isAuthenticated) return@LaunchedEffect
        try {
            reloadTransactions(repository, syncFirst = true)
        } finally {
            loaded = true
        }
    }
    LiveRefresh(
        accountId = repository.session.accountId,
        everyMs = TRANSACTIONS_REFRESH_MS,
        enabled = repository.session.isAuthenticated,
    ) {
        // The first open already loads with a sync; later ticks only reload the pages the student has opened.
        if (loaded) reloadTransactions(repository, pages = repository.transactionsCursor.page.coerceAtLeast(1))
    }
    LaunchedEffect(searchText) {
        if (searchText == repository.transactionsFilter.search) return@LaunchedEffect
        delay(TRANSACTIONS_SEARCH_DEBOUNCE_MS)
        reloadTransactions(repository, repository.transactionsFilter.copy(search = searchText))
    }

    val download: (PaymentTransaction) -> Unit = { row ->
        val target = transactionReceiptTarget(row)
        if (target != null && downloadingRowId == null && repository.session.isAuthenticated) {
            downloadingRowId = row.id
            downloadError = null
            scope.launch {
                try {
                    val bytes = repository.loadReceiptPdf(target)
                    sharePdf(context, bytes, transactionPdfFileName(row.reference), "Payment record")
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    downloadError = row.id to userFacingMessage(error, "The payment record could not download.")
                } finally {
                    downloadingRowId = null
                }
            }
        }
    }
    val downloadProof: (PaymentTransaction) -> Unit = { row ->
        val deliveryId = row.receiptDeliveryId
        if (deliveryId != null && downloadingRowId == null && repository.session.isAuthenticated) {
            downloadingRowId = row.id
            downloadError = null
            scope.launch {
                try {
                    val bytes = repository.loadReceiptDeliveryProofImage(deliveryId)
                    val safeName = transactionPdfFileName(row.reference).removeSuffix(".pdf") + "-proof.png"
                    shareImagePng(context, bytes, safeName, "Proof receipt image")
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    downloadError = row.id to userFacingMessage(error, "The proof image could not download.")
                } finally {
                    downloadingRowId = null
                }
            }
        }
    }
    val clearFilters: () -> Unit = {
        searchText = ""
        repository.setTransactionsFilter(TransactionFilter())
        scope.launch { reloadTransactions(repository, TransactionFilter()) }
    }
    val rows = repository.transactions
    val error = repository.transactionsError

    ElmsPullRefresh(
        onRefresh = { reloadTransactions(repository, syncFirst = true) },
        onRefreshError = {},
        modifier = modifier,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                PageHeader(
                    eyebrow = "Account payments",
                    title = "Transactions",
                    description = "All your library payment activity, in one place.",
                    action = {
                        RefreshLink { scope.launch { reloadTransactions(repository, syncFirst = true) } }
                    },
                )
            }
            item { PayBillLinks(onOpenPrinting, onOpenFines) }
            item {
                ChannelChips(filter.channel) { channel ->
                    scope.launch { reloadTransactions(repository, filter.copy(channel = channel)) }
                }
            }
            item {
                StatusChips(filter.status) { status ->
                    scope.launch { reloadTransactions(repository, filter.copy(status = status)) }
                }
            }
            item {
                PortalField(
                    label = "",
                    value = searchText,
                    onValueChange = { searchText = it.take(TRANSACTIONS_SEARCH_MAX) },
                    placeholder = "Search reference or service",
                    leadingIcon = Lucide.Search,
                )
            }
            if (loaded) {
                item {
                    Text(
                        transactionsCountLabel(repository.transactionsTotal),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                    )
                }
            }
            error?.let { message ->
                item {
                    ElmsBanner(
                        message = message,
                        actionLabel = "Try again",
                        onAction = { scope.launch { reloadTransactions(repository, syncFirst = true) } },
                    )
                }
            }
            when {
                !loaded && rows.isEmpty() -> item { ElmsLoadingBlock(label = "Loading transactions…") }
                rows.isEmpty() && error == null -> item {
                    if (transactionsFiltered(filter)) {
                        ElmsEmptyState(
                            title = "No matching transactions.",
                            description = EMPTY_DESCRIPTION,
                            actionLabel = "Clear filters",
                            onAction = clearFilters,
                        )
                    } else {
                        ElmsEmptyState(
                            title = "No transactions yet.",
                            description = EMPTY_DESCRIPTION,
                            actionLabel = "Open printing service",
                            onAction = onOpenPrinting,
                        )
                    }
                }
                else -> items(rows, key = { it.id }) { row ->
                    TransactionRow(
                        row = row,
                        downloading = downloadingRowId == row.id,
                        downloadLocked = downloadingRowId != null,
                        error = downloadError?.takeIf { it.first == row.id }?.second,
                        onOpenPaymentResult = onOpenPaymentResult,
                        onDownload = download,
                        onDownloadProof = downloadProof,
                        onRequestRefund = { refundForId = it.id },
                    )
                }
            }
            if (repository.transactionsCursor.hasMore) {
                item { LoadMoreFooter(loadMore) { repository.loadMoreTransactions() } }
            }
        }
    }
    val currentRefundRow by remember(rows, refundForId) {
        derivedStateOf { refundForId?.let { id -> rows.firstOrNull { it.id == id } } }
    }
    val retainedRefundRow = remember { RetainedDialogItem<PaymentTransaction>() }
    val activeRefundRow = retainSelectedDialogItem(
        selectedId = refundForId,
        current = currentRefundRow,
        previous = retainedRefundRow.value,
        idOf = PaymentTransaction::id,
    )
    retainedRefundRow.value = activeRefundRow
    activeRefundRow?.payment?.let { payment ->
        RefundRequestDialog(payment, activeRefundRow.description, onDismiss = { refundForId = null })
    }
}

private const val EMPTY_DESCRIPTION = "Confirmed onsite payments and online checkout attempts appear here."

@Composable
private fun RefreshLink(onClick: () -> Unit) {
    val ink = linkInk()
    Row(
        modifier = Modifier
            .sizeIn(minHeight = 48.dp)
            .clip(ShapeXl)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Lucide.RefreshCw, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
        Text("Refresh transactions", color = ink, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun PayBillLinks(onOpenPrinting: () -> Unit, onOpenFines: () -> Unit) {
    Column {
        Text("Need to pay a bill?", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BillLink("Printing service", onOpenPrinting)
            BillLink("Fines", onOpenFines)
        }
    }
}

@Composable
private fun BillLink(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = linkInk(),
        fontWeight = FontWeight.SemiBold,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .sizeIn(minHeight = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
    )
}

@Composable
private fun ChannelChips(selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ElmsPillTab("All transactions", selected == "all", { onSelect("all") })
        ElmsPillTab("Online", selected == "Online", { onSelect("Online") })
        ElmsPillTab("Onsite", selected == "Onsite", { onSelect("Onsite") })
    }
}

@Composable
private fun StatusChips(selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ElmsPillTab("All statuses", selected == "all", { onSelect("all") })
        ElmsPillTab("Paid", selected == "paid", { onSelect("paid") })
        ElmsPillTab("Pending", selected == "pending", { onSelect("pending") })
        ElmsPillTab("Returned / Other", selected == "other", { onSelect("other") })
    }
}

@Composable
private fun TransactionRow(
    row: PaymentTransaction,
    downloading: Boolean,
    downloadLocked: Boolean,
    error: String?,
    onOpenPaymentResult: (String) -> Unit,
    onDownload: (PaymentTransaction) -> Unit,
    onDownloadProof: (PaymentTransaction) -> Unit,
    onRequestRefund: (PaymentTransaction) -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val payment = row.payment
    val hasReceipt = transactionReceiptTarget(row) != null
    val hasProofImage = row.receiptDeliveryId != null && row.hasStaffProofImage
    SectionCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (row.kind == PaymentKind.Printing || row.kind == PaymentKind.PrintingRefund) Lucide.Printer else Lucide.Receipt,
                    contentDescription = null,
                    tint = linkInk(),
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(transactionTitle(row), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                Text(row.reference, color = muted, fontSize = 13.sp)
                row.date?.takeIf { it.isNotBlank() }?.let { date ->
                    Text("${formatManilaDateTime(date)} · ${formatPaymentChannelLabel(row.method)}", color = muted, fontSize = 12.sp)
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusBadge(row.channel, StatusTone.Neutral)
            val status = transactionStatusLabel(row)
            if (transactionStatusIsSuccess(row)) StatusBadge(status, StatusTone.Success) else StatusBadge(status)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text("Amount", color = muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(
            formatCentavos(row.amountCentavos),
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
        )
        Text(transactionFeeNote(row), color = muted, fontSize = 12.sp)
        if (row.receiptDeliveryId != null) {
            Spacer(modifier = Modifier.height(6.dp))
            StatusBadge("Proof receipt sent", StatusTone.Success)
        }
        (row.meta as? TransactionMeta.GcashSubmission)?.reviewNote?.let { note ->
            Spacer(modifier = Modifier.height(6.dp))
            Text(note, color = muted, fontSize = 13.sp)
        }
        if (payment != null || hasReceipt || hasProofImage) {
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (payment != null && payment.refundRequestAllowed == true) {
                    PortalButton(
                        text = "Request refund",
                        onClick = { onRequestRefund(row) },
                        variant = PortalButtonVariant.Secondary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (payment != null) {
                    // Only the payment's own id opens PaymentResult; the row id is a list key (Pitfall 11).
                    PortalButton(
                        text = "View status",
                        onClick = { onOpenPaymentResult(payment.paymentId) },
                        variant = PortalButtonVariant.Secondary,
                        leadingIcon = Lucide.ArrowRight,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (hasReceipt) {
                    PortalButton(
                        text = if (downloading) "Downloading…" else "Payment record",
                        onClick = { onDownload(row) },
                        variant = PortalButtonVariant.Secondary,
                        enabled = !downloadLocked,
                        loading = downloading,
                        leadingIcon = Lucide.Download,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = "Download ${row.reference}" },
                    )
                }
                if (hasProofImage) {
                    PortalButton(
                        text = if (downloading) "Downloading…" else "Download proof image",
                        onClick = { onDownloadProof(row) },
                        variant = PortalButtonVariant.Secondary,
                        enabled = !downloadLocked,
                        loading = downloading,
                        leadingIcon = Lucide.Download,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        if (error != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(error, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        }
        if (payment != null) {
            val safeRefundReason = sanitizeApiMessage(payment.refundRequestReason)
            if (refundReasonNoteVisible(payment) && safeRefundReason != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(safeRefundReason, color = muted, fontSize = 13.sp)
            }
            if (payment.refundRequests.isNotEmpty() || payment.refunds.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                RefundRequestHistory(payment)
            }
        }
    }
}
