---
phase: 14-borrowing-reservations-and-clearance-actions
fixed_at: 2026-12-10T00:00:00Z
review_path: .planning/phases/14-borrowing-reservations-and-clearance-actions/14-REVIEW.md
iteration: 1
findings_in_scope: 6
fixed: 6
skipped: 0
status: all_fixed
---

# Phase 14: Code Review Fix Report

**Fixed at:** 2026-12-10
**Source review:** .planning/phases/14-borrowing-reservations-and-clearance-actions/14-REVIEW.md
**Iteration:** 1

**Summary:**
- Findings in scope: 6 (WR-01 to WR-06; IN-01 to IN-04 are out of scope for `critical_warning`)
- Fixed: 6
- Skipped: 0

Edits and commits were made in the main checkout on `feat/web-parity-gaps` because `workflow.use_worktrees=false`.

## Fixed Issues

### WR-01: `cartOutstandingBalance` cached for the whole session

**Files modified:** `app/src/main/java/dashboard/catalog/BookCatalogScreen.kt`, `app/src/main/java/dashboard/catalog/BookDetailScreen.kt`
**Commit:** 8a0d8d7
**Applied fix:** Dropped the `cartOutstandingBalance == null` guard so `loadCartState()` runs on every entry. It already rethrows cancellation and returns null on failure, so the redundant try/catch and the unused `CancellationException` import were removed. Repeat-load behaviour is covered by the existing `loadCartStateOutstandingBalanceBlocksSchedulingEvenWithEmptyFinesAndCart` test.

### WR-02: Idempotency key never cleared after a saved schedule

**Files modified:** `app/src/main/java/dashboard/catalog/ScheduleBorrowingSection.kt`, `app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt`
**Commit:** 8b136f3
**Applied fix:** `keyDate`/`keyValue` are blanked when `next.saved`, so the next submit for the same date generates a fresh `clientRequestId`. Test: `clearedKeyAfterSavedScheduleYieldsFreshClientRequestIdForSameDate`. Server idempotency behaviour was not checked against the web source (not present locally); clearing a spent key is safe either way.

### WR-03: Reservations with unrecognised statuses disappear

**Files modified:** `app/src/main/java/dashboard/reserve/ReserveBookScreen.kt`, `app/src/test/java/com/example/stismartlib/ReservationsParityTest.kt`
**Commit:** f5eac0f
**Applied fix:** `partitionReservations` now puts every non-history status in the Active list (history stays `claimed|cancelled|expired`). Cancel stays gated on `isCancellable`, so unknown statuses show but cannot be cancelled. Test: `unrecognisedStatusStaysVisibleInActiveListAndIsNotCancellable`.
**Status note:** fixed: requires human verification. The server's full status set was not confirmed; if the web hides statuses such as `rejected` on purpose, Active will now show them.

### WR-04: Duplicate `LazyColumn` keys when a schedule row has no `scheduleId`

**Files modified:** `app/src/main/java/data/CatalogRepository.kt`, `app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt`
**Commit:** 1837a28
**Applied fix:** `loadBorrowingSchedules` filters out rows whose `scheduleId` is null or not positive before mapping. Only the list load is filtered; create/cancel responses still map as before. Test: `scheduleRowsWithoutUsableIdAreDroppedOnLoad`.

### WR-05: Unknown or `prepared` schedule status labeled "Cancelled"

**Files modified:** `app/src/main/java/data/models/LibraryModels.kt`, `app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt`
**Commit:** 73df9ad
**Applied fix:** `statusBadgeLabel` maps `cancelled` and `prepared` explicitly and falls back to the capitalised raw status ("Unknown" when blank). Test: `scheduleStatusBadgeNeverLabelsUnknownStatusCancelled`.
**Status note:** fixed: requires human verification (label logic).

### WR-06: Dark-mode link/icon contrast regression

**Files modified:** `app/src/main/java/dashboard/components/CatalogViewToggle.kt`, `app/src/main/java/dashboard/reserve/ReserveBookScreen.kt`
**Commit:** 6ce75c1
**Applied fix:** Grid-tile calendar icon tint, "Request history" text colour and chevron tint now use `linkInk()`. The third cited site, `ScheduleBorrowingSection.kt:451-453` (`PickupDateChip`), was deliberately left unchanged: it is a filled chip (`primary` background with `onPrimary` text), not link text or an icon on the dark surface, and swapping in `linkInk()` would put light text on a light fill. Not visually re-verified on the emulator; recommend a dark-mode check of the grid tile and Request history row.

## Verification

Run in the main checkout (not a worktree): `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` after all six fixes and before the WR-06 commit; BUILD SUCCESSFUL.

- testDebugUnitTest: 497 tests, 0 failures, 0 errors, 0 skipped
- testReleaseUnitTest: 497 tests, 0 failures, 0 errors, 0 skipped

`graphify update .` was run afterwards (no tracked-file change set; the commit hook also queued a rebuild).

---

_Fixed: 2026-12-10_
_Fixer: Claude (gsd-code-fixer)_
_Iteration: 1_
