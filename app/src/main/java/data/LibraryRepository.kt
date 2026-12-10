package com.example.stismartlib.data

import android.os.SystemClock
import com.example.stismartlib.data.models.ActivationAvailability
import com.example.stismartlib.data.models.AddToCartResult
import com.example.stismartlib.data.models.AttendancePass
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.CatalogDetails
import com.example.stismartlib.data.models.BorrowingSchedule
import com.example.stismartlib.data.models.BorrowingScheduleDates
import com.example.stismartlib.data.models.BorrowingSummary
import com.example.stismartlib.data.models.CatalogViewer
import com.example.stismartlib.data.models.ClearanceStanding
import com.example.stismartlib.data.models.LostBookPolicy
import com.example.stismartlib.data.models.FineSummary
import com.example.stismartlib.data.models.LibrarySchedule
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.LoginOutcome
import com.example.stismartlib.data.models.GcashOptions
import com.example.stismartlib.data.models.GcashOptionsState
import com.example.stismartlib.data.models.GcashReferenceCheck
import com.example.stismartlib.data.models.GcashSubmission
import com.example.stismartlib.data.models.MockGcashCheckout
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentOptionsState
import com.example.stismartlib.data.models.PaymentRecord
import com.example.stismartlib.data.models.PaymentTargetKey
import com.example.stismartlib.data.models.PaymentTransaction
import com.example.stismartlib.data.models.ReceiptDelivery
import com.example.stismartlib.data.models.RefundOptions
import com.example.stismartlib.data.models.RefundRequest
import com.example.stismartlib.data.models.TransactionFilter
import com.example.stismartlib.data.models.TransactionSummary
import com.example.stismartlib.data.models.PrintQuote
import com.example.stismartlib.data.models.PrintRequest
import com.example.stismartlib.data.models.PrintingRefund
import com.example.stismartlib.data.models.ProfileAvatar
import com.example.stismartlib.data.models.Research
import com.example.stismartlib.data.models.ServiceCharge
import com.example.stismartlib.data.models.UserProfile
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.push.InMemoryPushChoices
import com.example.stismartlib.push.NoPushClient
import com.example.stismartlib.push.PushChoice
import com.example.stismartlib.push.PushChoiceStore
import com.example.stismartlib.push.PushClient
import com.example.stismartlib.push.showOptInCard
import com.example.stismartlib.push.showPhoneSwitch as phoneSwitchAllowed
import com.example.stismartlib.session.SessionStorage
import com.example.stismartlib.data.models.UserType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LibraryRepository(
    private val sessionStore: SessionStorage,
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
    pushClient: PushClient = NoPushClient,
    pushChoices: PushChoiceStore = InMemoryPushChoices(),
    pushDebugAvailable: Boolean = false,
    pushTray: () -> Unit = {},
) {
    // push is built after auth, but the sign-out hook only runs later, when logout() is called.
    internal val auth: AuthSessionRepository = AuthSessionRepository(sessionStore, clock, pushSignOutStep = { push.signOutStep(it) }) { clearFeatureData() }
    internal val profileRepository = ProfileRepository(auth, sessionStore)
    internal val printing = PrintingRepository(auth)
    internal val lists = DashboardListsRepository(auth)
    internal val catalog = CatalogRepository(auth, lists)
    internal val push: PushRepository = PushRepository(auth, pushClient, pushChoices, pushDebugAvailable, pushTray)
    internal val payments = PaymentRepository(auth) { reloadAfterPaymentSucceeded() }

    var session: LibrarySession
        get() = auth.session
        set(value) {
            auth.session = value
        }
    val sessionEndReason: String? get() = auth.sessionEndReason
    val isLoading: Boolean get() = auth.isLoading
    val lastError: String? get() = auth.lastError
    val lastRefreshFailures: Int get() = auth.lastRefreshFailures
    val pendingActivationGrant: String? get() = auth.pendingActivationGrant

    val phonePushChoice: PushChoice get() = push.currentChoice
    val isPhonePushSaving: Boolean get() = push.isSaving
    val phonePushError: String? get() = push.pushError

    val pushAvailability: PushAvailability get() = push.availability

    /**
     * The one-time opt-in card: signed in, phone and server allow push, and this account has not answered yet (D-10).
     * It also stays while Turn on is running (choice already Yes), so the card's coroutine is not cancelled mid-registration.
     */
    val showPushOptInCard: Boolean
        get() = (push.isSaving && push.currentChoice == PushChoice.Yes && showPhoneSwitch) ||
            showOptInCard(auth.session.isAuthenticated, push.isSupported, push.availability == PushAvailability.Available, push.currentChoice)

    /** The "Phone notifications" switch shows for a signed-in student on a phone that can receive push, once the server allows it. */
    val showPhoneSwitch: Boolean
        get() = phoneSwitchAllowed(auth.session.isAuthenticated, push.isSupported, push.availability == PushAvailability.Available)

    fun declinePhonePush() = push.decline()

    /** Firebase reports a new or changed phone id; sent to the server only for a signed-in account that chose Yes. */
    fun onPushRegistered(installationId: String) = push.onRegistered(installationId)

    /**
     * The push choice of the account in the stored session, or null when nobody is signed in. Reads the store, not
     * the in-memory session, because a push can wake the app before MainActivity restores the session (D-30).
     */
    fun pushChoiceForSignedIn(): PushChoice? = sessionStore.getSession()?.let { push.storedChoice(it.accountId) }

    suspend fun enablePhonePush() = push.enable()

    suspend fun disablePhonePush() = push.disable()

    fun setUserType(userType: UserType) = auth.setUserType(userType)

    /** Preview / demo seed; not used by production API flows. */
    fun applyPreviewSessionEndReason(code: String) = auth.applyPreviewSessionEndReason(code)

    suspend fun login(schoolId: String, password: String): LoginOutcome = auth.login(schoolId, password)

    suspend fun verifyLoginCode(schoolId: String, challengeId: String, code: String): LoginOutcome =
        auth.verifyLoginCode(schoolId, challengeId, code)

    suspend fun switchDevice(schoolId: String, switchToken: String) = auth.switchDevice(schoolId, switchToken)

    suspend fun resendLoginCode(challengeId: String): Int = auth.resendLoginCode(challengeId)

    suspend fun requestPasswordResetLink(identifier: String): String? = auth.requestPasswordResetLink(identifier)

    suspend fun changePassword(current: String, new: String, confirm: String) = auth.changePassword(current, new, confirm)

    fun clearPendingRecovery() = auth.clearPendingRecovery()

    fun onServerSessionEnded(code: String) = auth.onServerSessionEnded(code)

    fun onPasswordChangeRequired() = auth.onPasswordChangeRequired()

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
    val printPaperOptions get() = printing.printPaperOptions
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
        cachedAnalysisId: String? = null,
    ): PrintQuote = printing.quotePrint(fileBytes, fileName, mimeType, copies, printType, paperSize, cachedAnalysisId)

    suspend fun submitPrint(
        copies: Int,
        printType: String,
        paperSize: String,
        quote: PrintQuote,
        notes: String,
        preferredPaymentMethod: String = "Online",
        serviceKind: String = "Print",
    ) = printing.submitPrint(copies, printType, paperSize, quote, notes, preferredPaymentMethod, serviceKind)

    suspend fun quotePhotocopy(originalPages: Int, copies: Int, printType: String, paperSize: String): PrintQuote =
        printing.quotePhotocopy(originalPages, copies, printType, paperSize)

    suspend fun loadPrintPricing() = printing.loadPrintPricing()

    suspend fun cancelPrint(requestId: String) = printing.cancelPrint(requestId)

    /** The web's order: sync pending payments first, then load (D-04). Sync is best effort; signed out does nothing. */
    suspend fun refreshPrintHistory() {
        if (!session.isAuthenticated) return
        payments.syncPayments()
        printing.loadPrintHistory()
    }

    suspend fun acceptPrintPrice(request: PrintRequest) = printing.acceptPrice(request)

    suspend fun requestPrintingRefund(
        requestId: String,
        refundMethod: String,
        reason: String,
        recipientGcashName: String? = null,
        recipientGcashMobile: String? = null,
        requestKey: String,
    ): PrintingRefund = printing.requestPrintingRefund(
        requestId, refundMethod, reason, recipientGcashName, recipientGcashMobile, requestKey,
    )

    suspend fun cancelPrintingRefund(refundId: String): PrintingRefund = printing.cancelPrintingRefund(refundId)

    suspend fun loadPrintingRefundPdf(refundId: String): ByteArray = printing.loadPrintingRefundPdf(refundId)

    suspend fun loadPrintingRefundProofPng(refundId: String): ByteArray = printing.loadPrintingRefundProofPng(refundId)

    val borrowingHistory get() = lists.borrowingHistory
    val historyError: String? get() = lists.historyError
    val fines get() = lists.fines
    val finesError: String? get() = lists.finesError
    val fineSummary: FineSummary? get() = lists.fineSummary
    val fineReceipts get() = lists.fineReceipts
    val serviceCharges: List<ServiceCharge> get() = lists.serviceCharges
    val serviceChargesError: String? get() = lists.serviceChargesError
    val myBooks get() = lists.myBooks
    val myBooksError: String? get() = lists.myBooksError
    val historyCursor: PageCursor get() = lists.historyCursor
    val borrowingSummary: BorrowingSummary? get() = lists.borrowingSummary
    val fineReceiptsError: String? get() = lists.fineReceiptsError
    val inLibraryUses get() = lists.inLibraryUses
    val inLibraryError: String? get() = lists.inLibraryError
    val librarySchedule: LibrarySchedule? get() = lists.librarySchedule
    val dashboard: DashboardData? get() = lists.dashboard
    val dashboardError: String? get() = lists.dashboardError
    val notifications get() = lists.notifications
    val notificationsError: String? get() = lists.notificationsError
    val attendancePass: AttendancePass? get() = lists.attendancePass
    val clearance: ClearanceStanding? get() = lists.clearance
    val lostBookPolicy: LostBookPolicy? get() = lists.lostBookPolicy
    val isClearanceLoading: Boolean get() = lists.isClearanceLoading
    val clearanceError: String? get() = lists.clearanceError

    /** Preview / demo seed; not used by production API flows. */
    fun applyPreviewDashboard(data: DashboardData?) = lists.applyPreviewDashboard(data)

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

    suspend fun loadServiceCharges() = lists.loadServiceCharges()

    suspend fun loadFineReceiptPdf(receiptId: String): ByteArray = lists.loadFineReceiptPdf(receiptId)

    suspend fun loadServiceChargeReceiptPdf(receiptId: Long): ByteArray = lists.loadServiceChargeReceiptPdf(receiptId)

    suspend fun loadServiceChargeReceiptPdf(receiptId: String): ByteArray = lists.loadServiceChargeReceiptPdf(receiptId)

    val paymentOptionsByTarget: Map<PaymentTargetKey, PaymentOptionsState> get() = payments.optionsByTarget
    val gcashOptionsByTarget: Map<PaymentTargetKey, GcashOptionsState> get() = payments.gcashOptionsByTarget
    val receiptDeliveries: List<ReceiptDelivery> get() = payments.receiptDeliveries
    val receiptDeliveriesError: String? get() = payments.receiptDeliveriesError
    val activePaymentResult: PaymentRecord? get() = payments.activeResult

    /** Preview / demo seed; not used by production API flows. */
    internal fun applyPreviewPayments(entries: Map<PaymentTargetKey, PaymentOptionsState>) =
        payments.applyPreviewOptions(entries)

    val transactions: List<PaymentTransaction> get() = payments.transactions
    val transactionsCursor: PageCursor get() = payments.transactionsCursor
    val transactionsTotal: Int get() = payments.transactionsTotal
    val transactionsSummary: TransactionSummary? get() = payments.transactionsSummary
    val transactionsFilter: TransactionFilter get() = payments.transactionsFilter
    val transactionsError: String? get() = payments.transactionsError

    suspend fun loadTransactions(
        filter: TransactionFilter = payments.transactionsFilter,
        pages: Int = 1,
        syncFirst: Boolean = false,
    ) = payments.loadTransactions(filter, pages, syncFirst)

    fun setTransactionsFilter(filter: TransactionFilter) = payments.setTransactionsFilter(filter)

    suspend fun loadMoreTransactions() = payments.loadMoreTransactions()

    /** Preview / demo seed; not used by production API flows. */
    internal fun applyPreviewTransactions(
        rows: List<PaymentTransaction>,
        total: Int = rows.size,
        filter: TransactionFilter = TransactionFilter(),
        cursor: PageCursor = PageCursor(1, 1, filter.key),
    ) = payments.applyPreviewTransactions(rows, total, filter, cursor)

    suspend fun loadPaymentOptions(kind: PaymentKind, targetId: Int) = payments.loadPaymentOptions(kind, targetId)

    suspend fun loadGcashOptions(kind: PaymentKind, targetId: Int): GcashOptions? =
        payments.loadGcashOptions(kind, targetId)

    suspend fun checkGcashReference(rawReference: String): GcashReferenceCheck =
        payments.checkGcashReference(rawReference)

    suspend fun submitGcashReceipt(
        kind: PaymentKind,
        targetId: Int,
        gcashReference: String,
        senderMobile: String? = null,
        requestKey: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): GcashSubmission = payments.submitGcashReceipt(
        kind, targetId, gcashReference, senderMobile, requestKey, fileName, mimeType, bytes,
    )

    suspend fun readGcashSubmission(submissionId: String): GcashSubmission =
        payments.readGcashSubmission(submissionId)

    suspend fun cancelGcashSubmission(
        submissionId: String,
        kind: PaymentKind? = null,
        targetId: Int? = null,
    ): GcashSubmission = payments.cancelGcashSubmission(submissionId, kind, targetId)

    suspend fun mockGcashPay(
        kind: PaymentKind,
        targetId: Int,
        mobileNumber: String,
        pin: String,
        requestKey: String,
    ): MockGcashCheckout = payments.mockGcashPay(kind, targetId, mobileNumber, pin, requestKey)

    suspend fun sendMockGcashToAdmin(
        checkoutId: String,
        kind: PaymentKind? = null,
        targetId: Int? = null,
    ): Pair<MockGcashCheckout?, String?> = payments.sendMockGcashToAdmin(checkoutId, kind, targetId)

    suspend fun loadMockGcashReceiptPng(checkoutId: String, download: Boolean = true): ByteArray =
        payments.loadMockGcashReceiptPng(checkoutId, download)

    suspend fun loadGcashQrImage(): ByteArray = payments.loadGcashQrImage()

    suspend fun loadReceiptDeliveries() = payments.loadReceiptDeliveries()

    suspend fun loadReceiptDeliveryProofImage(deliveryId: String): ByteArray =
        payments.loadReceiptDeliveryProofImage(deliveryId)

    suspend fun syncPayments() = payments.syncPayments()

    suspend fun quotePayment(kind: PaymentKind, targetId: Int, amount: String? = null): PaymentRecord =
        payments.quotePayment(kind, targetId, amount)

    suspend fun loadRefundOptions(paymentId: String, amount: String? = null): RefundOptions =
        payments.loadRefundOptions(paymentId, amount)

    suspend fun createRefundRequest(
        paymentId: String,
        amount: String,
        reasonCode: String,
        reason: String,
        requestKey: String,
        expectedTotalCentavos: Long,
    ): RefundRequest? =
        payments.createRefundRequest(paymentId, amount, reasonCode, reason, requestKey, expectedTotalCentavos)

    suspend fun withdrawRefundRequest(requestId: String, version: Int): RefundRequest? =
        payments.withdrawRefundRequest(requestId, version)

    suspend fun checkoutPayment(quoteId: String, requestKey: String): PaymentRecord =
        payments.checkoutPayment(quoteId, requestKey)

    suspend fun checkOrReadPayment(paymentId: String, allowFallbackRead: Boolean = true): PaymentRecord =
        payments.checkOrReadPayment(paymentId, allowFallbackRead)

    suspend fun resumePayment(paymentId: String): PaymentRecord = payments.resumePayment(paymentId)

    suspend fun cancelPayment(paymentId: String): PaymentRecord = payments.cancelPayment(paymentId)

    suspend fun loadPaymentRecordPdf(payment: PaymentRecord): ByteArray = payments.loadPaymentRecordPdf(payment)

    suspend fun loadReceiptPdf(target: ReceiptPdfTarget): ByteArray = payments.loadReceiptPdf(target)

    /**
     * Reloads every balance-dependent list in parallel after a payment reaches `Succeeded` (D-14, PAY-05).
     * Each list is wrapped in [reloadAfterWrite] so a partial reload failure never turns a settled payment into an error.
     */
    suspend fun reloadAfterPaymentSucceeded() = withContext(Dispatchers.IO) {
        if (!session.isAuthenticated) return@withContext
        coroutineScope {
            listOf<suspend () -> Unit>(
                { reloadAfterWrite { lists.loadFines() } },
                { reloadAfterWrite { lists.loadServiceCharges() } },
                { reloadAfterWrite { lists.loadClearance() } },
                { reloadAfterWrite { printing.loadPrintHistory() } },
                { reloadAfterWrite { catalog.loadCartState() } },
            ).map { task -> async { task() } }.awaitAll()
        }
        Unit
    }

    suspend fun loadNotifications() = lists.loadNotifications()

    /** The push check started by the last [refreshStudentData]; it is not awaited there, so tests join it. */
    internal var pushCheck: Job? = null
        private set

    // The handler keeps a non-Exception throwable from the FCM-triggered reload from crashing the process.
    private val pushRefreshScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> })

    /**
     * A push arrived while the app is open: reload the list quietly (D-22). Returns at once; a failed reload is left
     * for the list screen to show on its next load, so nothing escapes into the FCM callback.
     */
    fun refreshNotificationsInBackground(): Job = pushRefreshScope.launch {
        try {
            lists.loadNotifications()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // tracked() already recorded notificationsError for the signed-in account.
        }
    }

    /** The web's dashboard payload (counts and cards); a failure keeps the last data and sets [dashboardError]. */
    suspend fun loadDashboard() = lists.loadDashboard()

    /** Opening hours and closures; screens hide the schedule while this is null. */
    suspend fun loadLibrarySchedule() = lists.loadLibrarySchedule()

    suspend fun markNotificationRead(notificationId: String) = lists.markNotificationRead(notificationId)

    suspend fun markAllNotificationsRead() = lists.markAllNotificationsRead()

    suspend fun deleteNotification(notificationId: String) = lists.deleteNotification(notificationId)

    suspend fun clearAllNotifications() = lists.clearAllNotifications()

    suspend fun cancelBorrowRequest(transactionId: String, reason: String? = null) =
        lists.cancelBorrowRequest(transactionId, reason)

    suspend fun reportLostBook(transactionId: String) = lists.reportLostBook(transactionId)

    suspend fun preflightRenewal(transactionId: String) = lists.preflightRenewal(transactionId)

    suspend fun submitRenewal(transactionId: String, requestKey: String) =
        lists.submitRenewal(transactionId, requestKey)

    suspend fun reloadAfterRenewal() = lists.reloadAfterRenewal()

    suspend fun loadClearance() = lists.loadClearance()

    suspend fun loadLostBookPolicy() = lists.loadLostBookPolicy()

    suspend fun loadAttendancePass() = lists.loadAttendancePass()

    val cart get() = catalog.cart
    val books get() = catalog.books
    val research get() = catalog.research
    val booksCursor: PageCursor get() = catalog.booksCursor
    val researchCursor: PageCursor get() = catalog.researchCursor

    /** From `meta.viewer` on the last catalog page; null until the catalog has loaded. */
    val catalogViewer: CatalogViewer? get() = catalog.catalogViewer
    val bookCategories get() = catalog.bookCategories
    val reservations get() = catalog.reservations
    val reservationsError: String? get() = catalog.reservationsError
    val borrowingSchedules get() = catalog.borrowingSchedules
    val borrowingSchedulesError: String? get() = catalog.borrowingSchedulesError
    val cartOutstandingBalance: Double? get() = catalog.cartOutstandingBalance

    /** Preview / demo seed: pretend every list has a second page. */
    fun applyPreviewPaging() {
        catalog.applyPreviewCatalogPaging()
        lists.applyPreviewHistoryPaging()
    }

    fun cartLimit(): Int? = catalog.cartLimit()

    fun canAddToCart(): Boolean = catalog.canAddToCart()

    fun isInCart(bookId: String): Boolean = catalog.isInCart(bookId)

    fun addToCart(book: Book): AddToCartResult = catalog.addToCart(book)

    fun removeFromCart(bookId: String) = catalog.removeFromCart(bookId)

    fun clearCart() = catalog.clearCart()

    fun allCartItemsAvailable(): Boolean = catalog.allCartItemsAvailable()

    suspend fun loadBooks(query: String? = null, categoryId: Int? = null) = catalog.loadBooks(query, categoryId)

    /** Appends the next catalog page of the current search; no-op on the last page. */
    suspend fun loadMoreBooks() = catalog.loadMoreBooks()

    /** Server category list for the catalog filter; keeps the old list if the call fails. */
    suspend fun loadBookCategories() = catalog.loadBookCategories()

    /** The loaded book, or the server's copy when it is on a page not loaded yet. */
    suspend fun findOrFetchBook(bookId: String): Book? = catalog.findOrFetchBook(bookId)

    /** The server's record with stock counts and copies, never the cached list copy. */
    suspend fun fetchBookOverview(bookId: String): Book? = catalog.fetchBookOverview(bookId)

    /** The public catalog record for the details panel; no repository state is written. */
    suspend fun fetchCatalogDetails(titleId: String): CatalogDetails? = catalog.fetchCatalogDetails(titleId)

    /** The loaded research record, or the server's copy when it is on a page not loaded yet. */
    suspend fun findOrFetchResearch(researchId: String): Research? = catalog.findOrFetchResearch(researchId)

    suspend fun loadResearch(query: String? = null) = catalog.loadResearch(query)

    /** Appends the next research page of the current search; no-op on the last page. */
    suspend fun loadMoreResearch() = catalog.loadMoreResearch()

    suspend fun loadCartState(): Double? = catalog.loadCartState()

    /**
     * Drops cart titles the server already has an active loan or request for; returns how many.
     * If the check fails for any reason (route not deployed, offline, bad reply) the cart is left as it is.
     */
    suspend fun syncCartWithServer(): List<String> = catalog.syncCartWithServer()

    suspend fun loadReservations() = catalog.loadReservations()

    suspend fun loadBorrowingScheduleDates(): BorrowingScheduleDates = catalog.loadBorrowingScheduleDates()

    suspend fun loadBorrowingSchedules() = catalog.loadBorrowingSchedules()

    suspend fun createBorrowingSchedule(
        titleId: String,
        pickupDate: String,
        clientRequestId: String,
    ): BorrowingSchedule = catalog.createBorrowingSchedule(titleId, pickupDate, clientRequestId)

    suspend fun cancelBorrowingSchedule(scheduleId: String): BorrowingSchedule =
        catalog.cancelBorrowingSchedule(scheduleId)

    suspend fun submitBorrowCart(): String = catalog.submitBorrowCart()

    suspend fun reserveBook(book: Book) = catalog.reserveBook(book)

    suspend fun cancelReservation(reservationId: String) = catalog.cancelReservation(reservationId)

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
                { catalog.loadBooks() },
                { catalog.loadResearch() },
                { lists.loadBorrowingHistory() },
                { catalog.loadReservations() },
                { lists.loadFines() },
                { lists.loadNotifications() },
                { printing.loadPrintHistory() },
                { printing.loadPrintReceipts() },
                { lists.loadLibrarySchedule() },
                { lists.loadDashboard() },
                { lists.loadAttendancePass() },
            )
            // Not one of the lists and not awaited: a slow FCM register must not hold the loading spinner.
            pushCheck = push.refreshInBackground()
            val failures = coroutineScope {
                loads.map { load -> async { auth.failureOf(load) } }.awaitAll()
            }.filterNotNull()
            synchronized(auth.sessionWriteLock) { if (session.isStillSignedInAs(accountId)) auth.lastRefreshFailures = failures.count { (it as? ApiException)?.httpStatus != 404 } }
            if (failures.size == loads.size) throw failures.first()
        } finally {
            auth.endLoad(epoch)
        }
    }

    private fun clearFeatureData() {
        catalog.clear()
        lists.clear()
        printing.clear()
        profileRepository.clear()
        push.clear()
        payments.clear()
    }
}
