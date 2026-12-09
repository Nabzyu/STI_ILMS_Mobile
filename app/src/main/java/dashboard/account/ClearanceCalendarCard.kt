package com.example.stismartlib.ui.dashboard.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.CalendarDays
import com.composables.icons.lucide.Lucide
import com.example.stismartlib.data.ClearanceWindowStatus
import com.example.stismartlib.data.clearanceWindowStatus
import com.example.stismartlib.data.models.ClearanceSchedule
import com.example.stismartlib.ui.components.ElmsSectionCard
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.format.formatDateTimeOrDate
import java.time.Instant

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun ClearanceCalendarCard(
    schedule: ClearanceSchedule?,
    scheduleLine: String? = null,
    now: Instant = Instant.now(),
) {
    if (schedule == null) {
        ElmsSectionCard {
            Text(
                text = "Your current library requirements are listed below.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    ElmsSectionCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Lucide.CalendarDays,
                contentDescription = null,
                tint = linkInk(),
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Your clearance schedule",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${schedule.group ?: "All groups"} · Philippine time",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (schedule.windows.isNotEmpty()) {
            schedule.windows.forEachIndexed { index, window ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
                val status = clearanceWindowStatus(window.startsAt, window.endsAt, now)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                    append("Opens: ")
                                }
                                append(formatDateTimeOrDate(window.startsAt))
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                    append("Closes: ")
                                }
                                append(formatDateTimeOrDate(window.endsAt))
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    StatusBadge(
                        label = status.label,
                        warning = status == ClearanceWindowStatus.Upcoming,
                    )
                }
            }
        } else {
            val fallback = if (!schedule.deadlineAt.isNullOrBlank()) {
                "Clearance deadline: ${formatDateTimeOrDate(schedule.deadlineAt)} (Philippine time)"
            } else {
                "No clearance schedule has been set for your group."
            }
            Text(
                text = fallback,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
