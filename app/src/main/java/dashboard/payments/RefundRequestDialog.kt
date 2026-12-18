package com.example.stismartlib.ui.dashboard.payments

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.CircleCheck
import com.composables.icons.lucide.CircleDollarSign
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import com.example.stismartlib.data.REFUND_EXPLANATION_HINT
import com.example.stismartlib.data.REFUND_NOT_ALLOWED_FALLBACK
import com.example.stismartlib.data.REFUND_REASONS
import com.example.stismartlib.data.canReviewRefund
import com.example.stismartlib.data.formatCentavos
import com.example.stismartlib.data.formatQuoteAmountParam
import com.example.stismartlib.data.models.PaymentRecord
import com.example.stismartlib.data.models.RefundOptions
import com.example.stismartlib.data.models.RefundQuote
import com.example.stismartlib.data.models.RefundRequest
import com.example.stismartlib.data.refundAmountError
import com.example.stismartlib.data.refundAmountParam
import com.example.stismartlib.data.refundMinimumNote
import com.example.stismartlib.data.refundPaymentSubtitle
import com.example.stismartlib.data.refundReasonLabel
import com.example.stismartlib.data.refundRequestPayloadFingerprint
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.data.resolveRefundRequestKey
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.PortalField
import com.example.stismartlib.ui.components.SectionCard
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.feedback.sanitizeApiMessage
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.theme.webPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

private const val STEP_FORM = 0
private const val STEP_REVIEW = 1
private const val STEP_SAVED = 2
private const val EXPLANATION_MAX = 500
private const val OPTIONS_FALLBACK = "Refund options could not load."
private const val SUBMIT_FALLBACK = "The request could not be saved. Please try again."

/**
 * The web's two-step Request refund dialog. One [busy] flag locks every request the dialog sends, and
 * `requestKey` is bound to the submitted payload so identical retries return the saved request (D-09) while
 * an edited payload mints a fresh key instead of colliding with the prior attempt.
 * The preview parameters only seed state for `@Preview`; production callers never pass them.
 */
