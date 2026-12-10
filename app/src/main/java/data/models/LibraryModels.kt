package com.example.stismartlib.data.models

import android.graphics.Bitmap
import java.time.DayOfWeek
import java.time.LocalDate

data class Book(
    val id: String,
    val title: String,
    val author: String,
    val isbn: String,
    val category: String,
    val yearPublished: Int,
    val publisher: String,
    val shelfLocation: String,
    val availableCopies: Int,
    val totalCopies: Int,
    val description: String,
    val coverColor: Long = 0xFF0B5EA2,
    val callNumber: String = "",
    /** A physical copy's barcode for copy details; null when the title has no copy. */
    val previewBarcode: String? = null,
    /** Absolute cover image URL, or null to show the initials. */
    val coverImageUrl: String? = null,
    // The next five come only from the single-title overview; list copies leave them empty.
    val borrowedCopies: Int = 0,
    val reservedCopies: Int = 0,
    val conditionStatus: String? = null,
    val availabilityStatus: String = "",
    val copies: List<BookCopy> = emptyList(),
)

/** One physical copy of a title, as the book overview lists it. */
data class BookCopy(
    val id: String,
    val accession: String,
    val barcode: String,
    val availability: String,
    val condition: String,
    val shelf: String,
    val deweyCode: String?,
    val deweyDescription: String?,
)

/** The web's public catalog record behind "Catalog information & digital books". */
data class CatalogDetails(
    val kind: String,
    val copyrightYear: Int?,
    val edition: String?,
    val pages: Int?,
    val resourceType: String?,
    val programs: List<String>,
    val courses: List<String>,
    val synopsis: String,
    val glossary: String,
    val copyCount: Int,
    val available: Int,
    val copies: List<CatalogDetailsCopy>,
    val files: List<CatalogDetailsFile>,
)

data class CatalogDetailsCopy(
    val id: Int,
    val accession: String,
    val shelf: String,
    val shelfColumn: Int?,
    val shelfRow: Int?,
    val availability: String,
    val deweyCode: String?,
    val deweyDescription: String?,
)

data class CatalogDetailsFile(val id: Int, val name: String)

/** "A-1, Column 2, Row 3 · Available"; the web defaults a missing column or row to 1. */
fun catalogCopyLocation(shelf: String, column: Int?, row: Int?, availability: String): String =
    "$shelf, Column ${column ?: 1}, Row ${row ?: 1} · $availability"

/** "1st · 464 pages"; blanks read "Not recorded" and "Unknown" as on the web. */
fun catalogEditionLine(edition: String?, pages: Int?): String =
    "${edition?.takeIf { it.isNotBlank() } ?: "Not recorded"} · ${pages ?: "Unknown"} pages"

/** A digital file's public link, built only from the configured base and a positive id, never a server string. */
fun catalogFileUrl(fileId: Int, baseUrl: String): String? =
    fileId.takeIf { it > 0 }?.let { "${baseUrl.trimEnd('/')}/api/public/catalog/files/$it" }

data class PrintReceipt(
    val id: String,
    val receiptNumber: String,
    val verificationCode: String,
    val fileName: String,
    val amountReceived: Double,
    val printType: String,
    val paperSize: String,
    val copies: Int,
    val pageCount: Int,
    val receivedAt: String,
    val receivedBy: String,
    val status: String,
)

data class Research(
    val id: String,
    val title: String,
    val author: String,
    val category: String,
    val yearPublished: Int,
    val abstract: String,
    val shelfLocation: String,
    val schoolName: String = "STI College",
    val coverColor: Long = 0xFF0F766E,
    val adviser: String = "",
    /** The server's raw department; [category] falls back to "Research" when it is blank. */
    val department: String = "",
)

