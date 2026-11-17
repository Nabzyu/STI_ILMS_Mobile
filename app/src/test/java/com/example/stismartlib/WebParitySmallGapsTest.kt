package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.borrowReceiptMessage
import com.example.stismartlib.data.models.FineStatus
import com.example.stismartlib.data.toFineRecord
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.network.dto.BorrowReceiptItemDto
import com.example.stismartlib.network.dto.BorrowRequestReceiptDto
import com.example.stismartlib.network.dto.FineListDto
import com.example.stismartlib.network.dto.FineObligationDto
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.ui.dashboard.DashboardRoute
import com.example.stismartlib.ui.dashboard.catalog.cartShelfLabel
import com.example.stismartlib.ui.dashboard.notifications.notificationDashboardRoute
import com.example.stismartlib.ui.dashboard.printing.docxConversionNote
import com.example.stismartlib.ui.dashboard.printing.largePrintJobNote
import com.example.stismartlib.ui.dashboard.printing.printCopiesError
import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/** Small web-parity gaps: duplicate-submit protection, receipt text, cart row shelf label and friends. */
class WebParitySmallGapsTest {
    private lateinit var repository: LibraryRepository
    private val bodies = ConcurrentHashMap<String, CopyOnWriteArrayList<com.google.gson.JsonObject>>()
    private val failing = ConcurrentHashMap<String, Boolean>()
    private val borrowPath = "/api/v1/borrow/submit-request"
    private val reservePath = "/api/v1/reservations/request"

