# Phase 11: Loan Renewals - Pattern Map

**Mapped:** 2026-11-29
**Files analyzed:** 11 (1 new source, 1 new test, 1 new dialog; 8 modified)
**Analogs found:** 11 / 11
All analog paths are git-tracked (`app/src/main/java/...` relative below). Paths below are relative to `app/src/main/java/` unless prefixed `test/` (= `app/src/test/java/com/example/stismartlib/`).

## File Classification

| File | Role | Data Flow | Closest Analog | Match |
|------|------|-----------|----------------|-------|
| `network/dto/LibraryDtos.kt` (+3 fields on `BorrowingItemDto`, 4 new DTOs) | model | request-response | same file: `BorrowingItemDto` L88-99, `CancelBorrowRequestDto` L224 | exact |
| `network/LibraryApi.kt` (+2 endpoints) | service (Retrofit) | request-response | same file: `cancelBorrowRequest` L177-181 | exact |
| `data/models/LibraryModels.kt` (`BorrowingRecord` +fields/`canRenew`; `RenewalPreflight`, `RenewalDecision`) | model | transform | `BorrowingRecord.canReportLost` L55-72 | exact |
| `data/DashboardListsRepository.kt` (mapping + 2 funcs) | service | CRUD write + reload | `cancelBorrowRequest` L333-348, `reportLostBook` L350-361, `toBorrowingRecord` L156-187 | exact |
| `data/LibraryRepository.kt` (2 facade one-liners ~L303) | facade | delegation | L300-303 | exact |
| `dashboard/history/RenewLoanDialog.kt` (NEW) | component | request-response | cancel/lost `AlertDialog`s in `BorrowingHistoryScreen.kt` L44-139 | role-match |
| `dashboard/history/BorrowingHistoryScreen.kt` | component | request-response | itself, L12-17 state, L263-282 buttons | exact |
| `ui/feedback/UserFacingErrors.kt` (+1 `when` branch) | utility | transform | `"RECOVERY_RATE_LIMITED"` branch L~63 | exact |
| `ui/preview/PreviewScaffold.kt` + `ui/preview/ScreenPreviews.kt` | config/preview | n/a | `PreviewScaffold.kt` L116-125 seed row; `ScreenPreviews.kt` L400-407 | exact |
| `test/RenewalContractTest.kt` (NEW) | test | request-response | `test/CartFlowTest.kt` L26-60 (+ `support/TestDoubles.kt`) | exact |
| `test/UserFacingErrorsTest.kt` (extend) | test | transform | same file L9-50 | exact |

## Pattern Assignments

### DTOs (`network/dto/LibraryDtos.kt`)
All fields nullable with defaults (Gson partial payloads). Extend `BorrowingItemDto` (L88-99):
```kotlin
data class BorrowingItemDto(
    val transactionId: Int? = null, ... val lostReportStatus: String? = null,
    val coverImagePath: String? = null,
    // add: val renewalCount: Int? = null, val maxRenewals: Int? = null, val canRequestRenewal: Boolean? = null
)
```
Body DTO style (L224): `data class CancelBorrowRequestDto(val reason: String? = null,)`. New `RenewalRequestDto(val requestKey: String)` (non-null, never add `staffNote`); other DTO shapes are given in RESEARCH.md "Code Examples".

### `network/LibraryApi.kt`
Copy shape of L177-181 (note: this file has `@Path` Int ids and `Response<ApiEnvelope<T>>`):
```kotlin
@PUT("api/v1/circulation/requests/{transactionId}/cancel")
suspend fun cancelBorrowRequest(
    @Path("transactionId") transactionId: Int,
    @Body body: CancelBorrowRequestDto = CancelBorrowRequestDto(),
): Response<ApiEnvelope<Any>>
```
Place the GET preflight + POST renewals next to it (RESEARCH.md has exact signatures).

### `data/models/LibraryModels.kt` — `BorrowingRecord`
Add `renewalCount: Int? = null, maxRenewals: Int? = null, canRequestRenewal: Boolean = false` (defaults keep `PreviewScaffold` and tests compiling). Pure property pattern (L67-70):
```kotlin
val canReportLost: Boolean
    get() = (borrowStatus == BorrowStatus.BORROWED || borrowStatus == BorrowStatus.OVERDUE) &&
        lostReportStatus.isNullOrBlank()
```
New `canRenew = borrowStatus == BORROWED && canRequestRenewal && lostReportStatus.isNullOrBlank()` and a `renewedLabel` ("Renewed X of Y" only when both non-null), same style. `RenewalDecision.approved` = `status.equals("Approved", ignoreCase = true)`.

