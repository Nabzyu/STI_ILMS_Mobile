---
phase: 15-online-payments
verified: 2026-12-10T11:16:00Z
status: human_needed
score: 7/11 must-haves verified
covered_files:
  - ".planning/phases/15-online-payments/15-01-PLAN.md"
  - ".planning/phases/15-online-payments/15-01-SUMMARY.md"
  - ".planning/phases/15-online-payments/15-02-PLAN.md"
  - ".planning/phases/15-online-payments/15-02-SUMMARY.md"
  - ".planning/phases/15-online-payments/15-03-PLAN.md"
  - ".planning/phases/15-online-payments/15-03-SUMMARY.md"
  - ".planning/phases/15-online-payments/15-04-PLAN.md"
  - ".planning/phases/15-online-payments/15-04-SUMMARY.md"
  - ".planning/phases/15-online-payments/15-05-PLAN.md"
  - ".planning/phases/15-online-payments/15-05-SUMMARY.md"
  - ".planning/phases/15-online-payments/15-REVIEW-FIX.md"
  - ".planning/phases/15-online-payments/15-VALIDATION.md"
  - "app/build.gradle.kts"
  - "app/src/main/AndroidManifest.xml"
  - "app/src/main/java/dashboard/DashboardRoute.kt"
  - "app/src/main/java/dashboard/DashboardScreen.kt"
  - "app/src/main/java/dashboard/account/FinesScreen.kt"
  - "app/src/main/java/dashboard/payments/PaymentAction.kt"
  - "app/src/main/java/dashboard/payments/PaymentResultScreen.kt"
  - "app/src/main/java/dashboard/payments/PaymentReviewDialog.kt"
  - "app/src/main/java/data/DashboardListsRepository.kt"
  - "app/src/main/java/data/LibraryRepository.kt"
  - "app/src/main/java/data/PaymentRepository.kt"
  - "app/src/main/java/data/PaymentRules.kt"
  - "app/src/main/java/data/models/LibraryModels.kt"
  - "app/src/main/java/data/models/PaymentModels.kt"
  - "app/src/main/java/network/LibraryApi.kt"
  - "app/src/main/java/network/dto/LibraryDtos.kt"
  - "app/src/main/java/network/dto/PaymentDtos.kt"
  - "app/src/main/java/ui/feedback/UserFacingErrors.kt"
  - "app/src/main/java/ui/payments/CheckoutTabLauncher.kt"
  - "app/src/main/java/ui/preview/PreviewScaffold.kt"
  - "app/src/main/java/ui/preview/ScreenPreviews.kt"
  - "app/src/test/java/com/example/stismartlib/FinesParityTest.kt"
  - "app/src/test/java/com/example/stismartlib/LibraryRepositoryFacadeTest.kt"
  - "app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt"
  - "app/src/test/java/com/example/stismartlib/PaymentCheckoutRulesTest.kt"
  - "app/src/test/java/com/example/stismartlib/PaymentEligibilityAndDtoTest.kt"
  - "app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt"
  - "app/src/test/java/com/example/stismartlib/PaymentResultContractTest.kt"
  - "gradle/libs.versions.toml"
covered_digest: "v4:sha256:86623859a591e9650f27f5061460b001af83eb9bc965989040494de06ff3ef55"
behavior_unverified: 2
overrides_applied: 0
re_verification:
  previous_status: human_needed
  previous_score: 7/11
  gaps_closed: []
  gaps_remaining: []
  regressions: []
behavior_unverified_items:
  - truth: "PaymentReviewDialog persists one requestKey UUID per quote.paymentId in rememberSaveable across configuration changes/rotation and enforces single-flight busy locks on Continue to Xendit and PaymentStatusPanel actions (Plan 15-03)"
    test: "On a dev/test build, open Review payment on an eligible charge, select Pay part of the balance, enter an amount, rotate the device, then tap Continue to Xendit twice quickly"
    expected: "Pay-full/partial selection, open dialog visibility (showReview/showOnsite), quote/signature, partial input, and savedRequestKey survive rotation; single-flight busy lock prevents duplicate checkout calls; retrying failed options never crashes"
    why_human: "CR-01 (eb07f45) and WR-01 (27a449a) are now fixed and unit-tested (reloadPaymentOptionsSafely, rememberSaveable on showReview/showOnsite, key(charge.id), PaymentRecordSaver, buildPaymentQuoteSignature), and repository requestKey reuse is unit-tested, but no Compose UI / instrumented test exercises real Activity configuration-change rotation or concurrent UI taps"
  - truth: "PaymentResultScreen triggers authoritative server verification on ON_STOP -> ON_RESUME return from Chrome Custom Tab and runs repeatOnLifecycle(STARTED) 4x15s foreground auto-checks without pushing duplicate PaymentResult routes (Plan 15-04)"
    test: "Tap Continue to Xendit (or Continue payment) to open Chrome Custom Tab, complete or close the sandbox checkout tab, and return to the app; also observe foreground polling while Active and tap Back to library fines"
    expected: "Returning from the Custom Tab triggers ON_STOP -> ON_RESUME verification (POST /api/v1/user/payments/{id}/check with GET fallback), updates heading/status from server state, refreshes fines/service charges/clearance/printing/cart once on Succeeded (rolling back deduplication if cancelled mid-reload), and pops cleanly back to Fines"
    why_human: "DisposableEffect ON_STOP -> ON_RESUME (PaymentResultScreen.kt:130-150), repeatOnLifecycle(STARTED) 4x15s polling (lines 153-167), and CustomTabsIntent launch/return (CheckoutTabLauncher.kt:27-68) are present and wired, and pure polling/repository logic (including WR-03 rollback) is unit-tested, but no instrumented test or live-device run exercised the Chrome Custom Tab round-trip and Android lifecycle transition"
