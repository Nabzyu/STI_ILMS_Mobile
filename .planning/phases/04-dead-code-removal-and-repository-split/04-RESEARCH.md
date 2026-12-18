# Phase 4: Dead Code Removal and Repository Split - Research

**Researched:** 2026-11-15
**Domain:** Android (Kotlin 2.0.21, Jetpack Compose snapshot state, Gradle/AGP 9.0.1) refactor: dead-code removal plus a state-owning repository split behind a facade
**Confidence:** HIGH (all findings come from files read or commands run this session; the few `[ASSUMED]` items are listed in the Assumptions Log)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
- **D-01:** Each feature repository owns its own state (`mutableStateOf` / `mutableStateListOf` fields) and its own suspend functions. `LibraryRepository` becomes a thin facade that forwards properties and calls, so screens and `rememberLibraryRepository()` keep compiling unchanged. Keeping the state in the facade is rejected because the facade would stay large. **Reversibility:** costly. Undoing it means moving the state back across every feature file.
- **D-02:** Use the five groups the roadmap names: auth/session, catalog, dashboard lists, printing, profile. Cart, reservations, fines, clearance and notifications go into "catalog" or "dashboard lists", whichever fits best (planner decides). Do not split finer than five.
- **D-03:** Sign-out and server-ended sessions clear every feature through one facade call that resets each feature repository. The existing logout and account-guard safety-net tests (`LogoutClearsStateTest`, `LateReplyAccountGuardTest`, `SignOutRevokeTest`, `RefreshStudentDataTest`, `SessionRoutingTest`) must still pass unchanged, or with only import or constructor changes.
- **D-04:** Delete `dashboard/staff/StaffHomeScreen.kt`, `Screen.StaffHome`, its `composable` in `NavGraph.kt`, its preview in `ui/preview/ScreenPreviews.kt`, and the staff branches in `LoginScreen.goToWorkspace()` and `MainActivity` start-route selection.
- **D-05:** Remove `UserType.ADMIN` and `isStaff`. Keep the role-name check (Admin, Librarian, System Administrator, Staff, Library Staff → staff account) as a function such as `isStaffAccountRole`, so sign-in still throws `STAFF_ACCOUNT_NOT_SUPPORTED` with the existing "use the website" copy. Update `UserTypeTest` to match.
- **D-06:** If a saved session at launch belongs to a staff role, clear it and open the sign-in screen with the same "use the website" message. Never route it to a dashboard. Staff support can come back later from the `archive/librarian-sign-in` and `archive/desk-staff-support` branches.
- **D-07:** Keep the current package layout. Delete the empty directories `app/src/main/java/{books,model,profile,repository,utils}`. Do not move code under `com.example.stismartlib`; that would touch almost every file and help no student.
- **D-08:** One model home per layer: `network/dto/` for server (wire) shapes and `data/models/` for app (domain) models. Move domain types declared elsewhere (for example inside `LibraryRepository.kt` or the feature helper files) into `data/models/` when the split touches them. New feature repositories go in `data/` next to the existing helpers.
- **D-09:** Keep "My QR attendance" (`dashboard/qr/AttendanceScreen.kt`) working exactly as it is. It shows the student's pass and uses no camera. Delete `dashboard/qr/QrLoginScreen.kt` and its preview.
- **D-10:** Rename the route `DashboardRoute.QrLogin` (`"qr_login"`) to `DashboardRoute.Attendance` (`"attendance"`), and update every caller in `DashboardScreen.kt` and `DashboardOverviewScreen.kt` (`onNavigateToQrLogin`).
- **D-11:** Remove the five CameraX/ML Kit `implementation(...)` lines from `app/build.gradle.kts`, their entries in `gradle/libs.versions.toml`, and the three camera lines in `AndroidManifest.xml` (`CAMERA` permission, `android.hardware.camera` required, `camera.autofocus`). Check that the merged manifest of the release build declares no camera permission or feature. No library may still pull them in transitively. **Reversibility:** reversible. Removing `required="true"` widens Play eligibility, and adding the camera back would be a new feature.

### Claude's Discretion
- How to order the work and commits (for example dead-code removal first, so the split has less code to move, then one feature repository per plan or task).
- The exact names of the feature repositories and how the facade builds them, as long as `LibraryRepository(sessionStore)` construction in `STIOrmocLibraryApp` and `PreviewScaffold` keeps working.
- How to verify: the unit suite stays green throughout, the merged-manifest check, and an emulator smoke test (sign in, catalog, cart, history, print request, sign out) per success criterion 4.

### Deferred Ideas (OUT OF SCOPE)
- Moving all packages under `com.example.stismartlib`: rejected for this milestone (D-07).
- Reviving staff/librarian support on mobile: parked on the `archive/*` branches.
- Replacing the repository-as-state-holder with ViewModels: out of scope per REQUIREMENTS.md.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| CLN-01 | `LibraryRepository` split into feature repositories (auth/session, catalog, dashboard lists, printing, profile) behind the existing facade, no screen behaviour change | Full member inventory and group assignment (section "LibraryRepository Inventory"), coupling map, facade forwarding pattern, reflection-guard test rewrite, sequencing |
| CLN-02 | CameraX, ML Kit, `QrLoginScreen`, `CAMERA` permission and required-camera feature removed | Dead-code inventory with exact lines; baseline merged-manifest evidence; verification commands (aapt2 badging, merged manifest grep, camera-less emulator flags) |
| CLN-03 | Stub staff home and staff-only paths removed; staff still get the "use the website" message | Staff call-site inventory; the `fromServerRole` trap after `ADMIN` is removed; D-06 gap (no message today on saved staff session) |
| CLN-04 | Empty packages deleted, one model home per layer | Empty-dir list (untracked by git), domain types outside `data/models/` with importer counts |
</phase_requirements>

## Summary

The phase is a mechanical refactor with three genuinely risky edges. (1) `LogoutClearsStateTest` is a reflection guard that scans `LibraryRepository::class.java.declaredFields` for Compose state fields; once state moves into feature repositories the facade has none, so the guard silently passes or fails by name. D-03 says "unchanged or only import/constructor changes", which cannot literally hold for this one test: its field-discovery helper must be re-pointed at the feature classes (assertions and the `>= 30` floor stay). Do this first, against the monolith, so the suite is green at every step. (2) Removing `UserType.ADMIN` makes `UserType.fromServerRole("Admin")` fall into the `else -> STUDENT` branch, so `isStaffAccountRole` must become a pure role-name check (today it calls `fromServerRole(role).isStaff`). (3) D-06 is not met by current code: `restoreSession()` already drops a saved staff session but sets no `sessionEndReason`, so the sign-in screen shows nothing; `sessionEndedMessage` has no staff branch either.

The split is feasible with five state-owning classes plus a forwarding facade. The only truly shared machinery is `session`, `sessionWriteLock`, the `tracked(...)` account guard, and the load-epoch bookkeeping (`beginLoad`/`endLoad`/`isLoading`/`lastError`/`lastRefreshFailures`). Put all of it in the auth/session repository (it already owns `endLocalSession`, which bumps the epoch) and hand that repository to the other four; there must be exactly one lock instance. `refreshStudentData` is cross-feature orchestration and stays in the facade. All 185 existing tests pass today (36 suites, baseline measured this session), and only four test classes touch `LibraryRepository` directly.

Dead code is small and independent: one 178-line staff screen, one 111-line QR screen, five Gradle lines, three manifest lines, one route rename, five empty untracked directories. Do it first (it shrinks what the split moves), staff before camera or together, then extract repositories one per plan in dependency order.