    @Before
    fun setUp() {
        val store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        bodies.clear()
        failing.clear()
        ApiClient.apiOverride = routedLibraryApi(onRequest = ::capture, reply = ::reply)
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun capture(request: Request) {
        if (request.method != "POST") return
        val buffer = Buffer()
        request.body?.writeTo(buffer)
        val json = JsonParser.parseString(buffer.readUtf8()).asJsonObject
        bodies.getOrPut(request.url.encodedPath) { CopyOnWriteArrayList() }.add(json)
    }

    private fun reply(request: Request): Pair<Int, String> {
        val path = request.url.encodedPath
        return when (path) {
            borrowPath, reservePath ->
                if (failing[path] == true) {
                    500 to """{"success":false,"code":"SERVER_ERROR","message":"Try again"}"""
                } else {
                    200 to """{"success":true,"data":{"instructions":"ok"}}"""
                }
            "/api/v1/borrowing/history", "/api/v1/reservations" -> 200 to """{"success":true,"data":{"items":[]}}"""
            else -> 404 to ""
        }
    }

    private fun book(id: String, shelf: String = "T-1", callNumber: String = "") = Book(
        id = id,
        title = "Test Book $id",
        author = "Test Author",
        isbn = "000$id",
        category = "Test",
        yearPublished = 2020,
        publisher = "Test Press",
        shelfLocation = shelf,
        availableCopies = 1,
        totalCopies = 1,
        description = "Synthetic test book.",
        callNumber = callNumber,
    )

    private fun ids(path: String) = bodies.getValue(path).map { it.get("requestId").asString }

    @Test
    fun failedCartCheckoutRetriesWithTheSameRequestId() {
        repository.addToCart(book("1"))
        failing[borrowPath] = true
        // A 500 must surface as ApiException with no automatic retry: exactly one POST per call.
        assertThrows(ApiException::class.java) { runBlocking { repository.submitBorrowCart() } }
        assertEquals(1, bodies.getValue(borrowPath).size)
        failing[borrowPath] = false

        runBlocking { repository.submitBorrowCart() }

        val (first, second) = ids(borrowPath)
        assertEquals(first, second)
        assertTrue(Regex("^[A-Za-z0-9_-]{16,64}$").matches(first))
        assertEquals(listOf(1), bodies.getValue(borrowPath).last().getAsJsonArray("title_ids").map { it.asInt })
    }

    @Test
    fun successOrAChangedSelectionStartsANewRequestId() {
        repository.addToCart(book("1"))
        runBlocking { repository.submitBorrowCart() }
        repository.addToCart(book("1"))
        runBlocking { repository.submitBorrowCart() }
        val (afterSuccessA, afterSuccessB) = ids(borrowPath)
        assertNotEquals(afterSuccessA, afterSuccessB)

        bodies.clear()
        repository.addToCart(book("1"))
        failing[borrowPath] = true
        assertThrows(ApiException::class.java) { runBlocking { repository.submitBorrowCart() } }
        failing[borrowPath] = false
        repository.addToCart(book("2"))
        runBlocking { repository.submitBorrowCart() }
        val (failed, changed) = ids(borrowPath)
        assertNotEquals(failed, changed)
    }

    @Test
    fun failedReserveRetriesWithTheSameRequestIdAndSuccessResetsIt() {
        failing[reservePath] = true
        assertThrows(ApiException::class.java) { runBlocking { repository.reserveBook(book("3")) } }
        failing[reservePath] = false
        runBlocking { repository.reserveBook(book("3")) }
        runBlocking { repository.reserveBook(book("3")) }

        val (failed, retry, later) = ids(reservePath)
        assertEquals(failed, retry)
        assertNotEquals(retry, later)
        assertEquals(3, bodies.getValue(reservePath).first().get("bookTitleId").asInt)
    }

    @Test
    fun signOutClearsThePendingRequestIds() {
        repository.addToCart(book("1"))
        failing[borrowPath] = true
        assertThrows(ApiException::class.java) { runBlocking { repository.submitBorrowCart() } }
        failing[borrowPath] = false
        repository.logout()
        repository.addToCart(book("1"))

        runBlocking { repository.submitBorrowCart() }

        val (failed, afterSignOut) = ids(borrowPath)
        assertNotEquals(failed, afterSignOut)
    }

    @Test
    fun receiptListsEachBookAndTheRequestId() {
        val receipt = BorrowRequestReceiptDto(
            requestGroupId = "grp-1",
            instructions = "Sent to the library desk.",
            items = listOf(
                BorrowReceiptItemDto(title = "Book A", statusLabel = "Awaiting handover"),
                BorrowReceiptItemDto(title = "Book B"),
                BorrowReceiptItemDto(statusLabel = "Ignored"),
            ),
        )

        assertEquals(
            "Sent to the library desk.\n\n• Book A · Awaiting handover\n• Book B\n\nRequest: grp-1",
            borrowReceiptMessage(receipt),
        )
        assertEquals("Claim at the desk", borrowReceiptMessage(BorrowRequestReceiptDto(instructions = "Claim at the desk")))
        assertEquals(
            "Your borrow request was submitted. Claim the books at the library desk.",
            borrowReceiptMessage(BorrowRequestReceiptDto()),
        )
    }

    @Test
    fun fineRowKeepsAssessedPaidPlusAdjustedAndBalance() {
        val json = """{"items":[{"id":"OVD-1","type":"Overdue","title":"Book A","reason":"2 days late",
            "assessed":50,"paid":20,"adjusted":5,"balance":25,"status":"Unpaid","occurredAt":"2026-11-01T08:00:00Z"}]}"""

        val fine = Gson().fromJson(json, FineListDto::class.java).items.orEmpty().single().toFineRecord()

        assertEquals("Overdue", fine.type)
        assertEquals(50.0, fine.assessed, 0.001)
        assertEquals(25.0, fine.paid, 0.001)
        assertEquals(25.0, fine.amount, 0.001)
        assertEquals(FineStatus.UNPAID, fine.paymentStatus)
        assertEquals("Book A", fine.bookTitle)
    }

    @Test
    fun olderFinePayloadsStillMap() {
        val old = FineObligationDto(balance = 10.0).toFineRecord()
        assertEquals(10.0, old.assessed, 0.001)
        assertEquals(0.0, old.paid, 0.001)
        assertEquals(10.0, old.amount, 0.001)
        assertEquals("", old.type)

        val paid = FineObligationDto(type = "Lost Book", assessed = 300.0, paid = 300.0, balance = 0.0, status = "Paid").toFineRecord()
        assertEquals(FineStatus.PAID, paid.paymentStatus)
        assertEquals(300.0, paid.paid, 0.001)
        assertEquals("Lost Book", paid.bookTitle)
    }

    @Test
    fun printCopiesAcceptOneToHundredWithTheWebError() {
        val error = "Enter a whole number from 1 to 100 copies."
        listOf("", "1", "100").forEach { assertNull(it, printCopiesError(it)) }
        listOf("0", "101").forEach { assertEquals(it, error, printCopiesError(it)) }
    }

    @Test
    fun largePrintJobNoteStartsAtSixtyCopies() {
        val note = "Large print job. Library staff will check paper stock before starting."
        listOf("59", "101", "").forEach { assertNull(it, largePrintJobNote(it)) }
        listOf("60", "100").forEach { assertEquals(it, note, largePrintJobNote(it)) }
    }

    @Test
    fun docxConversionNoteOnlyWhenTheServerRenamedTheFile() {
        assertEquals("The DOCX will be converted to report.pdf for printing.", docxConversionNote("report.docx", "report.pdf"))
        assertNull(docxConversionNote("report.pdf", "report.pdf"))
        assertNull(docxConversionNote("report.docx", null))
        assertNull(docxConversionNote("report.docx", ""))
    }

    @Test
    fun libraryNotificationLinksOpenTheCatalog() {
        assertEquals(DashboardRoute.BookCatalog.route, notificationDashboardRoute("/student/library"))
        assertEquals(DashboardRoute.BookCatalog.route, notificationDashboardRoute("/faculty/library?tab=new"))
    }

    @Test
    fun cartShelfLabelFallsBackToCallNumberThenPending() {
        assertEquals("A-1", cartShelfLabel(book("1", shelf = "A-1")))
        assertEquals("QA76", cartShelfLabel(book("1", shelf = "—", callNumber = "QA76")))
        assertEquals("Shelf pending", cartShelfLabel(book("1", shelf = "", callNumber = "")))
    }
}
