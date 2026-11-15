package com.example.stismartlib

import android.content.SharedPreferences
import com.example.stismartlib.session.PrefsSessionStorage
import com.example.stismartlib.data.models.UserType
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrefsSessionStorageTest {
    private val warnings = mutableListOf<String>()
    private var keptInMemoryCount = 0

    /** Prefs whose every call throws, like an encrypted file whose values no longer decrypt. */
    private fun undecryptablePrefs(): SharedPreferences = Proxy.newProxyInstance(
        javaClass.classLoader,
        arrayOf(SharedPreferences::class.java),
    ) { _, _, _ -> throw SecurityException("token=secret-abc") } as SharedPreferences

    /**
     * Prefs that read from [values] but whose writes fail: commit() throws when [commitThrows],
     * otherwise returns false. Nothing is ever written back to [values].
     */
    private fun unwritablePrefs(values: Map<String, Any>, commitThrows: Boolean): SharedPreferences {
        val editor = Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(SharedPreferences.Editor::class.java),
        ) { proxy, method, _ ->
            when (method.name) {
                "commit" -> if (commitThrows) throw SecurityException("token=secret-abc") else false
                "apply" -> Unit
                else -> proxy
            }
        }
        return Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(SharedPreferences::class.java),
        ) { _, method, args ->
            when (method.name) {
                "getString" -> values[args[0] as String] ?: args[1]
                "getInt" -> values[args[0] as String] ?: args[1]
                "edit" -> editor
                else -> null
            }
        } as SharedPreferences
    }

    private val signedIn = mapOf(
        "token" to "token-a",
        "account_id" to 7,
        "school_id" to "TEST0001",
        "full_name" to "Test Student",
        "role" to "student",
    )

    private fun storage(prefs: SharedPreferences = undecryptablePrefs()) = PrefsSessionStorage(
        prefs = prefs,
        warn = { warnings += it },
        keptInMemory = { keptInMemoryCount++ },
    )

    @Test
    fun undecryptableStoreReadsAsSignedOut() {
        val storage = storage()

        assertNull(storage.getToken())
        assertNull(storage.getSession())
        assertEquals(UserType.fromServerRole(null), storage.userType())
    }

    @Test
    fun updateTokenOnUndecryptableStoreIsANoOpInsteadOfThrowing() {
        storage().updateToken("token-b")
    }

    @Test
    fun readFailureWarnsWithTheClassNameOnly() {
        storage().getToken()

        assertEquals(listOf("SecurityException"), warnings)
        assertTrue(warnings.none { it.contains("secret-abc") })
    }

    @Test
    fun failedSaveKeepsTheSessionInMemoryForThisRun() {
        val storage = storage(unwritablePrefs(emptyMap(), commitThrows = true))

        storage.save("token-a", 7, "TEST0001", "Test Student", "student")

        assertEquals("token-a", storage.getToken())
        assertEquals("TEST0001", storage.getSession()?.schoolId)
        assertEquals(1, keptInMemoryCount)
        assertEquals(listOf("SecurityException"), warnings)
    }

    @Test
    fun saveWhoseCommitReturnsFalseAlsoFallsBackToMemory() {
        val storage = storage(unwritablePrefs(emptyMap(), commitThrows = false))

        storage.save("token-a", 7, "TEST0001", null, "student")

        assertEquals("token-a", storage.getToken())
        assertEquals(1, keptInMemoryCount)
    }

    @Test
    fun failedClearStillSignsOut() {
        val storage = storage(unwritablePrefs(signedIn, commitThrows = true))
        assertEquals("token-a", storage.getToken())

        storage.clear()

        assertNull(storage.getToken())
        assertNull(storage.getSession())
    }

    @Test
    fun failedTokenRenewalKeepsTheSessionWithTheNewToken() {
        val storage = storage(unwritablePrefs(signedIn, commitThrows = false))

        storage.updateToken("token-b")

        assertEquals("token-b", storage.getToken())
        assertEquals(7, storage.getSession()?.accountId)
        assertEquals("student", storage.getSession()?.role)
    }

    @Test
    fun onceInMemoryLaterWritesStayInMemory() {
        val storage = storage(unwritablePrefs(emptyMap(), commitThrows = true))

        storage.save("token-a", 7, "TEST0001", null, "student")
        storage.updateToken("token-b")
        storage.clear()

        assertNull(storage.getToken())
        assertEquals(1, keptInMemoryCount)
        assertEquals(1, warnings.size)
    }
}
