package com.example.stismartlib.ui.dashboard.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ShoppingBag
import com.example.stismartlib.data.DashboardData
import com.example.stismartlib.data.DashboardRecommendation
import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.borrowBlockBanner
import com.example.stismartlib.data.cartAddMessage
import com.example.stismartlib.data.recommendationAddedNotice
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.ElmsEmptyState
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.theme.semanticColors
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
}

/** The result banners that sit with the header banners at the top of the dashboard. */
@Composable
fun RecommendationBorrowBanners(state: RecommendationBorrowState, onOpenCart: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.notice?.let {
            ElmsBanner(message = it, tone = ElmsBannerTone.Success, actionLabel = "Open borrow cart", onAction = onOpenCart)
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
) {
    val counts = data.counts
    val hasUnpaidFines = counts.outstandingFines > 0
    val banner = borrowBlockBanner(counts.outstandingFines, counts.borrowingLimit, counts.activeBookCount, cartIds.size)
    val blocked = banner != null
    TaskCardShell(
        eyebrow = "Recommended for ${data.program ?: "you"}",
        title = "Available to borrow",
        modifier = modifier,
        trailing = { CardLink("View all", onViewAll) },
    ) {
        if (banner != null) {
            ElmsBanner(
                message = banner,
                tone = if (hasUnpaidFines) ElmsBannerTone.Error else ElmsBannerTone.Warning,
                actionLabel = if (hasUnpaidFines) "View fines" else "View my books",
                onAction = if (hasUnpaidFines) onViewFines else onViewMyBooks,
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
        if (data.recommendations.isEmpty()) {
            ElmsEmptyState(title = "No available recommendations right now.", description = "")
        }
        data.recommendations.forEachIndexed { index, book ->
            if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline)
            RecommendationRow(
                book = book,
                inCart = book.id in cartIds,
                adding = borrow.addingId == book.id,
                blocked = blocked,
                onBorrow = { onBorrow(book) },
                onViewDetails = { onViewDetails(book.id) },
            )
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
    onViewDetails: () -> Unit,
) {
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Cover(book.title, book.coverUrl, Modifier.size(width = 64.dp, height = 90.dp))
            Column(modifier = Modifier.weight(1f)) {
                TonePill("${book.availableCopies} available", MaterialTheme.semanticColors.success)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    book.title,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    book.author,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PortalButton(
                text = "View details",
                onClick = onViewDetails,
                variant = PortalButtonVariant.Secondary,
                leadingIcon = Lucide.Eye,
                modifier = Modifier.weight(1f),
            )
            PortalButton(
                text = if (inCart) "In cart" else if (adding) "Adding…" else "Borrow",
                onClick = onBorrow,
                enabled = !inCart && !adding && !blocked,
                leadingIcon = Lucide.ShoppingBag,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
