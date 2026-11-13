package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.network.dto.LoginRequest
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.support.stubLibraryApi
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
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

    private fun coded(code: String) = """{"success":false,"code":"$code","message":"Server says no."}"""

    private fun meError(httpCode: Int, body: String, requestToken: String? = null): ApiException {
        val api = stubLibraryApi(httpCode, body, requestToken)
        return assertThrows(ApiException::class.java) { ApiClient.unwrap(runBlocking { api.me() }) }
    }

    @Test
    fun jwtRequiredForARequestWithNoTokenNeverEndsTheSession() {
        store.clear()

        val error = meError(401, coded("JWT_REQUIRED"))

        assertEquals("REQUEST_FAILED", error.code)
        assertEquals("The request could not be completed.", error.message)
        assertTrue(ended.isEmpty())
        assertTrue(repository.session.isAuthenticated)
    }

    @Test
    fun jwtRequiredForTheStoredTokenEndsTheSession() {
        val error = meError(401, coded("JWT_REQUIRED"))

        assertEquals("JWT_REQUIRED", error.code)
        assertNull(store.getToken())
        assertEquals(listOf("JWT_REQUIRED"), ended)
        assertFalse(repository.session.isAuthenticated)
        assertEquals("JWT_REQUIRED", repository.sessionEndReason)
    }

    @Test
    fun deactivatedAccountOnAProtectedRouteKeepsItsCodeAndEndsTheSession() {
        val error = meError(403, coded("ACCOUNT_DEACTIVATED"))

        assertEquals("ACCOUNT_DEACTIVATED", error.code)
        assertEquals(403, error.httpStatus)
        assertNull(store.getToken())
        assertEquals(listOf("ACCOUNT_DEACTIVATED"), ended)
    }

    @Test
    fun revokedAccessKeepsItsCodeAndEndsTheSession() {
        val error = meError(401, coded("ACCOUNT_ACCESS_REVOKED"))

        assertEquals("ACCOUNT_ACCESS_REVOKED", error.code)
        assertNull(store.getToken())
        assertEquals(listOf("ACCOUNT_ACCESS_REVOKED"), ended)
    }

    @Test
    fun aRoleDenialDoesNotSignOut() {
        val error = meError(403, coded("JWT_ROLE_FORBIDDEN"))

        assertEquals("JWT_ROLE_FORBIDDEN", error.code)
        assertEquals("token-a", store.getToken())
        assertTrue(ended.isEmpty())
    }

    @Test
    fun aBare401OnAProtectedRouteEndsTheSessionWithSessionWording() {
        val error = meError(401, "")

        assertEquals("SESSION_EXPIRED", error.code)
        assertEquals("Your session has ended. Please sign in again.", error.message)
        assertNull(store.getToken())
        assertEquals(listOf("SESSION_EXPIRED"), ended)
    }

    @Test
    fun aBare401OnSignInIsAWrongPasswordAndKeepsTheToken() {
        val api = stubLibraryApi(401, "")

        val error = assertThrows(ApiException::class.java) {
            ApiClient.unwrap(runBlocking { api.login(LoginRequest("TEST0001", "not-a-real-password")) })
        }

        assertEquals("INVALID_CREDENTIALS", error.code)
        assertEquals("Invalid student ID or password.", error.message)
        assertEquals("token-a", store.getToken())
        assertTrue(ended.isEmpty())
    }

    @Test
    fun aDeactivatedReplyOnSignInDoesNotTouchTheStoredToken() {
        val api = stubLibraryApi(403, coded("ACCOUNT_DEACTIVATED"))

        assertThrows(ApiException::class.java) {
            ApiClient.unwrap(runBlocking { api.login(LoginRequest("TEST0001", "not-a-real-password")) })
        }

        assertEquals("token-a", store.getToken())
        assertTrue(ended.isEmpty())
    }

    @Test
    fun aLateReplyForAnOlderTokenDoesNotSignOutTheCurrentAccount() {
        store.save("token-b", 1, "TEST0001", "Test Student", "Student")

        val error = meError(401, coded("JWT_INVALID"), requestToken = "token-a")

        assertEquals("REQUEST_FAILED", error.code)
        assertEquals("The request could not be completed.", error.message)
        assertEquals(401, error.httpStatus)
        assertEquals("The request could not be completed.", userFacingMessage(error, "fallback"))
        assertEquals("token-b", store.getToken())
        assertTrue(ended.isEmpty())
    }

    @Test
    fun aRawBare401EndsTheSession() {
        val api = stubLibraryApi(401, "")

        val code = ApiClient.endSessionIfNeeded(runBlocking { api.attendancePassPng() })

        assertEquals("SESSION_EXPIRED", code)
        assertNull(store.getToken())
        assertEquals(listOf("SESSION_EXPIRED"), ended)
        assertFalse(repository.session.isAuthenticated)
    }

    @Test
    fun aRawCodedReplyEndsTheSession() {
        val api = stubLibraryApi(403, coded("ACCOUNT_DEACTIVATED"))

        val code = ApiClient.endSessionIfNeeded(runBlocking { api.fineReceiptPdf(1) })

        assertEquals("ACCOUNT_DEACTIVATED", code)
        assertNull(store.getToken())
    }

    @Test
    fun aRawLateReplyForAnOlderTokenThrowsAPlainFailure() {
        store.save("token-b", 1, "TEST0001", "Test Student", "Student")
        val api = stubLibraryApi(401, "", requestToken = "token-a")
        val response = runBlocking { api.fineReceiptPdf(1) }

        val error = assertThrows(ApiException::class.java) { ApiClient.endSessionIfNeeded(response) }

        assertEquals("REQUEST_FAILED", error.code)
        assertEquals("The request could not be completed.", error.message)
        assertEquals("token-b", store.getToken())
        assertTrue(ended.isEmpty())
    }

    @Test
    fun aRawNonSessionCodePassesThrough() {
        val api = stubLibraryApi(403, coded("JWT_ROLE_FORBIDDEN"))

        val code = ApiClient.endSessionIfNeeded(runBlocking { api.fineReceiptPdf(1) })

        assertEquals("JWT_ROLE_FORBIDDEN", code)
        assertEquals("token-a", store.getToken())
    }
}
