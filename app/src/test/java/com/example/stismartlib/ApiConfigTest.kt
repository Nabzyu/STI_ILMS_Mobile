package com.example.stismartlib

import com.example.stismartlib.network.ApiConfig
import com.example.stismartlib.network.normalizeBaseUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class ApiConfigTest {
    private val production = "https://sti-ormoc-smart-library.vercel.app/"

    @Test
    fun baseUrlEndsWithSlash() {
        assertTrue(ApiConfig.baseUrl.endsWith("/"))
    }

    @Test
    fun baseUrlTargetsHostedWebApi() {
        // A debug build may point elsewhere through local.properties; release never does.
        assumeTrue(!BuildConfig.DEBUG || BuildConfig.API_BASE_URL == production)
        assertEquals(production, ApiConfig.baseUrl)
    }

    @Test
    fun normalizeBaseUrlAddsOneTrailingSlash() {
        assertEquals("http://10.0.2.2:3000/", normalizeBaseUrl("http://10.0.2.2:3000"))
    }

    @Test
    fun normalizeBaseUrlKeepsAnExistingSlash() {
        assertEquals(production, normalizeBaseUrl(production))
        assertEquals("https://example.test//", normalizeBaseUrl("https://example.test//"))
    }

    @Test
    fun normalizeBaseUrlTrimsWhitespace() {
        assertEquals("https://example.test/api/", normalizeBaseUrl("  https://example.test/api  "))
    }
}
