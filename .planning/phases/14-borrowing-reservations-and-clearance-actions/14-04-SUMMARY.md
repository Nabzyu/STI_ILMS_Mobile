---
phase: 14-borrowing-reservations-and-clearance-actions
plan: 04
subsystem: circulation-clearance
tags: [android, compose, lost-books, clearance, dialogs, optimistic-update, concurrency, testing]

# Dependency graph
requires:
  - phase: 14-borrowing-reservations-and-clearance-actions
    provides: Plan 14-02 ElmsBannerTone.Warning token in PortalUi.kt; Plan 14-03 wave serialization and shared Compose dialog patterns; Phase 11 RenewLoanDialog rememberSaveable id/title decoupling and reloadAfterWrite helper
provides:
  - Upgraded DashboardListsRepository.reportLostBook with positive-Int transactionId validation, account-guarded optimistic "Pending" row update under sessionWriteLock, and three-list reloadAfterWrite (borrowing history, clearance, My Books)
  - New ReportLostDialog.kt (ReportLostState, submitLostReport, ReportLostDialog, ReportLostDialogContent) matching ReportLostDialog.tsx verbatim with Warning banner, non-dismissible busy state, and retryable inline Error banner
  - Upgraded BorrowingHistoryScreen.kt with rememberSaveable lostTargetId/lostTargetTitle, ReportLostDialog host, "Report as lost" button copy, and ElmsBanner(Success) lost notice
  - LostBookReportContractTest.kt (6 fake-API JVM unit tests covering optimistic Pending, 3-list reloadAfterWrite, failed-reload resilience, logout-mid-POST race safety, invalid IDs, CancellationException rethrow, and 409/500 retryable dialog reducer)
affects:
  - 14-05-PLAN (ClearanceScreen "View active loans" link into BorrowingHistoryScreen and staff-confirmed Quoted/Book Price lost-book charges)
  - 14-06-PLAN (seeded Light/Dark/1.3x font scale previews and Pixel_5 emulator visual verification for BorrowingHistoryScreen and ReportLostDialog)

actuals:
  tokens: 6187
  tasks: 2
  commits: 2
plan_head_before: 326fbf3fb3208b0781fccc67f993d9faa03d2f66
plan_head_after: 67cc5b73bf0228916c13ecd02302109f222abe2d

tech-stack:
  added: []
  patterns:
    - "Optimistic list row mutation captured under synchronized(auth.sessionWriteLock) with auth.session.isStillSignedInAs(accountId), short-circuiting follow-up reloadAfterWrite calls if sign-out or account switch occurred mid-POST"
    - "ReportLostState + submitLostReport pure suspend reducer keeps ReportLostDialog open and non-dismissible while busy, surfaces sanitized userFacingMessage errors inline for retry, and always rethrows CancellationException"
    - "rememberSaveable lostTargetId and lostTargetTitle in BorrowingHistoryScreen survive configuration changes and stay decoupled from background borrowingHistory reloads"

key-files:
  created:
    - app/src/main/java/dashboard/history/ReportLostDialog.kt
    - app/src/test/java/com/example/stismartlib/LostBookReportContractTest.kt
  modified:
    - app/src/main/java/data/DashboardListsRepository.kt
    - app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt

key-decisions:
  - "Short-circuited the three post-write reloadAfterWrite calls in DashboardListsRepository.reportLostBook when isStillSignedInAs(accountId) is false after POST returns, avoiding wasted unauthenticated or cross-account GETs after a mid-flight logout"
  - "Left auth.lastError untouched on reportLostBook failure so ReportLostDialog owns its retryable inline error state cleanly (matching submitRenewal, cancelBorrowingSchedule, and cancelReservation)"

patterns-established:
  - "Student lost-book reporting strictly targets POST api/v1/clearance/lost-books/{transactionId}/report with zero staff-only ConfirmLossDialog controls or /api/v1/admin/* exposure"
  - "All write-dialog tests run against routedLibraryApi with CountDownLatch synchronization to prove logout-race and CancellationException propagation with zero production mutations"

