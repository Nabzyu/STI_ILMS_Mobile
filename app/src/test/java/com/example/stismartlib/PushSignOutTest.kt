package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.push.InMemoryPushChoices
import com.example.stismartlib.push.PushChoice
import com.example.stismartlib.push.PushClient
import com.example.stismartlib.support.FakePushClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val WAIT_MS = 5_000L
private const val PHONE_PATH = "/api/v1/notifications/push/phone"
private const val LEGACY_REVOKE_PATH = "/api/v1/auth/device/logout"
private const val REFRESH_REVOKE_PATH = "/api/v1/auth/refresh/revoke"
private const val OK = """{"success":true,"data":{"signedOut":true}}"""
private const val LONG_AGO = 1_000L
private const val RACE_WINDOW_MS = 300L

/** Records FCM calls in order; unregister() waits for [gate]. */
private class OrderedPushClient(val gate: CompletableDeferred<Unit>) : PushClient {
    val calls = ConcurrentLinkedQueue<String>()
    val unregisterStarted = CompletableDeferred<Unit>()

    override fun isSupported() = true

    override suspend fun register(): String {
        calls.add("register")
        return "fid-2"
    }

    override suspend fun unregister() {
        unregisterStarted.complete(Unit)
        gate.await()
        calls.add("unregister")
    }
}

/** PSH-08: sign-out removes the phone's registration with the old bearer, never slows sign-out and never costs the next session. */
class PushSignOutTest {
    private lateinit var store: FakeSessionStore
    private lateinit var choices: InMemoryPushChoices
    private lateinit var client: FakePushClient
    private lateinit var repository: LibraryRepository
    private val requests = ConcurrentLinkedQueue<Request>()
    private val ended = ConcurrentLinkedQueue<String>()
    private var trayCleared = 0

    @Before
    fun setUp() = signIn(choice = PushChoice.Yes)

    private fun signIn(choice: PushChoice, withRefresh: Boolean = false, pushClient: PushClient = FakePushClient().also { client = it }) {
        store = FakeSessionStore(signedInSession())
        if (withRefresh) store.saveRefresh("refresh-a", LONG_AGO)
        ApiClient.initialize(store)
        choices = InMemoryPushChoices().also { it.set(1, choice) }
        trayCleared = 0
        repository = LibraryRepository(store, clock = { 0L }, pushClient = pushClient, pushChoices = choices, pushTray = { trayCleared++ })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        requests.clear()
        ended.clear()
        replyWith { 200 to OK }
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
        assertNotNull("a signed-in logout must start the background job", job)
        runBlocking { withTimeout(WAIT_MS) { job!!.join() } }
    }

    private fun sent() = requests.map { "${it.method} ${it.url.encodedPath}" }

    private fun deletes() = requests.filter { it.method == "DELETE" && it.url.encodedPath == PHONE_PATH }

    @Test
    fun signOutClearsLocallyThenDeletesThenRevokes() {
        runBlocking { repository.push.refresh() }
        requests.clear()
        assertEquals(PushChoice.Yes, repository.phonePushChoice)

        val job = repository.logout()

        // Before the background job finishes: everything local is already gone.
        assertFalse(repository.session.isAuthenticated)
        assertEquals(PushChoice.Unset, repository.phonePushChoice)
        join(job)
        assertEquals(listOf("DELETE $PHONE_PATH", "POST $LEGACY_REVOKE_PATH"), sent())
        assertEquals("Bearer token-a", deletes().single().header("Authorization"))
        assertEquals("Bearer token-a", requests.last().header("Authorization"))
        assertEquals(1, client.unregisterCalls)
        assertEquals("the choice stays for the next sign-in", PushChoice.Yes, choices.get(1))
    }

    @Test
    fun aFailedDeleteNeverStopsTheRevokeNorEndsASession() {
        val replies = mapOf<String, (Request) -> Pair<Int, String>>(
            "500" to { 500 to """{"success":false,"message":"Server error"}""" },
            "401 JWT_INVALID" to { 401 to """{"success":false,"code":"JWT_INVALID","message":"Sign in again."}""" },
            "offline" to { throw IOException("offline") },
        )
        for ((case, failure) in replies) {
            signIn(PushChoice.Yes)
            replyWith { if (it.method == "DELETE") failure(it) else 200 to OK }

            join(repository.logout())

            assertEquals(case, listOf("DELETE $PHONE_PATH", "POST $LEGACY_REVOKE_PATH"), sent())
            assertTrue(case, ended.isEmpty())
            assertNull(case, repository.sessionEndReason)
            assertEquals(case, 1, client.unregisterCalls)
        }
    }

    @Test
    fun noDeleteWhenTheStoredChoiceIsNotYes() {
        for (choice in listOf(PushChoice.No, PushChoice.Unset)) {
            signIn(choice)

            join(repository.logout())

            assertEquals("$choice", listOf("POST $LEGACY_REVOKE_PATH"), sent())
            assertEquals("$choice", 0, client.unregisterCalls)
        }
    }

    @Test
    fun aRefreshTokenSessionDeletesThenRevokesByRefreshToken() {
        signIn(PushChoice.Yes, withRefresh = true)

        join(repository.logout())

        assertEquals(listOf("DELETE $PHONE_PATH", "POST $REFRESH_REVOKE_PATH"), sent())
        assertEquals("Bearer token-a", deletes().single().header("Authorization"))
        assertTrue(ended.isEmpty())
    }

