package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.PrintPaperOption
import com.example.stismartlib.data.paperOptionsFrom
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.dto.PrintPricingDto
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.runBlocking
import okhttp3.MultipartBody
import okhttp3.Request
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue

/** The print quote and submit bodies match what the deployed web form sends (live bundle, 2026-11-17). */
class PrintingContractTest {
    private lateinit var repository: LibraryRepository
    private val sent = ConcurrentLinkedQueue<Pair<String, Map<String, String>>>()

    private val quoteReply = """{"success":true,"data":{"analysis_id":"an-1","page_count":3,"total_sheets":6,
        "calculated_cost":12.0,"document_sha256":"sha-1","settings_version":7,"paper_brand_stock_id":4,
        "pricing":{"monoRate":200,"colorRate":500},"needs_review":true}}"""

    @Before
    fun setUp() {
        val store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        sent.clear()
        ApiClient.apiOverride = routedLibraryApi(
            onRequest = { sent.add(it.url.encodedPath to it.multipartFields()) },
        ) { request ->
            when (request.url.encodedPath) {
                "/api/v1/printing/quote" -> 200 to quoteReply
                "/api/v1/printing/requests" -> 200 to """{"success":true,"data":{"request_id":9}}"""
                "/api/v1/printing/pricing" -> 200 to """{"success":true,"data":[
                    {"paper_size":"A4","print_type":"Monochrome","price_per_page":"2.00"},
                    {"paper_size":"A4","print_type":"Colored","price_per_page":5},
                    {"paper_size":"Legal","print_type":"Monochrome","price_per_page":3}]}"""
                else -> 404 to ""
            }
        }
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun quote(cachedAnalysisId: String? = null) = runBlocking {
        repository.quotePrint(ByteArray(8), "notes.pdf", "application/pdf", 2, "Automatic", "A4", cachedAnalysisId)
    }

    @Test
    fun aFirstQuoteUploadsTheDocumentWithTheWebFormFields() {
        val quote = quote()

        val (path, fields) = sent.single()
        assertEquals("/api/v1/printing/quote", path)
        assertEquals("<file:notes.pdf>", fields["document"])
        assertEquals("Print", fields["service_kind"])
        assertEquals("2", fields["number_of_copies"])
        assertEquals("Automatic", fields["print_type"])
        assertEquals("A4", fields["paper_size"])
        assertFalse(fields.containsKey("analysis_id"))
        assertEquals("an-1", quote.analysisId)
        assertEquals("7", quote.settingsVersion)
        assertEquals("4", quote.paperBrandStockId)
        assertEquals("200", quote.monoRate)
        assertEquals("500", quote.colorRate)
        assertTrue(quote.needsReview)
    }

    @Test
    fun aRequoteOfTheSameFileSendsTheCachedAnalysisInsteadOfTheDocument() {
        quote(cachedAnalysisId = "an-1")

        val fields = sent.single().second
        assertEquals("an-1", fields["analysis_id"])
        assertFalse(fields.containsKey("document"))
    }

    @Test
    fun eachQuoteGetsItsOwnRequestKey() {
        assertNotEquals(quote().requestKey, quote().requestKey)
        assertTrue(quote().requestKey.isNotBlank())
    }

    @Test
    fun submitSendsTheQuotedValuesAndNoFile() {
        val quote = quote()
        sent.clear()

        runBlocking { repository.submitPrint(2, "Automatic", "A4", quote, "  staple please ") }

        val (path, fields) = sent.first()
        assertEquals("/api/v1/printing/requests", path)
        assertEquals(
            mapOf(
                "service_kind" to "Print",
                "number_of_copies" to "2",
                "print_type" to "Automatic",
                "paper_size" to "A4",
                "page_count" to "3",
                "analysis_id" to "an-1",
                "document_sha256" to "sha-1",
                "settings_version" to "7",
                "request_key" to quote.requestKey,
                "quoted_cost" to "12",
                "paper_brand_stock_id" to "4",
                "quoted_mono_rate" to "200",
                "quoted_color_rate" to "500",
                "optional_notes" to "staple please",
                "payment_method" to "Online",
            ),
            fields,
        )
    }

    @Test
    fun submitCanChoosePayAtCounterCash() {
        val quote = quote()
        sent.clear()

        runBlocking { repository.submitPrint(1, "Monochrome", "A4", quote, "", preferredPaymentMethod = "Cash") }

        val (path, fields) = sent.first()
        assertEquals("/api/v1/printing/requests", path)
        assertEquals("Cash", fields["payment_method"])
    }

    @Test
    fun aRetriedSubmitOfTheSameQuoteReusesItsRequestKey() {
        val quote = quote()
        sent.clear()

        runBlocking {
            repository.submitPrint(2, "Automatic", "A4", quote, "")
            repository.submitPrint(2, "Automatic", "A4", quote, "")
        }

        val keys = sent.filter { it.first == "/api/v1/printing/requests" && it.second.isNotEmpty() }
            .map { it.second["request_key"] }
        assertEquals(listOf(quote.requestKey, quote.requestKey), keys)
    }

    @Test
    fun aPhotocopyQuoteSendsTheOriginalPagesAndNoDocument() {
        runBlocking { repository.quotePhotocopy(originalPages = 12, copies = 3, printType = "Monochrome", paperSize = "A4") }

        val (path, fields) = sent.single()
        assertEquals("/api/v1/printing/quote", path)
        assertEquals("Photocopy", fields["service_kind"])
        assertEquals("12", fields["page_count"])
        assertEquals("3", fields["number_of_copies"])
        assertEquals("Monochrome", fields["print_type"])
        assertEquals("A4", fields["paper_size"])
        assertFalse(fields.containsKey("document"))
        assertFalse(fields.containsKey("analysis_id"))
    }

    @Test
    fun aPhotocopyQuoteRefusesPagesOutsideOneTo500WithoutCallingTheServer() {
        for (pages in listOf(0, 501)) {
            val error = runCatching {
                runBlocking { repository.quotePhotocopy(originalPages = pages, copies = 1, printType = "Monochrome", paperSize = "A4") }
            }.exceptionOrNull()
            assertEquals("Enter between 1 and 500 pages.", error?.message)
        }
        assertTrue(sent.isEmpty())
    }

    @Test
    fun aPhotocopySubmitSendsThePhotocopyServiceKind() {
        val quote = runBlocking { repository.quotePhotocopy(originalPages = 3, copies = 1, printType = "Monochrome", paperSize = "A4") }
        sent.clear()

        runBlocking { repository.submitPrint(1, "Monochrome", "A4", quote, "", serviceKind = "Photocopy") }

        val (path, fields) = sent.first()
        assertEquals("/api/v1/printing/requests", path)
        assertEquals("Photocopy", fields["service_kind"])
        assertEquals("3", fields["page_count"])
    }

    @Test
    fun paperSizesComeFromTheServerAndNeedBothRates() {
        runBlocking { repository.loadPrintPricing() }

        assertEquals(listOf(PrintPaperOption("A4", 2.0, 5.0)), repository.printPaperOptions.toList())
    }

    @Test
    fun paperOptionsSkipBlankSizesAndKeepServerOrder() {
        val rows = listOf(
            PrintPricingDto("Long", "Monochrome", 3.0),
            PrintPricingDto("Long", "Colored", 6.0),
            PrintPricingDto("", "Monochrome", 1.0),
            PrintPricingDto("A4", "Colored", 5.0),
            PrintPricingDto("A4", "Monochrome", 2.0),
        )

        assertEquals(listOf("Long", "A4"), paperOptionsFrom(rows).map { it.paperSize })
    }
}

/** Multipart fields by name; a file part reads as `<file:name>`. Empty for other bodies. */
private fun Request.multipartFields(): Map<String, String> {
    val multipart = body as? MultipartBody ?: return emptyMap()
    return multipart.parts.associate { part ->
        val disposition = part.headers?.get("Content-Disposition").orEmpty()
        val name = Regex("name=\"([^\"]+)\"").find(disposition)?.groupValues?.get(1).orEmpty()
        val fileName = Regex("filename=\"([^\"]+)\"").find(disposition)?.groupValues?.get(1)
        name to (fileName?.let { "<file:$it>" } ?: Buffer().also { part.body.writeTo(it) }.readUtf8())
    }
}
