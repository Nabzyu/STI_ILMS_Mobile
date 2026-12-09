package com.example.stismartlib.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.stismartlib.ui.components.PortalScreen
import com.example.stismartlib.ui.dashboard.qr.AttendanceScreen

// Phase 13 previews live here because ScreenPreviews.kt is already over the 800-line soft ceiling.

@Preview(name = "Attendance · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun AttendanceScreenDarkPreview() {
    PreviewApp(darkTheme = true) {
        PortalScreen { AttendanceScreen() }
    }
}
