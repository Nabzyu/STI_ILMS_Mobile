---
status: complete
phase: 02-resilient-dashboard-refresh
source: [02-VERIFICATION.md]
started: 2026-11-14T00:00:00Z
updated: 2026-11-14T09:02:26.654Z
---

## Current Test

[testing complete]

## Tests

### 1. REL-02 "faster" is met by the emulator timing
expected: Ethan accepts "phase median below baseline median in one sitting" as REL-02's bar; baseline 2505 ms vs phase 707 ms (02-03-SUMMARY.md).
result: pass

### 2. Failure-drill screenshots show one banner only
expected: In git-ignored build/uishots/drill-*.png, only the Reserve screen shows an error banner; Overview, Fines, History and Notifications show data with no banner; the Reserve banner is unclipped in dark mode and at 1.3x font. (Screenshots show a real student's first name — do not copy them anywhere committed.)
result: issue
reported: "issue (agreed finding: under the error banner the Reserve screen still says \"No reservations - Reserve unavailable books from the catalog.\" When the load failed the app does not know the list is empty, so a student with a real reservation is told they have none. The empty-state copy should be hidden while the error shows.)"
severity: minor

## Summary

total: 2
passed: 1
issues: 1
pending: 0
skipped: 0
blocked: 0

## Gaps

- gap_id: G-02-2
  truth: "When a list fails to load, its screen shows only the error banner, never the empty-state copy that claims the list is empty"
  status: resolved
  reason: "User reported: under the error banner the Reserve screen still says \"No reservations\"; a failed load is shown as an empty list"
  severity: minor
  test: 2
  root_cause: "Each per-list screen shows ElmsBanner when loadError != null, then its content `when` still reaches the `list.isEmpty() -> ElmsEmptyState(...)` branch, so the empty-state copy renders under the error. Same pattern on all five screens. The Fines receipts section already does it right: `loadError != null && receipts.isEmpty() -> ElmsBanner` is a branch BEFORE `receipts.isEmpty()`."
  artifacts:
    - path: "app/src/main/java/dashboard/reserve/ReserveBookScreen.kt"
      issue: "L111 banner + L123 `reservations.isEmpty() -> ElmsEmptyState` both render on failure"
    - path: "app/src/main/java/dashboard/account/FinesScreen.kt"
      issue: "L92 banner + L99 `fines.isEmpty() -> ElmsEmptyState` both render on failure"
    - path: "app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt"
      issue: "L256 banner + L274-276 `records.isEmpty()` empty state both render on failure"
    - path: "app/src/main/java/dashboard/notifications/NotificationsScreen.kt"
      issue: "L154 banner + L215 `notifications.isEmpty() -> ElmsEmptyState` both render on failure"
    - path: "app/src/main/java/dashboard/printing/PrintingHistoryScreen.kt"
      issue: "L132 banner + L150 `history.isEmpty()` and L223 `receipts.isEmpty()` empty states render on failure"
  missing:
    - "Suppress the empty state while that list's loadError is shown (e.g. a `loadError != null` branch ahead of `isEmpty()`, matching FinesScreen's receipts section)"
  debug_session: "inline diagnosis by orchestrator, 2026-11-14"
  resolved_by: 02-04-PLAN.md
  resolved_at: 2026-11-14
