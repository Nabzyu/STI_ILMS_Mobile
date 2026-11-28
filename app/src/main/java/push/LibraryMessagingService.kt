package com.example.stismartlib.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class LibraryMessagingService : FirebaseMessagingService() {
    // Data-only messages: only the code and count are read, every word shown is local text (D-18, D-19).
    override fun onMessageReceived(message: RemoteMessage) {
        PushNotifier.show(this, parsePush(message.data))
    }
}
