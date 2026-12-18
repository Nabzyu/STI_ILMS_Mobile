package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.PrintQuote
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue

/** CLN-01 safety net: the print size, copies, service-off and submitting-flag guards. */
class PrintingGuardsTest {
    private lateinit var repository: LibraryRepository
    private val paths = ConcurrentLinkedQueue<String>()
    private val quote = PrintQuote(
        pageCount = 1,
        totalSheets = 1,
        calculatedCost = 2.0,
        documentSha256 = "test-sha",
        printableFileName = null,
    )
    private val oversized = ByteArray(4 * 1024 * 1024 + 1)
    private val small = ByteArray(16)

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

    private fun reply(request: Request): Pair<Int, String> = when (request.url.encodedPath) {
        "/api/v1/printing/service-status" -> 200 to
            """{"success":true,"data":{"accepting_requests":false,"unavailable_reason":"Closed for testing"}}"""
        else -> 404 to ""
    }

    private fun quoteWith(bytes: ByteArray, copies: Int) = runBlocking {
        repository.quotePrint(bytes, "test.pdf", "application/pdf", copies, "Black & White", "A4")
    }

    private fun submit() = runBlocking {
        repository.submitPrint(1, "Black & White", "A4", quote, "")
    }

    @Test
    fun quoteRejectsADocumentOver4MbWithoutARequest() {
        assertThrows(ApiException::class.java) { quoteWith(oversized, copies = 1) }

        assertTrue(paths.isEmpty())
    }

    @Test
    fun quoteRejectsCopiesOutsideOneToHundred() {
        assertThrows(ApiException::class.java) { quoteWith(small, copies = 0) }
        assertThrows(ApiException::class.java) { quoteWith(small, copies = 101) }

        assertTrue(paths.isEmpty())
    }

    @Test
    fun submitIsRefusedWhileTheServiceIsNotAccepting() {
        runBlocking { repository.loadPrintServiceStatus() }
        assertFalse(repository.printServiceAccepting)
        assertEquals("Closed for testing", repository.printUnavailableReason)

        assertThrows(ApiException::class.java) { submit() }

        assertEquals(listOf("/api/v1/printing/service-status"), paths.toList())
        assertNotNull(repository.printActionError)
        assertFalse(repository.isPrintSubmitting)
    }

    @Test
    fun submitClearsTheSubmittingFlagAfterAFailure() {
        assertTrue(repository.printServiceAccepting)

        // The stub answers the submit with a 404.
        assertThrows(ApiException::class.java) { submit() }

        assertFalse(repository.isPrintSubmitting)
        assertNotNull(repository.printActionError)
        assertEquals(listOf("/api/v1/printing/requests"), paths.toList())
    }
}
