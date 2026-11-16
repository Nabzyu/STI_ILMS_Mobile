package com.example.stismartlib

import com.example.stismartlib.network.ApiClient
import okhttp3.logging.HttpLoggingInterceptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiClientInterceptorsTest {
    @Test
    fun releaseAddsNoLoggingInterceptor() {
        val interceptors = ApiClient.networkInterceptors(debug = false)

        assertEquals(listOf(ApiClient.refreshInterceptor, ApiClient.authInterceptor), interceptors)
        assertTrue(interceptors.none { it is HttpLoggingInterceptor })
    }

    @Test
    fun debugAddsOneBasicLogger() {
        val interceptors = ApiClient.networkInterceptors(debug = true)

        assertSame(ApiClient.refreshInterceptor, interceptors[0])
        assertSame(ApiClient.authInterceptor, interceptors[1])
        val loggers = interceptors.filterIsInstance<HttpLoggingInterceptor>()
        assertEquals(1, loggers.size)
        assertEquals(HttpLoggingInterceptor.Level.BASIC, loggers.single().level)
    }
}
