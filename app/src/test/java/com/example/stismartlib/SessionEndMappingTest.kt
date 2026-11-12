package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.support.stubLibraryApi
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class SessionEndMappingTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository
    private val ended = mutableListOf<String>()

    @Before
    fun setUp() {
        store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        ended.clear()
        // Mirrors STIOrmocLibraryApp.onCreate.
        ApiClient.onSessionEnded = { code ->
            ended.add(code)
            repository.onServerSessionEnded(code)
        }
    }

    @After
    fun tearDown() {
        ApiClient.onSessionEnded = null
    }

    @Test
    fun jwtInvalidOnAProtectedRouteSignsTheRepositoryOut() {
        val api = stubLibraryApi(401, """{"success":false,"code":"JWT_INVALID","message":"The access token is invalid or expired."}""")

        val error = assertThrows(ApiException::class.java) { ApiClient.unwrap(runBlocking { api.me() }) }

        assertEquals("JWT_INVALID", error.code)
        assertEquals(401, error.httpStatus)
        assertNull(store.getToken())
        assertEquals(listOf("JWT_INVALID"), ended)
        assertFalse(repository.session.isAuthenticated)
        assertEquals("JWT_INVALID", repository.sessionEndReason)
    }
}
