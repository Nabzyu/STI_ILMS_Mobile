package com.example.stismartlib

import androidx.compose.runtime.snapshots.Snapshot
import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.payLaterNoticeVisible
import com.example.stismartlib.data.printPayEligible
import com.example.stismartlib.data.printReviewHeading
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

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
    fun refreshPrintHistorySyncsBeforeLoading() = runBlocking {
        repository.refreshPrintHistory()

        assertEquals(
            listOf("POST /api/v1/user/payments/sync", "GET /api/v1/printing/requests"),
            requests.toList(),
        )
    }

    @Test
    fun refreshPrintHistoryStillLoadsWhenSyncIsRateLimited() = runBlocking {
        override = { request ->
            if (request.url.encodedPath.endsWith("/payments/sync")) {
                429 to """{"success":false,"code":"PAYMENT_RATE_LIMIT","message":"Slow down."}"""
            } else {
                null
            }
        }
        repository.refreshPrintHistory()

        assertEquals("GET /api/v1/printing/requests", requests.last())
    }

    @Test
    fun refreshPrintHistoryMakesNoRequestsSignedOut() = runBlocking {
        repository.session = LibrarySession(isAuthenticated = false)
        repository.refreshPrintHistory()
        assertTrue(requests.isEmpty())
    }

    @Test
    fun fullRowParsesEveryPaymentField() = runBlocking {
        override = { request ->
            if (request.url.encodedPath == "/api/v1/printing/requests") {
                200 to """{"success":true,"data":[{
                    "request_id":42,"file_name":"a.pdf","number_of_copies":2,"print_type":"Colored","paper_size":"A4",
                    "page_count":3,"calculated_cost":"12.50","payment_status":"Partially Paid","job_status":"Printing",
                    "created_at":"2026-12-01T01:00:00.000Z","row_version":5,"service_kind":"Print","output_mode":"Color",
                    "pricing_review_state":"Awaiting confirmation","amount_paid":"5.00","balance":"7.50",
                    "preferred_payment_method":"Cash","localPaymentId":"11111111-2222-3333-4444-555555555555",
                    "deferred_version":9,"deferred_reason":"Waiting on allowance",
                    "agreed_payment_date":"2026-12-15T00:00:00.000Z","deferred_approved_at":"2026-12-02T00:00:00.000Z",
                    "deferred_acknowledged_at":null,"deferred_revoked_at":"","pay_later_accepted":null,
                    "print_receipt_id":8,"receipt_number":"PR-8","documents_expired_at":"2027-01-01T00:00:00.000Z",
                    "pricing_snapshot":{"monoPages":1,"colorPages":2,"images":[2],"pageCount":3,"coloredPages":[2,3],
                        "baseCentavos":1000,"imageCentavos":250,"totalCentavos":1250,"monoRate":"200","colorRate":"400","copies":2},
                    "page_findings":[{"page":2,"hasImage":true,"hasColor":true},{"hasImage":true}]
                }]}"""
            } else {
                null
            }
        }
        repository.loadPrintHistory()

        val parsed = repository.printHistory.single()
        assertEquals(5, parsed.rowVersion)
        assertEquals(5.0, parsed.amountPaid, 0.0)
        assertEquals(7.5, parsed.balance!!, 0.0)
        assertEquals("Cash", parsed.preferredPaymentMethod)
        assertEquals("11111111-2222-3333-4444-555555555555", parsed.localPaymentId)
        assertEquals(9, parsed.deferredVersion)
        assertEquals("2026-12-15T00:00:00.000Z", parsed.agreedPaymentDate)
        assertNull(parsed.deferredAcknowledgedAt)
        assertNull(parsed.deferredRevokedAt)
        assertFalse(parsed.payLaterAccepted)
        assertEquals(8, parsed.printReceiptId)
        assertEquals("PR-8", parsed.receiptNumber)
        assertEquals("Awaiting confirmation", parsed.pricingReviewState)
        assertEquals(1250L, parsed.pricingSnapshot!!.totalCentavos)
        assertEquals(400L, parsed.pricingSnapshot!!.colorRateCentavos)
        assertEquals(listOf(2), parsed.pageFindings.map { it.page })
        assertTrue(parsed.pageFindings.single().hasImage)
        assertFalse(parsed.pageFindings.single().hasGraphics)
    }

    @Test
    fun originalRowKeysMapToSafeDefaults() = runBlocking {
        override = { request ->
            if (request.url.encodedPath == "/api/v1/printing/requests") {
                200 to """{"success":true,"data":[{"request_id":7,"file_name":"b.pdf","number_of_copies":1,
                    "print_type":"Monochrome","paper_size":"A4","page_count":1,"calculated_cost":2,
                    "payment_status":"Unpaid","job_status":"Pending","created_at":"2026-12-01"}]}"""
            } else {
                null
            }
        }
        repository.loadPrintHistory()

        val parsed = repository.printHistory.single()
        assertNull(parsed.pricingReviewState)
        assertEquals("Online", parsed.preferredPaymentMethod)
        assertFalse(parsed.payLaterAccepted)
        assertTrue(parsed.pageFindings.isEmpty())
        assertNull(parsed.pricingSnapshot)
        assertTrue(printPayEligible(parsed))
        assertFalse(payLaterNoticeVisible(parsed))
        assertNull(printReviewHeading(parsed))
    }

    @Test
    fun signedOutWritesMakeNoRequests() = runBlocking {
        repository.session = LibrarySession(isAuthenticated = false)

        assertTrue(runCatching { repository.acceptPrintPrice(row()) }.exceptionOrNull() is ApiException)
        assertTrue(runCatching { repository.acknowledgePayLater(row()) }.exceptionOrNull() is ApiException)
        assertTrue(requests.isEmpty())
    }

    @Test
    fun loadPrintHistorySanitizesUnsafeDeferredReasonAndKeepsValidCopy() = runBlocking {
        override = { request ->
            if (request.url.encodedPath == "/api/v1/printing/requests") {
                200 to """{"success":true,"data":[
                    {"request_id":1,"file_name":"safe.pdf","number_of_copies":1,"print_type":"Monochrome","paper_size":"A4",
                     "page_count":1,"calculated_cost":2,"payment_status":"Unpaid","job_status":"Pending",
                     "created_at":"2026-12-01","deferred_reason":"  Waiting on allowance  "},
                    {"request_id":2,"file_name":"unsafe.pdf","number_of_copies":1,"print_type":"Monochrome","paper_size":"A4",
                     "page_count":1,"calculated_cost":2,"payment_status":"Unpaid","job_status":"Pending",
                     "created_at":"2026-12-01","deferred_reason":"SQL error <html>500</html> at com.example.Db"}
                ]}"""
            } else {
                null
            }
        }

        repository.loadPrintHistory()

        assertEquals("Waiting on allowance", repository.printHistory.first { it.id == "1" }.deferredReason)
        assertNull(repository.printHistory.first { it.id == "2" }.deferredReason)
    }

    @Test
    fun loadPrintHistoryReplacesListAtomicallyWithoutExposingEmptyState() = runBlocking {
        override = { request ->
            if (request.url.encodedPath == "/api/v1/printing/requests") {
                200 to """{"success":true,"data":[{"request_id":42,"file_name":"a.pdf","number_of_copies":1,
                    "print_type":"Monochrome","paper_size":"A4","page_count":1,"calculated_cost":2,
                    "payment_status":"Unpaid","job_status":"Pending","created_at":"2026-12-01"}]}"""
            } else {
                null
            }
        }
        repository.loadPrintHistory()
        assertEquals(listOf("42"), repository.printHistory.map { it.id })

        val observedEmpty = AtomicBoolean(false)
        val running = AtomicBoolean(true)
        val observerHandle = Snapshot.registerApplyObserver { applied, _ ->
            if (repository.printHistory in applied && repository.printHistory.isEmpty()) {
                observedEmpty.set(true)
            }
        }
        val reader = Thread {
            while (running.get()) {
                if (repository.printHistory.isEmpty()) observedEmpty.set(true)
            }
        }
        reader.start()
        try {
            repeat(30) {
                repository.loadPrintHistory()
            }
        } finally {
            running.set(false)
            reader.join(5_000)
            observerHandle.dispose()
        }

        assertFalse("Concurrent reader or snapshot observer saw an empty printHistory list during refresh", observedEmpty.get())
        assertEquals(listOf("42"), repository.printHistory.map { it.id })
    }
}
