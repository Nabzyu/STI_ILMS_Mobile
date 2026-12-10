package com.example.stismartlib.ui.auth

import com.composables.icons.lucide.*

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.PortalField
import com.example.stismartlib.ui.components.PortalScreen
import com.example.stismartlib.ui.components.StiMark
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.theme.EyebrowStyle
import com.example.stismartlib.ui.theme.webPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Forgot password, as the web PasswordRecoveryPage: one request for an emailed reset link. The student
 * saves the new password on the web's reset page, then signs in here.
 */
@Composable
fun ForgotPasswordScreen(navController: NavHostController) {
    val repository = rememberLibraryRepository()
    val scope = rememberCoroutineScope()
    // Saved across rotation: an ID or email (never a secret), the server's message and the wait.
    var identifier by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var waitSecondsLeft by rememberSaveable { mutableIntStateOf(0) }
    var identifierError by remember { mutableStateOf<String?>(null) }
    var banner by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    LaunchedEffect(waitSecondsLeft) {
        if (waitSecondsLeft > 0) {
            delay(1_000)
            waitSecondsLeft -= 1
        }
    }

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
            text = "STI COLLEGE ORMOC · SMART LIBRARY",
            style = EyebrowStyle,
            color = linkInk()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Forgot password",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.webPalette.headerText
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "For Students, Faculty, Staff and the library administrator. We send a secure link to the school email already saved on your account.",
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        if (banner != null) {
            Spacer(modifier = Modifier.height(24.dp))
            ElmsBanner(message = banner.orEmpty(), tone = ElmsBannerTone.Error)
        }
        if (message != null) {
            Spacer(modifier = Modifier.height(if (banner != null) 12.dp else 24.dp))
            ElmsBanner(message = message.orEmpty(), tone = ElmsBannerTone.Success)
        }
        Spacer(modifier = Modifier.height(28.dp))

        PortalField(
            label = "Student or Employee ID or registered school email",
            value = identifier,
            onValueChange = {
                identifier = it.take(254)
                identifierError = null
            },
            placeholder = "",
            leadingIcon = Lucide.IdCard,
            error = identifierError,
            enabled = !isBusy,
        )
        Spacer(modifier = Modifier.height(20.dp))
        PortalButton(
            text = resetLinkButtonLabel(isBusy, waitSecondsLeft > 0),
            onClick = {
                if (isBusy || waitSecondsLeft > 0) return@PortalButton
                identifierError = resetLinkIdentifierError(identifier)
                if (identifierError != null) return@PortalButton
                isBusy = true
                banner = null
                scope.launch {
                    try {
                        message = repository.requestPasswordResetLink(identifier)
                        waitSecondsLeft = RESET_LINK_WAIT_SECONDS
                    } catch (error: Exception) {
                        if (error is CancellationException) throw error
                        banner = passwordFormError(error, RESET_LINK_FALLBACK)
                        (error as? ApiException)?.fieldErrors?.get("identifier")?.let { identifierError = it }
                    } finally {
                        isBusy = false
                    }
                }
            },
            enabled = !isBusy && waitSecondsLeft == 0,
            loading = isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 52.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Open the email link to choose your new password. Your password stays unchanged until you save it there.",
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        PortalButton(
            text = "Return to Log In",
            onClick = { navController.popBackStack() },
            variant = PortalButtonVariant.Ghost,
            enabled = !isBusy,
            leadingIcon = Lucide.ArrowLeft,
            modifier = Modifier.fillMaxWidth()
        )
    }
    }
}
