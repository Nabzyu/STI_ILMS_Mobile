---
phase: 15-online-payments
plan: 02
subsystem: payments
tags: [android, kotlin, repository, facade, state-management, error-mapping, unit-tests, payments]

# Dependency graph
requires:
  - phase: 15-online-payments
    provides: PaymentDtos, PaymentModels, PaymentRules, 8 payment endpoints + serviceChargeReceiptPdf, Fine & ServiceCharge extensions (15-01)
  - phase: 04-dead-code-removal-and-repository-split
    provides: Feature-repository architecture behind LibraryRepository facade, AuthSessionRepository.tracked, sessionWriteLock, and LogoutClearsStateTest
provides:
  - Dedicated PaymentRepository owning optionsByTarget, activeResult, and succeededReloadedIds as Compose MutableState (never SnapshotStateMap)
  - Unauthenticated short-circuit on loadPaymentOptions and syncPayments (zero network calls in preview/signed-out states)
  - Quote, checkout (including demoWalletEnabled == true without demo checkout routes), check-with-GET-fallback (skipping fallback on 401/session-ending codes), resume, cancel, best-effort sync, and Fine/LostBook/Other receipt PDF downloads
  - LibraryRepository payment facade forwarders, single-shot 5-list parallel reloadAfterPaymentSucceeded() wrapped in reloadAfterWrite (Fines, Service Charges, Clearance, Printing history, Cart state), applyPreviewPayments(), and payments.clear() in clearFeatureData()
  - DashboardListsRepository mappers for FineRecord.{fineId, lostBookReportId, paymentAllowed, localPaymentId}, ServiceCharge.receipts, and loadServiceChargeReceiptPdf
  - Verbatim UserFacingErrors.kt mappings for all 18 backend payment error codes
  - LogoutClearsStateTest repo.payments reflection & populated-state coverage, LibraryRepositoryFacadeTest invariant checks, and 10-test offline PaymentRepositoryContractTest
affects:
  - 15-03-PLAN (consumes LibraryRepository payment facade methods, optionsByTarget, loadServiceChargeReceiptPdf, and 18 error mappings in PaymentAction/PaymentReviewDialog/FinesScreen)
  - 15-04-PLAN (consumes checkOrReadPayment, resumePayment, cancelPayment, loadPaymentRecordPdf, activePaymentResult, and single-shot 5-list reload in PaymentResultScreen)
  - 15-05-PLAN (consumes applyPreviewPayments for offline Pixel_5 light/dark/1.3x visual verification)
  - 16-printing-payment-transactions-and-refunds (reuses PaymentRepository, reloadAfterPaymentSucceeded, and payment error codes)

actuals:
  tokens: 16392
  tasks: 2
  commits: 2
plan_head_before: 2ae0dabd6f836cfe6366f0348823372e5805b96a
plan_head_after: 107c3a5e316a47e5ce32ff4f3d3c4e48dc1bff51

tech-stack:
  added: []
  patterns:
    - "MutableState-backed Map/Set state in PaymentRepository (no SnapshotStateMap) so LogoutClearsStateTest reflection discovers and verifies every field"
    - "Single-shot succeededReloadedIds deduplication under auth.sessionWriteLock paired with 5-list parallel reloadAfterWrite fan-out"
    - "401 / SessionEndingCodes + isStillSignedInAs guard preventing redundant GET /:id fallback after a session-ending check failure"

key-files:
  created:
    - app/src/main/java/data/PaymentRepository.kt
    - app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt
  modified:
    - app/src/main/java/data/DashboardListsRepository.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/ui/feedback/UserFacingErrors.kt
    - app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt
    - app/src/test/java/com/example/stismartlib/LibraryRepositoryFacadeTest.kt

key-decisions:
  - "Guarded checkOrReadPayment GET /:id fallback against both !auth.session.isStillSignedInAs(accountId) and SessionEndingCodes/HTTP 401 so a session-ending /check failure never triggers a redundant read even if ApiClient.onSessionEnded is unwired"
  - "Cleared PaymentRepository loading flag on CancellationException inside loadPaymentOptions so screen navigation mid-fetch never leaves a stuck loading spinner"
  - "Exposed both Long and String overloads for loadServiceChargeReceiptPdf in DashboardListsRepository and LibraryRepository so callers using ServiceChargeReceipt.servicePaymentId (Long) or string IDs both compile cleanly"

patterns-established:
  - "PaymentRepository follows the exact Phase 4 feature-repository split behind LibraryRepository with auth.tracked and synchronized(auth.sessionWriteLock) late-reply protection"
  - "All 18 backend payment error codes are mapped verbatim in UserFacingErrors.kt while unknown internal server messages fall through sanitizeApiMessage"

requirements-completed: [PAY-01, PAY-02, PAY-03, PAY-05, PAY-07]

