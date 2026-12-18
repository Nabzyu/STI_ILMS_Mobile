package com.example.stismartlib.push

import android.content.Context
import com.example.stismartlib.network.ApiException
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.installations.FirebaseInstallations
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** The phone's side of push: turn FCM delivery on or off and report the id the server must send to. */
interface PushClient {
    fun isSupported(): Boolean

    /** Turns FCM delivery on and returns this phone's push id. */
    suspend fun register(): String

    suspend fun unregister()
}

/** Used where Firebase is absent (JVM tests, previews). */
object NoPushClient : PushClient {
    override fun isSupported(): Boolean = false

    override suspend fun register(): String = throw ApiException(UNAVAILABLE_MESSAGE, PUSH_UNAVAILABLE)

    override suspend fun unregister() = Unit
}

private const val PUSH_UNAVAILABLE = "PUSH_UNAVAILABLE"
private const val UNAVAILABLE_MESSAGE = "Phone notifications are not available on this phone."
private const val FIREBASE_TIMEOUT_SECONDS = 20L

/** The phone id is the Firebase installation id (FID mode, D-12); auto-init stays off until the student opts in (D-11). */
class FirebasePushClient(private val context: Context) : PushClient {
    override fun isSupported(): Boolean =
        FirebaseApp.getApps(context).isNotEmpty() &&
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS

    override suspend fun register(): String = blocking {
        Tasks.await(FirebaseMessaging.getInstance().register(), FIREBASE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        Tasks.await(FirebaseInstallations.getInstance().id, FIREBASE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    }

    override suspend fun unregister() {
        blocking { Tasks.await(FirebaseMessaging.getInstance().unregister(), FIREBASE_TIMEOUT_SECONDS, TimeUnit.SECONDS) }
    }

    // shortcut: Tasks.await is not cancellable, so a cancelled caller waits out the 20 s timeout; fine for a two-call switch.
    private suspend fun <T> blocking(call: () -> T): T = withContext(Dispatchers.IO) {
        try {
            call()
        } catch (error: Exception) {
            // A cancelled Firebase task throws the same CancellationException type; only a cancelled caller propagates it.
            if (error is CancellationException) ensureActive()
            // ExecutionException, TimeoutException, InterruptedException, a cancelled task or a Firebase runtime error: one safe message.
            throw ApiException("Phone notifications could not be set up. Check your connection and try again.", PUSH_UNAVAILABLE)
        }
    }
}
