package com.example.stismartlib.ui.dashboard.printing

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.Lucide
import com.example.stismartlib.data.PRINT_REVIEW_NOTE
import com.example.stismartlib.data.models.PageFinding
import com.example.stismartlib.data.models.PrintBill
import com.example.stismartlib.data.models.PrintRequest
import com.example.stismartlib.data.pageListText
import com.example.stismartlib.data.printBillRows
import com.example.stismartlib.data.printReviewHeading
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.format.formatPeso
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val ACCEPTED_MESSAGE = "Price accepted. Payment options are now available."

/** The web `PrintAnalysisSummary`: price breakdown, page details disclosure and, when [review], the staff note. */
@Composable
fun PrintAnalysisSummary(bill: PrintBill?, pages: List<PageFinding>, review: Boolean, modifier: Modifier = Modifier) {
    if (bill == null) return
    var detailsOpen by rememberSaveable { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, ShapeXl)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val rows = printBillRows(bill, review)
        rows.forEachIndexed { index, (label, value) ->
            val last = index == rows.lastIndex
            if (last) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    label,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (last) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 14.sp,
                )
                Text(
                    value,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (last) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 14.sp,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 48.dp)
                .clip(ShapeXl)
                .clickable(role = Role.Button) { detailsOpen = !detailsOpen },
        ) {
            Text("Page details", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Icon(if (detailsOpen) Lucide.ChevronUp else Lucide.ChevronDown, contentDescription = null, tint = muted)
        }
        if (detailsOpen) {
            Text("Images detected on pages: ${pageListText(pages, PageFinding::hasImage)}", fontSize = 14.sp)
            Text("Color detected on pages: ${pageListText(pages, PageFinding::hasColor)}", fontSize = 14.sp)
            Text("Possible graphics on pages: ${pageListText(pages, PageFinding::hasGraphics)}", fontSize = 14.sp)
            Text(
                "Images can include scanned text and logos. Staff reviews uncertain pages before adding image charges.",
                color = muted,
                fontSize = 12.sp,
            )
        }
        if (review) ElmsBanner(message = PRINT_REVIEW_NOTE, tone = ElmsBannerTone.Warning)
    }
}

/** Review state of a row: waiting for staff, or the final price with the way to confirm it. */
@Composable
fun PrintReviewBlock(request: PrintRequest, onReview: () -> Unit) {
    val heading = printReviewHeading(request) ?: return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(heading, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        if (request.pricingReviewState.equals("Awaiting confirmation", ignoreCase = true)) {
            PrintAnalysisSummary(request.pricingSnapshot, request.pageFindings, review = false)
            PortalButton(text = "Review final price", onClick = onReview, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Accepting the final price enables payment (D-03). One request at a time; the repository reloads the list either way. */
@Composable
fun ConfirmFinalPriceDialog(request: PrintRequest, onDismiss: () -> Unit, onAccepted: (String) -> Unit) {
    val repository = rememberLibraryRepository()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Confirm final price") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Request #${request.id} · ${request.fileName}", fontWeight = FontWeight.SemiBold)
                PrintAnalysisSummary(request.pricingSnapshot, request.pageFindings, review = false)
                Text("Accept this price to enable payment. You can cancel an unpaid request instead.")
                error?.let { ElmsBanner(message = it, tone = ElmsBannerTone.Error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                colors = ButtonDefaults.textButtonColors(contentColor = linkInk()),
                onClick = {
                    if (busy) return@TextButton
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            repository.acceptPrintPrice(request)
                            onAccepted(ACCEPTED_MESSAGE)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            error = userFacingMessage(failure, "Unable to accept price.")
                        } finally {
                            busy = false
                        }
                    }
                },
            ) { Text(if (busy) "Saving…" else "Accept ${formatPeso(request.totalCost)}") }
        },
        dismissButton = {
            TextButton(
                enabled = !busy,
                colors = ButtonDefaults.textButtonColors(contentColor = linkInk()),
                onClick = onDismiss,
            ) { Text("Close") }
        },
    )
}
