package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.nextPollDelayMs
import com.example.stismartlib.data.pollForever
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** VER-03 / D-06: the poll cadence follows the web's useLiveQuery, polls stop when signed out, and a late reply never lands. */
class LiveRefreshTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    @Before
    fun setUp() {
        store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    /** A pause that records [limit] delays, then throws on the next call. */
    private class StopAfter(private val limit: Int) {
        val delays = mutableListOf<Long>()
        suspend fun pause(ms: Long) {
            if (delays.size >= limit) throw CancellationException("stop")
            delays += ms
        }
    }

    @Test
    fun delaysFollowTheWeb() {
        assertEquals(30_000L, nextPollDelayMs(0, 30_000L))
        assertEquals(
            listOf(2_000L, 4_000L, 8_000L, 16_000L, 30_000L, 30_000L),
            (1..6).map { nextPollDelayMs(it, 30_000L) },
        )
        assertEquals(5_000L, nextPollDelayMs(0, 5_000L))
    }

    @Test
    fun successKeepsTheInterval() = runBlocking {
        val pauses = StopAfter(3)
        var loads = 0
        try {
            pollForever(30_000L, load = { loads++ }, pause = pauses::pause)
        } catch (_: CancellationException) {
        }
        assertEquals(listOf(30_000L, 30_000L, 30_000L), pauses.delays)
        assertEquals(4, loads)
    }

    @Test
    fun failuresBackOffThenRecover() = runBlocking {
        val pauses = StopAfter(3)
        var calls = 0
        try {
            pollForever(30_000L, load = { if (++calls <= 2) throw IOException("offline") }, pause = pauses::pause)
        } catch (_: CancellationException) {
        }
        assertEquals(listOf(2_000L, 4_000L, 30_000L), pauses.delays)
    }

    @Test
    fun cancellationStopsTheLoop() = runBlocking {
        val pauses = StopAfter(0)
        var thrown: Throwable? = null
        try {
            pollForever(30_000L, load = { throw CancellationException("left screen") }, pause = pauses::pause)
        } catch (e: CancellationException) {
            thrown = e
        }
        assertTrue(thrown is CancellationException)
        assertTrue("no pause after a cancellation", pauses.delays.isEmpty())
    }

    @Test
    fun disabledPollNeverLoads() = runBlocking {
        val pauses = StopAfter(0)
        var loads = 0
        pollForever(30_000L, load = { loads++ }, pause = pauses::pause, enabled = false)
        assertEquals(0, loads)
        assertTrue("no pause when disabled", pauses.delays.isEmpty())
    }

    @Test
    fun aScheduleReplyAfterSignOutIsDropped() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        ApiClient.apiOverride = routedLibraryApi { request ->
            if (request.url.encodedPath == "/api/v1/notifications/schedule") {
                started.countDown()
                release.await(10, TimeUnit.SECONDS)
                200 to """{"success":true,"data":{"timezone":"Asia/Manila","weekly":[{"dayOfWeek":1,"isOpen":true,"opensAt":"08:00:00","closesAt":"17:00:00"}],"upcomingClosures":[]}}"""
            } else {
                404 to ""
            }
        }

        runBlocking {
            val load = launch(Dispatchers.Default) { runCatching { repository.loadLibrarySchedule() } }
            assertTrue("schedule request never started", started.await(10, TimeUnit.SECONDS))
            repository.logout()
            release.countDown()
            load.join()
        }

        assertNull(repository.librarySchedule)
    }
}
