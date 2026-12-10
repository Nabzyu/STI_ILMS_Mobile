---
phase: 16-printing-payment-transactions-and-refunds
verified: 2026-12-11T12:00:00Z
status: human_needed
score: 5/6 must-haves verified
covered_files:
  - ".planning/phases/16-printing-payment-transactions-and-refunds/16-01-PLAN.md"
  - ".planning/phases/16-printing-payment-transactions-and-refunds/16-01-SUMMARY.md"
  - ".planning/phases/16-printing-payment-transactions-and-refunds/16-02-PLAN.md"
  - ".planning/phases/16-printing-payment-transactions-and-refunds/16-02-SUMMARY.md"
  - ".planning/phases/16-printing-payment-transactions-and-refunds/16-03-PLAN.md"
  - ".planning/phases/16-printing-payment-transactions-and-refunds/16-03-SUMMARY.md"
  - ".planning/phases/16-printing-payment-transactions-and-refunds/16-04-PLAN.md"
  - ".planning/phases/16-printing-payment-transactions-and-refunds/16-04-SUMMARY.md"
  - ".planning/phases/16-printing-payment-transactions-and-refunds/16-05-PLAN.md"
  - ".planning/phases/16-printing-payment-transactions-and-refunds/16-05-SUMMARY.md"
  - ".planning/phases/16-printing-payment-transactions-and-refunds/16-06-PLAN.md"
  - ".planning/phases/16-printing-payment-transactions-and-refunds/16-06-SUMMARY.md"
  - ".planning/phases/16-printing-payment-transactions-and-refunds/16-07-PLAN.md"
  - ".planning/phases/16-printing-payment-transactions-and-refunds/16-07-SUMMARY.md"
  - ".planning/phases/16-printing-payment-transactions-and-refunds/16-08-PLAN.md"
  - ".planning/phases/16-printing-payment-transactions-and-refunds/16-08-SUMMARY.md"
  - "app/src/main/java/dashboard/payments/RefundRequestDialog.kt"
  - "app/src/main/java/dashboard/payments/RefundRequestHistory.kt"
  - "app/src/main/java/dashboard/payments/TransactionsScreen.kt"
  - "app/src/main/java/dashboard/printing/PrintPaymentSections.kt"
  - "app/src/main/java/dashboard/printing/PrintingHistoryScreen.kt"
  - "app/src/main/java/data/PaymentRepository.kt"
  - "app/src/main/java/data/PaymentRules.kt"
  - "app/src/main/java/data/PrintingRepository.kt"
  - "app/src/main/java/data/PrintingRules.kt"
  - "app/src/main/java/data/RefundRules.kt"
  - "app/src/main/java/network/LibraryApi.kt"
covered_digest: "v4:sha256:37bdf8fa1131d8570066899c6c9abdf9258e1086d44b879f97d197730846b177"
behavior_unverified: 1
overrides_applied: 0
behavior_unverified_items:
  - truth: "The refund dialog holds one requestKey for its life, treats one busy flag as a single-flight lock, and cannot be dismissed while a request is in flight"
    test: "On a build with a refund-eligible test payment (production refunds are on; the test account has none today), open Request refund, submit with the network cut or throttled, then retry; also change the Transactions list (refresh) while the dialog is open"
    expected: "The retry reuses the same key (server returns the saved request, no duplicate); a second tap while Submitting is ignored; the dialog stays open and the request is not cancelled by the 30 s list refresh"
    why_human: "The repository tests prove a caller-supplied key is sent unchanged, but the UI-layer key retention, single-flight and dismiss lock are Compose state that no JVM test exercises. Review finding WR-01 also shows the dialog's lifetime is tied to list membership, and the list is swapped with clear() then addAll()"
