package com.example.stismartlib.ui.dashboard.payments

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.Lucide
import com.example.stismartlib.data.StatusTone
import com.example.stismartlib.data.formatCentavos
import com.example.stismartlib.data.models.MoneyOutRecord
import com.example.stismartlib.data.models.PaymentRecord
import com.example.stismartlib.data.models.RefundRequest
import com.example.stismartlib.data.moneyOutKeepsPaymentApplied
import com.example.stismartlib.data.moneyOutStatusLabel
import com.example.stismartlib.data.refundCanWithdraw
import com.example.stismartlib.data.refundDecisionNote
import com.example.stismartlib.data.resolveStatusTone
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.components.AppDialog
import com.example.stismartlib.ui.components.AppDialogType
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.feedback.sanitizeApiMessage
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.format.formatManilaDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val WITHDRAW_FALLBACK = "The request could not be withdrawn."

/**
 * Inline refund requests for one payment, each with the web's Withdraw request flow, then the collapsible
 * Refund history. [previewConfirmRequestId] and [previewExpanded] only open the withdraw confirm and the history in a `@Preview`.
 */
@Composable
fun RefundRequestHistory(
    payment: PaymentRecord,
    modifier: Modifier = Modifier,
    previewConfirmRequestId: String? = null,
    previewExpanded: Boolean = false,
) {
    if (payment.refundRequests.isEmpty() && payment.refunds.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (payment.refundRequests.isNotEmpty()) {
            Text(
                "Refund requests",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleSmall,
            )
            payment.refundRequests.forEach { request ->
                key(request.id) { RefundRequestItem(request, request.id == previewConfirmRequestId) }
            }
        }
        if (payment.refunds.isNotEmpty()) RefundTimeline(payment.paymentId, payment.refunds, previewExpanded)
    }
}

@Composable
private fun RefundRequestItem(request: RefundRequest, openConfirm: Boolean) {
    val repository = rememberLibraryRepository()
    val scope = rememberCoroutineScope()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var confirming by remember { mutableStateOf(openConfirm) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeXl)
            .border(1.dp, MaterialTheme.colorScheme.outline, ShapeXl)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusBadge(request.status)
            Text(
                formatCentavos(request.requestedTotalCentavos),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text("${request.reference} · ${formatManilaDateTime(request.createdAt)}", color = muted, style = MaterialTheme.typography.bodySmall)
        sanitizeApiMessage(request.reviewNote)?.let {
            Text("Librarian note: $it", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodySmall)
        }
        request.approvedTotalCentavos?.let {
            Text(
                "Approved refund: ${formatCentavos(it)} (including transaction fee)",
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (refundCanWithdraw(request)) {
            Spacer(modifier = Modifier.height(4.dp))
            PortalButton(
                text = "Withdraw request",
                onClick = { confirming = true },
                variant = PortalButtonVariant.Secondary,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }

    AppDialog(
        visible = confirming,
        onDismiss = { if (!busy) confirming = false },
        type = AppDialogType.CONFIRM,
        title = "Withdraw request",
        message = "Withdraw this request? Your payment will stay applied.",
        confirmText = if (busy) "Withdrawing…" else "Confirm withdrawal of request",
        dismissText = "Keep request",
        onConfirm = {
            // Single flight: a second tap while the call runs does nothing (D-12).
            if (!busy) {
                busy = true
                error = null
                scope.launch {
                    try {
                        repository.withdrawRefundRequest(request.id, request.version)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (e: Exception) {
                        error = userFacingMessage(e, WITHDRAW_FALLBACK)
                    } finally {
                        busy = false
                        confirming = false
                    }
                }
            }
        },
    )
}

@Composable
private fun RefundTimeline(paymentId: String, records: List<MoneyOutRecord>, startExpanded: Boolean) {
    var expanded by rememberSaveable(paymentId) { mutableStateOf(startExpanded) }
    val ink = linkInk()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .clip(ShapeXl)
            .clickable(role = Role.Button) { expanded = !expanded }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("Refund history", color = ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Icon(if (expanded) Lucide.ChevronUp else Lucide.ChevronDown, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
    }
    if (!expanded) return
    records.forEach { record ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ShapeXl)
                .border(1.dp, MaterialTheme.colorScheme.outline, ShapeXl)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val label = moneyOutStatusLabel(record.state)
                StatusBadge(label, if (record.state == "Succeeded") StatusTone.Success else resolveStatusTone(label))
                Text(formatCentavos(record.totalCentavos), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
            Text("${record.reference} · ${formatManilaDateTime(record.createdAt)}", color = muted, style = MaterialTheme.typography.bodySmall)
            Text(
                "${formatCentavos(record.principalCentavos)} payment + ${formatCentavos(record.feeCentavos)} transaction fee",
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodySmall,
            )
            Text(refundDecisionNote(record.decision), color = muted, style = MaterialTheme.typography.bodySmall)
            if (moneyOutKeepsPaymentApplied(record.state)) {
                Text("The original payment stays applied until the refund is confirmed.", color = muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
