package com.example.stismartlib.ui.dashboard.qr

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.dto.ApiEnvelope
import com.example.stismartlib.network.dto.AttendanceConfirmBody
import com.example.stismartlib.network.dto.AttendanceConfirmationDto
import com.example.stismartlib.ui.feedback.userFacingMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.time.Instant

/** Same list and order as the server's `attendancePurposes` and the web prompt. */
val ATTENDANCE_PURPOSES = listOf("Library Visit", "Study", "Research", "Book Borrowing", "Printing", "Photocopy")

/** A librarian's QR scan waiting for this user to confirm entry or exit. */
data class AttendanceConfirmation(
    val id: String,
    val isEntry: Boolean,
    val state: String,
    val expiresAtMillis: Long?,
    val visitorName: String,
    val visitorId: String,
    val visitorRole: String,
    val current: Int,
    val capacity: Int,
    val available: Int,
    val entryOpen: Boolean,
    val allowWalkIns: Boolean,
    val allowBorrowing: Boolean,
    val allowPrinting: Boolean,
    val servicePurposes: List<String>,
) {
    companion object {
        const val PENDING = "Pending"
        const val CONFIRMED = "Confirmed"
    }
}

fun AttendanceConfirmationDto.toAttendanceConfirmation(): AttendanceConfirmation? {
    val id = confirmationId?.trim().orEmpty().ifEmpty { return null }
    val isEntry = when (action) {
        "Entry" -> true
        "Exit" -> false
        else -> return null
    }
    val seats = occupancy
    return AttendanceConfirmation(
        id = id,
        isEntry = isEntry,
        state = state.orEmpty(),
        expiresAtMillis = expiresAt?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() },
        visitorName = visitor?.name?.takeIf { it.isNotBlank() } ?: "Library visitor",
        visitorId = visitor?.schoolId.orEmpty(),
        visitorRole = visitor?.role.orEmpty(),
        current = seats?.current ?: 0,
        capacity = seats?.capacity ?: 0,
        available = seats?.available ?: 0,
        entryOpen = seats?.entryOpen ?: false,
        allowWalkIns = seats?.allowWalkIns ?: false,
        allowBorrowing = seats?.allowBorrowing ?: false,
        allowPrinting = seats?.allowPrinting ?: false,
        servicePurposes = seats?.policy?.servicePurposes.orEmpty(),
    )
}

/** Why entry can't be confirmed for [purpose] right now, mirroring the web prompt; null when allowed. The server re-checks. */
fun attendanceBlockReason(scan: AttendanceConfirmation, purpose: String): String? {
    if (!scan.isEntry) return null
    if (!scan.entryOpen) return "Entry is closed for the current operating hours or closing cutoff."
    if (purpose !in scan.servicePurposes && scan.available <= 0) return "All available library seats are occupied."
    val serviceOpen = when (purpose) {
        "Book Borrowing" -> scan.allowBorrowing
        "Printing", "Photocopy" -> scan.allowPrinting
        else -> scan.allowWalkIns
    }
    return if (serviceOpen) null else "This service is unavailable during the current scheduled event."
}

private const val ACTION_FALLBACK = "Attendance could not be updated. Try again."
const val EXPIRED_MESSAGE = "This scan expired. Ask entrance staff to scan your QR again."

private var retainedKey: Any? = null
private var retained: AttendanceConfirmationController? = null

/**
 * One controller per signed-in account for the whole process, so rotating the phone keeps the chosen
 * purpose and a confirmed result. A different account gets a fresh one. Main thread only.
 */
fun retainedAttendanceController(accountKey: Any?): AttendanceConfirmationController {
    retained?.takeIf { retainedKey == accountKey }?.let { return it }
    return AttendanceConfirmationController().also {
        retained = it
        retainedKey = accountKey
    }
}

/** Polls for this user's pending scan and confirms or cancels it. Call from the main thread. */
class AttendanceConfirmationController(private val clock: () -> Long = System::currentTimeMillis) {
    var request by mutableStateOf<AttendanceConfirmation?>(null)
        private set
    var purpose by mutableStateOf("")
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** False when the server has attendance confirmations switched off; the prompt then polls slowly. */
    var enabled by mutableStateOf(true)
        private set

    // Bumped by every user action so a poll that started earlier can't overwrite its result.
    private var generation = 0
    private var actionFailed = false

    fun isExpired(): Boolean {
        val scan = request ?: return false
        val expiresAt = scan.expiresAtMillis ?: return false
        return scan.state == AttendanceConfirmation.PENDING && expiresAt <= clock()
    }

    suspend fun refresh() {
        if (busy || request?.state == AttendanceConfirmation.CONFIRMED) return
        val version = generation
        try {
            val pending = withContext(Dispatchers.IO) {
                ApiClient.unwrap(ApiClient.api.pendingAttendanceConfirmation())
            }
            if (busy || version != generation) return
            enabled = pending.enabled != false
            show(pending.request?.toAttendanceConfirmation())
            if (!actionFailed) error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (busy || version != generation) return
            // Polling stays quiet unless a prompt is already open.
            if (request != null && !actionFailed) error = userFacingMessage(e, ACTION_FALLBACK)
        }
    }

    /** True when the server recorded the entry or exit. */
    suspend fun confirm(): Boolean {
        val scan = request ?: return false
        if (busy || scan.state != AttendanceConfirmation.PENDING) return false
        if (isExpired()) {
            error = EXPIRED_MESSAGE
            return false
        }
        if (scan.isEntry && (purpose.isBlank() || attendanceBlockReason(scan, purpose) != null)) return false
        val body = AttendanceConfirmBody(if (scan.isEntry) purpose else "")
        val next = act { ApiClient.api.confirmAttendance(scan.id, body) } ?: return false
        if (next.state == AttendanceConfirmation.CONFIRMED) {
            request = next
            return true
        }
        clear()
        return false
    }

    suspend fun cancel() {
        val scan = request ?: return
        if (busy) return
        if (act { ApiClient.api.cancelAttendanceConfirmation(scan.id) } != null) clear()
    }

    fun dismiss() {
        if (busy) return
        generation++
        clear()
    }

    private suspend fun act(
        call: suspend () -> Response<ApiEnvelope<AttendanceConfirmationDto>>,
    ): AttendanceConfirmation? {
        generation++
        busy = true
        error = null
        actionFailed = false
        // NonCancellable: a rotation mid-request must not drop a result the server already recorded.
        return withContext(NonCancellable) {
            try {
                val dto = withContext(Dispatchers.IO) { ApiClient.unwrap(call()) }
                dto.toAttendanceConfirmation() ?: request?.copy(state = dto.state.orEmpty())
            } catch (e: Exception) {
                actionFailed = true
                error = userFacingMessage(e, ACTION_FALLBACK)
                null
            } finally {
                busy = false
            }
        }
    }

    private fun show(next: AttendanceConfirmation?) {
        if (next?.id != request?.id) {
            purpose = ""
            error = null
            actionFailed = false
        }
        request = next
    }

    private fun clear() {
        request = null
        purpose = ""
        error = null
        actionFailed = false
    }
}
