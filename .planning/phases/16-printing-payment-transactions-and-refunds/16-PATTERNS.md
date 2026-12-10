# Phase 16: Printing Payment, Transactions and Refunds - Pattern Map

**Mapped:** 2026-12-10
**Files analyzed:** 30 (13 new, 17 modified)
**Analogs found:** 30 / 30 (all paths verified git-tracked via `git ls-files`)

> Package rule (`sti-design-system/SKILL.md`): folders do not mirror packages. UI files under `dashboard/**` and `components/**` declare `com.example.stismartlib.ui.dashboard.*` / `ui.components`; `data`, `network` stay under the root package. New files copy the `package` line of their sibling files. All paths below are relative to `app/src/main/java/` unless they start with `app/src/test`.
>
> This phase reuses the Phase 15 analogs in `15-PATTERNS.md` (DTO, repository, dialog, result screen, preview, test harness). Phase 15 files now exist, so they are the analogs here. Excerpts below are from the current source.

## File Classification

| New/Modified File | Status | Role | Data Flow | Closest Analog | Match |
|---|---|---|---|---|---|
| `network/dto/PaymentDtos.kt` (+`TransactionDto`, `TransactionsPageDto`, `RefundRequestDto`, `RefundRequestOptionsDto`, `MoneyOutRecordDto`, bodies; `PaymentDto` refund fields) | mod | model | request-response | itself (`PaymentDto`, `PaymentQuoteRequest`) | exact |
| `network/dto/LibraryDtos.kt` or `PrintingDtos.kt` (`PrintRequestDto` widened, `PrintBillDto`, `PageFindingDto`) | mod | model | request-response | `PrintRequestDto` (`LibraryDtos.kt:404`) | exact |
| `network/LibraryApi.kt` (+6 routes, record PDF) | mod | service (API) | request-response | payment routes in itself (`checkPayment`, `fineReceiptPdf`) | exact |
| `data/models/PaymentModels.kt` (+`Transaction`, `RefundRequest`, `RefundOptions`, `MoneyOutRecord`; `PaymentRecord` refund fields) | mod | model | transform | itself | exact |
| `data/models/LibraryModels.kt` (`PrintRequest` widened) | mod | model | transform | `PrintRequest` (`LibraryModels.kt:365`) | exact |
| `data/PaymentRules.kt` (refund amount/reason, row labels, receipt target, `formatPaymentStatus` with `refunds`) | mod | utility (pure) | transform | itself (`parsePartialAmountCentavos`, `formatPaymentStatus`) | exact |
| `data/PrintingRules.kt` (new, `printPayEligible`, `payLaterNoticeVisible`, review state) or fold into `PaymentRules.kt` | new | utility (pure) | transform | `data/PaymentRules.kt`, `data/StatusTone.kt` | role-match |
| `data/PaymentRepository.kt` (transactions list/cursor/filters, refund options/create/withdraw, PDF routing fix) | mod | repository | CRUD + paging | `DashboardListsRepository.loadBorrowingHistory/loadMore...`; itself | exact |
| `data/PrintingRepository.kt` (`acceptPrice`, `acknowledgePayLater`, sync-before-load, DTO mapping) | mod | repository | CRUD write | `cancelPrint` in itself | exact |
| `data/LibraryRepository.kt` (facade delegates, `reloadAfterPaymentSucceeded` adds transactions) | mod | facade | orchestration | itself (`clearFeatureData`, `reloadAfterPaymentSucceeded`) | exact |
| `ui/feedback/UserFacingErrors.kt` (`MONEY_OUT_SETUP_REQUIRED`, `REFUND_*`, `PRINT_REVIEW_REQUIRED`, `PRINT_PAY_LATER_REVIEW`) | mod | utility | transform | itself | exact |
| `dashboard/DashboardRoute.kt` (+`Transactions`) | mod | route | navigation | itself | exact |
| `dashboard/DashboardDrawerItems.kt` (+Transactions after Fines) | mod | config | navigation | itself (line 29) | exact |
| `dashboard/DashboardScreen.kt` (composable, selected-item rule, back targets) | mod | router | navigation | itself (`Fines` composable) | exact |
| `dashboard/payments/TransactionsScreen.kt` | new | screen | request-response + paging | `dashboard/history/BorrowingHistoryScreen.kt` + `dashboard/account/FinesScreen.kt` | role-match |
| `dashboard/payments/RefundRequestDialog.kt` | new | component (dialog) | request-response (two-step write) | `dashboard/payments/PaymentReviewDialog.kt` | exact |
| `dashboard/payments/RefundRequestHistory.kt` (history, timeline, withdraw confirm) | new | component | request-response | `PaymentStatusPanel` in `PaymentAction.kt`; `AppDialog` | role-match |
| `dashboard/printing/PrintingHistoryScreen.kt` (row rework) | mod | screen | request-response | itself + `FinesScreen.kt` (`PaymentActionSection` use) | exact |
| `dashboard/printing/PrintPaymentSections.kt` (`PayLaterNotice`, `ConfirmFinalPriceDialog`, `PrintAnalysisSummary`) | new | component | request-response | `PaymentReviewDialog.kt` (dialog), `PaymentAction.kt` (section) | role-match |
| `dashboard/printing/PrintingServiceScreen.kt` (cash copy lines ~194, 350-351) | mod | screen | copy edit | itself | exact |
| `dashboard/account/FinesScreen.kt` ("How to pay" banner action) | mod | screen | copy/link | itself (`ElmsBanner actionLabel/onAction`) | exact |
| `dashboard/payments/PaymentResultScreen.kt` ("Back to Transactions", "Back to printing") | mod | screen | navigation | itself (`onBackToFines`) | exact |
| `ui/preview/PreviewScaffold.kt`, `ScreenPreviews.kt` | mod | preview fixture | seed | `applyPreviewOptions` in `PaymentRepository`; existing fines seed | exact |
| `app/src/test/.../LogoutClearsStateTest.kt` | mod | test | reflection | itself | exact |
| `app/src/test/.../TransactionsContractTest.kt`, `RefundRequestContractTest.kt`, `PrintingPaymentContractTest.kt` | new | test | request-response | `PaymentRepositoryContractTest.kt` | exact |
| `app/src/test/.../RefundRulesTest.kt`, `TransactionRowRulesTest.kt`, `PrintingPaymentRulesTest.kt` | new | test | transform | `PagingTest.kt`, `PaymentEligibilityAndDtoTest.kt` | role-match |
| `app/src/test/.../PaymentRepositoryContractTest.kt`, `UserFacingErrorsTest.kt`, `PaymentResultContractTest.kt` (extend) | mod | test | request-response | themselves | exact |

