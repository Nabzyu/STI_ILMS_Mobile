package com.example.stismartlib.ui.dashboard.reserve

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MapPin
import com.composables.icons.lucide.Search
import com.example.stismartlib.data.models.BorrowingSchedule
import com.example.stismartlib.data.models.Reservation
import com.example.stismartlib.data.models.reservationStageLabel
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.ElmsEmptyState
import com.example.stismartlib.ui.components.ElmsLoadingBlock
import com.example.stismartlib.ui.components.ElmsPillTab
import com.example.stismartlib.ui.components.ElmsPullRefresh
import com.example.stismartlib.ui.components.ElmsSectionCard
import com.example.stismartlib.ui.components.PageHeader
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.dashboard.components.BookCoverPlaceholder
import com.example.stismartlib.ui.format.formatDateMedium
import com.example.stismartlib.ui.format.formatDateTimeOrDate
import com.example.stismartlib.ui.format.formatPickupDateLabel
import com.example.stismartlib.ui.format.parseServerInstant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.ZoneId

private val ManilaZone: ZoneId = ZoneId.of("Asia/Manila")

/**
 * Splits reservations into `(active, history)` lists matching `StudentReservations.tsx:23`:
 * - Request history: `claimed`, `cancelled`, `expired`
 * - Active requests: everything else, so an unrecognised server status stays visible (cancel stays gated
 *   on [Reservation.isActiveRequest]).
 */
internal fun partitionReservations(
    items: List<Reservation>,
): Pair<List<Reservation>, List<Reservation>> =
    items.filterNot { it.isHistoryRequest } to items.filter { it.isHistoryRequest }

/**
 * Formats a `waitingExpiresAt` ISO timestamp or date string as a Manila medium date (e.g. "Dec 16, 2026"),
 * matching `StudentReservations.tsx:16` (`day()`).
 */
internal fun formatWaitingExpiryDate(raw: String): String {
    val instant = parseServerInstant(raw)
    return if (instant != null) {
        formatDateMedium(instant.atZone(ManilaZone).toLocalDate().toString())
    } else {
        formatDateMedium(raw)
    }
}

/**
 * Runs both requests and scheduled-borrowing loaders concurrently so a failure in one never
 * blocks or hides the other (D-12). Rethrows only if both fail (e.g. offline pull-to-refresh).
 */
internal suspend fun loadRequestsAndSchedulesInParallel(
    loadSchedules: suspend () -> Unit,
    loadReservations: suspend () -> Unit,
) = coroutineScope {
    val schedulesError = async {
        try {
            loadSchedules()
            null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            error
        }
    }
    val reservationsError = async {
        try {
            loadReservations()
            null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            error
        }
    }
    val errors = listOfNotNull(schedulesError.await(), reservationsError.await())
    if (errors.size == 2) throw errors.first()
}

