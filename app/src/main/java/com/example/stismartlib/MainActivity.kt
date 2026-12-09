package com.example.stismartlib

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.example.stismartlib.data.ProvideLibraryRepository
import com.example.stismartlib.navigation.AppNavGraph
import com.example.stismartlib.navigation.Screen
import com.example.stismartlib.navigation.homeRouteFor
import com.example.stismartlib.push.PushNavigation
import com.example.stismartlib.ui.theme.LocalThemeController
import com.example.stismartlib.ui.theme.STIOrmocLibraryTheme
import com.example.stismartlib.ui.theme.isAppDarkTheme
import com.example.stismartlib.ui.theme.rememberThemeController
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var keepSplashVisible by mutableStateOf(true)
    private var startDestination by mutableStateOf<String?>(null)
    private val repository get() = (application as STIOrmocLibraryApp).libraryRepository

    /** Touches and key presses keep the server session alive (10-minute idle limit). */
    override fun onUserInteraction() {
        super.onUserInteraction()
        repository.onUserInteraction()
    }

    override fun onStart() {
        super.onStart()
        // Returning after 10+ idle minutes: sign out locally instead of failing the next request.
        repository.checkIdleTimeout()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { keepSplashVisible }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // A recreation (rotation) replays the launch intent; only a fresh launch may ask for the list.
        if (savedInstanceState == null) requestOpenIfTapped(intent)

        lifecycleScope.launch {
            val restored = repository.restoreSession()
            startDestination = when {
                restored -> homeRouteFor(repository.session)
                else -> Screen.Login.route
            }
            keepSplashVisible = false
        }

        setContent {
            val themeController = rememberThemeController()
            val destination = startDestination

            CompositionLocalProvider(LocalThemeController provides themeController) {
                STIOrmocLibraryTheme(darkTheme = isAppDarkTheme()) {
                    ProvideLibraryRepository {
                        if (destination != null) {
                            AppNavGraph(startDestination = destination)
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestOpenIfTapped(intent)
    }

    private fun requestOpenIfTapped(intent: Intent?) {
        // Reopening from Recents replays the task's base intent, which may be an old push tap.
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        PushNavigation.onLaunch(intent.getBooleanExtra(PushNavigation.EXTRA_OPEN_NOTIFICATIONS, false))
        // Consumed: a later recreation of this activity must not read the tap again.
        intent.removeExtra(PushNavigation.EXTRA_OPEN_NOTIFICATIONS)
    }
}
