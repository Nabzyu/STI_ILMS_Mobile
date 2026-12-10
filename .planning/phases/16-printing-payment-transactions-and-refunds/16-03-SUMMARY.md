---
phase: 16-printing-payment-transactions-and-refunds
plan: 03
subsystem: payments
tags: [refunds, retrofit, idempotency, contract-tests, kotlin]
requires:
  - phase: 16-printing-payment-transactions-and-refunds
    provides: 16-02 Transactions pages, loadTransactions and the fake-API harness
  - phase: 15-online-payments
    provides: PaymentRepository, PaymentRecord, isValidPaymentUuid, parsePartialAmountCentavos
provides:
  - loadRefundOptions (stateless, server quote), createRefundRequest and withdrawRefundRequest on PaymentRepository and the facade
  - refund eligibility, requests and refund history on every PaymentRecord (empty and not allowed when the server sends none)
  - RefundRules.kt pure validation and web copy for the 16-06 dialog
  - formatPaymentStatus refund precedence; userFacingMessage copy for nine refund and print-review codes
affects: [16-04, 16-06, 16-07]
actuals:
  tokens: 15000
  tasks: 3
  commits: 3
plan_head_before: 0c847dd93d80d51eedc533c2ceaeae145ab32b89
plan_head_after: 68496a8322a787b97c7b353e460d48a37988476f
tech-stack:
  added: []
  patterns:
    - "Money writes send fixed-key Gson bodies with no nullable members, so exactly the server's key set goes out"
    - "Caller owns the idempotency UUID; the repository never generates one"
    - "Write then reloadAfterWrite on the loaded Transactions pages; withdraw reloads in finally so a version conflict also refreshes"
key-files:
  created:
    - app/src/main/java/data/RefundRules.kt
    - app/src/test/java/com/example/stismartlib/RefundRequestContractTest.kt
    - app/src/test/java/com/example/stismartlib/RefundRulesTest.kt
  modified:
    - app/src/main/java/network/dto/PaymentDtos.kt
    - app/src/main/java/network/LibraryApi.kt
    - app/src/main/java/data/models/PaymentModels.kt
    - app/src/main/java/data/PaymentRules.kt
    - app/src/main/java/data/PaymentRepository.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/ui/feedback/UserFacingErrors.kt
    - app/src/test/java/com/example/stismartlib/UserFacingErrorsTest.kt
key-decisions:
  - "Create and withdraw reuse the 'Choose a confirmed online payment.' sentence for a non-UUID payment id, request id or request key, as the plan's guard copy only named the payment id"
  - "REFUND_REQUEST_UNAVAILABLE, PRINT_PAY_LATER_REVIEW and LIBRARY_CLOSED_VIEW_ONLY stay unmapped so their varying server sentences pass through the sanitizer"
status: complete
---

# Phase 16 Plan 03: Refund data layer Summary

Refund options with the server quote, the refund request and withdraw writes with the server's exact key sets and a caller-owned idempotency key, refund fields on each payment, the web's refund validation and copy as pure rules, and the web's sentences for every refund and print-review error code.

## What was built

- **Task 1 (tracer), 4cdda9a:** `RefundQuoteDto`, `RefundRequestOptionsDto`, the `refundOptions` route (`amount` query only when given), `RefundQuote` and `RefundOptions`, and a stateless `loadRefundOptions` (UUID and sign-in guards before any request) with a facade delegate. Nine contract tests.
- **Task 2, 02ee4ed:** `RefundRequestDto` and `MoneyOutRecordDto` plus four new `PaymentDto` and `PaymentRecord` fields mapped by `toRefundRequest` and `toMoneyOutRecord` (blank ids dropped, server order kept, requested total is principal plus fee). `RefundRules.kt` holds reasons, explanation sanitizing (control characters become a space, 10..500 after trim), the minimum note, part-amount parameter, review gate, refund operation labels and notes. `formatPaymentStatus` checks refund operations (Review, Processing, Draft) before `refundStatus`.
- **Task 3, 68496a8:** `RefundRequestBody` (five keys, `expectedTotalCentavos` as a JSON integer) and `WithdrawRefundBody` (`version`), two routes, `createRefundRequest` and `withdrawRefundRequest` with local guards, reload of the loaded Transactions pages, and nine mapped error codes in `userFacingMessage`.

## Verification

`./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest`: Debug 711 tests, Release 711 tests, 0 failures, 0 skipped (683 before). New: `RefundRequestContractTest` 16, `RefundRulesTest` 10, `UserFacingErrorsTest` +2. `PaymentResultContractTest`, `PaymentEligibilityAndDtoTest`, `TransactionRowRulesTest`, `TransactionsContractTest`, `LogoutClearsStateTest`, `LibraryRepositoryFacadeTest` stay green. No production requests were made; refund writes were exercised only against the fake API.

## Deviations from Plan

None - plan executed exactly as written.

Notes for the orchestrator:
- `.planning/STATE.md` was not touched. `PAY-06` is not marked complete in REQUIREMENTS.md: this plan is the data layer only; the refund dialog and timeline arrive in 16-06.
- `PaymentResultScreen.kt` is dirty with Ethan's work and was not touched.
- Commit trailer uses `Claude Sonnet 5.5` (the attribution this session gave).
- `graphify update .` ran after the code changes.

## Known Stubs

None. The refund repository methods have no screen caller yet by design; 16-06 adds the dialog, and 16-04's production check decides whether refund fields exist on the live server.

## Threat Flags

None. T-16-07 mitigated by the caller-owned key (contract test proves the same key on retry); T-16-08 by sending the server quote's total as a JSON integer and computing no fee on the device; T-16-09 by exact-sentence mapping (test per code); T-16-10 by `sanitizeRefundExplanation` before counting and sending.

## Self-Check: PASSED

Created and modified files verified present; commits 4cdda9a, 02ee4ed, 68496a8 are ancestors of HEAD.
