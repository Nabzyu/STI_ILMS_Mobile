package com.example.stismartlib

import com.example.stismartlib.data.DashboardDay
import com.example.stismartlib.data.DashboardRecommendation
import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.StatusTone
import com.example.stismartlib.data.borrowBlockBanner
import com.example.stismartlib.data.borrowBlockReason
import com.example.stismartlib.data.clearanceLabel
import com.example.stismartlib.data.clearanceLine
import com.example.stismartlib.data.occupancyLabel
import com.example.stismartlib.data.occupancyTone
import com.example.stismartlib.data.recommendationAddedNotice
import com.example.stismartlib.data.dashboardSubtitle
import com.example.stismartlib.data.finesNote
import com.example.stismartlib.data.firstName
import com.example.stismartlib.data.limitNote
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.UserType
import com.example.stismartlib.data.reservationNote
import com.example.stismartlib.data.todayChip
import com.example.stismartlib.data.toDashboardData
import com.example.stismartlib.data.unreadNote
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.dto.ApiEnvelope
import com.example.stismartlib.network.dto.UserDashboardDto
import com.example.stismartlib.ui.dashboard.overview.RecommendationBorrowState
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** UIX-01 / VER-03: the web's full `GET api/v1/dashboard` payload, its header words and the failure and late-reply rules. */
class DashboardParityTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    @Before
    fun setUp() {
        store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun parse(json: String) = Gson().fromJson<ApiEnvelope<UserDashboardDto>>(
        json, object : TypeToken<ApiEnvelope<UserDashboardDto>>() {}.type,
    ).data ?: error("no data")

    private val fullPayload = """{"success":true,"data":{
        "generatedAt":"2026-12-10T01:00:00.000Z",
        "clearanceSchedule":{"deadlineAt":"2026-12-20T09:00:00.000Z"},
        "user":{"name":"Test Student","schoolId":"TEST0001","program":"BSIT","role":"Student"},
        "profile":{"name":"STI Library","seatCapacity":80,"mapPath":"/maps/1.svg","schedule":[
            {"day":1,"isOpen":true,"opensAt":"08:00:00","closesAt":"17:00:00"},
            {"day":2,"isOpen":true,"opensAt":"08:00:00","closesAt":"17:00:00"},
            {"day":3,"isOpen":true,"opensAt":"08:00:00","closesAt":"17:00:00"},
            {"day":4,"isOpen":true,"opensAt":"08:00:00","closesAt":"17:00:00"},
            {"day":5,"isOpen":true,"opensAt":"08:00:00","closesAt":"17:00:00"},
            {"day":6,"isOpen":false,"opensAt":null,"closesAt":null},
            {"day":7,"isOpen":false,"opensAt":null,"closesAt":null}],
          "nextClosure":{"date":"2026-12-25","reason":"Christmas Day"}},
        "summary":{"activeLoans":1,"activeBookCount":1,"borrowingLimit":2,"activeReservations":1,
            "unreadNotifications":3,"outstandingFines":25.0,"clearanceStatus":"Not Cleared","clearanceComputedStatus":"Not Cleared"},
        "occupancy":{"current":12,"capacity":80},
        "currentLoan":{"id":11,"title":"Test Book One","author":"Test Author","barcode":"B-0001","shelfLocation":"QA 1","status":"borrowed","dueAt":"Dec 20, 2026","coverPath":"/uploads/c1.jpg"},
        "reservation":{"id":12,"title":"Test Book Two","coverPath":null,"queuePosition":2,"status":"pending","pickupDeadline":null},
        "printRequest":{"id":13,"fileName":"test.pdf","copies":2,"printType":"Black and white","cost":12.5,"status":"queued","createdAt":"2026-12-09T05:00:00.000Z"},
        "latestNotification":{"id":14,"title":"Due soon","message":"Return Test Book One.","type":"due","actionPath":null,"createdAt":"2026-12-09T05:00:00.000Z"},
        "announcement":{"id":15,"title":"Notice","message":"Closed Friday.","priority":"Normal","publishedAt":"2026-12-01"},
        "recentHistory":[{"id":21,"title":"Test Book Three","coverPath":null,"status":"returned","eventAt":"Dec 1, 2026"},
            {"id":22,"title":"Test Book Four","coverPath":null,"status":"borrowed","eventAt":"Nov 20, 2026"}],
        "recommendations":[{"id":31,"title":"R1","author":"A1","availableCopies":2,"coverPath":null},
            {"id":32,"title":"R2","author":"A2","availableCopies":0,"coverPath":null},
            {"id":33,"title":"R3","author":"A3","availableCopies":1,"coverPath":null}]}}"""

    @Test
    fun fullPayloadMaps() {
        val data = parse(fullPayload).toDashboardData()
        assertEquals("Test Student", data.userName)
        assertEquals("BSIT", data.program)
        assertEquals("Student", data.role)
        assertEquals(7, data.schedule.size)
        val counts = data.counts
        assertEquals(1, counts.activeLoans)
        assertEquals(1, counts.activeBookCount)
        assertEquals(2, counts.borrowingLimit)
        assertEquals(1, counts.activeReservations)
        assertEquals(3, counts.unreadNotifications)
        assertEquals(25.0, counts.outstandingFines, 0.0)
        assertEquals("Not Cleared", counts.clearanceStatus)
        assertEquals("2026-12-20T09:00:00.000Z", counts.clearanceDeadlineAt)
        val loan = data.currentLoan ?: error("no current loan")
        assertEquals("Test Book One", loan.title)
        assertEquals("QA 1", loan.shelfLocation)
        assertEquals("Dec 20, 2026", loan.dueAt)
        assertTrue(loan.coverUrl.orEmpty().endsWith("/uploads/c1.jpg"))
        assertEquals(2, data.reservation?.queuePosition)
        assertNull(data.reservation?.coverUrl)
        assertEquals(12.5, data.printRequest?.cost ?: 0.0, 0.0)
        assertEquals(2, data.printRequest?.copies)
        assertEquals("Due soon", data.latestNotification?.title)
        assertEquals(listOf("Test Book Three", "Test Book Four"), data.recentHistory.map { it.title })
        assertEquals(listOf("R1", "R2", "R3"), data.recommendations.map { it.title })
    }

    @Test
    fun partialPayloadStillMaps() {
        val data = parse("""{"success":true,"data":{"summary":{"activeLoans":2}}}""").toDashboardData()
        assertEquals(2, data.counts.activeLoans)
        assertEquals(0, data.counts.unreadNotifications)
        assertNull(data.counts.borrowingLimit)
        assertNull(data.currentLoan)
        assertNull(data.reservation)
        assertNull(data.printRequest)
        assertNull(data.latestNotification)
        assertTrue(data.recentHistory.isEmpty())
        assertTrue(data.recommendations.isEmpty())
        assertTrue(data.schedule.isEmpty())
    }

    @Test
    fun kpiNotesFollowTheWeb() {
        assertEquals("No fixed borrowing limit", limitNote(null, 0))
        assertEquals("1 slot remaining", limitNote(2, 1))
        assertEquals("2 slots remaining", limitNote(2, 0))
        assertEquals("0 slots remaining", limitNote(2, 3))
        assertEquals("Ready for pickup", reservationNote("ready_for_pickup", 1))
        assertEquals("Active in queue", reservationNote(null, 1))
        assertEquals("No active requests", reservationNote(null, 0))
        assertEquals("Needs review", unreadNote(3))
        assertEquals("All caught up", unreadNote(0))
        assertEquals("Settle before borrowing", finesNote(25.0))
        assertEquals("All settled", finesNote(0.0))
    }

    @Test
    fun greetingUsesTheFirstName() {
        assertEquals("Test", firstName("Test Student"))
        assertEquals("Library user", firstName(" "))
        assertEquals("Library user", firstName(null))
    }

    @Test
    fun subtitleFollowsTheRole() {
        assertEquals(
            "Manage your teaching loans, research access, print requests, and campus library status.",
            dashboardSubtitle(UserType.FACULTY),
        )
        assertEquals(
            "Track your borrowing slots, reservations, fines, clearance standing, and today’s library hours.",
            dashboardSubtitle(UserType.STUDENT),
        )
    }

    @Test
    fun todayChip() {
        val schedule = listOf(
            DashboardDay(day = 4, isOpen = true, opensAt = "08:00:00", closesAt = "17:00:00"),
            DashboardDay(day = 7, isOpen = false, opensAt = null, closesAt = null),
        )
        assertEquals("Open · 8:00 AM – 5:00 PM", todayChip(schedule, 4))
        assertEquals("Closed today", todayChip(schedule, 7))
        assertEquals("Closed today", todayChip(schedule, 2))
    }

    private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""

    @Test
    fun failureKeepsTheLastData() = runBlocking {
        val calls = AtomicInteger()
        ApiClient.apiOverride = routedLibraryApi { request ->
            if (request.url.encodedPath != "/api/v1/dashboard") return@routedLibraryApi 404 to ""
            when (calls.incrementAndGet()) {
                1, 3 -> 200 to fullPayload
                else -> 500 to """{"success":false,"code":"SERVER_ERROR","message":"Down."}"""
            }
        }
        repository.loadDashboard()
        val first = repository.dashboard
        assertNotNull(first)
        assertNull(repository.dashboardError)

        runCatching { repository.loadDashboard() }
        assertEquals(first, repository.dashboard)
        assertNotNull(repository.dashboardError)

        repository.loadDashboard()
        assertNull(repository.dashboardError)
    }

    @Test
    fun facultyAndStudentShareOnePayload() {
        val faculty = parse(
            """{"success":true,"data":{"user":{"name":"Test Faculty","role":"Faculty"},
            "summary":{"borrowingLimit":null,"activeLoans":0},
            "printRequest":{"id":1,"fileName":"f.pdf","copies":1,"printType":"Color","cost":5,"status":"completed"}}}""",
        ).toDashboardData()
        assertEquals("Faculty", faculty.role)
        assertNull(faculty.counts.borrowingLimit)
        assertEquals("No fixed borrowing limit", limitNote(faculty.counts.borrowingLimit, faculty.counts.activeLoans))
        assertEquals("f.pdf", faculty.printRequest?.fileName)
    }

    @Test
    fun lateDashboardReplyIsDropped() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        ApiClient.apiOverride = routedLibraryApi { request ->
            if (request.url.encodedPath == "/api/v1/dashboard") {
                started.countDown()
                release.await(10, TimeUnit.SECONDS)
                200 to fullPayload
            } else {
                404 to ""
            }
        }
        runBlocking {
            val load = launch(Dispatchers.Default) { runCatching { repository.loadDashboard() } }
            assertTrue("dashboard request never started", started.await(10, TimeUnit.SECONDS))
            repository.logout()
            release.countDown()
            load.join()
        }
        assertNull(repository.dashboard)
        assertNull(repository.dashboardSummary)
        assertNull(repository.dashboardError)
    }

    @Test
    fun occupancyLabelsFollowTheWeb() {
        assertEquals("Very busy", occupancyLabel(85))
        assertEquals("Moderate", occupancyLabel(84))
        assertEquals("Moderate", occupancyLabel(60))
        assertEquals("Seats available", occupancyLabel(59))
        assertEquals(StatusTone.Error, occupancyTone(85))
        assertEquals(StatusTone.Warning, occupancyTone(60))
        assertEquals(StatusTone.Success, occupancyTone(10))
    }

    @Test
    fun clearanceLabelsFollowTheWeb() {
        val now = Instant.parse("2026-12-10T00:00:00Z")
        val past = "2026-12-01T09:00:00.000Z"
        val future = "2026-12-20T09:00:00.000Z"
        assertEquals("Approved by override", clearanceLabel("Cleared", "Not Cleared", null, now))
        assertEquals("Requirements complete", clearanceLabel("Cleared", "Cleared", null, now))
        assertEquals("Clearance overdue", clearanceLabel("Not Cleared", null, past, now))
        assertEquals("Requirements to complete", clearanceLabel("Not Cleared", null, future, now))
        assertEquals("Requirements to complete", clearanceLabel("Not Cleared", null, null, now))
    }

    @Test
    fun clearanceLineFollowsTheRole() {
        assertEquals("Deadline: Dec 15, 2026, 5:00 PM", clearanceLine("2026-12-15T09:00:00.000Z", UserType.STUDENT))
        assertEquals("No schedule yet for clearance day.", clearanceLine(null, UserType.FACULTY))
        assertEquals("Keep your library obligations up to date.", clearanceLine(null, UserType.STUDENT))
    }

    @Test
    fun statusCardFieldsMap() {
        val data = parse(fullPayload).toDashboardData()
        assertEquals(12, data.occupancy?.current)
        assertEquals(80, data.occupancy?.capacity)
        assertEquals("2026-12-25", data.nextClosure?.date)
        assertEquals("Christmas Day", data.nextClosure?.reason)
        assertEquals("Notice", data.announcement?.title)
        assertEquals("Normal", data.announcement?.priority)
        assertTrue(data.hasMapPath)
        val bare = parse("""{"success":true,"data":{"announcement":{"title":"","message":""}}}""").toDashboardData()
        assertNull(bare.occupancy)
        assertNull(bare.announcement)
        assertNull(bare.nextClosure)
    }

    @Test
    fun liveStatusUpdatesWithTheNextReply() = runBlocking {
        val calls = AtomicInteger()
        ApiClient.apiOverride = routedLibraryApi { request ->
            if (request.url.encodedPath != "/api/v1/dashboard") return@routedLibraryApi 404 to ""
            val current = if (calls.incrementAndGet() == 1) 10 else 90
            200 to """{"success":true,"data":{"occupancy":{"current":$current,"capacity":100}}}"""
        }
        repository.loadDashboard()
        assertEquals(10, repository.dashboard?.occupancy?.current)
        repository.loadDashboard()
        val occupancy = repository.dashboard?.occupancy ?: error("no occupancy")
        assertEquals(90, occupancy.current)
        assertEquals("Very busy", occupancyLabel(occupancy.current * 100 / occupancy.capacity))
    }

    @Test
    fun unpaidBlocksBorrowing() {
        assertEquals(
            "Settle your unpaid balance of ₱25.00 before borrowing.",
            borrowBlockReason(outstandingFines = 25.0, borrowingLimit = 2, activeBookCount = 0, cartCount = 0),
        )
        assertEquals(
            "Settle your unpaid balance of ₱25.00 before borrowing books.",
            borrowBlockBanner(outstandingFines = 25.0, borrowingLimit = 2, activeBookCount = 0, cartCount = 0),
        )
    }

    @Test
    fun limitBlocksBorrowing() {
        assertEquals(
            "Borrowing limit reached (2 of 2).",
            borrowBlockReason(outstandingFines = 0.0, borrowingLimit = 2, activeBookCount = 1, cartCount = 1),
        )
        assertEquals(
            "Borrowing limit reached (2 of 2). Return a book or remove an item from your cart to borrow another.",
            borrowBlockBanner(outstandingFines = 0.0, borrowingLimit = 2, activeBookCount = 1, cartCount = 1),
        )
        assertNull(borrowBlockReason(0.0, 2, 1, 0))
    }

    @Test
    fun facultyHasNoLimit() {
        assertNull(borrowBlockReason(outstandingFines = 0.0, borrowingLimit = null, activeBookCount = 9, cartCount = 9))
        assertNull(borrowBlockBanner(outstandingFines = 0.0, borrowingLimit = null, activeBookCount = 9, cartCount = 9))
    }

    @Test
    fun addedNotice() {
        assertEquals("Clean code was added to your borrow cart.", recommendationAddedNotice("Clean code"))
    }

    @Test
    fun borrowingARecommendationAddsItToTheLocalCartOnce() = runBlocking {
        val loaded = Book(
            id = "31", title = "R1", author = "A1", isbn = "", category = "", yearPublished = 2020, publisher = "",
            shelfLocation = "", availableCopies = 2, totalCopies = 2, description = "", callNumber = "",
        )
        repository.books.add(loaded)
        val state = RecommendationBorrowState()
        val rec = DashboardRecommendation("31", "R1", "A1", 2, null)

        state.borrow(repository, rec)
        assertEquals("R1 was added to your borrow cart.", state.notice)
        assertNull(state.error)
        assertNull(state.addingId)
        assertEquals(listOf("31"), repository.cart.map { it.book.id })

        state.borrow(repository, rec)
        assertNull(state.notice)
        assertEquals("This book is already in your borrow cart.", state.error)
        assertEquals(1, repository.cart.size)

        // An id that is neither loaded nor numeric cannot be fetched.
        state.borrow(repository, DashboardRecommendation("x", "Missing", "A", 1, null))
        assertEquals("The book could not be added to the cart.", state.error)
        assertEquals(1, repository.cart.size)
    }
}
