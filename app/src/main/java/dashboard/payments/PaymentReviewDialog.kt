package com.example.stismartlib.ui.dashboard.payments

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.composables.icons.lucide.*
import com.example.stismartlib.data.CheckoutNavigationAction
import com.example.stismartlib.data.formatCentavos
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentMethod
import com.example.stismartlib.data.models.PaymentOptions
import com.example.stismartlib.data.models.PaymentRecord
import com.example.stismartlib.data.parsePartialAmountCentavos
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.data.resolveCheckoutAction
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.PortalField
import com.example.stismartlib.ui.components.SectionCard
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.payments.launchCheckoutTab
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

data class PaymentReviewUiState(
    val kind: PaymentKind,
    val title: String,
    val options: PaymentOptions,
    val payFull: Boolean = true,
    val partialInput: String = "",
    val quote: PaymentRecord? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val showOnsiteDetails: Boolean = false,
    val showLimitsDetails: Boolean = false,
) {
    val allowsPartial: Boolean get() = kind != PaymentKind.LostBook
    val effectivePayFull: Boolean get() = payFull || !allowsPartial
    val trimmedPartial: String get() = partialInput.trim()
    val parsedPartialCentavos: Long?
        get() = if (effectivePayFull) {
            options.balanceCentavos.takeIf { it > 0L }
        } else {
            parsePartialAmountCentavos(trimmedPartial, options.balanceCentavos)
        }
    val validAmount: Boolean get() = parsedPartialCentavos != null
    val partialAmountError: String?
        get() = if (allowsPartial && !payFull && trimmedPartial.isNotEmpty() && parsedPartialCentavos == null) {
            "Enter an amount within your balance, with up to two decimal places."
        } else {
            null
        }
    val isPracticeMode: Boolean
        get() = options.isSample || options.localPreview || options.demoWalletEnabled
    val gcashMethod: PaymentMethod?
        get() = options.methods.firstOrNull { it.channelCode == "GCASH" }
    val canContinue: Boolean
        get() = quote != null && !busy && validAmount
}