@Composable
fun ReserveBookScreen(
    onBack: () -> Unit,
    onBrowseCatalog: () -> Unit,
    onViewLocation: (titleId: String) -> Unit = {},
) {
    val repository = rememberLibraryRepository()
    val scope = rememberCoroutineScope()
    val reservations = repository.reservations
    val schedules = repository.borrowingSchedules
    val loading = repository.isLoading && reservations.isEmpty()
    var refreshError by remember { mutableStateOf<String?>(null) }
    val loadError = repository.reservationsError.takeIf { reservations.isEmpty() && refreshError == null }
    // A failed load says nothing about the list, so the empty state stays hidden while a banner explains the failure.
    val loadFailed = reservations.isEmpty() && (loadError != null || refreshError != null)

    var viewTab by rememberSaveable { mutableStateOf("active") }
    val (activeItems, historyItems) = partitionReservations(reservations)
    val filtered = if (viewTab == "history") historyItems else activeItems

    var pendingCancel by remember { mutableStateOf<Reservation?>(null) }
    var cancelRequestState by remember { mutableStateOf(CancelActionState()) }
    var pendingScheduleCancel by remember { mutableStateOf<BorrowingSchedule?>(null) }
    var scheduleCancelState by remember { mutableStateOf(CancelActionState()) }

    LaunchedEffect(Unit) {
        if (repository.session.isAuthenticated) {
            try {
                loadRequestsAndSchedulesInParallel(
                    loadSchedules = { repository.loadBorrowingSchedules() },
                    loadReservations = { repository.loadReservations() },
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Individual loaders already recorded borrowingSchedulesError / reservationsError.
            }
        }
    }

    val scheduleTarget = pendingScheduleCancel
    if (scheduleTarget != null) {
        CancelScheduleDialog(
            schedule = scheduleTarget,
            state = scheduleCancelState,
            onDismiss = {
                pendingScheduleCancel = null
                scheduleCancelState = CancelActionState()
            },
            onConfirm = {
                if (scheduleCancelState.busy) return@CancelScheduleDialog
                scheduleCancelState = scheduleCancelState.copy(busy = true, error = null)
                scope.launch {
                    val result = runCancelAction(
                        state = scheduleCancelState,
                        fallback = "The schedule could not be cancelled.",
                    ) {
                        repository.cancelBorrowingSchedule(scheduleTarget.id)
                    }
                    if (result.completed) {
                        pendingScheduleCancel = null
                        scheduleCancelState = CancelActionState()
                    } else {
                        scheduleCancelState = result
                    }
                }
            },
        )
    }

    val requestTarget = pendingCancel
    if (requestTarget != null) {
        CancelRequestDialog(
            reservation = requestTarget,
            state = cancelRequestState,
            onDismiss = {
                pendingCancel = null
                cancelRequestState = CancelActionState()
            },
            onConfirm = {
                if (cancelRequestState.busy) return@CancelRequestDialog
                cancelRequestState = cancelRequestState.copy(busy = true, error = null)
                scope.launch {
                    val result = runCancelAction(
                        state = cancelRequestState,
                        fallback = "The request could not be cancelled.",
                    ) {
                        repository.cancelReservation(requestTarget.id)
                    }
                    if (result.completed) {
                        pendingCancel = null
                        cancelRequestState = CancelActionState()
                    } else {
                        cancelRequestState = result
                    }
                }
            },
        )
    }

    ElmsPullRefresh(
        onRefresh = {
            refreshError = null
            loadRequestsAndSchedulesInParallel(
                loadSchedules = { repository.loadBorrowingSchedules() },
                loadReservations = { repository.loadReservations() },
            )
        },
        onRefreshError = { refreshError = it },
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "requests-header") {
                PageHeader(
                    eyebrow = "My library",
                    title = "Requests & reservations",
                    description = "Track carts awaiting handover and reservations for unavailable books. Reservation pickup timers start only when staff mark a copy ready.",
                    action = {
                        PortalButton(
                            text = "Find a book",
                            onClick = onBrowseCatalog,
                            leadingIcon = Lucide.Search,
                        )
                    },
                )
            }
            borrowingSchedulesItems(
                schedules = schedules,
                error = repository.borrowingSchedulesError,
                busy = scheduleCancelState.busy,
                onCancelClick = { schedule ->
                    scheduleCancelState = CancelActionState()
                    pendingScheduleCancel = schedule
                },
            )
            if (loadError != null) {
                item(key = "reservations-load-error") {
                    ElmsBanner(message = loadError, tone = ElmsBannerTone.Error)
                }
            }
            if (refreshError != null) {
                item(key = "reservations-refresh-error") {
                    ElmsBanner(message = refreshError.orEmpty(), tone = ElmsBannerTone.Error)
                }
            }
            item(key = "requests-tabs") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ElmsPillTab(
                        label = "Active requests",
                        selected = viewTab == "active",
                        onClick = { viewTab = "active" },
                        count = activeItems.size,
                    )
                    ElmsPillTab(
                        label = "Request history",
                        selected = viewTab == "history",
                        onClick = { viewTab = "history" },
                        count = historyItems.size,
                    )
                }
            }
            when {
                loading -> item(key = "reservations-loading") { ElmsLoadingBlock() }
                loadFailed -> Unit
                filtered.isEmpty() -> item(key = "reservations-empty") {
                    ElmsEmptyState(
                        title = "No requests in this view",
                        description = "No requests in this view. Choose Find a book to browse the catalog.",
                        actionLabel = "Find a book",
                        onAction = onBrowseCatalog,
                    )
                }
                else -> items(filtered, key = { "request-${it.id}" }) { reservation ->
                    ReservationCard(
                        reservation = reservation,
                        cancelBusy = cancelRequestState.busy,
                        onViewLocation = onViewLocation,
                        onCancel = {
                            cancelRequestState = CancelActionState()
                            pendingCancel = reservation
                        },
                    )
                }
            }
            item(key = "requests-back") {
                PortalButton(
                    text = "Back",
                    onClick = onBack,
                    variant = PortalButtonVariant.Ghost,
                )
            }
        }
    }
}

