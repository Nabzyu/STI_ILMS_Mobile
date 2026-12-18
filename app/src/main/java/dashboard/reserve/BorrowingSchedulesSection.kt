package com.example.stismartlib.ui.dashboard.reserve

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.stismartlib.data.models.BorrowingSchedule
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.ElmsSectionCard
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.format.formatPickupDateLabel
import kotlinx.coroutines.CancellationException

/**
 * Visible rows for the "Scheduled borrowing" section (`BorrowingSchedules.tsx:68`):
 * prepared schedules move into the Requests & reservations list below with `scheduledPickupDate`.
 */
internal fun visibleBorrowingSchedules(items: List<BorrowingSchedule>): List<BorrowingSchedule> =
    items.filter { !it.isPrepared }

internal data class CancelActionState(
    val busy: Boolean = false,
    val error: String? = null,
    val completed: Boolean = false,
)

/**
 * Runs a schedule or reservation cancellation while keeping the dialog open with a sanitized
 * inline error on failure and always rethrowing [CancellationException].
 */
internal suspend fun runCancelAction(
    state: CancelActionState,
    fallback: String,
    action: suspend () -> Unit,
): CancelActionState = try {
    action()
    state.copy(busy = false, error = null, completed = true)
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    state.copy(
        busy = false,
        error = userFacingMessage(error, fallback),
        completed = false,
    )
}

/**
 * "Scheduled borrowing" section stacked above Requests & reservations (`BorrowingSchedules.tsx`).
 * Hidden completely when there are no visible schedules and no error.
 */
fun LazyListScope.borrowingSchedulesItems(
    schedules: List<BorrowingSchedule>,
    error: String?,
    busy: Boolean,
    onCancelClick: (BorrowingSchedule) -> Unit,
) {
    val visible = visibleBorrowingSchedules(schedules)
    if (visible.isEmpty() && error == null) return

    item(key = "scheduled-borrowing-header") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Scheduled borrowing",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Pending schedules do not hold a copy. Preparation starts one open library day before pickup, subject to availability and your borrowing allowance. Prepared schedules appear with your book requests below.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (error != null) {
        item(key = "scheduled-borrowing-error") {
            ElmsBanner(message = error, tone = ElmsBannerTone.Error)
        }
    }
    items(visible, key = { "schedule-${it.id}" }) { schedule ->
        ElmsSectionCard(contentPadding = 12.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = schedule.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Preferred pickup: ${formatPickupDateLabel(schedule.pickupDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusBadge(
                    label = schedule.statusBadgeLabel,
                    warning = schedule.normalizedStatus == "unfulfilled",
                )
            }
            if (!schedule.reason.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = schedule.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (schedule.isPending) {
                Spacer(modifier = Modifier.height(12.dp))
                PortalButton(
                    text = "Cancel schedule",
                    onClick = { onCancelClick(schedule) },
                    variant = PortalButtonVariant.Secondary,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun CancelScheduleDialog(
    schedule: BorrowingSchedule,
    state: CancelActionState,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!state.busy) onDismiss() },
        title = { Text("Cancel this schedule?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${schedule.title} — ${formatPickupDateLabel(schedule.pickupDate)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "This frees one scheduled borrowing slot immediately.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.error?.let { message ->
                    ElmsBanner(message = message, tone = ElmsBannerTone.Error)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !state.busy,
            ) {
                Text("Keep schedule")
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !state.busy,
            ) {
                Text(
                    text = if (state.busy) "Cancelling…" else "Confirm cancellation",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
    )
}
