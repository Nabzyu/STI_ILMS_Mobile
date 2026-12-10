package com.example.stismartlib.ui.payments

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.ui.graphics.toArgb
import com.example.stismartlib.data.UNVERIFIED_CHECKOUT_URL_MESSAGE
import com.example.stismartlib.data.validateProviderCheckoutUrl
import com.example.stismartlib.ui.theme.StiBrandBlue

private const val NO_BROWSER_APP_MESSAGE =
    "No browser app is available to open secure checkout."

/**
 * Opens a server-returned hosted checkout URL in a Chrome Custom Tab (with STI brand toolbar),
 * falling back cleanly to the default external browser (`Intent.ACTION_VIEW`).
 *
 * Strictly external browser/Custom Tab only — never an embedded WebView (PAY-02, D-02, D-03).
 * Returns `null` on success, or a user-facing error message if the URL fails verification or no
 * browser app can handle it.
 */
fun launchCheckoutTab(context: Context, verifiedUrl: String): String? {
    val safeUrl = validateProviderCheckoutUrl(verifiedUrl)
        ?: return UNVERIFIED_CHECKOUT_URL_MESSAGE
    val uri = Uri.parse(safeUrl)

    val customTabsPackage = runCatching {
        CustomTabsClient.getPackageName(context, null)
    }.getOrNull()

    if (customTabsPackage != null) {
        val colorScheme = CustomTabColorSchemeParams.Builder()
            .setToolbarColor(StiBrandBlue.toArgb())
            .build()
        val customTabsIntent = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .setDefaultColorSchemeParams(colorScheme)
            .build()
        customTabsIntent.intent.setPackage(customTabsPackage)
        if (context !is Activity) {
            customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            customTabsIntent.launchUrl(context, uri)
            return null
        } catch (_: ActivityNotFoundException) {
            // Fall through to default external browser below.
        }
    }

    val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    return try {
        context.startActivity(browserIntent)
        null
    } catch (_: ActivityNotFoundException) {
        NO_BROWSER_APP_MESSAGE
    }
}
