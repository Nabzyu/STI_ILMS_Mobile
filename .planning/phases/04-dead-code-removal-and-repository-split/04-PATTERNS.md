# Phase 4: Dead Code Removal and Repository Split - Pattern Map

**Mapped:** 2026-11-15
**Files analyzed:** 22 (5 new, 17 modified/deleted)
**Analogs found:** 22 / 22 (all tracked in git; verified with `git ls-files`)

This is a refactor phase. The "analog" for each new feature repository is the code being moved out of `app/src/main/java/data/LibraryRepository.kt` (move verbatim, do not rewrite), plus existing pure-logic helper files in `data/`.

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match |
|---|---|---|---|---|
| `app/src/main/java/data/AuthSessionRepository.kt` (new) | repository/state-holder | request-response + event-driven (idle ping) | `data/LibraryRepository.kt` lines 103, 438-448, 559-635, 1385+ | exact (moved code) |
| `app/src/main/java/data/CatalogRepository.kt` (new) | repository | CRUD + paging | `data/LibraryRepository.kt` (books/research/cart/reservations) + `data/Paging.kt`, `CartSync.kt`, `CartLimit.kt` | exact |
| `app/src/main/java/data/DashboardListsRepository.kt` (new) | repository | CRUD, wholesale list replace | `data/LibraryRepository.kt` (history/fines/notifications/...) + `MyBooks.kt`, `DashboardSummary.kt`, `ClearanceSchedule.kt` | exact |
| `app/src/main/java/data/PrintingRepository.kt` (new) | repository | request-response, file I/O (PDF) | `data/LibraryRepository.kt` (print* members) | exact |
| `app/src/main/java/data/ProfileRepository.kt` (new) | repository | CRUD, file upload | `data/LibraryRepository.kt` (profile*, `saveProfile`) | exact |
| `app/src/main/java/data/LibraryRepository.kt` (modify to facade) | facade | forwarding | Pattern 2 in RESEARCH.md; extension-function files `data/CopyDetails.kt`, `FloorPlanData.kt` | role-match |
| `app/src/main/java/data/Mapping.kt` or `Pdf.kt` (new, `downloadPdf`, `formatDate`) | utility | transform | top-level `internal fun toFineReceipt` in `LibraryRepository.kt` (~line 1563); `data/CartSync.kt` | role-match |
| `app/src/main/java/data/models/*` (move `MyBook`, `DashboardSummary`, `LibraryAnnouncement`, `LibrarySchedule`, `DayHours`, `LibraryClosure`, `AddToCartResult`) | model | n/a | `data/models/LibraryModels.kt` | exact |
| `app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt` (modify) | test | reflection guard | itself (lines 15-40) | exact |
| `.../SessionRoutingTest.kt`, `UserTypeTest.kt` (modify) | test | n/a | themselves | exact |
| new staff-refusal and facade tests | test | request-response | `RefreshStudentDataTest` + `support/TestDoubles.kt` (`FakeSessionStore`, `routedLibraryApi`) | role-match |
| `auth/UserType.kt` (modify) | model/utility | transform | itself | exact |
| `auth/LoginScreen.kt`, `MainActivity.kt`, `navigation/NavGraph.kt`, `Screen.kt`, `ui/preview/ScreenPreviews.kt` (modify) | UI/nav | n/a | deletions per RESEARCH Dead-Code Inventory | exact |
| `ui/feedback/UserFacingErrors.kt` (modify: staff arm in `sessionEndedMessage`) | utility | transform | existing `sessionEndedMessage` arms (lines 75-86) | exact |
| `dashboard/DashboardRoute.kt`, `DashboardScreen.kt`, `overview/DashboardOverviewScreen.kt` (rename QrLogin to Attendance) | route/UI | n/a | in-place rename | exact |
| `dashboard/catalog/BookDetailScreen.kt` (3 refs + import for `AddToCartResult`) | UI | n/a | in-place | exact |
| `AndroidManifest.xml`, `app/build.gradle.kts`, `gradle/libs.versions.toml` (remove camera/ML Kit) | config | n/a | lines listed in RESEARCH | exact |
| Delete: `dashboard/staff/StaffHomeScreen.kt`, `dashboard/qr/QrLoginScreen.kt`, empty dirs | n/a | n/a | n/a | n/a |

