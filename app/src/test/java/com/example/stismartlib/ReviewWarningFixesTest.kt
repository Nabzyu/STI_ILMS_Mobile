package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.PrintQuote
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.session.StoredSession
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Fixes for 04-REVIEW.md WR-01 to WR-04. */
class ReviewWarningFixesTest {
    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""
    private val serverError = 500 to """{"success":false,"code":"SERVER_ERROR","message":"Try again."}"""

    private fun signedIn(reply: (Request) -> Pair<Int, String>): Pair<FakeSessionStore, LibraryRepository> {
        val store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        ApiClient.apiOverride = routedLibraryApi(reply = reply)
        val repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        return store to repository
    }

    // WR-01: the server saved the print request; only the history reload failed.
    @Test
    fun aPrintSubmitTheServerAcceptedIsNotReportedAsFailedWhenTheReloadFails() {
        val (_, repository) = signedIn { request ->
            when {
                request.url.encodedPath != "/api/v1/printing/requests" -> 404 to ""
                request.method == "POST" -> ok("""{"request_id":7}""")
                else -> serverError
            }
        }
        val quote = PrintQuote(pageCount = 1, totalSheets = 1, calculatedCost = 2.0, documentSha256 = "abc", printableFileName = null)

        runBlocking {
            repository.submitPrint(ByteArray(10), "a.pdf", "application/pdf", 1, "Monochrome", "Short", quote, "")
        }

        assertNull(repository.printActionError)
        assertTrue(repository.printHistoryError != null)
        assertFalse(repository.isPrintSubmitting)
    }

    // WR-03: refusing a staff account revokes the session the server just opened.
    @Test
    fun aStaffSignInIsRefusedAndItsServerSessionRevoked() {
        val revoked = CountDownLatch(1)
        val (_, repository) = signedIn { request ->
            when (request.url.encodedPath) {
                "/api/v1/auth/login" -> ok(
                    """{"token":"header.payload.sig","tokenType":"Bearer","expiresIn":28800,
                    "user":{"id":2,"accountId":2,"schoolId":"TEST0002","fullName":"Test Staff","role":"Librarian"}}""",
                )
                "/api/v1/auth/device/logout" -> { revoked.countDown(); ok("{}") }
                else -> 404 to ""
            }
        }

        val error = assertThrows(ApiException::class.java) { runBlocking { repository.login("TEST0002", "test-password") } }

        assertEquals("STAFF_ACCOUNT_NOT_SUPPORTED", error.code)
        assertTrue("staff session was not revoked", revoked.await(5, TimeUnit.SECONDS))
    }

    @Test
    fun aSavedStaffSessionDroppedAtLaunchIsRevoked() {
        val revoked = CountDownLatch(1)
        val store = FakeSessionStore(StoredSession("token-s", 2, "TEST0002", "Test Staff", "Librarian"))
        ApiClient.initialize(store)
        ApiClient.apiOverride = routedLibraryApi { request ->
            when (request.url.encodedPath) {
                "/api/v1/auth/me" -> ok("""{"id":2,"accountId":2,"schoolId":"TEST0002","role":"Librarian"}""")
                "/api/v1/auth/device/logout" -> { revoked.countDown(); ok("{}") }
                else -> 404 to ""
            }
        }
        val repository = LibraryRepository(store, clock = { 0L })

        assertFalse(runBlocking { repository.restoreSession() })

        assertEquals("STAFF_ACCOUNT_NOT_SUPPORTED", repository.sessionEndReason)
        assertNull(store.getSession())
        assertTrue("staff session was not revoked", revoked.await(5, TimeUnit.SECONDS))
    }

    // WR-02: a reply that lands after sign-out must not write the previous account's data or errors.
    @Test
    fun lateRepliesAfterSignOutWriteNothing() {
        lateinit var repository: LibraryRepository
        val (_, repo) = signedIn { request ->
            repository.logout()
            when (request.url.encodedPath) {
                "/api/v1/profile/me" -> ok("""{"account_id":1,"school_id":"TEST0001","full_name":"Test Student","role":"Student"}""")
                else -> serverError
            }
        }
        repository = repo

        runBlocking { runCatching { repository.loadProfile() } }
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        runBlocking { runCatching { repository.loadMyBooks() } }
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        runBlocking { runCatching { repository.loadClearance() } }

        assertNull(repository.profile)
        assertNull(repository.myBooksError)
        assertNull(repository.clearanceError)
    }

    @Test
    fun aProfileSaveFinishingAfterAnotherAccountSignsInLeavesThatAccountsIdentity() {
        lateinit var repository: LibraryRepository
        lateinit var store: FakeSessionStore
        val (s, repo) = signedIn { request ->
            when {
                request.url.encodedPath != "/api/v1/profile/me" -> 404 to ""
                request.method == "PATCH" -> {
                    // Account 9 signs in on this phone while account 1's save is in flight.
                    store.save("token-b", 9, "TEST0009", "Other Student", "Student")
                    repository.session = LibrarySession(isAuthenticated = true, accountId = 9, schoolId = "TEST0009")
                    ok("""{"id":1,"changed_fields":["last_name"]}""")
                }
                else -> ok("""{"account_id":1,"school_id":"TEST0001","full_name":"Test Student Two","role":"Student"}""")
            }
        }
        store = s
        repository = repo

        runBlocking { repository.saveProfile("Test", "Student Two", null, null) }

        assertEquals("Other Student", store.getSession()?.fullName)
        assertEquals("TEST0009", store.getSession()?.schoolId)
        assertEquals("TEST0009", repository.session.schoolId)
    }
}