    @Test
    fun aCancelledFirebaseTaskNeitherStopsTheRevokeNorCancelsTheJob() {
        // Tasks.await throws this type when the Firebase task is cancelled, though nothing cancelled the coroutine.
        val cancelling = object : PushClient {
            override fun isSupported() = true

            override suspend fun register() = "unused"

            override suspend fun unregister() = throw CancellationException("firebase task cancelled")
        }
        signIn(PushChoice.Yes, pushClient = cancelling)

        val job = repository.logout()
        join(job)

        assertFalse(checkNotNull(job).isCancelled)
        assertEquals(listOf("DELETE $PHONE_PATH", "POST $LEGACY_REVOKE_PATH"), sent())
    }

    @Test
    fun theSlowFcmUnregisterRunsOnlyAfterTheRevoke() {
        val release = CompletableDeferred<Unit>()
        val sentWhenUnregistering = CompletableDeferred<List<String>>()
        val slow = object : PushClient {
            override fun isSupported() = true

            override suspend fun register() = "unused"

            override suspend fun unregister() {
                sentWhenUnregistering.complete(sent())
                release.await()
            }
        }
        signIn(PushChoice.Yes, pushClient = slow)

        val job = repository.logout()

        val sentBefore = runBlocking { withTimeout(WAIT_MS) { sentWhenUnregistering.await() } }
        assertEquals(listOf("DELETE $PHONE_PATH", "POST $LEGACY_REVOKE_PATH"), sentBefore)
        release.complete(Unit)
        join(job)
    }

    @Test
    fun aCancelledSignOutJobStopsBeforeTheRevoke() {
        val deleteSent = CountDownLatch(1)
        val release = CountDownLatch(1)
        replyWith {
            if (it.method == "DELETE") {
                deleteSent.countDown()
                release.await(WAIT_MS, TimeUnit.MILLISECONDS)
            }
            200 to OK
        }

        val job = checkNotNull(repository.logout())
        assertTrue(deleteSent.await(WAIT_MS, TimeUnit.MILLISECONDS))
        job.cancel()
        release.countDown()
        join(job)

        assertTrue(job.isCancelled)
        assertEquals(listOf("DELETE $PHONE_PATH"), sent())
        assertEquals(0, client.unregisterCalls)
    }

    /** The next student signs in on this phone and chose Yes. */
    private fun signInAs(accountId: Int) {
        store.save("token-$accountId", accountId, "TEST000$accountId", "Test $accountId", "Student")
        repository.session = LibrarySession(isAuthenticated = true, accountId = accountId, schoolId = "TEST000$accountId")
        choices.set(accountId, PushChoice.Yes)
    }

    @Test
    fun aSignInBeforeTheLateUnregisterKeepsTheNewRegistration() {
        val revokeSent = CountDownLatch(1)
        val release = CountDownLatch(1)
        replyWith {
            if (it.url.encodedPath == LEGACY_REVOKE_PATH) {
                revokeSent.countDown()
                release.await(WAIT_MS, TimeUnit.MILLISECONDS)
            }
            200 to OK
        }

        val job = repository.logout()
        assertTrue(revokeSent.await(WAIT_MS, TimeUnit.MILLISECONDS))
        signInAs(2)
        runBlocking { repository.enablePhonePush() }
        release.countDown()
        join(job)

        assertEquals(1, client.registerCalls)
        assertEquals("account 1's late unregister must not undo account 2's register", 0, client.unregisterCalls)
    }

    @Test
    fun aSignInDuringTheUnregisterRegistersOnlyAfterIt() {
        val fcm = OrderedPushClient(gate = CompletableDeferred())
        signIn(PushChoice.Yes, pushClient = fcm)

        val job = repository.logout()
        runBlocking {
            withTimeout(WAIT_MS) { fcm.unregisterStarted.await() }
            signInAs(2)
            val enabling = launch(Dispatchers.IO) { repository.enablePhonePush() }
            // Without the lock account 2 would register at once, before account 1's unregister finishes.
            delay(RACE_WINDOW_MS)
            fcm.gate.complete(Unit)
            withTimeout(WAIT_MS) { enabling.join() }
        }
        join(job)

        assertEquals(listOf("unregister", "register"), fcm.calls.toList())
    }

    @Test
    fun signOutEmptiesTheTrayOnceWhateverTheChoice() {
        for (choice in PushChoice.values()) {
            signIn(choice)

            join(repository.logout())

            assertEquals("$choice", 1, trayCleared)
        }
    }

    @Test
    fun aServerSideSessionEndLeavesTheTrayAlone() {
        repository.onServerSessionEnded("SESSION_EXPIRED")

        assertFalse(repository.session.isAuthenticated)
        assertEquals(0, trayCleared)
        assertTrue("the server already ended it, so no DELETE", requests.isEmpty())
    }

    @Test
    fun anUnsupportedPhoneSendsNoDelete() {
        signIn(PushChoice.Yes, pushClient = FakePushClient(supported = false))

        join(repository.logout())

        assertEquals(listOf("POST $LEGACY_REVOKE_PATH"), sent())
        assertEquals(1, trayCleared)
    }
}
