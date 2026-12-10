package com.example.stismartlib.ui.auth

import com.composables.icons.lucide.*

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.navigation.Screen
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.PortalField
import com.example.stismartlib.ui.components.PortalScreen
import com.example.stismartlib.ui.components.StiMark
import com.example.stismartlib.ui.theme.webPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Change password, as the web ChangePasswordPage (D-05 to D-08). Success signs the account out everywhere,
 * so the app returns to sign-in (D-07).
 */
@Composable
fun ChangePasswordScreen(navController: NavHostController) {
    val repository = rememberLibraryRepository()
    val scope = rememberCoroutineScope()
    // Passwords live only in this composition: never saved state, never the repository (D-08).
    var current by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var banner by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    // From the session, never a nav argument: a restored back stack cannot turn the forced mode off (D-09).
    val forced = repository.session.mustChangePassword

    fun leaveForced() {
        repository.logout()
        navController.navigate(Screen.Login.route) { popUpTo(0) { inclusive = true } }
    }

    // A running change cannot be abandoned half way: the server may already have signed the account out.
    // Leaving the forced screen signs out because the web never lets the student past it (D-10).
    BackHandler(enabled = forced || isBusy) { if (!isBusy) leaveForced() }

    val transformation =if (showPassword) VisualTransformation.None else PasswordVisualTransformation()

    PortalScreen {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Center
    ) {
        StiMark()
        Spacer(modifier = Modifier.height(32.dp))
        Text(
            text = "Change your password",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.webPalette.headerText
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (forced) {
                "The library set a temporary password for you. Choose your own password to continue."
            } else {
                "Choose a new password. You will sign in again afterwards."
            },
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        if (banner != null) {
            Spacer(modifier = Modifier.height(24.dp))
            ElmsBanner(message = banner.orEmpty(), tone = ElmsBannerTone.Error)
        }
        Spacer(modifier = Modifier.height(28.dp))

        PortalField(
            label = if (forced) "Temporary password" else "Current password",
            value = current,
            onValueChange = {
                current = it
                banner = null
            },
            placeholder = "",
            leadingIcon = Lucide.LockKeyhole,
            visualTransformation = transformation,
            enabled = !isBusy,
            trailing = {
                IconButton(
                    onClick = { showPassword = !showPassword },
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = if (showPassword) Lucide.EyeOff else Lucide.Eye,
                        contentDescription = if (showPassword) "Hide password" else "Show password",
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }
        )
        Spacer(modifier = Modifier.height(20.dp))
        PortalField(
            label = "New password",
            value = password,
            onValueChange = {
                password = it
                banner = null
            },
            placeholder = "",
            leadingIcon = Lucide.LockKeyhole,
            visualTransformation = transformation,
            enabled = !isBusy,
        )
        Spacer(modifier = Modifier.height(20.dp))
        PortalField(
            label = "Confirm new password",
            value = confirmation,
            onValueChange = {
                confirmation = it
                banner = null
            },
            placeholder = "",
            leadingIcon = Lucide.LockKeyhole,
            visualTransformation = transformation,
            enabled = !isBusy,
        )
        Spacer(modifier = Modifier.height(20.dp))
        PortalButton(
            text = if (isBusy) "Please wait…" else "Change password",
            onClick = {
                if (isBusy) return@PortalButton
                changePasswordError(current, password, confirmation)?.let {
                    banner = it
                    return@PortalButton
                }
                isBusy = true
                banner = null
                scope.launch {
                    try {
                        repository.changePassword(current, password, confirmation)
                        // The nav graph also returns to sign-in when the session ends; a second hop would drop the notice.
                        if (navController.currentDestination?.route != Screen.Login.route) {
                            navController.navigate(Screen.Login.route) { popUpTo(0) { inclusive = true } }
                        }
                    } catch (error: Exception) {
                        if (error is CancellationException) throw error
                        banner = passwordFormError(error, CHANGE_PASSWORD_FALLBACK)
                    } finally {
                        isBusy = false
                    }
                }
            },
            enabled = !isBusy,
            loading = isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 52.dp)
        )
        if (forced) {
            Spacer(modifier = Modifier.height(8.dp))
            PortalButton(
                text = "Log out",
                onClick = ::leaveForced,
                variant = PortalButtonVariant.Ghost,
                leadingIcon = Lucide.LogOut,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 52.dp)
            )
        }
    }
    }
}