## Pattern Assignments

### `data/PaymentRepository.kt` additions: transactions list (repository, CRUD + paging)

**Analog:** `data/DashboardListsRepository.kt` lines 146-178 (load page 1..n and load more), plus `data/Paging.kt`.

State must be `mutableStateOf` / `mutableStateListOf` in the class so `LogoutClearsStateTest` auto-discovers it, and cleared in `clear()` (`PaymentRepository.kt:222`).

**Load + cursor** (`DashboardListsRepository.kt:146-166`):
```kotlin
suspend fun loadBorrowingHistory(pages: Int = 1) = withContext(Dispatchers.IO) {
    auth.tracked(
        fetch = {
            val paged = fetchPages(upTo = pages, key = { record: BorrowingRecord -> record.id }) { page ->
                val data = ApiClient.unwrap(ApiClient.api.borrowingHistory(page = page))
                (data.items ?: emptyList()).map { it.toBorrowingRecord() } to (data.pagination?.totalPages ?: 1)
            }
            paged
        },
        setError = { historyError = it },
        fallback = "Your borrowing history could not be loaded.",
    ) { (rows, cursor) ->
        borrowingHistory.clear(); borrowingHistory.addAll(rows); historyCursor = cursor
    }
}
```
**Load more with stale-reply guard** (`:169-177`):
```kotlin
suspend fun loadMoreBorrowingHistory() = withContext(Dispatchers.IO) {
    val from = historyCursor
    val next = from.takeIf { it.hasMore }?.next() ?: return@withContext
    auth.tracked(fetch = { ApiClient.unwrap(ApiClient.api.borrowingHistory(page = next.page)) }) { data ->
        if (historyCursor != from) return@tracked
        borrowingHistory.addAll(newItems(borrowingHistory, rows) { it.id })
        historyCursor = next.copy(totalPages = data.pagination?.totalPages ?: next.totalPages)
    }
}
```
Adapt: transactions envelope is `data.pagination{page,limit,total}`, so `totalPages = max(1, ceil(total/limit))`; encode `"$channel|$search"` in `PageCursor.query` (see `isLoadedFor`, `Paging.kt:43`); dedup key is row `id`. Run `syncPayments()` (existing, swallows failures, `PaymentRepository.kt:100`) only on first open and pull-to-refresh, never on filter/search/load-more (Pitfall 5).

