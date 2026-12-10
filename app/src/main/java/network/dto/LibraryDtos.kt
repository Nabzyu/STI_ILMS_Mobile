package com.example.stismartlib.network.dto

import com.google.gson.annotations.SerializedName

data class BookCatalogItemDto(
    val titleId: Int? = null,
    val title: String? = null,
    val author: String? = null,
    val isbn: String? = null,
    val publisher: String? = null,
    val publicationYear: Int? = null,
    val categoryId: Int? = null,
    val categoryName: String? = null,
    @SerializedName(value = "callNumber", alternate = ["call_number"])
    val callNumber: String? = null,
    val coverImagePath: String? = null,
    @SerializedName(value = "shelfLocation", alternate = ["shelf_location"])
    val shelfLocation: String? = null,
    val currentAvailabilityStatus: String? = null,
    val totalCopiesCount: Int? = null,
    val availableCopiesCount: Int? = null,
    val reservableMaterialId: Int? = null,
    val previewBarcode: String? = null,
    // Only the single-title overview carries these; the list reply leaves them out.
    val currentConditionStatus: String? = null,
    val borrowedCopiesCount: Int? = null,
    val reservedCopiesCount: Int? = null,
    val copies: List<BookCopyDto>? = null,
)

data class BookCopyDto(
    val copyId: Long? = null,
    val accessionNumber: String? = null,
    val barcode: String? = null,
    val availability: String? = null,
    val condition: String? = null,
    val shelf: String? = null,
    val deweyCode: String? = null,
    val deweyDescription: String? = null,
)

/** `GET api/public/catalog/titles/{id}`: the web's catalog record; counts can arrive as quoted numbers. */
data class PublicTitleDto(
    val id: Int? = null,
    val kind: String? = null,
    val copyrightYear: Int? = null,
    val edition: String? = null,
    val pages: Int? = null,
    val resourceType: String? = null,
    val programs: List<NamedDto>? = null,
    val courses: List<NamedDto>? = null,
    val synopsis: String? = null,
    val glossary: String? = null,
    val copyCount: Int? = null,
    val borrowed: Int? = null,
    val reserved: Int? = null,
    val available: Int? = null,
    val copies: List<PublicTitleCopyDto>? = null,
    val files: List<PublicTitleFileDto>? = null,
)

data class NamedDto(val name: String? = null)

data class PublicTitleCopyDto(
    val id: Int? = null,
    val accession: String? = null,
    val barcode: String? = null,
    val shelf: String? = null,
    val shelfColumn: Int? = null,
    val shelfRow: Int? = null,
    val condition: String? = null,
    val availability: String? = null,
    val deweyCode: String? = null,
    val deweyDescription: String? = null,
)

data class PublicTitleFileDto(val id: Int? = null, val name: String? = null)

data class ResearchCatalogItemDto(
    val titleId: Int? = null,
    val researchRecordId: Int? = null,
    val researchCode: String? = null,
    val title: String? = null,
    val authors: String? = null,
    val adviser: String? = null,
    val department: String? = null,
    val publicationYear: Int? = null,
    @SerializedName(value = "shelfLocation", alternate = ["shelf_location"])
    val shelfLocation: String? = null,
    @SerializedName("abstract") val abstractText: String? = null,
    val keywords: String? = null,
    val accessStatus: String? = null,
)

data class BorrowingHistoryDataDto(
    val summary: BorrowingSummaryDto? = null,
    val items: List<BorrowingItemDto>? = null,
    val pagination: PaginationDto? = null,
)

data class BorrowingSummaryDto(
    val activeLoans: Int? = null,
    val activeReservations: Int? = null,
    val loanLimit: Int? = null,
    val remainingLoanSlots: Int? = null,
    val nextDueAt: String? = null,
    val dueCutoffLabel: String? = null,
)

/** `GET catalog/copies/{barcode}`: one physical copy; `barcodeImageData` is an SVG data URI. */
data class CatalogCopyDto(
    val accessionNumber: String? = null,
    val barcode: String? = null,
    val shelfLocation: String? = null,
    val conditionStatus: String? = null,
    val barcodeImageData: String? = null,
)

