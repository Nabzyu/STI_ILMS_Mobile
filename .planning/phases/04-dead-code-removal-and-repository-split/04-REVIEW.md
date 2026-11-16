---
phase: 04-dead-code-removal-and-repository-split
reviewed: 2026-11-17T00:00:00Z
depth: standard
files_reviewed: 49
files_reviewed_list:
  - app/build.gradle.kts
  - app/src/main/AndroidManifest.xml
  - app/src/main/java/auth/ActivateAccountScreen.kt
  - app/src/main/java/auth/LoginScreen.kt
  - app/src/main/java/com/example/stismartlib/MainActivity.kt
  - app/src/main/java/dashboard/DashboardRoute.kt
  - app/src/main/java/dashboard/DashboardScreen.kt
  - app/src/main/java/dashboard/account/ProfileScreen.kt
  - app/src/main/java/dashboard/catalog/BookDetailScreen.kt
  - app/src/main/java/dashboard/components/DashboardComponents.kt
  - app/src/main/java/dashboard/mybooks/MyBooksScreen.kt
  - app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt
  - app/src/main/java/dashboard/overview/LibraryPulseCards.kt
  - app/src/main/java/dashboard/schedule/LibraryScheduleViews.kt
  - app/src/main/java/data/AuthSessionRepository.kt
  - app/src/main/java/data/CartLimit.kt
  - app/src/main/java/data/CatalogRepository.kt
  - app/src/main/java/data/DashboardListsRepository.kt
  - app/src/main/java/data/DashboardSummary.kt
  - app/src/main/java/data/LibraryRepository.kt
  - app/src/main/java/data/LibrarySchedule.kt
  - app/src/main/java/data/LoginFlow.kt
  - app/src/main/java/data/MyBooks.kt
  - app/src/main/java/data/PrintingRepository.kt
  - app/src/main/java/data/ProfileRepository.kt
  - app/src/main/java/data/RepositoryHelpers.kt
  - app/src/main/java/data/models/LibraryModels.kt
  - app/src/main/java/data/models/UserType.kt
  - app/src/main/java/navigation/NavGraph.kt
  - app/src/main/java/navigation/Screen.kt
  - app/src/main/java/session/InMemorySessionStorage.kt
  - app/src/main/java/session/SessionStore.kt
  - app/src/main/java/ui/feedback/UserFacingErrors.kt
  - app/src/main/java/ui/preview/PreviewScaffold.kt
  - app/src/main/java/ui/preview/ScreenPreviews.kt
  - app/src/test/java/com/example/stismartlib/CartFlowTest.kt
  - app/src/test/java/com/example/stismartlib/DashboardSummaryTest.kt
  - app/src/test/java/com/example/stismartlib/LibraryRepositoryFacadeTest.kt
  - app/src/test/java/com/example/stismartlib/LoginChallengeSaverTest.kt
  - app/src/test/java/com/example/stismartlib/LoginFlowTest.kt
  - app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt
  - app/src/test/java/com/example/stismartlib/PrefsSessionStorageTest.kt
  - app/src/test/java/com/example/stismartlib/PrintingGuardsTest.kt
  - app/src/test/java/com/example/stismartlib/ProfileSaveTest.kt
  - app/src/test/java/com/example/stismartlib/SessionRoutingTest.kt
  - app/src/test/java/com/example/stismartlib/SessionStoreFallbackTest.kt
  - app/src/test/java/com/example/stismartlib/StaffAccountTest.kt
  - app/src/test/java/com/example/stismartlib/UserTypeTest.kt
  - app/src/test/java/com/example/stismartlib/WebParityGapsTest.kt
  - app/src/test/java/com/example/stismartlib/support/TestDoubles.kt
  - gradle/libs.versions.toml
findings:
  critical: 0
  warning: 4
  info: 3
  total: 7
status: issues_found
---

# Phase 4: Code Review Report

**Reviewed:** 2026-11-17
**Depth:** standard (scoped to `git diff ab04e20 593ab07`; Phase 7 commits not reviewed)
**Files Reviewed:** 49
**Status:** issues_found

## Summary

The split is a faithful move. I diffed the moved bodies against `ab04e20:LibraryRepository.kt`:

- `refreshStudentData`, `beginLoad`/`endLoad`/`failureOf`/`tracked`, `submitPrint`, `quotePrint`, the cancel/report reloads and `submitBorrowCart` are text-identical apart from receiver names.
- `clearLocalData()` is fully covered by the five `clear()` functions plus `resetSessionState()`. Every field the old reset touched is still reset (checked field by field, including `isClearanceLoading`, `isPrintSubmitting`, `printDocxAutoCountAvailable`, `lastRefreshFailures`, `lastError`, `loadEpoch`/`activeLoads`).
- There is still exactly one lock, `AuthSessionRepository.sessionWriteLock`, shared via `auth`. No feature repository invents its own.
- `CancellationException` handling in `failureOf` and `tracked` is preserved.
- Dead-code removal is clean. No remaining reference to `StaffHome`, `QrLogin`, `UserType.ADMIN`, `isStaff`, CameraX or ML Kit in `app/` at 593ab07. `UserType.entries.find` in `NavGraph` falls back to STUDENT, so an old saved `dashboard/ADMIN` route cannot crash.

