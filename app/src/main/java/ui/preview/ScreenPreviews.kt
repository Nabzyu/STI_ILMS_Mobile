package com.example.stismartlib.ui.preview

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.rememberNavController
import com.example.stismartlib.data.models.BorrowingSchedule
import com.example.stismartlib.data.models.LoginChallenge
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.auth.ChangePasswordScreen
import com.example.stismartlib.ui.auth.ForgotPasswordScreen
import com.example.stismartlib.ui.auth.LoginScreen
import com.example.stismartlib.ui.feedback.UNSUPPORTED_ACCOUNT_CODE
import com.example.stismartlib.ui.auth.ActivateAccountScreen
import com.example.stismartlib.ui.auth.ActivationStage
import com.example.stismartlib.data.models.MyBook
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentMethod
import com.example.stismartlib.data.models.PaymentOptions
import com.example.stismartlib.data.models.PaymentRecord
import com.example.stismartlib.data.models.RefundOptions
import com.example.stismartlib.data.models.RefundQuote
import com.example.stismartlib.data.models.RefundRequest
import com.example.stismartlib.data.models.RenewalBlocker
import com.example.stismartlib.data.models.RenewalPreflight
import com.example.stismartlib.network.dto.BookLocationDto
import com.example.stismartlib.network.dto.FloorPlanImageDto
import com.example.stismartlib.ui.dashboard.catalog.CopyDetailsContent
import com.example.stismartlib.network.dto.CatalogCopyDto
import com.example.stismartlib.ui.dashboard.floorplan.FloorPlanContent
import com.example.stismartlib.ui.dashboard.mybooks.MyBooksContent
import com.example.stismartlib.data.models.UserType
import com.example.stismartlib.ui.components.PortalScreen
import com.example.stismartlib.ui.dashboard.DashboardScreen
import com.example.stismartlib.ui.dashboard.account.ClearanceScreen
import com.example.stismartlib.ui.dashboard.account.FinesScreen
import com.example.stismartlib.ui.dashboard.account.PhoneNotificationsRowContent
import com.example.stismartlib.ui.dashboard.account.ProfileScreen
import com.example.stismartlib.ui.dashboard.borrow.BorrowProcessScreen
import com.example.stismartlib.ui.dashboard.catalog.BookCartScreen
import com.example.stismartlib.ui.dashboard.catalog.BookCatalogScreen
import com.example.stismartlib.ui.dashboard.catalog.BookDetailScreen
import com.example.stismartlib.ui.dashboard.catalog.ScheduleBorrowingContent
import com.example.stismartlib.ui.dashboard.catalog.ScheduleFormState
import com.example.stismartlib.ui.dashboard.history.BorrowingHistoryScreen
import com.example.stismartlib.ui.dashboard.history.RenewDialogState
import com.example.stismartlib.ui.dashboard.history.RenewLoanDialogContent
import com.example.stismartlib.ui.dashboard.history.ReportLostDialogContent
import com.example.stismartlib.ui.dashboard.history.ReportLostState
import com.example.stismartlib.ui.dashboard.notifications.NotificationsScreen
import com.example.stismartlib.ui.dashboard.overview.DashboardOverviewScreen
import com.example.stismartlib.ui.dashboard.overview.PushOptInCardContent
import com.example.stismartlib.ui.dashboard.payments.OnsitePaymentInfoDialogContent
import com.example.stismartlib.ui.dashboard.payments.PaymentResultContent
import com.example.stismartlib.ui.dashboard.payments.PaymentReviewContent
import com.example.stismartlib.ui.dashboard.payments.PaymentReviewUiState
import com.example.stismartlib.ui.dashboard.payments.RefundRequestDialog
import com.example.stismartlib.ui.dashboard.payments.RefundRequestHistory
import com.example.stismartlib.ui.dashboard.payments.TransactionsScreen
import com.example.stismartlib.data.models.TransactionFilter
import com.example.stismartlib.ui.dashboard.printing.PrintingHistoryScreen
import com.example.stismartlib.ui.dashboard.printing.PrintingServiceScreen
import com.example.stismartlib.ui.dashboard.qr.AttendanceScreen
import com.example.stismartlib.ui.dashboard.research.ResearchCatalogScreen
import com.example.stismartlib.ui.dashboard.research.ResearchDetailScreen
import com.example.stismartlib.ui.dashboard.reserve.ReserveBookScreen
import com.example.stismartlib.ui.dashboard.search.GlobalSearchScreen
import com.example.stismartlib.ui.splash.SplashScreen

private val NoOp: () -> Unit = {}

/** Wraps dashboard destinations that rely on Scaffold chrome when shown standalone in Preview. */
@Composable
private fun NestedPreview(content: @Composable () -> Unit) {
    PortalScreen(content = content)
}

@Preview(name = "Splash", showBackground = true, showSystemUi = true)
@Composable
private fun SplashScreenPreview() {
    PreviewApp(seedSampleData = false) {
        SplashScreen()
    }
}

@Preview(name = "Login", showBackground = true, showSystemUi = true)
@Composable
private fun LoginScreenPreview() {
    PreviewApp(seedSampleData = false) {
        LoginScreen(navController = rememberNavController())
    }
}

@Preview(name = "Login · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun LoginScreenDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        LoginScreen(navController = rememberNavController())
    }
}

@Composable
private fun UnsupportedAccountLogin() {
    val repository = rememberLibraryRepository()
    remember { repository.applyPreviewSessionEndReason(UNSUPPORTED_ACCOUNT_CODE) }
    LoginScreen(navController = rememberNavController())
}

@Preview(name = "Login · Unsupported account", showBackground = true, showSystemUi = true)
@Composable
private fun LoginScreenUnsupportedAccountPreview() {
    PreviewApp(seedSampleData = false) {
        UnsupportedAccountLogin()
    }
}

@Preview(name = "Login · Unsupported account · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun LoginScreenUnsupportedAccountDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        UnsupportedAccountLogin()
    }
}

private val PreviewLoginChallenge = LoginChallenge(
    challengeId = "00000000-0000-4000-8000-000000000000",
    emailHint = "ju***@ormoc.sti.edu.ph",
    expiresInSeconds = 600,
    resendAfterSeconds = 42,
)

@Preview(name = "Login code", showBackground = true, showSystemUi = true)
@Composable
private fun LoginCodeScreenPreview() {
    PreviewApp(seedSampleData = false) {
        LoginScreen(navController = rememberNavController(), previewChallenge = PreviewLoginChallenge)
    }
}

