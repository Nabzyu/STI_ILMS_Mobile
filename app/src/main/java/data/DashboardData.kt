package com.example.stismartlib.data

import com.example.stismartlib.data.models.UserType
import com.example.stismartlib.network.ApiConfig
import com.example.stismartlib.network.coverImageUrl
import com.example.stismartlib.network.dto.UserDashboardDto

// The web's UserDashboardData (UserDashboardPage.tsx) as immutable UI models. Texts below are copied from the web page.

data class DashboardDay(val day: Int, val isOpen: Boolean, val opensAt: String?, val closesAt: String?)

data class DashboardCounts(
    val activeLoans: Int = 0,
    val activeBookCount: Int = 0,
    /** Null means no fixed limit (faculty). */
    val borrowingLimit: Int? = null,
    val activeReservations: Int = 0,
    val unreadNotifications: Int = 0,
    val outstandingFines: Double = 0.0,
    val clearanceStatus: String = "",
    val clearanceComputedStatus: String? = null,
    val clearanceDeadlineAt: String? = null,
)

data class DashboardLoan(
    val id: String,
    val title: String,
    val author: String,
    val barcode: String,
    val shelfLocation: String,
    val status: String,
    val dueAt: String,
    val coverUrl: String?,
)

data class DashboardReservation(
    val id: String,
    val title: String,
    val coverUrl: String?,
    val queuePosition: Int,
    val status: String,
    val pickupDeadline: String?,
)

data class DashboardPrint(
    val id: String,
    val fileName: String,
    val copies: Int,
    val printType: String,
    val cost: Double,
    val status: String,
)

data class DashboardNotice(val id: String, val title: String, val message: String)

data class DashboardHistoryRow(
    val id: String,
    val title: String,
    val coverUrl: String?,
    val status: String,
    /** As the server sends it; the web prints it unchanged. */
    val eventAt: String,
)

data class DashboardRecommendation(
    val id: String,
    val title: String,
    val author: String,
    val availableCopies: Int,
    val coverUrl: String?,
)

data class DashboardData(
    val userName: String,
    val program: String?,
    val role: String?,
    val schedule: List<DashboardDay>,
    val counts: DashboardCounts,
    val currentLoan: DashboardLoan?,
    val reservation: DashboardReservation?,
    val printRequest: DashboardPrint?,
    val latestNotification: DashboardNotice?,
    val recentHistory: List<DashboardHistoryRow>,
    val recommendations: List<DashboardRecommendation>,
)

private fun cover(path: String?): String? = coverImageUrl(path, ApiConfig.baseUrl)

/** Missing counts become 0 and missing lists empty, so a partial reply never fails the screen. */
fun UserDashboardDto.toDashboardData(): DashboardData {
    val counts = summary
    return DashboardData(
        userName = user?.name.orEmpty(),
        program = user?.program?.takeIf(String::isNotBlank),
        role = user?.role?.takeIf(String::isNotBlank),
        schedule = profile?.schedule.orEmpty().mapNotNull { row ->
            row.day?.let { DashboardDay(it, row.isOpen == true, row.opensAt, row.closesAt) }
        },
        counts = DashboardCounts(
            activeLoans = counts?.activeLoans ?: 0,
            activeBookCount = counts?.activeBookCount ?: 0,
            borrowingLimit = counts?.borrowingLimit,
            activeReservations = counts?.activeReservations ?: 0,
            unreadNotifications = counts?.unreadNotifications ?: 0,
            outstandingFines = counts?.outstandingFines ?: 0.0,
            clearanceStatus = counts?.clearanceStatus.orEmpty(),
            clearanceComputedStatus = counts?.clearanceComputedStatus,
            clearanceDeadlineAt = clearanceSchedule?.deadlineAt,
        ),
        currentLoan = currentLoan?.let {
            DashboardLoan(
                id = (it.id ?: 0L).toString(),
                title = it.title.orEmpty(),
                author = it.author.orEmpty(),
                barcode = it.barcode.orEmpty(),
                shelfLocation = it.shelfLocation.orEmpty(),
                status = it.status.orEmpty(),
                dueAt = it.dueAt.orEmpty(),
                coverUrl = cover(it.coverPath),
            )
        },
        reservation = reservation?.let {
            DashboardReservation(
                id = (it.id ?: 0L).toString(),
                title = it.title.orEmpty(),
                coverUrl = cover(it.coverPath),
                queuePosition = it.queuePosition ?: 0,
                status = it.status.orEmpty(),
                pickupDeadline = it.pickupDeadline?.takeIf(String::isNotBlank),
            )
        },
        printRequest = printRequest?.let {
            DashboardPrint(
                id = (it.id ?: 0L).toString(),
                fileName = it.fileName.orEmpty(),
                copies = it.copies ?: 0,
                printType = it.printType.orEmpty(),
                cost = it.cost ?: 0.0,
                status = it.status.orEmpty(),
            )
        },
        latestNotification = latestNotification?.let {
            DashboardNotice(id = (it.id ?: 0L).toString(), title = it.title.orEmpty(), message = it.message.orEmpty())
        },
        recentHistory = recentHistory.orEmpty().map {
            DashboardHistoryRow(
                id = (it.id ?: 0L).toString(),
                title = it.title.orEmpty(),
                coverUrl = cover(it.coverPath),
                status = it.status.orEmpty(),
                eventAt = it.eventAt.orEmpty(),
            )
        },
        recommendations = recommendations.orEmpty().map {
            DashboardRecommendation(
                id = (it.id ?: 0L).toString(),
                title = it.title.orEmpty(),
                author = it.author.orEmpty(),
                availableCopies = it.availableCopies ?: 0,
                coverUrl = cover(it.coverPath),
            )
        },
    )
}

/** The web's limitNote: slots left under the borrowing limit, or no limit for faculty. */
fun limitNote(limit: Int?, activeLoans: Int): String {
    if (limit == null) return "No fixed borrowing limit"
    val left = maxOf(0, limit - activeLoans)
    return "$left slot${if (left == 1) "" else "s"} remaining"
}

fun reservationNote(status: String?, activeReservations: Int): String = when {
    status == "ready_for_pickup" -> "Ready for pickup"
    activeReservations > 0 -> "Active in queue"
    else -> "No active requests"
}

fun unreadNote(count: Int): String = if (count > 0) "Needs review" else "All caught up"

fun finesNote(amount: Double): String = if (amount > 0) "Settle before borrowing" else "All settled"

/** The web's `first`: the first word of the name, else "Library user". */
fun firstName(name: String?): String =
    name?.trim()?.split(Regex("\\s+"))?.firstOrNull()?.takeIf(String::isNotEmpty) ?: "Library user"

fun dashboardSubtitle(userType: UserType): String = when (userType) {
    UserType.FACULTY -> "Manage your teaching loans, research access, print requests, and campus library status."
    UserType.STUDENT -> "Track your borrowing slots, reservations, fines, clearance standing, and today’s library hours."
}

/** Today's day in library time as the web counts it: 1 = Monday to 7 = Sunday. */
fun manilaToday(): Int = campusToday().dayOfWeek.value

/** "Open · 8:00 AM – 5:00 PM" or "Closed today" for [day] (1 = Monday to 7 = Sunday). */
fun todayChip(schedule: List<DashboardDay>, day: Int): String {
    val today = schedule.firstOrNull { it.day == day }
    return if (today?.isOpen == true) {
        "Open · ${formatManilaTime12(today.opensAt)} – ${formatManilaTime12(today.closesAt)}"
    } else {
        "Closed today"
    }
}
