---
phase: 16-printing-payment-transactions-and-refunds
plan: 07
subsystem: ui
tags: [printing, payments, compose, pay-later, final-price, previews]
requires:
  - phase: 16-printing-payment-transactions-and-refunds
    provides: 16-01 PrintingRules (eligibility, review, pay-later, cash notice) and PrintBill / PageFinding models
  - phase: 16-printing-payment-transactions-and-refunds
    provides: 16-04 production gate (accept-price and pay-later acknowledge EVIDENCED; print rows carry row_version, pricing_review_state, deferred_version) and the repository writes
  - phase: 16-printing-payment-transactions-and-refunds
    provides: 16-05 Transactions screen and filter, 16-06 refund UI
provides:
  - Pay, View payment and View transaction on print history rows
  - ConfirmFinalPriceDialog, PayLaterNotice, PrintReviewBlock and PrintAnalysisSummary
  - Web wording on the print form, with the price breakdown under the quote
  - Numeric-id printing preview fixtures covering every payment state, and Pixel_5 captures
affects: [16-08]
commits: 3
actuals:
  tokens: 21000
  tasks: 3
  commits: 3
plan_head_before: 9dd2341fb952e54cf0a40a2163b845740bc5d813
plan_head_after: 3786be6a046c24883617cb0a497955d8a20d2862
tech-stack:
  added: []
  patterns:
    - "History rows reuse FinesScreen's loadUnpaidPaymentOptions (made internal) keyed on the eligible target ids"
    - "Both print writes use a local busy flag that ignores repeat taps and rethrows CancellationException; the repository reloads the list either way"
    - "New preview fixtures live in ui/preview/PrintingPreviews.kt because ScreenPreviews.kt and PreviewScaffold.kt are already near or over the 800-line ceiling"
key-files:
  created:
    - app/src/main/java/dashboard/printing/PrintPaymentSections.kt
    - app/src/main/java/ui/preview/PrintingPreviews.kt
  modified:
    - app/src/main/java/dashboard/printing/PrintingHistoryScreen.kt
    - app/src/main/java/dashboard/printing/PrintingServiceScreen.kt
    - app/src/main/java/dashboard/DashboardScreen.kt
    - app/src/main/java/dashboard/account/FinesScreen.kt
    - app/src/main/java/data/PrintingRules.kt
    - app/src/test/java/com/example/stismartlib/PrintingPaymentRulesTest.kt
    - app/src/main/java/ui/preview/PreviewScaffold.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt
key-decisions:
  - "printPayTarget(request) in PrintingRules is the single rule for which rows get a Pay action and an options load"
  - "Total and Due live in the shared PrintQueueCard line, so the print service queue shows them too"
  - "Transactions footer is one AnnotatedString with a LinkAnnotation, so the sentence stays contiguous and wraps as one"
requirements-completed: [PRT-01, PRT-02]
duration: 55min
completed: 2026-12-11
status: complete
---

# Phase 16 Plan 07: Pay print jobs from history, confirm final price, pay-later notice Summary

**Students can pay a print job from its history row, jump to its payment or transaction, accept a staff-set final price and acknowledge a pay-later agreement, and the print form now reads like the web with no counter-cash wording.**

## What was built

- **Task 1 (tracer), 2565f32:** `PrintingHistoryScreen` takes `onOpenPaymentResult` and `onOpenTransactions`. It opens with `refreshPrintHistory()` (sync then load) and receipts, using `orNullOnFailure` so cancellation propagates. Payment options load for rows with `printPayTarget` only, four at a time through `loadUnpaidPaymentOptions` (made `internal`), and rerun when the set of payable ids changes. Each row shows `PaymentActionSection(kind = Printing)` for those rows, "View payment" when `localPaymentId` is set and "View transaction" when `printReceiptId` is set. `DashboardScreen` passes both callbacks as call-site lambdas (`setTransactionsFilter` then open Transactions); it stays at 799 lines.
- **Task 2, 509ad8f:** `PrintPaymentSections.kt` with `PrintAnalysisSummary` (rows from the new `printBillRows`, collapsed "Page details", review note), `PrintReviewBlock`, `ConfirmFinalPriceDialog` (Accept ₱X, Saving…, single flight, mapped error) and `PayLaterNotice` (heading, bold balance, reason, agreed date, acknowledged sentence or checkbox plus "Confirm pay-later agreement"). History rows show Total and Due, the cash notice with "Pay cash at library counter" in bold, the success banner "Price accepted. Payment options are now available.", a 30-second `LiveRefresh` without sync, and the footer "Your online and onsite payment records are in Transactions." linking to Transactions. `printBillRows`, `PRINT_REVIEW_NOTE` (curly apostrophe) and `printPayTarget` have tests.
- **Task 3, 3786be6:** print form header "Upload a PDF or DOCX for automatic page pricing.", price line `{sheets} sheets · {printable file}` plus `· Converted for printing` when the name changed, `PrintAnalysisSummary` under the price, no payment-method picker, all three counter-cash strings removed. Preview rows now use numeric ids (301 to 309) for every state; payable rows have seeded Printing payment options. Previews added: history dark, Confirm final price (light, dark), price breakdown (light, dark).

