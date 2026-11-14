---
phase: 02-resilient-dashboard-refresh
plan: 04
subsystem: ui
tags: [kotlin, compose, gap-closure]
requires:
  - phase: 02-02
    provides: "per-list error fields and the loadError / refreshError banners on each screen"
provides:
  - "A failed list load shows only its error banner on Reserve, Fines, Borrowing history, Notifications and Print history; the empty-state copy no longer appears under it"
affects: [phase-5-compose-tests]
tech-stack:
  added: []
  patterns: ["loadFailed = list.isEmpty() && (loadError != null || refreshError != null), a no-op `when` branch right after `loading`"]
key-files:
  created: []
  modified:
    - app/src/main/java/dashboard/reserve/ReserveBookScreen.kt
    - app/src/main/java/dashboard/account/FinesScreen.kt
    - app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt
    - app/src/main/java/dashboard/notifications/NotificationsScreen.kt
    - app/src/main/java/dashboard/printing/PrintingHistoryScreen.kt
key-decisions:
  - "loadFailed covers refreshError as well as loadError, so the empty state stays hidden under the pull banner on a failed retry"
  - "Borrowing history declares loadFailed from records, not the filtered list, so No matching loans is unchanged"
  - "Print history loadError no longer requires receipts empty: printHistoryError is written only by loadPrintHistory, and receipts imply requests"
requirements-completed: [REL-01]
status: complete
commits: 3
plan_head_before: 21dd3a93f4828f39020f5407c5f78ff20ebeb556
plan_head_after: b51a18a22c86efcf74f6274d0500080b1c06d75f
actuals:
  tokens: 4000
  tasks: 3
  commits: 3
duration: 10min
completed: 2026-11-14
---

# Phase 2 Plan 04: Failed load no longer shows the empty state (G-02-2) Summary

Five screens now show the error banner and no "No reservations / No fines / No history yet / You're all caught up / No print requests / No receipts yet" copy when a list fails to load with nothing to show, on both the first-load and pull-to-refresh retry paths.

## Tasks

| Task | Commit | Files |
| ---- | ------ | ----- |
| 1 (tracer) Reserve | 341cc9b | ReserveBookScreen.kt |
| 2 Fines, Borrowing history, Notifications | e4d0ca0 | FinesScreen.kt, BorrowingHistoryScreen.kt, NotificationsScreen.kt |
| 3 Print history | b51a18a | PrintingHistoryScreen.kt |

## Verification

- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest`: BUILD SUCCESSFUL, 146 tests, 0 failures (unchanged).
- Five-file awk branch-order gate: no BAD output. As the plan checker's INFO asked, placement was also confirmed by reading each edited `when` (grep -B1): `loadFailed -> Unit` sits directly after `loading ->` on Reserve, Fines, Borrowing history, Notifications and the Print requests list. The Print receipts `when` has no `loading` branch, so `loadFailed && receipts.isEmpty() -> Unit` is its first branch.
- Preservation: `visible.isEmpty() -> item {` and "No matching loans" each still 1; Fines receipts reference pattern still 1; `loading` is the first branch on every screen with one.
- `git diff --name-only 355331f -- app` lists exactly the five screen files; no new `!!` in the diff.
- Print gates: new declaration 1, new `loadError` line 1, old `history.isEmpty() && receipts.isEmpty() && refreshError == null` 0, two `loadFailed ... -> Unit` branches.

## Deviations from Plan

None - plan executed exactly as written.

On-device re-check of the Reserve drill (optional human-check) was not run; the emulator was not used. Phase 2 UAT test 2 can be re-run by the verifier.

## Known Stubs

None.

## Threat Flags

None. T-02-16 mitigated as planned; T-02-17, T-02-18, T-02-SC accepted.

## Self-Check: PASSED

- Commits 341cc9b, e4d0ca0, b51a18a exist on feat/web-parity-gaps.
- All five modified files exist and compile.
