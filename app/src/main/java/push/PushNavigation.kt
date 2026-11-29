package com.example.stismartlib.push

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * One-shot "open the Notifications list" request from a tapped push (D-20).
 * Plain UI routing state, deliberately not on LibraryRepository: it must survive the sign-in screen
 * and needs no sign-out clearing. Only the dashboard, which exists after sign-in, consumes it.
 */
object PushNavigation {
    const val EXTRA_OPEN_NOTIFICATIONS = "open_notifications"

    var pendingOpen by mutableStateOf(false)
        private set

    fun onLaunch(openRequested: Boolean) {
        if (openRequested) pendingOpen = true
    }

    /** True once per request. */
    fun consume(): Boolean {
        val wasPending = pendingOpen
        pendingOpen = false
        return wasPending
    }
}