@Preview(name = "Login code · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun LoginCodeScreenDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        LoginScreen(navController = rememberNavController(), previewChallenge = PreviewLoginChallenge)
    }
}

@Preview(name = "Forgot password", showBackground = true, showSystemUi = true)
@Composable
private fun ForgotPasswordScreenPreview() {
    PreviewApp(seedSampleData = false) {
        ForgotPasswordScreen(navController = rememberNavController())
    }
}

@Preview(name = "Change password", showBackground = true, showSystemUi = true)
@Composable
private fun ChangePasswordScreenPreview() {
    PreviewApp(seedSampleData = false) {
        ChangePasswordScreen(navController = rememberNavController())
    }
}

@Composable
private fun ForcedChangePassword() {
    val repository = rememberLibraryRepository()
    remember { repository.session = repository.session.copy(isAuthenticated = true, mustChangePassword = true) }
    ChangePasswordScreen(navController = rememberNavController())
}

@Preview(name = "Change password · temporary · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun ChangePasswordForcedDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        ForcedChangePassword()
    }
}

@Preview(name = "Activate account", showBackground = true, showSystemUi = true)
@Composable
private fun ActivateAccountPreview() {
    PreviewApp(seedSampleData = false) {
        ActivateAccountScreen(navController = rememberNavController(), previewStage = ActivationStage.Request)
    }
}

@Preview(name = "Activate account · code · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun ActivateAccountCodeDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        ActivateAccountScreen(navController = rememberNavController(), previewStage = ActivationStage.Verify)
    }
}

@Preview(name = "Activate account · password", showBackground = true, showSystemUi = true)
@Composable
private fun ActivateAccountPasswordPreview() {
    PreviewApp(seedSampleData = false) {
        ActivateAccountScreen(navController = rememberNavController(), previewStage = ActivationStage.Password)
    }
}

@Preview(name = "Activate account · closed", showBackground = true, showSystemUi = true)
@Composable
private fun ActivateAccountClosedPreview() {
    PreviewApp(seedSampleData = false) {
        ActivateAccountScreen(navController = rememberNavController(), previewStage = ActivationStage.Closed)
    }
}

@Preview(name = "Dashboard shell", showBackground = true, showSystemUi = true)
@Composable
private fun DashboardScreenPreview() {
    PreviewApp(userType = UserType.STUDENT) {
        DashboardScreen(userType = UserType.STUDENT, onLogout = NoOp)
    }
}

@Preview(name = "Dashboard shell · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun DashboardScreenDarkPreview() {
    PreviewApp(userType = UserType.STUDENT, darkTheme = true) {
        DashboardScreen(userType = UserType.STUDENT, onLogout = NoOp)
    }
}

@Preview(name = "Dashboard · Student", showBackground = true, showSystemUi = true)
@Composable
private fun DashboardOverviewStudentPreview() {
    PreviewApp(userType = UserType.STUDENT) {
        NestedPreview {
            DashboardOverviewScreen(
                onNavigateToBookCatalog = NoOp,
                onNavigateToResearchCatalog = NoOp,
                onNavigateToBorrowingHistory = NoOp,
                onNavigateToReserveBook = NoOp,
                onNavigateToPrintingService = NoOp,
                onNavigateToAttendance = NoOp,
                onNavigateToNotifications = NoOp,
            )
        }
    }
}

@Preview(name = "Dashboard · Student · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun DashboardOverviewStudentDarkPreview() {
    PreviewApp(userType = UserType.STUDENT, darkTheme = true) {
        NestedPreview {
            DashboardOverviewScreen(
                onNavigateToBookCatalog = NoOp,
                onNavigateToResearchCatalog = NoOp,
                onNavigateToBorrowingHistory = NoOp,
                onNavigateToReserveBook = NoOp,
                onNavigateToPrintingService = NoOp,
                onNavigateToAttendance = NoOp,
                onNavigateToNotifications = NoOp,
            )
        }
    }
}

@Preview(name = "Dashboard · Faculty", showBackground = true, showSystemUi = true)
@Composable
private fun DashboardOverviewFacultyPreview() {
    PreviewApp(userType = UserType.FACULTY) {
        NestedPreview {
            DashboardOverviewScreen(
                onNavigateToBookCatalog = NoOp,
                onNavigateToResearchCatalog = NoOp,
                onNavigateToBorrowingHistory = NoOp,
                onNavigateToReserveBook = NoOp,
                onNavigateToPrintingService = NoOp,
                onNavigateToAttendance = NoOp,
                onNavigateToNotifications = NoOp,
            )
        }
    }
}

@Preview(name = "Book catalog", showBackground = true, showSystemUi = true)
@Composable
private fun BookCatalogScreenPreview() {
    PreviewApp {
        NestedPreview {
            BookCatalogScreen(onBookClick = {}, onCartClick = NoOp)
        }
    }
}

@Preview(name = "Book catalog · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun BookCatalogScreenDarkPreview() {
    PreviewApp(darkTheme = true) {
        NestedPreview {
            BookCatalogScreen(onBookClick = {}, onCartClick = NoOp)
        }
    }
}

@Preview(name = "Book catalog empty", showBackground = true, showSystemUi = true)
@Composable
private fun BookCatalogEmptyPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            BookCatalogScreen(onBookClick = {}, onCartClick = NoOp)
        }
    }
}

@Preview(name = "Book detail", showBackground = true, showSystemUi = true)
@Composable
private fun BookDetailScreenPreview() {
    PreviewApp {
        NestedPreview {
            BookDetailScreen(
                bookId = "preview-book-1",
                onBack = NoOp,
                onCartClick = NoOp,
            )
        }
    }
}

@Preview(name = "Book detail unavailable", showBackground = true, showSystemUi = true)
@Composable
private fun BookDetailUnavailablePreview() {
    PreviewApp {
        NestedPreview {
            BookDetailScreen(
                bookId = "preview-book-unavailable",
                onBack = NoOp,
                onCartClick = NoOp,
            )
        }
    }
}

@Preview(name = "Book cart", showBackground = true, showSystemUi = true)
@Composable
private fun BookCartScreenPreview() {
    PreviewApp {
        val repository = rememberLibraryRepository()
        remember {
            repository.books.firstOrNull()?.let { book ->
                if (repository.cart.isEmpty()) repository.cart.add(com.example.stismartlib.data.models.CartItem(book, isAvailable = true))
            }
        }
        NestedPreview {
            BookCartScreen(onBack = NoOp)
        }
    }
}

