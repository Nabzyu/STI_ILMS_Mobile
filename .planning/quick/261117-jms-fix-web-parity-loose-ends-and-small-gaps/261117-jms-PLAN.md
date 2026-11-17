---
phase: quick-261117-jms
plan: 01
type: execute
wave: 1
depends_on: []
files_modified:
  - app/src/main/java/network/dto/LibraryDtos.kt
  - app/src/main/java/data/CatalogRepository.kt
  - app/src/main/java/data/models/LibraryModels.kt
  - app/src/main/java/data/DashboardListsRepository.kt
  - app/src/main/java/data/PrintingRepository.kt
  - app/src/main/java/dashboard/catalog/BookCartScreen.kt
  - app/src/main/java/dashboard/DashboardScreen.kt
  - app/src/main/java/dashboard/account/FinesScreen.kt
  - app/src/main/java/dashboard/research/ResearchDetailScreen.kt
  - app/src/main/java/dashboard/printing/PrintingServiceScreen.kt
  - app/src/main/java/dashboard/account/ClearanceScreen.kt
  - app/src/main/java/dashboard/notifications/NotificationRoute.kt
  - app/src/test/java/com/example/stismartlib/PrintingGuardsTest.kt
  - app/src/test/java/com/example/stismartlib/WebParitySmallGapsTest.kt
autonomous: true
requirements: [PARITY-REQUEST-ID, PARITY-CART-RECEIPT, PARITY-FINES-BREAKDOWN, PARITY-RESEARCH-ADVISER, PARITY-PRINTING, PARITY-CLEARANCE-HELP, PARITY-NOTIF-LIBRARY]

estimate:
  tokens: 95000
  raw_tokens: 95000
  tasks: 3
  confidence: low

must_haves:
  truths:
    - "Retrying a failed cart checkout for the same set of books sends the same requestId; a success or a changed book selection starts a new one, so a retry after a timeout cannot create a second request"
    - "Retrying a failed reserve of the same title sends the same requestId; after a successful reserve the next reserve gets a new one; sign-out clears both pending ids"
    - "The borrow receipt dialog lists each requested book as 'title · statusLabel' and ends with 'Request: <requestGroupId>'"
    - "Each cart row shows 'ISBN: <isbn or Not recorded>', the shelf (shelf location, else call number, else 'Shelf pending') and a View details button that opens Book detail"
    - "Each fine row shows its type and Assessed, Paid (paid plus adjusted, as the web) and Balance; the Total assessed card sums assessed amounts"
    - "Research detail shows the Adviser the API already returns"
    - "Printing accepts 1 to 100 copies with the web error text, shows the large-job note at 60 or more copies, offers Retry page count after a page-count failure, and shows the DOCX conversion note when the server renames the file"
    - "The 'How clearance is determined' card uses the web wording (deadline-based warning, not 'anything unpaid blocks')"
    - "A notification whose actionPath is /student/library or /faculty/library opens the app book catalog"
    - "Debug and release unit suites pass (281 baseline plus the new WebParitySmallGapsTest cases)"
  artifacts:
    - path: app/src/test/java/com/example/stismartlib/WebParitySmallGapsTest.kt
      provides: "Tests for request-id reuse, receipt text, cart shelf label, fine mapping, printing notes and the library notification route"
    - path: app/src/main/java/data/CatalogRepository.kt
      provides: "cartSubmitKey / reserveSubmitKey reuse, borrowReceiptMessage(receipt)"
  key_links:
    - from: app/src/main/java/data/CatalogRepository.kt
      to: app/src/main/java/network/LibraryApi.kt
      via: "BorrowSubmitRequest.requestId and ReserveRequestDto.requestId in the POST bodies"
    - from: app/src/main/java/dashboard/catalog/BookCartScreen.kt
      to: app/src/main/java/dashboard/DashboardScreen.kt
      via: "onViewDetails(bookId) -> DashboardRoute.BookDetail.create(bookId)"
    - from: app/src/main/java/data/DashboardListsRepository.kt
      to: app/src/main/java/dashboard/account/FinesScreen.kt
      via: "FineObligationDto.toFineRecord() fills FineRecord.type / assessed / paid"
    - from: app/src/main/java/data/PrintingRepository.kt
      to: app/src/main/java/dashboard/printing/PrintingServiceScreen.kt
      via: "MAX_PRINT_COPIES shared by the repository guard and the screen helpers"
