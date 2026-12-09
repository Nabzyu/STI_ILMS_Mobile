package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.ui.dashboard.catalog.ScheduleFormState
import com.example.stismartlib.ui.dashboard.catalog.nextScheduleRequestId
import com.example.stismartlib.ui.dashboard.catalog.submitScheduledBorrowing
import com.example.stismartlib.ui.format.formatDateTime
import com.example.stismartlib.ui.format.formatDateTimeOrDate
import com.example.stismartlib.ui.format.formatPickupDateLabel
import com.example.stismartlib.ui.format.parseServerInstant
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
 * BRW-01 & BRW-02 tracer contracts through the public [LibraryRepository] API and pure form helpers.
 * Strictly fake API (`routedLibraryApi`) — zero requests sent to production (D-00b).
 */
class BorrowingScheduleContractTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    private val requests = ConcurrentLinkedQueue<String>()
    private val postBodies = ConcurrentLinkedQueue<String>()

    @Volatile
    private var override: (Request) -> Pair<Int, String>? = { null }

    @Before
    fun setUp() {
        store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        requests.clear()
        postBodies.clear()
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
        if (request.method == "POST") {
            postBodies.add(Buffer().also { request.body?.writeTo(it) }.readUtf8())
        }
    }

    private fun ok(data: String, status: Int = 200) = status to """{"success":true,"data":$data}"""

    private fun scheduleJson(
        id: Int = 12,
        titleId: Int = 5,
        title: String = "Clean Code",
        pickupDate: String = "2026-12-11",
        status: String = "scheduled",
        reservationId: Int? = null,
        reason: String? = null,
    ): String {
        val resPart = reservationId?.toString() ?: "null"
        val reasonPart = reason?.let { "\"$it\"" } ?: "null"
        return """{"scheduleId":$id,"titleId":$titleId,"title":"$title","pickupDate":"$pickupDate","status":"$status","reservationId":$resPart,"reason":$reasonPart}"""
    }

    private fun reply(request: Request): Pair<Int, String> = override(request) ?: when {
        request.method == "GET" && request.url.encodedPath == "/api/v1/borrowing-schedules/dates" -> ok(
            """{"available":true,"dates":["2026-12-10","2026-12-11","2026-12-12","2026-12-14","2026-12-15","2026-12-16","2026-12-17","2026-12-18","2026-12-19","2026-12-21"],"semesterEnd":"2027-03-31"}""",
        )
        request.method == "GET" && request.url.encodedPath == "/api/v1/borrowing-schedules" -> ok(
            """[${scheduleJson()}]""",
        )
        request.method == "POST" && request.url.encodedPath == "/api/v1/borrowing-schedules" -> ok(
            scheduleJson(),
            status = 201,
        )
        request.method == "PUT" && request.url.encodedPath == "/api/v1/borrowing-schedules/12/cancel" -> ok(
            scheduleJson(status = "cancelled", reason = "Cancelled by you."),
        )
        request.method == "GET" && request.url.encodedPath == "/api/v1/borrow/cart-state" -> ok(
            """{"activeTitleIds":[7],"outstandingBalance":25.5}""",
        )
        else -> 404 to """{"success":false,"code":"NOT_FOUND","message":"Not found."}"""
    }

    @Test
    fun datesEndpointParsesAvailableDatesAndSemesterEnd() = runBlocking {
        val result = repository.loadBorrowingScheduleDates()

        assertTrue(result.available)
        // Must NOT truncate server-returned dates to 7 days (D-02, 14-RESEARCH.md)
        assertEquals(10, result.dates.size)
        assertEquals("2026-12-10", result.dates.first())
        assertEquals("2026-12-21", result.dates.last())
        assertEquals("2027-03-31", result.semesterEnd)
        assertEquals(listOf("GET /api/v1/borrowing-schedules/dates"), requests.toList())

        override = { ok("""{"available":false,"dates":[],"semesterEnd":null}""") }
        val unavailable = repository.loadBorrowingScheduleDates()
        assertFalse(unavailable.available)
        assertTrue(unavailable.dates.isEmpty())
        assertNull(unavailable.semesterEnd)
    }

    @Test
    fun createSchedulePostsExactBodyAndReusesClientRequestId() = runBlocking {
        val idRegex = Regex("^[A-Za-z0-9_-]{16,64}$")
        val (date1, key1) = nextScheduleRequestId("", "", "2026-12-11")
        assertEquals("2026-12-11", date1)
        assertEquals(36, key1.length)
        assertTrue("UUID must match server regex", idRegex.matches(key1))

        // Retrying the same date reuses the exact same clientRequestId
        val (retryDate, retryKey) = nextScheduleRequestId(date1, key1, "2026-12-11")
        assertEquals("2026-12-11", retryDate)
        assertEquals(key1, retryKey)

        // Changing the pickup date generates a fresh UUID
        val (date2, key2) = nextScheduleRequestId(date1, key1, "2026-12-12")
        assertEquals("2026-12-12", date2)
        assertNotEquals(key1, key2)
        assertTrue(idRegex.matches(key2))

        // Simulate failed first attempt followed by retry via submitScheduledBorrowing
        var attemptCount = 0
        override = { req ->
            if (req.method == "POST" && req.url.encodedPath == "/api/v1/borrowing-schedules") {
                attemptCount++
                if (attemptCount == 1) {
                    503 to """{"success":false,"code":"SERVER_BUSY","message":"Try again."}"""
                } else {
                    ok(scheduleJson(pickupDate = "2026-12-11"), status = 201)
                }
            } else {
                null
            }
        }

        val initial = ScheduleFormState(
            loading = false,
            dates = listOf("2026-12-11", "2026-12-12"),
            selectedDate = "2026-12-11",
            busy = true,
            confirming = true,
        )
        val failed = submitScheduledBorrowing(initial) {
            repository.createBorrowingSchedule("5", "2026-12-11", key1)
        }
        assertFalse(failed.busy)
        assertFalse(failed.saved)
        assertTrue(failed.confirming)
        assertNotNull(failed.error)

        val succeeded = submitScheduledBorrowing(failed.copy(busy = true, error = null)) {
            repository.createBorrowingSchedule("5", "2026-12-11", retryKey)
        }
        assertFalse(succeeded.busy)
        assertTrue(succeeded.saved)
        assertFalse(succeeded.confirming)
        assertNull(succeeded.error)

        // Both POST bodies sent exact JSON fields with the identical clientRequestId
        val bodies = postBodies.toList()
        assertEquals(2, bodies.size)
        bodies.forEach { raw ->
            val obj = JsonParser.parseString(raw).asJsonObject
            assertEquals(5, obj.get("titleId").asInt)
            assertEquals("2026-12-11", obj.get("pickupDate").asString)
            assertEquals(key1, obj.get("clientRequestId").asString)
        }
        // Successful create reloads schedules via reloadAfterWrite
        assertTrue(requests.contains("GET /api/v1/borrowing-schedules"))
        assertEquals(1, repository.borrowingSchedules.size)
        assertTrue(repository.borrowingSchedules.single().isPending)
        assertEquals("Scheduled", repository.borrowingSchedules.single().statusBadgeLabel)
    }

    @Test
    fun submitScheduledBorrowingRethrowsCancellationException() {
        val state = ScheduleFormState(loading = false, selectedDate = "2026-12-11", busy = true)
        assertThrows(CancellationException::class.java) {
            runBlocking {
                submitScheduledBorrowing(state) { throw CancellationException("cancelled") }
            }
        }
    }

    @Test
    fun createScheduleSurvivesReloadFailureAfterAcceptedWrite() = runBlocking {
        override = { req ->
            if (req.method == "GET" && req.url.encodedPath == "/api/v1/borrowing-schedules") {
                500 to """{"success":false,"code":"SERVER_ERROR","message":"Reload failed."}"""
            } else {
                null
            }
        }

        val saved = repository.createBorrowingSchedule("5", "2026-12-11", "11111111-1111-4111-8111-111111111111")
        assertEquals("12", saved.id)
        assertEquals("2026-12-11", saved.pickupDate)
        // Reload error is recorded on borrowingSchedulesError, not thrown as a write failure
        assertNotNull(repository.borrowingSchedulesError)
    }

    @Test
    fun formatPickupDateLabelFormatsExactIsoDateWithoutDayShift() {
        assertEquals("Fri, Dec 11, 2026", formatPickupDateLabel("2026-12-11"))
        assertEquals("Thu, Dec 10, 2026", formatPickupDateLabel("2026-12-10"))
        assertEquals("", formatPickupDateLabel("   "))

        val utcInstant = parseServerInstant("2026-12-10T09:00:00Z")
        val manilaInstant = parseServerInstant("2026-12-10T17:00:00+08:00")
        assertNotNull(utcInstant)
        assertEquals(utcInstant, manilaInstant)
        assertNull(parseServerInstant("2026-12-10"))
        assertNull(parseServerInstant(null))

        assertEquals("Dec 10, 2026 5:00 PM", formatDateTime("2026-12-10T17:00:00+08:00"))
        assertEquals("Dec 10, 2026 5:00 PM", formatDateTime("2026-12-10T09:00:00Z"))
        assertEquals("Dec 10, 2026 5:00 PM", formatDateTimeOrDate("2026-12-10T17:00:00+08:00"))
        assertEquals("Dec 10, 2026", formatDateTimeOrDate("2026-12-10"))
    }

    @Test
    fun loadCartStatePopulatesOutstandingBalanceAndRespectsSessionGuard() = runBlocking {
        // Fractional Double decodes without integer truncation
        val balance = repository.loadCartState()
        assertEquals(25.5, balance!!, 0.0001)
        assertEquals(25.5, repository.cartOutstandingBalance!!, 0.0001)
        assertEquals(listOf("GET /api/v1/borrow/cart-state"), requests.toList())

        // Populate schedule list + error too, then verify logout clears all three new fields
        repository.loadBorrowingSchedules()
        assertEquals(1, repository.borrowingSchedules.size)
        repository.logout()
        assertTrue(repository.borrowingSchedules.isEmpty())
        assertNull(repository.borrowingSchedulesError)
        assertNull(repository.cartOutstandingBalance)

        // Late reply arriving after logout must NOT overwrite cleared cartOutstandingBalance
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        override = { req ->
            if (req.url.encodedPath == "/api/v1/borrow/cart-state") {
                entered.countDown()
                release.await(5, TimeUnit.SECONDS)
                ok("""{"activeTitleIds":[],"outstandingBalance":99.75}""")
            } else {
                null
            }
        }

        val deferred = async(Dispatchers.IO) { repository.loadCartState() }
        assertTrue(entered.await(5, TimeUnit.SECONDS))
        repository.logout()
        release.countDown()

        assertNull(deferred.await())
        assertNull(repository.cartOutstandingBalance)
    }

    @Test
    fun rejectsNonPositiveTitleIdAndScheduleIdWithoutNetworkCall() {
        for (bad in listOf("0", "-5", "abc", "")) {
            assertThrows(ApiException::class.java) {
                runBlocking {
                    repository.createBorrowingSchedule(bad, "2026-12-11", "11111111-1111-4111-8111-111111111111")
                }
            }
            assertThrows(ApiException::class.java) {
                runBlocking { repository.cancelBorrowingSchedule(bad) }
            }
        }
        assertTrue("No network request should fire for invalid IDs", requests.isEmpty())
    }

    @Test
    fun cancelBorrowingScheduleUpdatesOptimisticallyAndReloadsSafely() = runBlocking {
        repository.loadBorrowingSchedules()
        assertEquals("scheduled", repository.borrowingSchedules.single().status)

        // Force reload failure so we prove optimistic replacement works and accepted cancel never fails
        override = { req ->
            if (req.method == "GET" && req.url.encodedPath == "/api/v1/borrowing-schedules") {
                500 to """{"success":false,"code":"SERVER_ERROR","message":"Reload failed."}"""
            } else {
                null
            }
        }

        val cancelled = repository.cancelBorrowingSchedule("12")
        assertEquals("cancelled", cancelled.status)
        assertEquals("Cancelled", cancelled.statusBadgeLabel)
        assertEquals("Cancelled by you.", cancelled.reason)
        assertEquals("cancelled", repository.borrowingSchedules.single().status)
        assertTrue(requests.contains("PUT /api/v1/borrowing-schedules/12/cancel"))
    }

    @Test
    fun syncCartWithServerUpdatesOutstandingBalanceAndDropsActiveTitles() = runBlocking {
        repository.addToCart(
            Book(
                id = "7",
                title = "Active Loan Book",
                author = "Author",
                isbn = "123",
                category = "CS",
                yearPublished = 2024,
                publisher = "Pub",
                shelfLocation = "A-1",
                availableCopies = 1,
                totalCopies = 1,
                description = "Desc",
            ),
        )
        val dropped = repository.syncCartWithServer()
        assertEquals(1, dropped)
        assertTrue(repository.cart.isEmpty())
        assertEquals(25.5, repository.cartOutstandingBalance!!, 0.0001)
    }

    @Test
    fun lateBorrowingSchedulesReplyAfterLogoutIsDropped() = runBlocking {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        override = { req ->
            if (req.url.encodedPath == "/api/v1/borrowing-schedules") {
                entered.countDown()
                release.await(5, TimeUnit.SECONDS)
                ok("""[${scheduleJson()}]""")
            } else {
                null
            }
        }

        val job = async(Dispatchers.IO) { repository.loadBorrowingSchedules() }
        assertTrue(entered.await(5, TimeUnit.SECONDS))
        repository.logout()
        release.countDown()
        job.await()

        assertTrue(repository.borrowingSchedules.isEmpty())
        assertNull(repository.borrowingSchedulesError)
    }
}