human_verification:
  - test: "Authenticated read-only route mount check on production (SC1 residual)"
    expected: "Ethan signs in with his dedicated test account on a non-mutating read path and opens Library fines: GET /api/v1/user/payments/options and GET /api/v1/user/service-charges respond normally without 'Route not found' or 500 errors. Do NOT submit a live checkout or real payment unless intentionally testing on your own device."
    why_human: "Unauthenticated probes in 15-RESEARCH.md returned 401 JWT_REQUIRED on both the 10 payment/receipt routes and negative controls because global authenticateJwt runs before route matching. Corroborated by /api/health (databaseSchema.ready: true) and live Vercel JS bundles, but only an authenticated read directly proves runtime route mounting. Per PAY-07 / D-00b, automated agents must never sign in or call production."
  - test: "End-to-end sandbox Custom Tab checkout and ON_RESUME server verification (PAY-02, PAY-03, PAY-05)"
    expected: "In a sandbox/test-mode environment (only when Ethan chooses to test on device): Pay opens OnsitePaymentInfoDialog when GCash/online payment is unavailable, or PaymentReviewDialog when eligible; Continue to Xendit opens Chrome Custom Tab (never a WebView, no in-app wallet/PIN fields) on dev.xen.to or checkout-staging.xendit.co; returning to the app lands on PaymentResultScreen, triggers ON_RESUME server check, shows Paid/Pending/Expired/Cancelled/Review from the server, disables Pay while open, and updates Fines/Service Charges/Clearance/Printing/Cart without manual refresh once Succeeded."
    why_human: "External Chrome Custom Tab handoff, Xendit sandbox browser interaction, ON_STOP -> ON_RESUME Activity lifecycle return, and 4x15s repeatOnLifecycle(STARTED) foreground polling cannot be exercised in offline JVM unit tests or offline PreviewActivity captures."
  - test: "PaymentReviewDialog configuration-change survival and UI double-tap lock (PAY-05)"
    expected: "Rotating the device while PaymentReviewDialog is open preserves open dialog state, partial/full choice, entered amount, cached quote, and saved requestKey UUID; rapid double-taps on Continue to Xendit or PaymentStatusPanel actions fire only one in-flight request while controls show busy/loading state."
    why_human: "CR-01 (eb07f45) and WR-01 (27a449a) are verified present and unit-tested, and Compose busy locks are present in code, but Compose Activity-recreation rotation survival and UI tap concurrency are not covered by an instrumented Compose test."
  - test: "Backstop teardown & judgment-tier prohibition review (Plan 15-05 verification: backstop & ADR-550 D4)"
    expected: "Confirm 15-VALIDATION.md teardown record (font_scale 1.0, uimode night auto, /sdcard/s.png removed, pm clear com.example.stismartlib Success, shared_prefs absent, adb emu kill exit 0) and review the four judgment-tier prohibitions (no WebView/in-app credentials, no production payment writes, no redirect-only confirmation, no cross-account data leak)."
    why_human: "Plan 15-05 carries an explicit verification: backstop truth for teardown ordering not directly executed during this verification session, plus four judgment-tier prohibitions flagged as unverified-prohibition — human review recommended."
---

# Phase 15: Online Payments Verification Report

**Phase Goal:** A student can pay an eligible fine or charge through the web's own checkout in a browser tab, and the app shows the result the server records, with no real money moved during the work
**Verified:** 2026-12-10T11:16:00Z
**Status:** `human_needed`
**Re-verification:** Yes — refreshed after code review fixes `eb07f45..2e09519` (+ review docs `b18a996`, `e6e71fe`; prior `15-VERIFICATION.md` was `human_needed`, `7/11` must-haves verified)

## Goal Achievement

