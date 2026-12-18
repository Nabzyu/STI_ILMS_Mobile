package com.example.stismartlib.data

import com.example.stismartlib.data.models.DayHours
import com.example.stismartlib.data.models.LibraryClosure
import com.example.stismartlib.data.models.LibrarySchedule
import com.example.stismartlib.network.dto.LibraryScheduleDto
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

val CampusZone: ZoneId = ZoneId.of("Asia/Manila")

private val ClockTimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("H:mm[:ss]")

/** Whether the campus library is currently closed, with a short reason when closed. */
data class LibraryOpenState(
    val closed: Boolean,
    val reason: String? = null,
)

/** Today's date on campus, which is what the server's schedule is keyed to. */
fun campusToday(): LocalDate = LocalDate.now(CampusZone)

fun LibraryScheduleDto.toSchedule(): LibrarySchedule = LibrarySchedule(
    weekly = weekly.orEmpty().mapNotNull { row ->
        val day = row.dayOfWeek?.takeIf { it in 1..7 }?.let(DayOfWeek::of) ?: return@mapNotNull null
        DayHours(day, row.isOpen == true, row.opensAt, row.closesAt)
    }.sortedBy { it.day },
    closures = upcomingClosures.orEmpty().mapNotNull { row ->
        val date = closureDate(row.date) ?: return@mapNotNull null
        LibraryClosure(
            date = date,
            reason = row.reason?.trim().orEmpty().ifBlank { "Library closed" },
            startsAt = row.startsAt?.trim()?.takeIf { it.isNotEmpty() },
            endsAt = row.endsAt?.trim()?.takeIf { it.isNotEmpty() },
        )
    }.sortedBy { it.date },
)

/**
 * Evaluates whether the library is closed at [now] in [CampusZone] (`Asia/Manila`),
 * mirroring web's `useLibraryOpenStatus.ts:26-61`. A `null` schedule returns open so UI
 * triggers are never blocked before the schedule loads.
 */
fun computeLibraryClosedNow(
    schedule: LibrarySchedule?,
    now: Instant = Instant.now(),
): LibraryOpenState {
    if (schedule == null) return LibraryOpenState(closed = false)
    val zoned = now.atZone(CampusZone)
    val today = zoned.toLocalDate()
    val time = zoned.toLocalTime()

    // The web reads only the first closure posted for today (`find`), then falls to the weekly rule.
    schedule.closures.firstOrNull { it.date == today }?.let { closure ->
        val start = parseClockTime(closure.startsAt)
        val end = parseClockTime(closure.endsAt)
        if (start != null && end != null) {
            if (!time.isBefore(start) && time.isBefore(end)) {
                val window = "${formatManilaTime12(closure.startsAt)} – ${formatManilaTime12(closure.endsAt)}"
                return LibraryOpenState(closed = true, reason = "${closure.reason} ($window Manila time)")
            }
        } else {
            return LibraryOpenState(closed = true, reason = "${closure.reason} (Closed all day)")
        }
    }

    val entry = schedule.weekly.find { it.day == today.dayOfWeek }
    val opens = parseClockTime(entry?.opensAt)
    val closes = parseClockTime(entry?.closesAt)
    if (entry == null || !entry.isOpen || opens == null || closes == null) {
        return LibraryOpenState(closed = true, reason = "Scheduled weekly closed day")
    }
    if (time.isBefore(opens) || !time.isBefore(closes)) {
        val hours = "${formatManilaTime12(entry.opensAt)} – ${formatManilaTime12(entry.closesAt)}"
        return LibraryOpenState(closed = true, reason = "Outside library operating hours ($hours Manila time)")
    }
    return LibraryOpenState(closed = false)
}

internal fun parseClockTime(raw: String?): LocalTime? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return null
    return try {
        LocalTime.parse(value, ClockTimeFormat)
    } catch (_: DateTimeParseException) {
        null
    }
}

/**
 * Closed dates arrive as "2026-10-21" or as a timestamp of that day's midnight in the
 * server's zone (e.g. "2026-10-20T16:00:00.000Z"); reading it in campus time gives the day.
 */
internal fun closureDate(raw: String?): LocalDate? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return null
    return try {
        if (value.length == 10) LocalDate.parse(value) else Instant.parse(value).atZone(CampusZone).toLocalDate()
    } catch (_: DateTimeParseException) {
        null
    }
}