/** `GET dashboard` (Student/Faculty): the web's `UserDashboardData`. Every field is optional so a partial reply still parses; the account's school ID is already in the session and is not parsed again. */
data class UserDashboardDto(
    val clearanceSchedule: DashboardClearanceScheduleDto? = null,
    val generatedAt: String? = null,
    val user: DashboardUserDto? = null,
    val profile: DashboardProfileDto? = null,
    val summary: DashboardSummaryCountsDto? = null,
    val occupancy: OccupancyDto? = null,
    val announcement: AnnouncementDto? = null,
    val currentLoan: DashboardLoanDto? = null,
    val reservation: DashboardReservationDto? = null,
    val printRequest: DashboardPrintDto? = null,
    val latestNotification: DashboardNotificationDto? = null,
    val recentHistory: List<DashboardHistoryDto>? = null,
    val recommendations: List<DashboardRecommendationDto>? = null,
)

data class DashboardClearanceScheduleDto(val deadlineAt: String? = null)

data class DashboardUserDto(val name: String? = null, val program: String? = null, val role: String? = null)

data class DashboardProfileDto(
    val name: String? = null,
    val seatCapacity: Int? = null,
    val mapPath: String? = null,
    val schedule: List<DashboardDayDto>? = null,
    val nextClosure: DashboardClosureDto? = null,
)

/** `day` is 1 = Monday to 7 = Sunday. */
data class DashboardDayDto(
    val day: Int? = null,
    val isOpen: Boolean? = null,
    val opensAt: String? = null,
    val closesAt: String? = null,
)

data class DashboardClosureDto(val date: String? = null, val reason: String? = null)

data class DashboardSummaryCountsDto(
    val activeLoans: Int? = null,
    val activeBookCount: Int? = null,
    val borrowingLimit: Int? = null,
    val activeReservations: Int? = null,
    val unreadNotifications: Int? = null,
    val outstandingFines: Double? = null,
    val clearanceStatus: String? = null,
    val clearanceComputedStatus: String? = null,
)

data class DashboardLoanDto(
    val id: Long? = null,
    val title: String? = null,
    val author: String? = null,
    val barcode: String? = null,
    val shelfLocation: String? = null,
    val status: String? = null,
    val dueAt: String? = null,
    val coverPath: String? = null,
)

data class DashboardReservationDto(
    val id: Long? = null,
    val title: String? = null,
    val coverPath: String? = null,
    val queuePosition: Int? = null,
    val status: String? = null,
    val pickupDeadline: String? = null,
)

data class DashboardPrintDto(
    val id: Long? = null,
    val fileName: String? = null,
    val copies: Int? = null,
    val printType: String? = null,
    val cost: Double? = null,
    val status: String? = null,
    val createdAt: String? = null,
)

data class DashboardNotificationDto(
    val id: Long? = null,
    val title: String? = null,
    val message: String? = null,
    val type: String? = null,
    val actionPath: String? = null,
    val createdAt: String? = null,
)

data class DashboardHistoryDto(
    val id: Long? = null,
    val title: String? = null,
    val coverPath: String? = null,
    val status: String? = null,
    val eventAt: String? = null,
)

data class DashboardRecommendationDto(
    val id: Long? = null,
    val title: String? = null,
    val author: String? = null,
    val availableCopies: Int? = null,
    val coverPath: String? = null,
)

data class OccupancyDto(val current: Int? = null, val capacity: Int? = null)

data class AnnouncementDto(
    val id: Long? = null,
    val title: String? = null,
    val message: String? = null,
    val priority: String? = null,
    val publishedAt: String? = null,
)

/** `GET borrow/cart-state`: titles with an active loan or request, plus outstanding unpaid balance. */
data class CartStateDto(
    val activeTitleIds: List<Long>? = null,
    val outstandingBalance: Double? = null,
)

/** `GET borrowing/my-books`: the same row shape as borrowing history. */
data class MyBooksDto(val items: List<BorrowingItemDto>? = null)

data class BorrowingItemDto(
    val transactionId: Int? = null,
    val titleId: Int? = null,
    val title: String? = null,
    val author: String? = null,
    val borrowDate: String? = null,
    val dueDate: String? = null,
    val returnDate: String? = null,
    val status: String? = null,
    val lostReportStatus: String? = null,
    val coverImagePath: String? = null,
    val renewalCount: Int? = null,
    val maxRenewals: Int? = null,
    val canRequestRenewal: Boolean? = null,
)

data class ReservationItemDto(
    val reservationId: Int? = null,
    val titleId: Int? = null,
    val title: String? = null,
    val author: String? = null,
    val coverImagePath: String? = null,
    val queuePosition: Int? = null,
    val status: String? = null,
    val reservedAt: String? = null,
    val pickupDeadline: String? = null,
    val scheduledPickupDate: String? = null,
    val waitingExpiresAt: String? = null,
    val requestKind: String? = null,
    val statusLabel: String? = null,
    val instructions: String? = null,
    val conditionStatus: String? = null,
    val accessionNumber: String? = null,
    val barcode: String? = null,
    val emailStatus: String? = null,
    val events: List<ReservationEventDto>? = null,
)

