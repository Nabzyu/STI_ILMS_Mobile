package com.example.stismartlib.ui.dashboard.notifications

import com.example.stismartlib.ui.dashboard.DashboardRoute

private val roleRoots = listOf("/student/", "/faculty/")

private val routesBySegment = mapOf(
    "dashboard" to DashboardRoute.Overview.route,
    "borrowing" to DashboardRoute.BorrowingHistory.route,
    "my-books" to DashboardRoute.BorrowingHistory.route,
    "reservations" to DashboardRoute.ReserveBook.route,
    "printing" to DashboardRoute.PrintingService.route,
    "fines" to DashboardRoute.Fines.route,
    "clearance" to DashboardRoute.Clearance.route,
    "attendance" to DashboardRoute.Attendance.route,
    "cart" to DashboardRoute.BookCart.route,
    "profile" to DashboardRoute.Profile.route,
    "research" to DashboardRoute.ResearchCatalog.route,
    "floor-plan" to DashboardRoute.FloorPlan.route,
    "library" to DashboardRoute.BookCatalog.route,
)

/**
 * Maps a server notification `actionPath` to a dashboard route.
 * The allowlist is the security boundary: the raw server string never reaches navigate,
 * and admin paths, absolute URLs and unknown segments return null.
 */
fun notificationDashboardRoute(actionPath: String?): String? {
    val path = actionPath?.trim()?.substringBefore('?')?.substringBefore('#')?.trimEnd('/') ?: return null
    val root = roleRoots.firstOrNull { path.startsWith(it) } ?: return null
    return routesBySegment[path.removePrefix(root)]
}