### Observable Truths (ROADMAP Success Criteria + Plan Must-Haves)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| SC1 | Before any app code, the web payment contract (`apps/api/src/modules/payments/` and `payments-api.ts` on `origin/main`) is read, and read-only checks confirm production mounts the checkout and status routes the app needs | ? UNCERTAIN (WARNING) | `15-RESEARCH.md:74-111` documents reading `StiOrmocLibrary` `main` (`34dac1a`), `/api/health` returning `200` with `databaseSchema.ready: true`, live Vercel JS bundles (`payments-api-Dex5_Rk8.js`, `PaymentAction-7Li8tT2x.js`, `PaymentResultPage-ByW_fNaO.js`, `StudentFinesPage-BJO6diYP.js`), and unauthenticated probes of all 10 routes returning `401 JWT_REQUIRED`. Negative controls also returned `401 JWT_REQUIRED` (`authenticateJwt` runs before routing), so an authenticated read-only check by Ethan remains routed to Human Verification item 1 (`15-UAT.md` test 1). |
| SC2 | A Pay action shows beside exactly the fines and charges that the web's `PaymentAction` treats as payable online, and nowhere else | ✓ VERIFIED | `FinesScreen.kt:264-288, 313-320, 352-408` wires `PaymentActionSection` on unpaid `Fine`, `LostBook`, and non-cancelled `Other` rows (`targetId > 0`, keyed by `charge.id`), plus `"View payment"` when `localPaymentId != null` and `"Payment records (N)"` PDF sharing. WR-02 (`0dc363d`) adds `unpaidPaymentTargetSnapshots` + `loadUnpaidPaymentOptions` (`FinesScreen.kt:93-123, 476-514`) and `PaymentRepository.updatedOptionsWithRecord` (`PaymentRepository.kt:267-275`) so partial `Succeeded` updates `options.balanceCentavos` immediately without stale balances. Pinned by `PaymentEligibilityAndDtoTest`, `FinesParityTest` (15/15), and `PaymentRepositoryContractTest` (14/14). |
| SC3 | Pay opens the web's checkout (GCash or the online gateway) in a Custom Tab, never in a WebView, and the app never asks for card or wallet details | ✓ VERIFIED | `AndroidManifest.xml:8-12` declares `<queries>` for `CustomTabsService`; `CheckoutTabLauncher.kt:27-68` validates URLs via `validateProviderCheckoutUrl` and opens `CustomTabsIntent` (`setShowTitle(true)`, `StiBrandBlue` toolbar) with external `Intent.ACTION_VIEW` fallback; `PaymentOptionsDto` (`PaymentDtos.kt:46-55`) omits `demoAccounts`; `PaymentReviewDialog` only selects full/partial amount and opens Xendit. Static scan across `dashboard/payments/`, `ui/payments/`, `data/PaymentRepository.kt`, `data/PaymentRules.kt`, `data/DashboardListsRepository.kt`, `data/LibraryRepository.kt`, and `FinesScreen.kt` found `0` code hits for `android.webkit`, `WebView`, `demo-checkout`, or `demoAccounts`. |
| SC4 | Back in the app, the student sees paid, pending, failed or expired as read from the server, never from the redirect alone; completed payment updates fines and printing without manual refresh, and retrying never creates a second payment for the same charge | ✓ VERIFIED | Repository & pure-rule contract pinned: `PaymentRepository.checkOrReadPayment` (`PaymentRepository.kt:152-179`) validates UUID, calls `POST /:id/check` with `GET /:id` fallback (skipping fallback on 401/session-ending codes or logout); `formatPaymentResultHeading` & `formatPaymentStatus` (`PaymentRules.kt:122-154`) cover all states verbatim; `triggerReloadOnceForSucceeded` (`PaymentRepository.kt:277-297`) invokes `LibraryRepository.reloadAfterPaymentSucceeded()` (`LibraryRepository.kt:307-319`) running 5 parallel `reloadAfterWrite` blocks once per `paymentId` and rolls back `succeededReloadedIds` under `auth.sessionWriteLock` on `CancellationException` (WR-03 `253176f`); `PARTIAL_AMOUNT_REGEX` + `formatQuoteAmountParam` enforce canonical `/quote` inputs (WR-04 `6d76475`); `checkoutPayment` sends `{quoteId, requestKey}`. Pinned by `PaymentRepositoryContractTest`, `PaymentCheckoutRulesTest`, and `PaymentResultContractTest`. (Compose UI lifecycle & rotation survival tracked separately in P3 & P4.) |
| SC5 | Every payment check runs against the fake server and gateway's test mode only; app work never opens a real payment against production | ✓ VERIFIED | All 7 payment/fines/repository test classes route exclusively through `routedLibraryApi` + `FakeSessionStore` (`https://example.test/`); WR-05 (`2e09519`) adds `requireAuthenticated()` in `PaymentRepository.kt:228-232` (guarding `quotePayment`, `checkoutPayment`, `checkOrReadPayment`, `resumePayment`, `cancelPayment`, `loadPaymentRecordPdf`) and `!auth.session.isAuthenticated` guards in `DashboardListsRepository.kt:283-305`, `PaymentReviewDialog.kt:161-165, 242`, `PaymentAction.kt:309, 340, 386, 413, 478`, and `FinesScreen.kt:186, 217` (alongside existing `loadPaymentOptions`/`syncPayments`/`PaymentResultScreen` guards); pinned by `PaymentRepositoryContractTest.unauthenticatedSessionShortCircuitsAllPaymentWritesChecksAndPdfDownloads`. |
| P1 (15-01) | `androidx.browser:browser:1.9.0`, 8 `api/v1/user/payments/*` routes + `api/v1/user/service-charges/receipts/{receiptId}/pdf`, `PaymentQuoteRequest` null-omitted `amount`, pure `PaymentRules` (strict allowlist, integer centavo math), and `FineObligationDto`/`ServiceChargeDto` defaults | ✓ VERIFIED | `libs.versions.toml:20,55`, `app/build.gradle.kts:119`, `LibraryApi.kt:241-286`, `PaymentDtos.kt:62-67`, `PaymentRules.kt:1-206` (0 `android.*` imports; WR-04 tightened `PARTIAL_AMOUNT_REGEX` at `:20` and added `formatQuoteAmountParam` at `:88-89`), `LibraryDtos.kt:300-342`, `LibraryModels.kt:187-232`. Pinned by `PaymentCheckoutRulesTest` (9/9) & `PaymentEligibilityAndDtoTest` (6/6). |
| P2 (15-02) | `PaymentRepository` behind `LibraryRepository` (`MutableState`-only state), `LogoutClearsStateTest` + `LibraryRepositoryFacadeTest` invariants, `auth.tracked` late-reply guard, and 18 verbatim payment error codes in `UserFacingErrors.kt` | ✓ VERIFIED | `PaymentRepository.kt:33-37, 217-297`, `LibraryRepository.kt:64, 277-319, 503`, `UserFacingErrors.kt:68-103`, `LogoutClearsStateTest.kt:36, 118-120, 198-260`, `LibraryRepositoryFacadeTest.kt:148-153`, `PaymentRepositoryContractTest.kt` (14/14, covering WR-02, WR-03, WR-05, CR-01). |
| P3 (15-03 UI) | `PaymentReviewDialog` persists one `requestKey` UUID per `quote.paymentId` in `rememberSaveable` across rotation and enforces single-flight `busy` locks on `"Continue to Xendit"` and `PaymentStatusPanel` actions | ⚠️ PRESENT_BEHAVIOR_UNVERIFIED | CR-01 (`eb07f45`: `reloadPaymentOptionsSafely` at `PaymentAction.kt:566-579`) and WR-01 (`27a449a`: `rememberSaveable(kind, targetId)` on `showReview`/`showOnsite` at `PaymentAction.kt:473-474`, `key(charge.id)` at `FinesScreen.kt:313`, `PaymentRecordSaver` + `buildPaymentQuoteSignature` + `rememberSaveable` quote/flags at `PaymentReviewDialog.kt:119-144, 579-660`) are present, wired, and unit-tested (`PaymentCheckoutRulesTest`, `PaymentRepositoryContractTest`), and single-flight locks (`PaymentReviewDialog.kt:242`, `PaymentAction.kt:244-440`) are in place, but no instrumented Compose test exercises real Activity rotation or concurrent UI taps. Routed to `behavior_unverified_items` & Human Verification item 3 (`15-UAT.md` test 3). |
| P4 (15-04 UI) | `DashboardRoute.PaymentResult` registered in `DashboardScreen` with `ON_STOP` -> `ON_RESUME` verification, `repeatOnLifecycle(STARTED)` 4x15s polling, and no-op self-navigation on embedded `PaymentStatusPanel` | ⚠️ PRESENT_BEHAVIOR_UNVERIFIED | `DashboardRoute.kt:24-26`, `DashboardScreen.kt:162, 739-760`, `PaymentResultScreen.kt:130-167, 184` are present and wired with zero broken Phase 16 `Transactions` links, and `runPaymentAutoChecks` / `checkOrReadPayment` / UUID validation / WR-03 rollback are unit-tested (`PaymentResultContractTest`, `PaymentRepositoryContractTest`), but the Compose `ON_STOP` -> `ON_RESUME` hook and live Custom Tab return have no instrumented/device execution yet. Routed to `behavior_unverified_items` & Human Verification item 2 (`15-UAT.md` test 2). |
| P5 (15-05 Previews) | Seeded offline Light & Dark previews (`PreviewScaffold` + `ScreenPreviews`), static safety scan, and `Pixel_5` `PreviewActivity` visual checks in Light, Dark, and `1.3x` font scale | ✓ VERIFIED | `PreviewScaffold.kt:258-383`, `ScreenPreviews.kt:591-614, 1020-1274`, static scan verified `0` non-comment hits for `android.webkit`/`demo-checkout`/`Color(0x`, and all 22 PNG captures exist in `build/uishots/phase15/` (80 KB–199 KB) with inspection recorded in `15-VALIDATION.md:87-113` (accepted as recorded visual evidence; `eb07f45..2e09519` introduced zero layout/visual changes and WR-05 hardened unauthenticated preview tap safety). |
| P6 (15-05 Backstop) | Automated fake-API suite runs green before debug APK install, and `Pixel_5` visual verification restores `font_scale 1.0`, `uimode night auto`, `pm clear com.example.stismartlib`, and `adb emu kill` in teardown (`verification: backstop`) | ? UNCERTAIN (`insufficient_spec`) | `15-VALIDATION.md:114` documents teardown results and `15-REVIEW-FIX.md:67-69` records `637/637` debug and `637/637` release unit tests green on HEAD. Per `verification: backstop` rule (Step 3 rule 5b), this verifier did not directly execute or observe the emulator teardown sequence; routed to Human Verification item 4 (`15-UAT.md` test 4). |

