package com.example.stismartlib

import com.example.stismartlib.data.computeLibraryClosedNow
import com.example.stismartlib.data.formatClosureRange
import com.example.stismartlib.data.formatManilaTime12
import com.example.stismartlib.data.groupConsecutiveClosures
import com.example.stismartlib.data.models.DayHours
import com.example.stismartlib.data.models.LibraryClosure
import com.example.stismartlib.data.models.LibrarySchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

/** Pins the closed-now words to the web's useLibraryOpenStatus.ts (2026-12-09 is a Wednesday, Manila is UTC+8). */
class LibraryOpenStatusTest {
    private val weekly = DayOfWeek.values().map { day ->
        when (day) {
            DayOfWeek.SUNDAY -> DayHours(day, isOpen = false, opensAt = null, closesAt = null)
            DayOfWeek.SATURDAY -> DayHours(day, isOpen = true, opensAt = "08:00:00", closesAt = "12:00:00")
            else -> DayHours(day, isOpen = true, opensAt = "08:00:00", closesAt = "17:00:00")
        }
    }

    private fun schedule(vararg closures: LibraryClosure) = LibrarySchedule(weekly, closures.toList())
    private fun at(iso: String) = Instant.parse(iso)

    private val outsideHours = "Outside library operating hours (8:00 AM – 5:00 PM Manila time)"

    @Test
    fun noScheduleMeansOpen() {
        assertFalse(computeLibraryClosedNow(null, at("2026-12-09T02:00:00Z")).closed)
    }

    @Test
    fun openDuringHours() {
        assertFalse(computeLibraryClosedNow(schedule(), at("2026-12-09T02:00:00Z")).closed)
    }

    @Test
    fun beforeOpeningIsOutsideHours() {
        val state = computeLibraryClosedNow(schedule(), at("2026-12-08T23:59:00Z"))
        assertTrue(state.closed)
        assertEquals(outsideHours, state.reason)
    }

    @Test
    fun closingTimeIsClosed() {
        val state = computeLibraryClosedNow(schedule(), at("2026-12-09T09:00:00Z"))
        assertTrue(state.closed)
        assertEquals(outsideHours, state.reason)
    }

    @Test
    fun sundayIsAWeeklyClosedDay() {
        val state = computeLibraryClosedNow(schedule(), at("2026-12-13T02:00:00Z"))
        assertTrue(state.closed)
        assertEquals("Scheduled weekly closed day", state.reason)
    }

    @Test
    fun midnightRollsOverInManila() {
        val state = computeLibraryClosedNow(schedule(), at("2026-12-12T16:30:00Z"))
        assertTrue(state.closed)
        assertEquals("Scheduled weekly closed day", state.reason)
    }

    @Test
    fun anEmptyWeeklyListReadsAsClosed() {
        val state = computeLibraryClosedNow(LibrarySchedule(emptyList(), emptyList()), at("2026-12-09T02:00:00Z"))
        assertEquals("Scheduled weekly closed day", state.reason)
    }

    @Test
    fun allDayClosure() {
        val state = computeLibraryClosedNow(
            schedule(LibraryClosure(LocalDate.of(2026, 12, 10), "Holiday")),
            at("2026-12-10T02:00:00Z"),
        )
        assertTrue(state.closed)
        assertEquals("Holiday (Closed all day)", state.reason)
    }

    @Test
    fun timedClosureInsideTheWindow() {
        val closure = LibraryClosure(LocalDate.of(2026, 12, 10), "Maintenance", "13:00", "15:00")
        val inside = computeLibraryClosedNow(schedule(closure), at("2026-12-10T06:00:00Z"))
        assertTrue(inside.closed)
        assertEquals("Maintenance (1:00 PM – 3:00 PM Manila time)", inside.reason)
        // 16:00 Manila is past the window, so the weekly rule applies and the library is open.
        assertFalse(computeLibraryClosedNow(schedule(closure), at("2026-12-10T08:00:00Z")).closed)
    }

    @Test
    fun twelveHourTimes() {
        assertEquals("8:00 AM", formatManilaTime12("08:00:00"))
        assertEquals("12:05 PM", formatManilaTime12("12:05"))
        assertEquals("12:15 AM", formatManilaTime12("00:15"))
        assertEquals("5:30 PM", formatManilaTime12("17:30"))
        assertEquals("—", formatManilaTime12(null))
        assertEquals("—", formatManilaTime12(""))
    }

    @Test
    fun closuresGroupLikeTheWeb() {
        val closures = listOf(
            LibraryClosure(LocalDate.of(2026, 12, 3), "Annual inventory"),
            LibraryClosure(LocalDate.of(2026, 12, 1), "Annual inventory"),
            LibraryClosure(LocalDate.of(2026, 12, 2), "Annual inventory"),
            LibraryClosure(LocalDate.of(2026, 12, 25), "Holiday"),
            LibraryClosure(LocalDate.of(2026, 12, 26), "Holiday", "13:00", "15:00"),
        )
        val groups = groupConsecutiveClosures(closures)
        assertEquals(3, groups.size)
        // The web's test expects "Dec 1, 2026 – Dec 3, 2026 (3 days)" and "Library closed for 3 days: Annual inventory".
        assertEquals("Dec 1, 2026 – Dec 3, 2026 (3 days)", formatClosureRange(groups[0]))
        assertEquals(3, groups[0].dates.size)
        assertEquals("December 25, 2026", formatClosureRange(groups[1]))
        // Different hours keep a consecutive day out of the group.
        assertEquals("December 26, 2026", formatClosureRange(groups[2]))
    }
}
