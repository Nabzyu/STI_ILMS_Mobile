package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.session.StoredSession
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.ui.feedback.UNSUPPORTED_ACCOUNT_MESSAGE
import com.example.stismartlib.ui.feedback.sessionEndedMessage
import com.example.stismartlib.ui.feedback.userFacingMessage
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** CLN-03: only Student and Faculty may use the app; every other role is refused at sign-in and dropped at launch. */
class UnsupportedAccountTest {
    private val refusedRoles = listOf("Admin", "Librarian", "System Administrator", "Staff", "Library Staff", "Visitor", "")

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""

    private fun repositoryFor(store: FakeSessionStore, reply: (Request) -> Pair<Int, String>): LibraryRepository {
        ApiClient.initialize(store)
        ApiClient.apiOverride = routedLibraryApi(reply = reply)
        return LibraryRepository(store, clock = { 0L })
    }

    @Test
    fun anyRoleOtherThanStudentOrFacultyIsRefusedAtSignIn() {
        for (role in refusedRoles) {
            val store = FakeSessionStore()
            val repository = repositoryFor(store) { request ->
                if (request.url.encodedPath == "/api/v1/auth/login") {
                    ok(
                        """{"token":"header.payload.sig","tokenType":"Bearer","expiresIn":28800,
                        "user":{"id":2,"accountId":2,"schoolId":"TEST0002","fullName":"Test Staff","role":"$role"}}""",
                    )
                } else {
                    404 to ""
                }
            }

            val error = assertThrows(role, ApiException::class.java) {
                runBlocking { repository.login("TEST0002", "test-password") }
            }

            assertEquals(role, "ACCOUNT_ROLE_NOT_SUPPORTED", error.code)
            assertNull(role, store.getSession())
            assertFalse(role, repository.session.isAuthenticated)
            assertEquals(role, UNSUPPORTED_ACCOUNT_MESSAGE, userFacingMessage(error))
        }
    }

    @Test
    fun aSavedSessionWithAnotherRoleIsDroppedAtLaunch() {
        val store = FakeSessionStore(StoredSession("token-s", 2, "TEST0002", "Test Staff", "Librarian"))
        val repository = repositoryFor(store) { request ->
            if (request.url.encodedPath == "/api/v1/auth/me") {
                ok("""{"id":2,"accountId":2,"schoolId":"TEST0002","fullName":"Test Staff","role":"Librarian"}""")
            } else {
                404 to ""
            }
        }

        assertFalse(runBlocking { repository.restoreSession() })

        assertNull(store.getSession())
        assertFalse(repository.session.isAuthenticated)
        assertEquals("ACCOUNT_ROLE_NOT_SUPPORTED", repository.sessionEndReason)
        assertEquals(UNSUPPORTED_ACCOUNT_MESSAGE, sessionEndedMessage(repository.consumeSessionEndReason()!!))
        assertNull(repository.consumeSessionEndReason())
    }

    @Test
    fun aSavedStudentSessionStillRestores() {
        val store = FakeSessionStore(signedInSession())
        val repository = repositoryFor(store) { request ->
            when (request.url.encodedPath) {
                "/api/v1/auth/me" ->
                    ok("""{"id":1,"accountId":1,"schoolId":"TEST0001","fullName":"Test Student","role":"Student"}""")
                "/api/v1/auth/activity" -> ok("""{}""")
                else -> 404 to ""
            }
        }

        assertTrue(runBlocking { repository.restoreSession() })
        assertNull(repository.sessionEndReason)
    }

    @Test
    fun theUnsupportedAccountCopyIsOneConstant() {
        val expected = "This app is for students and faculty only. Please use the library website."
        assertEquals(expected, UNSUPPORTED_ACCOUNT_MESSAGE)
        assertFalse(UNSUPPORTED_ACCOUNT_MESSAGE.contains('’'))
        assertEquals(expected, userFacingMessage(ApiException("x", "ACCOUNT_ROLE_NOT_SUPPORTED")))
        assertEquals(expected, sessionEndedMessage("ACCOUNT_ROLE_NOT_SUPPORTED"))
    }
}
