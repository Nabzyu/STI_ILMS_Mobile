package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/** TEST-02: the startup refresh against a per-path stub server (partial failure, parallel loads). */
class RefreshStudentDataTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository
    private val ended = mutableListOf<String>()

    @Before
    fun setUp() {
        store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        ended.clear()
        // Mirrors STIOrmocLibraryApp.onCreate.
        ApiClient.onSessionEnded = { code ->
            ended.add(code)
            repository.onServerSessionEnded(code)
        }
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""

    private val notDeployed = 404 to """{"success":false,"code":"NOT_FOUND","message":"Route not found"}"""

    /** Answers like production: no token means 401 JWT_REQUIRED, then one canned reply per exact path. */
    private fun routes(failing: Set<String> = emptySet()): (Request) -> Pair<Int, String> = { request ->
        val path = request.url.encodedPath
        when {
            request.header("Authorization") == null ->
                401 to """{"success":false,"code":"JWT_REQUIRED","message":"Sign in first."}"""
            path in failing -> notDeployed
            else -> when (path) {
                "/api/v1/catalog/books" ->
                    ok("""[{"titleId":1,"title":"Book One"},{"titleId":2,"title":"Book Two"}]""")
                "/api/v1/catalog/research" -> ok("""[{"titleId":3,"title":"Paper One"}]""")
                "/api/v1/borrowing/history" ->
                    ok("""{"items":[{"transactionId":4,"titleId":1,"title":"Book One","status":"returned"}]}""")
                "/api/v1/reservations" ->
                    ok("""[{"reservationId":5,"titleId":1,"title":"Book One","status":"pending"}]""")
                "/api/v1/fines/me" -> ok("""{"items":[{"fineId":6,"title":"Late return","balance":10.0}]}""")
                "/api/v1/notifications" -> ok("""{"items":[{"notificationId":7,"title":"Hello"}]}""")
                "/api/v1/printing/requests" -> ok("""[{"request_id":8,"file_name":"notes.pdf"}]""")
                "/api/v1/fines/receipts", "/api/v1/printing/receipts" -> ok("[]")
                "/api/v1/attendance/pass" ->
                    ok("""{"profile":{"schoolId":"TEST0001"},"summary":{"visitsThisMonth":2}}""")
                // The PNG stays 404 so BitmapFactory never runs on the JVM; /dashboard and
                // /notifications/schedule are silent loads that no test asserts.
                else -> 404 to ""
            }
        }
    }

    private fun listErrors(): Map<String, String?> = mapOf(
        "reservations" to repository.reservationsError,
    )

    @Test
    fun oneFailingEndpointLeavesEveryOtherListLoaded() {
        ApiClient.apiOverride = routedLibraryApi(reply = routes(failing = setOf("/api/v1/reservations")))

        runBlocking { repository.refreshStudentData() }

        assertTrue(repository.reservations.isEmpty())
        assertNotNull(repository.reservationsError)
        assertTrue(repository.books.isNotEmpty())
        assertTrue(repository.research.isNotEmpty())
        assertTrue(repository.borrowingHistory.isNotEmpty())
        assertTrue(repository.fines.isNotEmpty())
        assertTrue(repository.notifications.isNotEmpty())
        assertTrue(repository.printHistory.isNotEmpty())
        assertNotNull(repository.attendancePass)
        assertTrue(repository.session.isAuthenticated)
        assertFalse(repository.isLoading)
        assertTrue(ended.isEmpty())
        assertEquals(listOf("reservations"), listErrors().filterValues { it != null }.keys.toList())
    }

    @Test
    fun startupLoadsRunInParallel() {
        val inFlight = AtomicInteger()
        val maxInFlight = AtomicInteger()
        val healthy = routes()
        ApiClient.apiOverride = routedLibraryApi { request ->
            maxInFlight.accumulateAndGet(inFlight.incrementAndGet()) { a, b -> maxOf(a, b) }
            try {
                Thread.sleep(200)
                healthy(request)
            } finally {
                inFlight.decrementAndGet()
            }
        }

        runBlocking { repository.refreshStudentData() }

        assertTrue("loads ran one at a time (max in flight ${maxInFlight.get()})", maxInFlight.get() >= 3)
    }
}
