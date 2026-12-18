package com.example.stismartlib.data

import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.stismartlib.data.models.AttendancePass
import com.example.stismartlib.data.models.AttendanceVisit
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.BorrowStatus
import com.example.stismartlib.data.models.BorrowingRecord
import com.example.stismartlib.data.models.BorrowingSummary
import com.example.stismartlib.data.models.ClearanceFineItem
import com.example.stismartlib.data.models.ClearanceLoanItem
import com.example.stismartlib.data.models.ClearanceLostBookItem
import com.example.stismartlib.data.models.ClearanceOverride
import com.example.stismartlib.data.models.ClearanceSchedule
import com.example.stismartlib.data.models.ClearanceStanding
import com.example.stismartlib.data.models.ClearanceWindow
import com.example.stismartlib.data.models.CustomSettlementOption
import com.example.stismartlib.data.models.LostBookPolicy
import com.example.stismartlib.data.models.FineReceipt
import com.example.stismartlib.data.models.FineRecord
import com.example.stismartlib.data.models.FineStatus
import com.example.stismartlib.data.models.FineSummary
import com.example.stismartlib.data.models.InLibraryUse
import com.example.stismartlib.data.models.LibrarySchedule
import com.example.stismartlib.data.models.MyBook
import com.example.stismartlib.data.models.NotificationItem
import com.example.stismartlib.data.models.RenewalBlocker
import com.example.stismartlib.data.models.RenewalDecision
import com.example.stismartlib.data.models.RenewalPreflight
import com.example.stismartlib.data.models.ServiceCharge
import com.example.stismartlib.data.models.ServiceChargeReceipt
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiConfig
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.network.coverImageUrl
import com.example.stismartlib.network.dto.AttendanceHistoryRowDto
import com.example.stismartlib.network.dto.BorrowingItemDto
import com.example.stismartlib.network.dto.BorrowingSummaryDto
import com.example.stismartlib.network.dto.CancelBorrowRequestDto
import com.example.stismartlib.network.dto.ClearanceLostBookDto
import com.example.stismartlib.network.dto.ClearanceRecordDto
import com.example.stismartlib.network.dto.LostBookPolicyDto
import com.example.stismartlib.network.dto.FineObligationDto
import com.example.stismartlib.network.dto.FineReceiptDto
import com.example.stismartlib.network.dto.InLibraryUseDto
import com.example.stismartlib.network.dto.RenewalBlockerDto
import com.example.stismartlib.network.dto.RenewalDecisionDto
import com.example.stismartlib.network.dto.RenewalPreflightDto
import com.example.stismartlib.network.dto.RenewalRequestDto
import com.example.stismartlib.network.dto.ServiceChargeDto
import com.example.stismartlib.network.dto.ServiceChargeReceiptDto
import com.example.stismartlib.ui.feedback.sanitizeApiMessage
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.format.formatManilaDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant

/** The signed-in account's dashboard lists: history, books, fines, notifications, schedule, summary, pass and clearance. */
class DashboardListsRepository(private val auth: AuthSessionRepository) {
    val borrowingHistory = mutableStateListOf<BorrowingRecord>()
    var historyError by mutableStateOf<String?>(null)
        private set
    val fines = mutableStateListOf<FineRecord>()
    var finesError by mutableStateOf<String?>(null)
        private set
    /** The server's totals for the whole list; null until the first load. */
    var fineSummary by mutableStateOf<FineSummary?>(null)
        private set
    val fineReceipts = mutableStateListOf<FineReceipt>()
    val serviceCharges = mutableStateListOf<ServiceCharge>()
    var serviceChargesError by mutableStateOf<String?>(null)
        private set
    val myBooks = mutableStateListOf<MyBook>()
    var myBooksError by mutableStateOf<String?>(null)
        private set
    var historyCursor by mutableStateOf(PageCursor())
        private set
    var borrowingSummary by mutableStateOf<BorrowingSummary?>(null)
        private set
    var fineReceiptsError by mutableStateOf<String?>(null)
        private set
    val inLibraryUses = mutableStateListOf<InLibraryUse>()
    var inLibraryError by mutableStateOf<String?>(null)
        private set
    var librarySchedule by mutableStateOf<LibrarySchedule?>(null)
        private set
    /** The web's whole dashboard payload; null until the first load (and after sign-out). */
    var dashboard by mutableStateOf<DashboardData?>(null)
        private set
    var dashboardError by mutableStateOf<String?>(null)
        private set
    val notifications = mutableStateListOf<NotificationItem>()
    var notificationsError by mutableStateOf<String?>(null)
        private set
    var attendancePass by mutableStateOf<AttendancePass?>(null)
        private set
    var clearance by mutableStateOf<ClearanceStanding?>(null)
        private set
    var lostBookPolicy by mutableStateOf<LostBookPolicy?>(null)
        private set
    var isClearanceLoading by mutableStateOf(false)
        private set
    var clearanceError by mutableStateOf<String?>(null)
        private set

