package com.example.stismartlib.session

import com.example.stismartlib.data.models.UserType

/** Session held only in process memory: used when encrypted storage cannot be opened, so nothing is persisted. */
class InMemorySessionStorage : SessionStorage {
    private data class Held(
        val session: StoredSession,
        val refreshToken: String? = null,
        val accessExpiresAt: Long? = null,
    )

    // One immutable snapshot, so a reader on another thread never sees fields from two sign-ins.
    @Volatile
    private var saved: Held? = null

    override fun getToken(): String? = saved?.session?.token?.takeIf { it.isNotBlank() }

    override fun getSession(): StoredSession? {
        val session = saved?.session ?: return null
        return storedSessionOrNull(session.token, session.accountId, session.schoolId, session.fullName, session.role)
    }

    // Writers are synchronized so updateToken's read-modify-write cannot undo a concurrent clear().
    @Synchronized
    override fun save(token: String, accountId: Int, schoolId: String, fullName: String?, role: String) {
        val session = StoredSession(token, accountId, schoolId, fullName?.takeIf { it.isNotBlank() } ?: schoolId, role)
        saved = saved?.copy(session = session) ?: Held(session)
    }

    @Synchronized
    override fun updateToken(token: String) {
        val held = saved ?: return
        if (held.session.token.isBlank()) return
        saved = held.copy(session = held.session.copy(token = token))
    }

    @Synchronized
    override fun clear() {
        saved = null
    }

    override fun refreshToken(): String? = saved?.refreshToken?.takeIf { it.isNotBlank() }

    override fun accessExpiresAt(): Long? = saved?.accessExpiresAt

    @Synchronized
    override fun saveRefresh(refreshToken: String?, accessExpiresAt: Long?) {
        val held = saved ?: return
        saved = if (refreshToken == null) {
            held.copy(refreshToken = null, accessExpiresAt = null)
        } else {
            held.copy(refreshToken = refreshToken, accessExpiresAt = accessExpiresAt)
        }
    }

    @Synchronized
    override fun rotate(expectedRefresh: String, accessToken: String, refreshToken: String, accessExpiresAt: Long?): Boolean {
        val held = saved ?: return false
        if (held.refreshToken != expectedRefresh) return false
        saved = Held(held.session.copy(token = accessToken), refreshToken, accessExpiresAt)
        return true
    }

    override fun userType(): UserType = UserType.fromServerRole(getSession()?.role)
}
