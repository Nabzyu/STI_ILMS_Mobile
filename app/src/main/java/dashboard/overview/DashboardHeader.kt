package com.example.stismartlib.ui.dashboard.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.BookMarked
import com.composables.icons.lucide.BookOpen
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.CircleDollarSign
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
import com.example.stismartlib.ui.theme.StiBrandBlue
import com.example.stismartlib.ui.theme.ToneColors
import com.example.stismartlib.ui.theme.semanticColors
import com.example.stismartlib.ui.theme.webPalette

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
    val palette = MaterialTheme.webPalette
    val roleTone = if (userType == UserType.FACULTY) palette.indigo else MaterialTheme.semanticColors.info
    ElmsSectionCard(modifier = modifier, contentPadding = 0.dp) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(StiBrandBlue),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(palette.headerGradient))
                .padding(16.dp),
        ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeaderChip("$role workspace", roleTone)
            data.program?.let { HeaderChip(it, palette.teal) }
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
            color = palette.headerText,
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
        PortalButton(
            text = "Borrow list ($cartCount)",
            onClick = onOpenCart,
            variant = PortalButtonVariant.Secondary,
            leadingIcon = Lucide.ShoppingBag,
            modifier = Modifier.fillMaxWidth(),
        )
        }
    }
}

@Composable
private fun HeaderChip(text: String, tone: ToneColors = MaterialTheme.semanticColors.info) {
    Text(
        text,
        color = tone.ink,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .clip(ShapePill)
            .background(tone.soft)
            .border(1.dp, tone.ring, ShapePill)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/** Compact account-summary grid: four accessible quick-action tiles, each opening its screen. */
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
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactQuickDetailTile(
                label = "Active loans",
                value = counts.activeLoans.toString(),
                note = limitNote(counts.borrowingLimit, counts.activeLoans),
                icon = Lucide.BookOpen,
                tone = StatusTone.Info,
                onClick = onLoans,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            CompactQuickDetailTile(
                label = "Requests",
                value = counts.activeReservations.toString(),
                note = reservationNote(data.reservation?.status, counts.activeReservations),
                icon = Lucide.BookMarked,
                tone = StatusTone.Info,
                onClick = onRequests,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Row(modifier = Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactQuickDetailTile(
                label = "Updates",
                value = counts.unreadNotifications.toString(),
                note = unreadNote(counts.unreadNotifications),
                icon = Lucide.Bell,
                tone = if (counts.unreadNotifications > 0) StatusTone.Warning else null,
                onClick = onUnread,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            CompactQuickDetailTile(
                label = "Fines",
                value = formatPeso(counts.outstandingFines),
                note = finesNote(counts.outstandingFines),
                icon = Lucide.CircleDollarSign,
                tone = if (hasUnpaidFines) StatusTone.Error else StatusTone.Success,
                onClick = onFines,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun CompactQuickDetailTile(
    label: String,
    value: String,
    note: String,
    icon: ImageVector,
    tone: StatusTone?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = tone?.let { toneColors(it) }
    ElmsSectionCard(
        modifier = modifier
            .sizeIn(minHeight = 48.dp)
            .clip(Shape2Xl)
            .clickable(role = Role.Button, onClickLabel = "Open $label", onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "$label: $value. $note"
            },
        contentPadding = 12.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .clip(ShapePill)
                    .background(colors?.soft ?: MaterialTheme.colorScheme.surfaceVariant)
                    .padding(6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors?.icon ?: MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.webPalette.headerText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.webPalette.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