**Primary recommendation:** Wave 0 = re-point the reflection guard at a list of owner classes and add the missing characterization tests; then dead code (staff, camera/QR); then extract auth/session, profile, printing, dashboard lists, catalog in that order, each as its own plan with the full suite green before and after.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Session state, idle timeout, sign-out reset | Data layer (auth/session repository) | Session storage (`SessionStorage`) | Owns `session`, lock, token persistence; everything else reads it |
| Account-scoped late-reply guard (`tracked`) | Data layer (auth/session repository, shared helper) | — | Must share one lock with `endLocalSession` or the Phase 1-2 race fix breaks |
| Catalog, cart, reservations | Data layer (catalog repository) | UI screens read via facade | In-memory only; no disk cache |
| History, fines, notifications, schedule, summary, pass, clearance | Data layer (dashboard-lists repository) | — | Server-driven lists, replaced wholesale |
| Print quote/submit/history | Data layer (printing repository) | — | Self-contained flags and constants |
| Profile and avatar | Data layer (profile repository) | auth repository (identity write-back) | `saveProfile` updates `session` and `SessionStorage` |
| Staff-account refusal | Data layer (auth repository) + `UserType` rule | UI copy in `ui/feedback` | Sign-in and restore both refuse staff roles |
| Camera manifest declarations | Build config (manifest + Gradle) | — | Removal only; no runtime code uses the camera |

## Standard Stack

No new libraries. This phase only removes dependencies. Verified from `app/build.gradle.kts` and `gradle/libs.versions.toml` this session.

### Core (unchanged, used by the split)
| Library | Version | Purpose |
|---------|---------|---------|
| Jetpack Compose runtime (BOM 2024.09.00) | `mutableStateOf`, `mutableStateListOf` | Snapshot state the feature repositories keep owning |
| kotlinx-coroutines-android | 1.9.0 | `withContext(Dispatchers.IO)`, `coroutineScope`/`async` in `refreshStudentData` |
| JUnit 4 | 4.13.2 | Only test framework (no MockK, Robolectric, Turbine) |

### To remove
| Item | Where | Exact text |
|------|-------|-----------|
| CameraX x4 | `app/build.gradle.kts:98-101` | `implementation(libs.androidx.camerax.core)`, `...camerax.camera2)`, `...camerax.lifecycle)`, `...camerax.view)` |
| ML Kit | `app/build.gradle.kts:102` | `implementation(libs.mlkit.barcode.scanning)` |
| Version entries | `gradle/libs.versions.toml:15-16` | `camerax = "1.4.0"`, `mlkitBarcode = "17.2.0"` |
| Library entries | `gradle/libs.versions.toml:45-49` | five lines `androidx-camerax-core`, `-camera2`, `-lifecycle`, `-view`, `mlkit-barcode-scanning` |

[VERIFIED: app/build.gradle.kts:98-102, gradle/libs.versions.toml:15-16,45-49 (read this session)]

**Installation:** none.

## Package Legitimacy Audit

No external packages are installed by this phase (it only removes five). Audit table not applicable.

**Packages removed due to [SLOP] verdict:** none
**Packages flagged as suspicious [SUS]:** none

## LibraryRepository Inventory (1,573 lines, 99 member functions, 48 state declarations)

[VERIFIED: app/src/main/java/data/LibraryRepository.kt read in full this session; `grep -c "mutableStateOf\|mutableStateListOf"` returned 48]

### Constructor and construction sites
Signature (line 88-91): `class LibraryRepository(private val sessionStore: SessionStorage, private val clock: () -> Long = { SystemClock.elapsedRealtime() })`.

| Caller | File:line | Form |
|--------|-----------|------|
| App | `com/example/stismartlib/STIOrmocLibraryApp.kt:19` | `LibraryRepository(sessionStore)`; then `ApiClient.onSessionEnded = { code -> libraryRepository.onServerSessionEnded(code) }` |
| Preview | `ui/preview/PreviewScaffold.kt:54` | `LibraryRepository(SessionStore(context.applicationContext))`, then `seedPreviewLibraryData(repo)` which calls `repo.books.add(...)`, `repo.research.add`, `repo.borrowingHistory.add`, `repo.reservations.add`, `repo.fines.add`, `repo.notifications.add`, `repo.printHistory.add`, `repo.applyPreview*`, `repo.setUserType` |
| Tests | `LogoutClearsStateTest:22`, `RefreshStudentDataTest:46`, `SessionEndMappingTest:31`, `SignOutRevokeTest:44,92` | `LibraryRepository(store, clock = { 0L })` |

Screens never construct it: 26 files call `rememberLibraryRepository()` (`data/RepositoryProvider.kt`: `staticCompositionLocalOf<LibraryRepository>` plus `ProvideLibraryRepository` which reads `(context as STIOrmocLibraryApp).libraryRepository`). Keep the two-argument constructor shape and the `clock` default. [VERIFIED: grep output, RepositoryProvider.kt read]

Extension functions on the facade type, no state, stay valid as long as the facade class exists: `LibraryRepository.copyDetails` (`data/CopyDetails.kt:12`), `LibraryRepository.floorPlanImage`, `LibraryRepository.bookLocation` (`data/FloorPlanData.kt:10,15`).

The only nested type: `enum class AddToCartResult { Success, AlreadyInCart, LimitReached }` (line 1556), referenced by `dashboard/catalog/BookDetailScreen.kt:128,130,132` as `LibraryRepository.AddToCartResult.*`. See Pitfall 7.

### Recommended group assignment (planner may adjust within D-02)

Legend: S = state, F = function. `sa` = needs the shared account guard (`session`, lock, `tracked`).

**1. AuthSessionRepository** (owns the shared machinery)
- S: `session` (public var, tests assign it), `sessionEndReason` (`private set`), `pendingResetToken`, `pendingActivationGrant` (plain `var`, `private set`, NOT Compose state), `isLoading`, `lastError`, `lastRefreshFailures`; private `sessionWriteLock`, `activeLoads`, `loadEpoch`, `activityJob`, `activityTracker`, `backgroundScope`.
- F: `setUserType`, `login`, `verifyLoginCode`, `resendLoginCode`, `requestPasswordReset`, `verifyPasswordResetCode`, `resetPassword`, `clearPendingRecovery`, `activationAvailability`, `beginActivation`, `verifyActivationCode`, `completeActivation`, `completeSignIn`, `restoreSession`, `onServerSessionEnded`, `consumeSessionEndReason`, `onUserInteraction`, `checkIdleTimeout`, `sendActivity`, `endIdleSession`, `endLocalSession`, `logout`, `revokeServerSession`.
- Shared helpers it exposes `internal` to the other four: `tracked(...)`, `beginLoad()`, `endLoad(epoch)`, `failureOf(...)`, a way to run under the lock, a setter for `lastError`, and an identity update used by `saveProfile`.

**2. CatalogRepository**
- S: `books`, `research`, `bookCategories`, `cart` (lists); `booksCursor`, `researchCursor`, `catalogViewer` (`private set`); plus `reservations`, `reservationsError` (reserve flow, recommended here).
- F: `loadBooks`(sa), `loadMoreBooks`, `loadBookCategories`, `findOrFetchBook`, `findOrFetchResearch`, `loadResearch`(sa), `loadMoreResearch`, `cartLimit`, `canAddToCart`, `isInCart`, `addToCart`, `removeFromCart`, `clearCart`, `allCartItemsAvailable`, `syncCartWithServer`, `submitBorrowCart`, `loadReservations`(sa), `reserveBook`, `cancelReservation`, `applyPreviewPaging` (books and research cursors), mappers `toBook`, `toResearch`, `toCatalogViewer`.
- Reads `session.userType` (`cartLimit`).
- Calls into lists: `submitBorrowCart` calls `loadBorrowingHistory()` (line 1237).

**3. DashboardListsRepository**
- S: `borrowingHistory`, `historyError`, `historyCursor`, `myBooks`, `myBooksError`, `inLibraryUses`, `inLibraryError`, `fines`, `finesError`, `fineReceipts`, `fineReceiptsError`, `notifications`, `notificationsError`, `librarySchedule`, `dashboardSummary`, `attendancePass`, `clearance`, `isClearanceLoading`, `clearanceError`.
- F: `loadBorrowingHistory`(sa), `loadMoreBorrowingHistory`, `cancelBorrowRequest`, `reportLostBook`, `loadMyBooks`, `loadInLibraryUses`, `loadFines`(sa, then `loadFineReceipts`), `loadFineReceiptPdf`, `loadNotifications`(sa), `markNotificationRead`, `markAllNotificationsRead`, `deleteNotification`, `clearAllNotifications`, `loadDashboardSummary`(sa), `loadLibrarySchedule`(sa), `loadAttendancePass`(sa; uses `BitmapFactory`), `loadClearance`, `applyPreviewDashboardSummary`, `applyPreviewClearance`, `applyPreviewSchedule`, `applyPreviewPaging` (history cursor), mappers `toBorrowingRecord`, `toClearanceStanding`, `toFineReceipt` (top-level `internal` at line 1563, already outside the class).
- `loadAttendancePass` reads `session.schoolId/userName/userType`.
- `reportLostBook` calls `loadBorrowingHistory` then `loadClearance` (stays inside this repo if history lives here).

