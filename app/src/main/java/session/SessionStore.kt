package com.example.stismartlib.session

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.stismartlib.data.models.UserType
import java.security.KeyStore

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

    /** Device cookie `name=value` from the last sign-in; kept across sign-outs so the server can tell this device. */
    fun deviceCookie(): String? = null
    fun saveDeviceCookie(cookie: String) {}

    /** The refresh token of this session; null for a legacy session that never got one. Removed with the session. */
    fun refreshToken(): String? = null

    /** When the stored access token expires, wall-clock millis; null when unknown. */
    fun accessExpiresAt(): Long? = null

    /** Stores the refresh token and access expiry for the signed-in session; a null [refreshToken] removes both. No-op when signed out. */
    fun saveRefresh(refreshToken: String?, accessExpiresAt: Long?) {}

    /** Compare-and-set after a refresh: writes all three only while the stored refresh token still equals [expectedRefresh]. */
    fun rotate(expectedRefresh: String, accessToken: String, refreshToken: String, accessExpiresAt: Long?): Boolean = false
}

private const val TAG = "SessionStore"
private const val KEY_TOKEN = "token"
private const val KEY_ACCOUNT_ID = "account_id"
private const val KEY_SCHOOL_ID = "school_id"
private const val KEY_FULL_NAME = "full_name"
private const val KEY_ROLE = "role"
private const val KEY_DEVICE_COOKIE = "device_cookie"
private const val KEY_REFRESH_TOKEN = "refresh_token"
private const val KEY_ACCESS_EXPIRES_AT = "access_expires_at"
private const val NO_EXPIRY = -1L
private const val PREFS_ENCRYPTED = "smartlib_session"
private const val PREFS_FALLBACK = "smartlib_session_fallback"

/** Session persisted in EncryptedSharedPreferences, or kept in memory when that store cannot be opened. */
class SessionStore(context: Context) : SessionStorage by openSessionStorage(context.applicationContext)

/** The one read rule for a stored session; shared so the encrypted and in-memory stores cannot drift. */
internal fun storedSessionOrNull(
    token: String?,
    accountId: Int,
    schoolId: String,
    fullName: String,
    role: String,
): StoredSession? {
    if (token.isNullOrBlank() || accountId < 0 || schoolId.isBlank() || role.isBlank()) return null
    return StoredSession(token, accountId, schoolId, fullName.ifBlank { schoolId }, role)
}

/**
 * Opens the encrypted store. Deletes the legacy plain file first (never read), and on a failed open
 * wipes the store and its master key and retries once. Returns null when both opens fail.
 * A failing delete is only warned about: cleanup must never block launch or reopen a plain path.
 * Warnings carry only the exception class name so no token or message reaches logcat.
 */
internal fun <T : Any> openWithRetry(
    create: () -> T,
    deletePrefsFile: (String) -> Unit,
    deleteMasterKey: () -> Unit,
    warn: (String) -> Unit,
): T? {
    fun cleanup(step: () -> Unit) {
        try {
            step()
        } catch (error: Exception) {
            warn(error.javaClass.simpleName)
        }
    }
    cleanup { deletePrefsFile(PREFS_FALLBACK) }
    try {
        return create()
    } catch (error: Exception) {
        warn(error.javaClass.simpleName)
    }
    cleanup { deletePrefsFile(PREFS_ENCRYPTED) }
    cleanup { deleteMasterKey() }
    return try {
        create()
    } catch (error: Exception) {
        warn(error.javaClass.simpleName)
        null
    }
}

