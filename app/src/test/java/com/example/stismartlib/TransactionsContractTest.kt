package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.PaymentKind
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
            reply = { override(it) ?: (200 to page(1, 2, listOf(onlineRow("t-1"), onsiteRow("t-2")))) },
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
        assertEquals("all|", repository.transactionsCursor.query)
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
        assertEquals("all|", repository.transactionsFilter.key)
        assertNull(repository.transactionsError)
    }
}
