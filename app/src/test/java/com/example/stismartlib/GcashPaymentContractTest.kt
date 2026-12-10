package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.GcashCheckoutMode
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentTargetKey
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
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue

/** Wave 2 contract tests for record-only GCash, mock GCash checkout, and admin proof deliveries. */
class GcashPaymentContractTest {
    private lateinit var repository: LibraryRepository
    private val requests = ConcurrentLinkedQueue<String>()
    private val postBodies = ConcurrentLinkedQueue<Pair<String, String>>()
    private val requestKey = "aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee"
    private val checkoutId = "11111111-2222-4333-8444-555555555555"
    private val submissionId = "22222222-3333-4444-8555-666666666666"
    private val deliveryId = "33333333-4444-4555-8666-777777777777"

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
            onRequest = { req ->
                requests.add("${req.method} ${req.url.encodedPath}${req.url.encodedQuery?.let { "?$it" }.orEmpty()}")
                if (req.method == "POST") {
                    postBodies.add(req.url.encodedPath to Buffer().also { req.body?.writeTo(it) }.readUtf8())
                }
            },
            reply = { req -> override(req) ?: defaultReply(req) },
        )
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
    }

    private fun defaultReply(request: Request): Pair<Int, String> = when (request.url.encodedPath) {
        "/api/v1/user/payments/gcash-options" -> 200 to """{
            "success":true,
            "data":{
                "kind":"Fine","targetId":12,"description":"Overdue fine",
                "assessedCentavos":5000,"paidCentavos":0,"remainingCentavos":5000,"feeCentavos":0,
                "paymentAllowed":true,"blockedReason":null,"activeSubmission":null,
                "receiver":{"enabled":true,"accountName":"STI College Ormoc Library","mobileNumber":"09171234567","hasQrImage":true},
                "checkoutMode":"Both","mockAutoVerify":true,"pendingMockCheckout":null
            }
        }"""
        "/api/v1/user/payments/gcash-reference-check" -> 200 to """{
            "success":true,
            "data":{"valid":true,"reference":"9001234567890","available":true,"status":"Available","message":"Reference is available."}
        }"""
        "/api/v1/user/payments/gcash-submissions" -> 201 to """{
            "success":true,
            "data":{"submissionId":"$submissionId","kind":"Fine","targetId":12,"description":"Overdue fine",
                    "amountPhp":50,"amountCentavos":5000,"gcashReference":"9001234567890","reviewStatus":"Pending","version":1}
        }"""
        "/api/v1/user/payments/gcash-submissions/$submissionId/cancel" -> 200 to """{
            "success":true,
            "data":{"submissionId":"$submissionId","kind":"Fine","targetId":12,"gcashReference":"9001234567890","reviewStatus":"Cancelled","version":2}
        }"""
        "/api/v1/user/payments/mock-gcash/pay" -> 201 to """{
            "success":true,
            "data":{"checkoutId":"$checkoutId","direction":"BorrowerPayment","kind":"Fine","targetId":12,
                    "gcashReference":"9001234567890","amountPhp":50,"amountCentavos":5000,
                    "senderMaskedMobile":"0917 ••• 6315","recipientLabel":"STI College Ormoc Library","status":"Settled"}
        }"""
        "/api/v1/user/payments/mock-gcash/$checkoutId/receipt-image",
        "/api/v1/user/payments/receipt-deliveries/$deliveryId/proof-image" -> 200 to "PNGDATA"
        "/api/v1/user/payments/receipt-deliveries" -> 200 to """{
            "success":true,
            "data":[{"deliveryId":"$deliveryId","receiptKind":"Fine","receiptId":"55","sentByName":"Librarian",
                     "deliveryChannel":"InApp","emailStatus":"NotRequested","messageNote":"Verified payment",
                     "hasStaffProofImage":true,"recordNumber":"OR-55","amountPhp":50,"paymentMethod":"GCash","gcashReference":"9001234567890"}]
        }"""
        "/api/v1/user/payments/transactions" -> 200 to """{"success":true,"data":{"items":[],"pagination":{"page":1,"limit":25,"total":0}}}"""
        "/api/v1/fines/me" -> 200 to """{"success":true,"data":{"items":[]}}"""
        "/api/v1/fines/receipts", "/api/v1/user/service-charges", "/api/v1/printing/requests" -> 200 to """{"success":true,"data":[]}"""
        "/api/v1/clearance/me" -> 200 to """{"success":true,"data":{"status":"Cleared"}}"""
        "/api/v1/borrow/cart-state" -> 200 to """{"success":true,"data":{"outstandingBalance":0}}"""
        else -> 404 to """{"success":false,"message":"Not found"}"""
    }

    @Test
    fun loadGcashOptionsCachesOptionsAndClearsOnLogout() = runBlocking {
        val opts = repository.loadGcashOptions(PaymentKind.Fine, 12)
        assertNotNull(opts)
        assertEquals(GcashCheckoutMode.Both, opts?.checkoutMode)
        assertTrue(opts?.mockAutoVerify == true)
        assertEquals(5000L, repository.gcashOptionsByTarget[PaymentTargetKey(PaymentKind.Fine, 12)]?.options?.remainingCentavos)

        repository.logout()
        assertTrue(repository.gcashOptionsByTarget.isEmpty())
    }

    @Test
    fun mockGcashPayValidatesInputsSendsExactBodyAndReloadsOnSettled() = runBlocking {
        assertTrue(runCatching { repository.mockGcashPay(PaymentKind.Fine, 12, "bad", "1234", requestKey) }.exceptionOrNull() is ApiException)
        assertTrue(runCatching { repository.mockGcashPay(PaymentKind.Fine, 12, "09171236315", "12", requestKey) }.exceptionOrNull() is ApiException)
        assertTrue(requests.isEmpty())

        val created = repository.mockGcashPay(PaymentKind.Fine, 12, "+63 917 123 6315", "1234", requestKey)
        assertEquals(checkoutId, created.checkoutId)
        assertEquals("Settled", created.status)

        val body = JsonParser.parseString(postBodies.single { it.first == "/api/v1/user/payments/mock-gcash/pay" }.second).asJsonObject
        assertEquals("Fine", body["kind"].asString)
        assertEquals(12, body["targetId"].asInt)
        assertEquals("09171236315", body["mobileNumber"].asString)
        assertEquals("1234", body["pin"].asString)
        assertEquals(requestKey, body["requestKey"].asString)

        assertTrue(requests.any { it.startsWith("GET /api/v1/fines/me") })
        assertTrue(requests.any { it.startsWith("GET /api/v1/user/payments/transactions") })

        val png = repository.loadMockGcashReceiptPng(checkoutId, download = true)
        assertArrayEquals("PNGDATA".toByteArray(), png)
        assertTrue(requests.any { it == "GET /api/v1/user/payments/mock-gcash/$checkoutId/receipt-image?download=1" })
    }

    @Test
    fun checkReferenceSubmitAndCancelGcashReceiptEnforceGuards() = runBlocking {
        val invalid = repository.checkGcashReference("123")
        assertFalse(invalid.valid)
        assertTrue(requests.isEmpty())

        val valid = repository.checkGcashReference("Ref. No. 9001 234 567890")
        assertTrue(valid.valid)
        assertTrue(valid.available)
        assertEquals("9001234567890", valid.reference)

        assertTrue(
            runCatching {
                repository.submitGcashReceipt(
                    PaymentKind.Fine, 12, "9001234567890", null, requestKey, "r.pdf", "application/pdf", byteArrayOf(1),
                )
            }.exceptionOrNull() is ApiException,
        )

        val submitted = repository.submitGcashReceipt(
            PaymentKind.Fine, 12, "9001234567890", "09171236315", requestKey, "r.png", "image/png", byteArrayOf(1, 2, 3),
        )
        assertEquals(submissionId, submitted.submissionId)
        assertEquals("Pending", submitted.reviewStatus)

        val cancelled = repository.cancelGcashSubmission(submissionId, PaymentKind.Fine, 12)
        assertEquals("Cancelled", cancelled.reviewStatus)
    }

    @Test
    fun receiptDeliveriesLoadDownloadProofAndClearOnLogout() = runBlocking {
        repository.loadReceiptDeliveries()
        assertEquals(1, repository.receiptDeliveries.size)
        assertEquals("OR-55", repository.receiptDeliveries.single().recordNumber)

        val proof = repository.loadReceiptDeliveryProofImage(deliveryId)
        assertArrayEquals("PNGDATA".toByteArray(), proof)

        repository.logout()
        assertTrue(repository.receiptDeliveries.isEmpty())
    }
}
