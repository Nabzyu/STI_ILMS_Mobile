package com.example.stismartlib.ui.dashboard.schedule

import com.composables.icons.lucide.*

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.stismartlib.data.ClosureGroup
import com.example.stismartlib.data.StatusTone
import com.example.stismartlib.data.formatClosureRange
import com.example.stismartlib.data.formatManilaTime12
import com.example.stismartlib.data.formatPhDate
import com.example.stismartlib.data.groupConsecutiveClosures
import com.example.stismartlib.ui.components.ElmsLoadingBlock
import com.example.stismartlib.ui.components.PageHeader
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.theme.semanticColors
import com.example.stismartlib.data.models.DayHours
import com.example.stismartlib.data.models.LibrarySchedule
import com.example.stismartlib.data.campusToday
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.SectionCard
import com.example.stismartlib.ui.components.ShapeXl
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val ClosureDate: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)

private fun DayOfWeek.label(): String = getDisplayName(TextStyle.FULL, Locale.US)

/** Dashboard card: today's hours, the next posted closure, and a link to the floor plan. */
@Composable
fun LibraryHoursCard(
    schedule: LibrarySchedule,
    onViewMap: () -> Unit,
    today: LocalDate = campusToday(),
) {
    val todayHours = schedule.hoursFor(today.dayOfWeek)
    val nextClosure = schedule.closures.firstOrNull { !it.date.isBefore(today) }
    SectionCard {
        Text("Hours and schedule", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.Top) {
            Icon(Lucide.Clock3, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    "Today (${today.dayOfWeek.label()}): ${todayHours?.label ?: "Hours not posted"}",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    nextClosure?.let { "Next closure: ${it.date.format(ClosureDate)} · ${it.reason}" }
                        ?: "No upcoming closure is posted.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        PortalButton(
            text = "View library map",
            onClick = onViewMap,
            variant = PortalButtonVariant.Secondary,
            leadingIcon = Lucide.MapPin,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Notifications section: the full week in 12-hour time and every posted closure, as the web's notification center shows them. */
@Composable
fun LibraryScheduleSection(schedule: LibrarySchedule, today: LocalDate = campusToday()) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard {
            Text("Library schedule", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
            Text("Campus hours (12-hour AM/PM)", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(12.dp))
            DayOfWeek.values().toList().chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { day -> DayTile(day, schedule.hoursFor(day), isToday = day == today.dayOfWeek, modifier = Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
        SectionCard {
            Text("Upcoming closures", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            val closures = schedule.closures.filter { !it.date.isBefore(today) }
            if (closures.isEmpty()) {
                Text("No upcoming closures are recorded.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            }
            closures.forEach { closure ->
                val window = if (closure.startsAt != null && closure.endsAt != null) {
                    "${formatManilaTime12(closure.startsAt)} – ${formatManilaTime12(closure.endsAt)}"
                } else {
                    "All day"
                }
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    Text("${formatPhDate(closure.date)} · $window", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    Text(closure.reason, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun DayTile(day: DayOfWeek, hours: DayHours?, isToday: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(ShapeXl)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (isToday) 0.12f else 0.05f))
            .padding(12.dp)
    ) {
        Text(
            if (isToday) "${day.label()} · Today" else day.label(),
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
        )
        val open = hours?.takeIf { it.isOpen }
        Text(
            if (open != null) "${formatManilaTime12(open.opensAt)} – ${formatManilaTime12(open.closesAt)}" else "Closed",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
        )
    }
}

/** The web's Library schedule page: today's chip, weekly hours with a Today marker, and grouped closures. */
@Composable
fun LibrarySchedulePageContent(schedule: LibrarySchedule?, today: LocalDate = campusToday()) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val todayHours = schedule?.hoursFor(today.dayOfWeek)
        PageHeader(
            eyebrow = "Library information",
            title = "Library schedule",
            description = "Weekly hours, closure dates, and closure time windows in Manila time (PHT).",
        )
        if (schedule != null) {
            val open = todayHours?.takeIf { it.isOpen }
            if (open != null) {
                StatusBadge(
                    "Open today · ${formatManilaTime12(open.opensAt)} – ${formatManilaTime12(open.closesAt)}",
                    StatusTone.Success,
                )
            } else {
                StatusBadge("Closed today", StatusTone.Error)
            }
        }
        if (schedule == null) {
            ElmsLoadingBlock(label = "Loading library schedule…")
            return@Column
        }
        WeeklyHoursCard(schedule, today)
        ClosuresCard(groupConsecutiveClosures(schedule.closures))
    }
}

@Composable
private fun ScheduleCardHeader(eyebrow: String, title: String, subtitle: String, icon: ImageVector, accent: Color) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text(eyebrow.uppercase(), color = accent, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.2.sp)
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
    }
    Spacer(modifier = Modifier.height(12.dp))
}

@Composable
private fun WeeklyHoursCard(schedule: LibrarySchedule, today: LocalDate) {
    SectionCard {
        ScheduleCardHeader(
            "Regular hours", "Weekly operating hours", "All times shown in 12-hour Manila time (PHT).",
            Lucide.Clock3, MaterialTheme.colorScheme.primary,
        )
        DayOfWeek.values().forEach { day ->
            val hours = schedule.hoursFor(day)
            val isToday = day == today.dayOfWeek
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ShapeXl)
                    .background(if (isToday) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else Color.Transparent)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(day.label(), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    if (isToday) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "TODAY",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier
                                .clip(ShapeXl)
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                if (hours != null && hours.isOpen) {
                    StatusBadge("${formatManilaTime12(hours.opensAt)} – ${formatManilaTime12(hours.closesAt)}", StatusTone.Success)
                } else {
                    StatusBadge("Closed", StatusTone.Error)
                }
            }
        }
    }
}

@Composable
private fun ClosuresCard(groups: List<ClosureGroup>) {
    val semantic = MaterialTheme.semanticColors
    val accent = if (groups.isEmpty()) semantic.success.ink else semantic.warning.ink
    SectionCard {
        ScheduleCardHeader(
            "Schedule exceptions", "Upcoming closures & time windows",
            "These dates and closure hours override the regular weekly hours.",
            Lucide.CalendarDays, accent,
        )
        if (groups.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ShapeXl)
                    .background(semantic.success.soft)
                    .border(1.dp, semantic.success.ring, ShapeXl)
                    .padding(16.dp),
            ) {
                Text("Regular weekly hours apply", color = semantic.success.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("No upcoming closures are scheduled.", color = semantic.success.ink, fontSize = 12.sp)
            }
        } else {
            groups.forEach { group ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(ShapeXl)
                        .background(semantic.error.soft)
                        .border(1.dp, semantic.error.ring, ShapeXl)
                        .padding(14.dp),
                ) {
                    Text(formatClosureRange(group), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    StatusBadge(
                        if (group.startsAt != null && group.endsAt != null) {
                            "${formatManilaTime12(group.startsAt)} – ${formatManilaTime12(group.endsAt)}"
                        } else {
                            "All day"
                        },
                        StatusTone.Error,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        if (group.dates.size > 1) "Library closed for ${group.dates.size} days: ${group.reason}" else group.reason,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        overflow = TextOverflow.Clip,
                    )
                }
            }
        }
    }
}