    /** Preview / demo seed; not used by production API flows. */
    fun applyPreviewDashboard(data: DashboardData?) {
        dashboard = data
    }

    /** Preview / demo seed; not used by production API flows. */
    fun applyPreviewClearance(standing: ClearanceStanding) {
        clearance = standing
    }

    /** Preview / demo seed: pretend the history has a second page. */
    internal fun applyPreviewHistoryPaging() {
        historyCursor = PageCursor(1, 2)
    }

    /** Preview / demo seed; not used by production API flows. */
    fun applyPreviewSchedule(schedule: LibrarySchedule) {
        librarySchedule = schedule
    }

    suspend fun loadInLibraryUses() = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = { ApiClient.unwrap(ApiClient.api.inLibraryUses()).map { it.toInLibraryUse() } },
            setError = { inLibraryError = it },
            fallback = "In-library history is unavailable.",
        ) { rows ->
            inLibraryUses.clear()
            inLibraryUses.addAll(rows)
        }
    }

    private fun InLibraryUseDto.toInLibraryUse() = InLibraryUse(
        id = (useId ?: 0L).toString(),
        title = title.orEmpty().ifBlank { "Library copy" },
        barcode = barcode.orEmpty(),
        status = status.orEmpty(),
        handBackBy = handBackBy.orEmpty(),
    )

    /** Loads borrowing history pages 1..[pages], so a refresh after an action keeps the user's place. */
    suspend fun loadBorrowingHistory(pages: Int = 1) = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = {
                var summary: BorrowingSummary? = null
                val paged = fetchPages(upTo = pages, key = { record: BorrowingRecord -> record.id }) { page ->
                    val data = ApiClient.unwrap(ApiClient.api.borrowingHistory(page = page))
                    if (page == 1) summary = data.summary?.toBorrowingSummary()
                    (data.items ?: emptyList()).map { it.toBorrowingRecord() } to (data.pagination?.totalPages ?: 1)
                }
                paged to summary
            },
            setError = { historyError = it },
            fallback = "Your borrowing history could not be loaded.",
        ) { (paged, summary) ->
            val (rows, cursor) = paged
            borrowingHistory.clear()
            borrowingHistory.addAll(rows)
            historyCursor = cursor
            borrowingSummary = summary
        }
    }

    /** Appends the next borrowing-history page; no-op on the last page. */
    suspend fun loadMoreBorrowingHistory() = withContext(Dispatchers.IO) {
        val from = historyCursor
        val next = from.takeIf { it.hasMore }?.next() ?: return@withContext
        auth.tracked(fetch = { ApiClient.unwrap(ApiClient.api.borrowingHistory(page = next.page)) }) { data ->
            if (historyCursor != from) return@tracked
            val rows = (data.items ?: emptyList()).map { it.toBorrowingRecord() }
            borrowingHistory.addAll(newItems(borrowingHistory, rows) { it.id })
            historyCursor = next.copy(totalPages = data.pagination?.totalPages ?: next.totalPages)
        }
    }

    private fun BorrowingItemDto.toBorrowingRecord(): BorrowingRecord {
        val borrowStatus = when (status?.lowercase()) {
            "pending" -> BorrowStatus.PENDING
            "overdue" -> BorrowStatus.OVERDUE
            "returned" -> BorrowStatus.RETURNED
            "cancelled" -> BorrowStatus.CANCELLED
            else -> BorrowStatus.BORROWED
        }
        return BorrowingRecord(
            id = (transactionId ?: 0).toString(),
            book = Book(
                id = (titleId ?: 0).toString(),
                title = title.orEmpty(),
                author = author.orEmpty(),
                isbn = "",
                category = "",
                yearPublished = 0,
                publisher = "",
                shelfLocation = "",
                availableCopies = 0,
                totalCopies = 0,
                description = "",
                coverImageUrl = coverImageUrl(coverImagePath, ApiConfig.baseUrl),
            ),
            borrowDate = formatDate(borrowDate) ?: "—",
            dueDate = formatDate(dueDate) ?: "—",
            returnDate = formatDate(returnDate),
            borrowStatus = borrowStatus,
            fineStatus = FineStatus.NONE,
            lostReportStatus = lostReportStatus,
            renewalCount = renewalCount,
            maxRenewals = maxRenewals,
            canRequestRenewal = canRequestRenewal == true,
        )
    }

    private fun BorrowingSummaryDto.toBorrowingSummary() = BorrowingSummary(
        activeLoans = activeLoans,
        loanLimit = loanLimit,
        remainingLoanSlots = remainingLoanSlots,
        nextDueAt = formatDate(nextDueAt),
        dueCutoffLabel = dueCutoffLabel,
    )

    /** The borrowed collection; the endpoint is new, so a missing route shows as an error state. */
    suspend fun loadMyBooks() = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = { myBooksCollection(ApiClient.unwrap(ApiClient.api.myBooks()).items.orEmpty()) },
            setError = { myBooksError = it },
            fallback = "Your book collection could not be loaded.",
        ) { rows ->
            myBooks.clear()
            myBooks.addAll(rows)
        }
    }

    suspend fun loadFines() = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = {
                val list = ApiClient.unwrap(ApiClient.api.fines())
                val rows = (list.items ?: emptyList()).map { it.toFineRecord() }
                // An older server sends no summary: sum the rows so the cards are never blank.
                val summary = list.summary?.let { FineSummary(it.assessed ?: 0.0, it.outstanding ?: 0.0, it.collected ?: 0.0) }
                    ?: FineSummary(rows.sumOf { it.assessed }, rows.sumOf { it.balance }, list.items.orEmpty().sumOf { it.paid ?: 0.0 })
                rows to summary
            },
            setError = { finesError = it },
            fallback = "Fine records are unavailable.",
        ) { (rows, summary) ->
            fines.clear()
            fines.addAll(rows)
            fineSummary = summary
        }
        loadFineReceipts()
    }

    suspend fun loadServiceCharges() = withContext(Dispatchers.IO) {
        auth.tracked(
            // shortcut: first page only (25 rows); add load-more if an account ever has more.
            fetch = { ApiClient.unwrap(ApiClient.api.serviceCharges()).mapNotNull { it.toServiceCharge() } },
            setError = { serviceChargesError = it },
            fallback = "Unable to load service charges.",
        ) { rows ->
            serviceCharges.clear()
            serviceCharges.addAll(rows)
        }
    }

    /** Receipts are secondary to the fine list, so a failure here is shown in their own section. */
    private suspend fun loadFineReceipts() {
        orNullOnFailure {
            auth.tracked(
                fetch = { ApiClient.unwrap(ApiClient.api.fineReceipts()).mapNotNull { it.toFineReceipt() } },
                setError = { fineReceiptsError = it },
                fallback = "Receipts could not be loaded.",
            ) { rows ->
                fineReceipts.clear()
                fineReceipts.addAll(rows)
            }
        }
    }

    suspend fun loadFineReceiptPdf(receiptId: String): ByteArray = withContext(Dispatchers.IO) {
        if (!auth.session.isAuthenticated) {
            throw ApiException("Sign-in is required.", httpStatus = 401)
        }
        val id = receiptId.toLongOrNull()
            ?: throw ApiException("This receipt could not be downloaded.")
        downloadPdf { ApiClient.api.fineReceiptPdf(id) }
    }

    suspend fun loadServiceChargeReceiptPdf(receiptId: Long): ByteArray = withContext(Dispatchers.IO) {
        if (!auth.session.isAuthenticated) {
            throw ApiException("Sign-in is required.", httpStatus = 401)
        }
        if (receiptId <= 0L) throw ApiException("This receipt could not be downloaded.")
        downloadPdf { ApiClient.api.serviceChargeReceiptPdf(receiptId) }
    }

    suspend fun loadServiceChargeReceiptPdf(receiptId: String): ByteArray = withContext(Dispatchers.IO) {
        if (!auth.session.isAuthenticated) {
            throw ApiException("Sign-in is required.", httpStatus = 401)
        }
        val id = receiptId.toLongOrNull()?.takeIf { it > 0L }
            ?: throw ApiException("This receipt could not be downloaded.")
        downloadPdf { ApiClient.api.serviceChargeReceiptPdf(id) }
    }

    suspend fun loadNotifications() = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = {
                (ApiClient.unwrap(ApiClient.api.notifications()).items ?: emptyList()).map { item ->
                    NotificationItem(
                        id = (item.notificationId ?: 0).toString(),
                        title = item.title.orEmpty(),
                        message = item.body.orEmpty(),
                        time = formatManilaDateTime(item.createdAt),
                        type = item.type.orEmpty(),
                        priority = item.priority?.takeIf { it.isNotBlank() },
                        isRead = item.isRead == true,
                        actionPath = item.actionPath,
                    )
                }
            },
            setError = { notificationsError = it },
            fallback = "Notifications could not be loaded.",
        ) { rows ->
            notifications.clear()
            notifications.addAll(rows)
        }
    }

    /** The web's dashboard payload. A failed load keeps the last data and sets [dashboardError]. */
    suspend fun loadDashboard() = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = { ApiClient.unwrap(ApiClient.api.userDashboard()) },
            setError = { dashboardError = it },
            fallback = "The dashboard could not be loaded.",
        ) { dto ->
            dashboard = dto.toDashboardData()
        }
    }

    /** Opening hours and closures; screens hide the schedule while this is null. */
    suspend fun loadLibrarySchedule() = withContext(Dispatchers.IO) {
        auth.tracked(fetch = { ApiClient.unwrap(ApiClient.api.librarySchedule()).toSchedule() }) { librarySchedule = it }
    }

    suspend fun markNotificationRead(notificationId: String) = withContext(Dispatchers.IO) {
        val id = notificationId.toIntOrNull()
            ?: throw ApiException("This notification could not be updated.")
        try {
            ApiClient.unwrap(ApiClient.api.markNotificationRead(id))
            val index = notifications.indexOfFirst { it.id == notificationId }
            if (index >= 0) {
                notifications[index] = notifications[index].copy(isRead = true)
            }
        } catch (error: ApiException) {
            auth.lastError = userFacingMessage(error, "Unable to mark the notification as read.")
            throw error
        }
    }

    suspend fun markAllNotificationsRead() = withContext(Dispatchers.IO) {
        try {
            ApiClient.unwrap(ApiClient.api.markAllNotificationsRead())
            for (index in notifications.indices) {
                if (!notifications[index].isRead) {
                    notifications[index] = notifications[index].copy(isRead = true)
                }
            }
        } catch (error: ApiException) {
            auth.lastError = userFacingMessage(error, "Unable to mark notifications as read.")
            throw error
        }
    }

    suspend fun deleteNotification(notificationId: String) = withContext(Dispatchers.IO) {
        val id = notificationId.toIntOrNull()
            ?: throw ApiException("This notification could not be deleted.")
        try {
            ApiClient.unwrap(ApiClient.api.deleteNotification(id))
            notifications.removeAll { it.id == notificationId }
        } catch (error: ApiException) {
            auth.lastError = userFacingMessage(error, "Unable to delete the notification.")
            throw error
        }
    }

    suspend fun clearAllNotifications() = withContext(Dispatchers.IO) {
        try {
            ApiClient.unwrap(ApiClient.api.deleteAllNotifications())
            notifications.clear()
        } catch (error: ApiException) {
            auth.lastError = userFacingMessage(error, "Unable to clear notifications.")
            throw error
        }
    }

    suspend fun cancelBorrowRequest(transactionId: String, reason: String? = null) =
        withContext(Dispatchers.IO) {
            val id = transactionId.toIntOrNull()
                ?: throw ApiException("This borrow request could not be cancelled.")
            try {
                ApiClient.unwrap(
                    ApiClient.api.cancelBorrowRequest(
                        id,
                        CancelBorrowRequestDto(reason = reason?.trim()?.takeIf { it.isNotEmpty() }),
                    ),
                )
                reloadAfterWrite { loadBorrowingHistory(pages = historyCursor.page) }
            } catch (error: ApiException) {
                auth.lastError = userFacingMessage(error, "Unable to cancel the borrow request.")
                throw error
            }
        }

    /** Read-only look at what a renewal would do; stateless, so the dialog owns its own error text. */
    suspend fun preflightRenewal(transactionId: String): RenewalPreflight = withContext(Dispatchers.IO) {
        val id = transactionId.toIntOrNull() ?: throw ApiException("This loan could not be renewed.")
        ApiClient.unwrap(ApiClient.api.renewalPreflight(id)).toRenewalPreflight()
    }

    /**
     * Sends one renewal request. The same [requestKey] replays the server's stored decision, so a retry
     * after a lost reply never renews twice. Reloads run only after an Approved decision.
     */
    suspend fun submitRenewal(transactionId: String, requestKey: String): RenewalDecision =
        withContext(Dispatchers.IO) {
            val id = transactionId.toIntOrNull() ?: throw ApiException("This loan could not be renewed.")
            val decision = ApiClient.unwrap(ApiClient.api.requestRenewal(id, RenewalRequestDto(requestKey)))
                .toRenewalDecision()
            if (decision.approved) reloadAfterRenewal()
            decision
        }

    /** Reloads what a renewal can change; a failed list keeps its own error state and a late reply after sign-out is dropped by the tracked loaders. */
    suspend fun reloadAfterRenewal() {
        // The server adds a renewal-approved notification and the unread badge reads notifications;
        // the dashboard return reminder reads borrowingHistory, so no dashboard-summary reload is needed.
        reloadAfterWrite { loadBorrowingHistory(pages = historyCursor.page) }
        reloadAfterWrite { loadMyBooks() }
        reloadAfterWrite { loadNotifications() }
    }

    private fun List<RenewalBlockerDto>?.toRenewalBlockers(): List<RenewalBlocker> =
        orEmpty().filter { !it.message.isNullOrBlank() }.map {
            RenewalBlocker(
                code = it.code.orEmpty(),
                message = sanitizeApiMessage(it.message) ?: "This loan cannot be renewed right now.",
            )
        }

    private fun RenewalPreflightDto.toRenewalPreflight() = RenewalPreflight(
        currentDueAt = currentDueAt,
        proposedDueAt = proposedDueAt,
        renewalCount = renewalCount,
        maxRenewals = maxRenewals,
        blockers = blockers.toRenewalBlockers(),
        canRequestRenewal = canRequestRenewal == true,
    )

    private fun RenewalDecisionDto.toRenewalDecision() = RenewalDecision(
        status = status.orEmpty(),
        decisionSummary = sanitizeApiMessage(decisionSummary),
        newDueAt = newDueAt,
        blockers = blockers.toRenewalBlockers(),
    )

    suspend fun reportLostBook(transactionId: String) = withContext(Dispatchers.IO) {
        val id = transactionId.toIntOrNull()?.takeIf { it > 0 }
            ?: throw ApiException("This loan could not be updated.")
        val accountId = auth.session.accountId
        ApiClient.unwrap(ApiClient.api.reportLostBook(id))
        val stillSignedIn = synchronized(auth.sessionWriteLock) {
            if (!auth.session.isStillSignedInAs(accountId)) {
                false
            } else {
                val idx = borrowingHistory.indexOfFirst { it.id == transactionId }
                if (idx >= 0) {
                    borrowingHistory[idx] = borrowingHistory[idx].copy(lostReportStatus = "Pending")
                }
                true
            }
        }
        if (!stillSignedIn) return@withContext
        reloadAfterWrite { loadBorrowingHistory(pages = historyCursor.page) }
        reloadAfterWrite { loadClearance() }
        reloadAfterWrite { loadMyBooks() }
    }

    suspend fun loadClearance() = withContext(Dispatchers.IO) {
        isClearanceLoading = true
        try {
            auth.tracked(
                fetch = { ApiClient.unwrap(ApiClient.api.clearanceMe()).toClearanceStanding() },
                setError = { clearanceError = it },
                fallback = "Unable to load your clearance status.",
            ) { clearance = it }
        } finally {
            isClearanceLoading = false
        }
    }

    /** Loads read-only lost-book rules (`GET api/v1/clearance/lost-book-policy`); failures stay silent so clearance always renders. */
    suspend fun loadLostBookPolicy() = withContext(Dispatchers.IO) {
        if (!auth.session.isAuthenticated) return@withContext
        try {
            auth.tracked(
                fetch = { ApiClient.unwrap(ApiClient.api.lostBookPolicy()).toLostBookPolicy() },
                fallback = "Unable to load lost-book rules.",
            ) { lostBookPolicy = it }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Optional policy card stays hidden when route is absent or unreachable.
        }
    }

    suspend fun loadAttendancePass() = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = {
                val pass = ApiClient.unwrap(ApiClient.api.attendancePass())
                // The PNG reply may end the session; tracked then skips the write.
                val png = try {
                    val pngResponse = ApiClient.api.attendancePassPng()
                    if (pngResponse.isSuccessful) {
                        pngResponse.body()?.bytes()?.let { bytes ->
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        }
                    } else {
                        ApiClient.endSessionIfNeeded(pngResponse)
                        null
                    }
                } catch (error: Exception) {
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    null
                }
                pass to png
            },
        ) { (pass, png) ->
            attendancePass = AttendancePass(
                schoolId = pass.profile?.schoolId ?: auth.session.schoolId,
                fullName = pass.profile?.name ?: auth.session.userName,
                role = pass.profile?.role ?: auth.session.userType.displayName,
                visitsThisMonth = pass.summary?.visitsThisMonth ?: 0,
                todayCheckIn = pass.summary?.todayCheckIn,
                commonPurpose = pass.summary?.commonPurpose,
                // A poll whose PNG failed keeps the image already on screen (D-06).
                qrBitmap = png ?: attendancePass?.qrBitmap,
                history = pass.history.orEmpty().map { it.toAttendanceVisit() },
            )
        }
    }

    /** Moved out of the facade's sign-out reset; the facade calls this from clearFeatureData(). */
    internal fun clear() {
        borrowingHistory.clear()
        historyError = null
        fines.clear()
        finesError = null
        fineSummary = null
        serviceCharges.clear()
        serviceChargesError = null
        fineReceipts.clear()
        fineReceiptsError = null
        librarySchedule = null
        dashboard = null
        dashboardError = null
        myBooks.clear()
        myBooksError = null
        inLibraryUses.clear()
        inLibraryError = null
        historyCursor = PageCursor()
        borrowingSummary = null
        notifications.clear()
        notificationsError = null
        attendancePass = null
        clearance = null
        lostBookPolicy = null
        clearanceError = null
        isClearanceLoading = false
    }
}

