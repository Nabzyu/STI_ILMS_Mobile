package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.google.gson.JsonParser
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
import kotlinx.coroutines.runBlocking

/** PAY-06: refund options, request and withdraw contracts against the fake server; no real network calls. */
class RefundRequestContractTest {
    private lateinit var repository: LibraryRepository
    private val requests = ConcurrentLinkedQueue<String>()
    private val postBodies = ConcurrentLinkedQueue<Pair<String, String>>()
    private val paymentId = "11111111-2222-3333-4444-555555555555"

    @Volatile
    private var override: (Request) -> Pair<Int, String>? = { null }

    @Before
    fun setUp() {
        val store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        requests.clear()
        postBodies.clear()
        override = { null }
        ApiClient.apiOverride = routedLibraryApi(
            onRequest = ::record,
            reply = { override(it) ?: defaultReply(it) },
        )
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
    }

    private fun record(request: Request) {
        requests.add("${request.method} ${request.url.encodedPath}${request.url.encodedQuery?.let { "?$it" }.orEmpty()}")
        if (request.method == "POST") {
            val body = Buffer().also { request.body?.writeTo(it) }.readUtf8()
            postBodies.add(request.url.encodedPath to body)
        }
    }

    private val allowedOptions = """
        {"success":true,"data":{"refundRequestAllowed":true,"refundRequestReason":null,"refundableCentavos":1550,
         "principalCentavos":1550,"feeCentavos":15,
         "quote":{"principalCentavos":1550,"feeCentavos":15,"totalCentavos":1565}}}
    """.trimIndent()

    private val requestKey = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"
    private val requestId = "99999999-8888-7777-6666-555555555555"
    private val transactionsGet = "GET /api/v1/user/payments/transactions?channel=all&search=&page=1"

    private val savedRequest = """
        {"success":true,"data":{"id":"$requestId","reference":"RR-1","version":1,"state":"PendingReview",
         "status":"Pending review","requestedPrincipalCentavos":1550,"requestedFeeCentavos":15,
         "reasonCode":"DUPLICATE","reason":"Printed twice by mistake"}}
    """.trimIndent()

    private fun defaultReply(request: Request): Pair<Int, String> = when {
        request.url.encodedPath.endsWith("/refund-options") -> 200 to allowedOptions
        request.url.encodedPath.endsWith("/refund-requests") || request.url.encodedPath.endsWith("/withdraw") ->
            200 to savedRequest
        request.url.encodedPath.endsWith("/transactions") ->
            200 to """{"success":true,"data":{"items":[],"pagination":{"page":1,"limit":12,"total":0}}}"""
        else -> 404 to """{"success":false,"message":"Not found"}"""
    }

    private fun assertRejected(block: suspend () -> Unit) {
        try {
            runBlocking { block() }
            fail("Expected an ApiException")
        } catch (_: ApiException) {
            // expected
        }
        assertTrue(requests.toString(), requests.isEmpty())
    }

    @Test
    fun noAmountSendsNoAmountParameter() = runBlocking {
        repository.loadRefundOptions(paymentId)
        assertEquals(listOf("GET /api/v1/user/payments/$paymentId/refund-options"), requests.toList())
    }

    @Test
    fun aTypedAmountIsSentAsTheAmountParameter() = runBlocking {
        repository.loadRefundOptions(paymentId, " 12.50 ")
        assertEquals(listOf("GET /api/v1/user/payments/$paymentId/refund-options?amount=12.50"), requests.toList())
    }

    @Test
    fun blankAmountIsOmitted() = runBlocking {
        repository.loadRefundOptions(paymentId, "  ")
        assertEquals(listOf("GET /api/v1/user/payments/$paymentId/refund-options"), requests.toList())
    }

    @Test
    fun allowedReplyMapsRefundableAndTheServerQuote() = runBlocking {
        val options = repository.loadRefundOptions(paymentId)

        assertTrue(options.allowed)
        assertNull(options.reason)
        assertEquals(1550L, options.refundableCentavos)
        assertEquals(1550L, options.quote?.principalCentavos)
        assertEquals(15L, options.quote?.feeCentavos)
        assertEquals(1565L, options.quote?.totalCentavos)
    }

    @Test
    fun notAllowedReplyKeepsTheServerReason() = runBlocking {
        override = {
            200 to """{"success":true,"data":{"refundRequestAllowed":false,"refundRequestReason":"The refund window has ended.","refundableCentavos":0}}"""
        }

        val options = repository.loadRefundOptions(paymentId)

        assertFalse(options.allowed)
        assertEquals("The refund window has ended.", options.reason)
        assertNull(options.quote)
    }

    @Test
    fun notAllowedReplyDropsUnsafeServerReason() = runBlocking {
        override = {
            200 to """{"success":true,"data":{"refundRequestAllowed":false,"refundRequestReason":"<html>502 Bad Gateway</html>","refundableCentavos":0}}"""
        }

        val options = repository.loadRefundOptions(paymentId)

        assertFalse(options.allowed)
        assertNull(options.reason)
        assertNull(options.quote)
    }

    @Test
    fun absentFieldsMeanNotAllowed() = runBlocking {
        override = { 200 to """{"success":true,"data":{}}""" }

        val options = repository.loadRefundOptions(paymentId)

        assertFalse(options.allowed)
        assertNull(options.reason)
        assertEquals(0L, options.refundableCentavos)
        assertNull(options.quote)
    }

