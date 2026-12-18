package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.PushAvailability
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.push.InMemoryPushChoices
import com.example.stismartlib.push.PushChoice
import com.example.stismartlib.support.FakePushClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val STATUS_PATH = "/api/v1/notifications/push/phone"
private const val LOGOUT_PATH = "/api/v1/auth/device/logout"
private const val WAIT_MS = 5_000L
private const val AVAILABLE = """{"success":true,"data":{"available":true}}"""

/** PSH-03: the card and the switch show only when the server says push is available; every other answer hides them quietly. */
class PushAvailabilityTest {
    private lateinit var repository: LibraryRepository
    private lateinit var choices: InMemoryPushChoices
    private val requests = ConcurrentLinkedQueue<Request>()
    private val ended = ConcurrentLinkedQueue<String>()

    private fun signIn(client: FakePushClient = FakePushClient(), debugAvailable: Boolean = false) {
        val store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        choices = InMemoryPushChoices()
        repository = LibraryRepository(
            store,
            clock = { 0L },
            pushClient = client,
            pushChoices = choices,
            pushDebugAvailable = debugAvailable,
        )
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        ApiClient.onSessionEnded = { code ->
            ended.add(code)
            repository.onServerSessionEnded(code)
        }
    }

    /** Replaces the stub server; the sign-out revoke is always answered so logout() never reaches production. */
    private fun serverReplies(reply: (Request) -> Pair<Int, String>) {
        ApiClient.apiOverride = routedLibraryApi(
            onRequest = { requests.add(it) },
            reply = { if (it.url.encodedPath == LOGOUT_PATH) 200 to """{"success":true,"data":{}}""" else reply(it) },
        )
    }

    private fun statusRequests() = requests.filter { it.url.encodedPath == STATUS_PATH }

    private fun assertHiddenAndSessionIntact() {
        assertEquals(PushAvailability.Hidden, repository.pushAvailability)
        assertFalse(repository.showPushOptInCard)
        assertFalse(repository.showPhoneSwitch)
        assertTrue("the session must not end", ended.isEmpty())
        assertTrue(repository.session.isAuthenticated)
    }

    @Before
    fun setUp() {
        requests.clear()
        ended.clear()
        serverReplies { 200 to AVAILABLE }
        signIn()
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    @Test
    fun anAvailableServerShowsTheCardAndTheSwitchForAnUndecidedStudent() {
        runBlocking { repository.push.refresh() }

        assertEquals(PushAvailability.Available, repository.pushAvailability)
        assertTrue(repository.showPushOptInCard)
        assertTrue(repository.showPhoneSwitch)
        assertEquals(1, statusRequests().size)
        assertEquals("GET", statusRequests().single().method)
    }

    @Test
    fun todaysProductionRouteNotFoundHidesEverythingAndKeepsTheSession() {
        serverReplies { 404 to """{"message":"Route not found."}""" }

        runBlocking { repository.push.refresh() }

        assertHiddenAndSessionIntact()
    }

    @Test
    fun aDisabledServerHidesEverythingAndKeepsTheSession() {
        serverReplies { 404 to """{"success":false,"code":"PHONE_PUSH_DISABLED","message":"Phone push is off."}""" }

        runBlocking { repository.push.refresh() }

        assertHiddenAndSessionIntact()
    }

    @Test
    fun anUnavailableServerHidesEverythingAndKeepsTheSession() {
        serverReplies { 503 to """{"success":false,"code":"PUSH_UNAVAILABLE","message":"Not ready."}""" }

        runBlocking { repository.push.refresh() }

        assertHiddenAndSessionIntact()
    }

    @Test
    fun beingOfflineHidesEverythingAndKeepsTheSession() {
        serverReplies { throw IOException("offline") }

        runBlocking { repository.push.refresh() }

        assertHiddenAndSessionIntact()
    }

    @Test
    fun aReplyWithoutAvailableTrueHidesEverything() {
        serverReplies { 200 to """{"success":true,"data":{"available":false}}""" }

        runBlocking { repository.push.refresh() }

        assertHiddenAndSessionIntact()
    }

    @Test
    fun aPhoneWithoutPlayServicesHidesEverythingWithoutAskingTheServer() {
        signIn(FakePushClient(supported = false))

        runBlocking { repository.push.refresh() }

        assertHiddenAndSessionIntact()
        assertTrue(statusRequests().isEmpty())
    }

    @Test
    fun theDebugSwitchShowsTheCardWithoutAskingTheServer() {
        signIn(debugAvailable = true)

        runBlocking { repository.push.refresh() }

        assertEquals(PushAvailability.Available, repository.pushAvailability)
        assertTrue(repository.showPushOptInCard)
        assertTrue(statusRequests().isEmpty())
    }

    @Test
    fun aStoredAnswerKeepsTheCardHiddenButTheSwitchShown() {
        choices.set(1, PushChoice.No)

        runBlocking { repository.push.refresh() }

        assertEquals(PushChoice.No, repository.phonePushChoice)
        assertFalse(repository.showPushOptInCard)
        assertTrue(repository.showPhoneSwitch)
    }

    @Test
    fun decliningStoresNoForTheAccountAndHidesTheCardWithoutAServerCall() {
        runBlocking { repository.push.refresh() }
        requests.clear()

        repository.declinePhonePush()

        assertEquals(PushChoice.No, choices.get(1))
        assertFalse(repository.showPushOptInCard)
        assertTrue(requests.isEmpty())
    }

    @Test
    fun aReplyThatLandsAfterSignOutLeavesAvailabilityUnknown() {
        val sent = CompletableDeferred<Unit>()
        val release = CountDownLatch(1)
        serverReplies {
            sent.complete(Unit)
            release.await(WAIT_MS, TimeUnit.MILLISECONDS)
            200 to AVAILABLE
        }

        runBlocking {
            withTimeout(WAIT_MS) {
                val running = async { repository.push.refresh() }
                sent.await()
                repository.logout()?.join()
                release.countDown()
                running.await()
            }
        }

        assertEquals(PushAvailability.Unknown, repository.pushAvailability)
        assertFalse(repository.showPushOptInCard)
    }

    @Test
    fun aFailingStatusCallDoesNotCountAsARefreshFailure() {
        // Everything but the books list is "not deployed" (404 is not counted); only the push call answers 503.
        serverReplies { request ->
            when (request.url.encodedPath) {
                STATUS_PATH -> 503 to """{"success":false,"code":"PUSH_UNAVAILABLE"}"""
                "/api/v1/catalog/books" -> 200 to """{"success":true,"data":[]}"""
                else -> 404 to """{"success":false,"code":"NOT_FOUND","message":"Route not found"}"""
            }
        }

        runBlocking {
            repository.refreshStudentData()
            repository.pushCheck?.join()
        }

        assertEquals(0, repository.lastRefreshFailures)
        assertEquals(1, statusRequests().size)
        assertEquals(PushAvailability.Hidden, repository.pushAvailability)
    }
}
