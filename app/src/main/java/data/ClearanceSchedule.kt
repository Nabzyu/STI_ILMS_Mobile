package com.example.stismartlib.data

import com.example.stismartlib.network.dto.ClearanceScheduleDto
import com.example.stismartlib.ui.format.parseServerInstant
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DeadlineFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMMM d, yyyy 'at' h:mm a", Locale.US).withZone(CampusZone)

enum class ClearanceWindowStatus(val label: String) {
    Upcoming("Upcoming"),
    Open("Open"),
    Closed("Closed"),
}

/**
 * Evaluates a clearance window against [now] using offset-safe ISO parsing (`Z` and `+08:00`),
 * matching `ClearanceCalendar.tsx` (`now < startsAt` -> Upcoming, `now >= endsAt` -> Closed, else Open).
 */
fun clearanceWindowStatus(
    startsAt: String,
    endsAt: String,
    now: Instant = Instant.now(),
): ClearanceWindowStatus {
    val start = parseServerInstant(startsAt) ?: return ClearanceWindowStatus.Upcoming
    val end = parseServerInstant(endsAt) ?: return ClearanceWindowStatus.Upcoming
    return when {
        now.isBefore(start) -> ClearanceWindowStatus.Upcoming
        !now.isBefore(end) -> ClearanceWindowStatus.Closed
        else -> ClearanceWindowStatus.Open
    }
}

private fun ClearanceScheduleDto.deadline(): Instant? = parseServerInstant(deadlineAt)

/** The web's clearance schedule line; no schedule (or an old server without the field) reads as requirements only. */
fun clearanceScheduleLine(schedule: ClearanceScheduleDto?): String {
    if (schedule == null) return "Your current library requirements are listed below."
    val deadline = schedule.deadline() ?: return "No clearance schedule has been set for your group."
    return "Clearance deadline: ${DeadlineFormat.format(deadline)} (Philippine time)"
}

fun isPastClearanceDeadline(schedule: ClearanceScheduleDto?, now: Instant): Boolean {
    val deadline = schedule?.deadline() ?: return false
    return now.isAfter(deadline)
}