**4. PrintingRepository**
- S: `printHistory`, `printHistoryError`, `printReceipts`, `printServiceAccepting`, `printUnavailableReason`, `printDocxAutoCountAvailable`, `isPrintSubmitting`, `printActionError`.
- F: `loadPrintServiceStatus`, `loadPrintHistory`(sa), `loadPrintReceipts`(sa), `loadPrintReceiptPdf`, `loadPrintInvoicePdf`, `quotePrint`, `submitPrint`, `cancelPrint`, mappers `toPrintRequest`, `toPrintReceipt`, helpers `toDocumentPart`, `toFormBody`; constant `MAX_PRINT_DOCUMENT_BYTES = 4 * 1024 * 1024`.
- No session reads outside `tracked`.

**5. ProfileRepository**
- S: `profile`, `profileAvatar`, `isProfileSaving`, `isAvatarUploading`, `profileActionError`.
- F: `loadProfile`, `loadProfileAvatar`, `refreshProfileScreen` (uses `beginLoad`/`endLoad` and `lastError`), `saveProfile` (writes `SessionStorage` and `session`), `uploadProfileAvatar`, `applyPreviewProfile` (also writes `session`), mappers `toUserProfile`, `toProfileAvatar`.

**Shared, not feature-owned (top-level `internal` in `data/`):** `downloadPdf(...)` (used by fine receipts and both print PDFs), `formatDate(...)` (used by history, reservations, fines, notifications, print, clearance mappers). `orNullOnFailure` already lives in `data/CartSync.kt:13` and is imported by tests (`RefreshStudentDataTest`, `ReviewFixesTest`); do not move it.

**Facade keeps:** constructor, `refreshStudentData` (the 11-load fan-out spans catalog, lists, printing; it uses `beginLoad`/`endLoad`/`failureOf` and writes `lastRefreshFailures` under the lock), `logout`, `onServerSessionEnded`, the forwarders, `AddToCartResult` (or see Pitfall 7).

### Public surface screens actually use (must exist on the facade)
From `grep -rhoE "\b(repository|sessionRepository|repo|libraryRepository)\.[A-Za-z]+"` over `app/src/main/java`: about 108 distinct members. Highest use: `session` (21 reads, no writes in main code), `books` (18), `research` (12), `reservations`, `notifications`, `isLoading`, `borrowingHistory` (6 each). Writes by main code: only `PreviewScaffold` list `.add(...)` calls and `repository.setUserType` (`DashboardScreen.kt:141`). Tests additionally assign `repository.session = LibrarySession(...)`, so `session` needs a public setter on the facade. [VERIFIED: grep this session]

Single-reader members worth knowing: `repository.lastError` (only `ProfileScreen.kt:120`), `repository.lastRefreshFailures` (only `DashboardOverviewScreen.kt:119`).

## Cross-Feature Couplings (why order matters)

| # | Coupling | Where | Consequence |
|---|----------|-------|-------------|
| 1 | `tracked()` reads `session.accountId`, takes `sessionWriteLock`, calls `session.isStillSignedInAs` | lines 610-633; used by 12 loaders | Every feature repo depends on auth. Extract auth first |
| 2 | `endLocalSession()` holds the lock and calls `clearLocalData()`, which resets every feature's state, bumps `loadEpoch`, zeroes `activeLoads`, `isLoading=false` | lines 438-448, 1385-1434 | Auth must reset all other features. Give auth a `clearLocalData` callback supplied by the facade (D-03: one facade call) and invoke it inside the lock |
| 3 | `refreshStudentData` fans out to 11 loads across 4 features | lines 559-583 | Orchestrator stays in facade |
| 4 | `submitBorrowCart` -> `clearCart()` + `loadBorrowingHistory()` | line 1236-1237 | catalog -> lists edge. Lists must be extracted before catalog |
| 5 | `reserveBook`/`cancelReservation` -> `loadReservations()` | 1247, 1254 | Free if reservations live in catalog |
| 6 | `reportLostBook` -> `loadBorrowingHistory` + `loadClearance` | 1038-1039 | Free if history and clearance share a repo |
| 7 | `cancelBorrowRequest` reads `historyCursor.page` | 1026 | Free if history lives with it |
| 8 | `submitPrint`/`cancelPrint` -> `loadPrintHistory()` | 1159, 1177 | Internal to printing |
| 9 | `saveProfile` writes `sessionStore.save(...)` and `session = session.copy(...)` | 1303-1320 | profile -> auth identity-update call |
| 10 | `applyPreviewProfile` writes `session` | 227-237 | same call |
| 11 | `loadAttendancePass` and `cartLimit` read `session.userType`/`schoolId`/`userName` | 239, 1221-1223 | read through auth |
| 12 | `refreshProfileScreen` uses `beginLoad`/`endLoad`/`lastError`; `markNotification*`, `cancelBorrowRequest`, `reportLostBook`, login functions write `lastError` | various | `lastError`, `beginLoad`, `endLoad` must be reachable from lists/profile/auth |
| 13 | `logout()`: holds lock, reads token, `endLocalSession()`, clears `sessionEndReason`, launches revoke | 535-540 | Must not read `session` before reset (`LogoutClearsStateTest` seeds a non-`LibrarySession` sentinel into `session$delegate`) |

**Recommended edges:** `catalog -> lists`, `{catalog, lists, printing, profile} -> auth`. No other cross-feature edges. Inject `auth` (and `lists` into catalog) through constructors; never through globals.

## Architecture Patterns

### System Architecture Diagram

```
Screens (26 composables)            MainActivity / NavGraph
   |  rememberLibraryRepository()      |  restoreSession / onUserInteraction / checkIdleTimeout / logout
   v                                    v
+-------------------- LibraryRepository (facade) ----------------------------+
|  forwarding getters/setters + one-line suspend forwards                     |
|  refreshStudentData()  (fan-out across features; uses auth load tracking)   |
|  builds the five below; passes auth a clearLocalData lambda                 |
+---+-----------+--------------+------------+-------------+-------------------+
    |           |              |            |             |
    v           v              v            v             v
 AuthSession  Catalog -----> DashboardLists Printing    Profile
 Repository   Repository     Repository     Repository  Repository
   ^  owns session, sessionWriteLock, tracked(), beginLoad/endLoad, isLoading, lastError
   |    ^---------- all four others take `auth` in the constructor -----------+
   |
   +--> SessionStorage (SessionStore | InMemory)   +--> ApiClient (apiOverride in tests)
   +--> SessionActivityTracker, backgroundScope (idle ping, device logout)

Sign-out / server-ended session:
 facade.logout()/onServerSessionEnded -> auth.endLocalSession() [holds sessionWriteLock]
   -> auth resets its own state + epoch -> invokes facade lambda -> catalog.clear(), lists.clear(),
      printing.clear(), profile.clear()   (all inside the same lock)
```

### Recommended file layout (D-07/D-08: keep layout, new files in `data/`)
```
data/
  LibraryRepository.kt            # facade (target ~400 lines of forwarders + refreshStudentData)
  AuthSessionRepository.kt
  CatalogRepository.kt
  DashboardListsRepository.kt
  PrintingRepository.kt
  ProfileRepository.kt
  Mapping.kt (or Pdf.kt)          # internal downloadPdf, formatDate
  models/LibraryModels.kt         # plus moved domain types (see CLN-04)
```
`DashboardListsRepository` will be the largest (about 450 lines); still under the 800-line ceiling. Mapping extension functions (`BorrowingItemDto.toBorrowingRecord()` and similar) can move to top-level `internal` functions to keep each repo cohesive.

