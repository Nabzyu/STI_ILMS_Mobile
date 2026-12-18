package com.example.stismartlib.ui.dashboard.schedule

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.stismartlib.data.LibraryOpenState
import com.example.stismartlib.data.computeLibraryClosedNow
import com.example.stismartlib.data.models.LibrarySchedule
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import kotlinx.coroutines.delay
import java.time.Instant

private const val RECOMPUTE_MS = 60_000L

/** The closed-now state for [schedule], recomputed every 60 s like the web (local only, no network). */
@Composable
fun rememberLibraryOpenStatus(schedule: LibrarySchedule?): LibraryOpenState {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(RECOMPUTE_MS)
            now = Instant.now()
        }
    }
    return remember(schedule, now) { computeLibraryClosedNow(schedule, now) }
}

/** The web's PortalLayout view-only banner; shows nothing while the library is open. */
@Composable
fun LibraryViewOnlyBanner(
    status: LibraryOpenState,
    onViewSchedule: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!status.closed) return
    ElmsBanner(
        tone = ElmsBannerTone.Warning,
        title = "Library Closed — View-Only Mode (${status.reason.orEmpty()})",
        message = "Borrowing, reservations, check-ins, and printing transactions are disabled while the library is closed. " +
            "You can continue viewing the catalog, your history, and library schedule.",
        actionLabel = "View library schedule",
        onAction = onViewSchedule,
        modifier = modifier,
    )
}
