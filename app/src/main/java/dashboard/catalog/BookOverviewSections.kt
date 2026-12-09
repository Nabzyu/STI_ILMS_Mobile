package com.example.stismartlib.ui.dashboard.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.stismartlib.data.StatusTone
import com.example.stismartlib.data.bookAvailabilityMessage
import com.example.stismartlib.data.bookAvailabilityTone
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.BookCopy
import com.example.stismartlib.ui.components.PageHeader
import com.example.stismartlib.ui.components.SectionCard
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.dashboard.components.BookCoverPlaceholder

private const val NOT_RECORDED = "Not recorded"

/** The server fills blanks with a dash; the web shows "Not recorded" for them. */
private fun recorded(value: String?): String =
    value?.trim()?.takeIf { it.isNotEmpty() && it != "—" } ?: NOT_RECORDED

/** The web's `shelfLocation ?? callNumber`, or null when neither is recorded. */
internal fun bookShelf(book: Book): String? =
    listOf(book.shelfLocation, book.callNumber).firstNotNullOfOrNull { value ->
        value.trim().takeIf { it.isNotEmpty() && it != "—" }
    }

/** The web's BookOverview heading, category and availability chips, title and author. */
@Composable
fun BookOverviewHeader(book: Book) {
    PageHeader(eyebrow = "Book overview", title = "Complete catalog record")
    Spacer(modifier = Modifier.height(12.dp))
    Row {
        BookCoverPlaceholder(
            title = book.title,
            color = Color(book.coverColor),
            modifier = Modifier.size(100.dp),
            imageUrl = book.coverImageUrl,
        )
        Column(modifier = Modifier.padding(start = 16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (book.category.isNotBlank()) StatusBadge(book.category, StatusTone.Info)
                StatusBadge(
                    label = book.availabilityStatus.ifBlank { if (book.availableCopies > 0) "Available" else "Unavailable" },
                    tone = bookAvailabilityTone(book.availableCopies, book.totalCopies),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(book.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(book.author, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * The web's metadata cells with "Not recorded" for blanks, then its stock message.
 * [showStockMessage] stays false for a list copy, which has no borrowed or reserved counts to judge by.
 */
@Composable
fun BookMetadataGrid(book: Book, showStockMessage: Boolean = true) {
    val cells = listOf(
        "ISBN" to recorded(book.isbn),
        "Category" to recorded(book.category),
        "Publication year" to book.yearPublished.takeIf { it > 0 }?.toString().let(::recorded),
        "Publisher" to recorded(book.publisher),
        "Shelf location" to recorded(bookShelf(book)),
        "Current condition" to recorded(book.conditionStatus),
        "Available stock" to "${book.availableCopies} of ${book.totalCopies} copies",
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        cells.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (label, value) -> MetadataCell(label, value, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
        val message = if (showStockMessage) {
            bookAvailabilityMessage(book.availableCopies, book.totalCopies, book.borrowedCopies, book.reservedCopies)
        } else {
            null
        }
        message?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary) }
    }
}

@Composable
private fun MetadataCell(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                label.uppercase(),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** The web's availability panel: stock over total and where the shelf is. */
@Composable
fun BookAvailabilitySummary(book: Book) {
    SectionCard {
        Text(
            "AVAILABILITY",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "${book.availableCopies} / ${book.totalCopies} copies",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            bookShelf(book) ?: "Ask desk for shelf location",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The web's "Individual copies" table, one block per copy. */
@Composable
fun IndividualCopiesSection(copies: List<BookCopy>) {
    SectionCard {
        Text("Individual copies", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
        if (copies.isEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text("No active copies are recorded.", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        copies.forEach { copy ->
            Spacer(modifier = Modifier.height(12.dp))
            CopyField("Accession & barcode") {
                Text(copy.accession, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    copy.barcode,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            CopyField("Availability") { StatusBadge(copy.availability.ifBlank { "Unknown" }) }
            CopyField("Condition") {
                Text(copy.condition.ifBlank { NOT_RECORDED }, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
            }
            CopyField("Shelf / Dewey") {
                Text(copy.shelf.ifBlank { NOT_RECORDED }, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "Dewey: ${copy.deweyCode ?: "Not assigned"} ${copy.deweyDescription.orEmpty()}".trim(),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CopyField(label: String, content: @Composable () -> Unit) {
    Text(label.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
    content()
    Spacer(modifier = Modifier.height(4.dp))
}
