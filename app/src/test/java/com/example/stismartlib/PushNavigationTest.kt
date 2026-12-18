package com.example.stismartlib

import com.example.stismartlib.push.PushNavigation
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PushNavigationTest {

    @After
    fun drain() {
        PushNavigation.consume()
    }

    @Test
    fun launchWithoutTheExtraLeavesNothingPending() {
        PushNavigation.onLaunch(false)

        assertFalse(PushNavigation.pendingOpen)
        assertFalse(PushNavigation.consume())
    }

    @Test
    fun anOpenRequestIsConsumedExactlyOnce() {
        PushNavigation.onLaunch(true)

        assertTrue(PushNavigation.pendingOpen)
        assertTrue(PushNavigation.consume())
        assertFalse(PushNavigation.pendingOpen)
        assertFalse(PushNavigation.consume())
    }

    @Test
    fun aLaterPlainLaunchDoesNotCancelAPendingRequest() {
        // A tap while signed out, then the activity is recreated by a plain launch: still pending until the dashboard takes it.
        PushNavigation.onLaunch(true)
        PushNavigation.onLaunch(false)

        assertTrue(PushNavigation.consume())
    }

    @Test
    fun theExtraNameMatchesWhatTheNotificationCarries() {
        assertEquals("open_notifications", PushNavigation.EXTRA_OPEN_NOTIFICATIONS)
    }
}
