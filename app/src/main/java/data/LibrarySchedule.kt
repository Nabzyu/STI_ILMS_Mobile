package com.example.stismartlib.data

import com.example.stismartlib.data.models.DayHours
import com.example.stismartlib.data.models.LibraryClosure
import com.example.stismartlib.data.models.LibrarySchedule
import com.example.stismartlib.network.dto.LibraryScheduleDto
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException

val CampusZone: ZoneId = ZoneId.of("Asia/Manila")

/** Today's date on campus, which is what the server's schedule is keyed to. */
fun campusToday(): LocalDate = LocalDate.now(CampusZone)

fun LibraryScheduleDto.toSchedule(): LibrarySchedule = LibrarySchedule(
    weekly = weekly.orEmpty().mapNotNull { row ->
        val day = row.dayOfWeek?.takeIf { it in 1..7 }?.let(DayOfWeek::of) ?: return@mapNotNull null
        DayHours(day, row.isOpen == true, row.opensAt, row.closesAt)
    }.sortedBy { it.day },
    closures = upcomingClosures.orEmpty().mapNotNull { row ->
        val date = closureDate(row.date) ?: return@mapNotNull null
        LibraryClosure(date, row.reason?.trim().orEmpty().ifBlank { "Library closed" })
    }.sortedBy { it.date },
)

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
