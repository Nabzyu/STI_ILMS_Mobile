# Deferred items (phase 11)

## 11-03 Task 1: dark dialog button contrast (found on emulator, 2026-11-29)

- Where: every `AlertDialog` `TextButton` in dark theme, including the new `RenewLoanDialogContent` (Cancel, Confirm renewal) and the existing Cancel request and Report lost dialogs on Borrowing history.
- What: `TextButton` uses `colorScheme.primary`, which is `StiBrandBlue` in the dark scheme (`Theme.kt` line 37), so the labels are dark blue on a dark surface and barely readable. Capture: `build/uishots/renew-RenewLoanDialogReadyDarkPreview.png`.
- Why deferred: theme-wide and pre-existing; the fix belongs in `Theme.kt` / `AppDialog.kt`, which carry Ethan's uncommitted dark-mode work. Not patched inside the renewal dialog so dialogs stay consistent.
- Suggested fix: a dark `primary` (or per-dialog `TextButton` colours) with readable contrast, decided with Ethan's pending theme change.

## 11-04 review triage (2026-12-08)

### (a) WR-03: RENEWAL_CONCURRENT_UPDATE final, unmapped server text on the other final codes

- Where: `FINAL_RENEWAL_CODES` in `app/src/main/java/dashboard/history/RenewLoanDialog.kt`.
- What: `RENEWAL_CONCURRENT_UPDATE` stays a final code, and no new copy is added for `RENEWAL_VALIDATION_FAILED`, `RENEWAL_STATE_INCONSISTENT` or `RENEWAL_PROFILE_NOT_LINKED`.
- Why deferred: 11-RESEARCH.md's error table says "offer reopen" for the concurrent update and calls those server messages user-safe. Whether the server replays a stored 409 for the same key is unverified. `sanitizeApiMessage` still drops internal-looking text, and the app always sends a valid key and its own loan ids.
- Suggested fix: read the server's renewal.service.ts on origin/main (JohnBazty/StiOrmocLibrary, read-only) to see whether a 409 is stored against the key. If it is not, drop the code from `FINAL_RENEWAL_CODES` with a same-key retry test.

### (b) IN-01: the canRenew KDoc says "server flag only" but the code also requires BORROWED

- Where: `canRenew` in `app/src/main/java/data/models/LibraryModels.kt`.
- What: the comment contradicts the code.
- Why deferred: LibraryModels.kt carries Ethan's uncommitted coverColor hunk, and a comment-only fix does not justify the index-copy staging.
- Suggested fix: change the wording with the next change to that file, to "Renew shows only for Borrowed loans the server allows; the app adds no eligibility rule of its own."

### (c) IN-02: stale renewNotice and "Renewed 0 of N"

- Where: `app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt`.
- What: `renewNotice` stays across filter changes, and "Renewed 0 of N" shows on Pending, Cancelled and Returned rows, plus the unlimited case.
- Why deferred: cosmetic, outside the two gaps.
- Suggested fix: clear `renewNotice` when the filter changes, and show the label only on Borrowed and Overdue rows.

### (d) IN-02: reload after Rejected

- Where: `reloadAfterClose` in `app/src/main/java/dashboard/history/RenewLoanDialog.kt`.
- What: IN-02 asked for a history reload after a Rejected decision. Not done on purpose.
- Why: RNW-06 requires no reload after a Rejected decision. 11-04's close-path reload runs only when the outcome is unknown.
- Suggested fix: none; revisit only if RNW-06 changes.

### (e) Atomic list replacement in the loaders

- Where: `loadBorrowingHistory` and the other loaders in `app/src/main/java/data/DashboardListsRepository.kt` (`clear()` then `addAll()`).
- What: replace the list in one snapshot.
- Why deferred: no longer needed for WR-01 now that the dialog does not read the list. Elsewhere the effect is at most a one-frame empty list.
- Suggested fix: wrap clear and addAll in `Snapshot.withMutableSnapshot` if a screen shows a flicker.
