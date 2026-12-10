package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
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

    private fun defaultReply(request: Request): Pair<Int, String> = when {
        request.url.encodedPath.endsWith("/refund-options") -> 200 to allowedOptions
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
}