internal fun FineObligationDto.toFineRecord(): FineRecord {
    val unpaid = (balance ?: 0.0) > 0.0 ||
        status?.contains("unpaid", ignoreCase = true) == true ||
        status?.equals("Open", ignoreCase = true) == true
    return FineRecord(
        id = id ?: (fineId ?: 0).toString(),
        bookTitle = title.orEmpty().ifBlank { type.orEmpty() },
        amount = balance ?: assessed ?: 0.0,
        reason = reason.orEmpty(),
        dateIssued = formatDate(occurredAt) ?: "—",
        paymentStatus = if (unpaid) FineStatus.UNPAID else FineStatus.PAID,
        paymentDate = null,
        type = type.orEmpty(),
        assessed = assessed ?: balance ?: 0.0,
        paid = paid ?: 0.0,
        adjusted = adjusted ?: 0.0,
        balance = balance ?: 0.0,
        typeLabel = typeLabel ?: type.orEmpty(),
        statusLabel = status.orEmpty(),
        occurredAt = occurredAt,
        fineId = fineId,
        lostBookReportId = lostBookReportId,
        paymentAllowed = paymentAllowed == true,
        localPaymentId = localPaymentId?.takeIf { it.isNotBlank() },
    )
}

/** Null for a receipt without a positive service payment id; the PDF link needs one. */
internal fun ServiceChargeReceiptDto.toServiceChargeReceipt(): ServiceChargeReceipt? {
    val id = servicePaymentId?.takeIf { it > 0L } ?: return null
    return ServiceChargeReceipt(
        servicePaymentId = id,
        receiptNumber = receiptNumber?.takeIf { it.isNotBlank() } ?: "Receipt $id",
        amountPaid = amountPaid ?: 0.0,
        status = status.orEmpty(),
        receivedAt = receivedAt?.takeIf { it.isNotBlank() },
    )
}