@Preview(name = "Book cart empty", showBackground = true, showSystemUi = true)
@Composable
private fun BookCartEmptyPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            BookCartScreen(onBack = NoOp)
        }
    }
}

@Preview(name = "Research catalog", showBackground = true, showSystemUi = true)
@Composable
private fun ResearchCatalogScreenPreview() {
    PreviewApp {
        NestedPreview {
            ResearchCatalogScreen(onResearchClick = {})
        }
    }
}

@Preview(name = "Research detail", showBackground = true, showSystemUi = true)
@Composable
private fun ResearchDetailScreenPreview() {
    PreviewApp {
        NestedPreview {
            ResearchDetailScreen(researchId = "preview-research-1", onBack = NoOp)
        }
    }
}

@Preview(name = "Borrow process", showBackground = true, showSystemUi = true)
@Composable
private fun BorrowProcessScreenPreview() {
    PreviewApp {
        NestedPreview {
            BorrowProcessScreen(
                onBack = NoOp,
                onBrowseCatalog = NoOp,
                onOpenCart = NoOp,
            )
        }
    }
}

@Preview(name = "Reservations", showBackground = true, showSystemUi = true)
@Composable
private fun ReserveBookScreenPreview() {
    PreviewApp {
        NestedPreview {
            ReserveBookScreen(onBack = NoOp, onBrowseCatalog = NoOp)
        }
    }
}

@Preview(name = "Reservations empty", showBackground = true, showSystemUi = true)
@Composable
private fun ReserveBookEmptyPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            ReserveBookScreen(onBack = NoOp, onBrowseCatalog = NoOp)
        }
    }
}

@Preview(name = "Borrowing history", showBackground = true, showSystemUi = true)
@Composable
private fun BorrowingHistoryScreenPreview() {
    PreviewApp {
        NestedPreview {
            BorrowingHistoryScreen()
        }
    }
}

// Synthetic renewal data only; nothing here reaches the network.
private val sampleRenewalPreflight = RenewalPreflight(
    currentDueAt = "2026-11-20T09:00:00.000Z",
    proposedDueAt = "2026-11-27T09:00:00.000Z",
    renewalCount = 1,
    maxRenewals = 2,
    blockers = emptyList(),
    canRequestRenewal = true,
)

@Composable
private fun RenewDialogPreview(state: RenewDialogState, dark: Boolean = false) {
    PreviewApp(darkTheme = dark) {
        NestedPreview {
            RenewLoanDialogContent(title = "Clean Code", state = state, onConfirm = NoOp, onClose = NoOp)
        }
    }
}

@Preview(name = "Renew dialog · Ready", showBackground = true, showSystemUi = true)
@Composable
private fun RenewLoanDialogReadyPreview() {
    RenewDialogPreview(RenewDialogState(loading = false, preflight = sampleRenewalPreflight))
}

@Preview(name = "Renew dialog · Blocked", showBackground = true, showSystemUi = true)
@Composable
private fun RenewLoanDialogBlockedPreview() {
    RenewDialogPreview(
        RenewDialogState(
            loading = false,
            preflight = sampleRenewalPreflight.copy(
                canRequestRenewal = false,
                blockers = listOf(
                    RenewalBlocker("RESERVED", "Another borrower is waiting for this title."),
                    RenewalBlocker("FINE_OUTSTANDING", "Settle your outstanding fine before renewing."),
                ),
            ),
        ),
    )
}

@Preview(name = "Renew dialog · Error", showBackground = true, showSystemUi = true)
@Composable
private fun RenewLoanDialogErrorPreview() {
    RenewDialogPreview(
        RenewDialogState(
            loading = false,
            preflight = sampleRenewalPreflight,
            error = "Too many renewal requests. Please wait 15 minutes.",
        ),
    )
}

@Preview(name = "Renew dialog · Sent earlier", showBackground = true, showSystemUi = true)
@Composable
private fun RenewLoanDialogSentEarlierPreview() {
    RenewDialogPreview(
        RenewDialogState(
            loading = false,
            sentEarlier = true,
            preflight = sampleRenewalPreflight.copy(
                currentDueAt = "2026-11-27T09:00:00.000Z",
                proposedDueAt = null,
                renewalCount = 2,
                canRequestRenewal = false,
                blockers = listOf(RenewalBlocker("RENEWAL_LIMIT_REACHED", "This loan has reached its renewal limit.")),
            ),
        ),
    )
}

@Preview(name = "Renew dialog · Ready · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun RenewLoanDialogReadyDarkPreview() {
    RenewDialogPreview(RenewDialogState(loading = false, preflight = sampleRenewalPreflight), dark = true)
}

@Preview(name = "Borrowing history empty", showBackground = true, showSystemUi = true)
@Composable
private fun BorrowingHistoryEmptyPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            BorrowingHistoryScreen()
        }
    }
}

@Preview(name = "Notifications", showBackground = true, showSystemUi = true)
@Composable
private fun NotificationsScreenPreview() {
    PreviewApp {
        NestedPreview {
            NotificationsScreen(onBack = NoOp)
        }
    }
}

@Preview(name = "Global search", showBackground = true, showSystemUi = true)
@Composable
private fun GlobalSearchScreenPreview() {
    PreviewApp {
        NestedPreview {
            GlobalSearchScreen(
                onBack = NoOp,
                onBookClick = {},
                onResearchClick = {},
                onBrowseCatalog = NoOp,
            )
        }
    }
}

@Preview(name = "Attendance pass", showBackground = true, showSystemUi = true)
@Composable
private fun AttendanceScreenPreview() {
    PreviewApp {
        NestedPreview {
            AttendanceScreen()
        }
    }
}

@Preview(name = "Printing service", showBackground = true, showSystemUi = true)
@Composable
private fun PrintingServiceScreenPreview() {
    PreviewApp {
        NestedPreview {
            PrintingServiceScreen(onViewHistory = NoOp)
        }
    }
}

@Preview(name = "Printing service (dark)", showBackground = true, showSystemUi = true)
@Composable
private fun PrintingServiceScreenDarkPreview() {
    PreviewApp(darkTheme = true) {
        NestedPreview {
            PrintingServiceScreen(onViewHistory = NoOp)
        }
    }
}

