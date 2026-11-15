package com.example.stismartlib.data

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.stismartlib.data.models.ActivationAvailability
import com.example.stismartlib.data.models.AddToCartResult
import com.example.stismartlib.data.models.AttendancePass
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.BookCategory
import com.example.stismartlib.data.models.CartItem
import com.example.stismartlib.data.models.CatalogViewer
import com.example.stismartlib.data.models.ClearanceStanding
import com.example.stismartlib.data.models.DashboardSummary
import com.example.stismartlib.data.models.LibrarySchedule
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.LoginOutcome
import com.example.stismartlib.data.models.PasswordResetChallenge
import com.example.stismartlib.data.models.PrintQuote
import com.example.stismartlib.data.models.ProfileAvatar
import com.example.stismartlib.data.models.Research
import com.example.stismartlib.data.models.Reservation
import com.example.stismartlib.data.models.UserProfile
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.network.dto.BookCatalogItemDto
import com.example.stismartlib.network.dto.BorrowSubmitRequest
import com.example.stismartlib.network.dto.CatalogViewerDto
import com.example.stismartlib.network.dto.ResearchCatalogItemDto
import com.example.stismartlib.network.dto.ReserveRequestDto
import com.example.stismartlib.session.SessionStorage
import com.example.stismartlib.data.models.UserType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

