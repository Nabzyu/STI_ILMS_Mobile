---
phase: 11-loan-renewals
reviewed: 2026-12-08T00:00:00Z
depth: standard
files_reviewed: 12
files_reviewed_list:
  - app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt
  - app/src/main/java/dashboard/history/RenewLoanDialog.kt
  - app/src/main/java/data/DashboardListsRepository.kt
  - app/src/main/java/data/LibraryRepository.kt
  - app/src/main/java/data/models/LibraryModels.kt
  - app/src/main/java/network/LibraryApi.kt
  - app/src/main/java/network/dto/LibraryDtos.kt
  - app/src/main/java/ui/feedback/UserFacingErrors.kt
  - app/src/main/java/ui/preview/PreviewScaffold.kt
  - app/src/main/java/ui/preview/ScreenPreviews.kt
  - app/src/test/java/com/example/stismartlib/RenewalContractTest.kt
  - app/src/test/java/com/example/stismartlib/UserFacingErrorsTest.kt
findings:
  critical: 0
  warning: 3
  info: 2
  total: 5
status: issues_found
---

# Phase 11: Code Review Report

**Reviewed:** 2026-12-08
**Depth:** standard
**Files Reviewed:** 12
**Status:** issues_found

## Summary

Scope was the committed phase 11 diff (08124a2..HEAD) only; Ethan's uncommitted hunks were ignored. The necessity reference file was not read, so no `necessity:` count is emitted.

Things that hold up under the key risks:
- Request key: made once per dialog with `rememberSaveable(target.id)`, sent alone, reused on every Confirm after a failed send. Retry after a lost reply replays the server's stored decision.
- `CancellationException` is rethrown in `loadRenewalPreflight`, `confirmRenewal` and `reloadAfterWrite`.
- Account isolation: preflight and submit write nothing to repository state. The three post-approval reloads go through `auth.tracked`, so a late reply after sign-out is skipped. A test covers this.
- Copy: blockers and `decisionSummary` go through `sanitizeApiMessage`. The key-conflict code gets fixed copy.
- No new `!!`. The two in `BorrowingHistoryScreen.kt` (lines 121 and 175) were already there.

The defects are all about the dialog's lifecycle while a submit is in flight.

## Warnings

### WR-01: Dialog presence depends on a live `records` lookup, so a list reload can destroy the dialog mid-submit and drop its request key

**File:** `app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt:82-84` (and `RenewLoanDialog.kt:132-146`)
**Issue:** `renewTarget` is `records.firstOrNull { it.id == renewTargetId }`, and the dialog is only composed while that is non-null. `submitRenewal` reloads `borrowingHistory` after an Approved reply, and `loadBorrowingHistory` applies it as `borrowingHistory.clear(); addAll(rows)`. That runs on an IO thread under `sessionWriteLock`, not inside a Compose snapshot. A recomposition that reads between the two calls sees an empty list.

When that happens, `renewTarget` becomes null and `RenewLoanDialog` leaves composition:
- `rememberCoroutineScope` is cancelled, so the running `confirmRenewal` and `onRenewed` never fire and the success notice is lost.
- The `rememberSaveable` request key is disposed. `renewTargetId` is still set, so the dialog reappears when the list refills with a new `UUID`. The comment on the key says it must survive. A second Confirm on that dialog would send a different key and could renew again (the preflight shows the next proposed date, so it is not silent, but it is the double-renewal path the key exists to prevent).

The window is narrow. The same clear-then-add pattern exists elsewhere, but this is the first screen where a modal's in-flight state depends on it.
**Fix:** Do not gate the dialog on the list. Save the id and title together and keep the dialog up until `onClose` or `onRenewed`:
```kotlin
var renewTarget by rememberSaveable(stateSaver = RenewTargetSaver) { mutableStateOf<RenewTarget?>(null) } // id + title
renewTarget?.let { t -> RenewLoanDialog(targetId = t.id, title = t.title, ...) }
```
Alternatively, wrap the repository's `clear()`/`addAll()` in `Snapshot.withMutableSnapshot { }` so no reader sees the empty list.

### WR-02: Rotation or cancellation mid-submit loses an approved renewal and can leave the list stale with Confirm blocked

