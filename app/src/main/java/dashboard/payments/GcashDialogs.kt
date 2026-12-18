package com.example.stismartlib.ui.dashboard.payments

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.Hash
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Smartphone
import com.composables.icons.lucide.Upload
import com.example.stismartlib.data.StatusTone
import com.example.stismartlib.data.extractGcashReference
import com.example.stismartlib.data.formatCentavos
import com.example.stismartlib.data.formatGcashReference
import com.example.stismartlib.data.isValidGcashReference
import com.example.stismartlib.data.isValidMockPin
import com.example.stismartlib.data.isValidPhMobile
import com.example.stismartlib.data.maskPhMobile
import com.example.stismartlib.data.models.GcashOptions
import com.example.stismartlib.data.models.GcashReferenceCheck
import com.example.stismartlib.data.models.GcashSubmission
import com.example.stismartlib.data.models.MockGcashCheckout
import com.example.stismartlib.data.normalizePhMobile
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.data.validateGcashReceiptImage
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.PortalField
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.files.shareImagePng
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/** Practice GCash checkout dialog matching web `MockGcashCheckoutCard`. PIN stays in memory only and clears immediately. */
@Composable
fun MockGcashCheckoutDialog(
    options: GcashOptions,
    onDismiss: () -> Unit,
    onCompleted: () -> Unit,
) {
    val repository = rememberLibraryRepository()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val requestKey = rememberSaveable(options.kind.apiValue, options.targetId) { UUID.randomUUID().toString() }

    var stage by rememberSaveable(options.kind.apiValue, options.targetId) {
        mutableIntStateOf(if (options.pendingMockCheckout != null) 4 else 1)
    }
    var mobileNumber by rememberSaveable(options.kind.apiValue, options.targetId) { mutableStateOf("") }
    // PIN is never rememberSaveable so it never enters saved instance state.
    var pin by remember { mutableStateOf("") }
    var checkout by remember { mutableStateOf(options.pendingMockCheckout) }
    var busy by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val mobileValid = isValidPhMobile(mobileNumber)
    val pinValid = isValidMockPin(pin)

    AlertDialog(
        onDismissRequest = {
            if (!busy && !downloading) {
                pin = ""
                onDismiss()
            }
        },
        title = { Text("GCash practice checkout") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ElmsBanner(
                    tone = ElmsBannerTone.Info,
                    title = "MOCK GCASH — PRACTICE ONLY",
                    message = "Use a demo number and 4-digit demo PIN. Never enter your real GCash MPIN.",
                )
                Text(options.receiver.accountName, fontWeight = FontWeight.Bold)
                Text("${options.description} · ${formatCentavos(options.remainingCentavos)} (₱0.00 fee)", fontSize = 14.sp)
                error?.let { ElmsBanner(message = it, tone = ElmsBannerTone.Error) }

                when (stage) {
                    1 -> {
                        PortalField(
                            label = "GCash mobile number",
                            value = mobileNumber,
                            onValueChange = {
                                mobileNumber = normalizePhMobile(it)
                                error = null
                            },
                            placeholder = "09171236315",
                            leadingIcon = Lucide.Smartphone,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                        Text(
                            "${mobileNumber.length}/11 digits · starts with 09",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                        )
                    }
                    2 -> {
                        Text("Account: ${maskPhMobile(mobileNumber)}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        PortalField(
                            label = "4-digit demo MPIN",
                            value = pin,
                            onValueChange = {
                                pin = it.filter(Char::isDigit).take(4)
                                error = null
                            },
                            placeholder = "••••",
                            leadingIcon = Lucide.Lock,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        )
                    }
                    else -> {
                        val current = checkout
                        if (current != null) {
                            StatusBadge(
                                if (current.status.equals("Settled", ignoreCase = true)) "Verified & recorded" else "Receipt ready",
                                StatusTone.Success,
                            )
                            Text("Ref. No.: ${formatGcashReference(current.gcashReference)}", fontWeight = FontWeight.Bold)
                            Text("Amount: ${formatCentavos(current.amountCentavos)}", fontSize = 14.sp)
                            Text("Sender: ${current.senderMaskedMobile}", fontSize = 13.sp)
                            PortalButton(
                                text = if (downloading) "Preparing PNG…" else "Download receipt (PNG)",
                                onClick = {
                                    if (downloading) return@PortalButton
                                    downloading = true
                                    error = null
                                    scope.launch {
                                        try {
                                            val bytes = repository.loadMockGcashReceiptPng(current.checkoutId, download = true)
                                            val safeRef = current.gcashReference.ifBlank { current.checkoutId.take(8) }
                                            shareImagePng(
                                                context = context,
                                                bytes = bytes,
                                                fileName = "gcash-receipt-$safeRef.png",
                                                chooserTitle = "Share GCash receipt",
                                            )
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (e: Exception) {
                                            error = userFacingMessage(e, "Could not download the GCash receipt image.")
                                        } finally {
                                            downloading = false
                                        }
                                    }
                                },
                                variant = PortalButtonVariant.Primary,
                                enabled = !busy && !downloading,
                                loading = downloading,
                                leadingIcon = Lucide.Download,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (stage) {
                1 -> TextButton(
                    enabled = mobileValid && !busy,
                    colors = ButtonDefaults.textButtonColors(contentColor = linkInk()),
                    onClick = { stage = 2 },
                ) { Text("Continue") }
                2 -> TextButton(
                    enabled = pinValid && !busy,
                    colors = ButtonDefaults.textButtonColors(contentColor = linkInk()),
                    onClick = {
                        if (busy || !mobileValid || !pinValid) return@TextButton
                        val submittedPin = pin
                        pin = ""
                        busy = true
                        error = null
                        scope.launch {
                            try {
                                val created = repository.mockGcashPay(
                                    kind = options.kind,
                                    targetId = options.targetId,
                                    mobileNumber = mobileNumber,
                                    pin = submittedPin,
                                    requestKey = requestKey,
                                )
                                checkout = created
                                stage = 4
                                onCompleted()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                error = userFacingMessage(e, "Your GCash payment could not be completed. Please try again.")
                            } finally {
                                busy = false
                            }
                        }
                    },
                ) { Text(if (busy) "Processing…" else "Pay ${formatCentavos(options.remainingCentavos)}") }
                else -> TextButton(
                    enabled = !busy && !downloading,
                    colors = ButtonDefaults.textButtonColors(contentColor = linkInk()),
                    onClick = onDismiss,
                ) { Text("Done") }
            }
        },
        dismissButton = {
            if (stage == 2) {
                TextButton(
                    enabled = !busy,
                    colors = ButtonDefaults.textButtonColors(contentColor = linkInk()),
                    onClick = {
                        pin = ""
                        stage = 1
                    },
                ) { Text("Back") }
            } else if (stage == 1) {
                TextButton(
                    enabled = !busy,
                    colors = ButtonDefaults.textButtonColors(contentColor = linkInk()),
                    onClick = {
                        pin = ""
                        onDismiss()
                    },
                ) { Text("Cancel") }
            }
        },
    )
}

/** Upload a GCash receipt screenshot + 13-digit reference matching web `UploadPaymentReceiptDialog`. */
@Composable
fun UploadGcashReceiptDialog(
    options: GcashOptions,
    onDismiss: () -> Unit,
    onSubmitted: () -> Unit,
) {
    val repository = rememberLibraryRepository()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val requestKey = rememberSaveable(options.kind.apiValue, options.targetId) { UUID.randomUUID().toString() }

    val pendingRef = options.pendingMockCheckout?.gcashReference.orEmpty()
    var gcashReference by rememberSaveable(options.kind.apiValue, options.targetId) { mutableStateOf(pendingRef) }
    var fileName by remember { mutableStateOf<String?>(null) }
    var fileMime by remember { mutableStateOf<String?>(null) }
    var fileBytes by remember { mutableStateOf<ByteArray?>(null) }
    var fileError by remember { mutableStateOf<String?>(null) }
    var refCheck by remember { mutableStateOf<GcashReferenceCheck?>(null) }
    var checkingRef by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        fileError = null
        submitError = null
        val picked = readPickedReceipt(context, uri)
        if (picked == null) {
            fileError = "Could not read the selected image."
            fileName = null
            fileMime = null
            fileBytes = null
            return@rememberLauncherForActivityResult
        }
        val validationError = validateGcashReceiptImage(picked.mimeType, picked.bytes.size)
        if (validationError != null) {
            fileError = validationError
            fileName = null
            fileMime = null
            fileBytes = null
            return@rememberLauncherForActivityResult
        }
        fileName = picked.name
        fileMime = picked.mimeType
        fileBytes = picked.bytes
        if (gcashReference.isEmpty()) {
            val fromName = extractGcashReference(picked.name)
            if (isValidGcashReference(fromName)) gcashReference = fromName
        }
    }

    LaunchedEffect(gcashReference) {
        if (!isValidGcashReference(gcashReference) || !repository.session.isAuthenticated) {
            refCheck = null
            checkingRef = false
            return@LaunchedEffect
        }
        if (pendingRef.isNotEmpty() && gcashReference == pendingRef) {
            refCheck = GcashReferenceCheck(true, gcashReference, true, "Available", "Reference detected from receipt.")
            checkingRef = false
            return@LaunchedEffect
        }
        checkingRef = true
        delay(250L)
        try {
            refCheck = repository.checkGcashReference(gcashReference)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            refCheck = null
        } finally {
            checkingRef = false
        }
    }

    val duplicateBlocked = refCheck != null && refCheck?.available == false
    val canSubmit = !submitting &&
        !checkingRef &&
        !duplicateBlocked &&
        fileBytes != null &&
        fileMime != null &&
        fileError == null &&
        isValidGcashReference(gcashReference)

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { Text("Upload payment receipt") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("${options.description} · ${formatCentavos(options.remainingCentavos)}", fontWeight = FontWeight.SemiBold)
                options.receiver.mobileNumber?.let { mobile ->
                    Text(
                        "Library GCash: ${options.receiver.accountName} ($mobile)",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                    )
                }
                submitError?.let { ElmsBanner(message = it, tone = ElmsBannerTone.Error) }

                PortalButton(
                    text = if (fileName != null) "Change receipt image" else "Choose receipt image (PNG/JPEG)",
                    onClick = { picker.launch(arrayOf("image/png", "image/jpeg")) },
                    variant = PortalButtonVariant.Secondary,
                    enabled = !submitting,
                    leadingIcon = Lucide.Upload,
                    modifier = Modifier.fillMaxWidth(),
                )
                fileName?.let { name ->
                    val kb = ((fileBytes?.size ?: 0) + 1023) / 1024
                    Text("Selected: $name (${kb} KB)", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                fileError?.let { ElmsBanner(message = it, tone = ElmsBannerTone.Error) }

                PortalField(
                    label = "13-digit GCash reference number",
                    value = gcashReference,
                    onValueChange = {
                        gcashReference = extractGcashReference(it)
                        submitError = null
                    },
                    placeholder = "0012 345 678901",
                    leadingIcon = Lucide.Hash,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Text(
                    "${gcashReference.length}/13 digits · ${formatGcashReference(gcashReference)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
                when {
                    checkingRef -> Text("Checking reference number…", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    duplicateBlocked -> ElmsBanner(message = refCheck?.message ?: "This GCash reference is already used.", tone = ElmsBannerTone.Error)
                    refCheck?.available == true -> Text(refCheck?.message ?: "Reference is available.", fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSubmit,
                colors = ButtonDefaults.textButtonColors(contentColor = linkInk()),
                onClick = {
                    val bytes = fileBytes ?: return@TextButton
                    val mime = fileMime ?: return@TextButton
                    if (!canSubmit) return@TextButton
                    submitting = true
                    submitError = null
                    scope.launch {
                        try {
                            val pending = options.pendingMockCheckout
                            if (pending != null && pending.gcashReference == gcashReference) {
                                repository.sendMockGcashToAdmin(pending.checkoutId, options.kind, options.targetId)
                            } else {
                                repository.submitGcashReceipt(
                                    kind = options.kind,
                                    targetId = options.targetId,
                                    gcashReference = gcashReference,
                                    requestKey = requestKey,
                                    fileName = fileName.orEmpty(),
                                    mimeType = mime,
                                    bytes = bytes,
                                )
                            }
                            onSubmitted()
                            onDismiss()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (e: Exception) {
                            submitError = userFacingMessage(e, "Your receipt could not be uploaded. Please try again.")
                        } finally {
                            submitting = false
                        }
                    }
                },
            ) { Text(if (submitting) "Uploading…" else "Upload receipt") }
        },
        dismissButton = {
            TextButton(
                enabled = !submitting,
                colors = ButtonDefaults.textButtonColors(contentColor = linkInk()),
                onClick = onDismiss,
            ) { Text("Cancel") }
        },
    )
}

/** Shows the borrower's pending/reviewed GCash submission status and lets them cancel a Pending submission. */
@Composable
fun GcashSubmissionStatusDialog(
    submission: GcashSubmission,
    onDismiss: () -> Unit,
    onUpdated: () -> Unit,
) {
    val repository = rememberLibraryRepository()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("GCash submission status") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusBadge(
                    when (submission.reviewStatus) {
                        "Pending" -> "GCash awaiting review"
                        "Verified" -> "Verified & recorded"
                        "Rejected" -> "Returned for correction"
                        else -> submission.reviewStatus
                    },
                    when (submission.reviewStatus) {
                        "Verified" -> StatusTone.Success
                        "Rejected" -> StatusTone.Error
                        "Pending" -> StatusTone.Warning
                        else -> StatusTone.Neutral
                    },
                )
                Text("Ref. No.: ${formatGcashReference(submission.gcashReference)}", fontWeight = FontWeight.Bold)
                Text("Amount: ${formatCentavos(submission.amountCentavos)}", fontSize = 14.sp)
                submission.reviewNote?.let { note ->
                    Spacer(Modifier.height(4.dp))
                    Text("Staff note: $note", fontSize = 13.sp)
                }
                error?.let { ElmsBanner(message = it, tone = ElmsBannerTone.Error) }
            }
        },
        confirmButton = {
            if (submission.reviewStatus.equals("Pending", ignoreCase = true)) {
                TextButton(
                    enabled = !busy,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        if (busy) return@TextButton
                        busy = true
                        error = null
                        scope.launch {
                            try {
                                repository.cancelGcashSubmission(
                                    submissionId = submission.submissionId,
                                    kind = submission.kind,
                                    targetId = submission.targetId.takeIf { it > 0 },
                                )
                                onUpdated()
                                onDismiss()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                error = userFacingMessage(e, "Could not cancel this GCash submission.")
                            } finally {
                                busy = false
                            }
                        }
                    },
                ) { Text(if (busy) "Cancelling…" else "Cancel submission") }
            } else {
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(contentColor = linkInk()),
                ) { Text("Close") }
            }
        },
        dismissButton = {
            if (submission.reviewStatus.equals("Pending", ignoreCase = true)) {
                TextButton(
                    enabled = !busy,
                    colors = ButtonDefaults.textButtonColors(contentColor = linkInk()),
                    onClick = onDismiss,
                ) { Text("Close") }
            }
        },
    )
}

private data class PickedReceipt(val name: String, val mimeType: String, val bytes: ByteArray)

private fun readPickedReceipt(context: Context, uri: Uri): PickedReceipt? = runCatching {
    val resolver = context.contentResolver
    val mime = resolver.getType(uri) ?: "application/octet-stream"
    var name = "receipt.png"
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { name = it }
        }
    }
    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    PickedReceipt(name, mime, bytes)
}.getOrNull()