### Pattern 1: Forwarding facade without copying state
```kotlin
// Facade. Getters read through to the owner, so Compose registers the read on the owner's State.
val books: SnapshotStateList<Book> get() = catalog.books
val booksCursor: PageCursor get() = catalog.booksCursor
var session: LibrarySession
    get() = auth.session
    set(value) { auth.session = value }          // tests and PreviewScaffold assign it
suspend fun loadBooks(query: String? = null, categoryId: Int? = null) = catalog.loadBooks(query, categoryId)
```
Source: Kotlin property getters and Compose snapshot state read tracking (behaviour of `mutableStateOf` reads inside a getter). [ASSUMED: general Compose semantics from training; the mechanism is standard and no source in this repo contradicts it. A `LibraryRepositoryFacadeTest` or an emulator smoke check proves it.]

### Pattern 2: Reset through one facade call (D-03)
```kotlin
class LibraryRepository(sessionStore: SessionStorage, clock: () -> Long = { SystemClock.elapsedRealtime() }) {
    internal val auth = AuthSessionRepository(sessionStore, clock) { clearFeatureData() }
    internal val lists = DashboardListsRepository(auth)
    internal val catalog = CatalogRepository(auth, lists)
    internal val printing = PrintingRepository(auth)
    internal val profile = ProfileRepository(auth, sessionStore)
    private fun clearFeatureData() { catalog.clear(); lists.clear(); printing.clear(); profile.clear() }
}
```
The lambda is invoked by `auth.endLocalSession()` inside `synchronized(sessionWriteLock)`, preserving today's behaviour. `internal` lets the reflection test reach the owners without changing production visibility.

### Pattern 3: Per-feature `clear()` is a 1:1 move of that feature's lines out of `clearLocalData()`
Move the exact assignments (for example `books.clear()`, `booksCursor = PageCursor()`, `printServiceAccepting = true`), do not rewrite them. Auth keeps the four lines that touch the lock (`loadEpoch++`, `activeLoads = 0`, `isLoading = false`) plus `lastRefreshFailures = 0`, `lastError = null`, and `clearPendingRecovery()`.

### Anti-Patterns to Avoid
- **One lock per repository:** breaks the late-reply guarantee (Phase 1 WR-01 and Phase 2 epoch tests). One `sessionWriteLock` instance, owned by auth.
- **Caching a value in the facade at construction** (`val cart = catalog.cart` is fine for lists, `val booksCursor = catalog.booksCursor` is a frozen snapshot). Always `get()`.
- **"Fixing" guard gaps while moving code.** `loadMyBooks`, `loadInLibraryUses`, `loadClearance`, `loadProfile`, `refreshProfileScreen` and the notification mutators do not use `tracked` today. Moving them verbatim keeps behaviour; adding the guard is a behaviour change outside this phase. Record as a follow-up, not in these plans.
- **Facade holding logic** other than `refreshStudentData` and the reset lambda.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Finding leftover camera declarations | A grep of source only | `aapt2 dump badging` on the built APK plus a grep of the merged manifest | Transitive libraries added `MetadataHolderService`, ML Kit discovery services and a Play Services version tag the source never mentions |
| Account-scoped write-back | New per-repo guards | Existing `tracked(...)` moved verbatim into auth | It is the Phase 1-2 race fix and is covered by `RefreshStudentDataTest` |
| Reset coverage proof | A hand-maintained list of fields | The reflection guard, scanning every feature class | A new field not cleared fails by name |
| Stub server for new tests | MockWebServer or MockK | `routedLibraryApi` / `stubLibraryApi` + `FakeSessionStore` in `support/TestDoubles.kt` | Already the project's seam; no new test dependency |

**Key insight:** every behaviour worth protecting is already pinned by tests that drive the public facade API. The split is safe if those stay green and the one reflection test is made to follow the state.

## Common Pitfalls

### Pitfall 1: The reflection guard stops guarding
**What goes wrong:** `LogoutClearsStateTest` reads `LibraryRepository::class.java.declaredFields` (line 24-31). After D-01 the facade declares no `MutableState`/`SnapshotStateList` fields. `logoutResetsEveryStateFieldAndList` then passes vacuously; `guardFindsTheRepositoryState` fails (`names.size >= 30`, and named fields `"cart", "books", "notifications", "reservations", "isLoading$delegate", "catalogViewer$delegate"`). `setPlain/getPlain` use `LibraryRepository::class.java.getDeclaredField("pendingResetToken")`, which moves to auth.
**Why it happens:** the test inspects declaring classes, not behaviour.
**How to avoid:** change only the discovery helpers: scan a list of owner objects (`listOf(repo.auth, repo.catalog, repo.lists, repo.printing, repo.profile)`), keep every assertion, keep the `>= 30` floor (measured baseline: 48 state declarations), keep the six named fields (now found across classes), and read plain fields from `AuthSessionRepository`. Do this as a Wave 0 plan against the monolith (list = `[repo]`), then add each owner as it is created. This is a larger edit than "import or constructor changes"; flag to the user that D-03's wording is stretched for exactly this file.
**Warning signs:** the test count for state fields drops; `uncleared` is empty while a feature class was never scanned.

### Pitfall 2: `session$delegate` sentinel
`logoutResetsEveryStateFieldAndList` seeds a plain `Any()` into `session$delegate` and calls `logout()`. This only works because `logout()`/`endLocalSession()` never read `session` before replacing it. In `AuthSessionRepository` keep that property: do not add a `session.isAuthenticated` read ahead of reset in `logout()`. (`onServerSessionEnded` reads it first, which is why that test excludes the field.)

### Pitfall 3: `fromServerRole("Admin")` returns STUDENT after `ADMIN` is removed
Today `UserType.fromServerRole` maps "Admin", "Librarian", "System Administrator" to `ADMIN` and `isStaffAccountRole = fromServerRole(role).isStaff || isDeskStaffRole(role)`. [VERIFIED: auth/UserType.kt:1-40 read this session; line 17 `normalized.equals("System Administrator", ignoreCase = true) -> ADMIN`, line 39 `fun isStaffAccountRole(role: String?): Boolean = fromServerRole(role).isStaff || isDeskStaffRole(role)`]. After removal the `else -> STUDENT` branch swallows them. Rewrite `isStaffAccountRole` as a direct case-insensitive match on the five names (`Admin`, `Librarian`, `System Administrator`, `Staff`, `Library Staff`, trimmed). Every call that reaches `fromServerRole` must be preceded by that check; today both `completeSignIn` (line 357) and `restoreSession` (line 499) do. `applyPreviewProfile` (227) and `SessionStorage.userType()` (`SessionStore.kt:26`, used only in tests) do not, and are harmless.

### Pitfall 4: D-06 is not satisfied by existing behaviour
`restoreSession()` line 499-502: `if (UserType.isStaffAccountRole(role)) { endLocalSession(); return@withContext false }` clears the session but sets no `sessionEndReason`, and `sessionEndedMessage` (`ui/feedback/UserFacingErrors.kt:75-86`) has no staff branch (`else -> "Please sign in again to continue."`). Required change: set `sessionEndReason = "STAFF_ACCOUNT_NOT_SUPPORTED"` in that branch and add a `"STAFF_ACCOUNT_NOT_SUPPORTED"` arm to `sessionEndedMessage` returning the existing copy: `"Librarian and library staff accounts can't use the app yet. Please use the library website."` (the text is duplicated today at `LibraryRepository.kt:452-453` and `UserFacingErrors.kt:28-29`; make one constant). `LoginScreen` already shows `consumeSessionEndReason()?.let { notice = sessionEndedMessage(it) }` (line 85). Note `endLocalSession()` does not reset `sessionEndReason`, so the order is safe.
Also add `STAFF_ACCOUNT_NOT_SUPPORTED` to nothing in `SessionEndingCodes` (it is a client-side reason like `SESSION_IDLE_CODE`, not a server code).

### Pitfall 5: Compose snapshot state behind forwarders
**Do:** forward via explicit `get()`. Lists keep one identity (`val books get() = catalog.books`).
**Don't:** `val x by catalog::x` (works but creates `x$delegate` fields of a property-reference type that the reflection guard and future readers will misread); do not copy `var` states into facade fields.
`private set` on feature-repo state means the facade cannot write it: use `internal set` or `internal fun applyPreview*` on the owner, since `PreviewScaffold` seeds through `applyPreviewDashboardSummary/Clearance/Paging/Schedule/Profile` and `setUserType`.
`LibraryRepository` is delivered through `staticCompositionLocalOf`, so its identity never changes and screens recompose only via the underlying `State` reads. [ASSUMED: Compose behaviour, see Assumptions Log A1]