---

<objective>
Close the remaining small web-parity gaps in the Student/Faculty Android app, app-only, against the unchanged production API: duplicate-submit protection for borrow and reserve (6), cart rows and borrow receipt (12), fine breakdown (11), research adviser (14), printing copy limit and notes (13), clearance help wording (a), and the /student/library notification link (b).

Purpose: a retry after a timeout can create a second borrow or reserve request today, and several screens show less or contradictory information than the web portal.
Output: two DTO request fields plus receipt/fine DTO fields, request-id reuse in CatalogRepository, small screen updates, one new test file.
</objective>

<execution_context>
@~/.claude/gsd-core/workflows/execute-plan.md
@~/.claude/gsd-core/templates/summary.md
</execution_context>

<context>
@.planning/STATE.md
@CLAUDE.md
@.claude/CLAUDE.md

Rules carried from project instructions (apply to every task):
- Run `graphify query "<question>"` before your first grep or file read for a code question; read raw files only for lines the graph or this plan already located. Put this rule in any subagent prompt that explores code.
- Package names differ from folders: `dashboard/catalog/` declares `com.example.stismartlib.ui.dashboard.catalog`, `dashboard/printing/` declares `com.example.stismartlib.ui.dashboard.printing`, `data/` declares `com.example.stismartlib.data`. Copy the package line from the file you edit.
- No new non-null assertions. Coroutine catch blocks must rethrow `CancellationException`. Use `userFacingMessage(error, fallback)` for UI error text. Reuse `Portal*` / `Elms*` / `SectionCard` / `StatusBadge` and `MaterialTheme.colorScheme` tokens (sti-design-system skill). No new dependencies (`java.util.UUID` is the JDK).
- Server reference (read-only, already audited for this plan at origin/main b0dc644; do not re-audit): `C:/Users/Ethan/Documents/github/StiOrmocLibrary` via `git show origin/main:<path>` only. Never checkout, pull or edit it.
- Stage by explicit path only. Never stage: `.gitignore`, `.idea/*`, `.planning/config.json`, `.planning/state.json`, `gradle.properties`, `gradle/wrapper/gradle-wrapper.properties`, `CLAUDE.md`, `AGENTS.md`, `.cursor/`, `.handoff/`, `docs/qa/`, `ponytail/`, `.planning/phases/07*`, `.planning/phases/08*`, `.planning/phases/09*`, `graphify-out/`.

Server facts (verified, origin/main):
- `POST api/v1/borrow/submit-request` (circulation.service.ts `submitBorrowRequest`) passes `body.requestId` to `book-request.service.ts submitCart`. Key must match `^[A-Za-z0-9_-]{16,64}$` (else 422 REQUEST_KEY_INVALID; a JDK `UUID.randomUUID().toString()` fits). The same key with the same sorted title set replays the earlier request; the same key with a different title set is 409 REQUEST_KEY_REUSED. Reply: `{requestGroupId, status, instructions, items:[{reservationId, titleId, title, statusLabel, transactionId, ...}]}`; handover items carry statusLabel "Awaiting handover".
- `POST api/v1/reservations/request` (`createForAccount`) reads `body.requestId` with the same rule; same key and same title replays, a different title is 409. So the reserve route does read it; nothing to raise with John.
- Web `BookCart.tsx`: one `crypto.randomUUID()` per cart selection, reset on success or when the sorted selection changes. Receipt lists `title · statusLabel` per item and `Request: {requestGroupId}`. Cart rows: `ISBN: {isbn ?? 'Not recorded'}`, `{shelfLocation ?? callNumber ?? 'Shelf pending'}`, "View details".
- `GET fines/me` items carry `type, title, reason, assessed, paid, adjusted, balance, status`; web Paid column shows `paid + adjusted`.
- Web printing: copies 1..100, error "Enter a whole number from 1 to 100 copies.", note at 60 or more copies "Large print job. Library staff will check paper stock before starting.", a "Retry page count" button under a quote error, and "The DOCX will be converted to {printable_file_name} for printing." when the printable name differs from the uploaded name.
- Web clearance help: "Return books and settle unpaid fines or confirmed replacement charges to complete your library requirements. The overdue clearance warning appears only after the scheduled deadline. Authorized staff may record a reasoned override, and its full history remains visible for audit."
- Web routes `/student/library` and `/faculty/library` are the book catalog.

