package com.example.stismartlib.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.dto.PushPhoneRegisterRequest
import com.example.stismartlib.push.PushChoice
import com.example.stismartlib.push.PushChoiceStore
import com.example.stismartlib.push.PushClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The student's "Phone notifications" switch: stores the choice per account, registers or unregisters
 * the phone with FCM, and tells the server. A server failure keeps the choice (the next sign-in retries).
 */
class PushRepository(
    private val auth: AuthSessionRepository,
    private val client: PushClient,
    private val choices: PushChoiceStore,
) {
    var currentChoice by mutableStateOf(PushChoice.Unset)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var pushError by mutableStateOf<String?>(null)
        private set

    val isSupported: Boolean get() = client.isSupported()

    /** Shows the stored answer of the signed-in account (the state itself resets at sign-out). */
    fun loadChoice() {
        val accountId = auth.session.accountId
        synchronized(auth.sessionWriteLock) {
            if (auth.session.isStillSignedInAs(accountId)) currentChoice = choices.get(accountId)
        }
    }

    suspend fun enable() = withContext(Dispatchers.IO) {
        val accountId = beginChange(PushChoice.Yes) ?: return@withContext
        try {
            auth.failureOf {
                auth.tracked(
                    fetch = {
                        val id = client.register()
                        // The student may have signed out or switched while Firebase answered.
                        if (auth.session.isStillSignedInAs(accountId)) {
                            ApiClient.unwrap(ApiClient.api.registerPushPhone(PushPhoneRegisterRequest(id)))
                        }
                    },
                    setError = { pushError = it },
                    fallback = "Phone notifications could not be turned on. Try again later.",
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