I found no regression introduced by the split. The findings below are defects the split carried over verbatim, plus one defect in new Phase 4 code (staff refusal). None is a Phase 4 regression, but the first two touch the project Core Value (no cross-account leak) and the print path, so they are listed as Warnings rather than Info.

**Print submit rejection ("The request reference is invalid. Refresh and try again."): no client-side cause found.** Evidence:

1. `PrintingRepository.submitPrint` and `quotePrint` are text-identical to `ab04e20` (diffed after stripping indentation). `git diff 14fbf32 ab04e20` and `ab04e20 593ab07` both show no change to `network/`, `LibraryApi.kt`, `PrintingDtos.kt` or `dashboard/printing/` for the print path.
2. The client sends no request id or reference. The submit multipart is `document`, `number_of_copies`, `page_count`, `document_sha256`, `quoted_cost`, `print_type`, `paper_size`, `optional_notes` (`LibraryApi.kt:276-287`). `PrintQuote` carries only page count, sheets, cost, sha256 and file name.
3. The string "request reference is invalid" appears nowhere in `app/src/main`. `sanitizeUserMessage` passes it through only when it contains none of the internal markers, so the text came from the server body.
4. It also does not exist in the local server clone (`git grep` on `origin/main`, any `apps/` path). The server's own submit mismatch errors are different codes and wording: `PRINT_DOCUMENT_CHANGED`, `PRINT_PAGE_COUNT_CHANGED`, `PRINT_PRICE_CHANGED` (`printing.service.ts:55-60`). So production is likely running a newer or different build than the local `origin/main`, or a generic DB/validation error mapper (for example an invalid id or foreign-key error mapped to this text). Check the deployed server's print submit route and its error mapper first. Compare the failing request's multipart fields against a web-portal submit of the same file. The quote working while submit fails points at the insert/validation stage after the quote checks.
5. Client-side state staleness is ruled out. `LaunchedEffect(selectedBytes, copies, printType, paperSize, ...)` nulls `quote` on every input change, and the submit button is disabled while `quote == null`, so a stale quote cannot be submitted.

## Warnings

### WR-01: A reload after a successful write is reported as the write failing; for print submit this invites a duplicate request

**File:** `app/src/main/java/data/PrintingRepository.kt:157-165` (also `:175`), `app/src/main/java/data/CatalogRepository.kt:232,242,249`, `app/src/main/java/data/DashboardListsRepository.kt:332-335,344-348`
**Category:** carried over verbatim from `ab04e20` (not a split regression)
**Issue:** `submitPrint` posts the request, then calls `loadPrintHistory()` inside the same `try`. `loadPrintHistory` goes through `tracked`, which rethrows on any failure. If the server accepted the print request and the history GET then fails (flaky network, 404 on the list route, session blip), `submitPrint` sets `printActionError = "Unable to submit the print request."` and throws. `PrintingServiceScreen` (`:306-338`) clears the file, quote and notes only after a successful return, so the form stays filled and enabled. The user taps Submit again and the server, which has no idempotency key, creates a second print job to be charged at the counter. Same shape elsewhere:
- `submitBorrowCart` has already cleared the cart when the history reload throws.
- `reserveBook` and `cancelReservation` report failure after the reservation call succeeded.
- `cancelBorrowRequest` and `reportLostBook` set `lastError = "Unable to cancel/report..."` after success.
- `cancelPrint` sets a failure error after the job was cancelled.

**Fix:** Treat the follow-up reload as best-effort once the write has succeeded, but keep `CancellationException` propagating:
```kotlin
ApiClient.unwrap(ApiClient.api.submitPrintRequest(...))
try {
    loadPrintHistory()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    // The request is saved; the list's own error state already shows the reload failure.
}
```
Apply the same wrapper after the write in `submitBorrowCart`, `reserveBook`, `cancelReservation`, `cancelBorrowRequest`, `reportLostBook` and `cancelPrint`. Add a test: submit replies 200, history replies 500, and the call must not throw.

### WR-02: Several loads and actions write results with no account check and outside `sessionWriteLock`, so a late reply can leak the previous account's data

**File:** `app/src/main/java/data/ProfileRepository.kt:53-62,77-123,126-142`, `app/src/main/java/data/DashboardListsRepository.kt:91-100,172-182,352-363`, `app/src/main/java/data/CatalogRepository.kt:93-102,105-112,163-171`
**Category:** carried over verbatim; the new `LogoutClearsStateTest` only proves the reset, not the late-reply guard
**Issue:** The split documents "one session lock, tracked() guards every load", but only `tracked()` callers are guarded. The following write straight to Compose state with no `isStillSignedInAs` check:
- `loadProfile`, `loadProfileAvatar`
- `loadMyBooks`
- `loadClearance`
- `loadInLibraryUses`
- `loadBookCategories`
- `loadMoreBooks`, `loadMoreResearch`, `loadMoreBorrowingHistory`