### `data/PaymentRepository.kt`: refund options, create, withdraw (stateless writes)

**Analog:** `quotePayment` / `checkoutPayment` (`PaymentRepository.kt:111-150`).
```kotlin
suspend fun checkoutPayment(quoteId: String, requestKey: String): PaymentRecord = withContext(Dispatchers.IO) {
    requireAuthenticated()
    val accountId = auth.session.accountId
    val record = ApiClient.unwrap(
        ApiClient.api.checkoutPayment(PaymentCheckoutRequest(quoteId = quoteId, requestKey = requestKey)),
    ).toPaymentRecord()
    applyPaymentRecord(accountId, record)
    record
}
```
Copy: `requireAuthenticated()`, `withContext(Dispatchers.IO)`, `ApiClient.unwrap(...)`, return value, no dialog state in the repository. After create/withdraw call `reloadAfterWrite { loadTransactions(...) }` (`RepositoryHelpers.kt`). Body classes (`RefundRequestBody`, `WithdrawRefundBody`, `AcceptPriceBody`, `AcknowledgePayLaterBody`) follow `PaymentCheckoutRequest` in `PaymentDtos.kt`: exact key set, `Long`/`Int` numbers, `amount` as two-decimal string.

### `data/PaymentRepository.kt`: `loadPaymentRecordPdf` fix

**Analog:** itself, lines 205-214 (routes every non-`Other` kind to `fineReceiptPdf`, wrong for Printing):
```kotlin
if (payment.kind == PaymentKind.Other) {
    downloadPdf { ApiClient.api.serviceChargeReceiptPdf(receiptId) }
} else {
    downloadPdf { ApiClient.api.fineReceiptPdf(receiptId) }
}
```
Change to a `when` on kind: `Printing` -> `printReceiptPdf(id.toInt())`, `Other` -> service charge, `Fine`/`LostBook` -> fine receipt, no receipt but succeeded Printing -> `paymentRecordPdf(paymentId)`. Put the target decision in a pure function in `PaymentRules.kt` so `TransactionRowRulesTest` pins it.

### `data/PrintingRepository.kt`: `acceptPrice`, `acknowledgePayLater`

**Analog:** `cancelPrint` (`PrintingRepository.kt:223-234`) and the `submitPrint` try/catch (Phase 15 pattern, cancellation rethrown).
```kotlin
suspend fun cancelPrint(requestId: String) = withContext(Dispatchers.IO) {
    printActionError = null
    val id = requestId.toIntOrNull()
        ?: throw ApiException("This print request could not be cancelled.")
    try {
        ApiClient.unwrap(ApiClient.api.cancelPrintRequest(id))
        reloadAfterWrite { loadPrintHistory() }
    } catch (error: ApiException) {
        printActionError = userFacingMessage(error, "Unable to cancel the print request.")
        throw error
    }
}
```
Copy this shape, add a `catch (cancelled: CancellationException) { throw cancelled }` first (the `catch (error: ApiException)` above does not swallow it, but keep explicit). Web also reloads after failure (`Unable to accept price.`), so reload in `finally`-style via `reloadAfterWrite`. History load: call `payments.syncPayments()` (best effort) before `printRequests()` as `FinesScreen.reload` does (`orNullOnFailure { repository.syncPayments() }`). New `printHistory` fields map in `toPrintRequest()`; replace `amountPaid` heuristic with DTO `amount_paid`/`balance`. Any new `mutableStateOf` field needs a line in `clear()` (`:237`).

### `data/PaymentRules.kt` additions (pure rules)

**Analog:** `PaymentRules.kt` (existing `parsePartialAmountCentavos` at ~`:76`, `formatPaymentStatus` at ~`:122`) and `data/StatusTone.kt` (pure, no `android.*`). Keep new predicates top-level and JVM-testable: `printPayEligible`, `payLaterNoticeVisible`, `refundPartAmountValid`, `refundReasonLabel`, `transactionTitle`, `transactionReceiptTarget`. Sketches are in 16-RESEARCH "Pure rules to unit-test". Confirm `parsePartialAmountCentavos` returns null out of range before reusing for the `<= refundable` bound.

