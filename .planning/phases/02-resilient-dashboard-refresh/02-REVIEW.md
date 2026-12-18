---
phase: 02-resilient-dashboard-refresh
reviewed: 2026-11-14T00:00:00Z
depth: standard
files_reviewed: 12
files_reviewed_list:
  - app/src/main/java/data/LibraryRepository.kt
  - app/src/main/java/network/ApiClient.kt
  - app/src/main/java/dashboard/account/FinesScreen.kt
  - app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt
  - app/src/main/java/dashboard/notifications/NotificationsScreen.kt
  - app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt
  - app/src/main/java/dashboard/printing/PrintingHistoryScreen.kt
  - app/src/main/java/dashboard/reserve/ReserveBookScreen.kt
  - app/src/test/java/com/example/stismartlib/RefreshStudentDataTest.kt
  - app/src/test/java/com/example/stismartlib/SessionEndMappingTest.kt
  - app/src/test/java/com/example/stismartlib/support/TestDoubles.kt
  - docs/wiki/authentication-and-session.md
findings:
  critical: 0
  warning: 4
  info: 5
  total: 9
  necessity: 1
status: issues_found
---

# Phase 02: Code Review Report

**Reviewed:** 2026-11-14
**Depth:** standard
**Files Reviewed:** 12
**Status:** issues_found

## Summary

Reviewed the diff `ca04b8e..HEAD` for the parallel refresh, `tracked()`, `sessionWriteLock`, the `requestCarriesCurrentToken` change, the per-list error fields, the six screen edits and the new tests.

The core design holds up. `failureOf` and `tracked` both rethrow `CancellationException`. The account check and the write happen under one lock, and `onServerSessionEnded` and `logout` take the same lock. The new error fields are all cleared in `clearLocalData`, and `assertNothingLeftBehind` covers that for the logout and session-end paths. I found no data-loss or security defect that I could prove, so there are no Critical findings.

The weaknesses are these:
- The overview pull now hides partial failures.
- `isLoading` is a shared boolean with several writers.
- Per-list errors are not reset when a retry starts.
- The tests never exercise the "different account signed in" branch of the guard.

No `<structural_findings>` block was supplied.

## Warnings

### WR-01: Overview pull-to-refresh reports success when most loads fail

**File:** `app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt:107`, `app/src/main/java/data/LibraryRepository.kt:545-547`
**Issue:** `refreshStudentData()` throws only when all 11 loads fail. Before this change the overview pull threw on the first failure of history, notifications, fines, reservations, print history or books, so `onRefreshError` showed a banner.

Now, if 10 of 11 loads fail, the pull spinner ends with no message. This includes the case where only the dashboard loads succeed. The overview shows stale or empty counts built from `fines`, `borrowingHistory`, `reservations` and the other lists. The new `*Error` fields are only read by their own detail screens.

Five loads have no error state at all: books, research, schedule, dashboard summary and print receipts. Attendance pass also has none. A failure in any of them is fully silent. Before this phase a failed load aborted the refresh and set `lastError`.

**Fix:** Have the overview surface a summary when any load failed:
```kotlin
// refreshStudentData: keep the all-failed throw, and expose how many failed
var lastRefreshFailures by mutableStateOf(0); private set
...
lastRefreshFailures = failures.size
```
Then show an `ElmsBanner` on the overview such as "Some of your library data could not be refreshed" when `lastRefreshFailures > 0`. Alternatively, read the existing per-list error fields on the overview.

### WR-02: `isLoading` is a shared flag with unsynchronised writers

**File:** `app/src/main/java/data/LibraryRepository.kt:530-549`, `1222-1231`
**Issue:** `refreshStudentData` sets `isLoading = true` and then `false` in `finally`. `loadProfile` does the same, and `clearLocalData` sets it to `false`.

`DashboardScreen`'s `LaunchedEffect(accountId)` refresh and the overview pull can overlap. Each run's `finally` clears the flag while the other is still loading. After a logout and a new sign-in, the old account's refresh can finish late and clear the flag under the new account's refresh. The screens compute `loading = repository.isLoading && list.isEmpty()`. The result is that the loading block disappears early and the empty state ("No fines", and so on) shows while a load is still running.

This was a latent race before. The parallel refresh and the new pull path make overlap more likely. The `finally` is also not guarded by the account check that `tracked` uses.

**Fix:** Replace the boolean with a counter, or guard by account:
```kotlin
private val activeLoads = java.util.concurrent.atomic.AtomicInteger()
// start: activeLoads.incrementAndGet(); isLoading = true
// finally: if (activeLoads.decrementAndGet() == 0) isLoading = false
```
`clearLocalData` should reset the counter.

### WR-03: Per-list errors are not reset when a retry starts

**File:** `app/src/main/java/data/LibraryRepository.kt:567-587`; screens `FinesScreen.kt:53`, `BorrowingHistoryScreen.kt:67`, `NotificationsScreen.kt:63`, `ReserveBookScreen.kt:62`, `PrintingHistoryScreen.kt:55`
**Issue:** The old `refreshStudentData` did `lastError = null` at the start. The new code clears a list's error only after that list's load succeeds, inside `tracked`. During a retry, `isLoading` is true, the list is empty and the previous `*Error` is still set. The screens therefore render `ElmsLoadingBlock` and the old red error banner together.

A user who pulls to retry sees the old failure text until the retry finishes. A retry that never completes, such as a hung request, keeps the stale text.

