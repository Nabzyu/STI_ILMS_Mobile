package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.ui.auth.CHANGE_PASSWORD_FALLBACK
import com.example.stismartlib.ui.auth.passwordFormError
import com.example.stismartlib.ui.feedback.sessionEndedMessage
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicReference

private const val CHANGE_PATH = "/api/v1/auth/change-password"

/** D-06 to D-08: the web's change-password request, the sign-out after it, and the errors that keep the session. */
class ChangePasswordTest {
    private val requests = ConcurrentLinkedQueue<Request>()
    private val changeReply = AtomicReference<Pair<Int, String>>(200 to "{}")
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    @Before
    fun setUp() {
        store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        ApiClient.onSessionEnded = { repository.onServerSessionEnded(it) }
        requests.clear()
        ApiClient.apiOverride = routedLibraryApi(onRequest = { requests.add(it) }) { request ->
            if (request.url.encodedPath == CHANGE_PATH) {
                changeReply.get()
            } else {
                404 to """{"success":false,"code":"NOT_FOUND","message":"Not found"}"""
            }
        }
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun serverReplies(httpCode: Int, body: String) = changeReply.set(httpCode to body)

    private fun refusal(httpCode: Int, code: String, message: String) =
        serverReplies(httpCode, """{"success":false,"code":"$code","message":"$message"}""")

    private fun change(): ApiException = runCatching {
        runBlocking { repository.changePassword("old-pass-1", "new-pass-123", "new-pass-123") }
    }.exceptionOrNull() as ApiException

    @Test
    fun changeSendsTheWebBodyWithBearerAndSignsOut() {
        serverReplies(
            200,
            """{"success":true,"data":{"signedOut":true,"message":"Password changed. Sign in with your new password."}}""",
        )

        runBlocking { repository.changePassword("old-pass-1", "new-pass-123", "new-pass-123") }

        val request = requests.single { it.url.encodedPath == CHANGE_PATH }
        assertEquals("POST", request.method)
        assertEquals("Bearer token-a", request.header("Authorization"))
        assertNull(request.header("Cookie"))
        val body = Buffer().also { requireNotNull(request.body).writeTo(it) }.readUtf8()
            .let { JsonParser.parseString(it).asJsonObject }
        assertEquals(setOf("current_password", "new_password", "confirm_password"), body.keySet())
        assertEquals("old-pass-1", body.get("current_password").asString)
        assertEquals("new-pass-123", body.get("new_password").asString)
        assertEquals("new-pass-123", body.get("confirm_password").asString)
        assertFalse(repository.session.isAuthenticated)
        assertNull(store.getToken())
        assertEquals("PASSWORD_CHANGED", repository.sessionEndReason)
        assertEquals(
            "Password changed. Sign in with your new password.",
            sessionEndedMessage(requireNotNull(repository.sessionEndReason)),
        )
    }

    @Test
    fun wrongCurrentPasswordKeepsTheSessionAndShowsServerText() {
        refusal(422, "CURRENT_PASSWORD_INCORRECT", "Your current password is incorrect.")

        val error = change()

        assertEquals("CURRENT_PASSWORD_INCORRECT", error.code)
        assertTrue(repository.session.isAuthenticated)
        assertEquals("token-a", store.getToken())
        assertNull(repository.sessionEndReason)
        assertEquals("Your current password is incorrect.", userFacingMessage(error, "fallback"))
    }

    @Test
    fun validationFailureShowsTheServerText() {
        val text = "Use a password of at least 8 characters (at most 72 bytes), and enter the same confirmation."
        refusal(422, "AUTH_VALIDATION_FAILED", text)

        assertEquals(text, passwordFormError(change(), CHANGE_PASSWORD_FALLBACK))
    }

    @Test
    fun unchangedPasswordShowsTheServerWording() {
        refusal(422, "PASSWORD_UNCHANGED", "Something else")

        assertEquals(
            "Choose a password different from your current password.",
            passwordFormError(change(), CHANGE_PASSWORD_FALLBACK),
        )
    }

    @Test
    fun pausesAndConflictsPassTheServerTextThrough() {
        listOf(
            Triple(429, "PASSWORD_CHANGE_PAUSED", "Too many wrong passwords. Try again in 15 minutes."),
            Triple(429, "PASSWORD_CHANGE_RATE_LIMITED", "Too many password change attempts. Please wait 15 minutes."),
            Triple(409, "PASSWORD_CHANGED_ELSEWHERE", "Your password changed in another window. Sign in again."),
        ).forEach { (httpCode, code, text) ->
            refusal(httpCode, code, text)

            assertEquals(text, passwordFormError(change(), CHANGE_PASSWORD_FALLBACK))
            assertTrue(repository.session.isAuthenticated)
            assertEquals("token-a", store.getToken())
        }
    }

    @Test
    fun anEndedSessionReturnsToSignIn() {
        refusal(401, "JWT_INVALID", "Invalid token")

        change()

        assertFalse(repository.session.isAuthenticated)
        assertEquals("JWT_INVALID", repository.sessionEndReason)
        assertNull(store.getToken())
    }

    @Test
    fun aLateSessionEndAfterTheChangeKeepsTheNotice() {
        serverReplies(200, """{"success":true,"data":{"signedOut":true}}""")
        runBlocking { repository.changePassword("old-pass-1", "new-pass-123", "new-pass-123") }

        repository.onServerSessionEnded("JWT_INVALID")

        assertEquals("PASSWORD_CHANGED", repository.sessionEndReason)
    }
}
