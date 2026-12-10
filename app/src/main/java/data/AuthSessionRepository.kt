package com.example.stismartlib.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.stismartlib.data.models.ActivationAvailability
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.LoginOutcome
import com.example.stismartlib.data.models.LoginStep
import com.example.stismartlib.data.models.UserType
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.network.LibraryApi
import com.example.stismartlib.network.SESSION_IDLE_CODE
import com.example.stismartlib.network.SessionEndingCodes
import com.example.stismartlib.network.deviceSessionIdOf
import com.example.stismartlib.network.dto.ChangePasswordRequest
import com.example.stismartlib.network.dto.DeviceSwitchRequest
import com.example.stismartlib.network.dto.LoginResendRequest
import com.example.stismartlib.network.dto.LoginVerifyRequest
import com.example.stismartlib.network.dto.RefreshRequest
import com.example.stismartlib.network.dto.ResetLinkRequest
import com.example.stismartlib.network.dto.RosterBeginRequest
import com.example.stismartlib.network.dto.RosterCompleteRequest
import com.example.stismartlib.network.dto.RosterVerifyRequest
import com.example.stismartlib.session.SessionActivityTracker
import com.example.stismartlib.session.SessionStorage
import com.example.stismartlib.ui.auth.normalizeSchoolId
import com.example.stismartlib.ui.feedback.PASSWORD_CHANGED_CODE
import com.example.stismartlib.ui.feedback.UNSUPPORTED_ACCOUNT_CODE
import com.example.stismartlib.ui.feedback.UNSUPPORTED_ACCOUNT_MESSAGE
import com.example.stismartlib.ui.feedback.sanitizeApiMessage
import com.example.stismartlib.ui.feedback.userFacingMessage
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.coroutines.coroutineContext

/**
 * Session, sign-in, recovery, activation, idle timeout and sign-out, plus the one session lock and the
 * load bookkeeping every feature repository shares. Feature repositories reach them through this class.
 */