**Fix:** Clear the error when the load starts, not only when it succeeds:
```kotlin
// at the top of tracked(), after reading accountId:
synchronized(sessionWriteLock) { if (session.isStillSignedInAs(accountId)) setError(null) }
```

### WR-04: The tests never reach the "another account signed in" branch of the guard

**File:** `app/src/test/java/com/example/stismartlib/RefreshStudentDataTest.kt:42-53, 316-378`
**Issue:** The review focus is "never leaking across accounts". `signIn()` always creates `accountId = 1`. The late-reply tests (`lateRepliesAfterLogoutWriteNothing`, `logoutMidRefreshIsNeverReportedAsASessionEnd`) only cover logout, which fails the `isAuthenticated` half of `isStillSignedInAs`.

Nothing covers `accountId == startedForAccountId` being false. Suppose a stale reply for account 1 arrives after account 2 has signed in. A regression that dropped the `accountId` comparison from `tracked` would pass the whole suite.

**Fix:** Add a test that holds the reply with the gate, then does `repository.logout()`. After that it sets `repository.session = LibrarySession(isAuthenticated = true, accountId = 2, ...)`, releases the gate, and asserts every list and every `*Error` is empty or null for account 2.

## Info

### IN-01: `failureOf` duplicates `orNullOnFailure`, and `CancellationException` is fully qualified three times

**File:** `app/src/main/java/data/LibraryRepository.kt:557-563, 572-573, 1170`
**Issue:** `failureOf` is the same try/catch shape as `orNullOnFailure` in `data/CartSync.kt`, except that it returns the exception. `kotlinx.coroutines.CancellationException` is spelled out inline instead of imported.

**Fix:** Import `kotlinx.coroutines.CancellationException`. Optionally, build a `Result`-returning variant next to `orNullOnFailure` and use it from both sites.

### IN-02: The error that `refreshStudentData` throws depends on list order, not on the cause

**File:** `app/src/main/java/data/LibraryRepository.kt:547`
**Issue:** `failures.first()` is the first failure in `loads` order, so it is usually `loadBooks`.

If the session ended mid-refresh, only the load whose reply ended the session carries the session-end code. Every later load goes out token-less and now maps to `REQUEST_FAILED` under the new rule. The overview can therefore show "The request could not be completed." while the app is navigating to sign-in. This is cosmetic, because `AppNavGraph` returns to login anyway.

**Fix:** Prefer a failure whose code is in `SessionEndingCodes`, and otherwise take the first.

### IN-03: The session-end lock covers `logout` and server ends, but not the idle path, and the ApiClient check-then-clear is not atomic

**File:** `app/src/main/java/data/LibraryRepository.kt:421-424`, `app/src/main/java/network/ApiClient.kt:113-120`
**Issue:** `endIdleSession()` calls `endLocalSession()` and then sets `sessionEndReason = SESSION_IDLE_CODE` outside `sessionWriteLock`. A concurrent server end on an IO thread can have its reason overwritten.

In `endSessionIfNeeded`, `requestCarriesCurrentToken` and `sessionStore.clear()` are two separate steps outside the lock. If a logout followed by a new sign-in landed between them, the old reply's `clear()` would wipe the new account's token. The window is very small, because sign-in needs a code step. The new wiki sentence ("Sign-out and a server session end run under one lock") is true for those two paths only.

**Fix:** Wrap `endIdleSession` in the same lock. For ApiClient, either let `onServerSessionEnded` do the token clear under the lock, or re-check the token inside it. Narrow the wiki sentence if the code is left as is.

### IN-04: Test seam in production code, and wall-clock-based tests

**File:** `app/src/main/java/network/ApiClient.kt:23-27`, `app/src/test/java/com/example/stismartlib/RefreshStudentDataTest.kt:262-279, 335-354`
**Issue:** `apiOverride` is an `@Volatile internal var` in the production singleton, and every `ApiClient.api` read goes through it. That is acceptable for this codebase, but it is global mutable state and tests must reset it in `@After`. This is already done.

`startupLoadsRunInParallel` relies on `Thread.sleep(200)` plus `maxInFlight >= 3`, which depends on the OkHttp dispatcher's 5-per-host limit and thread timing. `sessionEndingReplyMidRefreshLeavesNothingBehind` relies on `Thread.sleep(300)` to order replies. Both are likely stable but are timing-based and could flake on a loaded CI machine.

**Fix:** Use latches, as the other tests already do. For the parallelism test, hold the first N requests on a `CountDownLatch` until N are in flight.

### IN-05: Pull on the Overview now also resets the research catalog, and `loadFines` continues after a dropped write

**File:** `app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt:107`, `app/src/main/java/data/LibraryRepository.kt:681-691, 861-872`
**Issue:** `refreshStudentData` calls `loadResearch()` with no query. A user who searched the research catalog and then pulls on the Overview gets `research` and `researchCursor` replaced with page 1 of the unfiltered list. The books pull did this before this phase, but research is new.

Separately, `loadFines` calls `loadFineReceipts()` after `tracked` even when `tracked` dropped the write because the session ended. That sends one more, token-less, request.

**Category:** necessity
**Fix:** Skip research and books in the overview pull, or reload them only if their cursors are at page 1 with no query. In `loadFines`, return early if `!session.isAuthenticated` before the receipts load.

---

_Reviewed: 2026-11-14_
_Reviewer: Claude (gsd-code-reviewer)_
_Depth: standard_