data class BorrowingRecord(
    val id: String,
    val book: Book,
    val borrowDate: String,
    val dueDate: String,
    val returnDate: String?,
    val borrowStatus: BorrowStatus,
    val fineStatus: FineStatus,
    val lostReportStatus: String? = null,
    val renewalCount: Int? = null,
    val maxRenewals: Int? = null,
    val canRequestRenewal: Boolean = false,
) {
    /** The server's lost-report status wins over the loan status, as on the web. */
    val statusLabel: String get() = lostReportStatus?.takeIf { it.isNotBlank() } ?: borrowStatus.label

    /** Report lost is offered once: only for a live loan with no lost report yet. */
    val canReportLost: Boolean
        get() = (borrowStatus == BorrowStatus.BORROWED || borrowStatus == BorrowStatus.OVERDUE) &&
            lostReportStatus.isNullOrBlank()

    /** Renew follows the server's flag only; the app never re-derives eligibility. */
    val canRenew: Boolean get() = borrowStatus == BorrowStatus.BORROWED && canRequestRenewal
}

/** Server-side loan counts for the history stat cards; null limit means unlimited. */
data class BorrowingSummary(
    val activeLoans: Int?,
    val loanLimit: Int?,
    val remainingLoanSlots: Int?,
    val nextDueAt: String?,
    val dueCutoffLabel: String?,
)

data class RenewalBlocker(val code: String, val message: String)

/** The server's view of a renewal before it is asked for; a null [maxRenewals] means unlimited. */
data class RenewalPreflight(
    val currentDueAt: String?,
    val proposedDueAt: String?,
    val renewalCount: Int?,
    val maxRenewals: Int?,
    val blockers: List<RenewalBlocker>,
    val canRequestRenewal: Boolean,
)

data class RenewalDecision(
    val status: String,
    val decisionSummary: String?,
    val newDueAt: String?,
    val blockers: List<RenewalBlocker>,
) {
    /** Anything but "Approved", including blank or unknown, is a refusal; the server sends Rejected, not Denied. */
    val approved: Boolean get() = status.equals("Approved", ignoreCase = true)
}

enum class BorrowStatus(val label: String) {
    PENDING("Pending"),
    BORROWED("Borrowed"),
    RETURNED("Returned"),
    OVERDUE("Overdue"),
    CANCELLED("Cancelled"),
}

enum class FineStatus(val label: String) {
    NONE("No Fine"),
    UNPAID("Unpaid"),
    PAID("Paid"),
}

data class FineRecord(
    val id: String,
    val bookTitle: String,
    val amount: Double,
    val reason: String,
    val dateIssued: String,
    val paymentStatus: FineStatus,
    val paymentDate: String?,
    val type: String = "",
    val assessed: Double = amount,
    /** The server's payments only, as the web "Payments applied" column; waivers are in [adjusted]. */
    val paid: Double = 0.0,
    val adjusted: Double = 0.0,
    val balance: Double = 0.0,
    val typeLabel: String = "",
    val statusLabel: String = "",
    /** The server's raw timestamp, formatted by the screen in library time. */
    val occurredAt: String? = null,
    val fineId: Int? = null,
    val lostBookReportId: Int? = null,
    val paymentAllowed: Boolean = false,
    val localPaymentId: String? = null,
)

/** The server's fines totals, as the web's three stat cards show them. */
data class FineSummary(val assessed: Double, val outstanding: Double, val collected: Double)

/** Official receipt attached to an "Other service charges" row. */
data class ServiceChargeReceipt(
    val servicePaymentId: Long,
    val receiptNumber: String,
    val amountPaid: Double,
    val status: String,
    val receivedAt: String?,
)

/** One row of the web's "Other service charges" table. */
data class ServiceCharge(
    val id: String,
    val description: String,
    val assessed: Double,
    val paid: Double,
    val balance: Double,
    val status: String,
    val receipts: List<ServiceChargeReceipt> = emptyList(),
)

/** Official receipt for a cash payment of fines or replacement charges. */
data class FineReceipt(
    val id: String,
    val number: String,
    val amount: Double,
    val method: String,
    /** ISO date (yyyy-MM-dd). */
    val receivedOn: String,
    val status: String,
) {
    val isReversed: Boolean get() = status.equals("Reversed", ignoreCase = true) || status.equals("Void", ignoreCase = true)
}

