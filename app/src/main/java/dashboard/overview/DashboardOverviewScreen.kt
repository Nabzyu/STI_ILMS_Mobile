package com.example.stismartlib.ui.dashboard.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RotateCcw
import com.example.stismartlib.data.LiveRefresh
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.ElmsLoadingBlock
import com.example.stismartlib.ui.components.ElmsPullRefresh
import com.example.stismartlib.ui.components.ElmsSectionCard
import com.example.stismartlib.ui.components.PortalButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val DASHBOARD_REFRESH_MS = 5_000L

/**
 * The web's user dashboard for students and faculty alike, stacked for a phone: header, notices, KPI strip,
 * then the task cards and the web's right-column status cards.
 */
@Composable
fun DashboardOverviewScreen(
    onNavigateToBookCatalog: () -> Unit,
    onNavigateToResearchCatalog: () -> Unit,
    onNavigateToBorrowingHistory: () -> Unit,
    onNavigateToReserveBook: () -> Unit,
    onNavigateToPrintingService: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    onNavigateToAttendance: () -> Unit = {},
    onNavigateToFloorPlan: () -> Unit = {},
    onNavigateToCart: () -> Unit = {},
    onNavigateToMyBooks: () -> Unit = {},
    onNavigateToFines: () -> Unit = {},
    onNavigateToClearance: () -> Unit = {},
    onNavigateToSchedule: () -> Unit = {},
    onNavigateToBookDetail: (String) -> Unit = {},
) {
    val repository = rememberLibraryRepository()
    val scope = rememberCoroutineScope()
    // The web refreshes the dashboard every 5 s while visible (usePaymentUpdates(load, 5000)). Signed out (and in
    // previews) there is nothing to load.
    LiveRefresh(
        accountId = repository.session.accountId,
        everyMs = DASHBOARD_REFRESH_MS,
        enabled = repository.session.isAuthenticated,
    ) { repository.loadDashboard() }
    val reload: () -> Unit = {
        scope.launch {
            try {
                repository.loadDashboard()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // tracked() already put the failure in dashboardError.
            }
        }
    }

    val data = repository.dashboard
    val dashboardError = repository.dashboardError
    var refreshError by remember { mutableStateOf<String?>(null) }
    val borrow = remember { RecommendationBorrowState() }

    ElmsPullRefresh(
        onRefresh = { repository.refreshStudentData() },
        onRefreshError = { refreshError = it },
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (data == null) {
                item {
                    if (dashboardError == null) ElmsLoadingBlock() else DashboardUnavailable(dashboardError, reload)
                }
                return@LazyColumn
            }
            if (refreshError != null) {
                item { ElmsBanner(message = refreshError.orEmpty(), tone = ElmsBannerTone.Error) }
            } else if (repository.lastRefreshFailures > 0) {
                item {
                    ElmsBanner(message = "Some of your library data could not be refreshed.", tone = ElmsBannerTone.Error)
                }
            }
            item {
                DashboardHeader(
                    data = data,
                    cartCount = repository.cart.size,
                    userType = repository.session.userType,
                    onBrowseCatalog = onNavigateToBookCatalog,
                    onBrowseResearch = onNavigateToResearchCatalog,
                    onOpenCart = onNavigateToCart,
                    onRefresh = reload,
                )
            }
            // A later failed load keeps the last data on screen under this banner.
            if (dashboardError != null) {
                item { ElmsBanner(message = dashboardError, tone = ElmsBannerTone.Error) }
            }
            if (borrow.notice != null || borrow.error != null) {
                item { RecommendationBorrowBanners(borrow, onOpenCart = onNavigateToCart) }
            }
            item {
                DashboardKpiStrip(
                    data = data,
                    onLoans = onNavigateToMyBooks,
                    onRequests = onNavigateToReserveBook,
                    onUnread = onNavigateToNotifications,
                    onFines = onNavigateToFines,
                )
            }
            if (repository.showPushOptInCard) item { PushOptInCard() }
            item {
                RecommendationsCard(
                    data = data,
                    cartIds = repository.cart.mapTo(mutableSetOf()) { it.book.id },
                    borrow = borrow,
                    onBorrow = { book -> scope.launch { borrow.borrow(repository, book) } },
                    onViewAll = onNavigateToBookCatalog,
                    onViewDetails = onNavigateToBookDetail,
                    onViewFines = onNavigateToFines,
                    onViewMyBooks = onNavigateToMyBooks,
                )
            }
            item { CurrentLoanCard(data.currentLoan, onOpenMyBooks = onNavigateToMyBooks) }
            item { BookRequestCard(data.reservation, onOpenRequests = onNavigateToReserveBook) }
            item { PrintServiceCard(data.printRequest, onOpenPrinting = onNavigateToPrintingService) }
            item { RecentBorrowingCard(data.recentHistory, onOpenHistory = onNavigateToBorrowingHistory) }
            item {
                LatestUpdateCard(
                    notification = data.latestNotification,
                    hasUnread = data.counts.unreadNotifications > 0,
                    onOpenNotifications = onNavigateToNotifications,
                )
            }
            item {
                DashboardQrPassCard(
                    pass = repository.attendancePass,
                    schoolId = repository.session.schoolId,
                    onOpenAttendance = onNavigateToAttendance,
                )
            }
            item { LiveCampusStatusCard(data, onFullSchedule = onNavigateToSchedule, onFloorPlan = onNavigateToFloorPlan) }
            item { ClearanceStatusCard(data, repository.session.userType, onDetails = onNavigateToClearance) }
            data.announcement?.let { notice -> item { AnnouncementCard(notice) } }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun DashboardUnavailable(error: String, onRetry: () -> Unit) {
    ElmsSectionCard {
        Text(
            "Dashboard unavailable",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(12.dp))
        ElmsBanner(message = error, tone = ElmsBannerTone.Error)
        Spacer(modifier = Modifier.height(12.dp))
        PortalButton(text = "Try again", onClick = onRetry, leadingIcon = Lucide.RotateCcw)
    }
}