### `dashboard/payments/TransactionsScreen.kt` (screen, paging + filters)

**Analogs:** `dashboard/history/BorrowingHistoryScreen.kt` (load more), `dashboard/account/FinesScreen.kt` (reload, `ElmsPullRefresh`, `LiveRefresh`, row download guard).

**Load more footer** (`BorrowingHistoryScreen.kt:5,66,380`):
```kotlin
import com.example.stismartlib.ui.components.LoadMoreFooter
import com.example.stismartlib.ui.components.rememberLoadMoreState
val loadMore = rememberLoadMoreState()
item { LoadMoreFooter(loadMore) { repository.loadMoreBorrowingHistory() } }
```
**Reload + live refresh + pull refresh** (`FinesScreen.kt`, ~67-82):
```kotlin
val reload: suspend () -> Unit = {
    orNullOnFailure { repository.syncPayments() }
    repository.loadFines()
}
LiveRefresh(accountId = repository.session.accountId, everyMs = 30_000L, load = reload)
ElmsPullRefresh(onRefresh = reload, onRefreshError = { refreshError = it }) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { ... }
}
```
For Transactions give `LiveRefresh` the Phase 13 `enabled = repository.session.isAuthenticated` guard and make the live `load` call only `loadTransactions` (no `sync`, Pitfall 5). Filter chips: `ElmsPillTab`. Empty state: `ElmsEmptyState`. Search field: `PortalField` with a 250 ms debounce `LaunchedEffect(query) { delay(250) ... }` and 120-char cap.

**Row PDF download, single flight, row-scoped error** (`FinesScreen.kt`, receipt block):
```kotlin
if (downloadingId != null) return@FineReceiptsSection
downloadingId = receipt.id
receiptError = null
scope.launch {
    try {
        val bytes = repository.loadFineReceiptPdf(receipt.id)
        sharePdf(context, bytes, "${receipt.number}.pdf", "Share receipt PDF")
    } catch (error: Exception) {
        receiptError = userFacingMessage(error, "Unable to download the receipt.")
    } finally { downloadingId = null }
}
```
Add `if (error is CancellationException) throw error` before the generic catch. Use `payment.paymentId` for View status / refund / PDF, never the row `id` (Pitfall 11). Hold `receiptError` keyed by row id so the message shows on that row only.

### `dashboard/payments/RefundRequestDialog.kt` (full-screen dialog, two-step)

**Analog:** `dashboard/payments/PaymentReviewDialog.kt` (660 lines: stateful wrapper plus stateless `*Content`). Pattern from `RenewLoanDialog`/Phase 15:
```kotlin
val requestKey = rememberSaveable(paymentId) { UUID.randomUUID().toString() }
var state by remember { mutableStateOf(...) }
RefundRequestDialogContent(state = state, onReview = {...}, onSubmit = {...}, onClose = {...})
```
Non-dismissible while busy (`AppDialog.kt`): `Dialog(onDismissRequest = { if (!busy) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = !busy, dismissOnClickOutside = !busy))`. Keep a single-flight `busy` boolean across both steps; rethrow `CancellationException`; send `expectedTotalCentavos` from the "Review request" quote; reuse the same `requestKey` for retry. Use a single-line explanation field (Pitfall 4). Keep the `*Content` composable `internal` and stateless so `ScreenPreviews.kt` can render it.

### `dashboard/payments/RefundRequestHistory.kt` and withdraw confirm

**Analog:** `PaymentStatusPanel` in `PaymentAction.kt` for list-in-card layout using `SectionCard`/`StatusBadge`; confirm uses `components/AppDialog.kt` (`AppDialogType.CONFIRM`, busy-aware). Date text through `formatManilaDateTime`, money through `formatCentavos`/`formatPeso`. Use `MaterialTheme.semanticColors`, `linkInk()`, no raw hex.

### `dashboard/printing/PrintingHistoryScreen.kt` (row rework)

