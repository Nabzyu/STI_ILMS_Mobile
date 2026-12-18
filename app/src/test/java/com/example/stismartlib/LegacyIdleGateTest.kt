package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.SESSION_IDLE_CODE
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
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

private const val ACTIVITY_PATH = "/api/v1/auth/activity"
private const val PING_WAIT_MS = 31_000L
private const val IDLE_PAST_LIMIT_MS = 11 * 60_000L
private const val ME_DATA = """{"id":1,"accountId":1,"schoolId":"TEST0001","fullName":"Test Student","role":"Student"}"""
private const val USER = """"user":{"id":1,"accountId":1,"schoolId":"TEST0001","fullName":"Test Student","role":"Student"}"""

/** D-01 / D-02: a session with a refresh token never idles out and sends no pings; a legacy session still does. */
class LegacyIdleGateTest {
    private val requests = ConcurrentLinkedQueue<Request>()
    private var now = 0L
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""

    @Before
    fun setUp() {
        store = FakeSessionStore()
        ApiClient.initialize(store)
        ApiClient.refreshInterceptor.forgetRejectedRefresh()
        repository = LibraryRepository(store, clock = { now })
        requests.clear()
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun serve(loginData: String) {
        ApiClient.apiOverride = routedLibraryApi(onRequest = { requests.add(it) }) { request ->
            when (request.url.encodedPath) {
                "/api/v1/auth/login" -> ok(loginData)
                "/api/v1/auth/me" -> ok(ME_DATA)
                ACTIVITY_PATH -> ok("{}")
                else -> 404 to ""
            }
        }
    }

    private fun activityPings() = requests.count { it.url.encodedPath == ACTIVITY_PATH }

    private fun waitForPing(): Boolean {
        repeat(40) {
            if (activityPings() > 0) return true
            Thread.sleep(50)
        }
        return false
    }

    private fun refreshReply() = """{"token":"token-a","tokenType":"Bearer","expiresIn":900,"refreshToken":"refresh-a",$USER}"""

    private fun legacyReply() = """{"token":"token-a","tokenType":"Bearer","expiresIn":28800,$USER}"""

    @Test
    fun aRefreshSessionSendsNoActivityPings() {
        serve(refreshReply())
        runBlocking { repository.login("TEST0001", "pw") }

        now += PING_WAIT_MS
        repository.onUserInteraction()
        Thread.sleep(200)

        assertEquals(0, activityPings())
    }

    @Test
    fun aRefreshSessionIsNotSignedOutAfterElevenIdleMinutes() {
        serve(refreshReply())
        runBlocking { repository.login("TEST0001", "pw") }

        now += IDLE_PAST_LIMIT_MS
        repository.checkIdleTimeout()
        repository.onUserInteraction()

        assertTrue(repository.session.isAuthenticated)
        assertNull(repository.sessionEndReason)
        assertEquals("token-a", store.getToken())
    }

    @Test
    fun restoringARefreshSessionAsksTheServerWhoItIsAndNothingElse() {
        store.save("token-a", 1, "TEST0001", "Test Student", "Student")
        store.saveRefresh("refresh-a", System.currentTimeMillis() + 600_000L)
        serve(refreshReply())

        assertTrue(runBlocking { repository.restoreSession() })
        now += PING_WAIT_MS
        repository.onUserInteraction()
        Thread.sleep(200)
        now += IDLE_PAST_LIMIT_MS
        repository.checkIdleTimeout()

        assertEquals(listOf("/api/v1/auth/me"), requests.map { it.url.encodedPath })
        assertTrue(repository.session.isAuthenticated)
        assertNull(repository.sessionEndReason)
    }

    @Test
    fun aLegacySessionStillPingsAndIdlesOutAfterTenMinutes() {
        serve(legacyReply())
        runBlocking { repository.login("TEST0001", "pw") }
        assertNull(store.refreshToken())

        now += PING_WAIT_MS
        repository.onUserInteraction()
        assertTrue("a legacy session keeps its activity ping", waitForPing())

        now += IDLE_PAST_LIMIT_MS
        repository.checkIdleTimeout()

        assertFalse(repository.session.isAuthenticated)
        assertEquals(SESSION_IDLE_CODE, repository.sessionEndReason)
        assertNull(store.getToken())
    }

    @Test
    fun restoringALegacySessionStillRenewsTheIdleWindow() {
        store.save(signedInSession().token, 1, "TEST0001", "Test Student", "Student")
        serve(legacyReply())

        assertTrue(runBlocking { repository.restoreSession() })

        assertTrue("legacy restore pings /auth/activity", activityPings() > 0)
        now += IDLE_PAST_LIMIT_MS
        repository.checkIdleTimeout()
        assertEquals(SESSION_IDLE_CODE, repository.sessionEndReason)
    }
}
