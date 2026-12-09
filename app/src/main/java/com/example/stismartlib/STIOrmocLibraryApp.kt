package com.example.stismartlib

import android.app.Activity
import android.app.Application
import android.os.Bundle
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

    // Written on the main thread, read by onMessageReceived on a Firebase thread.
    @Volatile
    private var startedActivities = 0

    /** True while any activity is on screen; counted without a new dependency (D-22). */
    val isInForeground: Boolean get() = startedActivities > 0

    override fun onCreate() {
        super.onCreate()
        instance = this
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) { startedActivities++ }
            override fun onActivityStopped(activity: Activity) { startedActivities-- }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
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
        ApiClient.onPasswordChangeRequired = { libraryRepository.onPasswordChangeRequired() }
        PushNotifier.createChannels(this)
    }

    companion object {
        lateinit var instance: STIOrmocLibraryApp
            private set
    }
}
