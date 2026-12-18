---
phase: 15-online-payments
plan: 04
subsystem: payments
tags: [android, kotlin, compose, navigation, lifecycle, polling, payments, unit-tests]

# Dependency graph
requires:
  - phase: 15-online-payments
    provides: PaymentRules (isValidPaymentUuid, runPaymentAutoChecks, formatPaymentResultHeading, formatPaymentStatus, formatPaymentServiceLabel, formatPaymentChannelLabel) (15-01)
  - phase: 15-online-payments
    provides: PaymentRepository (checkOrReadPayment with GET fallback, activeResult, single-shot succeededReloadedIds 5-list reload) and LibraryRepository facade (15-02)
  - phase: 15-online-payments
    provides: PaymentStatusPanel, PaymentSummaryCard, PaymentStateIcon, PaymentTrustNote, CheckoutTabLauncher, and FinesScreen(onOpenPaymentResult) (15-03)
provides:
  - DashboardRoute.PaymentResult (payment_result/{paymentId}) with create(paymentId)
  - Stateful PaymentResultScreen with UUID + isAuthenticated guards, ON_STOP -> ON_RESUME server verification, 4x15s repeatOnLifecycle(STARTED) foreground polling, single-flight check lock, single-shot Succeeded reload delegation, and no-op self-navigation on embedded PaymentStatusPanel
  - Stateless PaymentResultContent for offline Light/Dark/1.3x visual previews (InProgress, Complete, Review)
  - DashboardScreen NavHost registration for DashboardRoute.PaymentResult, FinesScreen(onOpenPaymentResult = ...), drawer highlight, and clean pop-back to Fines with zero broken Phase 16 links
  - Offline PaymentResultContractTest pinning UUID validation, verbatim web copy, 4x15s polling cap, terminal-state early stop, cancellation rethrow, 503 /check -> GET /:id fallback, and single-shot Succeeded 5-list reload deduplication
affects:
  - 15-05-PLAN (renders PaymentResultContent across InProgress, Complete, and Review states on Pixel_5 in light/dark/1.3x)
  - 16-printing-payment-transactions-and-refunds (reuses DashboardRoute.PaymentResult and PaymentResultScreen for Printing and Transactions flows)

actuals:
  tokens: 9251
  tasks: 2
  commits: 2
plan_head_before: ac3e8b7c1badb5ef076b7341f5d42a034752b3f6
plan_head_after: fdb699e617b5e314cae3516b707563d5df3d597d

tech-stack:
  added: []
  patterns:
    - "ON_STOP -> ON_RESUME lifecycle gate so returning from Chrome Custom Tab always re-verifies with the server without double-firing /check on initial screen open"
    - "Single-flight inFlight check guard shared across initial open, ON_RESUME, 4x15s repeatOnLifecycle(STARTED) auto-checks, and manual Refresh status taps"
    - "No-op onOpenPaymentResult callback passed to embedded PaymentStatusPanel(showDetails = false) inside PaymentResultScreen to prevent duplicate PaymentResult stack entries when resuming"

key-files:
  created:
    - app/src/main/java/dashboard/payments/PaymentResultScreen.kt
    - app/src/test/java/com/example/stismartlib/PaymentResultContractTest.kt
  modified:
    - app/src/main/java/dashboard/DashboardRoute.kt
    - app/src/main/java/dashboard/DashboardScreen.kt

key-decisions:
  - "Tracked ON_STOP -> ON_RESUME via DisposableEffect(paymentId, lifecycleOwner) so returning from Chrome Custom Tab re-verifies with the server without double-firing /check on initial composition (PAY-03, D-10)"
  - "Passed a no-op onOpenPaymentResult to the embedded PaymentStatusPanel(showDetails = false) inside PaymentResultScreen so resuming an Active/Prepared payment updates in place and reopens Custom Tabs without pushing a duplicate PaymentResult route (D-09, D-11)"
  - "Delegated post-Succeeded 5-list balance refresh exclusively to PaymentRepository.succeededReloadedIds inside checkOrReadPayment so repeated ON_RESUME checks or manual Refresh taps never re-fan-out dependent list reloads (PAY-05, D-14)"

patterns-established:
  - "PaymentResultScreen splits stateful lifecycle/repository orchestration from stateless PaymentResultContent so offline PreviewActivity renders never call the network (PAY-07, D-00b, D-16)"
  - "Fines drawer highlight matches payment_result/* stacked routes, and Back to library fines pops back to DashboardRoute.Fines cleanly without Phase 16 Transactions links (D-12)"

