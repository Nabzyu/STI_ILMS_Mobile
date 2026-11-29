package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.push.InMemoryPushChoices
import com.example.stismartlib.push.PushChoice
import com.example.stismartlib.support.FakePushClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import okhttp3.Request
import okio.Buffer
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

private const val PHONE_PATH = "/api/v1/notifications/push/phone"
private const val LOGOUT_PATH = "/api/v1/auth/device/logout"
private const val OK = """{"success":true,"data":{"registered":true}}"""
private const val WAIT_MS = 5_000L

/** PSH-06: the Profile switch registers and unregisters this phone and never costs the session. */
class PushRepositoryTest {
    private lateinit var repository: LibraryRepository
    private lateinit var choices: InMemoryPushChoices
    private val requests = ConcurrentLinkedQueue<Request>()
    private val bodies = ConcurrentLinkedQueue<String>()
    private val ended = ConcurrentLinkedQueue<String>()

    private fun signIn(client: FakePushClient) {
        val store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        choices = InMemoryPushChoices()
        repository = LibraryRepository(store, clock = { 0L }, pushClient = client, pushChoices = choices)
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        ApiClient.onSessionEnded = { code ->
            ended.add(code)
            repository.onServerSessionEnded(code)
        }
    }

    /** Replaces the stub server; the sign-out revoke is always answered so logout() never reaches production. */
    private fun serverReplies(reply: (Request) -> Pair<Int, String>) {
        ApiClient.apiOverride = routedLibraryApi(
            onRequest = {
                requests.add(it)
                bodies.add(it.body?.let { body -> Buffer().also(body::writeTo).readUtf8() }.orEmpty())
            },
            reply = { if (it.url.encodedPath == LOGOUT_PATH) 200 to OK else reply(it) },
        )
    }

    private fun phoneRequests(method: String) =
        requests.filter { it.url.encodedPath == PHONE_PATH && it.method == method }

