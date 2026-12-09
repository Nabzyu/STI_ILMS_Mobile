package com.example.stismartlib.ui.dashboard.catalog

import com.composables.icons.lucide.CalendarDays
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MapPin
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.stismartlib.data.computeLibraryClosedNow
import com.example.stismartlib.data.models.AddToCartResult
import com.example.stismartlib.data.models.FineStatus
import com.example.stismartlib.data.models.apaCitation
import com.example.stismartlib.data.models.availabilityLabel
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.ui.components.AppDialog
import com.example.stismartlib.ui.components.AppDialogType
import com.example.stismartlib.ui.components.DetailFallback
import com.example.stismartlib.ui.components.DetailLoad
import com.example.stismartlib.ui.components.rememberDetailItem
import com.example.stismartlib.ui.components.PageHeader
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.SectionCard
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.dashboard.components.BookCoverPlaceholder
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
) {
    val repository = rememberLibraryRepository()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showApaCitation by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (repository.cartOutstandingBalance == null) {
            try {
                repository.loadCartState()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Non-fatal: guard falls back to clearance.totalOutstanding and unpaid fines.
            }
        }
    }

    val libraryClosed = computeLibraryClosedNow(repository.librarySchedule).closed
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
    val loaded = rememberDetailItem(bookId, repository.books.find { it.id == bookId }) {
        repository.findOrFetchBook(bookId)
    }
    val book = (loaded as? DetailLoad.Ready)?.item

    if (book == null) {
        DetailFallback(loaded, notFoundText = "Book not found.", onBack = onBack)
        return
    }

    val isAvailable = book.availableCopies > 0
    val inCart = repository.isInCart(book.id)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp)
    ) {
        item {
            PageHeader(eyebrow = "Catalog", title = book.title, description = book.author)
            Spacer(modifier = Modifier.height(12.dp))
            Row {
                BookCoverPlaceholder(title = book.title, color = Color(book.coverColor), modifier = Modifier.size(100.dp), imageUrl = book.coverImageUrl)
                Column(modifier = Modifier.padding(start = 16.dp)) {
                    StatusBadge(if (isAvailable) "Available" else "Reserved", warning = !isAvailable)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(book.availabilityLabel(), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f), fontSize = 13.sp)
                }
            }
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
            Spacer(modifier = Modifier.height(16.dp))
            SectionCard {
                InfoLine("ISBN", book.isbn)
                InfoLine("Category", book.category)
                InfoLine("Year", book.yearPublished.toString())
                InfoLine("Publisher", book.publisher)
                InfoLine("Shelf", book.shelfLocation)
                if (book.callNumber.isNotBlank()) {
                    InfoLine("Call number", book.callNumber)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(book.description, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), fontSize = 14.sp)
            }
        }
        book.previewBarcode?.let { barcode ->
            item {
                Spacer(modifier = Modifier.height(12.dp))
                CopyDetailsSection(barcode)
            }
        }
        item {
            Spacer(modifier = Modifier.height(12.dp))
            PortalButton(text = "Generate APA reference", onClick = { showApaCitation = true }, variant = PortalButtonVariant.Secondary, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(8.dp))
            PortalButton(
                text = "View on floor plan",
                onClick = { onViewLocation(book.id) },
                variant = PortalButtonVariant.Secondary,
                leadingIcon = Lucide.MapPin,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
            PortalButton(
                text = if (inCart) "Already in cart" else "Add to cart",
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
            Spacer(modifier = Modifier.height(8.dp))
            PortalButton(
                text = "View book cart (${repository.cart.size})",
                onClick = onCartClick,
                variant = PortalButtonVariant.Secondary,
                modifier = Modifier.fillMaxWidth()
            )
            if (book.totalCopies > 0) {
                if (scheduling && blockReason == null && !scheduleOnOpen) {
                    Spacer(modifier = Modifier.height(12.dp))
                    ScheduleBorrowingSection(
                        titleId = book.id,
                        title = book.title,
                        onClose = { scheduling = false },
                        onViewReservations = onViewReservations,
                    )
                } else if (!scheduling || blockReason != null) {
                    Spacer(modifier = Modifier.height(8.dp))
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
            if (book.availableCopies <= 0) {
                Spacer(modifier = Modifier.height(8.dp))
                PortalButton(
                    text = "Reserve this title",
                    onClick = {
                        scope.launch {
                            try {
                                repository.reserveBook(book)
                                Toast.makeText(context, "Reservation submitted", Toast.LENGTH_SHORT).show()
                            } catch (error: ApiException) {
                                Toast.makeText(
                                    context,
                                    userFacingMessage(error, "Unable to reserve this title."),
                                    Toast.LENGTH_LONG,
                                ).show()
                            } catch (error: Exception) {
                                Toast.makeText(
                                    context,
                                    userFacingMessage(error, "Unable to reserve this title."),
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    AppDialog(
        visible = showApaCitation,
        onDismiss = { showApaCitation = false },
        type = AppDialogType.INFO,
        title = "APA Citation",
        message = book.apaCitation(),
        confirmText = "Copy",
        dismissText = "Close",
        onConfirm = {
            clipboard.setText(AnnotatedString(book.apaCitation()))
            // Android 13+ shows its own clipboard confirmation; avoid a duplicate.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                Toast.makeText(context, "Reference copied", Toast.LENGTH_SHORT).show()
            }
            showApaCitation = false
        }
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Text(label, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Text(value, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
    Spacer(modifier = Modifier.height(8.dp))
}
