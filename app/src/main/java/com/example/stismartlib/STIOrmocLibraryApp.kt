package com.example.stismartlib

import android.app.Application
import androidx.core.app.NotificationManagerCompat
import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.push.FirebasePushClient
import com.example.stismartlib.push.PushNotifier
import com.example.stismartlib.push.PushPreferences
import com.example.stismartlib.session.SessionStore

class STIOrmocLibraryApp : Application() {
    lateinit var sessionStore: SessionStore
        private set
    lateinit var libraryRepository: LibraryRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        sessionStore = SessionStore(this)
        ApiClient.initialize(sessionStore)
        libraryRepository = LibraryRepository(
            sessionStore,
            pushClient = FirebasePushClient(this),
            pushChoices = PushPreferences(this),
            pushDebugAvailable = BuildConfig.PUSH_DEBUG_AVAILABLE,
            // The app posts no other notifications, so everything in the tray is push (D-30).
            pushTray = { NotificationManagerCompat.from(this).cancelAll() },
        )
        ApiClient.onSessionEnded = { code -> libraryRepository.onServerSessionEnded(code) }
        PushNotifier.createChannels(this)
    }

    companion object {
        lateinit var instance: STIOrmocLibraryApp
            private set
    }
}
