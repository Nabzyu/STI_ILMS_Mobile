package com.example.stismartlib.ui.dashboard.catalog

import com.composables.icons.lucide.*

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.stismartlib.data.CART_UNAVAILABLE_MESSAGE
import com.example.stismartlib.data.cartLimitDescription
import com.example.stismartlib.data.cartOutstandingBalanceMessage
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.CartItem
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.data.titlesAlreadyActiveMessage
import com.example.stismartlib.ui.components.AppDialog
import com.example.stismartlib.ui.components.AppDialogType
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.ElmsEmptyState
import com.example.stismartlib.ui.components.PageHeader
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.SectionCard
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.dashboard.components.BookCoverPlaceholder
import com.example.stismartlib.ui.dashboard.schedule.rememberLibraryOpenStatus
import com.example.stismartlib.ui.feedback.userFacingMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun BookCartScreen(
    onBack: () -> Unit,
    onViewDetails: (bookId: String) -> Unit = {},
    onViewMyBooks: () -> Unit = {},
    onViewFines: () -> Unit = {},
    // Preview hook: open on the "You already have this book" dialog without a server.
    initialHeldTitles: List<String> = emptyList(),
) {
    val repository = rememberLibraryRepository()
    val scope = rememberCoroutineScope()
    var showBorrowDialog by remember { mutableStateOf(false) }
    var showReserveDialog by remember { mutableStateOf(false) }
    var dialogMessage by remember { mutableStateOf("Your cart is ready to claim at the library desk.") }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var heldTitles by remember { mutableStateOf(initialHeldTitles) }
    // Fresh copy counts from the book overview; a failed read leaves the cart's own availability.
    val freshCopies = remember { mutableStateMapOf<String, Int>() }
    val cartItems = repository.cart

    LaunchedEffect(Unit) {
        if (cartItems.isEmpty()) return@LaunchedEffect
        // Also refreshes the outstanding balance from the same cart-state reply.
        heldTitles = repository.syncCartWithServer().ifEmpty { heldTitles }
        for (id in repository.cart.map { it.book.id }) {
            val fresh = try {
                repository.fetchBookOverview(id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            if (fresh != null) freshCopies[id] = fresh.availableCopies
        }
    }
    fun isAvailable(item: CartItem): Boolean = freshCopies[item.book.id]?.let { it > 0 } ?: item.isAvailable
    val hasUnavailable = cartItems.any { !isAvailable(it) }
    val openStatus = rememberLibraryOpenStatus(repository.librarySchedule)
    val outstanding = repository.cartOutstandingBalance?.takeIf { it > 0 && cartItems.isNotEmpty() }
    val checkoutBlocked = openStatus.closed || outstanding != null || hasUnavailable
    val cartLimitText = cartLimitDescription(repository.cartLimit(), repository.catalogViewer)

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        PageHeader(eyebrow = "My library", title = "Book cart", description = cartLimitText)
        Spacer(modifier = Modifier.height(12.dp))
        if (errorMessage != null) {
            ElmsBanner(message = errorMessage.orEmpty(), tone = ElmsBannerTone.Error)
            Spacer(modifier = Modifier.height(8.dp))
        }
        if (openStatus.closed) {
            ElmsBanner(
                message = "The library is currently closed (${openStatus.reason.orEmpty()}). " +
                    "Checking out borrow requests is disabled until the library reopens.",
                tone = ElmsBannerTone.Warning,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        if (outstanding != null) {
            ElmsBanner(
                message = cartOutstandingBalanceMessage(outstanding),
                tone = ElmsBannerTone.Error,
                actionLabel = "View fines",
                onAction = onViewFines,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        if (hasUnavailable) {
            ElmsBanner(message = CART_UNAVAILABLE_MESSAGE, tone = ElmsBannerTone.Warning)
            Spacer(modifier = Modifier.height(8.dp))
        }
        if (cartItems.isEmpty()) {
            ElmsEmptyState(
                title = "Your cart is empty",
                description = "Browse the catalog to add books.",
                actionLabel = "Go back",
                onAction = onBack
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(cartItems, key = { it.book.id }) { item ->
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BookCoverPlaceholder(title = item.book.title, color = Color(item.book.coverColor), modifier = Modifier.size(56.dp), imageUrl = item.book.coverImageUrl)
                            Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                                Text(item.book.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                                Text(item.book.author, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f), fontSize = 12.sp)
                                Text(
                                    "ISBN: ${item.book.isbn.ifBlank { "Not recorded" }}",
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                    fontSize = 12.sp,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Lucide.MapPin,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                    )
                                    Text(
                                        cartShelfLabel(item.book),
                                        modifier = Modifier.padding(start = 4.dp),
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                        fontSize = 12.sp,
                                    )
                                }
                                StatusBadge(if (isAvailable(item)) "Available" else "Unavailable", warning = !isAvailable(item))
                            }
                            IconButton(
                                onClick = { repository.removeFromCart(item.book.id) },
                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Icon(Lucide.Trash2, contentDescription = "Remove", tint = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        PortalButton(
                            text = "View details",
                            variant = PortalButtonVariant.Secondary,
                            onClick = { onViewDetails(item.book.id) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            PortalButton(
                text = if (isSubmitting) "Submitting..." else "Borrow books",
                onClick = {
                    if (isSubmitting) return@PortalButton
                    isSubmitting = true
                    errorMessage = null
                    scope.launch {
                        try {
                            dialogMessage = repository.submitBorrowCart()
                            showBorrowDialog = true
                        } catch (error: kotlinx.coroutines.CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            errorMessage = userFacingMessage(error, "Unable to submit the borrow request.")
                        } finally {
                            isSubmitting = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSubmitting && !checkoutBlocked,
                loading = isSubmitting,
            )
            if (hasUnavailable) {
                Spacer(modifier = Modifier.height(8.dp))
                PortalButton(
                    text = "Reserve unavailable books",
                    onClick = { showReserveDialog = true },
                    variant = PortalButtonVariant.Secondary,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    AppDialog(
        visible = heldTitles.isNotEmpty(),
        onDismiss = { heldTitles = emptyList() },
        type = AppDialogType.INFO,
        title = "You already have this book",
        message = titlesAlreadyActiveMessage(heldTitles).orEmpty() + "\n\nFind it in My books or Borrowing history.",
        confirmText = "View my books",
        dismissText = "Close",
        onConfirm = {
            heldTitles = emptyList()
            onViewMyBooks()
        },
    )
    AppDialog(
        visible = showBorrowDialog,
        onDismiss = { showBorrowDialog = false },
        type = AppDialogType.SUCCESS,
        title = "Borrow request",
        message = dialogMessage,
        confirmText = "Done",
        onConfirm = { showBorrowDialog = false }
    )
    AppDialog(
        visible = showReserveDialog,
        onDismiss = { showReserveDialog = false },
        type = AppDialogType.INFO,
        title = "Reservation",
        message = "Unavailable titles in your cart can be reserved from the book page.",
        confirmText = "Close"
    )
}

/** Shelf location, else call number, else "Shelf pending" (the web cart row). */
fun cartShelfLabel(book: Book): String =
    book.shelfLocation.takeIf { it.isNotBlank() && it != "—" }
        ?: book.callNumber.takeIf { it.isNotBlank() }
        ?: "Shelf pending"
