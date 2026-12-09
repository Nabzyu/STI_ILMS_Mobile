package com.example.stismartlib.ui.dashboard.account

import com.composables.icons.lucide.*

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.stismartlib.data.LiveRefresh
import com.example.stismartlib.data.StatusTone
import com.example.stismartlib.data.models.FineRecord
import com.example.stismartlib.data.models.ServiceCharge
import com.example.stismartlib.data.orNullOnFailure
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.ElmsEmptyState
import com.example.stismartlib.ui.components.ElmsLoadingBlock
import com.example.stismartlib.ui.components.ElmsPullRefresh
import com.example.stismartlib.ui.components.PageHeader
import com.example.stismartlib.ui.components.SectionCard
import com.example.stismartlib.ui.components.StatCard
import com.example.stismartlib.ui.components.StatusBadge
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.example.stismartlib.data.models.FineReceipt
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.files.sharePdf
import com.example.stismartlib.ui.format.formatDateMedium
import com.example.stismartlib.ui.format.formatManilaDateTime
import com.example.stismartlib.ui.format.formatPeso
import kotlinx.coroutines.launch

@Composable
fun FinesScreen() {
    val repository = rememberLibraryRepository()
    val fines = repository.fines
    val loading = repository.isLoading && fines.isEmpty()
    var refreshError by remember { mutableStateOf<String?>(null) }
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var receiptError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val summary = repository.fineSummary
    val outstanding = summary?.outstanding ?: 0.0

    var chargesLoaded by remember { mutableStateOf(false) }
    // Service charges fail on their own (the section shows its own error), so they never block the fines.
    val reload: suspend () -> Unit = {
        orNullOnFailure { repository.loadServiceCharges() }
        chargesLoaded = true
        repository.loadFines()
    }

    // The web refreshes payments on a 30 s timer while the page is visible.
    LiveRefresh(accountId = repository.session.accountId, everyMs = 30_000L, load = reload)

    ElmsPullRefresh(
        onRefresh = reload,
        onRefreshError = { refreshError = it },
    ) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                PageHeader(
                    eyebrow = "Account payments",
                    title = "Library fines",
                    description = "Review overdue fines and replacement charges, or settle in cash at the counter.",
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
                // The web also points to Pay and Transactions; the app has neither yet, so only the counter is named.
                ElmsBanner(
                    tone = ElmsBannerTone.Info,
                    title = "How to pay",
                    message = "Bring your school ID to pay in cash at the library counter.",
                )
            }
            item {
                Column {
                    Text("Fine and replacement-charge history", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(
                        "All overdue fines, infractions, and replacement charges on your account",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        fontSize = 13.sp,
                    )
                }
            }
            when {
                loading -> item { ElmsLoadingBlock() }
                fines.isEmpty() && (repository.finesError != null || refreshError != null) -> Unit
                fines.isEmpty() -> item { ElmsEmptyState(title = "You have no fine records.", description = "") }
                else -> items(fines, key = { it.id }) { fine -> FineRow(fine) }
            }
            item {
                ServiceChargesSection(
                    charges = repository.serviceCharges,
                    error = repository.serviceChargesError,
                    loading = !chargesLoaded,
                )
            }
            item {
                FineReceiptsSection(
                    receipts = repository.fineReceipts,
                    loadError = repository.fineReceiptsError,
                    downloadingId = downloadingId,
                    actionError = receiptError,
                    onSharePdf = { receipt ->
                        if (downloadingId != null) return@FineReceiptsSection
                        downloadingId = receipt.id
                        receiptError = null
                        scope.launch {
                            try {
                                val bytes = repository.loadFineReceiptPdf(receipt.id)
                                sharePdf(context, bytes, "${receipt.number}.pdf", "Share receipt PDF")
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
private fun FineRow(fine: FineRecord) {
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
    }
}

@Composable
private fun ServiceChargesSection(charges: List<ServiceCharge>, error: String?, loading: Boolean) {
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
