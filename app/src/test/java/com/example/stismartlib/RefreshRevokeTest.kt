package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.google.gson.JsonParser
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Request
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val WAIT_SECONDS = 5L
private const val REVOKE_PATH = "/api/v1/auth/refresh/revoke"
private const val LEGACY_PATH = "/api/v1/auth/device/logout"
private const val REVOKE_OK = """{"success":true,"data":{"signedOut":true}}"""
private const val LONG_AGO = 1_000L

/** D-10 / SES-04: sign-out of a refresh-token session revokes it by that token, whatever the server answers. */
class RefreshRevokeTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository
    private val ended = mutableListOf<String>()
    private val requests = ConcurrentLinkedQueue<Request>()

    @Before
    fun setUp() {
        ApiClient.refreshInterceptor.forgetRejectedRefresh()
        signIn()
    }

    /** A signed-in repository whose access token expired long ago; no logout() can reach production. */
    private fun signIn(withRefresh: Boolean = true) {
        store = FakeSessionStore(signedInSession())
        if (withRefresh) store.saveRefresh("refresh-a", LONG_AGO)
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        ended.clear()
        requests.clear()
        replyWith { 200 to REVOKE_OK }
        ApiClient.onSessionEnded = { code ->
            ended.add(code)
            repository.onServerSessionEnded(code)
        }
    }

    private fun replyWith(reply: (Request) -> Pair<Int, String>) {
        ApiClient.apiOverride = routedLibraryApi(onRequest = { requests.add(it) }, reply = reply)
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
        ApiClient.refreshInterceptor.forgetRejectedRefresh()
    }

    private fun join(job: Job?) {
        assertNotNull("a signed-in logout must start the revoke", job)
        runBlocking { withTimeout(WAIT_SECONDS * 1000) { job!!.join() } }
    }

    private fun onlyRevoke(): Request {
        val revokes = requests.filter { it.url.encodedPath == REVOKE_PATH }
        assertEquals("exactly one revoke request", 1, revokes.size)
        return revokes.single()
    }

    @Test
    fun signOutRevokesByRefreshTokenWithoutBearerOrRefresh() {
        val job = repository.logout()

        assertFalse(repository.session.isAuthenticated)
        assertNull(store.getToken())
        assertNull(store.refreshToken())
        join(job)
        val revoke = onlyRevoke()
        assertEquals("POST", revoke.method)
        assertNull(revoke.header("Authorization"))
        val body = Buffer().also { requireNotNull(revoke.body).writeTo(it) }.readUtf8()
        assertEquals("refresh-a", JsonParser.parseString(body).asJsonObject.get("refresh_token").asString)
        assertTrue(requests.none { it.url.encodedPath == "/api/v1/auth/refresh" || it.url.encodedPath == LEGACY_PATH })
    }

    @Test
    fun theRevokeReplyNeverEndsASession() {
        val replies = mapOf<String, (Request) -> Pair<Int, String>>(
            "200" to { 200 to REVOKE_OK },
            "401" to { 401 to """{"success":false,"code":"JWT_INVALID","message":"Sign in again."}""" },
            "404" to { 404 to """{"success":false,"message":"Route not found"}""" },
            "500" to { 500 to """{"success":false,"message":"Server error"}""" },
            "offline" to { throw IOException("offline") },
        )
        for ((case, reply) in replies) {
            signIn()
            replyWith(reply)

            join(repository.logout())

            onlyRevoke()
            assertFalse(case, repository.session.isAuthenticated)
            assertNull(case, store.getToken())
            assertNull(case, repository.sessionEndReason)
            assertTrue(case, ended.isEmpty())
        }
    }

    @Test
    fun aLateRevokeReplyLeavesTheNextSignInAlone() {
        val gate = CountDownLatch(1)
        replyWith {
            gate.await(WAIT_SECONDS, TimeUnit.SECONDS)
            401 to """{"success":false,"code":"JWT_INVALID","message":"Sign in again."}"""
        }
        try {
            val job = repository.logout()
            store.save("token-b", 2, "TEST0002", "Test Two", "Student")
            repository.session = LibrarySession(isAuthenticated = true, accountId = 2, schoolId = "TEST0002")
            gate.countDown()
            join(job)
        } finally {
            gate.countDown()
        }

        onlyRevoke()
        assertTrue(repository.session.isAuthenticated)
        assertEquals(2, repository.session.accountId)
        assertEquals("token-b", store.getToken())
        assertTrue(ended.isEmpty())
    }

    @Test
    fun aLegacySessionStillSignsOutThroughDeviceLogout() {
        signIn(withRefresh = false)

        join(repository.logout())

        val legacy = requests.single()
        assertEquals(LEGACY_PATH, legacy.url.encodedPath)
        assertEquals("Bearer token-a", legacy.header("Authorization"))
    }

    @Test
    fun signOutWhenNeverSignedInSendsNothing() {
        val bare = LibraryRepository(FakeSessionStore(), clock = { 0L })

        assertNull(bare.logout())
        assertTrue(requests.isEmpty())
    }
}