@Preview(name = "Printing history", showBackground = true, showSystemUi = true)
@Composable
private fun PrintingHistoryScreenPreview() {
    PreviewApp {
        NestedPreview {
            PrintingHistoryScreen(onBack = NoOp)
        }
    }
}

@Preview(name = "Printing history (dark)", showBackground = true, showSystemUi = true)
@Composable
private fun PrintingHistoryScreenDarkPreview() {
    PreviewApp(darkTheme = true) {
        NestedPreview {
            PrintingHistoryScreen(onBack = NoOp)
        }
    }
}

@Preview(name = "Printing history empty", showBackground = true, showSystemUi = true)
@Composable
private fun PrintingHistoryEmptyPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            PrintingHistoryScreen(onBack = NoOp)
        }
    }
}

@Preview(name = "Fines", showBackground = true, showSystemUi = true)
@Composable
private fun FinesScreenPreview() {
    PreviewApp {
        NestedPreview {
            FinesScreen()
        }
    }
}

@Preview(name = "Fines · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun FinesScreenDarkPreview() {
    PreviewApp(darkTheme = true) {
        NestedPreview {
            FinesScreen()
        }
    }
}

@Preview(name = "Fines empty", showBackground = true, showSystemUi = true)
@Composable
private fun FinesEmptyPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            FinesScreen()
        }
    }
}

@Preview(name = "Clearance", showBackground = true, showSystemUi = true)
@Composable
private fun ClearanceScreenPreview() {
    PreviewApp {
        NestedPreview {
            ClearanceScreen()
        }
    }
}

@Preview(name = "Clearance · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun ClearanceScreenDarkPreview() {
    PreviewApp(darkTheme = true) {
        NestedPreview {
            ClearanceScreen()
        }
    }
}

@Preview(name = "My profile", showBackground = true, showSystemUi = true)
@Composable
private fun ProfileScreenPreview() {
    PreviewApp {
        NestedPreview {
            ProfileScreen()
        }
    }
}

@Preview(name = "My profile · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun ProfileScreenDarkPreview() {
    PreviewApp(darkTheme = true) {
        NestedPreview {
            ProfileScreen()
        }
    }
}

private val PreviewFloorPlanImage = FloorPlanImageDto(
    imageUrl = "android.resource://com.example.stismartlib/drawable/sti_logo",
    uploadedAt = "2026-10-10T08:15:00.000Z",
    uploadedBy = "LIB-001",
)

private val PreviewBookLocation = BookLocationDto(
    title = "Clean Code",
    shelfLabel = "Circulation · Shelf A-3",
    accession = "10042",
    callNumber = "QA76.76 .M37",
)

@Preview(name = "Floor plan · Book location", showBackground = true, showSystemUi = true)
@Composable
private fun FloorPlanLocationPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            FloorPlanContent(true, PreviewFloorPlanImage, PreviewBookLocation, loading = false, error = null, onRefresh = {})
        }
    }
}

@Preview(name = "Floor plan · Book location · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun FloorPlanLocationDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        NestedPreview {
            FloorPlanContent(true, PreviewFloorPlanImage, PreviewBookLocation, loading = false, error = null, onRefresh = {})
        }
    }
}

@Preview(name = "Floor plan · Empty", showBackground = true, showSystemUi = true)
@Composable
private fun FloorPlanEmptyPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            FloorPlanContent(false, image = null, location = null, loading = false, error = null, onRefresh = {})
        }
    }
}

@Preview(name = "Notifications · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun NotificationsScreenDarkPreview() {
    PreviewApp(darkTheme = true) {
        NestedPreview {
            NotificationsScreen(onBack = NoOp)
        }
    }
}

@Preview(name = "Research catalog · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun ResearchCatalogScreenDarkPreview() {
    PreviewApp(darkTheme = true) {
        NestedPreview {
            ResearchCatalogScreen(onResearchClick = {})
        }
    }
}

@Preview(name = "Borrowing history · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun BorrowingHistoryScreenDarkPreview() {
    PreviewApp(darkTheme = true) {
        NestedPreview {
            BorrowingHistoryScreen()
        }
    }
}

private val PreviewMyBooks = listOf(
    MyBook("7", "Clean Code", "Robert C. Martin", "Borrowed", "2026-10-05", "2026-10-19", null),
    MyBook("2", "Introduction to Algorithms", "Cormen et al.", "Overdue", "2026-09-20", "2026-10-04", null),
    MyBook("4", "Design Patterns", "Gamma et al.", "Returned", "2026-08-12", "2026-08-26", "2026-08-25"),
)

@Preview(name = "My books", showBackground = true, showSystemUi = true)
@Composable
private fun MyBooksScreenPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            MyBooksContent(PreviewMyBooks, loading = false, error = null, query = "", onQueryChange = {}, onRetry = {})
        }
    }
}

@Preview(name = "My books · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun MyBooksScreenDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        NestedPreview {
            MyBooksContent(PreviewMyBooks, loading = false, error = null, query = "", onQueryChange = {}, onRetry = {})
        }
    }
}

@Preview(name = "My books · Unavailable", showBackground = true, showSystemUi = true)
@Composable
private fun MyBooksUnavailablePreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            MyBooksContent(emptyList(), loading = false, error = "This feature is not available right now.", query = "", onQueryChange = {}, onRetry = {})
        }
    }
}

