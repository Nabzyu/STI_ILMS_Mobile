---
phase: "16"
slug: "printing-payment-transactions-and-refunds"
# status lifecycle: draft (seeded by plan-phase) → validated (set by validate-phase §6)
status: draft
nyquist_compliant: true
wave_0_complete: true
created: "2026-12-10"
---

# Phase 16 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution. Source: `16-RESEARCH.md` § Validation Architecture.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4.13.2 on the JVM; fake server via `routedLibraryApi` + `FakeSessionStore` (`app/src/test/java/com/example/stismartlib/support/TestDoubles.kt`) |
| **Config file** | `app/build.gradle.kts` (release host unit tests enabled) |
| **Quick run command** | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.Transactions*" --tests "com.example.stismartlib.Refund*" --tests "com.example.stismartlib.PrintingPayment*" --tests "com.example.stismartlib.LogoutClearsStateTest" --console=plain` |
| **Full suite command** | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` (baseline after Phase 15: 637 tests per variant) |
| **Estimated runtime** | ~180 seconds full suite |

---

## Sampling Rate

- **After every task commit:** the targeted `--tests` for the touched area, plus `LogoutClearsStateTest` whenever repository state changes
- **After every plan wave:** full suite command
- **Before `/gsd-verify-work`:** full suite green on debug and release, plus the Pixel_5 visual matrix with zero production writes
- **Max feedback latency:** 180 seconds

---

## Per-Task Verification Map

Filled in by the planner and executor per plan; the requirement-to-test map is:

| Requirement | Behavior | Test Type | Test file | File Exists | Status |
|-------------|----------|-----------|-----------|-------------|--------|
| PRT-01 | Review/pay-later DTO fields; exact `AcceptPriceBody` / `AcknowledgePayLaterBody` JSON; single-flight; reload after write | contract | `PrintingPaymentContractTest` | ✅ | ✅ green |
| PRT-01 | `payLaterNoticeVisible`, `printPayEligible`, `printReviewState`; web copy constants; "cash at counter" print copy gone | unit | `PrintingPaymentRulesTest` | ✅ | ✅ green |
| PRT-02 | History row eligibility matrix; `Due` only when Partially Paid; `View payment` only with `localPaymentId`; cash notice | unit | `PrintingPaymentRulesTest` | ✅ | ✅ green |
| PRT-02 | Sync then `printing/requests`; sync failure does not block; unauthenticated makes 0 requests | contract | `PrintingPaymentContractTest` | ✅ | ✅ green |
| PAY-04 | `transactions` query, paging, dedup, filter reset, late reply dropped, logout clears | contract | `TransactionsContractTest` | ✅ | ✅ green |
| PAY-04 | Row labels, status chips, receipt target per kind | unit | `TransactionRowRulesTest` | ✅ | ✅ green |
| PAY-04 | `loadPaymentRecordPdf` receipt-id route per kind (Printing receipt fix, never record/pdf); `loadReceiptPdf` record/pdf target for Transactions rows | contract | `PaymentRepositoryContractTest` (extend) | ✅ | ✅ green |
| PAY-06 | Refund amount regex/bounds, reason 10..500, control chars, labels | unit | `RefundRulesTest` | ✅ | ✅ green |
| PAY-06 | refund-options; exact 5-key create body; `requestKey` reuse; error codes; withdraw `{version}` | contract | `RefundRequestContractTest` | ✅ | ✅ green |
| PAY-06 | Rows with refund fields absent show no refund UI | unit | `TransactionsContractTest` / `PaymentEligibilityAndDtoTest` (extend) | ✅ | ✅ green |
| All | State cleared on logout/session end; error mapping; Payment result back target | unit | `LogoutClearsStateTest`, `UserFacingErrorsTest`, `PaymentResultContractTest`, `LibraryRepositoryFacadeTest` (extend) | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `app/src/test/java/com/example/stismartlib/PrintingPaymentRulesTest.kt` — PRT-01/PRT-02 rules and cash-copy gate
- [x] `app/src/test/java/com/example/stismartlib/PrintingPaymentContractTest.kt` — PRT-01/PRT-02 contracts
- [x] `app/src/test/java/com/example/stismartlib/TransactionsContractTest.kt` — PAY-04
- [x] `app/src/test/java/com/example/stismartlib/TransactionRowRulesTest.kt` — PAY-04
- [x] `app/src/test/java/com/example/stismartlib/RefundRulesTest.kt`, `RefundRequestContractTest.kt` — PAY-06
- [x] Preview fixtures in `ui/preview/PreviewScaffold.kt` and `ScreenPreviews.kt`

Framework install: none (JUnit already configured).

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Screens render in light, dark and 1.3x font | PRT-01, PRT-02, PAY-04, PAY-06 | Compose visuals are not checked on the JVM | Pixel_5 via `PreviewActivity` per `.claude/skills/android-visual-verification/SKILL.md` |
| Production mounts transactions and refund routes, and runs the refund-capable ledger | PAY-04, PAY-06 | Needs Ethan's signed-in read-only GET; unauthenticated probes all return 401 | Ethan signs in with the test account; read-only GET `user/payments/transactions`; no submits, payments or refunds on production |

---

## Plan 16-08 Results (2026-12-11)

Pass or fail only. No names, receipt numbers or account ids recorded.

| Check | Result |
|-------|--------|
| `testDebugUnitTest` | pass, 722 tests, 0 failures, 0 skipped |
| `testReleaseUnitTest` | pass, 722 tests, 0 failures, 0 skipped |
| `assembleDebug` | pass |
| Print form has none of the old counter-cash wording | pass |
| No raw hex colour in the four new Phase 16 screen files | pass |
| No non-null assertion in the six new Phase 16 source files | pass |
| `PaymentResultScreen.kt` offers no refund entry point | pass |
| Debug app installed on Pixel_5, reaches sign-in | pass |

Production mount results, copied from COVERAGE.md (plan 16-04 gate, not re-checked here):

| COVERAGE row | Production mount |
|--------------|------------------|
| `GET user/payments/transactions` | MOUNTED (signed-in GET 200) |
| `GET user/payments/{id}/refund-options` | MOUNTED (404 PAYMENT_NOT_FOUND) |
| `POST user/payments/{id}/refund-requests` | EVIDENCED (source, live bundle, payments router answers) |
| `POST user/payments/refund-requests/{id}/withdraw` | EVIDENCED (same) |
| `POST printing/requests/{id}/accept-price` | EVIDENCED (source, live bundle, printing router answers) |
| `POST printing/requests/{id}/pay-later/acknowledge` | EVIDENCED (same) |
| `GET user/payments/{id}/record/pdf` | MOUNTED (404 PAYMENT_NOT_FOUND) |
| `GET printing/receipts/{id}/pdf` | MOUNTED (in use since Phase 13/15) |
| `POST user/payments/sync` | MOUNTED (in use since Phase 13/15) |
| `GET printing/requests` | MOUNTED (signed-in GET 200, review fields present) |

Production refunds: on

Sync choice: Ethan approved the best-effort `POST user/payments/sync` (sync ok=yes), relayed through the coordinator. Ethan signed in himself; Claude typed no credentials.

Device smoke on Pixel_5, signed in by Ethan, taps limited to drawer, chips, search, back, View history and scroll:

| Screen | Result |
|--------|--------|
| Drawer lists Transactions and Printing service | pass |
| Transactions renders real data (title, Refresh, chips, search, count line, rows with amount, fee note and status chips) | pass |
| Chips All transactions, Online, Onsite filter the list and the count line | pass |
| Search narrows the list | pass |
| Scroll to the end of the Online list (3 rows, so no Load more control was offered) | pass |
| No refund button seen on the Online rows viewed (no row looked eligible) | pass |
| Printing service form and Recent requests with View history | pass |
| Print history: request rows with payment and status chips, View payment on paid rows, Share invoice PDF, Transactions pointer, Receipts empty state | pass |
| Sign out through the drawer returns to the sign-in screen | pass |
| Font scale and night mode unchanged (1.0, auto) | pass |

Writes sent to production during the smoke: Ethan's sign-in, the approved best-effort payment sync, and the in-app sign-out. No Pay, View status, View payment, View transaction, Request refund, Withdraw request, Review final price, Accept, Confirm pay-later agreement, Cancel request, Payment record or print submit was tapped. Device screenshots were deleted.

Not exercised on the device: Request refund (the test account has no eligible payment), final-price confirmation and the pay-later notice (no matching request). Those flows are covered by the fake-server tests and the previews.

Wording change: approved by Ethan (relayed through the coordinator). REQUIREMENTS.md PRT-01 and PAY-06 and ROADMAP Phase 16 (phase list bullet, Goal, success criteria 1 and 4) now describe what the web does.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 180s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved (plan 16-08)
