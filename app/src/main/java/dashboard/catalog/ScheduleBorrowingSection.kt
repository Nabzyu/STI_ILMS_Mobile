package com.example.stismartlib.ui.dashboard.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.stismartlib.data.models.BorrowingSchedule
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.ElmsLoadingBlock
import com.example.stismartlib.ui.components.ElmsSectionCard
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.ShapePill
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.format.formatDateMedium
import com.example.stismartlib.ui.format.formatPickupDateLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.UUID

const val MAX_PENDING_SCHEDULES = 2

internal data class ScheduleFormState(
    val titleId: String = "",
    val loading: Boolean = true,
    val available: Boolean = true,
    val dates: List<String> = emptyList(),
    val semesterEnd: String? = null,
    val selectedDate: String = "",
    val pendingSchedules: List<BorrowingSchedule> = emptyList(),
    val error: String? = null,
    val busy: Boolean = false,
    val saved: Boolean = false,
    val confirming: Boolean = false,
) {
    val duplicate: BorrowingSchedule?
        get() = pendingSchedules.firstOrNull { it.isPending && titleId.isNotBlank() && it.titleId == titleId }

    val limitReached: Boolean
        get() = duplicate == null && pendingSchedules.count { it.isPending } >= MAX_PENDING_SCHEDULES

    val duplicateTitle: String
        get() = "You already have a pending schedule for this book"

    val limitTitle: String
        get() = "Scheduled borrowing limit reached (${pendingSchedules.count { it.isPending }} of $MAX_PENDING_SCHEDULES pending)"

    val unavailableMessage: String?
        get() = if (!available) "Scheduled borrowing is not available yet." else null

    val emptyDatesMessage: String?
        get() = if (available && !loading && error == null && dates.isEmpty()) {
            "No open pickup dates are available this semester."
        } else {
            null
        }

    val canReview: Boolean
        get() = !busy && available && duplicate == null && !limitReached && selectedDate in dates
}

/**
 * Evaluates whether the patron has an unpaid scheduling-blocking balance (fines or confirmed
 * unpaid lost-book charges). Uses server `cart-state` `outstandingBalance` whenever loaded,
 * falling back to `maxOf(clearance.totalOutstanding, unpaidFinesTotal)` before it loads.
 */
internal fun hasUnpaidSchedulingBalance(
    cartOutstandingBalance: Double?,
    clearanceTotalOutstanding: Double?,
    unpaidFinesTotal: Double,
): Boolean = (cartOutstandingBalance ?: maxOf(clearanceTotalOutstanding ?: 0.0, unpaidFinesTotal)) > 0.0

/** Exact web guard reason blocking scheduled borrowing triggers (D-04). */
internal fun scheduleBlockReason(
    libraryClosed: Boolean,
    hasUnpaidFines: Boolean,
): String? = when {
    libraryClosed -> "Library is currently closed"
    hasUnpaidFines -> "Settle unpaid fines before scheduling"
    else -> null
}

/**
 * Generates a `clientRequestId` UUID once per `(titleId, pickupDate)` and reuses it across retries;
 * regenerates only when the chosen pickup date changes or the stored key is blank.
 */
internal fun nextScheduleRequestId(
    currentDate: String,
    currentKey: String,
    targetDate: String,
    generator: () -> String = { UUID.randomUUID().toString() },
): Pair<String, String> =
    if (currentDate == targetDate && currentKey.isNotBlank()) {
        currentDate to currentKey
    } else {
        targetDate to generator()
    }

internal suspend fun submitScheduledBorrowing(
    state: ScheduleFormState,
    submit: suspend () -> BorrowingSchedule,
): ScheduleFormState = try {
    submit()
    state.copy(busy = false, saved = true, confirming = false, error = null)
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    state.copy(
        busy = false,
        error = userFacingMessage(error, "The schedule could not be saved."),
    )
}

