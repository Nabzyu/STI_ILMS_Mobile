# Phase 13: Screen Content and Live Status Parity - Pattern Map

**Mapped:** 2026-12-10
**Files analyzed:** 14 (new or modified groups)
**Analogs found:** 13 / 14

All paths are relative to `app/src/main/java/` (main) or `app/src/test/java/com/example/stismartlib/` (test). All analogs were checked as git-tracked.

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match |
|---|---|---|---|---|
| `data/LiveRefresh.kt` (poll composable plus pure backoff fn) | hook/utility | event-driven (timer) | `dashboard/DashboardScreen.kt:142` `LaunchedEffect(accountId)` plus `AuthSessionRepository.tracked` | partial (no lifecycle poll exists) |
| `data/LibraryOpenStatus.kt` (`computeLibraryClosedNow`, `formatManilaTime12`) | utility | transform | `data/LibrarySchedule.kt` | exact |
| `data/BookAvailability.kt`, `Citation.kt`, `CartPolicyMessages.kt`, `NotificationDisplay.kt`, `StatusTone.kt` | utility | transform | `data/CartLimit.kt` | exact |
| `data/DashboardData.kt` (payload mapper) | model/mapper | transform | `data/DashboardSummary.kt` | exact |
| `network/dto/LibraryDtos.kt` (expand `UserDashboardDto`, closure `startsAt/endsAt`) | model | request-response | same file, lines 66-82 | exact |
| `data/DashboardListsRepository.kt` (`dashboard`, `dashboardError`, loader, `clear()`) | service | request-response | same file `loadDashboardSummary` / `clear` | exact |
| `data/LibraryRepository.kt` (facade getters/forwarders) | service facade | request-response | same file, line 226 `dashboardSummary` getter, 258 `loadNotifications` | exact |
| `dashboard/overview/DashboardOverviewScreen.kt` and card files | component | request-response plus polling | `dashboard/DashboardScreen.kt` effect plus `components/PortalUi.kt` | role-match |
| `dashboard/DashboardScreen.kt` `drawerItems` (faculty printing) | config | n/a | same file lines 750-765 | exact |
| `components/PortalUi.kt` (`StatusBadge` tone, banner fills), `ui/theme/Color.kt`, `Theme.kt` | component/config | n/a | same files | exact |
| `ui/preview/ScreenPreviews.kt` (faculty and new-card previews) | test/preview | n/a | same file lines 207-260 | exact |
| `LibraryOpenStatusTest`, `CitationTest`, `BookAvailabilityTest`, `StatusToneTest`, `NotificationDisplayTest` | test | transform | `LibraryScheduleTest.kt` | exact |
| `DashboardParityTest`, `LiveRefreshTest`, `FacultyParityTest` | test | request-response | `RefreshStudentDataTest.kt` plus `support/TestDoubles.kt` | exact |
| `LiveRefresh` lifecycle gating (STARTED) | hook | event-driven | none | no analog |

## Pattern Assignments

### Poll loop: `data/LiveRefresh.kt`

**Analog:** `dashboard/DashboardScreen.kt:142-146` (effect keyed on account) and `data/AuthSessionRepository.kt:513-540` (`tracked`).

Keying and guard:
```kotlin
LaunchedEffect(repository.session.accountId) {
    if (repository.session.isAuthenticated) {
        runCatching { repository.refreshStudentData() }
    }
}
```
Account guard (late replies dropped after sign-out or account switch; failure rethrown, error text via `userFacingMessage`):
```kotlin
internal suspend fun <T> tracked(fetch, setError = {}, fallback = "", apply: (T) -> Unit) {
    val accountId = session.accountId
    synchronized(sessionWriteLock) { if (session.isStillSignedInAs(accountId)) setError(null) }
    val value = try { fetch() } catch (error: Exception) {
        if (error is kotlinx.coroutines.CancellationException) throw error
        synchronized(sessionWriteLock) { if (session.isStillSignedInAs(accountId)) setError(userFacingMessage(error, fallback)) }
        throw error
    }
    synchronized(sessionWriteLock) { if (!session.isStillSignedInAs(accountId)) return; apply(value); setError(null) }
}
```
Swallow-failure wrapper to call from the loop (`data/RepositoryHelpers.kt:31-39`): `reloadAfterWrite { load() }` rethrows `CancellationException` and ignores other errors; reuse it for the poll body instead of a new try/catch, then compute backoff from a returned boolean.

Lifecycle: no `repeatOnLifecycle`/`ON_RESUME` exists in `main/java` (grep). Only lifecycle-compose import is `dashboard/overview/PushOptInCard.kt:28` `import androidx.lifecycle.compose.LocalLifecycleOwner`; copy that import. Use the RESEARCH.md snippet (lines 249-266) as the body: `LaunchedEffect(accountId, everyMs) { lifecycle.repeatOnLifecycle(STARTED) { while (true) { ...; delay(...) } } }`. Put the backoff as a pure function `nextDelayMs(ok, failures, everyMs)` so `LiveRefreshTest` needs no Compose.

