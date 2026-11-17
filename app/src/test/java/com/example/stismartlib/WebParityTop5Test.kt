package com.example.stismartlib

import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.BorrowStatus
import com.example.stismartlib.data.models.BorrowingRecord
import com.example.stismartlib.data.models.FineStatus
import com.example.stismartlib.data.models.Reservation
import com.example.stismartlib.data.models.reservationStageLabel
import com.example.stismartlib.network.dto.BorrowingHistoryDataDto
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