/** Null for a row without a charge id. */
internal fun ServiceChargeDto.toServiceCharge(): ServiceCharge? {
    val id = chargeId ?: return null
    return ServiceCharge(
        id = id.toString(),
        description = description.orEmpty(),
        assessed = assessed ?: 0.0,
        paid = paid ?: 0.0,
        balance = balance ?: 0.0,
        status = status.orEmpty(),
        receipts = receipts.orEmpty().mapNotNull { it.toServiceChargeReceipt() },
    )
}

/** Null for a row without an id; the PDF link needs one. */
internal fun FineReceiptDto.toFineReceipt(): FineReceipt? {
    val id = receiptId?.takeIf { it > 0 } ?: return null
    return FineReceipt(
        id = id.toString(),
        number = receiptNumber?.takeIf { it.isNotBlank() } ?: "Receipt $id",
        amount = amountReceived ?: 0.0,
        method = paymentMethod?.takeIf { it.isNotBlank() } ?: "Cash",
        receivedOn = receivedAt?.take(10).orEmpty(),
        status = status.orEmpty(),
    )
}

/** Web rule: the server's resolution wins; else a confirmed loss with a charge is quoted, without one it awaits a quote. */
internal fun lostBookResolution(lost: ClearanceLostBookDto): String =
    lost.chargeResolution?.takeIf { it.isNotBlank() }
        ?: if (lost.status.equals("Confirmed", ignoreCase = true)) {
            if ((lost.replacementCharge ?: 0.0) > 0.0) "Quoted" else "Awaiting Quotation"
        } else {
            "Awaiting Review"
        }