**Score:** `7/11` must-haves verified (`2` present, behavior-unverified; `2` uncertain / `verification: backstop`)

### Code Review Fixes Verified (`eb07f45..e6e71fe`)

| ID | Commit | Severity | Live Code & Test Verification | Status |
| -- | ------ | -------- | ----------------------------- | ------ |
| `CR-01` | `eb07f45` | Blocker (Fixed) | `PaymentAction.kt:477-488, 566-579` (`reloadPaymentOptionsSafely` guards `isAuthenticated`, rethrows `CancellationException`, swallows non-cancellation exceptions already recorded by `auth.tracked`); pinned by `PaymentRepositoryContractTest.reloadPaymentOptionsSafelySwallowsNetworkAndApiFailuresAndGuardsSession` (PASS). | ✓ VERIFIED |
| `WR-01` | `27a449a` | Warning (Fixed) | `PaymentAction.kt:473-474` (`showReview`/`showOnsite` use `rememberSaveable(kind, targetId)`), `FinesScreen.kt:313` (`key(charge.id)`), `PaymentReviewDialog.kt:119-144, 579-660` (`PaymentRecordSaver`, `buildPaymentQuoteSignature`, `rememberSaveable` on `retryNonce`/`quote`/`quotedSignature`/`showOnsiteDetails`/`showLimitsDetails`, safe `savedRequestKey` lookup); pinned by `PaymentCheckoutRulesTest.paymentRecordSaverAndQuoteSignaturePreserveQuoteAcrossRotation` (PASS). | ✓ VERIFIED |
| `WR-02` | `0dc363d` | Warning (Fixed) | `FinesScreen.kt:93-123, 476-514` (`unpaidPaymentTargetSnapshots`, `lastReloadedOptionSnapshots`, `loadUnpaidPaymentOptions` in `reload()` & `LaunchedEffect`), `PaymentRepository.kt:267-275` (`updatedOptionsWithRecord` updates `options.balanceCentavos` from `record.remainingCentavos` on `Succeeded`); pinned by `FinesParityTest.unpaidPaymentTargetSnapshotsTrackBalanceChangesForOptionsRefresh` & `PaymentRepositoryContractTest.partialAndFullSucceededUpdatesOptionsBalanceCentavosImmediately` (PASS). | ✓ VERIFIED |
| `WR-03` | `253176f` | Warning (Fixed) | `PaymentRepository.kt:287-296` rolls back `succeededReloadedIds - record.paymentId` under `auth.sessionWriteLock` if `onPaymentSucceeded()` throws `CancellationException`; pinned by `PaymentRepositoryContractTest.cancelledPostSucceededReloadRollsBackDeduplicationAndRetriesOnNextCheck` (PASS). | ✓ VERIFIED |
| `WR-04` | `6d76475` | Warning (Fixed) | `PaymentRules.kt:20, 88-89` (`PARTIAL_AMOUNT_REGEX = Regex("^(0|[1-9]\\d{0,7})(\\.\\d{1,2})?\$")`, `formatQuoteAmountParam`), `PaymentReviewDialog.kt:194`; pinned by `PaymentCheckoutRulesTest.leadingZeroPartialAmountsAreRejectedAndQuoteParamFormatsCanonically` (PASS). | ✓ VERIFIED |
| `WR-05` | `2e09519` | Warning (Fixed) | `PaymentRepository.kt:228-232` (`requireAuthenticated()` across all 6 payment write/check/PDF methods), `DashboardListsRepository.kt:283-305`, `PaymentReviewDialog.kt:161-165, 242`, `PaymentAction.kt:309, 340, 386, 413, 478`, `FinesScreen.kt:186, 217`; pinned by `PaymentRepositoryContractTest.unauthenticatedSessionShortCircuitsAllPaymentWritesChecksAndPdfDownloads` (PASS). | ✓ VERIFIED |
| Docs | `b18a996`, `e6e71fe` | Info | `15-REVIEW-FIX.md` and `15-REVIEW-DISPOSITION.md` accurately record all 6 fixes (`CR-01`, `WR-01`..`WR-05`) and leave `IN-01`..`IN-03` open. | ✓ VERIFIED |

