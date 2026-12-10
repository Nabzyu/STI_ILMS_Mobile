package com.example.stismartlib.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.stismartlib.data.DashboardAnnouncement
import com.example.stismartlib.data.DashboardClosure
import com.example.stismartlib.data.DashboardCounts
import com.example.stismartlib.data.DashboardData
import com.example.stismartlib.data.DashboardDay
import com.example.stismartlib.data.DashboardHistoryRow
import com.example.stismartlib.data.DashboardLoan
import com.example.stismartlib.data.DashboardOccupancy
import com.example.stismartlib.data.DashboardNotice
import com.example.stismartlib.data.DashboardPrint
import com.example.stismartlib.data.DashboardRecommendation
import com.example.stismartlib.data.DashboardReservation
import com.example.stismartlib.data.LibraryRepository
import com.example.stismartlib.data.LocalLibraryRepository
import com.example.stismartlib.data.PageCursor
import com.example.stismartlib.data.models.AvatarApprovalStatus
import com.example.stismartlib.data.models.Book
import com.example.stismartlib.data.models.BorrowStatus
import com.example.stismartlib.data.models.BorrowingRecord
import com.example.stismartlib.data.models.BorrowingSchedule
import com.example.stismartlib.data.models.DayHours
import com.example.stismartlib.data.models.LibraryClosure
import com.example.stismartlib.data.models.LibrarySchedule
import com.example.stismartlib.data.campusToday
import com.example.stismartlib.data.models.ClearanceFineItem
import com.example.stismartlib.data.models.ClearanceLoanItem
import com.example.stismartlib.data.models.ClearanceLostBookItem
import com.example.stismartlib.data.models.ClearanceOverride
import com.example.stismartlib.data.models.ClearanceSchedule
import com.example.stismartlib.data.models.ClearanceStanding
import com.example.stismartlib.data.models.ClearanceWindow
import com.example.stismartlib.data.models.FineReceipt
import com.example.stismartlib.data.models.FineRecord
import com.example.stismartlib.data.models.FineStatus
import com.example.stismartlib.data.models.NotificationItem
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentMethod
import com.example.stismartlib.data.models.PaymentOptions
import com.example.stismartlib.data.models.PaymentOptionsState
import com.example.stismartlib.data.models.PaymentRecord
import com.example.stismartlib.data.models.PaymentTargetKey
import com.example.stismartlib.data.models.MoneyOutRecord
import com.example.stismartlib.data.models.PaymentTransaction
import com.example.stismartlib.data.models.RefundRequest
import com.example.stismartlib.data.models.TransactionFilter
import com.example.stismartlib.data.models.PrintPaperOption
import com.example.stismartlib.data.models.PrintReceipt
import com.example.stismartlib.data.models.PrintRequest
import com.example.stismartlib.data.models.PrintStatus
import com.example.stismartlib.data.models.ProfileAvatar
import com.example.stismartlib.data.models.Research
import com.example.stismartlib.data.models.Reservation
import com.example.stismartlib.data.models.ReservationEvent
import com.example.stismartlib.data.models.ServiceCharge
import com.example.stismartlib.data.models.ServiceChargeReceipt
import com.example.stismartlib.data.models.UserProfile
import com.example.stismartlib.session.SessionStore
import com.example.stismartlib.data.models.UserType
import com.example.stismartlib.ui.theme.LocalThemeController
import com.example.stismartlib.ui.theme.STIOrmocLibraryTheme
import com.example.stismartlib.ui.theme.ThemeController
import com.example.stismartlib.ui.theme.ThemeMode
import java.time.DayOfWeek

/**
 * Wraps screen previews with theme, theme controller, and an in-memory repository.
 * Safe for Android Studio Compose Preview (no STIOrmocLibraryApp cast).
 */
