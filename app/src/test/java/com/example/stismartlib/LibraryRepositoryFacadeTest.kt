package com.example.stismartlib

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.example.stismartlib.data.DashboardCounts
import com.example.stismartlib.data.DashboardData
import com.example.stismartlib.data.models.DayHours
import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySchedule
import com.example.stismartlib.data.PageCursor
import com.example.stismartlib.data.models.ClearanceStanding
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentOptions
import com.example.stismartlib.data.models.PaymentOptionsState
import com.example.stismartlib.data.models.PaymentTargetKey
import com.example.stismartlib.support.FakeSessionStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek
import java.util.Collections
import java.util.IdentityHashMap

/** CLN-01 safety net: facade properties are read live from the repository and are observable by Compose. */
class LibraryRepositoryFacadeTest {
    private lateinit var repository: LibraryRepository

    @Before
    fun setUp() {
        repository = LibraryRepository(FakeSessionStore(), clock = { 0L })
    }

    @Test
    fun sessionRoundTripsThroughItsSetter() {
        repository.session = LibrarySession(isAuthenticated = true, accountId = 5, schoolId = "TEST0005")

        assertEquals(5, repository.session.accountId)
        assertEquals("TEST0005", repository.session.schoolId)
    }

    @Test
    fun listPropertiesKeepOneIdentity() {
        assertSame(repository.books, repository.books)
        assertSame(repository.research, repository.research)
        assertSame(repository.cart, repository.cart)
        assertSame(repository.borrowingHistory, repository.borrowingHistory)
        assertSame(repository.reservations, repository.reservations)
        assertSame(repository.fines, repository.fines)
        assertSame(repository.notifications, repository.notifications)
        assertSame(repository.printHistory, repository.printHistory)
    }

    @Test
    fun seededStateIsReadLiveThroughTheFacade() {
        val schedule = LibrarySchedule(
            weekly = listOf(DayHours(DayOfWeek.MONDAY, isOpen = true, opensAt = "08:00", closesAt = "17:00")),
            closures = emptyList(),
        )
        val standing = ClearanceStanding(
            isCleared = true,
            statusLabel = "Cleared",
            reason = "",
            checkedAt = null,
            activeLoans = 0,
            unpaidOverdueFines = 0.0,
            unpaidReplacementCharges = 0.0,
            totalOutstanding = 0.0,
        )
        val dashboard = DashboardData(
            userName = "", program = null, role = null, schedule = emptyList(), counts = DashboardCounts(),
            currentLoan = null, reservation = null, printRequest = null, latestNotification = null,
            recentHistory = emptyList(), recommendations = emptyList(),
        )

        val paymentKey = PaymentTargetKey(PaymentKind.Fine, 12)
        val paymentState = PaymentOptionsState(
            options = PaymentOptions(
                enabled = true,
                isSample = true,
                localPreview = true,
                demoWalletEnabled = false,
                paymentAllowed = true,
                balanceCentavos = 5_000L,
                methods = emptyList(),
                active = null,
            ),
        )

        repository.applyPreviewPaging()
        repository.applyPreviewSchedule(schedule)
        repository.applyPreviewClearance(standing)
        repository.applyPreviewDashboard(dashboard)
        repository.applyPreviewPayments(mapOf(paymentKey to paymentState))

        assertEquals(PageCursor(1, 2), repository.booksCursor)
        assertEquals(PageCursor(1, 2), repository.researchCursor)
        assertEquals(PageCursor(1, 2), repository.historyCursor)
        assertSame(schedule, repository.librarySchedule)
        assertSame(standing, repository.clearance)
        assertSame(dashboard, repository.dashboard)
        assertEquals(paymentState, repository.paymentOptionsByTarget[paymentKey])
    }

    @Test
    fun everyForwardedReadIsSeenByASnapshotReadObserver() {
        val seen: MutableSet<Any> = Collections.newSetFromMap(IdentityHashMap())
        val snapshot = Snapshot.takeSnapshot(readObserver = { seen.add(it) })
        try {
            snapshot.enter {
                repository.session
                repository.isLoading
                repository.lastError
                repository.books.size
                repository.cart.size
                repository.profile
                repository.printServiceAccepting
                repository.dashboard
                repository.clearance
                repository.booksCursor
                repository.paymentOptionsByTarget
                repository.activePaymentResult
            }
        } finally {
            snapshot.dispose()
        }

        assertTrue("saw ${seen.size} state objects", seen.size >= 12)
    }

    private fun declaresComposeState(type: Class<*>) = type.declaredFields.any {
        MutableState::class.java.isAssignableFrom(it.type) || SnapshotStateList::class.java.isAssignableFrom(it.type)
    }

    @Test
    fun facadeDeclaresNoComposeState() {
        assertTrue(!declaresComposeState(LibraryRepository::class.java))
    }

    @Test
    fun featureRepositoriesShareOneAuth() {
        fun field(owner: Any, name: String) =
            owner.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(owner)

        listOf(repository.catalog, repository.lists, repository.printing, repository.profileRepository, repository.payments).forEach {
            assertSame("${it.javaClass.simpleName} auth", repository.auth, field(it, "auth"))
        }
        assertSame(repository.lists, field(repository.catalog, "lists"))
        listOf(repository.auth, repository.catalog, repository.lists, repository.printing, repository.profileRepository, repository.payments)
            .forEach { assertTrue("${it.javaClass.simpleName} owns Compose state", declaresComposeState(it.javaClass)) }
    }
}
