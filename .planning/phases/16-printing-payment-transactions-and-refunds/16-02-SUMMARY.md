---
phase: 16-printing-payment-transactions-and-refunds
plan: 02
subsystem: payments
tags: [transactions, paging, retrofit, receipts, contract-tests, kotlin]
requires:
  - phase: 16-printing-payment-transactions-and-refunds
    provides: 16-01 payment sync helpers and the PaymentRepository test harness
  - phase: 15-online-payments
    provides: PaymentRepository, PaymentRecord, downloadPdf, routedLibraryApi harness
provides:
  - paged, filtered Transactions list state on PaymentRepository (list, cursor, total, filter, error) with facade delegates
  - loadTransactions (optional sync first), loadMoreTransactions, setTransactionsFilter
  - receiptPdfTarget and loadReceiptPdf, one PDF routing for Transactions rows and payment records
  - pure row copy rules (title, status, fee note, count label)
affects: [16-04, 16-05]
actuals:
  tokens: 14500
  tasks: 3
  commits: 3
plan_head_before: 55bcaa5bfdfbbcfb553b3b430686e8fa87ad066c
plan_head_after: 8e3910b1b15bad40e7880d644656e7eb66253278
tech-stack:
  added: []
  patterns:
    - "Generation counter guards list-replacing loads, on top of auth.tracked's account check"
    - "One sealed ReceiptPdfTarget chosen from server kind and receipt id; the row id is never used"
key-files:
  created:
    - app/src/test/java/com/example/stismartlib/TransactionsContractTest.kt
    - app/src/test/java/com/example/stismartlib/TransactionRowRulesTest.kt
  modified:
    - app/src/main/java/network/dto/PaymentDtos.kt
    - app/src/main/java/network/LibraryApi.kt
    - app/src/main/java/data/models/PaymentModels.kt
    - app/src/main/java/data/PaymentRules.kt
    - app/src/main/java/data/PaymentRepository.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt
    - app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt
key-decisions:
  - "loadPaymentRecordPdf routes through receiptPdfTarget with payment = null, so the Phase 15 path never reaches record/pdf before the 16-04 production check"
  - "transactionsFilter's private setter carries @JvmName(assignTransactionsFilter) because setTransactionsFilter(filter) normalizes input and would otherwise clash on the JVM"
  - "Transactions loaders rethrow errors after recording transactionsError, like the other list loaders; screens catch"
status: complete
---

# Phase 16 Plan 02: Transactions data layer Summary

Paged and filtered Transactions list in PaymentRepository (replace on filter change, load more with id dedupe, stale and post-sign-out replies dropped, sync only on request) plus one receipt-PDF routing that also fixes the Phase 15 Printing record download.

## What was built

- **Task 1 (tracer), 34d9731:** `TransactionDto`, `TransactionsPaginationDto`, `TransactionsPageDto`, the `paymentTransactions` route, `PaymentTransaction` and `TransactionFilter` (with `key`). `PaymentRepository` holds `transactions`, `transactionsCursor`, `transactionsTotal`, `transactionsFilter`, `transactionsError`; `loadTransactions` runs through `auth.tracked` with a generation guard, and `clear()` resets everything. Facade delegates and `applyPreviewTransactions` added. Tests cover the exact first-page query, Online and Onsite mapping, signed-out zero requests and logout reset.
- **Task 2, 0aa2ba0:** `transactionPageCount` (Long arithmetic, limit fallback 12) and `normalizedTransactionFilter` (unknown channel to all, search cut to 120). `loadMoreTransactions` appends only while the cursor has more pages for the current filter, drops repeated ids, discards replies when the generation or cursor moved, and never syncs. Latch tests cover a slower older load and a reply after logout. `LogoutClearsStateTest.guardFindsTheRepositoryState` names the three new fields.
- **Task 3, 8e3910b:** `ReceiptPdfTarget` (PrintReceipt, FineReceipt, ServiceChargeReceipt, PaymentRecordPdf), `receiptPdfTarget`, `transactionReceiptTarget`, the `paymentRecordPdf` route, `loadReceiptPdf`, and the row copy rules. `loadPaymentRecordPdf` now routes a Printing receipt to `printing/receipts/{id}/pdf` (it used the fines route before) and throws with no request when there is no receipt id.

## Verification

`./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest`: Debug 683 tests, Release 683 tests, 0 failures, 0 skipped (661 before). New: `TransactionsContractTest` 9, `TransactionRowRulesTest` 11, `PaymentRepositoryContractTest` +2. `LogoutClearsStateTest`, `LibraryRepositoryFacadeTest`, `PagingTest`, `PaymentResultContractTest` green. No production requests were made.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] JVM signature clash on setTransactionsFilter**
- **Found during:** Task 2
- **Issue:** the property's private Kotlin setter and the planned `fun setTransactionsFilter(filter)` compile to the same JVM method.
- **Fix:** `@JvmName("assignTransactionsFilter")` on the private setter.
- **Files modified:** app/src/main/java/data/PaymentRepository.kt
- **Commit:** 0aa2ba0

Otherwise the plan was executed as written. The one tracer step differed only in that the inline page-count math was replaced by the tested rule in Task 2, as planned.

Notes for the orchestrator:
- `.planning/STATE.md` was not touched (orchestrator owns it).
- `PAY-04` is not marked complete in REQUIREMENTS.md: this plan delivers the data layer only; the Transactions screen arrives in plan 16-05.
- `PaymentResultScreen.kt` is dirty with Ethan's work and was not touched; the `loadPaymentRecordPdf` signature is unchanged, so it still compiles.
- A first Gradle run crashed the daemon ("disappeared unexpectedly"); a plain rerun passed with no code change.
- Commit trailer uses `Claude Sonnet 5.5` (the attribution this session gave).

## Known Stubs

None. The new state has no screen yet by design; plan 16-05 renders it. `paymentRecordPdf` has no UI caller until 16-05, after the 16-04 gate.

## Threat Flags

None. T-16-04 (cross-account leak) mitigated by `auth.tracked`, the generation guard, `clear()` and the latch tests; T-16-05 by `receiptPdfTarget` (kind and server ids only, Printing ids range-checked, UUID check); T-16-06 by sync only when `syncFirst` is true, contract-tested.

## Self-Check: PASSED

Created and modified files verified present; commits 34d9731, 0aa2ba0, 8e3910b are ancestors of HEAD.