@Composable
fun PreviewApp(
    userType: UserType = UserType.STUDENT,
    seedSampleData: Boolean = true,
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val themeController = remember { ThemeController(if (darkTheme) ThemeMode.DARK else ThemeMode.LIGHT) }
    val repository = remember(userType, seedSampleData) {
        LibraryRepository(SessionStore(context.applicationContext)).also { repo ->
            if (seedSampleData) {
                seedPreviewLibraryData(repo)
            }
            // After seeding: the sample profile's role would otherwise reset the user type.
            repo.setUserType(userType)
            if (seedSampleData) repo.applyPreviewDashboard(previewDashboard(userType))
        }
    }
    CompositionLocalProvider(
        LocalThemeController provides themeController,
        LocalLibraryRepository provides repository,
    ) {
        STIOrmocLibraryTheme(darkTheme = darkTheme) {
            content()
        }
    }
}

/** Fictional rows only: an online printing payment, an onsite fine receipt and an active lost-book payment. */
private fun previewTransactions(): List<PaymentTransaction> = listOf(
    PaymentTransaction(
        id = "Online:44444444-4444-4444-8444-444444444444",
        channel = "Online",
        kind = PaymentKind.Printing,
        description = "Printing · Research paper draft",
        reference = "PRN-0088",
        method = "GCASH",
        status = "Succeeded",
        date = "2026-12-09T09:00:00.000Z",
        amountCentavos = 11500L,
        principalCentavos = 10000L,
        feeCentavos = 1500L,
        receiptId = 88L,
        payment = PaymentRecord(
            paymentId = "44444444-4444-4444-8444-444444444444",
            kind = PaymentKind.Printing,
            targetId = 12,
            principalCentavos = 10000L,
            feeCentavos = 1500L,
            totalCentavos = 11500L,
            channelCode = "GCASH",
            state = "Succeeded",
            isSample = true,
            receiptId = 88L,
        ),
    ),
    PaymentTransaction(
        id = "Fine:5",
        channel = "Onsite",
        kind = PaymentKind.Fine,
        description = "Overdue fine · Introduction to Algorithms",
        reference = "OR-2026-0005",
        method = "Cash",
        status = "Issued",
        date = "2026-12-08T09:00:00.000Z",
        amountCentavos = 2550L,
        principalCentavos = 2550L,
        feeCentavos = 0L,
        receiptId = 5L,
        payment = null,
    ),
    PaymentTransaction(
        id = "Online:11111111-1111-4111-8111-111111111111",
        channel = "Online",
        kind = PaymentKind.LostBook,
        description = "Replacement charge · Refactoring",
        reference = "Online payment",
        method = "QRPH",
        status = "Active",
        date = "2026-12-07T09:00:00.000Z",
        amountCentavos = 46500L,
        principalCentavos = 45000L,
        feeCentavos = 1500L,
        receiptId = null,
        payment = PaymentRecord(
            paymentId = "11111111-1111-4111-8111-111111111111",
            kind = PaymentKind.LostBook,
            targetId = 14,
            principalCentavos = 45000L,
            feeCentavos = 1500L,
            totalCentavos = 46500L,
            channelCode = "QRPH",
            state = "Active",
            isSample = true,
        ),
    ),
)

/** Fictional refund data: a refundable GCash payment with a pending and an approved request and two refund records. */
internal val PreviewRefundPayment = PaymentRecord(
    paymentId = "55555555-5555-4555-8555-555555555555",
    kind = PaymentKind.Printing,
    targetId = 21,
    principalCentavos = 15000L,
    feeCentavos = 1500L,
    totalCentavos = 16500L,
    channelCode = "GCASH",
    state = "Succeeded",
    isSample = true,
    description = "Printing · Research paper draft",
    refundRequestAllowed = true,
    refundRequests = listOf(
        RefundRequest(
            id = "66666666-6666-4666-8666-666666666661", reference = "RR-PREVIEW1", version = 1,
            state = "PendingReview", status = "Pending librarian review", createdAt = "2026-12-10T09:00:00.000Z",
            requestedTotalCentavos = 16500L, approvedTotalCentavos = null, reasonCode = "DUPLICATE",
            reason = "Paid twice for the same job.", reviewNote = "Checking the print queue.",
        ),
        RefundRequest(
            id = "66666666-6666-4666-8666-666666666662", reference = "RR-PREVIEW2", version = 2,
            state = "Approved", status = "Approved", createdAt = "2026-12-08T09:00:00.000Z",
            requestedTotalCentavos = 5500L, approvedTotalCentavos = 5500L, reasonCode = "OTHER",
            reason = "Part of the job was cancelled.", reviewNote = "Approved for the cancelled pages.",
        ),
    ),
    refunds = listOf(
        MoneyOutRecord(
            id = "77777777-7777-4777-8777-777777777771", state = "Processing", principalCentavos = 5000L,
            feeCentavos = 500L, totalCentavos = 5500L, decision = "Restore", reference = "REF-77777771",
            createdAt = "2026-12-09T09:00:00.000Z",
        ),
        MoneyOutRecord(
            id = "77777777-7777-4777-8777-777777777772", state = "Succeeded", principalCentavos = 2000L,
            feeCentavos = 200L, totalCentavos = 2200L, decision = "Cancel", reference = "REF-77777772",
            createdAt = "2026-12-07T09:00:00.000Z",
        ),
    ),
)