@Composable
fun RefundRequestDialog(
    payment: PaymentRecord,
    description: String?,
    onDismiss: () -> Unit,
    previewOptions: RefundOptions? = null,
    previewQuote: RefundQuote? = null,
    previewSaved: RefundRequest? = null,
) {
    val repository = rememberLibraryRepository()
    val scope = rememberCoroutineScope()
    val id = payment.paymentId
    var requestKey by rememberSaveable(id) { mutableStateOf(UUID.randomUUID().toString()) }
    var keyedPayload by rememberSaveable(id) { mutableStateOf<String?>(null) }
    var full by rememberSaveable(id) { mutableStateOf(true) }
    var partAmount by rememberSaveable(id) { mutableStateOf("") }
    var reasonCode by rememberSaveable(id) { mutableStateOf(if (previewQuote != null) REFUND_REASONS[1].first else "") }
    var explanation by rememberSaveable(id) { mutableStateOf("") }
    var step by rememberSaveable(id) {
        mutableIntStateOf(if (previewSaved != null) STEP_SAVED else if (previewQuote != null) STEP_REVIEW else STEP_FORM)
    }
    var options by remember { mutableStateOf(previewOptions) }
    var quote by remember { mutableStateOf(previewQuote) }
    var saved by remember { mutableStateOf(previewSaved) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // The single-flight lock: a request is ignored while another runs; busy always clears in finally.
    fun runLocked(fallback: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                error = userFacingMessage(e, fallback)
            } finally {
                busy = false
            }
        }
    }

    fun loadOptions() = runLocked(OPTIONS_FALLBACK) { options = repository.loadRefundOptions(id) }

    LaunchedEffect(id) { if (options == null) loadOptions() }

    val loaded = options
    val amountParam = loaded?.let { refundAmountParam(full, partAmount, it.refundableCentavos) }
    val shown = when {
        step == STEP_SAVED && saved != null -> STEP_SAVED
        step == STEP_REVIEW && quote != null -> STEP_REVIEW
        else -> STEP_FORM
    }
    val dismiss = { if (!busy) onDismiss() }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !busy,
            dismissOnClickOutside = !busy,
        ),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DialogHeader(refundPaymentSubtitle(description, id), busy, dismiss)
                when (shown) {
                    STEP_SAVED -> saved?.let { SavedStep(it, dismiss) }
                    STEP_REVIEW -> quote?.let { priced ->
                        ReviewStep(
                            quote = priced,
                            reasonCode = reasonCode,
                            busy = busy,
                            onEdit = { step = STEP_FORM },
                            onSubmit = {
                                runLocked(SUBMIT_FALLBACK) {
                                    val payload = refundRequestPayloadFingerprint(
                                        paymentId = id,
                                        principalCentavos = priced.principalCentavos,
                                        expectedTotalCentavos = priced.totalCentavos,
                                        reasonCode = reasonCode,
                                        explanation = explanation,
                                    )
                                    val (submitKey, boundPayload) = resolveRefundRequestKey(
                                        currentKey = requestKey,
                                        keyedPayload = keyedPayload,
                                        payloadFingerprint = payload,
                                        mintKey = { UUID.randomUUID().toString() },
                                    )
                                    requestKey = submitKey
                                    keyedPayload = boundPayload
                                    val result = repository.createRefundRequest(
                                        id, formatQuoteAmountParam(priced.principalCentavos), reasonCode,
                                        explanation, submitKey, priced.totalCentavos,
                                    )
                                    if (result == null) {
                                        error = SUBMIT_FALLBACK
                                    } else {
                                        saved = result
                                        step = STEP_SAVED
                                    }
                                }
                            },
                        )
                    }
                    else -> FormStep(
                        options = loaded,
                        full = full,
                        partAmount = partAmount,
                        reasonCode = reasonCode,
                        explanation = explanation,
                        busy = busy,
                        canReview = loaded != null &&
                            canReviewRefund(loaded.allowed, reasonCode, explanation, amountParam) && !busy,
                        onFull = { full = it },
                        onPartAmount = { partAmount = it },
                        onReason = { reasonCode = it },
                        onExplanation = { explanation = it.take(EXPLANATION_MAX) },
                        onRetry = ::loadOptions,
                        onReview = {
                            val amount = amountParam
                            if (amount != null) {
                                runLocked(OPTIONS_FALLBACK) {
                                    val latest = repository.loadRefundOptions(id, amount)
                                    val priced = latest.quote
                                    when {
                                        !latest.allowed -> error = sanitizeApiMessage(latest.reason) ?: REFUND_NOT_ALLOWED_FALLBACK
                                        priced == null -> error = OPTIONS_FALLBACK
                                        else -> {
                                            quote = priced
                                            step = STEP_REVIEW
                                        }
                                    }
                                }
                            }
                        },
                    )
                }
                error?.let { ElmsBanner(message = it, tone = ElmsBannerTone.Error) }
            }
        }
    }
}

