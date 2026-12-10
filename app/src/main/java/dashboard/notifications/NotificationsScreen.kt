package com.example.stismartlib.ui.dashboard.notifications

import com.composables.icons.lucide.*

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.stismartlib.data.LiveRefresh
import com.example.stismartlib.data.NotificationIconKind
import com.example.stismartlib.data.models.NotificationItem
import com.example.stismartlib.data.notificationIconKind
import com.example.stismartlib.data.orNullOnFailure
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
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.theme.semanticColors
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.dashboard.schedule.LibraryScheduleSection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun NotificationsScreen(onBack: () -> Unit, onOpen: (String) -> Unit = {}) {
    val repository = rememberLibraryRepository()
    val notifications = repository.notifications
    val scope = rememberCoroutineScope()
    val loading = repository.isLoading && notifications.isEmpty()
    val unread = notifications.count { !it.isRead }
    var refreshError by remember { mutableStateOf<String?>(null) }
    val loadError = repository.notificationsError
    var actionError by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<NotificationItem?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }

    // The schedule fails on its own so it never blocks the inbox; the web refreshes both every 30 s while visible.
    val reload: suspend () -> Unit = {
        orNullOnFailure { repository.loadLibrarySchedule() }
        repository.loadNotifications()
    }
    LiveRefresh(
        accountId = repository.session.accountId,
        everyMs = 30_000L,
        enabled = repository.session.isAuthenticated,
        load = reload,
    )

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete notification?") },
            text = { Text("Remove \"${target.title}\"? This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        busy = true
                        actionError = null
                        scope.launch {
                            try {
                                repository.deleteNotification(target.id)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (error: Exception) {
                                actionError = userFacingMessage(error, "Unable to delete the notification.")
                            } finally {
                                busy = false
                            }
                        }
                    },
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        )
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text("Delete all notifications?") },
            text = {
                Text(
                    "This will clear every notification currently in your inbox. This action cannot be undone.\n\n" +
                        "You can continue receiving new alerts and announcements after clearing your inbox.",
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        confirmClearAll = false
                        busy = true
                        actionError = null
                        scope.launch {
                            try {
                                repository.clearAllNotifications()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (error: Exception) {
                                actionError = userFacingMessage(error, "Unable to clear notifications.")
                            } finally {
                                busy = false
                            }
                        }
                    },
                ) { Text(if (busy) "Deleting…" else "Delete notifications") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) { Text("Cancel") }
            },
        )
    }

    ElmsPullRefresh(
        onRefresh = reload,
        onRefreshError = { refreshError = it },
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                PageHeader(
                    eyebrow = "Activity center",
                    title = "Notifications",
                    description = "Due reminders, reservation updates, printing progress, schedules, and announcements.",
                )
            }
            if (notifications.isNotEmpty()) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PortalButton(
                            text = "Mark all read",
                            onClick = {
                                busy = true
                                actionError = null
                                scope.launch {
                                    try {
                                        repository.markAllNotificationsRead()
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (error: Exception) {
                                        actionError = userFacingMessage(
                                            error,
                                            "Unable to mark notifications as read.",
                                        )
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                            variant = PortalButtonVariant.Secondary,
                            leadingIcon = Lucide.CircleCheck,
                            enabled = !busy && unread > 0,
                            modifier = Modifier.weight(1f),
                        )
                        PortalButton(
                            text = "Delete all",
                            onClick = { confirmClearAll = true },
                            variant = PortalButtonVariant.Ghost,
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (loadError != null && notifications.isNotEmpty()) {
                item { ElmsBanner(message = loadError, tone = ElmsBannerTone.Error) }
            }
            if (refreshError != null) {
                item { ElmsBanner(message = refreshError.orEmpty(), tone = ElmsBannerTone.Error) }
            }
            actionError?.let { message ->
                item { ElmsBanner(message = message, tone = ElmsBannerTone.Error) }
            }
            item {
                Column {
                    Text("Inbox", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("$unread unread", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
            }
            when {
                loading -> item { ElmsLoadingBlock(label = "Loading notifications…") }
                notifications.isEmpty() && loadError != null -> item {
                    // The app refreshes by pulling down; the web's Refresh button does not exist here.
                    Text(
                        "Notifications could not be loaded. Pull down to refresh and try again.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                    )
                }
                notifications.isEmpty() -> item {
                    ElmsEmptyState(title = "No notifications yet.", description = "", icon = Lucide.Bell)
                }
                else -> items(notifications, key = { it.id }) { item ->
                    // Marks read, then runs afterSuccess; a failed mark-read never navigates (same as the web).
                    fun markRead(afterSuccess: () -> Unit) {
                        busy = true
                        actionError = null
                        scope.launch {
                            try {
                                repository.markNotificationRead(item.id)
                                afterSuccess()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (error: Exception) {
                                actionError = userFacingMessage(
                                    error,
                                    "Unable to mark the notification as read.",
                                )
                            } finally {
                                busy = false
                            }
                        }
                    }
                    NotificationRow(
                        item = item,
                        actionsEnabled = !busy,
                        onMarkRead = { markRead {} },
                        onOpen = {
                            val route = notificationDashboardRoute(item.actionPath)
                            if (item.isRead) {
                                route?.let(onOpen)
                            } else {
                                markRead { route?.let(onOpen) }
                            }
                        },
                        onDelete = { pendingDelete = item },
                    )
                }
            }
            repository.librarySchedule?.let { schedule ->
                item { LibraryScheduleSection(schedule) }
            }
            item {
                PortalButton(
                    text = "Back",
                    onClick = onBack,
                    variant = PortalButtonVariant.Ghost,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun NotificationIconKind.icon(): ImageVector = when (this) {
    NotificationIconKind.Calendar -> Lucide.CalendarClock
    NotificationIconKind.Reservation -> Lucide.BookMarked
    NotificationIconKind.Printing -> Lucide.Printer
    NotificationIconKind.Announcement -> Lucide.Megaphone
    NotificationIconKind.Bell -> Lucide.Bell
}

@Composable
private fun NotificationRow(
    item: NotificationItem,
    actionsEnabled: Boolean,
    onMarkRead: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val info = MaterialTheme.semanticColors.info
    // Padding sits on the row so an unread tint fills the whole card.
    ElmsSectionCard(contentPadding = 0.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (item.isRead) Color.Transparent else info.soft)
                .clickable(
                    enabled = actionsEnabled,
                    role = Role.Button,
                    onClickLabel = "Open notification",
                    onClick = onOpen,
                )
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(ShapeXl)
                    .background(info.soft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    notificationIconKind(item.type).icon(),
                    contentDescription = null,
                    tint = info.icon,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!item.isRead) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(info.icon)
                                .semantics { contentDescription = "Unread" },
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = item.title,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    item.priority?.let { priority ->
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(priority)
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.message,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${item.type} · ${item.time}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!item.isRead) {
                        PortalButton(
                            text = "Mark read",
                            onClick = onMarkRead,
                            variant = PortalButtonVariant.Secondary,
                            enabled = actionsEnabled,
                        )
                    }
                    PortalButton(
                        text = "Delete",
                        onClick = onDelete,
                        variant = PortalButtonVariant.Ghost,
                        enabled = actionsEnabled,
                    )
                }
            }
        }
    }
}
