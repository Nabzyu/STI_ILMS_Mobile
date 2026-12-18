package com.example.stismartlib.ui.dashboard.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.BadgeCheck
import com.composables.icons.lucide.BookOpen
import com.composables.icons.lucide.CircleDollarSign
import com.composables.icons.lucide.Clock3
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ShieldAlert
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.ElmsLoadingBlock
import com.example.stismartlib.ui.components.ElmsPullRefresh
import com.example.stismartlib.ui.components.ElmsSectionCard
import com.example.stismartlib.ui.components.PageHeader
import com.example.stismartlib.ui.components.Shape3Xl
import com.example.stismartlib.ui.components.ShapePill
import com.example.stismartlib.ui.components.StatCard
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.format.formatDateTimeOrDate
import com.example.stismartlib.ui.theme.StiYellow
import com.example.stismartlib.ui.theme.semanticColors
import kotlinx.coroutines.CancellationException
import java.util.Locale

private fun formatPhp(amount: Double): String = "₱${String.format(Locale.US, "%.2f", amount)}"

private fun formatDateOrDash(raw: String?): String =
    raw?.takeIf { it.isNotBlank() }?.let(::formatDateTimeOrDate) ?: "—"

private fun formatUnits(units: Double): String =
    if (units == units.toLong().toDouble()) {
        units.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", units).trimEnd('0').trimEnd('.')
    }

