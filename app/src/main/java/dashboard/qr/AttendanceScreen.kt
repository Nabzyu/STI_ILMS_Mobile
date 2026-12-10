package com.example.stismartlib.ui.dashboard.qr
import com.composables.icons.lucide.*

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalContext
import com.example.stismartlib.ui.components.PortalButton
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.stismartlib.data.LiveRefresh
import com.example.stismartlib.data.formatManilaTime12
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.ElmsListRow
import com.example.stismartlib.ui.components.ElmsLoadingBlock
import com.example.stismartlib.ui.components.PageHeader
import com.example.stismartlib.ui.components.SectionCard
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.components.StatCard
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.dashboard.schedule.rememberLibraryOpenStatus
import com.example.stismartlib.ui.format.formatDateMedium
import com.example.stismartlib.ui.theme.ElmsCyan
import androidx.compose.ui.text.style.TextAlign

@Composable
fun AttendanceScreen() {
    val repository = rememberLibraryRepository()
    val pass = repository.attendancePass
    val context = LocalContext.current
    // System save dialog: works on API 26+ with no storage permission.
    val saveQr = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val bitmap = pass?.qrBitmap
        if (uri == null || bitmap == null) return@rememberLauncherForActivityResult
        val saved = runCatching {
            context.contentResolver.openOutputStream(uri)?.use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            } == true
        }.getOrDefault(false)
        Toast.makeText(
            context,
            if (saved) "QR code saved" else "Couldn't save the QR code. Try again.",
            Toast.LENGTH_SHORT
        ).show()
    }
    // The web reloads on attendance events from its confirmation prompt, which the app does not have;
    // a 30 s foreground poll is D-04's fallback.
    LiveRefresh(
        accountId = repository.session.accountId,
        everyMs = 30_000L,
        enabled = repository.session.isAuthenticated,
    ) { repository.loadAttendancePass() }
    val openStatus = rememberLibraryOpenStatus(repository.librarySchedule)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            PageHeader(
                eyebrow = "My account",
                title = "My permanent library QR",
                description = "Use this same QR for library entry and desk services. Save it on your phone for offline display."
            )
        }
        if (openStatus.closed) {
            item {
                ElmsBanner(
                    tone = ElmsBannerTone.Warning,
                    message = "The library is currently closed (${openStatus.reason.orEmpty()}). " +
                        "Attendance check-in is disabled until the library reopens."
                )
            }
        }
        item {
            SectionCard(contentPadding = 0.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ElmsCyan)
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(ShapeXl)
                            .background(Color.White.copy(alpha = 0.10f))
                            .padding(8.dp)
                    ) {
                        Icon(Lucide.QrCode, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
                    }
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text("STI Library Pass", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("One permanent QR for library services", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .aspectRatio(1f)
                            .clip(ShapeXl)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.outline, ShapeXl),
                        contentAlignment = Alignment.Center
                    ) {
                        val qr = pass?.qrBitmap
                        if (qr != null) {
                            Image(
                                bitmap = qr.asImageBitmap(),
                                contentDescription = "Attendance QR pass",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                contentScale = ContentScale.Fit
                            )
                        } else if (pass == null) {
                            ElmsLoadingBlock(label = "Preparing your permanent attendance pass…")
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    Lucide.QrCode,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "QR code unavailable",
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        pass?.fullName ?: repository.session.userName,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Text(
                        pass?.schoolId ?: repository.session.schoolId.ifBlank { "Library pass" },
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Show this QR at the entrance or service desk.",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    val qr = pass?.qrBitmap
                    if (qr != null) {
                        Spacer(modifier = Modifier.height(16.dp))
                        PortalButton(
                            text = "Download QR code",
                            onClick = {
                                val safeId = pass?.schoolId.orEmpty().replace(Regex("[^A-Za-z0-9_-]"), "-")
                                saveQr.launch("STI-Library-Pass-$safeId.png")
                            },
                            leadingIcon = Lucide.Download,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "Keep this image private. If the school roster is refreshed or your QR is lost, " +
                                "refresh this page to save the latest code.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    "Visits this month",
                    (pass?.visitsThisMonth ?: 0).toString(),
                    null,
                    Lucide.LibraryBig,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    "Today's check-in",
                    pass?.todayCheckIn?.let(::formatManilaTime12) ?: "—",
                    null,
                    Lucide.Clock3,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            StatCard(
                "Most common purpose",
                pass?.commonPurpose ?: "—",
                null,
                Lucide.BookOpen
            )
        }
        item {
            SectionCard(contentPadding = 0.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Text(
                        "Attendance history",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "Your recent library visits",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        fontSize = 12.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outline)
                )
                val history = pass?.history.orEmpty()
                if (history.isEmpty()) {
                    Text(
                        "No attendance records yet.",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(40.dp),
                        textAlign = TextAlign.Center
                    )
                } else {
                    // Server caps history at 50 rows, so a plain Column inside this one item is fine.
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                        history.forEach { visit ->
                            ElmsListRow(
                                title = "${formatDateMedium(visit.date)} · ${visit.purpose}",
                                subtitle = "In ${formatManilaTime12(visit.timeIn)} · Out ${formatManilaTime12(visit.timeOut)}" +
                                    (visit.checkoutNote?.let { "\n$it" } ?: ""),
                                subtitleMaxLines = 2,
                                leading = {
                                    Icon(
                                        Lucide.Clock3,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                trailing = { StatusBadge(visit.status) }
                            )
                        }
                    }
                }
            }
        }
    }
}
