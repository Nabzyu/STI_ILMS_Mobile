---
phase: "15"
slug: "online-payments"
status: draft
nyquist_compliant: false
wave_0_complete: false
created: "2026-12-10"
---

# Phase 15 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4 (`4.13.2`) + OkHttp/Retrofit fake API (`routedLibraryApi` + `FakeSessionStore`, zero real network calls) |
| **Config file** | `app/build.gradle.kts` (release host unit tests enabled via `androidComponents.beforeVariants`) |
| **Quick run command** | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.Payment*" --tests "com.example.stismartlib.FinesParityTest" --tests "com.example.stismartlib.LogoutClearsStateTest" --console=plain` |
| **Full suite command** | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` |
| **Estimated runtime** | ~32 seconds (cold daemon; faster warm with configuration cache) |

---

## Sampling Rate

- **After every task commit:** Run targeted `:app:testDebugUnitTest --tests "com.example.stismartlib.<RelevantTest>" --console=plain` (plus `LogoutClearsStateTest` whenever repository state changes)
- **After every plan wave:** Run full suite `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain`
- **Before `/gsd-verify-work`:** Full debug + release unit test suite green AND `Pixel_5` `PreviewActivity` visual checks in light, dark (`darkTheme = true`), and `1.3x` font scale with zero production payment writes
- **Max feedback latency:** 45 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 15-01-01 | 01 | 1 | PAY-01, PAY-02 | T-15-01, T-15-02, T-15-SC | `androidx.browser:browser:1.9.0` (pure Java); `validateProviderCheckoutUrl` accepts only `https://dev.xen.to` / `https://checkout-staging.xendit.co` (no userinfo/port/fragment); `PaymentOptionsDto` omits `demoAccounts`; `LibraryApi` mounts 8 payment routes + `api/v1/user/service-charges/receipts/{receiptId}/pdf` | compile | `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin --console=plain` | ❌ W0 | ⬜ pending |
| 15-01-02 | 01 | 1 | PAY-01, PAY-02, PAY-07 | T-15-01, T-15-02 | `FineObligationDto`/`ServiceChargeDto` extensions with defaults; `PaymentQuoteRequest` omits null `"amount"`; integer centavo partial-amount bounds; URL allowlist & eligibility unit tests run offline | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.PaymentCheckoutRulesTest" --tests "com.example.stismartlib.PaymentEligibilityAndDtoTest" --tests "com.example.stismartlib.FinesParityTest" --tests "com.example.stismartlib.WebParitySmallGapsTest" --console=plain` | ❌ W0 / ✅ | ⬜ pending |
| 15-02-01 | 02 | 2 | PAY-01, PAY-02, PAY-03, PAY-05 | T-15-03, T-15-04, T-15-05 | `PaymentRepository` stores `MutableState` (`optionsByTarget`, `activeResult`, `succeededReloadedIds`) cleared in `clearFeatureData()`, short-circuits `loadPaymentOptions`/`syncPayments` when `!auth.session.isAuthenticated`, guards async writes with `auth.tracked`, maps all 18 payment error codes, triggers single-shot 5-list parallel `reloadAfterWrite` per `paymentId` on `Succeeded` | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.LogoutClearsStateTest" --tests "com.example.stismartlib.LibraryRepositoryFacadeTest" --tests "com.example.stismartlib.FinesParityTest" :app:compileReleaseKotlin --console=plain` | ✅ | ⬜ pending |
| 15-02-02 | 02 | 2 | PAY-05, PAY-07 | T-15-03, T-15-04, T-15-05 | `LogoutClearsStateTest` scans `repo.payments` (incl. `succeededReloadedIds`); `LibraryRepositoryFacadeTest` verifies shared `auth` and stateless facade; `PaymentRepositoryContractTest` pins unauthenticated zero-request short-circuit, quote/checkout/check-fallback/resume/cancel/sync, `requestKey` idempotency, single-shot 5-list reload, late-reply guard, PDF paths, and 18 error codes offline | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.PaymentRepositoryContractTest" --tests "com.example.stismartlib.LogoutClearsStateTest" --tests "com.example.stismartlib.LibraryRepositoryFacadeTest" :app:testReleaseUnitTest --console=plain` | ❌ W0 / ✅ | ⬜ pending |
| 15-03-01 | 03 | 3 | PAY-01, PAY-02, PAY-05 | T-15-06, T-15-07 | `<queries>` for `CustomTabsService`; `CheckoutTabLauncher` uses `CustomTabsIntent` + `ACTION_VIEW` fallback (zero WebView); `PaymentReviewDialog` persists `requestKey` per `quote.paymentId` in `rememberSaveable` with single-flight `busy` lock + `OnsitePaymentInfoDialog` + `PaymentStatusPanel` | compile | `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin --console=plain` | ❌ W0 | ⬜ pending |
| 15-03-02 | 03 | 3 | PAY-01, PAY-05 | T-15-07 | `FinesScreen` guards `reload`, `LiveRefresh`, and bounded `Semaphore(4)` per-row `options` on `repository.session.isAuthenticated` (zero network calls in previews), runs best-effort `syncPayments()`, mounts `PaymentActionSection` on `Fine`/`LostBook`/`Other`, `"View payment"`, `"Payment records (N)"` PDF sharing, and updated `"How to pay"` copy | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.FinesParityTest" --tests "com.example.stismartlib.Payment*" --tests "com.example.stismartlib.LogoutClearsStateTest" :app:assembleDebug --console=plain` | ✅ | ⬜ pending |
| 15-04-01 | 04 | 4 | PAY-03, PAY-05 | T-15-08, T-15-09 | `DashboardRoute.PaymentResult` wired in `DashboardScreen` (`launchSingleTop = true`) with clean pop to `Fines`; `PaymentResultScreen` guards load/`ON_RESUME`/polling on `isAuthenticated`, validates UUID, runs `POST /:id/check` (fallback `GET /:id`) on open and `ON_STOP`→`ON_RESUME`, passes no-op self-nav callback to embedded `PaymentStatusPanel`, delegates single-shot `Succeeded` reload to `PaymentRepository`, and caps foreground auto-checks at 4×15s | unit | `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin :app:testDebugUnitTest --tests "com.example.stismartlib.FacultyParityTest" --console=plain` | ✅ | ⬜ pending |
| 15-04-02 | 04 | 4 | PAY-03, PAY-05 | T-15-08, T-15-09 | `PaymentResultContractTest` pins malformed UUID rejection (0 requests), `/check`→`/read` fallback, deterministic 4×15s cap, early stop on terminal state/cancellation, single-shot `Succeeded` reload deduplication, and all state headings/labels | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.PaymentResultContractTest" --tests "com.example.stismartlib.Payment*" :app:testReleaseUnitTest --console=plain` | ❌ W0 | ⬜ pending |
| 15-05-01 | 05 | 5 | PAY-01, PAY-02, PAY-03, PAY-05, PAY-07 | T-15-10 | Offline `PreviewScaffold` payment fixtures + 12 Light & Dark previews in `ScreenPreviews.kt` + full debug/release test suite + automated static grep safety checks (zero `android.webkit`/`demo-checkout`/`Color(0x`) | unit | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug --console=plain` + static grep across payment files | ✅ (`ScreenPreviews.kt`) | ⬜ pending |
| 15-05-02 | 05 | 5 | PAY-07 | T-15-10 | `Pixel_5` `PreviewActivity` visual capture & `read_file` inspection of all 12 Light/Dark + 4 `1.3x` font-scale PNGs (16 total) with zero production payment writes, `15-VALIDATION.md` Nyquist sign-off, clean device teardown, and `graphify update .` | emulator preview | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug --console=plain` + `15-VALIDATION.md` sign-off + 16 `Pixel_5` `PreviewActivity` PNGs | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `app/src/test/java/com/example/stismartlib/PaymentEligibilityAndDtoTest.kt` — covers `PAY-01` DTO decoding (`FineObligationDto`, `ServiceChargeDto`, `PaymentDtos`) & eligibility rules
- [ ] `app/src/test/java/com/example/stismartlib/PaymentCheckoutRulesTest.kt` — covers `PAY-02` URL allowlist, partial-amount centavo validation, checkout navigation branching
- [ ] `app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt` — covers `PAY-05` quote/checkout/resume/cancel/sync contracts, `requestKey` idempotency, `Succeeded` 5-list `reloadAfterWrite`, late-reply `auth.tracked` guard, error mapping
- [ ] `app/src/test/java/com/example/stismartlib/PaymentResultContractTest.kt` — covers `PAY-03` UUID validation, `/check` → `/read` fallback, 4×15s auto-check cap, state headings & status copy
- [ ] Update `app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt` — append `repo.payments` to `owners(repo)`

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| `Pixel_5` light, dark (`darkTheme = true`), and `1.3x` font scale visual check via `PreviewActivity` for `FinesScreenPreview` / `FinesScreenDarkPreview`, `PaymentReviewDialogPreview` / `PaymentReviewDialogDarkPreview`, `OnsitePaymentInfoDialogPreview` / `OnsitePaymentInfoDialogDarkPreview`, `PaymentResultInProgressPreview` / `PaymentResultInProgressDarkPreview`, `PaymentResultCompletePreview` / `PaymentResultCompleteDarkPreview`, and `PaymentResultReviewPreview` / `PaymentResultReviewDarkPreview` | PAY-01, PAY-02, PAY-03, PAY-07 (D-16) | Compose modal scrolling, dark-mode contrast, button wrapping, and `1.3x` font scale clipping cannot be verified by JVM unit tests alone; real payments must NEVER be sent to production (`PAY-07`) | Build and install debug APK (`./gradlew :app:installDebug --console=plain`), capture all 12 Light/Dark + 4 `1.3x` seeded `PreviewActivity` PNGs on `Pixel_5` (6s settle wait), inspect every PNG via `read_file`, fix any layout/contrast defects, restore `font_scale 1.0`, `pm clear com.example.stismartlib`, `adb emu kill` |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 45s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
