package com.example.stismartlib.ui.dashboard.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.BookMarked
import com.composables.icons.lucide.BookOpen
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.CircleDollarSign
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.ShoppingBag
import com.example.stismartlib.data.DashboardData
import com.example.stismartlib.data.StatusTone
import com.example.stismartlib.data.dashboardSubtitle
import com.example.stismartlib.data.finesNote
import com.example.stismartlib.data.firstName
import com.example.stismartlib.data.limitNote
import com.example.stismartlib.data.manilaToday
import com.example.stismartlib.data.models.UserType
import com.example.stismartlib.data.reservationNote
import com.example.stismartlib.data.todayChip
import com.example.stismartlib.data.unreadNote
import com.example.stismartlib.ui.components.ElmsSectionCard
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.Shape2Xl
import com.example.stismartlib.ui.components.ShapePill
import com.example.stismartlib.ui.components.StatCard
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.format.formatPeso
import com.example.stismartlib.ui.theme.semanticColors

/** The web's command header: role and hours chips, greeting, role subtitle and the four shortcuts. */
@Composable
fun DashboardHeader(
    data: DashboardData,
    cartCount: Int,
    userType: UserType,
    onBrowseCatalog: () -> Unit,
    onBrowseResearch: () -> Unit,
    onOpenCart: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val role = data.role ?: userType.displayName
    val open = data.schedule.firstOrNull { it.day == manilaToday() }?.isOpen == true
    ElmsSectionCard(modifier = modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeaderChip("$role workspace")
            data.program?.let { HeaderChip(it) }
        }
        Spacer(modifier = Modifier.height(8.dp))
        StatusBadge(
            label = todayChip(data.schedule, manilaToday()),
            tone = if (open) StatusTone.Success else StatusTone.Error,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            "Good day, ${firstName(data.userName)}!",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            dashboardSubtitle(userType),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(modifier = Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PortalButton(
                text = "Browse catalog",
                onClick = onBrowseCatalog,
                variant = PortalButtonVariant.Yellow,
                leadingIcon = Lucide.Search,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            PortalButton(
                text = "Browse research",
                onClick = onBrowseResearch,
                variant = PortalButtonVariant.Secondary,
                leadingIcon = Lucide.BookOpen,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PortalButton(
                text = "Borrow cart ($cartCount)",
                onClick = onOpenCart,
                variant = PortalButtonVariant.Secondary,
                leadingIcon = Lucide.ShoppingBag,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            PortalButton(
                text = "Refresh dashboard",
                onClick = onRefresh,
                variant = PortalButtonVariant.Secondary,
                leadingIcon = Lucide.RefreshCw,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun HeaderChip(text: String) {
    val info = MaterialTheme.semanticColors.info
    Text(
        text,
        color = info.ink,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .clip(ShapePill)
            .background(info.soft)
            .border(1.dp, info.ring, ShapePill)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/** The web's account-summary strip: four tiles, each opening its screen. */
@Composable
fun DashboardKpiStrip(
    data: DashboardData,
    onLoans: () -> Unit,
    onRequests: () -> Unit,
    onUnread: () -> Unit,
    onFines: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val counts = data.counts
    val hasUnpaidFines = counts.outstandingFines > 0
    // Equal-height tiles per row, so a note that wraps does not stagger the grid.
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                label = "Active loans",
                value = counts.activeLoans.toString(),
                note = limitNote(counts.borrowingLimit, counts.activeLoans),
                icon = Lucide.BookOpen,
                tone = StatusTone.Info,
                modifier = Modifier.weight(1f).fillMaxHeight().tile(onLoans),
            )
            StatCard(
                label = "Requests & reservations",
                value = counts.activeReservations.toString(),
                note = reservationNote(data.reservation?.status, counts.activeReservations),
                icon = Lucide.BookMarked,
                // The web's violet has no app tone; Info is the nearest.
                tone = StatusTone.Info,
                modifier = Modifier.weight(1f).fillMaxHeight().tile(onRequests),
            )
        }
        Row(modifier = Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                label = "Unread updates",
                value = counts.unreadNotifications.toString(),
                note = unreadNote(counts.unreadNotifications),
                icon = Lucide.Bell,
                tone = if (counts.unreadNotifications > 0) StatusTone.Warning else null,
                modifier = Modifier.weight(1f).fillMaxHeight().tile(onUnread),
            )
            StatCard(
                label = "Outstanding fines",
                value = formatPeso(counts.outstandingFines),
                note = finesNote(counts.outstandingFines),
                icon = Lucide.CircleDollarSign,
                tone = if (hasUnpaidFines) StatusTone.Error else StatusTone.Success,
                modifier = Modifier.weight(1f).fillMaxHeight().tile(onFines),
            )
        }
    }
}

private fun Modifier.tile(onClick: () -> Unit): Modifier = clip(Shape2Xl).clickable(role = Role.Button, onClick = onClick)
