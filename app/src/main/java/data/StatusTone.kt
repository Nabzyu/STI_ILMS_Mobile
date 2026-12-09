package com.example.stismartlib.data

enum class StatusTone { Error, Warning, Success, Info, Neutral }

private val ErrorStatuses = setOf(
    "overdue", "blocked", "unpaid", "not_cleared", "failed", "lost", "damaged", "for_repair", "mismatch",
    "rejected", "reversed", "out_of_stock", "empty", "urgent",
)
private val WarningStatuses = setOf(
    "due_today", "low_stock", "accruing", "pending", "queued", "printing", "partially_paid", "reserved",
    "refund_pending", "refund_needs_review", "needs_review", "preparing", "awaiting_handover",
    "waiting_for_a_copy", "pending_pickup", "in_request_queue", "processing", "fair", "important", "upcoming",
)
private val SuccessStatuses = setOf(
    "available", "in_stock", "cleared", "paid", "completed", "collected", "claimed", "ready_for_pickup", "ready",
    "published", "open", "good", "resolved", "verified", "approved", "qr_ready",
)
private val InfoStatuses = setOf(
    "active", "borrowed", "scheduled", "in_progress", "inside", "available_for_viewing", "issued", "recorded",
)

private val SeparatorRuns = Regex("[\\s-]+")

/** Port of the web's resolveStatusTone (components/ui.tsx); unknown statuses are neutral. */
fun resolveStatusTone(raw: String?): StatusTone {
    val key = raw.orEmpty().trim().lowercase().replace(SeparatorRuns, "_")
    return when (key) {
        in ErrorStatuses -> StatusTone.Error
        in WarningStatuses -> StatusTone.Warning
        in SuccessStatuses -> StatusTone.Success
        in InfoStatuses -> StatusTone.Info
        else -> StatusTone.Neutral
    }
}

/** The chip text: the trimmed status with underscores shown as spaces. */
fun statusBadgeLabel(raw: String): String = raw.trim().replace('_', ' ')