### Pitfall 6: Concurrency semantics must survive verbatim
`RefreshStudentDataTest` (527 lines) pins: parallel loads, partial failure, 404 not counted in `lastRefreshFailures`, `isLoading` shared across overlapping refreshes, a sign-out starting a new epoch so an old refresh's `endLoad` is a no-op, late replies not written for another account. Move `tracked`, `beginLoad`, `endLoad`, `failureOf` without edits; keep `synchronized(sessionWriteLock)` blocks identical; keep `lastRefreshFailures` written under the lock in `refreshStudentData`.

### Pitfall 7: `LibraryRepository.AddToCartResult` is referenced by a screen
`BookDetailScreen.kt:128,130,132` use `LibraryRepository.AddToCartResult.*`. Kotlin 2.0 has no nested typealias, so moving the enum to `data/models/` (D-08) forces a 3-line plus 1-import change in that screen. Options: (a) keep the enum nested in the facade and have `CatalogRepository` return a model type it cannot reference (bad: catalog would depend on the facade); (b) move to `data/models/AddToCartResult` and edit `BookDetailScreen` (recommended, compile-checked, mechanical). Flag the single screen edit as the only sanctioned exception to "screens unchanged".

### Pitfall 8: `D-08` model moves change package names and imports
Pure domain types outside `data/models/`: `MyBook` (`data/MyBooks.kt:6`), `DashboardSummary` and `LibraryAnnouncement` (`data/DashboardSummary.kt:7,13`), `LibrarySchedule`, `DayHours`, `LibraryClosure` (`data/LibrarySchedule.kt:11,18,24`). Flow/helper types (`LoginChallenge`, `LoginStep`, `LoginOutcome`, `PasswordResetChallenge`, `ActivationAvailability` in `data/LoginFlow.kt`; `PageCursor` in `Paging.kt`; `StoredSession` in `session/`) are not domain models; recommend leaving them. Importer counts (files importing from package `data`): MyBook 2, DashboardSummary 3, LibraryAnnouncement 3, LibrarySchedule 3, DayHours 2, LibraryClosure 1. Moving the file to `data/models/` requires changing the package line and each import (Kotlin convention here: package mirrors directory). Small and compiler-checked, but do it in the same plan that extracts the owning repository. Also note `LibrarySession` (in `data/models/`) imports `ui.auth.UserType`: a data-to-ui dependency that predates this phase; leave it (D-07).

### Pitfall 9: Empty directories are untracked
`git ls-files app/src/main/java` lists only auth, com, components, dashboard, data, navigation, network, session, ui; the five empty directories are not in git. Deleting them yields no diff, so the verification is a filesystem check, not a commit. `app/src/androidTest/java/com/example/stismartlib` is also empty (not named in CLN-04, whose scope is main); recommend leaving it because instrumented tests are planned elsewhere, or delete it in the same step if the user prefers; record the decision. [VERIFIED: `find app/src -type d -empty` output this session: `app/src/androidTest/java/com/example/stismartlib`, `app/src/main/java/books`, `model`, `profile`, `repository`, `utils`]

### Pitfall 10: Merged manifest carries camera entries from libraries, not only from the app manifest
Baseline release merged manifest has, besides the three app lines, `androidx.camera.core.impl.MetadataHolderService` with `androidx.camera.camera2.Camera2Config$DefaultProvider`, ML Kit `MlKitComponentDiscoveryService`, and `BarcodeRegistrar`. [VERIFIED: grep of `app/build/intermediates/merged_manifests/release/processReleaseManifest/AndroidManifest.xml` and the manifest-merger blame file this session]. The success check must scan for `camera`, `mlkit`, `play-services`, `vision`, `barcode`, not just `CAMERA`.

### Pitfall 11: Release signing of the verification artifact
`app-release-unsigned.apk` is enough for `aapt2 dump badging`; it is not installable. For the emulator install check use a debug build (`installDebug`). The camera declarations are identical in both because they come from the main manifest and libraries.

## Dead-Code Inventory

### CLN-03 staff (verified call sites; `grep -rn "isStaff|UserType.ADMIN|ADMIN|StaffHome|staff_home|isStaffAccountRole|isDeskStaffRole|STAFF_ACCOUNT"`)

| Item | Location | Action |
|------|----------|--------|
| `StaffHomeScreen` (178 lines, one private helper `UpcomingToolRow`) | `dashboard/staff/StaffHomeScreen.kt` | Delete file and the now-empty `dashboard/staff/` directory |
| `Screen.StaffHome` | `navigation/Screen.kt:10` `object StaffHome : Screen("staff_home")` | Delete |
| NavGraph composable and import | `navigation/NavGraph.kt:16` import, `:49-59` `composable(Screen.StaffHome.route) {...}` | Delete |
| Login branch | `auth/LoginScreen.kt:101-105` `if (repository.session.userType.isStaff) { Screen.StaffHome.route } else { Screen.Dashboard.create(...) }` | Collapse to `Screen.Dashboard.create(repository.session.userType)` |
| Start destination branch | `MainActivity.kt:49` `restored && repository.session.userType.isStaff -> Screen.StaffHome.route` | Delete the arm |
| Preview | `ui/preview/ScreenPreviews.kt:40` import, `:160-166` `StaffHomeScreenPreview` using `UserType.ADMIN` | Delete |
| `UserType.ADMIN`, `isStaff` | `auth/UserType.kt:7,9` and `fromServerRole` arms at 15-17 | Delete; rewrite `isStaffAccountRole` (Pitfall 3) |
| Repo uses | `LibraryRepository.kt:357,359,452-453,499` | Keep behaviour; single constant for the copy |
| Copy | `ui/feedback/UserFacingErrors.kt:28-29` | Keep; add `sessionEndedMessage` arm (Pitfall 4) |
| Tests | `SessionRoutingTest.kt:13` `assertTrue(shouldReturnToSignIn(false, Screen.StaffHome.route))`; `UserTypeTest.kt:12-15,41-42` (ADMIN, `isStaff`) | Remove the StaffHome line (the Dashboard assertion on line 12 already covers it); rewrite `UserTypeTest` (keep `isStaffAccountRole` and desk-staff assertions) |
| Tests that must NOT change | `SessionErrorsTest.kt:76` list contains `"STAFF_ACCOUNT_NOT_SUPPORTED"`; `LoginRulesTest` mentions `ADMIN-PORTAL-001` (a school-ID string, unrelated) | none |

No test currently exercises the staff refusal in `completeSignIn` or `restoreSession` (grep found no `isStaffAccountRole` outside `UserTypeTest`). Success criterion 2 therefore has no automated coverage; add it (Validation Architecture, Wave 0).

### CLN-02 camera/QR