Located code (line numbers at HEAD ad40800):
- `app/src/main/java/network/dto/LibraryDtos.kt`: `ResearchCatalogItemDto` L26 (already has `adviser` L32), `ReserveRequestDto` L120, `FineObligationDto` L134, `BorrowSubmitRequest` L215, `BorrowRequestReceiptDto` L223.
- `app/src/main/java/data/CatalogRepository.kt`: private `toResearch` L183, `submitBorrowCart` L247 (returns the dialog String), `reserveBook` L257, `clear()` L270.
- `app/src/main/java/data/LibraryRepository.kt` L295/L297: facade `submitBorrowCart(): String` and `reserveBook(book)` delegate unchanged (signatures stay).
- `app/src/main/java/dashboard/catalog/BookCartScreen.kt`: signature L52 (`onBack`, `initialSyncNotice`), cart row card L99-115, submit L119-140, borrow `AppDialog` ~L147 showing `dialogMessage`.
- `app/src/main/java/dashboard/DashboardScreen.kt`: `composable(DashboardRoute.BookCart.route)` L634-636; `DashboardRoute.BookDetail.create(it)` precedent L612.
- `app/src/main/java/dashboard/catalog/BookCatalogScreen.kt` L482-487: "View details" as `PortalButton(variant = PortalButtonVariant.Secondary)` precedent.
- `app/src/main/java/data/models/LibraryModels.kt`: `Book` L7 (`isbn`, `shelfLocation` is "—" when missing, `callNumber` default ""), `Research` L40, `FineRecord` L94.
- `app/src/main/java/data/DashboardListsRepository.kt`: `loadFines` L203 with inline mapping L207-218; top-level `internal fun FineReceiptDto.toFineReceipt()` L444 (precedent for a top-level internal mapper).
- `app/src/main/java/dashboard/account/FinesScreen.kt`: `assessed` sum L60, fine row L104-112, `peso()` L146.
- `app/src/main/java/dashboard/research/ResearchDetailScreen.kt`: Department / Year / Shelf label-value pairs L70-82.
- `app/src/main/java/data/PrintingRepository.kt`: `MAX_PRINT_DOCUMENT_BYTES` L24, copies guard in `quotePrint` L97-99, `printableFileName` mapped L117.
- `app/src/main/java/dashboard/printing/PrintingServiceScreen.kt`: state L70-77, quote `LaunchedEffect` L98-127 (copies check then sets quoteError), Copies `PortalField` L227-233 (`take(2)`), "Pages in document" and quoteError L255-275.
- `app/src/test/java/com/example/stismartlib/PrintingGuardsTest.kt` L75-80: `quoteRejectsCopiesOutsideOneToFifty`.
- `app/src/main/java/dashboard/account/ClearanceScreen.kt` L307-315: "How clearance is determined" body Text L312.
- `app/src/main/java/dashboard/notifications/NotificationRoute.kt` L7-20: `routesBySegment` allowlist.
- Test helpers: `support/TestDoubles.kt` `routedLibraryApi(onRequest, reply)` L94; request-body capture precedent `LoginRequestBodyTest.kt` L63-65 (okio `Buffer`, `request.body.writeTo`); repository setup precedent `CartFlowTest.kt` L30-38 and `book(...)` L56.
</context>

<tasks>

<task type="tracer" tdd="true">
  <name>Task 1: Cart checkout end-to-end — requestId reuse for borrow and reserve, receipt books and request ID, cart row details (items 6 and 12)</name>
  <files>app/src/main/java/network/dto/LibraryDtos.kt, app/src/main/java/data/CatalogRepository.kt, app/src/main/java/dashboard/catalog/BookCartScreen.kt, app/src/main/java/dashboard/DashboardScreen.kt, app/src/test/java/com/example/stismartlib/WebParitySmallGapsTest.kt</files>
  <behavior>
    - Cart [book 1]: first submit answered 500 throws ApiException and keeps the cart; the retry answered 200 sends a body whose requestId equals the first body's requestId, matches `^[A-Za-z0-9_-]{16,64}$`, and title_ids is [1].
    - After that success, adding book 1 again and submitting sends a different requestId.
    - Cart [1] fails, then book 2 is added (selection changed): the next submit sends a different requestId than the failed one.
    - reserveBook(title 3): first call answered 500 throws; retry answered 200 sends the same requestId with bookTitleId 3; a later reserve after that success sends a new requestId.
    - borrowReceiptMessage with instructions "Sent to the library desk.", requestGroupId "grp-1" and items [title "Book A" + statusLabel "Awaiting handover", title "Book B" + no label, no title] returns "Sent to the library desk.\n\n• Book A · Awaiting handover\n• Book B\n\nRequest: grp-1".
    - borrowReceiptMessage with only instructions "Claim at the desk" returns exactly "Claim at the desk" (CartFlowTest stays green); with no instructions it returns "Your borrow request was submitted. Claim the books at the library desk.".
    - cartShelfLabel: shelf "A-1" gives "A-1"; shelf "—" with callNumber "QA76" gives "QA76"; shelf "" and callNumber "" gives "Shelf pending".
  </behavior>
  <action>