data class Reservation(
    val id: String,
    val book: Book,
    val queuePosition: Int,
    val dateReserved: String,
    val status: String = "pending",
    val pickupDeadline: String? = null,
    val scheduledPickupDate: String? = null,
    val waitingExpiresAt: String? = null,
    val requestKind: String? = null,
    val serverStatusLabel: String? = null,
    val instructions: String? = null,
    val conditionStatus: String? = null,
    val accessionNumber: String? = null,
    val barcode: String? = null,
    val emailDelayed: Boolean = false,
    val events: List<ReservationEvent> = emptyList(),
) {
    private val normalizedStatus: String get() = status.lowercase().replace(' ', '_')

    val isCartHandover: Boolean get() = requestKind.equals("CartHandover", ignoreCase = true)

    val isActiveRequest: Boolean
        get() = normalizedStatus in setOf("pending", "approved", "ready_for_pickup")

    val isHistoryRequest: Boolean
        get() = normalizedStatus in setOf("claimed", "cancelled", "expired")

    val isCancellable: Boolean
        get() = isActiveRequest

    /** Web rule: the server's label wins; a waiting request reads "Waiting for a copy" until a copy is assigned. */
    val statusBadgeLabel: String
        get() = serverStatusLabel?.takeIf { it.isNotBlank() }
            ?: when {
                !isCartHandover && normalizedStatus == "pending" -> "Waiting for a copy"
                normalizedStatus == "approved" ->
                    if (barcode.isNullOrBlank()) "Waiting for a copy" else "Preparing"
                else -> reservationStageLabel(status)
            }

    val showsQueuePosition: Boolean get() = !isCartHandover && normalizedStatus == "pending"

    val showsPickupTimerNotStarted: Boolean
        get() = pickupDeadline == null && isCancellable && !isCartHandover

    val instructionsText: String
        get() = instructions?.takeIf { it.isNotBlank() }
            ?: if (statusBadgeLabel == "Preparing") {
                "Staff are preparing your copy. Wait for the Ready for pickup notice."
            } else {
                "Check this page for request updates."
            }

    val isReadyForPickup: Boolean
        get() = normalizedStatus == "ready_for_pickup"
}

data class ReservationEvent(val status: String, val at: String?)

/** Server-calculated open pickup dates for scheduled borrowing (`GET api/v1/borrowing-schedules/dates`). */
data class BorrowingScheduleDates(
    val available: Boolean,
    val dates: List<String>,
    val semesterEnd: String?,
)

/** A student or faculty scheduled borrowing request (`GET api/v1/borrowing-schedules`). */
data class BorrowingSchedule(
    val id: String,
    val titleId: String,
    val title: String,
    val pickupDate: String,
    val status: String,
    val reservationId: String? = null,
    val reason: String? = null,
) {
    val normalizedStatus: String get() = status.trim().lowercase()

    val isPending: Boolean get() = normalizedStatus == "scheduled"

    val isPrepared: Boolean get() = normalizedStatus == "prepared"

    /** Matches `BorrowingSchedules.tsx:91` badge labels; an unknown status shows as itself, never as "Cancelled". */
    val statusBadgeLabel: String
        get() = when (normalizedStatus) {
            "scheduled" -> "Scheduled"
            "unfulfilled" -> "Unfulfilled"
            "cancelled" -> "Cancelled"
            "prepared" -> "Prepared"
            else -> normalizedStatus.replace('_', ' ').replaceFirstChar { it.uppercase() }.ifBlank { "Unknown" }
        }
}