class LibraryRepository(
    private val sessionStore: SessionStorage,
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
) {
    internal val auth = AuthSessionRepository(sessionStore, clock) { clearFeatureData() }
    internal val profileRepository = ProfileRepository(auth, sessionStore)
    internal val printing = PrintingRepository(auth)
    internal val lists = DashboardListsRepository(auth)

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

    val profile: UserProfile? get() = profileRepository.profile
    val profileAvatar: ProfileAvatar? get() = profileRepository.profileAvatar
    val isProfileSaving: Boolean get() = profileRepository.isProfileSaving
    val isAvatarUploading: Boolean get() = profileRepository.isAvatarUploading
    val profileActionError: String? get() = profileRepository.profileActionError

    /** Preview / demo seed; not used by production API flows. */
    fun applyPreviewProfile(userProfile: UserProfile, avatar: ProfileAvatar? = null) =
        profileRepository.applyPreviewProfile(userProfile, avatar)

    suspend fun loadProfile() = profileRepository.loadProfile()

    suspend fun loadProfileAvatar() = profileRepository.loadProfileAvatar()

    suspend fun refreshProfileScreen() = profileRepository.refreshProfileScreen()

    suspend fun saveProfile(
        firstName: String,
        lastName: String,
        programStrand: String?,
        yearGradeLevel: String?,
    ) = profileRepository.saveProfile(firstName, lastName, programStrand, yearGradeLevel)

    suspend fun uploadProfileAvatar(imageBytes: ByteArray, mimeType: String, fileName: String) =
        profileRepository.uploadProfileAvatar(imageBytes, mimeType, fileName)

    val printHistory get() = printing.printHistory
    val printHistoryError: String? get() = printing.printHistoryError
    val printReceipts get() = printing.printReceipts
    val printServiceAccepting: Boolean get() = printing.printServiceAccepting
    val printUnavailableReason: String? get() = printing.printUnavailableReason
    val printDocxAutoCountAvailable: Boolean get() = printing.printDocxAutoCountAvailable
    val isPrintSubmitting: Boolean get() = printing.isPrintSubmitting
    val printActionError: String? get() = printing.printActionError

    suspend fun loadPrintServiceStatus() = printing.loadPrintServiceStatus()

    suspend fun loadPrintHistory() = printing.loadPrintHistory()

    suspend fun loadPrintReceipts() = printing.loadPrintReceipts()

    suspend fun loadPrintReceiptPdf(receiptId: String): ByteArray = printing.loadPrintReceiptPdf(receiptId)

    suspend fun loadPrintInvoicePdf(requestId: String): ByteArray = printing.loadPrintInvoicePdf(requestId)

    suspend fun quotePrint(
        fileBytes: ByteArray,
        fileName: String,
        mimeType: String,
        copies: Int,
        printType: String,
        paperSize: String,
    ): PrintQuote = printing.quotePrint(fileBytes, fileName, mimeType, copies, printType, paperSize)

    suspend fun submitPrint(
        fileBytes: ByteArray,
        fileName: String,
        mimeType: String,
        copies: Int,
        printType: String,
        paperSize: String,
        quote: PrintQuote,
        notes: String,
    ) = printing.submitPrint(fileBytes, fileName, mimeType, copies, printType, paperSize, quote, notes)

    suspend fun cancelPrint(requestId: String) = printing.cancelPrint(requestId)

    val borrowingHistory get() = lists.borrowingHistory
    val historyError: String? get() = lists.historyError
    val fines get() = lists.fines
    val finesError: String? get() = lists.finesError
    val fineReceipts get() = lists.fineReceipts
    val myBooks get() = lists.myBooks
    val myBooksError: String? get() = lists.myBooksError
    val historyCursor: PageCursor get() = lists.historyCursor
    val fineReceiptsError: String? get() = lists.fineReceiptsError
    val inLibraryUses get() = lists.inLibraryUses
    val inLibraryError: String? get() = lists.inLibraryError
    val librarySchedule: LibrarySchedule? get() = lists.librarySchedule
    val dashboardSummary: DashboardSummary? get() = lists.dashboardSummary
    val notifications get() = lists.notifications
    val notificationsError: String? get() = lists.notificationsError
    val attendancePass: AttendancePass? get() = lists.attendancePass
    val clearance: ClearanceStanding? get() = lists.clearance
    val isClearanceLoading: Boolean get() = lists.isClearanceLoading
    val clearanceError: String? get() = lists.clearanceError

    /** Preview / demo seed; not used by production API flows. */
    fun applyPreviewDashboardSummary(summary: DashboardSummary) = lists.applyPreviewDashboardSummary(summary)

    /** Preview / demo seed; not used by production API flows. */
    fun applyPreviewClearance(standing: ClearanceStanding) = lists.applyPreviewClearance(standing)

    /** Preview / demo seed; not used by production API flows. */
    fun applyPreviewSchedule(schedule: LibrarySchedule) = lists.applyPreviewSchedule(schedule)

    suspend fun loadInLibraryUses() = lists.loadInLibraryUses()

    /** Loads borrowing history pages 1..[pages], so a refresh after an action keeps the user's place. */
    suspend fun loadBorrowingHistory(pages: Int = 1) = lists.loadBorrowingHistory(pages)

    /** Appends the next borrowing-history page; no-op on the last page. */
    suspend fun loadMoreBorrowingHistory() = lists.loadMoreBorrowingHistory()

    /** The borrowed collection; the endpoint is new, so a missing route shows as an error state. */
    suspend fun loadMyBooks() = lists.loadMyBooks()

    suspend fun loadFines() = lists.loadFines()

    suspend fun loadFineReceiptPdf(receiptId: String): ByteArray = lists.loadFineReceiptPdf(receiptId)

    suspend fun loadNotifications() = lists.loadNotifications()

    /** Occupancy and the current announcement; the dashboard hides them while this is null. */
    suspend fun loadDashboardSummary() = lists.loadDashboardSummary()

    /** Opening hours and closures; screens hide the schedule while this is null. */
    suspend fun loadLibrarySchedule() = lists.loadLibrarySchedule()

    suspend fun markNotificationRead(notificationId: String) = lists.markNotificationRead(notificationId)

    suspend fun markAllNotificationsRead() = lists.markAllNotificationsRead()

    suspend fun deleteNotification(notificationId: String) = lists.deleteNotification(notificationId)

    suspend fun clearAllNotifications() = lists.clearAllNotifications()

    suspend fun cancelBorrowRequest(transactionId: String, reason: String? = null) =
        lists.cancelBorrowRequest(transactionId, reason)

    suspend fun reportLostBook(transactionId: String) = lists.reportLostBook(transactionId)

    suspend fun loadClearance() = lists.loadClearance()

    suspend fun loadAttendancePass() = lists.loadAttendancePass()

    val cart = mutableStateListOf<CartItem>()
    val books = mutableStateListOf<Book>()
    val research = mutableStateListOf<Research>()
    var booksCursor by mutableStateOf(PageCursor())
        private set
    var researchCursor by mutableStateOf(PageCursor())
        private set
    /** From `meta.viewer` on the last catalog page; null until the catalog has loaded. */
    var catalogViewer by mutableStateOf<CatalogViewer?>(null)
        private set
    val bookCategories = mutableStateListOf<BookCategory>()
    val reservations = mutableStateListOf<Reservation>()
    var reservationsError by mutableStateOf<String?>(null)
        private set

    /** Preview / demo seed: pretend every list has a second page. */
    fun applyPreviewPaging() {
        booksCursor = PageCursor(1, 2)
        researchCursor = PageCursor(1, 2)
        lists.applyPreviewHistoryPaging()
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
                { lists.loadBorrowingHistory() },
                { loadReservations() },
                { lists.loadFines() },
                { lists.loadNotifications() },
                { printing.loadPrintHistory() },
                { printing.loadPrintReceipts() },
                { lists.loadLibrarySchedule() },
                { lists.loadDashboardSummary() },
                { lists.loadAttendancePass() },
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

    private fun CatalogViewerDto.toCatalogViewer() = CatalogViewer(
        activeBookCount = activeBookCount ?: 0,
        bookLimit = bookLimit,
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

    suspend fun submitBorrowCart(): String = withContext(Dispatchers.IO) {
        val titleIds = cart.mapNotNull { it.book.id.toIntOrNull() }
        if (titleIds.isEmpty()) throw ApiException("Your cart is empty.")
        val receipt = ApiClient.unwrap(ApiClient.api.submitBorrowRequest(BorrowSubmitRequest(titleIds)))
        clearCart()
        lists.loadBorrowingHistory()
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

    private fun clearFeatureData() {
        cart.clear()
        books.clear()
        research.clear()
        lists.clear()
        catalogViewer = null
        bookCategories.clear()
        booksCursor = PageCursor()
        researchCursor = PageCursor()
        printing.clear()
        reservations.clear()
        reservationsError = null
        profileRepository.clear()
    }
}
