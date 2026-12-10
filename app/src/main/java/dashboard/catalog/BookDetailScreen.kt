package com.example.stismartlib.ui.dashboard.catalog

import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.BookMarked
import com.composables.icons.lucide.CalendarDays
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.ListPlus
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MapPin
import com.composables.icons.lucide.ShoppingCart
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.stismartlib.data.LiveRefresh
import com.example.stismartlib.data.models.AddToCartResult
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.CatalogDetails
import com.example.stismartlib.data.models.FineStatus
import com.example.stismartlib.data.buildApaBookReference
import com.example.stismartlib.data.cartAddMessage
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.components.AppDialog
import com.example.stismartlib.ui.components.AppDialogType
import com.example.stismartlib.ui.components.DetailFallback
import com.example.stismartlib.ui.components.DetailLoad
import com.example.stismartlib.ui.components.ElmsLoadingBlock
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.dashboard.schedule.rememberLibraryOpenStatus
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.theme.semanticColors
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
    var showCatalogDetails by rememberSaveable(bookId) { mutableStateOf(false) }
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
        LiveRefresh(
            accountId = repository.session.accountId,
            everyMs = OVERVIEW_REFRESH_MS,
            enabled = repository.session.isAuthenticated,
        ) {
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
    val canAddToList = book.availableCopies > 0 && !inCart && !libraryClosed

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            BookOverviewHeader(book)
        }
        item {
            BookAvailabilitySummary(book)
        }
        if (book.availableCopies > 0) {
            item {
                PortalButton(
                    text = if (inCart) "In list" else "Add to list",
                    enabled = canAddToList,
                    leadingIcon = if (inCart) Lucide.Check else Lucide.ListPlus,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val result = repository.addToCart(book)
                        val message = cartAddMessage(result, repository.cartLimit()) ?: "Added to your list"
                        Toast.makeText(
                            context,
                            message,
                            if (result == AddToCartResult.LimitReached) Toast.LENGTH_LONG else Toast.LENGTH_SHORT,
                        ).show()
                    },
                )
            }
        } else if (book.totalCopies > 0) {
            item {
                PortalButton(
                    text = if (reserving) "Please wait…" else "Reserve book",
                    enabled = !reserving && !libraryClosed,
                    leadingIcon = Lucide.BookMarked,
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
        item {
            PortalButton(
                text = "View shelf location",
                onClick = { onViewLocation(book.id) },
                variant = PortalButtonVariant.Secondary,
                leadingIcon = Lucide.MapPin,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (book.totalCopies > 0) {
            item {
                if (scheduling && blockReason == null) {
                    ScheduleBorrowingSection(
                        titleId = book.id,
                        title = book.title,
                        onClose = { scheduling = false },
                        onViewReservations = onViewReservations,
                    )
                } else {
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
            PortalButton(
                text = "Book & catalog details",
                onClick = { showCatalogDetails = true },
                variant = PortalButtonVariant.Secondary,
                leadingIcon = Lucide.Info,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showCatalogDetails) {
        BookCatalogDetailsDialog(
            book = book,
            showStockMessage = overview != null || previewBook != null,
            previewDetails = previewDetails,
            onGenerateApa = { showApaCitation = true },
            onDismiss = { showCatalogDetails = false },
        )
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

@Composable
private fun BookCatalogDetailsDialog(
    book: Book,
    showStockMessage: Boolean,
    previewDetails: CatalogDetails?,
    onGenerateApa: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Lucide.ArrowLeft,
                            contentDescription = "Back to book",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Book & catalog details",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        BookMetadataGrid(book, showStockMessage = showStockMessage)
                    }
                    book.previewBarcode?.let { barcode ->
                        item { CopyDetailsSection(barcode) }
                    }
                    item {
                        CatalogDetailsPanel(book.id, previewDetails = previewDetails)
                    }
                    item {
                        IndividualCopiesSection(book.copies)
                    }
                    item {
                        PortalButton(
                            text = "Generate APA reference",
                            onClick = onGenerateApa,
                            variant = PortalButtonVariant.Secondary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

private const val OVERVIEW_REFRESH_MS = 30_000L
