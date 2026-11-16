package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue

private const val LOGIN_PATH = "/api/v1/auth/login"
private const val ME_PATH = "/api/v1/auth/me"
private const val REFRESH_PATH = "/api/v1/auth/refresh"
private const val ACCESS_SECONDS = 900
private const val CLOCK_SLACK_MS = 5_000L
private const val ME_OK = """{"success":true,"data":{"id":1,"accountId":1,"schoolId":"TEST0001","fullName":"Test Student","role":"Student"}}"""
private val INVALID_JWT = 401 to """{"success":false,"code":"JWT_INVALID"}"""

/** SES-01 / SES-02: a sign-in stores a refresh token, and an expired access token is renewed once and retried. */
class RefreshInterceptorTest {
    private val store = FakeSessionStore()
    private val requests = ConcurrentLinkedQueue<Pair<Request, String>>()
    private val ended = mutableListOf<String>()

    // Every 200 answer is wrapped like the real server: {success, data}.
    private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""

    private fun bodyOf(request: Request): String =
        request.body?.let { Buffer().also { buffer -> it.writeTo(buffer) }.readUtf8() }.orEmpty()

    @Before
    fun setUp() {
        ApiClient.initialize(store)
        ApiClient.onSessionEnded = { ended.add(it) }
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun refreshOk(request: Request) =
        if (bodyOf(request).contains("refresh-a")) {
            ok(
                """{"token":"token-b","tokenType":"Bearer","expiresIn":$ACCESS_SECONDS,""" +
                    """"refreshToken":"refresh-b","refreshExpiresAt":"2026-12-16T00:00:00.000Z"}""",
            )
        } else {
            401 to """{"success":false,"code":"REFRESH_TOKEN_INVALID"}"""
        }

    private fun serve(loginData: String, refreshReply: (Request) -> Pair<Int, String> = ::refreshOk) {
        ApiClient.apiOverride = routedLibraryApi(onRequest = { requests.add(it to bodyOf(it)) }) { request ->
            when (request.url.encodedPath) {
                LOGIN_PATH -> ok(loginData)
                ME_PATH ->
                    if (request.header("Authorization") == "Bearer token-b") {
                        ok("""{"id":1,"accountId":1,"schoolId":"TEST0001","fullName":"Test Student","role":"Student"}""")
                    } else {
                        INVALID_JWT
                    }
                REFRESH_PATH -> refreshReply(request)
                else -> 404 to """{"success":false}"""
            }
        }
    }

    private fun signIn(loginData: String) {
        serve(loginData)
        val repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = false)
        runBlocking { repository.login("TEST0001", "pw") }
    }

    private val user = """"user":{"id":1,"accountId":1,"schoolId":"TEST0001","fullName":"Test Student","role":"Student"}"""
    private val withRefresh = """{"token":"token-a","tokenType":"Bearer","expiresIn":$ACCESS_SECONDS,"refreshToken":"refresh-a",$user}"""
    private val withoutRefresh = """{"token":"token-a","tokenType":"Bearer","expiresIn":$ACCESS_SECONDS,$user}"""

    @Test
    fun signInStoresTheRefreshTokenAndAWallClockExpiry() {
        val before = System.currentTimeMillis()

        signIn(withRefresh)

        assertEquals("token-a", store.getToken())
        assertEquals("refresh-a", store.refreshToken())
        val expiresAt = store.accessExpiresAt()
        assertNotNull(expiresAt)
        assertTrue(expiresAt!! >= before + ACCESS_SECONDS * 1000L)
        assertTrue(expiresAt <= System.currentTimeMillis() + ACCESS_SECONDS * 1000L)
    }

