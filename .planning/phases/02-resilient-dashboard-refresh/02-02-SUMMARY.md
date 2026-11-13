---
phase: 02-resilient-dashboard-refresh
plan: 02
subsystem: data
tags: [kotlin, coroutines, compose, unit-tests]
requires:
  - phase: 02-01
    provides: "tracked(), parallel refreshStudentData, routedLibraryApi, reservationsError pattern"
provides:
  - "finesError, historyError, notificationsError, printHistoryError, each read only by its own screen"
  - "failureOf(); refreshStudentData throws the first failure only when every load failed"
  - "Overview student pull-to-refresh runs the same parallel refresh"
affects: [02-03, phase-4-repository-split]
tech-stack:
  added: []
  patterns: ["per-list String? error state fed through tracked(setError)", "screen banner = own error when list empty and no pull banner"]
key-files:
  created: []
  modified:
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/dashboard/account/FinesScreen.kt
    - app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt
    - app/src/main/java/dashboard/notifications/NotificationsScreen.kt
    - app/src/main/java/dashboard/printing/PrintingHistoryScreen.kt
    - app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt
    - app/src/test/java/com/example/stismartlib/RefreshStudentDataTest.kt
key-decisions:
  - "Total failure still throws (first failure, after all loads finish) so offline pull shows the Overview banner"
  - "loadPrintReceipts stays silent: its section has no error slot"
requirements-completed: [REL-01, REL-02, TEST-02]
status: complete
commits: 3
plan_head_before: 919fcfdba79dba5a420f7319ec1c7647b9d363c4
plan_head_after: 60c475a5c715f6ed67f72b948a60b84998be6116
actuals:
  tokens: 9000
  tasks: 3
  commits: 3
duration: 15min
completed: 2026-11-13
---

# Phase 2 Plan 02: Per-list errors and Overview refresh Summary

**Each of the five startup lists now has its own error shown only on its own screen, and the Overview pull uses the parallel refresh while still reporting a total failure (offline) as one banner.**

## Accomplishments
- Task 1: `finesError` and `historyError`; Fines and Borrowing history banners read their own field and hide while a pull banner shows. Tests: per-list isolation, two simultaneous failures, empty fines is not an error, retry clears the error.
- Task 2: `notificationsError` and `printHistoryError` with their screens. `cleanRefreshLoadsEveryList` proves every list and the pass load, no errors, books keep server order, and each of the 13 startup paths is requested exactly once.
- Task 3: `failureOf()` and the all-failed throw; Overview student pull calls `refreshStudentData()`. Tests: total failure throws after all eleven primary loads were attempted; cancelling writes no error.
- All four new fields reset in `clearLocalData()`; `LogoutClearsStateTest` still green. ProfileScreen and DashboardScreen untouched.

## Task Commits
1. `3ceec32` feat(02-02): fines and borrowing history show only their own load failure
2. `d2ff4d4` feat(02-02): notifications and printing history show only their own load failure
3. `60c475a` feat(02-02): overview pull uses the parallel refresh and throws only when every load failed

## Test result
`./gradlew :app:testDebugUnitTest`: 146 tests, 0 failures (139 before + 7 new RefreshStudentDataTest). `:app:compileDebugKotlin` succeeds. No `!!` added.

## Deviations from Plan

### Auto-fixed Issues
None of Rules 1-3.

### Plan-text adjustments
- **everyLoadFailingThrowsAfterAllFinish** asserts the five owner errors non-null, not every `listErrors()` value: `fineReceiptsError` stays null when fines fails, because the receipts load only starts after the fines load succeeds. This is existing behavior; the plan wording was inaccurate.
- The throw assertion checks the recorded primary paths, not `attendance/pass.png` or `fines/receipts` (not requested when their parent load fails).

### Process notes
- TDD: as in plan 02-01, the Task 1 and Task 2 production code was written before the first test run, so no RED run was observed for those tests. For Task 3 the cancellation guard was confirmed red against a deliberately broken catch in `tracked` (fails at the `listErrors()` assertion), then restored.
- While restoring that experiment, a `git checkout` of LibraryRepository.kt discarded the uncommitted Task 3 edit; it was restored from a copy taken beforehand and the full suite was rerun afterwards (146 pass).

## Known Stubs
None.

## Threat Flags
None beyond the plan's threat model. T-02-06 mitigated (four fields reset in clearLocalData); T-02-07 mitigated and pinned.

## Open items
- On-device check that only the failed list shows a banner is plan 02-03 Task 3.
- `graphify update .` ran after each task.

## Self-Check: PASSED
- Commits `3ceec32`, `d2ff4d4`, `60c475a` are ancestors of HEAD.
- Files modified exist; `failureOf` and the four error fields are present in LibraryRepository.kt.
