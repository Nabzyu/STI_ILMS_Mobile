package com.example.stismartlib.ui.dashboard

sealed class DashboardRoute(val route: String) {
    object Overview : DashboardRoute("Dashboard")
    object BookCatalog : DashboardRoute("book_catalog")
    object BookDetail : DashboardRoute("book_detail/{bookId}?schedule={schedule}") {
        fun create(bookId: String, scheduleOnOpen: Boolean = false) =
            if (scheduleOnOpen) "book_detail/$bookId?schedule=true" else "book_detail/$bookId"
    }
    object BookCart : DashboardRoute("book_cart")
    object ResearchCatalog : DashboardRoute("research_catalog")
    object ResearchDetail : DashboardRoute("research_detail/{researchId}") {
        fun create(researchId: String) = "research_detail/$researchId"
    }
    object BorrowingHistory : DashboardRoute("borrowing_history")
    object BorrowProcess : DashboardRoute("borrow_process")
    object ReserveBook : DashboardRoute("reserve_book")
    object Notifications : DashboardRoute("notifications")
    object Attendance : DashboardRoute("attendance")
    object LibrarySchedule : DashboardRoute("library_schedule")
    object PrintingService : DashboardRoute("printing_service")
    object PrintingHistory : DashboardRoute("printing_history")
    object Fines : DashboardRoute("fines")
    object PaymentResult : DashboardRoute("payment_result/{paymentId}") {
        fun create(paymentId: String) = "payment_result/$paymentId"
    }
    object Transactions : DashboardRoute("transactions")
    object Clearance : DashboardRoute("clearance")
    object Profile : DashboardRoute("profile")
    object Search : DashboardRoute("search")
    object FloorPlan : DashboardRoute("floor_plan")
    object MyBooks : DashboardRoute("my_books")
    object BookLocation : DashboardRoute("book_location/{titleId}") {
        fun create(titleId: String) = "book_location/$titleId"
    }
}

/** The drawer item to highlight while a payment result is open, from the route the student came from (D-05). */
fun paymentResultParentRoute(previousRoute: String?): String = when (previousRoute) {
    DashboardRoute.PrintingHistory.route, DashboardRoute.PrintingService.route -> DashboardRoute.PrintingService.route
    DashboardRoute.Transactions.route -> DashboardRoute.Transactions.route
    else -> DashboardRoute.Fines.route
}
