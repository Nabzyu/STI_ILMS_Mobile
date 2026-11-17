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
import com.example.stismartlib.data.cartLimitDescription
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.network.ApiException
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
import com.example.stismartlib.ui.feedback.userFacingMessage
import kotlinx.coroutines.launch

@Composable
fun BookCartScreen(
    onBack: () -> Unit,
    onViewDetails: (bookId: String) -> Unit = {},
    // Preview hook: show the sync notice without a server.
    initialSyncNotice: String? = null,
) {
    val repository = rememberLibraryRepository()
    val scope = rememberCoroutineScope()
    var showBorrowDialog by remember { mutableStateOf(false) }
    var showReserveDialog by remember { mutableStateOf(false) }
    var dialogMessage by remember { mutableStateOf("Your cart is ready to claim at the library desk.") }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var syncNotice by remember { mutableStateOf(initialSyncNotice) }
    val cartItems = repository.cart

    LaunchedEffect(Unit) {
        if (cartItems.isNotEmpty() && repository.syncCartWithServer() > 0) {
            syncNotice = "Removed books already requested or checked out. You can find them in My books or Borrowing history."
        }
    }
    val allAvailable = repository.allCartItemsAvailable()
    val cartLimitText = cartLimitDescription(repository.cartLimit(), repository.catalogViewer)

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        PageHeader(eyebrow = "My library", title = "Book cart", description = cartLimitText)
        Spacer(modifier = Modifier.height(12.dp))
        if (errorMessage != null) {
            ElmsBanner(message = errorMessage.orEmpty(), tone = ElmsBannerTone.Error)
            Spacer(modifier = Modifier.height(8.dp))
        }
        syncNotice?.let {
            ElmsBanner(message = it, tone = ElmsBannerTone.Info)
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
                            BookCoverPlaceholder(title = item.book.title, color = Color(item.book.coverColor), modifier = Modifier.size(56.dp))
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
                                StatusBadge(if (item.isAvailable) "Available" else "Unavailable", warning = !item.isAvailable)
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
            if (allAvailable) {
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
                            } catch (error: ApiException) {
                                errorMessage = userFacingMessage(error, "Unable to submit the borrow request.")
                            } catch (error: Exception) {
                                errorMessage = userFacingMessage(error, "Unable to submit the borrow request.")
                            } finally {
                                isSubmitting = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSubmitting,
                    loading = isSubmitting,
                )
            } else {
                PortalButton(text = "Reserve unavailable books", onClick = { showReserveDialog = true }, modifier = Modifier.fillMaxWidth())
            }
        }
    }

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
