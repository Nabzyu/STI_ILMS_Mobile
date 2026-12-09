package com.example.stismartlib.ui.dashboard.catalog

import com.composables.icons.lucide.CalendarDays
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MapPin
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.stismartlib.data.LiveRefresh
import com.example.stismartlib.data.models.AddToCartResult
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.CatalogDetails
import com.example.stismartlib.data.models.FineStatus
import com.example.stismartlib.data.buildApaBookReference
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.components.AppDialog
import com.example.stismartlib.ui.components.AppDialogType
import com.example.stismartlib.ui.components.DetailFallback
import com.example.stismartlib.ui.components.DetailLoad
import com.example.stismartlib.ui.components.ElmsLoadingBlock
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.dashboard.schedule.rememberLibraryOpenStatus
import com.example.stismartlib.ui.feedback.userFacingMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun BookDetailScreen(
    bookId: String,
    onBack: () -> Unit,
    onCartClick: () -> Unit,
    onViewLocation: (titleId: String) -> Unit = {},
    scheduleOnOpen: Boolean = false,
    onViewReservations: () -> Unit = {},
    // Preview hooks: a seeded book and catalog record render without any network read.
    previewBook: Book? = null,
    previewDetails: CatalogDetails? = null,
) {
    val repository = rememberLibraryRepository()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showApaCitation by remember { mutableStateOf(false) }
    var reserving by remember { mutableStateOf(false) }

    // Refresh on every entry: a cached balance would keep blocking scheduling after a fine is paid.
    // loadCartState rethrows cancellation and returns null on failure, leaving the old value.
    LaunchedEffect(Unit) { repository.loadCartState() }

    val libraryClosed = rememberLibraryOpenStatus(repository.librarySchedule).closed
    val unpaidFinesTotal = repository.fines
        .filter { it.paymentStatus == FineStatus.UNPAID }
        .sumOf { it.amount }
    val hasUnpaidFines = hasUnpaidSchedulingBalance(
        cartOutstandingBalance = repository.cartOutstandingBalance,
        clearanceTotalOutstanding = repository.clearance?.totalOutstanding,
        unpaidFinesTotal = unpaidFinesTotal,
    )
    val blockReason = scheduleBlockReason(libraryClosed, hasUnpaidFines)

    var scheduling by rememberSaveable(bookId, scheduleOnOpen) {
        mutableStateOf(scheduleOnOpen && blockReason == null)
    }
    LaunchedEffect(blockReason) {
        if (blockReason != null && scheduling) {
            scheduling = false
        }
    }
    // The web re-reads the overview every 30 s in the foreground; a failed read keeps the last record.
    val cached = repository.books.find { it.id == bookId }
    var overview by remember(bookId) { mutableStateOf<Book?>(null) }
    var loadState by remember(bookId) { mutableStateOf<DetailLoad<Nothing>>(DetailLoad.Loading) }
    if (previewBook == null) {
        LiveRefresh(accountId = repository.session.accountId, everyMs = OVERVIEW_REFRESH_MS) {
            try {
                val fresh = repository.fetchBookOverview(bookId)
                if (fresh != null) overview = fresh else loadState = DetailLoad.NotFound
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                loadState = DetailLoad.Failed(userFacingMessage(error, "Unable to load this record."))
                throw error
            }
        }
    }
    val book = overview ?: cached ?: previewBook

    if (book == null) {
        if (loadState is DetailLoad.Loading) {
            ElmsLoadingBlock(label = "Loading book details…")
        } else {
            DetailFallback(loadState, notFoundText = "Book not found.", onBack = onBack)
        }
        return
    }

    val inCart = repository.isInCart(book.id)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp)
    ) {
        item {
            BookOverviewHeader(book)
            Spacer(modifier = Modifier.height(12.dp))
            PortalButton(
                text = "View location",
                onClick = { onViewLocation(book.id) },
                variant = PortalButtonVariant.Secondary,
                leadingIcon = Lucide.MapPin,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (scheduleOnOpen && scheduling && blockReason == null && book.totalCopies > 0) {
            item {
                Spacer(modifier = Modifier.height(12.dp))
                ScheduleBorrowingSection(
                    titleId = book.id,
                    title = book.title,
                    onClose = { scheduling = false },
                    onViewReservations = onViewReservations,
                )
            }
        }
        item {
            Spacer(modifier = Modifier.height(12.dp))
            BookAvailabilitySummary(book)
            Spacer(modifier = Modifier.height(12.dp))
            BookMetadataGrid(book, showStockMessage = overview != null || previewBook != null)
        }
        book.previewBarcode?.let { barcode ->
            item {
                Spacer(modifier = Modifier.height(12.dp))
                CopyDetailsSection(barcode)
            }
        }
        item {
            Spacer(modifier = Modifier.height(12.dp))
            CatalogDetailsPanel(book.id, previewDetails = previewDetails)
        }
        if (book.totalCopies > 0) {
            item {
                if (scheduling && blockReason == null && !scheduleOnOpen) {
                    Spacer(modifier = Modifier.height(12.dp))
                    ScheduleBorrowingSection(
                        titleId = book.id,
                        title = book.title,
                        onClose = { scheduling = false },
                        onViewReservations = onViewReservations,
                    )
                } else if (!scheduling || blockReason != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    PortalButton(
                        text = "Schedule borrowing",
                        onClick = { if (blockReason == null) scheduling = true },
                        variant = PortalButtonVariant.Secondary,
                        enabled = blockReason == null,
                        leadingIcon = Lucide.CalendarDays,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (blockReason != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = blockReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(12.dp))
            IndividualCopiesSection(book.copies)
        }
        item {
            Spacer(modifier = Modifier.height(12.dp))
            PortalButton(text = "Generate APA reference", onClick = { showApaCitation = true }, variant = PortalButtonVariant.Secondary, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = bookShelf(book) ?: "Shelf not recorded",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (book.availableCopies > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                PortalButton(
                    text = if (inCart) "In borrow cart" else "Borrow book",
                    enabled = !inCart && !libraryClosed,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        when (repository.addToCart(book)) {
                            AddToCartResult.Success ->
                                Toast.makeText(context, "Added to cart", Toast.LENGTH_SHORT).show()
                            AddToCartResult.AlreadyInCart ->
                                Toast.makeText(context, "Book is already in cart", Toast.LENGTH_SHORT).show()
                            AddToCartResult.LimitReached ->
                                Toast.makeText(
                                    context,
                                    "Your cart can hold ${repository.cartLimit()} books. Remove one before adding another.",
                                    Toast.LENGTH_LONG,
                                ).show()
                        }
                    }
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            PortalButton(
                text = "View book cart (${repository.cart.size})",
                onClick = onCartClick,
                variant = PortalButtonVariant.Secondary,
                modifier = Modifier.fillMaxWidth()
            )
            if (book.totalCopies > 0 && book.availableCopies <= 0) {
                Spacer(modifier = Modifier.height(8.dp))
                PortalButton(
                    text = if (reserving) "Please wait…" else "Reserve book",
                    enabled = !reserving && !libraryClosed,
                    onClick = {
                        reserving = true
                        scope.launch {
                            try {
                                repository.reserveBook(book)
                                Toast.makeText(context, "Reservation submitted", Toast.LENGTH_SHORT).show()
                            } catch (error: Exception) {
                                if (error is CancellationException) throw error
                                Toast.makeText(
                                    context,
                                    userFacingMessage(error, "Unable to reserve this title."),
                                    Toast.LENGTH_LONG,
                                ).show()
                            } finally {
                                reserving = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    val reference = buildApaBookReference(book.author, book.yearPublished, book.title, book.publisher)
    AppDialog(
        visible = showApaCitation,
        onDismiss = { showApaCitation = false },
        type = AppDialogType.INFO,
        title = "APA 7th Edition reference",
        message = reference,
        confirmText = "Copy to clipboard",
        dismissText = "Close",
        onConfirm = {
            clipboard.setText(AnnotatedString(reference))
            // Android 13+ shows its own clipboard confirmation; avoid a duplicate.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
            }
            showApaCitation = false
        }
    )
}

private const val OVERVIEW_REFRESH_MS = 30_000L
