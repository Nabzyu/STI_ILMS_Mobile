package com.example.stismartlib.data

import com.example.stismartlib.data.models.LibraryClosure
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// Ports of the web's LibrarySchedulePage.tsx helpers; keep the output byte for byte.

private val TimeOfDay = Regex("""^(\d{1,2}):(\d{2})""")
private val LongDate: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US)
private val MediumDate: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

/** "08:00:00" -> "8:00 AM"; null or blank -> "—" (an unparseable value is returned as it came). */
fun formatManilaTime12(value: String?): String {
    val text = value?.trim().orEmpty()
    if (text.isEmpty()) return "—"
    val match = TimeOfDay.find(text) ?: return text
    val hours24 = match.groupValues[1].toInt()
    val hours12 = (hours24 % 12).let { if (it == 0) 12 else it }
    return "$hours12:${match.groupValues[2]} ${if (hours24 >= 12) "PM" else "AM"}"
}

/** "December 25, 2026", or "Dec 25, 2026" when [medium]. */
fun formatPhDate(date: LocalDate, medium: Boolean = false): String =
    date.format(if (medium) MediumDate else LongDate)

/** Consecutive closure days with the same reason and hours, shown as one entry. */
data class ClosureGroup(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val dates: List<LocalDate>,
    val reason: String,
    val startsAt: String?,
    val endsAt: String?,
)

fun groupConsecutiveClosures(closures: List<LibraryClosure>): List<ClosureGroup> {
    val groups = mutableListOf<ClosureGroup>()
    for (item in closures.sortedBy { it.date }) {
        val prev = groups.lastOrNull()
        val samePolicy = prev != null &&
            prev.reason.trim() == item.reason.trim() &&
            prev.startsAt.orEmpty() == item.startsAt.orEmpty() &&
            prev.endsAt.orEmpty() == item.endsAt.orEmpty() &&
            prev.endDate.plusDays(1) == item.date
        if (prev != null && samePolicy) {
            groups[groups.lastIndex] = prev.copy(endDate = item.date, dates = prev.dates + item.date)
        } else {
            groups += ClosureGroup(item.date, item.date, listOf(item.date), item.reason, item.startsAt, item.endsAt)
        }
    }
    return groups
}

fun formatClosureRange(group: ClosureGroup): String {
    val count = group.dates.size
    if (count <= 1 || group.startDate == group.endDate) return formatPhDate(group.startDate)
    return "${formatPhDate(group.startDate, medium = true)} – ${formatPhDate(group.endDate, medium = true)} ($count days)"
}
