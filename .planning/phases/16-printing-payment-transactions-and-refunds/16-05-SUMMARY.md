---
phase: 16-printing-payment-transactions-and-refunds
plan: 05
subsystem: ui
tags: [transactions, compose, navigation, receipts, paging, previews]
requires:
  - phase: 16-printing-payment-transactions-and-refunds
    provides: 16-02 Transactions data layer (list, cursor, filter, loadReceiptPdf, row copy rules)
  - phase: 16-printing-payment-transactions-and-refunds
    provides: 16-04 production gate (transactions and record/pdf routes MOUNTED, clean UI baseline)
provides:
  - Transactions screen with drawer entry after Fines, web header and toolbar, rows, receipts, paging and refresh
  - paymentResultParentRoute so the drawer highlights where a payment result was opened from
  - PaymentResult Back to Transactions / Back to printing links and a Fines "Transactions" banner action
  - Seeded Transactions previews and Pixel_5 captures in light, dark and 1.3x font
affects: [16-06, 16-07]
commits: 3
actuals:
  tokens: 7600
  tasks: 3
  commits: 3
plan_head_before: 59d5aaac8cc4128670dcafae91ae8d42395b3d15
plan_head_after: 947944cb72db63759e7611485e669e1519a2fe93
tech-stack:
  added: []
  patterns:
    - "Screen swallows loader exceptions because the repository already recorded a user-facing transactionsError; cancellation always rethrown"
    - "Search debounce through LaunchedEffect(searchText) that compares to repository.transactionsFilter.search, so Clear filters sets the filter first and causes no second load"
key-files:
  created:
    - app/src/main/java/dashboard/payments/TransactionsScreen.kt
    - app/src/test/java/com/example/stismartlib/TransactionsNavigationTest.kt
  modified:
    - app/src/main/java/dashboard/DashboardRoute.kt
    - app/src/main/java/dashboard/DashboardDrawerItems.kt
    - app/src/main/java/dashboard/DashboardScreen.kt
    - app/src/main/java/dashboard/payments/PaymentResultScreen.kt
    - app/src/main/java/dashboard/account/FinesScreen.kt
    - app/src/main/java/ui/preview/PreviewScaffold.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt
    - app/src/test/java/com/example/stismartlib/FacultyParityTest.kt
key-decisions:
  - "Chips use a horizontally scrolling Row, not FlowRow, because FlowRow is known to crash on this project's resolved foundation version"
  - "Refresh transactions is a labelled link (icon plus text) instead of a lone icon, after the first capture showed an unexplained icon on its own row"
  - "Row dates use formatManilaDateTime; formatDateMedium left raw ISO timestamps unformatted"
  - "DashboardScreen got a private backToOrOpen helper so three back callbacks stay one line each; the file is 794 lines, 6 under the soft ceiling"
requirements-completed: [PAY-04]
duration: 55min
completed: 2026-12-11
status: complete
---

# Phase 16 Plan 05: Transactions screen Summary

**Students get a Transactions screen (drawer entry after Fines) with the web's filters, search, rows, receipt PDFs, Load more and 30 s refresh, plus the Back to Transactions / Back to printing links Phase 15 deferred.**

## What was built

- **Task 1 (tracer), 4327e1a:** `DashboardRoute.Transactions`, pure `paymentResultParentRoute`, drawer item between Fines and Clearance, drawer highlight that follows where PaymentResult was opened from, and a first `TransactionsScreen` listing page 1 with `syncFirst = true`. `FacultyParityTest.drawerKeepsItsOrder` updated; `TransactionsNavigationTest` added (drawer position for student and faculty, parent-route table).
- **Task 2, b6efe90:** full toolbar: "Refresh transactions", "Need to pay a bill?" links, All transactions / Online / Onsite chips, "Search reference or service" (120 max, 250 ms debounce), count line. Rows show icon, title, reference, date and method, channel and status badges, amount and fee note; "View status" only when a payment exists and opens `payment.paymentId`; "Payment record" only when `transactionReceiptTarget` is non-null, one download at a time, "Downloading…" while busy, error on that row only. Empty ("No transactions yet." / "No matching transactions."), error with "Try again", Load more, pull to refresh, `LiveRefresh` every 30 s on the loaded pages without sync. `transactionPdfFileName` keeps letters, digits and hyphens. PaymentResult gets "Back to Transactions" on top and `paymentResultBackLabel` at the bottom ("Back to printing" for Printing, else "Back to library fines"); Fines "How to pay" banner gains a "Transactions" action.
- **Task 3, 947944c:** `previewTransactions()` (three fictional rows, total 14, Load more visible), previews `TransactionsScreenPreview`, `TransactionsScreenDarkPreview`, `TransactionsEmptyPreview`, `TransactionsNoMatchPreview`, `PaymentResultFromPrintingPreview` (+ Dark). Pixel_5 captures read in light, dark and 1.3x; two defects fixed and recaptured (see deviations).