| Item | Location | Action |
|------|----------|--------|
| Manifest | `app/src/main/AndroidManifest.xml:6-8` verbatim: `<uses-permission android:name="android.permission.CAMERA" />`, `<uses-feature android:name="android.hardware.camera" android:required="true" />`, `<uses-feature android:name="android.hardware.camera.autofocus" android:required="false" />` | Delete the three lines (keep `INTERNET`) |
| Gradle | `app/build.gradle.kts:98-102`, `gradle/libs.versions.toml:15-16,45-49` | Delete (exact lines above) |
| Screen | `dashboard/qr/QrLoginScreen.kt` (111 lines, fun `QrLoginScreen(onBack, isAuthFlow)`) | Delete. No production caller (only the preview) |
| Preview | `ui/preview/ScreenPreviews.kt:35` import, `:421-428` `QrLoginScreenPreview` | Delete. Also remove `onNavigateToQrLogin = NoOp` at lines 196, 216, 236 (renamed per D-10) |
| Route | `dashboard/DashboardRoute.kt:18` `object QrLogin : DashboardRoute("qr_login")` | Rename to `object Attendance : DashboardRoute("attendance")` |
| Callers | `DashboardScreen.kt:273` (stacksOverTabs set), `:308` (drawer "My QR" row `openStackedRoute`), `:597-598` (`onNavigateToQrLogin = { navigate(...) }`), `:673-675` (`composable(DashboardRoute.QrLogin.route) { AttendanceScreen() }`) | Rename reference; rename lambda parameter |
| Overview | `dashboard/overview/DashboardOverviewScreen.kt:73` param `onNavigateToQrLogin: () -> Unit`, `:393` `onClick = onNavigateToQrLogin` | Rename to `onNavigateToAttendance` and update the three preview call sites |
| Proguard | `app/proguard-rules.pro` | No camera/ML Kit rules found (grep clean); release `isMinifyEnabled = false` |
| `AttendanceScreen` | `dashboard/qr/AttendanceScreen.kt` (205 lines, `fun AttendanceScreen()`), imports only Compose and Lucide | Keep untouched (D-09) |
| Camera-named things that are NOT dead | `Lucide.Camera` icon (`ProfileScreen.kt:245`), `Lucide.ScanBarcode`, `previewBarcode`, `CopyDetailsSection` | Keep; they are icons/data, not the camera API |

No saved-state or deep link refers to `qr_login` (no occurrences in tests or manifest). Doc mentions to update afterwards: `docs/wiki/known-gaps.md:23,32`, `docs/wiki/screens.md:50`, `docs/wiki/build-and-testing.md:37`, plus `architecture.md`, `authentication-and-session.md`, `startup-and-navigation.md` for staff. `graphify-out/` is git-ignored; run `graphify update .` after code changes per project CLAUDE.md.

### CLN-04 packages and model homes
- Delete (untracked, local only): `app/src/main/java/{books,model,profile,repository,utils}` and the emptied `dashboard/staff/`.
- Domain types to relocate: see Pitfall 8. Nested enum: Pitfall 7.
- `network/dto/` holds only wire DTOs. [VERIFIED: grep of data classes outside `network/dto` and `data/models` found no DTOs in `data/` other than the helper functions that take them as parameters]

## Runtime State Inventory

Not a rename/migration phase in the data sense, but two runtime-state items matter.

| Category | Items Found | Action Required |
|----------|-------------|------------------|
| Stored data | `SessionStore` (encrypted prefs `smartlib_session`) may hold a saved staff-role session from an earlier app version | Code path (D-06): `restoreSession` clears it and sets the staff reason. No migration |
| Live service config | None. Backend contract unchanged | None |
| OS-registered state | None | None |
| Secrets/env vars | None. No keystore or credentials touched | None |
| Build artifacts | `app/build/` contains camera-laden merged manifests and APKs (release unsigned 35,920,542 bytes at baseline) | Rebuild; compare after. `build/` is git-ignored |

## Code Examples

### Release merged-manifest check (CLN-02 success criterion 1)
```bash
./gradlew :app:assembleRelease :app:processReleaseManifest --console=plain
# Merged manifest (library entries included):
grep -inE "camera|mlkit|barcode|vision|play-services" \
  app/build/intermediates/merged_manifests/release/processReleaseManifest/AndroidManifest.xml \
  && echo "FAIL: camera/mlkit still present" || echo "PASS"
# Packaged APK view (permissions and features the Play Store/installer sees):
"$LOCALAPPDATA/Android/Sdk/build-tools/36.0.0/aapt2.exe" dump badging \
  app/build/outputs/apk/release/app-release-unsigned.apk | grep -iE "camera|uses-feature"
```
Baseline output before the change (this session) from `aapt2 dump badging`: `uses-permission: name='android.permission.CAMERA'`, `uses-feature: name='android.hardware.camera'`, `uses-feature-not-required: name='android.hardware.camera.autofocus'`. After the change the grep must print nothing (`uses-feature: name='android.hardware.faketouch'` is implied and fine). [VERIFIED: command output this session]

### Dependency absence (D-11 "no transitive pull-in")
```bash
./gradlew :app:dependencies --configuration releaseRuntimeClasspath --console=plain \
  | grep -iE "androidx.camera|mlkit|play-services-mlkit|vision" && echo FAIL || echo PASS
```
Baseline lists `androidx.camera:camera-core:1.4.0`, `camera-camera2`, `camera-lifecycle`, `camera-view`, `camera-video` (transitive), proving the check is meaningful. [VERIFIED: command output this session]

### Camera-less emulator (install and run)
```powershell
$emu = "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe"
Start-Process $emu -ArgumentList "-avd","Pixel_5","-camera-back","none","-camera-front","none","-no-snapshot-load"
```
`-camera-back none` is documented by the emulator's own help (`-help-camera-back`: "none -> camera emulation will be disabled"). Neither existing AVD is camera-less: `Pixel_5` has `hw.camera.back=virtualscene`, `hw.camera.front=emulated`; `Sti_Api26` has `hw.camera.back = emulated`, `hw.camera.front = none`. [VERIFIED: ~/.android/avd/*.avd/config.ini and `emulator -help-camera-back` this session]. Without the flags the success criterion is untested. For API 26 use `Sti_Api26` with `-camera-back none` (CLN-02 also confirms the minSdk 26 floor).
Expected: the pre-change debug APK fails to install on such an emulator with a missing-feature error; the post-change APK installs and launches. [ASSUMED: PackageManager enforces `uses-feature required="true"` at install; confirm by running the pre-change APK once and pasting the failure, which is a cheap baseline.]

### Reflection-guard change (Wave 0, minimal)
```kotlin
// LogoutClearsStateTest: owners instead of LibraryRepository::class.java
private fun owners(repo: LibraryRepository): List<Any> = listOf(repo)  // monolith; later: repo.auth, repo.catalog, ...
private fun stateFields(repo: LibraryRepository): List<Pair<Any, Field>> =
    owners(repo).flatMap { o -> o.javaClass.declaredFields
        .filter { MutableState::class.java.isAssignableFrom(it.type) || SnapshotStateList::class.java.isAssignableFrom(it.type) }
        .onEach { it.isAccessible = true }.map { o to it } }
```
All assertion bodies stay as they are (field `get(owner)` instead of `get(repo)`).

## State of the Art

Not applicable beyond the project's own decisions: ViewModels are deliberately out of scope; the repository-as-state-holder stays.

**Deprecated/outdated inside the repo:** `.planning/codebase/TESTING.md` says "LibraryRepository has no unit tests" and "26 test files total"; both are stale (four test classes drive it, 36 suites exist). Do not rely on that file.

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Forwarding getters on the facade keep Compose recomposition correct because the read happens on the owner's `State` | Pitfall 5, Pattern 1 | Stale UI after the split. Mitigated by the emulator smoke test and one targeted facade test (assert a read inside `Snapshot.takeSnapshot` observes the owner's write) |
| A2 | Android `PackageManager` rejects install of a `uses-feature required="true"` APK on a device lacking the feature | Code Examples | Baseline step would not fail; the post-change install still proves nothing about the removal, so rely on aapt2 plus manifest grep as the primary evidence |
| A3 | Recommended group assignment (reservations in catalog; history, my books, in-library, fines, receipts, notifications, schedule, summary, pass, clearance in lists) is the lowest-coupling fit | Inventory | Planner reassigns; couplings table shows the only cross edge moves, not disappears |
| A4 | Leaving `LoginChallenge`/`PageCursor`/`StoredSession` out of the D-08 move is acceptable ("flow/helper types are not domain models") | Pitfall 8 | User may want them in `data/models/`; adds ~10 import edits |
| A5 | Leaving the empty `androidTest` directory is acceptable | Pitfall 9 | Trivial: one `rmdir` |

## Open Questions (RESOLVED)

