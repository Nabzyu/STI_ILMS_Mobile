package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.LoginOutcome
import com.example.stismartlib.navigation.Screen
import com.example.stismartlib.navigation.homeRouteFor
import com.example.stismartlib.navigation.shouldOpenForcedChange
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.network.PASSWORD_CHANGE_REQUIRED_CODE
import com.example.stismartlib.session.StoredSession
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

private const val VERIFY_PATH = "/api/v1/auth/login/verify"
private const val SWITCH_PATH = "/api/v1/auth/device/switch"
private const val ME_PATH = "/api/v1/auth/me"

/** ACC-01 forced half (D-09, D-11): the temporary-password signal from sign-in, restore and a 403 reaches the session. */
class MustChangePasswordTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
        ApiClient.onPasswordChangeRequired = null
    }

    /**
     * Builds the repository over [stored] and answers each request by its path; anything unlisted is a 404.
     * [requestToken] makes every request carry that token instead of the stored one; [signedIn] seeds the in-memory session.
     */
    private fun start(
        stored: StoredSession? = null,
        requestToken: String? = null,
        signedIn: Boolean = false,
        reply: (path: String) -> Pair<Int, String>,
    ) {
        store = FakeSessionStore(stored)
        ApiClient.initialize(store)
        ApiClient.refreshInterceptor.forgetRejectedRefresh()
        repository = LibraryRepository(store, clock = { 0L })
        if (signedIn) repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        // Mirrors STIOrmocLibraryApp.onCreate.
        ApiClient.onPasswordChangeRequired = { repository.onPasswordChangeRequired() }
        ApiClient.apiOverride = routedLibraryApi(requestToken = requestToken) { request -> reply(request.url.encodedPath) }
    }

    private val refused = 403 to
        """{"success":false,"code":"PASSWORD_CHANGE_REQUIRED","message":"Change your temporary password to continue."}"""

    private fun loadRefused(): ApiException =
        assertThrows(ApiException::class.java) { runBlocking { repository.loadNotifications() } }

    @Test
    fun aTemporaryPasswordRefusalMarksTheSignedInSession() {
        start(signedInSession(), signedIn = true) { refused }

        val error = loadRefused()

        assertEquals(PASSWORD_CHANGE_REQUIRED_CODE, error.code)
        assertEquals("Change your temporary password to continue.", error.message)
        assertTrue(repository.session.mustChangePassword)
        assertTrue(repository.session.isAuthenticated)
        assertEquals("token-a", store.getToken())
        assertNull(repository.sessionEndReason)
    }

    @Test
    fun aRefusalForAnOlderTokenChangesNothing() {
        start(signedInSession(), requestToken = "token-old", signedIn = true) { refused }

        loadRefused()

        assertFalse(repository.session.mustChangePassword)
    }

    @Test
    fun aRefusalWithNobodySignedInChangesNothing() {
        start(signedInSession()) { refused }

        loadRefused()

        assertFalse(repository.session.mustChangePassword)
        assertFalse(repository.session.isAuthenticated)
    }

    @Test
    fun anOfflineStartLearnsTheFlagFromTheFirstRefusal() {
        start(signedInSession()) { path -> if (path == ME_PATH) throw IOException("no signal") else refused }

        assertTrue(runBlocking { repository.restoreSession() })
        assertFalse(repository.session.mustChangePassword)
        loadRefused()

        assertTrue(repository.session.mustChangePassword)
        assertTrue(shouldOpenForcedChange(repository.session, Screen.Dashboard.route))
    }

    /** A sign-in reply for a synthetic Student; [flag] is the raw JSON member or empty for a reply without the field. */
    private fun signInReply(flag: String) = 200 to
        """{"success":true,"data":{"token":"token-b","tokenType":"Bearer","expiresIn":900,"user":{"id":1,"accountId":1,"schoolId":"TEST0001","fullName":"Test Student","role":"Student"}$flag}}"""

    private fun verifyWith(flag: String): LoginOutcome {
        start { path -> if (path == VERIFY_PATH) signInReply(flag) else 404 to "" }
        return runBlocking { repository.verifyLoginCode("TEST0001", "challenge-a", "123456") }
    }

    @Test
    fun aVerifiedSignInWithATemporaryPasswordGoesToTheForcedScreen() {
        val outcome = verifyWith(""","mustChangePassword":true""")

        assertEquals(LoginOutcome.SignedIn, outcome)
        assertTrue(repository.session.mustChangePassword)
        assertEquals(Screen.ChangePassword.route, homeRouteFor(repository.session))
    }

    @Test
    fun anOrdinarySignInGoesToTheDashboard() {
        listOf(""","mustChangePassword":false""", "").forEach { flag ->
            verifyWith(flag)

            assertFalse(flag, repository.session.mustChangePassword)
            assertEquals(flag, "dashboard/STUDENT", homeRouteFor(repository.session))
        }
    }

    @Test
    fun aDeviceSwitchReplyCarriesTheFlag() {
        start { path -> if (path == SWITCH_PATH) signInReply(""","mustChangePassword":true""") else 404 to "" }

        runBlocking { repository.switchDevice("TEST0001", "switch-a") }

        assertTrue(repository.session.mustChangePassword)
    }

    /** A `/auth/me` reply for the stored synthetic Student; [flag] is the raw JSON member or empty. */
    private fun restoreWith(flag: String): Boolean {
        start(signedInSession()) { path ->
            if (path == ME_PATH) {
                200 to """{"success":true,"data":{"id":1,"accountId":1,"schoolId":"TEST0001","fullName":"Test Student","role":"Student"$flag}}"""
            } else {
                404 to ""
            }
        }
        return runBlocking { repository.restoreSession() }
    }

    @Test
    fun aRestoredTemporaryPasswordSessionStartsOnTheChangeScreen() {
        assertTrue(restoreWith(""","mustChangePassword":true"""))

        assertTrue(repository.session.mustChangePassword)
        assertEquals(Screen.ChangePassword.route, homeRouteFor(repository.session))
    }

    @Test
    fun aRestoredOrdinarySessionStartsOnTheDashboard() {
        listOf(""","mustChangePassword":false""", "").forEach { flag ->
            assertTrue(restoreWith(flag))

            assertFalse(flag, repository.session.mustChangePassword)
            assertEquals(flag, "dashboard/STUDENT", homeRouteFor(repository.session))
        }
    }

    @Test
    fun signOutAndServerEndClearTheFlag() {
        verifyWith(""","mustChangePassword":true""")
        assertTrue(repository.session.mustChangePassword)
        runBlocking { repository.logout()?.join() }
        assertFalse(repository.session.mustChangePassword)

        verifyWith(""","mustChangePassword":true""")
        assertTrue(repository.session.mustChangePassword)
        repository.onServerSessionEnded("JWT_INVALID")
        assertFalse(repository.session.mustChangePassword)
        assertFalse(repository.session.isAuthenticated)
    }
}
