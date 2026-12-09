package com.example.stismartlib

import com.example.stismartlib.data.ClearanceWindowStatus
import com.example.stismartlib.data.clearanceScheduleLine
import com.example.stismartlib.data.clearanceWindowStatus
import com.example.stismartlib.data.isPastClearanceDeadline
import com.example.stismartlib.network.dto.ClearanceScheduleDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class ClearanceScheduleTest {
    @Test
    fun noSchedule() = assertEquals("Your current library requirements are listed below.", clearanceScheduleLine(null))

    @Test
    fun deadlineInPhilippineTime() = assertEquals(
        "Clearance deadline: October 30, 2026 at 5:00 PM (Philippine time)",
        clearanceScheduleLine(ClearanceScheduleDto(termId = 3, deadlineAt = "2026-10-30T09:00:00.000Z")),
    )

    @Test
    fun scheduleWithoutDeadline() =
        assertEquals(
            "No clearance schedule has been set for your group.",
            clearanceScheduleLine(ClearanceScheduleDto(termId = 3)),
        )

    @Test
    fun pastDeadline() {
        val schedule = ClearanceScheduleDto(deadlineAt = "2026-10-30T09:00:00.000Z")
        assertTrue(isPastClearanceDeadline(schedule, Instant.parse("2026-10-30T09:00:01Z")))
        assertFalse(isPastClearanceDeadline(schedule, Instant.parse("2026-10-30T08:59:59Z")))
        assertFalse(isPastClearanceDeadline(null, Instant.now()))
    }

    @Test
    fun clearanceWindowStatusBoundariesAndOffsets() {
        val startsUtc = "2026-12-14T00:00:00.000Z"
        val endsUtc = "2026-12-18T09:00:00.000Z"
        assertEquals(
            ClearanceWindowStatus.Upcoming,
            clearanceWindowStatus(startsUtc, endsUtc, Instant.parse("2026-12-13T23:59:59Z")),
        )
        assertEquals(
            ClearanceWindowStatus.Open,
            clearanceWindowStatus(startsUtc, endsUtc, Instant.parse("2026-12-14T00:00:00Z")),
        )
        assertEquals(
            ClearanceWindowStatus.Open,
            clearanceWindowStatus(startsUtc, endsUtc, Instant.parse("2026-12-18T08:59:59Z")),
        )
        assertEquals(
            ClearanceWindowStatus.Closed,
            clearanceWindowStatus(startsUtc, endsUtc, Instant.parse("2026-12-18T09:00:00Z")),
        )
        assertEquals(
            ClearanceWindowStatus.Closed,
            clearanceWindowStatus(startsUtc, endsUtc, Instant.parse("2026-12-19T00:00:00Z")),
        )

        // +08:00 offset timestamps evaluate to the exact same instants (08:00+08:00 == 00:00Z; 17:00+08:00 == 09:00Z)
        val startsManila = "2026-12-14T08:00:00+08:00"
        val endsManila = "2026-12-18T17:00:00+08:00"
        assertEquals(
            ClearanceWindowStatus.Upcoming,
            clearanceWindowStatus(startsManila, endsManila, Instant.parse("2026-12-13T23:59:59Z")),
        )
        assertEquals(
            ClearanceWindowStatus.Open,
            clearanceWindowStatus(startsManila, endsManila, Instant.parse("2026-12-14T00:00:00Z")),
        )
        assertEquals(
            ClearanceWindowStatus.Closed,
            clearanceWindowStatus(startsManila, endsManila, Instant.parse("2026-12-18T09:00:00Z")),
        )
    }
}