/** Two fictional rows: one with refund requests and history, one that is not refundable. */
internal fun previewRefundTransactions(): List<PaymentTransaction> = listOf(
    PaymentTransaction(
        id = "Online:${PreviewRefundPayment.paymentId}", channel = "Online", kind = PaymentKind.Printing,
        description = "Printing · Research paper draft", reference = "PRN-0091", method = "GCASH", status = "Succeeded",
        date = "2026-12-06T09:00:00.000Z", amountCentavos = 16500L, principalCentavos = 15000L, feeCentavos = 1500L,
        receiptId = null, payment = PreviewRefundPayment,
    ),
    PaymentTransaction(
        id = "Online:88888888-8888-4888-8888-888888888888", channel = "Online", kind = PaymentKind.Fine,
        description = "Overdue fine · Refactoring", reference = "FIN-0042", method = "GCASH", status = "Succeeded",
        date = "2026-10-01T09:00:00.000Z", amountCentavos = 5200L, principalCentavos = 5000L, feeCentavos = 200L,
        receiptId = null,
        payment = PaymentRecord(
            paymentId = "88888888-8888-4888-8888-888888888888", kind = PaymentKind.Fine, targetId = 9,
            principalCentavos = 5000L, feeCentavos = 200L, totalCentavos = 5200L, channelCode = "GCASH",
            state = "Succeeded", isSample = true, refundRequestAllowed = false,
            refundRequestReason = "The refund window has ended.",
        ),
    ),
)

