package com.example.stismartlib.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM;

    fun resolve(isSystemDark: Boolean): Boolean = when (this) {
        LIGHT -> false
        DARK -> true
        SYSTEM -> isSystemDark
    }

    fun label(): String = when (this) {
        LIGHT -> "Light"
        DARK -> "Dark"
        SYSTEM -> "System"
    }

    fun toStorage(): String = name.lowercase()

    companion object {
        // Null, blank and unknown words all start on System.
        fun fromStorage(raw: String?): ThemeMode =
            entries.firstOrNull { it.toStorage() == raw } ?: SYSTEM
    }
}

/** Device setting, not account data: plain prefs that sign-out and session end never clear. */
class ThemePrefs(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun get(): ThemeMode = ThemeMode.fromStorage(prefs.getString(KEY_MODE, null))

    fun set(mode: ThemeMode) {
        prefs.edit().putString(KEY_MODE, mode.toStorage()).apply()
    }

    companion object {
        const val PREFS_NAME = "smartlib_theme"
        const val KEY_MODE = "theme_mode"
    }
}

class ThemeController(
    initialMode: ThemeMode = ThemeMode.SYSTEM,
    private val onChange: (ThemeMode) -> Unit = {},
) {
    private var mode by mutableStateOf(initialMode)

    var themeMode: ThemeMode
        get() = mode
        set(value) {
            if (value == mode) return
            mode = value
            onChange(value)
        }

    fun cycleThemeMode() {
        themeMode = when (themeMode) {
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.SYSTEM
            ThemeMode.SYSTEM -> ThemeMode.LIGHT
        }
    }
}

val LocalThemeController = staticCompositionLocalOf<ThemeController> {
    error("ThemeController not provided")
}

@Composable
fun rememberThemeController(): ThemeController {
    val context = LocalContext.current
    // The saved mode is read here, before the first frame, so a restart keeps the choice.
    return remember {
        ThemePrefs(context).let { prefs -> ThemeController(prefs.get(), prefs::set) }
    }
}

@Composable
fun isAppDarkTheme(): Boolean {
    val controller = LocalThemeController.current
    return controller.themeMode.resolve(isSystemInDarkTheme())
}
