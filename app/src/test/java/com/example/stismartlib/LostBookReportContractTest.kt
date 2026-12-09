package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.ui.dashboard.history.ReportLostState
import com.example.stismartlib.ui.dashboard.history.submitLostReport
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** CLR-01: fake-API contract tests for student lost-book reporting and ReportLostDialog state. */
class LostBookReportContractTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    private val requests = ConcurrentLinkedQueue<String>()
    private val reported = AtomicBoolean(false)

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

    private fun reply(request: Request): Pair<Int, String> = override(request) ?: when (request.url.encodedPath) {
        "/api/v1/borrowing/history" -> ok(historyPayload(if (reported.get()) "Pending" else null))
        "/api/v1/clearance/lost-books/11/report" -> ok("""{"lostBookReportId":14,"status":"Pending"}""", code = 201)
        "/api/v1/clearance/me" -> ok(clearancePayload())
        "/api/v1/borrowing/my-books" -> ok("""{"items":[]}""")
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
}
