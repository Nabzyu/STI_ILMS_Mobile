package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

/** D-22: a push while the app is open reloads the list; a failed reload must not escape the FCM callback. */
class PushBackgroundRefreshTest {
    private lateinit var repository: LibraryRepository
    private val paths = ConcurrentLinkedQueue<String>()
    private val sessionEnded = AtomicBoolean(false)

    @Before
    fun setUp() {
        val store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        paths.clear()
        sessionEnded.set(false)
        ApiClient.onSessionEnded = { sessionEnded.set(true) }
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun route(reply: (Request) -> Pair<Int, String>) {
        ApiClient.apiOverride = routedLibraryApi(onRequest = { paths.add(it.url.encodedPath) }, reply = reply)
    }

    @Test
    fun refreshSendsOneNotificationsRequest() {
        route { 200 to """{"success":true,"data":{"items":[{"notificationId":3,"title":"Reservation ready"}]}}""" }

        runBlocking { repository.refreshNotificationsInBackground().join() }

        assertEquals(listOf("/api/v1/notifications"), paths.toList())
        assertEquals(1, repository.notifications.size)
    }

    @Test
    fun aServerErrorThrowsNothingAndEndsNoSession() {
        route { 500 to "" }

        val job = repository.refreshNotificationsInBackground()
        runBlocking { job.join() }

        // join() returns even for a failed job; a failed job reports isCancelled.
        assertFalse("the failure escaped the background job", job.isCancelled)
        assertFalse(sessionEnded.get())
    }

    @Test
    fun aNetworkFailureThrowsNothingAndEndsNoSession() {
        ApiClient.apiOverride = routedLibraryApi(reply = { throw IOException("offline") })

        val job = repository.refreshNotificationsInBackground()
        runBlocking { job.join() }

        // join() returns even for a failed job; a failed job reports isCancelled.
        assertFalse("the failure escaped the background job", job.isCancelled)
        assertFalse(sessionEnded.get())
    }
}
