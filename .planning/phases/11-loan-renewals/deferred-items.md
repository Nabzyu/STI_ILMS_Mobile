# Deferred items (phase 11)

## 11-03 Task 1: dark dialog button contrast (found on emulator, 2026-11-29)

- Where: every `AlertDialog` `TextButton` in dark theme, including the new `RenewLoanDialogContent` (Cancel, Confirm renewal) and the existing Cancel request and Report lost dialogs on Borrowing history.
- What: `TextButton` uses `colorScheme.primary`, which is `StiBrandBlue` in the dark scheme (`Theme.kt` line 37), so the labels are dark blue on a dark surface and barely readable. Capture: `build/uishots/renew-RenewLoanDialogReadyDarkPreview.png`.
- Why deferred: theme-wide and pre-existing; the fix belongs in `Theme.kt` / `AppDialog.kt`, which carry Ethan's uncommitted dark-mode work. Not patched inside the renewal dialog so dialogs stay consistent.
- Suggested fix: a dark `primary` (or per-dialog `TextButton` colours) with readable contrast, decided with Ethan's pending theme change.
