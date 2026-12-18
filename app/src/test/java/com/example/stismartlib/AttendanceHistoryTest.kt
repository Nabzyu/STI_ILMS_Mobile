package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.AttendanceVisit
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Attendance history rows from GET attendance/pass reach AttendancePass.history with the web's labels. */
class AttendanceHistoryTest {
    private lateinit var repository: LibraryRepository

    @Volatile
    private var passData: String = ""

    private val profileAndSummary =
        """"profile":{"schoolId":"TEST0001","name":"Test Student","role":"Student"},"summary":{"visitsThisMonth":3}"""

    private val rows = """[
        {"log_id":3,"attendance_date":"2026-11-17","time_in":"8:01 AM","time_out":null,"checkout_source":null,"purpose":"Book Borrowing","presence":"Inside"},
        {"log_id":2,"attendance_date":"2026-11-16","time_in":"1:00 PM","time_out":"9:00 PM","checkout_source":"Automatic closing","purpose":"Study","presence":"Exited"},
        {"log_id":1,"attendance_date":"2026-11-15","time_in":"9:00 AM","time_out":"10:15 AM","checkout_source":"Staff","purpose":"Research","presence":"Exited"}
    ]"""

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

    private fun reply(request: Request): Pair<Int, String> = when (request.url.encodedPath) {
        "/api/v1/attendance/pass" -> 200 to """{"success":true,"data":$passData}"""
        else -> 404 to ""
    }

    @Test
    fun serverRowsMapToVisitsInOrder() {
        passData = "{$profileAndSummary,\"history\":$rows}"

        runBlocking { repository.loadAttendancePass() }

        assertEquals(
            listOf(
                AttendanceVisit("2026-11-17", "Borrow books", "8:01 AM", "—", null, "Inside"),
                AttendanceVisit("2026-11-16", "Study", "1:00 PM", "9:00 PM", "Automatic closing checkout", "Exited"),
                AttendanceVisit("2026-11-15", "Research", "9:00 AM", "10:15 AM", null, "Exited"),
            ),
            repository.attendancePass?.history,
        )
    }

    @Test
    fun missingHistoryKeyGivesEmptyHistory() {
        passData = "{$profileAndSummary}"

        runBlocking { repository.loadAttendancePass() }

        val pass = repository.attendancePass
        assertNotNull(pass)
        assertEquals("Test Student", pass!!.fullName)
        assertTrue(pass.history.isEmpty())
    }
}