human_verification:
  - test: "Request refund on a real, eligible payment"
    expected: "Request refund shows only on a row whose payment is refund-allowed; form, Review request (server quote), Submit refund request, then Request submitted; the new request appears under Refund requests with status, RR reference and Withdraw request while Pending"
    why_human: "The Pixel_5 test account has no refund-eligible payment, and no refund may be sent to production during verification (D-00b). Covered by RefundRequestContractTest, RefundRulesTest and previews only"
  - test: "Confirm final price and the pay-later notice on a matching print request"
    expected: "An Awaiting-confirmation request shows the price breakdown and Review final price; Accept shows 'Price accepted. Payment options are now available.' and Pay appears. A staff-approved pay-later request shows the notice, the checkbox and Confirm pay-later agreement"
    why_human: "No request on the test account was in those states, and price acceptance and acknowledgement are production writes. Covered by PrintingPaymentContractTest (exact bodies), PrintingPaymentRulesTest and previews only"
  - test: "Payment record PDF share from a Transactions row"
    expected: "Payment record downloads the server PDF for a Printing GCash payment and opens the share sheet; a Printing receipt row downloads the receipt PDF"
    why_human: "Needs a real succeeded Printing payment and the Android share sheet. Routing is unit tested (receiptPdfTarget, PaymentRepositoryContractTest) but the file download and share are not"
  - test: "Visual check of the new screens in dark mode and 1.3x font scale"
    expected: "Transactions, refund dialog, refund history, print history rows, final-price dialog and pay-later notice are readable with no clipping"
    why_human: "Plan 16-05, 16-06 and 16-07 recorded Pixel_5 preview captures in all three modes, but 16-VALIDATION.md device smoke ran at font scale 1.0 and automatic night mode only"
---

# Phase 16: Printing Payment, Transactions and Refunds Verification Report

**Phase Goal:** A student confirms final print prices and acknowledges staff-approved pay later as on the web, pays an unpaid print request, and sees every payment and refund request in one place
**Verified:** 2026-12-11
**Status:** human_needed
**Re-verification:** No, initial verification

Goal-backward result: the goal is achieved in code. All four requirements are implemented, wired from the drawer to the repository to the API, and covered by passing tests. No must-have failed. The status is `human_needed` because the refund flow, the final-price and pay-later flows and the Payment record share could not be exercised on a device (no matching data, and no production writes allowed), and four advisory review warnings from `16-REVIEW.md` remain unfixed.

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | SC1: A print request shows the web's final-price review ("Confirm final price") and the staff-approved pay-later notice the student acknowledges; the "cash at counter only" copy is gone | VERIFIED | `PrintPaymentSections.kt`: `PrintReviewBlock` (Pending: "Waiting for staff page review"; Awaiting confirmation: breakdown plus "Review final price"), `ConfirmFinalPriceDialog` (title "Confirm final price", calls `repository.acceptPrintPrice`), `PayLaterNotice` (gated by `payLaterNoticeVisible`, "I agree to pay the remaining balance.", `acknowledgePayLater`). Both rendered per row in `PrintingHistoryScreen.kt` (lines 95-104, 219). Repository `acceptPrice` / `acknowledgePayLater` in `PrintingRepository.kt` 245-270 send `AcceptPriceBody(version, amount)` and `AcknowledgePayLaterBody(version)` and reload via `reloadAfterWrite`. `PrintingPaymentContractTest.acceptPriceSendsExactBodyThenReloadsHistory` asserts keys `{version, amount}`, number version, string amount "12.50". `grep` for "cash at the counter / cash at counter" in `app/src/main` finds only the Fines screen's own web copy (not the print form). Print form header reads "Upload a PDF or DOCX for automatic page pricing." (`PrintingServiceScreen.kt:197`). No student path starts pay later (only acknowledge). |
| 2 | SC2: Printing history shows each request's payment state, and an unpaid request offers Pay through the Phase 15 flow | VERIFIED | `PrintingHistoryScreen.kt` 219-250: `printPayTarget(request)` feeds `PaymentActionSection(kind = PaymentKind.Printing, ...)` (the Phase 15 flow), plus `View payment` (only with `localPaymentId`), `View transaction` (only with `printReceiptId`), cash notice, and the Transactions footer. `printPayEligible` blocks Pending / Awaiting confirmation, Paid and Cancelled rows. History opens through `refreshPrintHistory` (sync, then GET) and live refresh calls `loadPrintHistory` only (no sync). `PrintingPaymentRulesTest` (11) and `PrintingPaymentContractTest` (10) pass. |
| 3 | SC3: A Transactions screen lists the student's payments with amount, status, date and receipt, like the web's `UserPaymentsPage` | VERIFIED | `TransactionsScreen.kt` (440 lines): header, Refresh, Need-to-pay links, All/Online/Onsite chips, debounced search, count line, rows with title, reference, Manila date, method, channel and status chips, amount, fee note, View status (payment id only), Payment record (`transactionReceiptTarget`), load more, empty and error states. Routed in `DashboardRoute.Transactions`, drawer item in `DashboardDrawerItems.kt:30`, composable in HEAD `DashboardScreen.kt:731`, Fines banner action (`FinesScreen.kt:157-159`), and PaymentResult "Back to Transactions" (`PaymentResultScreen.kt:239`). Data: `PaymentRepository.loadTransactions` / `loadMoreTransactions` hit `api/v1/user/payments/transactions` with a generation guard; `clear()` empties transactions on sign-out. `TransactionsContractTest` (9), `TransactionRowRulesTest` (11), `TransactionsNavigationTest` (5), `LogoutClearsStateTest` (8) re-run green in this verification. Device smoke on Pixel_5 with real data passed (16-VALIDATION.md). |
| 4 | SC4: A student can request a refund for an eligible payment and see each refund request's status on Transactions, like the web's `RefundRequestDialog` and refund request history | VERIFIED (code and tests; device flow in human verification) | `RefundRequestDialog.kt` (468 lines): `loadRefundOptions`, Review request fetches the server quote (`repository.loadRefundOptions(id, amount)`), `createRefundRequest(..., requestKey, priced.totalCentavos)`, saved step "Request submitted". `RefundRequestHistory.kt`: refund requests with status, Withdraw request (`withdrawRefundRequest(request.id, request.version)`) and collapsible refund history. Entry point only when `payment.refundRequestAllowed` (`TransactionsScreen.kt:392`); `PaymentResultScreen.kt` has no refund reference. `RefundRequestContractTest` (16) asserts exactly the five create keys, key reuse on retry, version-only withdraw body, reload after conflict, zero requests when signed out or ids invalid. `RefundRulesTest` (13) covers amount, reason length and control characters. |
| 5 | SC5: Read-only checks confirm production mounts the transactions and refund-request routes before they are wired; print submits, payments and refund requests are verified against the fake server and test mode only, never on production | VERIFIED | `COVERAGE.md` lists every Phase 16 route as INTEGRATE with server-source evidence (`origin/main` 34dac1a) and a production mount result (GETs MOUNTED, POSTs EVIDENCED by source, live bundle and a same-router signed-in GET) recorded in plan 16-04 before the first UI plan 16-05 (commit order confirms 59d5aaa precedes 4327e1a). `16-VALIDATION.md` records that the Pixel_5 smoke sent only sign-in, the approved best-effort sync and sign-out; no Pay, Request refund, Withdraw, Accept, Confirm or print submit was tapped. Production refunds recorded as "on". Every new test runs on `routedLibraryApi` with no real HTTP. |
| 6 | Plan truth: the refund dialog holds one `requestKey` for its life, one busy flag is the single-flight lock, and it cannot be dismissed while busy | PRESENT_BEHAVIOR_UNVERIFIED | Code is present and wired: `requestKey` is a `rememberSaveable` value (`RefundRequestDialog.kt:105`), busy lock and dismiss guard exist. The repository-level reuse test only shows a caller-supplied key is passed unchanged; no test exercises the Compose state. Review finding WR-01 shows the dialog is composed only while its row is found in a list that is swapped non-atomically. See Human Verification and Anti-Patterns. |

