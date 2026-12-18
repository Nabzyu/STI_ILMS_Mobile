package com.example.stismartlib.ui.dashboard

import androidx.compose.ui.graphics.vector.ImageVector
import com.composables.icons.lucide.*
import com.example.stismartlib.data.models.UserType

internal data class DrawerItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val section: String? = null
)

internal fun drawerItems(userType: UserType): List<DrawerItem> {
    val items = mutableListOf(
        DrawerItem(DashboardRoute.Overview.route, "Dashboard", Lucide.LayoutDashboard, "My library"),
        DrawerItem(DashboardRoute.BookCatalog.route, "Book catalog", Lucide.BookOpen),
        DrawerItem(DashboardRoute.BookCart.route, "Book cart", Lucide.ShoppingCart),
        DrawerItem(DashboardRoute.ResearchCatalog.route, "Research & thesis", Lucide.FileText),
        DrawerItem(DashboardRoute.LibrarySchedule.route, "Library schedule", Lucide.CalendarDays),
        DrawerItem(DashboardRoute.BorrowingHistory.route, "Borrowing history", Lucide.CalendarClock, "My activity"),
        DrawerItem(DashboardRoute.ReserveBook.route, "Reservations", Lucide.BookMarked),
    )
    // The web shows students and faculty the same navigation (D-11).
    items += DrawerItem(DashboardRoute.PrintingService.route, "Printing service", Lucide.Printer)
    items += DrawerItem(DashboardRoute.Attendance.route, "QR attendance", Lucide.QrCode)
    items += DrawerItem(DashboardRoute.Profile.route, "My profile", Lucide.User, "My account")
    items += DrawerItem(DashboardRoute.Notifications.route, "Notifications", Lucide.Bell)
    items += DrawerItem(DashboardRoute.Fines.route, "Fines", Lucide.CircleDollarSign)
    items += DrawerItem(DashboardRoute.Transactions.route, "Transactions", Lucide.Receipt)
    items += DrawerItem(DashboardRoute.Clearance.route, "Clearance status", Lucide.BadgeCheck)
    items += DrawerItem(DashboardRoute.FloorPlan.route, "Library floor plan", Lucide.Map, "Library guide")
    return items
}
