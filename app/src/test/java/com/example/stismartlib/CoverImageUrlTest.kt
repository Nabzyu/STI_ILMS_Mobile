package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiConfig
import com.example.stismartlib.network.coverImageUrl
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Cover images: only https URLs and site-relative paths become image URLs. */
class CoverImageUrlTest {
    private lateinit var repository: LibraryRepository
    private val site = "https://site.example.test/"
    private val supabaseUrl = "https://example.supabase.co/storage/v1/object/public/book-covers/a.jpg"

    @Before
    fun setUp() {
        val store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        ApiClient.apiOverride = routedLibraryApi(reply = ::reply)
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""

    private fun reply(request: Request): Pair<Int, String> = when (request.url.encodedPath) {
        "/api/v1/catalog/books" -> ok(
            """[{"titleId":1,"title":"Book One","coverImagePath":"/api/assets/covers/a.jpg"},
               {"titleId":2,"title":"Book Two","coverImagePath":"$supabaseUrl"},
               {"titleId":3,"title":"Book Three"}]""",
        )
        "/api/v1/borrowing/history" -> ok(
            """{"items":[{"transactionId":4,"titleId":1,"title":"Book One","status":"borrowed","coverImagePath":"/api/assets/covers/a.jpg"},
               {"transactionId":5,"titleId":2,"title":"Book Two","status":"returned"}]}""",
        )
        else -> 404 to ""
    }

    @Test
    fun blankOrMissingPathGivesNoUrl() {
        assertNull(coverImageUrl(null, site))
        assertNull(coverImageUrl("", site))
        assertNull(coverImageUrl("   ", site))
    }

    @Test
    fun httpsUrlIsKeptAsIs() {
        assertEquals(supabaseUrl, coverImageUrl(supabaseUrl, site))
        assertEquals("HTTPS://example.supabase.co/a.jpg", coverImageUrl("HTTPS://example.supabase.co/a.jpg", site))
    }

    @Test
    fun siteRelativePathResolvesAgainstBaseWithOneSlash() {
        val expected = "https://site.example.test/api/assets/covers/a.jpg"
        assertEquals(expected, coverImageUrl("/api/assets/covers/a.jpg", "https://site.example.test/"))
        assertEquals(expected, coverImageUrl("/api/assets/covers/a.jpg", "https://site.example.test"))
        assertEquals(expected, coverImageUrl("  /api/assets/covers/a.jpg  ", site))
    }

    @Test
    fun untrustedValuesGiveNoUrl() {
        listOf(
            "http://evil.test/a.jpg",
            "//evil.test/a.jpg",
            "javascript:alert(1)",
            "data:image/png;base64,AAAA",
            "ftp://evil.test/a.jpg",
            "api/assets/covers/a.jpg",
        ).forEach { assertNull(it, coverImageUrl(it, site)) }
    }

    @Test
    fun catalogBooksCarryTheResolvedCoverUrl() {
        runBlocking { repository.loadBooks() }

        val urls = repository.books.map { it.coverImageUrl }
        assertEquals(
            listOf(ApiConfig.baseUrl.trimEnd('/') + "/api/assets/covers/a.jpg", supabaseUrl, null),
            urls,
        )
    }

    @Test
    fun borrowingHistoryRecordsCarryTheResolvedCoverUrl() {
        runBlocking { repository.loadBorrowingHistory() }

        val urls = repository.borrowingHistory.map { it.book.coverImageUrl }
        assertEquals(listOf(ApiConfig.baseUrl.trimEnd('/') + "/api/assets/covers/a.jpg", null), urls)
    }
}
