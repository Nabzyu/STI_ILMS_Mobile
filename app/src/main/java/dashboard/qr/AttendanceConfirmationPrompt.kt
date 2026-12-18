package com.example.stismartlib.ui.dashboard.qr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val POLL_INTERVAL_MS = 3_000L
private const val DISABLED_POLL_INTERVAL_MS = 60_000L

/**
 * Shown over the signed-in dashboard when a librarian scans this user's QR pass: the user picks a purpose
 * and confirms entry, or confirms exit. Polls only while the app is on screen, like the web prompt.
 */
@Composable
fun AttendanceConfirmationPrompt(accountKey: Any?, onConfirmed: suspend () -> Unit) {
    val controller = remember(accountKey) { retainedAttendanceController(accountKey) }
    val scope = rememberCoroutineScope()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                controller.refresh()
                delay(if (controller.enabled) POLL_INTERVAL_MS else DISABLED_POLL_INTERVAL_MS)
            }
        }
    }

    val scan = controller.request ?: return
    val done = scan.state == AttendanceConfirmation.CONFIRMED
    val expired = scan.state == AttendanceConfirmation.PENDING && (scan.expiresAtMillis ?: Long.MAX_VALUE) <= now
    // Cancelled, Expired or Stale from the server: nothing left to confirm.
    val gone = !done && scan.state != AttendanceConfirmation.PENDING
    val closable = done || expired || gone
    val purpose = controller.purpose
    val blocked = if (closable) null else attendanceBlockReason(scan, purpose)

    AlertDialog(
        // A pending scan stays until the user confirms or cancels; tapping outside must not drop it.
        onDismissRequest = { if (closable) controller.dismiss() },
        title = {
            Text(
                when {
                    done && scan.isEntry -> "You're checked in"
                    done -> "You're checked out"
                    scan.isEntry -> "Welcome to the library"
                    else -> "Ready to leave?"
                },
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    when {
                        done -> "Your attendance and library occupancy have been updated."
                        expired -> EXPIRED_MESSAGE
                        gone -> "This scan is no longer valid. Ask entrance staff to scan your QR again."
                        scan.isEntry -> "Your QR was scanned at the entrance. Choose why you're visiting, then confirm entry."
                        else -> "Your QR was scanned again. Confirm exit to end your current library visit."
                    },
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                Column {
                    Text(scan.visitorName, fontWeight = FontWeight.Bold)
                    val details = listOf(scan.visitorId, scan.visitorRole).filter { it.isNotBlank() }
                    if (details.isNotEmpty()) Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                }
                if (!closable && scan.isEntry) {
                    Text("What is the purpose of your visit? (required)", fontWeight = FontWeight.Bold)
                    Column(Modifier.selectableGroup()) {
                        ATTENDANCE_PURPOSES.forEach { option ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .selectable(
                                        selected = purpose == option,
                                        enabled = !controller.busy,
                                        role = Role.RadioButton,
                                        onClick = { controller.purpose = option },
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = purpose == option, onClick = null, enabled = !controller.busy)
                                Text(if (option == "Book Borrowing") "Borrow books" else option)
                            }
                        }
                    }
                }
                Text("Occupied seats: ${scan.current} / ${scan.capacity}", style = MaterialTheme.typography.bodySmall)
                blocked?.let {
                    Text(it, color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                controller.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive })
                }
            }
        },
        confirmButton = {
            if (closable) {
                PortalButton(text = "Done", onClick = { controller.dismiss() })
            } else {
                PortalButton(
                    text = if (scan.isEntry) "Confirm entry" else "Confirm exit",
                    enabled = !controller.busy && blocked == null && (!scan.isEntry || purpose.isNotBlank()),
                    loading = controller.busy,
                    onClick = {
                        scope.launch {
                            if (!controller.confirm()) return@launch
                            // The visit is already recorded; a failed pass reload must not surface as an error.
                            try {
                                onConfirmed()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                            }
                        }
                    },
                )
            }
        },
        dismissButton = {
            if (!closable) {
                PortalButton(
                    text = "Cancel",
                    variant = PortalButtonVariant.Secondary,
                    enabled = !controller.busy,
                    onClick = { scope.launch { controller.cancel() } },
                )
            }
        },
    )
}
