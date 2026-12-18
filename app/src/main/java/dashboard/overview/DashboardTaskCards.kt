package com.example.stismartlib.ui.dashboard.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.CalendarClock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MapPin
import com.composables.icons.lucide.Printer
import com.example.stismartlib.data.DashboardHistoryRow
import com.example.stismartlib.data.DashboardLoan
import com.example.stismartlib.data.DashboardNotice
import com.example.stismartlib.data.DashboardPrint
import com.example.stismartlib.data.DashboardReservation
import com.example.stismartlib.ui.components.ElmsEmptyState
import com.example.stismartlib.ui.components.ElmsSectionCard
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.dashboard.components.BookCoverPlaceholder
import com.example.stismartlib.ui.format.formatPeso
import com.example.stismartlib.ui.theme.EyebrowStyle
import com.example.stismartlib.ui.theme.StiBrandBlue
import com.example.stismartlib.ui.theme.semanticColors
import com.example.stismartlib.ui.theme.webPalette

// The web's left-column task cards (UserDashboardPage.tsx) and its latest-update card, in the web's words.

private const val HISTORY_ROWS = 4

@Composable
fun CurrentLoanCard(loan: DashboardLoan?, onOpenMyBooks: () -> Unit, modifier: Modifier = Modifier) {
    TaskCardShell(
        eyebrow = "Current loan",
        title = "Return reminder",
        modifier = modifier,
        trailing = { loan?.let { StatusBadge(it.status) } },
    ) {
        if (loan == null) {
            ElmsEmptyState(title = "You have no active borrowed books.", description = "")
        } else {
            InsetPanel {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Cover(loan.title, loan.coverUrl, Modifier.size(width = 80.dp, height = 112.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            loan.title,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            loan.author,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        IconLine(Lucide.CalendarClock, "Due ${loan.dueAt}")
                        Spacer(modifier = Modifier.height(6.dp))
                        IconLine(Lucide.MapPin, loan.shelfLocation.ifBlank { loan.barcode })
                    }
                }
            }
        }
        CardLink("Open my books", onOpenMyBooks)
    }
}

@Composable
fun BookRequestCard(reservation: DashboardReservation?, onOpenRequests: () -> Unit, modifier: Modifier = Modifier) {
    TaskCardShell(
        eyebrow = "Book request",
        title = "Cart and reservations",
        modifier = modifier,
        trailing = { reservation?.let { StatusBadge(it.status) } },
    ) {
        if (reservation == null) {
            ElmsEmptyState(title = "No active book request.", description = "")
        } else {
            InsetPanel {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Cover(reservation.title, reservation.coverUrl, Modifier.size(width = 80.dp, height = 112.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            reservation.title,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            if (reservation.queuePosition > 0) "Queue position #${reservation.queuePosition}" else "Awaiting staff handover",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        reservation.pickupDeadline?.let {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Pickup by $it",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.semanticColors.warning.ink,
                            )
                        }
                    }
                }
            }
        }
        CardLink("View requests & reservations", onOpenRequests)
    }
}

@Composable
fun PrintServiceCard(print: DashboardPrint?, onOpenPrinting: () -> Unit, modifier: Modifier = Modifier) {
    TaskCardShell(
        eyebrow = "Print service",
        title = "Latest request",
        modifier = modifier,
        trailing = {
            Icon(Lucide.Printer, contentDescription = null, tint = linkInk(), modifier = Modifier.size(18.dp))
        },
    ) {
        if (print == null) {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.height(8.dp))
                Text("No active print request.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                CardLink("Submit a print job", onOpenPrinting)
            }
        } else {
            InsetPanel {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            print.fileName,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${print.copies} copies · ${print.printType}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusBadge(print.status)
                }
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        formatPeso(print.cost),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    CardLink("View request", onOpenPrinting)
                }
            }
        }
    }
}

@Composable
fun RecentBorrowingCard(rows: List<DashboardHistoryRow>, onOpenHistory: () -> Unit, modifier: Modifier = Modifier) {
    TaskCardShell(
        eyebrow = "Recent borrowing",
        title = "History preview",
        modifier = modifier,
        trailing = { CardLink("View full history", onOpenHistory) },
    ) {
        if (rows.isEmpty()) {
            ElmsEmptyState(title = "No borrowing history yet.", description = "")
        }
        rows.take(HISTORY_ROWS).forEachIndexed { index, row ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(row.title, row.coverUrl, Modifier.size(width = 40.dp, height = 56.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        row.title,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(row.eventAt, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusBadge(row.status)
            }
        }
    }
}

/** [hasUnread] turns the eyebrow amber, as the web does while updates are waiting. */
@Composable
fun LatestUpdateCard(
    notification: DashboardNotice?,
    hasUnread: Boolean,
    onOpenNotifications: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TaskCardShell(
        eyebrow = "Latest update",
        title = "Notifications",
        modifier = modifier,
        eyebrowColor = if (hasUnread) MaterialTheme.semanticColors.warning.ink else linkInk(),
        trailing = { CardLink("View all", onOpenNotifications) },
    ) {
        if (notification == null) {
            Text("You are all caught up.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            InsetPanel {
                Text(notification.title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    notification.message,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun TaskCardShell(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    eyebrowColor: Color = linkInk(),
    trailing: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    ElmsSectionCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(eyebrow.uppercase(), style = EyebrowStyle, color = eyebrowColor)
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.webPalette.headerText)
            }
            trailing()
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline)
        content()
    }
}

@Composable
internal fun InsetPanel(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeXl)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(1.dp, MaterialTheme.colorScheme.outline, ShapeXl)
            .padding(14.dp),
    ) { content() }
}

@Composable
private fun IconLine(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = linkInk(), modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun Cover(title: String, url: String?, modifier: Modifier) {
    BookCoverPlaceholder(title = title, color = StiBrandBlue, imageUrl = url, modifier = modifier)
}

@Composable
internal fun CardLink(text: String, onClick: () -> Unit, icon: ImageVector? = null) {
    Row(
        modifier = Modifier
            .sizeIn(minHeight = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = linkInk(), modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = linkInk())
    }
}