### Judgment-Tier Prohibitions (ADR-550 D4 — Non-Authoritative LLM-Judge Verdict)

All four prohibitions declared across `15-01-PLAN.md` .. `15-05-PLAN.md` are judgment-tier and carry **`unverified-prohibition — human review recommended`**:

1. **No WebView or in-app card/wallet/PIN collection (`PAY-02`, `D-01`, `D-03`):** Held in code & static scan (`0` `android.webkit`/`WebView`/`demo-checkout`/`demoAccounts` hits; `PaymentOptionsDto` omits `demoAccounts`; `CheckoutTabLauncher` uses `CustomTabsIntent` / `ACTION_VIEW`). *(Non-authoritative LLM-judge check — human review recommended.)*
2. **No real payment writes or live checkout against production during development/verification (`PAY-07`, `D-00b`):** Held in unit tests (`routedLibraryApi` + `FakeSessionStore`), `!isAuthenticated` guards in `PaymentRepository` (`requireAuthenticated()` per WR-05), `DashboardListsRepository`, `FinesScreen`, `PaymentReviewDialog`, `PaymentAction`, `PaymentResultScreen`, and `15-VALIDATION.md` preview-only capture log. *(Non-authoritative LLM-judge check — human review recommended.)*
3. **No payment confirmation from browser redirect/Custom Tab return without authoritative server verification (`PAY-03`, `D-10`):** Held in `PaymentResultScreen` (`POST /:id/check` fallback `GET /:id` on open, `ON_RESUME`, and 4x15s polling; no redirect-parameter parsing). *(Non-authoritative LLM-judge check — human review recommended.)*
4. **No cached payment options, active results, or receipts leaked across accounts after logout/session end (`PAY-05`, `D-00a`, `D-15`):** Backed deterministically by `LogoutClearsStateTest.sessionEndClearsPopulatedPaymentState` and `PaymentRepositoryContractTest.lateOptionsOrCheckReplyAfterLogoutWritesNothingAndTriggersZeroReloads`. *(Non-authoritative LLM-judge check — human review recommended.)*

### Required Artifacts