@Composable
private fun DialogHeader(subtitle: String, busy: Boolean, onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Request refund",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onClose, enabled = !busy) {
            Icon(Lucide.X, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FormStep(
    options: RefundOptions?,
    full: Boolean,
    partAmount: String,
    reasonCode: String,
    explanation: String,
    busy: Boolean,
    canReview: Boolean,
    onFull: (Boolean) -> Unit,
    onPartAmount: (String) -> Unit,
    onReason: (String) -> Unit,
    onExplanation: (String) -> Unit,
    onRetry: () -> Unit,
    onReview: () -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    if (options == null) {
        if (busy) {
            Text("Loading refund options…", color = muted, style = MaterialTheme.typography.bodyMedium)
        } else {
            PortalButton(
                text = "Retry refund options",
                onClick = onRetry,
                variant = PortalButtonVariant.Secondary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        return
    }
    if (!options.allowed) {
        SectionCard { Text(sanitizeApiMessage(options.reason) ?: REFUND_NOT_ALLOWED_FALLBACK, color = MaterialTheme.colorScheme.onSurface) }
        return
    }
    SectionCard {
        Text("Payment available to refund", color = muted, style = MaterialTheme.typography.bodySmall)
        Text(
            formatCentavos(options.refundableCentavos),
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    SectionCard {
        Text("Amount to request", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        ChoiceRow("Full remaining payment", full, !busy) { onFull(true) }
        ChoiceRow("Part of the payment", !full, !busy) { onFull(false) }
        if (!full) {
            Spacer(modifier = Modifier.height(8.dp))
            PortalField(
                label = "Amount in pesos",
                value = partAmount,
                onValueChange = onPartAmount,
                placeholder = "0.00",
                leadingIcon = Lucide.CircleDollarSign,
                error = if (partAmount.isNotBlank() && refundAmountParam(false, partAmount, options.refundableCentavos) == null) {
                    refundAmountError(options.refundableCentavos)
                } else {
                    null
                },
                readOnly = busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        }
    }
    ReasonPicker(reasonCode, !busy, onReason)
    Column {
        PortalField(
            label = "Explain your request",
            value = explanation,
            onValueChange = onExplanation,
            placeholder = "Tell the librarian what happened",
            leadingIcon = Lucide.FileText,
            readOnly = busy,
            singleLine = false,
            minLines = 3,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(refundMinimumNote(explanation) + REFUND_EXPLANATION_HINT, color = muted, style = MaterialTheme.typography.bodySmall)
    }
    PortalButton(
        text = if (busy) "Checking…" else "Review request",
        onClick = onReview,
        variant = PortalButtonVariant.Primary,
        enabled = canReview,
        loading = busy,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ReviewStep(quote: RefundQuote, reasonCode: String, busy: Boolean, onEdit: () -> Unit, onSubmit: () -> Unit) {
    Text(
        "Review your request",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
    )
    SectionCard {
        AmountLine("Payment amount requested", quote.principalCentavos, bold = false)
        AmountLine("Transaction fee included", quote.feeCentavos, bold = false)
        AmountLine("Total requested", quote.totalCentavos, bold = true)
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Text("Returns through the original GCash payment if approved.", color = muted, style = MaterialTheme.typography.bodyMedium)
    Text(
        "Reason: ${refundReasonLabel(reasonCode).orEmpty()}",
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = FontWeight.SemiBold,
    )
    Text(
        "The librarian checks your request before deciding. Sending this request does not return money automatically.",
        color = muted,
        style = MaterialTheme.typography.bodyMedium,
    )
    PortalButton(
        text = if (busy) "Submitting…" else "Submit refund request",
        onClick = onSubmit,
        variant = PortalButtonVariant.Primary,
        enabled = !busy,
        loading = busy,
        modifier = Modifier.fillMaxWidth(),
    )
    PortalButton(
        text = "Edit request",
        onClick = onEdit,
        variant = PortalButtonVariant.Secondary,
        enabled = !busy,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SavedStep(request: RefundRequest, onDone: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Lucide.CircleCheck, contentDescription = null, modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
            Text(
                "Request submitted",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text("Pending librarian review", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "${request.reference}. No refund has been sent. Your original payment stays applied until a refund is confirmed.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    PortalButton(text = "Done", onClick = onDone, variant = PortalButtonVariant.Primary, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun AmountLine(label: String, centavos: Long, bold: Boolean) {
    val weight = if (bold) FontWeight.Bold else FontWeight.Normal
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = weight, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.size(8.dp))
        Text(formatCentavos(centavos), fontWeight = weight, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .clip(ShapeXl)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Text(label, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun ReasonPicker(selected: String, enabled: Boolean, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val palette = MaterialTheme.webPalette
    val label = refundReasonLabel(selected)
    Column {
        Text("Refund reason", color = palette.headerText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 52.dp)
                    .clip(ShapeXl)
                    .border(1.dp, palette.borderStrong, ShapeXl)
                    .clickable(enabled = enabled, role = Role.DropdownList) { open = true }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    label ?: "Choose a reason",
                    modifier = Modifier.weight(1f),
                    color = if (label == null) palette.mutedText else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
                Icon(Lucide.ChevronDown, contentDescription = null, tint = palette.mutedText, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                REFUND_REASONS.forEach { (code, text) ->
                    DropdownMenuItem(text = { Text(text) }, onClick = { onSelect(code); open = false })
                }
            }
        }
    }
}
