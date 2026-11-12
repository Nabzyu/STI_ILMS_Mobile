# Phase 2: Resilient Dashboard Refresh - Research

**Researched:** 2026-11-13
**Domain:** Kotlin coroutines fan-out in an Android repository, per-list error state, JVM unit tests with a stubbed Retrofit API
**Confidence:** HIGH (all findings come from reading this repo's code this session; two OkHttp/Android-stub facts are `[ASSUMED]`)

No CONTEXT.md exists (user chose requirements + research only) and no UI-SPEC (reuse existing `*Error` state fields and `ElmsBanner`). So there is no `<user_constraints>` block. Constraints that bind the planner come from the task prompt and CLAUDE.md, listed under "Project Constraints".

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| REL-01 | After sign-in, every other list still loads when one endpoint fails; the failed list shows its own error | Per-section `async` that catches its own failure (Pattern 1); per-list `*Error` fields (Pattern 2); five screens must stop reading shared `lastError` (Pitfall 2) |
| REL-02 | Independent startup loads run in parallel | `coroutineScope { async }` fan-out; OkHttp 5-per-host cap (Pitfall 4); emulator timing via existing OkHttp BASIC log lines |
| TEST-02 | Repository refresh tests with a fake API: partial failure, all lists loaded | One new production seam in `ApiClient` (`apiOverride`) plus a route-aware stub in `TestDoubles.kt` (Phase 1 seam, section "Reusing the Phase 1 seam") |
</phase_requirements>

## Summary

Today `LibraryRepository.refreshStudentData()` (LibraryRepository.kt:503-525) calls 11 loaders one after another inside one `try`. The first `ApiException` from `loadBooks`, `loadResearch`, `loadBorrowingHistory`, `loadReservations`, `loadFines`, `loadNotifications` or `loadPrintHistory` skips everything after it, sets the global `lastError`, and rethrows. Only `loadPrintReceipts`, `loadLibrarySchedule` and `loadDashboardSummary` are wrapped in `runCatching`. `loadAttendancePass()` is last and so never runs after an earlier failure. That is REL-01. The sequential chain of 11+ round trips is REL-02.

The fix is small in production code: run each loader in its own `async` inside `coroutineScope`, make each `async` catch its own failure and write it to a per-list error field, and have the five list screens that read the shared `lastError` read their own field instead. The two real risks are (a) a late reply from a sibling load writing into lists after the session ended or another account signed in (the generalisation of Phase 1's WR-01 fix), and (b) the unit test seam: `LibraryRepository` calls the process-wide `ApiClient.api` (a `by lazy` `val`), so Phase 1's `stubLibraryApi` cannot be injected today. One small `ApiClient` change (a nullable override) closes that.

**Primary recommendation:** Fan out with `coroutineScope { listOf(...).map { async { tracked(...) } }.awaitAll() }`, where every loader records its own error via one shared private helper that (1) rethrows `CancellationException`, (2) only writes data or error if `session.isStillSignedInAs(accountId)`, and (3) stops `refreshStudentData` from setting `lastError` or throwing for per-list failures. Add `ApiClient.apiOverride` for tests.

## Project Constraints (from CLAUDE.md)

- Keep the `LibraryRepository` facade; screens must not all change at once (Phase 4 splits it later, so keep new code in small private helpers that move cleanly).
- 133 unit tests must stay green (`grep -c @Test` over `app/src/test` gives 133 this session). New logic gets a test in the same change.
- Production API only, no staging; the app cannot change server contracts.
- Coroutine code must rethrow `CancellationException` (`ReviewFixesTest.cancellationStillPropagates`). Note `runCatching` swallows it, so do not use `runCatching` inside the new fan-out.
- No new `!!`; prefer `?.`, `?:`.
- Screens call `userFacingMessage(error, fallback)`; never show raw `ApiException.message`.
- Use existing components (`ElmsBanner`, `ElmsPullRefresh`); no raw colours; no new visual design.
- No secrets or student data in logs/docs/tests: use synthetic ids like the existing `TEST0001` / "Test Student".
- Conventional commits (`feat:`, `fix:`, `test:`). Do not commit from research.
- Emulator verification uses the `android-visual-verification` skill for any screen change.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Fan-out of startup loads, per-list error capture, account guard | Repository (`data/LibraryRepository.kt`) | — | The repository owns every remote call and the in-memory lists (ARCHITECTURE.md "Layers") |
| Test seam for the API object | Network (`network/ApiClient.kt`) | Test sources (`support/TestDoubles.kt`) | `ApiClient.api` is the only door the repository uses |
| Showing a list's own error | UI screens (`dashboard/**`) | — | Screens already render `ElmsBanner(tone = Error)` from a `loadError` value; only the source of that value changes |
| Connection concurrency (5 per host) | Network (OkHttp `Dispatcher` in `ApiClient`) | — | A transport limit, not repository logic |

## Standard Stack

No new libraries. Everything needed is already on the classpath.

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| kotlinx-coroutines-android | 1.9.0 | `coroutineScope`, `async`, `awaitAll` | Already the app's async layer [VERIFIED: .claude/CLAUDE.md stack list]; no `-test` artifact is declared |
| OkHttp / Retrofit | 4.12.0 / 2.11.0 | Transport; stubbed via interceptor in tests | Phase 1 seam already builds a `LibraryApi` over an interceptor `[VERIFIED: support/TestDoubles.kt:43-77]` |
| JUnit | 4.13.2 | Tests | Only test framework in the project |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `ApiClient.apiOverride` | Constructor-inject a `LibraryApi` into `LibraryRepository` | Cleaner, but about 60 `ApiClient.api.` call sites in the repository to change in a file Phase 4 will split. The override is 3 lines. Phase 5's instrumented tests need the same seam (STATE.md: "fake API needs a seam into the Application-scoped repository"), and a process-wide override serves both |
| `kotlinx-coroutines-test` / `runTest` | `runBlocking` | The test stack has no coroutines-test, and the stub replies on real OkHttp threads, so virtual time would not help. Stay with `runBlocking`, like `SessionEndMappingTest` |
| MockWebServer | Interceptor stub | Not declared; interceptor stub already proven in Phase 1 |

**Installation:** none. **Package Legitimacy Audit:** not applicable, this phase installs no external packages.

## Reusing the Phase 1 seam

What exists (read this session):

- `support/TestDoubles.kt` provides `FakeSessionStore`, `signedInSession()` and `stubLibraryApi(httpCode, body, requestToken, onRequest)` [VERIFIED: TestDoubles.kt:19-77]. `stubLibraryApi` builds a real `Retrofit` over an `OkHttpClient` with the real `ApiClient.authInterceptor` first, then a responder `Interceptor` that returns a single canned reply for every URL, with base URL `https://example.test/`.
- `SessionEndMappingTest` shows the wiring: `ApiClient.initialize(store)`, `LibraryRepository(store, clock = { 0L })`, `repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")`, `ApiClient.onSessionEnded = { ... repository.onServerSessionEnded(code) }`, and `ApiClient.onSessionEnded = null` in `@After`.
- `LibraryRepository` builds on the plain JVM (no Robolectric): `SystemClock` is only the default for `clock`, so tests pass `clock = { 0L }`; `mutableStateOf` works (proved by `LogoutClearsStateTest`).

Why it is not enough as-is:

1. `refreshStudentData` calls `ApiClient.api` (`val api: LibraryApi by lazy { retrofit.create(...) }`, ApiClient.kt:21). A stub `LibraryApi` made in a test is never used by the repository. Phase 1 only called `api.me()` directly on the stub and ran `ApiClient.unwrap` itself.
2. `stubLibraryApi` returns the same reply for every route. A partial-failure test needs "reservations 404, everything else 200".

What to add:

```kotlin
// network/ApiClient.kt  (replace line 21)
private val defaultApi: LibraryApi by lazy { retrofit.create(LibraryApi::class.java) }

/** Test seam: unit tests point the repository at a stub; always null in production. */
@Volatile
internal var apiOverride: LibraryApi? = null

val api: LibraryApi get() = apiOverride ?: defaultApi
```

`internal` is visible to the test source set of the same module (`authInterceptor` is already `internal` and used by `TestDoubles.kt`). Every existing `ApiClient.api` call site compiles unchanged.

```kotlin
// support/TestDoubles.kt: generalise the responder; keep stubLibraryApi's signature
fun routedLibraryApi(
    onRequest: (Request) -> Unit = {},
    reply: (path: String) -> Pair<Int, String>,   // path = request.url.encodedPath, e.g. "/api/v1/fines/me"
): LibraryApi { /* same as stubLibraryApi, responder calls reply(request.url.encodedPath) */ }

fun stubLibraryApi(httpCode: Int, body: String, requestToken: String? = null, onRequest: (Request) -> Unit = {}) =
    /* unchanged behaviour, may delegate to the shared builder */
```

Tests then do `ApiClient.apiOverride = routedLibraryApi { path -> ... }` in the test and `ApiClient.apiOverride = null; ApiClient.onSessionEnded = null` in `@After`. Gradle runs JUnit 4 classes sequentially in one JVM by default, so the global override does not cross-contaminate as long as it is reset in `@After` `[ASSUMED]` (no `maxParallelForks` or parallel config in `app/build.gradle.kts`, which was read in full).

## Architecture Patterns

### System Architecture Diagram

```
DashboardScreen LaunchedEffect(accountId)
        |
        v
refreshStudentData()  --(not signed in)--> return
        |  accountId = session.accountId ; isLoading = true
        v
coroutineScope  (Dispatchers.IO via withContext)
   |--async books ---------+
   |--async research ------+
   |--async history -------+      each section:
   |--async reservations --+       try  load -> guard(isStillSignedInAs) -> write list, error=null
   |--async fines (+receipts)      catch Cancellation -> rethrow
   |--async notifications -+       catch other -> guard -> xError = userFacingMessage(...)
   |--async printHistory --+       (never throws out of the async)
   |--async printReceipts -+  (silent: no error field today)
   |--async schedule ------+  (silent)
   |--async dashboard -----+  (silent)
   '--async attendancePass +  (already guarded, Phase 1 WR-01)
        |
        v  awaitAll
finally isLoading = false           screens: loadError = repository.<list>Error.takeIf { list.isEmpty() }
```

A session-ending reply on any branch calls `ApiClient.onSessionEnded` -> `onServerSessionEnded` -> `clearLocalData()` on whatever thread got the reply. Sibling branches still in flight must not write afterwards (guard).

### Pattern 1: Fan-out where a child never fails the scope
**What:** In `coroutineScope`, an exception escaping any `async` cancels all siblings and the scope. That is exactly the REL-01 bug moved into parallel code. So each `async` body must catch its own failure.
**When to use:** the 11 startup loads.
```kotlin
// shape only; adapt names
suspend fun refreshStudentData() = withContext(Dispatchers.IO) {
    if (!session.isAuthenticated) return@withContext
    isLoading = true
    try {
        coroutineScope {
            listOf<suspend () -> Unit>(
                { loadBooks() }, { loadResearch() }, { loadBorrowingHistory() },
                { loadReservations() }, { loadFines() }, { loadNotifications() },
                { loadPrintHistory() }, { loadPrintReceipts() }, { loadLibrarySchedule() },
                { loadDashboardSummary() }, { loadAttendancePass() },
            ).map { load -> async { orNullOnFailure { load() } } }.awaitAll()
        }
    } finally {
        isLoading = false
    }
}
```
`orNullOnFailure` already exists (`data/CartSync.kt:13`): runs the block, rethrows `CancellationException`, turns any other `Exception` into `null`. Reuse it as the "never fails the scope" wrapper `[VERIFIED: CartSync.kt:13-19 read this session]`. The error recording lives in the loaders (Pattern 2), so the fan-out itself stays this small. After this change `refreshStudentData` no longer sets `lastError` and no longer throws for per-list failures (callers wrap it in `runCatching` anyway: DashboardScreen.kt:144).

### Pattern 2: Per-list error recorded by the loader, guarded by account
**What:** Follow the existing `loadMyBooks` / `loadInLibraryUses` / `loadClearance` pattern: the loader sets `xError` on failure, clears it on success, then rethrows. Putting it in the loader (not in `refresh`) means a pull-to-refresh retry on the same list clears the banner when it succeeds. If `refresh` set the error, an empty-but-healthy list (a student with no fines) would show a stale startup error forever, because screens only hide the banner when the list is non-empty.
```kotlin
private suspend fun <T> tracked(
    fallback: String,
    setError: (String?) -> Unit,
    fetch: suspend () -> T,
    apply: (T) -> Unit,
) {
    val accountId = session.accountId
    try {
        val fetched = fetch()
        if (!session.isStillSignedInAs(accountId)) return   // late reply: write nothing
        apply(fetched)
        setError(null)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        if (session.isStillSignedInAs(accountId)) setError(userFacingMessage(e, fallback))
        throw e
    }
}
```
Splitting each loader into `fetch` (network) and `apply` (clear + addAll + cursor) puts the account guard in one place for all 7 to 11 loaders instead of repeating the two-line guard from `loadAttendancePass` (LibraryRepository.kt:1045, 1063) in each. If the planner prefers the smaller diff, repeating those two lines per loader is acceptable; what is not acceptable is leaving the loaders unguarded.

Loader specifics the planner must keep:
- `loadBooks` also assigns `booksCursor` and `catalogViewer` (lines 532-533); `loadResearch` assigns `researchCursor`; `loadBorrowingHistory(pages)` assigns `historyCursor`. Put those inside `apply`.
- `loadFines` ends with `loadFineReceipts()` (line 762), a second network call with its own try/catch that writes `fineReceipts`/`fineReceiptsError`. Keep it, but it also needs the account guard before it writes. It stays sequential after fines inside that one `async`.
- `loadAttendancePass` already has the guard; give it no new error field (AttendanceScreen has no error slot; it loads the pass itself and shows a placeholder when null, AttendanceScreen.kt:42-86).
- `loadPrintReceipts`, `loadLibrarySchedule`, `loadDashboardSummary` stay silent on failure (no error field, no banner today). They also write into lists/state, so they get the same guard through the same helper with a no-op `setError`, or the two-line guard.

### Pattern 3: Screens read their own error, not `lastError`
New fields (private set, `mutableStateOf<String?>(null)`), named like the existing ones: `booksError`, `researchError` (optional, the research screen keeps its own local `loadError`), `historyError`, `reservationsError`, `finesError`, `notificationsError`, `printHistoryError`.

Every new field must be reset in `clearLocalData()` (LibraryRepository.kt:1228-1267). `LogoutClearsStateTest` scans every `MutableState`/`SnapshotStateList` field by reflection and fails by name if one is not cleared [VERIFIED: LogoutClearsStateTest.kt:24-49, 62-70]. That is a safety net, not extra work, but the step is mandatory.

Use mutable per-field `String?` rather than one map: parallel branches would race on a read-modify-write of a shared map or data class, and per-field writes cannot lose updates.

Screens to switch (all currently `repository.lastError.takeIf { <list>.isEmpty() }`):

| Screen | Line | New source |
|--------|------|-----------|
| `dashboard/account/FinesScreen.kt` | 52 | `repository.finesError` |
| `dashboard/history/BorrowingHistoryScreen.kt` | 65 | `repository.historyError` |
| `dashboard/notifications/NotificationsScreen.kt` | 61 | `repository.notificationsError` |
| `dashboard/printing/PrintingHistoryScreen.kt` | 55 | `repository.printHistoryError` |
| `dashboard/reserve/ReserveBookScreen.kt` | 61 | `repository.reservationsError` |
| `dashboard/account/ProfileScreen.kt` | 120 | leave on `lastError` (profile is not in the startup refresh) |

Books and Research catalog screens keep their local `loadError` and banner; `booksError` is only needed if the Overview "recommended books" strip should show a failure. If the planner skips it, drop the field (YAGNI) and keep `loadBooks` silent on error; SC1 only requires the other lists to still load.

### Recommended change set
```
network/ApiClient.kt                     apiOverride seam (3 lines); optional dispatcher cap (Pitfall 4)
data/LibraryRepository.kt                refreshStudentData fan-out; tracked() helper; 5-7 *Error fields; clearLocalData() resets; loader guards
dashboard/{account/FinesScreen,history/BorrowingHistoryScreen,notifications/NotificationsScreen,printing/PrintingHistoryScreen,reserve/ReserveBookScreen}.kt   loadError source
dashboard/overview/DashboardOverviewScreen.kt   (optional) onRefresh lines 107-116 is a second sequential refresh; see Open Question 2
src/test/.../support/TestDoubles.kt      routedLibraryApi
src/test/.../RefreshStudentDataTest.kt   new (TEST-02)
```

### Anti-Patterns to Avoid
- **Letting an `async` throw:** cancels siblings; equals the old bug.
- **`runCatching` around suspend loaders:** it swallows `CancellationException`. The existing `runCatching { loadPrintReceipts() }` lines (515-517) have that flaw today; the fan-out should replace them with `orNullOnFailure`.
- **Setting `lastError` from the parallel branches:** every screen with an empty list would then show the failed list's message, breaking "only the failed list shows its own error".
- **Shared mutable map/data-class for errors:** lost updates under parallel writes.
- **Writing results without the account guard:** see Pitfall 1.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| "Run, swallow failures, rethrow cancel" | A new try/catch wrapper | `orNullOnFailure` (CartSync.kt:13) | Already tested by `ReviewFixesTest` |
| Account-switch protection | New token/epoch scheme | `LibrarySession.isStillSignedInAs(accountId)` (LibraryModels.kt:228) | Phase 1 contract, has `LateReplyAccountGuardTest` |
| Error copy | Custom strings per list | `userFacingMessage(error, fallback)` (UserFacingErrors.kt:13) | Maps `IOException` to offline copy, hides server text |
| Parallel test timing | `Thread.sleep` + wall-clock assertions | In-flight counter in the stub responder | Deterministic, not timing-dependent |
| Error banner | New component | `ElmsBanner(message, tone = ElmsBannerTone.Error)` | Already used at each screen's `loadError` site |

## Common Pitfalls

### Pitfall 1: Parallel late replies repopulate lists after sign-out (privacy)
**What goes wrong:** Any branch can receive a session-ending reply; `onServerSessionEnded` then calls `clearLocalData()`. Branches still in flight finish afterwards and `clear()` + `addAll()` their lists, so the next student to sign in sees the previous student's books/fines/notifications. Same if the user signs out mid-refresh. Sequentially this was mostly masked because the loop stopped at the first throw.
**Why:** Only `loadAttendancePass` has the guard today (Phase 1 WR-01).
**How to avoid:** Guard every write (Pattern 2). Capture `accountId` before the network call, check `isStillSignedInAs(accountId)` after it and before `clear()`/`addAll()`/cursor/state assignment, and before writing an error field.
**Warning signs:** `LogoutClearsStateTest` still passes (it does not cover in-flight loads); only a dedicated test catches it (see Validation).

### Pitfall 2: `lastError` is shared, so partial failure shows the wrong banner
**What goes wrong:** Fines, History, Notifications, PrintingHistory and Reserve screens each show `repository.lastError.takeIf { list.isEmpty() }`. With one failure setting `lastError`, a student with a legitimately empty fines list sees the reservations error on the Fines screen.
**How to avoid:** Switch those five screens to their own field (table above) and stop writing `lastError` from refresh. `lastError` is still written by `login`, `markNotificationRead`, `markAllNotificationsRead` and `ProfileScreen` reads it; leave those.

### Pitfall 3: Scope cancellation on a child exception
See Pattern 1. Cover with the partial-failure test (one 404 route, every other list asserted loaded).

### Pitfall 4: OkHttp limits to 5 concurrent requests per host
**What goes wrong:** The app makes about 13 requests to one host in the refresh (11 loaders plus `fines/receipts` and `pass.png`). OkHttp's `Dispatcher.maxRequestsPerHost` defaults to 5 `[ASSUMED]` (training knowledge; `ApiClient.okHttp` builds `OkHttpClient.Builder()` with no custom dispatcher, ApiClient.kt:53-63). Parallelism still helps (about 3 waves instead of 13 serial trips) but caps the win.
**How to avoid:** Measure first (below). If the improvement is below expectations, set `.dispatcher(Dispatcher().apply { maxRequestsPerHost = 12 })` on that builder. This is production-only: the unit-test stub uses its own `OkHttpClient`, so the unit tests cannot cover it; the emulator timing does.
**Server risk:** Documented rate limiting is only for sign-in (8 wrong attempts per 10 min, `docs/wiki/authentication-and-session.md:24`). Whether the production API rate-limits a burst of about 13 authenticated GETs is unknown. A 429 with no code maps to `TOO_MANY_LOGIN_ATTEMPTS` and then login-flavoured copy via `userFacingMessage`; with per-list errors it would at least show per list. Watch for this in the emulator run.

### Pitfall 5: `isLoading` finishing early or never
`isLoading` is set false in `finally`; with `coroutineScope` that now runs only after all branches finish. Screens use `isLoading && list.isEmpty()` for spinners, so the spinner stays until the slowest list finishes. Acceptable; lists that arrive earlier render as soon as their state list changes.

### Pitfall 6: `BitmapFactory` in unit tests
`loadAttendancePass` decodes the PNG with `android.graphics.BitmapFactory` (line 1051). `app/build.gradle.kts` has no `testOptions { unitTests.isReturnDefaultValues = true }` (file read in full), so on the JVM the android.jar stub would throw `RuntimeException("not mocked")` `[ASSUMED]`. The existing `catch (error: Exception)` at line 1057 would turn that into `png = null`, so it would not fail the test, but do not rely on it: make the fake `/api/v1/attendance/pass.png` route return 404 with an empty body (non-success path, `ApiClient.endSessionIfNeeded` returns a non-ending code, `png = null`). The pass is still written, `qrBitmap = null`.

## Code Examples

### Test shape: clean refresh and partial failure (TEST-02)
```kotlin
// RefreshStudentDataTest.kt  (names follow existing tests; bodies are minimal valid envelopes)
private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""
private val notDeployed = 404 to """{"success":false,"code":"NOT_FOUND","message":"Route not found"}"""

private fun routes(failing: String? = null): (String) -> Pair<Int, String> = { path ->
    when {
        path == failing -> notDeployed
        path.endsWith("/catalog/books") -> ok("""[{"titleId":1,"title":"Book One"}]""")
        path.endsWith("/catalog/research") -> ok("""[{"titleId":2,"title":"Paper"}]""")
        path.endsWith("/borrowing/history") -> ok("""{"items":[{"transactionId":3,"titleId":1,"title":"Book One","status":"returned"}]}""")
        path.endsWith("/reservations") -> ok("""[{"reservationId":4,"titleId":1,"title":"Book One","status":"pending"}]""")
        path.endsWith("/fines/me") -> ok("""{"items":[{"fineId":5,"title":"Late","balance":10.0}]}""")
        path.endsWith("/fines/receipts") -> ok("[]")
        path.endsWith("/notifications") -> ok("""{"items":[{"notificationId":6,"title":"Hi"}]}""")
        path.endsWith("/printing/requests") -> ok("""[{"request_id":7,"file_name":"a.pdf"}]""")
        path.endsWith("/printing/receipts") -> ok("[]")
        path.endsWith("/attendance/pass.png") -> 404 to ""
        path.endsWith("/attendance/pass") -> ok("""{"profile":{"schoolId":"TEST0001"},"summary":{"visitsThisMonth":2}}""")
        else -> 404 to ""   // /dashboard and /notifications/schedule: silent loads, not asserted
    }
}
```
Planner must confirm the JSON keys against the DTOs (they are camelCase unless `@SerializedName`; `PrintRequestDto` uses `request_id`/`file_name`, LibraryDtos.kt:176-184) and that each path string matches the `@GET` value in `LibraryApi.kt` (confirmed this session: `api/v1/catalog/books`, `catalog/research`, `borrowing/history`, `reservations`, `fines/me`, `fines/receipts`, `notifications`, `notifications/schedule`, `printing/requests`, `printing/receipts`, `dashboard`, `attendance/pass`, `attendance/pass.png`). Beware `endsWith("/notifications")` vs `/notifications/schedule` and `/attendance/pass` vs `/attendance/pass.png`: check the more specific path first or compare full paths.

Asserts: clean run: every list non-empty (`books`, `research`, `borrowingHistory`, `reservations`, `fines`, `notifications`, `printHistory`, `attendancePass != null`) and every new `*Error` null. Partial: `failing = "/api/v1/reservations"` -> `reservations` empty and `reservationsError != null`, every other list non-empty, every other `*Error` null, `refreshStudentData()` returns without throwing, `repository.session.isAuthenticated` still true.

### Test shape: parallelism proof (REL-02, deterministic)
```kotlin
val inFlight = AtomicInteger(); val maxInFlight = AtomicInteger()
// in the routed stub's responder, before returning:
//   val n = inFlight.incrementAndGet(); maxInFlight.accumulateAndGet(n, ::maxOf)
//   Thread.sleep(100); inFlight.decrementAndGet()
runBlocking { repository.refreshStudentData() }
assertTrue("loads ran one at a time", maxInFlight.get() >= 3)
```
A sequential implementation yields 1. The stub uses a default OkHttp dispatcher (5 per host), so 3 is safely reachable.

### Test shape: late reply writes nothing (Pitfall 1)
Block the `/catalog/books` reply on a `CountDownLatch`; start `refreshStudentData()` on `Dispatchers.Default` via `launch`; wait for the books request to start; call `repository.logout()`; release the latch; `join()`; assert `repository.books.isEmpty()` and `repository.booksError == null`. Use `latch.await(5, SECONDS)` everywhere so a regression fails instead of hanging.

## Runtime State Inventory

Not a rename/refactor/migration phase. Omitted.

## State of the Art

| Old Approach | Current Approach | Impact |
|--------------|------------------|--------|
| Sequential loads, first failure aborts | `coroutineScope` + child-catches-own-failure | REL-01, REL-02 |
| Global `lastError` for every list | Per-list `*Error` (pattern already used by `myBooksError`, `fineReceiptsError`, `inLibraryError`, `clearanceError`) | Accurate per-screen banners |
| `runCatching` around suspend calls | `orNullOnFailure` (rethrows cancellation) | Correct cancellation |

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | OkHttp `Dispatcher.maxRequestsPerHost` defaults to 5 | Pitfall 4 | If higher, parallel gain is larger than predicted; harmless. The optional dispatcher tweak would be unnecessary |
| A2 | android.jar `BitmapFactory` throws "not mocked" on the plain JVM when `isReturnDefaultValues` is unset | Pitfall 6 | Low: the plan avoids the path by returning 404 for the PNG route |
| A3 | Gradle runs JUnit 4 test classes sequentially in one JVM here, so a global `apiOverride` reset in `@After` is safe | Reusing the Phase 1 seam | If tests ran in parallel, tests could see each other's stub. `app/build.gradle.kts` has no parallel-fork config, and Phase 1 tests already mutate `ApiClient` globals |
| A4 | OkHttp `HttpLoggingInterceptor.Level.BASIC` prints one `--> GET url` and one `<-- 200 url (NNNms, ...)` line per call in debug builds (tag `okhttp.OkHttpClient`) | Validation, emulator timing | If the format differs, add a temporary `Log.d` timer instead of reading okhttp lines |
| A5 | The production API does not rate-limit a burst of about 13 authenticated GETs | Pitfall 4 | Some lists would show a (mislabelled) error; the emulator run will show it |
| A6 | A route "not yet deployed" answers an ordinary non-session 404 (not a session-ending code) | REL-01 test | If it answered 401/`JWT_*` the whole session would end; Phase 1 research and `api-route-deploy-gap` skill treat it as a plain failure |

## Open Questions (RESOLVED)

1. **Should `refreshStudentData` still throw when something failed?**
   - Known: DashboardScreen and others wrap it in `runCatching`. Nothing reads its exception.
   - Recommendation: it does not throw for per-list failures (errors live in the `*Error` fields); only `CancellationException` escapes. Keep the signature `suspend fun refreshStudentData()`.
   - RESOLVED: no throw for per-list failures (02-01 Task 1), with one addition: it throws the first failure when every load failed, so an offline pull on Overview still shows its banner (02-02 Task 3, `everyLoadFailingThrowsAfterAllFinish`). The signature is unchanged.
2. **DashboardOverviewScreen's own pull-to-refresh (lines 107-116) is a second sequential refresh** of history, notifications, fines, reservations, print history and books, which aborts on the first failure.
   - Recommendation: replace its body with `repository.refreshStudentData()` (one call, parallel, partial-failure-safe) because SC1 is about the dashboard; it adds research, receipts, pass to the pull (acceptable) and `refreshError` would no longer be set on partial failure (the per-list banners take over). If the planner wants minimal scope, leave it and note it in the summary.
   - RESOLVED: replaced with `onRefresh = { repository.refreshStudentData() }` (02-02 Task 3). The faculty branch keeps its summary-only pull.
3. **Raise `maxRequestsPerHost`?** Decide after the before/after timing (below). The change is one line.
   - RESOLVED: decided by measurement in 02-03 Task 3 step 5. It is tried only if the phase median is more than half the cbd643a baseline median and no 429 appeared, and it is kept only if it measures faster with no 429.
4. **Add `booksError`/`researchError`?** Only if a screen will read them (see Pattern 3).
   - RESOLVED: not added, because no screen would read them. Books and research still go through the account-guarded `tracked()` with no error field (02-01 Task 2), and the catalog screens keep their local banners.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| Gradle wrapper (9.1.0) / JDK | unit tests | yes (Phase 1 ran the same commands) | — | — |
| `adb` | emulator timing | yes (`%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`) | — | — |
| Emulator | SC2 timing, visual check | yes: `emulator-5554` listed as `device` this session | AVD `Pixel_5` per skill doc | boot with the `android-visual-verification` skill |
| Real student account with emailed sign-in code | emulator timing and SC1 live check | needs the user | — | Without it, SC2 timing cannot be done: it is a manual-only item |
| Production API | emulator timing | yes (no staging) | — | — |

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4.13.2, JVM only (no Robolectric, MockK, MockWebServer, coroutines-test) |
| Config file | none (`testImplementation(libs.junit)` in `app/build.gradle.kts`) |
| Quick run command | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.RefreshStudentDataTest"` |
| Full suite command | `./gradlew :app:testDebugUnitTest` (133 tests at start of Phase 2) |

### Phase Requirements -> Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| TEST-02 / REL-01 | Clean refresh loads every list, no list error | unit (routed stub) | `... --tests "com.example.stismartlib.RefreshStudentDataTest"` | Wave 0 |
| TEST-02 / REL-01 | One 404 route: that list empty + its own error; every other list loaded, other errors null; no throw; still signed in | unit | same class | Wave 0 |
| REL-01 | Failed list's error is cleared when a later load of it succeeds (pull-to-refresh retry) | unit | same class | Wave 0 |
| REL-02 | Loads overlap (`maxInFlight >= 3`) | unit | same class | Wave 0 |
| REL-01 / privacy | Late reply after `logout()` writes no list and no error | unit (latch) | same class | Wave 0 |
| (regression) | Cancellation still propagates out of `refreshStudentData` | unit | same class or `ReviewFixesTest` | Wave 0 |
| (regression) | New `*Error` fields reset on sign-out | existing | `... --tests "com.example.stismartlib.LogoutClearsStateTest"` | yes |
| REL-02 | Dashboard fills faster on emulator | manual | see below | manual-only |
| REL-01 | Screens show only their own error | manual (emulator) | see below | manual-only |

### Sampling Rate
- **Per task commit:** the class-scoped quick command for the touched test class; full suite when a production file changed.
- **Per wave merge / phase gate:** `./gradlew :app:testDebugUnitTest` all green (133 existing plus the new tests) before `/gsd-verify-work`.
- Gradle startup makes each run exceed 30 s; Phase 1 recorded and accepted that same latency exceedance (01-VALIDATION.md line 36). Re-accept explicitly in Phase 2's VALIDATION.md.

### Wave 0 Gaps
- [ ] `app/src/test/java/com/example/stismartlib/RefreshStudentDataTest.kt` - TEST-02, REL-01, REL-02
- [ ] `routedLibraryApi` in `app/src/test/java/com/example/stismartlib/support/TestDoubles.kt`
- [ ] Production seam `ApiClient.apiOverride` (must land before the test can compile against it; do it in the tracer task, as Phase 1 did)
- [ ] Framework install: none

### Manual emulator timing check (SC2, before and after)
Debug builds already log every call through `HttpLoggingInterceptor` BASIC `[ASSUMED, A4]`, so no code change is needed to time the refresh.

1. Build the baseline (current HEAD, before Phase 2 changes) and install: `.\gradlew.bat :app:installDebug --console=plain`. Sign in once with a real account (this needs the emailed code; do not record the ID in any doc).
2. For each of 3 runs: `& $adb logcat -c`; `& $adb shell am force-stop com.example.stismartlib`; launch `com.example.stismartlib/.MainActivity` (session restore then runs the dashboard refresh); wait about 15 s; `& $adb logcat -d -v time -s okhttp.OkHttpClient > build/uishots/refresh-<label>-<n>.txt`.
3. Read the span from the first `--> GET .../catalog/books` (or `/auth/me`-after) to the last `<-- 200 ... attendance/pass.png` line. Record the three spans and the median in the phase SUMMARY (numbers only; the logs contain URLs but should not be committed).
4. Install the Phase 2 build and repeat. Expect the after-median to be clearly lower; if the improvement is under about 2x, try the `maxRequestsPerHost = 12` change and re-measure. Use the same network, same account, warm the server by discarding the first run.
5. Failure drill (SC1 on device): requires a route that actually fails. Safest without touching production: temporarily point one `@GET` path in a local, uncommitted edit at a non-existent route (for example `api/v1/reservations-x`), install, open Overview, Reserve and Fines, confirm only Reserve shows an error banner. Revert with `git checkout`. Use the `android-visual-verification` skill for screenshots, with dark mode and large font checks per the skill.

## Security Domain

`security_enforcement` is enabled (config.json); `security_asvs_level` 1.

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no (no sign-in change) | — |
| V3 Session Management | yes | Parallel loads must not outlive the session: `isStillSignedInAs` guard on every write; session-end path unchanged (`ApiClient.endSessionIfNeeded`, stale-token guard from Phase 1) |
| V4 Access Control | yes | One account's data never reaches another: guard + `clearLocalData()` resets every new `*Error` field |
| V5 Input Validation | no new input | — |
| V6 Cryptography | no | — |
| V7 Error Handling / Logging | yes | Errors go through `userFacingMessage` only; no server text or student data in new logs; tests use synthetic `TEST0001` data |

### Known Threat Patterns

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Late parallel reply repopulates lists after sign-out / account switch | Information disclosure | Account guard before every write (Pitfall 1) plus the latch test |
| Error text leaks server internals | Information disclosure | `userFacingMessage` + `sanitizeUserMessage` (unchanged) |
| Burst of parallel requests triggers server throttling / lockout | Denial of service | Only authenticated GETs; sign-in lockout counts wrong passwords only. Verify on emulator (A5) |
| Test seam left set in production | Tampering | `apiOverride` is `internal`, null by default, set only from `src/test` |

## Sources

### Primary (HIGH confidence): files read this session
- `app/src/main/java/data/LibraryRepository.kt` lines 1-260, 260-440, 440-1110, 1228-1267 (refresh, loaders, `clearLocalData`, `loadAttendancePass` guard)
- `app/src/main/java/network/ApiClient.kt` (whole file), `network/SessionErrors.kt`, `network/dto/AuthDtos.kt` (`ApiEnvelope`)
- `app/src/main/java/data/CartSync.kt` (`orNullOnFailure`), `data/Paging.kt`, `data/models/LibraryModels.kt:222-230` (`isStillSignedInAs`)
- `app/src/test/.../support/TestDoubles.kt`, `SessionEndMappingTest.kt`, `LogoutClearsStateTest.kt`, `ReviewFixesTest.kt`
- Screens: `FinesScreen`, `NotificationsScreen`, `AttendanceScreen`, `DashboardScreen`, `DashboardOverviewScreen` (relevant ranges), `ElmsPullRefresh`; `grep` of `loadError`/`lastError` across `app/src/main`
- `.planning/phases/01-sign-in-contract-and-session-end/01-VALIDATION.md`, `01-01-SUMMARY.md`; `.planning/codebase/CONCERNS.md` (Performance Bottlenecks); `STATE.md`; `ROADMAP.md`; `REQUIREMENTS.md`
- `app/build.gradle.kts` (whole file)

### Secondary / Tertiary
- None. OkHttp dispatcher default and logging line format are training knowledge (`[ASSUMED]`, A1, A4). No external fetch was needed; no new package is introduced.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH, no new dependencies.
- Architecture: HIGH, direct reading of the call chain and every consuming screen.
- Pitfalls: HIGH for 1-3 and 5-6 (code-derived); MEDIUM for 4 (OkHttp default and server throttling unverified).

**Research date:** 2026-11-13
**Valid until:** 2026-12-13, or until `LibraryRepository.kt` changes materially (Phase 4 splits it).
