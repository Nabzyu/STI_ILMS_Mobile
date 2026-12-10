package com.example.stismartlib

import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.clearanceLine
import com.example.stismartlib.data.dashboardSubtitle
import com.example.stismartlib.data.limitNote
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.UserType
import com.example.stismartlib.data.toDashboardData
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.dto.ApiEnvelope
import com.example.stismartlib.network.dto.UserDashboardDto
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.signedInFaculty
import com.example.stismartlib.ui.dashboard.DashboardRoute
import com.example.stismartlib.ui.dashboard.drawerItems
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** VER-02 / D-10 / D-11: faculty see the same navigation as students, with the faculty wording and limits. */
class FacultyParityTest {
    private lateinit var repository: LibraryRepository

    @Before
    fun setUp() {
        val store = FakeSessionStore(signedInFaculty())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(
            userType = UserType.FACULTY, isAuthenticated = true, accountId = 2, schoolId = "TEST0002",
        )
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    @Test
    fun facultyDrawerMatchesTheStudentDrawer() {
        assertEquals(
            drawerItems(UserType.STUDENT).map { it.route },
            drawerItems(UserType.FACULTY).map { it.route },
        )
    }

    @Test
    fun facultyDrawerHasTheWebItems() {
        val labels = drawerItems(UserType.FACULTY).map { it.label }
        listOf("Printing service", "QR attendance", "Library schedule", "Clearance status").forEach {
            assertTrue("faculty drawer lacks $it", it in labels)
        }
    }

    @Test
    fun drawerKeepsItsOrder() {
        val routes = drawerItems(UserType.STUDENT).map { it.route }
        // My books menu was removed per UI refinement; remaining items keep their order.
        val expected = listOf(
            DashboardRoute.Overview, DashboardRoute.BookCatalog, DashboardRoute.BookCart,
            DashboardRoute.ResearchCatalog, DashboardRoute.LibrarySchedule, DashboardRoute.BorrowingHistory,
            DashboardRoute.ReserveBook, DashboardRoute.PrintingService,
            DashboardRoute.Profile, DashboardRoute.Notifications, DashboardRoute.Fines,
            DashboardRoute.Transactions, DashboardRoute.Clearance, DashboardRoute.FloorPlan,
        ).map { it.route }
        assertEquals(expected, routes - DashboardRoute.Attendance.route)
        assertTrue("My books should not be in drawer", DashboardRoute.MyBooks.route !in routes)
        assertEquals(
            routes.indexOf(DashboardRoute.PrintingService.route) + 1,
            routes.indexOf(DashboardRoute.Attendance.route),
        )
    }

    @Test
    fun facultyHasNoCartLimit() {
        assertNull(repository.cartLimit())
    }

    @Test
    fun facultyDashboardWording() {
        val faculty = Gson().fromJson<ApiEnvelope<UserDashboardDto>>(
            """{"success":true,"data":{"user":{"name":"Test Faculty","role":"Faculty"},
            "summary":{"borrowingLimit":null,"activeLoans":0}}}""",
            object : TypeToken<ApiEnvelope<UserDashboardDto>>() {}.type,
        ).data?.toDashboardData() ?: error("no data")
        assertEquals("No fixed borrowing limit", limitNote(faculty.counts.borrowingLimit, faculty.counts.activeLoans))
        assertEquals(
            "Manage your teaching loans, research access, print requests, and campus library status.",
            dashboardSubtitle(UserType.FACULTY),
        )
        assertEquals("No schedule yet for clearance day.", clearanceLine(null, UserType.FACULTY))
    }
}