| Artifact | Expected | Status | Details |
| -------- | -------- | ------ | ------- |
| `gradle/libs.versions.toml` | `browser = "1.9.0"`, `androidx-browser` | ✓ VERIFIED | Lines 20, 55 |
| `app/build.gradle.kts` | `implementation(libs.androidx.browser)` | ✓ VERIFIED | Line 119 |
| `app/src/main/AndroidManifest.xml` | `<queries>` for `CustomTabsService` | ✓ VERIFIED | Lines 8-12 |
| `app/src/main/java/network/dto/PaymentDtos.kt` | Payment request/response DTOs (no `demoAccounts`) | ✓ VERIFIED | 79 lines; all 6 DTO types |
| `app/src/main/java/network/dto/LibraryDtos.kt` | Extended `FineObligationDto` & `ServiceChargeDto` + `ServiceChargeReceiptDto` | ✓ VERIFIED | Lines 300-342 |
| `app/src/main/java/network/LibraryApi.kt` | 8 `api/v1/user/payments/*` routes + `serviceChargeReceiptPdf` | ✓ VERIFIED | Lines 241-286 |
| `app/src/main/java/data/models/PaymentModels.kt` | `PaymentKind`, `PaymentMethod`, `PaymentRecord`, `PaymentOptions`, etc. | ✓ VERIFIED | 82 lines; all 6 types |
| `app/src/main/java/data/models/LibraryModels.kt` | `FineRecord` & `ServiceCharge` payment fields + `ServiceChargeReceipt` | ✓ VERIFIED | Lines 187-232 |
| `app/src/main/java/data/PaymentRules.kt` | Pure Kotlin rules, allowlist, centavo math, `formatQuoteAmountParam`, copy, `runPaymentAutoChecks` | ✓ VERIFIED | 206 lines; 0 `android.*` imports |
| `app/src/main/java/data/PaymentRepository.kt` | `MutableState`-only payment repository + `requireAuthenticated()` + `updatedOptionsWithRecord` + `clear()` | ✓ VERIFIED | 349 lines |
| `app/src/main/java/data/DashboardListsRepository.kt` | Fine/ServiceCharge payment mappers + guarded receipt PDF loaders | ✓ VERIFIED | Lines 282-306, 580-610 |
| `app/src/main/java/data/LibraryRepository.kt` | `payments` facade + 5-list `reloadAfterPaymentSucceeded` + `clearFeatureData` | ✓ VERIFIED | Lines 64, 277-319, 503 |
| `app/src/main/java/ui/feedback/UserFacingErrors.kt` | 18 verbatim payment server error-code mappings | ✓ VERIFIED | Lines 68-103 |
| `app/src/main/java/ui/payments/CheckoutTabLauncher.kt` | `CustomTabsIntent` + `ACTION_VIEW` fallback launcher | ✓ VERIFIED | 68 lines; zero WebView |
| `app/src/main/java/dashboard/payments/PaymentAction.kt` | `PaymentActionSection`, `PaymentStatusPanel`, `PaymentSummaryCard`, `OnsitePaymentInfoDialog`, `reloadPaymentOptionsSafely` | ✓ VERIFIED | 579 lines |
| `app/src/main/java/dashboard/payments/PaymentReviewDialog.kt` | Modal `PaymentReviewDialog` & stateless `PaymentReviewContent` + `PaymentRecordSaver` | ✓ VERIFIED | 660 lines |
| `app/src/main/java/dashboard/payments/PaymentResultScreen.kt` | `PaymentResultScreen` & stateless `PaymentResultContent` | ✓ VERIFIED | 400 lines |
| `app/src/main/java/dashboard/account/FinesScreen.kt` | Wired `Fine`/`LostBook`/`Other` Pay, `View payment`, `Payment records (N)`, `unpaidPaymentTargetSnapshots` | ✓ VERIFIED | 514 lines |
| `app/src/main/java/dashboard/DashboardRoute.kt` | `DashboardRoute.PaymentResult` | ✓ VERIFIED | Lines 24-26 |
| `app/src/main/java/dashboard/DashboardScreen.kt` | `PaymentResult` NavHost route, `FinesScreen` callback, drawer highlight | ✓ VERIFIED | Lines 162, 739-760 |
| `app/src/main/java/ui/preview/PreviewScaffold.kt` | Offline seeded payment fixtures | ✓ VERIFIED | Lines 258-383 |
| `app/src/main/java/ui/preview/ScreenPreviews.kt` | 10 new Light/Dark payment previews (+ Fines previews) | ✓ VERIFIED | Lines 591-614, 1020-1274 |
| Test suites (`Payment*Test`, `LogoutClearsStateTest`, `LibraryRepositoryFacadeTest`, `FinesParityTest`) | Offline fake-API & reflection tests (including 7 new CR/WR tests) | ✓ VERIFIED | All 7 files exist and substantive |
| `.planning/phases/15-online-payments/15-VALIDATION.md` & `15-REVIEW-FIX.md` | Signed-off Nyquist validation + fix verification report | ✓ VERIFIED | `nyquist_compliant: true`, `status: all_fixed` |

`gsd-tools query verify.artifacts` passed **30/30** across Plans `15-01`..`15-05` (`10/10`, `7/7`, `6/6`, `4/4`, `3/3`).

### Key Link Verification

| From | To | Via | Status | Details |
| ---- | -- | --- | ------ | ------- |
| `LibraryApi.kt` | `PaymentDtos.kt` | Retrofit suspend endpoints | ✓ WIRED | `api/v1/user/payments/*` & `service-charges/receipts/{receiptId}/pdf` |
| `PaymentRules.kt` | `PaymentModels.kt` | Pure domain functions | ✓ WIRED | `validateProviderCheckoutUrl`, `resolveCheckoutAction`, `formatQuoteAmountParam`, etc. |
| `LibraryRepository.kt` | `PaymentRepository.kt` | Facade + `clearFeatureData()` + `reloadAfterPaymentSucceeded()` | ✓ WIRED | Lines 64, 277-319, 503 |
| `PaymentRepository.kt` | `LibraryApi.kt` | `ApiClient.unwrap(ApiClient.api.*)` | ✓ WIRED | All 8 payment calls + PDFs (all guarded by `isAuthenticated`/`requireAuthenticated`) |
| `LogoutClearsStateTest.kt` | `PaymentRepository.kt` | `owners(repo)` reflection scan | ✓ WIRED | Line 36 + `sessionEndClearsPopulatedPaymentState` |
| `FinesScreen.kt` | `PaymentAction.kt` | `PaymentActionSection(...)` on `Fine`, `LostBook`, `Other` + `reloadPaymentOptionsSafely` | ✓ WIRED | Lines 280, 356, 488 |
| `PaymentReviewDialog.kt` | `CheckoutTabLauncher.kt` | `resolveCheckoutAction` -> `launchCheckoutTab` before dismiss/nav | ✓ WIRED | Lines 253-262 |
| `PaymentAction.kt` | `LibraryRepository.kt` | `checkOrReadPayment`, `resumePayment`, `cancelPayment`, `loadPaymentRecordPdf`, `reloadPaymentOptionsSafely` | ✓ WIRED | Lines 314, 345, 391, 418, 573 |
| `DashboardScreen.kt` | `PaymentResultScreen.kt` | `DashboardRoute.PaymentResult` composable + `onBackToFines` | ✓ WIRED | Lines 748-760 |
| `PaymentResultScreen.kt` | `PaymentRules.kt` & `PaymentAction.kt` | `runPaymentAutoChecks`, `PaymentStatusPanel(showDetails = false)` | ✓ WIRED | Lines 158, 321 |
| `PreviewScaffold.kt` & `ScreenPreviews.kt` | `LibraryRepository.kt` & payment composables | `applyPreviewPayments`, `PaymentReviewContent`, `PaymentResultContent` | ✓ WIRED | Lines 330, 1111, 1173 |

