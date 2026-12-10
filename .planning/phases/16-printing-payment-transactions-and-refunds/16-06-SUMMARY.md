---
phase: 16-printing-payment-transactions-and-refunds
plan: 06
subsystem: ui
tags: [refunds, compose, dialog, single-flight, transactions, previews]
requires:
  - phase: 16-printing-payment-transactions-and-refunds
    provides: 16-03 refund repository methods (options, create with requestKey, withdraw with version, reloadAfterWrite)
  - phase: 16-printing-payment-transactions-and-refunds
    provides: 16-04 production gate (refund-options, refund-requests, withdraw MOUNTED or EVIDENCED, refunds ON)
  - phase: 16-printing-payment-transactions-and-refunds
    provides: 16-05 Transactions screen and rows
provides:
  - Two-step Request refund dialog (form, review, saved) on eligible Transactions rows
  - Inline Refund requests list with single-flight Withdraw request behind the web's confirm
  - Collapsible Refund history timeline and the not-refundable reason note
  - Refund previews and Pixel_5 captures in light, dark and 1.3x font
affects: [16-07, 16-08]
commits: 3
actuals:
  tokens: 14500
  tasks: 3
  commits: 3
plan_head_before: f4624d4f9d556108d1fae759f3f84054b9feeb42
plan_head_after: 517a7efb36bc943e4fa7006dc7e368e9b95baf0f
tech-stack:
  added: []
  patterns:
    - "One busy flag plus a private runLocked helper is the dialog's single-flight lock for every request it sends"
    - "Dialog requestKey held with rememberSaveable(paymentId): the only UUID.randomUUID() call, reused on every retry"
    - "Open-dialog row id is rememberSaveable and the row is looked up from the repository, so rotation keeps the dialog and its key"
key-files:
  created:
    - app/src/main/java/dashboard/payments/RefundRequestDialog.kt
    - app/src/main/java/dashboard/payments/RefundRequestHistory.kt
  modified:
    - app/src/main/java/dashboard/payments/TransactionsScreen.kt
    - app/src/main/java/data/RefundRules.kt
    - app/src/test/java/com/example/stismartlib/RefundRulesTest.kt
    - app/src/main/java/components/PortalUi.kt
    - app/src/main/java/ui/preview/PreviewScaffold.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt
key-decisions:
  - "Reason picker is a DropdownMenu field with the placeholder 'Choose a reason' (no existing picker component)"
  - "Submit sends the quote principal formatted to two decimals, as the web does, not the raw typed part amount"
  - "Withdraw confirm closes on success and on failure so the row-level error is visible"
requirements-completed: [PAY-06]
duration: 50min
completed: 2026-12-11
status: complete
---

# Phase 16 Plan 06: Request refund dialog, refund requests and history Summary

**A student can request a full or part refund from an eligible Transactions row through the web's two steps, follow the request, withdraw it, and read the refund history, with one single-flight lock and one requestKey per open dialog.**

## What was built

- **Task 1 (tracer), ad603b9:** `RefundRequestDialog` as a full-screen `Dialog` with `dismissOnBackPress = !busy`, `dismissOnClickOutside = !busy`, `onDismissRequest = { if (!busy) onDismiss() }` and a Close button disabled while busy. Options load, Retry refund options, Review request and Submit refund request all go through one private `runLocked` helper on the single `busy` flag (return at once if set, clear in `finally`, rethrow `CancellationException`, errors through `userFacingMessage`). Step 1 has "Payment available to refund", Full remaining payment / Part of the payment, "Amount in pesos" with the refund amount error, the reason picker, the 500-character explanation with the `{n} / 10 minimum characters. ` note and hint; Review request reads "Checking…" while busy and re-fetches the server quote. Step 2 shows the quote lines, the GCash line, the reason and the librarian note; Edit request keeps the inputs; Submit sends `quote.totalCentavos` and the held `requestKey`. Saved step shows Request submitted, Pending librarian review, the RR sentence and Done. `TransactionsScreen` shows "Request refund" only when `payment.refundRequestAllowed == true`; PaymentResultScreen has none. `refundPaymentSubtitle` rule and test added.
- **Task 2, 56a539b:** `RefundRequestHistory` with the "Refund requests" heading, server status text badge, requested total, reference and Manila date-time, librarian note, approved refund line, and Withdraw request (PendingReview only) behind `AppDialog` CONFIRM with single-flight `withdrawRefundRequest(id, version)`; collapsible "Refund history" with status label, principal + fee line, decision note and the stays-applied line for Processing and Review. `refundReasonNoteVisible` shows the server reason under a succeeded, not-allowed row. `refundCanWithdraw` and `refundReasonNoteVisible` have tests.
- **Task 3, 517a7ef:** fictional seeds (`PreviewRefundPayment`, `previewRefundTransactions`) and 14 previews (refund rows, dialog form, review, saved, history expanded, withdraw confirm, each in light and dark). Captures on Pixel_5 in light, dark and 1.3x in `build/uishots/phase16/` (23 Refund PNGs, not committed), all read.