private val PreviewCopy = CatalogCopyDto(
    accessionNumber = "10042",
    barcode = "STI-000123",
    shelfLocation = "Circulation · Shelf A-3",
    conditionStatus = "Good",
    barcodeImageData = "data:image/svg+xml;base64,PHN2ZyB4bWxucz0naHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmcnIHdpZHRoPScyMjAnIGhlaWdodD0nNjAnPjxyZWN0IHg9JzQnIHk9JzAnIHdpZHRoPSczJyBoZWlnaHQ9JzYwJyBmaWxsPSdibGFjaycvPjxyZWN0IHg9JzEwJyB5PScwJyB3aWR0aD0nMicgaGVpZ2h0PSc2MCcgZmlsbD0nYmxhY2snLz48cmVjdCB4PScxNScgeT0nMCcgd2lkdGg9JzQnIGhlaWdodD0nNjAnIGZpbGw9J2JsYWNrJy8+PHJlY3QgeD0nMjInIHk9JzAnIHdpZHRoPScyJyBoZWlnaHQ9JzYwJyBmaWxsPSdibGFjaycvPjxyZWN0IHg9JzI3JyB5PScwJyB3aWR0aD0nMycgaGVpZ2h0PSc2MCcgZmlsbD0nYmxhY2snLz48cmVjdCB4PSczMycgeT0nMCcgd2lkdGg9JzUnIGhlaWdodD0nNjAnIGZpbGw9J2JsYWNrJy8+PHJlY3QgeD0nNDEnIHk9JzAnIHdpZHRoPScyJyBoZWlnaHQ9JzYwJyBmaWxsPSdibGFjaycvPjxyZWN0IHg9JzQ2JyB5PScwJyB3aWR0aD0nMycgaGVpZ2h0PSc2MCcgZmlsbD0nYmxhY2snLz48cmVjdCB4PSc1MicgeT0nMCcgd2lkdGg9JzInIGhlaWdodD0nNjAnIGZpbGw9J2JsYWNrJy8+PHJlY3QgeD0nNTcnIHk9JzAnIHdpZHRoPSc0JyBoZWlnaHQ9JzYwJyBmaWxsPSdibGFjaycvPjxyZWN0IHg9JzY0JyB5PScwJyB3aWR0aD0nMycgaGVpZ2h0PSc2MCcgZmlsbD0nYmxhY2snLz48cmVjdCB4PSc3MCcgeT0nMCcgd2lkdGg9JzInIGhlaWdodD0nNjAnIGZpbGw9J2JsYWNrJy8+PHJlY3QgeD0nNzUnIHk9JzAnIHdpZHRoPSc1JyBoZWlnaHQ9JzYwJyBmaWxsPSdibGFjaycvPjxyZWN0IHg9JzgzJyB5PScwJyB3aWR0aD0nMicgaGVpZ2h0PSc2MCcgZmlsbD0nYmxhY2snLz48cmVjdCB4PSc4OCcgeT0nMCcgd2lkdGg9JzMnIGhlaWdodD0nNjAnIGZpbGw9J2JsYWNrJy8+PHJlY3QgeD0nOTQnIHk9JzAnIHdpZHRoPScyJyBoZWlnaHQ9JzYwJyBmaWxsPSdibGFjaycvPjxyZWN0IHg9Jzk5JyB5PScwJyB3aWR0aD0nNCcgaGVpZ2h0PSc2MCcgZmlsbD0nYmxhY2snLz48cmVjdCB4PScxMDYnIHk9JzAnIHdpZHRoPSczJyBoZWlnaHQ9JzYwJyBmaWxsPSdibGFjaycvPjxyZWN0IHg9JzExMicgeT0nMCcgd2lkdGg9JzInIGhlaWdodD0nNjAnIGZpbGw9J2JsYWNrJy8+PHJlY3QgeD0nMTE3JyB5PScwJyB3aWR0aD0nNScgaGVpZ2h0PSc2MCcgZmlsbD0nYmxhY2snLz48cmVjdCB4PScxMjUnIHk9JzAnIHdpZHRoPScyJyBoZWlnaHQ9JzYwJyBmaWxsPSdibGFjaycvPjxyZWN0IHg9JzEzMCcgeT0nMCcgd2lkdGg9JzMnIGhlaWdodD0nNjAnIGZpbGw9J2JsYWNrJy8+PHJlY3QgeD0nMTM2JyB5PScwJyB3aWR0aD0nMicgaGVpZ2h0PSc2MCcgZmlsbD0nYmxhY2snLz48cmVjdCB4PScxNDEnIHk9JzAnIHdpZHRoPSc0JyBoZWlnaHQ9JzYwJyBmaWxsPSdibGFjaycvPjxyZWN0IHg9JzE0OCcgeT0nMCcgd2lkdGg9JzMnIGhlaWdodD0nNjAnIGZpbGw9J2JsYWNrJy8+PHJlY3QgeD0nMTU0JyB5PScwJyB3aWR0aD0nMicgaGVpZ2h0PSc2MCcgZmlsbD0nYmxhY2snLz48cmVjdCB4PScxNTknIHk9JzAnIHdpZHRoPSc1JyBoZWlnaHQ9JzYwJyBmaWxsPSdibGFjaycvPjxyZWN0IHg9JzE2NycgeT0nMCcgd2lkdGg9JzInIGhlaWdodD0nNjAnIGZpbGw9J2JsYWNrJy8+PHJlY3QgeD0nMTcyJyB5PScwJyB3aWR0aD0nMycgaGVpZ2h0PSc2MCcgZmlsbD0nYmxhY2snLz48cmVjdCB4PScxNzgnIHk9JzAnIHdpZHRoPScyJyBoZWlnaHQ9JzYwJyBmaWxsPSdibGFjaycvPjxyZWN0IHg9JzE4MycgeT0nMCcgd2lkdGg9JzQnIGhlaWdodD0nNjAnIGZpbGw9J2JsYWNrJy8+PHJlY3QgeD0nMTkwJyB5PScwJyB3aWR0aD0nMycgaGVpZ2h0PSc2MCcgZmlsbD0nYmxhY2snLz48cmVjdCB4PScxOTYnIHk9JzAnIHdpZHRoPScyJyBoZWlnaHQ9JzYwJyBmaWxsPSdibGFjaycvPjxyZWN0IHg9JzIwMScgeT0nMCcgd2lkdGg9JzUnIGhlaWdodD0nNjAnIGZpbGw9J2JsYWNrJy8+PHJlY3QgeD0nMjA5JyB5PScwJyB3aWR0aD0nMicgaGVpZ2h0PSc2MCcgZmlsbD0nYmxhY2snLz48cmVjdCB4PScyMTQnIHk9JzAnIHdpZHRoPSczJyBoZWlnaHQ9JzYwJyBmaWxsPSdibGFjaycvPjwvc3ZnPg==",
)

@Preview(name = "Copy details", showBackground = true, showSystemUi = true)
@Composable
private fun CopyDetailsPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview { CopyDetailsContent(PreviewCopy, loading = false, failed = false) }
    }
}

@Preview(name = "Copy details · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun CopyDetailsDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        NestedPreview { CopyDetailsContent(PreviewCopy, loading = false, failed = false) }
    }
}

@Preview(name = "Copy details · Unavailable", showBackground = true, showSystemUi = true)
@Composable
private fun CopyDetailsUnavailablePreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview { CopyDetailsContent(null, loading = false, failed = true) }
    }
}