`gsd-tools query verify.key-links` passed **14/14** across Plans `15-01`..`15-05` (`2/2`, `3/3`, `3/3`, `3/3`, `3/3`).

### Data-Flow Trace (Level 4)

| Artifact | Data Variable | Source | Produces Real Data | Status |
| -------- | ------------- | ------ | ------------------ | ------ |
| `FinesScreen.kt` | `fines`, `serviceCharges`, `paymentOptionsByTarget` | `loadFines()`, `loadServiceCharges()`, `loadUnpaidPaymentOptions()` (`Semaphore(4)`) | Yes (`ApiClient.api` when authenticated; `PreviewScaffold` offline when `!isAuthenticated`) | ✓ FLOWING |
| `PaymentReviewDialog.kt` | `quote`, `quotedSignature`, `savedRequestKey` | 250ms debounced `repository.quotePayment` (`formatQuoteAmountParam`) -> `repository.checkoutPayment` | Yes | ✓ FLOWING |
| `PaymentResultScreen.kt` | `payment` | `repository.activePaymentResult` seed -> `repository.checkOrReadPayment` (`POST /:id/check` fallback `GET /:id`) | Yes | ✓ FLOWING |
| `PaymentAction.kt` (`PaymentStatusPanel`) | `payment`, PDF bytes | `checkOrReadPayment`, `resumePayment`, `cancelPayment`, `loadPaymentRecordPdf` | Yes | ✓ FLOWING |

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
| -------- | ------- | ------ | ------ |
| CR/WR fix-modified debug suites on HEAD | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.stismartlib.PaymentCheckoutRulesTest" --tests "com.example.stismartlib.PaymentRepositoryContractTest" --tests "com.example.stismartlib.FinesParityTest" --no-configuration-cache --console=plain` | **38/38** passed (`FinesParityTest` 15/15, `PaymentCheckoutRulesTest` 9/9, `PaymentRepositoryContractTest` 14/14), `0` failures/errors/skipped (`2026-12-10T11:14:57Z`) | ✓ PASS |
| Full debug & release unit test gate on HEAD (`15-REVIEW-FIX.md`) | `.\gradlew.bat :app:compileDebugKotlin :app:compileReleaseKotlin :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` (verified in `15-REVIEW-FIX.md:67-69`; `testReleaseUnitTest` XMLs verified on disk at `2026-12-10T10:53Z`) | **637/637** debug & **637/637** release across **87** suites, `0` failures/errors/skipped | ✓ PASS |
| Static safety scan (`android.webkit`, `WebView`, `demo-checkout`, `demoAccounts`, `Color(0x`, `/admin/`, `Back to Transactions`, `TBD/FIXME/XXX/TODO/HACK`) | `Select-String` across `dashboard/payments`, `ui/payments`, `FinesScreen.kt`, `PaymentRepository.kt`, `PaymentRules.kt`, `DashboardListsRepository.kt`, `LibraryRepository.kt` | `0` code/UI violations (`CheckoutTabLauncher.kt:23` is a negative doc comment) | ✓ PASS |
| Fix & docs commits ancestry check | `gsd-tools query verify.commits eb07f45 27a449a 0dc363d 253176f 6d76475 2e09519 b18a996 e6e71fe` | `8/8` commits valid (`10/10` initial plan commits also previously validated) | ✓ PASS |
| `Pixel_5` offline PNG captures | `Get-ChildItem build/uishots/phase15` | 22 distinct PNGs (80 KB–199 KB) matching `15-VALIDATION.md` table | ✓ PASS (recorded visual evidence) |

### Probe Execution

Step 7c skipped: Phase 15 declares no `probe-*.sh` scripts. Read-only production endpoint probes were documented in `15-RESEARCH.md`.

### Requirements Coverage

| Requirement | Source Plans | Description | Status | Evidence |
| ----------- | ------------ | ----------- | ------ | -------- |
| `PAY-01` | 15-01, 15-02, 15-03, 15-05 | Pay action beside each fine/charge marked payable online, matching web `PaymentAction` | ✓ SATISFIED | SC2, P1, P2, `FinesScreen.kt`, `PaymentAction.kt`, `PaymentEligibilityAndDtoTest`, `FinesParityTest` (15/15), `PaymentRepositoryContractTest` (14/14) |
| `PAY-02` | 15-01, 15-02, 15-03, 15-05 | Pay opens web checkout in Custom Tab, never WebView, never collects card/wallet details | ✓ SATISFIED (static/unit; live Custom Tab UAT in Human Verification) | SC3, `CheckoutTabLauncher.kt`, `PaymentRules.kt`, `PaymentCheckoutRulesTest` (9/9), 0 WebView/demo hits |
| `PAY-03` | 15-02, 15-04, 15-05 | Back in app, student sees result read from server, never trusted from redirect alone | ⚠️ NEEDS HUMAN (live `ON_RESUME` / Custom Tab round-trip; repo/rules verified) | `PaymentRepositoryContractTest`, `PaymentResultContractTest`, `PaymentResultScreen.kt`, WR-03 rollback |
| `PAY-05` | 15-02, 15-03, 15-04, 15-05 | Completed payment updates fines/printing without manual refresh; retries never duplicate payment | ⚠️ NEEDS HUMAN (rotation `rememberSaveable` & UI tap lock; CR-01/WR-01/WR-02/WR-03/WR-04 repo & unit checks verified) | `PaymentRepositoryContractTest`, `PaymentResultContractTest`, `LogoutClearsStateTest`, `PaymentReviewDialog.kt` |
| `PAY-07` | 15-01, 15-02, 15-05 | Tested with fake server and gateway test mode only; never opens real payment against production | ✓ SATISFIED (with `verification: backstop` teardown & prohibition review in Human Verification) | SC5, `15-VALIDATION.md`, WR-05 `requireAuthenticated()` + UI `!isAuthenticated` guards |

