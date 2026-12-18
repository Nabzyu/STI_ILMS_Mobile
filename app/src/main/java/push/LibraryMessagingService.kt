package com.example.stismartlib.push

import com.example.stismartlib.STIOrmocLibraryApp
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class LibraryMessagingService : FirebaseMessagingService() {
    // The phone id is new or changed: the repository re-sends it only for a signed-in student who chose Yes (D-17).
    override fun onRegistered(installationId: String) {
        STIOrmocLibraryApp.instance.libraryRepository.onPushRegistered(installationId)
    }

    // Data-only messages: only the code and count are read, every word shown is local text (D-18, D-19).
    override fun onMessageReceived(message: RemoteMessage) {
        // The stored session, not the in-memory one: a push can wake a killed app before the session is restored (D-30).
        val app = STIOrmocLibraryApp.instance
        val choice = app.libraryRepository.pushChoiceForSignedIn()
        val display = pushDisplayFor(
            message.data,
            signedIn = choice != null,
            signedInChoseYes = choice == PushChoice.Yes,
            foreground = app.isInForeground,
        )
        when (display) {
            is PushDisplay.Show -> PushNotifier.show(this, display.message)
            // Launched and returned at once: no network wait inside the FCM callback.
            PushDisplay.Refresh -> app.libraryRepository.refreshNotificationsInBackground()
            PushDisplay.Drop -> Unit
        }
    }
}