    @Before
    fun setUp() {
        requests.clear()
        bodies.clear()
        ended.clear()
        serverReplies { 200 to OK }
        signIn(FakePushClient())
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    @Test
    fun enableStoresYesRegistersOnceAndSendsTheId() {
        val client = FakePushClient().also(::signIn)

        runBlocking { repository.enablePhonePush() }

        assertEquals(PushChoice.Yes, repository.phonePushChoice)
        assertEquals(PushChoice.Yes, choices.get(1))
        assertEquals(1, client.registerCalls)
        assertEquals(1, phoneRequests("PUT").size)
        assertEquals("""{"id":"fake-id-0001"}""", bodies.single { it.isNotEmpty() })
        assertNull(repository.phonePushError)
        assertFalse(repository.isPhonePushSaving)
    }

    @Test
    fun aMissingRouteKeepsYesShowsAnErrorAndKeepsTheSession() {
        serverReplies { 404 to """{"message":"Route not found."}""" }

        runBlocking { repository.enablePhonePush() }

        assertEquals(PushChoice.Yes, repository.phonePushChoice)
        assertEquals("This feature is not available right now.", repository.phonePushError)
        assertTrue("the session must not end", ended.isEmpty())
        assertTrue(repository.session.isAuthenticated)
    }

    @Test
    fun offlineKeepsYesAndShowsTheOfflineCopy() {
        serverReplies { throw IOException("offline") }

        runBlocking { repository.enablePhonePush() }

        assertEquals(PushChoice.Yes, repository.phonePushChoice)
        assertEquals(
            "Unable to reach the library service. Check your internet connection and try again.",
            repository.phonePushError,
        )
        assertTrue(ended.isEmpty())
    }

    @Test
    fun aFirebaseFailureShowsItsMessageAndSendsNothing() {
        signIn(FakePushClient(failure = ApiException("Could not set up.")))

        runBlocking { repository.enablePhonePush() }

        assertEquals("Could not set up.", repository.phonePushError)
        assertTrue(phoneRequests("PUT").isEmpty())
    }

    @Test
    fun disableStoresNoSendsOneDeleteAndUnregisters() {
        val client = FakePushClient().also(::signIn)
        runBlocking { repository.enablePhonePush() }

        runBlocking { repository.disablePhonePush() }

        assertEquals(PushChoice.No, repository.phonePushChoice)
        assertEquals(PushChoice.No, choices.get(1))
        assertEquals(1, phoneRequests("DELETE").size)
        assertEquals(1, client.unregisterCalls)
    }

    @Test
    fun loadChoiceShowsTheStoredAnswerOfTheSignedInAccount() {
        choices.set(1, PushChoice.Yes)
        choices.set(2, PushChoice.No)

        runBlocking { repository.push.refresh() }

        assertEquals(PushChoice.Yes, repository.phonePushChoice)
    }

    @Test
    fun enableWithNobodySignedInDoesNothing() {
        repository.logout()
        requests.clear()

        runBlocking { repository.enablePhonePush() }

        assertEquals(PushChoice.Unset, repository.phonePushChoice)
        assertTrue(phoneRequests("PUT").isEmpty())
    }

    @Test
    fun aReplyThatLandsAfterSignOutWritesNothing() {
        val sent = CompletableDeferred<Unit>()
        val release = CountDownLatch(1)
        serverReplies {
            // The sign-out's own DELETE is not the reply under test; answer it at once.
            if (it.method == "DELETE") return@serverReplies 200 to OK
            sent.complete(Unit)
            release.await(WAIT_MS, TimeUnit.MILLISECONDS)
            503 to """{"success":false,"message":"Server error"}"""
        }

        runBlocking {
            withTimeout(WAIT_MS) {
                val running = async { repository.enablePhonePush() }
                sent.await()
                repository.logout()?.join()
                release.countDown()
                running.await()
            }
        }

        assertNull(repository.phonePushError)
        assertEquals(PushChoice.Unset, repository.phonePushChoice)
        assertFalse(repository.isPhonePushSaving)
    }

    @Test
    fun aLaterSuccessfulRegistrationClearsTheTurnOnError() {
        serverReplies { 500 to """{"success":false,"message":"Server error"}""" }
        runBlocking { repository.enablePhonePush() }
        assertNotNull(repository.phonePushError)

        serverReplies {
            if (it.url.encodedPath == PHONE_PATH && it.method == "GET") 200 to """{"success":true,"data":{"available":true}}""" else 200 to OK
        }
        runBlocking { repository.push.refresh() }

        assertEquals("the failed Turn on and the refresh's retry", 2, phoneRequests("PUT").size)
        assertNull(repository.phonePushError)
        assertEquals(PushChoice.Yes, repository.phonePushChoice)
    }

    @Test
    fun aSlowPushRegistrationNeverHoldsUpTheDashboardRefresh() {
        val gate = CompletableDeferred<Unit>()
        signIn(FakePushClient(gate = gate))
        choices.set(1, PushChoice.Yes)
        serverReplies {
            if (it.url.encodedPath == PHONE_PATH && it.method == "GET") 200 to """{"success":true,"data":{"available":true}}""" else 200 to OK
        }

        // The lists may fail on this stub reply; only a timeout (the spinner waiting on Firebase) fails the test.
        val outcome = runCatching { runBlocking { withTimeout(WAIT_MS) { repository.refreshStudentData() } } }
        gate.complete(Unit)
        runBlocking { withTimeout(WAIT_MS) { repository.pushCheck?.join() } }

        assertFalse(outcome.exceptionOrNull() is TimeoutCancellationException)
        assertFalse(repository.isLoading)
        assertEquals("the dashboard refresh still registers the remembered Yes", 1, phoneRequests("PUT").size)
    }

    @Test
    fun aSignOutWhileFirebaseAnswersSendsNoRegistration() {
        val gate = CompletableDeferred<Unit>()
        signIn(FakePushClient(gate = gate))

        runBlocking {
            withTimeout(WAIT_MS) {
                val running = async { repository.enablePhonePush() }
                while (!repository.isPhonePushSaving) yield()
                // The sign-out's FCM unregister waits for the register in flight, so it is joined after Firebase answers.
                val signOut = repository.logout()
                gate.complete(Unit)
                running.await()
                signOut?.join()
            }
        }

        assertTrue(phoneRequests("PUT").isEmpty())
        assertNull(repository.phonePushError)
    }

    @Test
    fun cancellationFromFirebasePropagates() {
        signIn(FakePushClient(failure = CancellationException("cancelled")))

        val thrown = runCatching { runBlocking { repository.enablePhonePush() } }.exceptionOrNull()

        assertNotNull(thrown)
        assertTrue(thrown is CancellationException)
    }
}