All 5 Phase 15 requirement IDs (`PAY-01`, `PAY-02`, `PAY-03`, `PAY-05`, `PAY-07`) are accounted for in `REQUIREMENTS.md` (lines 112-118, traceability lines 262-268) and across Plans `15-01`..`15-05`. `PAY-04`, `PAY-06`, `PRT-01`, and `PRT-02` are explicitly scoped to Phase 16. Zero orphaned Phase 15 requirements.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
| ---- | ---- | ------- | -------- | ------ |
| `app/src/main/java/ui/preview/PreviewScaffold.kt` | 548 | `"02000XXXXXX"` sample school ID | ℹ️ Info | Masked preview placeholder data, not a debt marker |
| `app/src/main/java/data/PaymentRules.kt` | 32, 39 | `IN-01`: `uri.rawFragment != null` after `trimmed.contains('#')` | ℹ️ Info | Unreachable redundant check (`15-REVIEW-DISPOSITION.md` open); zero functional impact |
| `app/src/main/java/data/DashboardListsRepository.kt` & `LibraryRepository.kt` | 299-306, 275 | `IN-02`: Unused `loadServiceChargeReceiptPdf(receiptId: String)` overload | ℹ️ Info | Dead overload (`15-REVIEW-DISPOSITION.md` open); zero runtime impact |
| `app/src/main/java/dashboard/payments/PaymentResultScreen.kt` & `PaymentAction.kt` | 93-112, 321-358 / 244, 308-327 | `IN-03`: Separate `inFlight` vs `busyAction` locks between `PaymentResultScreen` and nested `PaymentStatusPanel` `"Check status"` | ℹ️ Info | Minor concurrency overlap window if tapped during polling (`15-REVIEW-DISPOSITION.md` open); non-blocking (`savedRequestKey!!` part already resolved in `27a449a`) |

Zero `TBD`/`FIXME`/`XXX` debt markers, zero `TODO`/`HACK`, zero raw `Color(0x...)` literals, zero `WebView` or `demo-checkout` references, and zero broken Phase 16 `Transactions` links in any Phase 15 file.

### Human Verification Required

1. **Authenticated read-only route mount check (SC1 residual — `15-UAT.md` #1):** Ethan signs in with his dedicated test account and opens **Library fines** (`GET /api/v1/user/payments/options` and `GET /api/v1/user/service-charges`) without submitting any payment write. Confirm routes load without `"Route not found"` or `500`.
2. **End-to-end sandbox Custom Tab checkout & `ON_RESUME` verification (`PAY-02`, `PAY-03`, `PAY-05` — `15-UAT.md` #2):** When intentionally testing in sandbox/test mode on a device, tap **Pay** on an eligible charge, verify **Review payment** (and **Pay at the library** for ineligible charges), tap **Continue to Xendit**, verify Chrome Custom Tab opens `dev.xen.to` or `checkout-staging.xendit.co` (never a WebView, no in-app wallet/PIN fields), complete or cancel in sandbox, return to the app, and confirm **PaymentResultScreen** verifies status via server (`ON_RESUME` + 15 s polling), hides **Pay** while active, and refreshes Fines/Service Charges/Clearance/Printing/Cart automatically once `Succeeded`.
3. **Configuration-change survival & UI double-tap lock (`PAY-05` — `15-UAT.md` #3):** Rotate the device while `PaymentReviewDialog` has a partial amount entered, then tap **Continue to Xendit** twice quickly; confirm open dialog state, partial/full choice, quote, and `requestKey` survive rotation (`CR-01` & `WR-01` fixes now applied and unit-tested) and only one checkout request fires.
4. **Backstop teardown & prohibition sign-off (`15-05` — `15-UAT.md` #4):** Review `15-VALIDATION.md` teardown record (`font_scale 1.0`, `uimode night auto`, `pm clear`, `adb emu kill`) and the four judgment-tier prohibitions flagged above (`unverified-prohibition — human review recommended`).

### Gaps Summary

No blocking code or wiring gaps remain. All 6 in-scope code review defects (`CR-01` in `eb07f45` and `WR-01`..`WR-05` in `27a449a`, `0dc363d`, `253176f`, `6d76475`, `2e09519`) plus documentation commits (`b18a996`, `e6e71fe`) are verified present in the live codebase, pass all 30 artifact checks and 14 key-link checks, pass the 38/38 debug re-run of the CR/WR-modified suites (`FinesParityTest` 15/15, `PaymentCheckoutRulesTest` 9/9, `PaymentRepositoryContractTest` 14/14) alongside the full 637/637 debug & 637/637 release gate recorded in `15-REVIEW-FIX.md`, and introduce zero static-safety regressions. The phase remains honestly classified `human_needed` (`7/11` automated/recorded must-haves verified) for the 4 pending manual UAT items in `15-UAT.md` (two behavior-dependent Compose UI/lifecycle invariants, one authenticated production read-only route confirmation, one `verification: backstop` teardown item, and four judgment-tier prohibitions).

---

_Verified: 2026-12-10T11:16:00Z_
_Verifier: Claude (gsd-verifier)_
