package com.example.stismartlib.ui.dashboard.account

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.push.PushAction
import com.example.stismartlib.push.PushChoice
import com.example.stismartlib.push.switchOnAction
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.ElmsSectionCard
import kotlinx.coroutines.launch

/** Profile switch for push on this phone; asks for the Android 13+ notification permission first. */
@Composable
fun PhoneNotificationsRow(modifier: Modifier = Modifier) {
    val repository = rememberLibraryRepository()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // Re-read on every resume: the student may have blocked or allowed notifications in Android settings meanwhile.
    var notificationsEnabled by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    LifecycleResumeEffect(Unit) {
        notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose {}
    }

    val enable: () -> Unit = { scope.launch { repository.enablePhonePush() } }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) enable() else repository.declinePhonePush()
    }

    PhoneNotificationsRowContent(
        // A Yes that Android blocks posts nothing, so it shows off; switching it on opens the settings page.
        checked = repository.phonePushChoice == PushChoice.Yes && notificationsEnabled,
        isSaving = repository.isPhonePushSaving,
        error = repository.phonePushError,
        modifier = modifier,
        onCheckedChange = { on ->
            if (!on) {
                scope.launch { repository.disablePhonePush() }
            } else {
                val action = switchOnAction(
                    Build.VERSION.SDK_INT,
                    NotificationManagerCompat.from(context).areNotificationsEnabled(),
                    repository.phonePushChoice,
                )
                when (action) {
                    PushAction.Enable -> enable()
                    PushAction.RequestPermission -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    // Blocked and never to be asked again: the system settings page is the only way back (D-12).
                    PushAction.OpenSettings -> context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
        },
    )
}

@Composable
fun PhoneNotificationsRowContent(
    checked: Boolean,
    isSaving: Boolean,
    error: String?,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    ElmsSectionCard(modifier = modifier) {
        // The whole row is the switch, so TalkBack reads one control with its label.
        Row(
            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).toggleable(
                value = checked,
                enabled = !isSaving,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Phone notifications",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Due dates, reservations and announcements",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    fontSize = 13.sp,
                )
            }
            Switch(checked = checked, onCheckedChange = null, enabled = !isSaving)
        }
        if (error != null) {
            Spacer(modifier = Modifier.height(12.dp))
            ElmsBanner(message = error, tone = ElmsBannerTone.Error)
        }
    }
}
