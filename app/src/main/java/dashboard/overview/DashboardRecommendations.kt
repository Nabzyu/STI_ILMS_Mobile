package com.example.stismartlib.ui.dashboard.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ListPlus
import com.composables.icons.lucide.Lucide
import com.example.stismartlib.data.DashboardData
import com.example.stismartlib.data.DashboardRecommendation
import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.borrowBlockBanner
import com.example.stismartlib.data.cartAddMessage
import com.example.stismartlib.data.recommendationAddedNotice
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.ElmsEmptyState
import com.example.stismartlib.ui.components.ElmsSectionCard
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.theme.EyebrowStyle
import com.example.stismartlib.ui.theme.StiBrandBlue
import com.example.stismartlib.ui.theme.semanticColors
import com.example.stismartlib.ui.theme.webPalette
import kotlinx.coroutines.CancellationException

private const val ADD_FAILED = "The book could not be added to the cart."

/** What the recommendation Borrow buttons are doing: the title being added and the notice or error to show. */
@Stable
class RecommendationBorrowState {
    var addingId by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)
    var error by mutableStateOf<String?>(null)

    /** The web's borrowRecommendation: fetch the title, add it to the local cart, report the result. Writes nothing to the server. */
    suspend fun borrow(repository: LibraryRepository, recommendation: DashboardRecommendation) {
        if (addingId != null) return
        val accountId = repository.session.accountId
        addingId = recommendation.id
        notice = null
        error = null
        try {
            val book = repository.findOrFetchBook(recommendation.id)
            // A reply that lands after an account switch must not touch the new account's cart.
            if (repository.session.accountId != accountId) return
            if (book == null) {
                error = ADD_FAILED
                return
            }
            val failure = cartAddMessage(repository.addToCart(book), repository.cartLimit())
            if (failure == null) notice = recommendationAddedNotice(recommendation.title) else error = failure
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = userFacingMessage(e, ADD_FAILED)
        } finally {
            addingId = null
        }
    }

    /** Undoes adding a recommended book to the local borrow list. */
    fun remove(repository: LibraryRepository, recommendation: DashboardRecommendation) {
        if (addingId != null) return
        repository.removeFromCart(recommendation.id)
        notice = "${recommendation.title} removed from your borrow list."
        error = null
    }
}

/** The result banners that sit with the header banners at the top of the dashboard. */
@Composable
fun RecommendationBorrowBanners(state: RecommendationBorrowState, onOpenCart: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.notice?.let {
            ElmsBanner(message = it, tone = ElmsBannerTone.Success, actionLabel = "Open borrow list", onAction = onOpenCart)
        }
        state.error?.let { ElmsBanner(message = it, tone = ElmsBannerTone.Error) }
    }
}

@Composable
fun RecommendationsCard(
    data: DashboardData,
    cartIds: Set<String>,
    borrow: RecommendationBorrowState,
    onBorrow: (DashboardRecommendation) -> Unit,
    onViewAll: () -> Unit,
    onViewDetails: (String) -> Unit,
    onViewFines: () -> Unit,
    onViewMyBooks: () -> Unit,
    modifier: Modifier = Modifier,
    onRemove: (DashboardRecommendation) -> Unit = {},
) {
    val counts = data.counts
    val hasUnpaidFines = counts.outstandingFines > 0
    val banner = borrowBlockBanner(counts.outstandingFines, counts.borrowingLimit, counts.activeBookCount, cartIds.size)
    val blocked = banner != null
    val palette = MaterialTheme.webPalette
    ElmsSectionCard(modifier = modifier, contentPadding = 0.dp) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(palette.teal.icon),
        )
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "For ${data.program ?: "you"}".uppercase(),
                    style = EyebrowStyle,
                    color = palette.teal.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Recommended books",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.headerText,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            CardLink("View all", onViewAll)
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline)
        if (banner != null) {
            ElmsBanner(
                message = banner,
                tone = if (hasUnpaidFines) ElmsBannerTone.Error else ElmsBannerTone.Warning,
                actionLabel = if (hasUnpaidFines) "View fines" else "View activity",
                onAction = if (hasUnpaidFines) onViewFines else onViewMyBooks,
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
        if (data.recommendations.isEmpty()) {
            ElmsEmptyState(title = "No available recommendations right now.", description = "")
        }
        data.recommendations.forEachIndexed { index, book ->
            if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline)
            RecommendationRow(
                book = book,
                inCart = book.id in cartIds,
                adding = borrow.addingId == book.id,
                blocked = blocked,
                onBorrow = { onBorrow(book) },
                onRemove = { onRemove(book) },
                onViewDetails = { onViewDetails(book.id) },
            )
        }
        }
    }
}

@Composable
private fun RecommendationRow(
    book: DashboardRecommendation,
    inCart: Boolean,
    adding: Boolean,
    blocked: Boolean,
    onBorrow: () -> Unit,
    onRemove: () -> Unit,
    onViewDetails: () -> Unit,
) {
    val canAdd = !inCart && !adding && !blocked
    val canUndo = inCart && !adding
    val canTapAction = canAdd || canUndo
    val actionLabel = when {
        inCart -> "Remove ${book.title} from borrow list"
        adding -> "Adding ${book.title} to borrow list"
        blocked -> "Cannot add ${book.title} to borrow list right now"
        else -> "Add ${book.title} to borrow list"
    }
    val successTone = MaterialTheme.semanticColors.success
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(ShapeXl)
                .clickable(
                    role = Role.Button,
                    onClickLabel = "View details for ${book.title}",
                    onClick = onViewDetails,
                )
                .semantics(mergeDescendants = true) {
                    contentDescription = "${book.title} by ${book.author}. ${book.availableCopies} copies available."
                }
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Cover(book.title, book.coverUrl, Modifier.size(width = 52.dp, height = 74.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = book.author,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TonePill("${book.availableCopies} available", MaterialTheme.semanticColors.success)
            }
        }
        Box(
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clip(ShapeXl)
                .background(
                    when {
                        inCart -> MaterialTheme.semanticColors.success.soft
                        canAdd -> StiBrandBlue
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                )
                .border(
                    width = 1.dp,
                    color = if (inCart) MaterialTheme.semanticColors.success.ring else Color.Transparent,
                    shape = ShapeXl,
                )
                .clickable(
                    enabled = canTapAction,
                    onClick = { if (inCart) onRemove() else onBorrow() },
                )
                .semantics {
                    role = Role.Button
                    contentDescription = actionLabel
                },
            contentAlignment = Alignment.Center,
        ) {
            when {
                adding -> CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                )
                inCart -> Icon(
                    imageVector = Lucide.Check,
                    contentDescription = null,
                    tint = MaterialTheme.semanticColors.success.ink,
                    modifier = Modifier.size(20.dp),
                )
                else -> Icon(
                    imageVector = Lucide.ListPlus,
                    contentDescription = null,
                    tint = if (canAdd) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
