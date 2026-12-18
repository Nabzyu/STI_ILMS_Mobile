package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LoginOutcome
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue

private const val DEVICE_COOKIE = "__Host-library-device-11111111-2222-3333-4444-555555555555=TESTDEVICETOKEN"
private const val DEVICE_SESSION_ID = "11111111-2222-3333-4444-555555555555"

/** D-11 / D-12: a phone the server already knows signs in with the password only; a new phone still gets the code. */
class KnownDeviceSignInTest {
    private val requests = ConcurrentLinkedQueue<Request>()
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""

    @Before
    fun setUp() {
        store = FakeSessionStore().also { it.saveDeviceCookie(DEVICE_COOKIE) }
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        requests.clear()
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun serverAnswers(loginReply: String) {
        ApiClient.apiOverride = routedLibraryApi(onRequest = { requests.add(it) }) { request ->
            if (request.url.encodedPath == "/api/v1/auth/login") ok(loginReply) else 404 to ""
        }
    }

    private fun bodyOf(request: Request) = Buffer().also { requireNotNull(request.body).writeTo(it) }
        .readUtf8().let { JsonParser.parseString(it).asJsonObject }

    @Test
    fun aKnownPhoneIsSignedInStraightAwayAndKeepsItsRefreshToken() {
        serverAnswers(
            """{"token":"token-a","tokenType":"Bearer","expiresIn":900,"refreshToken":"refresh-a",
            "user":{"id":1,"accountId":1,"schoolId":"TEST0001","fullName":"Test Student","role":"Student"}}""",
        )

        val outcome = runBlocking { repository.login("test0001", "pw") }

        assertEquals(LoginOutcome.SignedIn, outcome)
        assertEquals("token-a", store.getToken())
        assertEquals("refresh-a", store.refreshToken())
        assertTrue(repository.session.isAuthenticated)
        assertTrue(requests.none { it.url.encodedPath.endsWith("/auth/login/verify") })
        val login = requests.single { it.url.encodedPath == "/api/v1/auth/login" }
        assertEquals(DEVICE_COOKIE, login.header("Cookie"))
        assertEquals(DEVICE_SESSION_ID, bodyOf(login).get("device_session_id").asString)
        assertEquals("mobile", bodyOf(login).get("client").asString)
        assertNull(login.header("Authorization"))
    }

    @Test
    fun aNewPhoneStillGetsTheEmailedCodeStep() {
        serverAnswers("""{"otpRequired":true,"challengeId":"challenge-1","emailHint":"t***@example.edu","resendAfter":60}""")

        val outcome = runBlocking { repository.login("TEST0001", "pw") }

        assertTrue(outcome is LoginOutcome.CodeRequired)
        assertNull(store.getToken())
    }

    @Test
    fun aKnownPhoneWithAnotherLiveSessionGetsTheSwitchPrompt() {
        serverAnswers("""{"deviceSwitchRequired":true,"switchToken":"switch-a"}""")

        val outcome = runBlocking { repository.login("test0001", "a-password") }

        assertEquals(LoginOutcome.DeviceSwitchRequired("switch-a"), outcome)
        assertTrue(!repository.session.isAuthenticated)
        assertNull(store.getToken())
    }

    @Test
    fun theCodeCheckAlsoIdentifiesTheMobileClient() {
        ApiClient.apiOverride = routedLibraryApi(onRequest = { requests.add(it) }) {
            ok(
                """{"token":"token-a","tokenType":"Bearer","expiresIn":900,"refreshToken":"refresh-a",
                "user":{"id":1,"accountId":1,"schoolId":"TEST0001","fullName":"Test Student","role":"Student"}}""",
            )
        }

        runBlocking { repository.verifyLoginCode("TEST0001", "challenge-1", "123456") }

        val verify = requests.single { it.url.encodedPath == "/api/v1/auth/login/verify" }
        val body = bodyOf(verify)
        assertEquals("mobile", body.get("client").asString)
        assertEquals(DEVICE_SESSION_ID, body.get("device_session_id").asString)
        assertEquals(DEVICE_COOKIE, verify.header("Cookie"))
    }
}
