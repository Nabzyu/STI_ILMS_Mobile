---
phase: 15-online-payments
plan: 03
subsystem: payments
tags: [android, kotlin, compose, custom-tabs, payments, fines, ui, unit-tests]

# Dependency graph
requires:
  - phase: 15-online-payments
    provides: PaymentDtos, PaymentModels, PaymentRules, LibraryApi payment endpoints, androidx.browser:browser:1.9.0 (15-01)
  - phase: 15-online-payments
    provides: PaymentRepository, LibraryRepository payment facade, DashboardListsRepository fine/service-charge mappers & receipt PDFs, 18 payment error codes (15-02)
provides:
  - AndroidManifest <queries> for CustomTabsService on Android 11+ / targetSdk 36
  - CheckoutTabLauncher.launchCheckoutTab() using CustomTabsIntent (STI brand toolbar, setShowTitle(true)) with ACTION_VIEW fallback and no WebView
  - PaymentActionSection, PaymentStatusPanel, PaymentSummaryCard, PaymentStateIcon, PaymentTrustNote, OnsitePaymentInfoDialog, and stateless OnsitePaymentInfoDialogContent
  - Full-screen modal PaymentReviewDialog and stateless PaymentReviewContent with 250ms debounced /quote, Fine/Other partial-vs-full validation, LostBook full-only charge, and rememberSaveable per-quote requestKey UUID persistence
  - FinesScreen online payment wiring across Fine, LostBook, and Other charges, unauthenticated preview guards, best-effort syncPayments(), Semaphore(4) per-row options loader, View payment button, and collapsible ServiceCharge Payment records PDF sharing
  - Expanded FinesParityTest covering FineRecord payment fields, ServiceCharge receipts in server order, and service-charge receipt PDF route
affects:
  - 15-04-PLAN (reuses PaymentStatusPanel, PaymentStateIcon, PaymentTrustNote, and wires DashboardRoute.PaymentResult callback into FinesScreen)
  - 15-05-PLAN (previews FinesScreen with Pay/status, PaymentReviewContent, and OnsitePaymentInfoDialogContent on Pixel_5 in light/dark/1.3x)
  - 16-printing-payment-transactions-and-refunds (reuses PaymentActionSection, PaymentStatusPanel, PaymentSummaryCard, PaymentReviewDialog, and CheckoutTabLauncher)

actuals:
  tokens: 19306
  tasks: 2
  commits: 2
plan_head_before: 5014aee1c9d7db69801f04cb116bb1ac1909f2f2
plan_head_after: a5705bf6575f67f7454803c9c08a8514c9f601b5

tech-stack:
  added: []
  patterns:
    - "Defense-in-depth validateProviderCheckoutUrl inside launchCheckoutTab before CustomTabsIntent or ACTION_VIEW fallback (zero WebView)"
    - "Check launchCheckoutTab() error BEFORE dismissing PaymentReviewDialog or navigating from PaymentStatusPanel so ActivityNotFoundException banners remain visible"
    - "Stateless PaymentReviewContent / OnsitePaymentInfoDialogContent split for offline PreviewActivity rendering"
    - "Semaphore(4) bounded per-row payment options loading guarded by session.isAuthenticated so unauthenticated previews issue zero network traffic"

key-files:
  created:
    - app/src/main/java/ui/payments/CheckoutTabLauncher.kt
    - app/src/main/java/dashboard/payments/PaymentAction.kt
    - app/src/main/java/dashboard/payments/PaymentReviewDialog.kt
  modified:
    - app/src/main/AndroidManifest.xml
    - app/src/main/java/dashboard/account/FinesScreen.kt
    - app/src/test/java/com/example/stismartlib/FinesParityTest.kt

key-decisions:
  - "Checked launchError from launchCheckoutTab() before dismissing PaymentReviewDialog or navigating away from PaymentStatusPanel so browser-missing or URL-verification errors remain visible in the active inline banner (D-03)"
  - "Initialized FinesScreen chargesLoaded from !repository.session.isAuthenticated and guarded reload, LiveRefresh, and Semaphore(4) options loading on isAuthenticated so offline PreviewActivity renders never trigger loading spinners or network calls (PAY-07, D-00b)"
  - "Exposed stateless PaymentReviewContent and OnsitePaymentInfoDialogContent alongside stateful modals so Plan 15-05 can preview light/dark/1.3x states without live network calls (D-16)"

patterns-established:
  - "Payment UI components in dashboard/payments/ use MaterialTheme.colorScheme.*, MaterialTheme.semanticColors.*, linkInk(), PortalButton, PortalField, SectionCard, ElmsBanner, and Lucide icons with zero raw hex colors"
  - "Per-quote requestKey UUID persists via rememberSaveable keyed on (kind, targetId) and regenerates only when quote.paymentId changes under a single-flight busy lock"

requirements-completed: [PAY-01, PAY-02, PAY-05]

