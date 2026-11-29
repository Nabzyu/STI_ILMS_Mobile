package com.example.stismartlib.ui.dashboard.history

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stismartlib.data.models.BorrowingRecord
import com.example.stismartlib.data.models.RenewalDecision
import com.example.stismartlib.data.models.RenewalPreflight
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.format.formatDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

/** What the Request renewal dialog shows; one value so the load and submit steps stay testable without Compose. */
internal data class RenewDialogState(
    val loading: Boolean = true,
    val preflight: RenewalPreflight? = null,
    val error: String? = null,
    val refusal: RenewalDecision? = null,
    val renewed: RenewalDecision? = null,
    val busy: Boolean = false,
    /** Set by an error the server answers the same way every time; Confirm stays off for this dialog. */
    val stopped: Boolean = false,
) {
    /** Only the server's preflight verdict enables Confirm; a refusal or a finished renewal closes the door. */
    val canConfirm: Boolean
        get() = preflight?.canRequestRenewal == true && refusal == null && renewed == null && !busy && !loading && !stopped
}

internal suspend fun loadRenewalPreflight(
    state: RenewDialogState,
    load: suspend () -> RenewalPreflight,
): RenewDialogState = try {
    state.copy(loading = false, preflight = load(), error = null)
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    state.copy(
        loading = false,
        error = userFacingMessage(error, "Renewal details could not be loaded. Close this window and try again."),
    )
}

// The server answers this key or this loan the same way every time, so Confirm stays off; closing and
// reopening gives a fresh preflight and a new key.
private val FINAL_RENEWAL_CODES = setOf(
    "RENEWAL_REQUEST_KEY_CONFLICT",
    "RENEWAL_CONCURRENT_UPDATE",
    "RENEWAL_STATE_INCONSISTENT",
    "RENEWAL_LOAN_NOT_FOUND",
    "RENEWAL_VALIDATION_FAILED",
    "RENEWAL_PROFILE_NOT_LINKED",
)

/** A failed send keeps the preflight, so Confirm works again with the same request key. */
internal suspend fun confirmRenewal(
    state: RenewDialogState,
    submit: suspend () -> RenewalDecision,
): RenewDialogState = try {
    val decision = submit()
    if (decision.approved) {
        state.copy(busy = false, renewed = decision, error = null)
    } else {
        state.copy(busy = false, refusal = decision, error = null)
    }
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    state.copy(
        busy = false,
        error = userFacingMessage(error, "The renewal request could not be sent. Please try again."),
        stopped = (error as? ApiException)?.code in FINAL_RENEWAL_CODES,
    )
}

/**
 * The server's reasons for a "no", in its order. The server copies blockers[0].message into decisionSummary,
 * so repeats are dropped; the app never works out eligibility itself.
 */
internal fun renewalBlockedLines(state: RenewDialogState): List<String> {
    state.refusal?.let { refusal ->
        return (listOfNotNull(refusal.decisionSummary?.takeIf { it.isNotBlank() }) + refusal.blockers.map { it.message })
            .distinct()
            .ifEmpty { listOf(CANNOT_RENEW_NOW) }
    }
    val preflight = state.preflight?.takeIf { !it.canRequestRenewal } ?: return emptyList()
    return preflight.blockers.map { it.message }.distinct().ifEmpty { listOf(CANNOT_RENEW_NOW) }
}

private const val CANNOT_RENEW_NOW = "This loan cannot be renewed right now."

/** Null when the server sent no count; a null [max] means unlimited (web wording). */
internal fun renewalsUsedText(count: Int?, max: Int?): String? = when {
    count == null -> null
    max == null -> "Renewals: $count used"
    else -> "Renewals: $count of $max used"
}

internal fun renewedNotice(title: String, newDueAt: String?): String =
    if (newDueAt.isNullOrBlank()) "$title was renewed." else "$title was renewed until ${formatDateTime(newDueAt)}."

@Composable
fun RenewLoanDialog(
    target: BorrowingRecord,
    onClose: () -> Unit,
    onRenewed: (RenewalDecision) -> Unit,
) {
    val repository = rememberLibraryRepository()
    val scope = rememberCoroutineScope()
    // Made once per dialog, kept across rotation and reused on every Confirm, so a retry after a lost reply
    // or a configuration change replays the stored decision instead of renewing twice. It lives only in this
    // dialog's saved state and is dropped when the dialog closes; never put it in a repository or SessionStore.
    val requestKey = rememberSaveable(target.id) { UUID.randomUUID().toString() }
    var state by remember { mutableStateOf(RenewDialogState()) }

    LaunchedEffect(target.id) {
        state = loadRenewalPreflight(state) { repository.preflightRenewal(target.id) }
    }

    RenewLoanDialogContent(
        title = target.book.title,
        state = state,
        onConfirm = {
            if (state.canConfirm) {
                state = state.copy(busy = true, error = null)
                scope.launch {
                    val next = confirmRenewal(state) { repository.submitRenewal(target.id, requestKey) }
                    state = next
                    next.renewed?.let(onRenewed)
                }
            }
        },
        onClose = onClose,
    )
}

@Composable
internal fun RenewLoanDialogContent(
    title: String,
    state: RenewDialogState,
    onConfirm: () -> Unit,
    onClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!state.busy) onClose() },
        title = { Text("Request renewal") },
        text = {
            Column {
                Text("\"$title\"")
                Spacer(modifier = Modifier.height(8.dp))
                if (state.loading) {
                    Text("Checking this loan…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                state.preflight?.let { preflight ->
                    Text("Current due: ${preflight.currentDueAt?.let(::formatDateTime) ?: "Not available"}")
                    Text("Proposed due: ${preflight.proposedDueAt?.let(::formatDateTime) ?: "Not available"}")
                    renewalsUsedText(preflight.renewalCount, preflight.maxRenewals)?.let {
                        Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                state.error?.let { message ->
                    Spacer(modifier = Modifier.height(8.dp))
                    ElmsBanner(message = message, tone = ElmsBannerTone.Error)
                }
                val blocked = renewalBlockedLines(state)
                if (blocked.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Renewal blocked",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    ElmsBanner(message = blocked.joinToString("\n"), tone = ElmsBannerTone.Error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = state.canConfirm) {
                Text(if (state.busy) "Renewing…" else "Confirm renewal")
            }
        },
        dismissButton = {
            TextButton(onClick = onClose, enabled = !state.busy) { Text("Cancel") }
        },
    )
}
