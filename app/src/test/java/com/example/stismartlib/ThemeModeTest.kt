package com.example.stismartlib

import com.example.stismartlib.ui.theme.ThemeController
import com.example.stismartlib.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {
    @Test
    fun fromStorage_nullBlankOrUnknown_defaultsToSystem() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage(""))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage("sepia"))
    }

    @Test
    fun toStorage_roundTripsEveryMode() {
        ThemeMode.entries.forEach { mode ->
            assertEquals(mode, ThemeMode.fromStorage(mode.toStorage()))
        }
        assertEquals("light", ThemeMode.LIGHT.toStorage())
        assertEquals("dark", ThemeMode.DARK.toStorage())
        assertEquals("system", ThemeMode.SYSTEM.toStorage())
    }

    @Test
    fun controller_savesEachRealChangeOnce() {
        val saved = mutableListOf<ThemeMode>()
        val controller = ThemeController(ThemeMode.SYSTEM) { saved.add(it) }

        controller.themeMode = ThemeMode.DARK
        controller.themeMode = ThemeMode.DARK
        controller.cycleThemeMode()

        assertEquals(listOf(ThemeMode.DARK, ThemeMode.SYSTEM), saved)
        assertEquals(ThemeMode.SYSTEM, controller.themeMode)
    }

    @Test
    fun controller_withoutCallback_startsOnSystem() {
        val controller = ThemeController()

        assertEquals(ThemeMode.SYSTEM, controller.themeMode)
        controller.themeMode = ThemeMode.LIGHT
        assertEquals(ThemeMode.LIGHT, controller.themeMode)
    }

    @Test
    fun controller_initialModeIsNotSaved() {
        val saved = mutableListOf<ThemeMode>()
        val controller = ThemeController(ThemeMode.DARK) { saved.add(it) }

        assertTrue(saved.isEmpty())
        assertEquals(ThemeMode.DARK, controller.themeMode)
    }
}