**Score:** 5/6 truths verified (1 present, behavior-unverified)

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `network/dto/PrintingDtos.kt`, `PaymentDtos.kt` | DTOs with review, pay-later, refund fields and exact bodies | VERIFIED | Exist; `AcceptPriceBody`, `AcknowledgePayLaterBody`, `RefundRequestBody`, `WithdrawRefundBody` used by the repositories and asserted by tests |
| `network/LibraryApi.kt` | Routes accept-price, pay-later/acknowledge, transactions, record/pdf, refund-options, refund-requests, withdraw | VERIFIED | All eight present (lines 268-293, 444-450) |
| `data/PrintingRules.kt` (82), `RefundRules.kt` (83), `PaymentRules.kt` (289) | Pure rules | VERIFIED | Substantive and used by screens and tests |
| `data/PrintingRepository.kt`, `PaymentRepository.kt` | Writes, loaders, state, clear | VERIFIED | Writes use `writeTarget` / `requireAuthenticated`, `reloadAfterWrite`, rethrow `CancellationException` |
| `dashboard/payments/TransactionsScreen.kt` (440), `RefundRequestDialog.kt` (468), `RefundRequestHistory.kt` (211) | Screens | VERIFIED | Substantive, wired, real data from repository state |
| `dashboard/printing/PrintPaymentSections.kt` (274), `PrintingHistoryScreen.kt` (387), `PrintingServiceScreen.kt` | Print review, pay later, history, copy | VERIFIED | As above |
| `COVERAGE.md`, `16-VALIDATION.md`, `REQUIREMENTS.md` | Evidence and traceability | VERIFIED | Present; four IDs checked and mapped to Phase 16 "Complete" |
| Six test classes plus `TransactionsNavigationTest` | Contract and rules tests | VERIFIED | 10, 11, 9, 11, 13, 16, 5 tests; all re-run green in this verification |

