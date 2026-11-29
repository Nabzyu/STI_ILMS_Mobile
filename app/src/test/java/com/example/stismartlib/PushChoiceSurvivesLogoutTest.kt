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
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue

private const val PHONE_PATH = "/api/v1/notifications/push/phone"
private const val ANYTHING_OK = """{"success":true,"data":{}}"""

/**
 * PSH-07 / PSH-09 (D-14): the one deliberate exception to LogoutClearsStateTest. Every Compose field is cleared at
 * sign-out, but the account's stored answer stays, so the same student gets push back and another one starts from the card.
 */
class PushChoiceSurvivesLogoutTest {
    private lateinit var store: FakeSessionStore
    private lateinit var choices: InMemoryPushChoices
    private lateinit var client: FakePushClient
    private lateinit var repository: LibraryRepository
    private val requests = ConcurrentLinkedQueue<Request>()

    @Before
    fun setUp() {
        requests.clear()
        store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        choices = InMemoryPushChoices()
        client = FakePushClient()
        // The server answers everything, so the sign-out calls and the loads never reach production.
        ApiClient.apiOverride = routedLibraryApi(onRequest = { requests.add(it) }, reply = { 200 to ANYTHING_OK })
        repository = LibraryRepository(store, clock = { 0L }, pushClient = client, pushChoices = choices, pushDebugAvailable = true)
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun signOut() {
        repository.logout()?.let { runBlocking { it.join() } }
    }

    private fun signInAs(accountId: Int) {
        store.save("token-$accountId", accountId, "TEST000$accountId", "Test $accountId", "Student")
        repository.session = LibrarySession(isAuthenticated = true, accountId = accountId, schoolId = "TEST000$accountId")
    }

    /** The dashboard refresh after sign-in; the loads may fail against the stub, only the push part matters here. */
    private fun refresh() {
        runCatching { runBlocking { repository.refreshStudentData() } }
        runBlocking { repository.pushCheck?.join() }
    }

    private fun puts() = requests.filter { it.method == "PUT" && it.url.encodedPath == PHONE_PATH }

    @Test
    fun logoutClearsEveryFieldButKeepsTheStoredYes() {
        runBlocking { repository.enablePhonePush() }

        signOut()

        assertEquals(PushChoice.Unset, repository.phonePushChoice)
        assertEquals(PushAvailability.Unknown, repository.pushAvailability)
        assertNull(repository.phonePushError)
        assertEquals(PushChoice.Yes, choices.get(1))
        assertEquals(PushChoice.Unset, choices.get(2))
    }

    @Test
    fun theSameStudentSigningInAgainRegistersAgainWithoutTheCard() {
        runBlocking { repository.enablePhonePush() }
        signOut()
        requests.clear()
        val registersBefore = client.registerCalls

        signInAs(1)
        refresh()

        assertEquals(registersBefore + 1, client.registerCalls)
        assertEquals(1, puts().size)
        assertFalse(repository.showPushOptInCard)
        assertEquals(PushChoice.Yes, repository.phonePushChoice)
    }

    @Test
    fun aDifferentStudentOnTheSamePhoneStartsFromTheCard() {
        runBlocking { repository.enablePhonePush() }
        signOut()
        requests.clear()
        val registersBefore = client.registerCalls

        signInAs(2)
        refresh()

        assertEquals(registersBefore, client.registerCalls)
        assertTrue(puts().isEmpty())
        assertTrue(repository.showPushOptInCard)
    }

    @Test
    fun aStoredNoSendsNothingOnRefresh() {
        choices.set(1, PushChoice.No)

        refresh()

        assertEquals(0, client.registerCalls)
        assertTrue(puts().isEmpty())
        assertFalse(repository.showPushOptInCard)
    }

    @Test
    fun anUnsetChoiceSendsNothingOnRefreshAndShowsTheCard() {
        refresh()

        assertEquals(0, client.registerCalls)
        assertTrue(puts().isEmpty())
        assertTrue(repository.showPushOptInCard)
    }
}