Tracer: one path DTO -> repository -> facade (unchanged) -> cart screen -> dashboard nav, proven by the new test file through `routedLibraryApi`.

1. LibraryDtos.kt: add `val requestId: String? = null` to `BorrowSubmitRequest` and to `ReserveRequestDto` (plain camelCase, the server reads `requestId`; Gson omits nulls). Add `val items: List<BorrowReceiptItemDto>? = null` to `BorrowRequestReceiptDto` and a new `data class BorrowReceiptItemDto(val titleId: Int? = null, val reservationId: Int? = null, val title: String? = null, val statusLabel: String? = null)`.
2. CatalogRepository.kt request ids (item 6, web BookCart rule): add `@Volatile private var cartSubmitKey: Pair<List<Int>, String>? = null` and `@Volatile private var reserveSubmitKey: Pair<Int, String>? = null`, plus a private helper that returns the previous pair when its first element equals the current selection, else a new pair with `UUID.randomUUID().toString()`. Rewrite `submitBorrowCart` as a block body: read `titleIds` and keep the empty-cart ApiException exactly as now, then compute the attempt from `cartSubmitKey` and `titleIds.sorted()` and store it BEFORE `withContext(Dispatchers.IO)` (so two taps on the main thread share one id), then inside IO send `BorrowSubmitRequest(titleIds, requestId = attempt.second)`, set `cartSubmitKey = null` right after `unwrap` succeeds, keep `clearCart()` and `reloadAfterWrite { lists.loadBorrowingHistory() }`, and return `borrowReceiptMessage(receipt)`. Same shape for `reserveBook`: keep the invalid-id ApiException, key by the Int title id via `reserveSubmitKey`, send `ReserveRequestDto(bookTitleId = titleId, requestId = ...)`, reset to null after `unwrap` succeeds, keep `reloadAfterWrite { loadReservations() }`. On failure the pair stays so a retry of the same selection reuses it (server replays instead of duplicating). In `clear()` reset both keys to null (sign-out). Facade signatures in LibraryRepository.kt stay as they are.
3. CatalogRepository.kt receipt (item 12): add top-level `internal fun borrowReceiptMessage(receipt: BorrowRequestReceiptDto): String`: the instructions (fallback "Your borrow request was submitted. Claim the books at the library desk."), then, when any item has a non-blank title, a blank line and one line per such item "• <title>" plus " · <statusLabel>" when statusLabel is not blank, then, when requestGroupId is not blank, a blank line and "Request: <requestGroupId>". Plain Text renders the newlines in the existing AppDialog; no dialog API change.
4. BookCartScreen.kt (item 12): add parameter `onViewDetails: (bookId: String) -> Unit = {}` after `onBack` (default keeps the four ScreenPreviews calls compiling). Add top-level `fun cartShelfLabel(book: Book): String` returning shelfLocation when it is not blank and not "—", else callNumber when not blank, else "Shelf pending". In the cart row Column, under the author, add Text "ISBN: <isbn, or Not recorded when blank>" and a Row with `Lucide.MapPin` (14.dp, onSurface alpha 0.65f) plus `cartShelfLabel(item.book)`, both 12.sp onSurface alpha 0.65f, keeping the StatusBadge. Below the row inside the SectionCard add a full-width `PortalButton(text = "View details", variant = PortalButtonVariant.Secondary, onClick = { onViewDetails(item.book.id) })` like BookCatalogScreen. Submit code and dialog stay; `dialogMessage` now carries the receipt text.
5. DashboardScreen.kt L635: pass `onViewDetails = { bookId -> dashboardNavController.navigate(DashboardRoute.BookDetail.create(bookId)) }` (BookDetailScreen already falls back to `findOrFetchBook`).
6. Create WebParitySmallGapsTest.kt (package `com.example.stismartlib`, JUnit4, `org.junit.Assert.*`). For the request-id cases copy CartFlowTest's setUp/tearDown (FakeSessionStore, `LibraryRepository(store, clock = { 0L })`, signed-in session, `ApiClient.apiOverride = routedLibraryApi(...)`, reset in @After). Capture bodies per path in `onRequest` with an okio Buffer (LoginRequestBodyTest pattern) and parse them with Gson `JsonParser`. Drive the reply with a mutable status for `/api/v1/borrow/submit-request` and `/api/v1/reservations/request` (500 with `{"success":false,"code":"SERVER_ERROR","message":"Try again"}`, then 200 `{"success":true,"data":{...}}`); answer `/api/v1/borrowing/history` and `/api/v1/reservations` with empty data; 404 otherwise. Compare the first and last captured body of each path. Add the borrowReceiptMessage and cartShelfLabel cases directly.
  </action>
  <verify>
    <automated>./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.WebParitySmallGapsTest" --tests "com.example.stismartlib.CartFlowTest" --console=plain && grep -c "requestId" app/src/main/java/data/CatalogRepository.kt && grep -c "View details" app/src/main/java/dashboard/catalog/BookCartScreen.kt && grep -c "ISBN" app/src/main/java/dashboard/catalog/BookCartScreen.kt</automated>
  </verify>
  <done>Request-id, receipt and shelf cases pass and CartFlowTest stays green; `requestId` count in CatalogRepository.kt is at least 2 (baseline 0); "View details" and "ISBN" each appear in BookCartScreen.kt (baseline 0 for both).</done>
