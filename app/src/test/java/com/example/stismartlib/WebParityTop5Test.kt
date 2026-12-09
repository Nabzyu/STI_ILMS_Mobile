package com.example.stismartlib

import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.BorrowStatus
import com.example.stismartlib.data.models.BorrowingRecord
import com.example.stismartlib.data.models.FineStatus
import com.example.stismartlib.data.models.Reservation
import com.example.stismartlib.data.models.reservationStageLabel
import com.example.stismartlib.data.toClearanceStanding
import com.example.stismartlib.network.dto.BorrowingHistoryDataDto
import com.example.stismartlib.network.dto.ClearanceLostBookDto
import com.example.stismartlib.network.dto.ClearanceOverrideDto
import com.example.stismartlib.network.dto.ClearanceRecordDto
import com.example.stismartlib.network.dto.ClearanceScheduleDto
import com.example.stismartlib.ui.dashboard.notifications.notificationDashboardRoute
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class WebParityTop5Test {
    private val gson = Gson()

    private val book = Book(
        id = "1", title = "T", author = "A", isbn = "", category = "", yearPublished = 0,
        publisher = "", shelfLocation = "", availableCopies = 0, totalCopies = 0, description = "",
    )

    private fun record(status: BorrowStatus, lost: String? = null) = BorrowingRecord(
        id = "7", book = book, borrowDate = "2026-11-01", dueDate = "2026-11-20", returnDate = null,
        borrowStatus = status, fineStatus = FineStatus.NONE, lostReportStatus = lost,
    )

    // --- Borrowing history ---

    @Test
    fun borrowingHistoryParsesServerSummaryAndLostReportStatus() {
        val json = """{"summary":{"activeLoans":2,"loanLimit":3,"remainingLoanSlots":1,
            "nextDueAt":"2026-11-20T09:00:00Z","dueCutoffLabel":"5:00 PM"},
            "items":[{"transactionId":7,"status":"Borrowed","lostReportStatus":"Pending Review"}]}"""
        val data = gson.fromJson(json, BorrowingHistoryDataDto::class.java)
        val summary = data.summary
        assertEquals(2, summary?.activeLoans)
        assertEquals(3, summary?.loanLimit)
        assertEquals(1, summary?.remainingLoanSlots)
        assertEquals("2026-11-20T09:00:00Z", summary?.nextDueAt)
        assertEquals("5:00 PM", summary?.dueCutoffLabel)
        assertEquals("Pending Review", data.items?.first()?.lostReportStatus)
    }

    @Test
    fun lostReportStatusReplacesBadgeAndHidesReportLost() {
        val r = record(BorrowStatus.BORROWED, "Pending Review")
        assertFalse(r.canReportLost)
        assertEquals("Pending Review", r.statusLabel)
    }

    @Test
    fun overdueWithoutLostReportOffersReportLost() {
        listOf(null, "").forEach { lost ->
            val r = record(BorrowStatus.OVERDUE, lost)
            assertTrue(r.canReportLost)
            assertEquals("Overdue", r.statusLabel)
        }
    }

    @Test
    fun returnedAndPendingLoansCannotBeReportedLost() {
        assertFalse(record(BorrowStatus.RETURNED).canReportLost)
        assertFalse(record(BorrowStatus.PENDING).canReportLost)
    }

    // --- Reservations ---

    private fun reservation(
        status: String,
        kind: String? = null,
        barcode: String? = null,
        label: String? = null,
        instructions: String? = null,
        deadline: String? = null,
    ) = Reservation(
        id = "9", book = book, queuePosition = 2, dateReserved = "2026-11-01", status = status,
        pickupDeadline = deadline, requestKind = kind, serverStatusLabel = label,
        instructions = instructions, barcode = barcode,
    )

    @Test
    fun cartHandoverShowsNoQueueOrTimer() {
        val r = reservation("pending", kind = "CartHandover")
        assertTrue(r.isCartHandover)
        assertFalse(r.showsQueuePosition)
        assertFalse(r.showsPickupTimerNotStarted)
        assertEquals("Pending", r.statusBadgeLabel)
    }

    @Test
    fun plainPendingReservationWaitsForACopy() {
        listOf(null, "Reservation").forEach { kind ->
            val r = reservation("pending", kind = kind)
            assertEquals("Waiting for a copy", r.statusBadgeLabel)
            assertTrue(r.showsQueuePosition)
            assertTrue(r.showsPickupTimerNotStarted)
        }
    }

    @Test
    fun approvedLabelDependsOnAssignedCopy() {
        val prep = reservation("approved", barcode = "B-1")
        assertEquals("Preparing", prep.statusBadgeLabel)
        assertEquals("Staff are preparing your copy. Wait for the Ready for pickup notice.", prep.instructionsText)
        val waiting = reservation("approved")
        assertEquals("Waiting for a copy", waiting.statusBadgeLabel)
        assertEquals("Check this page for request updates.", waiting.instructionsText)
    }

    @Test
    fun serverLabelAndInstructionsWin() {
        val r = reservation("approved", barcode = "B-1", label = "Ready at desk 2", instructions = "Bring your ID")
        assertEquals("Ready at desk 2", r.statusBadgeLabel)
        assertEquals("Bring your ID", r.instructionsText)
    }

    @Test
    fun terminalStatusesUseWebLabelsAndCancelRules() {
        assertEquals("Ready for pickup", reservation("ready_for_pickup").statusBadgeLabel)
        assertTrue(reservation("ready_for_pickup").isCancellable)
        assertEquals("Collected", reservation("claimed").statusBadgeLabel)
        assertFalse(reservation("claimed").isCancellable)
        assertEquals("Cancelled", reservation("cancelled").statusBadgeLabel)
        assertEquals("Expired", reservation("expired").statusBadgeLabel)
        assertFalse(reservation("cancelled").isCancellable)
        assertFalse(reservation("expired").isCancellable)
    }

    @Test
    fun stageLabelsMapKnownAndHumanizeUnknown() {
        assertEquals("Request received", reservationStageLabel("received"))
        assertEquals("On hold", reservationStageLabel("on_hold"))
    }

    // --- Notification routes ---

    @Test
    fun notificationPathsMapThroughTheAllowlist() {
        assertEquals("borrowing_history", notificationDashboardRoute("/student/borrowing"))
        assertEquals("printing_service", notificationDashboardRoute("/faculty/printing"))
        assertEquals("fines", notificationDashboardRoute("/student/fines?tab=unpaid"))
        assertEquals("reserve_book", notificationDashboardRoute("/student/reservations/"))
        assertEquals("Dashboard", notificationDashboardRoute("/student/dashboard"))
        assertEquals("clearance", notificationDashboardRoute("/student/clearance"))
        assertEquals("attendance", notificationDashboardRoute("/student/attendance"))
    }

    @Test
    fun unknownOrForeignNotificationPathsDoNotNavigate() {
        assertNull(notificationDashboardRoute("/student/notifications"))
        assertNull(notificationDashboardRoute("/admin/attendance"))
        assertNull(notificationDashboardRoute("/student/unknown"))
        assertNull(notificationDashboardRoute("https://evil.example/student/fines"))
        assertNull(notificationDashboardRoute(""))
        assertNull(notificationDashboardRoute(null))
    }

    // --- Clearance ---

    private val now = Instant.parse("2026-11-17T00:00:00Z")

    private fun lostBook(
        status: String,
        charge: Double,
        pay: String,
        resolution: String? = null,
        title: String? = null,
        verifiedAt: String? = null,
    ) = ClearanceLostBookDto(
        title = title,
        status = status,
        replacementCharge = charge,
        paymentStatus = pay,
        chargeResolution = resolution,
        verifiedAt = verifiedAt,
    )

    @Test
    fun computedStatusBeatsStatusForCleared() {
        val standing = ClearanceRecordDto(status = "Not Cleared", computedStatus = "Cleared").toClearanceStanding(now)
        assertTrue(standing.isCleared)
        assertEquals("You have no library obligations.", standing.headline)
        assertEquals("Requirements complete", standing.statusLabel)
    }

    @Test
    fun activeOverrideApprovesAnUnclearedRecord() {
        val record = ClearanceRecordDto(status = "Not Cleared", activeOverride = ClearanceOverrideDto(status = "Cleared"))
        val standing = record.toClearanceStanding(now)
        assertTrue(standing.approvedOverride)
        assertEquals("Your clearance has an authorized approval.", standing.headline)
        assertEquals("Approved by override", standing.statusLabel)
    }

    @Test
    fun unclearedHeadlineFollowsScheduleAndDeadline() {
        val none = ClearanceRecordDto(status = "Not Cleared").toClearanceStanding(now)
        assertEquals("Review your current library requirements.", none.headline)
        assertEquals("Requirements to complete", none.statusLabel)

        val past = ClearanceRecordDto(status = "Not Cleared", schedule = ClearanceScheduleDto(deadlineAt = "2026-11-01T00:00:00Z"))
            .toClearanceStanding(now)
        assertEquals("Your clearance is currently blocked.", past.headline)
        assertEquals("Clearance overdue", past.statusLabel)

        val future = ClearanceRecordDto(status = "Not Cleared", schedule = ClearanceScheduleDto(deadlineAt = "2026-12-01T00:00:00Z"))
            .toClearanceStanding(now)
        assertEquals("Complete your library requirements before clearance day.", future.headline)
    }

    @Test
    fun onlyQuotedUnpaidConfirmedLossesAreCharges() {
        val rows = listOf(
            lostBook("Confirmed", 300.0, "Unpaid", title = "Quoted Implicit", verifiedAt = "2026-11-10T01:00:00.000Z"),
            lostBook("Confirmed", 0.0, "Unpaid", title = "Awaiting Quote"),
            lostBook("Confirmed", 450.0, "Unpaid", resolution = "Book Price", title = "Book Price Loss", verifiedAt = "2026-11-11T02:00:00.000Z"),
            lostBook("Confirmed", 220.0, "Unpaid", resolution = "book price", title = "Lowercase Book Price", verifiedAt = "2026-11-12T03:00:00.000Z"),
            lostBook("Reported", 300.0, "Unpaid", title = "Still Reported"),
            lostBook("Pending", 300.0, "Unpaid", resolution = "Book Price", title = "Still Pending"),
            lostBook("Confirmed", 300.0, "Paid", resolution = "Book Price", title = "Already Paid"),
            lostBook("Confirmed", 300.0, "Unpaid", resolution = "Waived", title = "Waived Loss"),
        )
        val standing = ClearanceRecordDto(status = "Not Cleared", lostBooks = rows).toClearanceStanding(now)
        assertEquals(3, standing.lostBooks.size)
        assertEquals(listOf("Quoted Implicit", "Book Price Loss", "Lowercase Book Price"), standing.lostBooks.map { it.title })
        assertEquals(listOf(300.0, 450.0, 220.0), standing.lostBooks.map { it.replacementCharge })
        assertEquals(
            listOf("2026-11-10T01:00:00.000Z", "2026-11-11T02:00:00.000Z", "2026-11-12T03:00:00.000Z"),
            standing.lostBooks.map { it.verifiedAt },
        )
        assertTrue(standing.hasLostAwaitingQuotation)

        val without = ClearanceRecordDto(status = "Not Cleared", lostBooks = rows - rows[1]).toClearanceStanding(now)
        assertFalse(without.hasLostAwaitingQuotation)
    }

    @Test
    fun chargeResolutionParsesFromEitherCasing() {
        val snake = gson.fromJson("""{"charge_resolution":"Quoted"}""", ClearanceLostBookDto::class.java)
        val camel = gson.fromJson("""{"chargeResolution":"Quoted"}""", ClearanceLostBookDto::class.java)
        assertEquals("Quoted", snake.chargeResolution)
        assertEquals("Quoted", camel.chargeResolution)
    }
}
