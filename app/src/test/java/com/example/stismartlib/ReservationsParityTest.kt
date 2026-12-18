package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.BorrowingSchedule
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.Reservation
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiConfig
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.network.coverImageUrl
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.ui.dashboard.reserve.CancelActionState
import com.example.stismartlib.ui.dashboard.reserve.formatWaitingExpiryDate
import com.example.stismartlib.ui.dashboard.reserve.loadRequestsAndSchedulesInParallel
import com.example.stismartlib.ui.dashboard.reserve.partitionReservations
import com.example.stismartlib.ui.dashboard.reserve.runCancelAction
import com.example.stismartlib.ui.dashboard.reserve.visibleBorrowingSchedules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * BRW-02 & BRW-03 parity tests through [LibraryRepository] and pure screen helpers.
 * Strictly fake API (`routedLibraryApi`) — zero requests sent to production (D-00b).
 */
class ReservationsParityTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    private val requests = ConcurrentLinkedQueue<String>()

    @Volatile
    private var override: (Request) -> Pair<Int, String>? = { null }

    @Before
    fun setUp() {
        store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        requests.clear()
        override = { null }
        ApiClient.apiOverride = routedLibraryApi(onRequest = ::record, reply = ::reply)
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun record(request: Request) {
        requests.add("${request.method} ${request.url.encodedPath}")
    }

    private fun ok(data: String, status: Int = 200) = status to """{"success":true,"data":$data}"""

    private fun reservationJson(
        id: Int = 42,
        titleId: Int = 5,
        title: String = "Clean Code",
        status: String = "pending",
        requestKind: String = "Reservation",
        queuePosition: Int = 2,
        coverImagePath: String? = "covers/clean-code.jpg",
        reservedAt: String = "2026-12-09T09:30:00.000Z",
        pickupDeadline: String? = "2026-12-12T08:00:00.000Z",
        scheduledPickupDate: String? = "2026-12-12",
        waitingExpiresAt: String? = "2026-12-16T09:30:00.000Z",
        accessionNumber: String? = "ACC-0042",
        barcode: String? = "BC-0042",
        eventAt: String = "2026-12-09T09:30:00.000Z",
    ): String {
        val coverPart = coverImagePath?.let { "\"$it\"" } ?: "null"
        val deadlinePart = pickupDeadline?.let { "\"$it\"" } ?: "null"
        val schedPart = scheduledPickupDate?.let { "\"$it\"" } ?: "null"
        val waitPart = waitingExpiresAt?.let { "\"$it\"" } ?: "null"
        val accPart = accessionNumber?.let { "\"$it\"" } ?: "null"
        val barcodePart = barcode?.let { "\"$it\"" } ?: "null"
        return """{
            "reservationId":$id,
            "titleId":$titleId,
            "title":"$title",
            "author":"Robert C. Martin",
            "coverImagePath":$coverPart,
            "queuePosition":$queuePosition,
            "status":"$status",
            "reservedAt":"$reservedAt",
            "pickupDeadline":$deadlinePart,
            "scheduledPickupDate":$schedPart,
            "waitingExpiresAt":$waitPart,
            "requestKind":"$requestKind",
            "statusLabel":"Waiting for a copy",
            "instructions":"Wait for staff confirmation.",
            "conditionStatus":"Good",
            "accessionNumber":$accPart,
            "barcode":$barcodePart,
            "emailStatus":null,
            "events":[{"status":"received","at":"$eventAt"}]
        }"""
    }

    private fun scheduleJson(
        id: Int = 12,
        titleId: Int = 5,
        title: String = "Clean Code",
        pickupDate: String = "2026-12-11",
        status: String = "scheduled",
        reason: String? = null,
    ): String {
        val reasonPart = reason?.let { "\"$it\"" } ?: "null"
        return """{"scheduleId":$id,"titleId":$titleId,"title":"$title","pickupDate":"$pickupDate","status":"$status","reservationId":null,"reason":$reasonPart}"""
    }

    private fun reply(request: Request): Pair<Int, String> = override(request) ?: when {
        request.method == "GET" && request.url.encodedPath == "/api/v1/reservations" -> ok(
            """[${reservationJson()}]""",
        )
        request.method == "PUT" && request.url.encodedPath == "/api/v1/reservations/42/cancel" -> ok(
            """{"cancelled":true}""",
        )
        request.method == "GET" && request.url.encodedPath == "/api/v1/borrowing-schedules" -> ok(
            """[${scheduleJson()}]""",
        )
        request.method == "PUT" && request.url.encodedPath == "/api/v1/borrowing-schedules/12/cancel" -> ok(
            scheduleJson(status = "cancelled", reason = "Cancelled by you."),
        )
        else -> 404 to """{"success":false,"code":"NOT_FOUND","message":"Not found."}"""
    }

    @Test
    fun reservationDtoDecodesAllNewFieldsAndPreservesIsoTimestamps() = runBlocking {
        repository.loadReservations()

        assertNull(repository.reservationsError)
        assertEquals(1, repository.reservations.size)
        val item = repository.reservations.first()
        assertEquals("42", item.id)
        assertEquals("5", item.book.id)
        assertEquals(coverImageUrl("covers/clean-code.jpg", ApiConfig.baseUrl), item.book.coverImageUrl)
        assertEquals("2026-12-09T09:30:00.000Z", item.dateReserved)
        assertEquals("2026-12-12T08:00:00.000Z", item.pickupDeadline)
        assertEquals("2026-12-12", item.scheduledPickupDate)
        assertEquals("2026-12-16T09:30:00.000Z", item.waitingExpiresAt)
        assertEquals("ACC-0042", item.accessionNumber)
        assertEquals("BC-0042", item.barcode)
        assertEquals(1, item.events.size)
        assertEquals("2026-12-09T09:30:00.000Z", item.events.first().at)
    }

    @Test
    fun visibleSchedulesFilterHidesPreparedAndShowsScheduledUnfulfilledCancelled() {
        val rows = listOf(
            BorrowingSchedule("1", "10", "Scheduled Book", "2026-12-11", "scheduled"),
            BorrowingSchedule("2", "11", "Prepared Book", "2026-12-12", "prepared", reservationId = "42"),
            BorrowingSchedule("3", "12", "Unfulfilled Book", "2026-12-13", "unfulfilled", reason = "No copies available."),
            BorrowingSchedule("4", "13", "Cancelled Book", "2026-12-14", "cancelled", reason = "Cancelled by you."),
        )

        val visible = visibleBorrowingSchedules(rows)

        assertEquals(listOf("1", "3", "4"), visible.map { it.id })
        assertTrue(visible.none { it.isPrepared })
    }

    @Test
    fun parallelLoadIsolatesIndependentErrors() = runBlocking {
        // Case 1: schedules endpoint returns 500, reservations returns 200.
        override = { req ->
            if (req.url.encodedPath == "/api/v1/borrowing-schedules") {
                500 to """{"success":false,"code":"INTERNAL_ERROR","message":"SQL stack trace at pg/pool.js"}"""
            } else {
                null
            }
        }
        loadRequestsAndSchedulesInParallel(
            loadSchedules = { repository.loadBorrowingSchedules() },
            loadReservations = { repository.loadReservations() },
        )
        assertNotNull(repository.borrowingSchedulesError)
        assertFalse(repository.borrowingSchedulesError!!.contains("pg/pool.js"))
        assertNull(repository.reservationsError)
        assertEquals(1, repository.reservations.size)

        // Case 2: reservations endpoint returns 500, schedules returns 200.
        repository.reservations.clear()
        override = { req ->
            if (req.url.encodedPath == "/api/v1/reservations") {
                500 to """{"success":false,"code":"INTERNAL_ERROR","message":"SQL syntax error"}"""
            } else {
                null
            }
        }
        loadRequestsAndSchedulesInParallel(
            loadSchedules = { repository.loadBorrowingSchedules() },
            loadReservations = { repository.loadReservations() },
        )
        assertNull(repository.borrowingSchedulesError)
        assertEquals(1, repository.borrowingSchedules.size)
        assertNotNull(repository.reservationsError)
        assertFalse(repository.reservationsError!!.contains("SQL"))
    }

    @Test
    fun cancelScheduleActionSurfacesSanitizedErrorAndReloadsOnSuccess() = runBlocking {
        // Failure keeps dialog open with sanitized message
        override = { req ->
            if (req.method == "PUT" && req.url.encodedPath == "/api/v1/borrowing-schedules/12/cancel") {
                500 to """{"success":false,"code":"INTERNAL_ERROR","message":"SQL exception: relation borrowing_schedules failed"}"""
            } else {
                null
            }
        }
        val failed = runCancelAction(
            state = CancelActionState(busy = true),
            fallback = "The schedule could not be cancelled.",
        ) {
            repository.cancelBorrowingSchedule("12")
        }
        assertFalse(failed.busy)
        assertFalse(failed.completed)
        assertNotNull(failed.error)
        assertFalse(failed.error!!.contains("borrowing_schedules"))

        // CancellationException is always rethrown
        var caughtCancellation = false
        try {
            runCancelAction(
                state = CancelActionState(busy = true),
                fallback = "The schedule could not be cancelled.",
            ) {
                throw CancellationException("user left screen")
            }
        } catch (_: CancellationException) {
            caughtCancellation = true
        }
        assertTrue(caughtCancellation)

        // Success with failing reload still succeeds (reloadAfterWrite)
        requests.clear()
        override = { req ->
            when {
                req.method == "PUT" && req.url.encodedPath == "/api/v1/borrowing-schedules/12/cancel" ->
                    ok(scheduleJson(status = "cancelled", reason = "Cancelled by you."))
                req.method == "GET" && req.url.encodedPath == "/api/v1/borrowing-schedules" ->
                    500 to """{"success":false,"code":"INTERNAL_ERROR","message":"Down"}"""
                else -> null
            }
        }
        val succeeded = runCancelAction(
            state = CancelActionState(busy = true),
            fallback = "The schedule could not be cancelled.",
        ) {
            repository.cancelBorrowingSchedule("12")
        }
        assertFalse(succeeded.busy)
        assertTrue(succeeded.completed)
        assertNull(succeeded.error)
        assertEquals(
            listOf(
                "PUT /api/v1/borrowing-schedules/12/cancel",
                "GET /api/v1/borrowing-schedules",
            ),
            requests.toList(),
        )
    }

    private fun stubBook(id: String = "5") = Book(
        id = id,
        title = "Clean Code",
        author = "Robert C. Martin",
        isbn = "",
        category = "",
        yearPublished = 0,
        publisher = "",
        shelfLocation = "",
        availableCopies = 0,
        totalCopies = 1,
        description = "",
    )

    private fun stubReservation(id: String, status: String) = Reservation(
        id = id,
        book = stubBook(),
        queuePosition = 1,
        dateReserved = "2026-12-09T09:30:00.000Z",
        status = status,
    )

    @Test
    fun activeAndHistoryPartitioning() {
        val rows = listOf(
            stubReservation("1", "pending"),
            stubReservation("2", "approved"),
            stubReservation("3", "ready_for_pickup"),
            stubReservation("4", "claimed"),
            stubReservation("5", "cancelled"),
            stubReservation("6", "expired"),
        )

        val (active, history) = partitionReservations(rows)

        assertEquals(listOf("1", "2", "3"), active.map { it.id })
        assertEquals(listOf("4", "5", "6"), history.map { it.id })
        assertTrue(active.all { it.isActiveRequest && !it.isHistoryRequest })
        assertTrue(history.all { it.isHistoryRequest && !it.isActiveRequest })
        // ISO timestamp converts in Asia/Manila (18:00 UTC -> next day 02:00 Manila)
        assertEquals("Dec 17, 2026", formatWaitingExpiryDate("2026-12-16T18:00:00.000Z"))
        assertEquals("Dec 16, 2026", formatWaitingExpiryDate("2026-12-16"))
    }

    @Test
    fun unrecognisedStatusStaysVisibleInActiveListAndIsNotCancellable() {
        val (active, history) = partitionReservations(
            listOf(stubReservation("1", "waiting"), stubReservation("2", "rejected"), stubReservation("3", "claimed")),
        )
        assertEquals(listOf("1", "2"), active.map { it.id })
        assertEquals(listOf("3"), history.map { it.id })
        assertTrue(active.none { it.isCancellable })
    }

    @Test
    fun reservationCancelErrorIsSurfacedNotSwallowed() = runBlocking {
        // 500 with internal SQL message -> sanitized fallback, dialog stays open
        override = { req ->
            if (req.method == "PUT" && req.url.encodedPath == "/api/v1/reservations/42/cancel") {
                500 to """{"success":false,"code":"INTERNAL_ERROR","message":"SQL exception at reservations.service.ts"}"""
            } else {
                null
            }
        }
        val serverFailed = runCancelAction(
            state = CancelActionState(busy = true),
            fallback = "The request could not be cancelled.",
        ) {
            repository.cancelReservation("42")
        }
        assertFalse(serverFailed.busy)
        assertFalse(serverFailed.completed)
        assertNotNull(serverFailed.error)
        assertFalse(serverFailed.error!!.contains("SQL"))
        assertFalse(serverFailed.error!!.contains("reservations.service.ts"))

        // Unexpected non-API error -> uses exact fallback copy
        val fallbackFailed = runCancelAction(
            state = CancelActionState(busy = true),
            fallback = "The request could not be cancelled.",
        ) {
            throw IllegalStateException("internal stack trace")
        }
        assertFalse(fallbackFailed.completed)
        assertEquals("The request could not be cancelled.", fallbackFailed.error)

        // 403 LIBRARY_CLOSED_VIEW_ONLY -> surfaced cleanly, dialog stays open
        override = { req ->
            if (req.method == "PUT" && req.url.encodedPath == "/api/v1/reservations/42/cancel") {
                403 to """{"success":false,"code":"LIBRARY_CLOSED_VIEW_ONLY","message":"The library is currently closed."}"""
            } else {
                null
            }
        }
        val closedFailed = runCancelAction(
            state = CancelActionState(busy = true),
            fallback = "The request could not be cancelled.",
        ) {
            repository.cancelReservation("42")
        }
        assertFalse(closedFailed.busy)
        assertFalse(closedFailed.completed)
        assertEquals("The library is currently closed.", closedFailed.error)

        // Invalid reservation IDs throw ApiException before any network request
        requests.clear()
        for (invalidId in listOf("0", "-3", "abc", "")) {
            assertThrows(ApiException::class.java) {
                runBlocking { repository.cancelReservation(invalidId) }
            }
        }
        assertTrue("Invalid IDs must not hit the network", requests.isEmpty())
    }

    @Test
    fun reservationCancelFailedReloadStillSucceeds() = runBlocking {
        requests.clear()
        override = { req ->
            when {
                req.method == "PUT" && req.url.encodedPath == "/api/v1/reservations/42/cancel" ->
                    ok("""{"cancelled":true}""")
                req.method == "GET" && req.url.encodedPath == "/api/v1/reservations" ->
                    500 to """{"success":false,"code":"INTERNAL_ERROR","message":"SQL error"}"""
                else -> null
            }
        }

        val result = runCancelAction(
            state = CancelActionState(busy = true),
            fallback = "The request could not be cancelled.",
        ) {
            repository.cancelReservation("42")
        }

        assertFalse(result.busy)
        assertTrue(result.completed)
        assertNull(result.error)
        assertEquals(
            listOf(
                "PUT /api/v1/reservations/42/cancel",
                "GET /api/v1/reservations",
            ),
            requests.toList(),
        )
    }

    @Test
    fun lateReservationLoadAfterLogoutWritesNothing() = runBlocking {
        val requestStarted = CountDownLatch(1)
        val allowReply = CountDownLatch(1)
        override = { req ->
            if (req.method == "GET" && req.url.encodedPath == "/api/v1/reservations") {
                requestStarted.countDown()
                allowReply.await(5, TimeUnit.SECONDS)
                ok("""[${reservationJson()}]""")
            } else {
                null
            }
        }

        val loadJob = async(Dispatchers.IO) { repository.loadReservations() }
        assertTrue("Request should start", requestStarted.await(5, TimeUnit.SECONDS))

        repository.logout()
        allowReply.countDown()
        loadJob.await()

        assertTrue(
            "Late reservation load after logout must not write into cleared list",
            repository.reservations.isEmpty(),
        )
        assertNull(repository.reservationsError)
    }
}