requirements-completed: [PAY-03, PAY-05]

coverage:
  - id: D1
    description: "DashboardRoute.PaymentResult, PaymentResultScreen (UUID/isAuthenticated guards, ON_STOP->ON_RESUME, 4x15s repeatOnLifecycle polling, single-flight guard, verbatim web copy), and DashboardScreen navigation wiring"
    requirement: "PAY-03"
    verification:
      - kind: build
        ref: "./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin :app:testDebugUnitTest --tests com.example.stismartlib.FacultyParityTest --console=plain"
        status: pass
    human_judgment: false
  - id: D2
    description: "PaymentResultContractTest pinning UUID validation with 0 HTTP requests, all verbatim web headings/labels, 4x15s cap, terminal-state early exit, cancellation rethrow, 503 /check->GET fallback, and single-shot Succeeded 5-list reload deduplication"
    requirement: "PAY-05"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/PaymentResultContractTest.kt"
        status: pass
      - kind: unit
        ref: "./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain"
        status: pass
    human_judgment: false

duration: 4min
completed: 2026-12-10
status: complete
---

# Phase 15 Plan 04: PaymentResultScreen, Navigation Wiring, and Verification Contract Tests Summary

**Implemented `DashboardRoute.PaymentResult`, `PaymentResultScreen` (with authoritative `ON_STOP`→`ON_RESUME` verification, 4×15 s foreground auto-checks, single-flight check locking, and stateless `PaymentResultContent`), end-to-end `DashboardScreen` wiring from `FinesScreen`, and 6 offline contract tests in `PaymentResultContractTest` passing 613/613 across debug and release JVM suites.**

## Performance

- **Duration:** 4 min
- **Started:** 2026-12-10T02:58:26Z
- **Completed:** 2026-12-10T03:02:09Z
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments
- Added `DashboardRoute.PaymentResult("payment_result/{paymentId}")` with `create(paymentId)` in `app/src/main/java/dashboard/DashboardRoute.kt` (`D-09`).
- Created `app/src/main/java/dashboard/payments/PaymentResultScreen.kt` with stateful `PaymentResultScreen` and stateless `PaymentResultContent`:
  - Validates `paymentId` against canonical UUID format before any API call (surfacing `"Choose a payment from your printing or fines page."` with zero network traffic on invalid IDs) and guards initial load, `ON_RESUME`, manual refresh, and foreground polling on `repository.session.isAuthenticated` (`PAY-03`, `PAY-07`, `D-00b`, `T-15-09`).
  - Seeds immediate UI from `repository.activePaymentResult` when matching `paymentId`, executes single-flight `checkOrReadPayment(paymentId, allowFallbackRead = true)` on open and on `ON_STOP`→`ON_RESUME` (preventing initial double-fire), runs up to 4×15 s foreground checks inside `repeatOnLifecycle(Lifecycle.State.STARTED)`, and relies on `PaymentRepository`'s single-shot `succeededReloadedIds` guard for post-`Succeeded` 5-list reloads (`PAY-03`, `PAY-05`, `D-10`, `D-14`, `T-15-08`).
  - Renders verbatim web hero icon, heading, subtitle, `PaymentSummaryCard`, details `SectionCard` (`Service`, `Payment method`, `Started` in Manila time, `Payment type`, monospace `Reference`), embedded `PaymentStatusPanel(showDetails = false)` with a no-op `onOpenPaymentResult = {}`, trust disclaimer, `"Back to library fines"`, `"Refresh status"`, and `PaymentTrustNote` using semantic theme tokens only (`D-00`, `D-11`, `D-12`).
- Wired `FinesScreen(onOpenPaymentResult = ...)` (`launchSingleTop = true`), registered `DashboardRoute.PaymentResult` composable popping back cleanly to `DashboardRoute.Fines`, and kept the `Fines` drawer destination highlighted while on `payment_result/*` in `app/src/main/java/dashboard/DashboardScreen.kt` — with zero broken Phase 16 `Transactions` links (`D-09`, `D-12`).
- Added `app/src/test/java/com/example/stismartlib/PaymentResultContractTest.kt` (6 tests) pinning canonical UUID rejection with 0 requests, all verbatim web headings/status/service/channel labels, deterministic 4×15 s polling cap, immediate terminal-state stop (`Succeeded`, `Expired`, `Cancelled`, `Review`), `CancellationException` rethrow, `ON_RESUME` `Active`→`Succeeded` single-shot 5-list reload deduplication, and `503 POST /:id/check` → `GET /:id` fallback offline against `routedLibraryApi` (`PAY-03`, `PAY-05`, `PAY-07`).

