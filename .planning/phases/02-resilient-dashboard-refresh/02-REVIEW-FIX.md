---
phase: 02-resilient-dashboard-refresh
fixed_at: 2026-11-14T00:00:00Z
review_path: .planning/phases/02-resilient-dashboard-refresh/02-REVIEW.md
iteration: 1
findings_in_scope: 4
fixed: 3
skipped: 1
status: partial
---

# Phase 02: Code Review Fix Report

**Fixed at:** 2026-11-14
**Source review:** .planning/phases/02-resilient-dashboard-refresh/02-REVIEW.md
**Iteration:** 1

**Summary:**
- Findings in scope: 4 (WR-01 to WR-04; fix_scope critical_warning)
- Fixed: 3 (WR-01, WR-02, WR-03)
- Skipped: 1 (WR-04, already fixed before this run)

**Verification:** `./gradlew.bat :app:testDebugUnitTest` was run in the isolated review-fix worktree
(`.claude/worktrees/rf-02-*`, since removed; `local.properties` copied in), on Windows, after the last
commit. Gradle exit code 0, BUILD SUCCESSFUL, 151 tests, 0 failures, 0 errors, 0 skipped
(baseline 147 + 4 new). The three commits were then fast-forwarded onto `feat/web-parity-gaps`;
the suite was not re-run in the main checkout after the fast-forward, but the tree content is identical.

## Fixed Issues

### WR-01: Overview pull-to-refresh reports success when most loads fail

**Files modified:** `app/src/main/java/data/LibraryRepository.kt`, `app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt`, `app/src/test/java/com/example/stismartlib/RefreshStudentDataTest.kt`
**Commits:** 00ec00b, 33717b7 (follow-up)
**Applied fix:** Added `lastRefreshFailures` (private set, reset in `clearLocalData`). `refreshStudentData` stores the failure count under `sessionWriteLock`, only if the same account is still signed in, before the existing all-failed throw. The overview shows an `ElmsBanner` ("Some of your library data could not be refreshed.") when the count is above zero and no thrown-refresh error is already showing. Test: `refreshCountsFailedLoadsSoThePartialFailureIsVisible` (count rises by 2 for two failing endpoints, resets on logout). This also covers the loads with no error field of their own (books, research, schedule, summary, receipts, attendance pass). Status: fixed (the banner wording and placement are a UI judgment, so worth a glance on a device).
**Follow-up (33717b7):** the count now leaves out 404s (`(it as? ApiException)?.httpStatus != 404`). A 404 is a route the hosted API does not mount, which a retry cannot fix, so counting it would show the banner on every launch; list screens still show their own errors. Also restores the spacing on the `cart` declaration. The test now checks that 404-only failures count 0 and that two 500s count 2; it fails (1 of 151) when the count goes back to `failures.size`. Suite after the follow-up: 151 tests, 0 failures. Not yet checked on a device against production.

### WR-02: `isLoading` is a shared flag with unsynchronised writers

**Files modified:** `app/src/main/java/data/LibraryRepository.kt`, `app/src/test/java/com/example/stismartlib/RefreshStudentDataTest.kt`
**Commit:** 0efb4ec
**Applied fix:** Replaced the direct writes with `beginLoad()` / `endLoad(epoch)`. A running-loads counter and a `loadEpoch` are both guarded by `sessionWriteLock`. `isLoading` clears only when the last load of the current sign-in ends. `clearLocalData` bumps the epoch and zeroes the counter, so a refresh that outlives its sign-in cannot clear the new sign-in's flag. Used by `refreshStudentData` and `refreshProfileScreen`. Tests: `isLoadingStaysOnUntilTheLastOverlappingRefreshEnds` and `aRefreshThatOutlivesItsSignInLeavesTheNewSignInsLoadingFlagAlone`; both were confirmed to fail when `endLoad` clears unconditionally. Status: fixed: requires human verification (concurrency logic; the tests cover the two reviewed scenarios only).

### WR-03: Per-list errors are not reset when a retry starts

**Files modified:** `app/src/main/java/data/LibraryRepository.kt`, `app/src/test/java/com/example/stismartlib/RefreshStudentDataTest.kt`
**Commit:** 8e3d6a5
**Applied fix:** `tracked()` now calls `setError(null)` at its start, under the lock and only while the starting account is still signed in, as the review suggested. Test: `aRetryClearsTheListErrorBeforeItsReplyArrives` holds the retry's reply and asserts `finesError` is already null. Status: fixed.

## Skipped Issues

### WR-04: The tests never reach the "another account signed in" branch of the guard

**File:** `app/src/test/java/com/example/stismartlib/RefreshStudentDataTest.kt:42-53, 316-378`
**Reason:** already fixed before this run, in commit de80f69 (`lateRepliesAfterAccountSwitchWriteNothing`, recorded as `fixed` in 02-REVIEW-DISPOSITION.md). Not redone.
**Original issue:** Tests only covered logout, so dropping the `accountId` comparison in `tracked` would have passed the suite.

## Not in scope

IN-01 to IN-05 (including the necessity finding IN-05) are outside `critical_warning` and remain open in 02-REVIEW.md.

---

_Fixed: 2026-11-14_
_Fixer: Claude (gsd-code-fixer)_
_Iteration: 1_
