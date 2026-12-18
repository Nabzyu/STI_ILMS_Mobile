package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.toClearanceStanding
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.dto.ApiEnvelope
import com.example.stismartlib.network.dto.ClearanceRecordDto
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClearanceDtoParsingTest {
    private val gson = Gson()
    private val envelopeType = object : TypeToken<ApiEnvelope<ClearanceRecordDto>>() {}.type

    @Test
    fun clearanceAcceptsCamelCaseNotCleared() {
        val json = """
            {
              "success": true,
              "data": {
                "status": "Not Cleared",
                "computedStatus": "Not Cleared",
                "reason": "1 active loan",
                "checkedAt": "2026-10-14T01:00:00.000Z",
                "summary": {
                  "activeLoans": 1,
                  "unpaidOverdueFines": 0,
                  "unpaidReplacementCharges": 0,
                  "totalOutstanding": 25.5,
                  "blockCount": 1
                },
                "loans": [
                  {
                    "transactionId": 11,
                    "title": "Clean Code",
                    "status": "Overdue",
                    "dueAt": "2026-10-01T00:00:00.000Z",
                    "currentFine": 25.5
                  }
                ],
                "fines": [],
                "lostBooks": [],
                "activeOverride": null
              }
            }
        """.trimIndent()
        val data = gson.fromJson<ApiEnvelope<ClearanceRecordDto>>(json, envelopeType).data!!
        assertEquals("Not Cleared", data.status)
        assertEquals(1, data.summary?.activeLoans)
        assertEquals(25.5, data.summary?.totalOutstanding!!, 0.001)
        assertEquals("Clean Code", data.loans?.first()?.title)
        assertFalse(data.status.equals("Cleared", ignoreCase = true))
    }

    @Test
    fun clearanceAcceptsSnakeCaseCleared() {
        val json = """
            {
              "success": true,
              "data": {
                "status": "Cleared",
                "computed_status": "Cleared",
                "reason": "No blockers",
                "summary": {
                  "active_loans": 0,
                  "unpaid_overdue_fines": 0,
                  "unpaid_replacement_charges": 0,
                  "total_outstanding": 0,
                  "block_count": 0
                },
                "loans": [],
                "fines": [],
                "lost_books": []
              }
            }
        """.trimIndent()
        val data = gson.fromJson<ApiEnvelope<ClearanceRecordDto>>(json, envelopeType).data!!
        assertTrue(data.status.equals("Cleared", ignoreCase = true))
        assertEquals(0, data.summary?.activeLoans)
    }

    @Test
    fun fractionalUnpaidOverdueFinesDecodesAsDouble() {
        val camelJson = """
            {
              "success": true,
              "data": {
                "status": "Not Cleared",
                "summary": {
                  "activeLoans": 1,
                  "unpaidOverdueFines": 25.5,
                  "unpaidReplacementCharges": 450.25,
                  "totalOutstanding": 475.75
                }
              }
            }
        """.trimIndent()
        val snakeJson = """
            {
              "success": true,
              "data": {
                "status": "Not Cleared",
                "summary": {
                  "active_loans": 1,
                  "unpaid_overdue_fines": 25.5,
                  "unpaid_replacement_charges": 450.25,
                  "total_outstanding": 475.75
                }
              }
            }
        """.trimIndent()

        val camelStanding = gson.fromJson<ApiEnvelope<ClearanceRecordDto>>(camelJson, envelopeType).data!!.toClearanceStanding()
        val snakeStanding = gson.fromJson<ApiEnvelope<ClearanceRecordDto>>(snakeJson, envelopeType).data!!.toClearanceStanding()

        assertEquals(25.5, camelStanding.unpaidOverdueFines, 0.001)
        assertEquals(450.25, camelStanding.unpaidReplacementCharges, 0.001)
        assertEquals(475.75, camelStanding.totalOutstanding, 0.001)

        assertEquals(25.5, snakeStanding.unpaidOverdueFines, 0.001)
        assertEquals(450.25, snakeStanding.unpaidReplacementCharges, 0.001)
        assertEquals(475.75, snakeStanding.totalOutstanding, 0.001)
    }

    @Test
    fun clearanceScheduleAndMetadataDecodeBothCasings() {
        val camelJson = """
            {
              "success": true,
              "data": {
                "status": "Not Cleared",
                "checkedAt": "2026-12-09T10:00:00.000Z",
                "fines": [
                  {
                    "fineId": 3,
                    "transactionId": 11,
                    "title": "Clean Code",
                    "amount": 25.5,
                    "basis": "Daily",
                    "overdueUnits": 3.0,
                    "rate": 8.5,
                    "notes": "Late return"
                  }
                ],
                "lostBooks": [
                  {
                    "lostBookReportId": 4,
                    "transactionId": 12,
                    "title": "Refactoring",
                    "status": "Confirmed",
                    "chargeResolution": "Book Price",
                    "replacementCharge": 450.0,
                    "paymentStatus": "Unpaid",
                    "verifiedAt": "2026-11-11T02:00:00.000Z"
                  }
                ],
                "activeOverride": {
                  "overrideId": 2,
                  "status": "Cleared",
                  "reason": "Graduating review",
                  "appliedBy": "Maria Cruz",
                  "appliedAt": "2026-11-12T04:00:00.000Z"
                },
                "schedule": {
                  "termId": 5,
                  "group": "BSIT",
                  "deadlineAt": "2026-12-18T09:00:00.000Z",
                  "version": 1,
                  "windows": [
                    {
                      "id": 9,
                      "group": "BSIT",
                      "startsAt": "2026-12-14T00:00:00.000Z",
                      "endsAt": "2026-12-18T09:00:00.000Z",
                      "version": 1,
                      "status": "Upcoming"
                    }
                  ]
                }
              }
            }
        """.trimIndent()
        val snakeJson = """
            {
              "success": true,
              "data": {
                "status": "Not Cleared",
                "checked_at": "2026-12-09T10:00:00.000Z",
                "fines": [
                  {
                    "fine_id": 3,
                    "transaction_id": 11,
                    "title": "Clean Code",
                    "amount": 25.5,
                    "basis": "Daily",
                    "overdue_units": 3.0,
                    "rate": 8.5,
                    "notes": "Late return"
                  }
                ],
                "lost_books": [
                  {
                    "lost_book_report_id": 4,
                    "transaction_id": 12,
                    "title": "Refactoring",
                    "status": "Confirmed",
                    "charge_resolution": "Book Price",
                    "replacement_charge": 450.0,
                    "payment_status": "Unpaid",
                    "verified_at": "2026-11-11T02:00:00.000Z"
                  }
                ],
                "active_override": {
                  "override_id": 2,
                  "status": "Cleared",
                  "reason": "Graduating review",
                  "applied_by": "Maria Cruz",
                  "applied_at": "2026-11-12T04:00:00.000Z"
                },
                "schedule": {
                  "group": "BSIT",
                  "deadlineAt": "2026-12-18T09:00:00.000Z",
                  "windows": [
                    {
                      "id": 9,
                      "group": "BSIT",
                      "starts_at": "2026-12-14T08:00:00+08:00",
                      "ends_at": "2026-12-18T17:00:00+08:00"
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val camel = gson.fromJson<ApiEnvelope<ClearanceRecordDto>>(camelJson, envelopeType).data!!.toClearanceStanding()
        val snake = gson.fromJson<ApiEnvelope<ClearanceRecordDto>>(snakeJson, envelopeType).data!!.toClearanceStanding()

        for (standing in listOf(camel, snake)) {
            assertEquals("BSIT", standing.schedule?.group)
            assertEquals(1, standing.schedule?.windows?.size)
            assertEquals(9L, standing.schedule?.windows?.first()?.id)
            assertEquals(3.0, standing.fines.first().overdueUnits, 0.001)
            assertEquals(8.5, standing.fines.first().rate, 0.001)
            assertEquals("Late return", standing.fines.first().notes)
            assertEquals(1, standing.lostBooks.size)
            assertEquals("2026-11-11T02:00:00.000Z", standing.lostBooks.first().verifiedAt)
            assertEquals("Maria Cruz", standing.activeOverride?.appliedBy)
            assertEquals("2026-11-12T04:00:00.000Z", standing.activeOverride?.appliedAt)
        }
        assertEquals("2026-12-14T00:00:00.000Z", camel.schedule?.windows?.first()?.startsAt)
        assertEquals("2026-12-14T08:00:00+08:00", snake.schedule?.windows?.first()?.startsAt)
    }

    @Test
    fun loadClearanceEndToEndThroughFakeApi() = runBlocking {
        val store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        val repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")

        val payload = """
            {
              "success": true,
              "data": {
                "status": "Not Cleared",
                "computedStatus": "Not Cleared",
                "reason": "1 unreturned book; PHP 25.50 unpaid overdue fines",
                "checkedAt": "2026-12-09T10:00:00.000Z",
                "summary": {
                  "activeLoans": 1,
                  "unpaidOverdueFines": 25.5,
                  "unpaidReplacementCharges": 450.0,
                  "totalOutstanding": 475.5,
                  "blockCount": 3
                },
                "loans": [
                  {
                    "transactionId": 11,
                    "title": "Clean Code",
                    "accessionNumber": "ACC-0011",
                    "status": "Overdue",
                    "dueAt": "2026-11-08T09:00:00.000Z",
                    "overdueHours": 14,
                    "currentFine": 25.5
                  }
                ],
                "fines": [
                  {
                    "fineId": 3,
                    "transactionId": 11,
                    "title": "Clean Code",
                    "amount": 25.5,
                    "basis": "Daily",
                    "overdueUnits": 3,
                    "rate": 8.5,
                    "notes": null
                  }
                ],
                "lostBooks": [
                  {
                    "lostBookReportId": 4,
                    "transactionId": 12,
                    "title": "Refactoring",
                    "status": "Confirmed",
                    "chargeResolution": "Book Price",
                    "replacementCharge": 450.0,
                    "paymentStatus": "Unpaid",
                    "verifiedAt": "2026-11-11T02:00:00.000Z"
                  }
                ],
                "activeOverride": {
                  "overrideId": 2,
                  "status": "Cleared",
                  "reason": "Graduating review",
                  "appliedBy": "Maria Cruz",
                  "appliedAt": "2026-11-12T04:00:00.000Z"
                },
                "schedule": {
                  "group": "BSIT",
                  "deadlineAt": "2026-12-18T09:00:00.000Z",
                  "windows": [
                    {
                      "id": 9,
                      "group": "BSIT",
                      "startsAt": "2026-12-14T00:00:00.000Z",
                      "endsAt": "2026-12-16T09:00:00.000Z"
                    },
                    {
                      "id": 10,
                      "group": "BSIT",
                      "startsAt": "2026-12-17T00:00:00.000Z",
                      "endsAt": "2026-12-18T09:00:00.000Z"
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        ApiClient.apiOverride = routedLibraryApi { request ->
            if (request.method == "GET" && request.url.encodedPath == "/api/v1/clearance/me") {
                200 to payload
            } else {
                404 to """{"success":false,"message":"Unexpected route"}"""
            }
        }
        try {
            repository.loadClearance()
            val standing = repository.clearance
            assertNotNull(standing)
            standing!!
            assertEquals(25.5, standing.unpaidOverdueFines, 0.001)
            assertEquals(450.0, standing.unpaidReplacementCharges, 0.001)
            assertEquals(475.5, standing.totalOutstanding, 0.001)
            assertEquals(1, standing.loans.size)
            assertEquals(11, standing.loans.first().transactionId)
            assertEquals("ACC-0011", standing.loans.first().accessionNumber)
            assertEquals(14, standing.loans.first().overdueHours)
            assertEquals("2026-11-08T09:00:00.000Z", standing.loans.first().dueAt)
            assertEquals(1, standing.lostBooks.size)
            assertEquals("Refactoring", standing.lostBooks.first().title)
            assertEquals(450.0, standing.lostBooks.first().replacementCharge, 0.001)
            assertEquals("2026-11-11T02:00:00.000Z", standing.lostBooks.first().verifiedAt)
            assertEquals("Maria Cruz", standing.activeOverride?.appliedBy)
            assertEquals("2026-11-12T04:00:00.000Z", standing.activeOverride?.appliedAt)
            assertEquals("BSIT", standing.schedule?.group)
            assertEquals(2, standing.schedule?.windows?.size)
            assertEquals(10L, standing.schedule?.windows?.last()?.id)
        } finally {
            ApiClient.apiOverride = null
            ApiClient.onSessionEnded = null
        }
    }
}
