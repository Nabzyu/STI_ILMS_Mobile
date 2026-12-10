package com.example.stismartlib.ui.dashboard.printing

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.CircleCheck
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Printer
import com.composables.icons.lucide.Upload
import com.example.stismartlib.data.models.PrintPaperOption
import com.example.stismartlib.data.models.PrintQuote
import com.example.stismartlib.data.models.PrintRequest
import com.example.stismartlib.data.models.PrintStatus
import com.example.stismartlib.data.MAX_PRINT_COPIES
import com.example.stismartlib.data.PRINT_REVIEW_NOTE
import com.example.stismartlib.data.PRINT_REVIEW_REQUIRED
import com.example.stismartlib.data.printDueAmount
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.format.formatPeso
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.PageHeader
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.PortalField
import com.example.stismartlib.ui.components.SectionCard
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.feedback.userFacingMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val QUOTE_DEBOUNCE_MS = 250L

internal fun printCopiesError(copies: String): String? =
    if (copies.isBlank() || copies.toIntOrNull() in 1..MAX_PRINT_COPIES) null
    else "Enter a whole number from 1 to 100 copies."
internal val PRINT_TYPES = listOf("Monochrome", "Colored")
private const val PAY_GCASH_LABEL = "Pay with GCash"
private const val PAY_CASH_LABEL = "Pay at library counter (cash)"
private val PRINT_PAYMENT_CHOICES = listOf(PAY_GCASH_LABEL, PAY_CASH_LABEL)
private const val DEFAULT_PAPER_SIZE = "A4"

private fun peso(amount: Double) = "₱${"%.2f".format(amount)}"