1. **D-03 "unchanged" vs the reflection test.** `LogoutClearsStateTest` needs its field-discovery helper rewritten (not just imports). What we know: assertions and thresholds can stay identical. Unclear: whether Ethan treats this as within D-03. Recommendation: do it, state it in the plan, keep every assertion and threshold. RESOLVED by the D-03 amendment (a) of 2026-11-15 (CONTEXT.md): only the field-discovery helpers change; every assertion, the six named fields and the `>= 30` floor stay (plan 04-01 Task 3).
2. **`AddToCartResult` placement** (Pitfall 7): one screen edit or a facade-nested enum. Recommendation: move to `data/models/` and edit `BookDetailScreen`. RESOLVED by D-08 (clarified 2026-11-15) and the SC3 acknowledgement: the enum moves to `data/models/`, and the three qualifiers in `BookDetailScreen.kt` change (plan 04-04 Task 1).
3. **Does lists or catalog own borrowing history?** Recommendation in Couplings: lists, with `catalog -> lists` edge only for `submitBorrowCart`. RESOLVED by D-02: borrowing history belongs to dashboard lists, and catalog reaches it only through the `catalog -> lists` edge in `submitBorrowCart` (plans 04-08 and 04-09).
4. **Untested guard gaps** (`loadMyBooks`, `loadProfile`, notification mutators lack `tracked`) are real but out of scope. Recommend logging as a backlog item, not fixing here. RESOLVED: deferred to the backlog; this phase moves those loaders verbatim and adds no guard (extraction rules in plan 04-07).

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| Gradle wrapper | all builds/tests | yes | 9.1.0 (`./gradlew :app:testDebugUnitTest` returned BUILD SUCCESSFUL in 25s, up-to-date) | none needed |
| aapt2 | manifest/APK check | yes | 2.20-13193326 at `$LOCALAPPDATA/Android/Sdk/build-tools/36.0.0/aapt2.exe` | merged-manifest grep |
| adb | emulator smoke | yes | `$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe`, daemon started, no device attached now | none |
| Emulator | criteria 1 and 4 | yes | AVDs `Pixel_5` (Android 16) and `Sti_Api26` (API 26); neither camera-less by default (use `-camera-back none -camera-front none`) | create a third AVD with `hw.camera.* = none` |
| Test account | criterion 4 sign-in | assumed (per `docs/wiki/build-and-testing.md`, dedicated test account only) | — | cannot sign in without it; the sign-in flow needs the emailed code, so criterion 4 is a human-run checkpoint |