</task>

<task type="auto" tdd="true">
  <name>Task 2: Fine breakdown (item 11) and research adviser (item 14)</name>
  <files>app/src/main/java/network/dto/LibraryDtos.kt, app/src/main/java/data/models/LibraryModels.kt, app/src/main/java/data/DashboardListsRepository.kt, app/src/main/java/data/CatalogRepository.kt, app/src/main/java/dashboard/account/FinesScreen.kt, app/src/main/java/dashboard/research/ResearchDetailScreen.kt, app/src/test/java/com/example/stismartlib/WebParitySmallGapsTest.kt</files>
  <behavior>
    - Gson parses `{"items":[{"id":"OVD-1","type":"Overdue","title":"Book A","reason":"2 days late","assessed":50,"paid":20,"adjusted":5,"balance":25,"status":"Unpaid","occurredAt":"2026-11-01T08:00:00Z"}]}` into FineListDto; `toFineRecord()` on the item gives type "Overdue", assessed 50.0, paid 25.0, amount 25.0, paymentStatus UNPAID, bookTitle "Book A", dateIssued "2026-11-01".
    - `FineObligationDto(balance = 10.0)` (older payload) gives assessed 10.0, paid 0.0, amount 10.0, type "".
    - `FineObligationDto(type = "Lost Book", assessed = 300.0, paid = 300.0, balance = 0.0, status = "Paid")` gives PAID, paid 300.0, bookTitle "Lost Book".
  </behavior>
  <action>