### Pure ported helpers (all `data/*.kt` helpers)

**Analog:** `data/CartLimit.kt` (top-level functions, KDoc only for the why, `package com.example.stismartlib.data`):
```kotlin
fun cartLimitFor(userType: UserType, viewer: CatalogViewer?): Int? =
    if (viewer != null) viewer.bookLimit else if (userType == UserType.STUDENT) 2 else null
```
For Manila time reuse `data/LibrarySchedule.kt:11-14`:
```kotlin
val CampusZone: ZoneId = ZoneId.of("Asia/Manila")
fun campusToday(): LocalDate = LocalDate.now(CampusZone)
```
`computeLibraryClosedNow(schedule, now: Instant)` should take `now` as a parameter (testable), use `now.atZone(CampusZone)`, and return a small data class (closed, reason). Closure parsing: reuse `closureDate(raw)` (internal, line ~33). Add `startsAt`/`endsAt` to `LibraryClosureDto` and `LibraryClosure` in `data/models/LibraryModels.kt` and map in `toSchedule()` (lines 19-28). Validation helpers return null for "none", per project convention.

### DTO: `network/dto/LibraryDtos.kt` (expand `UserDashboardDto`)

**Analog:** lines 66-82, same file. All fields nullable with defaults so partial payloads parse:
```kotlin
data class UserDashboardDto(
    val occupancy: OccupancyDto? = null,
    val announcement: AnnouncementDto? = null,
)
data class OccupancyDto(val current: Int? = null, val capacity: Int? = null)
```
Add `summary`, `currentLoan`, `reservation`, `printRequest`, `latestNotification`, `recentHistory`, `recommendations`, `profile`, `clearanceSchedule` the same way. Endpoint already wired: `network/LibraryApi.kt:271 suspend fun userDashboard(): Response<ApiEnvelope<UserDashboardDto>>`. Public titles endpoint (`api/public/catalog/titles/{id}`) is a new `@GET` in the same interface; copy the neighbouring `Response<ApiEnvelope<T>>` style.

### Mapper: `data/DashboardData.kt`

**Analog:** `data/DashboardSummary.kt` (extension `fun UserDashboardDto.toSummary()`, null-safe `orEmpty`, defaults like `"Normal"`, server `"null"` string guard `takeUnless { it == "null" }`). Keep `occupancyPercent` there; the web tone bands (>=85, >=60) go next to it.

### Repository state and loader: `data/DashboardListsRepository.kt`

**Analog:** same file. Loader (lines 283-286):
```kotlin
suspend fun loadDashboardSummary() = withContext(Dispatchers.IO) {
    auth.tracked(fetch = { ApiClient.unwrap(ApiClient.api.userDashboard()).toSummary() }) { dashboardSummary = it }
}
```
New version: `auth.tracked(fetch = { ...toDashboardData() }, setError = { dashboardError = it }, fallback = "...") { dashboard = it }`. On failure `tracked` leaves `dashboard` untouched, which gives D-03/D-06 "keep last good data" for free. `clear()` (lines 476-497) must reset every new field (`dashboard = null`, `dashboardError = null`) or `LogoutClearsStateTest` fails. File is 614 lines: put new state in a new small class if it would push it past about 800.

Facade (`data/LibraryRepository.kt`): add read-only getters and one-line forwarders like
```kotlin
val dashboardSummary: DashboardSummary? get() = lists.dashboardSummary   // line 226
suspend fun loadNotifications() = lists.loadNotifications()               // line 258
```
Cover them in `LibraryRepositoryFacadeTest`.

### Screens: `dashboard/overview/DashboardOverviewScreen.kt`

Read state with `rememberLibraryRepository()` (`data/RepositoryProvider.kt`), call `LiveRefresh(accountId = repository.session.accountId, everyMs = 5_000) { repository.loadDashboard() }`. Use `ElmsSectionCard`, `ElmsBanner`, `ElmsEmptyState`, `ElmsLoadingBlock`, `StatCard`, `StatusBadge` from `components/PortalUi.kt`; tokens from `MaterialTheme.colorScheme`, never hex (known stray: `DashboardComponents.kt:388 Color(0xFF166534)`). Show server errors via `userFacingMessage` fields on the repository, never `ApiException.message`.

### Faculty nav: `dashboard/DashboardScreen.kt:757-759`