@Preview(name = "Push opt-in card", showBackground = true, showSystemUi = true)
@Composable
private fun PushOptInCardPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview { PushOptInCardContent(onTurnOn = {}, onNotNow = {}, isSaving = false) }
    }
}

@Preview(name = "Push opt-in card · Saving · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun PushOptInCardSavingDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        NestedPreview { PushOptInCardContent(onTurnOn = {}, onNotNow = {}, isSaving = true) }
    }
}

@Preview(name = "Phone notifications", showBackground = true, showSystemUi = true)
@Composable
private fun PhoneNotificationsPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview { PhoneNotificationsRowContent(checked = true, isSaving = false, error = null, onCheckedChange = {}) }
    }
}

@Preview(name = "Phone notifications · Error · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun PhoneNotificationsErrorDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        NestedPreview {
            PhoneNotificationsRowContent(
                checked = false,
                isSaving = false,
                error = "This feature is not available right now.",
                onCheckedChange = {},
            )
        }
    }
}

private val PreviewScheduleOpenState = ScheduleFormState(
    titleId = "preview-book-1",
    loading = false,
    available = true,
    dates = listOf("2026-12-10", "2026-12-11", "2026-12-12", "2026-12-14", "2026-12-15"),
    semesterEnd = "2026-12-18",
    selectedDate = "2026-12-12",
    pendingSchedules = emptyList(),
)

private val PreviewScheduleWarningState = ScheduleFormState(
    titleId = "preview-book-1",
    loading = false,
    available = true,
    dates = listOf("2026-12-10", "2026-12-11", "2026-12-12"),
    semesterEnd = "2026-12-18",
    selectedDate = "2026-12-12",
    pendingSchedules = listOf(
        BorrowingSchedule(
            id = "preview-sched-1",
            titleId = "preview-book-1",
            title = "Introduction to Algorithms",
            pickupDate = "2026-12-12",
            status = "scheduled",
        ),
    ),
)

@Preview(name = "Schedule borrowing", showBackground = true, showSystemUi = true)
@Composable
private fun ScheduleBorrowingPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            Box(modifier = Modifier.padding(16.dp)) {
                ScheduleBorrowingContent(
                    title = "Introduction to Algorithms",
                    state = PreviewScheduleOpenState,
                    onSelectDate = {},
                    onReview = NoOp,
                    onDismissConfirm = NoOp,
                    onConfirmSave = NoOp,
                    onClose = NoOp,
                    onViewReservations = NoOp,
                )
            }
        }
    }
}

@Preview(name = "Schedule borrowing · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun ScheduleBorrowingDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        NestedPreview {
            Box(modifier = Modifier.padding(16.dp)) {
                ScheduleBorrowingContent(
                    title = "Introduction to Algorithms",
                    state = PreviewScheduleOpenState,
                    onSelectDate = {},
                    onReview = NoOp,
                    onDismissConfirm = NoOp,
                    onConfirmSave = NoOp,
                    onClose = NoOp,
                    onViewReservations = NoOp,
                )
            }
        }
    }
}

@Preview(name = "Schedule borrowing · Duplicate warning", showBackground = true, showSystemUi = true)
@Composable
private fun ScheduleBorrowingWarningPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            Box(modifier = Modifier.padding(16.dp)) {
                ScheduleBorrowingContent(
                    title = "Introduction to Algorithms",
                    state = PreviewScheduleWarningState,
                    onSelectDate = {},
                    onReview = NoOp,
                    onDismissConfirm = NoOp,
                    onConfirmSave = NoOp,
                    onClose = NoOp,
                    onViewReservations = NoOp,
                )
            }
        }
    }
}

@Preview(name = "Report lost dialog", showBackground = true, showSystemUi = true)
@Composable
private fun ReportLostDialogPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            ReportLostDialogContent(
                title = "Introduction to Algorithms",
                state = ReportLostState(
                    busy = false,
                    error = "Unable to submit right now. Please try again.",
                ),
                onConfirm = NoOp,
                onDismiss = NoOp,
            )
        }
    }
}

@Preview(name = "Report lost dialog · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun ReportLostDialogDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        NestedPreview {
            ReportLostDialogContent(
                title = "Introduction to Algorithms",
                state = ReportLostState(
                    busy = false,
                    error = "Unable to submit right now. Please try again.",
                ),
                onConfirm = NoOp,
                onDismiss = NoOp,
            )
        }
    }
}

@Preview(name = "Requests & reservations · Parity", showBackground = true, showSystemUi = true)
@Composable
private fun ReserveBookParityPreview() {
    PreviewApp {
        NestedPreview {
            ReserveBookScreen(
                onBack = NoOp,
                onBrowseCatalog = NoOp,
                onViewLocation = {},
            )
        }
    }
}

@Preview(name = "Requests & reservations · Parity · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun ReserveBookParityDarkPreview() {
    PreviewApp(darkTheme = true) {
        NestedPreview {
            ReserveBookScreen(
                onBack = NoOp,
                onBrowseCatalog = NoOp,
                onViewLocation = {},
            )
        }
    }
}

@Preview(name = "Clearance · Parity", showBackground = true, showSystemUi = true)
@Composable
private fun ClearanceParityPreview() {
    PreviewApp {
        NestedPreview {
            ClearanceScreen(
                onViewActiveLoans = NoOp,
                onViewFines = NoOp,
            )
        }
    }
}

@Preview(name = "Clearance · Parity · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun ClearanceParityDarkPreview() {
    PreviewApp(darkTheme = true) {
        NestedPreview {
            ClearanceScreen(
                onViewActiveLoans = NoOp,
                onViewFines = NoOp,
            )
        }
    }
}

private val PreviewGcashMethod = PaymentMethod(
    channelCode = "GCASH",
    displayName = "GCash",
    minTotalCentavos = 100L,
    maxTotalCentavos = 10_000_000L,
)

