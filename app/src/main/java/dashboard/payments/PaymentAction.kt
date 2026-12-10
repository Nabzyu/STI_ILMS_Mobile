package com.example.stismartlib.ui.dashboard.payments

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.composables.icons.lucide.*
import com.example.stismartlib.data.CheckoutNavigationAction
import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.StatusTone
import com.example.stismartlib.data.balanceAfterPaymentCentavos
import com.example.stismartlib.data.canOpenReviewDialog
import com.example.stismartlib.data.canResumePayment
import com.example.stismartlib.data.canStartNewPayment
import com.example.stismartlib.data.formatCentavos
import com.example.stismartlib.data.formatPaymentStatus
import com.example.stismartlib.data.isClosedPaymentState
import com.example.stismartlib.data.models.GcashCheckoutMode
import com.example.stismartlib.data.models.GcashOptions
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentRecord
import com.example.stismartlib.data.models.PaymentTargetKey
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.data.resolveCheckoutAction
import com.example.stismartlib.data.shouldShowBalanceAfterPayment
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.SectionCard
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.files.sharePdf
import com.example.stismartlib.ui.payments.launchCheckoutTab
import com.example.stismartlib.ui.theme.semanticColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun PaymentStateIcon(
    state: String?,
    large: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    val (icon, tone) = when (state) {
        "Succeeded", "Issued" -> Lucide.Check to semantic.success
        "Review" -> Lucide.CircleAlert to semantic.warning
        "Expired", "Cancelled", "Reversed" -> Lucide.X to semantic.neutral
        else -> Lucide.Clock3 to semantic.info
    }
    val containerSize = if (large) 56.dp else 32.dp
    val iconSize = if (large) 28.dp else 16.dp
    Box(
        modifier = modifier
            .size(containerSize)
            .clip(CircleShape)
            .background(tone.soft)
            .border(1.dp, tone.ring, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tone.icon,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun PaymentTrustNote(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Lucide.ShieldCheck,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = "Payment details handled securely by Xendit",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun PaymentSummaryCard(
    quote: PaymentRecord?,
    validAmount: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ShapeXl)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, ShapeXl)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (quote == null) {
            Text(
                text = if (validAmount) "Calculating your payment…" else "Enter an amount to see your total.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }

        SummaryLine(
            label = if (quote.state == "Succeeded") "Total paid" else "Total to pay",
            value = formatCentavos(quote.totalCentavos),
            emphasized = true,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        SummaryLine(
            label = if (quote.kind == PaymentKind.Printing) "Printing bill" else "Payment amount",
            value = formatCentavos(quote.principalCentavos),
        )
        SummaryLine(
            label = "Transaction fee",
            value = formatCentavos(quote.feeCentavos),
        )
        if (shouldShowBalanceAfterPayment(quote)) {
            SummaryLine(
                label = "Balance after payment",
                value = formatCentavos(balanceAfterPaymentCentavos(quote)),
            )
        }
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    emphasized: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = if (emphasized) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Normal,
            color = if (emphasized) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = if (emphasized) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun OnsitePaymentInfoDialog(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
            OnsitePaymentInfoDialogContent(onDismiss = onDismiss)
        }
    }
}

@Composable
internal fun OnsitePaymentInfoDialogContent(onDismiss: () -> Unit) {
    SectionCard(contentPadding = 20.dp) {
        Text(
            text = "Pay at the library",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Online checkout is not available for this charge. Bring your Student or Employee ID and ask library staff to review the bill.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "No online transaction fee. After staff confirm your payment, the record appears in Transactions.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(20.dp))
        PortalButton(
            text = "Close",
            onClick = onDismiss,
            variant = PortalButtonVariant.Primary,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun PaymentStatusPanel(
    payment: PaymentRecord,
    showDetails: Boolean,
    onPaymentUpdated: (PaymentRecord) -> Unit,
    onOpenPaymentResult: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val repository = rememberLibraryRepository()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busyAction by remember(payment.paymentId) { mutableStateOf<String?>(null) }
    var error by remember(payment.paymentId) { mutableStateOf<String?>(null) }

    val closed = isClosedPaymentState(payment.state)
    val isBusy = busyAction != null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ShapeXl)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .border(1.dp, MaterialTheme.colorScheme.outline, ShapeXl)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PaymentStateIcon(state = payment.state, large = false)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatPaymentStatus(payment),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (payment.totalCentavos > 0L) {
                    Text(
                        text = formatCentavos(payment.totalCentavos),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (payment.state == "Review") {
            ElmsBanner(
                message = "The library needs to check this payment. Please do not pay again until it is resolved.",
                tone = ElmsBannerTone.Warning,
            )
        }
        if (payment.cancellationPending) {
            ElmsBanner(
                message = "Your payment stays reserved until Xendit confirms cancellation. Wait before paying cash.",
                tone = ElmsBannerTone.Warning,
            )
        }
        if (payment.state == "Creating") {
            ElmsBanner(
                message = "Waiting for the payment provider. Please do not start another payment.",
                tone = ElmsBannerTone.Info,
            )
        }
        error?.let { message ->
            ElmsBanner(message = message, tone = ElmsBannerTone.Error)
        }

        // Canonical action order under a single-flight busy lock (D-00, D-04, D-11, PAY-01, PAY-02).
        if (!closed) {
            PortalButton(
                text = if (busyAction == "check") "Checking…" else "Check status",
                onClick = {
                    if (busyAction != null || !repository.session.isAuthenticated) return@PortalButton
                    busyAction = "check"
                    error = null
                    scope.launch {
                        try {
                            val updated = repository.checkOrReadPayment(
                                paymentId = payment.paymentId,
                                allowFallbackRead = false,
                            )
                            onPaymentUpdated(updated)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (e: Exception) {
                            error = userFacingMessage(e, "Unable to check payment status.")
                        } finally {
                            busyAction = null
                        }
                    }
                },
                variant = PortalButtonVariant.Secondary,
                enabled = !isBusy,
                loading = busyAction == "check",
                leadingIcon = Lucide.RefreshCw,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (canResumePayment(payment)) {
            PortalButton(
                text = "Continue payment",
                onClick = {
                    if (busyAction != null || !repository.session.isAuthenticated) return@PortalButton
                    busyAction = "resume"
                    error = null
                    scope.launch {
                        try {
                            val updated = repository.resumePayment(payment.paymentId)
                            onPaymentUpdated(updated)
                            when (val action = resolveCheckoutAction(updated)) {
                                is CheckoutNavigationAction.OpenCustomTab -> {
                                    // Check launchError BEFORE navigating so any browser-missing banner remains visible (D-03).
                                    val launchError = launchCheckoutTab(context, action.verifiedUrl)
                                    if (launchError != null) {
                                        error = launchError
                                    } else {
                                        onOpenPaymentResult(action.paymentId)
                                    }
                                }
                                is CheckoutNavigationAction.OpenResultOnly -> {
                                    onOpenPaymentResult(action.paymentId)
                                }
                                is CheckoutNavigationAction.StayWithError -> {
                                    error = action.message
                                }
                                CheckoutNavigationAction.StayUpdated -> Unit
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (e: Exception) {
                            error = userFacingMessage(e, "Unable to continue this payment.")
                        } finally {
                            busyAction = null
                        }
                    }
                },
                variant = PortalButtonVariant.Primary,
                enabled = !isBusy,
                loading = busyAction == "resume",
                leadingIcon = Lucide.ArrowRight,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (!closed && !payment.refundReview) {
            PortalButton(
                text = "Cancel online payment",
                onClick = {
                    if (busyAction != null || !repository.session.isAuthenticated) return@PortalButton
                    busyAction = "cancel"
                    error = null
                    scope.launch {
                        try {
                            val updated = repository.cancelPayment(payment.paymentId)
                            onPaymentUpdated(updated)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (e: Exception) {
                            error = userFacingMessage(e, "Unable to cancel this online payment.")
                        } finally {
                            busyAction = null
                        }
                    }
                },
                variant = PortalButtonVariant.Ghost,
                enabled = !isBusy,
                loading = busyAction == "cancel",
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (payment.state == "Succeeded" && payment.receiptId != null) {
            PortalButton(
                text = "Download payment record",
                onClick = {
                    if (busyAction != null || !repository.session.isAuthenticated) return@PortalButton
                    busyAction = "download"
                    error = null
                    scope.launch {
                        try {
                            val bytes = repository.loadPaymentRecordPdf(payment)
                            sharePdf(
                                context = context,
                                bytes = bytes,
                                fileName = "payment-record-${payment.receiptId}.pdf",
                                chooserTitle = "Share payment record",
                            )
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (e: Exception) {
                            error = userFacingMessage(e, "Unable to download the payment record.")
                        } finally {
                            busyAction = null
                        }
                    }
                },
                variant = PortalButtonVariant.Primary,
                enabled = !isBusy,
                loading = busyAction == "download",
                leadingIcon = Lucide.Download,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (showDetails) {
            PortalButton(
                text = "View details",
                onClick = { onOpenPaymentResult(payment.paymentId) },
                variant = PortalButtonVariant.Ghost,
                enabled = !isBusy,
                leadingIcon = Lucide.ArrowRight,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun PaymentActionSection(
    kind: PaymentKind,
    targetId: Int,
    title: String,
    allowNew: Boolean,
    onOpenPaymentResult: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val repository = rememberLibraryRepository()
    val scope = rememberCoroutineScope()
    val key = PaymentTargetKey(kind, targetId)
    val gcashState = repository.gcashOptionsByTarget[key]
    val gcashOptions = gcashState?.options
    if (gcashOptions != null) {
        GcashPaymentActionSection(
            options = gcashOptions,
            allowNew = allowNew,
            onRefresh = {
                scope.launch { reloadPaymentOptionsSafely(repository, kind, targetId) }
            },
            modifier = modifier,
        )
        return
    }

    val optionsState = repository.paymentOptionsByTarget[key]
    val options = optionsState?.options
    val activePayment = options?.active
    val closed = activePayment != null && isClosedPaymentState(activePayment.state)
    val canStart = canStartNewPayment(allowNew, options, activePayment)

    var showReview by rememberSaveable(kind, targetId) { mutableStateOf(false) }
    var showOnsite by rememberSaveable(kind, targetId) { mutableStateOf(false) }
    var reloadingOptions by remember(kind, targetId) { mutableStateOf(false) }

    val reloadOptions: () -> Unit = {
        if (!reloadingOptions && repository.session.isAuthenticated) {
            reloadingOptions = true
            scope.launch {
                try {
                    reloadPaymentOptionsSafely(repository, kind, targetId)
                } finally {
                    reloadingOptions = false
                }
            }
        }
    }

    val showPayButton = canStart && (activePayment == null || closed)
    // A failed GCash options call must be visible too, or Pay looks dead with no reason given.
    val optionsError = optionsState?.error ?: gcashState?.error
    val showAnyContent = activePayment != null || showPayButton || closed || optionsError != null
    if (!showAnyContent) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (activePayment != null) {
            PaymentStatusPanel(
                payment = activePayment,
                showDetails = true,
                onPaymentUpdated = {},
                onOpenPaymentResult = onOpenPaymentResult,
            )
        }

        if (showPayButton) {
            PortalButton(
                text = "Pay",
                onClick = {
                    val current = options ?: return@PortalButton
                    if (canOpenReviewDialog(current)) {
                        showReview = true
                    } else {
                        showOnsite = true
                    }
                },
                variant = PortalButtonVariant.Primary,
                enabled = options != null && !reloadingOptions,
                leadingIcon = Lucide.CreditCard,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (closed) {
            PortalButton(
                text = "Review remaining balance",
                onClick = reloadOptions,
                variant = PortalButtonVariant.Ghost,
                enabled = !reloadingOptions,
                loading = reloadingOptions,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        optionsError?.let { message ->
            ElmsBanner(
                message = message,
                tone = ElmsBannerTone.Error,
                actionLabel = if (!reloadingOptions) "Retry payment options" else null,
                onAction = if (!reloadingOptions) reloadOptions else null,
            )
        }
    }

    if (showReview && options != null) {
        PaymentReviewDialog(
            kind = kind,
            targetId = targetId,
            title = title,
            options = options,
            onDismiss = { showReview = false },
            onCheckoutComplete = {},
            onOpenPaymentResult = { paymentId ->
                showReview = false
                onOpenPaymentResult(paymentId)
            },
        )
    }

    if (showOnsite) {
        OnsitePaymentInfoDialog(onDismiss = { showOnsite = false })
    }
}

@Composable
private fun GcashPaymentActionSection(
    options: GcashOptions,
    allowNew: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showMockCheckout by rememberSaveable(options.kind.apiValue, options.targetId) { mutableStateOf(false) }
    var showUploadReceipt by rememberSaveable(options.kind.apiValue, options.targetId) { mutableStateOf(false) }
    var showSubmissionStatus by rememberSaveable(options.kind.apiValue, options.targetId) { mutableStateOf(false) }

    val activeSub = options.activeSubmission
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when {
            activeSub?.reviewStatus.equals("Pending", ignoreCase = true) -> {
                StatusBadge("GCash awaiting review", StatusTone.Warning)
                PortalButton(
                    text = "View GCash status",
                    onClick = { showSubmissionStatus = true },
                    variant = PortalButtonVariant.Secondary,
                    leadingIcon = Lucide.ArrowRight,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            activeSub?.reviewStatus.equals("Rejected", ignoreCase = true) && allowNew && options.paymentAllowed -> {
                StatusBadge("GCash returned", StatusTone.Error)
                PortalButton(
                    text = "Resubmit GCash payment",
                    onClick = {
                        if (options.checkoutMode == GcashCheckoutMode.ManualReceipt) showUploadReceipt = true
                        else showMockCheckout = true
                    },
                    variant = PortalButtonVariant.Primary,
                    leadingIcon = Lucide.RotateCcw,
                    modifier = Modifier.fillMaxWidth(),
                )
                PortalButton(
                    text = "Upload receipt",
                    onClick = { showUploadReceipt = true },
                    variant = PortalButtonVariant.Secondary,
                    leadingIcon = Lucide.Upload,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            options.remainingCentavos <= 0L -> Unit
            !options.paymentAllowed || !allowNew -> {
                Text(
                    text = "N/A — ${options.blockedReason ?: "Not eligible for payment yet."}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> {
                PortalButton(
                    text = "Pay with GCash",
                    onClick = {
                        if (options.checkoutMode == GcashCheckoutMode.ManualReceipt) showUploadReceipt = true
                        else showMockCheckout = true
                    },
                    variant = PortalButtonVariant.Primary,
                    leadingIcon = Lucide.Wallet,
                    modifier = Modifier.fillMaxWidth(),
                )
                PortalButton(
                    text = "Upload receipt",
                    onClick = { showUploadReceipt = true },
                    variant = PortalButtonVariant.Secondary,
                    leadingIcon = Lucide.Upload,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Or pay in cash at the library counter (₱0.00 fee)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showMockCheckout) {
        MockGcashCheckoutDialog(
            options = options,
            onDismiss = { showMockCheckout = false },
            onCompleted = onRefresh,
        )
    }
    if (showUploadReceipt) {
        UploadGcashReceiptDialog(
            options = options,
            onDismiss = { showUploadReceipt = false },
            onSubmitted = onRefresh,
        )
    }
    if (showSubmissionStatus && activeSub != null) {
        GcashSubmissionStatusDialog(
            submission = activeSub,
            onDismiss = { showSubmissionStatus = false },
            onUpdated = onRefresh,
        )
    }
}

internal suspend fun reloadPaymentOptionsSafely(
    repository: LibraryRepository,
    kind: PaymentKind,
    targetId: Int,
) {
    if (!repository.session.isAuthenticated) return
    val loadedGcash = try {
        repository.loadGcashOptions(kind, targetId)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (e: ApiException) {
        if (e.httpStatus != 404) return
        null
    } catch (_: Exception) {
        null
    }
    if (loadedGcash != null) return
    try {
        repository.loadPaymentOptions(kind, targetId)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // loadPaymentOptions records the user-facing error in paymentOptionsByTarget.
    }
}
