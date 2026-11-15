package com.example.stismartlib.data

import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.stismartlib.data.models.ActivationAvailability
import com.example.stismartlib.data.models.AddToCartResult
import com.example.stismartlib.data.models.AttendancePass
import com.example.stismartlib.data.models.AvatarApprovalStatus
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.BorrowStatus
import com.example.stismartlib.data.models.BorrowingRecord
import com.example.stismartlib.data.models.BookCategory
import com.example.stismartlib.data.models.CartItem
import com.example.stismartlib.data.models.CatalogViewer
import com.example.stismartlib.data.models.ClearanceFineItem
import com.example.stismartlib.data.models.ClearanceLoanItem
import com.example.stismartlib.data.models.ClearanceLostBookItem
import com.example.stismartlib.data.models.ClearanceStanding
import com.example.stismartlib.data.models.DashboardSummary
import com.example.stismartlib.data.models.FineReceipt
import com.example.stismartlib.data.models.FineRecord
import com.example.stismartlib.data.models.FineStatus
import com.example.stismartlib.data.models.InLibraryUse
import com.example.stismartlib.data.models.LibrarySchedule
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.LoginOutcome
import com.example.stismartlib.data.models.MyBook
import com.example.stismartlib.data.models.NotificationCategory
import com.example.stismartlib.data.models.NotificationItem
import com.example.stismartlib.data.models.PasswordResetChallenge
import com.example.stismartlib.data.models.PrintQuote
import com.example.stismartlib.data.models.PrintReceipt
import com.example.stismartlib.data.models.PrintRequest
import com.example.stismartlib.data.models.PrintStatus
import com.example.stismartlib.data.models.ProfileAvatar
import com.example.stismartlib.data.models.Research
import com.example.stismartlib.data.models.Reservation
import com.example.stismartlib.data.models.UserProfile
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.network.dto.BookCatalogItemDto
import com.example.stismartlib.network.dto.BorrowSubmitRequest
import com.example.stismartlib.network.dto.BorrowingItemDto
import com.example.stismartlib.network.dto.CancelBorrowRequestDto
import com.example.stismartlib.network.dto.CatalogViewerDto
import com.example.stismartlib.network.dto.ClearanceRecordDto
import com.example.stismartlib.network.dto.FineReceiptDto
import com.example.stismartlib.network.dto.InLibraryUseDto
import com.example.stismartlib.network.dto.PrintReceiptDto
import com.example.stismartlib.network.dto.PrintRequestDto
import com.example.stismartlib.network.dto.ProfileAvatarDto
import com.example.stismartlib.network.dto.ProfileMeDto
import com.example.stismartlib.network.dto.ProfileUpdateRequest
import com.example.stismartlib.network.dto.ResearchCatalogItemDto
import com.example.stismartlib.network.dto.ReserveRequestDto
import com.example.stismartlib.session.SessionStorage
import com.example.stismartlib.data.models.UserType
import com.example.stismartlib.ui.feedback.userFacingMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.Response