coverage:
  - id: D1
    description: "CustomTabsService manifest query and CheckoutTabLauncher with validateProviderCheckoutUrl, CustomTabsIntent, ACTION_VIEW fallback, and zero WebView"
    requirement: "PAY-02"
    verification:
      - kind: build
        ref: "./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin :app:processDebugMainManifest --console=plain"
        status: pass
    human_judgment: false
  - id: D2
    description: "PaymentActionSection, PaymentStatusPanel (canonical 5-action order under single-flight busy lock), PaymentSummaryCard, OnsitePaymentInfoDialog, and full-screen modal PaymentReviewDialog with rememberSaveable requestKey idempotency"
    requirement: "PAY-05"
    verification:
      - kind: build
        ref: "./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin --console=plain"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/PaymentCheckoutRulesTest.kt"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt"
        status: pass
    human_judgment: false
  - id: D3
    description: "FinesScreen online payment integration across Fine, LostBook, and Other rows with isAuthenticated guards, best-effort syncPayments(), Semaphore(4) options loader, View payment, ServiceCharge Payment records PDFs, and expanded FinesParityTest"
    requirement: "PAY-01"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/FinesParityTest.kt"
        status: pass
      - kind: build
        ref: "./gradlew :app:assembleDebug :app:testReleaseUnitTest --console=plain"
        status: pass
    human_judgment: false

duration: 6min
completed: 2026-12-10
status: complete
---

# Phase 15 Plan 03: Custom Tabs Launcher, Payment UI Components, and FinesScreen Wiring Summary

**Built Chrome Custom Tabs checkout handoff (`CheckoutTabLauncher` + `<queries>`), modular payment review/status/onsite UI components with `rememberSaveable` `requestKey` idempotency, and full `FinesScreen` online payment integration across `Fine`, `LostBook`, and `Other` service charges verified across debug/release builds and 45/45 targeted unit tests.**

## Performance

- **Duration:** 6 min
- **Started:** 2026-12-10T02:49:50Z
- **Completed:** 2026-12-10T02:56:18Z
- **Tasks:** 2
- **Files modified:** 6

## Accomplishments
- Declared `<queries>` for `android.support.customtabs.action.CustomTabsService` in `AndroidManifest.xml` and implemented `launchCheckoutTab(context, verifiedUrl)` in `app/src/main/java/ui/payments/CheckoutTabLauncher.kt` with defense-in-depth `validateProviderCheckoutUrl`, STI brand-blue `CustomTabsIntent` (`setShowTitle(true)`), `Intent.ACTION_VIEW` fallback, and clean error reporting on `ActivityNotFoundException` — zero `WebView` (`PAY-02`, `D-02`, `D-03`).
- Created `app/src/main/java/dashboard/payments/PaymentAction.kt` with `PaymentStateIcon`, `PaymentTrustNote`, `PaymentSummaryCard`, `OnsitePaymentInfoDialog` / `OnsitePaymentInfoDialogContent`, `PaymentStatusPanel` (exact status copy, `Review`/`cancellationPending`/`Creating` contextual banners, and 5 canonical actions under a single-flight `busyAction` lock checking `launchError` before navigating), and `PaymentActionSection` (`PAY-01`, `PAY-02`, `PAY-05`, `D-00`–`D-08`, `D-11`).
- Created `app/src/main/java/dashboard/payments/PaymentReviewDialog.kt` with full-screen non-dismissible-while-submitting `PaymentReviewDialog` and stateless `PaymentReviewContent`: Practice mode banner, `Fine`/`Other` full vs partial balance with integer centavo validation and 250ms debounced `/quote`, `LostBook` full-only replacement charge, collapsible `"Prefer to pay onsite?"` and `"Payment limits"` disclosures, `PaymentSummaryCard`, `PaymentTrustNote`, and `rememberSaveable` per-quote `requestKey` UUID persistence checking `launchError` before closing/navigating (`PAY-01`, `PAY-02`, `PAY-05`, `D-01`, `D-03`–`D-08`).
- Updated `app/src/main/java/dashboard/account/FinesScreen.kt` with optional `onOpenPaymentResult: (String) -> Unit = {}`, `repository.session.isAuthenticated` guards on `reload`, `LiveRefresh`, and `Semaphore(4)` bounded per-row options loading (zero network calls in unauthenticated previews), best-effort `syncPayments()`, `PaymentActionSection` across unpaid `Fine`, `LostBook`, and non-cancelled `Other` rows, `"View payment"` for `localPaymentId`, collapsible `"Payment records (N)"` PDF sharing on service charges, and updated web `PageHeader` / `"How to pay"` copy (`PAY-01`, `PAY-05`, `PAY-07`, `D-00`, `D-00b`, `D-07`, `D-13`, `D-14`).
- Expanded `app/src/test/java/com/example/stismartlib/FinesParityTest.kt` with 3 new unit tests verifying `FineRecord` payment fields (`fineId`, `lostBookReportId`, `paymentAllowed`, `localPaymentId`), `ServiceCharge.receipts` server ordering, and `loadServiceChargeReceiptPdf(id)` hitting `GET /api/v1/user/service-charges/receipts/{id}/pdf`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Add Custom Tabs manifest query, CheckoutTabLauncher, PaymentAction components, and PaymentReviewDialog** - `03a24c2` (feat)
2. **Task 2: Wire online payments into FinesScreen across Fine, LostBook, and Other charges and expand FinesParityTest** - `a5705bf` (feat)