If account A signs out while one of these is in flight, `clear()` runs, then the reply lands and repopulates the state. Profile, my-books and clearance are not part of `refreshStudentData`, so account B's next sign-in shows A's name, email, borrowed titles or clearance until B opens those screens and they reload. That breaks the project Core Value (one account's data never leaks to another). The rest of `loadClearance`, and the `isClearanceLoading` and `profileActionError` flags, have the same shape.

`saveProfile` has a worse variant. After the PATCH it calls `loadProfile()`, then `sessionStore.getSession()`. If A signed out and B signed in during that window, the stored session is B's and the code writes A's display name and school id into B's stored identity and into `auth.session` (`:113-116`). This write is also made without holding `sessionWriteLock`.

**Fix:** Route these through `auth.tracked(...)` (it already takes `fetch`, `setError`, `apply`). For `saveProfile`, capture `val accountId = auth.session.accountId` before the PATCH. After the reload, do the store and session writes inside `synchronized(auth.sessionWriteLock) { if (auth.session.isStillSignedInAs(accountId)) { ... } }`. Add tests mirroring the existing `RefreshStudentDataTest` late-reply cases for `loadProfile`, `loadMyBooks` and `loadClearance`.

### WR-03: Refusing a staff account never revokes the server session it just created

**File:** `app/src/main/java/data/AuthSessionRepository.kt:214-219` (sign-in) and `:366-371` (restore)
**Category:** new Phase 4 code path (staff refusal is now the only staff path)
**Issue:** At sign-in, `completeSignIn` throws `STAFF_ACCOUNT_NOT_SUPPORTED` after the server has already issued a token and opened the account's live device session. The restore path likewise only calls `endLocalSession()`. Neither calls `revokeServerSession`. The `logout()` KDoc in the same file explains the consequence: the server's device sign-in gate refuses the next sign-in for up to 10 minutes. The user told to "use the library website" can be blocked there with the "signed in on another device" message. `StaffAccountTest` asserts only local state (`store.getSession()` null), so it does not catch this.

**Fix:** Revoke before refusing. In `completeSignIn`, call `revokeServerSession(step.token)` before throwing. In `restoreSession`, take `stored.token` before `endLocalSession()` and revoke it the way `logout()` does:
```kotlin
if (UserType.isStaffAccountRole(step.role)) {
    sessionStore.clear()
    revokeServerSession(step.token)
    throw ApiException(STAFF_ACCOUNT_MESSAGE, "STAFF_ACCOUNT_NOT_SUPPORTED")
}
```
Extend `StaffAccountTest` to assert a `deviceLogout` request was made.

### WR-04: `PrintingRepository.submitPrint` records a user-facing error for a cancelled coroutine

**File:** `app/src/main/java/data/PrintingRepository.kt:161-164`
**Category:** carried over verbatim
**Issue:** `catch (error: Exception)` also catches `CancellationException`. It rethrows, so propagation is correct. But before rethrowing it sets `printActionError = "Unable to submit the print request."`. Leaving the screen mid-submit (the scope is cancelled) leaves a stale error that shows next time the screen opens, and the project rule ("rethrow CancellationException") is met only by accident. The same pattern in `PrintingServiceScreen:119` (quote effect) sets `quoteError` on cancellation.

**Fix:**
```kotlin
} catch (cancelled: kotlinx.coroutines.CancellationException) {
    throw cancelled
} catch (error: Exception) { ... }
```

## Info

### IN-01: `runCatching` swallows cancellation in `reportLostBook`

**File:** `app/src/main/java/data/DashboardListsRepository.kt:345`
**Issue:** `runCatching { loadClearance() }` catches `CancellationException`, against the project rule enforced by `ReviewFixesTest.cancellationStillPropagates`. `withContext` still throws on exit for a cancelled job, so the effect is small today.
**Fix:** Use `orNullOnFailure { loadClearance() }` (already rethrows cancellation in `CartSync.kt`).

### IN-02: Redundant `private set` on a private `var`

**File:** `app/src/main/java/data/AuthSessionRepository.kt:63-64`
**Issue:** `private var activityJob: Job? = null` followed by `private set` adds nothing and draws a compiler warning.
**Fix:** Delete the `private set` line.

### IN-03: Facade exposes an unguarded `session` setter

**File:** `app/src/main/java/data/LibraryRepository.kt:39-43`
**Issue:** The `session` setter forwards to `auth.session = value` without the lock or the sign-in checks. Production code never uses it (only tests do), but it is public API on the facade that every screen can reach.
**Fix:** Mark the setter `internal` (tests are in the same module) or provide a test-only seeding helper.

---

_Reviewed: 2026-11-17_
_Reviewer: Claude (gsd-code-reviewer)_
_Depth: standard_
