package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.ReceiptPdfTarget
import com.example.stismartlib.data.canStartNewPayment
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentRecord
import com.example.stismartlib.data.models.PaymentTargetKey
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.ui.dashboard.payments.reloadPaymentOptionsSafely
import com.example.stismartlib.ui.feedback.userFacingMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * PAY-01, PAY-02, PAY-03, PAY-05, PAY-07: Offline contract tests for [PaymentRepository],
 * [LibraryRepository] payment facade + 5-list reload fan-out, [DashboardListsRepository] mappers/PDFs,
 * and [userFacingMessage] payment error codes against [routedLibraryApi] with zero real network calls.
 */
class PaymentRepositoryContractTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    private val requests = ConcurrentLinkedQueue<String>()
    private val postBodies = ConcurrentLinkedQueue<Pair<String, String>>()

    @Volatile
    private var override: (Request) -> Pair<Int, String>? = { null }

    private val samplePaymentId = "11111111-2222-3333-4444-555555555555"
    private val sampleQuoteId = "22222222-3333-4444-5555-666666666666"
    private val serverError = 500 to """{"success":false,"code":"SERVER_ERROR","message":"Try again."}"""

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
        val query = request.url.encodedQuery?.let { "?$it" }.orEmpty()
        requests.add("${request.method} ${request.url.encodedPath}$query")
        if (request.method == "POST") {
            val body = Buffer().also { request.body?.writeTo(it) }.readUtf8()
            postBodies.add(request.url.encodedPath to body)
        }
    }

    private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""
    private fun accepted(data: String) = 202 to """{"success":true,"data":$data}"""

    private fun paymentJson(
        paymentId: String = samplePaymentId,
        kind: String = "Fine",
        targetId: Int = 12,
        state: String = "Active",
        principalCentavos: Long = 10_000L,
        feeCentavos: Long = 250L,
        totalCentavos: Long = 10_250L,
        remainingCentavos: Long = 0L,
        checkoutUrl: String? = "https://dev.xen.to/pay/abc123",
        cancellationPending: Boolean = false,
        practiceCheckout: Boolean = false,
        receiptId: Long? = null,
    ): String {
        val urlPart = checkoutUrl?.let { """"$it"""" } ?: "null"
        val receiptPart = receiptId?.toString() ?: "null"
        return """
            {
              "paymentId": "$paymentId",
              "kind": "$kind",
              "targetId": $targetId,
              "principalCentavos": $principalCentavos,
              "feeCentavos": $feeCentavos,
              "totalCentavos": $totalCentavos,
              "remainingCentavos": $remainingCentavos,
              "channelCode": "GCASH",
              "state": "$state",
              "isSample": true,
              "localPreview": false,
              "practiceCheckout": $practiceCheckout,
              "demoWallet": false,
              "checkoutUrl": $urlPart,
              "cancellationPending": $cancellationPending,
              "receiptId": $receiptPart
            }
        """.trimIndent()
    }

    private fun optionsJson(
        demoWalletEnabled: Boolean = false,
        balanceCentavos: Long = 10_000L,
        activeJson: String = "null",
    ): String = """
        {
          "enabled": true,
          "isSample": true,
          "localPreview": false,
          "demoWalletEnabled": $demoWalletEnabled,
          "paymentAllowed": true,
          "balanceCentavos": $balanceCentavos,
          "methods": [
            {"channelCode": "GCASH", "displayName": "GCash", "minTotalCentavos": 100, "maxTotalCentavos": 1000000}
          ],
          "active": $activeJson
        }
    """.trimIndent()

    private fun reply(request: Request): Pair<Int, String> = override(request) ?: when (request.url.encodedPath) {
        "/api/v1/user/payments/options" -> ok(optionsJson())
        "/api/v1/user/payments/sync" -> ok("""{"checked":1,"failed":0}""")
        "/api/v1/user/payments/quote" -> ok(paymentJson(paymentId = sampleQuoteId, state = "Quoted", checkoutUrl = null))
        "/api/v1/user/payments/checkout" -> accepted(paymentJson(paymentId = samplePaymentId, state = "Active"))
        "/api/v1/user/payments/$samplePaymentId/check" -> ok(paymentJson(paymentId = samplePaymentId, state = "Active"))
        "/api/v1/user/payments/$samplePaymentId" -> ok(paymentJson(paymentId = samplePaymentId, state = "Active"))
        "/api/v1/user/payments/$samplePaymentId/resume" -> accepted(paymentJson(paymentId = samplePaymentId, state = "Active"))
        "/api/v1/user/payments/$samplePaymentId/cancel" -> ok(
            paymentJson(paymentId = samplePaymentId, state = "Active", cancellationPending = true, checkoutUrl = null),
        )
        "/api/v1/fines/me" -> ok("""{"items":[]}""")
        "/api/v1/fines/receipts" -> ok("[]")
        "/api/v1/user/service-charges" -> ok("[]")
        "/api/v1/clearance/me" -> ok("""{"status":"Cleared"}""")
        "/api/v1/printing/requests" -> ok("[]")
        "/api/v1/borrow/cart-state" -> ok("""{"outstandingBalance":0}""")
        "/api/v1/fines/receipts/77.pdf" -> 200 to "%PDF-fine-77"
        "/api/v1/user/service-charges/receipts/42/pdf" -> 200 to "%PDF-service-42"
        "/api/v1/printing/receipts/88/pdf" -> 200 to "%PDF-print-88"
        "/api/v1/user/payments/$samplePaymentId/record/pdf" -> 200 to "%PDF-record"
        else -> 404 to """{"success":false,"message":"Not found"}"""
    }

    @Test
    fun unauthenticatedSessionShortCircuitsOptionsAndSyncWithZeroRequests() = runBlocking {
        repository.session = LibrarySession(isAuthenticated = false)

        repository.syncPayments()
        repository.loadPaymentOptions(PaymentKind.Fine, 12)

        assertTrue("Expected zero network requests when signed out: $requests", requests.isEmpty())
        assertTrue(repository.paymentOptionsByTarget.isEmpty())

        // Also short-circuit non-positive targetId when signed in
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        repository.loadPaymentOptions(PaymentKind.Fine, 0)
        repository.loadPaymentOptions(PaymentKind.Other, -3)
        assertTrue("Expected zero network requests for targetId <= 0: $requests", requests.isEmpty())
    }

    @Test
    fun loadPaymentOptionsPopulatesMapAndHandlesParallelFetchesAndPreservesOptionsOnError() = runBlocking {
        val targets = listOf(
            PaymentKind.Fine to 12,
            PaymentKind.Fine to 13,
            PaymentKind.LostBook to 14,
            PaymentKind.Other to 15,
        )

        coroutineScope {
            targets.map { (kind, id) ->
                async(Dispatchers.Default) { repository.loadPaymentOptions(kind, id) }
            }.awaitAll()
        }

        assertEquals(4, repository.paymentOptionsByTarget.size)
        for ((kind, id) in targets) {
            val state = repository.paymentOptionsByTarget[PaymentTargetKey(kind, id)]
            assertNotNull("Missing options for $kind:$id", state)
            assertFalse(state!!.loading)
            assertNull(state.error)
            assertEquals(true, state.options?.enabled)
            assertEquals(10_000L, state.options?.balanceCentavos)
            assertEquals("GCASH", state.options?.methods?.single()?.channelCode)
        }
        assertTrue(requests.any { it == "GET /api/v1/user/payments/options?kind=Fine&targetId=12" })

        // Subsequent failure on Fine:12 records user-facing error while preserving previously loaded options
        override = { request ->
            if (request.url.encodedPath == "/api/v1/user/payments/options") {
                503 to """{"success":false,"code":"ONLINE_PAYMENTS_UNAVAILABLE","message":"raw"}"""
            } else {
                null
            }
        }
        try {
            repository.loadPaymentOptions(PaymentKind.Fine, 12)
            fail("Expected ApiException on 503")
        } catch (_: ApiException) {
            // expected
        }
        val preserved = repository.paymentOptionsByTarget[PaymentTargetKey(PaymentKind.Fine, 12)]!!
        assertFalse(preserved.loading)
        assertEquals("Online payments are currently unavailable. You can pay at the library.", preserved.error)
        assertNotNull("Previously loaded options must not flicker away on refresh error", preserved.options)
    }

    @Test
    fun quotePaymentOmitsAmountForFullBalanceAndSendsExactAmountForPartial() = runBlocking {
        val full = repository.quotePayment(PaymentKind.Fine, 12)
        val partial = repository.quotePayment(PaymentKind.Other, 19, amount = "40.50")

        assertEquals(sampleQuoteId, full.paymentId)
        assertEquals("Quoted", partial.state)

        val quoteBodies = postBodies.filter { it.first == "/api/v1/user/payments/quote" }.map { it.second }
        assertEquals(2, quoteBodies.size)
        assertFalse("Full-balance quote must omit amount key: ${quoteBodies[0]}", quoteBodies[0].contains("amount"))
        assertEquals("""{"kind":"Fine","targetId":12,"channelCode":"GCASH"}""", quoteBodies[0])
        assertEquals("""{"kind":"Other","targetId":19,"channelCode":"GCASH","amount":"40.50"}""", quoteBodies[1])

        // Non-positive targetId sends nothing
        val beforeCount = requests.size
        try {
            repository.quotePayment(PaymentKind.Fine, 0)
            fail("Expected ApiException for targetId <= 0")
        } catch (error: ApiException) {
            assertEquals("PAYMENT_TARGET_NOT_FOUND", error.code)
        }
        assertEquals(beforeCount, requests.size)
    }

    @Test
    fun checkoutSendsExactKeysReusesRequestKeyAndWorksWhenDemoWalletEnabled() = runBlocking {
        override = { request ->
            if (request.url.encodedPath == "/api/v1/user/payments/options") {
                ok(optionsJson(demoWalletEnabled = true))
            } else {
                null
            }
        }
        repository.loadPaymentOptions(PaymentKind.Fine, 12)
        assertEquals(true, repository.paymentOptionsByTarget[PaymentTargetKey(PaymentKind.Fine, 12)]?.options?.demoWalletEnabled)

        val requestKey = UUID.randomUUID().toString()
        val first = repository.checkoutPayment(sampleQuoteId, requestKey)
        val retry = repository.checkoutPayment(sampleQuoteId, requestKey)

        assertEquals(samplePaymentId, first.paymentId)
        assertEquals("https://dev.xen.to/pay/abc123", first.checkoutUrl)
        assertEquals(first.paymentId, retry.paymentId)
        assertEquals(samplePaymentId, repository.activePaymentResult?.paymentId)
        assertEquals(
            samplePaymentId,
            repository.paymentOptionsByTarget[PaymentTargetKey(PaymentKind.Fine, 12)]?.options?.active?.paymentId,
        )

        val checkoutBodies = postBodies.filter { it.first == "/api/v1/user/payments/checkout" }.map { it.second }
        assertEquals(2, checkoutBodies.size)
        assertEquals("""{"quoteId":"$sampleQuoteId","requestKey":"$requestKey"}""", checkoutBodies[0])
        assertEquals(checkoutBodies[0], checkoutBodies[1])
        assertTrue(
            "Android must never call any demo checkout route: $requests",
            requests.none { it.contains("demo", ignoreCase = true) },
        )
    }

    @Test
    fun checkPaymentValidatesUuidFallsBackToGetOnServerOrIoErrorAndSkipsFallbackOn401() = runBlocking {
        // Invalid UUID sends zero network calls
        try {
            repository.checkOrReadPayment("not-a-uuid")
            fail("Expected ApiException for malformed UUID")
        } catch (error: ApiException) {
            assertEquals("Choose a payment from your printing or fines page.", error.message)
        }
        assertTrue(requests.isEmpty())

        // 500 on POST /:id/check falls back to GET /:id
        override = { request ->
            when (request.url.encodedPath) {
                "/api/v1/user/payments/$samplePaymentId/check" -> serverError
                "/api/v1/user/payments/$samplePaymentId" -> ok(paymentJson(state = "Prepared"))
                else -> null
            }
        }
        val from500 = repository.checkOrReadPayment(samplePaymentId)
        assertEquals("Prepared", from500.state)
        assertEquals(
            listOf(
                "POST /api/v1/user/payments/$samplePaymentId/check",
                "GET /api/v1/user/payments/$samplePaymentId",
            ),
            requests.toList(),
        )
        assertEquals("{}", postBodies.single { it.first.endsWith("/check") }.second)

        // IOException on POST /:id/check falls back to GET /:id
        requests.clear()
        override = { request ->
            when (request.url.encodedPath) {
                "/api/v1/user/payments/$samplePaymentId/check" -> throw IOException("timeout")
                "/api/v1/user/payments/$samplePaymentId" -> ok(paymentJson(state = "Active"))
                else -> null
            }
        }
        val fromIo = repository.checkOrReadPayment(samplePaymentId)
        assertEquals("Active", fromIo.state)
        assertEquals(2, requests.size)

        // 401 session-ending JWT_INVALID on POST /:id/check MUST NOT fall back to GET /:id
        requests.clear()
        override = { request ->
            if (request.url.encodedPath == "/api/v1/user/payments/$samplePaymentId/check") {
                401 to """{"success":false,"code":"JWT_INVALID","message":"Session expired."}"""
            } else {
                null
            }
        }
        try {
            repository.checkOrReadPayment(samplePaymentId)
            fail("Expected ApiException on 401 JWT_INVALID")
        } catch (error: ApiException) {
            assertEquals("JWT_INVALID", error.code)
        }
        assertEquals(
            "401 JWT_INVALID must not trigger redundant GET /:id fallback",
            listOf("POST /api/v1/user/payments/$samplePaymentId/check"),
            requests.toList(),
        )
        assertFalse(repository.session.isAuthenticated)
    }

    @Test
    fun resumeCancelAndBestEffortSyncMatchExactPathsAndEmptyJsonBodies() = runBlocking {
        repository.loadPaymentOptions(PaymentKind.Fine, 12)
        requests.clear()
        postBodies.clear()

        val resumed = repository.resumePayment(samplePaymentId)
        assertEquals("Active", resumed.state)
        assertEquals("https://dev.xen.to/pay/abc123", resumed.checkoutUrl)

        val cancelled = repository.cancelPayment(samplePaymentId)
        assertTrue(cancelled.cancellationPending)
        assertEquals(true, repository.activePaymentResult?.cancellationPending)
        assertEquals(
            true,
            repository.paymentOptionsByTarget[PaymentTargetKey(PaymentKind.Fine, 12)]?.options?.active?.cancellationPending,
        )

        // Best-effort sync succeeds and also swallows 429 and 500 without throwing
        repository.syncPayments()
        override = { request ->
            if (request.url.encodedPath == "/api/v1/user/payments/sync") {
                429 to """{"success":false,"code":"PAYMENT_RATE_LIMIT","message":"Wait."}"""
            } else {
                null
            }
        }
        repository.syncPayments()
        override = { request ->
            if (request.url.encodedPath == "/api/v1/user/payments/sync") serverError else null
        }
        repository.syncPayments()

        assertEquals(
            listOf(
                "/api/v1/user/payments/$samplePaymentId/resume" to "{}",
                "/api/v1/user/payments/$samplePaymentId/cancel" to "{}",
                "/api/v1/user/payments/sync" to "{}",
                "/api/v1/user/payments/sync" to "{}",
                "/api/v1/user/payments/sync" to "{}",
            ),
            postBodies.toList(),
        )
    }

    @Test
    fun succeededTriggersFiveListReloadOncePerPaymentIdAndSwallowsPartialReloadFailure() = runBlocking {
        override = { request ->
            when (request.url.encodedPath) {
                "/api/v1/user/payments/$samplePaymentId/check" ->
                    ok(paymentJson(paymentId = samplePaymentId, state = "Succeeded", remainingCentavos = 0L, receiptId = 77L))
                "/api/v1/printing/requests" -> serverError // Partial reload failure must never fail payment check
                else -> null
            }
        }

        val firstCheck = repository.checkOrReadPayment(samplePaymentId)
        assertEquals("Succeeded", firstCheck.state)

        val pathsAfterFirst = requests.map { it.substringBefore('?') }.toList()
        val expectedFive = listOf(
            "GET /api/v1/fines/me",
            "GET /api/v1/user/service-charges",
            "GET /api/v1/clearance/me",
            "GET /api/v1/printing/requests",
            "GET /api/v1/borrow/cart-state",
        )
        for (expected in expectedFive) {
            assertEquals("Expected exactly 1 call to $expected, saw $pathsAfterFirst", 1, pathsAfterFirst.count { it == expected })
        }

        // Second Succeeded check for the SAME paymentId must NOT re-fire the 5-list reload
        requests.clear()
        val secondCheck = repository.checkOrReadPayment(samplePaymentId)
        assertEquals("Succeeded", secondCheck.state)
        assertEquals(
            listOf("POST /api/v1/user/payments/$samplePaymentId/check"),
            requests.toList(),
        )
    }

    @Test
    fun lateOptionsOrCheckReplyAfterLogoutWritesNothingAndTriggersZeroReloads() {
        // 1) Late loadPaymentOptions reply after logout
        val optionsStarted = CountDownLatch(1)
        val optionsRelease = CountDownLatch(1)
        override = { request ->
            if (request.url.encodedPath == "/api/v1/user/payments/options") {
                optionsStarted.countDown()
                optionsRelease.await(10, TimeUnit.SECONDS)
                ok(optionsJson())
            } else {
                null
            }
        }
        runBlocking {
            val job = launch(Dispatchers.Default) { runCatching { repository.loadPaymentOptions(PaymentKind.Fine, 12) } }
            assertTrue(optionsStarted.await(10, TimeUnit.SECONDS))
            repository.logout()
            optionsRelease.countDown()
            job.join()
        }
        assertTrue(repository.paymentOptionsByTarget.isEmpty())

        // 2) Late checkOrReadPayment (Succeeded) reply after logout
        store.save("token-b", accountId = 2, schoolId = "TEST0002", fullName = "Student B", role = "Student")
        repository.session = LibrarySession(isAuthenticated = true, accountId = 2, schoolId = "TEST0002")
        requests.clear()

        val checkStarted = CountDownLatch(1)
        val checkRelease = CountDownLatch(1)
        override = { request ->
            if (request.url.encodedPath == "/api/v1/user/payments/$samplePaymentId/check") {
                checkStarted.countDown()
                checkRelease.await(10, TimeUnit.SECONDS)
                ok(paymentJson(paymentId = samplePaymentId, state = "Succeeded", remainingCentavos = 0L))
            } else {
                null
            }
        }
        runBlocking {
            val job = launch(Dispatchers.Default) { runCatching { repository.checkOrReadPayment(samplePaymentId) } }
            assertTrue(checkStarted.await(10, TimeUnit.SECONDS))
            repository.logout()
            checkRelease.countDown()
            job.join()
        }
        assertNull(repository.activePaymentResult)
        assertTrue(
            "Signed-out late Succeeded reply must not trigger balance reloads: $requests",
            requests.none { it.startsWith("GET ") },
        )
    }

    @Test
    fun paymentRecordPdfRoutesPrintingByReceiptIdAndNeverCallsRecordPdf() = runBlocking {
        val printing = PaymentRecord(paymentId = samplePaymentId, kind = PaymentKind.Printing, receiptId = 88L, state = "Succeeded")

        assertArrayEquals("%PDF-print-88".toByteArray(), repository.loadPaymentRecordPdf(printing))
        assertEquals(listOf("GET /api/v1/printing/receipts/88/pdf"), requests.toList())

        requests.clear()
        try {
            repository.loadPaymentRecordPdf(printing.copy(receiptId = null))
            fail("A Succeeded Printing payment without a receipt id must not download from the Phase 15 path")
        } catch (expected: ApiException) {
            assertEquals("This payment record could not be downloaded.", expected.message)
        }
        assertTrue(requests.toString(), requests.isEmpty())
    }

    @Test
    fun loadReceiptPdfRequestsThePaymentRecordRoute() = runBlocking {
        val bytes = repository.loadReceiptPdf(ReceiptPdfTarget.PaymentRecordPdf(samplePaymentId))

        assertArrayEquals("%PDF-record".toByteArray(), bytes)
        assertEquals(listOf("GET /api/v1/user/payments/$samplePaymentId/record/pdf"), requests.toList())
    }

    @Test
    fun receiptPdfRoutesAndFineAndServiceChargeMappersMatchBackendContract() = runBlocking {
        // PDF downloads route Fine/LostBook -> /api/v1/fines/receipts/{id}.pdf and Other -> /api/v1/user/service-charges/receipts/{id}/pdf
        val finePdf = repository.loadPaymentRecordPdf(
            PaymentRecord(paymentId = samplePaymentId, kind = PaymentKind.Fine, receiptId = 77L, state = "Succeeded"),
        )
        val lostPdf = repository.loadPaymentRecordPdf(
            PaymentRecord(paymentId = samplePaymentId, kind = PaymentKind.LostBook, receiptId = 77L, state = "Succeeded"),
        )
        val otherPdf = repository.loadPaymentRecordPdf(
            PaymentRecord(paymentId = samplePaymentId, kind = PaymentKind.Other, receiptId = 42L, state = "Succeeded"),
        )
        val directServiceChargePdf = repository.loadServiceChargeReceiptPdf(42L)

        assertArrayEquals("%PDF-fine-77".toByteArray(), finePdf)
        assertArrayEquals("%PDF-fine-77".toByteArray(), lostPdf)
        assertArrayEquals("%PDF-service-42".toByteArray(), otherPdf)
        assertArrayEquals("%PDF-service-42".toByteArray(), directServiceChargePdf)
        assertEquals(
            listOf(
                "GET /api/v1/fines/receipts/77.pdf",
                "GET /api/v1/fines/receipts/77.pdf",
                "GET /api/v1/user/service-charges/receipts/42/pdf",
                "GET /api/v1/user/service-charges/receipts/42/pdf",
            ),
            requests.toList(),
        )

        // DashboardListsRepository mappers preserve fineId, lostBookReportId, paymentAllowed, localPaymentId, and ServiceCharge.receipts
        override = { request ->
            when (request.url.encodedPath) {
                "/api/v1/fines/me" -> ok(
                    """
                    {
                      "items": [
                        {
                          "id": "FINE-7",
                          "fineId": 7,
                          "lostBookReportId": null,
                          "type": "Overdue",
                          "title": "Clean Code",
                          "assessed": 100.0,
                          "paid": 0.0,
                          "balance": 100.0,
                          "status": "Unpaid",
                          "paymentAllowed": true,
                          "localPaymentId": "$samplePaymentId"
                        },
                        {
                          "id": "LOST-14",
                          "fineId": null,
                          "lostBookReportId": 14,
                          "type": "LostBook",
                          "title": "Operating Systems",
                          "assessed": 850.0,
                          "paid": 0.0,
                          "balance": 850.0,
                          "status": "Unpaid",
                          "paymentAllowed": true,
                          "localPaymentId": ""
                        }
                      ]
                    }
                    """.trimIndent(),
                )
                "/api/v1/user/service-charges" -> ok(
                    """
                    [
                      {
                        "chargeId": 19,
                        "description": "ID lace replacement",
                        "assessed": 80.0,
                        "paid": 80.0,
                        "balance": 0.0,
                        "status": "Paid",
                        "receipts": [
                          {
                            "servicePaymentId": 42,
                            "receiptNumber": "SC-2026-0042",
                            "amountPaid": 80.0,
                            "status": "Issued",
                            "receivedAt": "2026-12-09T06:00:00.000Z"
                          },
                          {
                            "servicePaymentId": 0,
                            "receiptNumber": "INVALID"
                          }
                        ]
                      }
                    ]
                    """.trimIndent(),
                )
                else -> null
            }
        }
        repository.loadFines()
        repository.loadServiceCharges()

        val fine = repository.fines[0]
        assertEquals(7, fine.fineId)
        assertNull(fine.lostBookReportId)
        assertTrue(fine.paymentAllowed)
        assertEquals(samplePaymentId, fine.localPaymentId)

        val lost = repository.fines[1]
        assertNull(lost.fineId)
        assertEquals(14, lost.lostBookReportId)
        assertTrue(lost.paymentAllowed)
        assertNull(lost.localPaymentId)

        val charge = repository.serviceCharges.single()
        assertEquals("19", charge.id)
        val receipt = charge.receipts.single()
        assertEquals(42L, receipt.servicePaymentId)
        assertEquals("SC-2026-0042", receipt.receiptNumber)
        assertEquals(80.0, receipt.amountPaid, 0.001)
        assertEquals("Issued", receipt.status)
        assertEquals("2026-12-09T06:00:00.000Z", receipt.receivedAt)
    }

    @Test
    fun allEighteenPaymentErrorCodesMapVerbatimAndUnknownServerDumpsAreSanitized() {
        val expected = mapOf(
            "PAYMENT_RATE_LIMIT" to "Wait a moment before reviewing another payment.",
            "GCASH_UNAVAILABLE" to "GCash payments are temporarily unavailable.",
            "ONLINE_PAYMENTS_UNAVAILABLE" to "Online payments are currently unavailable. You can pay at the library.",
            "ONLINE_CHECKOUT_PAUSED" to "New online payments are paused. Existing payments can still be checked.",
            "ONLINE_CHECKOUT_UNAVAILABLE" to "This service needs the connected payment checkout.",
            "PAYMENT_METHOD_UNAVAILABLE" to "Online payments are available through GCash only.",
            "PAYMENT_QUOTE_EXPIRED" to "Review the current amount and payment method again.",
            "PAYMENT_QUOTE_CHANGED" to "The balance or fee changed. Review the new total before continuing.",
            "PAYMENT_ALREADY_ACTIVE" to "A payment is already being prepared for this bill. Open its existing payment review.",
            "PAYMENT_RETRY_CONFLICT" to "This retry key belongs to another payment.",
            "PAYMENT_CHANNEL_LIMIT" to "This amount is outside the selected method’s limits. Choose another method or pay cash.",
            "FINE_STILL_ACCRUING" to "Return the overdue book before paying its changing fine.",
            "PAYMENT_NOT_FOUND" to "This payment record is unavailable.",
            "PAYMENT_TARGET_NOT_FOUND" to "This bill or fine is unavailable.",
            "ONLINE_REFUND_REQUIRED" to "This payment was captured. The library must review a provider refund.",
            "PAYMENT_CONFIRMATION_PENDING" to "Payment confirmation is still pending.",
            "PAYMENT_PROVIDER_UNAVAILABLE" to "Payment provider is temporarily unavailable.",
            "PAYMENT_EVIDENCE_MISMATCH" to "This payment needs library review.",
        )
        assertEquals(18, expected.size)
        for ((code, copy) in expected) {
            val actual = userFacingMessage(ApiException("raw internal server detail", code = code), fallback = "Fallback")
            assertEquals("Mismatch for $code", copy, actual)
        }

        val sanitized = userFacingMessage(
            ApiException("NullPointerException at com.example.Foo {sql: select *}", code = "UNKNOWN_PAYMENT_ERR"),
            fallback = "Unable to process payment.",
        )
        assertEquals("Unable to process payment.", sanitized)
    }

    @Test
    fun reloadPaymentOptionsSafelySwallowsNetworkAndApiFailuresAndGuardsSession() = runBlocking {
        override = { request ->
            if (request.url.encodedPath == "/api/v1/user/payments/options") {
                503 to """{"success":false,"code":"ONLINE_PAYMENTS_UNAVAILABLE","message":"raw"}"""
            } else {
                null
            }
        }
        reloadPaymentOptionsSafely(repository, PaymentKind.Fine, 12)
        val state = repository.paymentOptionsByTarget[PaymentTargetKey(PaymentKind.Fine, 12)]
        assertNotNull(state)
        assertFalse(state!!.loading)
        assertEquals("Online payments are currently unavailable. You can pay at the library.", state.error)

        // Unauthenticated session issues zero requests.
        requests.clear()
        repository.session = LibrarySession(isAuthenticated = false)
        reloadPaymentOptionsSafely(repository, PaymentKind.Fine, 12)
        assertTrue(requests.isEmpty())

        // CancellationException is still propagated when the caller coroutine is cancelled mid-flight.
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        override = { request ->
            if (request.url.encodedPath == "/api/v1/user/payments/options") {
                started.countDown()
                release.await(10, TimeUnit.SECONDS)
                ok(optionsJson())
            } else {
                null
            }
        }
        var caughtCancellation = false
        val job = launch(Dispatchers.Default) {
            try {
                reloadPaymentOptionsSafely(repository, PaymentKind.Fine, 12)
            } catch (cancelled: CancellationException) {
                caughtCancellation = true
                throw cancelled
            }
        }
        assertTrue(started.await(10, TimeUnit.SECONDS))
        job.cancel()
        release.countDown()
        job.join()
        assertTrue(caughtCancellation)
        assertFalse(repository.paymentOptionsByTarget[PaymentTargetKey(PaymentKind.Fine, 12)]?.loading == true)
    }

    @Test
    fun partialAndFullSucceededUpdatesOptionsBalanceCentavosImmediately() = runBlocking {
        repository.loadPaymentOptions(PaymentKind.Fine, 12)
        assertEquals(10_000L, repository.paymentOptionsByTarget[PaymentTargetKey(PaymentKind.Fine, 12)]?.options?.balanceCentavos)

        // Active attempt must not overwrite balanceCentavos
        override = { request ->
            if (request.url.encodedPath == "/api/v1/user/payments/$samplePaymentId/check") {
                ok(paymentJson(paymentId = samplePaymentId, state = "Active", remainingCentavos = 0L))
            } else {
                null
            }
        }
        repository.checkOrReadPayment(samplePaymentId)
        assertEquals(10_000L, repository.paymentOptionsByTarget[PaymentTargetKey(PaymentKind.Fine, 12)]?.options?.balanceCentavos)

        // Partial Succeeded updates cached balanceCentavos to remainingCentavos (4000L) and keeps Pay enabled
        override = { request ->
            if (request.url.encodedPath == "/api/v1/user/payments/$samplePaymentId/check") {
                ok(paymentJson(paymentId = samplePaymentId, state = "Succeeded", remainingCentavos = 4_000L, receiptId = 78L))
            } else {
                null
            }
        }
        repository.checkOrReadPayment(samplePaymentId)
        val afterPartial = repository.paymentOptionsByTarget[PaymentTargetKey(PaymentKind.Fine, 12)]?.options!!
        assertEquals(4_000L, afterPartial.balanceCentavos)
        assertTrue(canStartNewPayment(allowNew = true, options = afterPartial, payment = afterPartial.active))

        // Full Succeeded (remainingCentavos = 0) updates balanceCentavos to 0L and disables Pay
        val secondId = "33333333-4444-4555-8666-777777777777"
        override = { request ->
            if (request.url.encodedPath == "/api/v1/user/payments/$secondId/check") {
                ok(paymentJson(paymentId = secondId, state = "Succeeded", remainingCentavos = 0L, receiptId = 79L))
            } else {
                null
            }
        }
        repository.checkOrReadPayment(secondId)
        val afterFull = repository.paymentOptionsByTarget[PaymentTargetKey(PaymentKind.Fine, 12)]?.options!!
        assertEquals(0L, afterFull.balanceCentavos)
        assertFalse(canStartNewPayment(allowNew = true, options = afterFull, payment = afterFull.active))
    }

    @Test
    fun cancelledPostSucceededReloadRollsBackDeduplicationAndRetriesOnNextCheck() = runBlocking {
        val reloadStarted = CountDownLatch(1)
        val reloadRelease = CountDownLatch(1)
        override = { request ->
            when (request.url.encodedPath) {
                "/api/v1/user/payments/$samplePaymentId/check" ->
                    ok(paymentJson(paymentId = samplePaymentId, state = "Succeeded", remainingCentavos = 0L, receiptId = 77L))
                "/api/v1/clearance/me" -> {
                    reloadStarted.countDown()
                    reloadRelease.await(10, TimeUnit.SECONDS)
                    ok("""{"status":"Cleared"}""")
                }
                else -> null
            }
        }

        var caughtCancellation = false
        val job = launch(Dispatchers.Default) {
            try {
                repository.checkOrReadPayment(samplePaymentId)
            } catch (cancelled: CancellationException) {
                caughtCancellation = true
                throw cancelled
            }
        }
        assertTrue(reloadStarted.await(10, TimeUnit.SECONDS))
        job.cancel()
        reloadRelease.countDown()
        job.join()
        assertTrue(caughtCancellation)

        // Next check for the same paymentId must retry the 5-list reload because the first reload was cancelled.
        requests.clear()
        override = { request ->
            if (request.url.encodedPath == "/api/v1/user/payments/$samplePaymentId/check") {
                ok(paymentJson(paymentId = samplePaymentId, state = "Succeeded", remainingCentavos = 0L, receiptId = 77L))
            } else {
                null
            }
        }
        repository.checkOrReadPayment(samplePaymentId)
        val pathsAfterRetry = requests.map { it.substringBefore('?') }.toList()
        val expectedFive = listOf(
            "GET /api/v1/fines/me",
            "GET /api/v1/user/service-charges",
            "GET /api/v1/clearance/me",
            "GET /api/v1/printing/requests",
            "GET /api/v1/borrow/cart-state",
        )
        for (expected in expectedFive) {
            assertEquals("Expected retry to call $expected, saw $pathsAfterRetry", 1, pathsAfterRetry.count { it == expected })
        }

        // Once completed without cancellation, subsequent checks must not re-fire the 5-list reload.
        requests.clear()
        repository.checkOrReadPayment(samplePaymentId)
        assertEquals(listOf("POST /api/v1/user/payments/$samplePaymentId/check"), requests.toList())
    }

    @Test
    fun unauthenticatedSessionShortCircuitsAllPaymentWritesChecksAndPdfDownloads() = runBlocking {
        repository.session = LibrarySession(isAuthenticated = false)
        requests.clear()

        repository.syncPayments()
        repository.loadPaymentOptions(PaymentKind.Fine, 12)
        repository.reloadAfterPaymentSucceeded()

        suspend fun assertRequiresSignIn(block: suspend () -> Unit) {
            try {
                block()
                fail("Expected ApiException when unauthenticated")
            } catch (error: ApiException) {
                assertEquals(401, error.httpStatus)
                assertEquals("Sign-in is required.", userFacingMessage(error))
            }
        }

        assertRequiresSignIn { repository.quotePayment(PaymentKind.Fine, 12) }
        assertRequiresSignIn { repository.checkoutPayment(sampleQuoteId, "req-unauth") }
        assertRequiresSignIn { repository.checkOrReadPayment(samplePaymentId) }
        assertRequiresSignIn { repository.resumePayment(samplePaymentId) }
        assertRequiresSignIn { repository.cancelPayment(samplePaymentId) }
        assertRequiresSignIn {
            repository.loadPaymentRecordPdf(
                PaymentRecord(paymentId = samplePaymentId, kind = PaymentKind.Fine, receiptId = 77L, state = "Succeeded"),
            )
        }
        assertRequiresSignIn { repository.loadFineReceiptPdf("77") }
        assertRequiresSignIn { repository.loadServiceChargeReceiptPdf(42L) }

        assertTrue("Unauthenticated preview actions must issue zero network requests, saw: $requests", requests.isEmpty())
    }
}