## Files Created/Modified
- `app/src/main/AndroidManifest.xml` - Added `<queries>` intent for `android.support.customtabs.action.CustomTabsService`.
- `app/src/main/java/ui/payments/CheckoutTabLauncher.kt` - Validated Custom Tabs launcher with STI brand toolbar color and external browser `ACTION_VIEW` fallback.
- `app/src/main/java/dashboard/payments/PaymentAction.kt` - `PaymentStateIcon`, `PaymentTrustNote`, `PaymentSummaryCard`, `OnsitePaymentInfoDialog`/`OnsitePaymentInfoDialogContent`, `PaymentStatusPanel`, and `PaymentActionSection`.
- `app/src/main/java/dashboard/payments/PaymentReviewDialog.kt` - Full-screen modal `PaymentReviewDialog`, `PaymentReviewContent`, and `PaymentReviewUiState` with debounced `/quote` and `rememberSaveable` `requestKey` UUID persistence.
- `app/src/main/java/dashboard/account/FinesScreen.kt` - Online payment wiring across `Fine`, `LostBook`, and `Other` rows, `isAuthenticated` guards, `syncPayments()`, `Semaphore(4)` options loader, `"View payment"`, `"Payment records (N)"` PDF sharing, and updated web copy.
- `app/src/test/java/com/example/stismartlib/FinesParityTest.kt` - Added `loadFinesPreservesOnlinePaymentFields`, `loadServiceChargesPreservesReceiptsInServerOrder`, and `loadServiceChargeReceiptPdfCallsExactUserRoute`.

## Decisions Made
- Checked `launchError` returned by `launchCheckoutTab()` before dismissing `PaymentReviewDialog` or navigating away from `PaymentStatusPanel`, ensuring browser-missing or URL-verification errors remain visible in the active inline banner (`D-03`).
- Initialized `FinesScreen`'s `chargesLoaded` from `!repository.session.isAuthenticated` and guarded `reload`, `LiveRefresh`, and `Semaphore(4)` options loading on `isAuthenticated` so offline `PreviewActivity` renders never issue network requests or hang on a loading label (`PAY-07`, `D-00b`).
- Exposed stateless `PaymentReviewContent` and `OnsitePaymentInfoDialogContent` composables so Plan `15-05` can preview light, dark, and `1.3x` font-scale states deterministically without network traffic (`D-16`).

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Checkout handoff, payment review modal, inline status panel, onsite dialog, and `FinesScreen` online payment wiring are complete and assemble cleanly into a debug APK.
- Ready for Plan `15-04` (`PaymentResultScreen` with `ON_RESUME` and 4x15s foreground verification, `DashboardRoute.PaymentResult` wiring in `DashboardScreen`, and `PaymentResultContractTest`).

## Self-Check: PASSED

- All 6 created/modified files verified present on disk (`AndroidManifest.xml`, `CheckoutTabLauncher.kt`, `PaymentAction.kt`, `PaymentReviewDialog.kt`, `FinesScreen.kt`, `FinesParityTest.kt`).
- Task commits `03a24c2` and `a5705bf` verified as ancestors of `HEAD` (`feat/web-parity-gaps`) with zero file deletions.
- Zero raw `Color(0x...)` literals, zero `WebView` references, zero `/demo-checkout` routes, and zero stub/placeholder patterns (`TODO`/`FIXME`) introduced.
- Verification passed:
  - `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin :app:processDebugMainManifest --console=plain` — BUILD SUCCESSFUL
  - `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.FinesParityTest" --tests "com.example.stismartlib.Payment*" --tests "com.example.stismartlib.LogoutClearsStateTest" :app:assembleDebug --console=plain` — BUILD SUCCESSFUL (45/45 passed: `FinesParityTest` 14/14, `LogoutClearsStateTest` 8/8, `PaymentCheckoutRulesTest` 7/7, `PaymentEligibilityAndDtoTest` 6/6, `PaymentRepositoryContractTest` 10/10)
  - `./gradlew :app:compileReleaseKotlin :app:testReleaseUnitTest --tests "com.example.stismartlib.FinesParityTest" --tests "com.example.stismartlib.Payment*" --tests "com.example.stismartlib.LogoutClearsStateTest" --console=plain` — BUILD SUCCESSFUL (45/45 passed)

---
*Phase: 15-online-payments*
*Completed: 2026-12-10*