class AuthSessionRepository(
    private val sessionStore: SessionStorage,
    private val clock: () -> Long,
    /**
     * Sign-out hook for push: runs under [sessionWriteLock] before the session is cleared and returns the
     * step that removes the phone's registration, or null when there is nothing to remove (D-15).
     */
    private val pushSignOutStep: (accountId: Int) -> PushSignOutStep? = { null },
    /** Clears every feature's state; runs inside [sessionWriteLock] when a session ends. */
    private val clearFeatures: () -> Unit,
) {
    var session by mutableStateOf(LibrarySession())

    /** Why the last session ended without a sign-out (server code or [SESSION_IDLE_CODE]). */
    var sessionEndReason by mutableStateOf<String?>(null)
        private set

    private val activityTracker = SessionActivityTracker()
    private val backgroundScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> })

    /** Held while a load writes its result and while a session ends, so a reply cannot land between the account check and its write. */
    internal val sessionWriteLock = Any()
    private var activityJob: Job? = null
        private set

    var isLoading by mutableStateOf(false)
        private set

    // Both guarded by sessionWriteLock: overlapping loads share isLoading, and a sign-out starts a new epoch.
    private var activeLoads = 0
    private var loadEpoch = 0

    var lastError by mutableStateOf<String?>(null)
        internal set

    /**
     * How many startup loads failed in the last [refreshStudentData], not counting 404s; the overview
     * warns when above zero. A 404 is a route the hosted API does not mount, which a retry cannot fix,
     * so counting it would show the banner on every launch. List screens still show their own errors.
     */
    var lastRefreshFailures by mutableStateOf(0)
        internal set

    fun setUserType(userType: UserType) {
        session = session.copy(userType = userType)
    }

    /** Preview / demo seed; not used by production API flows. */
    fun applyPreviewSessionEndReason(code: String) {
        sessionEndReason = code
    }

    /**
     * Student and Faculty sign-in through the server's `user` portal; they get
     * [LoginOutcome.CodeRequired] and finish with [verifyLoginCode]. Only Student and Faculty
     * accounts may use the app; the server's `user` portal refuses every other role.
     */
    suspend fun login(schoolId: String, password: String): LoginOutcome =
        withContext(Dispatchers.IO) {
            lastError = null
            val normalizedSchoolId = normalizeSchoolId(schoolId)
            // Drop any previous token so login is not sent with a stale Authorization header.
            endLocalSession()
            // clear() keeps the device cookie, so a known phone can still present it.
            val cookie = ApiClient.deviceCookie()
            val data = ApiClient.unwrapSignIn(
                ApiClient.api.login(loginRequestFor(normalizedSchoolId, password, cookie?.let(::deviceSessionIdOf)), cookie),
            )
            when (val step = interpretLoginData(data, normalizedSchoolId)) {
                is LoginStep.CodeRequired -> LoginOutcome.CodeRequired(step.challenge)
                // A known phone may get a token straight away.
                is LoginStep.Authenticated -> {
                    completeSignIn(step)
                    LoginOutcome.SignedIn
                }
                // A known phone with another live session gets the same switch prompt as after the code step.
                is LoginStep.DeviceSwitchRequired -> LoginOutcome.DeviceSwitchRequired(step.switchToken)
            }
        }

    /**
     * Second step for Student/Faculty: exchange the emailed 6-digit code for a session.
     * Returns [LoginOutcome.DeviceSwitchRequired] when another session is live; finish with [switchDevice].
     */
    suspend fun verifyLoginCode(schoolId: String, challengeId: String, code: String): LoginOutcome =
        withContext(Dispatchers.IO) {
            lastError = null
            val data = ApiClient.deviceCookie().let { cookie ->
                ApiClient.unwrapSignIn(
                    ApiClient.api.loginVerify(
                        LoginVerifyRequest(challengeId, code.trim(), cookie?.let(::deviceSessionIdOf), CLIENT_MOBILE),
                        cookie,
                    ),
                )
            }
            finishSignIn(interpretLoginData(data, normalizeSchoolId(schoolId)))
        }

    /** Ends the other live session on the server and signs in on this device. */
    suspend fun switchDevice(schoolId: String, switchToken: String) = withContext(Dispatchers.IO) {
        lastError = null
        val data = ApiClient.unwrapSignIn(ApiClient.api.deviceSwitch(DeviceSwitchRequest(switchToken)))
        // A second switch prompt here would loop; the server only sends one when a new session appeared.
        if (finishSignIn(interpretLoginData(data, normalizeSchoolId(schoolId))) != LoginOutcome.SignedIn) {
            throw deviceSwitchError()
        }
    }

    private fun finishSignIn(step: LoginStep): LoginOutcome = when (step) {
        is LoginStep.Authenticated -> {
            completeSignIn(step)
            LoginOutcome.SignedIn
        }
        is LoginStep.DeviceSwitchRequired -> LoginOutcome.DeviceSwitchRequired(step.switchToken)
        is LoginStep.CodeRequired ->
            throw ApiException("The server returned an incomplete login response.", "INVALID_LOGIN_RESPONSE")
    }

    private fun deviceSwitchError() = ApiException(
        "This account is signed in on another device. Sign out there, or switch devices from the library website.",
        DEVICE_SWITCH_REQUIRED,
    )

    /** Sends a new code (the previous one stops working). Returns seconds until the next resend. */
    suspend fun resendLoginCode(challengeId: String): Int = withContext(Dispatchers.IO) {
        ApiClient.unwrap(ApiClient.api.loginResend(LoginResendRequest(challengeId))).resendAfter ?: 60
    }

    /**
     * Asks the server to email a reset link (D-01). The student finishes on the web's reset page, then signs
     * in here. The identifier is trimmed only: never upper-cased or School-ID-checked, because it may be an email (D-03).
     */
    suspend fun requestPasswordResetLink(identifier: String): String? = withContext(Dispatchers.IO) {
        ApiClient.unwrap(ApiClient.api.passwordRecoveryLink(ResetLinkRequest(identifier.trim())))
            .message?.let(::sanitizeApiMessage)
    }

    /**
     * Changes the password (D-06). The server has already revoked every session for the account when this
     * succeeds, so the app signs out through [logout], which clears lists, cart, tokens and push (D-07), and
     * leaves the notice for the sign-in screen. Errors are thrown unchanged; a wrong current password keeps the session.
     */
    suspend fun changePassword(current: String, new: String, confirm: String) = withContext(Dispatchers.IO) {
        ApiClient.unwrap(ApiClient.api.changePassword(ChangePasswordRequest(current, new, confirm)))
        // logout() clears the reason, so it is set after logout() and under the same lock, before any recomposition can read it.
        synchronized(sessionWriteLock) {
            logout()
            sessionEndReason = PASSWORD_CHANGED_CODE
        }
        Unit
    }

    /**
     * Short-lived activation grant, held in memory only: it survives screen rotation but not the app
     * being closed, and is never written to disk or saved instance state.
     */
    var pendingActivationGrant: String? = null
        private set

    fun clearPendingRecovery() {
        pendingActivationGrant = null
    }

    private fun completeSignIn(step: LoginStep.Authenticated) {
        // The user portal returns only Student and Faculty today; this guards against a server change.
        val userType = UserType.fromAllowedRole(step.role)
        if (userType == null) {
            sessionStore.clear()
            // The server already opened a live session; left open, its device gate blocks the website sign-in.
            val refresh = step.refreshToken?.takeIf { it.isNotBlank() }
            if (refresh != null) {
                revokeServerSession { it.revokeRefresh(RefreshRequest(refresh)) }
            } else {
                revokeServerSession { it.deviceLogout("Bearer ${step.token}") }
            }
            throw ApiException(UNSUPPORTED_ACCOUNT_MESSAGE, UNSUPPORTED_ACCOUNT_CODE)
        }
        sessionStore.save(
            token = step.token,
            accountId = step.accountId,
            schoolId = step.schoolId,
            fullName = step.fullName,
            role = userType.displayName,
        )
        // Wall clock, not clock(): elapsedRealtime resets at reboot. A reply without a refresh token also drops a stale one.
        sessionStore.saveRefresh(step.refreshToken, step.expiresInSeconds?.let { System.currentTimeMillis() + it * 1000L })
        session = LibrarySession(
            userType = userType,
            userName = step.fullName,
            schoolId = step.schoolId,
            accountId = step.accountId,
            isAuthenticated = true,
            mustChangePassword = step.mustChangePassword,
        )
        sessionEndReason = null
        startIdleTrackerIfLegacy()
    }

    /** Legacy sessions keep the server's 10-minute idle rule until production issues refresh tokens; plan 07-11 deletes this path. */
    private fun startIdleTrackerIfLegacy(): Boolean {
        val legacy = sessionStore.refreshToken() == null
        if (legacy) activityTracker.start(clock())
        return legacy
    }

    /** Called by [ApiClient] after a session-ending error code (stored token already cleared). */
    fun onServerSessionEnded(code: String) {
        synchronized(sessionWriteLock) {
            if (!session.isAuthenticated) return
            endLocalSession()
            sessionEndReason = code
        }
    }

    /**
     * Called by [ApiClient] when the server refuses a call until the temporary password is changed: after an
     * offline start, or when the library sets one while the student is signed in.
     */
    fun onPasswordChangeRequired() {
        synchronized(sessionWriteLock) {
            if (session.isAuthenticated && !session.mustChangePassword) session = session.copy(mustChangePassword = true)
        }
    }

    /** Hands the reason the last session ended to the login screen, once. */
    fun consumeSessionEndReason(): String? = sessionEndReason.also { sessionEndReason = null }

    /**
     * Any touch or key press counts as activity (like the web app's pointer/key listeners).
     * Pings `/auth/activity` at most every 30 s, always following the latest interaction.
     */
    fun onUserInteraction() {
        if (!session.isAuthenticated || !activityTracker.isActive) return
        val now = clock()
        if (activityTracker.isIdleExpired(now)) {
            endIdleSession()
            return
        }
        activityTracker.recordInteraction(now)
        if (activityJob?.isActive == true) return
        val wait = activityTracker.delayUntilNextPing(now)
        activityJob = backgroundScope.launch {
            delay(wait)
            sendActivity()
        }
    }

    /** Call when the app returns to the foreground: ends a session idle for 10 minutes or more. */
    fun checkIdleTimeout() {
        if (session.isAuthenticated && activityTracker.isIdleExpired(clock())) endIdleSession()
    }

    private suspend fun sendActivity() {
        if (!session.isAuthenticated) return
        val accountId = session.accountId
        try {
            val response = ApiClient.api.sessionActivity()
            val data = ApiClient.unwrap(response)
            if (session.isStillSignedInAs(accountId)) {
                (data.token?.takeIf { it.isNotBlank() } ?: ApiClient.accessTokenCookie(response))
                    ?.let(sessionStore::updateToken)
                activityTracker.markPinged(clock())
            }
        } catch (_: ApiException) {
            // Session-ending codes are handled through ApiClient.onSessionEnded; others retry on next touch.
        } catch (_: IOException) {
            // Offline: the next interaction retries.
        }
    }

    private fun endIdleSession() {
        endLocalSession()
        sessionEndReason = SESSION_IDLE_CODE
    }

    private fun endLocalSession() {
        synchronized(sessionWriteLock) {
            activityJob?.cancel()
            activityJob = null
            activityTracker.stop()
            sessionStore.clear()
            resetSessionState()
            clearPendingRecovery()
            session = LibrarySession()
        }
    }

    /** Clears every feature first, then the auth half of the old clearLocalData; runs inside [sessionWriteLock]. */
    private fun resetSessionState() {
        clearFeatures()
        synchronized(sessionWriteLock) {
            loadEpoch++
            activeLoads = 0
            isLoading = false
        }
        lastRefreshFailures = 0
        lastError = null
    }

    /** Whether Student/Faculty account activation is open this semester (auto-detect route with legacy fallback). */
    suspend fun activationAvailability(): ActivationAvailability = withContext(Dispatchers.IO) {
        val data = try {
            ApiClient.unwrap(ApiClient.api.accountActivationStatus())
        } catch (error: ApiException) {
            if (error.httpStatus == 404) ApiClient.unwrap(ApiClient.api.rosterStatus()) else throw error
        }
        activationAvailability(data.enabled, data.open)
    }

    /**
     * Step 1 of activation: resolves Student or Faculty role from the active rosters and emails a code
     * to the school email on file. Falls back to `/auth/roster-registration/begin` on older servers.
     */
    suspend fun beginActivation(schoolId: String): String = withContext(Dispatchers.IO) {
        val body = RosterBeginRequest(normalizeSchoolId(schoolId))
        val data = try {
            ApiClient.unwrap(ApiClient.api.accountActivationBegin(body))
        } catch (error: ApiException) {
            if (error.httpStatus == 404) ApiClient.unwrap(ApiClient.api.rosterBegin(body)) else throw error
        }
        data.challengeId?.takeIf { it.isNotBlank() }
            ?: throw ApiException("Account activation is unavailable right now. Please try again.", "INVALID_ROSTER_RESPONSE")
    }

    /** Step 2: exchange the emailed code for a short-lived grant (kept in memory only). */
    suspend fun verifyActivationCode(challengeId: String, code: String): String = withContext(Dispatchers.IO) {
        val body = RosterVerifyRequest(challengeId, code.trim())
        val data = try {
            ApiClient.unwrap(ApiClient.api.accountActivationVerify(body))
        } catch (error: ApiException) {
            if (error.httpStatus == 404) ApiClient.unwrap(ApiClient.api.rosterVerify(body)) else throw error
        }
        val grant = data.grant?.takeIf { it.isNotBlank() }
            ?: throw ApiException("Account activation is unavailable right now. Please try again.", "INVALID_ROSTER_RESPONSE")
        pendingActivationGrant = grant
        grant
    }

    /** Step 3: set the password. The account is created and active; returns its User ID for sign-in. */
    suspend fun completeActivation(challengeId: String, grant: String, password: String, confirmation: String): String? =
        withContext(Dispatchers.IO) {
            val body = RosterCompleteRequest(challengeId, grant, password, confirmation)
            val data = try {
                ApiClient.unwrap(ApiClient.api.accountActivationComplete(body))
            } catch (error: ApiException) {
                if (error.httpStatus == 404) ApiClient.unwrap(ApiClient.api.rosterComplete(body)) else throw error
            }
            val activated = data.schoolId?.takeIf { it.isNotBlank() }
            pendingActivationGrant = null
            activated
        }

    suspend fun restoreSession(): Boolean = withContext(Dispatchers.IO) {
        val stored = sessionStore.getSession() ?: return@withContext false
        try {
            val me = ApiClient.unwrap(ApiClient.api.me())
            val accountId = me.accountId ?: me.id ?: stored.accountId
            val schoolId = me.schoolId ?: stored.schoolId
            val role = me.role ?: stored.role
            // A session whose role is not Student or Faculty (e.g. saved by an earlier app version) is dropped.
            val userType = UserType.fromAllowedRole(role)
            if (userType == null) {
                logout() // also revokes the server session, so the website sign-in is not blocked
                sessionEndReason = UNSUPPORTED_ACCOUNT_CODE
                return@withContext false
            }
            val fullName = me.fullName?.takeIf { it.isNotBlank() } ?: stored.fullName
            sessionStore.save(
                token = stored.token,
                accountId = accountId,
                schoolId = schoolId,
                fullName = fullName,
                role = role,
            )
            session = LibrarySession(
                userType = userType,
                userName = fullName,
                schoolId = schoolId,
                accountId = accountId,
                isAuthenticated = true,
                mustChangePassword = me.mustChangePassword == true,
            )
            // `/auth/me` does not count as activity on the server; renew the idle window now.
            if (startIdleTrackerIfLegacy()) sendActivity()
            session.isAuthenticated
        } catch (error: ApiException) {
            endLocalSession()
            lastError = error.message
            if (error.code in SessionEndingCodes) sessionEndReason = error.code
            false
        } catch (_: IOException) {
            // Offline launch stays signed in on the stored identity; the next online call the server rejects ends it. A cancelled restore must not sign in.
            coroutineContext.ensureActive()
            val userType = UserType.fromAllowedRole(stored.role)
            if (userType == null) {
                logout() // also revokes the server session, so the website sign-in is not blocked
                sessionEndReason = UNSUPPORTED_ACCOUNT_CODE
                return@withContext false
            }
            session = LibrarySession(
                userType = userType,
                userName = stored.fullName,
                schoolId = stored.schoolId,
                accountId = stored.accountId,
                isAuthenticated = true,
            )
            startIdleTrackerIfLegacy()
            true
        }
    }

    /**
     * Clears everything locally first, then asks the server to end the signed-out session. Without that,
     * the server's device sign-in gate refuses the next sign-in for up to 10 minutes. The returned Job is
     * that background request, which tests join; it is null when there was no token to revoke. A session with a
     * refresh token is revoked by that token (works after the access token expired); a legacy one by its bearer.
     */
    fun logout(): Job? = synchronized(sessionWriteLock) {
        val token = sessionStore.getToken()?.takeIf { it.isNotBlank() }
        val refresh = sessionStore.refreshToken()?.takeIf { it.isNotBlank() }
        // The stored account, like the token (0 = none): the in-memory session is not read before it is replaced.
        val pushStep = pushSignOutStep(sessionStore.getSession()?.accountId ?: 0)
        endLocalSession()
        sessionEndReason = null
        // The push DELETE goes first, while the old bearer still works; the slow FCM unregister runs after the revoke, and no push failure stops the revoke (D-15).
        val removePhone: suspend (LibraryApi) -> Unit = { api ->
            if (token != null && pushStep != null) bestEffort { pushStep.removeFromServer(api, token) }
        }
        val afterRevoke: suspend () -> Unit = { pushStep?.let { bestEffort(it.afterRevoke) } }
        when {
            refresh != null -> revokeServerSession(afterRevoke) { removePhone(it); it.revokeRefresh(RefreshRequest(refresh)) }
            token != null -> revokeServerSession(afterRevoke) { removePhone(it); it.deviceLogout("Bearer $token") }
            else -> null
        }
    }

    // A cancelled Firebase task throws the coroutine CancellationException type too; only a cancelled job stops here.
    private suspend fun bestEffort(step: suspend () -> Unit) {
        try {
            step()
        } catch (_: Exception) {
            coroutineContext.ensureActive()
        }
    }

    private fun revokeServerSession(afterRevoke: suspend () -> Unit = {}, call: suspend (LibraryApi) -> Unit): Job {
        val api = ApiClient.api
        return backgroundScope.launch {
            // shortcut: best effort; if the request never lands (offline, app killed) the server keeps the session live (up to 10 minutes for the legacy call, 30 days for a refresh token) and a re-sign-in may still show the other-device message; upgrade to the /auth/device/switch flow if that is reported
            try {
                // The reply is never unwrapped, so it cannot end a session or reach onSessionEnded.
                call(api)
            } catch (_: IOException) {
                // Offline: nothing to retry; local state is already cleared.
            }
            afterRevoke()
        }
    }

    /** Marks a load as running; hand the returned epoch to [endLoad]. */
    internal fun beginLoad(): Int = synchronized(sessionWriteLock) {
        activeLoads++
        isLoading = true
        loadEpoch
    }

    /** Clears [isLoading] when the last load finishes; a load that outlived its sign-in changes nothing. */
    internal fun endLoad(epoch: Int) = synchronized(sessionWriteLock) {
        if (epoch == loadEpoch && --activeLoads == 0) isLoading = false
    }

    internal suspend fun failureOf(load: suspend () -> Unit): Exception? = try {
        load()
        null
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        error
    }

    /**
     * Fetches, then writes the result (or the list's error) only if the account that asked is still
     * signed in. A failure is rethrown for the caller; [apply] and [setError] only assign state.
     */
    internal suspend fun <T> tracked(
        fetch: suspend () -> T,
        setError: (String?) -> Unit = {},
        fallback: String = "",
        apply: (T) -> Unit,
    ) {
        val accountId = session.accountId
        // A retry starts clean: the old error must not sit beside the loading block.
        synchronized(sessionWriteLock) { if (session.isStillSignedInAs(accountId)) setError(null) }
        val value = try {
            fetch()
        } catch (error: Exception) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            synchronized(sessionWriteLock) {
                if (session.isStillSignedInAs(accountId)) setError(userFacingMessage(error, fallback))
            }
            throw error
        }
        synchronized(sessionWriteLock) {
            if (!session.isStillSignedInAs(accountId)) return
            apply(value)
            setError(null)
        }
    }
}
