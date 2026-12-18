package com.example.stismartlib.ui.format

import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

private val IsoDate: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
private val ShortMonthDay: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d", Locale.US)
private val MediumMonthDayYear: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
private val PickupDatePattern: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)

/** Compact date for tight cards (e.g. "Sep 15"). Falls back to the raw string. */
fun formatDateShort(raw: String): String = formatOrRaw(raw, ShortMonthDay)

/** Readable date with year (e.g. "Sep 15, 2026"). Falls back to the raw string. */
fun formatDateMedium(raw: String): String = formatOrRaw(raw, MediumMonthDayYear)

/** Formats an exact server ISO date (`YYYY-MM-DD`) as "Fri, Dec 11, 2026" without timezone day-shift. */
fun formatPickupDateLabel(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return try {
        LocalDate.parse(trimmed.take(10), IsoDate).format(PickupDatePattern)
    } catch (_: DateTimeParseException) {
        trimmed
    }
}

private fun formatOrRaw(raw: String, formatter: DateTimeFormatter): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed.equals("None", ignoreCase = true)) {
        return trimmed.ifEmpty { "None" }
    }
    return try {
        LocalDate.parse(trimmed, IsoDate).format(formatter)
    } catch (_: DateTimeParseException) {
        trimmed
    }
}

private val Manila: ZoneId = ZoneId.of("Asia/Manila")
private val MediumDateTime: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a", Locale.US)

/**
 * Parses an ISO-8601 server timestamp accepting both `...Z` and `...+08:00` offsets.
 * Returns null for blank, date-only, or malformed strings.
 */
fun parseServerInstant(raw: String?): Instant? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    return try {
        OffsetDateTime.parse(trimmed).toInstant()
    } catch (_: DateTimeParseException) {
        try {
            Instant.parse(trimmed)
        } catch (_: DateTimeParseException) {
            null
        }
    }
}

/** A server timestamp (ISO instant or offset) in library time, e.g. "Sep 15, 2026 4:30 PM". Falls back to the raw string. */
fun formatDateTime(raw: String): String {
    val trimmed = raw.trim()
    val instant = parseServerInstant(trimmed) ?: return trimmed
    return instant.atZone(Manila).format(MediumDateTime)
}

/** Formats a server timestamp in library time, falling back to [formatDateMedium] for 10-char ISO dates. */
fun formatDateTimeOrDate(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed.equals("None", ignoreCase = true)) {
        return trimmed.ifEmpty { "None" }
    }
    parseServerInstant(trimmed)?.let { return it.atZone(Manila).format(MediumDateTime) }
    return formatDateMedium(trimmed)
}

private val ManilaDateTime: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy, h:mm a", Locale.US)

/** Web fineDate and formatNotificationDate (medium date, short time, Manila): "—" when empty, the raw text when it does not parse. */
fun formatManilaDateTime(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return "—"
    val instant = parseServerInstant(trimmed) ?: return trimmed
    return instant.atZone(Manila).format(ManilaDateTime)
}