    @Test
    fun moneyOutSetupRequiredReplyThrowsWithItsCode() {
        override = { 503 to """{"success":false,"code":"MONEY_OUT_SETUP_REQUIRED","message":"raw"}""" }
        try {
            runBlocking { repository.loadRefundOptions(paymentId) }
            fail("Expected an ApiException")
        } catch (error: ApiException) {
            assertEquals("MONEY_OUT_SETUP_REQUIRED", error.code)
        }
    }

    @Test
    fun badIdMakesZeroRequests() = assertRejected { repository.loadRefundOptions("not-a-uuid") }

    @Test
    fun signedOutMakesZeroRequests() {
        repository.session = LibrarySession(isAuthenticated = false)
        assertRejected { repository.loadRefundOptions(paymentId) }
    }

    private suspend fun create(
        id: String = paymentId,
        amount: String = "15.50",
        code: String = "DUPLICATE",
        reason: String = "Printed twice\nby mistake",
        key: String = requestKey,
    ) = repository.createRefundRequest(id, amount, code, reason, key, 1565L)

    private fun createBodies() = postBodies.filter { it.first.endsWith("/refund-requests") }.map { it.second }

    @Test
    fun createSendsExactlyTheFiveServerKeysAndReloadsTransactions() = runBlocking {
        repository.loadTransactions()
        requests.clear()

        val saved = create()

        assertEquals(requestId, saved?.id)
        val body = createBodies().single()
        val json = JsonParser.parseString(body).asJsonObject
        assertEquals(
            setOf("amount", "reasonCode", "reason", "requestKey", "expectedTotalCentavos"),
            json.keySet(),
        )
        assertEquals("15.50", json["amount"].asString)
        assertTrue(json["amount"].asJsonPrimitive.isString)
        assertEquals("DUPLICATE", json["reasonCode"].asString)
        assertEquals("Printed twice by mistake", json["reason"].asString)
        assertEquals(requestKey, json["requestKey"].asString)
        assertTrue(body, body.contains(""""expectedTotalCentavos":1565}"""))
        assertEquals(
            listOf("POST /api/v1/user/payments/$paymentId/refund-requests", transactionsGet),
            requests.toList(),
        )
    }

    @Test
    fun aRetryAfterAServerErrorReusesTheSameKey() {
        var first = true
        override = { request ->
            if (request.url.encodedPath.endsWith("/refund-requests") && first) {
                first = false
                500 to """{"success":false,"code":"SERVER_ERROR","message":"Try again."}"""
            } else {
                null
            }
        }
        runBlocking {
            try {
                create()
                fail("Expected the first create to fail")
            } catch (_: ApiException) {
                // expected
            }
            create()
        }

        val bodies = createBodies()
        assertEquals(2, bodies.size)
        assertEquals(bodies[0], bodies[1])
        assertEquals(requestKey, JsonParser.parseString(bodies[1]).asJsonObject["requestKey"].asString)
    }

    @Test
    fun createGuardsMakeZeroRequests() {
        assertRejected { create(id = "nope") }
        assertRejected { create(key = "nope") }
        assertRejected { create(code = "NOPE") }
        assertRejected { create(code = "") }
        assertRejected { create(reason = "too short") }
        assertRejected { create(reason = "a".repeat(501)) }
        assertRejected { create(amount = "  ") }
        repository.session = LibrarySession(isAuthenticated = false)
        assertRejected { create() }
    }

    @Test
    fun aQuoteChangedConflictRethrowsWithItsCodeAndSentence() {
        override = { request ->
            if (request.url.encodedPath.endsWith("/refund-requests")) {
                409 to """{"success":false,"code":"REFUND_QUOTE_CHANGED","message":"raw"}"""
            } else {
                null
            }
        }
        try {
            runBlocking { create() }
            fail("Expected an ApiException")
        } catch (error: ApiException) {
            assertEquals("REFUND_QUOTE_CHANGED", error.code)
            assertEquals("The refundable amount changed. Review the updated total first.", userFacingMessage(error))
        }
        assertTrue(requests.toString(), requests.none { it.contains("transactions") })
    }

    @Test
    fun withdrawSendsOnlyTheVersionAsANumberThenReloads() = runBlocking {
        requests.clear()

        repository.withdrawRefundRequest(requestId, 3)

        assertEquals("""{"version":3}""", postBodies.single().second)
        assertEquals(
            listOf("POST /api/v1/user/payments/refund-requests/$requestId/withdraw", transactionsGet),
            requests.toList(),
        )
    }

    @Test
    fun aWithdrawVersionConflictStillReloadsTransactions() {
        override = { request ->
            if (request.url.encodedPath.endsWith("/withdraw")) {
                409 to """{"success":false,"code":"REFUND_REQUEST_CHANGED","message":"raw"}"""
            } else {
                null
            }
        }
        try {
            runBlocking { repository.withdrawRefundRequest(requestId, 3) }
            fail("Expected an ApiException")
        } catch (error: ApiException) {
            assertEquals("REFUND_REQUEST_CHANGED", error.code)
        }
        assertEquals(
            listOf("POST /api/v1/user/payments/refund-requests/$requestId/withdraw", transactionsGet),
            requests.toList(),
        )
    }

    @Test
    fun withdrawGuardsMakeZeroRequests() {
        assertRejected { repository.withdrawRefundRequest("nope", 1) }
        repository.session = LibrarySession(isAuthenticated = false)
        assertRejected { repository.withdrawRefundRequest(requestId, 1) }
    }
}
