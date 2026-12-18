package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.ui.dashboard.history.ReportLostState
import com.example.stismartlib.ui.dashboard.history.submitLostReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * CLR-01: fake-API contract tests for student lost-book reporting and ReportLostDialog state.
 * Strictly fake API (`routedLibraryApi`) — zero requests sent to production (D-00b).
 */
class LostBookReportContractTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    private val requests = ConcurrentLinkedQueue<String>()
    private val reported = AtomicBoolean(false)
    private val reloadPaths = setOf(
        "/api/v1/borrowing/history",
        "/api/v1/clearance/me",
        "/api/v1/borrowing/my-books",
    )

    @Volatile
    private var override: (Request) -> Pair<Int, String>? = { null }

    @Before
    fun setUp() {
        store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        requests.clear()
        reported.set(false)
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
        if (request.method == "POST" && request.url.encodedPath == "/api/v1/clearance/lost-books/11/report") {
            reported.set(true)
        }
    }

    private fun ok(data: String, code: Int = 200) = code to """{"success":true,"data":$data}"""

    private fun historyPayload(lostReportStatus: String? = null): String {
        val lostField = lostReportStatus?.let { ""","lostReportStatus":"$it"""" }.orEmpty()
        return """{"items":[{"transactionId":11,"titleId":5,"title":"Clean Code","status":"Borrowed",""" +
            """"borrowDate":"2026-11-01","dueDate":"2026-11-15"$lostField}]}"""
    }

    private fun clearancePayload(): String =
        """{"status":"Not Cleared","computedStatus":"Not Cleared","reason":"Lost book report pending",""" +
            """"summary":{"activeLoans":1,"unpaidOverdueFines":0,"unpaidReplacementCharges":0,"totalOutstanding":0,"blockCount":1},""" +
            """"loans":[],"fines":[],"lostBooks":[{"lostBookReportId":14,"transactionId":11,"title":"Clean Code",""" +
            """"status":"Pending","paymentStatus":"Unpaid"}]}"""

    private fun myBooksPayload(): String =
        """{"items":[{"transactionId":11,"titleId":5,"title":"Clean Code","author":"Robert C. Martin",""" +
            """"status":"Borrowed","borrowDate":"2026-11-01","dueDate":"2026-11-15"}]}"""

    private fun reply(request: Request): Pair<Int, String> = override(request) ?: when (request.url.encodedPath) {
        "/api/v1/borrowing/history" -> ok(historyPayload(if (reported.get()) "Pending" else null))
        "/api/v1/clearance/lost-books/11/report" -> ok("""{"lostBookReportId":14,"status":"Pending"}""", code = 201)
        "/api/v1/clearance/me" -> ok(clearancePayload())
        "/api/v1/borrowing/my-books" -> ok(myBooksPayload())
        else -> 404 to ""
    }

    @Test
    fun reportLostBookSetsOptimisticPendingAndReloadsAllThreeLists() = runBlocking {
        repository.loadBorrowingHistory()
        assertNull(repository.borrowingHistory.single().lostReportStatus)
        assertTrue(repository.borrowingHistory.single().canReportLost)

        val statusBeforeHistoryReload = AtomicReference<String?>(null)
        override = { request ->
            if (request.method == "GET" && request.url.encodedPath == "/api/v1/borrowing/history") {
                statusBeforeHistoryReload.set(repository.borrowingHistory.singleOrNull { it.id == "11" }?.lostReportStatus)
            }
            null
        }

        repository.reportLostBook("11")

        assertEquals("Pending", statusBeforeHistoryReload.get())
        assertEquals("Pending", repository.borrowingHistory.single().lostReportStatus)
        assertFalse(repository.borrowingHistory.single().canReportLost)
        assertNotNull(repository.clearance)
        assertEquals(1, repository.myBooks.size)
        assertEquals(
            listOf(
                "GET /api/v1/borrowing/history",
                "POST /api/v1/clearance/lost-books/11/report",
                "GET /api/v1/borrowing/history",
                "GET /api/v1/clearance/me",
                "GET /api/v1/borrowing/my-books",
            ),
            requests.toList(),
        )
    }

    @Test
    fun reportLostDialogSuccessSetsSubmittedTrue() = runBlocking {
        val next = submitLostReport(ReportLostState(busy = true, error = "Old error")) {
            repository.reportLostBook("11")
        }

        assertFalse(next.busy)
        assertNull(next.error)
        assertTrue(next.submitted)
    }

    @Test
    fun reportLostBookFailedReloadStillSucceeds() = runBlocking {
        repository.loadBorrowingHistory()
        assertNull(repository.borrowingHistory.single().lostReportStatus)

        override = { request ->
            if (request.url.encodedPath in reloadPaths) {
                500 to """{"success":false,"code":"SERVER_ERROR","message":"Database timeout"}"""
            } else {
                null
            }
        }

        val state = submitLostReport(ReportLostState(busy = true)) {
            repository.reportLostBook("11")
        }

        assertFalse(state.busy)
        assertNull(state.error)
        assertTrue(state.submitted)
        assertEquals("Pending", repository.borrowingHistory.single { it.id == "11" }.lostReportStatus)
        assertFalse(repository.borrowingHistory.single { it.id == "11" }.canReportLost)
        assertEquals(
            listOf(
                "GET /api/v1/borrowing/history",
                "POST /api/v1/clearance/lost-books/11/report",
                "GET /api/v1/borrowing/history",
                "GET /api/v1/clearance/me",
                "GET /api/v1/borrowing/my-books",
            ),
            requests.toList(),
        )
    }

    @Test
    fun reportLostBookLateReplyAfterLogoutWritesNothing() = runBlocking {
        repository.loadBorrowingHistory()
        assertEquals(1, repository.borrowingHistory.size)

        val postEntered = CountDownLatch(1)
        val releasePost = CountDownLatch(1)
        override = { request ->
            if (request.method == "POST" && request.url.encodedPath == "/api/v1/clearance/lost-books/11/report") {
                postEntered.countDown()
                releasePost.await(5, TimeUnit.SECONDS)
                ok("""{"lostBookReportId":14,"status":"Pending"}""", code = 201)
            } else {
                null
            }
        }

        val inFlight = async(Dispatchers.Default) { repository.reportLostBook("11") }
        assertTrue("POST did not start in time", postEntered.await(5, TimeUnit.SECONDS))

        val logoutJob = repository.logout()
        releasePost.countDown()
        inFlight.await()
        logoutJob?.join()

        assertTrue(repository.borrowingHistory.isEmpty())
        assertNull(repository.clearance)
        assertTrue(repository.myBooks.isEmpty())
    }

    @Test
    fun reportLostBookRejectsInvalidIdAndRethrowsCancellation() = runBlocking {
        assertThrows(ApiException::class.java) { runBlocking { repository.reportLostBook("0") } }
        assertThrows(ApiException::class.java) { runBlocking { repository.reportLostBook("-3") } }
        assertThrows(ApiException::class.java) { runBlocking { repository.reportLostBook("abc") } }
        assertTrue("Invalid IDs must not hit the network: ${requests.toList()}", requests.isEmpty())

        try {
            submitLostReport(ReportLostState(busy = true)) {
                throw CancellationException("dialog closed")
            }
            fail("submitLostReport swallowed CancellationException")
        } catch (_: CancellationException) {
            // expected
        }

        val postEntered = CountDownLatch(1)
        val releasePost = CountDownLatch(1)
        override = { request ->
            if (request.method == "POST" && request.url.encodedPath == "/api/v1/clearance/lost-books/11/report") {
                postEntered.countDown()
                releasePost.await(5, TimeUnit.SECONDS)
                ok("""{"lostBookReportId":14,"status":"Pending"}""", code = 201)
            } else {
                null
            }
        }

        val cancellationSeen = AtomicReference<CancellationException?>(null)
        val job = launch(Dispatchers.Default) {
            try {
                repository.reportLostBook("11")
            } catch (cancelled: CancellationException) {
                cancellationSeen.set(cancelled)
                throw cancelled
            }
        }
        assertTrue("POST did not start in time", postEntered.await(5, TimeUnit.SECONDS))
        job.cancel()
        releasePost.countDown()
        job.join()

        assertNotNull("reportLostBook must rethrow CancellationException", cancellationSeen.get())
    }

    @Test
    fun reportLostDialogReducerKeepsDialogOpenOnErrorAndAllowsRetry() = runBlocking {
        override = { request ->
            if (request.method == "POST") {
                409 to """{"success":false,"code":"LOST_BOOK_ALREADY_REPORTED","message":"This book has already been reported lost."}"""
            } else {
                null
            }
        }

        val after409 = submitLostReport(ReportLostState(busy = true)) {
            repository.reportLostBook("11")
        }
        assertFalse(after409.busy)
        assertFalse(after409.submitted)
        assertEquals("This book has already been reported lost.", after409.error)

        override = { request ->
            if (request.method == "POST") {
                500 to """{"success":false,"code":"INTERNAL_ERROR","message":"SQL syntax error in stack trace /app/src/clearance.ts"}"""
            } else {
                null
            }
        }

        val after500 = submitLostReport(after409.copy(busy = true, error = null)) {
            repository.reportLostBook("11")
        }
        assertFalse(after500.busy)
        assertFalse(after500.submitted)
        assertNotNull(after500.error)
        assertFalse("Internal SQL details must be sanitized", after500.error!!.contains("SQL", ignoreCase = true))
        assertFalse("Internal stack details must be sanitized", after500.error!!.contains("stack", ignoreCase = true))

        override = { request ->
            if (request.method == "POST") {
                ok("""{"lostBookReportId":14,"status":"Pending","alreadyReported":true}""", code = 201)
            } else {
                null
            }
        }

        val afterRetry = submitLostReport(after500.copy(busy = true, error = null)) {
            repository.reportLostBook("11")
        }
        assertFalse(afterRetry.busy)
        assertNull(afterRetry.error)
        assertTrue(afterRetry.submitted)
    }
}
