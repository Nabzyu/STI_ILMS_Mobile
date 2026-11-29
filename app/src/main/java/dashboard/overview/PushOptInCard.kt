package com.example.stismartlib.ui.dashboard.overview

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.Lucide
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.push.PushAction
import com.example.stismartlib.push.turnOnAction
import com.example.stismartlib.ui.components.ElmsSectionCard
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import kotlinx.coroutines.launch

/**
 * The one-time "Get alerts" card (D-10). Emits nothing unless the server, the phone and this account's choice
 * all allow it. Turn on asks the Android 13+ notification permission first; Not now or a refusal is final (D-12).
 */
@Composable
fun PushOptInCard(modifier: Modifier = Modifier) {
    val repository = rememberLibraryRepository()
    if (!repository.showPushOptInCard) return
    // Not the card's own scope: the card leaves as soon as the change ends, which would cancel the error toast below.
    val scope = LocalLifecycleOwner.current.lifecycleScope
    val context = LocalContext.current

    val enable: () -> Unit = {
        scope.launch {
            repository.enablePhonePush()
            repository.phonePushError?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) enable() else repository.declinePhonePush()
    }

    PushOptInCardContent(
        onTurnOn = {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            when (turnOnAction(Build.VERSION.SDK_INT, granted)) {
                PushAction.RequestPermission -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else -> enable()
            }
        },
        onNotNow = repository::declinePhonePush,
        isSaving = repository.isPhonePushSaving,
        modifier = modifier,
    )
}

@Composable
fun PushOptInCardContent(
    onTurnOn: () -> Unit,
    onNotNow: () -> Unit,
    isSaving: Boolean,
    modifier: Modifier = Modifier,
) {
    ElmsSectionCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Lucide.Bell, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                "Get alerts for due dates and reservations",
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Phone notifications for due dates, reservations, fines and announcements. You can change this in Profile.",
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            fontSize = 13.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PortalButton(text = "Turn on", onClick = onTurnOn, modifier = Modifier.fillMaxWidth(), loading = isSaving)
            PortalButton(
                text = "Not now",
                onClick = onNotNow,
                modifier = Modifier.fillMaxWidth(),
                variant = PortalButtonVariant.Ghost,
                enabled = !isSaving,
            )
        }
    }
}
