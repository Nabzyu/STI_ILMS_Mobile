package com.example.stismartlib

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.stismartlib.ui.theme.ThemeController
import com.example.stismartlib.ui.theme.ThemeMode
import com.example.stismartlib.ui.theme.ThemePrefs
import com.example.stismartlib.ui.theme.rememberThemeController
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ThemePrefsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun startFromMissingFile() {
        context.deleteSharedPreferences(ThemePrefs.PREFS_NAME)
    }

    @After
    fun leaveNoPrefsFile() {
        context.deleteSharedPreferences(ThemePrefs.PREFS_NAME)
    }

    @Test
    fun freshInstanceReadsWhatWasSaved() {
        listOf(ThemeMode.DARK, ThemeMode.LIGHT, ThemeMode.SYSTEM).forEach { mode ->
            ThemePrefs(context).set(mode)
            assertEquals(mode, ThemePrefs(context).get())
        }
    }

    @Test
    fun missingFileStartsOnSystem() {
        assertEquals(ThemeMode.SYSTEM, ThemePrefs(context).get())
    }

    @Test
    fun savedModeIsTheControllersStartingMode() {
        ThemePrefs(context).set(ThemeMode.LIGHT)
        lateinit var controller: ThemeController

        composeRule.setContent { controller = rememberThemeController() }
        composeRule.waitForIdle()

        assertEquals(ThemeMode.LIGHT, controller.themeMode)
    }

    @Test
    fun controllerChangeReachesDisk() {
        lateinit var controller: ThemeController
        composeRule.setContent { controller = rememberThemeController() }
        composeRule.waitForIdle()
        assertEquals(ThemeMode.SYSTEM, controller.themeMode)

        composeRule.runOnIdle { controller.themeMode = ThemeMode.DARK }

        assertEquals(ThemeMode.DARK, ThemePrefs(context).get())
        // apply() writes the file asynchronously; on disk is what survives a process restart.
        val file = File(context.applicationInfo.dataDir, "shared_prefs/${ThemePrefs.PREFS_NAME}.xml")
        val deadline = System.currentTimeMillis() + DISK_WAIT_MS
        while (!(file.exists() && file.readText().contains("dark"))) {
            if (System.currentTimeMillis() > deadline) {
                fail("theme mode did not reach ${file.name} within $DISK_WAIT_MS ms")
            }
            Thread.sleep(POLL_MS)
        }
    }

    private companion object {
        const val DISK_WAIT_MS = 5_000L
        const val POLL_MS = 100L
    }
}
