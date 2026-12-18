# Phase 2: Resilient Dashboard Refresh - Pattern Map

**Mapped:** 2026-11-13
**Files analyzed:** 9 (all tracked source; paths relative to `app/src/`)
**Analogs found:** 9 / 9

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match |
|---|---|---|---|---|
| `main/java/network/ApiClient.kt` (apiOverride seam) | config/test seam | request-response | `ApiClient.authInterceptor` (internal, used by TestDoubles) + `onSessionEnded` `@Volatile` hook, same file | exact |
| `main/java/data/LibraryRepository.kt` (`refreshStudentData` fan-out) | repository | batch / parallel | current `refreshStudentData` L503-525 + `orNullOnFailure` (`data/CartSync.kt:13`) | role-match |
| same file: loaders with `tracked()` + guard + `*Error` fields | repository | CRUD | `loadMyBooks` L705-716 (error field), `loadAttendancePass` L1044-1063 (account guard) | exact |
| same file: `clearLocalData()` resets | repository | state | `fineReceiptsError = null` in `clearLocalData` L1228+ | exact |
| 5 screens: FinesScreen, BorrowingHistoryScreen, NotificationsScreen, PrintingHistoryScreen, ReserveBookScreen | component | request-response | `FinesScreen.kt:52` (all five share the one-line shape) | exact |
| `main/java/dashboard/overview/DashboardOverviewScreen.kt` (optional) | component | batch | `refreshStudentData` itself | role-match |
| `test/.../support/TestDoubles.kt` (`routedLibraryApi`) | test utility | request-response | `stubLibraryApi` same file L43-77 | exact |
| `test/.../RefreshStudentDataTest.kt` (new) | test | request-response | `SessionEndMappingTest.kt` (setup/teardown), `LateReplyAccountGuardTest.kt` (late reply), `LogoutClearsStateTest.kt` | exact |

## Pattern Assignments

### `network/ApiClient.kt` (seam)

Current (line 21): `val api: LibraryApi by lazy { retrofit.create(LibraryApi::class.java) }`. Replace with the RESEARCH snippet (private `defaultApi` lazy, `@Volatile internal var apiOverride`, `val api get() = apiOverride ?: defaultApi`). `floorPlanApi` on line 22 stays as is. All `ApiClient.api.` callers compile unchanged.

### `LibraryRepository.refreshStudentData` (L503-525)

Replace the sequential try/chain with `coroutineScope { listOf<suspend () -> Unit>(...).map { load -> async { orNullOnFailure { load() } } }.awaitAll() }` inside the existing `withContext(Dispatchers.IO)`. Keep the head and tail:
```kotlin
suspend fun refreshStudentData() = withContext(Dispatchers.IO) {
    if (!session.isAuthenticated) return@withContext
    isLoading = true
    try { /* fan-out */ } finally { isLoading = false }
}
```
Drop `lastError = null`, the `catch (ApiException)` that sets `lastError`, and the three `runCatching` lines (they swallow cancellation). Reuse (`data/CartSync.kt:13-19`):
```kotlin
suspend fun <T> orNullOnFailure(block: suspend () -> T): T? = try { block() }
catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
catch (_: Exception) { null }
```
Needs imports `kotlinx.coroutines.async`, `coroutineScope`, `awaitAll`. Note: silent loads (`loadPrintReceipts`, `loadLibrarySchedule`, `loadDashboardSummary`) also need the guard before writing.

### Loaders: error field pattern (copy from `loadMyBooks`, L705-716)
```kotlin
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
```
Field declaration style (L114, L122): `var myBooksError by mutableStateOf<String?>(null)`; add `finesError`, `historyError`, `notificationsError`, `printHistoryError`, `reservationsError` next to them (use `private set` per RESEARCH Pattern 3 if the neighbours allow).

