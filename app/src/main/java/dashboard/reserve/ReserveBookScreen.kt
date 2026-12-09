package com.example.stismartlib.ui.dashboard.reserve

import com.composables.icons.lucide.*

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.stismartlib.data.models.BorrowingSchedule
import com.example.stismartlib.data.models.Reservation
import com.example.stismartlib.data.models.reservationStageLabel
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
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.format.formatDateMedium
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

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
    onBrowseCatalog: () -> Unit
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
    var pendingCancel by remember { mutableStateOf<Reservation?>(null) }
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

    val target = pendingCancel
    if (target != null) {
        val noun = if (target.isCartHandover) "request" else "reservation"
        AlertDialog(
            onDismissRequest = { pendingCancel = null },
            title = { Text("Cancel $noun?") },
            text = {
                Text(
                    "Cancel your $noun for \"${target.book.title}\"?" +
                        if (target.showsQueuePosition) " You will lose your place in the queue." else ""
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = target.id
                        pendingCancel = null
                        scope.launch {
                            runCatching { repository.cancelReservation(id) }
                        }
                    }
                ) { Text("Cancel $noun", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingCancel = null }) { Text("Keep $noun") }
            }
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PageHeader(
                    eyebrow = "My library",
                    title = "Book reservations",
                    description = "Track your waiting list and claim books at the counter when ready.",
                    action = {
                        PortalButton(text = "Find a book", onClick = onBrowseCatalog, leadingIcon = Lucide.Search)
                    }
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
                item {
                    ElmsBanner(message = loadError, tone = ElmsBannerTone.Error)
                }
            }
            if (refreshError != null) {
                item {
                    ElmsBanner(message = refreshError.orEmpty(), tone = ElmsBannerTone.Error)
                }
            }
            when {
                loading -> item { ElmsLoadingBlock() }
                loadFailed -> Unit
                reservations.isEmpty() -> item {
                    ElmsEmptyState(
                        title = "No reservations",
                        description = "Reserve unavailable books from the catalog.",
                        actionLabel = "Find a book",
                        onAction = onBrowseCatalog
                    )
                }
                else -> items(reservations, key = { it.id }) { reservation ->
                    ReservationCard(
                        reservation = reservation,
                        onCancel = { pendingCancel = reservation },
                    )
                }
            }
            item {
                PortalButton(
                    text = "Back",
                    onClick = onBack,
                    variant = PortalButtonVariant.Ghost
                )
            }
        }
    }
}

@Composable
private fun ReservationCard(
    reservation: Reservation,
    onCancel: () -> Unit,
) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(
                Lucide.BookMarked,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
                    .padding(10.dp)
            )
            Spacer(modifier = Modifier.size(8.dp))
            StatusBadge(
                reservation.statusBadgeLabel,
                warning = !reservation.isReadyForPickup && reservation.isCancellable,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            if (reservation.isCartHandover) "Cart handover #${reservation.id}" else "Reservation #${reservation.id}",
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
            fontSize = 12.sp,
        )
        Text(
            reservation.book.title,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
        )
        Text(
            "Requested ${formatDateMedium(reservation.dateReserved)}",
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))
        MetaRow("Condition", reservation.conditionStatus ?: "Awaiting copy assignment")
        Text(
            reservation.instructionsText,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
            fontSize = 13.sp,
        )
        if (reservation.showsQueuePosition) MetaRow("Queue", "#${reservation.queuePosition}")
        val deadline = reservation.pickupDeadline
        if (deadline != null) {
            MetaRow("Pickup by", formatDateMedium(deadline))
        } else if (reservation.showsPickupTimerNotStarted) {
            Text(
                "Pickup timer not started.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
            )
        }
        if (!reservation.barcode.isNullOrBlank()) MetaRow("Assigned copy", reservation.barcode)
        if (reservation.emailDelayed) {
            Text(
                "Email notice is delayed. Your request and in-app updates are saved.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
        }
        if (reservation.events.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Request history",
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
            reservation.events.forEach { event ->
                MetaRow(reservationStageLabel(event.status), event.at?.let { formatDateMedium(it) } ?: "—")
            }
        }
        if (reservation.isCancellable) {
            Spacer(modifier = Modifier.height(12.dp))
            PortalButton(
                text = "Cancel request",
                onClick = onCancel,
                variant = PortalButtonVariant.Secondary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
        )
        Text(
            value,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
        )
    }
}
