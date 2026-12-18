package com.example.stismartlib.push

/** What a tap on "Turn on" or the Profile switch should do next. */
enum class PushAction { Enable, RequestPermission, OpenSettings }

private const val FIRST_SDK_WITH_PERMISSION_PROMPT = 33 // Android 13 (TIRAMISU): POST_NOTIFICATIONS is a runtime permission

/** The one-time card: signed in, phone and server allow push, and this account has not answered yet (D-10). */
fun showOptInCard(signedIn: Boolean, supported: Boolean, available: Boolean, choice: PushChoice): Boolean =
    showPhoneSwitch(signedIn, supported, available) && choice == PushChoice.Unset

/** The Profile switch shows only where push can work at all (D-25, D-26). */
fun showPhoneSwitch(signedIn: Boolean, supported: Boolean, available: Boolean): Boolean =
    signedIn && supported && available

/** "Turn on" on the card: Android 13+ needs the permission first; older versions register with no prompt (D-11). */
fun turnOnAction(sdkInt: Int, permissionGranted: Boolean): PushAction =
    if (sdkInt >= FIRST_SDK_WITH_PERMISSION_PROMPT && !permissionGranted) PushAction.RequestPermission else PushAction.Enable

/** Switching on in Profile: ask once when allowed, otherwise send a blocked student to the app's notification settings (D-12). */
fun switchOnAction(sdkInt: Int, notificationsEnabled: Boolean, choice: PushChoice): PushAction = when {
    notificationsEnabled -> PushAction.Enable
    sdkInt >= FIRST_SDK_WITH_PERMISSION_PROMPT && choice == PushChoice.Unset -> PushAction.RequestPermission
    else -> PushAction.OpenSettings
}