## Task Commits

Each task was committed atomically:

1. **Task 1: Add DashboardRoute.PaymentResult, PaymentResultScreen with ON_RESUME + 4x15s polling, and wire DashboardScreen** - `562a4d7` (feat)
2. **Task 2: Add PaymentResultContractTest pinning UUID guard, /check fallback, 4x15s polling cap, and state copy** - `fdb699e` (test)

## Files Created/Modified
- `app/src/main/java/dashboard/DashboardRoute.kt` - Added `DashboardRoute.PaymentResult` (`payment_result/{paymentId}`) with `create(paymentId)`.
- `app/src/main/java/dashboard/payments/PaymentResultScreen.kt` - Implemented stateful `PaymentResultScreen` (UUID + `isAuthenticated` guards, `ON_STOP`→`ON_RESUME`, 4×15 s `repeatOnLifecycle(STARTED)` polling, single-flight check guard, no-op self-navigation) and stateless `PaymentResultContent`.
- `app/src/main/java/dashboard/DashboardScreen.kt` - Passed `onOpenPaymentResult` to `FinesScreen`, registered `DashboardRoute.PaymentResult` popping cleanly to `Fines`, and matched `payment_result/*` to the `Fines` drawer item.
- `app/src/test/java/com/example/stismartlib/PaymentResultContractTest.kt` - Added 6 offline JVM contract tests for `PAY-03` and `PAY-05`.

## Decisions Made
- Tracked `ON_STOP` → `ON_RESUME` in `DisposableEffect(paymentId, lifecycleOwner)` so returning from Chrome Custom Tab re-verifies payment state with the server without double-firing `/check` on initial composition (`PAY-03`, `D-10`).
- Passed a no-op `onOpenPaymentResult = {}` into the embedded `PaymentStatusPanel(showDetails = false)` inside `PaymentResultScreen` so resuming a payment updates state in place and launches the Custom Tab without pushing a duplicate `PaymentResult` back-stack entry (`D-09`, `D-11`).
- Delegated post-`Succeeded` multi-list reloads exclusively to `PaymentRepository`'s single-shot `succeededReloadedIds` guard so repeated `ON_RESUME` or manual `"Refresh status"` checks never re-fan-out the 5 dependent list reloads (`PAY-05`, `D-14`).

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- The end-to-end online payment flow from `FinesScreen` → `PaymentReviewDialog` / `OnsitePaymentInfoDialog` → `CheckoutTabLauncher` → `PaymentResultScreen` (with `ON_RESUME` and 4×15 s server verification) is complete and verified across all 613 debug and release unit tests.
- Ready for Plan `15-05` (offline seeded `PreviewActivity` visual verification of `FinesScreen`, `PaymentReviewContent`, `OnsitePaymentInfoDialogContent`, and `PaymentResultContent` in Light, Dark, and `1.3x` font scale on `Pixel_5`).

## Self-Check: PASSED

- All 4 created/modified files verified present on disk (`DashboardRoute.kt`, `PaymentResultScreen.kt`, `DashboardScreen.kt`, `PaymentResultContractTest.kt`).
- Task commits `562a4d7` and `fdb699e` verified as ancestors of `HEAD` (`feat/web-parity-gaps`) with zero file deletions.
- Zero raw `Color(0x...)` literals, zero `WebView` references, zero `/demo-checkout` routes, zero `"Back to Transactions"` links, and zero stub/placeholder patterns (`TODO`/`FIXME`) introduced.
- Verification passed:
  - `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin :app:testDebugUnitTest --tests "com.example.stismartlib.FacultyParityTest" --console=plain` — BUILD SUCCESSFUL
  - `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.PaymentResultContractTest" --tests "com.example.stismartlib.Payment*" :app:testReleaseUnitTest --console=plain` — BUILD SUCCESSFUL
  - `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` — BUILD SUCCESSFUL (Debug 613/613 across 87 suites, Release 613/613 across 87 suites; `PaymentResultContractTest` 6/6 passed, 0 failures, 0 skipped)

---
*Phase: 15-online-payments*
*Completed: 2026-12-10*