internal class PrefsSessionStorage(
    private val prefs: SharedPreferences,
    private val warn: (String) -> Unit,
    private val keptInMemory: () -> Unit = {},
) : SessionStorage {
    /** Set once a write fails: the rest of the run uses memory, never a plain file (D-04, D-06). */
    @Volatile
    private var memory: InMemorySessionStorage? = null

    /**
     * Runs [edit] on the encrypted store. If it throws or commit() reports failure, switches to an
     * in-memory copy seeded with the session still readable, then applies [inMemory] there instead.
     */
    @Synchronized
    private fun write(inMemory: (SessionStorage) -> Unit, edit: () -> Boolean) {
        memory?.let { return inMemory(it) }
        val committed = try {
            edit()
        } catch (error: Exception) {
            warn(error.javaClass.simpleName)
            false
        }
        if (committed) return
        val fallback = InMemorySessionStorage()
        getSession()?.let { fallback.save(it.token, it.accountId, it.schoolId, it.fullName, it.role) }
        refreshToken()?.let { fallback.saveRefresh(it, accessExpiresAt()) }
        memory = fallback
        keptInMemory()
        inMemory(fallback)
    }

    /** A read that fails (for example a value that no longer decrypts) counts as signed out; only the class name is logged. */
    private fun <T : Any> readOrNull(read: () -> T?): T? = try {
        read()
    } catch (error: Exception) {
        warn(error.javaClass.simpleName)
        null
    }

    private fun storedToken(): String? = prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }

    override fun getToken(): String? {
        memory?.let { return it.getToken() }
        return readOrNull { storedToken() }
    }

    override fun getSession(): StoredSession? {
        memory?.let { return it.getSession() }
        return readPrefsSession()
    }

    private fun readPrefsSession(): StoredSession? = readOrNull {
        storedSessionOrNull(
            token = storedToken(),
            accountId = prefs.getInt(KEY_ACCOUNT_ID, -1),
            schoolId = prefs.getString(KEY_SCHOOL_ID, null).orEmpty(),
            fullName = prefs.getString(KEY_FULL_NAME, null).orEmpty(),
            role = prefs.getString(KEY_ROLE, null).orEmpty(),
        )
    }

    override fun save(
        token: String,
        accountId: Int,
        schoolId: String,
        fullName: String?,
        role: String,
    ) {
        // commit() so the token is readable before the next API call.
        write({ it.save(token, accountId, schoolId, fullName, role) }) {
            prefs.edit()
                .putString(KEY_TOKEN, token)
                .putInt(KEY_ACCOUNT_ID, accountId)
                .putString(KEY_SCHOOL_ID, schoolId)
                .putString(KEY_FULL_NAME, fullName?.takeIf { it.isNotBlank() } ?: schoolId)
                .putString(KEY_ROLE, role)
                .commit()
        }
    }

    /** Replaces only the token (renewed by `/auth/activity`); no-op when signed out. */
    override fun updateToken(token: String) {
        if (getToken() == null) return
        write({ it.updateToken(token) }) { prefs.edit().putString(KEY_TOKEN, token).commit() }
    }

    override fun clear() {
        // Keeps KEY_DEVICE_COOKIE: it names this device, not the signed-in session.
        write({ it.clear() }) {
            prefs.edit().apply {
                listOf(KEY_TOKEN, KEY_ACCOUNT_ID, KEY_SCHOOL_ID, KEY_FULL_NAME, KEY_ROLE, KEY_REFRESH_TOKEN, KEY_ACCESS_EXPIRES_AT)
                    .forEach(::remove)
            }.commit()
        }
    }

    override fun refreshToken(): String? {
        memory?.let { return it.refreshToken() }
        return readOrNull { prefs.getString(KEY_REFRESH_TOKEN, null)?.takeIf { it.isNotBlank() } }
    }

    override fun accessExpiresAt(): Long? {
        memory?.let { return it.accessExpiresAt() }
        return readOrNull { prefs.getLong(KEY_ACCESS_EXPIRES_AT, NO_EXPIRY).takeIf { it != NO_EXPIRY } }
    }

    override fun saveRefresh(refreshToken: String?, accessExpiresAt: Long?) {
        if (getToken() == null) return
        write({ it.saveRefresh(refreshToken, accessExpiresAt) }) {
            prefs.edit().putRefresh(refreshToken, accessExpiresAt).commit()
        }
    }

    // Same monitor as write(), so a rotation cannot interleave with clear().
    @Synchronized
    override fun rotate(expectedRefresh: String, accessToken: String, refreshToken: String, accessExpiresAt: Long?): Boolean {
        if (getToken() == null || refreshToken() != expectedRefresh) return false
        var rotated = true
        write({ rotated = it.rotate(expectedRefresh, accessToken, refreshToken, accessExpiresAt) }) {
            prefs.edit().putString(KEY_TOKEN, accessToken).putRefresh(refreshToken, accessExpiresAt).commit()
        }
        return rotated
    }

    private fun SharedPreferences.Editor.putRefresh(refreshToken: String?, accessExpiresAt: Long?) = apply {
        if (refreshToken == null) {
            remove(KEY_REFRESH_TOKEN)
            remove(KEY_ACCESS_EXPIRES_AT)
        } else {
            putString(KEY_REFRESH_TOKEN, refreshToken)
            if (accessExpiresAt == null) remove(KEY_ACCESS_EXPIRES_AT) else putLong(KEY_ACCESS_EXPIRES_AT, accessExpiresAt)
        }
    }

    override fun deviceCookie(): String? =
        if (memory != null) null else readOrNull { prefs.getString(KEY_DEVICE_COOKIE, null) }

    override fun saveDeviceCookie(cookie: String) {
        // Best effort: without it the server only asks to switch devices again.
        if (memory == null) readOrNull { prefs.edit().putString(KEY_DEVICE_COOKIE, cookie).commit() }
    }

    override fun userType(): UserType = UserType.fromServerRole(getSession()?.role)
}

private fun warnStorageUnavailable(exceptionClass: String) {
    Log.w(TAG, "Encrypted session storage unavailable: $exceptionClass")
}

@Suppress("DEPRECATION")
private fun openSessionStorage(context: Context): SessionStorage {
    val prefs = openWithRetry(
        create = {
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
        },
        deletePrefsFile = { context.deleteSharedPreferences(it) },
        deleteMasterKey = {
            val keyStore = KeyStore.getInstance("AndroidKeyStore")
            keyStore.load(null)
            keyStore.deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)
        },
        warn = ::warnStorageUnavailable,
    )
    val keptInMemory = { Log.w(TAG, "Session kept in memory for this run"); Unit }
    val storage = prefs?.let { PrefsSessionStorage(it, ::warnStorageUnavailable, keptInMemory) } ?: InMemorySessionStorage()
    if (storage is InMemorySessionStorage) keptInMemory()
    return storage
}
