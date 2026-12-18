package com.example.stismartlib

import com.example.stismartlib.push.PushAction
import com.example.stismartlib.push.PushChoice
import com.example.stismartlib.push.showOptInCard
import com.example.stismartlib.push.showPhoneSwitch
import com.example.stismartlib.push.switchOnAction
import com.example.stismartlib.push.turnOnAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val API_26 = 26
private const val API_32 = 32
private const val API_33 = 33
private const val API_36 = 36

/** PSH-02 to PSH-05: when the card and the switch show, and what each tap does. All pure. */
class PushPolicyTest {
    @Test
    fun theCardShowsOnlyWhenEverythingAllowsItAndTheChoiceIsUnset() {
        assertTrue(showOptInCard(signedIn = true, supported = true, available = true, choice = PushChoice.Unset))
        assertFalse(showOptInCard(true, true, true, PushChoice.Yes))
        assertFalse(showOptInCard(true, true, true, PushChoice.No))
        assertFalse(showOptInCard(signedIn = true, supported = false, available = true, choice = PushChoice.Unset))
        assertFalse(showOptInCard(signedIn = true, supported = true, available = false, choice = PushChoice.Unset))
        assertFalse(showOptInCard(signedIn = false, supported = true, available = true, choice = PushChoice.Unset))
    }

    @Test
    fun theSwitchShowsOnlyWhenSignedInSupportedAndAvailable() {
        assertTrue(showPhoneSwitch(signedIn = true, supported = true, available = true))
        assertFalse(showPhoneSwitch(signedIn = false, supported = true, available = true))
        assertFalse(showPhoneSwitch(signedIn = true, supported = false, available = true))
        assertFalse(showPhoneSwitch(signedIn = true, supported = true, available = false))
    }

    @Test
    fun turnOnAsksForPermissionOnlyOnAndroid13AndUpWhenNotGranted() {
        assertEquals(PushAction.RequestPermission, turnOnAction(API_33, permissionGranted = false))
        assertEquals(PushAction.RequestPermission, turnOnAction(API_36, permissionGranted = false))
        assertEquals(PushAction.Enable, turnOnAction(API_33, permissionGranted = true))
        // Below Android 13 there is no prompt (D-11); the card is still what asks.
        assertEquals(PushAction.Enable, turnOnAction(API_32, permissionGranted = false))
        assertEquals(PushAction.Enable, turnOnAction(API_26, permissionGranted = false))
    }

    @Test
    fun theSwitchEnablesWhenNotificationsAreOn() {
        for (choice in PushChoice.entries) {
            assertEquals(PushAction.Enable, switchOnAction(API_36, notificationsEnabled = true, choice = choice))
            assertEquals(PushAction.Enable, switchOnAction(API_26, notificationsEnabled = true, choice = choice))
        }
    }

    @Test
    fun theSwitchAsksOnceThenSendsABlockedStudentToSettings() {
        // First ask on Android 13+: the prompt may still be shown.
        assertEquals(PushAction.RequestPermission, switchOnAction(API_33, notificationsEnabled = false, choice = PushChoice.Unset))
        // After Not now or a refusal the prompt never returns (D-12): open the app's notification settings.
        assertEquals(PushAction.OpenSettings, switchOnAction(API_33, notificationsEnabled = false, choice = PushChoice.No))
        assertEquals(PushAction.OpenSettings, switchOnAction(API_36, notificationsEnabled = false, choice = PushChoice.No))
        // Below Android 13 only the settings page can turn notifications back on.
        assertEquals(PushAction.OpenSettings, switchOnAction(API_32, notificationsEnabled = false, choice = PushChoice.Unset))
        assertEquals(PushAction.OpenSettings, switchOnAction(API_26, notificationsEnabled = false, choice = PushChoice.No))
    }

    @Test
    fun releaseBuildsCannotFakeServerAvailability() {
        if (BuildConfig.BUILD_TYPE == "release") assertFalse(BuildConfig.PUSH_DEBUG_AVAILABLE)
    }
}