1. LibraryDtos.kt `FineObligationDto`: add `val paid: Double? = null` and `val adjusted: Double? = null` (camelCase like its siblings).
2. LibraryModels.kt `FineRecord`: append `val type: String = ""`, `val assessed: Double = amount`, `val paid: Double = 0.0` (a default may refer to an earlier constructor parameter, so the PreviewScaffold seed still compiles and previews show Assessed equal to Balance). `Research`: append `val adviser: String = ""`.
3. DashboardListsRepository.kt: move the inline mapping in `loadFines` (L207-218) into a top-level `internal fun FineObligationDto.toFineRecord(): FineRecord` beside `toFineReceipt`, keeping every existing rule (unpaid test, id fallback, bookTitle falling back to type, amount = balance else assessed, formatDate) and adding type = `type.orEmpty()`, assessed = `assessed ?: balance ?: 0.0`, paid = `(paid ?: 0.0) + (adjusted ?: 0.0)` (web Paid column). `loadFines` maps with `toFineRecord()`; auth.tracked wiring unchanged.
4. FinesScreen.kt: `assessed` (L60) sums `it.assessed` so "Total assessed" means assessed. In each fine row show `fine.type` as a small caption above the title when not blank (11.sp bold, onSurface alpha 0.45f), and replace the single big amount with a Row of three equal-weight label/value Columns "Assessed", "Paid", "Balance" using `peso(...)` (labels 11.sp bold alpha 0.45f, values SemiBold, Balance Bold), the same label style as ResearchDetailScreen. Keep the StatusBadge.
5. CatalogRepository.kt `toResearch`: pass `adviser = adviser.orEmpty()`. ResearchDetailScreen.kt: after the Department pair add an "Adviser" label/value pair with `item.adviser.ifBlank { "—" }` in the same styles and spacing.
6. Append the behavior cases to WebParitySmallGapsTest.kt (`Gson().fromJson(..., FineListDto::class.java)` then `toFineRecord()`; assertEquals with a 0.001 delta for doubles).
  </action>
  <verify>
    <automated>./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.WebParitySmallGapsTest" --console=plain && grep -c "Assessed" app/src/main/java/dashboard/account/FinesScreen.kt && grep -c "Adviser" app/src/main/java/dashboard/research/ResearchDetailScreen.kt</automated>
  </verify>
  <done>Fine mapping cases pass; "Assessed" appears in FinesScreen.kt (baseline 0, case-sensitive) and "Adviser" in ResearchDetailScreen.kt (baseline 0).</done>
</task>

<task type="auto" tdd="true">
  <name>Task 3: Printing copies and notes (item 13), clearance help wording (a), library notification route (b)</name>
  <files>app/src/main/java/data/PrintingRepository.kt, app/src/main/java/dashboard/printing/PrintingServiceScreen.kt, app/src/test/java/com/example/stismartlib/PrintingGuardsTest.kt, app/src/main/java/dashboard/account/ClearanceScreen.kt, app/src/main/java/dashboard/notifications/NotificationRoute.kt, app/src/test/java/com/example/stismartlib/WebParitySmallGapsTest.kt</files>
  <behavior>
    - printCopiesError: "" -> null; "1" -> null; "100" -> null; "0" and "101" -> "Enter a whole number from 1 to 100 copies.".
    - largePrintJobNote: "59" -> null; "60" and "100" -> "Large print job. Library staff will check paper stock before starting."; "101" -> null.
    - docxConversionNote("report.docx", "report.pdf") -> "The DOCX will be converted to report.pdf for printing."; ("report.pdf", "report.pdf") -> null; ("report.docx", null) and ("report.docx", "") -> null.
    - quotePrint rejects 0 and 101 copies without a network call (PrintingGuardsTest).
    - notificationDashboardRoute("/student/library") and ("/faculty/library?tab=new") return DashboardRoute.BookCatalog.route.
  </behavior>
  <action>
