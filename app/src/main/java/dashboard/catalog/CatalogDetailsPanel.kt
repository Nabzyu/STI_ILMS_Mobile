package com.example.stismartlib.ui.dashboard.catalog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.stismartlib.data.models.CatalogDetails
import com.example.stismartlib.data.models.catalogCopyLocation
import com.example.stismartlib.data.models.catalogEditionLine
import com.example.stismartlib.data.models.catalogFileUrl
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.network.ApiConfig
import com.example.stismartlib.ui.components.SectionCard
import com.example.stismartlib.ui.feedback.userFacingMessage
import kotlinx.coroutines.CancellationException

private const val BOOK_KIND = "Book"

/**
 * The web's read-only "Catalog information & digital books" panel, read once per title and account
 * from the public record. [previewDetails] stands in for the read in previews.
 */
@Composable
fun CatalogDetailsPanel(titleId: String, previewDetails: CatalogDetails? = null) {
    val repository = rememberLibraryRepository()
    val accountId = repository.session.accountId
    var details by remember(titleId) { mutableStateOf(previewDetails) }
    var error by remember(titleId) { mutableStateOf<String?>(null) }

    LaunchedEffect(titleId, accountId) {
        if (previewDetails != null) return@LaunchedEffect
        try {
            details = repository.fetchCatalogDetails(titleId)
            error = null
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            error = userFacingMessage(e, "Catalog information could not be loaded.")
        }
    }

    SectionCard {
        Text("Catalog information & digital books", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
        val record = details
        when {
            record != null -> DetailsBody(record)
            error != null -> Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
            else -> Text("Loading catalog information…", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        }
    }
}

@Composable
private fun DetailsBody(record: CatalogDetails) {
    Spacer(modifier = Modifier.height(8.dp))
    DetailRow("Copyright year", record.copyrightYear?.toString() ?: "Not recorded")
    DetailRow("Edition / pages", catalogEditionLine(record.edition, record.pages))
    DetailRow("Resource type", record.resourceType?.takeIf { it.isNotBlank() } ?: record.kind)
    DetailRow("Programs / courses", (record.programs + record.courses).joinToString(", ").ifBlank { "Not assigned" })
    if (record.synopsis.isNotBlank()) DetailRow("Synopsis", record.synopsis)
    if (record.glossary.isNotBlank()) DetailRow("Glossary", record.glossary)
    if (record.copies.isNotEmpty()) {
        Text("Physical copies", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
        Text("Each copy keeps its own shelf assignment.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(4.dp))
        record.copies.forEach { copy ->
            Column {
                Text(copy.accession, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    catalogCopyLocation(copy.shelf, copy.shelfColumn, copy.shelfRow, copy.availability),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (record.kind == BOOK_KIND) {
                    Text(
                        "Dewey: ${copy.deweyCode ?: "Not assigned"} ${copy.deweyDescription.orEmpty()}".trim(),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
    Text("Digital files", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
    if (record.files.isEmpty()) {
        Text("No digital file uploaded.", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
    } else {
        val uriHandler = LocalUriHandler.current
        record.files.forEach { file ->
            TextButton(onClick = { catalogFileUrl(file.id, ApiConfig.baseUrl)?.let(uriHandler::openUri) }) {
                Text("Download ${file.name}", color = MaterialTheme.colorScheme.onSurface, textDecoration = TextDecoration.Underline)
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
    Text(value, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(modifier = Modifier.height(8.dp))
}