/** Inline per-book scheduled borrowing form matching web's `ScheduleBorrowingForm.tsx`. */
@Composable
fun ScheduleBorrowingSection(
    titleId: String,
    title: String,
    onClose: () -> Unit,
    onViewReservations: () -> Unit,
) {
    val repository = rememberLibraryRepository()
    val scope = rememberCoroutineScope()
    var savedSelectedDate by rememberSaveable(titleId) { mutableStateOf("") }
    var keyDate by rememberSaveable(titleId) { mutableStateOf("") }
    var keyValue by rememberSaveable(titleId) { mutableStateOf("") }
    var state by remember(titleId) {
        mutableStateOf(ScheduleFormState(titleId = titleId, selectedDate = savedSelectedDate))
    }

    LaunchedEffect(titleId) {
        state = state.copy(loading = true, error = null)
        try {
            val result = coroutineScope {
                val datesDeferred = async { repository.loadBorrowingScheduleDates() }
                val mineDeferred = async {
                    try {
                        repository.loadBorrowingSchedules()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // Mirrors ScheduleBorrowingForm.tsx:42 — a schedule list failure must not block loading dates.
                    }
                }
                val datesResult = datesDeferred.await()
                mineDeferred.await()
                datesResult
            }
            val validSelected = savedSelectedDate.takeIf { it in result.dates }.orEmpty()
            savedSelectedDate = validSelected
            state = state.copy(
                loading = false,
                available = result.available,
                dates = result.dates,
                semesterEnd = result.semesterEnd,
                selectedDate = validSelected,
                pendingSchedules = repository.borrowingSchedules.filter { it.isPending },
                error = if (result.available) null else "Scheduled borrowing is not available yet.",
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            state = state.copy(
                loading = false,
                error = userFacingMessage(error, "Pickup dates could not be loaded."),
            )
        }
    }

    ScheduleBorrowingContent(
        title = title,
        state = state,
        onSelectDate = { date ->
            if (!state.busy) {
                savedSelectedDate = date
                state = state.copy(selectedDate = date, error = null)
            }
        },
        onReview = {
            if (state.canReview) {
                state = state.copy(confirming = true, error = null)
            }
        },
        onDismissConfirm = {
            if (!state.busy) {
                state = state.copy(confirming = false, error = null)
            }
        },
        onConfirmSave = {
            if (!state.busy && state.selectedDate in state.dates) {
                val (nextDate, nextKey) = nextScheduleRequestId(keyDate, keyValue, state.selectedDate)
                keyDate = nextDate
                keyValue = nextKey
                state = state.copy(busy = true, error = null)
                scope.launch {
                    val next = submitScheduledBorrowing(state) {
                        repository.createBorrowingSchedule(titleId, state.selectedDate, nextKey)
                    }
                    // Spent key: reusing it for the same date after a cancel could replay the cancelled schedule.
                    if (next.saved) {
                        keyDate = ""
                        keyValue = ""
                    }
                    state = next.copy(
                        pendingSchedules = repository.borrowingSchedules.filter { it.isPending },
                    )
                }
            }
        },
        onClose = onClose,
        onViewReservations = onViewReservations,
    )
}

@Composable
internal fun ScheduleBorrowingContent(
    title: String,
    state: ScheduleFormState,
    onSelectDate: (String) -> Unit,
    onReview: () -> Unit,
    onDismissConfirm: () -> Unit,
    onConfirmSave: () -> Unit,
    onClose: () -> Unit,
    onViewReservations: () -> Unit,
) {
    ElmsSectionCard {
        Text(
            text = "Schedule borrowing",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "We’ll try to prepare a copy for this date. Wait for a ready-for-pickup notice before visiting the counter.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Choose within the next seven open days. Up to $MAX_PENDING_SCHEDULES pending schedules are allowed (separate from your borrowing limit). Existing reservations keep priority.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val bannerError = state.error ?: state.unavailableMessage
        if (bannerError != null && !state.confirming) {
            Spacer(modifier = Modifier.height(12.dp))
            ElmsBanner(message = bannerError, tone = ElmsBannerTone.Error)
        }

        Spacer(modifier = Modifier.height(12.dp))

        val duplicate = state.duplicate
        when {
            state.saved -> {
                ElmsBanner(
                    message = "Schedule saved for ${formatPickupDateLabel(state.selectedDate)}. No copy is held yet.",
                    tone = ElmsBannerTone.Success,
                )
                Spacer(modifier = Modifier.height(12.dp))
                PortalButton(
                    text = "View requests & reservations",
                    onClick = onViewReservations,
                    variant = PortalButtonVariant.Secondary,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                PortalButton(
                    text = "Close schedule",
                    onClick = onClose,
                    variant = PortalButtonVariant.Ghost,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            state.loading -> {
                ElmsLoadingBlock()
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Loading open pickup dates…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            duplicate != null -> {
                ElmsBanner(
                    title = state.duplicateTitle,
                    message = "Scheduled pickup: ${formatPickupDateLabel(duplicate.pickupDate)}. Cancel it first if you need a different date.",
                    tone = ElmsBannerTone.Warning,
                )
                Spacer(modifier = Modifier.height(12.dp))
                PortalButton(
                    text = "View requests & reservations",
                    onClick = onViewReservations,
                    variant = PortalButtonVariant.Secondary,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                PortalButton(
                    text = "Cancel",
                    onClick = onClose,
                    variant = PortalButtonVariant.Ghost,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            state.limitReached -> {
                ElmsBanner(
                    title = state.limitTitle,
                    message = "Cancel one of your pending schedules before booking another date.",
                    tone = ElmsBannerTone.Warning,
                )
                Spacer(modifier = Modifier.height(12.dp))
                PortalButton(
                    text = "View requests & reservations",
                    onClick = onViewReservations,
                    variant = PortalButtonVariant.Secondary,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                PortalButton(
                    text = "Cancel",
                    onClick = onClose,
                    variant = PortalButtonVariant.Ghost,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            state.available && state.dates.isNotEmpty() -> {
                Text(
                    text = "Preferred pickup date",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(state.dates, key = { it }) { date ->
                        val isSelected = state.selectedDate == date
                        PickupDateChip(
                            label = formatPickupDateLabel(date),
                            selected = isSelected,
                            enabled = !state.busy,
                            onClick = { onSelectDate(date) },
                        )
                    }
                }
                state.semesterEnd?.let { semesterEnd ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Open library days through ${formatDateMedium(semesterEnd)}, the end of this semester.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    PortalButton(
                        text = if (state.busy) "Saving…" else "Review schedule",
                        onClick = onReview,
                        enabled = state.canReview,
                        modifier = Modifier.weight(1f),
                    )
                    PortalButton(
                        text = "Cancel",
                        onClick = onClose,
                        variant = PortalButtonVariant.Ghost,
                        enabled = !state.busy,
                    )
                }
            }

            else -> {
                state.emptyDatesMessage?.let { emptyMsg ->
                    ElmsBanner(
                        message = emptyMsg,
                        tone = ElmsBannerTone.Info,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                PortalButton(
                    text = "Cancel",
                    onClick = onClose,
                    variant = PortalButtonVariant.Ghost,
                    enabled = !state.busy,
                )
            }
        }
    }

    if (state.confirming) {
        ConfirmScheduledPickupDialog(
            title = title,
            selectedDate = state.selectedDate,
            busy = state.busy,
            error = state.error,
            onConfirm = onConfirmSave,
            onCancel = onDismissConfirm,
        )
    }
}

@Composable
private fun PickupDateChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .sizeIn(minHeight = 48.dp)
            .clip(ShapePill)
            .background(bg)
            .border(1.dp, borderColor, ShapePill)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = fg,
        )
    }
}

@Composable
internal fun ConfirmScheduledPickupDialog(
    title: String,
    selectedDate: String,
    busy: Boolean,
    error: String?,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onCancel() },
        title = { Text("Confirm scheduled pickup?") },
        text = {
            Column {
                Text(
                    text = "Schedule $title for ${formatPickupDateLabel(selectedDate)}. Availability is not guaranteed.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (error != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    ElmsBanner(message = error, tone = ElmsBannerTone.Error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !busy) {
                Text(if (busy) "Saving…" else "Save schedule")
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, enabled = !busy) {
                Text("Cancel")
            }
        },
    )
}
