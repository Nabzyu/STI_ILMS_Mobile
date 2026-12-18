package com.example.stismartlib.data

import com.example.stismartlib.data.models.UserType
import com.example.stismartlib.network.ApiConfig
import com.example.stismartlib.network.coverImageUrl
import com.example.stismartlib.network.dto.UserDashboardDto
import com.example.stismartlib.ui.format.formatManilaDateTime
import com.example.stismartlib.ui.format.formatPeso
import com.example.stismartlib.ui.format.parseServerInstant
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException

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

data class DashboardOccupancy(val current: Int, val capacity: Int)

/** [date] is the server's date text, e.g. "2026-12-25". */
data class DashboardClosure(val date: String, val reason: String)

data class DashboardAnnouncement(val title: String, val message: String, val priority: String)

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
    val occupancy: DashboardOccupancy? = null,
    val nextClosure: DashboardClosure? = null,
    val announcement: DashboardAnnouncement? = null,
    /** The web opens the payload's map path when set; the app only keeps the label rule and opens its own floor plan. */
    val hasMapPath: Boolean = false,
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
        occupancy = occupancy?.let { DashboardOccupancy(it.current ?: 0, it.capacity ?: 1) },
        nextClosure = profile?.nextClosure?.let { closure ->
            closure.date?.takeIf(String::isNotBlank)?.let { DashboardClosure(it, closure.reason.orEmpty()) }
        },
        announcement = announcement?.takeIf { !it.title.isNullOrBlank() || !it.message.isNullOrBlank() }?.let {
            DashboardAnnouncement(
                title = it.title.orEmpty(),
                message = it.message.orEmpty(),
                priority = it.priority?.takeIf(String::isNotBlank) ?: "Normal",
            )
        },
        hasMapPath = !profile?.mapPath.isNullOrBlank(),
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

/** The web's OccupancyGauge: red from 85%, amber from 60%, else green. */
fun occupancyTone(percent: Int): StatusTone = when {
    percent >= 85 -> StatusTone.Error
    percent >= 60 -> StatusTone.Warning
    else -> StatusTone.Success
}

fun occupancyLabel(percent: Int): String = when {
    percent >= 85 -> "Very busy"
    percent >= 60 -> "Moderate"
    else -> "Seats available"
}

private val DayNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

/** 1 = Monday to 7 = Sunday, as the web's dayNames. */
fun dayName(day: Int): String = DayNames.getOrElse(day - 1) { "" }

/** The web prints this with `formatPhDate(date, 'medium')`; text that is not a date is shown as it came. */
fun closureDateText(date: String): String =
    try {
        formatPhDate(LocalDate.parse(date.trim().take(10)), medium = true)
    } catch (_: DateTimeParseException) {
        date
    }

private fun isClearanceOverride(status: String, computedStatus: String?) =
    status == "Cleared" && computedStatus == "Not Cleared"

private fun isClearanceOverdue(status: String, deadlineAt: String?, now: Instant): Boolean {
    if (status == "Cleared") return false
    val deadline = parseServerInstant(deadlineAt) ?: return false
    return now.isAfter(deadline)
}

/** The web's clearanceLabel. */
fun clearanceLabel(status: String, computedStatus: String?, deadlineAt: String?, now: Instant = Instant.now()): String = when {
    isClearanceOverride(status, computedStatus) -> "Approved by override"
    status == "Cleared" -> "Requirements complete"
    isClearanceOverdue(status, deadlineAt, now) -> "Clearance overdue"
    else -> "Requirements to complete"
}

fun clearanceTone(status: String, deadlineAt: String?, now: Instant = Instant.now()): StatusTone = when {
    status == "Cleared" -> StatusTone.Success
    isClearanceOverdue(status, deadlineAt, now) -> StatusTone.Error
    else -> StatusTone.Warning
}

/**
 * The web's second clearance line. Its two fallbacks depend on whether the payload's `clearanceSchedule` is null (student)
 * or absent (faculty); Gson cannot tell them apart, so the role decides.
 */
fun clearanceLine(deadlineAt: String?, userType: UserType): String = when {
    !deadlineAt.isNullOrBlank() -> "Deadline: ${formatManilaDateTime(deadlineAt)}"
    userType == UserType.FACULTY -> "No schedule yet for clearance day."
    else -> "Keep your library obligations up to date."
}

private fun atBorrowLimit(borrowingLimit: Int?, activeBookCount: Int, cartCount: Int) =
    borrowingLimit != null && activeBookCount + cartCount >= borrowingLimit

/** The web's borrowBlockReason: unpaid fines first, then the borrowing limit; null when borrowing is open. */
fun borrowBlockReason(outstandingFines: Double, borrowingLimit: Int?, activeBookCount: Int, cartCount: Int): String? = when {
    outstandingFines > 0 -> "Settle your unpaid balance of ${formatPeso(outstandingFines)} before borrowing."
    atBorrowLimit(borrowingLimit, activeBookCount, cartCount) ->
        "Borrowing limit reached (${activeBookCount + cartCount} of $borrowingLimit)."
    else -> null
}

/** The longer wording of the web's banner above the recommendations. */
fun borrowBlockBanner(outstandingFines: Double, borrowingLimit: Int?, activeBookCount: Int, cartCount: Int): String? = when {
    outstandingFines > 0 -> "Settle your unpaid balance of ${formatPeso(outstandingFines)} before borrowing books."
    atBorrowLimit(borrowingLimit, activeBookCount, cartCount) ->
        "Borrowing limit reached (${activeBookCount + cartCount} of $borrowingLimit). " +
            "Return a book or remove an item from your cart to borrow another."
    else -> null
}

fun recommendationAddedNotice(title: String): String = "$title was added to your borrow cart."
