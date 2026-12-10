---
phase: "16"
slug: "printing-payment-transactions-and-refunds"
# status lifecycle: draft (seeded by plan-phase) → validated (set by validate-phase §6)
status: draft
nyquist_compliant: false
wave_0_complete: false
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
| PRT-01 | Review/pay-later DTO fields; exact `AcceptPriceBody` / `AcknowledgePayLaterBody` JSON; single-flight; reload after write | contract | `PrintingPaymentContractTest` | ❌ W0 | ⬜ pending |
| PRT-01 | `payLaterNoticeVisible`, `printPayEligible`, `printReviewState`; web copy constants; "cash at counter" print copy gone | unit | `PrintingPaymentRulesTest` | ❌ W0 | ⬜ pending |
| PRT-02 | History row eligibility matrix; `Due` only when Partially Paid; `View payment` only with `localPaymentId`; cash notice | unit | `PrintingPaymentRulesTest` | ❌ W0 | ⬜ pending |
| PRT-02 | Sync then `printing/requests`; sync failure does not block; unauthenticated makes 0 requests | contract | `PrintingPaymentContractTest` | ❌ W0 | ⬜ pending |
| PAY-04 | `transactions` query, paging, dedup, filter reset, late reply dropped, logout clears | contract | `TransactionsContractTest` | ❌ W0 | ⬜ pending |
| PAY-04 | Row labels, status chips, receipt target per kind | unit | `TransactionRowRulesTest` | ❌ W0 | ⬜ pending |
| PAY-04 | `loadPaymentRecordPdf` receipt-id route per kind (Printing receipt fix, never record/pdf); `loadReceiptPdf` record/pdf target for Transactions rows | contract | `PaymentRepositoryContractTest` (extend) | ✅ | ⬜ pending |
| PAY-06 | Refund amount regex/bounds, reason 10..500, control chars, labels | unit | `RefundRulesTest` | ❌ W0 | ⬜ pending |
| PAY-06 | refund-options; exact 5-key create body; `requestKey` reuse; error codes; withdraw `{version}` | contract | `RefundRequestContractTest` | ❌ W0 | ⬜ pending |
| PAY-06 | Rows with refund fields absent show no refund UI | unit | `TransactionsContractTest` / `PaymentEligibilityAndDtoTest` (extend) | ❌ W0 / ✅ | ⬜ pending |
| All | State cleared on logout/session end; error mapping; Payment result back target | unit | `LogoutClearsStateTest`, `UserFacingErrorsTest`, `PaymentResultContractTest`, `LibraryRepositoryFacadeTest` (extend) | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `app/src/test/java/com/example/stismartlib/PrintingPaymentRulesTest.kt` — PRT-01/PRT-02 rules and cash-copy gate
- [ ] `app/src/test/java/com/example/stismartlib/PrintingPaymentContractTest.kt` — PRT-01/PRT-02 contracts
- [ ] `app/src/test/java/com/example/stismartlib/TransactionsContractTest.kt` — PAY-04
- [ ] `app/src/test/java/com/example/stismartlib/TransactionRowRulesTest.kt` — PAY-04
- [ ] `app/src/test/java/com/example/stismartlib/RefundRulesTest.kt`, `RefundRequestContractTest.kt` — PAY-06
- [ ] Preview fixtures in `ui/preview/PreviewScaffold.kt` and `ScreenPreviews.kt`

Framework install: none (JUnit already configured).

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Screens render in light, dark and 1.3x font | PRT-01, PRT-02, PAY-04, PAY-06 | Compose visuals are not checked on the JVM | Pixel_5 via `PreviewActivity` per `.claude/skills/android-visual-verification/SKILL.md` |
| Production mounts transactions and refund routes, and runs the refund-capable ledger | PAY-04, PAY-06 | Needs Ethan's signed-in read-only GET; unauthenticated probes all return 401 | Ethan signs in with the test account; read-only GET `user/payments/transactions`; no submits, payments or refunds on production |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 180s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