@Composable
private fun CancelRequestDialog(
    reservation: Reservation,
    state: CancelActionState,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!state.busy) onDismiss() },
        title = { Text("Cancel this book request?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = reservation.book.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Cancelling frees your borrowing slot and releases your place in the queue.",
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
                Text("Keep request")
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !state.busy,
            ) {
                Text(
                    text = if (state.busy) "Cancelling…" else "Cancel request",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
    )
}

@Composable
private fun ReservationCard(
    reservation: Reservation,
    cancelBusy: Boolean,
    onViewLocation: (titleId: String) -> Unit,
    onCancel: () -> Unit,
) {
    var historyExpanded by remember(reservation.id) { mutableStateOf(false) }
    val requestedText = reservation.dateReserved.takeIf { it.isNotBlank() }?.let { formatDateTimeOrDate(it) } ?: "—"
    val hasValidTitleId = reservation.book.id.toIntOrNull()?.let { it > 0 } == true

    ElmsSectionCard(contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            BookCoverPlaceholder(
                title = reservation.book.title,
                color = Color(reservation.book.coverColor),
                modifier = Modifier.size(56.dp),
                imageUrl = reservation.book.coverImageUrl,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = reservation.book.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Current condition: ${reservation.conditionStatus ?: "Awaiting copy assignment"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (reservation.isCartHandover) "Cart handover" else "Reservation",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Requested $requestedText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusBadge(
                label = reservation.statusBadgeLabel,
                warning = !reservation.isReadyForPickup && reservation.isCancellable,
            )
            if (reservation.showsQueuePosition) {
                Text(
                    text = "Queue position #${reservation.queuePosition}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = reservation.instructionsText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .fillMaxWidth()
                .clip(ShapeXl)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(12.dp),
        )

        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!reservation.scheduledPickupDate.isNullOrBlank()) {
                Text(
                    text = "Scheduled pickup: ${formatPickupDateLabel(reservation.scheduledPickupDate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val deadline = reservation.pickupDeadline
            if (deadline != null) {
                Text(
                    text = "Pickup deadline: ${formatDateTimeOrDate(deadline)} (Philippine time)",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            } else if (reservation.showsPickupTimerNotStarted) {
                Text(
                    text = "Pickup timer not started.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!reservation.waitingExpiresAt.isNullOrBlank()) {
                Text(
                    text = "Expires on ${formatWaitingExpiryDate(reservation.waitingExpiresAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!reservation.barcode.isNullOrBlank()) {
                Text(
                    text = "Assigned copy: ${reservation.barcode}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (reservation.emailDelayed) {
                Text(
                    text = "Email notice is delayed. Your request and in-app updates are saved.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (reservation.events.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 48.dp)
                    .clip(ShapeXl)
                    .clickable { historyExpanded = !historyExpanded }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Request history",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = linkInk(),
                )
                Icon(
                    imageVector = if (historyExpanded) Lucide.ChevronUp else Lucide.ChevronDown,
                    contentDescription = if (historyExpanded) "Collapse request history" else "Expand request history",
                    tint = linkInk(),
                    modifier = Modifier.size(18.dp),
                )
            }
            if (historyExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    reservation.events.forEach { event ->
                        val eventTime = event.at?.takeIf { it.isNotBlank() }?.let { formatDateTimeOrDate(it) } ?: "—"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = reservationStageLabel(event.status),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = eventTime,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        if (hasValidTitleId || reservation.isCancellable) {
            Spacer(modifier = Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasValidTitleId) {
                    PortalButton(
                        text = "View location",
                        onClick = { onViewLocation(reservation.book.id) },
                        variant = PortalButtonVariant.Secondary,
                        leadingIcon = Lucide.MapPin,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (reservation.isCancellable) {
                    PortalButton(
                        text = "Cancel request",
                        onClick = onCancel,
                        variant = PortalButtonVariant.Secondary,
                        enabled = !cancelBusy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
