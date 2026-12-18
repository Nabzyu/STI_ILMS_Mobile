package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.formatPaymentChannelLabel
import com.example.stismartlib.data.formatPaymentResultHeading
import com.example.stismartlib.data.formatPaymentServiceLabel
import com.example.stismartlib.data.formatPaymentStatus
import com.example.stismartlib.data.isAutoCheckableState
import com.example.stismartlib.data.isValidPaymentUuid
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentRecord
import com.example.stismartlib.data.runPaymentAutoChecks
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * PAY-03, PAY-05, PAY-07: Offline contract tests for PaymentResultScreen verification rules:
 * canonical UUID guard, verbatim state headings/labels, deterministic 4x15s auto-check cap,
 * immediate terminal-state & cancellation exit, ON_RESUME Active->Succeeded single-shot 5-list
 * reload deduplication, and 503 POST /:id/check -> GET /:id fallback.
 */
class PaymentResultContractTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    private val requests = ConcurrentLinkedQueue<String>()

    @Volatile
    private var override: (Request) -> Pair<Int, String>? = { null }

    private val paymentId = "aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee"
    private val secondPaymentId = "12345678-90ab-4cde-8f01-23456789abcd"

    @Before
    fun setUp() {
        store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        ApiClient.onSessionEnded = { code -> repository.onServerSessionEnded(code) }
        requests.clear()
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
    }

    private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""

    private fun paymentJson(
        id: String = paymentId,
        state: String = "Active",
        remainingCentavos: Long = 10_000L,
        receiptId: Long? = null,
    ): String {
        val receiptPart = receiptId?.toString() ?: "null"
        return """
            {
              "paymentId": "$id",
              "kind": "Fine",
              "targetId": 12,
              "principalCentavos": 10000,
              "feeCentavos": 250,
              "totalCentavos": 10250,
              "remainingCentavos": $remainingCentavos,
              "channelCode": "GCASH",
              "state": "$state",
              "isSample": true,
              "localPreview": false,
              "practiceCheckout": false,
              "demoWallet": false,
              "checkoutUrl": "https://dev.xen.to/pay/$id",
              "cancellationPending": false,
              "receiptId": $receiptPart,
              "description": "Clean Code",
              "createdAt": "2026-12-10T02:00:00.000Z"
            }
        """.trimIndent()
    }

    private fun reply(request: Request): Pair<Int, String> = override(request) ?: when (request.url.encodedPath) {
        "/api/v1/user/payments/$paymentId/check" -> ok(paymentJson(id = paymentId, state = "Active"))
        "/api/v1/user/payments/$paymentId" -> ok(paymentJson(id = paymentId, state = "Active"))
        "/api/v1/fines/me" -> ok("""{"items":[]}""")
        "/api/v1/fines/receipts" -> ok("[]")
        "/api/v1/user/service-charges" -> ok("[]")
        "/api/v1/clearance/me" -> ok("""{"status":"Cleared"}""")
        "/api/v1/printing/requests" -> ok("[]")
        "/api/v1/borrow/cart-state" -> ok("""{"outstandingBalance":0}""")
        else -> 404 to """{"success":false,"message":"Not found"}"""
    }

    @Test
    fun uuidValidationAcceptsCanonicalUuidsAndRejectsMalformedWithZeroHttpRequests() = runBlocking {
        assertTrue(isValidPaymentUuid("11111111-2222-3333-4444-555555555555"))
        assertTrue(isValidPaymentUuid("ABCDEF01-2345-6789-ABCD-EF0123456789"))
        assertTrue(isValidPaymentUuid(paymentId))

        val invalidIds = listOf(
            "",
            "   ",
            "short",
            "1234-5678",
            "not-a-uuid",
            "../foo",
            "../../etc/passwd",
            "$paymentId/../other",
            "11111111-2222-3333-4444-55555555555g",
            "11111111222233334444555555555555",
        )
        for (invalid in invalidIds) {
            assertFalse("Expected invalid UUID: '$invalid'", isValidPaymentUuid(invalid))
        }

        for (badId in listOf("not-a-uuid", "../foo", "")) {
            try {
                repository.checkOrReadPayment(badId)
                fail("Expected ApiException for malformed paymentId '$badId'")
            } catch (error: ApiException) {
                assertEquals("Choose a payment from your printing or fines page.", error.message)
            }
        }
        assertTrue("Malformed paymentId must issue zero HTTP requests, saw: $requests", requests.isEmpty())
    }

    @Test
    fun resultHeadingsStatusLabelsAndMetadataMatchWebVerbatim() {
        // formatPaymentResultHeading across all web states
        assertEquals(
            "Payment complete",
            formatPaymentResultHeading(PaymentRecord(paymentId = paymentId, state = "Succeeded"), null),
        )
        assertEquals(
            "Checkout expired",
            formatPaymentResultHeading(PaymentRecord(paymentId = paymentId, state = "Expired"), null),
        )
        assertEquals(
            "Payment cancelled",
            formatPaymentResultHeading(PaymentRecord(paymentId = paymentId, state = "Cancelled"), null),
        )
        assertEquals(
            "Payment needs review",
            formatPaymentResultHeading(PaymentRecord(paymentId = paymentId, state = "Review"), null),
        )
        for (activeState in listOf("Active", "Prepared", "Creating", "Quoted")) {
            assertEquals(
                "Payment in progress",
                formatPaymentResultHeading(PaymentRecord(paymentId = paymentId, state = activeState), null),
            )
        }
        assertEquals(
            "Payment unavailable",
            formatPaymentResultHeading(null, "Choose a payment from your printing or fines page."),
        )
        assertEquals(
            "Checking your payment",
            formatPaymentResultHeading(null, null),
        )
        assertEquals(
            "Payment refunded",
            formatPaymentResultHeading(
                PaymentRecord(paymentId = paymentId, state = "Succeeded", refundStatus = "Refunded"),
                null,
            ),
        )
        assertEquals(
            "Payment partially refunded",
            formatPaymentResultHeading(
                PaymentRecord(paymentId = paymentId, state = "Succeeded", refundStatus = "Partially refunded"),
                null,
            ),
        )

        // formatPaymentStatus across all web states
        assertEquals(
            "Paid",
            formatPaymentStatus(PaymentRecord(paymentId = paymentId, state = "Succeeded", remainingCentavos = 0L)),
        )
        assertEquals(
            "Partially paid",
            formatPaymentStatus(PaymentRecord(paymentId = paymentId, state = "Succeeded", remainingCentavos = 2500L)),
        )
        assertEquals(
            "Payment successful",
            formatPaymentStatus(PaymentRecord(paymentId = paymentId, state = "Succeeded", localPreview = true)),
        )
        assertEquals(
            "Waiting for cancellation",
            formatPaymentStatus(PaymentRecord(paymentId = paymentId, state = "Active", cancellationPending = true)),
        )
        assertEquals("Ready to review", formatPaymentStatus(PaymentRecord(paymentId = paymentId, state = "Quoted")))
        assertEquals("Ready to continue", formatPaymentStatus(PaymentRecord(paymentId = paymentId, state = "Prepared")))
        assertEquals(
            "Waiting for confirmation",
            formatPaymentStatus(PaymentRecord(paymentId = paymentId, state = "Creating")),
        )
        assertEquals(
            "Payment in progress",
            formatPaymentStatus(PaymentRecord(paymentId = paymentId, state = "Active")),
        )
        assertEquals("Expired", formatPaymentStatus(PaymentRecord(paymentId = paymentId, state = "Expired")))
        assertEquals("Cancelled", formatPaymentStatus(PaymentRecord(paymentId = paymentId, state = "Cancelled")))
        assertEquals("Needs review", formatPaymentStatus(PaymentRecord(paymentId = paymentId, state = "Review")))
        assertEquals(
            "Refunded",
            formatPaymentStatus(PaymentRecord(paymentId = paymentId, state = "Succeeded", refundStatus = "Refunded")),
        )

        // Service and channel labels
        assertEquals("Library fine", formatPaymentServiceLabel(PaymentKind.Fine))
        assertEquals("Replacement charge", formatPaymentServiceLabel(PaymentKind.LostBook))
        assertEquals("Library service", formatPaymentServiceLabel(PaymentKind.Other))
        assertEquals("Printing", formatPaymentServiceLabel(PaymentKind.Printing))
        assertEquals("Printing bill", formatPaymentServiceLabel(PaymentKind.Printing, forSubtitle = true))
        assertEquals("GCash", formatPaymentChannelLabel("GCASH"))
        assertEquals("QRPh", formatPaymentChannelLabel("QRPH"))
    }

    @Test
    fun runPaymentAutoChecksCapsAtFourChecksSpacedByFifteenSeconds() = runBlocking {
        val delays = mutableListOf<Long>()
        var checks = 0

        runPaymentAutoChecks(
            maxChecks = 4,
            delayMs = 15_000L,
            isPending = { true },
            check = {
                checks++
                if (checks == 2) throw IOException("transient network blip")
            },
            pause = { ms -> delays += ms },
        )

        assertEquals(listOf(15_000L, 15_000L, 15_000L, 15_000L), delays)
        assertEquals(4, checks)
    }

    @Test
    fun runPaymentAutoChecksStopsImmediatelyOnTerminalState() = runBlocking {
        for (terminalState in listOf("Succeeded", "Expired", "Cancelled", "Review")) {
            val delays = mutableListOf<Long>()
            var state = "Active"
            var checks = 0

            runPaymentAutoChecks(
                maxChecks = 4,
                delayMs = 15_000L,
                isPending = { isAutoCheckableState(state) },
                check = {
                    checks++
                    if (checks == 2) state = terminalState
                },
                pause = { ms -> delays += ms },
            )

            assertEquals("Expected exactly 2 delays before stopping on $terminalState", listOf(15_000L, 15_000L), delays)
            assertEquals("Expected exactly 2 checks before stopping on $terminalState", 2, checks)
        }
    }

    @Test
    fun runPaymentAutoChecksRethrowsCancellationImmediately() = runBlocking {
        // Cancellation during pause (e.g. backgrounding via repeatOnLifecycle(STARTED) or sign-out)
        var checksDuringPauseCancel = 0
        try {
            runPaymentAutoChecks(
                maxChecks = 4,
                delayMs = 15_000L,
                isPending = { true },
                check = { checksDuringPauseCancel++ },
                pause = { throw CancellationException("backgrounded") },
            )
            fail("Expected CancellationException during pause")
        } catch (_: CancellationException) {
            // expected
        }
        assertEquals(0, checksDuringPauseCancel)

        // Cancellation during in-flight check
        val delays = mutableListOf<Long>()
        try {
            runPaymentAutoChecks(
                maxChecks = 4,
                delayMs = 15_000L,
                isPending = { true },
                check = { throw CancellationException("signed out") },
                pause = { ms -> delays += ms },
            )
            fail("Expected CancellationException during check")
        } catch (_: CancellationException) {
            // expected
        }
        assertEquals(listOf(15_000L), delays)
    }

    @Test
    fun checkOrReadPaymentTransitionsOnResumeDeduplicatesSucceededReloadAndFallsBackOn503() = runBlocking {
        var checkCalls = 0
        override = { request ->
            if (request.url.encodedPath == "/api/v1/user/payments/$paymentId/check") {
                checkCalls++
                if (checkCalls == 1) {
                    ok(paymentJson(id = paymentId, state = "Active", remainingCentavos = 10_000L))
                } else {
                    ok(paymentJson(id = paymentId, state = "Succeeded", remainingCentavos = 0L, receiptId = 91L))
                }
            } else {
                null
            }
        }

        // 1) Initial open check sees Active -> no dependent balance reloads yet
        val initial = repository.checkOrReadPayment(paymentId, allowFallbackRead = true)
        assertEquals("Active", initial.state)
        assertEquals(listOf("POST /api/v1/user/payments/$paymentId/check"), requests.toList())

        // 2) Simulated ON_RESUME re-check sees Succeeded -> reloads all 5 dependent lists once
        val resumed = repository.checkOrReadPayment(paymentId, allowFallbackRead = true)
        assertEquals("Succeeded", resumed.state)
        assertEquals(91L, resumed.receiptId)

        val expectedFive = listOf(
            "GET /api/v1/fines/me",
            "GET /api/v1/user/service-charges",
            "GET /api/v1/clearance/me",
            "GET /api/v1/printing/requests",
            "GET /api/v1/borrow/cart-state",
        )
        val afterResumePaths = requests.map { it.substringBefore('?') }.toList()
        for (expected in expectedFive) {
            assertEquals(
                "Expected exactly 1 reload of $expected after first Succeeded check, saw $afterResumePaths",
                1,
                afterResumePaths.count { it == expected },
            )
        }

        // 3) Second Succeeded check for the SAME paymentId (another ON_RESUME or manual Refresh)
        // must NOT re-trigger the 5-list reload (single-shot succeededReloadedIds guard)
        val manualRefresh = repository.checkOrReadPayment(paymentId, allowFallbackRead = true)
        assertEquals("Succeeded", manualRefresh.state)
        val afterManualPaths = requests.map { it.substringBefore('?') }.toList()
        for (expected in expectedFive) {
            assertEquals(
                "Second Succeeded check for same paymentId must keep count == 1 for $expected, saw $afterManualPaths",
                1,
                afterManualPaths.count { it == expected },
            )
        }

        // 4) 503 on POST /:id/check falls back to GET /:id and reports authoritative server state
        requests.clear()
        override = { request ->
            when (request.url.encodedPath) {
                "/api/v1/user/payments/$secondPaymentId/check" ->
                    503 to """{"success":false,"code":"PAYMENT_PROVIDER_UNAVAILABLE","message":"Provider unavailable."}"""
                "/api/v1/user/payments/$secondPaymentId" ->
                    ok(paymentJson(id = secondPaymentId, state = "Review", remainingCentavos = 10_000L))
                else -> null
            }
        }
        val fallback = repository.checkOrReadPayment(secondPaymentId, allowFallbackRead = true)
        assertEquals("Review", fallback.state)
        assertEquals(secondPaymentId, repository.activePaymentResult?.paymentId)
        assertEquals(
            listOf(
                "POST /api/v1/user/payments/$secondPaymentId/check",
                "GET /api/v1/user/payments/$secondPaymentId",
            ),
            requests.toList(),
        )
    }
}
