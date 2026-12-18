package com.example.stismartlib

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentOptions
import com.example.stismartlib.data.models.PaymentOptionsState
import com.example.stismartlib.data.models.PaymentTargetKey
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.support.FakeSessionStore
import com.example.stismartlib.support.routedLibraryApi
import com.example.stismartlib.support.signedInSession
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.lang.reflect.Field
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * TEST-01: a session end must leave no account data behind. The guard scans the repository's own
 * Compose state fields by reflection, so a newly added field that is not cleared fails by name.
 * The guard scans every owner of session-scoped state, so state moved to another class is still checked.
 */
class LogoutClearsStateTest {
    private val sentinel = Any()

    private fun repository() = LibraryRepository(FakeSessionStore(), clock = { 0L })

    /** Every object that declares session-scoped Compose state; add each new feature repository here. */
    private fun owners(repo: LibraryRepository): List<Any> =
        listOf(repo, repo.auth, repo.profileRepository, repo.printing, repo.lists, repo.catalog, repo.push, repo.payments)

    /** A Compose state field; [get] reads it from the one owner whose class declares it. */
    private inner class StateField(val reflected: Field) {
        val name: String
            get() = reflected.name

        fun get(repo: LibraryRepository): Any? =
            reflected.get(owners(repo).single { it.javaClass == reflected.declaringClass })
    }

    private fun stateFields(): List<StateField> =
        owners(repository()).flatMap { it.javaClass.declaredFields.asList() }
            .filter {
                MutableState::class.java.isAssignableFrom(it.type) ||
                    SnapshotStateList::class.java.isAssignableFrom(it.type)
            }
            .onEach { it.isAccessible = true }
            .map { StateField(it) }
            .sortedBy { it.name }

    private fun isList(field: StateField) = SnapshotStateList::class.java.isAssignableFrom(field.reflected.type)

    @Suppress("UNCHECKED_CAST")
    private fun seed(repo: LibraryRepository, except: Set<String> = emptySet()) {
        stateFields().filter { it.name !in except }.forEach {
            if (isList(it)) (it.get(repo) as MutableList<Any?>).add(sentinel)
            else (it.get(repo) as MutableState<Any?>).value = sentinel
        }
    }

    /** Names of fields still holding the seeded sentinel, sorted so the failure message is stable. */
    @Suppress("UNCHECKED_CAST")
    private fun uncleared(repo: LibraryRepository): List<String> =
        stateFields().filter {
            if (isList(it)) (it.get(repo) as List<Any?>).isNotEmpty()
            else (it.get(repo) as MutableState<Any?>).value === sentinel
        }.map { it.name }.sorted()

    /** The owner that declares the plain field [name], wherever it lives. */
    private fun plainOwner(repo: LibraryRepository, name: String): Any =
        owners(repo).firstOrNull { owner -> owner.javaClass.declaredFields.any { it.name == name } }
            ?: error("no owner declares $name")

    private fun plainField(owner: Any, name: String): Field =
        owner.javaClass.getDeclaredField(name).apply { isAccessible = true }

    private fun setPlain(repo: LibraryRepository, name: String, value: String?) {
        val owner = plainOwner(repo, name)
        plainField(owner, name).set(owner, value)
    }

    private fun getPlain(repo: LibraryRepository, name: String): Any? {
        val owner = plainOwner(repo, name)
        return plainField(owner, name).get(owner)
    }

    private fun signedIn(repo: LibraryRepository) {
        repo.session = LibrarySession(isAuthenticated = true)
    }

    @Test
    fun logoutResetsEveryStateFieldAndList() {
        val repo = repository()
        // session$delegate is seeded too: logout() -> endLocalSession() never reads session before
        // replacing it, so the guard also proves the session itself is replaced.
        seed(repo)
        repo.logout()
        assertEquals("fields not cleared by logout()", emptyList<String>(), uncleared(repo))
    }

    @Test
    fun guardFindsTheRepositoryState() {
        val names = stateFields().map { it.name }
        assertTrue("found only ${names.size} state fields", names.size >= 30)
        listOf(
            "cart",
            "books",
            "notifications",
            "reservations",
            "isLoading\$delegate",
            "catalogViewer\$delegate",
            "optionsByTarget\$delegate",
            "activeResult\$delegate",
            "succeededReloadedIds\$delegate",
            "transactions",
            "transactionsCursor\$delegate",
            "transactionsFilter\$delegate",
        ).forEach { assertTrue("guard did not find $it", it in names) }
    }

    @Test
    fun serverSessionEndResetsEverythingAndKeepsTheReason() {
        val repo = repository()
        // session$delegate is not seeded: onServerSessionEnded reads session.isAuthenticated first, so a
        // sentinel Any() there would throw ClassCastException. A real signed-in session is used and
        // asserted reset below.
        seed(repo, except = setOf("session\$delegate"))
        signedIn(repo)
        repo.onServerSessionEnded("JWT_INVALID")
        assertEquals("fields not cleared by onServerSessionEnded()", emptyList<String>(), uncleared(repo))
        assertFalse(repo.session.isAuthenticated)
        assertEquals("JWT_INVALID", repo.sessionEndReason)
    }

