package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.StatusTone
import com.example.stismartlib.data.bookAvailabilityMessage
import com.example.stismartlib.data.bookAvailabilityTone
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.catalogCopyLocation
import com.example.stismartlib.data.models.catalogEditionLine
import com.example.stismartlib.data.models.catalogFileUrl
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue

/** UIX-02: the web's availability words and tones, and the extra fields on the book overview reply. */
class BookAvailabilityTest {
    private lateinit var repository: LibraryRepository
    private val paths = ConcurrentLinkedQueue<String>()

    @Before
    fun setUp() {
        val store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        paths.clear()
        ApiClient.apiOverride = routedLibraryApi(onRequest = { paths.add(it.url.encodedPath) }, reply = ::reply)
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""

    private fun reply(request: Request): Pair<Int, String> = when (request.url.encodedPath) {
        "/api/v1/catalog/books/12" -> ok(
            """{"titleId":12,"title":"Synthetic Title","author":"Test Author","totalCopiesCount":3,"availableCopiesCount":0,
            "currentAvailabilityStatus":"Unavailable","currentConditionStatus":"Good","borrowedCopiesCount":2,
            "reservedCopiesCount":1,"copies":[{"copyId":5,"accessionNumber":"ACC-0005","barcode":"BC0005",
            "availability":"Borrowed","condition":"Good","shelf":"A-1","deweyCode":"005.1","deweyDescription":"Programming"},
            {"accessionNumber":"ACC-0006"}]}""",
        )
        "/api/public/catalog/titles/12" -> ok(
            """{"id":12,"kind":"Book","copyrightYear":2008,"edition":"1st","pages":464,"resourceType":"Book",
            "programs":[{"name":"BSIT"}],"courses":[],"synopsis":"S","glossary":"","copyCount":"3","available":"1",
            "copies":[{"id":5,"accession":"ACC-0005","shelf":"A-1","shelfColumn":2,"shelfRow":3,"availability":"Available","deweyCode":null}],
            "files":[{"id":9,"name":"Sample.pdf"}]}""",
        )
        else -> 404 to ""
    }

    @Test
    fun messagesFollowTheWeb() {
        assertNull(bookAvailabilityMessage(available = 2, total = 3, borrowed = 1, reserved = 0))
        assertEquals("No physical copies are recorded.", bookAvailabilityMessage(0, 0, 0, 0))
        assertEquals("All copies are currently borrowed.", bookAvailabilityMessage(0, 3, 3, 0))
        assertEquals("All copies are currently reserved.", bookAvailabilityMessage(0, 2, 0, 2))
        assertEquals("No copies available. Some copies are still borrowed.", bookAvailabilityMessage(0, 3, 1, 1))
        assertEquals("No copies are currently available.", bookAvailabilityMessage(0, 2, 0, 1))
    }

    @Test
    fun tonesFollowTheWeb() {
        assertEquals(StatusTone.Success, bookAvailabilityTone(available = 1, total = 3))
        assertEquals(StatusTone.Error, bookAvailabilityTone(available = 0, total = 0))
        assertEquals(StatusTone.Warning, bookAvailabilityTone(available = 0, total = 3))
    }

    @Test
    fun overviewMapsTheExtraFields() {
        val book = runBlocking { repository.fetchBookOverview("12") }

        requireNotNull(book)
        assertEquals(2, book.borrowedCopies)
        assertEquals(1, book.reservedCopies)
        assertEquals("Good", book.conditionStatus)
        assertEquals("Unavailable", book.availabilityStatus)
        // The copy with no copyId is skipped.
        assertEquals(1, book.copies.size)
        assertEquals("ACC-0005", book.copies[0].accession)
        assertEquals("Programming", book.copies[0].deweyDescription)
    }

    @Test
    fun overviewAlwaysAsksTheServer() {
        repository.books.add(
            Book("12", "Cached", "A", "", "Test", 2020, "P", "S", 1, 3, ""),
        )

        val book = runBlocking { repository.fetchBookOverview("12") }

        assertEquals("Synthetic Title", book?.title)
        assertEquals(listOf("/api/v1/catalog/books/12"), paths.toList())
    }

    @Test
    fun badIdsSendNothing() {
        runBlocking {
            assertNull(repository.fetchBookOverview("abc"))
            assertNull(repository.fetchBookOverview("0"))
            assertNull(repository.fetchBookOverview("-1"))
        }
        assertTrue(paths.isEmpty())
    }

    @Test
    fun publicRecordMaps() {
        val details = runBlocking { repository.fetchCatalogDetails("12") }

        requireNotNull(details)
        assertEquals(3, details.copyCount)
        assertEquals(1, details.available)
        assertEquals(2008, details.copyrightYear)
        assertEquals(listOf("BSIT"), details.programs)
        assertTrue(details.courses.isEmpty())
        assertEquals(1, details.copies.size)
        assertEquals(2, details.copies[0].shelfColumn)
        assertNull(details.copies[0].deweyCode)
        assertEquals("Sample.pdf", details.files.single().name)
        assertEquals(listOf("/api/public/catalog/titles/12"), paths.toList())
    }

    @Test
    fun badDetailIdsSendNothing() {
        runBlocking {
            assertNull(repository.fetchCatalogDetails("abc"))
            assertNull(repository.fetchCatalogDetails("0"))
        }
        assertTrue(paths.isEmpty())
    }

    @Test
    fun copyLocationLine() {
        assertEquals("A-1, Column 1, Row 1 · Available", catalogCopyLocation("A-1", null, null, "Available"))
        assertEquals("B-2, Column 2, Row 3 · Borrowed", catalogCopyLocation("B-2", 2, 3, "Borrowed"))
    }

    @Test
    fun editionLine() {
        assertEquals("Not recorded · Unknown pages", catalogEditionLine(null, null))
        assertEquals("1st · 464 pages", catalogEditionLine("1st", 464))
    }

    @Test
    fun fileLinksUseOnlyTheConfiguredBaseAndAPositiveId() {
        assertEquals(
            "https://example.test/api/public/catalog/files/9",
            catalogFileUrl(9, "https://example.test/"),
        )
        assertNull(catalogFileUrl(0, "https://example.test/"))
        assertNull(catalogFileUrl(-4, "https://example.test/"))
    }
}