@Composable
fun PrintingServiceScreen(onViewHistory: () -> Unit) {
    val context = LocalContext.current
    val repository = rememberLibraryRepository()
    val scope = rememberCoroutineScope()
    val printHistory = repository.printHistory

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedName by remember { mutableStateOf<String?>(null) }
    var selectedMime by remember { mutableStateOf("application/pdf") }
    var selectedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var copies by remember { mutableStateOf("1") }
    var printType by remember { mutableStateOf(PRINT_TYPES.first()) }
    var paperSize by remember { mutableStateOf(DEFAULT_PAPER_SIZE) }
    var paymentChoice by remember { mutableStateOf(PAY_GCASH_LABEL) }
    var notes by remember { mutableStateOf("") }
    var quote by remember { mutableStateOf<PrintQuote?>(null) }
    // The server's analysis of the chosen file, keyed by paper size, so re-quotes skip the upload.
    var cachedAnalysis by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pricingError by remember { mutableStateOf<String?>(null) }
    val paperOptions = repository.printPaperOptions
    val paperAvailable = paperOptions.any { it.paperSize == paperSize }
    var quoting by remember { mutableStateOf(false) }
    var quoteError by remember { mutableStateOf<String?>(null) }
    var quoteAttempt by remember { mutableIntStateOf(0) }
    var formError by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        selectedUri = uri
        selectedName = queryDisplayName(context.contentResolver, uri) ?: "document.pdf"
        selectedMime = context.contentResolver.getType(uri) ?: "application/pdf"
        selectedBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        quote = null
        quoteError = null
        cachedAnalysis = null
        successMessage = null
    }

    LaunchedEffect(Unit) {
        runCatching { repository.loadPrintServiceStatus() }
        pricingError = runCatching { repository.loadPrintPricing() }.exceptionOrNull()
            ?.let { userFacingMessage(it, "Paper sizes and prices could not be loaded.") }
        runCatching { repository.loadPrintHistory() }
    }

    LaunchedEffect(paperOptions.toList()) {
        if (paperOptions.isNotEmpty() && paperOptions.none { it.paperSize == paperSize }) {
            paperSize = paperOptions.firstOrNull { it.paperSize == DEFAULT_PAPER_SIZE }?.paperSize
                ?: paperOptions.first().paperSize
        }
    }

    LaunchedEffect(selectedBytes, copies, printType, paperSize, paperAvailable, repository.printServiceAccepting, quoteAttempt) {
        val bytes = selectedBytes
        val name = selectedName
        quote = null
        quoteError = null
        if (bytes == null || name.isNullOrBlank() || !repository.printServiceAccepting || !paperAvailable) {
            return@LaunchedEffect
        }
        val copyCount = copies.toIntOrNull()
        if (copyCount == null || copyCount !in 1..MAX_PRINT_COPIES) return@LaunchedEffect
        delay(QUOTE_DEBOUNCE_MS)
        quoting = true
        try {
            val paper = paperSize
            val fresh = repository.quotePrint(
                fileBytes = bytes,
                fileName = name,
                mimeType = selectedMime,
                copies = copyCount,
                printType = printType,
                paperSize = paper,
                cachedAnalysisId = cachedAnalysis?.takeIf { it.first == paper }?.second,
            )
            if (fresh.analysisId.isNotBlank()) cachedAnalysis = paper to fresh.analysisId
            quote = fresh
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            // A changed input restarts this effect; the cancelled run must not leave an error behind.
            throw cancelled
        } catch (error: Exception) {
            if ((error as? ApiException)?.code == PRINT_REVIEW_REQUIRED) cachedAnalysis = null
            quoteError = userFacingMessage(error, "Unable to read the document.")
        } finally {
            quoting = false
        }
    }

    val accepting = repository.printServiceAccepting
    val canSubmit = accepting &&
        selectedBytes != null &&
        quote != null &&
        !quoting &&
        !repository.isPrintSubmitting

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PageHeader(
                eyebrow = "Online service",
                title = "Printing service request",
                description = "Upload a PDF or DOCX for automatic page pricing.",
            )
        }
        if (!accepting) {
            item {
                ElmsBanner(
                    message = repository.printUnavailableReason
                        ?.takeIf { it.isNotBlank() }
                        ?: "The printing service is not accepting requests right now.",
                    tone = ElmsBannerTone.Info,
                )
            }
        }
        (formError ?: pricingError)?.let { message ->
            item { ElmsBanner(message = message, tone = ElmsBannerTone.Error) }
        }
        repository.printActionError?.let { message ->
            item { ElmsBanner(message = message, tone = ElmsBannerTone.Error) }
        }
        successMessage?.let { message ->
            item {
                SectionCard {
                    Row {
                        androidx.compose.material3.Icon(
                            Lucide.CircleCheck,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                        Column(modifier = Modifier.padding(start = 8.dp)) {
                            Text(
                                "Request submitted",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                message,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            }
        }
        item {
            SectionCard {
                Text(
                    "New print request",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
                Spacer(modifier = Modifier.height(12.dp))
                PortalButton(
                    text = selectedName ?: "Choose PDF or DOCX",
                    leadingIcon = Lucide.Upload,
                    variant = PortalButtonVariant.Secondary,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val mimeTypes = if (repository.printDocxAutoCountAvailable) {
                            arrayOf(
                                "application/pdf",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                            )
                        } else {
                            arrayOf("application/pdf")
                        }
                        picker.launch(mimeTypes)
                    },
                )
                Text(
                    if (repository.printDocxAutoCountAvailable) {
                        "PDF or DOCX, maximum 4 MB"
                    } else {
                        "PDF only while automatic DOCX counting is unavailable, maximum 4 MB"
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                PortalField(
                    label = "Copies",
                    value = copies,
                    onValueChange = { copies = it.filter(Char::isDigit).take(3) },
                    placeholder = "1",
                    leadingIcon = Lucide.FileText,
                )
                printCopiesError(copies)?.let { error ->
                    Text(
                        error,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                OptionChips(
                    label = "Output",
                    options = PRINT_TYPES,
                    selected = printType,
                    onSelect = { printType = it },
                )
                Spacer(modifier = Modifier.height(12.dp))
                PaperSizeList(
                    paperOptions = paperOptions,
                    selected = paperSize,
                    onSelect = { paperSize = it },
                )
                Spacer(modifier = Modifier.height(12.dp))
                OptionChips(
                    label = "How will you pay?",
                    options = PRINT_PAYMENT_CHOICES,
                    selected = paymentChoice,
                    onSelect = { paymentChoice = it },
                )
                Spacer(modifier = Modifier.height(12.dp))
                PortalField(
                    label = "Notes (optional)",
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = "Optional note",
                    leadingIcon = Lucide.FileText,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "Pages in document",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
                Text(
                    when {
                        quoting -> "Counting…"
                        quote != null -> quote!!.pageCount.toString()
                        else -> "—"
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                if (quoteError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(quoteError.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    PortalButton(
                        text = "Retry quote",
                        variant = PortalButtonVariant.Secondary,
                        enabled = !quoting,
                        onClick = { quoteAttempt++ },
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    if (quote?.needsReview == true) "Estimated total" else "Calculated cost",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
                Text(
                    quote?.let { peso(it.calculatedCost) } ?: "—",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                )
                quote?.let { activeQuote ->
                    Text(
                        printQuoteSummaryLine(activeQuote, selectedName),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PrintAnalysisSummary(activeQuote.pricing, activeQuote.pages, review = activeQuote.needsReview)
                    if (activeQuote.needsReview && activeQuote.pricing == null) {
                        Text(PRINT_REVIEW_NOTE, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                PortalButton(
                    text = when {
                        repository.isPrintSubmitting -> "Submitting…"
                        quote?.needsReview == true -> "Submit for page review"
                        else -> "Submit print request"
                    },
                    leadingIcon = Lucide.Printer,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = canSubmit,
                    loading = repository.isPrintSubmitting,
                    onClick = {
                        val activeQuote = quote ?: return@PortalButton
                        val copyCount = copies.toIntOrNull() ?: return@PortalButton
                        formError = null
                        successMessage = null
                        scope.launch {
                            try {
                                val preferredMethod = if (paymentChoice == PAY_CASH_LABEL) "Cash" else "Online"
                                repository.submitPrint(
                                    copies = copyCount,
                                    printType = printType,
                                    paperSize = paperSize,
                                    quote = activeQuote,
                                    notes = notes,
                                    preferredPaymentMethod = preferredMethod,
                                )
                                selectedUri = null
                                selectedName = null
                                selectedBytes = null
                                quote = null
                                cachedAnalysis = null
                                notes = ""
                                copies = "1"
                                successMessage = when {
                                    activeQuote.needsReview ->
                                        "Request submitted for page review. The final price will appear in your requests."
                                    preferredMethod == "Cash" ->
                                        "Request submitted. Pay cash at the library counter to proceed."
                                    else ->
                                        "Request submitted. Payment options are available in your requests."
                                }
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                formError = userFacingMessage(error, "Unable to submit the print request.")
                                // The server wants a fresh analysis; re-quote (with a new request key).
                                if ((error as? ApiException)?.code == PRINT_REVIEW_REQUIRED) {
                                    cachedAnalysis = null
                                    quoteAttempt++
                                }
                            }
                        }
                    },
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Recent requests",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                PortalButton(
                    text = "View history",
                    variant = PortalButtonVariant.Ghost,
                    onClick = onViewHistory,
                )
            }
        }
        items(printHistory.take(5), key = { it.id }) { request ->
            PrintQueueCard(request)
        }
    }
}

@Composable
private fun OptionChips(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    Spacer(modifier = Modifier.height(6.dp))
    // Scrolls sideways: the server can offer many paper sizes and large fonts widen each chip.
    // (FlowRow crashes here: the resolved foundation version lacks the overload it compiles against.)
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    ) {
        options.forEach { option ->
            PortalButton(
                text = option,
                variant = if (option == selected) {
                    PortalButtonVariant.Primary
                } else {
                    PortalButtonVariant.Secondary
                },
                onClick = { onSelect(option) },
            )
        }
    }
}

@Composable
private fun PaperSizeList(
    paperOptions: List<PrintPaperOption>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Text("Paper size", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    Spacer(modifier = Modifier.height(6.dp))
    if (paperOptions.isEmpty()) {
        Text(
            "Loading paper sizes…",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        paperOptions.forEach { option ->
            val isSelected = option.paperSize == selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 48.dp)
                    .clip(ShapeXl)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    )
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = ShapeXl,
                    )
                    .clickable(role = Role.RadioButton) { onSelect(option.paperSize) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = option.paperSize,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )
                    Text(
                        text = "Monochrome ${peso(option.monoRate)}/page · Colored ${peso(option.colorRate)}/page",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                }
                if (isSelected) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Lucide.Check,
                        contentDescription = "Selected",
                        tint = linkInk(),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun PrintQueueCard(
    request: PrintRequest,
    footer: (@Composable () -> Unit)? = null,
) {
    SectionCard {
        Text(request.fileName, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        Text(
            "${request.pageCount.takeIf { it > 0 } ?: "—"} pages · ${request.copies} copies · ${request.printType} · ${request.note}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusBadge(request.paymentStatus.ifBlank { "—" })
            StatusBadge(
                request.status.label,
                warning = request.status == PrintStatus.PENDING || request.status == PrintStatus.PRINTING,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            "Total ${formatPeso(request.totalCost)}${printDueAmount(request)?.let { " · Due ${formatPeso(it)}" }.orEmpty()} · ${request.dateSubmitted}",
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
        )
        if (footer != null) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(modifier = Modifier.height(10.dp))
            footer()
        }
    }
}

private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? {
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && cursor.moveToFirst()) {
            return cursor.getString(index)
        }
    }
    return uri.lastPathSegment
}

/** "{sheets} sheets · {printable file}", with the conversion note when the server printed a different file (web wording). */
private fun printQuoteSummaryLine(quote: PrintQuote, pickedName: String?): String = buildString {
    append("${quote.totalSheets} sheets")
    val printable = quote.printableFileName ?: return@buildString
    append(" \u00b7 $printable")
    if (printable != pickedName) append(" \u00b7 Converted for printing")
}
