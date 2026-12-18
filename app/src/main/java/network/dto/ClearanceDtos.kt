package com.example.stismartlib.network.dto

import com.google.gson.annotations.SerializedName

data class ClearanceRecordDto(
    val student: ClearanceStudentDto? = null,
    val status: String? = null,
    @SerializedName(value = "computed_status", alternate = ["computedStatus"])
    val computedStatus: String? = null,
    val reason: String? = null,
    @SerializedName(value = "checked_at", alternate = ["checkedAt"])
    val checkedAt: String? = null,
    val summary: ClearanceSummaryDto? = null,
    val loans: List<ClearanceLoanDto>? = null,
    val fines: List<ClearanceFineDto>? = null,
    @SerializedName(value = "lost_books", alternate = ["lostBooks"])
    val lostBooks: List<ClearanceLostBookDto>? = null,
    /** Absent on servers before the library revision; null when no schedule is set. */
    val schedule: ClearanceScheduleDto? = null,
    @SerializedName(value = "active_override", alternate = ["activeOverride"])
    val activeOverride: ClearanceOverrideDto? = null,
)

data class ClearanceStudentDto(
    @SerializedName(value = "user_id", alternate = ["userId"])
    val userId: Int? = null,
    @SerializedName(value = "school_id", alternate = ["schoolId"])
    val schoolId: String? = null,
    val name: String? = null,
    val program: String? = null,
    val section: String? = null,
    @SerializedName(value = "account_status", alternate = ["accountStatus"])
    val accountStatus: String? = null,
)

data class ClearanceSummaryDto(
    @SerializedName(value = "active_loans", alternate = ["activeLoans"])
    val activeLoans: Int? = null,
    @SerializedName(value = "unpaid_overdue_fines", alternate = ["unpaidOverdueFines"])
    val unpaidOverdueFines: Double? = null,
    @SerializedName(value = "unpaid_replacement_charges", alternate = ["unpaidReplacementCharges"])
    val unpaidReplacementCharges: Double? = null,
    @SerializedName(value = "total_outstanding", alternate = ["totalOutstanding"])
    val totalOutstanding: Double? = null,
    @SerializedName(value = "block_count", alternate = ["blockCount"])
    val blockCount: Int? = null,
)

data class ClearanceLoanDto(
    @SerializedName(value = "transaction_id", alternate = ["transactionId"])
    val transactionId: Int? = null,
    val title: String? = null,
    @SerializedName(value = "accession_number", alternate = ["accessionNumber"])
    val accessionNumber: String? = null,
    val status: String? = null,
    @SerializedName(value = "borrowed_at", alternate = ["borrowedAt"])
    val borrowedAt: String? = null,
    @SerializedName(value = "due_at", alternate = ["dueAt"])
    val dueAt: String? = null,
    @SerializedName(value = "overdue_hours", alternate = ["overdueHours"])
    val overdueHours: Int? = null,
    @SerializedName(value = "current_fine", alternate = ["currentFine"])
    val currentFine: Double? = null,
)

data class ClearanceFineDto(
    @SerializedName(value = "fine_id", alternate = ["fineId"])
    val fineId: Int? = null,
    @SerializedName(value = "transaction_id", alternate = ["transactionId"])
    val transactionId: Int? = null,
    val title: String? = null,
    val amount: Double? = null,
    val basis: String? = null,
    @SerializedName(value = "overdue_units", alternate = ["overdueUnits"])
    val overdueUnits: Double? = null,
    val rate: Double? = null,
    @SerializedName(value = "applied_at", alternate = ["appliedAt"])
    val appliedAt: String? = null,
    val notes: String? = null,
)

data class ClearanceLostBookDto(
    @SerializedName(value = "lost_book_report_id", alternate = ["lostBookReportId"])
    val lostBookReportId: Int? = null,
    @SerializedName(value = "transaction_id", alternate = ["transactionId"])
    val transactionId: Int? = null,
    val title: String? = null,
    val status: String? = null,
    @SerializedName(value = "replacement_charge", alternate = ["replacementCharge"])
    val replacementCharge: Double? = null,
    @SerializedName(value = "payment_status", alternate = ["paymentStatus"])
    val paymentStatus: String? = null,
    @SerializedName(value = "reported_at", alternate = ["reportedAt"])
    val reportedAt: String? = null,
    @SerializedName(value = "verified_at", alternate = ["verifiedAt"])
    val verifiedAt: String? = null,
    @SerializedName(value = "charge_resolution", alternate = ["chargeResolution"])
    val chargeResolution: String? = null,
    @SerializedName(value = "replacement_due_at", alternate = ["replacementDueAt"])
    val replacementDueAt: String? = null,
    @SerializedName(value = "replacement_deadline_days", alternate = ["replacementDeadlineDays"])
    val replacementDeadlineDays: Int? = null,
)

data class ClearanceOverrideDto(
    @SerializedName(value = "override_id", alternate = ["overrideId"])
    val overrideId: Int? = null,
    val status: String? = null,
    val reason: String? = null,
    @SerializedName(value = "applied_at", alternate = ["appliedAt"])
    val appliedAt: String? = null,
    @SerializedName(value = "expires_at", alternate = ["expiresAt"])
    val expiresAt: String? = null,
    @SerializedName(value = "applied_by", alternate = ["appliedBy"])
    val appliedBy: String? = null,
)

/** A single clearance window (`startsAt`..`endsAt`) in `clearance/me.schedule.windows`. */
data class ClearanceWindowDto(
    val id: Long? = null,
    val group: String? = null,
    @SerializedName(value = "startsAt", alternate = ["starts_at"])
    val startsAt: String? = null,
    @SerializedName(value = "endsAt", alternate = ["ends_at"])
    val endsAt: String? = null,
    val version: Int? = null,
    val status: String? = null,
)

/** `clearance/me.schedule`: the term's clearance deadline and multi-window schedule set by the librarian. */
data class ClearanceScheduleDto(
    val termId: Long? = null,
    val academicYear: String? = null,
    val termName: String? = null,
    val deadlineAt: String? = null,
    val group: String? = null,
    val windows: List<ClearanceWindowDto>? = null,
    val selected: ClearanceWindowDto? = null,
    val version: Int? = null,
)

/** One Librarian-configured custom lost-book settlement option (`main` migration 095). */
data class CustomSettlementOptionDto(
    val id: String? = null,
    val label: String? = null,
    val description: String? = null,
    val enabled: Boolean? = null,
)

/** Read-only lost-book rules returned by `GET api/v1/clearance/lost-book-policy` (`main` migrations 093 & 095). */
data class LostBookPolicyDto(
    val allowReplaceCopy: Boolean? = null,
    val allowPayBookPrice: Boolean? = null,
    val requireSameTitleEdition: Boolean? = null,
    val replacementDeadlineDays: Int? = null,
    val allowSupplierQuotationFallback: Boolean? = null,
    val borrowerInstructions: String? = null,
    val customSettlementOptions: List<CustomSettlementOptionDto>? = null,
    val updatedAt: String? = null,
)
