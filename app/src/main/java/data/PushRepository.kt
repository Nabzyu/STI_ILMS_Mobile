package com.example.stismartlib.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.LibraryApi
import com.example.stismartlib.network.dto.PushPhoneRegisterRequest
import com.example.stismartlib.push.PushChoice
import com.example.stismartlib.push.PushChoiceStore
import com.example.stismartlib.push.PushClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Sign-out push work (D-15): [removeFromServer] runs with the old bearer before the session revoke, [afterRevoke] after it. */
class PushSignOutStep(
    val removeFromServer: suspend (LibraryApi, String) -> Unit,
    val afterRevoke: suspend () -> Unit,
)

private const val TURN_ON_FAILED = "Phone notifications could not be turned on. Try again later."

/** Whether the server and this phone allow push at all; anything but [Available] hides the card and the switch (D-25, D-26). */
enum class PushAvailability { Unknown, Available, Hidden }

/**
 * The student's "Phone notifications" switch: stores the choice per account, registers or unregisters
 * the phone with FCM, and tells the server. A server failure keeps the choice (the next sign-in retries).
 */
class PushRepository(
    private val auth: AuthSessionRepository,
    private val client: PushClient,
    private val choices: PushChoiceStore,
    // Debug builds only (PUSH_DEBUG_AVAILABLE): skips the server check so the card can be tried before the server ships.
    private val debugAvailable: Boolean = false,
    // Sign-out removes the app's own notifications from the tray, whatever the choice (D-30).
    private val clearTray: () -> Unit = {},
) {
    // Firebase calls onRegistered on its own thread, at any time; the work gets its own scope and never throws.
    private val callbackScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> })

    // One FCM register or sign-out unregister at a time, so a signed-out account's late unregister cannot follow the next sign-in's register.
    private val fcmLock = Mutex()

    var currentChoice by mutableStateOf(PushChoice.Unset)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var pushError by mutableStateOf<String?>(null)
        private set
    var availability by mutableStateOf(PushAvailability.Unknown)
        private set

    val isSupported: Boolean get() = client.isSupported()

    /** Shows the stored answer of the signed-in account (the state itself resets at sign-out). */
    private fun loadChoice() {
        val accountId = auth.session.accountId
        synchronized(auth.sessionWriteLock) {
            if (auth.session.isStillSignedInAs(accountId)) currentChoice = choices.get(accountId)
        }
    }

    /**
     * Loads the stored choice and asks the server whether push is available. Never throws (except cancellation):
     * every non-200 reply, a missing network or an unsupported phone just hides the push UI, and the session is untouched.
     */
    suspend fun refresh() {
        val accountId = auth.session.accountId
        if (!auth.session.isAuthenticated) return
        loadChoice()
        val result = when {
            !isSupported -> PushAvailability.Hidden
            debugAvailable -> PushAvailability.Available
            else -> askServer()
        }
        synchronized(auth.sessionWriteLock) {
            if (auth.session.isStillSignedInAs(accountId)) availability = result
        }
        // A remembered Yes brings push back after sign-in or restore (D-14); a failure just waits for the next refresh.
        // The result replaces any old Turn on error, so the switch and the banner never disagree.
        if (result == PushAvailability.Available && choices.get(accountId) == PushChoice.Yes) {
            auth.failureOf {
                auth.tracked(fetch = { registerAndSend(accountId) }, setError = { pushError = it }, fallback = TURN_ON_FAILED, apply = {})
            }
        }
    }

    /** [refresh] without waiting for it: the dashboard refresh runs it beside the lists, off its loading spinner. */
    fun refreshInBackground(): Job = callbackScope.launch { refresh() }

    /** The choice stored for [accountId]; the push service reads it for the stored session, which may not be restored yet. */
    fun storedChoice(accountId: Int): PushChoice = choices.get(accountId)

    /** Firebase says this phone's id is new or changed: re-send it, but only for a signed-in account that chose Yes (D-17). */
    fun onRegistered(installationId: String): Job = callbackScope.launch {
        val accountId = auth.session.accountId
        if (!canRegister(accountId)) return@launch
        auth.failureOf {
            auth.tracked(
                fetch = {
                    // Re-checked right before the call: the student may have switched while this was queued.
                    if (canRegister(accountId)) ApiClient.unwrap(ApiClient.api.registerPushPhone(PushPhoneRegisterRequest(installationId)))
                },
                apply = {},
            )
        }
    }

    private fun canRegister(accountId: Int): Boolean = synchronized(auth.sessionWriteLock) {
        auth.session.isStillSignedInAs(accountId) &&
            availability == PushAvailability.Available &&
            choices.get(accountId) == PushChoice.Yes
    }

    private suspend fun registerAndSend(accountId: Int) {
        val id = fcmLock.withLock { client.register() }
        // The student may have signed out or switched while Firebase answered.
        if (auth.session.isStillSignedInAs(accountId)) {
            ApiClient.unwrap(ApiClient.api.registerPushPhone(PushPhoneRegisterRequest(id)))
        }
    }

    /**
     * Runs from logout() before local state is cleared. Empties the app's tray first (a cheap local call, D-30),
     * then returns the steps that remove this phone from the server with the old bearer and, after the session
     * revoke, unregister from FCM; null when this account never registered. logout() runs each as best effort.
     */
    fun signOutStep(accountId: Int): PushSignOutStep? {
        clearTray()
        if (!isSupported || choices.get(accountId) != PushChoice.Yes) return null
        return PushSignOutStep(
            removeFromServer = { api, token -> api.signOutPushPhone("Bearer $token") },
            // A sign-in that came first (this or another account) owns FCM delivery now: its register must not be undone.
            afterRevoke = { fcmLock.withLock { if (!auth.session.isAuthenticated) client.unregister() } },
        )
    }

    private suspend fun askServer(): PushAvailability = withContext(Dispatchers.IO) {
        try {
            if (ApiClient.unwrap(ApiClient.api.pushPhoneStatus()).available == true) PushAvailability.Available else PushAvailability.Hidden
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            PushAvailability.Hidden
        }
    }

    /** "Not now" or a refused permission: stores No for the signed-in account; no server call (D-12). */
    fun decline() {
        synchronized(auth.sessionWriteLock) {
            val session = auth.session
            if (!session.isAuthenticated) return
            choices.set(session.accountId, PushChoice.No)
            currentChoice = PushChoice.No
        }
    }

    suspend fun enable() = withContext(Dispatchers.IO) {
        val accountId = beginChange(PushChoice.Yes) ?: return@withContext
        try {
            auth.failureOf {
                auth.tracked(
                    fetch = { registerAndSend(accountId) },
                    setError = { pushError = it },
                    fallback = TURN_ON_FAILED,
                    apply = {},
                )
            }
        } finally {
            endChange(accountId)
        }
    }

    suspend fun disable() = withContext(Dispatchers.IO) {
        val accountId = beginChange(PushChoice.No) ?: return@withContext
        try {
            auth.failureOf {
                auth.tracked(
                    fetch = { ApiClient.unwrap(ApiClient.api.unregisterPushPhone()) },
                    setError = { pushError = it },
                    fallback = "Phone notifications could not be turned off. Try again later.",
                    apply = {},
                )
            }
            // Best effort: the server row is already gone or will age out, and the choice is stored.
            auth.failureOf { client.unregister() }
        } finally {
            endChange(accountId)
        }
    }

    /** Resets the on-screen state when a session ends; the stored per-account choice is kept. */
    fun clear() {
        currentChoice = PushChoice.Unset
        isSaving = false
        pushError = null
        availability = PushAvailability.Unknown
    }

    /** Stores [choice] for the signed-in account and marks the change running; null when nobody is signed in. */
    private fun beginChange(choice: PushChoice): Int? = synchronized(auth.sessionWriteLock) {
        val session = auth.session
        if (!session.isAuthenticated) return null
        choices.set(session.accountId, choice)
        currentChoice = choice
        isSaving = true
        session.accountId
    }

    private fun endChange(accountId: Int) = synchronized(auth.sessionWriteLock) {
        if (auth.session.isStillSignedInAs(accountId)) isSaving = false
    }
}