## Verification

- `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest`: Debug 716 tests, Release 716 tests, 0 failures, 0 skipped (711 before; +5 in `TransactionsNavigationTest`).
- Targeted Task 1 and Task 2 commands passed; verbatim-string greps pass; `grep "Request refund"` in PaymentResultScreen is 0; `row.id` appears only as the list key and per-row download state.
- `wc -l DashboardScreen.kt` = 794 (< 800).
- Captures in `build/uishots/phase16/` (not committed): Transactions light, dark, 1.3x, scrolled light and 1.3x (rows 2 and 3, Load more), Empty, No match, PaymentResult from printing light, dark, 1.3x and scrolled bottoms ("Back to printing"). All were opened and read: copy verbatim, link ink and badges legible in dark, no clipping at 1.3x, distinct file sizes.
- No sign-in, no credentials, no request to production (signed-out preview repository).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Raw ISO timestamp shown as the row date**
- **Found during:** Task 3 capture review
- **Issue:** `formatDateMedium` falls back to the raw string for `2026-12-09T09:00:00.000Z`, so rows showed an unformatted timestamp.
- **Fix:** rows use `formatManilaDateTime` (the Fines screen's choice for server timestamps).
- **Files modified:** TransactionsScreen.kt
- **Commit:** 947944c

**2. [Rule 1 - UX] Lone refresh icon**
- **Found during:** Task 3 capture review
- **Issue:** the plan's icon-only refresh action sat alone on a row with no visible meaning.
- **Fix:** icon plus the visible text "Refresh transactions" as a 48 dp link.
- **Commit:** 947944c

**3. [Rule 3 - Blocking-adjacent] Back to printing when the student came from the service page**
- `backToOrOpen` pops to PrintingHistory, else to PrintingService if stacked, else opens PrintingService, so no duplicate Printing screen is pushed. The plan only named the history route and the fallback.

Teardown deviation: the emulator (`emulator-5554`, Pixel_5, up since the previous evening) was already running and was not started by this run, so `adb emu kill` and `pm clear` were skipped to avoid stopping someone else's process or wiping an app session. `font_scale` was reset to 1.0, `uimode night` to auto, `/sdcard/s.png` removed and the app force-stopped.

## Notes for Ethan and the orchestrator

- `.planning/STATE.md` untouched. PAY-04 marked complete in REQUIREMENTS.md.
- `DashboardScreen.kt` is 794 lines; plan 16-07 adds about 6, so it must keep to the same one-line call-site style or move another block out.
- Transactions first open triggers one sync plus load; the first `LiveRefresh` tick is skipped until that load finishes so the page is not fetched twice.
- Not exercised on a signed-in device: real list loading, filter/search against production, and an actual PDF share. Ethan's own signed-in smoke should cover "Payment record" on a Printing and a Fine row.
- Printing a Fine/Other row's "Payment record" relies on the receipt-id routing from 16-02; rows with a payment but no receipt id show no Payment record button (the web's preview-printing exception is not ported, since the server preview path is not in use for students).

## Known Stubs

None. Preview seeds are fictional and only reachable from `@Preview` functions.

## Threat Flags

None. T-16-11 mitigated by `transactionPdfFileName` (tested with a `../` reference); T-16-12 by using only `payment.paymentId` for navigation and server receipt ids for downloads; T-16-13 by fictional seeds and the signed-out preview repository.

## Self-Check: PASSED

Created files present (TransactionsScreen.kt, TransactionsNavigationTest.kt); commits 4327e1a, b6efe90, 947944c are ancestors of HEAD.