## Verification

- `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest`: Debug 719 tests, Release 719 tests, 0 failures (716 before; +3 in `RefundRulesTest`).
- Task 1 and Task 2 targeted commands passed; all plan greps pass; exactly one `UUID.randomUUID` in the dialog; `grep -c "Request refund" PaymentResultScreen.kt` is 0.
- Captures read for verbatim copy, dark-mode legibility, review totals alignment and 1.3x clipping.
- No sign-in, no credentials, no request to production (signed-out preview repository; refund calls were never run live).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] PortalField was single-line only**
- **Found during:** Task 1
- **Issue:** the explanation field is a 500-character textarea on the web; `PortalField` hard-coded `singleLine = true`.
- **Fix:** added optional `singleLine: Boolean = true` and `minLines: Int = 1` to `PortalField`; existing callers unchanged.
- **Files modified:** `app/src/main/java/components/PortalUi.kt`
- **Commit:** ad603b9

**2. [Rule 1 - Bug] Review and Saved previews showed "Sign-in is required."**
- **Found during:** Task 3 capture review
- **Issue:** with no `previewOptions` the dialog tried a real options load.
- **Fix:** preview helper always passes seeded options.
- **Commit:** 517a7ef

**3. [Rule 1 - UI] Refunded badge neutral; saved step and Withdraw button cramped**
- **Found during:** Task 3 capture review
- **Fix:** Succeeded refund records use the success tone; added spacers on the saved step and above Withdraw request.
- **Commit:** 517a7ef

### Other plan adjustments (not defects)

- Open-dialog state is `rememberSaveable` by row id (plan said `remember`), looked up from `repository.transactions`, so a rotation does not drop the dialog and its requestKey mid-request.
- `RefundRequestHistory` gained a `previewExpanded` parameter (preview only) so the collapsed-by-default timeline can be captured.
- Withdraw confirm closes on failure too, so the row-level error is not hidden behind it.
- Plan teardown (`pm clear`, `adb emu kill`) was not run: emulator-5554 was already running and is not ours. `font_scale` was restored to 1.0 and night mode is still auto; `/sdcard/s.png` removed.

## Known Stubs

None. Preview-only parameters (`previewOptions`, `previewQuote`, `previewSaved`, `previewConfirmRequestId`, `previewExpanded`) are never passed by production callers.

## Threat Flags

None. No new endpoint or storage; T-16-14 (single flight, one requestKey, withdraw version), T-16-15 (entry point gated on `refundRequestAllowed`) and T-16-16 (fictional previews, captures in git-ignored `build/`) are mitigated as planned.

## Not verified

- Refund calls were never run end to end against a live server (no production writes by rule); behaviour rests on 16-03's fake-API contract tests and the preview captures.
- The reason dropdown menu open state and the part-amount field error were not captured (previews show the closed picker and the full-refund form).
- The expanded history preview is clipped at its last line because the preview body is not scrollable; on the real row it sits in the scrolling list.

## Self-Check: PASSED

- FOUND: RefundRequestDialog.kt, RefundRequestHistory.kt
- FOUND commits: ad603b9, 56a539b, 517a7ef