**Analog:** itself. Existing row = `PrintQueueCard(request, footer = { Column { ... } })` (`:160-213`) with `downloadingId`, `cancellingId`, `actionError`, `sharePdf`. Add the new sections inside the same `footer` Column (pricing review block, `PayLaterNotice`, cash notice or `PaymentActionSection`, "View payment", Transactions footer link). Keep `canCancel` rule. Pay section reuses (`FinesScreen.kt:283`):
```kotlin
PaymentActionSection(
    kind = PaymentKind.Printing,
    targetId = request.id.toInt(),   // use toIntOrNull(); skip Pay when null
    title = request.fileName,
    allowNew = true,
    onOpenPaymentResult = onOpenPaymentResult,
)
```
Options must be loaded only for rows passing `printPayEligible`, with `Semaphore(4)` exactly as `loadUnpaidPaymentOptions` (`FinesScreen.kt:502-517`) and re-run after each history reload. `PrintingHistoryScreen` needs new `onOpenPaymentResult` and `onOpenTransactions` params wired in `DashboardScreen.kt`. Pull refresh currently calls `repository.loadPrintHistory()` and the screen has a `LaunchedEffect(Unit)`; both stay but history load now syncs first.

### `dashboard/printing/PrintPaymentSections.kt` (`PayLaterNotice`, `ConfirmFinalPriceDialog`, `PrintAnalysisSummary`)

**Analog:** `PaymentReviewDialog.kt` for the confirm dialog (stateful + stateless split, busy lock) and `PaymentAction.kt` for in-card sections. `PayLaterNotice` checkbox + button follows `PortalButton`/`ElmsBanner` usage in `FinesScreen.kt`. Copy strings verbatim from 16-RESEARCH "Web Copy and Layout Facts" (note curly apostrophe in "You’ll"). Money from `formatPeso`; `agreed_payment_date` via `take(10)`.

### `dashboard/DashboardRoute.kt`, `DashboardDrawerItems.kt`, `DashboardScreen.kt`

**Drawer** (`DashboardDrawerItems.kt:29-30`): insert between Fines and Clearance:
```kotlin
items += DrawerItem(DashboardRoute.Fines.route, "Fines", Lucide.CircleDollarSign)
items += DrawerItem(DashboardRoute.Transactions.route, "Transactions", Lucide.Receipt)  // check icon exists in the Lucide set; else ReceiptText
items += DrawerItem(DashboardRoute.Clearance.route, "Clearance status", Lucide.BadgeCheck)
```
**Route**: copy a plain `object X : DashboardRoute("x")` entry beside `Fines`; `PaymentResult` already exists from Phase 15. **NavHost**: copy the `composable(DashboardRoute.Fines.route) { FinesScreen(onOpenPaymentResult = { navigate(PaymentResult.create(it)) }) }` block; also fix the selected-item rule so `payment_result/*` does not always highlight Fines (`DashboardScreen.kt` ~168; Pitfall 10). Verify the "Back to printing" target pops to `PrintingHistory` using the existing `popBackStack(route, inclusive = false)` else `openStackedRoute(route)` idiom noted in 15-PATTERNS section 12.

### `network/LibraryApi.kt` additions

**Analog:** itself. Typed-body POST, query, PDF (see 16-RESEARCH "Retrofit additions" for exact signatures). Existing precedents: `@GET ... suspend fun fineReceiptPdf(@Path("receiptId") receiptId: Long): Response<ResponseBody>`, `printReceiptPdf(@Path receiptId: Int)`, and typed `@Body` in `requestRenewal`. A null `@Query("amount")` is omitted by Retrofit, correct for `refund-options` without amount.

### `ui/preview/PreviewScaffold.kt` and `ScreenPreviews.kt`

**Analog:** `PaymentRepository.applyPreviewOptions` (`:217`) and the Fines seed in `PreviewScaffold.kt`. Add an `internal fun applyPreviewTransactions(...)` on `PaymentRepository` mirroring it, seed print rows with numeric string ids in each state, and add `@Preview` pairs (light and `darkTheme = true`) using `PreviewApp(seedSampleData = false) { NestedPreview { XContent(...) } }`, as in `ReportLostDialogPreview`.

### Tests

**Contract harness analog:** `app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt` (same structure as `RenewalContractTest`): `FakeSessionStore(signedInSession())`, `ApiClient.initialize(store)`, `LibraryRepository(store, clock = { 0L })`, `ApiClient.apiOverride = routedLibraryApi(onRequest = ::record, reply = ::reply)`, reset `apiOverride`/`onSessionEnded` in `@After`. Assert request bodies (`postBodies`) for exact key sets and numeric types. Late-reply latch test pattern (`CountDownLatch` started/release then `repository.logout()`) is in `FinesParityTest.kt`. `LogoutClearsStateTest.owners(...)` already lists `repo.printing` and `repo.payments`; extend with populated transactions, cursor and filters. Pure rule tests follow `PagingTest.kt` style.

