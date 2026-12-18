---
phase: 13-screen-content-and-live-status-parity
plan: 09
subsystem: fines-mapping-and-live-polling
tags: [android, compose, fines, live-refresh, gap-closure, web-parity]

requires:
  - phase: 13-02
    provides: LiveRefresh and pollForever
  - phase: 13-03
    provides: Fines row with "Payments applied" and the separate waived line
provides:
  - toFineRecord() maps paid as the server's raw payments only
  - LiveRefresh(accountId, everyMs, enabled, load) and pollForever(..., enabled) that sends nothing when disabled
  - All six LiveRefresh call sites gated on session.isAuthenticated through one parameter
affects: [phase-15-pay-on-fines]

requirements-completed: [UIX-03, VER-03]

actuals:
  tokens: 4200
  tasks: 3
  commits: 3
plan_head_before: 134917fe8dff54423a56c45e79ff62b34c019446
plan_head_after: 1e1097b9cbdd80e9cc5273950172060fcff17654

tech-stack:
  added: []
  patterns:
    - "Live polls take one shared enabled flag; call sites no longer wrap LiveRefresh in their own sign-in if"

key-files:
  created: []
  modified:
    - app/src/main/java/data/DashboardListsRepository.kt
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/data/LiveRefresh.kt
    - app/src/main/java/dashboard/notifications/NotificationsScreen.kt
    - app/src/main/java/dashboard/catalog/BookDetailScreen.kt
    - app/src/main/java/dashboard/account/FinesScreen.kt
    - app/src/main/java/dashboard/DashboardScreen.kt
    - app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt
    - app/src/main/java/dashboard/qr/AttendanceScreen.kt
    - app/src/test/java/com/example/stismartlib/FinesParityTest.kt
    - app/src/test/java/com/example/stismartlib/WebParitySmallGapsTest.kt
    - app/src/test/java/com/example/stismartlib/LiveRefreshTest.kt

key-decisions:
  - "The enabled guard lives in pollForever (unit-testable); the composable only keys its LaunchedEffect on enabled and threads the flag, because the plain JUnit suite cannot run a composable"
  - "loadFines summary fallback left unchanged: it already sums the DTO's raw paid, so row and card agree"

duration: about 20min
completed: 2026-12-10
status: complete
---

# Phase 13 Plan 09: Fines raw-paid mapping and LiveRefresh sign-in guard Summary

A fine row's "Payments applied" now shows the server's raw payment (40 for the fixture, not 50), and every live poll is gated on the session through one `enabled` parameter on `LiveRefresh`, so nothing is sent after sign-out.

## Tasks and commits

| Task | Commit | What |
|------|--------|------|
| 1 (tracer) | 72bc92b | `toFineRecord()` maps `paid = paid ?: 0.0`; KDoc on `FineRecord.paid` updated; `FinesParityTest` asserts paid 40.0 and adjusted 10.0; the `WebParitySmallGapsTest` fine-row test is renamed `fineRowKeepsAssessedPaidAdjustedAndBalance` and asserts paid 20.0 and adjusted 5.0 |
| 2 | efa3538 | `LiveRefresh` gets `enabled: Boolean = true`, effect keyed on `(accountId, everyMs, enabled)`; `pollForever` returns before the first load when disabled; `disabledPollNeverLoads` test; NotificationsScreen and BookDetailScreen pass `enabled = repository.session.isAuthenticated` |
| 3 | 1e1097b | FinesScreen, DashboardScreen, DashboardOverviewScreen and AttendanceScreen drop their local sign-in `if` and pass `enabled` instead |

Tracer gate (Task 1): the two edited tests were seen failing on the paid value before the mapping change (2 of 25 failed), then passed. Task 2 RED was a compile error on the missing `enabled` parameter, then green.

## Test results

`./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest`: BUILD SUCCESSFUL. Debug 638 tests, Release 638, 0 failures (637 before this plan, +1 `disabledPollNeverLoads`). `LiveRefreshTest` has six tests, all passing; the fines tests pass. `graphify update .` ran after the last code change (it reported no tracked code changes to rebuild because the git hook had already rebuilt).

## Deviations from Plan

None - plan executed as written. (The plan already noted that FinesScreen had moved and gained a wrapper, giving four wrappers to remove; that is what was done.)

## Known Stubs

None.

## Threat Flags

None. No new endpoints, auth paths or schema changes. T-13-21 to T-13-24 are mitigated as planned.

## Self-Check: PASSED

Commits 72bc92b, efa3538 and 1e1097b are on feat/web-parity-gaps; all grep gates from the plan's verify commands passed; no file of Ethan's was staged.
