---
phase: 16-printing-payment-transactions-and-refunds
plan: 01
subsystem: payments
tags: [printing, retrofit, gson, kotlin, contract-tests, accept-price, pay-later]
requires:
  - phase: 15-online-payments
    provides: PaymentRepository.syncPayments, formatQuoteAmountParam, reloadAfterWrite, routedLibraryApi test harness
provides:
  - acceptPrintPrice and acknowledgePayLater on the facade, with the web's exact request bodies
  - every payment, pricing-review and pay-later field of a print request (DTO and model)
  - PrintingRules.kt pure row rules and copy
  - refreshPrintHistory (sync, then load)
  - Phase 16 COVERAGE.md route matrix
affects: [16-02, 16-03, 16-04, 16-07, 16-08]
actuals:
  tokens: 9560
  tasks: 3
  commits: 3
plan_head_before: a1c666a103d76ec1fad44ba6833547d3f1b008a7
plan_head_after: ee7925a5e7d87b80a3bd37ff21bbacda09d9401d
tech-stack:
  added: []
  patterns:
    - "Typed request bodies with non-null members so Gson always writes the exact key set"
    - "Write then reloadAfterWrite in finally, so a refused write still refreshes the list"
key-files:
  created:
    - app/src/main/java/data/PrintingRules.kt
    - app/src/test/java/com/example/stismartlib/PrintingPaymentContractTest.kt
    - app/src/test/java/com/example/stismartlib/PrintingPaymentRulesTest.kt
    - .planning/phases/16-printing-payment-transactions-and-refunds/COVERAGE.md
  modified:
    - app/src/main/java/network/dto/PrintingDtos.kt
    - app/src/main/java/network/dto/LibraryDtos.kt
    - app/src/main/java/network/LibraryApi.kt
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/data/PrintingRepository.kt
    - app/src/main/java/data/LibraryRepository.kt
key-decisions:
  - "Write bodies are typed classes (AcceptPriceBody, AcknowledgePayLaterBody) with non-null members only"
  - "Amount is centavos from BigDecimal of the cost's decimal string (HALF_UP), then formatted with formatQuoteAmountParam"
  - "refreshPrintHistory leaves refreshStudentData and reloadAfterPaymentSucceeded untouched, so startup and payment success add no sync call"
status: complete
---

# Phase 16 Plan 01: Printing payment data layer Summary

Student print writes (Confirm final price, pay-later acknowledgement), the full widened print-request contract, the pure row rules from the web, a sync-before-load history refresh and the Phase 16 route matrix, all pinned by JVM tests that never touch production.

## What was built

- **Task 1 (tracer), f4efc51:** `PrintRequestDto` moved to `PrintingDtos.kt` with `row_version`, `pricing_review_state`, `deferred_version`. New routes `acceptPrintPrice` and `acknowledgePayLater`. `PrintingRepository.acceptPrice` and `acknowledgePayLater` fail before any HTTP call when signed out, when the id is not numeric or when the version is missing, then reload history in `finally` (success and refusal). Facade delegates added. `PrintingPaymentContractTest` asserts exact key sets and JSON types (`version` number, `amount` string "12.50", `accepted` boolean), the reload after success and after a 409 `PRINT_REVIEW_REQUIRED`, and zero requests for bad ids, missing versions and signed out.
- **Task 2, 1e3f2ac:** `PrintRequestDto` and `PrintRequest` carry every payment, review and pay-later field with safe defaults; `PrintQuotePricingDto` widened to the web `PrintBill`; `PageFindingDto`; `PrintQuote.pricing` and `pages`. `PrintingRules.kt` holds `printPayEligible`, `printDueAmount`, `printReviewHeading`, `payLaterNoticeVisible`, `payLaterCanAcknowledge`, `payLaterHeading`, `printShowsCashNotice`, `printPayTargetId`, `pageListText`, `printCostCentavos`, `acceptPriceAmountParam`, `PRINT_CASH_NOTICE` (copy checked against `StudentPrintingPage.tsx` and `PayLaterNotice.tsx` at `origin/main` 34dac1a). `LibraryRepository.refreshPrintHistory` syncs then loads; a 429 sync still loads, signed out makes zero requests.
- **Task 3, ee7925a:** `COVERAGE.md` with 10 INTEGRATE and 5 OPT-OUT rows, each INTEGRATE row evidenced from `git show origin/main` of the server clone (every route string found, none blocked). Production mount cells hold `AWAITING-SIGNED-IN-CHECK` for plan 16-04.

## Verification

Full suite `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest`: Debug 661 tests, Release 661 tests, 0 failures, 0 skipped. New: `PrintingPaymentContractTest` 10, `PrintingPaymentRulesTest` 8. `PrintingContractTest`, `PrintingDtoParsingTest`, `LibraryRepositoryFacadeTest` and `LogoutClearsStateTest` unchanged and green.

## Deviations from Plan

None - plan executed exactly as written. The plan's task 1 precondition (`compileDebugKotlin` on the dirty tree) passed.

Notes for the orchestrator:
- `.planning/STATE.md` was already modified by Ethan, so per the dispatch rules it was not edited or committed; the STATE.md advance for plan 16-01 is left to the orchestrator or Ethan.
- `PRT-01` and `PRT-02` were not marked complete in REQUIREMENTS.md: this plan delivers only the data layer; the screens arrive in plan 16-07.
- Commit trailer uses `Co-Authored-By: Claude Sonnet 5.5` (the attribution this session was given) instead of the `Opus 5.5` line in the dispatch text.

## Known Stubs

None. The new model fields have no UI consumer yet by design; plan 16-07 renders them.

## Threat Flags

None. No new endpoint beyond the two planned writes (T-16-01, T-16-02 mitigated by tests; T-16-03: no production call was made).

## Self-Check: PASSED

Created files verified present; commits f4efc51, 1e3f2ac, ee7925a are ancestors of HEAD.