## Pattern Assignments

### `AuthSessionRepository.kt` (owns shared machinery)

**Analog:** `app/src/main/java/data/LibraryRepository.kt`. Move these verbatim; keep the single lock.

**Shared machinery to copy (lines 586-635, `private` becomes `internal`):**
```kotlin
private fun beginLoad(): Int = synchronized(sessionWriteLock) {
    activeLoads++
    isLoading = true
    loadEpoch
}
private fun endLoad(epoch: Int) = synchronized(sessionWriteLock) {
    if (epoch == loadEpoch && --activeLoads == 0) isLoading = false
}
private suspend fun failureOf(load: suspend () -> Unit): Exception? = try {
    load(); null
} catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
  catch (error: Exception) { error }

private suspend fun <T> tracked(fetch: suspend () -> T, setError: (String?) -> Unit = {},
    fallback: String = "", apply: (T) -> Unit) {
    val accountId = session.accountId
    synchronized(sessionWriteLock) { if (session.isStillSignedInAs(accountId)) setError(null) }
    val value = try { fetch() } catch (error: Exception) {
        if (error is kotlinx.coroutines.CancellationException) throw error
        synchronized(sessionWriteLock) {
            if (session.isStillSignedInAs(accountId)) setError(userFacingMessage(error, fallback)) }
        throw error
    }
    synchronized(sessionWriteLock) {
        if (!session.isStillSignedInAs(accountId)) return
        apply(value); setError(null)
    }
}
```
`tracked` is a private generic with a non-local `return`; if it becomes `internal`, it must stay non-`inline` or keep the same semantics (the `return` is inside `synchronized`, a lambda-inlined block, so this works as written).

**Reset pattern (lines 438-448):** keep the lock and add one facade-supplied lambda:
```kotlin
private fun endLocalSession() {
    synchronized(sessionWriteLock) {
        activityJob?.cancel(); activityJob = null
        activityTracker.stop()
        sessionStore.clear()
        clearLocalData()          // auth's own fields (loadEpoch++, activeLoads=0, isLoading=false, lastError, lastRefreshFailures) + onClearFeatures()
        clearPendingRecovery()
        session = LibrarySession()
    }
}
```
Constructor shape: `AuthSessionRepository(sessionStore, clock) { clearFeatureData() }`. Do not read `session` before reset in `logout()` (the sentinel in `LogoutClearsStateTest` depends on it).

**Staff refusal (D-05/D-06):** rewrite `UserType.isStaffAccountRole` as a direct name match (see UserType below). In `restoreSession` staff branch (about line 499-502) set `sessionEndReason = "STAFF_ACCOUNT_NOT_SUPPORTED"` after `endLocalSession()`. Make one constant for the copy (duplicated at `LibraryRepository.kt:452-453` and `UserFacingErrors.kt:28-29`).

---

### `CatalogRepository.kt`, `DashboardListsRepository.kt`, `PrintingRepository.kt`, `ProfileRepository.kt`

**Analog:** the member groups in RESEARCH "Recommended group assignment". Each is a verbatim move of fields plus functions.