data class ReservationEventDto(val status: String? = null, val at: String? = null)

data class ReserveRequestDto(
    @SerializedName("bookTitleId") val bookTitleId: Int,
    val requestId: String? = null,
)

data class ReserveResultDto(
    val reservationId: Int? = null,
    val queuePosition: Int? = null,
    val status: String? = null,
)

data class FineListDto(
    val items: List<FineObligationDto>? = null,
    val summary: FineSummaryDto? = null,
)

/** One payment receipt nested under `GET user/service-charges` (`ServiceChargeDto.receipts`). */
data class ServiceChargeReceiptDto(
    val servicePaymentId: Long? = null,
    val receiptNumber: String? = null,
    val amountPaid: Double? = null,
    val status: String? = null,
    val receivedAt: String? = null,
)

/** `GET user/service-charges` row. The account's own name and school ID are not parsed. */
data class ServiceChargeDto(
    val chargeId: Long? = null,
    val description: String? = null,
    val assessed: Double? = null,
    val paid: Double? = null,
    val balance: Double? = null,
    val status: String? = null,
    val receipts: List<ServiceChargeReceiptDto>? = null,
)

/** The server's totals for the whole fines list (the web's `FineList.summary`); waived is not shown. */
data class FineSummaryDto(
    val assessed: Double? = null,
    val outstanding: Double? = null,
    val collected: Double? = null,
)

data class FineObligationDto(
    val id: String? = null,
    val fineId: Int? = null,
    val type: String? = null,
    val typeLabel: String? = null,
    val title: String? = null,
    val reason: String? = null,
    val assessed: Double? = null,
    val paid: Double? = null,
    val adjusted: Double? = null,
    val balance: Double? = null,
    val status: String? = null,
    val occurredAt: String? = null,
    val lostBookReportId: Int? = null,
    val paymentAllowed: Boolean? = null,
    val localPaymentId: String? = null,
)

/** `GET fines/receipts` row: a cash payment recorded at the library counter. */
data class FineReceiptDto(
    val receiptId: Long? = null,
    val receiptNumber: String? = null,
    val amountReceived: Double? = null,
    val paymentMethod: String? = null,
    val receivedAt: String? = null,
    val status: String? = null,
)

/** `GET notifications/schedule`. Days are 1 = Monday … 7 = Sunday; times look like "08:00:00". */
data class LibraryScheduleDto(
    val timezone: String? = null,
    val weekly: List<WeeklyHoursDto>? = null,
    val upcomingClosures: List<LibraryClosureDto>? = null,
)

data class WeeklyHoursDto(
    val dayOfWeek: Int? = null,
    val isOpen: Boolean? = null,
    val opensAt: String? = null,
    val closesAt: String? = null,
)

data class LibraryClosureDto(
    val date: String? = null,
    val reason: String? = null,
    val startsAt: String? = null,
    val endsAt: String? = null,
)

/** `GET api/v1/borrowing-schedules/dates`: server-calculated open pickup dates through semester end. */
data class BorrowingScheduleDatesDto(
    val available: Boolean? = null,
    val dates: List<String>? = null,
    val semesterEnd: String? = null,
)

/** `GET api/v1/borrowing-schedules`, `POST`, and `PUT .../cancel` row. */
data class BorrowingScheduleDto(
    val scheduleId: Int? = null,
    val titleId: Int? = null,
    val title: String? = null,
    val pickupDate: String? = null,
    val status: String? = null,
    val reservationId: Int? = null,
    val reason: String? = null,
)

/** `POST api/v1/borrowing-schedules` request body. */
data class CreateBorrowingScheduleRequest(
    val titleId: Int,
    val pickupDate: String,
    val clientRequestId: String,
)

data class NotificationListDto(
    val items: List<NotificationItemDto>? = null,
    val unreadCount: Int? = null,
)

data class NotificationItemDto(
    val notificationId: Int? = null,
    val title: String? = null,
    val body: String? = null,
    val type: String? = null,
    val priority: String? = null,
    val isRead: Boolean? = null,
    val createdAt: String? = null,
    @SerializedName(value = "actionPath", alternate = ["action_path"])
    val actionPath: String? = null,
)