/** Web stage names for a reservation status; an unmapped status reads as plain sentence text. */
fun reservationStageLabel(status: String): String = when (val key = status.lowercase().replace(' ', '_')) {
    "received" -> "Request received"
    "waiting" -> "Waiting for a copy"
    "preparing" -> "Preparing"
    "ready_for_pickup" -> "Ready for pickup"
    "claimed" -> "Collected"
    "cancelled" -> "Cancelled"
    "expired" -> "Expired"
    else -> key.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

data class NotificationItem(
    val id: String,
    val title: String,
    val message: String,
    val time: String,
    /** The server's type name, e.g. "Due Date"; it picks the icon and is shown in the row meta. */
    val type: String = "",
    val priority: String? = null,
    val isRead: Boolean = false,
    val actionPath: String? = null,
)

data class PrintRequest(
    val id: String,
    val fileName: String,
    val copies: Int,
    val printType: String,
    val isColored: Boolean,
    val note: String,
    val totalCost: Double,
    val amountPaid: Double,
    val status: PrintStatus,
    val dateSubmitted: String,
    val paymentStatus: String = "",
    val pageCount: Int = 0,
    val rowVersion: Int? = null,
    val pricingReviewState: String? = null,
    val serviceKind: String? = null,
    val outputMode: String? = null,
    val pricingSnapshot: PrintBill? = null,
    val pageFindings: List<PageFinding> = emptyList(),
    val balance: Double? = null,
    val preferredPaymentMethod: String = "Online",
    val pendingGcashSubmissionId: String? = null,
    val openRefundId: String? = null,
    val openRefundStatus: String? = null,
    val latestRefundId: String? = null,
    val latestRefundStatus: String? = null,
    val latestRefundNumber: String? = null,
    val latestRefundMethod: String? = null,
    val latestRefundHasProof: Boolean = false,
    val refundedAmount: Double? = null,
    val localPaymentId: String? = null,
    val printReceiptId: Int? = null,
    val receiptNumber: String? = null,
    val documentsExpiredAt: String? = null,
) {
    val canCancel: Boolean
        get() = status == PrintStatus.PENDING &&
            paymentStatus.equals("Unpaid", ignoreCase = true)
}

/** Borrower-visible printing refund record (`print_payment_refunds`, `main` migration 093). */
data class PrintingRefund(
    val refundId: String,
    val refundNumber: String?,
    val requestId: Int,
    val refundMethod: String,
    val refundAmountPhp: Double,
    val reason: String,
    val recipientGcashName: String?,
    val recipientGcashMobileMasked: String?,
    val refundStatus: String,
    val reviewNote: String?,
    val completionNote: String?,
    val gcashRefundReference: String?,
    val hasProofImage: Boolean,
    val version: Int,
    val createdAt: String?,
    val updatedAt: String?,
)

data class PrintQuote(
    val pageCount: Int,
    val totalSheets: Int,
    val calculatedCost: Double,
    val documentSha256: String,
    val printableFileName: String?,
    val analysisId: String = "",
    val settingsVersion: String = "",
    val paperBrandStockId: String = "0",
    val monoRate: String = "",
    val colorRate: String = "",
    val needsReview: Boolean = false,
    /** Minted once per quote so a retried submit of the same quote is idempotent on the server. */
    val requestKey: String = "",
    val pricing: PrintBill? = null,
    val pages: List<PageFinding> = emptyList(),
)

/** The server's price breakdown for a print job (web `PrintBill`); rates and amounts are centavos. */
data class PrintBill(
    val monoPages: Int,
    val colorPages: Int,
    val pageCount: Int,
    val baseCentavos: Long,
    val imageCentavos: Long,
    val totalCentavos: Long,
    val monoRateCentavos: Long,
    val colorRateCentavos: Long,
    val copies: Int,
)

/** What staff or the analyzer found on one page of a document. */
data class PageFinding(
    val page: Int,
    val hasImage: Boolean,
    val hasGraphics: Boolean,
    val hasColor: Boolean,
)

/** A paper size the print service offers, with its monochrome and colored page rates. */
data class PrintPaperOption(
    val paperSize: String,
    val monoRate: Double,
    val colorRate: Double,
)

data class ClearanceWindow(
    val id: Long,
    val group: String?,
    val startsAt: String,
    val endsAt: String,
)

data class ClearanceSchedule(
    val group: String?,
    val deadlineAt: String?,
    val windows: List<ClearanceWindow> = emptyList(),
)

data class ClearanceOverride(
    val status: String,
    val reason: String,
    val appliedBy: String,
    val appliedAt: String? = null,
    val expiresAt: String? = null,
)

data class ClearanceStanding(
    val isCleared: Boolean,
    val statusLabel: String,
    val reason: String,
    val checkedAt: String?,
    val activeLoans: Int,
    val unpaidOverdueFines: Double = 0.0,
    val unpaidReplacementCharges: Double,
    val totalOutstanding: Double,
    val loans: List<ClearanceLoanItem> = emptyList(),
    val fines: List<ClearanceFineItem> = emptyList(),
    val lostBooks: List<ClearanceLostBookItem> = emptyList(),
    val pendingReplacements: List<ClearanceLostBookItem> = emptyList(),
    val activeOverrideReason: String? = null,
    val activeOverride: ClearanceOverride? = null,
    val schedule: ClearanceSchedule? = null,
    /** Clearance deadline wording (see clearanceScheduleLine); null only for preview data. */
    val scheduleLine: String? = null,
    val pastDeadline: Boolean = false,
    val approvedOverride: Boolean = false,
    val headline: String = "",
    val hasLostAwaitingQuotation: Boolean = false,
)

data class ClearanceLoanItem(
    val title: String,
    val status: String,
    val dueAt: String?,
    val currentFine: Double,
    val transactionId: Int = 0,
    val accessionNumber: String? = null,
    val overdueHours: Int = 0,
)

data class ClearanceFineItem(
    val title: String,
    val amount: Double,
    val basis: String?,
    val overdueUnits: Double = 0.0,
    val rate: Double = 0.0,
    val notes: String? = null,
)

data class ClearanceLostBookItem(
    val title: String,
    val status: String,
    val replacementCharge: Double,
    val paymentStatus: String,
    val verifiedAt: String? = null,
    val replacementDueAt: String? = null,
)

/** One enabled custom lost-book settlement option (`main` migration 095). */
data class CustomSettlementOption(
    val id: String,
    val label: String,
    val description: String? = null,
    val enabled: Boolean = true,
)

/** Live library lost-book policy (`GET api/v1/clearance/lost-book-policy`). */
data class LostBookPolicy(
    val allowReplaceCopy: Boolean = true,
    val allowPayBookPrice: Boolean = true,
    val requireSameTitleEdition: Boolean = true,
    val replacementDeadlineDays: Int? = null,
    val allowSupplierQuotationFallback: Boolean = true,
    val borrowerInstructions: String? = null,
    val customSettlementOptions: List<CustomSettlementOption> = emptyList(),
    val updatedAt: String? = null,
)

enum class PrintStatus(val label: String) {
    PENDING("Pending"),
    PRINTING("Printing"),
    READY("Ready for Pickup"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled"),
}

data class CartItem(
    val book: Book,
    val isAvailable: Boolean,
)

enum class AddToCartResult {
    Success, AlreadyInCart, LimitReached
}

data class LibrarySession(
    val userType: UserType = UserType.STUDENT,
    val userName: String = "Student User",
    val schoolId: String = "",
    val accountId: Int = 0,
    val isAuthenticated: Boolean = false,
    /** The server requires a new password before anything else (temporary password, D-09). Lives in the session value so every sign-out resets it; never stored on disk. */
    val mustChangePassword: Boolean = false,
) {
    /** True when the account that started a request is still the one signed in, so its late reply may be written back. */
    fun isStillSignedInAs(startedForAccountId: Int): Boolean =
        isAuthenticated && accountId == startedForAccountId
}

enum class AvatarApprovalStatus(val label: String) {
    NONE("No photo"),
    PENDING("Pending approval"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    UNKNOWN("Unknown"),
}

data class UserProfile(
    val accountId: Int = 0,
    val schoolId: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val fullName: String = "",
    val email: String = "",
    val role: String = "",
    val programStrand: String = "",
    val yearGradeLevel: String = "",
    val status: String = "",
)

data class ProfileAvatar(
    val status: AvatarApprovalStatus = AvatarApprovalStatus.NONE,
    val imageUrl: String? = null,
    val rejectionReason: String? = null,
    val note: String? = null,
)

data class AttendanceVisit(
    val date: String,
    val purpose: String,
    val timeIn: String,
    val timeOut: String,
    val checkoutNote: String?,
    val status: String,
)

data class AttendancePass(
    val schoolId: String,
    val fullName: String,
    val role: String,
    val visitsThisMonth: Int = 0,
    val todayCheckIn: String? = null,
    val commonPurpose: String? = null,
    val qrBitmap: Bitmap? = null,
    val history: List<AttendanceVisit> = emptyList(),
)

fun Book.availabilityLabel(): String =
    if (availableCopies > 0) "$availableCopies of $totalCopies available" else "Unavailable"

/** The borrowing-policy view the catalog returns: active loans plus requests, and the role's limit. */
data class CatalogViewer(
    val activeBookCount: Int,
    /** Null means no limit. */
    val bookLimit: Int?,
) {
    val atLimit: Boolean get() = bookLimit != null && activeBookCount >= bookLimit
}

data class BookCategory(val id: Int, val name: String)

/** An on-site use of a copy, assigned at the desk; separate from take-home loans. */
data class InLibraryUse(
    val id: String,
    val title: String,
    val barcode: String,
    val status: String,
    val handBackBy: String,
) {
    /** The web shows "Review" as a missing hand-back the borrower should sort out at the desk. */
    val statusLabel: String
        get() = if (status.equals("Review", ignoreCase = true)) {
            "Hand-back missing — contact the library"
        } else {
            status
        }
}

/** A title in the user's borrowed collection, with its most recent loan. Dates are yyyy-MM-dd. */
data class MyBook(
    val key: String,
    val title: String,
    val author: String,
    val status: String,
    val borrowedOn: String,
    val dueOn: String?,
    val returnedOn: String?,
)

/** Library opening hours and posted closures, in campus time (Asia/Manila). */
data class LibrarySchedule(
    val weekly: List<DayHours>,
    val closures: List<LibraryClosure>,
) {
    fun hoursFor(day: DayOfWeek): DayHours? = weekly.firstOrNull { it.day == day }
}

data class DayHours(val day: DayOfWeek, val isOpen: Boolean, val opensAt: String?, val closesAt: String?) {
    /** "08:00 – 17:00", or "Closed". */
    val label: String
        get() = if (isOpen && opensAt != null && closesAt != null) "${opensAt.take(5)} – ${closesAt.take(5)}" else "Closed"
}

data class LibraryClosure(
    val date: LocalDate,
    val reason: String,
    val startsAt: String? = null,
    val endsAt: String? = null,
)

/** Emailed-code challenge returned by `/auth/login` for Student and Faculty accounts. */
data class LoginChallenge(
    val challengeId: String,
    val emailHint: String,
    val expiresInSeconds: Int,
    val resendAfterSeconds: Int,
)

/** What a sign-in step produced: either a code to enter, or a usable session. */
sealed interface LoginStep {
    data class CodeRequired(val challenge: LoginChallenge) : LoginStep
    data class Authenticated(
        val token: String,
        val accountId: Int,
        val schoolId: String,
        val fullName: String,
        val role: String,
        val refreshToken: String? = null,
        val expiresInSeconds: Int? = null,
        val mustChangePassword: Boolean = false,
    ) : LoginStep

    /** Another session for this account is still live; [switchToken] ends it and signs in here. */
    data class DeviceSwitchRequired(val switchToken: String) : LoginStep
}

/** Result the login screen acts on. */
sealed interface LoginOutcome {
    data object SignedIn : LoginOutcome
    data class CodeRequired(val challenge: LoginChallenge) : LoginOutcome
    data class DeviceSwitchRequired(val switchToken: String) : LoginOutcome
}

/** Student account activation state, from `GET /auth/roster-registration`. */
enum class ActivationAvailability { Open, Closed, Unavailable }
