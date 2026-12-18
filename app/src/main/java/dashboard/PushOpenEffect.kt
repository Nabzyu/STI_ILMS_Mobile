package com.example.stismartlib.ui.dashboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.example.stismartlib.push.PushNavigation

/** Runs [onOpen] once when a tapped push asked for the Notifications list (D-20). */
@Composable
fun PushOpenEffect(onOpen: () -> Unit) {
    LaunchedEffect(PushNavigation.pendingOpen) {
        if (PushNavigation.consume()) onOpen()
    }
}