requirements-completed: [CLR-01]

coverage:
  - id: D1
    description: "DashboardListsRepository.reportLostBook validates transactionId > 0, applies account-guarded optimistic 'Pending' under sessionWriteLock, and reloads borrowing history, clearance, and My Books via reloadAfterWrite without failing accepted reports or swallowing CancellationException"
    requirement: "CLR-01"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/LostBookReportContractTest.kt#reportLostBookSetsOptimisticPendingAndReloadsAllThreeLists"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/LostBookReportContractTest.kt#reportLostBookFailedReloadStillSucceeds"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/LostBookReportContractTest.kt#reportLostBookLateReplyAfterLogoutWritesNothing"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/LostBookReportContractTest.kt#reportLostBookRejectsInvalidIdAndRethrowsCancellation"
        status: pass
    human_judgment: false
  - id: D2
    description: "ReportLostDialog.kt implements ReportLostState, submitLostReport reducer, and non-dismissible AlertDialog matching ReportLostDialog.tsx verbatim (Warning banner, inline retryable Error banner, Keep book record / Submit lost report / Submitting…)"
    requirement: "CLR-01"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/LostBookReportContractTest.kt#reportLostDialogSuccessSetsSubmittedTrue"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/LostBookReportContractTest.kt#reportLostDialogReducerKeepsDialogOpenOnErrorAndAllowsRetry"
        status: pass
      - kind: other
        ref: "./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug --console=plain"
        status: pass
    human_judgment: true
    rationale: "Visual layout and contrast of ReportLostDialog (Warning banner + Error banner + destructive Submit lost report button) in light, dark, and 1.3x font scale require Pixel_5 emulator check (planned in Plan 14-06)"
  - id: D3
    description: "BorrowingHistoryScreen.kt hosts ReportLostDialog via rememberSaveable lostTargetId/lostTargetTitle, updates the row button to 'Report as lost' (only when Borrowed/Overdue and lostReportStatus is blank), and shows ElmsBanner(Success) '{title} was reported lost. Library staff have been notified.'"
    requirement: "CLR-01"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt#logoutResetsEveryStateFieldAndList"
        status: pass
      - kind: other
        ref: "./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug --console=plain"
        status: pass
    human_judgment: true
    rationale: "Rotation survival of rememberSaveable dialog target state and visual layout on BorrowingHistoryScreen require emulator verification (verification: backstop; planned in Plan 14-06)"

duration: 6min
completed: 2026-12-09
status: complete
---

# Phase 14 Plan 04: Student Lost-Book Reporting Parity Summary

**Student lost-book reporting on `BorrowingHistoryScreen` matching `ReportLostDialog.tsx` and `BorrowingHistory.tsx` verbatim, with a non-dismissible busy/retry dialog, account-guarded optimistic `"Pending"` state, `ElmsBanner(Success)` confirmation, and three-list `reloadAfterWrite` (borrowing history, clearance, My Books).**

## Performance

- **Duration:** 6 min
- **Started:** 2026-12-09T20:22:23Z
- **Completed:** 2026-12-09T20:28:07Z
- **Tasks:** 2
- **Files modified:** 4 (2 created, 2 modified)

