package com.example.stismartlib.ui.dashboard.account

import com.composables.icons.lucide.*

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.LiveRefresh
import com.example.stismartlib.data.StatusTone
import com.example.stismartlib.data.models.FineReceipt
import com.example.stismartlib.data.models.FineRecord
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentTargetKey
import com.example.stismartlib.data.models.ServiceCharge
import com.example.stismartlib.data.models.ServiceChargeReceipt
import com.example.stismartlib.data.orNullOnFailure
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.ElmsEmptyState
import com.example.stismartlib.ui.components.ElmsLoadingBlock
import com.example.stismartlib.ui.components.ElmsPullRefresh
import com.example.stismartlib.ui.components.PageHeader
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.SectionCard
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.components.StatCard
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.dashboard.payments.PaymentActionSection
import com.example.stismartlib.ui.dashboard.payments.reloadPaymentOptionsSafely
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.files.sharePdf
import com.example.stismartlib.ui.format.formatDateMedium
import com.example.stismartlib.ui.format.formatManilaDateTime
import com.example.stismartlib.ui.format.formatPeso
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

@Composable
fun FinesScreen(onOpenPaymentResult: (String) -> Unit = {}, onOpenTransactions: () -> Unit = {}) {
    val repository = rememberLibraryRepository()
    val fines = repository.fines
    val loading = repository.isLoading && fines.isEmpty()
    var refreshError by remember { mutableStateOf<String?>(null) }
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var receiptError by remember { mutableStateOf<String?>(null) }
    var downloadingServiceReceiptId by remember { mutableStateOf<Long?>(null) }
    var serviceReceiptError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val summary = repository.fineSummary
    val outstanding = summary?.outstanding ?: 0.0

    var chargesLoaded by remember { mutableStateOf(!repository.session.isAuthenticated) }
    var lastReloadedOptionSnapshots by remember {
        mutableStateOf<List<Pair<PaymentTargetKey, Double>>?>(null)
    }
    // Guarded on isAuthenticated so unauthenticated PreviewActivity renders never issue network calls (PAY-07, D-00b).
    // Service charges and best-effort payment sync fail on their own so they never block fines (D-14).
    val reload: suspend () -> Unit = {
        if (repository.session.isAuthenticated) {
            orNullOnFailure { repository.syncPayments() }
            orNullOnFailure { repository.loadServiceCharges() }
            chargesLoaded = true
            repository.loadFines()
            val snapshots = unpaidPaymentTargetSnapshots(repository.fines, repository.serviceCharges)
            lastReloadedOptionSnapshots = snapshots
            loadUnpaidPaymentOptions(repository, snapshots.map { it.first }.distinct())
        }
    }

    // The web refreshes payments on a 30 s timer while the page is visible.
    LiveRefresh(
        accountId = repository.session.accountId,
        everyMs = 30_000L,
        enabled = repository.session.isAuthenticated,
        load = reload,
    )

    val unpaidTargetSnapshots = remember(fines.toList(), repository.serviceCharges.toList()) {
        unpaidPaymentTargetSnapshots(fines.toList(), repository.serviceCharges.toList())
    }

    LaunchedEffect(repository.session.accountId, repository.session.isAuthenticated, unpaidTargetSnapshots) {
        if (!repository.session.isAuthenticated || unpaidTargetSnapshots.isEmpty()) return@LaunchedEffect
        if (unpaidTargetSnapshots == lastReloadedOptionSnapshots) return@LaunchedEffect
        loadUnpaidPaymentOptions(repository, unpaidTargetSnapshots.map { it.first }.distinct())
    }

    val (violationFines, bookFines) = remember(fines.toList()) { fines.partition { it.isViolationFine() } }

    ElmsPullRefresh(
        onRefresh = reload,
        onRefreshError = { refreshError = it },
    ) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                PageHeader(
                    eyebrow = "Account payments",
                    title = "Library fines",
                    description = "Review overdue fines and replacement charges, pay eligible balances online, or settle in cash at the counter.",
                )
            }
            repository.finesError?.let { message -> item { ElmsBanner(message = message) } }
            refreshError?.let { message -> item { ElmsBanner(message = message, tone = ElmsBannerTone.Error) } }
            item { StatCard("Total assessed", formatPeso(summary?.assessed ?: 0.0), icon = Lucide.CircleDollarSign, tone = StatusTone.Info) }
            item {
                StatCard(
                    "Outstanding balance",
                    formatPeso(outstanding),
                    icon = Lucide.TriangleAlert,
                    tone = if (outstanding > 0) StatusTone.Error else StatusTone.Success,
                )
            }
            // The web's "teal" tone; Success is the closest app tone.
            item { StatCard("Payments applied", formatPeso(summary?.collected ?: 0.0), icon = Lucide.Receipt, tone = StatusTone.Success) }
            item {
                ElmsBanner(
                    tone = ElmsBannerTone.Info,
                    title = "How to pay",
                    message = "Select Pay beside an eligible charge, or bring your Student or Employee ID to pay in cash at the library counter. Confirmed payments appear in Transactions.",
                    actionLabel = "Transactions",
                    onAction = onOpenTransactions,
                )
            }
            val finesFailed = repository.finesError != null || refreshError != null
            fineSection(
                title = "Book & replacement fines",
                subtitle = "Overdue book fines, lost book charges, and damage replacement charges",
                rows = bookFines,
                emptyTitle = "You have no book fine records.",
                loading = loading,
                failed = finesFailed,
                onOpenPaymentResult = onOpenPaymentResult,
            )
            fineSection(
                title = "Violation fines",
                subtitle = "Library conduct violation fines (separate from book fines)",
                rows = violationFines,
                emptyTitle = "You have no violation fine records.",
                loading = loading,
                failed = finesFailed,
                onOpenPaymentResult = onOpenPaymentResult,
            )
            item {
                ServiceChargesSection(
                    charges = repository.serviceCharges,
                    error = repository.serviceChargesError,
                    loading = !chargesLoaded,
                    downloadingServiceReceiptId = downloadingServiceReceiptId,
                    serviceReceiptError = serviceReceiptError,
                    onShareServiceReceiptPdf = { receipt ->
                        if (downloadingServiceReceiptId != null || !repository.session.isAuthenticated) return@ServiceChargesSection
                        downloadingServiceReceiptId = receipt.servicePaymentId
                        serviceReceiptError = null
                        scope.launch {
                            try {
                                val bytes = repository.loadServiceChargeReceiptPdf(receipt.servicePaymentId)
                                sharePdf(
                                    context = context,
                                    bytes = bytes,
                                    fileName = "service-payment-${receipt.servicePaymentId}.pdf",
                                    chooserTitle = "Share payment record",
                                )
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                serviceReceiptError = userFacingMessage(error, "Unable to download the payment record.")
                            } finally {
                                downloadingServiceReceiptId = null
                            }
                        }
                    },
                    onOpenPaymentResult = onOpenPaymentResult,
                )
            }
            item {
                FineReceiptsSection(
                    receipts = repository.fineReceipts,
                    loadError = repository.fineReceiptsError,
                    downloadingId = downloadingId,
                    actionError = receiptError,
                    onSharePdf = { receipt ->
                        if (downloadingId != null || !repository.session.isAuthenticated) return@FineReceiptsSection
                        downloadingId = receipt.id
                        receiptError = null
                        scope.launch {
                            try {
                                val bytes = repository.loadFineReceiptPdf(receipt.id)
                                sharePdf(context, bytes, "${receipt.number}.pdf", "Share receipt PDF")
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                receiptError = userFacingMessage(error, "Unable to download the receipt.")
                            } finally {
                                downloadingId = null
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun FineRow(
    fine: FineRecord,
    onOpenPaymentResult: (String) -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    SectionCard {
        Text(fine.bookTitle, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        if (fine.reason.isNotBlank()) {
            Text(fine.reason, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), fontSize = 13.sp)
        }
        if (fine.adjusted > 0) {
            Text("Waived or reduced: ${formatPeso(fine.adjusted)}", color = muted, fontSize = 12.sp)
        }
        Text("${fine.typeLabel} · ${formatManilaDateTime(fine.occurredAt)}", color = muted, fontSize = 12.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            FineAmount("Assessed", formatPeso(fine.assessed), Modifier.weight(1f))
            FineAmount("Payments applied", formatPeso(fine.paid), Modifier.weight(1f))
            FineAmount("Balance", formatPeso(fine.balance), Modifier.weight(1f), bold = true)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text("Status", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        StatusBadge(fine.statusLabel.ifBlank { fine.paymentStatus.label })

        if (!fine.localPaymentId.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            PortalButton(
                text = "View payment",
                onClick = { onOpenPaymentResult(fine.localPaymentId) },
                variant = PortalButtonVariant.Secondary,
                leadingIcon = Lucide.ArrowRight,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (fine.balance > 0) {
            val kind = if (fine.fineId != null) PaymentKind.Fine else PaymentKind.LostBook
            val targetId = fine.fineId ?: fine.lostBookReportId
            if (targetId != null && targetId > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                PaymentActionSection(
                    kind = kind,
                    targetId = targetId,
                    title = fine.bookTitle,
                    allowNew = fine.paymentAllowed,
                    onOpenPaymentResult = onOpenPaymentResult,
                )
            }
        }
    }
}

@Composable
private fun ServiceChargesSection(
    charges: List<ServiceCharge>,
    error: String?,
    loading: Boolean,
    downloadingServiceReceiptId: Long?,
    serviceReceiptError: String?,
    onShareServiceReceiptPdf: (ServiceChargeReceipt) -> Unit,
    onOpenPaymentResult: (String) -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
    SectionCard {
        Text("Other service charges", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        Text("Only received money counts as collections.", color = muted, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(8.dp))
        error?.let { ElmsBanner(message = it) }
        when {
            charges.isEmpty() && loading -> Text("Loading service charges…", color = muted, fontSize = 14.sp)
            charges.isEmpty() && error == null -> Text("No other service charges.", color = muted, fontSize = 14.sp)
            else -> charges.forEachIndexed { index, charge ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                key(charge.id) {
                    ServiceChargeRow(
                        charge = charge,
                        downloadingServiceReceiptId = downloadingServiceReceiptId,
                        onShareServiceReceiptPdf = onShareServiceReceiptPdf,
                        onOpenPaymentResult = onOpenPaymentResult,
                    )
                }
            }
        }
        if (serviceReceiptError != null) {
            Spacer(modifier = Modifier.height(8.dp))
            ElmsBanner(message = serviceReceiptError, tone = ElmsBannerTone.Error)
        }
    }
}

@Composable
private fun ServiceChargeRow(
    charge: ServiceCharge,
    downloadingServiceReceiptId: Long?,
    onShareServiceReceiptPdf: (ServiceChargeReceipt) -> Unit,
    onOpenPaymentResult: (String) -> Unit,
) {
    var recordsExpanded by remember(charge.id) { mutableStateOf(false) }
    val ink = linkInk()

    Column(modifier = Modifier.padding(vertical = 10.dp)) {
        FineAmount("Service", charge.description, Modifier.fillMaxWidth(), bold = true)
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            FineAmount("Assessed", formatPeso(charge.assessed), Modifier.weight(1f))
            FineAmount("Paid", formatPeso(charge.paid), Modifier.weight(1f))
            FineAmount("Balance", formatPeso(charge.balance), Modifier.weight(1f), bold = true)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text("Status", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        StatusBadge(charge.status.ifBlank { "Unknown" })

        if (charge.balance > 0 && !charge.status.equals("Cancelled", ignoreCase = true)) {
            val targetId = charge.id.toIntOrNull()
            if (targetId != null && targetId > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                PaymentActionSection(
                    kind = PaymentKind.Other,
                    targetId = targetId,
                    title = charge.description,
                    allowNew = true,
                    onOpenPaymentResult = onOpenPaymentResult,
                )
            }
        }

        if (charge.receipts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 48.dp)
                    .clip(ShapeXl)
                    .clickable(role = Role.Button, onClick = { recordsExpanded = !recordsExpanded })
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Payment records (${charge.receipts.size})",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ink,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (recordsExpanded) Lucide.ChevronUp else Lucide.ChevronDown,
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (recordsExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    charge.receipts.forEach { receipt ->
                        val label = "${receipt.receiptNumber} · ${formatPeso(receipt.amountPaid)} · ${receipt.status}"
                        PortalButton(
                            text = if (downloadingServiceReceiptId == receipt.servicePaymentId) "Preparing PDF…" else label,
                            onClick = { onShareServiceReceiptPdf(receipt) },
                            variant = PortalButtonVariant.Secondary,
                            enabled = downloadingServiceReceiptId == null,
                            loading = downloadingServiceReceiptId == receipt.servicePaymentId,
                            leadingIcon = Lucide.Download,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FineAmount(label: String, value: String, modifier: Modifier = Modifier, bold: Boolean = false) {
    Column(modifier = modifier) {
        Text(label, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(
            value,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
        )
    }
}

@Composable
private fun FineReceiptsSection(
    receipts: List<FineReceipt>,
    loadError: String?,
    downloadingId: String?,
    actionError: String?,
    onSharePdf: (FineReceipt) -> Unit,
) {
    SectionCard {
        Text("Digital receipts", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        when {
            loadError != null && receipts.isEmpty() -> ElmsBanner(message = loadError, tone = ElmsBannerTone.Error)
            receipts.isEmpty() -> Text(
                "No cash receipts yet.",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                fontSize = 14.sp
            )
            else -> receipts.forEachIndexed { index, receipt ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Column(modifier = Modifier.padding(vertical = 10.dp)) {
                    Text(receipt.number, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Text(
                        "${formatDateMedium(receipt.receivedOn)} · ${receipt.method}",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(formatPeso(receipt.amount), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    if (receipt.status.isNotBlank()) {
                        StatusBadge(receipt.status)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    PortalButton(
                        text = if (downloadingId == receipt.id) "Preparing PDF…" else "Share PDF",
                        onClick = { onSharePdf(receipt) },
                        variant = PortalButtonVariant.Secondary,
                        enabled = downloadingId == null,
                        loading = downloadingId == receipt.id,
                        leadingIcon = Lucide.Download,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        if (actionError != null) {
            Spacer(modifier = Modifier.height(8.dp))
            ElmsBanner(message = actionError, tone = ElmsBannerTone.Error)
        }
    }
}

/** Same rule as the web's StudentFinesPage: conduct violations get their own table. */
internal fun FineRecord.isViolationFine(): Boolean =
    type == "Infraction" || typeLabel.contains("violation", ignoreCase = true)

private fun LazyListScope.fineSection(
    title: String,
    subtitle: String,
    rows: List<FineRecord>,
    emptyTitle: String,
    loading: Boolean,
    failed: Boolean,
    onOpenPaymentResult: (String) -> Unit,
) {
    item(key = "header-$title") {
        Column {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f), fontSize = 13.sp)
        }
    }
    when {
        loading -> item(key = "loading-$title") { ElmsLoadingBlock() }
        rows.isEmpty() && failed -> Unit
        rows.isEmpty() -> item(key = "empty-$title") { ElmsEmptyState(title = emptyTitle, description = "") }
        else -> items(rows, key = { it.id }) { fine -> FineRow(fine = fine, onOpenPaymentResult = onOpenPaymentResult) }
    }
}

internal fun unpaidPaymentTargetSnapshots(
    fines: List<FineRecord>,
    serviceCharges: List<ServiceCharge>,
): List<Pair<PaymentTargetKey, Double>> = buildList {
    fines.forEach { fine ->
        if (fine.balance > 0) {
            val kind = if (fine.fineId != null) PaymentKind.Fine else PaymentKind.LostBook
            val targetId = fine.fineId ?: fine.lostBookReportId
            if (targetId != null && targetId > 0) {
                add(PaymentTargetKey(kind, targetId) to fine.balance)
            }
        }
    }
    serviceCharges.forEach { charge ->
        if (charge.balance > 0 && !charge.status.equals("Cancelled", ignoreCase = true)) {
            val targetId = charge.id.toIntOrNull()
            if (targetId != null && targetId > 0) {
                add(PaymentTargetKey(PaymentKind.Other, targetId) to charge.balance)
            }
        }
    }
}.distinct()

internal suspend fun loadUnpaidPaymentOptions(
    repository: LibraryRepository,
    targets: List<PaymentTargetKey>,
) {
    if (!repository.session.isAuthenticated || targets.isEmpty()) return
    val semaphore = Semaphore(4)
    coroutineScope {
        targets.map { target ->
            async {
                semaphore.withPermit {
                    reloadPaymentOptionsSafely(repository, target.kind, target.targetId)
                }
            }
        }.awaitAll()
    }
}
