---
phase: 15-online-payments
plan: 01
subsystem: payments
tags: [android, kotlin, custom-tabs, androidx-browser, retrofit, gson, payments, unit-tests]

# Dependency graph
requires:
  - phase: 13-screen-content-and-live-status-parity
    provides: Reworked FinesScreen, FineObligationDto, ServiceChargeDto, formatPeso, and LiveRefresh injectable-pause pattern
  - phase: 04-dead-code-removal-and-repository-split
    provides: Feature-repository architecture behind LibraryRepository facade and unified data/models home
provides:
  - androidx.browser:browser:1.9.0 Custom Tabs dependency pinned in gradle/libs.versions.toml and app/build.gradle.kts (pure Java, Kotlin 2.0.21 compatible)
  - Payment DTOs (PaymentMethodDto, PaymentDto, PaymentOptionsDto omitting demoAccounts, PaymentQuoteRequest with null-omitted amount, PaymentCheckoutRequest, PaymentSyncDto)
  - Retrofit endpoints for all 8 api/v1/user/payments/* routes plus api/v1/user/service-charges/receipts/{receiptId}/pdf
  - Domain models (PaymentKind, PaymentTargetKey, PaymentMethod, PaymentRecord, PaymentOptions, PaymentOptionsState)
  - Extended FineObligationDto/FineRecord (+fineId, +lostBookReportId, +paymentAllowed, +localPaymentId) and ServiceChargeDto/ServiceCharge (+ServiceChargeReceiptDto, +ServiceChargeReceipt, +receipts) with backwards-compatible defaults
  - Pure Kotlin PaymentRules.kt (strict checkout URL allowlist, CheckoutNavigationAction resolver, integer centavo parser, eligibility & state helpers, web copy formatters, UUID validator, injectable-pause runPaymentAutoChecks)
  - Wave 0 offline JVM tests (PaymentCheckoutRulesTest, PaymentEligibilityAndDtoTest) verifying PAY-01, PAY-02, and PAY-07 contracts
affects:
  - 15-02-PLAN (builds PaymentRepository, DashboardListsRepository mappers, LibraryRepository facade, and UserFacingErrors on top of these DTOs, endpoints, models, and rules)
  - 15-03-PLAN (consumes androidx.browser:browser:1.9.0, PaymentModels, and PaymentRules in CheckoutTabLauncher, PaymentAction, PaymentReviewDialog, and FinesScreen)
  - 15-04-PLAN (consumes isValidPaymentUuid, formatPaymentResultHeading, formatPaymentStatus, formatPaymentServiceLabel, formatPaymentChannelLabel, and runPaymentAutoChecks in PaymentResultScreen)
  - 16-printing-payment-transactions-and-refunds (reuses PaymentKind.Printing, PaymentRecord refund fields, and PaymentRules)

actuals:
  tokens: 12474
  tasks: 2
  commits: 2
plan_head_before: 0ffd87b09d312df0f620c7f214f4c84ae874f59b
plan_head_after: 1071c324d2ef798c04ecd40d8c700aea114a0804

tech-stack:
  added:
    - "androidx.browser:browser:1.9.0"
  patterns:
    - "Pure-Kotlin payment rules module (PaymentRules.kt) with zero android.* imports using java.net.URI and integer centavo arithmetic"
    - "Gson null-omission contract on PaymentQuoteRequest.amount so full-balance quotes omit the amount key"
    - "Injectable-pause suspend polling helper (runPaymentAutoChecks) with CancellationException rethrow"

key-files:
  created:
    - app/src/main/java/network/dto/PaymentDtos.kt
    - app/src/main/java/data/models/PaymentModels.kt
    - app/src/main/java/data/PaymentRules.kt
    - app/src/test/java/com/example/stismartlib/PaymentCheckoutRulesTest.kt
    - app/src/test/java/com/example/stismartlib/PaymentEligibilityAndDtoTest.kt
  modified:
    - gradle/libs.versions.toml
    - app/build.gradle.kts
    - app/src/main/java/network/LibraryApi.kt
    - app/src/main/java/network/dto/LibraryDtos.kt
    - app/src/main/java/data/models/LibraryModels.kt

key-decisions:
  - "Pinned androidx.browser:browser strictly to 1.9.0 (pure Java, zero kotlin-stdlib 2.1.x metadata conflict with Kotlin 2.0.21)"
  - "Omitted demoAccounts from PaymentOptionsDto and kept PaymentQuoteRequest.amount nullable (omitted by default Gson when null) to satisfy D-01, D-06, and T-15-02"
  - "Corrected service-charge receipt PDF route to api/v1/user/service-charges/receipts/{receiptId}/pdf matching backend mount rather than web payments-api.ts typo"
  - "Checked rawAuthority for '@' and ':' plus raw string '#' in validateProviderCheckoutUrl to close Java URI degenerate empty-port/userinfo/fragment edge cases"

patterns-established:
  - "validateProviderCheckoutUrl enforces strict https:// allowlist (dev.xen.to, checkout-staging.xendit.co) before any Custom Tab handoff"
  - "parsePartialAmountCentavos converts decimal peso strings to Long centavos via string-split integer math without Double drift"

requirements-completed: [PAY-01, PAY-02, PAY-07]

coverage:
  - id: D1
    description: "androidx.browser:browser:1.9.0 dependency, payment DTOs, 8 payment endpoints + serviceChargeReceiptPdf, domain models, and pure PaymentRules compiling cleanly for debug and release"
    requirement: "PAY-02"
    verification:
      - kind: other
        ref: "./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin --console=plain"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/PaymentCheckoutRulesTest.kt"
        status: pass
    human_judgment: false
  - id: D2
    description: "FineObligationDto/FineRecord and ServiceChargeDto/ServiceCharge extensions with backwards-compatible defaults and Wave 0 offline eligibility/DTO tests"
    requirement: "PAY-01"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/PaymentEligibilityAndDtoTest.kt"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/FinesParityTest.kt"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/WebParitySmallGapsTest.kt"
        status: pass
    human_judgment: false
  - id: D3
    description: "Offline JVM verification across debug and release host unit tests with zero network calls or production mutations"
    requirement: "PAY-07"
    verification:
      - kind: unit
        ref: "./gradlew :app:testDebugUnitTest --tests com.example.stismartlib.PaymentCheckoutRulesTest --tests com.example.stismartlib.PaymentEligibilityAndDtoTest :app:testReleaseUnitTest --tests com.example.stismartlib.PaymentCheckoutRulesTest --tests com.example.stismartlib.PaymentEligibilityAndDtoTest"
        status: pass
    human_judgment: false

duration: 6min
completed: 2026-12-10
status: complete
---

# Phase 15 Plan 01: Payment Foundation, Contracts, Rules, and Wave 0 Tests Summary

**Pinned `androidx.browser:browser:1.9.0`, declared all 8 `api/v1/user/payments/*` endpoints plus `serviceChargeReceiptPdf`, built pure-Kotlin `PaymentRules` (URL allowlist, exact centavo math, checkout branching, eligibility, status copy, and 4x15s polling helper), extended Fine/ServiceCharge DTOs & models, and verified all Wave 0 offline JVM tests on debug and release.**

## Performance

- **Duration:** 6 min
- **Started:** 2026-12-10T02:26:32Z
- **Completed:** 2026-12-10T02:32:21Z
- **Tasks:** 2
- **Files modified:** 10

## Accomplishments
- Resolved `androidx.browser:browser:1.9.0` cleanly with Kotlin `2.0.21` / AGP `9.0.1` across both debug and release Kotlin compilation.
- Created `PaymentDtos.kt`, `PaymentModels.kt`, and `PaymentRules.kt` (zero `android.*` imports) implementing the exact web `payments-api.ts`, `payment-navigation.ts`, `PaymentAction.tsx`, and `PaymentResultPage.tsx` rules and copy.
- Declared all 8 student/faculty payment routes under `api/v1/user/payments/*` plus `api/v1/user/service-charges/receipts/{receiptId}/pdf` in `LibraryApi.kt`.
- Extended `FineObligationDto` / `FineRecord` (`fineId`, `lostBookReportId`, `paymentAllowed`, `localPaymentId`) and `ServiceChargeDto` / `ServiceCharge` (`ServiceChargeReceiptDto` / `ServiceChargeReceipt` / `receipts`) with backwards-compatible defaults so all existing tests and callers compile unchanged.
- Added offline Wave 0 tests (`PaymentCheckoutRulesTest`: 7/7 passing; `PaymentEligibilityAndDtoTest`: 6/6 passing) verified on both debug and release host unit test suites alongside `FinesParityTest` (11/11) and `WebParitySmallGapsTest` (10/10) with zero network traffic or production mutations.

## Task Commits

Each task was committed atomically:

1. **Task 1: Add androidx.browser 1.9.0, payment DTOs/API/models, and pure PaymentRules end-to-end** - `9a5db57` (feat)
2. **Task 2: Extend Fine/ServiceCharge DTOs & models and add Wave 0 PaymentCheckoutRulesTest & PaymentEligibilityAndDtoTest** - `1071c32` (feat)

## Files Created/Modified
- `gradle/libs.versions.toml` - Added `browser = "1.9.0"` and `androidx-browser` catalog entry.
- `app/build.gradle.kts` - Added `implementation(libs.androidx.browser)`.
- `app/src/main/java/network/dto/PaymentDtos.kt` - Added `PaymentMethodDto`, `PaymentDto`, `PaymentOptionsDto` (omitting `demoAccounts`), `PaymentQuoteRequest`, `PaymentCheckoutRequest`, and `PaymentSyncDto`.
- `app/src/main/java/network/LibraryApi.kt` - Declared `paymentOptions`, `quotePayment`, `checkoutPayment`, `syncPayments`, `readPayment`, `checkPayment`, `resumePayment`, `cancelPayment`, and `serviceChargeReceiptPdf`.
- `app/src/main/java/data/models/PaymentModels.kt` - Added `PaymentKind`, `PaymentTargetKey`, `PaymentMethod`, `PaymentRecord`, `PaymentOptions`, and `PaymentOptionsState`.
- `app/src/main/java/data/PaymentRules.kt` - Pure Kotlin checkout URL allowlist, `CheckoutNavigationAction` resolver, integer centavo parser, eligibility/state predicates, web status/heading/service/channel formatters, UUID validator, and injectable `runPaymentAutoChecks`.
- `app/src/main/java/network/dto/LibraryDtos.kt` - Added `ServiceChargeReceiptDto`, `ServiceChargeDto.receipts`, and `FineObligationDto.{lostBookReportId, paymentAllowed, localPaymentId}`.
- `app/src/main/java/data/models/LibraryModels.kt` - Added `ServiceChargeReceipt`, `ServiceCharge.receipts`, and `FineRecord.{fineId, lostBookReportId, paymentAllowed, localPaymentId}` with safe defaults.
- `app/src/test/java/com/example/stismartlib/PaymentCheckoutRulesTest.kt` - 7 JVM unit tests covering URL allowlist, checkout action branching, integer centavo parsing, Gson quote null-omission, web status/heading/UUID copy, and 4x15s auto-check polling.
- `app/src/test/java/com/example/stismartlib/PaymentEligibilityAndDtoTest.kt` - 6 JVM unit tests covering Fine/LostBook/ServiceCharge/PaymentOptions DTO decoding, `demoAccounts` omission, `canStartNewPayment` / `canOpenReviewDialog` boundaries, and state/kind predicates.

## Decisions Made
- Pinned `androidx.browser:browser` to `1.9.0` rather than `1.10.0` to avoid pulling `kotlin-stdlib:2.1.20` metadata against this project's Kotlin `2.0.21` toolchain.
- Hardened `validateProviderCheckoutUrl` with explicit `#` check on the trimmed string and `@` / `:` checks on `uri.rawAuthority` in addition to `rawUserInfo`, `port`, and `rawFragment` to reject degenerate `https://@dev.xen.to/pay`, `https://dev.xen.to:/pay`, and `https://dev.xen.to/pay#` URIs.
- Added `balanceAfterPaymentCentavos(payment)` alongside `shouldShowBalanceAfterPayment(payment)` in `PaymentRules.kt` so Wave 3 `PaymentSummaryCard` keeps all centavo calculations in pure unit-tested rules.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Wave 1 foundation is complete and verified across debug and release builds.
- Ready for Plan `15-02` (`PaymentRepository` behind `LibraryRepository`, 5-list parallel `reloadAfterWrite`, 18 payment error codes in `UserFacingErrors`, `DashboardListsRepository` mappers & receipt PDFs, and `LogoutClearsStateTest` / `PaymentRepositoryContractTest`).

## Self-Check: PASSED

- All 10 created/modified files verified present on disk.
- Task commits `9a5db57` and `1071c32` verified as ancestors of `HEAD` (`feat/web-parity-gaps`).
- Zero stub patterns (`TODO`, `FIXME`, placeholders) detected in plan files.
- Targeted debug tests: 34/34 passed (`PaymentCheckoutRulesTest` 7/7, `PaymentEligibilityAndDtoTest` 6/6, `FinesParityTest` 11/11, `WebParitySmallGapsTest` 10/10); targeted release tests: 13/13 passed; `:app:compileDebugKotlin` & `:app:compileReleaseKotlin` passed.

---
*Phase: 15-online-payments*
*Completed: 2026-12-10*
