package com.example.stismartlib.session

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.stismartlib.ui.auth.UserType

data class StoredSession(
    val token: String,
    val accountId: Int,
    val schoolId: String,
    val fullName: String,
    val role: String,
)

/** What the network and repository layers need from the stored session; lets JVM tests swap in a fake. */
interface SessionStorage {
    fun getToken(): String?
    fun getSession(): StoredSession?
    fun save(token: String, accountId: Int, schoolId: String, fullName: String?, role: String)
    fun updateToken(token: String)
    fun clear()
    fun userType(): UserType
}

class SessionStore(context: Context) : SessionStorage {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = createPrefs(appContext)

    override fun getToken(): String? = prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }

    override fun getSession(): StoredSession? {
        val token = getToken() ?: return null
        val accountId = prefs.getInt(KEY_ACCOUNT_ID, -1)
        val schoolId = prefs.getString(KEY_SCHOOL_ID, null).orEmpty()
        val fullName = prefs.getString(KEY_FULL_NAME, null).orEmpty()
        val role = prefs.getString(KEY_ROLE, null).orEmpty()
        if (accountId < 0 || schoolId.isBlank() || role.isBlank()) return null
        return StoredSession(token, accountId, schoolId, fullName.ifBlank { schoolId }, role)
    }

    override fun save(
        token: String,
        accountId: Int,
        schoolId: String,
        fullName: String?,
        role: String,
    ) {
        // commit() so the token is readable before the next API call.
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putInt(KEY_ACCOUNT_ID, accountId)
            .putString(KEY_SCHOOL_ID, schoolId)
            .putString(KEY_FULL_NAME, fullName?.takeIf { it.isNotBlank() } ?: schoolId)
            .putString(KEY_ROLE, role)
            .commit()
    }

    /** Replaces only the token (renewed by `/auth/activity`); no-op when signed out. */
    override fun updateToken(token: String) {
        if (getToken() == null) return
        prefs.edit().putString(KEY_TOKEN, token).commit()
    }

    override fun clear() {
        prefs.edit().clear().commit()
    }

    override fun userType(): UserType = UserType.fromServerRole(getSession()?.role)

    private companion object {
        const val TAG = "SessionStore"
        const val KEY_TOKEN = "token"
        const val KEY_ACCOUNT_ID = "account_id"
        const val KEY_SCHOOL_ID = "school_id"
        const val KEY_FULL_NAME = "full_name"
        const val KEY_ROLE = "role"
        const val PREFS_ENCRYPTED = "smartlib_session"
        const val PREFS_FALLBACK = "smartlib_session_fallback"


        fun createPrefs(context: Context): SharedPreferences {
            return try {
                val masterKey = MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                EncryptedSharedPreferences.create(
                    context,
                    PREFS_ENCRYPTED,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
                )
            } catch (error: Exception) {
                Log.w(TAG, "Encrypted session storage unavailable; using fallback prefs.", error)
                context.getSharedPreferences(PREFS_FALLBACK, Context.MODE_PRIVATE)
            }
        }
    }
}
