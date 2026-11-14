package com.example.stismartlib

import android.content.SharedPreferences
import com.example.stismartlib.session.PrefsSessionStorage
import com.example.stismartlib.ui.auth.UserType
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrefsSessionStorageTest {
    private val warnings = mutableListOf<String>()

    /** Prefs whose every call throws, like an encrypted file whose values no longer decrypt. */
    private fun undecryptablePrefs(): SharedPreferences = Proxy.newProxyInstance(
        javaClass.classLoader,
        arrayOf(SharedPreferences::class.java),
    ) { _, _, _ -> throw SecurityException("token=secret-abc") } as SharedPreferences

    private fun storage() = PrefsSessionStorage(undecryptablePrefs()) { warnings += it }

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
}