### Loaders: account guard (copy from `loadAttendancePass`, L1044-1063)
```kotlin
val accountId = session.accountId          // capture BEFORE the network call
...
if (!session.isStillSignedInAs(accountId)) return@withContext   // before any clear()/addAll()/state write
```
Combine the two: capture `accountId`, fetch, guard, then `clear()/addAll()/cursor`, `xError = null`; in catch, guard before writing `xError`. Either use the RESEARCH `tracked(fallback, setError, fetch, apply)` helper (one place) or repeat these lines per loader. Load-bearing specifics:
- `loadBooks` (L527-534): `booksCursor` and `catalogViewer` assignments go in the guarded apply step. Same for `researchCursor`, `historyCursor`.
- `loadFines` (L745-763) ends with `loadFineReceipts()` (L766-777), which has its own try/catch writing `fineReceiptsError`; keep it sequential in the fines branch and add the guard before its writes.
- `loadAttendancePass` already guarded; add no error field.

### `clearLocalData()` (L1228+)
Add `xError = null` for each new field next to `fineReceiptsError = null`. `LogoutClearsStateTest` reflects on every MutableState field and fails by name if one is missed.

### Five screens
Each has one line of this shape (FinesScreen.kt:52):
```kotlin
val loadError = repository.lastError.takeIf { fines.isEmpty() }
```
Change only the field: `finesError`, `historyError`, `notificationsError`, `printHistoryError`, `reservationsError` (lines in RESEARCH table: Fines 52, History 65, Notifications 61, PrintingHistory 55, Reserve 61). ProfileScreen stays on `lastError`. No other UI change; the existing `ElmsBanner` render site is reused.

### `test/.../support/TestDoubles.kt` (`routedLibraryApi`)
Analog `stubLibraryApi` (L43-77): `Interceptor` responder, `OkHttpClient.Builder().addInterceptor(ApiClient.authInterceptor).addInterceptor(responder)`, Retrofit with `https://example.test/` and `GsonConverterFactory`. Generalise so the responder calls `reply(request.url.encodedPath)` returning `Pair<Int,String>`; make `stubLibraryApi` delegate (`{ _ -> httpCode to body }`) keeping its signature (including `requestToken`). Response builder lines to copy:
```kotlin
Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("stub")
    .body(body.toResponseBody("application/json".toMediaType())).build()
```
Synthetic identity only: `signedInSession()` -> `TEST0001`.

### `test/.../RefreshStudentDataTest.kt`
Copy setup from `SessionEndMappingTest.kt` L22-47:
```kotlin
store = FakeSessionStore(signedInSession())
ApiClient.initialize(store)
repository = LibraryRepository(store, clock = { 0L })
repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
ApiClient.onSessionEnded = { code -> ended.add(code); repository.onServerSessionEnded(code) }
// @After: ApiClient.onSessionEnded = null; ApiClient.apiOverride = null
```
Use `runBlocking` (no coroutines-test). Imports as in that file (`org.junit.*`, `runBlocking`). For the late-reply (latch) test, read `LateReplyAccountGuardTest.kt` first (not read here) to match its style. Route table, JSON keys and parallelism/latch test shapes: RESEARCH "Code Examples". Match specific paths before generic (`/notifications/schedule` before `/notifications`, `/attendance/pass.png` before `/attendance/pass`). Use `latch.await(5, SECONDS)`.

## Shared Patterns

- **Cancellation:** never `runCatching` around suspend code; rethrow `kotlinx.coroutines.CancellationException` (`ReviewFixesTest.cancellationStillPropagates`).
- **Error copy:** `userFacingMessage(error, fallback)` (`ui/feedback/UserFacingErrors.kt`), never raw `ApiException.message`.
- **Account guard:** `session.isStillSignedInAs(accountId)` (`data/models/LibraryModels.kt:228`) before every write, including error fields.
- **Style:** no new `!!`; fully qualified imports; conventional commits (`feat:`/`fix:`/`test:`).

## No Analog Found

| File | Reason |
|---|---|
| `coroutineScope { async }` fan-out | No parallel `async` exists in the repo today; use RESEARCH Pattern 1 (combined with the `orNullOnFailure` analog) |
| Concurrency counter test | No existing in-flight test; use RESEARCH shape (AtomicInteger in the stub responder) |

## Metadata

**Analog search scope:** `app/src/main/java/{data,network,dashboard}`, `app/src/test/java/com/example/stismartlib`
**Files read:** LibraryRepository (targeted ranges), ApiClient (L10-25), CartSync, TestDoubles, SessionEndMappingTest, FinesScreen (L48-58). `git ls-files` confirmed LibraryRepository is tracked.
**Date:** 2026-11-13
