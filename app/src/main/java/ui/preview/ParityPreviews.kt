package com.example.stismartlib.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.BookCopy
import com.example.stismartlib.data.models.CatalogDetails
import com.example.stismartlib.data.models.CatalogDetailsCopy
import com.example.stismartlib.data.models.CatalogDetailsFile
import com.example.stismartlib.data.models.UserType
import com.example.stismartlib.ui.components.PortalScreen
import com.example.stismartlib.ui.dashboard.catalog.BookCartScreen
import com.example.stismartlib.ui.dashboard.catalog.BookDetailScreen
import com.example.stismartlib.ui.dashboard.overview.DashboardOverviewScreen
import com.example.stismartlib.ui.dashboard.printing.PrintingServiceScreen
import com.example.stismartlib.ui.dashboard.qr.AttendanceScreen
import com.example.stismartlib.ui.dashboard.research.ResearchDetailScreen
import com.example.stismartlib.ui.dashboard.schedule.LibraryScheduleScreen

// Phase 13 previews live here because ScreenPreviews.kt is already over the 800-line soft ceiling.

@Preview(name = "Attendance · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun AttendanceScreenDarkPreview() {
    PreviewApp(darkTheme = true) {
        PortalScreen { AttendanceScreen() }
    }
}

@Preview(name = "Library schedule", showBackground = true, showSystemUi = true)
@Composable
private fun LibraryScheduleScreenPreview() {
    PreviewApp {
        PortalScreen { LibraryScheduleScreen() }
    }
}

@Preview(name = "Library schedule · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun LibraryScheduleScreenDarkPreview() {
    PreviewApp(darkTheme = true) {
        PortalScreen { LibraryScheduleScreen() }
    }
}

// Synthetic title: two copies, one available and one borrowed, and a public catalog record to match.
private val ParityBook = Book(
    id = "901",
    title = "Synthetic Systems Handbook",
    author = "Sample Author",
    isbn = "000-0-00-000000-0",
    category = "Computing",
    yearPublished = 2008,
    publisher = "Sample Press",
    shelfLocation = "A-1",
    availableCopies = 1,
    totalCopies = 2,
    description = "",
    borrowedCopies = 1,
    conditionStatus = "Good",
    availabilityStatus = "Available",
    copies = listOf(
        BookCopy("1", "ACC-0001", "BC0001", "Available", "Good", "A-1", "005.1", "Programming"),
        BookCopy("2", "ACC-0002", "BC0002", "Borrowed", "Fair", "A-1", "005.1", "Programming"),
    ),
)

private val ParityDetails = CatalogDetails(
    kind = "Book",
    copyrightYear = 2008,
    edition = "1st",
    pages = 464,
    resourceType = "Book",
    programs = listOf("BSIT"),
    courses = emptyList(),
    synopsis = "A synthetic synopsis used only for previews.",
    glossary = "",
    copyCount = 2,
    available = 1,
    copies = listOf(
        CatalogDetailsCopy(1, "ACC-0001", "A-1", 2, 3, "Available", "005.1", "Programming"),
        CatalogDetailsCopy(2, "ACC-0002", "A-1", null, null, "Borrowed", "005.1", "Programming"),
    ),
    files = listOf(CatalogDetailsFile(9, "Sample.pdf")),
)

@Composable
private fun ParityBookDetail() {
    PortalScreen {
        BookDetailScreen(
            bookId = ParityBook.id,
            onBack = {},
            onCartClick = {},
            previewBook = ParityBook,
            previewDetails = ParityDetails,
        )
    }
}

@Preview(name = "Book detail", showBackground = true, showSystemUi = true)
@Composable
private fun BookDetailParityPreview() {
    PreviewApp { ParityBookDetail() }
}

@Preview(name = "Book detail · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun BookDetailParityDarkPreview() {
    PreviewApp(darkTheme = true) { ParityBookDetail() }
}

@Composable
private fun ParityResearchDetail() {
    PortalScreen {
        // The seeded sample research record is synthetic.
        ResearchDetailScreen(researchId = "preview-research-1", onBack = {})
    }
}

@Preview(name = "Research detail", showBackground = true, showSystemUi = true)
@Composable
private fun ResearchDetailParityPreview() {
    PreviewApp { ParityResearchDetail() }
}

@Preview(name = "Research detail · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun ResearchDetailParityDarkPreview() {
    PreviewApp(darkTheme = true) { ParityResearchDetail() }
}

@Composable
private fun ParityCartActiveDialog() {
    PortalScreen {
        // Synthetic titles: the "You already have this book" dialog without a server.
        BookCartScreen(onBack = {}, initialHeldTitles = listOf("Clean Code", "Refactoring"))
    }
}

@Preview(name = "Book cart · Already-active dialog", showBackground = true, showSystemUi = true)
@Composable
private fun BookCartActiveDialogParityPreview() {
    PreviewApp { ParityCartActiveDialog() }
}

@Preview(name = "Book cart · Already-active dialog · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun BookCartActiveDialogParityDarkPreview() {
    PreviewApp(darkTheme = true) { ParityCartActiveDialog() }
}

@Composable
private fun ParityDashboard() {
    PortalScreen {
        DashboardOverviewScreen(
            onNavigateToBookCatalog = {},
            onNavigateToResearchCatalog = {},
            onNavigateToBorrowingHistory = {},
            onNavigateToReserveBook = {},
            onNavigateToPrintingService = {},
            onNavigateToNotifications = {},
        )
    }
}

@Preview(name = "Dashboard parity · Student", showBackground = true, showSystemUi = true)
@Composable
private fun DashboardParityStudentPreview() {
    PreviewApp(userType = UserType.STUDENT) { ParityDashboard() }
}

@Preview(name = "Dashboard parity · Student · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun DashboardParityStudentDarkPreview() {
    PreviewApp(userType = UserType.STUDENT, darkTheme = true) { ParityDashboard() }
}

@Preview(name = "Dashboard parity · Faculty", showBackground = true, showSystemUi = true)
@Composable
private fun DashboardParityFacultyPreview() {
    PreviewApp(userType = UserType.FACULTY) { ParityDashboard() }
}

@Preview(name = "Dashboard parity · Faculty · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun DashboardParityFacultyDarkPreview() {
    PreviewApp(userType = UserType.FACULTY, darkTheme = true) { ParityDashboard() }
}

@Preview(name = "Faculty attendance parity", showBackground = true, showSystemUi = true)
@Composable
private fun FacultyAttendanceParityPreview() {
    PreviewApp(userType = UserType.FACULTY) { PortalScreen { AttendanceScreen() } }
}

@Preview(name = "Faculty attendance parity · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun FacultyAttendanceParityDarkPreview() {
    PreviewApp(userType = UserType.FACULTY, darkTheme = true) { PortalScreen { AttendanceScreen() } }
}

@Preview(name = "Faculty printing parity", showBackground = true, showSystemUi = true)
@Composable
private fun FacultyPrintingParityPreview() {
    PreviewApp(userType = UserType.FACULTY) { PortalScreen { PrintingServiceScreen(onViewHistory = {}) } }
}

@Preview(name = "Faculty printing parity · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun FacultyPrintingParityDarkPreview() {
    PreviewApp(userType = UserType.FACULTY, darkTheme = true) { PortalScreen { PrintingServiceScreen(onViewHistory = {}) } }
}