    @Test
    fun sessionEndClearsPendingRecoverySecrets() {
        val viaLogout = repository()
        setPlain(viaLogout, "pendingActivationGrant", "secret-test")
        viaLogout.logout()
        assertNull(getPlain(viaLogout, "pendingActivationGrant"))

        val viaServer = repository()
        signedIn(viaServer)
        setPlain(viaServer, "pendingActivationGrant", "secret-test")
        viaServer.onServerSessionEnded("JWT_INVALID")
        assertNull(getPlain(viaServer, "pendingActivationGrant"))
    }

    @Test
    fun logoutOnAFreshRepositoryLeavesItEmpty() {
        val repo = repository()
        repo.logout()
        assertTrue(stateFields().filter(::isList).all { (it.get(repo) as List<*>).isEmpty() })
        assertFalse(repo.session.isAuthenticated)
        assertNull(repo.sessionEndReason)
    }

    @Test
    fun aSecondSessionEndKeepsTheFirstReason() {
        val repo = repository()
        signedIn(repo)
        repo.onServerSessionEnded("ACCOUNT_ACCESS_REVOKED")
        repo.onServerSessionEnded("JWT_INVALID")
        assertEquals("ACCOUNT_ACCESS_REVOKED", repo.sessionEndReason)

        val afterLogout = repository()
        signedIn(afterLogout)
        afterLogout.logout()
        afterLogout.onServerSessionEnded("JWT_INVALID")
        assertNull(afterLogout.sessionEndReason)
    }

    @Test
    fun logoutClearsTheRefreshTokenAndKeepsTheDeviceCookie() {
        val cookie = "__Host-library-device-11111111-2222-3333-4444-555555555555=TESTDEVICETOKEN"
        val store = FakeSessionStore(signedInSession("token-a"))
        store.saveRefresh("refresh-a", 1_000L)
        store.saveDeviceCookie(cookie)
        ApiClient.initialize(store)
        ApiClient.apiOverride = routedLibraryApi(reply = { 200 to """{"success":true,"data":{"signedOut":true}}""" })
        try {
            val job = LibraryRepository(store, clock = { 0L }).logout()

            runBlocking { withTimeout(5_000) { job?.join() } }
            assertNull(store.getToken())
            assertNull(store.refreshToken())
            assertNull(store.accessExpiresAt())
            assertEquals(cookie, store.deviceCookie())
        } finally {
            ApiClient.apiOverride = null
        }
    }

    @Test
    fun sessionEndClearsPopulatedPaymentState() {
        val paymentId = "11111111-2222-3333-4444-555555555555"
        val key = PaymentTargetKey(PaymentKind.Fine, 12)
        val previewOptions = PaymentOptions(
            enabled = true,
            isSample = true,
            localPreview = true,
            demoWalletEnabled = false,
            paymentAllowed = true,
            balanceCentavos = 10_000L,
            methods = emptyList(),
            active = null,
        )

        @Suppress("UNCHECKED_CAST")
        fun succeededIds(repo: LibraryRepository): Set<String> {
            val delegate = repo.payments.javaClass.getDeclaredField("succeededReloadedIds\$delegate")
                .apply { isAccessible = true }
                .get(repo.payments) as MutableState<Set<String>>
            return delegate.value
        }

        fun populate(repo: LibraryRepository) {
            repo.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
            repo.applyPreviewPayments(mapOf(key to PaymentOptionsState(options = previewOptions)))
            runBlocking { repo.checkOrReadPayment(paymentId) }
            assertEquals(1, repo.paymentOptionsByTarget.size)
            assertEquals(paymentId, repo.activePaymentResult?.paymentId)
            assertEquals(setOf(paymentId), succeededIds(repo))
        }

        val store = FakeSessionStore(signedInSession("token-a"))
        ApiClient.initialize(store)
        ApiClient.apiOverride = routedLibraryApi { request ->
            when (request.url.encodedPath) {
                "/api/v1/user/payments/$paymentId/check" ->
                    200 to """{"success":true,"data":{"paymentId":"$paymentId","kind":"Fine","targetId":12,"state":"Succeeded","remainingCentavos":0}}"""
                "/api/v1/fines/me" -> 200 to """{"success":true,"data":{"items":[]}}"""
                "/api/v1/fines/receipts", "/api/v1/user/service-charges", "/api/v1/printing/requests" ->
                    200 to """{"success":true,"data":[]}"""
                "/api/v1/clearance/me" -> 200 to """{"success":true,"data":{"status":"Cleared"}}"""
                "/api/v1/borrow/cart-state" -> 200 to """{"success":true,"data":{"outstandingBalance":0}}"""
                else -> 200 to """{"success":true,"data":{}}"""
            }
        }
        try {
            val viaLogout = LibraryRepository(FakeSessionStore(signedInSession("token-a")), clock = { 0L })
            populate(viaLogout)
            viaLogout.logout()
            assertTrue(viaLogout.paymentOptionsByTarget.isEmpty())
            assertNull(viaLogout.activePaymentResult)
            assertTrue(succeededIds(viaLogout).isEmpty())

            val viaServerEnd = LibraryRepository(FakeSessionStore(signedInSession("token-a")), clock = { 0L })
            populate(viaServerEnd)
            viaServerEnd.onServerSessionEnded("JWT_INVALID")
            assertTrue(viaServerEnd.paymentOptionsByTarget.isEmpty())
            assertNull(viaServerEnd.activePaymentResult)
            assertTrue(succeededIds(viaServerEnd).isEmpty())
        } finally {
            ApiClient.apiOverride = null
        }
    }
}