@Composable
fun ClearanceScreen(
    onViewActiveLoans: () -> Unit = {},
    onViewFines: () -> Unit = {},
) {
    val repository = rememberLibraryRepository()
    val standing = repository.clearance
    var refreshError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            repository.loadClearance()
        } catch (c: CancellationException) {
            throw c
        } catch (_: Exception) {
            // repository.clearanceError already captures load errors
        }
        repository.loadLostBookPolicy()
    }

    ElmsPullRefresh(
        onRefresh = {
            repository.loadClearance()
            repository.loadLostBookPolicy()
        },
        onRefreshError = { refreshError = it },
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                PageHeader(
                    eyebrow = "Account standing",
                    title = "Library clearance",
                    description = "Computed from current unreturned books, overdue fines, and lost-book replacement charges.",
                )
            }
            if (refreshError != null) {
                item {
                    ElmsBanner(
                        message = refreshError.orEmpty(),
                        tone = ElmsBannerTone.Error,
                    )
                }
            }
            if (repository.clearanceError != null) {
                item {
                    ElmsBanner(
                        message = repository.clearanceError.orEmpty(),
                        tone = ElmsBannerTone.Error,
                    )
                }
            }
            if (repository.isClearanceLoading && standing == null) {
                item { ElmsLoadingBlock() }
            }
            if (standing != null) {
                val positive = standing.isCleared || standing.approvedOverride
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(Shape3Xl)
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(24.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(ShapePill)
                                .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f))
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f),
                                    ShapePill,
                                )
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                imageVector = Lucide.BadgeCheck,
                                contentDescription = null,
                                tint = StiYellow,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = standing.statusLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = standing.headline,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = standing.reason.ifBlank {
                                if (positive) {
                                    "This status comes from the library clearance service."
                                } else {
                                    "Return unreturned books and settle unpaid charges at the library."
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Checked ${formatDateOrDash(standing.checkedAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                        )
                    }
                }
                item {
                    ClearanceCalendarCard(
                        schedule = standing.schedule,
                        scheduleLine = standing.scheduleLine,
                    )
                }
                item {
                    ElmsSectionCard(contentPadding = 14.dp) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Lucide.Clock3,
                                contentDescription = null,
                                tint = linkInk(),
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "How clearance is determined",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Return all books and settle unpaid fines or replacement charges. Overdue warnings show after the deadline; staff overrides are recorded above.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                item {
                    StatCard(
                        label = "Unreturned books",
                        value = standing.activeLoans.toString(),
                        icon = Lucide.BookOpen,
                        note = null,
                    )
                }
                item {
                    StatCard(
                        label = "Outstanding fines",
                        value = formatPhp(standing.unpaidOverdueFines),
                        icon = Lucide.CircleDollarSign,
                        note = null,
                    )
                }
                item {
                    StatCard(
                        label = "Lost-book charges",
                        value = formatPhp(standing.unpaidReplacementCharges),
                        icon = Lucide.ShieldAlert,
                        note = null,
                    )
                }
                standing.activeOverride?.let { override ->
                    item {
                        ElmsSectionCard {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Lucide.BadgeCheck,
                                    contentDescription = null,
                                    tint = MaterialTheme.semanticColors.success.icon,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Authorized override: ${override.status}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (override.reason.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = override.reason,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Applied by ${override.appliedBy.ifBlank { "Library staff" }} · ${formatDateOrDash(override.appliedAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    ElmsSectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Unreturned books",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                            if (standing.loans.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .sizeIn(minHeight = 48.dp)
                                        .clickable(onClick = onViewActiveLoans)
                                        .semantics { role = Role.Button }
                                        .padding(horizontal = 4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "View active loans",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = linkInk(),
                                        fontWeight = FontWeight.SemiBold,
                                        textDecoration = TextDecoration.Underline,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (standing.loans.isEmpty()) {
                            Text(
                                text = "No unreturned books.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            standing.loans.forEachIndexed { index, loan ->
                                if (index > 0) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = loan.title,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = loan.accessionNumber ?: "Transaction ${loan.transactionId}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        StatusBadge(
                                            label = loan.status.ifBlank { "On loan" },
                                            warning = !loan.status.equals("Borrowed", ignoreCase = true),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Due ${formatDateOrDash(loan.dueAt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = "${loan.overdueHours} hours",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    val hasUnpaidCharges = standing.fines.isNotEmpty() || standing.lostBooks.isNotEmpty()
                    ElmsSectionCard(contentPadding = 0.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Outstanding charges",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (hasUnpaidCharges) {
                                    Box(
                                        modifier = Modifier
                                            .sizeIn(minHeight = 48.dp)
                                            .clickable(onClick = onViewFines)
                                            .semantics { role = Role.Button }
                                            .padding(horizontal = 4.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "View fines",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = linkInk(),
                                            fontWeight = FontWeight.SemiBold,
                                            textDecoration = TextDecoration.Underline,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            if (!hasUnpaidCharges) {
                                Text(
                                    text = "No unpaid charges.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                var renderedAny = false
                                standing.fines.forEach { fine ->
                                    if (renderedAny) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                    }
                                    renderedAny = true
                                    val isManual = fine.basis.equals("Manual", ignoreCase = true)
                                    val fineTitle = if (isManual) {
                                        "Library infraction · ${fine.title}"
                                    } else {
                                        "Overdue fine · ${fine.title}"
                                    }
                                    val fineSubtitle = if (isManual) {
                                        fine.notes ?: "Documented library infraction"
                                    } else {
                                        "${formatUnits(fine.overdueUnits)} ${(fine.basis ?: "overdue").lowercase()} units at ${formatPhp(fine.rate)}"
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = fineTitle,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = fineSubtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = formatPhp(fine.amount),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                standing.lostBooks.forEach { item ->
                                    if (renderedAny) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                    }
                                    renderedAny = true
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Lost-book replacement · ${item.title}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "Confirmed ${formatDateOrDash(item.verifiedAt)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = formatPhp(item.replacementCharge),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Total outstanding",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = formatPhp(standing.totalOutstanding),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                if (standing.hasLostAwaitingQuotation) {
                    item {
                        ElmsSectionCard {
                            Text(
                                text = "Lost book awaiting quotation",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "The library confirmed the loss but has not assessed a replacement charge. Staff will notify you when a quotation is reviewed.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (standing.pendingReplacements.isNotEmpty()) {
                    item {
                        ElmsSectionCard {
                            Text(
                                text = "Replacement copy pending",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                standing.pendingReplacements.forEach { item ->
                                    val deadlineSuffix = item.replacementDueAt?.let {
                                        " (target deadline: ${formatDateOrDash(it)})."
                                    } ?: "."
                                    Text(
                                        text = "${item.title} — bring a replacement copy to the library desk to complete clearance$deadlineSuffix",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                repository.lostBookPolicy?.let { policy ->
                    item {
                        ElmsSectionCard {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Lucide.ShieldAlert,
                                    contentDescription = null,
                                    tint = linkInk(),
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "Lost-book rules",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (policy.allowReplaceCopy) {
                                        val editionNote = if (policy.requireSameTitleEdition) {
                                            " (same title and edition required)"
                                        } else {
                                            ""
                                        }
                                        val deadlineNote = policy.replacementDeadlineDays?.let { days ->
                                            " within $days ${if (days == 1) "day" else "days"} of confirmation"
                                        }.orEmpty()
                                        Text(
                                            text = "• Replace the lost book with a physical copy$editionNote$deadlineNote.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (policy.allowPayBookPrice) {
                                        val fallbackNote = if (policy.allowSupplierQuotationFallback) {
                                            " (or a verified supplier quotation if no price is listed)."
                                        } else {
                                            "."
                                        }
                                        Text(
                                            text = "• Pay the original book price with no extra penalty$fallbackNote",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    policy.customSettlementOptions.forEach { option ->
                                        val desc = option.description?.let { " — $it" }.orEmpty()
                                        Text(
                                            text = "• ${option.label}$desc",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    policy.borrowerInstructions?.let { instructions ->
                                        Text(
                                            text = instructions,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
