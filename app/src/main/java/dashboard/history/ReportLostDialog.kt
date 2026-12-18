package com.example.stismartlib.ui.dashboard.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.feedback.userFacingMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** What the Report lost dialog shows; kept as one value so submit and retry stay testable without Compose. */
internal data class ReportLostState(
    val busy: Boolean = false,
    val error: String? = null,
    val submitted: Boolean = false,
)

/** Submits a lost-book report while preserving retryable errors and always rethrowing coroutine cancellation. */
internal suspend fun submitLostReport(
    state: ReportLostState,
    submit: suspend () -> Unit,
): ReportLostState = try {
    submit()
    state.copy(busy = false, error = null, submitted = true)
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    state.copy(
        busy = false,
        error = userFacingMessage(error, "Unable to report the lost book."),
        submitted = false,
    )
}

@Composable
fun ReportLostDialog(
    transactionId: String,
    title: String,
    onDismiss: () -> Unit,
    onReported: () -> Unit,
) {
    val repository = rememberLibraryRepository()
    val scope = rememberCoroutineScope()
    var state by remember(transactionId) { mutableStateOf(ReportLostState()) }

    ReportLostDialogContent(
        title = title,
        state = state,
        onConfirm = {
            if (!state.busy && !state.submitted) {
                state = state.copy(busy = true, error = null)
                scope.launch {
                    val next = submitLostReport(state) {
                        repository.reportLostBook(transactionId)
                    }
                    state = next
                    if (next.submitted) onReported()
                }
            }
        },
        onDismiss = {
            if (!state.busy) onDismiss()
        },
    )
}

@Composable
internal fun ReportLostDialogContent(
    title: String,
    state: ReportLostState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!state.busy) onDismiss() },
        title = { Text("Report this book as lost?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ElmsBanner(
                    message = "Report $title as lost? Library staff will review the report before confirming any replacement charge.",
                    tone = ElmsBannerTone.Warning,
                )
                state.error?.let { message ->
                    ElmsBanner(message = message, tone = ElmsBannerTone.Error)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !state.busy,
            ) {
                Text("Keep book record", color = linkInk())
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !state.busy && !state.submitted,
            ) {
                Text(
                    text = if (state.busy) "Submitting…" else "Submit lost report",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
    )
}