### Key Link Verification

| From | To | Via | Status |
|------|----|-----|--------|
| Drawer item "Transactions" | `TransactionsScreen` | `DashboardDrawerItems.kt:30` -> `DashboardRoute.Transactions` -> HEAD `DashboardScreen.kt:731` | WIRED |
| `TransactionsScreen` | `PaymentRepository.loadTransactions` / `loadMoreTransactions` | `repository.*` through the `LibraryRepository` facade | WIRED |
| `TransactionsScreen` | `RefundRequestDialog` | `refundForId` -> row lookup -> dialog | WIRED (see WR-01) |
| `RefundRequestDialog` | `createRefundRequest` / `loadRefundOptions` | direct repository calls | WIRED |
| `RefundRequestHistory` | `withdrawRefundRequest` | confirm dialog -> repository | WIRED |
| `PrintingHistoryScreen` | `PaymentActionSection` (Phase 15) | `printPayTarget` | WIRED |
| `PrintingHistoryScreen` | Transactions | `onOpenTransactions(receiptNumber)` sets the filter search, then opens the route (HEAD `DashboardScreen.kt:718`) | WIRED |
| `ConfirmFinalPriceDialog` / `PayLaterNotice` | `acceptPrintPrice` / `acknowledgePayLater` | repository facade -> `PrintingRepository` | WIRED |
| `PaymentResultScreen` | Transactions | "Back to Transactions" | WIRED |
| Fines "How to pay" banner | Transactions | `onOpenTransactions` action | WIRED |

### Data-Flow Trace (Level 4)

| Artifact | Data variable | Source | Real data | Status |
|----------|---------------|--------|-----------|--------|
| `TransactionsScreen` | `repository.transactions` | `ApiClient.api.paymentTransactions(...)` mapped by `toPaymentTransaction()` | Yes (device smoke showed real rows) | FLOWING |
| `RefundRequestHistory` | `payment.refundRequests`, `payment.refunds` | the transactions reply's payment object | Yes (keys confirmed present by the signed-in read-only GET) | FLOWING |
| `RefundRequestDialog` | `options`, quote | `loadRefundOptions` -> GET refund-options | Yes, server quote only; no device-side fee math | FLOWING |
| `PrintingHistoryScreen` | `history` | `refreshPrintHistory` -> `printing/requests` with the widened fields | Yes | FLOWING |
| `PayLaterNotice`, `PrintReviewBlock` | `request.deferred*`, `pricingSnapshot`, `pageFindings` | same print request row | Yes (mapping tested by `fullRowParsesEveryPaymentField`) | FLOWING |

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Phase 16 test classes pass | `./gradlew :app:testDebugUnitTest --tests "...Transactions*" "...Refund*" "...PrintingPayment*" "...TransactionRowRulesTest" "...LogoutClearsStateTest"` | BUILD SUCCESSFUL; 8 result files, 83 tests, 0 failures, 0 errors | PASS |
| Full suite | Regression gate run earlier by the orchestrator: `testDebugUnitTest` and `testReleaseUnitTest`, 722 each, 0 failures | not re-run here | PASS (reported) |

### Probe Execution

SKIPPED: the phase declares no `probe-*.sh` scripts.

### Requirements Coverage

| Requirement | Source plans | Description | Status | Evidence |
|-------------|--------------|-------------|--------|----------|
| PRT-01 | 16-01, 16-04, 16-07, 16-08 | Final-price review and staff-approved pay-later notice; "cash at counter only" copy gone | SATISFIED (device flow in human verification) | Truth 1 |
| PRT-02 | 16-01, 16-04, 16-07, 16-08 | History shows payment state; unpaid request offers Pay | SATISFIED | Truth 2 |
| PAY-04 | 16-02, 16-04, 16-05, 16-08 | Transactions screen with amount, status, date, receipt | SATISFIED | Truth 3 |
| PAY-06 | 16-03, 16-04, 16-06, 16-08 | Request a refund for an eligible payment and see request status on Transactions | SATISFIED (device flow in human verification) | Truth 4 |

