package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.PageCursor
import com.example.stismartlib.data.orNullOnFailure
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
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
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/** TEST-02: the startup refresh against a per-path stub server (partial failure, parallel loads). */
class RefreshStudentDataTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository
    private val ended = mutableListOf<String>()

    @Before
    fun setUp() = signIn()

    /** A freshly signed-in repository, wired like STIOrmocLibraryApp.onCreate. */
    private fun signIn() {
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
        "fineReceipts" to repository.fineReceiptsError,
        "fines" to repository.finesError,
        "history" to repository.historyError,
        "notifications" to repository.notificationsError,
        "printHistory" to repository.printHistoryError,
    )

    /** True per list once it holds rows; keys match [listErrors] where the list has an error field. */
    private fun listsLoaded(): Map<String, Boolean> = mapOf(
        "books" to repository.books.isNotEmpty(),
        "research" to repository.research.isNotEmpty(),
        "history" to repository.borrowingHistory.isNotEmpty(),
        "reservations" to repository.reservations.isNotEmpty(),
        "fines" to repository.fines.isNotEmpty(),
        "notifications" to repository.notifications.isNotEmpty(),
        "printHistory" to repository.printHistory.isNotEmpty(),
    )

    /** Failing [path] -> the key it owns in both [listErrors] and [listsLoaded]. */
    private val ownerOfPath = mapOf(
        "/api/v1/reservations" to "reservations",
        "/api/v1/fines/me" to "fines",
        "/api/v1/borrowing/history" to "history",
        "/api/v1/notifications" to "notifications",
        "/api/v1/printing/requests" to "printHistory",
    )

    @Test
    fun eachFailingListShowsOnlyItsOwnError() {
        for ((path, owner) in ownerOfPath) {
            signIn()
            ApiClient.apiOverride = routedLibraryApi(reply = routes(failing = setOf(path)))

            runBlocking { repository.refreshStudentData() }

            assertFalse("$path should leave $owner empty", listsLoaded().getValue(owner))
            assertEquals("$path errors", listOf(owner), listErrors().filterValues { it != null }.keys.toList())
            assertTrue("$path should leave the other lists loaded", listsLoaded().filterKeys { it != owner }.values.all { it })
        }
    }

    @Test
    fun cleanRefreshLoadsEveryList() {
        val paths = ConcurrentLinkedQueue<String>()
        ApiClient.apiOverride = routedLibraryApi(onRequest = { paths.add(it.url.encodedPath) }, reply = routes())

        runBlocking { repository.refreshStudentData() }

        assertTrue(listsLoaded().values.all { it })
        assertNotNull(repository.attendancePass)
        assertTrue(listErrors().values.all { it == null })
        assertEquals(listOf("1", "2"), repository.books.map { it.id })
        val startupPaths = listOf(
            "catalog/books", "catalog/research", "borrowing/history", "reservations", "fines/me",
            "fines/receipts", "notifications", "notifications/schedule", "printing/requests",
            "printing/receipts", "dashboard", "attendance/pass", "attendance/pass.png",
        ).map { "/api/v1/$it" }
        for (path in startupPaths) assertEquals("$path requested", 1, paths.count { it == path })
    }

    @Test
    fun everyLoadFailingThrowsAfterAllFinish() {
        val paths = ConcurrentLinkedQueue<String>()
        ApiClient.apiOverride = routedLibraryApi(onRequest = { paths.add(it.url.encodedPath) }) { notDeployed }

        assertThrows(ApiException::class.java) { runBlocking { repository.refreshStudentData() } }

        // fineReceipts is excluded: its load only starts after the fines load succeeds.
        assertTrue(listErrors().filterKeys { it != "fineReceipts" }.values.all { it != null })
        assertTrue(repository.session.isAuthenticated)
        assertFalse(repository.isLoading)
        val primary = listOf(
            "catalog/books", "catalog/research", "borrowing/history", "reservations", "fines/me",
            "notifications", "notifications/schedule", "printing/requests", "printing/receipts",
            "dashboard", "attendance/pass",
        ).map { "/api/v1/$it" }
        assertTrue("every load should be attempted, saw ${paths.toSet()}", paths.containsAll(primary))
    }

    @Test
    fun cancellingTheRefreshWritesNoError() {
        val started = CountDownLatch(1)
        val gate = CountDownLatch(1)
        val healthy = routes()
        ApiClient.apiOverride = routedLibraryApi { request ->
            if (request.url.encodedPath == "/api/v1/reservations") {
                started.countDown()
                gate.await(WAIT_SECONDS, TimeUnit.SECONDS)
            }
            healthy(request)
        }

        runBlocking {
            val job = launch(Dispatchers.Default) { repository.refreshStudentData() }
            try {
                assertTrue("held reply never started", started.await(WAIT_SECONDS, TimeUnit.SECONDS))
                job.cancelAndJoin()
            } finally {
                gate.countDown()
            }
        }

        assertTrue(listErrors().values.all { it == null })
        assertFalse(repository.isLoading)
    }

    @Test
    fun twoFailuresEachKeepTheirOwnError() {
        ApiClient.apiOverride = routedLibraryApi(
            reply = routes(failing = setOf("/api/v1/reservations", "/api/v1/fines/me")),
        )

        runBlocking { repository.refreshStudentData() }

        assertEquals(setOf("reservations", "fines"), listErrors().filterValues { it != null }.keys)
        assertTrue(listsLoaded().filterKeys { it != "reservations" && it != "fines" }.values.all { it })
    }

    @Test
    fun emptyFinesListIsNotAnError() {
        val healthy = routes()
        ApiClient.apiOverride = routedLibraryApi { request ->
            if (request.url.encodedPath == "/api/v1/fines/me") ok("""{"items":[]}""") else healthy(request)
        }

        runBlocking { repository.refreshStudentData() }

        assertTrue(repository.fines.isEmpty())
        assertNull(repository.finesError)
    }

    @Test
    fun finesErrorClearsWhenALaterLoadSucceeds() {
        val failing = AtomicReference(setOf("/api/v1/fines/me"))
        ApiClient.apiOverride = routedLibraryApi { request -> routes(failing.get())(request) }
        runBlocking { repository.refreshStudentData() }
        assertNotNull(repository.finesError)

        failing.set(emptySet())
        runBlocking { repository.loadFines() }

        assertNull(repository.finesError)
        assertTrue(repository.fines.isNotEmpty())
    }

    @Test
    fun aRetryClearsTheListErrorBeforeItsReplyArrives() {
        val failing = AtomicReference(setOf("/api/v1/fines/me"))
        ApiClient.apiOverride = routedLibraryApi { request -> routes(failing.get())(request) }
        assertThrows(ApiException::class.java) { runBlocking { repository.loadFines() } }
        assertNotNull(repository.finesError)

        val started = CountDownLatch(1)
        val gate = CountDownLatch(1)
        val healthy = routes()
        ApiClient.apiOverride = routedLibraryApi { request ->
            started.countDown()
            gate.await(WAIT_SECONDS, TimeUnit.SECONDS)
            healthy(request)
        }
        runBlocking {
            val retry = launch(Dispatchers.Default) { repository.loadFines() }
            try {
                assertTrue("retry never sent its request", started.await(WAIT_SECONDS, TimeUnit.SECONDS))
                assertNull("the old error is still shown while retrying", repository.finesError)
            } finally {
                gate.countDown()
            }
            retry.join()
        }

        assertNull(repository.finesError)
        assertTrue(repository.fines.isNotEmpty())
    }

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
    fun refreshCountsFailedLoadsSoThePartialFailureIsVisible() {
        // /dashboard and /notifications/schedule answer 404 here, like a route the server does not mount.
        ApiClient.apiOverride = routedLibraryApi(reply = routes(failing = setOf("/api/v1/fines/me")))
        runBlocking { repository.refreshStudentData() }
        assertEquals("404s are deploy gaps, not refresh failures", 0, repository.lastRefreshFailures)

        val broken = setOf("/api/v1/reservations", "/api/v1/fines/me")
        ApiClient.apiOverride = routedLibraryApi { request ->
            if (request.url.encodedPath in broken) 500 to """{"success":false,"message":"Server error"}"""
            else routes()(request)
        }
        runBlocking { repository.refreshStudentData() }

        assertEquals(2, repository.lastRefreshFailures)
        repository.logout()
        assertEquals(0, repository.lastRefreshFailures)
    }

    @Test
    fun isLoadingStaysOnUntilTheLastOverlappingRefreshEnds() {
        val started = CountDownLatch(1)
        val gate = CountDownLatch(1)
        val firstHeld = AtomicBoolean(true)
        val healthy = routes()
        ApiClient.apiOverride = routedLibraryApi { request ->
            if (request.url.encodedPath == "/api/v1/reservations" && firstHeld.getAndSet(false)) {
                started.countDown()
                gate.await(WAIT_SECONDS, TimeUnit.SECONDS)
            }
            healthy(request)
        }

        runBlocking {
            val held = launch(Dispatchers.Default) { repository.refreshStudentData() }
            try {
                assertTrue("held reply never started", started.await(WAIT_SECONDS, TimeUnit.SECONDS))
                repository.refreshStudentData()
                assertTrue("the first refresh is still running", repository.isLoading)
            } finally {
                gate.countDown()
            }
            held.join()
        }

        assertFalse(repository.isLoading)
    }

    @Test
    fun aRefreshThatOutlivesItsSignInLeavesTheNewSignInsLoadingFlagAlone() {
        val oldStarted = CountDownLatch(1)
        val oldGate = CountDownLatch(1)
        val newStarted = CountDownLatch(1)
        val newGate = CountDownLatch(1)
        val held = AtomicInteger()
        val healthy = routes()
        ApiClient.apiOverride = routedLibraryApi { request ->
            if (request.url.encodedPath == "/api/v1/reservations" && request.header("Authorization") != null) {
                when (held.getAndIncrement()) {
                    0 -> { oldStarted.countDown(); oldGate.await(WAIT_SECONDS, TimeUnit.SECONDS) }
                    1 -> { newStarted.countDown(); newGate.await(WAIT_SECONDS, TimeUnit.SECONDS) }
                }
            }
            healthy(request)
        }

        runBlocking {
            val old = launch(Dispatchers.Default) { orNullOnFailure { repository.refreshStudentData() } }
            try {
                assertTrue("old reply never started", oldStarted.await(WAIT_SECONDS, TimeUnit.SECONDS))
                repository.logout()
                store.save("token-b", 2, "TEST0002", "Test Two", "Student")
                repository.session = LibrarySession(isAuthenticated = true, accountId = 2, schoolId = "TEST0002")
                val new = launch(Dispatchers.Default) { orNullOnFailure { repository.refreshStudentData() } }
                assertTrue("new reply never started", newStarted.await(WAIT_SECONDS, TimeUnit.SECONDS))
                oldGate.countDown()
                old.join()
                assertTrue("the old refresh ended the new refresh's loading", repository.isLoading)
                newGate.countDown()
                new.join()
            } finally {
                oldGate.countDown()
                newGate.countDown()
            }
        }

        assertFalse(repository.isLoading)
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

    private fun assertNothingLeftBehind() {
        assertTrue(repository.books.isEmpty())
        assertTrue(repository.research.isEmpty())
        assertTrue(repository.borrowingHistory.isEmpty())
        assertTrue(repository.reservations.isEmpty())
        assertTrue(repository.fines.isEmpty())
        assertTrue(repository.fineReceipts.isEmpty())
        assertTrue(repository.notifications.isEmpty())
        assertTrue(repository.printHistory.isEmpty())
        assertTrue(repository.printReceipts.isEmpty())
        assertEquals(PageCursor(), repository.booksCursor)
        assertEquals(PageCursor(), repository.researchCursor)
        assertEquals(PageCursor(), repository.historyCursor)
        assertNull(repository.catalogViewer)
        assertNull(repository.attendancePass)
        assertNull(repository.librarySchedule)
        assertNull(repository.dashboardSummary)
        assertTrue(listErrors().values.all { it == null })
        assertFalse(repository.session.isAuthenticated)
    }

    /** Starts a refresh on another thread, runs [duringRefresh] once [started] is reached, then releases [gate]. */
    private fun refreshWhile(started: CountDownLatch, gate: CountDownLatch, duringRefresh: () -> Unit) {
        runBlocking {
            val job = launch(Dispatchers.Default) { orNullOnFailure { repository.refreshStudentData() } }
            try {
                assertTrue("held replies never started", started.await(WAIT_SECONDS, TimeUnit.SECONDS))
                duringRefresh()
            } finally {
                gate.countDown()
            }
            job.join()
        }
    }

    @Test
    fun lateRepliesAfterLogoutWriteNothing() {
        val started = CountDownLatch(2)
        val gate = CountDownLatch(1)
        val healthy = routes(failing = setOf("/api/v1/reservations"))
        ApiClient.apiOverride = routedLibraryApi { request ->
            if (request.url.encodedPath in setOf("/api/v1/catalog/books", "/api/v1/reservations")) {
                started.countDown()
                gate.await(WAIT_SECONDS, TimeUnit.SECONDS)
            }
            healthy(request)
        }

        refreshWhile(started, gate) { repository.logout() }

        assertNothingLeftBehind()
    }

    @Test
    fun lateRepliesAfterAccountSwitchWriteNothing() {
        val started = CountDownLatch(2)
        val gate = CountDownLatch(1)
        val healthy = routes(failing = setOf("/api/v1/reservations"))
        ApiClient.apiOverride = routedLibraryApi { request ->
            if (request.url.encodedPath in setOf("/api/v1/catalog/books", "/api/v1/reservations")) {
                started.countDown()
                gate.await(WAIT_SECONDS, TimeUnit.SECONDS)
            }
            healthy(request)
        }

        // Still authenticated, but as a different account: only the accountId check can stop the write.
        refreshWhile(started, gate) {
            repository.session = LibrarySession(isAuthenticated = true, accountId = 2, schoolId = "TEST0002")
        }

        assertTrue("account 1's books leaked into account 2", repository.books.isEmpty())
        assertEquals(PageCursor(), repository.booksCursor)
        assertNull("account 1's error leaked into account 2", repository.reservationsError)
        assertEquals(2, repository.session.accountId)
    }

    @Test
    fun sessionEndingReplyMidRefreshLeavesNothingBehind() {
        val healthy = routes()
        ApiClient.apiOverride = routedLibraryApi { request ->
            when {
                request.header("Authorization") == null -> healthy(request)
                request.url.encodedPath == "/api/v1/fines/me" ->
                    401 to """{"success":false,"code":"JWT_INVALID","message":"The access token is invalid or expired."}"""
                else -> {
                    Thread.sleep(300)
                    healthy(request)
                }
            }
        }

        runBlocking { repository.refreshStudentData() }

        assertEquals("JWT_INVALID", repository.sessionEndReason)
        assertEquals(listOf("JWT_INVALID"), ended)
        assertNothingLeftBehind()
    }

    @Test
    fun logoutMidRefreshIsNeverReportedAsASessionEnd() {
        val started = CountDownLatch(5)
        val gate = CountDownLatch(1)
        val tokenLess = AtomicInteger()
        val healthy = routes()
        ApiClient.apiOverride = routedLibraryApi(
            onRequest = { if (it.header("Authorization") == null) tokenLess.incrementAndGet() },
        ) { request ->
            if (request.header("Authorization") != null) {
                started.countDown()
                gate.await(WAIT_SECONDS, TimeUnit.SECONDS)
            }
            healthy(request)
        }

        refreshWhile(started, gate) { repository.logout() }

        assertTrue(ended.isEmpty())
        assertNull(repository.sessionEndReason)
        assertTrue("queued loads should have gone out without a token", tokenLess.get() >= 1)
        assertNothingLeftBehind()
    }

    private companion object {
        const val WAIT_SECONDS = 5L
    }
}
