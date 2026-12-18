package com.example.stismartlib.ui.dashboard.overview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.CircleCheck
import com.composables.icons.lucide.Clock3
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MapPin
import com.composables.icons.lucide.Megaphone
import com.composables.icons.lucide.QrCode
import com.composables.icons.lucide.ShieldCheck
import com.composables.icons.lucide.TriangleAlert
import com.composables.icons.lucide.Users
import com.example.stismartlib.data.DashboardAnnouncement
import com.example.stismartlib.data.DashboardData
import com.example.stismartlib.data.StatusTone
import com.example.stismartlib.data.clearanceLabel
import com.example.stismartlib.data.clearanceLine
import com.example.stismartlib.data.clearanceTone
import com.example.stismartlib.data.closureDateText
import com.example.stismartlib.data.dayName
import com.example.stismartlib.data.formatManilaTime12
import com.example.stismartlib.data.manilaToday
import com.example.stismartlib.data.models.AttendancePass
import com.example.stismartlib.data.models.UserType
import com.example.stismartlib.data.occupancyLabel
import com.example.stismartlib.data.occupancyPercent
import com.example.stismartlib.data.occupancyTone
import com.example.stismartlib.ui.components.ElmsLoadingBlock
import com.example.stismartlib.ui.components.ElmsSectionCard
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.theme.EyebrowStyle
import com.example.stismartlib.ui.theme.ToneColors
import com.example.stismartlib.ui.theme.semanticColors
import com.example.stismartlib.ui.theme.webPalette

// The web's right-column dashboard cards (UserDashboardPage.tsx lines 736-852, DashboardQrPass.tsx), in the web's words.

@Composable
internal fun toneColors(tone: StatusTone): ToneColors {
    val semantic = MaterialTheme.semanticColors
    return when (tone) {
        StatusTone.Error -> semantic.error
        StatusTone.Warning -> semantic.warning
        StatusTone.Success -> semantic.success
        StatusTone.Info -> semantic.info
        StatusTone.Neutral -> semantic.neutral
    }
}

/** The same permanent pass the Attendance screen shows; [schoolId] comes from the session. */
@Composable
fun DashboardQrPassCard(
    pass: AttendancePass?,
    schoolId: String,
    onOpenAttendance: () -> Unit,
    modifier: Modifier = Modifier,
    studentName: String = "",
) {
    val displayName = studentName.ifBlank { pass?.fullName.orEmpty() }
    val displayId = pass?.schoolId?.takeIf { it.isNotBlank() } ?: schoolId
    ElmsSectionCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "QR code attendance",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.webPalette.headerText,
                )
                Text(
                    text = "Library entrance pass",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Lucide.QrCode, contentDescription = null, tint = linkInk(), modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.height(12.dp))
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(184.dp)
                    .clip(ShapeXl)
                    .background(Color.White)
                    .border(1.dp, MaterialTheme.colorScheme.outline, ShapeXl),
                contentAlignment = Alignment.Center,
            ) {
                val qr = pass?.qrBitmap
                when {
                    qr != null -> Image(
                        bitmap = qr.asImageBitmap(),
                        contentDescription = if (displayName.isNotBlank()) {
                            "Attendance QR pass for $displayName"
                        } else {
                            "Attendance QR pass"
                        },
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        contentScale = ContentScale.Fit,
                    )
                    pass == null -> ElmsLoadingBlock(label = "Loading QR…")
                    else -> Text(
                        "Your QR could not be loaded. Open QR attendance to try again.",
                        modifier = Modifier.padding(12.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            if (displayName.isNotBlank()) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
            if (displayId.isNotBlank()) {
                Text(
                    text = "ID · $displayId",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Show at the entrance or service desk.",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            CardLink("Open QR attendance", onOpenAttendance)
        }
    }
}

/** The web's half-circle gauge: a track and a progress arc in the traffic-light tone, the percent under the arc. */
@Composable
fun OccupancyGauge(current: Int, capacity: Int, modifier: Modifier = Modifier) {
    val percent = occupancyPercent(current, maxOf(1, capacity))
    val tone = toneColors(occupancyTone(percent))
    val track = MaterialTheme.colorScheme.outline
    val label = occupancyLabel(percent)
    Row(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = "Library occupancy: $current of $capacity, $percent percent, $label"
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(modifier = Modifier.size(width = 112.dp, height = 64.dp)) {
            Canvas(modifier = Modifier.fillMaxWidth().height(62.dp)) {
                val stroke = 10.dp.toPx()
                val diameter = size.width - stroke
                val topLeft = Offset(stroke / 2, stroke / 2)
                val arc = Size(diameter, diameter)
                val style = Stroke(width = stroke, cap = StrokeCap.Round)
                drawArc(track, 180f, 180f, false, topLeft, arc, style = style)
                if (percent > 0) drawArc(tone.icon, 180f, 180f * percent / 100f, false, topLeft, arc, style = style)
            }
            Text(
                "$percent%",
                modifier = Modifier.align(Alignment.BottomCenter),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.webPalette.headerText,
            )
        }
        Column {
            Text(
                "Library occupancy",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.webPalette.mutedText,
            )
            Text(
                "$current / $capacity",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.webPalette.headerText,
            )
            Spacer(modifier = Modifier.height(4.dp))
            TonePill(label, tone, Lucide.Users)
        }
    }
}

/** A small rounded chip in a status tone's soft fill, ring and ink colours. */
@Composable
internal fun TonePill(text: String, tone: ToneColors, icon: ImageVector? = null) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(tone.soft)
            .border(1.dp, tone.ring, CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tone.ink, modifier = Modifier.size(12.dp))
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = tone.ink,
        )
    }
}

