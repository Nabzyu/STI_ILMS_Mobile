package com.example.stismartlib

import com.example.stismartlib.session.InMemorySessionStorage
import com.example.stismartlib.session.openWithRetry
import com.example.stismartlib.support.signedInSession
import com.example.stismartlib.data.models.UserType
import java.security.GeneralSecurityException
import java.security.KeyStoreException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionStoreFallbackTest {
    private val events = mutableListOf<String>()
    private val warnings = mutableListOf<String>()

    /** Runs [openWithRetry] with recording lambdas; [creates] answers each create call in order. */
    private fun open(vararg creates: () -> String): String? {
        var call = 0
        return openWithRetry(
            create = {
                events += "create"
                creates[call++]()
            },
            deletePrefsFile = { events += "delete:$it" },
            deleteMasterKey = { events += "deleteMasterKey" },
            warn = {
                warnings += it
                events += "warn:$it"
            },
        )
    }

    private fun fails(error: Exception = GeneralSecurityException("boom")): () -> String = { throw error }

    @Test
    fun firstOpenSucceedsWithoutWiping() {
        val result = open({ "store" })

        assertEquals("store", result)
        assertEquals(1, events.count { it == "create" })
        assertEquals(listOf("delete:smartlib_session_fallback"), events.filter { it.startsWith("delete:") })
        assertFalse(events.contains("deleteMasterKey"))
        assertTrue(warnings.isEmpty())
    }

    @Test
    fun legacyFallbackFileIsDeletedBeforeTheFirstOpen() {
        open({ "store" })

        assertEquals("delete:smartlib_session_fallback", events.first())
        assertTrue(events.indexOf("delete:smartlib_session_fallback") < events.indexOf("create"))
    }

    @Test
    fun failedOpenWipesFileAndMasterKeyThenRetriesOnce() {
        val result = open(fails(), { "second" })

        assertEquals("second", result)
        assertEquals(
            listOf(
                "delete:smartlib_session_fallback",
                "create",
                "warn:GeneralSecurityException",
                "delete:smartlib_session",
                "deleteMasterKey",
                "create",
            ),
            events,
        )
    }

    @Test
    fun bothOpensFailingReturnsNullAfterExactlyTwoAttempts() {
        val result = open(fails(), fails())

        assertNull(result)
        assertEquals(2, events.count { it == "create" })
        assertEquals(1, events.count { it == "deleteMasterKey" })
        assertEquals(2, warnings.size)
    }

    @Test
    fun warningsCarryOnlyTheExceptionClassName() {
        open(fails(GeneralSecurityException("token=secret-abc")), fails(GeneralSecurityException("token=secret-abc")))

        assertTrue(warnings.isNotEmpty())
        assertTrue(warnings.all { it == "GeneralSecurityException" })
        assertTrue(warnings.none { it.contains("secret-abc") })
    }

    @Test
    fun recoveryDeletesOnlyTheSessionFiles() {
        open({ "store" })
        open(fails(), { "second" })
        open(fails(), fails())

        val deleted = events.filter { it.startsWith("delete:") }.map { it.removePrefix("delete:") }
        assertTrue(deleted.isNotEmpty())
        assertTrue(deleted.all { it == "smartlib_session_fallback" || it == "smartlib_session" })
    }

    @Test
    fun inMemoryStorageReadsBackASavedSession() {
        val storage = InMemorySessionStorage()

        storage.save(token = "token-a", accountId = 1, schoolId = "TEST0001", fullName = "Test Student", role = "Student")

        assertEquals("token-a", storage.getToken())
        assertEquals(signedInSession("token-a"), storage.getSession())
    }

    @Test
    fun aThrowingDeleteNeverStopsTheOpen() {
        var creates = 0
        val result = openWithRetry(
            create = {
                creates++
                if (creates == 1) throw GeneralSecurityException("boom") else "second"
            },
            deletePrefsFile = { throw IllegalStateException("cannot delete $it") },
            deleteMasterKey = { throw KeyStoreException("no alias") },
            warn = { warnings += it },
        )

        assertEquals("second", result)
        assertEquals(2, creates)
        assertTrue(warnings.toSet().all { it in setOf("IllegalStateException", "GeneralSecurityException", "KeyStoreException") })
        assertTrue(warnings.containsAll(listOf("IllegalStateException", "GeneralSecurityException", "KeyStoreException")))
    }

    private fun saved(
        token: String = "token-a",
        accountId: Int = 1,
        schoolId: String = "TEST0001",
        fullName: String? = "Test Student",
        role: String = "Student",
    ) = InMemorySessionStorage().also { it.save(token, accountId, schoolId, fullName, role) }

    @Test
    fun blankTokenMeansSignedOut() {
        val storage = saved(token = "  ")

        assertNull(storage.getToken())
        assertNull(storage.getSession())
    }

    @Test
    fun invalidIdentityKeepsTokenButHasNoSession() {
        listOf(saved(accountId = -1), saved(schoolId = " "), saved(role = "")).forEach {
            assertEquals("token-a", it.getToken())
            assertNull(it.getSession())
        }
    }

    @Test
    fun blankFullNameFallsBackToSchoolId() {
        assertEquals("TEST0001", saved(fullName = null).getSession()?.fullName)
        assertEquals("TEST0001", saved(fullName = "").getSession()?.fullName)
    }

    @Test
    fun updateTokenIsIgnoredWhenSignedOut() {
        val storage = InMemorySessionStorage()

        storage.updateToken("token-b")

        assertNull(storage.getToken())
    }

    @Test
    fun updateTokenReplacesOnlyTheToken() {
        val storage = saved()

        storage.updateToken("token-b")

        assertEquals(signedInSession("token-b"), storage.getSession())
    }

    @Test
    fun updateTokenRacingClearNeverRevivesTheSession() {
        repeat(2000) {
            val storage = saved()
            val updater = Thread { storage.updateToken("token-b") }

            updater.start()
            storage.clear()
            updater.join()

            assertNull(storage.getToken())
        }
    }

    @Test
    fun clearSignsOut() {
        val storage = saved()

        storage.clear()

        assertNull(storage.getToken())
        assertNull(storage.getSession())
        assertEquals(UserType.fromServerRole(null), storage.userType())
    }

    @Test
    fun userTypeFollowsTheSavedRole() {
        assertEquals(UserType.fromServerRole("Student"), saved(role = "Student").userType())
    }
}
