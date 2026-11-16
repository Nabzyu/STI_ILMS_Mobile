package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

private const val ME = "/api/v1/auth/me"
private const val REFRESH = "/api/v1/auth/refresh"
private const val REVOKE = "/api/v1/auth/device/logout"
private const val WAIT_SECONDS = 5L
private const val CALLERS = 5
private const val NEW_PAIR = """{"token":"token-b","tokenType":"Bearer","expiresIn":900,"refreshToken":"refresh-b"}"""
private const val ME_OK = """{"success":true,"data":{"id":1,"accountId":1,"schoolId":"TEST0001","fullName":"Test Student","role":"Student"}}"""

/** D-08: one refresh at a time, and a late reply never writes into a session that has since changed. */
class RefreshConcurrencyTest {
    private lateinit var store: FakeSessionStore
    private val requests = ConcurrentLinkedQueue<Request>()
    private val refreshCalls = AtomicInteger()
    private val ended = mutableListOf<String>()
    private val refreshStarted = CountDownLatch(1)
    private val release = CountDownLatch(1)

    private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""

    @Before
    fun setUp() {
        store = FakeSessionStore(signedInSession())
        store.saveRefresh("refresh-a", null)
        ApiClient.initialize(store)
        ApiClient.onSessionEnded = { ended.add(it) }
    }

    @After
    fun tearDown() {
        release.countDown()
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    /** /auth/me is 401 for token-a and 200 otherwise; /auth/refresh waits on [gate], then hands out the new pair. */
    private fun serve(onFirstAttempt: () -> Unit = {}, gate: () -> Unit) {
        val onRequest = { request: Request ->
            requests.add(request)
            if (request.url.encodedPath == ME && request.header("Authorization") == "Bearer token-a") onFirstAttempt()
        }
        ApiClient.apiOverride = routedLibraryApi(onRequest = onRequest) { request ->
            when (request.url.encodedPath) {
                ME ->
                    if (request.header("Authorization") == "Bearer token-a") {
                        401 to """{"success":false,"code":"JWT_INVALID"}"""
                    } else {
                        200 to ME_OK
                    }
                REFRESH -> {
                    refreshCalls.incrementAndGet()
                    refreshStarted.countDown()
                    gate()
                    ok(NEW_PAIR)
                }
                REVOKE -> ok("""{"signedOut":true}""")
                else -> 404 to """{"success":false}"""
            }
        }
    }

    private fun meCalls() = requests.filter { it.url.encodedPath == ME }.map { it.header("Authorization") }

    @Test
    fun fiveSimultaneous401sShareOneRefreshAndAreAllRetried() {
        val firstAttempts = AtomicInteger()
        val allSent = CountDownLatch(CALLERS)
        serve(
            onFirstAttempt = {
                firstAttempts.incrementAndGet()
                allSent.countDown()
            },
        ) { assertTrue("all callers must reach the server", allSent.await(WAIT_SECONDS, TimeUnit.SECONDS)) }

        val codes = runBlocking {
            withTimeout(WAIT_SECONDS * 4 * 1000) {
                (1..CALLERS).map { async(Dispatchers.IO) { ApiClient.api.me().code() } }.awaitAll()
            }
        }

        assertEquals(List(CALLERS) { 200 }, codes)
        assertEquals("exactly one refresh request", 1, refreshCalls.get())
        assertEquals(CALLERS, firstAttempts.get())
        assertEquals(CALLERS, meCalls().count { it == "Bearer token-b" })
        assertEquals("token-b", store.getToken())
        assertEquals("refresh-b", store.refreshToken())
        assertTrue(ended.isEmpty())
    }

    private fun awaitGate() {
        assertTrue("refresh never started", refreshStarted.await(WAIT_SECONDS, TimeUnit.SECONDS))
    }

    private fun waitForRelease() {
        assertTrue("test never released the refresh", release.await(WAIT_SECONDS, TimeUnit.SECONDS))
    }

    @Test
    fun aSignOutDuringARefreshIsNotUndoneByTheLateReply() {
        serve { waitForRelease() }
        val repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")

        var outcome: Result<*>? = null
        runBlocking {
            val call = launch(Dispatchers.IO) { outcome = runCatching { ApiClient.unwrap(ApiClient.api.me()) } }
            awaitGate()
            repository.logout()
            release.countDown()
            withTimeout(WAIT_SECONDS * 1000) { call.join() }
        }

        assertTrue(outcome?.exceptionOrNull() is ApiException)
        assertNull(store.getToken())
        assertNull(store.refreshToken())
        assertTrue("no retry with the other session's token", meCalls().none { it == "Bearer token-b" })
        assertTrue(ended.isEmpty())
    }

    @Test
    fun anAccountSwitchDuringARefreshKeepsTheNewSession() {
        serve { waitForRelease() }

        var outcome: Result<*>? = null
        runBlocking {
            val call = launch(Dispatchers.IO) { outcome = runCatching { ApiClient.unwrap(ApiClient.api.me()) } }
            awaitGate()
            store.clear()
            store.save("token-x", 2, "TEST0002", "Test Two", "Student")
            store.saveRefresh("refresh-x", null)
            release.countDown()
            withTimeout(WAIT_SECONDS * 1000) { call.join() }
        }

        assertTrue(outcome?.exceptionOrNull() is ApiException)
        assertEquals("token-x", store.getToken())
        assertEquals("refresh-x", store.refreshToken())
        assertEquals(2, store.getSession()?.accountId)
        assertTrue("the old request is never retried as the new account", meCalls().none { it == "Bearer token-x" })
        assertTrue(ended.isEmpty())
    }

    @Test
    fun cancellingTheCallerDuringARefreshEndsCancelledAndKeepsTheSession() {
        serve { waitForRelease() }

        runBlocking {
            val job = launch(Dispatchers.IO) { ApiClient.api.me() }
            awaitGate()
            withTimeout(WAIT_SECONDS * 1000) { job.cancelAndJoin() }
            assertTrue(job.isCancelled)
            // Nothing was cleared or rotated while the refresh was still in flight.
            assertEquals("token-a", store.getToken())
            assertEquals("refresh-a", store.refreshToken())
            assertTrue(ended.isEmpty())
        }
        release.countDown()
        // The server already spent refresh-a, so its reply is still stored whole rather than lost.
        val deadline = System.currentTimeMillis() + WAIT_SECONDS * 1000
        while (store.refreshToken() != "refresh-b" && System.currentTimeMillis() < deadline) Thread.sleep(20)
        assertEquals("token-b", store.getToken())
        assertEquals("refresh-b", store.refreshToken())
        assertTrue(ended.isEmpty())
    }
}
