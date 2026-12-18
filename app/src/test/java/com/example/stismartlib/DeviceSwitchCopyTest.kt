package com.example.stismartlib

import com.example.stismartlib.ui.auth.DeviceSwitchCopy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** D-13: the device-switch prompt says what the web's DeviceSwitchPrompt says. */
class DeviceSwitchCopyTest {
    @Test
    fun promptUsesTheWebWords() {
        assertEquals("This account is signed in on another device.", DeviceSwitchCopy.TITLE)
        assertEquals(
            "Switching will sign out the other device. Cancel to leave it signed in.",
            DeviceSwitchCopy.MESSAGE,
        )
        assertEquals("Switch to this device", DeviceSwitchCopy.CONFIRM)
        assertEquals("Switching…", DeviceSwitchCopy.CONFIRM_BUSY)
        assertEquals("Cancel", DeviceSwitchCopy.CANCEL)
        assertTrue(DeviceSwitchCopy.CONFIRM_BUSY.endsWith("…"))
    }
}