private fun seedPreviewLibraryData(repository: LibraryRepository) {
    val sampleBook = Book(
        id = "preview-book-1",
        title = "Introduction to Algorithms",
        author = "Cormen et al.",
        isbn = "9780262033848",
        category = "Computing",
        yearPublished = 2009,
        publisher = "MIT Press",
        shelfLocation = "QA76.6 .C662",
        availableCopies = 2,
        totalCopies = 4,
        description = "Sample catalog entry for Compose previews.",
        callNumber = "QA76.6 .C662 2009",
    )
    val sampleResearch = Research(
        id = "preview-research-1",
        title = "Campus Library Usage Patterns",
        author = "Dela Cruz, J.",
        category = "Information Science",
        yearPublished = 2024,
        abstract = "Sample research abstract for Compose previews.",
        shelfLocation = "RES-AI-014",
        adviser = "Santos, M.",
    )
    val unavailableBook = sampleBook.copy(
        id = "preview-book-unavailable",
        title = "Design Patterns",
        availableCopies = 0,
        totalCopies = 3,
    )
    if (repository.books.none { it.id == sampleBook.id }) {
        repository.books.add(sampleBook)
    }
    if (repository.books.none { it.id == unavailableBook.id }) {
        repository.books.add(unavailableBook)
    }
    if (repository.research.none { it.id == sampleResearch.id }) {
        repository.research.add(sampleResearch)
    }
    if (repository.borrowingHistory.isEmpty()) {
        repository.borrowingHistory.add(
            BorrowingRecord(
                id = "preview-loan-1",
                book = sampleBook,
                borrowDate = "2026-09-01",
                dueDate = "2026-09-15",
                returnDate = null,
                borrowStatus = BorrowStatus.BORROWED,
                fineStatus = FineStatus.NONE,
                renewalCount = 1,
                maxRenewals = 2,
                canRequestRenewal = true,
            ),
        )
        repository.borrowingHistory.add(
            BorrowingRecord(
                id = "42",
                book = sampleBook.copy(id = "preview-book-2", title = "Clean Code"),
                borrowDate = "2026-10-12",
                dueDate = "2026-10-26",
                returnDate = null,
                borrowStatus = BorrowStatus.PENDING,
                fineStatus = FineStatus.NONE,
            ),
        )
        repository.borrowingHistory.add(
            BorrowingRecord(
                id = "preview-loan-lost",
                book = sampleBook.copy(id = "preview-book-lost", title = "The Pragmatic Programmer"),
                borrowDate = "2026-09-05",
                dueDate = "2026-09-19",
                returnDate = null,
                borrowStatus = BorrowStatus.OVERDUE,
                fineStatus = FineStatus.NONE,
                lostReportStatus = "Lost reported",
            ),
        )
    }
    if (repository.borrowingSchedules.isEmpty()) {
        repository.borrowingSchedules.add(
            BorrowingSchedule(
                id = "preview-sched-1",
                titleId = sampleBook.id,
                title = sampleBook.title,
                pickupDate = "2026-12-12",
                status = "scheduled",
            ),
        )
        repository.borrowingSchedules.add(
            BorrowingSchedule(
                id = "preview-sched-2",
                titleId = unavailableBook.id,
                title = unavailableBook.title,
                pickupDate = "2026-12-10",
                status = "unfulfilled",
                reason = "No copies were available on the scheduled pickup date.",
            ),
        )
    }
    if (repository.reservations.isEmpty()) {
        repository.reservations.add(
            Reservation(
                id = "preview-res-1",
                book = sampleBook,
                queuePosition = 1,
                dateReserved = "2026-12-08T01:15:00.000Z",
                status = "pending",
                pickupDeadline = null,
                scheduledPickupDate = "2026-12-12",
                waitingExpiresAt = "2026-12-16T09:30:00.000Z",
                events = listOf(
                    ReservationEvent("received", "2026-12-08T01:15:00.000Z"),
                    ReservationEvent("waiting", "2026-12-08T01:16:00.000Z"),
                ),
            ),
        )
        repository.reservations.add(
            Reservation(
                id = "preview-res-2",
                book = sampleBook.copy(id = "preview-book-ready", title = "Clean Code"),
                queuePosition = 1,
                dateReserved = "2026-12-05T01:00:00.000Z",
                status = "ready_for_pickup",
                pickupDeadline = "2026-12-16T09:00:00.000Z",
                barcode = "STI-000123",
                conditionStatus = "Good",
                events = listOf(
                    ReservationEvent("received", "2026-12-05T01:00:00.000Z"),
                    ReservationEvent("ready_for_pickup", "2026-12-09T06:30:00.000Z"),
                ),
            ),
        )
        repository.reservations.add(
            Reservation(
                id = "preview-res-handover",
                book = sampleBook.copy(id = "preview-book-handover", title = "Refactoring"),
                queuePosition = 3,
                dateReserved = "2026-12-09T02:00:00.000Z",
                status = "pending",
                requestKind = "CartHandover",
                instructions = "Bring your school ID to the circulation desk to collect this book.",
                emailDelayed = true,
            ),
        )
        repository.reservations.add(
            Reservation(
                id = "preview-res-cancelled",
                book = unavailableBook,
                queuePosition = 0,
                dateReserved = "2026-11-28T03:00:00.000Z",
                status = "cancelled",
                events = listOf(
                    ReservationEvent("received", "2026-11-28T03:00:00.000Z"),
                    ReservationEvent("cancelled", "2026-11-29T05:00:00.000Z"),
                ),
            ),
        )
    }
    if (repository.fines.isEmpty()) {
        repository.fines.add(
            FineRecord(
                id = "preview-fine-1",
                bookTitle = sampleBook.title,
                amount = 25.0,
                reason = "Overdue",
                dateIssued = "2026-09-20",
                paymentStatus = FineStatus.UNPAID,
                paymentDate = null,
                type = "Overdue",
                assessed = 40.0,
                paid = 15.0,
                balance = 25.0,
                typeLabel = "Overdue fine",
                statusLabel = "Unpaid",
                occurredAt = "2026-09-20T09:00:00.000Z",
                fineId = 101,
                paymentAllowed = true,
            ),
        )
        repository.fines.add(
            FineRecord(
                id = "preview-lost-14",
                bookTitle = "Refactoring",
                amount = 450.0,
                reason = "Confirmed lost book",
                dateIssued = "2026-11-11",
                paymentStatus = FineStatus.UNPAID,
                paymentDate = null,
                type = "Lost Book",
                assessed = 450.0,
                paid = 0.0,
                balance = 450.0,
                typeLabel = "Replacement charge",
                statusLabel = "Unpaid",
                occurredAt = "2026-11-11T02:00:00.000Z",
                fineId = null,
                lostBookReportId = 14,
                paymentAllowed = true,
                localPaymentId = "11111111-1111-4111-8111-111111111111",
            ),
        )
    }
    if (repository.lists.serviceCharges.isEmpty()) {
        repository.lists.serviceCharges.add(
            ServiceCharge(
                id = "7",
                description = "Library card replacement",
                assessed = 100.0,
                paid = 40.0,
                balance = 60.0,
                status = "Partially Paid",
                receipts = listOf(
                    ServiceChargeReceipt(
                        servicePaymentId = 55L,
                        receiptNumber = "OR-2026-0055",
                        amountPaid = 40.0,
                        status = "Confirmed",
                        receivedAt = "2026-12-09T09:00:00.000Z",
                    ),
                ),
            ),
        )
    }
    if (repository.paymentOptionsByTarget.isEmpty()) {
        val gcashMethod = PaymentMethod(
            channelCode = "GCASH",
            displayName = "GCash",
            minTotalCentavos = 100L,
            maxTotalCentavos = 10_000_000L,
        )
        repository.applyPreviewPayments(
            mapOf(
                PaymentTargetKey(PaymentKind.Fine, 101) to PaymentOptionsState(
                    options = PaymentOptions(
                        enabled = true,
                        isSample = true,
                        localPreview = false,
                        demoWalletEnabled = false,
                        paymentAllowed = true,
                        balanceCentavos = 2500L,
                        methods = listOf(gcashMethod),
                        active = null,
                    ),
                ),
                PaymentTargetKey(PaymentKind.LostBook, 14) to PaymentOptionsState(
                    options = PaymentOptions(
                        enabled = true,
                        isSample = true,
                        localPreview = false,
                        demoWalletEnabled = false,
                        paymentAllowed = true,
                        balanceCentavos = 45000L,
                        methods = listOf(gcashMethod),
                        active = PaymentRecord(
                            paymentId = "11111111-1111-4111-8111-111111111111",
                            kind = PaymentKind.LostBook,
                            targetId = 14,
                            principalCentavos = 45000L,
                            feeCentavos = 1500L,
                            totalCentavos = 46500L,
                            remainingCentavos = 0L,
                            channelCode = "GCASH",
                            state = "Active",
                            isSample = true,
                            checkoutUrl = "https://dev.xen.to/pay/sample",
                            description = "Replacement charge · Refactoring",
                            createdAt = "2026-12-09T09:00:00.000Z",
                        ),
                    ),
                ),
                *PreviewPayablePrintIds.map { id ->
                    PaymentTargetKey(PaymentKind.Printing, id) to PaymentOptionsState(
                        options = PaymentOptions(
                            enabled = true,
                            isSample = true,
                            localPreview = false,
                            demoWalletEnabled = false,
                            paymentAllowed = true,
                            balanceCentavos = 1200L,
                            methods = listOf(gcashMethod),
                            active = null,
                        ),
                    )
                }.toTypedArray(),
                PaymentTargetKey(PaymentKind.Other, 7) to PaymentOptionsState(
                    options = PaymentOptions(
                        enabled = true,
                        isSample = true,
                        localPreview = false,
                        demoWalletEnabled = false,
                        paymentAllowed = true,
                        balanceCentavos = 6000L,
                        methods = listOf(gcashMethod),
                        active = null,
                    ),
                ),
            ),
        )
    }
    repository.applyPreviewPaging()
    if (repository.transactions.isEmpty()) {
        repository.applyPreviewTransactions(previewTransactions(), total = 14, cursor = PageCursor(1, 2, TransactionFilter().key))
    }
    if (repository.clearance == null) {
        repository.applyPreviewClearance(
            ClearanceStanding(
                isCleared = false,
                statusLabel = "Requirements to complete",
                headline = "Complete your library requirements before clearance day.",
                reason = "Return 1 borrowed book before clearance.",
                checkedAt = "2026-12-09T09:00:00.000Z",
                activeLoans = 1,
                unpaidOverdueFines = 25.5,
                unpaidReplacementCharges = 450.0,
                totalOutstanding = 475.5,
                loans = listOf(
                    ClearanceLoanItem(
                        title = sampleBook.title,
                        status = "Overdue",
                        dueAt = "2026-12-08T09:00:00.000Z",
                        currentFine = 25.5,
                        transactionId = 41,
                        accessionNumber = "ACC-0011",
                        overdueHours = 14,
                    ),
                ),
                fines = listOf(
                    ClearanceFineItem(
                        title = sampleBook.title,
                        amount = 25.5,
                        basis = "Daily",
                        overdueUnits = 3.0,
                        rate = 8.5,
                    ),
                ),
                lostBooks = listOf(
                    ClearanceLostBookItem(
                        title = "Refactoring",
                        status = "Confirmed",
                        replacementCharge = 450.0,
                        paymentStatus = "Unpaid",
                        verifiedAt = "2026-11-11T02:00:00.000Z",
                    ),
                ),
                activeOverrideReason = "Graduating review",
                activeOverride = ClearanceOverride(
                    status = "Cleared",
                    reason = "Graduating review",
                    appliedBy = "Maria Cruz",
                    appliedAt = "2026-11-12T04:00:00.000Z",
                ),
                schedule = ClearanceSchedule(
                    group = "BSIT",
                    deadlineAt = "2026-12-18T09:00:00.000Z",
                    windows = listOf(
                        ClearanceWindow(
                            id = 1L,
                            group = "BSIT",
                            startsAt = "2026-12-08T00:00:00.000Z",
                            endsAt = "2026-12-18T09:00:00.000Z",
                        ),
                        ClearanceWindow(
                            id = 2L,
                            group = "BSIT",
                            startsAt = "2026-12-21T00:00:00.000Z",
                            endsAt = "2026-12-23T09:00:00.000Z",
                        ),
                    ),
                ),
                scheduleLine = "Clearance deadline: Dec 18, 2026, 5:00 PM (Philippine time)",
                hasLostAwaitingQuotation = true,
            )
        )
    }
    if (repository.librarySchedule == null) {
        repository.applyPreviewSchedule(
            LibrarySchedule(
                weekly = DayOfWeek.entries.map { day ->
                    val weekend = day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY
                    DayHours(day, isOpen = !weekend, opensAt = "08:00:00", closesAt = "17:00:00")
                },
                closures = listOf(LibraryClosure(campusToday().plusDays(12), "All Saints' Day")),
            )
        )
    }
    if (repository.fineReceipts.isEmpty()) {
        repository.fineReceipts.add(
            FineReceipt(
                id = "12",
                number = "OR-20261010-000012",
                amount = 45.5,
                method = "Cash",
                receivedOn = "2026-10-10",
                status = "Issued",
            ),
        )
    }
    if (repository.notifications.isEmpty()) {
        repository.notifications.add(
            NotificationItem(
                id = "preview-note-1",
                title = "Book due soon",
                message = "Return Introduction to Algorithms by Sep 15.",
                time = "Sep 15, 2026, 10:26 AM",
                type = "Due Date",
                isRead = false,
                actionPath = "/student/borrowing",
            ),
        )
        repository.notifications.add(
            NotificationItem(
                id = "preview-note-2",
                title = "Library closed on Friday",
                message = "The library is closed for the school event.",
                time = "Sep 14, 2026, 9:00 AM",
                type = "Announcement",
                priority = "Important",
                isRead = true,
            ),
        )
    }
    if (repository.printHistory.isEmpty()) {
        repository.printHistory.addAll(previewPrintRequests())
    }
    if (repository.printReceipts.isEmpty()) {
        repository.printReceipts.add(
            PrintReceipt(
                id = "7",
                receiptNumber = "PR-2026-0007",
                verificationCode = "AB12CD",
                fileName = "lab-report.pdf",
                amountReceived = 15.0,
                printType = "Monochrome",
                paperSize = "A4",
                copies = 2,
                pageCount = 6,
                receivedAt = "2026-10-11",
                receivedBy = "Desk Staff",
                status = "Issued",
            ),
        )
    }
    if (repository.printPaperOptions.isEmpty()) {
        repository.printPaperOptions.addAll(
            listOf(PrintPaperOption("A4", 2.0, 5.0), PrintPaperOption("Letter", 2.0, 5.0)),
        )
    }
    if (repository.profile == null) {
        repository.applyPreviewProfile(
            userProfile = UserProfile(
                accountId = 1,
                schoolId = "02000XXXXXX",
                firstName = "Ana",
                lastName = "Santos",
                fullName = "Ana Santos",
                email = "ana.santos@example.com",
                role = "Student",
                programStrand = "BSIT",
                yearGradeLevel = "3rd Year",
                status = "Active",
            ),
            avatar = ProfileAvatar(
                status = AvatarApprovalStatus.PENDING,
                imageUrl = null,
                note = "Photo submitted. It stays private until a librarian approves it.",
            ),
        )
    }
}