## Verification

- `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug`: 722 tests per variant (719 before, +3 in `PrintingPaymentRulesTest`), 0 failures.
- Task 1 and Task 2 targeted commands and all plan greps passed; `preview-print-1` and `at the library counter` are gone from their files.
- Pixel_5 (emulator-5554, camera-less) captures in `build/uishots/phase16/` (PrintHistory light, dark, 1.3x with scrolls, PrintConfirm light, dark, 1.3x, PrintSummary light and dark, PrintService light; not committed) were all read: verbatim copy, payment badge before job badge, bold cash notice, pay-later checkbox and button legible in dark, breakdown aligned, nothing clipped at 1.3x.
- No sign-in, no credentials, no request to production (signed-out preview repository; accept-price, acknowledge and payment calls were never run live).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Dialog buttons low contrast in dark mode**
- **Found during:** Task 3 capture review
- **Issue:** default `TextButton` content colour (brand blue) on the dark dialog surface was hard to read.
- **Fix:** Close and Accept buttons use `linkInk()`.
- **Files modified:** `PrintPaymentSections.kt`
- **Commit:** 3786be6

**2. [Rule 1 - Bug] "Receipts" and "Requests" headings invisible in dark mode**
- **Found during:** Task 3 capture review
- **Issue:** the two `titleMedium` headings had no colour and rendered black on the dark background (pre-existing, on the screen being reworked).
- **Fix:** `color = onSurface` on both; the Transactions footer sits in its own list item above Receipts for spacing.
- **Files modified:** `PrintingHistoryScreen.kt`
- **Commit:** 3786be6

### Other plan adjustments (not defects)

- Total and Due were added to the shared `PrintQueueCard` (`PrintingServiceScreen.kt`, committed in Task 2), so the print service queue also reads "Total ₱X" and "Due ₱Y"; the plan listed that file only for Task 3.
- Preview fixtures and the new previews are in a new `PrintingPreviews.kt` (like `ParityPreviews.kt`) instead of growing `ScreenPreviews.kt`; only the history dark variant was added there. `PreviewScaffold.kt` calls `previewPrintRequests()`.
- No `PrintingServiceQuotePreview`: the form keeps its quote in local state, so a quote cannot be injected. The breakdown is covered by `PrintAnalysisSummaryPreview`; the sheets line was not captured.
- When a quote needs review but carries no price breakdown, the form shows `PRINT_REVIEW_NOTE` as plain text so the note is never lost.
- Plan teardown (`pm clear`, `adb emu kill`) was not run: emulator-5554 was already running and is not ours (project rule). `font_scale` is 1.0, night mode auto, `/sdcard/s.png` removed; the debug APK was reinstalled over the existing install.

## Known Stubs

None. Preview rows exist only in `ui/preview/`.

## Threat Flags

None. No new endpoint or storage. T-16-17 (busy flags, list reload after every attempt, server version check), T-16-18 (`printPayTarget` accepts only positive numeric ids from eligible rows) and T-16-19 (fictional previews, captures in git-ignored `build/`) are mitigated as planned.

## Not verified

- Accept price, pay-later acknowledge and Pay were never run end to end against a live server (no production writes by rule); behaviour rests on 16-03/16-04 contract tests and the preview captures.
- The print form's sheets line and "Converted for printing" wording, the dialog error banner and the Saving…/Confirming… busy states were not captured.
- Tapping Pay, View payment, View transaction and the Transactions link was not driven on a device; navigation is call-site wiring in `DashboardScreen`.

## Self-Check: PASSED

- FOUND: PrintPaymentSections.kt, PrintingPreviews.kt
- FOUND commits: 2565f32, 509ad8f, 3786be6