@Composable
fun PaymentReviewDialog(
    kind: PaymentKind,
    targetId: Int,
    title: String,
    options: PaymentOptions,
    onDismiss: () -> Unit,
    onCheckoutComplete: (PaymentRecord) -> Unit,
    onOpenPaymentResult: (String) -> Unit,
) {
    val repository = rememberLibraryRepository()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var payFull by rememberSaveable(kind, targetId) { mutableStateOf(true) }
    var partialInput by rememberSaveable(kind, targetId) { mutableStateOf("") }
    var retryNonce by remember { mutableIntStateOf(0) }
    var quote by remember { mutableStateOf<PaymentRecord?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showOnsiteDetails by remember { mutableStateOf(false) }
    var showLimitsDetails by remember { mutableStateOf(false) }

    // Persist one requestKey UUID per quote.paymentId across retries and configuration changes (D-08).
    var savedRequestQuoteId by rememberSaveable(kind, targetId) { mutableStateOf<String?>(null) }
    var savedRequestKey by rememberSaveable(kind, targetId) { mutableStateOf<String?>(null) }

    fun requestKeyFor(quoteId: String): String {
        if (savedRequestQuoteId == quoteId && !savedRequestKey.isNullOrBlank()) {
            return savedRequestKey!!
        }
        val fresh = UUID.randomUUID().toString()
        savedRequestQuoteId = quoteId
        savedRequestKey = fresh
        return fresh
    }

    val uiState = PaymentReviewUiState(
        kind = kind,
        title = title,
        options = options,
        payFull = payFull,
        partialInput = partialInput,
        quote = quote,
        busy = busy,
        error = error,
        showOnsiteDetails = showOnsiteDetails,
        showLimitsDetails = showLimitsDetails,
    )

    LaunchedEffect(kind, targetId, payFull, partialInput, retryNonce) {
        quote = null
        error = null
        val effectiveFull = payFull || kind == PaymentKind.LostBook
        val trimmed = partialInput.trim()
        val parsed = if (effectiveFull) {
            options.balanceCentavos.takeIf { it > 0L }
        } else {
            parsePartialAmountCentavos(trimmed, options.balanceCentavos)
        }
        if (parsed == null) return@LaunchedEffect

        delay(250L)
        try {
            val amountParam = if (effectiveFull) null else trimmed
            quote = repository.quotePayment(kind = kind, targetId = targetId, amount = amountParam)
            error = null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            quote = null
            error = userFacingMessage(e, "Unable to calculate your payment.")
        }
    }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !busy,
            dismissOnClickOutside = !busy,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            PaymentReviewContent(
                state = uiState,
                onDismiss = { if (!busy) onDismiss() },
                onSelectPayFull = { full ->
                    if (!busy) {
                        payFull = full
                    }
                },
                onPartialInputChange = { next ->
                    if (!busy) {
                        partialInput = next
                    }
                },
                onToggleOnsiteDetails = { showOnsiteDetails = !showOnsiteDetails },
                onToggleLimitsDetails = { showLimitsDetails = !showLimitsDetails },
                onRetryQuote = {
                    if (!busy) {
                        retryNonce++
                    }
                },
                onContinue = {
                    val activeQuote = quote
                    if (busy || activeQuote == null || !uiState.validAmount) return@PaymentReviewContent
                    busy = true
                    error = null
                    val key = requestKeyFor(activeQuote.paymentId)
                    scope.launch {
                        try {
                            val payment = repository.checkoutPayment(
                                quoteId = activeQuote.paymentId,
                                requestKey = key,
                            )
                            onCheckoutComplete(payment)
                            when (val action = resolveCheckoutAction(payment)) {
                                is CheckoutNavigationAction.OpenCustomTab -> {
                                    // Check launchError BEFORE closing or navigating so browser-missing errors stay visible (D-03).
                                    val launchError = launchCheckoutTab(context, action.verifiedUrl)
                                    if (launchError != null) {
                                        error = launchError
                                    } else {
                                        onDismiss()
                                        onOpenPaymentResult(action.paymentId)
                                    }
                                }
                                is CheckoutNavigationAction.OpenResultOnly -> {
                                    onDismiss()
                                    onOpenPaymentResult(action.paymentId)
                                }
                                is CheckoutNavigationAction.StayWithError -> {
                                    error = action.message
                                }
                                CheckoutNavigationAction.StayUpdated -> {
                                    error = if (payment.state == "Review") {
                                        "The library needs to check this payment. Please do not pay again until it is resolved."
                                    } else {
                                        "Checkout could not be opened. Review the payment status on your fines page."
                                    }
                                }
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (e: Exception) {
                            error = userFacingMessage(e, "Unable to open secure checkout.")
                        } finally {
                            busy = false
                        }
                    }
                },
            )
        }
    }
}

@Composable
internal fun PaymentReviewContent(
    state: PaymentReviewUiState,
    onDismiss: () -> Unit,
    onSelectPayFull: (Boolean) -> Unit,
    onPartialInputChange: (String) -> Unit,
    onToggleOnsiteDetails: () -> Unit,
    onToggleLimitsDetails: () -> Unit,
    onRetryQuote: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Review payment",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = state.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onDismiss,
                enabled = !state.busy,
            ) {
                Icon(
                    imageVector = Lucide.X,
                    contentDescription = "Close",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (state.isPracticeMode) {
            ElmsBanner(
                tone = ElmsBannerTone.Warning,
                message = "Practice mode — sandbox GCash checkout only. No real money is charged.",
            )
        }

        SectionCard {
            if (state.allowsPartial) {
                Text(
                    text = "How much would you like to pay?",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                AmountChoiceRow(
                    label = "Pay full balance",
                    trailing = formatCentavos(state.options.balanceCentavos),
                    selected = state.payFull,
                    enabled = !state.busy,
                    onClick = { onSelectPayFull(true) },
                )
                AmountChoiceRow(
                    label = "Pay part of the balance",
                    trailing = null,
                    selected = !state.payFull,
                    enabled = !state.busy,
                    onClick = { onSelectPayFull(false) },
                )
                if (!state.payFull) {
                    Spacer(modifier = Modifier.height(8.dp))
                    PortalField(
                        label = "Amount to pay",
                        value = state.partialInput,
                        onValueChange = onPartialInputChange,
                        placeholder = "0.00",
                        leadingIcon = Lucide.CircleDollarSign,
                        error = state.partialAmountError,
                        enabled = !state.busy,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Up to ${formatCentavos(state.options.balanceCentavos)}. Fees are added separately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text(
                    text = "Replacement charge",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Pay the full bill amount. Your total includes the transaction fee shown.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = formatCentavos(state.options.balanceCentavos),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        SectionCard {
            Text(
                text = "Payment method",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Lucide.Wallet,
                    contentDescription = null,
                    tint = linkInk(),
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "GCash",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Pay securely with GCash through Xendit.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            DisclosureBlock(
                label = "Prefer to pay onsite?",
                expanded = state.showOnsiteDetails,
                onToggle = onToggleOnsiteDetails,
                body = "Bring your school ID and pay at the library. No online transaction fee applies. Staff record the payment in Transactions.",
            )
        }

        PaymentSummaryCard(
            quote = state.quote,
            validAmount = state.validAmount,
        )

        state.gcashMethod?.let { method ->
            SectionCard(contentPadding = 12.dp) {
                DisclosureBlock(
                    label = "Payment limits",
                    expanded = state.showLimitsDetails,
                    onToggle = onToggleLimitsDetails,
                    body = "Total including fees: ${formatCentavos(method.minTotalCentavos)} to ${formatCentavos(method.maxTotalCentavos)}.",
                )
            }
        }

        state.error?.let { message ->
            ElmsBanner(
                message = message,
                tone = ElmsBannerTone.Error,
                actionLabel = if (!state.busy) "Try again" else null,
                onAction = if (!state.busy) onRetryQuote else null,
            )
        }

        PaymentTrustNote()

        PortalButton(
            text = if (state.busy) "Opening secure checkout…" else "Continue to Xendit",
            onClick = onContinue,
            variant = PortalButtonVariant.Primary,
            enabled = state.canContinue,
            loading = state.busy,
            leadingIcon = Lucide.ArrowRight,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun AmountChoiceRow(
    label: String,
    trailing: String?,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .clip(ShapeXl)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun DisclosureBlock(
    label: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    body: String,
) {
    val ink = linkInk()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 48.dp)
                .clip(ShapeXl)
                .clickable(role = Role.Button, onClick = onToggle)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = ink,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Lucide.ChevronUp else Lucide.ChevronDown,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(18.dp),
            )
        }
        if (expanded) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
    }
}