**Loader pattern to keep (uses auth's `tracked`):** each `loadX` runs inside `withContext(Dispatchers.IO)` and calls `auth.tracked(fetch = ..., setError = { xError = it }, fallback = "...", apply = { ... })`. Do not add `tracked` to loaders that lack it (`loadMyBooks`, `loadInLibraryUses`, `loadClearance`, `loadProfile`, `refreshProfileScreen`, notification mutators); that is a behaviour change.

**Per-feature `clear()`:** move the exact assignment lines for that feature out of `clearLocalData()` (starts at line 1385: `cart.clear()`, `books.clear()`, `research.clear()`, `borrowingHistory.clear()`, `historyError = null`, ...). Do not rewrite them.

**Constructor wiring:** `DashboardListsRepository(auth)`, `CatalogRepository(auth, lists)` (only `submitBorrowCart` calls `lists.loadBorrowingHistory()`), `PrintingRepository(auth)`, `ProfileRepository(auth, sessionStore)` (`saveProfile` writes `sessionStore.save(...)` and an identity update on auth).

**Pure helpers to call, not copy:** `data/Paging.kt` (`PageCursor`, `fetchPages`, `newItems`), `data/CartSync.kt` (`cartAfterSync`, `orNullOnFailure` - leave where it is, tests import it), `CartLimit.kt`, `MyBooks.kt`, `DashboardSummary.kt`, `ClearanceSchedule.kt`, `LibrarySchedule.kt`.

**Error handling (project convention):** `ApiClient.unwrap(...)` for results, `throw ApiException(...)` for local failures, rethrow `CancellationException`. `private set` on state needs `internal set` or an `internal fun applyPreview*` where the facade or `PreviewScaffold` writes it.

---

### `LibraryRepository.kt` (facade)

**Keep:** the signature `class LibraryRepository(private val sessionStore: SessionStorage, private val clock: () -> Long = { SystemClock.elapsedRealtime() })`; `refreshStudentData` (line 559, fan-out across features, uses auth's `beginLoad/endLoad/failureOf`, writes `lastRefreshFailures` under the lock); extension functions in `CopyDetails.kt` and `FloorPlanData.kt` stay valid.

**Forwarding (always `get()`, never copy a state into a facade field; no `by catalog::x`):**
```kotlin
internal val auth = AuthSessionRepository(sessionStore, clock) { clearFeatureData() }
internal val lists = DashboardListsRepository(auth)
internal val catalog = CatalogRepository(auth, lists)
internal val printing = PrintingRepository(auth)
internal val profile = ProfileRepository(auth, sessionStore)

val books: SnapshotStateList<Book> get() = catalog.books
var session: LibrarySession
    get() = auth.session
    set(value) { auth.session = value }     // tests and PreviewScaffold assign it
suspend fun loadBooks(query: String? = null, categoryId: Int? = null) = catalog.loadBooks(query, categoryId)
private fun clearFeatureData() { catalog.clear(); lists.clear(); printing.clear(); profile.clear() }
```
Must still compile for `PreviewScaffold.kt:54` (`LibraryRepository(SessionStore(context.applicationContext))`, then `seedPreviewLibraryData` calling `repo.books.add`, `repo.applyPreview*`, `repo.setUserType`) and `STIOrmocLibraryApp.kt:19` (`onSessionEnded = { code -> libraryRepository.onServerSessionEnded(code) }`).

---

### `LogoutClearsStateTest.kt` (modify first, Wave 0)

**Analog:** itself, lines 15-40. Change only discovery helpers to scan an owner list, keep all assertions and the `>= 30` floor, keep the six named fields, read `pendingResetToken`/`pendingActivationGrant` from `AuthSessionRepository`.
```kotlin
private fun owners(repo: LibraryRepository): List<Any> = listOf(repo)   // later: repo.auth, repo.catalog, repo.lists, repo.printing, repo.profile
private fun stateFields(repo: LibraryRepository): List<Pair<Any, Field>> =
    owners(repo).flatMap { o -> o.javaClass.declaredFields
        .filter { MutableState::class.java.isAssignableFrom(it.type) || SnapshotStateList::class.java.isAssignableFrom(it.type) }
        .onEach { it.isAccessible = true }.map { o to it } }
```
Field `get(owner)` replaces `get(repo)` in `seed`/assertions.

---

### `auth/UserType.kt` (modify)

**Current (verified):** `ADMIN("Librarian")`, `isStaff`, `fromServerRole` arms for Admin/Librarian/System Administrator, and `isStaffAccountRole = fromServerRole(role).isStaff || isDeskStaffRole(role)`.

**Target:** delete `ADMIN`, `isStaff` and the three arms. Rewrite as a pure match (otherwise "Admin" silently falls to STUDENT):
```kotlin
fun isStaffAccountRole(role: String?): Boolean {
    val n = role?.trim().orEmpty()
    return listOf("Admin", "Librarian", "System Administrator", "Staff", "Library Staff")
        .any { n.equals(it, ignoreCase = true) }
}
```
Keep `isDeskStaffRole` only if still referenced. Update `UserTypeTest` (lines 12-15, 41-42) and delete the `Screen.StaffHome.route` line in `SessionRoutingTest.kt:13`. Add a test that `completeSignIn` and `restoreSession` refuse staff roles (no coverage today).

---

### `ui/feedback/UserFacingErrors.kt`

**Analog:** `sessionEndedMessage` (lines 75-86); add an arm `"STAFF_ACCOUNT_NOT_SUPPORTED" -> <existing copy at lines 28-29>`. `LoginScreen` already does `consumeSessionEndReason()?.let { notice = sessionEndedMessage(it) }` (line 85). Do not add the code to `SessionEndingCodes`.

---

### Staff and QR removal edits (config/UI, mechanical)

Per RESEARCH Dead-Code Inventory (line refs verified there): delete `Screen.kt:10`, `NavGraph.kt:16,49-59`, `MainActivity.kt:49` arm, `ScreenPreviews.kt:40,160-166` and `:35,421-428`; collapse `LoginScreen.kt:101-105` to `Screen.Dashboard.create(repository.session.userType)`; rename `DashboardRoute.QrLogin("qr_login")` to `Attendance("attendance")` and `onNavigateToQrLogin` to `onNavigateToAttendance` (`DashboardScreen.kt:273,308,597-598,673-675`, `DashboardOverviewScreen.kt:73,393`, previews at `ScreenPreviews.kt:196,216,236`). Leave `AttendanceScreen.kt` and `Lucide.Camera` untouched.

### Camera config removal

Delete `AndroidManifest.xml:6-8` (keep INTERNET), `app/build.gradle.kts:98-102`, `gradle/libs.versions.toml:15-16,45-49`. Verify with the grep and `aapt2 dump badging` commands in RESEARCH "Code Examples" (scan for `camera|mlkit|barcode|vision|play-services`).

---

### `AddToCartResult` move (Pitfall 7)

Current: nested `enum class AddToCartResult { Success, AlreadyInCart, LimitReached }` at `LibraryRepository.kt:1556`, referenced as `LibraryRepository.AddToCartResult.*` in `BookDetailScreen.kt:128,130,132`. Move to `data/models/` and change those 3 refs plus one import. This is the only sanctioned screen edit.

## Shared Patterns

### Single lock and account guard
**Source:** `LibraryRepository.kt:103` (`private val sessionWriteLock = Any()`), `586-635` (above). **Apply to:** every feature repo reaches them only through `auth`. Exactly one lock instance.

### Cancellation and errors
**Source:** `failureOf` and `tracked` above; `orNullOnFailure` in `data/CartSync.kt:13-21`:
```kotlin
suspend fun <T> orNullOnFailure(block: suspend () -> T): T? = try { block() }
catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
catch (_: Exception) { null }
```
Always rethrow `CancellationException` (enforced by `ReviewFixesTest`). UI text goes through `userFacingMessage(error, fallback)`.

### Test seam
**Source:** `app/src/test/java/com/example/stismartlib/support/TestDoubles.kt` (`FakeSessionStore`, `routedLibraryApi`, `stubLibraryApi`); build with `LibraryRepository(FakeSessionStore(), clock = { 0L })`. No MockK/Robolectric.

### Package naming
Package mirrors the `ui.*` mapping described in `.claude/CLAUDE.md`; new `data/` files declare `package com.example.stismartlib.data`, files moved into `data/models/` change the package line and every importer (MyBook 2, DashboardSummary 3, LibraryAnnouncement 3, LibrarySchedule 3, DayHours 2, LibraryClosure 1).

## No Analog Found

| File | Role | Reason |
|---|---|---|
| Facade test (`LibraryRepositoryFacadeTest`, snapshot read observes owner write) | test | No existing Compose snapshot-observation test; write from RESEARCH A1 mitigation using `Snapshot.takeSnapshot` |
| Staff-refusal tests for `completeSignIn`/`restoreSession` | test | No existing coverage; model on `SignOutRevokeTest` / `RefreshStudentDataTest` using `FakeSessionStore` |

## Metadata

**Analog search scope:** `app/src/main/java/{data,auth,navigation,ui/feedback}`, `app/src/test/java/com/example/stismartlib/` (via RESEARCH.md plus targeted reads of `LibraryRepository.kt` 438-449, 586-635, 1385-1392; `UserType.kt`; `LogoutClearsStateTest.kt` 15-40; `CartSync.kt`).
**Not read:** RESEARCH.md lines 455-569 (validation architecture tail); remaining line numbers are taken from RESEARCH and not re-verified.
**Pattern extraction date:** 2026-11-15