### `data/DashboardListsRepository.kt`
**Mapping** (L156-187, `toBorrowingRecord`): add `renewalCount = renewalCount, maxRenewals = maxRenewals, canRequestRenewal = canRequestRenewal == true,` after `lostReportStatus = lostReportStatus,`.

**Write + reload pattern** (L333-361):
```kotlin
suspend fun reportLostBook(transactionId: String) = withContext(Dispatchers.IO) {
    val id = transactionId.toIntOrNull()
        ?: throw ApiException("This loan could not be reported as lost.")
    try {
        ApiClient.unwrap(ApiClient.api.reportLostBook(id))
        reloadAfterWrite { loadBorrowingHistory(pages = historyCursor.page) }
        reloadAfterWrite { loadClearance() }
    } catch (error: ApiException) {
        auth.lastError = userFacingMessage(error, "Unable to report the lost book.")
        throw error
    }
}
```
Differences for renewals: do NOT set `auth.lastError` (the dialog owns its error; RESEARCH Pattern 1 is stateless, adds no repository state, keeps `LogoutClearsStateTest` green), so follow the RESEARCH.md `preflightRenewal`/`submitRenewal` snippets, and reload only when `decision.approved` (history + `loadMyBooks()`).

**`reloadAfterWrite`** (`data/RepositoryHelpers.kt` L28-36): `internal suspend fun reloadAfterWrite(load: suspend () -> Unit)`; swallows non-cancellation exceptions, rethrows `CancellationException`. Same package, no import needed.

### `data/LibraryRepository.kt` facade (L300-303)
```kotlin
suspend fun cancelBorrowRequest(transactionId: String, reason: String? = null) =
    lists.cancelBorrowRequest(transactionId, reason)
suspend fun reportLostBook(transactionId: String) = lists.reportLostBook(transactionId)
```
Add `suspend fun preflightRenewal(id: String) = lists.preflightRenewal(id)` and `suspend fun submitRenewal(id: String, requestKey: String) = lists.submitRenewal(id, requestKey)`.

### `dashboard/history/RenewLoanDialog.kt` (NEW; package `com.example.stismartlib.ui.dashboard.history`)
**Analog:** cancel/lost dialogs, `BorrowingHistoryScreen.kt` L44-139 and imports L1-56 (AlertDialog, TextButton, ElmsBanner/ElmsBannerTone, `rememberLibraryRepository`, `userFacingMessage`, `formatDateTime` from `ui.format`, `kotlinx.coroutines.launch`).
Confirm-button/try-catch pattern to copy (L74-86):
```kotlin
scope.launch {
    try {
        repository.cancelBorrowRequest(target.id, reason)
        actionMessage = "Borrow request cancelled."
    } catch (error: Exception) {
        actionError = userFacingMessage(error, "Unable to cancel the borrow request.")
    } finally { busyId = null }
}
```
Required deviations: add `catch (e: CancellationException) { throw e }` before `Exception` (project rule, WR-04); `onDismissRequest = { if (!busy) onClose() }`; key via `val requestKey = remember { UUID.randomUUID().toString() }` (import `java.util.UUID`). Existing UUID convention: `data/CatalogRepository.kt` L27 import, L257-258 `keyFor(...)` returning `UUID.randomUUID().toString()`; research rejected the repository-field variant (needs logout clearing). Preflight via `LaunchedEffect(target.id)` like `LaunchedEffect(Unit) { runCatching { ... } }` L141 but with explicit error to `userFacingMessage`.

### `dashboard/history/BorrowingHistoryScreen.kt` (352 lines? file ends ~L351; keep additions small)
State block to extend (L71-76 region): `var renewTarget by remember { mutableStateOf<BorrowingRecord?>(null) }`. Dialog host next to the `lostTarget` dialog (before `LaunchedEffect(Unit)` L141). Button pattern (L273-282):
```kotlin
if (record.canReportLost) {
    Spacer(modifier = Modifier.height(8.dp))
    PortalButton(
        text = if (busyId == record.id) "Reporting…" else "Report lost",
        onClick = { lostTarget = record },
        variant = PortalButtonVariant.Ghost,
        enabled = busyId == null,
        modifier = Modifier.fillMaxWidth(),
    )
}
```
Add a `record.canRenew` block with `variant = PortalButtonVariant.Secondary`. Row subtitle is at L246 (`subtitleMaxLines = 2`): append `"\nRenewed X of Y"` via `record.renewedLabel`. Success notice: `actionMessage` banner is `ElmsBannerTone.Info` (L222); render a Success tone for renewal (tone exists, `PortalUi.kt:382`) via a separate `renewNotice` state or tone switch.