All four IDs in the phase brief appear in at least one plan's `requirements:` frontmatter and in REQUIREMENTS.md (traceability rows 265, 267, 269, 270, all "Phase 16 / Complete"). No other REQUIREMENTS.md row maps to Phase 16, so there are no orphaned requirements. Housekeeping: the ROADMAP phase-list line for Phase 16 (line 30) still shows an unchecked box although the detail section reports 8/8 plans executed.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| none | - | TBD / FIXME / XXX / TODO / HACK, `!!`, raw `Color(0x...)` in the Phase 16 source files | - | Clean |
| `TransactionsScreen.kt` / `PrintingHistoryScreen.kt`, `PaymentRepository.kt:171-172`, `PrintingRepository.kt:111-112` | 276-278 / 95-104 | Dialogs live only while their row is found in a list replaced by `clear()` then `addAll()` (review WR-01), still present at HEAD | Warning | A recomposition between the two writes can dispose the refund or final-price dialog, cancel an in-flight write and drop the saved `requestKey`. Narrow window; the server's pending-request guard limits the damage |
| `RefundRequestDialog.kt` | 105, 171-185 | `requestKey` is a `val`, so it is reused after the student edits the amount or reason (review WR-02) | Warning | Edited retry after a failure likely returns `REFUND_REQUEST_CONFLICT` whose copy points to a saved request the dialog cannot open |
| `PaymentRepository.kt` | 148-153 | `loadTransactions` checks `isAuthenticated` before the lock and writes `transactionsFilter` without re-checking the account (review WR-03) | Warning | After sign-out the previous account's search text can be written back and pre-fill the next account's Transactions search. Not a data leak of rows (rows are cleared and the generation guard drops late replies) |
| `RefundRequestDialog.kt` | 209, 281 | Server `refundRequestReason` shown without the sanitizer (review WR-04) | Warning | A misbehaving server or proxy page could reach an error banner |
| `PaymentRepository.kt:250,265`, `PrintingRules.kt:36-37`, `PrintingHistoryScreen.kt:145,262,282`, `TransactionsScreen.kt:392` | - | Review IN-01, IN-03, IN-04, IN-05 | Info | Wrong copy on unreachable branches, Due overstated when `balance` is null, pre-existing missing CancellationException rethrow, redundant `== true` |

No blocker anti-patterns. None of the four warnings makes a roadmap success criterion false, which is why they are warnings and not gaps. They are the reason truth 6 stays PRESENT_BEHAVIOR_UNVERIFIED and are recommended for a follow-up fix before the milestone closes.

### Human Verification Required

#### 1. Request refund on a real, eligible payment

**Test:** Sign in with a test account that has a refund-eligible payment (production has refunds on). Open Transactions, tap Request refund, complete the form, Review request, Submit refund request.
**Expected:** The server quote is shown; "Request submitted" appears; the request is listed with status and RR reference; Withdraw request works while Pending; a retry after a network error does not create a duplicate.
**Why human:** The Pixel_5 test account had no eligible payment and no refund may be sent to production during verification.

#### 2. Confirm final price and the pay-later notice

**Test:** On a print request that staff moved to Awaiting confirmation, tap Review final price and Accept; on a staff-approved pay-later request, tick the checkbox and Confirm pay-later agreement.
**Expected:** "Price accepted. Payment options are now available." then Pay appears; the pay-later row switches to "You acknowledged this balance. It remains payable."
**Why human:** No matching request existed, and both calls are production writes. Bodies and reload behavior are test-covered.

#### 3. Payment record PDF share

**Test:** Tap Payment record on a succeeded Printing GCash row and on a row with a receipt.
**Expected:** The share sheet opens with a readable PDF named from the reference.
**Why human:** Needs real succeeded data and the Android share sheet.

#### 4. Dark mode and 1.3x font scale on the new screens

**Test:** Open Transactions, the refund dialog, print history with review and pay-later states in dark mode at 1.3x font.
**Expected:** No clipping; chips, badges and links are readable.
**Why human:** Plan captures were preview-based; the final device smoke ran at scale 1.0 with automatic night mode.

### Gaps Summary

No gaps. The phase goal is achieved in code: the four requirements are implemented, reachable from the drawer, Fines, Payment result and Printing history, and backed by 83 phase tests re-run green plus a 722-test suite reported green for both variants. The remaining work is device confirmation of flows that need data or production writes, plus the four advisory review warnings (WR-01 to WR-04), which should be scheduled as a small follow-up fix.

---

_Verified: 2026-12-11_
_Verifier: Claude (gsd-verifier)_
