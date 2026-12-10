package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.ActivationAvailability
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.ui.auth.idLabel
import com.example.stismartlib.ui.auth.isNumericStudentId
import com.example.stismartlib.ui.auth.isOrmocSchoolEmail
import com.example.stismartlib.ui.auth.stripNonDigits
import com.example.stismartlib.ui.feedback.userFacingMessage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue

/** Wave 5 tests: auto-detect account activation routes, shared campus validation, role labels, and new error codes. */
class CampusValidationAndActivationTest {
    private lateinit var repository: LibraryRepository
    private val requests = ConcurrentLinkedQueue<String>()

    @Before
    fun setUp() {
        val store = FakeSessionStore()
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        requests.clear()
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
    }

    @Test
    fun ormocSchoolEmailAcceptsBothDomainsAndRejectsLookalikes() {
        assertTrue(isOrmocSchoolEmail("student.123@ormoc.sti.edu.ph"))
        assertTrue(isOrmocSchoolEmail("  FACULTY.01@ORMOC.STI.EDU  "))
        assertFalse(isOrmocSchoolEmail("user@ormoc.sti.edu.ph.evil.com"))
        assertFalse(isOrmocSchoolEmail("user@xormoc.sti.edu"))
        assertFalse(isOrmocSchoolEmail("user@sti.edu.ph"))
        assertFalse(isOrmocSchoolEmail("${"a".repeat(180)}@ormoc.sti.edu.ph"))
    }

    @Test
    fun numericStudentIdAndRoleIdLabelsMatchWeb() {
        assertTrue(isNumericStudentId("02000123456"))
        assertTrue(isNumericStudentId("123456"))
        assertTrue(isNumericStudentId("123456789012345"))
        assertFalse(isNumericStudentId("12345"))
        assertFalse(isNumericStudentId("1234567890123456"))
        assertFalse(isNumericStudentId("STU-12345"))
        assertEquals("02000123456", stripNonDigits("02000-123-456"))

        assertEquals("Student ID", idLabel("Student"))
        assertEquals("Employee ID", idLabel("Faculty"))
        assertEquals("Employee ID", idLabel("Librarian"))
        assertEquals("Student or Employee ID", idLabel(null))
        assertEquals("Student or Employee ID", idLabel("Visitor"))
    }

    @Test
    fun accountActivationUsesAutoDetectEndpoints() = runBlocking {
        ApiClient.apiOverride = routedLibraryApi(
            onRequest = { requests.add("${it.method} ${it.url.encodedPath}") },
        ) { request ->
            when (request.url.encodedPath) {
                "/api/v1/auth/account-activation" -> 200 to """{"success":true,"data":{"enabled":true,"open":true}}"""
                "/api/v1/auth/account-activation/begin" -> 200 to """{"success":true,"data":{"challengeId":"ch-1"}}"""
                "/api/v1/auth/account-activation/verify" -> 200 to """{"success":true,"data":{"grant":"gr-1"}}"""
                "/api/v1/auth/account-activation/complete" -> 200 to """{"success":true,"data":{"schoolId":"FAC-100"}}"""
                else -> 404 to """{"success":false,"message":"Not found"}"""
            }
        }

        assertEquals(ActivationAvailability.Open, repository.activationAvailability())
        assertEquals("ch-1", repository.beginActivation("fac-100"))
        assertEquals("gr-1", repository.verifyActivationCode("ch-1", "123456"))
        assertEquals("FAC-100", repository.completeActivation("ch-1", "gr-1", "Secret123!", "Secret123!"))
        assertEquals(
            listOf(
                "GET /api/v1/auth/account-activation",
                "POST /api/v1/auth/account-activation/begin",
                "POST /api/v1/auth/account-activation/verify",
                "POST /api/v1/auth/account-activation/complete",
            ),
            requests.toList(),
        )
    }

    @Test
    fun accountActivationFallsBackToLegacyRosterOn404() = runBlocking {
        ApiClient.apiOverride = routedLibraryApi(
            onRequest = { requests.add("${it.method} ${it.url.encodedPath}") },
        ) { request ->
            when (request.url.encodedPath) {
                "/api/v1/auth/roster-registration" -> 200 to """{"success":true,"data":{"enabled":true,"open":true}}"""
                "/api/v1/auth/roster-registration/begin" -> 200 to """{"success":true,"data":{"challengeId":"legacy-ch"}}"""
                else -> 404 to """{"success":false,"message":"Route not found"}"""
            }
        }

        assertEquals(ActivationAvailability.Open, repository.activationAvailability())
        assertEquals("legacy-ch", repository.beginActivation("02000123456"))
        assertTrue(requests.contains("GET /api/v1/auth/roster-registration"))
        assertTrue(requests.contains("POST /api/v1/auth/roster-registration/begin"))
    }

    @Test
    fun newMainErrorCodesMapToPlainLanguageCopy() {
        assertEquals(
            "This User ID appears on more than one active roster. Please contact the library to activate your account.",
            userFacingMessage(ApiException("raw", "ROSTER_ROLE_AMBIGUOUS")),
        )
        assertEquals(
            "An account for this User ID already exists. Sign in instead.",
            userFacingMessage(ApiException("raw", "ACCOUNT_ALREADY_EXISTS")),
        )
        assertEquals(
            "You have reached the maximum borrowable copies allowed for this book.",
            userFacingMessage(ApiException("raw", "TITLE_BORROW_LIMIT_REACHED")),
        )
        assertEquals(
            "Service charges are no longer created in the library system.",
            userFacingMessage(ApiException("raw", "SERVICE_CHARGES_RETIRED")),
        )
    }
}
