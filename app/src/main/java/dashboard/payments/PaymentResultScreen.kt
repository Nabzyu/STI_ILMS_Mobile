package com.example.stismartlib.ui.dashboard.payments

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide
import com.example.stismartlib.data.formatPaymentChannelLabel
import com.example.stismartlib.data.formatPaymentResultHeading
import com.example.stismartlib.data.formatPaymentServiceLabel
import com.example.stismartlib.data.isAutoCheckableState
import com.example.stismartlib.data.isValidPaymentUuid
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentRecord
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.data.runPaymentAutoChecks
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.ElmsLoadingBlock
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.SectionCard
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.format.formatManilaDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val INVALID_PAYMENT_ID_MESSAGE = "Choose a payment from your printing or fines page."

/** Bottom link: Printing payments go back to printing, everything else to fines (web PaymentResultPage). */
internal fun paymentResultBackLabel(kind: PaymentKind?): String =
    if (kind == PaymentKind.Printing) "Back to printing" else "Back to library fines"

@Composable
fun PaymentResultScreen(
    paymentId: String,
    onBackToFines: () -> Unit,
    onBackToTransactions: () -> Unit = {},
    onBackToPrinting: () -> Unit = {},
) {
    val repository = rememberLibraryRepository()
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val validId = isValidPaymentUuid(paymentId)

    var payment by remember(paymentId) {
        mutableStateOf(repository.activePaymentResult?.takeIf { it.paymentId == paymentId })
    }
    var loading by remember(paymentId) {
        mutableStateOf(validId && repository.session.isAuthenticated && payment == null)
    }
    var error by remember(paymentId) {
        mutableStateOf(if (validId) null else INVALID_PAYMENT_ID_MESSAGE)
    }
    var inFlight by remember(paymentId) { mutableStateOf(false) }

    val currentPaymentState by rememberUpdatedState(payment?.state)

    // Single-flight authoritative server check (POST /:id/check -> GET /:id fallback).
    // Post-Succeeded multi-list reload is deduplicated once per paymentId inside PaymentRepository.
    val checkStatus: suspend () -> Unit = {
        if (repository.session.isAuthenticated && validId && !inFlight) {
            inFlight = true
            loading = true
            error = null
            try {
                val updated = repository.checkOrReadPayment(
                    paymentId = paymentId,
                    allowFallbackRead = true,
                )
                payment = updated
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                error = userFacingMessage(e, "Unable to check your payment status.")
            } finally {
                loading = false
                inFlight = false
            }
        }
    }
    val latestCheckStatus by rememberUpdatedState(checkStatus)

    LaunchedEffect(paymentId, repository.session.accountId, repository.session.isAuthenticated) {
        if (!validId) {
            error = INVALID_PAYMENT_ID_MESSAGE
            loading = false
            return@LaunchedEffect
        }
        if (!repository.session.isAuthenticated) {
            loading = false
            return@LaunchedEffect
        }
        latestCheckStatus()
    }

    // Track ON_STOP -> ON_RESUME so returning from Chrome Custom Tab re-verifies with the server
    // without double-firing /check on initial screen open (PAY-03, D-10).
    DisposableEffect(paymentId, lifecycleOwner) {
        var wasStopped = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    wasStopped = true
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (wasStopped && validId && repository.session.isAuthenticated) {
                        wasStopped = false
                        scope.launch { latestCheckStatus() }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Automatic foreground verification: up to 4 checks spaced 15 s apart while active/prepared/creating.
    val shouldAutoPoll =
        validId && repository.session.isAuthenticated && isAutoCheckableState(payment?.state)
    LaunchedEffect(paymentId, shouldAutoPoll, repository.session.accountId) {
        if (!shouldAutoPoll) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            runPaymentAutoChecks(
                maxChecks = 4,
                delayMs = 15_000L,
                isPending = {
                    isAutoCheckableState(currentPaymentState) && repository.session.isAuthenticated
                },
                check = { latestCheckStatus() },
            )
        }
    }

    PaymentResultContent(
        payment = payment,
        loading = loading,
        error = error,
        onBackToFines = onBackToFines,
        onBackToTransactions = onBackToTransactions,
        onBackToPrinting = onBackToPrinting,
        onRefresh = {
            if (repository.session.isAuthenticated && validId) {
                scope.launch { latestCheckStatus() }
            }
        },
        onPaymentUpdated = { updated ->
            payment = updated
            error = null
        },
        // Already displaying paymentId: resuming updates in place and opens Custom Tab without pushing a duplicate route.
        onOpenPaymentResult = {},
    )
}

@Composable
internal fun PaymentResultContent(
    payment: PaymentRecord?,
    loading: Boolean,
    error: String?,
    onBackToFines: () -> Unit,
    onRefresh: () -> Unit,
    onPaymentUpdated: (PaymentRecord) -> Unit,
    onOpenPaymentResult: (String) -> Unit,
    modifier: Modifier = Modifier,
    onBackToTransactions: () -> Unit = {},
    onBackToPrinting: () -> Unit = {},
) {
    val heading = formatPaymentResultHeading(payment, error)
    val subtitle = if (payment?.localPreview == true) {
        formatPaymentServiceLabel(payment.kind, forSubtitle = true)
    } else {
        payment?.description ?: "STI College Ormoc · Library payments"
    }
    val linkColor = linkInk()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .sizeIn(minHeight = 48.dp)
                    .clip(ShapeXl)
                    .clickable(role = Role.Button, onClick = onBackToTransactions)
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Lucide.ArrowLeft,
                    contentDescription = null,
                    tint = linkColor,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Back to Transactions",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = linkColor,
                )
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PaymentStateIcon(
                    state = payment?.state ?: "Active",
                    large = true,
                )
                Text(
                    text = heading,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }

        if (payment == null && loading) {
            item {
                ElmsLoadingBlock(label = "Checking your saved payment…")
            }
        }

        if (error != null) {
            item {
                ElmsBanner(
                    message = error,
                    tone = ElmsBannerTone.Error,
                )
            }
        }

        if (payment != null) {
            item {
                PaymentSummaryCard(
                    quote = payment,
                    validAmount = true,
                )
            }

            item {
                SectionCard {
                    PaymentDetailRow(
                        label = "Service",
                        value = formatPaymentServiceLabel(payment.kind),
                    )
                    DetailDivider()
                    PaymentDetailRow(
                        label = "Payment method",
                        value = formatPaymentChannelLabel(payment.channelCode).ifBlank { "—" },
                    )
                    DetailDivider()
                    PaymentDetailRow(
                        label = "Started",
                        value = if (!payment.createdAt.isNullOrBlank()) {
                            formatManilaDateTime(payment.createdAt)
                        } else {
                            "Date unavailable"
                        },
                    )
                    DetailDivider()
                    PaymentDetailRow(
                        label = "Payment type",
                        value = "Online payment",
                    )
                    DetailDivider()
                    PaymentDetailRow(
                        label = "Reference",
                        value = payment.paymentId.ifBlank { "—" },
                        monospace = true,
                    )
                }
            }

            item {
                PaymentStatusPanel(
                    payment = payment,
                    showDetails = false,
                    onPaymentUpdated = onPaymentUpdated,
                    onOpenPaymentResult = onOpenPaymentResult,
                )
            }
        }

        item {
            Text(
                text = "Returning from checkout does not confirm payment. Only a verified payment updates this status.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            PortalButton(
                text = paymentResultBackLabel(payment?.kind),
                onClick = if (payment?.kind == PaymentKind.Printing) onBackToPrinting else onBackToFines,
                variant = PortalButtonVariant.Primary,
                leadingIcon = Lucide.ArrowLeft,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        item {
            PaymentTrustNote()
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PaymentDetailRow(
    label: String,
    value: String,
    monospace: Boolean = false,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun DetailDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 10.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
    )
}
