package com.example.stismartlib.ui.dashboard.payments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.stismartlib.data.formatCentavos
import com.example.stismartlib.data.models.PaymentTransaction
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.data.transactionStatusLabel
import com.example.stismartlib.data.transactionTitle
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsLoadingBlock
import com.example.stismartlib.ui.components.PageHeader
import com.example.stismartlib.ui.components.SectionCard
import com.example.stismartlib.ui.components.StatusBadge
import kotlinx.coroutines.CancellationException

@Composable
fun TransactionsScreen(
    onOpenPaymentResult: (String) -> Unit,
    onOpenPrinting: () -> Unit,
    onOpenFines: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val repository = rememberLibraryRepository()
    var loading by remember { mutableStateOf(false) }

    // The repository also refuses signed out, so previews keep their seeded rows.
    LaunchedEffect(repository.session.accountId) {
        if (!repository.session.isAuthenticated) return@LaunchedEffect
        loading = true
        try {
            repository.loadTransactions(repository.transactionsFilter, syncFirst = true)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // The repository recorded a user-facing message in transactionsError.
        } finally {
            loading = false
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PageHeader(
                eyebrow = "Account payments",
                title = "Transactions",
                description = "All your library payment activity, in one place.",
            )
        }
        repository.transactionsError?.let { message -> item { ElmsBanner(message = message) } }
        if (loading && repository.transactions.isEmpty()) {
            item { ElmsLoadingBlock(label = "Loading transactions…") }
        }
        items(repository.transactions, key = { it.id }) { row -> TransactionRow(row) }
    }
}

@Composable
private fun TransactionRow(row: PaymentTransaction) {
    SectionCard {
        Text(transactionTitle(row), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        Text(row.reference, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(formatCentavos(row.amountCentavos), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        StatusBadge(transactionStatusLabel(row))
    }
}