/** [today] is 1 (Monday) to 7 (Sunday) in library time. */
@Composable
fun LiveCampusStatusCard(
    data: DashboardData,
    onFullSchedule: () -> Unit,
    onFloorPlan: () -> Unit,
    modifier: Modifier = Modifier,
    today: Int = manilaToday(),
) {
    val todaySchedule = data.schedule.firstOrNull { it.day == today }
    val isOpen = todaySchedule?.isOpen == true
    val hours = if (isOpen) {
        "${formatManilaTime12(todaySchedule!!.opensAt)} – ${formatManilaTime12(todaySchedule.closesAt)}"
    } else {
        "Closed"
    }
    ElmsSectionCard(modifier = modifier, contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Lucide.Clock3, contentDescription = null, tint = linkInk(), modifier = Modifier.size(18.dp))
                Text(
                    text = "Campus status",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.webPalette.headerText,
                )
            }
            TonePill(
                text = if (isOpen) "Open today" else "Closed",
                tone = toneColors(if (isOpen) StatusTone.Success else StatusTone.Error),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${dayName(today)} · $hours",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                data.nextClosure?.let { closure ->
                    Text(
                        text = "Next closure: ${closureDateText(closure.date)} · ${closure.reason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            data.occupancy?.let { occ ->
                val pct = occupancyPercent(occ.current, maxOf(1, occ.capacity))
                val tone = toneColors(occupancyTone(pct))
                val occLabel = occupancyLabel(pct)
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = "Library occupancy: ${occ.current} of ${occ.capacity}, $pct percent, $occLabel"
                    },
                ) {
                    Text(
                        text = "${occ.current}/${occ.capacity}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TonePill("$pct% · $occLabel", tone, Lucide.Users)
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            CardLink("Schedule", onFullSchedule)
            CardLink("Floor plan", onFloorPlan, icon = Lucide.MapPin)
        }
    }
}

@Composable
fun ClearanceStatusCard(
    data: DashboardData,
    userType: UserType,
    onDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val counts = data.counts
    val tone = toneColors(clearanceTone(counts.clearanceStatus, counts.clearanceDeadlineAt))
    val icon = when {
        counts.clearanceStatus == "Cleared" && counts.clearanceComputedStatus == "Not Cleared" -> Lucide.ShieldCheck
        counts.clearanceStatus == "Cleared" -> Lucide.CircleCheck
        else -> Lucide.TriangleAlert
    }
    ElmsSectionCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("CLEARANCE STATUS", style = EyebrowStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            CardLink("Details", onDetails)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ShapeXl)
                .background(tone.soft)
                .border(1.dp, tone.ring, ShapeXl)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(icon, contentDescription = null, tint = tone.ink, modifier = Modifier.size(20.dp))
            Column {
                Text(
                    clearanceLabel(counts.clearanceStatus, counts.clearanceComputedStatus, counts.clearanceDeadlineAt),
                    fontWeight = FontWeight.Bold,
                    color = tone.ink,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(clearanceLine(counts.clearanceDeadlineAt, userType), style = MaterialTheme.typography.bodySmall, color = tone.ink)
            }
        }
    }
}

/** The caller skips this card when the payload has no announcement. Plain text only: no links or markup are parsed. */
@Composable
fun AnnouncementCard(announcement: DashboardAnnouncement, modifier: Modifier = Modifier) {
    ElmsSectionCard(modifier = modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Icon(Lucide.Megaphone, contentDescription = null, tint = linkInk(), modifier = Modifier.size(18.dp))
            Column {
                Text(
                    "Library announcement · ${announcement.priority}".uppercase(),
                    style = EyebrowStyle,
                    color = linkInk(),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(announcement.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.height(6.dp))
                Text(announcement.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
