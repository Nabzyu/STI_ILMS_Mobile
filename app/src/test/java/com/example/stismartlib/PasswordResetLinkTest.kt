package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.ui.auth.RESET_LINK_FALLBACK
import com.example.stismartlib.ui.auth.RESET_LINK_WAIT_SECONDS
import com.example.stismartlib.ui.auth.passwordFormError
import com.example.stismartlib.ui.auth.resetLinkButtonLabel
import com.example.stismartlib.ui.auth.resetLinkIdentifierError
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue

private const val LINK_PATH = "/api/v1/auth/password-recovery/link"
private const val NEUTRAL_MESSAGE =
    "If an active account matches, a password-reset link will be sent to its saved school email. " +
        "Check your inbox and junk folder. The link expires in 15 minutes. If it does not arrive, " +
        "wait one minute and try again or contact the library."
private const val VALIDATION_TEXT = "Enter your Student or Employee ID or registered school email."

/** ACC-02 / D-01 / D-03: Forgot password asks the server for the web's emailed reset link; no code reset. */
class PasswordResetLinkTest {
    private val requests = ConcurrentLinkedQueue<Request>()
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    @Before
    fun setUp() {
        store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        requests.clear()
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun serverAnswers(httpCode: Int, body: String) {
        ApiClient.apiOverride = routedLibraryApi(onRequest = { requests.add(it) }) { request ->
            if (request.url.encodedPath == LINK_PATH) httpCode to body else 404 to ""
        }
    }

    private fun neutralReply() = serverAnswers(200, """{"success":true,"data":{"message":"$NEUTRAL_MESSAGE"}}""")

    private fun bodyOf(request: Request) = Buffer().also { requireNotNull(request.body).writeTo(it) }
        .readUtf8().let { JsonParser.parseString(it).asJsonObject }

    @Test
    fun linkRequestSendsOnlyTheTrimmedIdentifierWithoutToken() {
        neutralReply()

        val message = runBlocking { repository.requestPasswordResetLink("  Student.Name@ormoc.sti.edu.ph ") }

        val request = requests.single { it.url.encodedPath == LINK_PATH }
        val body = bodyOf(request)
        assertEquals("POST", request.method)
        assertEquals(setOf("identifier"), body.keySet())
        assertEquals("Student.Name@ormoc.sti.edu.ph", body.get("identifier").asString)
        assertNull(request.header("Authorization"))
        assertEquals(NEUTRAL_MESSAGE, message)
    }

    @Test
    fun schoolIdIsSentAsTypedNotUpperCased() {
        neutralReply()

        runBlocking { repository.requestPasswordResetLink(" test0001 ") }

        assertEquals("test0001", bodyOf(requests.single()).get("identifier").asString)
    }

    @Test
    fun aRateLimitedRequestKeepsTheStoredSession() {
        serverAnswers(
            429,
            """{"success":false,"code":"RECOVERY_RATE_LIMITED","message":"Too many code requests. Please wait 15 minutes."}""",
        )

        val error = assertThrows(ApiException::class.java) {
            runBlocking { repository.requestPasswordResetLink("TEST0001") }
        }

        assertEquals("RECOVERY_RATE_LIMITED", error.code)
        assertEquals("token-a", store.getToken())
    }

    @Test
    fun buttonLabelFollowsTheWebStates() {
        assertEquals("Sending request…", resetLinkButtonLabel(isBusy = true, isWaiting = false))
        assertEquals("Wait one minute before requesting again", resetLinkButtonLabel(isBusy = false, isWaiting = true))
        assertEquals("Send reset link", resetLinkButtonLabel(isBusy = false, isWaiting = false))
        assertEquals("Sending request…", resetLinkButtonLabel(isBusy = true, isWaiting = true))
    }

    @Test
    fun waitIsOneMinute() {
        assertEquals(60, RESET_LINK_WAIT_SECONDS)
    }

    @Test
    fun blankIdentifierIsRejectedAndEmailAccepted() {
        assertEquals(VALIDATION_TEXT, resetLinkIdentifierError("   "))
        assertNull(resetLinkIdentifierError("student@ormoc.sti.edu.ph"))
        assertNull(resetLinkIdentifierError("TEST0001"))
    }

    @Test
    fun rateLimitCopyMatchesTheServer() {
        assertEquals(
            "Too many code requests. Please wait 15 minutes.",
            userFacingMessage(ApiException("x", "RECOVERY_RATE_LIMITED"), "fallback"),
        )
    }

    @Test
    fun unchangedPasswordCopyMatchesTheServer() {
        assertEquals(
            "Choose a password different from your current password.",
            userFacingMessage(ApiException("x", "PASSWORD_UNCHANGED"), "fallback"),
        )
    }

    @Test
    fun validationFailureShowsTheServerText() {
        assertEquals(
            VALIDATION_TEXT,
            passwordFormError(ApiException(VALIDATION_TEXT, "AUTH_VALIDATION_FAILED"), RESET_LINK_FALLBACK),
        )
        assertEquals(
            RESET_LINK_FALLBACK,
            passwordFormError(ApiException("bad {json}", "AUTH_VALIDATION_FAILED"), RESET_LINK_FALLBACK),
        )
        assertEquals(
            userFacingMessage(IOException("offline"), RESET_LINK_FALLBACK),
            passwordFormError(IOException("offline"), RESET_LINK_FALLBACK),
        )
    }
}