private val PreviewPaymentReviewState = PaymentReviewUiState(
    kind = PaymentKind.Fine,
    title = "Introduction to Algorithms",
    options = PaymentOptions(
        enabled = true,
        isSample = true,
        localPreview = false,
        demoWalletEnabled = false,
        paymentAllowed = true,
        balanceCentavos = 2500L,
        methods = listOf(PreviewGcashMethod),
        active = null,
    ),
    payFull = false,
    partialInput = "20.00",
    quote = PaymentRecord(
        paymentId = "22222222-2222-4222-8222-222222222222",
        kind = PaymentKind.Fine,
        targetId = 101,
        principalCentavos = 2000L,
        feeCentavos = 50L,
        totalCentavos = 2050L,
        remainingCentavos = 500L,
        channelCode = "GCASH",
        state = "Quoted",
        isSample = true,
        localPreview = false,
    ),
    showOnsiteDetails = false,
    showLimitsDetails = false,
)

private val PreviewPaymentInProgress = PaymentRecord(
    paymentId = "11111111-1111-4111-8111-111111111111",
    kind = PaymentKind.Fine,
    targetId = 101,
    principalCentavos = 2500L,
    feeCentavos = 50L,
    totalCentavos = 2550L,
    remainingCentavos = 0L,
    channelCode = "GCASH",
    state = "Active",
    isSample = true,
    checkoutUrl = "https://dev.xen.to/pay/sample",
    description = "Overdue fine · Introduction to Algorithms",
    createdAt = "2026-12-09T09:00:00.000Z",
)

private val PreviewPaymentComplete = PaymentRecord(
    paymentId = "33333333-3333-4333-8333-333333333333",
    kind = PaymentKind.Fine,
    targetId = 101,
    principalCentavos = 2500L,
    feeCentavos = 50L,
    totalCentavos = 2550L,
    remainingCentavos = 0L,
    channelCode = "GCASH",
    state = "Succeeded",
    isSample = true,
    receiptId = 88L,
    description = "Overdue fine · Introduction to Algorithms",
    createdAt = "2026-12-09T09:00:00.000Z",
)

private val PreviewPaymentPrinting = PaymentRecord(
    paymentId = "44444444-4444-4444-8444-444444444444",
    kind = PaymentKind.Printing,
    targetId = 12,
    principalCentavos = 10000L,
    feeCentavos = 1500L,
    totalCentavos = 11500L,
    remainingCentavos = 0L,
    channelCode = "GCASH",
    state = "Succeeded",
    isSample = true,
    receiptId = 88L,
    description = "Printing · Research paper draft",
    createdAt = "2026-12-09T09:00:00.000Z",
)

private val PreviewPaymentReview = PaymentRecord(
    paymentId = "44444444-4444-4444-8444-444444444444",
    kind = PaymentKind.LostBook,
    targetId = 14,
    principalCentavos = 45000L,
    feeCentavos = 1500L,
    totalCentavos = 46500L,
    remainingCentavos = 0L,
    channelCode = "GCASH",
    state = "Review",
    isSample = true,
    description = "Replacement charge · Refactoring",
    createdAt = "2026-12-09T09:00:00.000Z",
)

@Composable
private fun TransactionsPreviewBody() {
    NestedPreview { TransactionsScreen(onOpenPaymentResult = {}, onOpenPrinting = NoOp, onOpenFines = NoOp) }
}

@Preview(name = "Transactions", showBackground = true, showSystemUi = true)
@Composable
private fun TransactionsScreenPreview() {
    PreviewApp { TransactionsPreviewBody() }
}

@Preview(name = "Transactions · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun TransactionsScreenDarkPreview() {
    PreviewApp(darkTheme = true) { TransactionsPreviewBody() }
}

@Preview(name = "Transactions · Empty", showBackground = true, showSystemUi = true)
@Composable
private fun TransactionsEmptyPreview() {
    PreviewApp(seedSampleData = false) { TransactionsPreviewBody() }
}

@Preview(name = "Transactions · No match", showBackground = true, showSystemUi = true)
@Composable
private fun TransactionsNoMatchPreview() {
    PreviewApp(seedSampleData = false) {
        rememberLibraryRepository().applyPreviewTransactions(emptyList(), filter = TransactionFilter("Online", "OR-9"))
        TransactionsPreviewBody()
    }
}

private const val PreviewPendingRequestId = "66666666-6666-4666-8666-666666666661"
private val PreviewRefundOptions = RefundOptions(allowed = true, reason = null, refundableCentavos = 15000L, quote = null)
private val PreviewRefundQuote = RefundQuote(principalCentavos = 15000L, feeCentavos = 1500L, totalCentavos = 16500L)
private val PreviewSavedRequest = RefundRequest(
    id = "66666666-6666-4666-8666-666666666663", reference = "RR-PREVIEW3", version = 1, state = "PendingReview",
    status = "Pending librarian review", createdAt = "2026-12-11T09:00:00.000Z", requestedTotalCentavos = 16500L,
    approvedTotalCentavos = null, reasonCode = "DUPLICATE", reason = "Paid twice for the same job.", reviewNote = null,
)
private const val PreviewRefundDescription = "Printing · Research paper draft"

@Composable
private fun TransactionsRefundRowBody() {
    PreviewApp(seedSampleData = false) {
        rememberLibraryRepository().applyPreviewTransactions(previewRefundTransactions())
        TransactionsPreviewBody()
    }
}

@Preview(name = "Transactions · Refund rows", showBackground = true, showSystemUi = true)
@Composable
private fun TransactionsRefundRowPreview() = TransactionsRefundRowBody()

@Preview(name = "Transactions · Refund rows · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun TransactionsRefundRowDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        rememberLibraryRepository().applyPreviewTransactions(previewRefundTransactions())
        TransactionsPreviewBody()
    }
}

@Composable
private fun RefundDialogBody(darkTheme: Boolean, options: RefundOptions? = PreviewRefundOptions, quote: RefundQuote? = null, saved: RefundRequest? = null) {
    PreviewApp(seedSampleData = false, darkTheme = darkTheme) {
        RefundRequestDialog(PreviewRefundPayment, PreviewRefundDescription, NoOp, options, quote, saved)
    }
}

@Preview(name = "Refund dialog · Form", showBackground = true, showSystemUi = true)
@Composable
private fun RefundRequestDialogFormPreview() = RefundDialogBody(false, options = PreviewRefundOptions)

