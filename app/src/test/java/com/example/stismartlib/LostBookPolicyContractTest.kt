package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Wave 4 contract tests for `GET api/v1/clearance/lost-book-policy` and pending replacement deadlines. */
class LostBookPolicyContractTest {
    private lateinit var repository: LibraryRepository

    @Before
    fun setUp() {
        val store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
    }

    @Test
    fun loadClearanceFetchesLostBookPolicyCustomOptionsAndPendingReplacements() = runBlocking {
        ApiClient.apiOverride = routedLibraryApi { request ->
            when (request.url.encodedPath) {
                "/api/v1/clearance/me" -> 200 to """{
                    "success":true,
                    "data":{
                        "status":"Not Cleared",
                        "reason":"Pending replacement copy.",
                        "summary":{"activeLoans":0,"unpaidOverdueFines":0,"unpaidReplacementCharges":0,"totalOutstanding":0},
                        "loans":[],
                        "fines":[],
                        "lostBooks":[
                            {"lostBookReportId":11,"title":"Algorithms","status":"Confirmed",
                             "chargeResolution":"Awaiting Replacement","paymentStatus":"Unpaid",
                             "replacementCharge":0,"replacementDueAt":"2026-12-25T09:00:00.000Z"}
                        ]
                    }
                }"""
                "/api/v1/clearance/lost-book-policy" -> 200 to """{
                    "success":true,
                    "data":{
                        "allowReplaceCopy":true,
                        "allowPayBookPrice":true,
                        "requireSameTitleEdition":true,
                        "replacementDeadlineDays":14,
                        "allowSupplierQuotationFallback":false,
                        "borrowerInstructions":"Coordinate with the circulation desk first.",
                        "customSettlementOptions":[
                            {"id":"opt-1","label":"Approved newer edition","description":"With Librarian sign-off","enabled":true},
                            {"id":"opt-2","label":"Disabled option","description":"Hidden","enabled":false}
                        ],
                        "updatedAt":"2026-12-10T00:00:00.000Z"
                    }
                }"""
                else -> 404 to """{"success":false,"message":"Not found"}"""
            }
        }

        repository.loadClearance()
        repository.loadLostBookPolicy()

        val standing = repository.clearance
        assertNotNull(standing)
        assertEquals(1, standing?.pendingReplacements?.size)
        assertEquals("Algorithms", standing?.pendingReplacements?.single()?.title)
        assertEquals("2026-12-25T09:00:00.000Z", standing?.pendingReplacements?.single()?.replacementDueAt)

        val policy = repository.lostBookPolicy
        assertNotNull(policy)
        assertTrue(policy?.allowReplaceCopy == true)
        assertEquals(14, policy?.replacementDeadlineDays)
        assertFalse(policy?.allowSupplierQuotationFallback == true)
        assertEquals("Coordinate with the circulation desk first.", policy?.borrowerInstructions)
        assertEquals(1, policy?.customSettlementOptions?.size)
        assertEquals("Approved newer edition", policy?.customSettlementOptions?.single()?.label)

        repository.logout()
        assertNull(repository.lostBookPolicy)
        assertNull(repository.clearance)
    }

    @Test
    fun missingLostBookPolicyRouteDoesNotFailClearanceLoad() = runBlocking {
        ApiClient.apiOverride = routedLibraryApi { request ->
            when (request.url.encodedPath) {
                "/api/v1/clearance/me" -> 200 to """{"success":true,"data":{"status":"Cleared"}}"""
                else -> 404 to """{"success":false,"message":"Route not found"}"""
            }
        }

        repository.loadClearance()
        repository.loadLostBookPolicy()

        assertTrue(repository.clearance?.isCleared == true)
        assertNull(repository.clearanceError)
        assertNull(repository.lostBookPolicy)
    }
}
