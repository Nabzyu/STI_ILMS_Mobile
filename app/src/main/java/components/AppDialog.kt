package com.example.stismartlib.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.stismartlib.ui.theme.ErrorRed
import com.example.stismartlib.ui.theme.SemanticColors
import com.example.stismartlib.ui.theme.StiYellow
import com.example.stismartlib.ui.theme.semanticColors
import com.example.stismartlib.ui.theme.webPalette

enum class AppDialogType {
    INFO,
    SUCCESS,
    WARNING,
    ERROR,
    CONFIRM,
    LOGOUT
}

private data class DialogStyle(
    val icon: ImageVector,
    val accentColor: Color,
    val iconBackground: Color
)

private fun AppDialogType.style(semantic: SemanticColors): DialogStyle = when (this) {
    AppDialogType.INFO -> DialogStyle(
        icon = Icons.Outlined.Info,
        accentColor = semantic.info.icon,
        iconBackground = semantic.info.soft
    )
    AppDialogType.SUCCESS -> DialogStyle(
        icon = Icons.Outlined.CheckCircle,
        accentColor = semantic.success.icon,
        iconBackground = semantic.success.soft
    )
    AppDialogType.WARNING -> DialogStyle(
        icon = Icons.Outlined.WarningAmber,
        accentColor = semantic.warning.icon,
        iconBackground = semantic.warning.soft
    )
    AppDialogType.ERROR -> DialogStyle(
        icon = Icons.Outlined.ErrorOutline,
        accentColor = semantic.error.icon,
        iconBackground = semantic.error.soft
    )
    AppDialogType.CONFIRM -> DialogStyle(
        icon = Icons.Outlined.Info,
        accentColor = semantic.info.icon,
        iconBackground = semantic.info.soft
    )
    AppDialogType.LOGOUT -> DialogStyle(
        icon = Icons.Outlined.Logout,
        accentColor = semantic.error.icon,
        iconBackground = semantic.error.soft
    )
}

@Composable
fun AppDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    type: AppDialogType,
    title: String,
    message: String,
    confirmText: String = "OK",
    dismissText: String? = null,
    onConfirm: () -> Unit = onDismiss,
    useAccentConfirm: Boolean = type == AppDialogType.SUCCESS || type == AppDialogType.CONFIRM,
    isDestructiveConfirm: Boolean = type == AppDialogType.LOGOUT || type == AppDialogType.ERROR
) {
    if (!visible) return

    val semantic = MaterialTheme.semanticColors
    val palette = MaterialTheme.webPalette
    val style = type.style(semantic)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(style.iconBackground),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = style.icon,
                        contentDescription = null,
                        tint = style.accentColor,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.headerText,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    lineHeight = MaterialTheme.typography.bodyMedium.lineHeight
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (dismissText != null) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.borderStrong),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = palette.secondaryButtonBg,
                                contentColor = palette.headerText
                            )
                        ) {
                            Text(dismissText, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Button(
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = when {
                            isDestructiveConfirm -> ButtonDefaults.buttonColors(
                                containerColor = ErrorRed,
                                contentColor = Color.White
                            )
                            useAccentConfirm -> ButtonDefaults.buttonColors(
                                containerColor = StiYellow,
                                contentColor = palette.accentInk
                            )
                            else -> ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    ) {
                        Text(confirmText, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}