## Shared Patterns

### Late-reply guard and session scoping
**Source:** `data/AuthSessionRepository.kt` `tracked(fetch, setError, fallback, apply)` (~`:517`, excerpt in 15-PATTERNS).
**Apply to:** every Transactions load, load more, printing history load. Writes use `requireAuthenticated()` plus `accountId` capture as in `checkoutPayment`.

### Reload after accepted write
**Source:** `data/RepositoryHelpers.kt` `reloadAfterWrite` (swallows non-cancellation failures, rethrows `CancellationException`).
**Apply to:** accept-price, acknowledge, refund create, withdraw, cancel print.

### Idempotency and single flight
**Source:** `rememberSaveable(id) { UUID.randomUUID().toString() }` in `RenewLoanDialog` / `PaymentReviewDialog.kt`.
**Apply to:** refund dialog (`requestKey` once per dialog), accept-price, acknowledge, withdraw (busy flag disables buttons).

### Error text
**Source:** `ui/feedback/UserFacingErrors.kt` `when (error.code)` block; add `MONEY_OUT_SETUP_REQUIRED`, `REFUND_QUOTE_CHANGED`, `REFUND_REQUEST_PENDING`, `REFUND_REQUEST_REJECTED`, `REFUND_REQUEST_LIMIT`, `REFUND_REQUEST_CONFLICT`, `REFUND_REQUEST_CHANGED`, `PRINT_REVIEW_REQUIRED`, `PRINT_PAY_LATER_REVIEW`. Never show `ApiException.message`.

### Cancellation
Every `catch (e: Exception)` in a coroutine rethrows `CancellationException` first (enforced by `ReviewFixesTest.cancellationStillPropagates`).

### PDF share
**Source:** `ui/files/PdfShare.kt` `sharePdf(context, bytes, fileName, chooserTitle)` and `data/RepositoryHelpers.kt` `downloadPdf`. Never recreate a receipt image.

### Formatting and theme
`ui/format/Money.kt` `formatPeso`, `formatCentavos`, `formatQuoteAmountParam`; `formatManilaDateTime`. Tokens: `MaterialTheme.colorScheme`, `MaterialTheme.semanticColors`, `linkInk()`. Components: `ElmsBanner`, `ElmsPillTab`, `ElmsEmptyState`, `ElmsPullRefresh`, `SectionCard`, `StatusBadge`, `PortalButton`, `PortalField`, `AppDialog`, `LoadMoreFooter`.

## No Analog Found

| File | Role | Reason |
|---|---|---|
| Refund reason dropdown (`ExposedDropdownMenu`) in `RefundRequestDialog.kt` | component | No dropdown in the app was located; a radio list built from `PortalButton`/`Row` rows is the safe alternative (Claude's Discretion). |
| Search field with debounce | component | No debounced search precedent was examined; check `GlobalSearchScreen.kt` (modified, tracked) before writing a new one. |

## Open points for the planner

- Production refund availability (A2) depends on Ethan's authenticated read; code must treat absent refund fields as "no refund UI".
- Not in locked decisions but recommended in research: "View transaction" button on printing rows, `PrintAnalysisSummary` on the print form, `payment_method=Online` in submit (skip, would change `PrintingContractTest`).
- `LogoutClearsStateTest` discovery works only for `mutableStateOf`/`mutableStateListOf` fields; do not add `SnapshotStateMap`.

## Metadata

**Analog search scope:** `app/src/main/java/{data,network,dashboard,components,ui}`, `app/src/test/java/com/example/stismartlib`
**Files read:** `PaymentRepository.kt`, `PrintingHistoryScreen.kt`, `Paging.kt`, `DashboardDrawerItems.kt`, parts of `DashboardListsRepository.kt`, `FinesScreen.kt`, `BorrowingHistoryScreen.kt`, `PrintingRepository.kt`, `LibraryModels.kt`; Phase 15 pattern map for the rest (not re-read, treat line numbers there as approximate)
**Pattern extraction date:** 2026-12-10