**File:** `app/src/main/java/dashboard/history/RenewLoanDialog.kt:133-150`
**Issue:** The manifest has no `configChanges`, so rotation recreates the activity. `state` is plain `remember` and `scope` is cancelled, so an in-flight POST is cancelled client-side while the server may already have approved it. On recreation the dialog shows "Checking this loan…" and fetches a new preflight, and the key is restored.

If the approval used the last allowed renewal, or any blocker now applies, the new preflight has `canRequestRenewal = false`. `canConfirm` is then false, so the user can never replay the stored Approved decision with the saved key. They see "Renewal blocked" for a loan that was renewed. `reloadAfterWrite` never ran, so the history row keeps the old due date and a Renew button until a manual refresh. The test suite does not exercise this path.
**Fix:** Track "a submit was started" in `rememberSaveable`. When the dialog closes with that flag set, run `reloadAfterWrite { loadBorrowingHistory(pages = historyCursor.page) }` (and `loadMyBooks()`, `loadNotifications()`) from a scope that outlives the dialog. Optionally, show "A renewal may already have been recorded. Refreshing your loans." instead of the blocked banner when the flag is set.

### WR-03: `RENEWAL_CONCURRENT_UPDATE` is treated as permanent, and the other final codes show unmapped server text

**File:** `app/src/main/java/dashboard/history/RenewLoanDialog.kt:65-72`, `app/src/main/java/ui/feedback/UserFacingErrors.kt:69-70`
**Issue:** `FINAL_RENEWAL_CODES` includes `RENEWAL_CONCURRENT_UPDATE`. By name it is a transient optimistic-lock conflict. The dialog disables Confirm for good, and the user has to close and reopen. The comment says these codes are answered the same way every time, and nothing in the repo shows that for this one.

Only `RENEWAL_REQUEST_KEY_CONFLICT` has fixed copy. Every other renewal code falls through `otherApiMessage` to `sanitizeApiMessage(error.message)`. That filter is a deny-list of a few substrings, so a developer-style message such as a `RENEWAL_VALIDATION_FAILED` text about the request key or body schema would reach the banner as is.
**Fix:** Drop `RENEWAL_CONCURRENT_UPDATE` from the set, or confirm against the server that a retry with the same key replays the same error. Add fixed copy in `userFacingMessage` for `RENEWAL_VALIDATION_FAILED`, `RENEWAL_STATE_INCONSISTENT` and `RENEWAL_PROFILE_NOT_LINKED`, and keep server text only for the rate-limit and library-closed codes that are meant to pass through.

## Info

### IN-01: `canRenew` comment contradicts the code (BORROWED is gated in the app)

**File:** `app/src/main/java/data/models/LibraryModels.kt:76-77`
**Issue:** The KDoc says "Renew follows the server's flag only; the app never re-derives eligibility". The property also requires `borrowStatus == BorrowStatus.BORROWED`. An OVERDUE loan the server marks renewable never shows Renew. A test names this as deliberate, but the comment says otherwise, and `RenewDialogState.canConfirm` really does use only the server flag.
**Fix:** Either update the KDoc to say Renew is shown only for BORROWED loans that the server allows, or drop the status check and rely on `canRequestRenewal`.

### IN-02: Small UI staleness and inconsistency around renewal

**File:** `app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt:303-305, 326-332`, `RenewLoanDialog.kt:112-116`
**Issue:**
- `renewNotice` is only cleared when Renew is tapped again. The success banner stays through filter changes and until the screen is left.
- `renewedRowLabel` shows "Renewed 0 of N" on every row, including Pending, Cancelled and Returned ones. It returns null for unlimited (`maxRenewals == null`), while the dialog shows "Renewals: N used" for the same case.
- A Rejected decision does not reload history, so a loan the server just refused keeps its Renew button until refresh.
**Fix:** Clear `renewNotice` on filter or refresh. Show the label only for BORROWED/OVERDUE rows and handle the unlimited case. After a Rejected decision, run `reloadAfterWrite { loadBorrowingHistory(...) }` so `canRequestRenewal` is refreshed.

---

_Reviewed: 2026-12-08_
_Reviewer: Claude (gsd-code-reviewer)_
_Depth: standard_
