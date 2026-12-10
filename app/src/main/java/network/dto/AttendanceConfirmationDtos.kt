package com.example.stismartlib.network.dto

/** `GET /api/v1/attendance/confirmations/pending`: the signed-in user's open QR scan, if any. */
data class PendingAttendanceConfirmationDto(
    val enabled: Boolean? = null,
    val request: AttendanceConfirmationDto? = null,
)

/** One librarian scan waiting for this user to confirm entry or exit. */
data class AttendanceConfirmationDto(
    val confirmationId: String? = null,
    val action: String? = null,
    val state: String? = null,
    val expiresAt: String? = null,
    val visitor: AttendanceConfirmationVisitorDto? = null,
    val occupancy: AttendanceOccupancyDto? = null,
)

data class AttendanceConfirmationVisitorDto(
    val name: String? = null,
    val schoolId: String? = null,
    val role: String? = null,
)

data class AttendanceOccupancyDto(
    val current: Int? = null,
    val capacity: Int? = null,
    val available: Int? = null,
    val entryOpen: Boolean? = null,
    val allowWalkIns: Boolean? = null,
    val allowBorrowing: Boolean? = null,
    val allowPrinting: Boolean? = null,
    val policy: AttendancePolicyDto? = null,
)

data class AttendancePolicyDto(val servicePurposes: List<String>? = null)

/** The server accepts only `purpose`; an exit sends an empty one. */
data class AttendanceConfirmBody(val purpose: String)
