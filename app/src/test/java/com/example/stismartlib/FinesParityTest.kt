package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.FineRecord
import com.example.stismartlib.data.models.FineStatus
import com.example.stismartlib.data.models.FineSummary
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentTargetKey
import com.example.stismartlib.data.models.ServiceCharge
import com.example.stismartlib.data.models.ServiceChargeReceipt
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.ui.dashboard.account.isViolationFine
import com.example.stismartlib.ui.dashboard.account.unpaidPaymentTargetSnapshots
import com.example.stismartlib.ui.format.formatManilaDateTime
import com.example.stismartlib.ui.format.formatPeso
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun violationFinesSplitFromBookFinesLikeTheWeb() {
        val items = """[
            {"id":"a","fineId":1,"type":"overdue","typeLabel":"Overdue fine","title":"Test Book One","balance":50.0},
            {"id":"v1","fineId":3,"type":"Infraction","typeLabel":"Noise","title":"Noise in reading area","balance":20.0},
            {"id":"b","fineId":2,"type":"lost","typeLabel":"Lost book","title":"Test Book Two","balance":50.0},
            {"id":"v2","fineId":4,"type":"other","typeLabel":"Library VIOLATION fine","title":"Food inside","balance":10.0}
        ]"""
        serve(finesReply("", items))

        runBlocking { repository.loadFines() }

        val (violations, bookFines) = repository.fines.partition { it.isViolationFine() }
        assertEquals(listOf("v1", "v2"), violations.map { it.id })
        assertEquals(listOf("a", "b"), bookFines.map { it.id })
    }

    @Test
    fun rowsKeepTheWebFields() {
        serve(finesReply("", twoItems))

        runBlocking { repository.loadFines() }

        val first = repository.fines.first()
        assertEquals("Overdue fine", first.typeLabel)
        assertEquals(40.0, first.paid, 0.0)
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

    @Test
    fun loadFinesPreservesOnlinePaymentFields() {
        val paymentItems = """[
            {"id":"fine-1","fineId":12,"type":"overdue","typeLabel":"Overdue fine","title":"Clean Code","reason":"Late return",
             "assessed":100.0,"paid":25.0,"adjusted":0.0,"balance":75.0,"status":"Partially Paid",
             "occurredAt":"2026-11-20T02:26:00.000Z","paymentAllowed":true,"localPaymentId":"11111111-1111-4111-8111-111111111111"},
            {"id":"lost-42","fineId":null,"lostBookReportId":42,"type":"lost","typeLabel":"Replacement charge","title":"Design Patterns","reason":"Lost copy",
             "assessed":850.0,"paid":0.0,"adjusted":0.0,"balance":850.0,"status":"Unpaid",
             "occurredAt":"2026-11-21T02:26:00.000Z","paymentAllowed":true,"localPaymentId":null},
            {"id":"accruing-9","fineId":9,"type":"overdue","typeLabel":"Overdue fine","title":"Refactoring","reason":"Still checked out",
             "assessed":20.0,"paid":0.0,"adjusted":0.0,"balance":20.0,"status":"Accruing",
             "occurredAt":"2026-11-22T02:26:00.000Z","paymentAllowed":false,"localPaymentId":""}
        ]"""
        serve(finesReply("", paymentItems))

        runBlocking { repository.loadFines() }

        assertEquals(3, repository.fines.size)
        val fine = repository.fines[0]
        assertEquals(12, fine.fineId)
        assertNull(fine.lostBookReportId)
        assertTrue(fine.paymentAllowed)
        assertEquals("11111111-1111-4111-8111-111111111111", fine.localPaymentId)

        val lost = repository.fines[1]
        assertNull(lost.fineId)
        assertEquals(42, lost.lostBookReportId)
        assertTrue(lost.paymentAllowed)
        assertNull(lost.localPaymentId)

        val accruing = repository.fines[2]
        assertEquals(9, accruing.fineId)
        assertFalse(accruing.paymentAllowed)
        assertNull(accruing.localPaymentId)
    }

    @Test
    fun loadServiceChargesPreservesReceiptsInServerOrder() {
        val withReceiptsJson = """{"success":true,"data":[{"chargeId":19,"description":"Library card replacement","assessed":150.0,"paid":100.0,"balance":50.0,"status":"Partially Paid","receipts":[
            {"servicePaymentId":101,"receiptNumber":"OR-2026-0001","amountPaid":60.0,"status":"Issued","receivedAt":"2026-11-20T03:00:00.000Z"},
            {"servicePaymentId":102,"receiptNumber":"OR-2026-0002","amountPaid":40.0,"status":"Issued","receivedAt":"2026-11-21T03:00:00.000Z"}
        ]}]}"""
        ApiClient.apiOverride = routedLibraryApi { request ->
            if (request.url.encodedPath == "/api/v1/user/service-charges") 200 to withReceiptsJson else 404 to """{"success":false}"""
        }

        runBlocking { repository.loadServiceCharges() }

        assertEquals(1, repository.serviceCharges.size)
        assertEquals(
            listOf(
                ServiceChargeReceipt(
                    servicePaymentId = 101L,
                    receiptNumber = "OR-2026-0001",
                    amountPaid = 60.0,
                    status = "Issued",
                    receivedAt = "2026-11-20T03:00:00.000Z",
                ),
                ServiceChargeReceipt(
                    servicePaymentId = 102L,
                    receiptNumber = "OR-2026-0002",
                    amountPaid = 40.0,
                    status = "Issued",
                    receivedAt = "2026-11-21T03:00:00.000Z",
                ),
            ),
            repository.serviceCharges.first().receipts,
        )
    }

    @Test
    fun loadServiceChargeReceiptPdfCallsExactUserRoute() {
        val paths = ConcurrentLinkedQueue<String>()
        val pdfBytes = "%PDF-1.4\n%service-charge-receipt".toByteArray()
        ApiClient.apiOverride = routedLibraryApi(onRequest = { request ->
            paths.add("${request.method} ${request.url.encodedPath}")
        }) { request ->
            if (request.url.encodedPath == "/api/v1/user/service-charges/receipts/101/pdf") {
                200 to String(pdfBytes)
            } else {
                404 to """{"success":false}"""
            }
        }

        val downloaded = runBlocking { repository.loadServiceChargeReceiptPdf(101L) }

        assertArrayEquals(pdfBytes, downloaded)
        assertEquals(listOf("GET /api/v1/user/service-charges/receipts/101/pdf"), paths.toList())
    }

    @Test
    fun unpaidPaymentTargetSnapshotsTrackBalanceChangesForOptionsRefresh() {
        val initialFines = listOf(
            FineRecord(
                id = "fine-12",
                bookTitle = "Clean Code",
                amount = 100.0,
                reason = "Overdue",
                dateIssued = "2026-12-01",
                paymentStatus = FineStatus.UNPAID,
                paymentDate = null,
                assessed = 100.0,
                paid = 0.0,
                balance = 100.0,
                fineId = 12,
                paymentAllowed = true,
            ),
        )
        val initialCharges = listOf(
            ServiceCharge(
                id = "19",
                description = "ID lace",
                assessed = 80.0,
                paid = 0.0,
                balance = 80.0,
                status = "Unpaid",
            ),
            ServiceCharge(
                id = "20",
                description = "Cancelled charge",
                assessed = 50.0,
                paid = 0.0,
                balance = 50.0,
                status = "Cancelled",
            ),
        )

        val beforePartial = unpaidPaymentTargetSnapshots(initialFines, initialCharges)
        assertEquals(
            listOf(
                PaymentTargetKey(PaymentKind.Fine, 12) to 100.0,
                PaymentTargetKey(PaymentKind.Other, 19) to 80.0,
            ),
            beforePartial,
        )

        val afterPartialFines = listOf(initialFines[0].copy(paid = 60.0, balance = 40.0, statusLabel = "Partially Paid"))
        val afterPartial = unpaidPaymentTargetSnapshots(afterPartialFines, initialCharges)
        assertFalse("Balance drop must change snapshot key so FinesScreen refreshes options", beforePartial == afterPartial)
        assertEquals(
            listOf(
                PaymentTargetKey(PaymentKind.Fine, 12) to 40.0,
                PaymentTargetKey(PaymentKind.Other, 19) to 80.0,
            ),
            afterPartial,
        )
    }
}
