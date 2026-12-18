---
phase: 01-sign-in-contract-and-session-end
plan: 02
subsystem: auth
tags: [session, state-clearing, reflection-guard, navigation, junit]
requires: [01-01]
provides:
  - LogoutClearsStateTest reflection guard over every MutableState and SnapshotStateList on LibraryRepository
  - clearLocalData resets the four previously missed fields; endLocalSession clears recovery secrets
  - shouldReturnToSignIn pure routing decision used by AppNavGraph
affects: [01-03]
tech-stack:
  added: []
  patterns: [reflection guard that fails by field name, pure routing predicate]
key-files:
  created:
    - app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt
    - app/src/test/java/com/example/stismartlib/SessionRoutingTest.kt
  modified:
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/navigation/NavGraph.kt
key-decisions:
  - "No production exemption list: no field needs to survive the clear. The only test-side exemption is seeding session$delegate in the server-end test, with a reason comment."
requirements-completed: [TEST-01, REL-03]
status: complete
commits: 2
plan_head_before: b2bc382
plan_head_after: 3f565d5
actuals:
  tokens: 6000
  tasks: 2
  commits: 2
completed: 2026-11-12
---

# Phase 1 Plan 02: Session end leaves nothing behind Summary

A reflection guard now proves logout and a server session end reset every account-scoped field on `LibraryRepository`, and the return-to-sign-in rule in `AppNavGraph` is one tested pure function.

## Accomplishments

- `LogoutClearsStateTest` (6 tests) scans `LibraryRepository`'s MutableState and SnapshotStateList fields, seeds a sentinel in each, ends the session, and fails naming the uncleared fields sorted by name. A vacuity test requires at least 30 fields including cart, books, notifications, reservations, `isLoading$delegate` and `catalogViewer$delegate`.
- `clearLocalData` now also resets `isLoading`, `printDocxAutoCountAvailable` (back to true), `isPrintSubmitting` and `isClearanceLoading`.
- `endLocalSession` calls `clearPendingRecovery()`, so `pendingResetToken` and `pendingActivationGrant` do not outlive a session (logout, server end, idle).
- Edge cases pinned: fresh-repository logout, a second session end keeps the first reason, logout then server end leaves `sessionEndReason` null.
- `shouldReturnToSignIn(isAuthenticated, route)` added to `NavGraph.kt` and used by the `LaunchedEffect(isAuthenticated)`; `SessionRoutingTest` (4 tests) covers dashboard, staff home, the three pre-sign-in routes, and a null route.
- Full suite: 127 tests, 0 failures (117 before, plus 6 and 4).

## RED evidence

Before the production change, `LogoutClearsStateTest` failed as research predicted:

- logout: `fields not cleared by logout() ... [isClearanceLoading$delegate, isLoading$delegate, isPrintSubmitting$delegate, printDocxAutoCountAvailable$delegate]`
- server end: the same four names
- recovery secrets: `expected null, but was:<secret-test>`

The routing test failed to compile (`Unresolved reference 'shouldReturnToSignIn'`) until the function existed.

## Task Commits

1. Task 1 (guard, four resets, recovery secrets): `9296239`
2. Task 2 (shouldReturnToSignIn, SessionRoutingTest): `3f565d5`

## Deviations from Plan

None - plan executed exactly as written. The per-plan commit ledger file (protocol 0c) was not created; `plan_head_before` is `b2bc382`, the HEAD before the first task commit, and the commit count of 2 was checked against `git log`.

## Pending human check (end of phase, for /gsd-verify-work)

Emulator check from Task 2 (session-ended redirect lands on sign-in without a tap; second sign-in shows none of the earlier data) was not run here. Assumption A4 (Compose state write from the IO thread redirects promptly) remains unconfirmed; no main-thread hop was added.

## Known Stubs

None.

## Threat Flags

None. T-01-04, T-01-05 and T-01-06 are mitigated as planned.

## Self-Check: PASSED

Created files exist; commits `9296239` and `3f565d5` are on the branch; acceptance greps pass (4 resets inside `clearLocalData`, `clearPendingRecovery()` appears twice) and the full unit suite is green.
