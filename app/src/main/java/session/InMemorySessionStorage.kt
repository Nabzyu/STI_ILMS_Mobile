package com.example.stismartlib.session

import com.example.stismartlib.data.models.UserType

/** Session held only in process memory: used when encrypted storage cannot be opened, so nothing is persisted. */
class InMemorySessionStorage : SessionStorage {
    // One immutable snapshot, so a reader on another thread never sees fields from two sign-ins.
    @Volatile
    private var saved: StoredSession? = null

    override fun getToken(): String? = saved?.token?.takeIf { it.isNotBlank() }

    override fun getSession(): StoredSession? {
        val session = saved ?: return null
        return storedSessionOrNull(session.token, session.accountId, session.schoolId, session.fullName, session.role)
    }

    // Writers are synchronized so updateToken's read-modify-write cannot undo a concurrent clear().
    @Synchronized
    override fun save(token: String, accountId: Int, schoolId: String, fullName: String?, role: String) {
        saved = StoredSession(token, accountId, schoolId, fullName?.takeIf { it.isNotBlank() } ?: schoolId, role)
    }

    @Synchronized
    override fun updateToken(token: String) {
        val session = saved ?: return
        if (session.token.isBlank()) return
        saved = session.copy(token = token)
    }

    @Synchronized
    override fun clear() {
        saved = null
    }

    override fun userType(): UserType = UserType.fromServerRole(getSession()?.role)
}
