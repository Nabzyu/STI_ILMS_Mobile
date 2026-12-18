package com.example.stismartlib

import androidx.compose.runtime.snapshots.Snapshot
import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.TransactionFilter
import com.example.stismartlib.data.models.TransactionMeta
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/** PAY-04: the Transactions list contract against the fake server; no real network calls. */
class TransactionsContractTest {
    private lateinit var repository: LibraryRepository
    private val requests = ConcurrentLinkedQueue<String>()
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
        override = { null }
        ApiClient.apiOverride = routedLibraryApi(
            onRequest = { requests.add("${it.method} ${it.url.encodedPath}${it.url.encodedQuery?.let { q -> "?$q" }.orEmpty()}") },
            reply = { override(it) ?: defaultReply(it) },
        )
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
    }

    private fun onlineRow(id: String) = """
        {"id":"$id","channel":"Online","kind":"Printing","description":"Print job","reference":"PAY-1",
         "method":"GCash","status":"Succeeded","date":"2026-12-01T01:00:00.000Z","amountCentavos":1515,
         "principalCentavos":1500,"feeCentavos":15,"receiptId":88,
         "payment":{"paymentId":"$paymentId","kind":"Printing","state":"Succeeded","receiptId":88,
                    "principalCentavos":1500,"feeCentavos":15,"totalCentavos":1515}}
    """.trimIndent()

    private fun onsiteRow(id: String) = """
        {"id":"$id","channel":"Onsite","kind":"Other","description":"Service","reference":"OR-1",
         "method":"Cash","status":"Issued","date":null,"amountCentavos":5000,
         "principalCentavos":5000,"feeCentavos":0,"receiptId":42,"payment":null}
    """.trimIndent()

    private fun defaultReply(request: Request): Pair<Int, String> = when (request.url.encodedPath) {
        "/api/v1/user/payments/sync" -> 200 to """{"success":true,"data":{"checked":0,"failed":0}}"""
        else -> when (request.url.queryParameter("page")) {
            "2" -> 200 to page(2, 12, listOf(onsiteRow("t-2"), onsiteRow("t-3")))
            else -> 200 to page(1, 12, listOf(onlineRow("t-1"), onsiteRow("t-2")))
        }
    }

    private fun page(page: Int, limit: Int, rows: List<String>, total: Int = 13) =
        """{"success":true,"data":{"items":[${rows.joinToString(",")}],"pagination":{"page":$page,"limit":$limit,"total":$total}}}"""

    @Test
    fun firstPageSendsFilterQueryAndMapsOnlineAndOnsiteRows() = runBlocking {
        repository.loadTransactions()

        assertEquals(listOf("GET /api/v1/user/payments/transactions?channel=all&search=&page=1"), requests.toList())
        val (online, onsite) = repository.transactions
        assertEquals("t-1", online.id)
        assertEquals(PaymentKind.Printing, online.kind)
        assertEquals("PAY-1", online.reference)
        assertEquals("GCash", online.method)
        assertEquals(1515L, online.amountCentavos)
        assertEquals(15L, online.feeCentavos)
        assertEquals(88L, online.receiptId)
        assertEquals(paymentId, online.payment?.paymentId)
        assertNull(onsite.payment)
        assertNull(onsite.date)
        assertEquals(42L, onsite.receiptId)
        assertEquals(13, repository.transactionsTotal)
        assertEquals(1, repository.transactionsCursor.page)
        assertEquals("all|all|", repository.transactionsCursor.query)
    }

    @Test
    fun signedOutMakesZeroRequests() = runBlocking {
        repository.session = LibrarySession(isAuthenticated = false)
        repository.loadTransactions()
        assertTrue(requests.isEmpty())
        assertTrue(repository.transactions.isEmpty())
    }

    @Test
    fun logoutEmptiesListCursorTotalFilterAndError() = runBlocking {
        repository.loadTransactions()
        assertFalse(repository.transactions.isEmpty())

        repository.logout()

        assertTrue(repository.transactions.isEmpty())
        assertEquals(0, repository.transactionsCursor.page)
        assertEquals(0, repository.transactionsTotal)
        assertNull(repository.transactionsSummary)
        assertEquals("all|all|", repository.transactionsFilter.key)
        assertNull(repository.transactionsError)
    }

    @Test
    fun loadMoreAppendsDropsRepeatedIdsAndStopsOnTheLastPage() = runBlocking {
        repository.loadTransactions()
        assertTrue(repository.transactionsCursor.hasMore)

        repository.loadMoreTransactions()

        assertEquals(listOf("t-1", "t-2", "t-3"), repository.transactions.map { it.id })
        assertFalse(repository.transactionsCursor.hasMore)
        assertEquals(2, repository.transactionsCursor.page)
        requests.clear()
        repository.loadMoreTransactions()
        assertTrue(requests.isEmpty())
    }

    @Test
    fun changingTheFilterReplacesTheListFromPageOne() = runBlocking {
        repository.loadTransactions()
        repository.loadMoreTransactions()
        requests.clear()

        repository.loadTransactions(TransactionFilter("Online", "OR-1", "paid"))

        assertEquals(
            listOf("GET /api/v1/user/payments/transactions?channel=Online&search=OR-1&page=1&status=paid"),
            requests.toList(),
        )
        assertEquals(listOf("t-1", "t-2"), repository.transactions.map { it.id })
        assertEquals("Online|paid|OR-1", repository.transactionsCursor.query)
        assertEquals("Online|paid|OR-1", repository.transactionsFilter.key)
    }

    @Test
    fun loadMoreIsIgnoredWhileTheFilterDiffersFromTheLoadedOne() = runBlocking {
        repository.loadTransactions()
        repository.setTransactionsFilter(TransactionFilter("Onsite", ""))
        requests.clear()

        repository.loadMoreTransactions()

        assertTrue(requests.isEmpty())
    }

    @Test
    fun syncRunsBeforeTheListOnlyWhenAsked() = runBlocking {
        repository.loadTransactions(syncFirst = true)
        assertEquals(
            listOf(
                "POST /api/v1/user/payments/sync",
                "GET /api/v1/user/payments/transactions?channel=all&search=&page=1",
            ),
            requests.toList(),
        )

        requests.clear()
        repository.loadTransactions()
        repository.loadMoreTransactions()
        repository.loadTransactions(TransactionFilter("Online", ""))
        assertTrue(requests.toString(), requests.none { it.startsWith("POST ") })
    }

    @Test
    fun aSlowerOlderLoadNeverOverwritesANewerOne() {
        val aStarted = CountDownLatch(1)
        val aRelease = CountDownLatch(1)
        override = { request ->
            if (request.url.queryParameter("search") == "old") {
                aStarted.countDown()
                aRelease.await(10, TimeUnit.SECONDS)
                200 to page(1, 12, listOf(onlineRow("old-1")), total = 1)
            } else {
                null
            }
        }
        runBlocking {
            val a = launch(Dispatchers.Default) {
                runCatching { repository.loadTransactions(TransactionFilter("all", "old")) }
            }
            assertTrue(aStarted.await(10, TimeUnit.SECONDS))
            repository.loadTransactions(TransactionFilter("all", "new"))
            aRelease.countDown()
            a.join()
        }

        assertEquals(listOf("t-1", "t-2"), repository.transactions.map { it.id })
        assertEquals("all|all|new", repository.transactionsCursor.query)
    }

    @Test
    fun aLateReplyAfterLogoutLeavesTheListEmpty() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        override = { request ->
            if (request.url.encodedPath.endsWith("/transactions")) {
                started.countDown()
                release.await(10, TimeUnit.SECONDS)
                200 to page(1, 12, listOf(onlineRow("late-1")))
            } else {
                null
            }
        }
        runBlocking {
            val job = launch(Dispatchers.Default) { runCatching { repository.loadTransactions() } }
            assertTrue(started.await(10, TimeUnit.SECONDS))
            repository.logout()
            release.countDown()
            job.join()
        }

        assertTrue(repository.transactions.isEmpty())
        assertEquals(0, repository.transactionsCursor.page)
    }

    @Test
    fun signedOutLoadAndSetTransactionsFilterDoNotWriteFilter() = runBlocking {
        repository.loadTransactions(TransactionFilter("Online", "first-account"))
        repository.logout()
        requests.clear()

        repository.setTransactionsFilter(TransactionFilter("Onsite", "leaked-search"))
        repository.loadTransactions(TransactionFilter("Online", "leaked-load"))

        assertEquals(TransactionFilter(), repository.transactionsFilter)
        assertTrue(requests.toString(), requests.none { it.contains("/user/payments/") })
    }

    @Test
    fun setTransactionsFilterBlockedAcrossAccountSwitchDoesNotLeakPreviousAccountsSearch() {
        val started = CountDownLatch(1)
        lateinit var writer: Thread
        synchronized(repository.auth.sessionWriteLock) {
            writer = Thread {
                started.countDown()
                repository.setTransactionsFilter(TransactionFilter("Online", "account-1-secret"))
            }
            writer.start()
            assertTrue(started.await(5, TimeUnit.SECONDS))
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
            while (writer.state != Thread.State.BLOCKED && System.nanoTime() < deadline) {
                Thread.yield()
            }
            assertEquals(Thread.State.BLOCKED, writer.state)
            repository.logout()
            repository.session = LibrarySession(isAuthenticated = true, accountId = 2, schoolId = "TEST0002")
        }
        writer.join(5_000)
        assertFalse(writer.isAlive)
        assertEquals(TransactionFilter(), repository.transactionsFilter)
    }

    @Test
    fun loadTransactionsBlockedAcrossLogoutDoesNotWriteFilterOrFetch() = runBlocking {
        val job = synchronized(repository.auth.sessionWriteLock) {
            val pending = launch(Dispatchers.Default) {
                repository.loadTransactions(TransactionFilter("Online", "account-1-secret"))
            }
            Thread.sleep(50)
            repository.logout()
            pending
        }
        job.join()

        assertEquals(TransactionFilter(), repository.transactionsFilter)
        assertTrue(requests.toString(), requests.none { it.contains("/user/payments/") })
    }

    @Test
    fun loadTransactionsReplacesListAtomicallyWithoutExposingEmptyState() = runBlocking {
        repository.loadTransactions()
        assertEquals(listOf("t-1", "t-2"), repository.transactions.map { it.id })

        val observedEmpty = AtomicBoolean(false)
        val running = AtomicBoolean(true)
        val observerHandle = Snapshot.registerApplyObserver { applied, _ ->
            if (repository.transactions in applied && repository.transactions.isEmpty()) {
                observedEmpty.set(true)
            }
        }
        val reader = Thread {
            while (running.get()) {
                if (repository.transactions.isEmpty()) observedEmpty.set(true)
            }
        }
        reader.start()
        try {
            repeat(30) {
                repository.loadTransactions()
            }
        } finally {
            running.set(false)
            reader.join(5_000)
            observerHandle.dispose()
        }

        assertFalse("Concurrent reader or snapshot observer saw an empty transactions list during refresh", observedEmpty.get())
        assertEquals(listOf("t-1", "t-2"), repository.transactions.map { it.id })
    }

    @Test
    fun polymorphicMainRowsParseSummaryMetadataAndProofFieldsWithoutFakePaymentRecords() = runBlocking {
        override = { request ->
            if (request.url.encodedPath.endsWith("/transactions")) {
                200 to """{
                    "success":true,
                    "data":{
                        "summary":{"totalRecords":5,"paidCount":2,"paidCentavos":4500,"pendingCount":2,"pendingCentavos":3000,"returnedCount":1},
                        "items":[
                            {"id":"GCash:sub-1","channel":"Online","kind":"Fine","description":"Library fine (GCash)","reference":"9001234567890",
                             "method":"GCash","status":"Rejected","date":"2026-12-10T01:00:00.000Z","amountCentavos":2000,"principalCentavos":2000,"feeCentavos":0,
                             "receiptId":null,"receiptDeliveryId":"del-1","receiptSentAt":"2026-12-10T02:00:00.000Z","hasStaffProofImage":true,
                             "payment":{"gcashSubmission":true,"submissionId":"sub-1","reviewStatus":"Rejected","reviewNote":"Screenshot is blurry.","gcashReference":"9001234567890"}},
                            {"id":"MockGCash:chk-1","channel":"Online","kind":"Printing","description":"Printing payment (GCash receipt)","reference":"9009876543210",
                             "method":"GCash","status":"ReceiptGenerated","date":"2026-12-10T01:05:00.000Z","amountCentavos":1000,"principalCentavos":1000,"feeCentavos":0,
                             "receiptId":null,"payment":{"mockGcashCheckout":true,"checkoutId":"chk-1","kind":"Printing","targetId":9,"status":"ReceiptGenerated","gcashReference":"9009876543210"}},
                            {"id":"Refund:ref-1","channel":"Online","kind":"PrintingRefund","description":"Printing refund (GCash)","reference":"RF-20261210-000001",
                             "method":"GCash","status":"Completed","date":"2026-12-10T01:10:00.000Z","amountCentavos":1500,"principalCentavos":1500,"feeCentavos":0,
                             "receiptId":null,"payment":{"printingRefund":true,"refundId":"ref-1","requestId":9,"refundStatus":"Completed"}},
                            {"id":"PrintRequest:9","channel":"Onsite","kind":"Printing","description":"essay.pdf","reference":"PRINT-REQ-9",
                             "method":"Cash","status":"Unpaid","date":"2026-12-10T01:15:00.000Z","amountCentavos":1000,"principalCentavos":1000,"feeCentavos":0,
                             "receiptId":null,"payment":{"printRequest":true,"requestId":9,"jobStatus":"Pending","paymentStatus":"Unpaid","preferredMethod":"Cash"}},
                            {"id":"FineCharge:4","channel":"Onsite","kind":"Fine","description":"Overdue library fine","reference":"FINE-4",
                             "method":"Unpaid","status":"Unpaid","date":"2026-12-10T01:20:00.000Z","amountCentavos":500,"principalCentavos":500,"feeCentavos":0,
                             "receiptId":null,"payment":{"openCharge":true,"chargeKind":"Fine","targetId":4,"paymentStatus":"Unpaid"}}
                        ],
                        "pagination":{"page":1,"limit":25,"total":5}
                    }
                }"""
            } else {
                null
            }
        }

        repository.loadTransactions()

        assertEquals(5, repository.transactions.size)
        assertEquals(5, repository.transactionsSummary?.totalRecords)
        assertEquals(4500L, repository.transactionsSummary?.paidCentavos)
        assertEquals(1, repository.transactionsSummary?.returnedCount)
        assertTrue(repository.transactions.all { it.payment == null })

        val gcash = repository.transactions[0]
        assertEquals("del-1", gcash.receiptDeliveryId)
        assertTrue(gcash.hasStaffProofImage)
        assertEquals(
            TransactionMeta.GcashSubmission("sub-1", "Rejected", "Screenshot is blurry.", "9001234567890"),
            gcash.meta,
        )

        val mock = repository.transactions[1]
        assertEquals(
            TransactionMeta.MockGcashCheckout("chk-1", PaymentKind.Printing, 9, "ReceiptGenerated", "9009876543210"),
            mock.meta,
        )

        val refund = repository.transactions[2]
        assertEquals(PaymentKind.PrintingRefund, refund.kind)
        assertEquals(TransactionMeta.PrintingRefund("ref-1", 9, "Completed"), refund.meta)

        val printReq = repository.transactions[3]
        assertEquals(TransactionMeta.PrintRequest(9, "Pending", "Unpaid", "Cash"), printReq.meta)

        val openCharge = repository.transactions[4]
        assertEquals(TransactionMeta.OpenCharge(PaymentKind.Fine, 4, "Unpaid"), openCharge.meta)
    }
}