/** Web rule: "Book Borrowing" reads "Borrow books"; only an automatic closing checkout gets a note. */
internal fun AttendanceHistoryRowDto.toAttendanceVisit(): AttendanceVisit = AttendanceVisit(
    date = attendanceDate.orEmpty(),
    purpose = if (purpose == "Book Borrowing") "Borrow books" else purpose ?: "—",
    timeIn = timeIn ?: "—",
    timeOut = timeOut ?: "—",
    checkoutNote = "Automatic closing checkout".takeIf { checkoutSource == "Automatic closing" },
    status = if (presence == "Inside") "Inside" else "Exited",
)

internal fun ClearanceRecordDto.toClearanceStanding(now: Instant = Instant.now()): ClearanceStanding {
    val cleared = (computedStatus ?: status).orEmpty().equals("Cleared", ignoreCase = true)
    val approvedOverride = activeOverride?.status.equals("Cleared", ignoreCase = true)
    val pastDeadline = isPastClearanceDeadline(schedule, now)
    val lost = lostBooks.orEmpty()
    val chargeable = lost.filter {
        val resolution = lostBookResolution(it)
        it.status.equals("Confirmed", ignoreCase = true) &&
            (resolution.equals("Quoted", ignoreCase = true) ||
                resolution.equals("Book Price", ignoreCase = true)) &&
            it.paymentStatus.equals("Unpaid", ignoreCase = true)
    }
    val pendingReplacements = lost.filter {
        it.status.equals("Confirmed", ignoreCase = true) &&
            lostBookResolution(it).equals("Awaiting Replacement", ignoreCase = true)
    }
    val mappedSchedule = schedule?.let { dto ->
        ClearanceSchedule(
            group = dto.group?.takeIf { it.isNotBlank() },
            deadlineAt = dto.deadlineAt?.takeIf { it.isNotBlank() },
            windows = dto.windows.orEmpty().mapIndexedNotNull { idx, w ->
                val startsAt = w.startsAt?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
                val endsAt = w.endsAt?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
                ClearanceWindow(
                    id = w.id ?: (idx + 1).toLong(),
                    group = w.group?.takeIf { it.isNotBlank() },
                    startsAt = startsAt,
                    endsAt = endsAt,
                )
            },
        )
    }
    val mappedOverride = activeOverride?.let { ov ->
        ClearanceOverride(
            status = ov.status.orEmpty(),
            reason = ov.reason.orEmpty(),
            appliedBy = ov.appliedBy.orEmpty(),
            appliedAt = ov.appliedAt?.takeIf { it.isNotBlank() },
            expiresAt = ov.expiresAt?.takeIf { it.isNotBlank() },
        )
    }
    return ClearanceStanding(
        isCleared = cleared,
        statusLabel = when {
            approvedOverride -> "Approved by override"
            cleared -> "Requirements complete"
            pastDeadline -> "Clearance overdue"
            else -> "Requirements to complete"
        },
        headline = when {
            approvedOverride -> "Your clearance has an authorized approval."
            cleared -> "You have no library obligations."
            pastDeadline -> "Your clearance is currently blocked."
            schedule == null -> "Review your current library requirements."
            else -> "Complete your library requirements before clearance day."
        },
        approvedOverride = approvedOverride,
        reason = reason.orEmpty(),
        schedule = mappedSchedule,
        scheduleLine = clearanceScheduleLine(schedule),
        pastDeadline = pastDeadline,
        checkedAt = checkedAt?.takeIf { it.isNotBlank() },
        activeLoans = summary?.activeLoans ?: loans.orEmpty().size,
        unpaidOverdueFines = summary?.unpaidOverdueFines ?: fines.orEmpty().sumOf { it.amount ?: 0.0 },
        unpaidReplacementCharges = summary?.unpaidReplacementCharges ?: 0.0,
        totalOutstanding = summary?.totalOutstanding
            ?: (fines.orEmpty().sumOf { it.amount ?: 0.0 } + chargeable.sumOf { it.replacementCharge ?: 0.0 }),
        loans = loans.orEmpty().map { loan ->
            ClearanceLoanItem(
                title = loan.title.orEmpty().ifBlank { "Untitled" },
                status = loan.status.orEmpty(),
                dueAt = loan.dueAt?.takeIf { it.isNotBlank() },
                currentFine = loan.currentFine ?: 0.0,
                transactionId = loan.transactionId ?: 0,
                accessionNumber = loan.accessionNumber?.takeIf { it.isNotBlank() },
                overdueHours = loan.overdueHours ?: 0,
            )
        },
        fines = fines.orEmpty().map { fine ->
            ClearanceFineItem(
                title = fine.title.orEmpty().ifBlank { "Fine" },
                amount = fine.amount ?: 0.0,
                basis = fine.basis,
                overdueUnits = fine.overdueUnits ?: 0.0,
                rate = fine.rate ?: 0.0,
                notes = fine.notes?.takeIf { it.isNotBlank() },
            )
        },
        lostBooks = chargeable.map { item ->
            ClearanceLostBookItem(
                title = item.title.orEmpty().ifBlank { "Lost item" },
                status = item.status.orEmpty(),
                replacementCharge = item.replacementCharge ?: 0.0,
                paymentStatus = item.paymentStatus.orEmpty(),
                verifiedAt = item.verifiedAt?.takeIf { it.isNotBlank() },
                replacementDueAt = item.replacementDueAt?.takeIf { it.isNotBlank() },
            )
        },
        pendingReplacements = pendingReplacements.map { item ->
            ClearanceLostBookItem(
                title = item.title.orEmpty().ifBlank { "Lost item" },
                status = item.status.orEmpty(),
                replacementCharge = item.replacementCharge ?: 0.0,
                paymentStatus = item.paymentStatus.orEmpty(),
                verifiedAt = item.verifiedAt?.takeIf { it.isNotBlank() },
                replacementDueAt = item.replacementDueAt?.takeIf { it.isNotBlank() },
            )
        },
        activeOverrideReason = activeOverride?.reason,
        activeOverride = mappedOverride,
        hasLostAwaitingQuotation = lost.any {
            it.status.equals("Confirmed", ignoreCase = true) &&
                lostBookResolution(it).equals("Awaiting Quotation", ignoreCase = true)
        },
    )
}

internal fun LostBookPolicyDto.toLostBookPolicy(): LostBookPolicy = LostBookPolicy(
    allowReplaceCopy = allowReplaceCopy != false,
    allowPayBookPrice = allowPayBookPrice != false,
    requireSameTitleEdition = requireSameTitleEdition != false,
    replacementDeadlineDays = replacementDeadlineDays?.takeIf { it > 0 },
    allowSupplierQuotationFallback = allowSupplierQuotationFallback != false,
    borrowerInstructions = sanitizeApiMessage(borrowerInstructions),
    customSettlementOptions = customSettlementOptions.orEmpty().mapNotNull { opt ->
        val id = opt.id?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val label = sanitizeApiMessage(opt.label) ?: return@mapNotNull null
        if (opt.enabled == false) return@mapNotNull null
        CustomSettlementOption(
            id = id,
            label = label,
            description = sanitizeApiMessage(opt.description),
            enabled = true,
        )
    },
    updatedAt = updatedAt?.takeIf { it.isNotBlank() },
)
