package com.example.stismartlib

import com.example.stismartlib.data.models.AttendanceVisit
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.Reservation
import com.example.stismartlib.ui.dashboard.DashboardRoute
import com.example.stismartlib.ui.dashboard.catalog.filterCatalogCategories
import com.example.stismartlib.ui.dashboard.notifications.notificationDashboardRoute
import com.example.stismartlib.ui.dashboard.printing.PRINT_TYPES
import com.example.stismartlib.ui.dashboard.qr.paginateAttendanceHistory
import com.example.stismartlib.ui.dashboard.reserve.RequestHistoryDateFilter
import com.example.stismartlib.ui.dashboard.reserve.RequestHistorySort
import com.example.stismartlib.ui.dashboard.reserve.filterAndSortRequestHistory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class UiRefinementsTest {

    @Test
    fun catalogCategoryFilterMatchesCaseInsensitively() {
        val categories = listOf("All", "Computer Science", "Business Administration", "Literature")
        assertEquals(categories, filterCatalogCategories(categories, "  "))
        assertEquals(listOf("Computer Science"), filterCatalogCategories(categories, "comp"))
        assertEquals(listOf("Business Administration"), filterCatalogCategories(categories, "ADMIN"))
        assertTrue(filterCatalogCategories(categories, "Medicine").isEmpty())
    }

    @Test
    fun printingOutputTypesExcludeAutomatic() {
        assertEquals(listOf("Monochrome", "Colored"), PRINT_TYPES)
        assertFalse("Automatic" in PRINT_TYPES)
    }

    @Test
    fun requestHistorySortAndDateFilterWork() {
        val today = LocalDate.of(2026, 12, 10)
        val recent = sampleReservation("1", "2026-12-08T09:00:00Z")
        val twoWeeksAgo = sampleReservation("2", "2026-11-26T10:00:00Z")
        val old = sampleReservation("3", "2026-08-01T08:00:00Z")
        val items = listOf(twoWeeksAgo, old, recent)

        assertEquals(
            listOf("1", "2", "3"),
            filterAndSortRequestHistory(items, RequestHistorySort.NEWEST, RequestHistoryDateFilter.ALL, today).map { it.id },
        )
        assertEquals(
            listOf("3", "2", "1"),
            filterAndSortRequestHistory(items, RequestHistorySort.OLDEST, RequestHistoryDateFilter.ALL, today).map { it.id },
        )
        assertEquals(
            listOf("1"),
            filterAndSortRequestHistory(items, RequestHistorySort.NEWEST, RequestHistoryDateFilter.LAST_7_DAYS, today).map { it.id },
        )
        assertEquals(
            listOf("1", "2"),
            filterAndSortRequestHistory(items, RequestHistorySort.NEWEST, RequestHistoryDateFilter.LAST_30_DAYS, today).map { it.id },
        )
    }

    @Test
    fun attendanceHistoryPaginationSlicesAndClamps() {
        val empty = paginateAttendanceHistory(emptyList(), requestedPage = 2, pageSize = 10)
        assertEquals(1, empty.page)
        assertEquals(1, empty.totalPages)
        assertTrue(empty.items.isEmpty())

        val visits = (1..25).map { i ->
            AttendanceVisit(
                date = "2026-12-${i.toString().padStart(2, '0')}",
                purpose = "Study",
                timeIn = "08:00",
                timeOut = "10:00",
                checkoutNote = null,
                status = "Exited",
            )
        }
        val page1 = paginateAttendanceHistory(visits, requestedPage = 1, pageSize = 10)
        assertEquals(1, page1.page)
        assertEquals(3, page1.totalPages)
        assertEquals(1, page1.startIndex)
        assertEquals(10, page1.endIndex)
        assertEquals(10, page1.items.size)

        val page3 = paginateAttendanceHistory(visits, requestedPage = 99, pageSize = 10)
        assertEquals(3, page3.page)
        assertEquals(21, page3.startIndex)
        assertEquals(25, page3.endIndex)
        assertEquals(5, page3.items.size)
    }

    @Test
    fun myBooksNotificationRouteRedirectsToBorrowingHistory() {
        assertEquals(DashboardRoute.BorrowingHistory.route, notificationDashboardRoute("/student/my-books"))
    }

    private fun sampleReservation(id: String, dateReserved: String): Reservation = Reservation(
        id = id,
        book = Book(
            id = id,
            title = "Book $id",
            author = "Author",
            isbn = "000",
            category = "CS",
            yearPublished = 2024,
            publisher = "",
            shelfLocation = "A-1",
            availableCopies = 1,
            totalCopies = 1,
            description = "",
        ),
        queuePosition = 0,
        dateReserved = dateReserved,
        status = "claimed",
    )
}