@Preview(name = "Refund dialog · Form · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun RefundRequestDialogFormDarkPreview() = RefundDialogBody(true, options = PreviewRefundOptions)

@Preview(name = "Refund dialog · Review", showBackground = true, showSystemUi = true)
@Composable
private fun RefundRequestDialogReviewPreview() = RefundDialogBody(false, quote = PreviewRefundQuote)

@Preview(name = "Refund dialog · Review · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun RefundRequestDialogReviewDarkPreview() = RefundDialogBody(true, quote = PreviewRefundQuote)

@Preview(name = "Refund dialog · Saved", showBackground = true, showSystemUi = true)
@Composable
private fun RefundRequestDialogSavedPreview() = RefundDialogBody(false, saved = PreviewSavedRequest)

@Preview(name = "Refund dialog · Saved · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun RefundRequestDialogSavedDarkPreview() = RefundDialogBody(true, saved = PreviewSavedRequest)

@Composable
private fun RefundHistoryBody(darkTheme: Boolean, confirmId: String? = null, expanded: Boolean = false) {
    PreviewApp(seedSampleData = false, darkTheme = darkTheme) {
        NestedPreview {
            RefundRequestHistory(
                PreviewRefundPayment,
                modifier = Modifier.padding(16.dp),
                previewConfirmRequestId = confirmId,
                previewExpanded = expanded,
            )
        }
    }
}

@Preview(name = "Refund history · Expanded", showBackground = true, showSystemUi = true)
@Composable
private fun RefundHistoryExpandedPreview() = RefundHistoryBody(false, expanded = true)

@Preview(name = "Refund history · Expanded · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun RefundHistoryExpandedDarkPreview() = RefundHistoryBody(true, expanded = true)

@Preview(name = "Refund withdraw confirm", showBackground = true, showSystemUi = true)
@Composable
private fun RefundWithdrawConfirmPreview() = RefundHistoryBody(false, confirmId = PreviewPendingRequestId)

@Preview(name = "Refund withdraw confirm · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun RefundWithdrawConfirmDarkPreview() = RefundHistoryBody(true, confirmId = PreviewPendingRequestId)

@Preview(name = "Payment result · From printing", showBackground = true, showSystemUi = true)
@Composable
private fun PaymentResultFromPrintingPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            PaymentResultContent(
                payment = PreviewPaymentPrinting,
                loading = false,
                error = null,
                onBackToFines = NoOp,
                onRefresh = NoOp,
                onPaymentUpdated = {},
                onOpenPaymentResult = {},
            )
        }
    }
}

@Preview(name = "Payment result · From printing · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun PaymentResultFromPrintingDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        NestedPreview {
            PaymentResultContent(
                payment = PreviewPaymentPrinting,
                loading = false,
                error = null,
                onBackToFines = NoOp,
                onRefresh = NoOp,
                onPaymentUpdated = {},
                onOpenPaymentResult = {},
            )
        }
    }
}

@Preview(name = "Payment review", showBackground = true, showSystemUi = true)
@Composable
private fun PaymentReviewDialogPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            PaymentReviewContent(
                state = PreviewPaymentReviewState,
                onDismiss = NoOp,
                onSelectPayFull = {},
                onPartialInputChange = {},
                onToggleOnsiteDetails = NoOp,
                onToggleLimitsDetails = NoOp,
                onRetryQuote = NoOp,
                onContinue = NoOp,
            )
        }
    }
}

@Preview(name = "Payment review · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun PaymentReviewDialogDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        NestedPreview {
            PaymentReviewContent(
                state = PreviewPaymentReviewState,
                onDismiss = NoOp,
                onSelectPayFull = {},
                onPartialInputChange = {},
                onToggleOnsiteDetails = NoOp,
                onToggleLimitsDetails = NoOp,
                onRetryQuote = NoOp,
                onContinue = NoOp,
            )
        }
    }
}

@Preview(name = "Onsite payment info", showBackground = true, showSystemUi = true)
@Composable
private fun OnsitePaymentInfoDialogPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            Box(modifier = Modifier.padding(20.dp)) {
                OnsitePaymentInfoDialogContent(onDismiss = NoOp)
            }
        }
    }
}

@Preview(name = "Onsite payment info · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun OnsitePaymentInfoDialogDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        NestedPreview {
            Box(modifier = Modifier.padding(20.dp)) {
                OnsitePaymentInfoDialogContent(onDismiss = NoOp)
            }
        }
    }
}

@Preview(name = "Payment result · In progress", showBackground = true, showSystemUi = true)
@Composable
private fun PaymentResultInProgressPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            PaymentResultContent(
                payment = PreviewPaymentInProgress,
                loading = false,
                error = null,
                onBackToFines = NoOp,
                onRefresh = NoOp,
                onPaymentUpdated = {},
                onOpenPaymentResult = {},
            )
        }
    }
}

@Preview(name = "Payment result · In progress · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun PaymentResultInProgressDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        NestedPreview {
            PaymentResultContent(
                payment = PreviewPaymentInProgress,
                loading = false,
                error = null,
                onBackToFines = NoOp,
                onRefresh = NoOp,
                onPaymentUpdated = {},
                onOpenPaymentResult = {},
            )
        }
    }
}

@Preview(name = "Payment result · Complete", showBackground = true, showSystemUi = true)
@Composable
private fun PaymentResultCompletePreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            PaymentResultContent(
                payment = PreviewPaymentComplete,
                loading = false,
                error = null,
                onBackToFines = NoOp,
                onRefresh = NoOp,
                onPaymentUpdated = {},
                onOpenPaymentResult = {},
            )
        }
    }
}

@Preview(name = "Payment result · Complete · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun PaymentResultCompleteDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        NestedPreview {
            PaymentResultContent(
                payment = PreviewPaymentComplete,
                loading = false,
                error = null,
                onBackToFines = NoOp,
                onRefresh = NoOp,
                onPaymentUpdated = {},
                onOpenPaymentResult = {},
            )
        }
    }
}

@Preview(name = "Payment result · Review", showBackground = true, showSystemUi = true)
@Composable
private fun PaymentResultReviewPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            PaymentResultContent(
                payment = PreviewPaymentReview,
                loading = false,
                error = null,
                onBackToFines = NoOp,
                onRefresh = NoOp,
                onPaymentUpdated = {},
                onOpenPaymentResult = {},
            )
        }
    }
}

@Preview(name = "Payment result · Review · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun PaymentResultReviewDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        NestedPreview {
            PaymentResultContent(
                payment = PreviewPaymentReview,
                loading = false,
                error = null,
                onBackToFines = NoOp,
                onRefresh = NoOp,
                onPaymentUpdated = {},
                onOpenPaymentResult = {},
            )
        }
    }
}