**Missing dependencies with no fallback:** none for automated checks. Criterion 4 (sign-in through the emailed code) cannot be automated; mark it a `checkpoint:human-verify` at phase end, consistent with `workflow.human_verify_mode: "end-of-phase"`.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4.13.2, plain `runBlocking`; no MockK/Robolectric/MockWebServer |
| Config file | none (`testInstrumentationRunner` only); release unit tests enabled in `app/build.gradle.kts` `beforeVariants` |
| Quick run command | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.<Class>"` |
| Full suite command | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest` |
| Baseline (measured this session) | 36 suites, 185 tests, 0 failures, 0 errors, 0 skipped (`app/build/test-results/testDebugUnitTest/*.xml`) |

[VERIFIED: ran `./gradlew :app:testDebugUnitTest --console=plain` this session, BUILD SUCCESSFUL; summed XML results]

### Safety-net classes and how they touch the repository
| Class | Touches `LibraryRepository` | Members used | Split impact |
|-------|----------------------------|--------------|--------------|
| `LogoutClearsStateTest` (135 lines) | yes, reflection over `declaredFields` + `getDeclaredField("pendingResetToken"/"pendingActivationGrant")` | `logout`, `onServerSessionEnded`, `session` (set), `sessionEndReason` | **Must be edited** (Pitfall 1) |
| `RefreshStudentDataTest` (527) | yes, public API | `refreshStudentData`, `loadFines`, `logout`, `session`, `isLoading`, all list and error fields, `lastRefreshFailures`, `sessionEndReason`, `onServerSessionEnded`, cursors, `catalogViewer`, `attendancePass`, `dashboardSummary`, `librarySchedule` | Compiles unchanged against the facade |
| `SessionEndMappingTest` (213) | yes | `session` (set), `onServerSessionEnded`, `sessionEndReason` | unchanged |
| `SignOutRevokeTest` (152) | yes | `logout`, `session` (set), `sessionEndReason`, `onServerSessionEnded` | unchanged; revoke runs on `backgroundScope` (moves to auth, `logout()` must still return the `Job?`) |
| `LateReplyAccountGuardTest`, `SessionRoutingTest` | no (`LibrarySession`, `shouldReturnToSignIn`) | — | `SessionRoutingTest` loses one `Screen.StaffHome` line |
| `UserTypeTest` | no | `UserType` | rewrite for D-05 |
| ~30 other suites | pure helpers and DTO parsing | — | unaffected; `PrefsSessionStorageTest`/`SessionStoreFallbackTest` call `UserType.fromServerRole(null/"Student")` only |

### Phase Requirements -> Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| CLN-01 | Reset reaches every feature's state | unit (reflection) | `... --tests "*LogoutClearsStateTest"` | yes, edit (Wave 0) |
| CLN-01 | Startup refresh, partial failure, epoch/late-reply guards | unit | `... --tests "*RefreshStudentDataTest"` | yes |
| CLN-01 | Sign-out revoke; session-end mapping | unit | `... --tests "*SignOutRevokeTest" "*SessionEndMappingTest"` | yes |
| CLN-01 | Facade forwards state (snapshot read observes owner write; setter on `session`) | unit | `... --tests "*LibraryRepositoryFacadeTest"` | no, Wave 0 |
| CLN-01 | Cart rules and `submitBorrowCart` (limit, already-in-cart, clears cart, reloads history) | unit (routed stub) | `... --tests "*CartFlowTest"` | no, Wave 0 |
| CLN-01 | `saveProfile` writes `session` and `SessionStorage` | unit (routed stub) | `... --tests "*ProfileSaveTest"` | no, Wave 0 |
| CLN-01 | Print guards: >4 MB rejected, copies outside 1..50 rejected, not-accepting service refuses submit, `isPrintSubmitting` reset | unit | `... --tests "*PrintingGuardsTest"` | no, Wave 0 |
| CLN-03 | Staff role at sign-in throws `STAFF_ACCOUNT_NOT_SUPPORTED`, store cleared, not signed in | unit (routed stub on `/api/v1/auth/login`) | `... --tests "*StaffAccountTest"` | no, Wave 0 |
| CLN-03 | Saved staff session at launch: `restoreSession()` false, store cleared, `sessionEndReason == "STAFF_ACCOUNT_NOT_SUPPORTED"`, `sessionEndedMessage` returns the staff copy | unit (stub `/api/v1/auth/me`) | same class | no, Wave 0 |
| CLN-03 | `isStaffAccountRole` for the five names, `fromServerRole` yields STUDENT/FACULTY only | unit | `... --tests "*UserTypeTest"` | yes, rewrite |
| CLN-03 | No staff route remains | static | `git grep -nE "StaffHome|staff_home|isStaff|UserType\.ADMIN" -- app/src` returns nothing | n/a |
| CLN-02 | No camera/ML Kit anywhere in the release manifest/APK/classpath | static build | commands in Code Examples | n/a |
| CLN-02 | Route renamed, no `QrLogin` left | static + compile | `git grep -nE "QrLogin|qr_login|onNavigateToQrLogin" -- app/src` empty; `./gradlew :app:compileDebugKotlin` | n/a |
| CLN-02 | App installs and runs on a camera-less emulator | manual/emulator | `adb install` on emulator with `-camera-back none -camera-front none`, launch, no crash | n/a (human checkpoint) |
| CLN-04 | No empty directories under `app/src/main` | static | `find app/src/main -type d -empty` prints nothing | n/a |
| CLN-04 | Domain types live in `data/models/` | static | `git grep -nE "^data class (MyBook|DashboardSummary|LibraryAnnouncement|LibrarySchedule|DayHours|LibraryClosure)" -- app/src/main/java/data` shows only `data/models/` paths | n/a |
| SC-4 | Sign in, catalog, cart, history, print request, sign out unchanged | manual/emulator | per `android-visual-verification` skill, test account only | n/a (human checkpoint) |

Staff and restore tests are cheap with existing seams: `routedLibraryApi` answers per exact `request.url.encodedPath` (`/api/v1/auth/login`, `/api/v1/auth/me`), `FakeSessionStore`, `ApiClient.apiOverride`. A staff login payload shape is in `LoginFlowTest.staffLoginReturnsTokenDirectly` (token plus `user` with `role`). Use synthetic identities only.

### Sampling Rate
- **Per task commit:** the quick command for the touched class plus `*LogoutClearsStateTest`.
- **Per plan / wave merge:** `./gradlew :app:testDebugUnitTest` (expect at least 185 tests plus new ones; the count may fall only by deliberately removed staff assertions).
- **Phase gate:** `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleRelease`, manifest greps, empty-dir check, then the emulator smoke test, then `graphify update .`.

### Wave 0 Gaps
- [ ] Re-point `LogoutClearsStateTest` helpers at an owner list (green against the monolith first).
- [ ] `StaffAccountTest` (sign-in refusal, restore drop plus reason plus message) written before the staff removal so it fails first for the reason message (RED), then passes.
- [ ] `LibraryRepositoryFacadeTest`, `CartFlowTest`, `ProfileSaveTest`, `PrintingGuardsTest` as characterization tests on the monolith, so they prove the split changed nothing.
- [ ] No framework install needed.

## Security Domain

`security_enforcement` is not set to false in `.planning/config.json`, so this section applies. Scope is small: no new endpoints, no new storage.

### Applicable ASVS Categories
| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | yes (staff refusal, sign-in unchanged) | Existing `completeSignIn` check; keep it |
| V3 Session Management | yes (reset on sign-out, idle, server end) | One lock, `endLocalSession` clears every feature, reflection guard, `sessionEndReason` plumbing |
| V4 Access Control | yes (staff blocked from app) | Role-name check stays; do not let `fromServerRole` default staff to STUDENT (Pitfall 3) |
| V5 Input Validation | unchanged | Print guards move verbatim (4 MB, 1..50 copies) |
| V6 Cryptography | no change | `SessionStore` untouched |
| V14 Config | yes | Removing `CAMERA` permission shrinks attack surface; merged-manifest check |

### Known Threat Patterns
| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Another account's data left in memory after sign-out (the split adds new places state can hide) | Information disclosure | Reflection guard across all owner classes; one facade reset call; per-feature `clear()` moved 1:1 |
| Late reply from a previous account written into the next session | Tampering | `tracked(...)` and epoch logic moved verbatim with a single shared lock |
| Staff or admin role silently treated as student after `ADMIN` removal | Elevation of privilege | Direct role-name check, `StaffAccountTest` |
| Saved staff session routed to a dashboard | Elevation of privilege | `restoreSession` drop path kept and tested |
| Pending reset token / activation grant surviving sign-out | Information disclosure | `clearPendingRecovery()` stays in `endLocalSession`; `LogoutClearsStateTest.sessionEndClearsPendingRecoverySecrets` must read the field from the auth class |
| Secrets in docs/logs during emulator smoke | Information disclosure | Synthetic or dedicated test account only; no tokens, IDs, names or emails recorded (project and global rules) |

## Recommended Sequencing and Reversibility

| Step | Scope | Reversible? | Gate |
|------|-------|-------------|------|
| 0 (Wave 0) | Rewrite reflection helpers; add characterization tests (staff, facade, cart, profile, printing) against the unchanged monolith | yes | all green, count recorded |
| 1 | Staff removal (CLN-03) incl. D-06 message and `UserType` rewrite; `StaffAccountTest` goes green | yes (git revert) | full suite |
| 2 | Camera/QR removal (CLN-02): manifest, Gradle, toml, `QrLoginScreen`, preview, route rename | yes | compile + manifest/dependency greps + release assemble |
| 3 | `AuthSessionRepository` extraction; facade built; reflection owner list gains auth | costly | full suite, esp. `RefreshStudentDataTest`, `SignOutRevokeTest`, `LogoutClearsStateTest` |
| 4 | `ProfileRepository` (smallest, validates the identity-update seam) | costly | suite |
| 5 | `PrintingRepository` (self-contained) | costly | suite |
| 6 | `DashboardListsRepository` (largest) incl. model moves for MyBook, DashboardSummary, LibrarySchedule | costly | suite |
| 7 | `CatalogRepository` (needs lists), `AddToCartResult` move and one-screen edit | costly | suite |
| 8 | Delete empty dirs, final greps, docs touch-ups, `graphify update .`, emulator smoke (human checkpoint) | yes | all gates |

Steps 1 and 2 touch `ScreenPreviews.kt` and `DashboardScreen.kt`; run them serially or merge them into one plan to avoid edit conflicts. Steps 3-7 each rewrite `LibraryRepository.kt`; never run two in parallel. Keep one commit per step so a bad extraction is a single `git revert`. D-01 is the only costly decision; the order above keeps every intermediate commit compiling and green, which bounds the cost of stopping partway (a half-split repository still behaves identically because the facade forwards).

## Project Constraints (from CLAUDE.md)

- Backend is the production API only; contracts cannot change.
- Keep the `LibraryRepository` facade so screens do not all change; minSdk 26 stays; session restore re-tested on API 26+.
- No secrets in git; no student personal data in logs, docs or the vault.
- Each change keeps the existing unit tests green; new logic gets a test in the same change.
- Conventions: package names mirror directories except `ui.` nesting; DTOs end `Dto`; domain models in `data/models/LibraryModels.kt`; versions only via `gradle/libs.versions.toml`; `CancellationException` must be rethrown (`ReviewFixesTest.cancellationStillPropagates`); no new `!!`; comment only the why; no `TODO`.
- Run `graphify query` before searching code; run `graphify update .` after modifying code.
- Work goes through GSD commands (this phase's plans), conventional-commit style messages (`refactor:`, `chore:`, `fix:`).
- Global rules: files under 800 lines, functions under 50 lines, immutability preference (state fields here are Compose state by design), 80% coverage target (the repository's own coverage is the safety-net suites plus Wave 0).
- Project skills relevant at execution: `android-visual-verification` (emulator smoke), `sti-design-system` (no UI change expected), `android-skills:r8-analyzer` is not needed (minify is off).

## Sources

### Primary (HIGH confidence)
- Repository files read this session: `LibraryRepository.kt` (all 1,573 lines), `UserType.kt`, `LibraryModels.kt` (lines 200-300), `LoginFlow.kt`, `UserFacingErrors.kt`, `SessionErrors.kt`, `NavGraph.kt`, `Screen.kt`, `MainActivity.kt`, `LoginScreen.kt` (60-135), `DashboardRoute.kt`, `DashboardScreen.kt` (255-320, 585-700), `AndroidManifest.xml`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `RepositoryProvider.kt`, `STIOrmocLibraryApp.kt`, `PreviewScaffold.kt`, tests `LogoutClearsStateTest`, `LateReplyAccountGuardTest`, `SessionRoutingTest`, `UserTypeTest`, `SignOutRevokeTest`, `SessionEndMappingTest`, `RefreshStudentDataTest` (1-100), `support/TestDoubles.kt`.
- Commands run this session: `./gradlew :app:testDebugUnitTest` (BUILD SUCCESSFUL, 185 tests), `./gradlew :app:dependencies --configuration releaseRuntimeClasspath`, `aapt2 dump badging` on the release APK, `emulator -help-camera-back`, `find app/src -type d -empty`, `git ls-files`, greps listed inline.
- `.planning/phases/04-.../04-CONTEXT.md`, `.planning/REQUIREMENTS.md`, `.planning/STATE.md`, `.planning/codebase/CONCERNS.md`, Phase 1-3 `*-VALIDATION.md` (commands that already work).

### Secondary (MEDIUM confidence)
- Compose snapshot-state read semantics (general framework behaviour), see A1.

### Tertiary (LOW confidence)
- PackageManager enforcing required `uses-feature` at install, see A2.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH, only removals, lines read.
- Architecture (grouping, couplings): HIGH for couplings (read in code), MEDIUM for the group boundaries (planner discretion, A3).
- Pitfalls: HIGH for 1-4, 6-10 (read from source and tests); MEDIUM for 5 and 11 (framework semantics).
- Validation: HIGH, commands executed.

**Research date:** 2026-11-15
**Valid until:** 2026-12-15, or until `LibraryRepository.kt` or the test suites change on this branch (re-run the member inventory if Phase 5 work lands first).
