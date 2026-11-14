package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue

private const val WAIT_SECONDS = 5L
private const val REVOKE_PATH = "/api/v1/auth/device/logout"
private const val REVOKE_OK = """{"success":true,"data":{"signedOut":true}}"""

/** G-01-1 / REL-05 / TEST-01: sign-out ends its own server session, whatever the server answers. */
class SignOutRevokeTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository
    private val ended = mutableListOf<String>()
    private val requests = ConcurrentLinkedQueue<Request>()

    @Before
    fun setUp() = signIn()

    /** A freshly signed-in repository. Installs the recording stub first so no logout() reaches production. */
    private fun signIn() {
        store = FakeSessionStore(signedInSession())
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

    /** Replaces the stub server; call before logout(), which captures the API in force at that moment. */
    private fun replyWith(reply: (Request) -> Pair<Int, String>) {
        ApiClient.apiOverride = routedLibraryApi(onRequest = { requests.add(it) }, reply = reply)
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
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
    fun signOutAsksTheServerToEndTheSignedOutSession() {
        val job = repository.logout()

        assertFalse(repository.session.isAuthenticated)
        assertNull(store.getToken())
        join(job)
        val revoke = onlyRevoke()
        assertEquals("POST", revoke.method)
        assertEquals("Bearer token-a", revoke.header("Authorization"))
        assertEquals("1", revoke.header("x-library-device"))
    }

    @Test
    fun signOutWithNoStoredTokenSendsNothing() {
        val bare = LibraryRepository(FakeSessionStore(), clock = { 0L })

        assertNull(bare.logout())
        assertTrue(requests.isEmpty())
    }

    @Test
    fun signOutSendsTheTokenRenewedByActivity() {
        store.updateToken("token-a-renewed")

        join(repository.logout())

        assertEquals("Bearer token-a-renewed", onlyRevoke().header("Authorization"))
    }
}