Current gating to remove:
```kotlin
if (userType == UserType.STUDENT) {
    items += DrawerItem(DashboardRoute.PrintingService.route, "Printing service", Lucide.Printer)
}
```
Replace with an unconditional add (D-11 corrected). Add a "Library schedule" item beside `FloorPlan` if the plan adopts it. `DashboardScreen.kt` is 784 lines: do not grow it beyond that; extract `drawerItems` if more is added. Test via a `FacultyParityTest` that calls `drawerItems(UserType.FACULTY)`.

### Previews: `ui/preview/ScreenPreviews.kt:207-260`

```kotlin
@Preview(name = "Dashboard · Student", showBackground = true, showSystemUi = true)
@Composable
private fun DashboardOverviewStudentPreview() {
    PreviewApp(userType = UserType.STUDENT) {
        NestedPreview { DashboardOverviewScreen(onNavigateToBookCatalog = NoOp, ...) }
    }
}
```
Faculty preview already exists at line 249 (`DashboardOverviewFacultyPreview`); update the lambda parameters when the screen signature changes, and add Dark variants via `PreviewApp(..., darkTheme = true)` (`ui/preview/PreviewScaffold.kt:47`). Seed the new `dashboard` state in `seedPreviewLibraryData` (same scaffold file).

### Unit tests, pure helpers: `LibraryScheduleTest.kt`

Gson envelope parse plus assertions, JUnit4, no mocks:
```kotlin
private fun schedule() = Gson().fromJson<ApiEnvelope<LibraryScheduleDto>>(
    json, object : TypeToken<ApiEnvelope<LibraryScheduleDto>>() {}.type,
).data!!.toSchedule()
@Test fun weeklyHoursMapToDays() { ... assertEquals("08:00 – 17:00", ...) }
```
Use RESEARCH.md vectors for citation (`CitationTest`) and the availability message branches.

### Unit tests, fake API and account guard: `RefreshStudentDataTest.kt` plus `support/TestDoubles.kt`

Setup (lines 40-60 of the test):
```kotlin
store = FakeSessionStore(signedInSession())
ApiClient.initialize(store)
repository = LibraryRepository(store, clock = { 0L })
repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
...
@After fun tearDown() { ApiClient.apiOverride = null; ApiClient.onSessionEnded = null }
```
Stub by exact path: `ApiClient.apiOverride = routedLibraryApi { request -> if (request.url.encodedPath == "/api/v1/dashboard") ok("""{...}""") else healthy(request) }`. Failure then success: `AtomicReference(setOf(path))` toggled between runs (lines 228-235). `signedInSession()` is a Student (`TestDoubles.kt:74`); for faculty build `StoredSession(token, accountId = 2, schoolId = "TEST0002", fullName = "Test Faculty", role = "Faculty")` and add a `signedInFaculty()` helper to `TestDoubles.kt`. Late-reply guard test pattern: `LateReplyAccountGuardTest.kt` (`LibrarySession.isStillSignedInAs`) plus a `CountDownLatch` held reply then `logout` (see `RefreshStudentDataTest` imports for `CountDownLatch`, `cancelAndJoin`). `ReviewFixesTest.cancellationStillPropagates` is the model for the "poll rethrows CancellationException" test.

## Shared Patterns

### Account guard on every load
**Source:** `data/AuthSessionRepository.kt:513-540` (`tracked`). **Apply to:** dashboard poll, schedule poll, attendance pass load, notifications poll, public titles detail load.

### CancellationException rethrown
**Source:** `data/RepositoryHelpers.kt:31-39` (`reloadAfterWrite`). **Apply to:** any new poll or reload catch block.

### Error copy
`userFacingMessage(error, fallback)` from `ui/feedback/UserFacingErrors.kt`; set only through `tracked`'s `setError`.

### Clear on sign-out
`DashboardListsRepository.clear()` lines 476-497. **Apply to:** every new `mutableStateOf` (guarded by `LogoutClearsStateTest`).

### Package mapping
`auth/`, `dashboard/**`, `components/` declare `com.example.stismartlib.ui.*` packages; `data`, `network`, `session` sit under the root. Match this when adding files.

## No Analog Found

| File | Role | Data Flow | Reason |
|---|---|---|---|
| Lifecycle-gated (STARTED) repeating poll | hook | event-driven | No `repeatOnLifecycle`, `ON_RESUME` or `LifecycleEventObserver` in `main/java`. Use the RESEARCH.md snippet; only `PushOptInCard.kt:28` shows the `androidx.lifecycle.compose.LocalLifecycleOwner` import that compiles today (lifecycle-runtime-ktx 2.6.1 provides `repeatOnLifecycle`). |

## Metadata

**Analog search scope:** `app/src/main/java/{data,network,dashboard,components,ui/preview}`, `app/src/test/java/com/example/stismartlib` and `support/`
**Files scanned:** about 14 read or excerpted, graphify query used first
**Pattern extraction date:** 2026-12-10
