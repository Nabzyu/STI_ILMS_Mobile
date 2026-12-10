package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.PrintRequest
import com.example.stismartlib.data.models.PrintStatus
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue

/** PRT-01, PRT-02: print payment writes and history refresh against [routedLibraryApi], zero production calls. */
class PrintingPaymentContractTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    private val requests = ConcurrentLinkedQueue<String>()
    private val postBodies = ConcurrentLinkedQueue<Pair<String, String>>()

    @Volatile
    private var override: (Request) -> Pair<Int, String>? = { null }

    @Before
    fun setUp() {
        store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        ApiClient.onSessionEnded = { code -> repository.onServerSessionEnded(code) }
        requests.clear()
        postBodies.clear()
        override = { null }
        ApiClient.apiOverride = routedLibraryApi(onRequest = ::record, reply = ::reply)
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun record(request: Request) {
        requests.add("${request.method} ${request.url.encodedPath}")
        if (request.method == "POST") {
            postBodies.add(request.url.encodedPath to Buffer().also { request.body?.writeTo(it) }.readUtf8())
        }
    }

    private fun reply(request: Request): Pair<Int, String> = override(request) ?: when (request.url.encodedPath) {
        "/api/v1/printing/requests/42/accept-price",
        "/api/v1/printing/requests/42/pay-later/acknowledge" -> 200 to """{"success":true,"data":{}}"""
        "/api/v1/user/payments/sync" -> 200 to """{"success":true,"data":{"checked":0,"failed":0}}"""
        "/api/v1/printing/requests" -> 200 to """{"success":true,"data":[]}"""
        else -> 404 to """{"success":false,"message":"Not found"}"""
    }

    private fun row(
        id: String = "42",
        totalCost: Double = 12.5,
        rowVersion: Int? = 3,
        deferredVersion: Int? = 7,
    ) = PrintRequest(
        id = id, fileName = "a.pdf", copies = 1, printType = "Monochrome", isColored = false, note = "A4",
        totalCost = totalCost, amountPaid = 0.0, status = PrintStatus.PENDING, dateSubmitted = "2026-12-01",
        paymentStatus = "Unpaid", rowVersion = rowVersion, deferredVersion = deferredVersion,
    )

    private fun onlyPostBody(path: String) = JsonParser.parseString(postBodies.single { it.first == path }.second).asJsonObject

    @Test
    fun acceptPriceSendsExactBodyThenReloadsHistory() = runBlocking {
        repository.acceptPrintPrice(row())

        val body = onlyPostBody("/api/v1/printing/requests/42/accept-price")
        assertEquals(setOf("version", "amount"), body.keySet())
        assertTrue(body["version"].asJsonPrimitive.isNumber)
        assertEquals(3, body["version"].asInt)
        assertTrue(body["amount"].asJsonPrimitive.isString)
        assertEquals("12.50", body["amount"].asString)
        assertEquals(
            listOf("POST /api/v1/printing/requests/42/accept-price", "GET /api/v1/printing/requests"),
            requests.toList(),
        )
    }

    @Test
    fun acceptPriceRejectedByServerStillReloadsHistory() = runBlocking {
        override = { request ->
            if (request.url.encodedPath.endsWith("/accept-price")) {
                409 to """{"success":false,"code":"PRINT_REVIEW_REQUIRED","message":"Review required."}"""
            } else {
                null
            }
        }
        try {
            repository.acceptPrintPrice(row())
            fail("expected ApiException")
        } catch (error: ApiException) {
            assertEquals("PRINT_REVIEW_REQUIRED", error.code)
        }
        assertEquals("GET /api/v1/printing/requests", requests.last())
    }

    @Test
    fun acknowledgeSendsVersionAndBooleanAcceptedThenReloads() = runBlocking {
        repository.acknowledgePayLater(row())

        val body = onlyPostBody("/api/v1/printing/requests/42/pay-later/acknowledge")
        assertEquals(setOf("version", "accepted"), body.keySet())
        assertTrue(body["version"].asJsonPrimitive.isNumber)
        assertEquals(7, body["version"].asInt)
        assertTrue(body["accepted"].asJsonPrimitive.isBoolean)
        assertTrue(body["accepted"].asBoolean)
        assertEquals("GET /api/v1/printing/requests", requests.last())
    }

    @Test
    fun writesWithoutIdOrVersionFailBeforeAnyRequest() = runBlocking {
        val failures = listOf(
            runCatching { repository.acceptPrintPrice(row(id = "abc")) },
            runCatching { repository.acknowledgePayLater(row(id = "abc")) },
            runCatching { repository.acceptPrintPrice(row(rowVersion = null)) },
            runCatching { repository.acknowledgePayLater(row(deferredVersion = null)) },
        ).map { it.exceptionOrNull() }

        assertTrue(failures.all { it is ApiException })
        assertTrue(requests.isEmpty())
    }

    @Test
    fun signedOutWritesMakeNoRequests() = runBlocking {
        repository.session = LibrarySession(isAuthenticated = false)

        assertTrue(runCatching { repository.acceptPrintPrice(row()) }.exceptionOrNull() is ApiException)
        assertTrue(runCatching { repository.acknowledgePayLater(row()) }.exceptionOrNull() is ApiException)
        assertTrue(requests.isEmpty())
    }
}