### `ui/feedback/UserFacingErrors.kt`
Add one branch in the `when (error.code)` (before `else -> otherApiMessage`), style of existing branches:
```kotlin
"RECOVERY_RATE_LIMITED" ->
    "Too many password reset attempts. Please wait 15 minutes and try again."
// add:
"RENEWAL_REQUEST_KEY_CONFLICT" ->
    "This renewal could not be completed. Close this window and try again."
```
429/403/409 other codes fall through `otherApiMessage` (server message passes).

### Previews
`ui/preview/PreviewScaffold.kt` L116-125: seed `BorrowingRecord(id = "preview-loan-1", ..., borrowStatus = BorrowStatus.BORROWED, fineStatus = FineStatus.NONE)`; add `renewalCount = 1, maxRenewals = 2, canRequestRenewal = true` to that seeded row so the existing `BorrowingHistoryScreenPreview` (`ScreenPreviews.kt` L400-407) shows Renew. Optionally add a dialog preview in `ScreenPreviews.kt` with the same `@Preview(name=..., showBackground = true, showSystemUi = true) @Composable private fun ...Preview() { PreviewApp { NestedPreview { ... } } }` shape.

### `test/RenewalContractTest.kt` (NEW; package `com.example.stismartlib`)
**Analog:** `test/CartFlowTest.kt` L26-60:
```kotlin
@Before fun setUp() {
    val store = FakeSessionStore(signedInSession())
    ApiClient.initialize(store)
    repository = LibraryRepository(store, clock = { 0L })
    repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
    paths.clear()
    ApiClient.apiOverride = routedLibraryApi(onRequest = { paths.add(it.url.encodedPath) }, reply = ::reply)
}
@After fun tearDown() { ApiClient.apiOverride = null; ApiClient.onSessionEnded = null }
private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""
private fun reply(request: Request): Pair<Int, String> = when (request.url.encodedPath) {
    "/api/v1/borrowing/history" -> ok("""{"items":[...]}"""); else -> 404 to ""
}
```
Record method + body in `onRequest` (OkHttp `Request`; use `okio.Buffer` to read `request.body`); `onRequest`/`reply` must be thread-safe (use `ConcurrentLinkedQueue`). Reply paths: `/api/v1/borrowing/{id}/renewals/preflight`, `/api/v1/borrowing/{id}/renewals`, `/api/v1/borrowing/history`, `/api/v1/borrowing/my-books`. Imports: `support.FakeSessionStore`, `support.signedInSession`, `support.routedLibraryApi`.

### `test/UserFacingErrorsTest.kt`
Add tests in the existing style: `assertEquals(copy, userFacingMessage(ApiException("x", "RENEWAL_REQUEST_KEY_CONFLICT")))`.

## Shared Patterns

- **Error copy:** screens/dialogs only show `userFacingMessage(error, fallback)`; never `ApiException.message` (`ui/feedback/UserFacingErrors.kt` L19-24).
- **Local failure:** `transactionId.toIntOrNull() ?: throw ApiException("...")` (L336-337 / L351-352).
- **Post-write refresh:** `reloadAfterWrite { ... }` only (`RepositoryHelpers.kt` L28-36).
- **Cancellation:** rethrow `CancellationException` before generic `catch (Exception)`.
- **Package naming:** UI files declare `com.example.stismartlib.ui.dashboard.history`; data files `com.example.stismartlib.data`.
- **Tests:** `ApiClient.apiOverride` + `routedLibraryApi`; 404 for unknown paths; synthetic data only.
- **Run `graphify update .`** after code changes; stage by explicit path.

## No Analog Found
None. Only novelty: a dialog that performs a GET on open (preflight) and holds a per-dialog UUID in `remember`; compose from `LaunchedEffect` (L141) and `CatalogRepository.keyFor` UUID convention.

## Metadata
**Analog search scope:** `data/`, `network/`, `dashboard/history/`, `ui/feedback/`, `ui/preview/`, test `support/` and `CartFlowTest`.
**Files read:** ~10. **Date:** 2026-11-29.
