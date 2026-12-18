package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val ME_PATH = "/api/v1/auth/me"
private const val REFRESH_PATH = "/api/v1/auth/refresh"

/** D-09 / D-03: opening the app with no signal keeps a saved session; only a server rejection ends it. */
class RestoreOfflineTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    @Before
    fun setUp() {
        store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        ApiClient.refreshInterceptor.forgetRejectedRefresh()
        repository = LibraryRepository(store, clock = { 0L })
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun serve(reply: (Request) -> Pair<Int, String>) {
        ApiClient.apiOverride = routedLibraryApi(reply = reply)
    }

    private fun assertSignedInOffline() {
        assertTrue(repository.session.isAuthenticated)
        assertEquals("TEST0001", repository.session.schoolId)
        assertEquals("Test Student", repository.session.userName)
        assertNull(repository.sessionEndReason)
    }

    @Test
    fun aLegacySessionStaysSignedInWhenMeCannotBeReached() {
        serve { throw IOException("no signal") }

        assertTrue(runBlocking { repository.restoreSession() })

        assertSignedInOffline()
        assertEquals("token-a", store.getToken())
    }

    @Test
    fun aRefreshSessionStaysSignedInWhenMeCannotBeReached() {
        store.saveRefresh("refresh-a", System.currentTimeMillis() + 600_000L)
        serve { throw IOException("no signal") }

        assertTrue(runBlocking { repository.restoreSession() })

        assertSignedInOffline()
        assertEquals("refresh-a", store.refreshToken())
    }

    @Test
    fun anExpiredAccessTokenWithNoSignalKeepsTheOldPair() {
        store.saveRefresh("refresh-a", System.currentTimeMillis() - 60_000L)
        serve { throw IOException("no signal") }

        assertTrue(runBlocking { repository.restoreSession() })

        assertSignedInOffline()
        assertEquals("token-a", store.getToken())
        assertEquals("refresh-a", store.refreshToken())
    }

    @Test
    fun aStoredRoleThatIsNotStudentOrFacultyEndsTheSessionOffline() {
        store.save("token-a", 2, "TEST0002", "Test Staff", "Librarian")
        serve { throw IOException("no signal") }

        assertFalse(runBlocking { repository.restoreSession() })

        assertFalse(repository.session.isAuthenticated)
        assertEquals("ACCOUNT_ROLE_NOT_SUPPORTED", repository.sessionEndReason)
        assertNull(store.getSession())
    }

    @Test
    fun aRejectedRefreshAtLaunchSignsOutAndClearsTheStore() {
        store.saveRefresh("refresh-a", System.currentTimeMillis() - 60_000L)
        serve { request ->
            when (request.url.encodedPath) {
                ME_PATH -> 401 to """{"success":false,"code":"JWT_INVALID"}"""
                REFRESH_PATH -> 401 to """{"success":false,"code":"REFRESH_TOKEN_INVALID"}"""
                else -> 404 to ""
            }
        }

        assertFalse(runBlocking { repository.restoreSession() })

        assertFalse(repository.session.isAuthenticated)
        assertNull(store.getSession())
        assertNull(store.refreshToken())
        assertEquals("JWT_INVALID", repository.sessionEndReason)
    }

    @Test
    fun cancellingTheRestoreStillThrowsCancellationException() {
        val reached = CountDownLatch(1)
        val release = CountDownLatch(1)
        serve {
            reached.countDown()
            release.await(5, TimeUnit.SECONDS)
            throw IOException("no signal")
        }

        val outcome = runBlocking {
            val restore = async(Dispatchers.Default) { runCatching { repository.restoreSession() } }
            assertTrue(reached.await(5, TimeUnit.SECONDS))
            restore.cancel()
            release.countDown()
            runCatching { withTimeout(5_000) { restore.await() } }
        }

        assertTrue(outcome.exceptionOrNull() is CancellationException)
        assertFalse(repository.session.isAuthenticated)
    }
}