## Accomplishments
- Upgraded `DashboardListsRepository.reportLostBook(transactionId)` to validate `transactionId > 0`, capture `accountId` before the `POST api/v1/clearance/lost-books/{transactionId}/report` call, apply an optimistic `lostReportStatus = "Pending"` update under `synchronized(auth.sessionWriteLock)` only when `auth.session.isStillSignedInAs(accountId)`, and refresh borrowing history, clearance, and My Books via `reloadAfterWrite` without swallowing `CancellationException`.
- Created `app/src/main/java/dashboard/history/ReportLostDialog.kt` with `ReportLostState`, pure suspend reducer `submitLostReport`, stateful `ReportLostDialog`, and stateless `ReportLostDialogContent` matching `ReportLostDialog.tsx` verbatim (`"Report this book as lost?"`, `ElmsBannerTone.Warning` notice, inline retryable `ElmsBannerTone.Error`, `"Keep book record"`, `"Submit lost report"` / `"Submitting…"`, non-dismissible while busy, destructive `MaterialTheme.colorScheme.error` confirm tint, zero raw hex colors, zero staff-only controls).
- Updated `app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt` to host `ReportLostDialog` via `rememberSaveable` `lostTargetId`/`lostTargetTitle` (decoupled from background list reloads), display the `"Report as lost"` button only when `record.canReportLost` is true, and show `ElmsBanner(Success)` `"{title} was reported lost. Library staff have been notified."` on completion.
- Created `app/src/test/java/com/example/stismartlib/LostBookReportContractTest.kt` with 6 fake-API JVM unit tests (zero production mutations); verified full debug (`489/489`) and release (`489/489`) test suites plus `:app:assembleDebug` pass cleanly and ran `graphify update .`.

## Task Commits

Each task was committed atomically:

1. **Task 1 (tracer): Report a lost book end to end from BorrowingHistoryScreen with ReportLostDialog** - `48bb741` (feat)
2. **Task 2: Pin CLR-01 edge cases, concurrency guards, retryable errors, and run full suite** - `67cc5b7` (test)

## Files Created/Modified
- `app/src/main/java/data/DashboardListsRepository.kt` - Hardened `reportLostBook(transactionId)` with positive-Int validation, account-guarded optimistic `"Pending"` row update under `sessionWriteLock`, and 3-list `reloadAfterWrite` (`loadBorrowingHistory`, `loadClearance`, `loadMyBooks`).
- `app/src/main/java/dashboard/history/ReportLostDialog.kt` - New composable dialog and pure suspend reducer (`ReportLostState`, `submitLostReport`, `ReportLostDialog`, `ReportLostDialogContent`) matching `ReportLostDialog.tsx`.
- `app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt` - Replaced old inline lost-book `AlertDialog` with `rememberSaveable` `lostTargetId`/`lostTargetTitle` hosting `ReportLostDialog`, updated row action to `"Report as lost"`, and added `ElmsBanner(Success)` lost notice.
- `app/src/test/java/com/example/stismartlib/LostBookReportContractTest.kt` - Added 6 fake-API JVM unit tests (`reportLostBookSetsOptimisticPendingAndReloadsAllThreeLists`, `reportLostDialogSuccessSetsSubmittedTrue`, `reportLostBookFailedReloadStillSucceeds`, `reportLostBookLateReplyAfterLogoutWritesNothing`, `reportLostBookRejectsInvalidIdAndRethrowsCancellation`, `reportLostDialogReducerKeepsDialogOpenOnErrorAndAllowsRetry`).

## Decisions Made
- Short-circuited the three `reloadAfterWrite` calls in `DashboardListsRepository.reportLostBook` when `auth.session.isStillSignedInAs(accountId)` returns `false` after the POST completes, so a mid-flight logout or account switch neither writes the optimistic row nor fires unnecessary follow-up GET requests.
- Stopped setting `auth.lastError` inside `reportLostBook` so `ReportLostDialog` owns its retryable inline error state cleanly, matching `submitRenewal`, `cancelBorrowingSchedule`, and `cancelReservation`.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Student lost-book reporting on `BorrowingHistoryScreen` (`CLR-01` client flow) is complete, unit-tested against `routedLibraryApi`, and ready for Plan `14-05` (`ClearanceScreen` calendar & standing parity, `"View active loans"` link, and `"Quoted"` + `"Book Price"` charge filtering) and Plan `14-06` (seeded Light/Dark/1.3x emulator visual verification).
- `CLR-01` remains unchecked in `REQUIREMENTS.md` per the Shared-ID gate until Plans `14-05` and `14-06` finish.

---
*Phase: 14-borrowing-reservations-and-clearance-actions*
*Completed: 2026-12-09*

## Self-Check: PASSED