class LibraryRepository(
    private val sessionStore: SessionStorage,
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
) {
    internal val auth = AuthSessionRepository(sessionStore, clock) { clearFeatureData() }

    var session: LibrarySession
        get() = auth.session
        set(value) {
            auth.session = value
        }
    val sessionEndReason: String? get() = auth.sessionEndReason
    val isLoading: Boolean get() = auth.isLoading
    val lastError: String? get() = auth.lastError
    val lastRefreshFailures: Int get() = auth.lastRefreshFailures
    val pendingResetToken: String? get() = auth.pendingResetToken
    val pendingActivationGrant: String? get() = auth.pendingActivationGrant

    fun setUserType(userType: UserType) = auth.setUserType(userType)

    /** Preview / demo seed; not used by production API flows. */
    fun applyPreviewSessionEndReason(code: String) = auth.applyPreviewSessionEndReason(code)

    suspend fun login(schoolId: String, password: String): LoginOutcome = auth.login(schoolId, password)

    suspend fun verifyLoginCode(schoolId: String, challengeId: String, code: String): LoginOutcome =
        auth.verifyLoginCode(schoolId, challengeId, code)

    suspend fun switchDevice(schoolId: String, switchToken: String) = auth.switchDevice(schoolId, switchToken)

    suspend fun resendLoginCode(challengeId: String): Int = auth.resendLoginCode(challengeId)

    suspend fun requestPasswordReset(identifier: String): PasswordResetChallenge =
        auth.requestPasswordReset(identifier)

    fun clearPendingRecovery() = auth.clearPendingRecovery()

    suspend fun verifyPasswordResetCode(challengeId: String, code: String): String =
        auth.verifyPasswordResetCode(challengeId, code)

    suspend fun resetPassword(challengeId: String, resetToken: String, password: String, confirmation: String) =
        auth.resetPassword(challengeId, resetToken, password, confirmation)

    fun onServerSessionEnded(code: String) = auth.onServerSessionEnded(code)

    fun consumeSessionEndReason(): String? = auth.consumeSessionEndReason()

    fun onUserInteraction() = auth.onUserInteraction()

    fun checkIdleTimeout() = auth.checkIdleTimeout()

    suspend fun activationAvailability(): ActivationAvailability = auth.activationAvailability()

    suspend fun beginActivation(schoolId: String): String = auth.beginActivation(schoolId)

    suspend fun verifyActivationCode(challengeId: String, code: String): String =
        auth.verifyActivationCode(challengeId, code)

    suspend fun completeActivation(challengeId: String, grant: String, password: String, confirmation: String): String? =
        auth.completeActivation(challengeId, grant, password, confirmation)

    suspend fun restoreSession(): Boolean = auth.restoreSession()

    fun logout(): Job? = auth.logout()

    val cart = mutableStateListOf<CartItem>()
    val books = mutableStateListOf<Book>()
    val research = mutableStateListOf<Research>()
    val borrowingHistory = mutableStateListOf<BorrowingRecord>()
    var historyError by mutableStateOf<String?>(null)
        private set
    val fines = mutableStateListOf<FineRecord>()
    var finesError by mutableStateOf<String?>(null)
        private set
    val fineReceipts = mutableStateListOf<FineReceipt>()
    val myBooks = mutableStateListOf<MyBook>()
    var myBooksError by mutableStateOf<String?>(null)
        private set
    var booksCursor by mutableStateOf(PageCursor())
        private set
    var researchCursor by mutableStateOf(PageCursor())
        private set
    var historyCursor by mutableStateOf(PageCursor())
        private set
    var fineReceiptsError by mutableStateOf<String?>(null)
        private set
    /** From `meta.viewer` on the last catalog page; null until the catalog has loaded. */
    var catalogViewer by mutableStateOf<CatalogViewer?>(null)
        private set
    val bookCategories = mutableStateListOf<BookCategory>()
    val inLibraryUses = mutableStateListOf<InLibraryUse>()
    var inLibraryError by mutableStateOf<String?>(null)
        private set
    var librarySchedule by mutableStateOf<LibrarySchedule?>(null)
        private set
    var dashboardSummary by mutableStateOf<DashboardSummary?>(null)
        private set
    val notifications = mutableStateListOf<NotificationItem>()
    var notificationsError by mutableStateOf<String?>(null)
        private set
    val printHistory = mutableStateListOf<PrintRequest>()
    var printHistoryError by mutableStateOf<String?>(null)
        private set
    val printReceipts = mutableStateListOf<PrintReceipt>()
    val reservations = mutableStateListOf<Reservation>()
    var reservationsError by mutableStateOf<String?>(null)
        private set

    var attendancePass by mutableStateOf<AttendancePass?>(null)
        private set

    var profile by mutableStateOf<UserProfile?>(null)
        private set
    var profileAvatar by mutableStateOf<ProfileAvatar?>(null)
        private set
    var isProfileSaving by mutableStateOf(false)
        private set
    var isAvatarUploading by mutableStateOf(false)
        private set
    var profileActionError by mutableStateOf<String?>(null)
        private set

    var printServiceAccepting by mutableStateOf(true)
        private set
    var printUnavailableReason by mutableStateOf<String?>(null)
        private set
    var printDocxAutoCountAvailable by mutableStateOf(true)
        private set
    var isPrintSubmitting by mutableStateOf(false)
        private set
    var printActionError by mutableStateOf<String?>(null)
        private set

    var clearance by mutableStateOf<ClearanceStanding?>(null)
        private set
    var isClearanceLoading by mutableStateOf(false)
        private set
    var clearanceError by mutableStateOf<String?>(null)
        private set

    /** Preview / demo seed; not used by production API flows. */
    fun applyPreviewDashboardSummary(summary: DashboardSummary) {
        dashboardSummary = summary
    }

    /** Preview / demo seed; not used by production API flows. */
    fun applyPreviewClearance(standing: ClearanceStanding) {
        clearance = standing
    }

    /** Preview / demo seed: pretend every list has a second page. */
    fun applyPreviewPaging() {
        booksCursor = PageCursor(1, 2)
        researchCursor = PageCursor(1, 2)
        historyCursor = PageCursor(1, 2)
    }

    /** Preview / demo seed; not used by production API flows. */
    fun applyPreviewSchedule(schedule: LibrarySchedule) {
        librarySchedule = schedule
    }

    /** Preview / demo seed; not used by production API flows. */
    fun applyPreviewProfile(userProfile: UserProfile, avatar: ProfileAvatar? = null) {
        profile = userProfile
        profileAvatar = avatar
        session = session.copy(
            userName = userProfile.fullName.ifBlank { session.userName },
            schoolId = userProfile.schoolId.ifBlank { session.schoolId },
            userType = UserType.fromServerRole(userProfile.role).takeIf {
                userProfile.role.isNotBlank()
            } ?: session.userType,
        )
    }

    fun cartLimit(): Int? = cartLimitFor(session.userType, catalogViewer)

    fun canAddToCart(): Boolean {
        val limit = cartLimit() ?: return true
        return cart.size < limit
    }

    fun isInCart(bookId: String): Boolean = cart.any { it.book.id == bookId }

    fun addToCart(book: Book): AddToCartResult {
        if (isInCart(book.id)) return AddToCartResult.AlreadyInCart
        if (!canAddToCart()) return AddToCartResult.LimitReached
        cart.add(CartItem(book = book, isAvailable = book.availableCopies > 0))
        return AddToCartResult.Success
    }

    fun removeFromCart(bookId: String) {
        cart.removeAll { it.book.id == bookId }
    }

    fun clearCart() {
        cart.clear()
    }

    fun allCartItemsAvailable(): Boolean =
        cart.isNotEmpty() && cart.all { it.isAvailable }

    private companion object {
        const val MAX_PRINT_DOCUMENT_BYTES = 4 * 1024 * 1024
    }

    /**
     * Loads every startup list in parallel; a failing list records its own error and never stops the others.
     * Throws the first failure only when every load failed (for example offline), so a pull-to-refresh can still say so.
     */
    suspend fun refreshStudentData() = withContext(Dispatchers.IO) {
        if (!session.isAuthenticated) return@withContext
        val accountId = session.accountId
        val epoch = auth.beginLoad()
        try {
            val loads = listOf<suspend () -> Unit>(
                { loadBooks() },
                { loadResearch() },
                { loadBorrowingHistory() },
                { loadReservations() },
                { loadFines() },
                { loadNotifications() },
                { loadPrintHistory() },
                { loadPrintReceipts() },
                { loadLibrarySchedule() },
                { loadDashboardSummary() },
                { loadAttendancePass() },
            )
            val failures = coroutineScope { loads.map { load -> async { auth.failureOf(load) } }.awaitAll() }.filterNotNull()
            synchronized(auth.sessionWriteLock) { if (session.isStillSignedInAs(accountId)) auth.lastRefreshFailures = failures.count { (it as? ApiException)?.httpStatus != 404 } }
            if (failures.size == loads.size) throw failures.first()
        } finally {
            auth.endLoad(epoch)
        }
    }

    suspend fun loadBooks(query: String? = null, categoryId: Int? = null) = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = {
                val response = ApiClient.api.books(query = query, categoryId = categoryId)
                val (items, pagination) = ApiClient.unwrapPage(response)
                Triple(items.map { it.toBook() }, pagination?.totalPages ?: 1, response.body()?.meta?.viewer)
            },
        ) { (rows, totalPages, viewer) ->
            books.clear()
            books.addAll(rows)
            booksCursor = PageCursor(1, totalPages, query, categoryId)
            viewer?.let { catalogViewer = it.toCatalogViewer() }
        }
    }

    /** Appends the next catalog page of the current search; no-op on the last page. */
    suspend fun loadMoreBooks() = withContext(Dispatchers.IO) {
        val from = booksCursor
        val next = from.takeIf { it.hasMore }?.next() ?: return@withContext
        val response = ApiClient.api.books(query = next.query, page = next.page, categoryId = next.categoryId)
        val (items, pagination) = ApiClient.unwrapPage(response)
        if (booksCursor != from) return@withContext // a new search replaced the list meanwhile
        books.addAll(newItems(books, items.map { it.toBook() }) { it.id })
        booksCursor = next.copy(totalPages = pagination?.totalPages ?: next.totalPages)
        response.body()?.meta?.viewer?.let { catalogViewer = it.toCatalogViewer() }
    }

    /** Server category list for the catalog filter; keeps the old list if the call fails. */
    suspend fun loadBookCategories() = withContext(Dispatchers.IO) {
        val items = ApiClient.unwrap(ApiClient.api.bookCategories()).mapNotNull { dto ->
            val id = dto.categoryId ?: return@mapNotNull null
            BookCategory(id, dto.categoryName.orEmpty().ifBlank { return@mapNotNull null })
        }
        bookCategories.clear()
        bookCategories.addAll(items)
    }

    /** The loaded book, or the server's copy when it is on a page not loaded yet. */
    suspend fun findOrFetchBook(bookId: String): Book? = withContext(Dispatchers.IO) {
        books.find { it.id == bookId }?.let { return@withContext it }
        val titleId = bookId.toIntOrNull() ?: return@withContext null
        ApiClient.unwrap(ApiClient.api.bookOverview(titleId)).toBook()
    }

    /** The loaded research record, or the server's copy when it is on a page not loaded yet. */
    suspend fun findOrFetchResearch(researchId: String): Research? = withContext(Dispatchers.IO) {
        research.find { it.id == researchId }?.let { return@withContext it }
        val id = researchId.toIntOrNull() ?: return@withContext null
        ApiClient.unwrap(ApiClient.api.researchOverview(id)).toResearch()
    }

    suspend fun loadInLibraryUses() = withContext(Dispatchers.IO) {
        try {
            val rows = ApiClient.unwrap(ApiClient.api.inLibraryUses())
            inLibraryUses.clear()
            inLibraryUses.addAll(rows.map { it.toInLibraryUse() })
            inLibraryError = null
        } catch (error: ApiException) {
            inLibraryError = userFacingMessage(error, "In-library history is unavailable.")
            throw error
        }
    }

    private fun CatalogViewerDto.toCatalogViewer() = CatalogViewer(
        activeBookCount = activeBookCount ?: 0,
        bookLimit = bookLimit,
    )

    private fun InLibraryUseDto.toInLibraryUse() = InLibraryUse(
        id = (useId ?: 0L).toString(),
        title = title.orEmpty().ifBlank { "Library copy" },
        barcode = barcode.orEmpty(),
        status = status.orEmpty(),
        handBackBy = handBackBy.orEmpty(),
    )

    private fun BookCatalogItemDto.toBook(): Book = Book(
        id = (titleId ?: 0).toString(),
        title = title.orEmpty(),
        author = author.orEmpty(),
        isbn = isbn.orEmpty(),
        category = categoryName.orEmpty().ifBlank { "General" },
        yearPublished = publicationYear ?: 0,
        publisher = publisher.orEmpty().ifBlank { "—" },
        shelfLocation = shelfLocation.orEmpty().ifBlank { "—" },
        availableCopies = availableCopiesCount ?: 0,
        totalCopies = totalCopiesCount ?: 0,
        description = currentAvailabilityStatus.orEmpty(),
        callNumber = callNumber.orEmpty(),
        previewBarcode = previewBarcode?.takeIf { it.isNotBlank() },
    )

    suspend fun loadResearch(query: String? = null) = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = {
                val (items, pagination) = ApiClient.unwrapPage(ApiClient.api.research(query = query))
                items.map { it.toResearch() } to (pagination?.totalPages ?: 1)
            },
        ) { (rows, totalPages) ->
            research.clear()
            research.addAll(rows)
            researchCursor = PageCursor(1, totalPages, query)
        }
    }

    /** Appends the next research page of the current search; no-op on the last page. */
    suspend fun loadMoreResearch() = withContext(Dispatchers.IO) {
        val from = researchCursor
        val next = from.takeIf { it.hasMore }?.next() ?: return@withContext
        val (items, pagination) = ApiClient.unwrapPage(ApiClient.api.research(query = next.query, page = next.page))
        if (researchCursor != from) return@withContext
        research.addAll(newItems(research, items.map { it.toResearch() }) { it.id })
        researchCursor = next.copy(totalPages = pagination?.totalPages ?: next.totalPages)
    }

    private fun ResearchCatalogItemDto.toResearch(): Research = Research(
        id = (titleId ?: 0).toString(),
        title = title.orEmpty(),
        author = authors.orEmpty(),
        category = department.orEmpty().ifBlank { "Research" },
        yearPublished = publicationYear ?: 0,
        abstract = abstractText.orEmpty(),
        shelfLocation = shelfLocation.orEmpty().ifBlank { "—" },
    )

    /** Loads borrowing history pages 1..[pages], so a refresh after an action keeps the user's place. */
    suspend fun loadBorrowingHistory(pages: Int = 1) = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = {
                fetchPages(upTo = pages, key = { record: BorrowingRecord -> record.id }) { page ->
                    val data = ApiClient.unwrap(ApiClient.api.borrowingHistory(page = page))
                    (data.items ?: emptyList()).map { it.toBorrowingRecord() } to (data.pagination?.totalPages ?: 1)
                }
            },
            setError = { historyError = it },
            fallback = "Your borrowing history could not be loaded.",
        ) { (rows, cursor) ->
            borrowingHistory.clear()
            borrowingHistory.addAll(rows)
            historyCursor = cursor
        }
    }

    /** Appends the next borrowing-history page; no-op on the last page. */
    suspend fun loadMoreBorrowingHistory() = withContext(Dispatchers.IO) {
        val from = historyCursor
        val next = from.takeIf { it.hasMore }?.next() ?: return@withContext
        val data = ApiClient.unwrap(ApiClient.api.borrowingHistory(page = next.page))
        if (historyCursor != from) return@withContext
        val rows = (data.items ?: emptyList()).map { it.toBorrowingRecord() }
        borrowingHistory.addAll(newItems(borrowingHistory, rows) { it.id })
        historyCursor = next.copy(totalPages = data.pagination?.totalPages ?: next.totalPages)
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
            ),
            borrowDate = formatDate(borrowDate) ?: "—",
            dueDate = formatDate(dueDate) ?: "—",
            returnDate = formatDate(returnDate),
            borrowStatus = borrowStatus,
            fineStatus = FineStatus.NONE,
        )
    }

    /**
     * Drops cart titles the server already has an active loan or request for; returns how many.
     * If the check fails for any reason (route not deployed, offline, bad reply) the cart is left as it is.
     */
    suspend fun syncCartWithServer(): Int = withContext(Dispatchers.IO) {
        val active = orNullOnFailure { ApiClient.unwrap(ApiClient.api.cartState()).activeTitleIds }
        val drop = cartAfterSync(cart.map { it.book.id }, active)
        if (drop.isNotEmpty()) cart.removeAll { it.book.id in drop }
        drop.size
    }

    /** The borrowed collection; the endpoint is new, so a missing route shows as an error state. */
    suspend fun loadMyBooks() = withContext(Dispatchers.IO) {
        try {
            val rows = ApiClient.unwrap(ApiClient.api.myBooks()).items.orEmpty()
            myBooks.clear()
            myBooks.addAll(myBooksCollection(rows))
            myBooksError = null
        } catch (error: Exception) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            myBooksError = userFacingMessage(error, "Your book collection could not be loaded.")
            throw error
        }
    }

    suspend fun loadReservations() = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = {
                ApiClient.unwrap(ApiClient.api.reservations()).map { item ->
                    Reservation(
                        id = (item.reservationId ?: 0).toString(),
                        book = Book(
                            id = (item.titleId ?: 0).toString(),
                            title = item.title.orEmpty(),
                            author = item.author.orEmpty(),
                            isbn = "",
                            category = "",
                            yearPublished = 0,
                            publisher = "",
                            shelfLocation = "",
                            availableCopies = 0,
                            totalCopies = 0,
                            description = item.status.orEmpty(),
                        ),
                        queuePosition = item.queuePosition ?: 0,
                        dateReserved = formatDate(item.reservedAt) ?: "—",
                        status = item.status.orEmpty(),
                        pickupDeadline = formatDate(item.pickupDeadline),
                    )
                }
            },
            setError = { reservationsError = it },
            fallback = "Your reservations could not be loaded.",
        ) { rows ->
            reservations.clear()
            reservations.addAll(rows)
        }
    }

    suspend fun loadFines() = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = {
                (ApiClient.unwrap(ApiClient.api.fines()).items ?: emptyList()).map { item ->
                    val unpaid = (item.balance ?: 0.0) > 0.0 ||
                        item.status?.contains("unpaid", ignoreCase = true) == true ||
                        item.status?.equals("Open", ignoreCase = true) == true
                    FineRecord(
                        id = item.id ?: (item.fineId ?: 0).toString(),
                        bookTitle = item.title.orEmpty().ifBlank { item.type.orEmpty() },
                        amount = item.balance ?: item.assessed ?: 0.0,
                        reason = item.reason.orEmpty(),
                        dateIssued = formatDate(item.occurredAt) ?: "—",
                        paymentStatus = if (unpaid) FineStatus.UNPAID else FineStatus.PAID,
                        paymentDate = null,
                    )
                }
            },
            setError = { finesError = it },
            fallback = "Your fines could not be loaded.",
        ) { rows ->
            fines.clear()
            fines.addAll(rows)
        }
        loadFineReceipts()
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
        val id = receiptId.toLongOrNull()
            ?: throw ApiException("This receipt could not be downloaded.")
        downloadPdf { ApiClient.api.fineReceiptPdf(id) }
    }

    suspend fun loadNotifications() = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = {
                (ApiClient.unwrap(ApiClient.api.notifications()).items ?: emptyList()).map { item ->
                    val category = when {
                        item.type?.contains("print", ignoreCase = true) == true -> NotificationCategory.PRINTING
                        item.type?.contains("book", ignoreCase = true) == true -> NotificationCategory.BOOKS
                        item.type?.contains("remind", ignoreCase = true) == true -> NotificationCategory.REMINDERS
                        else -> NotificationCategory.GENERAL
                    }
                    NotificationItem(
                        id = (item.notificationId ?: 0).toString(),
                        title = item.title.orEmpty(),
                        message = item.body.orEmpty(),
                        time = formatDate(item.createdAt) ?: "—",
                        category = category,
                        isRead = item.isRead == true,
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

    /** Occupancy and the current announcement; the dashboard hides them while this is null. */
    suspend fun loadDashboardSummary() = withContext(Dispatchers.IO) {
        auth.tracked(fetch = { ApiClient.unwrap(ApiClient.api.userDashboard()).toSummary() }) { dashboardSummary = it }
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
                loadBorrowingHistory(pages = historyCursor.page)
            } catch (error: ApiException) {
                auth.lastError = userFacingMessage(error, "Unable to cancel the borrow request.")
                throw error
            }
        }

    suspend fun reportLostBook(transactionId: String) = withContext(Dispatchers.IO) {
        val id = transactionId.toIntOrNull()
            ?: throw ApiException("This loan could not be reported as lost.")
        try {
            ApiClient.unwrap(ApiClient.api.reportLostBook(id))
            loadBorrowingHistory(pages = historyCursor.page)
            runCatching { loadClearance() }
        } catch (error: ApiException) {
            auth.lastError = userFacingMessage(error, "Unable to report the lost book.")
            throw error
        }
    }

    suspend fun loadPrintServiceStatus() = withContext(Dispatchers.IO) {
        val status = ApiClient.unwrap(ApiClient.api.printServiceStatus())
        printServiceAccepting = status.isAccepting()
        printUnavailableReason = status.unavailableReason
        printDocxAutoCountAvailable = status.docxAutoCountAvailable != false
    }

    suspend fun loadPrintHistory() = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = { ApiClient.unwrap(ApiClient.api.printRequests()).map { it.toPrintRequest() } },
            setError = { printHistoryError = it },
            fallback = "Your print requests could not be loaded.",
        ) { rows ->
            printHistory.clear()
            printHistory.addAll(rows)
        }
    }

    suspend fun loadPrintReceipts() = withContext(Dispatchers.IO) {
        auth.tracked(fetch = { ApiClient.unwrap(ApiClient.api.printReceipts()).map { it.toPrintReceipt() } }) { rows ->
            printReceipts.clear()
            printReceipts.addAll(rows)
        }
    }

    suspend fun loadPrintReceiptPdf(receiptId: String): ByteArray = withContext(Dispatchers.IO) {
        val id = receiptId.toIntOrNull()
            ?: throw ApiException("This receipt could not be downloaded.")
        try {
            downloadPdf { ApiClient.api.printReceiptPdf(id) }
        } catch (error: ApiException) {
            printActionError = userFacingMessage(error, "Unable to download the receipt.")
            throw error
        }
    }

    suspend fun loadPrintInvoicePdf(requestId: String): ByteArray = withContext(Dispatchers.IO) {
        val id = requestId.toIntOrNull()
            ?: throw ApiException("This invoice could not be downloaded.")
        downloadPdf { ApiClient.api.printInvoicePdf(id) }
    }

    suspend fun quotePrint(
        fileBytes: ByteArray,
        fileName: String,
        mimeType: String,
        copies: Int,
        printType: String,
        paperSize: String,
    ): PrintQuote = withContext(Dispatchers.IO) {
        if (fileBytes.size > MAX_PRINT_DOCUMENT_BYTES) {
            throw ApiException("The document must not exceed 4 MB.")
        }
        if (copies !in 1..50) {
            throw ApiException("Enter 1–50 copies.")
        }
        val document = fileBytes.toDocumentPart(fileName, mimeType)
        val quote = ApiClient.unwrap(
            ApiClient.api.quotePrint(
                document = document,
                numberOfCopies = copies.toFormBody(),
                printType = printType.toFormBody(),
                paperSize = paperSize.toFormBody(),
            ),
        )
        val pageCount = quote.pageCount ?: throw ApiException("Unable to read the document page count.")
        val sha = quote.documentSha256?.takeIf { it.isNotBlank() }
            ?: throw ApiException("Unable to verify the document for quoting.")
        PrintQuote(
            pageCount = pageCount,
            totalSheets = quote.totalSheets ?: (pageCount * copies),
            calculatedCost = quote.calculatedCost ?: 0.0,
            documentSha256 = sha,
            printableFileName = quote.printableFileName,
        )
    }

    suspend fun submitPrint(
        fileBytes: ByteArray,
        fileName: String,
        mimeType: String,
        copies: Int,
        printType: String,
        paperSize: String,
        quote: PrintQuote,
        notes: String,
    ) = withContext(Dispatchers.IO) {
        isPrintSubmitting = true
        printActionError = null
        try {
            if (!printServiceAccepting) {
                throw ApiException(
                    printUnavailableReason?.takeIf { it.isNotBlank() }
                        ?: "The printing service is not accepting requests right now.",
                )
            }
            if (fileBytes.size > MAX_PRINT_DOCUMENT_BYTES) {
                throw ApiException("The document must not exceed 4 MB.")
            }
            val document = fileBytes.toDocumentPart(fileName, mimeType)
            val notesBody = notes.trim().takeIf { it.isNotEmpty() }?.toFormBody()
            ApiClient.unwrap(
                ApiClient.api.submitPrintRequest(
                    document = document,
                    numberOfCopies = copies.toFormBody(),
                    pageCount = quote.pageCount.toFormBody(),
                    documentSha256 = quote.documentSha256.toFormBody(),
                    quotedCost = quote.calculatedCost.toString().toFormBody(),
                    printType = printType.toFormBody(),
                    paperSize = paperSize.toFormBody(),
                    optionalNotes = notesBody,
                ),
            )
            loadPrintHistory()
        } catch (error: ApiException) {
            printActionError = userFacingMessage(error, "Unable to submit the print request.")
            throw error
        } catch (error: Exception) {
            printActionError = userFacingMessage(error, "Unable to submit the print request.")
            throw error
        } finally {
            isPrintSubmitting = false
        }
    }

    suspend fun cancelPrint(requestId: String) = withContext(Dispatchers.IO) {
        printActionError = null
        val id = requestId.toIntOrNull()
            ?: throw ApiException("This print request could not be cancelled.")
        try {
            ApiClient.unwrap(ApiClient.api.cancelPrintRequest(id))
            loadPrintHistory()
        } catch (error: ApiException) {
            printActionError = userFacingMessage(error, "Unable to cancel the print request.")
            throw error
        }
    }

    suspend fun loadClearance() = withContext(Dispatchers.IO) {
        isClearanceLoading = true
        clearanceError = null
        try {
            val dto = ApiClient.unwrap(ApiClient.api.clearanceMe())
            clearance = dto.toClearanceStanding()
        } catch (error: ApiException) {
            clearanceError = userFacingMessage(error, "Unable to load your clearance status.")
            throw error
        } finally {
            isClearanceLoading = false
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
                schoolId = pass.profile?.schoolId ?: session.schoolId,
                fullName = pass.profile?.name ?: session.userName,
                role = pass.profile?.role ?: session.userType.displayName,
                visitsThisMonth = pass.summary?.visitsThisMonth ?: 0,
                todayCheckIn = pass.summary?.todayCheckIn,
                commonPurpose = pass.summary?.commonPurpose,
                qrBitmap = png,
            )
        }
    }

    suspend fun submitBorrowCart(): String = withContext(Dispatchers.IO) {
        val titleIds = cart.mapNotNull { it.book.id.toIntOrNull() }
        if (titleIds.isEmpty()) throw ApiException("Your cart is empty.")
        val receipt = ApiClient.unwrap(ApiClient.api.submitBorrowRequest(BorrowSubmitRequest(titleIds)))
        clearCart()
        loadBorrowingHistory()
        receipt.instructions
            ?: "Your borrow request was submitted. Claim the books at the library desk."
    }

    suspend fun reserveBook(book: Book) =
        withContext(Dispatchers.IO) {
            val titleId = book.id.toIntOrNull()
                ?: throw ApiException("This book could not be reserved.")
            ApiClient.unwrap(ApiClient.api.reserveBook(ReserveRequestDto(bookTitleId = titleId)))
            loadReservations()
        }

    suspend fun cancelReservation(reservationId: String) = withContext(Dispatchers.IO) {
        val id = reservationId.toIntOrNull()
            ?: throw ApiException("This reservation could not be updated.")
        ApiClient.unwrap(ApiClient.api.cancelReservation(id))
        loadReservations()
    }

    suspend fun loadProfile() = withContext(Dispatchers.IO) {
        val dto = ApiClient.unwrap(ApiClient.api.profileMe())
        profile = dto.toUserProfile()
    }

    suspend fun loadProfileAvatar() = withContext(Dispatchers.IO) {
        val dto = ApiClient.unwrap(ApiClient.api.profileAvatarMe())
        profileAvatar = dto.toProfileAvatar()
    }

    suspend fun refreshProfileScreen() = withContext(Dispatchers.IO) {
        val epoch = auth.beginLoad()
        auth.lastError = null
        try {
            loadProfile()
            loadProfileAvatar()
        } catch (error: ApiException) {
            auth.lastError = userFacingMessage(error, "Unable to load your profile.")
            throw error
        } finally {
            auth.endLoad(epoch)
        }
    }

    suspend fun saveProfile(
        firstName: String,
        lastName: String,
        programStrand: String?,
        yearGradeLevel: String?,
    ) = withContext(Dispatchers.IO) {
        isProfileSaving = true
        profileActionError = null
        try {
            ApiClient.unwrap(
                ApiClient.api.updateProfileMe(
                    ProfileUpdateRequest(
                        firstName = firstName.trim(),
                        lastName = lastName.trim(),
                        programStrand = programStrand?.trim()?.takeIf { it.isNotEmpty() },
                        yearGradeLevel = yearGradeLevel?.trim()?.takeIf { it.isNotEmpty() },
                    ),
                ),
            )
            // PATCH /profile/me returns { id, changed_fields }, not the full profile.
            loadProfile()
            val updated = profile ?: throw ApiException("Profile saved, but the updated details could not be loaded.")
            val stored = sessionStore.getSession()
            if (stored != null) {
                val displayName = updated.fullName.ifBlank {
                    listOf(updated.firstName, updated.lastName)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                }.ifBlank { stored.fullName }
                sessionStore.save(
                    token = stored.token,
                    accountId = stored.accountId,
                    schoolId = updated.schoolId.ifBlank { stored.schoolId },
                    fullName = displayName,
                    role = updated.role.ifBlank { stored.role },
                )
                session = session.copy(
                    userName = displayName,
                    schoolId = updated.schoolId.ifBlank { session.schoolId },
                )
            }
        } catch (error: ApiException) {
            profileActionError = userFacingMessage(error, "Unable to update your profile.")
            throw error
        } finally {
            isProfileSaving = false
        }
    }

    suspend fun uploadProfileAvatar(imageBytes: ByteArray, mimeType: String, fileName: String) =
        withContext(Dispatchers.IO) {
            isAvatarUploading = true
            profileActionError = null
            try {
                val mediaType = mimeType.toMediaTypeOrNull() ?: "image/jpeg".toMediaType()
                val body = imageBytes.toRequestBody(mediaType)
                val part = MultipartBody.Part.createFormData("image", fileName, body)
                ApiClient.unwrap(ApiClient.api.uploadProfileAvatarMe(part))
                // Upload returns { status: "Pending" }; reload for signed URL / rejection state.
                loadProfileAvatar()
            } catch (error: ApiException) {
                profileActionError = userFacingMessage(error, "Unable to upload your photo.")
                throw error
            } finally {
                isAvatarUploading = false
            }
        }

    private fun ProfileMeDto.toUserProfile(): UserProfile {
        val composed = listOf(firstName, lastName).filter { !it.isNullOrBlank() }.joinToString(" ")
        return UserProfile(
            accountId = accountId ?: id ?: 0,
            schoolId = schoolId.orEmpty(),
            firstName = firstName.orEmpty(),
            lastName = lastName.orEmpty(),
            fullName = fullName?.takeIf { it.isNotBlank() } ?: composed,
            email = email.orEmpty(),
            role = role.orEmpty(),
            programStrand = programStrand.orEmpty(),
            yearGradeLevel = yearGradeLevel.orEmpty(),
            status = (accountStatus ?: status).orEmpty(),
        )
    }

    private fun ProfileAvatarDto.toProfileAvatar(): ProfileAvatar {
        val raw = resolvedStatus().orEmpty()
        val mapped = when {
            raw.isBlank() && resolvedUrl().isNullOrBlank() -> AvatarApprovalStatus.NONE
            raw.contains("pend", ignoreCase = true) -> AvatarApprovalStatus.PENDING
            raw.contains("reject", ignoreCase = true) ||
                raw.contains("denied", ignoreCase = true) -> AvatarApprovalStatus.REJECTED
            raw.contains("approv", ignoreCase = true) ||
                raw.equals("active", ignoreCase = true) -> AvatarApprovalStatus.APPROVED
            !resolvedUrl().isNullOrBlank() -> AvatarApprovalStatus.APPROVED
            else -> AvatarApprovalStatus.UNKNOWN
        }
        return ProfileAvatar(
            status = mapped,
            imageUrl = resolvedUrl(),
            rejectionReason = resolvedRejectionReason(),
            note = message,
        )
    }

    private fun clearFeatureData() {
        cart.clear()
        books.clear()
        research.clear()
        borrowingHistory.clear()
        historyError = null
        fines.clear()
        finesError = null
        fineReceipts.clear()
        fineReceiptsError = null
        librarySchedule = null
        dashboardSummary = null
        myBooks.clear()
        myBooksError = null
        catalogViewer = null
        bookCategories.clear()
        inLibraryUses.clear()
        inLibraryError = null
        booksCursor = PageCursor()
        researchCursor = PageCursor()
        historyCursor = PageCursor()
        notifications.clear()
        notificationsError = null
        printHistory.clear()
        printHistoryError = null
        printReceipts.clear()
        reservations.clear()
        reservationsError = null
        attendancePass = null
        profile = null
        profileAvatar = null
        isProfileSaving = false
        isAvatarUploading = false
        profileActionError = null
        printActionError = null
        printServiceAccepting = true
        printUnavailableReason = null
        clearance = null
        clearanceError = null
        printDocxAutoCountAvailable = true
        isPrintSubmitting = false
        isClearanceLoading = false
    }

    private fun PrintReceiptDto.toPrintReceipt(): PrintReceipt {
        return PrintReceipt(
            id = (printReceiptId ?: 0).toString(),
            receiptNumber = receiptNumber.orEmpty(),
            verificationCode = verificationCode.orEmpty(),
            fileName = fileName.orEmpty().ifBlank { "Print receipt" },
            amountReceived = amountReceived ?: 0.0,
            printType = printType.orEmpty(),
            paperSize = paperSize.orEmpty(),
            copies = numberOfCopies ?: 1,
            pageCount = pageCount ?: 0,
            receivedAt = formatDate(receivedAt) ?: "—",
            receivedBy = receivedBy.orEmpty(),
            status = receiptStatus.orEmpty(),
        )
    }

    private fun PrintRequestDto.toPrintRequest(): PrintRequest {
        val status = when (jobStatus?.lowercase()) {
            "printing" -> PrintStatus.PRINTING
            "ready for pickup" -> PrintStatus.READY
            "completed" -> PrintStatus.COMPLETED
            "cancelled" -> PrintStatus.CANCELLED
            else -> PrintStatus.PENDING
        }
        val cost = calculatedCost ?: 0.0
        return PrintRequest(
            id = (requestId ?: 0).toString(),
            fileName = fileName.orEmpty(),
            copies = numberOfCopies ?: 1,
            printType = printType.orEmpty(),
            isColored = printType?.contains("color", ignoreCase = true) == true,
            note = paperSize.orEmpty(),
            totalCost = cost,
            amountPaid = if (paymentStatus.equals("Paid", ignoreCase = true)) cost else 0.0,
            status = status,
            dateSubmitted = formatDate(createdAt) ?: "—",
            paymentStatus = paymentStatus.orEmpty(),
            pageCount = pageCount ?: 0,
        )
    }

    private fun ClearanceRecordDto.toClearanceStanding(): ClearanceStanding {
        val statusText = (status ?: computedStatus).orEmpty()
        val cleared = statusText.equals("Cleared", ignoreCase = true)
        return ClearanceStanding(
            isCleared = cleared,
            statusLabel = if (cleared) "Cleared" else "Not Cleared",
            reason = reason.orEmpty(),
            scheduleLine = clearanceScheduleLine(schedule),
            pastDeadline = isPastClearanceDeadline(schedule, java.time.Instant.now()),
            checkedAt = checkedAt,
            activeLoans = summary?.activeLoans ?: loans.orEmpty().size,
            unpaidOverdueFines = summary?.unpaidOverdueFines ?: fines.orEmpty().size,
            unpaidReplacementCharges = summary?.unpaidReplacementCharges ?: 0.0,
            totalOutstanding = summary?.totalOutstanding
                ?: ((fines.orEmpty().sumOf { it.amount ?: 0.0 }) +
                    (lostBooks.orEmpty().sumOf { it.replacementCharge ?: 0.0 })),
            loans = loans.orEmpty().map { loan ->
                ClearanceLoanItem(
                    title = loan.title.orEmpty().ifBlank { "Untitled" },
                    status = loan.status.orEmpty(),
                    dueAt = formatDate(loan.dueAt),
                    currentFine = loan.currentFine ?: 0.0,
                )
            },
            fines = fines.orEmpty().map { fine ->
                ClearanceFineItem(
                    title = fine.title.orEmpty().ifBlank { "Fine" },
                    amount = fine.amount ?: 0.0,
                    basis = fine.basis,
                )
            },
            lostBooks = lostBooks.orEmpty().map { lost ->
                ClearanceLostBookItem(
                    title = lost.title.orEmpty().ifBlank { "Lost item" },
                    status = lost.status.orEmpty(),
                    replacementCharge = lost.replacementCharge ?: 0.0,
                    paymentStatus = lost.paymentStatus.orEmpty(),
                )
            },
            activeOverrideReason = activeOverride?.reason,
        )
    }

    private fun ByteArray.toDocumentPart(fileName: String, mimeType: String): MultipartBody.Part {
        val mediaType = mimeType.toMediaTypeOrNull() ?: "application/pdf".toMediaType()
        val body = toRequestBody(mediaType)
        return MultipartBody.Part.createFormData("document", fileName, body)
    }

    private fun String.toFormBody(): RequestBody =
        toRequestBody("text/plain".toMediaType())

    private fun Int.toFormBody(): RequestBody = toString().toFormBody()

    private suspend fun downloadPdf(call: suspend () -> Response<ResponseBody>): ByteArray {
        val response = call()
        if (!response.isSuccessful) {
            val code = ApiClient.endSessionIfNeeded(response)
            throw ApiException(
                message = when (response.code()) {
                    404 -> "This feature is not available right now."
                    401 -> "Sign-in is required."
                    403 -> "You do not have access to this action."
                    else -> "Unable to download the receipt."
                },
                code = code,
                httpStatus = response.code(),
            )
        }
        return response.body()?.bytes()
            ?: throw ApiException("The receipt PDF was empty.")
    }

    private fun formatDate(value: String?): String? {
        if (value.isNullOrBlank()) return null
        return value.take(10)
    }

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