coverage:
  - id: D1
    description: "PaymentRepository feature repository with MutableState-only state, unauthenticated short-circuit, tracked options loading, quote/checkout/check-fallback/resume/cancel/sync, receipt PDFs, and single-shot 5-list reloadAfterPaymentSucceeded behind LibraryRepository"
    requirement: "PAY-02"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/LibraryRepositoryFacadeTest.kt"
        status: pass
    human_judgment: false
  - id: D2
    description: "DashboardListsRepository mapping of FineRecord payment fields, ServiceCharge.receipts, and loadServiceChargeReceiptPdf on api/v1/user/service-charges/receipts/{receiptId}/pdf"
    requirement: "PAY-01"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt#receiptPdfRoutesAndFineAndServiceChargeMappersMatchBackendContract"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/FinesParityTest.kt"
        status: pass
    human_judgment: false
  - id: D3
    description: "Authoritative check-with-GET-fallback (no 401 fallback), resume/cancel, single-shot 5-list reloadAfterWrite fan-out, and late-reply/logout state clearing across LogoutClearsStateTest and PaymentRepositoryContractTest"
    requirement: "PAY-03"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt#checkPaymentValidatesUuidFallsBackToGetOnServerOrIoErrorAndSkipsFallbackOn401"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt#succeededTriggersFiveListReloadOncePerPaymentIdAndSwallowsPartialReloadFailure"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt"
        status: pass
    human_judgment: false
  - id: D4
    description: "Idempotent checkout requestKey reuse, demoWalletEnabled compatibility without demo routes, single-shot reload deduplication, and all 18 verbatim payment error codes in UserFacingErrors.kt"
    requirement: "PAY-05"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt#checkoutSendsExactKeysReusesRequestKeyAndWorksWhenDemoWalletEnabled"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt#allEighteenPaymentErrorCodesMapVerbatimAndUnknownServerDumpsAreSanitized"
        status: pass
    human_judgment: false
  - id: D5
    description: "Full offline debug and release JVM unit test suites (604/604 each) passing against routedLibraryApi with zero real network traffic or production mutations"
    requirement: "PAY-07"
    verification:
      - kind: unit
        ref: "./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain"
        status: pass
    human_judgment: false

duration: 6min
completed: 2026-12-10
status: complete
---

# Phase 15 Plan 02: PaymentRepository, Facade Wiring, Error Codes, and Contract Tests Summary

**Built `PaymentRepository` behind `LibraryRepository` with `MutableState`-only session state, 5-list parallel `reloadAfterWrite` fan-out deduplicated per `paymentId`, `DashboardListsRepository` fine/service-charge mappers & receipt PDFs, all 18 verbatim payment error codes in `UserFacingErrors.kt`, and full offline logout/facade/contract tests passing 604/604 on both debug and release suites.**

## Performance

- **Duration:** 6 min
- **Started:** 2026-12-10T02:42:17Z
- **Completed:** 2026-12-10T02:47:55Z
- **Tasks:** 2
- **Files modified:** 7

## Accomplishments
- Created `PaymentRepository` (`app/src/main/java/data/PaymentRepository.kt`) storing `optionsByTarget`, `activeResult`, and `succeededReloadedIds` strictly in Compose `MutableState` (zero `SnapshotStateMap`) with `clear()` wiping all three on logout and server session end (`D-00a`, `D-15`).
- Enforced immediate unauthenticated short-circuiting on `loadPaymentOptions` and `syncPayments` (preventing previews or signed-out states from issuing any network traffic), `auth.tracked` + `sessionWriteLock` late-reply guards, best-effort `syncPayments` swallowing non-cancellation errors, quote/checkout (including `demoWalletEnabled == true` without demo routes), UUID-validated `checkOrReadPayment` with `GET /:id` fallback skipped on 401/session-ending codes, `resumePayment`, `cancelPayment`, and `Fine`/`LostBook`/`Other` receipt PDF routing (`PAY-02`, `PAY-03`, `PAY-05`, `PAY-07`).
- Wired `LibraryRepository.payments`, facade getters/forwarders, `applyPreviewPayments()`, `payments.clear()` inside `clearFeatureData()`, and single-shot 5-list parallel `reloadAfterPaymentSucceeded()` across Fines, Service Charges, Clearance, Printing history, and Cart state (`loadCartState`), each wrapped in `reloadAfterWrite` (`D-14`).
- Updated `DashboardListsRepository` to map `FineRecord.{fineId, lostBookReportId, paymentAllowed, localPaymentId}` and `ServiceCharge.receipts`, and added `loadServiceChargeReceiptPdf` calling `api/v1/user/service-charges/receipts/{receiptId}/pdf` (`D-13`).
- Mapped all 18 backend payment error codes verbatim in `UserFacingErrors.kt` (`D-00`, `T-15-05`).
- Registered `repo.payments` in `LogoutClearsStateTest` (reflection scan + populated-state logout/session-end test), expanded `LibraryRepositoryFacadeTest`, and created 10-test offline `PaymentRepositoryContractTest` against `routedLibraryApi` with zero real network calls (`PAY-07`).

