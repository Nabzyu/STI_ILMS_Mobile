package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.FineSummary
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.ServiceCharge
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.ui.format.formatManilaDateTime
import com.example.stismartlib.ui.format.formatPeso
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** UIX-03: Fines read the server's summary and rows, and service charges, the way the web's StudentFinesPage does. */
class FinesParityTest {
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

    private fun finesReply(summary: String, items: String) =
        """{"success":true,"data":{$summary"items":$items}}"""

    private val twoItems = """[
        {"id":"a","fineId":1,"type":"overdue","typeLabel":"Overdue fine","title":"Test Book One","reason":"Late return",
         "assessed":100.0,"paid":40.0,"adjusted":10.0,"balance":50.0,"status":"Partially Paid","occurredAt":"2026-11-20T02:26:00.000Z"},
        {"id":"b","fineId":2,"type":"lost","title":"Test Book Two","reason":"Lost copy",
         "assessed":50.0,"paid":0.0,"adjusted":0.0,"balance":50.0,"status":"Unpaid","occurredAt":"2026-11-21T02:26:00.000Z"}
    ]"""

    private fun serve(finesBody: String, onRequest: (okhttp3.Request) -> Unit = {}) {
        ApiClient.apiOverride = routedLibraryApi(onRequest = onRequest) { request ->
            when (request.url.encodedPath) {
                "/api/v1/fines/me" -> 200 to finesBody
                "/api/v1/fines/receipts" -> 200 to """{"success":true,"data":[]}"""
                else -> 404 to """{"success":false}"""
            }
        }
    }

    @Test
    fun summaryComesFromTheServer() {
        serve(
            finesReply(
                """"summary":{"assessed":150.0,"outstanding":100.0,"collected":40.0,"waived":10.0},""",
                twoItems,
            ),
        )

        runBlocking { repository.loadFines() }

        assertEquals(FineSummary(assessed = 150.0, outstanding = 100.0, collected = 40.0), repository.fineSummary)
    }

    @Test
    fun missingSummaryFallsBackToRowSums() {
        serve(finesReply("", twoItems))

        runBlocking { repository.loadFines() }

        assertEquals(FineSummary(assessed = 150.0, outstanding = 100.0, collected = 40.0), repository.fineSummary)
    }

    @Test
    fun rowsKeepTheWebFields() {
        serve(finesReply("", twoItems))

        runBlocking { repository.loadFines() }

        val first = repository.fines.first()
        assertEquals("Overdue fine", first.typeLabel)
        assertEquals(10.0, first.adjusted, 0.0)
        assertEquals("Partially Paid", first.statusLabel)
        assertEquals("2026-11-20T02:26:00.000Z", first.occurredAt)
        assertEquals(50.0, first.balance, 0.0)
        // No typeLabel from the server: the raw type stands in.
        assertEquals("lost", repository.fines[1].typeLabel)
    }

    @Test
    fun asksForAHundredRows() {
        val queries = ConcurrentLinkedQueue<String>()
        serve(finesReply("", "[]")) { request ->
            if (request.url.encodedPath == "/api/v1/fines/me") queries.add(request.url.query.orEmpty())
        }

        runBlocking { repository.loadFines() }

        assertTrue(queries.toString(), queries.any { "limit=100" in it })
    }

    @Test
    fun lateFinesReplyIsDropped() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        ApiClient.apiOverride = routedLibraryApi { request ->
            if (request.url.encodedPath == "/api/v1/fines/me") {
                started.countDown()
                release.await(10, TimeUnit.SECONDS)
                200 to finesReply(""""summary":{"assessed":150.0,"outstanding":100.0,"collected":40.0},""", twoItems)
            } else {
                404 to """{"success":false}"""
            }
        }

        runBlocking {
            val load = launch(Dispatchers.Default) { runCatching { repository.loadFines() } }
            assertTrue("fines request never started", started.await(10, TimeUnit.SECONDS))
            repository.logout()
            release.countDown()
            load.join()
        }

        assertTrue(repository.fines.isEmpty())
        assertNull(repository.fineSummary)
    }

    @Test
    fun pesoMatchesTheWeb() {
        assertEquals("₱1,234.50", formatPeso(1234.5))
        assertEquals("₱0.00", formatPeso(0.0))
        assertEquals("-₱5.00", formatPeso(-5.0))
    }

    @Test
    fun manilaDateTime() {
        assertEquals("Nov 20, 2026, 10:26 AM", formatManilaDateTime("2026-11-20T02:26:00.000Z"))
        assertEquals("—", formatManilaDateTime(null))
        assertEquals("—", formatManilaDateTime(""))
        assertEquals("soon", formatManilaDateTime("soon"))
    }

    private val chargesJson = """{"success":true,"data":[{"chargeId":7,"description":"ID lace replacement","assessed":50.0,"paid":20.0,"balance":30.0,"status":"Partially Paid","userName":"Test Student","schoolId":"TEST0001"}],"meta":{"pagination":{"total":1}}}"""

    @Test
    fun chargesMapFromTheServer() {
        val queries = ConcurrentLinkedQueue<String>()
        ApiClient.apiOverride = routedLibraryApi(onRequest = { request ->
            if (request.url.encodedPath == "/api/v1/user/service-charges") queries.add(request.url.query.orEmpty())
        }) { request ->
            if (request.url.encodedPath == "/api/v1/user/service-charges") 200 to chargesJson else 404 to """{"success":false}"""
        }

        runBlocking { repository.loadServiceCharges() }

        assertEquals(
            listOf(ServiceCharge("7", "ID lace replacement", assessed = 50.0, paid = 20.0, balance = 30.0, status = "Partially Paid")),
            repository.serviceCharges.toList(),
        )
        assertTrue(queries.toString(), queries.any { "page=1" in it })
    }

    @Test
    fun chargesFailureSetsTheWebError() {
        // A reply of the wrong shape is neither an ApiException nor an IOException, so userFacingMessage falls back to the web's words.
        ApiClient.apiOverride = routedLibraryApi { 200 to """{"success":true,"data":{"rows":1}}""" }

        runCatching { runBlocking { repository.loadServiceCharges() } }

        assertTrue(repository.serviceCharges.isEmpty())
        assertEquals("Unable to load service charges.", repository.serviceChargesError)
    }

    @Test
    fun chargesServerErrorLeavesTheListEmptyWithAMessage() {
        ApiClient.apiOverride = routedLibraryApi { 500 to """{"success":false}""" }

        runCatching { runBlocking { repository.loadServiceCharges() } }

        assertTrue(repository.serviceCharges.isEmpty())
        assertTrue(repository.serviceChargesError?.isNotBlank() == true)
    }

    @Test
    fun lateChargesReplyIsDropped() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        ApiClient.apiOverride = routedLibraryApi { request ->
            if (request.url.encodedPath == "/api/v1/user/service-charges") {
                started.countDown()
                release.await(10, TimeUnit.SECONDS)
                200 to chargesJson
            } else {
                404 to """{"success":false}"""
            }
        }

        runBlocking {
            val load = launch(Dispatchers.Default) { runCatching { repository.loadServiceCharges() } }
            assertTrue("charges request never started", started.await(10, TimeUnit.SECONDS))
            repository.logout()
            release.countDown()
            load.join()
        }

        assertTrue(repository.serviceCharges.isEmpty())
    }
}