data class PrintRequestDto(
    @SerializedName(value = "request_id", alternate = ["requestId"])
    val requestId: Int? = null,
    @SerializedName(value = "file_name", alternate = ["fileName"])
    val fileName: String? = null,
    @SerializedName(value = "number_of_copies", alternate = ["numberOfCopies"])
    val numberOfCopies: Int? = null,
    @SerializedName(value = "print_type", alternate = ["printType"])
    val printType: String? = null,
    @SerializedName(value = "paper_size", alternate = ["paperSize"])
    val paperSize: String? = null,
    @SerializedName(value = "page_count", alternate = ["pageCount"])
    val pageCount: Int? = null,
    @SerializedName(value = "calculated_cost", alternate = ["calculatedCost"])
    val calculatedCost: Double? = null,
    @SerializedName(value = "payment_status", alternate = ["paymentStatus"])
    val paymentStatus: String? = null,
    @SerializedName(value = "job_status", alternate = ["jobStatus"])
    val jobStatus: String? = null,
    @SerializedName(value = "created_at", alternate = ["createdAt"])
    val createdAt: String? = null,
)

data class BorrowSubmitRequest(
    @SerializedName("title_ids") val titleIds: List<Int>,
    val requestId: String? = null,
)

data class CancelBorrowRequestDto(
    val reason: String? = null,
)

/** `POST borrowing/{id}/renewals` body: the key alone; the server refuses any note from students and faculty. */
data class RenewalRequestDto(val requestKey: String)

data class RenewalBlockerDto(
    val code: String? = null,
    val message: String? = null,
)

/** `GET borrowing/{id}/renewals/preflight`; a null [maxRenewals] means unlimited. */
data class RenewalPreflightDto(
    val currentDueAt: String? = null,
    val proposedDueAt: String? = null,
    val renewalCount: Int? = null,
    val maxRenewals: Int? = null,
    val blockers: List<RenewalBlockerDto>? = null,
    val canRequestRenewal: Boolean? = null,
)

/** `POST borrowing/{id}/renewals` reply: status is "Approved" or "Rejected"; both come as HTTP 200. */
data class RenewalDecisionDto(
    val status: String? = null,
    val decisionSummary: String? = null,
    val newDueAt: String? = null,
    val blockers: List<RenewalBlockerDto>? = null,
)

data class BorrowRequestReceiptDto(
    val requestGroupId: String? = null,
    val status: String? = null,
    val instructions: String? = null,
    val items: List<BorrowReceiptItemDto>? = null,
)

data class BorrowReceiptItemDto(
    val titleId: Int? = null,
    val reservationId: Int? = null,
    val title: String? = null,
    val statusLabel: String? = null,
)

data class AttendancePassDto(
    val profile: AttendanceProfileDto? = null,
    val summary: AttendanceSummaryDto? = null,
    val history: List<AttendanceHistoryRowDto>? = null,
)

data class AttendanceProfileDto(
    val userId: Int? = null,
    val schoolId: String? = null,
    val name: String? = null,
    val role: String? = null,
    val program: String? = null,
    val section: String? = null,
)

data class AttendanceSummaryDto(
    val visitsThisMonth: Int? = null,
    val todayCheckIn: String? = null,
    val commonPurpose: String? = null,
)

/** A row of `history` on GET attendance/pass: snake_case straight from SQL, newest first. */
data class AttendanceHistoryRowDto(
    @SerializedName("log_id") val logId: Int? = null,
    @SerializedName("attendance_date") val attendanceDate: String? = null,
    @SerializedName("time_in") val timeIn: String? = null,
    @SerializedName("time_out") val timeOut: String? = null,
    @SerializedName("checkout_source") val checkoutSource: String? = null,
    val purpose: String? = null,
    val presence: String? = null,
)

/** `meta.viewer` on `GET catalog/books`: the borrowing-policy limit and current commitments. */
data class CatalogViewerDto(
    val role: String? = null,
    val activeBookCount: Int? = null,
    /** Null means no limit (faculty under the default policy). */
    val bookLimit: Int? = null,
)

data class BookCategoryDto(
    val categoryId: Int? = null,
    val categoryName: String? = null,
)

/** A row of `GET borrowing/in-library`: an on-site use assigned at the desk. */
data class InLibraryUseDto(
    @SerializedName("use_id") val useId: Long? = null,
    val status: String? = null,
    @SerializedName("started_at") val startedAt: String? = null,
    @SerializedName("hand_back_by") val handBackBy: String? = null,
    @SerializedName("ended_at") val endedAt: String? = null,
    val title: String? = null,
    val barcode: String? = null,
)
