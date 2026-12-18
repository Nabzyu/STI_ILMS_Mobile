package com.example.stismartlib

import android.content.SharedPreferences
import com.example.stismartlib.session.InMemorySessionStorage
import com.example.stismartlib.session.PrefsSessionStorage
import com.example.stismartlib.session.SessionStorage
import com.example.stismartlib.support.FakeSessionStore
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val EXPIRY = 1_700_000_000_000L
private const val NEXT_EXPIRY = 1_700_000_900_000L

/** The refresh token and access expiry are kept, rotated and cleared the same way by every SessionStorage. */
class RefreshStorageClearTest {
    private val warnings = mutableListOf<String>()

    /** Working in-memory SharedPreferences; [commitWorks] false makes every commit() report failure. */
    private fun fakePrefs(values: MutableMap<String, Any> = mutableMapOf(), commitWorks: () -> Boolean = { true }): SharedPreferences {
        val editor = Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(SharedPreferences.Editor::class.java),
        ) { proxy, method, args ->
            val pending = values // edits apply on commit, so a failed commit changes nothing
            when (method.name) {
                "putString", "putInt", "putLong" -> {
                    staged += { args[1]?.let { value -> pending[args[0] as String] = value } }
                    proxy
                }
                "remove" -> {
                    staged += { pending.remove(args[0] as String) }
                    proxy
                }
                "commit" -> commitWorks().also { ok ->
                    if (ok) staged.forEach { it() }
                    staged.clear()
                }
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
                "getLong" -> values[args[0] as String] ?: args[1]
                "edit" -> editor
                else -> null
            }
        } as SharedPreferences
    }

    private val staged = mutableListOf<() -> Unit>()

    private fun prefsStorage(prefs: SharedPreferences = fakePrefs()): SessionStorage =
        PrefsSessionStorage(prefs, warn = { warnings += it })

    private val storages: Map<String, () -> SessionStorage> = mapOf(
        "fake" to { FakeSessionStore() },
        "inMemory" to { InMemorySessionStorage() },
        "prefs" to { prefsStorage() },
    )

    private fun SessionStorage.signIn() = save("token-a", 7, "TEST0001", "Test Student", "student")

    private fun eachStorage(check: SessionStorage.() -> Unit) =
        storages.forEach { (name, create) ->
            try {
                create().apply { signIn() }.check()
            } catch (error: AssertionError) {
                throw AssertionError("$name: ${error.message}", error)
            }
        }

    @Test
    fun savedRefreshTokenAndExpiryReadBack() = eachStorage {
        saveRefresh("refresh-a", EXPIRY)

        assertEquals("refresh-a", refreshToken())
        assertEquals(EXPIRY, accessExpiresAt())
    }

    @Test
    fun clearRemovesTheRefreshTokenAndExpiry() = eachStorage {
        saveRefresh("refresh-a", EXPIRY)

        clear()

        assertNull(refreshToken())
        assertNull(accessExpiresAt())
    }

    @Test
    fun aRepeatedSaveForTheSameIdentityKeepsTheRefreshToken() = eachStorage {
        saveRefresh("refresh-a", EXPIRY)

        save("token-a", 7, "TEST0001", "Test Student", "student")

        assertEquals("refresh-a", refreshToken())
        assertEquals(EXPIRY, accessExpiresAt())
    }

    @Test
    fun savingNullRemovesBothValues() = eachStorage {
        saveRefresh("refresh-a", EXPIRY)

        saveRefresh(null, null)

        assertNull(refreshToken())
        assertNull(accessExpiresAt())
    }

    @Test
    fun saveRefreshWhileSignedOutStoresNothing() = eachStorage {
        clear()

        saveRefresh("refresh-a", EXPIRY)

        assertNull(refreshToken())
    }

    @Test
    fun rotateWritesAllThreeWhenTheExpectedTokenIsStillStored() = eachStorage {
        saveRefresh("refresh-a", EXPIRY)

        assertTrue(rotate("refresh-a", "token-b", "refresh-b", NEXT_EXPIRY))

        assertEquals("token-b", getToken())
        assertEquals("refresh-b", refreshToken())
        assertEquals(NEXT_EXPIRY, accessExpiresAt())
    }

    @Test
    fun rotateWithAStaleTokenChangesNothing() = eachStorage {
        saveRefresh("refresh-a", EXPIRY)

        assertFalse(rotate("refresh-old", "token-b", "refresh-b", NEXT_EXPIRY))

        assertEquals("token-a", getToken())
        assertEquals("refresh-a", refreshToken())
        assertEquals(EXPIRY, accessExpiresAt())
    }

    @Test
    fun rotateAfterClearIsRefused() = eachStorage {
        saveRefresh("refresh-a", EXPIRY)
        clear()

        assertFalse(rotate("refresh-a", "token-b", "refresh-b", NEXT_EXPIRY))

        assertNull(getToken())
    }

    @Test
    fun prefsClearKeepsTheDeviceCookie() {
        val storage = prefsStorage(fakePrefs(mutableMapOf("device_cookie" to "library-device-x=1")))
        storage.signIn()
        storage.saveRefresh("refresh-a", EXPIRY)

        storage.clear()

        assertEquals("library-device-x=1", storage.deviceCookie())
        assertNull(storage.refreshToken())
    }

    @Test
    fun aFailedEncryptedWriteKeepsTheRefreshTokenInMemory() {
        var commitsWork = true
        val storage = prefsStorage(fakePrefs(commitWorks = { commitsWork }))
        storage.signIn()
        storage.saveRefresh("refresh-a", EXPIRY)
        commitsWork = false

        assertTrue(storage.rotate("refresh-a", "token-b", "refresh-b", NEXT_EXPIRY))

        assertEquals("token-b", storage.getToken())
        assertEquals("refresh-b", storage.refreshToken())
        assertEquals(NEXT_EXPIRY, storage.accessExpiresAt())
        storage.saveRefresh("refresh-c", EXPIRY)
        assertEquals("refresh-c", storage.refreshToken())
        assertTrue(warnings.none { it.contains("refresh") })
    }
}
