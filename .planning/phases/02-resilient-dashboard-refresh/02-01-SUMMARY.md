---
phase: 02-resilient-dashboard-refresh
plan: 01
subsystem: data
tags: [kotlin, coroutines, okhttp, session, unit-tests]
requires:
  - phase: 01
    provides: "account guard (isStillSignedInAs), ApiClient.endSessionIfNeeded, stubLibraryApi"
provides:
  - "parallel refreshStudentData with per-list failure containment"
  - "tracked() account-guarded write under sessionWriteLock for all 12 startup loaders"
  - "reservationsError and the Reserve screen banner"
  - "ApiClient.apiOverride test seam and routedLibraryApi per-path stub"
  - "token-less reply never ends a session; sign-out and server end are atomic"
affects: [02-02, 02-03, phase-4-repository-split]
tech-stack:
  added: []
  patterns: ["fetch/guard/write helper (tracked)", "per-path routed stub server"]
key-files:
  created:
    - app/src/test/java/com/example/stismartlib/RefreshStudentDataTest.kt
  modified:
    - app/src/main/java/network/ApiClient.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/dashboard/reserve/ReserveBookScreen.kt
    - app/src/test/java/com/example/stismartlib/support/TestDoubles.kt
    - app/src/test/java/com/example/stismartlib/SessionEndMappingTest.kt
    - docs/wiki/authentication-and-session.md
key-decisions:
  - "A reply to a request sent with no token never ends a session (approved by Ethan 2026-11-13)"
  - "No booksError or researchError: no screen would read them"
  - "Per-list errors are separate String? states, not a map"
requirements-completed: [REL-01, REL-02, TEST-02]
status: complete
commits: 2
plan_head_before: ca04b8e0a03cecaa3c218056bbf4da4c84e18c04
plan_head_after: 52dd3e7998b55e316d81dbe5b4bc0b512a8485c7
actuals:
  tokens: 11000
  tasks: 2
  commits: 2
duration: 20min
completed: 2026-11-13
---

# Phase 2 Plan 01: Resilient Dashboard Refresh (repository layer) Summary

**Startup refresh now runs all 11 loads in parallel; one failing endpoint (reservations) records its own error while every other list loads, and a late reply can no longer repopulate lists after sign-out.**

## Accomplishments
- Task 1 (tracer): `ApiClient.apiOverride` seam, `routedLibraryApi` per-path stub, parallel `refreshStudentData`, `tracked()` guard, `reservationsError`, Reserve screen banner. Proven by `oneFailingEndpointLeavesEveryOtherListLoaded` and `startupLoadsRunInParallel`.
- Task 2: every startup loader (books, research, history, reservations, fines, fine receipts, notifications, print history and receipts, schedule, dashboard summary, attendance pass) writes only for the account that asked, under `sessionWriteLock`. `requestCarriesCurrentToken` now requires a sent token (`sent != null && sent == current`). `onServerSessionEnded` and `logout` check-and-end under the same lock. Wiki sentence added.
- Tests: `RefreshStudentDataTest` (5), `SessionEndMappingTest` no-token case replaced and a stored-token JWT_REQUIRED case added.

## Task Commits
1. Task 1: `ff6a1e2` feat(02-01): load startup lists in parallel with per-list errors
2. Task 2: `52dd3e7` fix(02-01): late parallel replies write nothing; sign-out is never a session end

## Test result
`./gradlew :app:testDebugUnitTest`: 139 tests, 0 failures, 0 skipped (133 baseline, +1 net in SessionEndMappingTest, +5 RefreshStudentDataTest). RefreshStudentDataTest rerun 3 times clean (no flake).

## Deviations from Plan

### Auto-fixed Issues
None of Rules 1-3 needed beyond the plan.

### Process notes
- **TDD order, Task 1:** the production code and the test were written before the first test run, so there was no observed RED run for the two Task 1 tests. Task 2 followed RED then GREEN: four tests failed first (the plan predicted three; `sessionEndingReplyMidRefreshLeavesNothingBehind` also failed because token-less JWT_REQUIRED replies re-fired the session end), then all passed.
- Plan said `RefreshStudentDataTest` has five tests; it has exactly five.
- The `listErrors()` helper includes `reservations` and `fineReceipts`.

## Known Stubs
None.

## Threat Flags
None beyond the plan's threat model. T-02-01 (high) is mitigated for every startup loader; the `apiOverride` grep gate shows no `app/src/main` assignment.

## Open items for later plans
- Plan 02-02 adds the "throw when every load failed" rule and more per-list error fields; `listErrors()` in `RefreshStudentDataTest` must be extended there.
- Loaders outside the startup refresh (loadMyBooks, loadInLibraryUses, loadBookCategories, loadClearance, loadProfile, load-more functions) still do not use `tracked` (recorded residual for Phase 4).
- `graphify update .` ran after each task.

## Self-Check: PASSED
- Files exist: RefreshStudentDataTest.kt, TestDoubles.kt (routedLibraryApi), ApiClient.kt (apiOverride), LibraryRepository.kt (tracked).
- Commits `ff6a1e2` and `52dd3e7` are ancestors of HEAD.