    @Test
    fun anExpiredAccessTokenRefreshesOnceAndTheRequestIsRetried() {
        signIn(withRefresh)
        requests.clear()

        val response = runBlocking { ApiClient.api.me() }

        assertEquals(200, response.code())
        assertEquals("TEST0001", ApiClient.unwrap(response).schoolId)
        val refreshes = requests.filter { it.first.url.encodedPath == REFRESH_PATH }
        assertEquals("exactly one refresh request", 1, refreshes.size)
        assertNull(refreshes.single().first.header("Authorization"))
        assertTrue(refreshes.single().second.contains(""""refresh_token":"refresh-a""""))
        val calls = requests.filter { it.first.url.encodedPath == ME_PATH }.map { it.first.header("Authorization") }
        assertEquals(listOf("Bearer token-a", "Bearer token-b"), calls)
        assertEquals("token-b", store.getToken())
        assertEquals("refresh-b", store.refreshToken())
        val expiresAt = store.accessExpiresAt()!!
        assertTrue(Math.abs(expiresAt - (System.currentTimeMillis() + ACCESS_SECONDS * 1000L)) < CLOCK_SLACK_MS)
        assertTrue("session must not end", ended.isEmpty())
    }

    @Test
    fun aLegacySessionWithNoRefreshTokenNeverRefreshes() {
        signIn(withoutRefresh)
        requests.clear()

        val response = runBlocking { ApiClient.api.me() }

        assertEquals(401, response.code())
        assertTrue(requests.none { it.first.url.encodedPath == REFRESH_PATH })
        assertNull(store.refreshToken())
    }

    @Test
    fun aStoredSessionWithoutARefreshTokenIsLeftAlone() {
        store.save("token-a", 1, "TEST0001", "Test Student", "Student")
        serve(withoutRefresh)

        val response = runBlocking { ApiClient.api.me() }

        assertEquals(401, response.code())
        assertTrue(requests.none { it.first.url.encodedPath == REFRESH_PATH })
        assertEquals(signedInSession().token, store.getToken())
    }

    /** A stored session whose access token expires at [expiresAt] (wall clock, null = unknown). */
    private fun storedSession(expiresAt: Long?, refreshReply: (Request) -> Pair<Int, String> = ::refreshOk) {
        store.save("token-a", 1, "TEST0001", "Test Student", "Student")
        store.saveRefresh("refresh-a", expiresAt)
        serve(withRefresh, refreshReply)
    }

    private fun paths() = requests.map { it.first.url.encodedPath }

    @Test
    fun anExpiredAccessTokenIsRefreshedBeforeTheRequestGoesOut() {
        storedSession(System.currentTimeMillis() - 1)

        val response = runBlocking { ApiClient.api.me() }

        assertEquals(200, response.code())
        assertEquals(listOf(REFRESH_PATH, ME_PATH), paths())
        assertEquals("Bearer token-b", requests.last().first.header("Authorization"))
        assertEquals("token-b", store.getToken())
    }

    @Test
    fun aFreshAccessTokenSendsNoRefresh() {
        storedSession(System.currentTimeMillis() + 3_600_000L)
        ApiClient.apiOverride = routedLibraryApi(onRequest = { requests.add(it to bodyOf(it)) }) { 200 to ME_OK }

        runBlocking { ApiClient.api.me() }

        assertEquals(listOf(ME_PATH), paths())
    }

    @Test
    fun anUnknownExpiryNeverRefreshesUpFront() {
        storedSession(null)
        ApiClient.apiOverride = routedLibraryApi(onRequest = { requests.add(it to bodyOf(it)) }) { 200 to ME_OK }

        runBlocking { ApiClient.api.me() }

        assertEquals(listOf(ME_PATH), paths())
    }

    @Test
    fun anExpiryWithin30SecondsRefreshesUpFront() {
        storedSession(System.currentTimeMillis() + 30_000L)

        runBlocking { ApiClient.api.me() }

        assertEquals(REFRESH_PATH, paths().first())
        assertEquals("token-b", store.getToken())
    }

    @Test
    fun aProactiveRefreshTheServerCannotAnswerNeverBecomesASignOut() {
        storedSession(System.currentTimeMillis() - 1) { 404 to """{"success":false,"code":"REFRESH_DISABLED"}""" }

        assertThrows(IOException::class.java) { runBlocking { ApiClient.api.me() } }

        assertEquals(1, paths().count { it == REFRESH_PATH })
        assertEquals("token-a", store.getToken())
        assertEquals("refresh-a", store.refreshToken())
        assertTrue(ended.isEmpty())
    }
}
