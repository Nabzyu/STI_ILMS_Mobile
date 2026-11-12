package com.example.stismartlib

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.support.FakeSessionStore
import java.lang.reflect.Field
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * TEST-01: a session end must leave no account data behind. The guard scans the repository's own
 * Compose state fields by reflection, so a newly added field that is not cleared fails by name.
 */
class LogoutClearsStateTest {
    private val sentinel = Any()

    private fun repository() = LibraryRepository(FakeSessionStore(), clock = { 0L })

    private fun stateFields(): List<Field> =
        LibraryRepository::class.java.declaredFields
            .filter {
                MutableState::class.java.isAssignableFrom(it.type) ||
                    SnapshotStateList::class.java.isAssignableFrom(it.type)
            }
            .onEach { it.isAccessible = true }
            .sortedBy { it.name }

    private fun isList(field: Field) = SnapshotStateList::class.java.isAssignableFrom(field.type)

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

    private fun setPlain(repo: LibraryRepository, name: String, value: String?) {
        LibraryRepository::class.java.getDeclaredField(name).apply { isAccessible = true }.set(repo, value)
    }

    private fun getPlain(repo: LibraryRepository, name: String): Any? =
        LibraryRepository::class.java.getDeclaredField(name).apply { isAccessible = true }.get(repo)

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
        listOf("cart", "books", "notifications", "reservations", "isLoading\$delegate", "catalogViewer\$delegate")
            .forEach { assertTrue("guard did not find $it", it in names) }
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
        setPlain(viaLogout, "pendingResetToken", "secret-test")
        setPlain(viaLogout, "pendingActivationGrant", "secret-test")
        viaLogout.logout()
        assertNull(getPlain(viaLogout, "pendingResetToken"))
        assertNull(getPlain(viaLogout, "pendingActivationGrant"))

        val viaServer = repository()
        signedIn(viaServer)
        setPlain(viaServer, "pendingResetToken", "secret-test")
        setPlain(viaServer, "pendingActivationGrant", "secret-test")
        viaServer.onServerSessionEnded("JWT_INVALID")
        assertNull(getPlain(viaServer, "pendingResetToken"))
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
}