## Task Commits

Each task was committed atomically:

1. **Task 1: Implement PaymentRepository, facade wiring, list mappers, and payment error codes end-to-end** - `3b8fd2f` (feat)
2. **Task 2: Wire repo.payments into LogoutClearsStateTest/LibraryRepositoryFacadeTest and add PaymentRepositoryContractTest** - `107c3a5` (test)

## Files Created/Modified
- `app/src/main/java/data/PaymentRepository.kt` - Dedicated feature repository for payment options cache, active result, quote/checkout/check/resume/cancel/sync, receipt PDFs, preview seeding, single-shot `Succeeded` reload deduplication, and `clear()`.
- `app/src/main/java/data/DashboardListsRepository.kt` - Updated `FineObligationDto.toFineRecord` and `ServiceChargeDto.toServiceCharge`, added `ServiceChargeReceiptDto.toServiceChargeReceipt` and `loadServiceChargeReceiptPdf`.
- `app/src/main/java/data/LibraryRepository.kt` - Wired `payments` feature repo, facade getters/forwarders, 5-list parallel `reloadAfterPaymentSucceeded()`, `applyPreviewPayments()`, and `payments.clear()` in `clearFeatureData()`.
- `app/src/main/java/ui/feedback/UserFacingErrors.kt` - Added verbatim user-facing mappings for all 18 backend payment error codes.
- `app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt` - Added `repo.payments` to `owners(repo)`, asserted reflection discovery of all 3 payment state delegates, and added `sessionEndClearsPopulatedPaymentState`.
- `app/src/test/java/com/example/stismartlib/LibraryRepositoryFacadeTest.kt` - Verified `repository.payments` shares `auth`, owns Compose state, forwards preview state, and participates in snapshot reads while `LibraryRepository` declares zero Compose state.
- `app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt` - 10 offline fake-API contract tests pinning unauthenticated short-circuit, parallel options + error preservation, quote full/partial payloads, checkout idempotency + `demoWalletEnabled`, check-to-GET fallback + 401 guard, resume/cancel/sync bodies, single-shot 5-list `reloadAfterWrite`, latch-based late-reply drop, receipt PDFs/mappers, and all 18 error codes.

## Decisions Made
- Guarded `checkOrReadPayment`'s `GET /:id` fallback against both `!auth.session.isStillSignedInAs(accountId)` AND `SessionEndingCodes` / HTTP `401` so a session-ending `/check` failure never triggers a redundant `GET /:id` read even if `ApiClient.onSessionEnded` is not wired in a test harness.
- Cleared the per-key `loading` flag on `CancellationException` in `loadPaymentOptions` (under `sessionWriteLock` if still signed in) so cancelling a screen coroutine mid-fetch never leaves a stale loading spinner.
- Provided both `Long` and `String` overloads for `loadServiceChargeReceiptPdf` on `DashboardListsRepository` and `LibraryRepository` to support both `ServiceChargeReceipt.servicePaymentId` (`Long`) and string-typed UI callers.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Data, error-mapping, reload-orchestration, and logout-clearing layer is complete and verified across both debug and release unit test suites (604/604 passing each).
- Ready for Plan `15-03` (Custom Tabs `<queries>` & `CheckoutTabLauncher`, `PaymentActionSection`, `PaymentStatusPanel`, `OnsitePaymentInfoDialog`, full-screen modal `PaymentReviewDialog`, and `FinesScreen` wiring).

## Self-Check: PASSED

- All 7 created/modified files verified present on disk (`PaymentRepository.kt`, `DashboardListsRepository.kt`, `LibraryRepository.kt`, `UserFacingErrors.kt`, `LogoutClearsStateTest.kt`, `LibraryRepositoryFacadeTest.kt`, `PaymentRepositoryContractTest.kt`).
- Task commits `3b8fd2f` and `107c3a5` verified as ancestors of `HEAD` (`feat/web-parity-gaps`) with zero file deletions.
- Zero stub patterns (`TODO`, `FIXME`, placeholders) introduced in plan files.
- Full verification (`./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain`): Debug 604/604 passed (86 suites, 0 failures, 0 skipped), Release 604/604 passed (86 suites, 0 failures, 0 skipped) — including `PaymentRepositoryContractTest` (10/10), `LogoutClearsStateTest` (8/8), `LibraryRepositoryFacadeTest` (6/6), and `FinesParityTest` (11/11).

---
*Phase: 15-online-payments*
*Completed: 2026-12-10*