/** Synthetic web-dashboard payload: students have a limit of 2, faculty none; every card has content. */
private fun previewDashboard(userType: UserType): DashboardData {
    val faculty = userType == UserType.FACULTY
    return DashboardData(
        userName = if (faculty) "Test Faculty" else "Test Student",
        program = if (faculty) null else "BSIT",
        role = userType.displayName,
        schedule = (1..7).map { day -> DashboardDay(day, day <= 5, if (day <= 5) "08:00:00" else null, if (day <= 5) "17:00:00" else null) },
        counts = DashboardCounts(
            activeLoans = 1,
            activeBookCount = 1,
            borrowingLimit = if (faculty) null else 2,
            activeReservations = 1,
            unreadNotifications = 3,
            outstandingFines = if (faculty) 0.0 else 25.0,
            clearanceStatus = "Not Cleared",
            clearanceDeadlineAt = if (faculty) null else "2026-12-20T09:00:00.000Z",
        ),
        currentLoan = DashboardLoan("1", "Introduction to Algorithms", "Cormen et al.", "BC0001", "QA76.6 .C662", "borrowed", "Dec 20, 2026", null),
        reservation = DashboardReservation("2", "Design Patterns", null, 2, "pending", null),
        printRequest = DashboardPrint("3", "test-handout.pdf", 2, "Black and white", 12.5, "queued"),
        latestNotification = DashboardNotice("4", "Due date reminder", "Introduction to Algorithms is due on Dec 20, 2026."),
        recentHistory = listOf(
            DashboardHistoryRow("5", "Clean Code", null, "returned", "Dec 1, 2026"),
            DashboardHistoryRow("6", "Refactoring", null, "borrowed", "Nov 20, 2026"),
        ),
        recommendations = listOf(
            DashboardRecommendation("7", "Sample Title One", "Sample Author", 2, null),
            DashboardRecommendation("8", "Sample Title Two", "Sample Author", 1, null),
            DashboardRecommendation("9", "Sample Title Three", "Sample Author", 3, null),
        ),
        occupancy = DashboardOccupancy(current = 42, capacity = 80),
        nextClosure = DashboardClosure("2026-12-25", "Christmas Day"),
        announcement = DashboardAnnouncement(
            title = "Inventory week",
            message = "The library closes at 3:00 PM on Friday for inventory.",
            priority = "Important",
        ),
    )
}