Printing (item 13), web copy from the context block.
1. PrintingRepository.kt: add top-level `internal const val MAX_PRINT_COPIES = 100` beside MAX_PRINT_DOCUMENT_BYTES (server validation is 1..100). The `quotePrint` copies guard becomes `copies !in 1..MAX_PRINT_COPIES` and throws ApiException("Enter a whole number from 1 to 100 copies.") replacing the old fifty-copy message.
2. PrintingServiceScreen.kt: add top-level `internal fun printCopiesError(copies: String): String?` (null when blank or a whole number in 1..MAX_PRINT_COPIES, else the web error), `internal fun largePrintJobNote(copies: String): String?` (the web note when the value is valid and at least 60, else null; name the 60 as a private const), and `internal fun docxConversionNote(selectedName: String?, printableFileName: String?): String?` (the web sentence when printableFileName is not blank and differs from selectedName, else null — stricter than the web so a PDF never shows it). Copies field: `take(3)`; under it show `printCopiesError(copies)` in the error colour, else `largePrintJobNote(copies)` in onSurfaceVariant, both 12.sp. Quote effect: return early (no quoteError) when `copies.toIntOrNull()` is not in 1..MAX_PRINT_COPIES, so quoteError only ever holds a quote failure; add `var quoteAttempt by remember { mutableIntStateOf(0) }` as an extra LaunchedEffect key. Under the quoteError Text add `PortalButton(text = "Retry page count", leadingIcon = Lucide.RefreshCw, variant = PortalButtonVariant.Secondary, enabled = !quoting, onClick = { quoteAttempt++ })`. After the "Pages in document" value show `docxConversionNote(selectedName, quote?.printableFileName)` as 12.sp onSurface alpha 0.7f text when non-null. Keep the existing CancellationException rethrow in the effect.
3. PrintingGuardsTest.kt L75-80: rename to `quoteRejectsCopiesOutsideOneToHundred` and test 0 and 101 (the empty-paths assertion stays).
Clearance (a): 4. ClearanceScreen.kt L312: replace the body string with the web help sentence from the context block, verbatim; styles unchanged.
Notifications (b): 5. NotificationRoute.kt: add `"library" to DashboardRoute.BookCatalog.route` to `routesBySegment` (the allowlist stays the security boundary; DashboardScreen's existing onOpen wiring stacks it above Notifications).
6. Append the behavior cases to WebParitySmallGapsTest.kt (import the three helpers from `com.example.stismartlib.ui.dashboard.printing`, `notificationDashboardRoute`, and `DashboardRoute` from `com.example.stismartlib.ui.dashboard`).
  </action>
  <verify>
    <automated>./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain && test "$(grep -c '1–50' app/src/main/java/data/PrintingRepository.kt app/src/main/java/dashboard/printing/PrintingServiceScreen.kt | awk -F: '{s+=$2} END {print s}')" = "0" && grep -c "Retry page count" app/src/main/java/dashboard/printing/PrintingServiceScreen.kt && grep -c "Return books and settle" app/src/main/java/dashboard/account/ClearanceScreen.kt && grep -c '"library"' app/src/main/java/dashboard/notifications/NotificationRoute.kt</automated>
  </verify>
  <done>Full debug and release suites pass (281 baseline plus the new cases, zero failures); the old fifty-copy text count across PrintingRepository.kt and PrintingServiceScreen.kt is 0 (baseline 2); "Retry page count", "Return books and settle" and `"library"` each appear once in their files (baseline 0).</done>
</task>

</tasks>

<threat_model>
## Trust Boundaries

| Boundary | Description |
|----------|-------------|
| app -> production API | Borrow and reserve submits are state-changing writes that may be retried after a timeout |
| production API -> app | Receipt titles/labels, fine fields, adviser and notification actionPath are server data rendered or acted on |
| account A -> account B (same device) | Pending request ids must not outlive a sign-out |

## STRIDE Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation Plan |
|-----------|----------|-----------|----------|-------------|-----------------|
| T-261117-05 | Tampering (duplicate write) | CatalogRepository.submitBorrowCart / reserveBook | high | mitigate | One requestId per selection, reused on retry and reset on success or selection change; server replays the same key instead of inserting (Task 1, integration-tested) |
| T-261117-06 | Information disclosure | cartSubmitKey / reserveSubmitKey | low | mitigate | Reset in CatalogRepository.clear() on sign-out; server also scopes keys per user (Task 1) |
| T-261117-07 | Tampering / Elevation | notificationDashboardRoute "library" entry | medium | mitigate | Added as a fixed allowlist entry mapping to DashboardRoute.BookCatalog; raw actionPath never reaches navigate (Task 3, unit-tested) |
| T-261117-08 | Spoofing (UI) | Receipt titles, statusLabel, fine type, adviser | low | accept | Rendered as plain Compose Text with no link or HTML handling; same text the web shows |
| T-261117-09 | Denial of service | Printing copies up to 100 | low | accept | Matches the server's own 1..100 validation; server stays authoritative and staff check paper stock |
| T-261117-SC | Tampering | npm/pip/cargo installs | high | mitigate | No new dependencies; UUID is the JDK |
</threat_model>

<verification>
- `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` passes with zero failures (281 baseline plus the new WebParitySmallGapsTest cases).
- `grep -rc '!!' app/src/main/java --include=*.kt | awk -F: '{s+=$2} END {print s}'` prints at most 4 (baseline 4; none added).
- `graphify update .` run after the code changes.
- Commit only the files in `files_modified`, staged by explicit path.
</verification>

<success_criteria>
- A retried borrow or reserve after a failure reuses its requestId; the production contract is unchanged (both routes already accept requestId).
- Cart, borrow receipt, fines, research detail, printing, clearance help and the library notification link match the web portal for the rules in must_haves.truths.
- No server contract changes, no new dependencies, no new non-null assertions; new pure logic is covered in WebParitySmallGapsTest.kt.
</success_criteria>

<output>
Create `.planning/quick/261117-jms-fix-web-parity-loose-ends-and-small-gaps/261117-jms-SUMMARY.md` when done
</output>
