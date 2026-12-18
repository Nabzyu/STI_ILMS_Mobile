package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.push.InMemoryPushChoices
import com.example.stismartlib.push.PushChoice
import com.example.stismartlib.support.FakePushClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val PHONE_PATH = "/api/v1/notifications/push/phone"
private const val OK = """{"success":true,"data":{"registered":true}}"""
private const val WAIT_MS = 5_000L

/** PSH-09 / D-17: a phone id from Firebase is sent only for the signed-in student who chose Yes; nothing crosses accounts. */
class PushRegistrationGuardTest {
    private lateinit var store: FakeSessionStore
    private lateinit var choices: InMemoryPushChoices
    private lateinit var repository: LibraryRepository
    private val requests = ConcurrentLinkedQueue<Request>()
    private val bodies = ConcurrentLinkedQueue<String>()
    private val ended = ConcurrentLinkedQueue<String>()

    @Before
    fun setUp() {
        requests.clear()
        bodies.clear()
        ended.clear()
        store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        choices = InMemoryPushChoices().also { it.set(1, PushChoice.Yes) }
        serverReplies { 200 to OK }
        repository = LibraryRepository(store, clock = { 0L }, pushClient = FakePushClient(), pushChoices = choices, pushDebugAvailable = true)
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        ApiClient.onSessionEnded = { code ->
            ended.add(code)
            repository.onServerSessionEnded(code)
        }
        // Availability becomes Available; the remembered Yes sends its own PUT, which these tests then forget.
        runBlocking { repository.push.refresh() }
        requests.clear()
        bodies.clear()
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun serverReplies(reply: (Request) -> Pair<Int, String>) {
        ApiClient.apiOverride = routedLibraryApi(
            onRequest = {
                requests.add(it)
                bodies.add(it.body?.let { body -> Buffer().also(body::writeTo).readUtf8() }.orEmpty())
            },
            reply = reply,
        )
    }

    private fun puts() = requests.filter { it.method == "PUT" && it.url.encodedPath == PHONE_PATH }

    private fun join(job: Job) = runBlocking { withTimeout(WAIT_MS) { job.join() } }

    private fun switchTo(accountId: Int) {
        store.save("token-$accountId", accountId, "TEST000$accountId", "Test $accountId", "Student")
        repository.session = LibrarySession(isAuthenticated = true, accountId = accountId, schoolId = "TEST000$accountId")
    }

    @Test
    fun aNewIdIsSentForTheSignedInStudentWhoChoseYes() {
        join(repository.onPushRegistered("id-2"))

        assertEquals(1, puts().size)
        assertEquals("""{"id":"id-2"}""", bodies.single { it.isNotEmpty() })
    }

    @Test
    fun nothingIsSentWhenNobodyIsSignedIn() {
        repository.logout()?.let { join(it) }
        requests.clear()

        join(repository.onPushRegistered("id-2"))

        assertTrue(puts().isEmpty())
    }

    @Test
    fun nothingIsSentForAnAccountThatHasNotChosenYes() {
        switchTo(2)

        join(repository.onPushRegistered("id-2"))

        assertTrue(puts().isEmpty())
    }

    @Test
    fun aReplyThatLandsAfterAnAccountSwitchWritesNothingForTheNewAccount() {
        val sent = CountDownLatch(1)
        val release = CountDownLatch(1)
        serverReplies {
            sent.countDown()
            release.await(WAIT_MS, TimeUnit.MILLISECONDS)
            // A session-ending reply: it belongs to account 1's old bearer, so it must not end account 2's session.
            401 to """{"success":false,"code":"JWT_INVALID","message":"Sign in again."}"""
        }

        val job = repository.onPushRegistered("id-2")
        assertTrue(sent.await(WAIT_MS, TimeUnit.MILLISECONDS))
        switchTo(2)
        release.countDown()
        join(job)

        assertEquals("Bearer token-a", puts().single().header("Authorization"))
        assertTrue("the session must not end", ended.isEmpty())
        assertEquals(2, repository.session.accountId)
        assertTrue(repository.session.isAuthenticated)
    }

    @Test
    fun theDisplayChoiceComesFromTheStoredSessionEvenBeforeItIsRestored() {
        // A push that wakes a killed app: the store holds account 1 (Yes) but the in-memory session was never restored.
        val killedApp = LibraryRepository(FakeSessionStore(signedInSession()), clock = { 0L }, pushChoices = choices)

        assertFalse(killedApp.session.isAuthenticated)
        assertEquals(PushChoice.Yes, killedApp.pushChoiceForSignedIn())
    }

    @Test
    fun theDisplayChoiceIsNullOnceSignedOut() {
        repository.logout()?.let { join(it) }

        assertNull(repository.pushChoiceForSignedIn())
    }

    @Test
    fun theDisplayChoiceOfAnAccountThatNeverAnsweredIsUnset() {
        switchTo(2)

        assertEquals(PushChoice.Unset, repository.pushChoiceForSignedIn())
    }
}
