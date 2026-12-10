---
phase: "15"
slug: "online-payments"
status: verified
nyquist_compliant: true
wave_0_complete: true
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
| **Estimated runtime** | ~31 seconds (warm with configuration cache) |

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
| 15-01-01 | 01 | 1 | PAY-01, PAY-02 | T-15-01, T-15-02, T-15-SC | `androidx.browser:browser:1.9.0` (pure Java); `validateProviderCheckoutUrl` accepts only `https://dev.xen.to` / `https://checkout-staging.xendit.co` (no userinfo/port/fragment); `PaymentOptionsDto` omits `demoAccounts`; `LibraryApi` mounts 8 payment routes + `api/v1/user/service-charges/receipts/{receiptId}/pdf` | compile | `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin --console=plain` | ✅ | ✅ green |
| 15-01-02 | 01 | 1 | PAY-01, PAY-02, PAY-07 | T-15-01, T-15-02 | `FineObligationDto`/`ServiceChargeDto` extensions with defaults; `PaymentQuoteRequest` omits null `"amount"`; integer centavo partial-amount bounds; URL allowlist & eligibility unit tests run offline | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.PaymentCheckoutRulesTest" --tests "com.example.stismartlib.PaymentEligibilityAndDtoTest" --tests "com.example.stismartlib.FinesParityTest" --tests "com.example.stismartlib.WebParitySmallGapsTest" --console=plain` | ✅ | ✅ green |
| 15-02-01 | 02 | 2 | PAY-01, PAY-02, PAY-03, PAY-05 | T-15-03, T-15-04, T-15-05 | `PaymentRepository` stores `MutableState` (`optionsByTarget`, `activeResult`, `succeededReloadedIds`) cleared in `clearFeatureData()`, short-circuits `loadPaymentOptions`/`syncPayments` when `!auth.session.isAuthenticated`, guards async writes with `auth.tracked`, maps all 18 payment error codes, triggers single-shot 5-list parallel `reloadAfterWrite` per `paymentId` on `Succeeded` | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.LogoutClearsStateTest" --tests "com.example.stismartlib.LibraryRepositoryFacadeTest" --tests "com.example.stismartlib.FinesParityTest" :app:compileReleaseKotlin --console=plain` | ✅ | ✅ green |
| 15-02-02 | 02 | 2 | PAY-05, PAY-07 | T-15-03, T-15-04, T-15-05 | `LogoutClearsStateTest` scans `repo.payments` (incl. `succeededReloadedIds`); `LibraryRepositoryFacadeTest` verifies shared `auth` and stateless facade; `PaymentRepositoryContractTest` pins unauthenticated zero-request short-circuit, quote/checkout/check-fallback/resume/cancel/sync, `requestKey` idempotency, single-shot 5-list reload, late-reply guard, PDF paths, and 18 error codes offline | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.PaymentRepositoryContractTest" --tests "com.example.stismartlib.LogoutClearsStateTest" --tests "com.example.stismartlib.LibraryRepositoryFacadeTest" :app:testReleaseUnitTest --console=plain` | ✅ | ✅ green |
| 15-03-01 | 03 | 3 | PAY-01, PAY-02, PAY-05 | T-15-06, T-15-07 | `<queries>` for `CustomTabsService`; `CheckoutTabLauncher` uses `CustomTabsIntent` + `ACTION_VIEW` fallback (zero WebView); `PaymentReviewDialog` persists `requestKey` per `quote.paymentId` in `rememberSaveable` with single-flight `busy` lock + `OnsitePaymentInfoDialog` + `PaymentStatusPanel` | compile | `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin --console=plain` | ✅ | ✅ green |
| 15-03-02 | 03 | 3 | PAY-01, PAY-05 | T-15-07 | `FinesScreen` guards `reload`, `LiveRefresh`, and bounded `Semaphore(4)` per-row `options` on `repository.session.isAuthenticated` (zero network calls in previews), runs best-effort `syncPayments()`, mounts `PaymentActionSection` on `Fine`/`LostBook`/`Other`, `"View payment"`, `"Payment records (N)"` PDF sharing, and updated `"How to pay"` copy | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.FinesParityTest" --tests "com.example.stismartlib.Payment*" --tests "com.example.stismartlib.LogoutClearsStateTest" :app:assembleDebug --console=plain` | ✅ | ✅ green |
| 15-04-01 | 04 | 4 | PAY-03, PAY-05 | T-15-08, T-15-09 | `DashboardRoute.PaymentResult` wired in `DashboardScreen` (`launchSingleTop = true`) with clean pop to `Fines`; `PaymentResultScreen` guards load/`ON_RESUME`/polling on `isAuthenticated`, validates UUID, runs `POST /:id/check` (fallback `GET /:id`) on open and `ON_STOP`→`ON_RESUME`, passes no-op self-nav callback to embedded `PaymentStatusPanel`, delegates single-shot `Succeeded` reload to `PaymentRepository`, and caps foreground auto-checks at 4×15s | unit | `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin :app:testDebugUnitTest --tests "com.example.stismartlib.FacultyParityTest" --console=plain` | ✅ | ✅ green |
| 15-04-02 | 04 | 4 | PAY-03, PAY-05 | T-15-08, T-15-09 | `PaymentResultContractTest` pins malformed UUID rejection (0 requests), `/check`→`/read` fallback, deterministic 4×15s cap, early stop on terminal state/cancellation, single-shot `Succeeded` reload deduplication, and all state headings/labels | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.PaymentResultContractTest" --tests "com.example.stismartlib.Payment*" :app:testReleaseUnitTest --console=plain` | ✅ | ✅ green |
| 15-05-01 | 05 | 5 | PAY-01, PAY-02, PAY-03, PAY-05, PAY-07 | T-15-10 | Offline `PreviewScaffold` payment fixtures + 12 Light & Dark previews in `ScreenPreviews.kt` + full debug/release test suite (613/613 across 87 suites each) + automated static safety scan (0 hits for `android.webkit`/`demo-checkout`/`Color(0x`) | unit | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug --console=plain` + static scan across payment/fines files | ✅ | ✅ green |
| 15-05-02 | 05 | 5 | PAY-07 | T-15-10 | `Pixel_5` `PreviewActivity` visual capture & `read_file` inspection of all 12 Light/Dark + 4 `1.3x` font-scale PNGs (plus 6 mid/bottom scroll shots = 22 inspected PNGs total) with zero production payment writes, `15-VALIDATION.md` Nyquist sign-off, clean device teardown, and `graphify update .` | emulator preview | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug --console=plain` + `15-VALIDATION.md` sign-off + 16+ `Pixel_5` `PreviewActivity` PNGs | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `app/src/test/java/com/example/stismartlib/PaymentEligibilityAndDtoTest.kt` — covers `PAY-01` DTO decoding (`FineObligationDto`, `ServiceChargeDto`, `PaymentDtos`) & eligibility rules
- [x] `app/src/test/java/com/example/stismartlib/PaymentCheckoutRulesTest.kt` — covers `PAY-02` URL allowlist, partial-amount centavo validation, checkout navigation branching
- [x] `app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt` — covers `PAY-05` quote/checkout/resume/cancel/sync contracts, `requestKey` idempotency, `Succeeded` 5-list `reloadAfterWrite`, late-reply `auth.tracked` guard, error mapping
- [x] `app/src/test/java/com/example/stismartlib/PaymentResultContractTest.kt` — covers `PAY-03` UUID validation, `/check` → `/read` fallback, 4×15s auto-check cap, state headings & status copy
- [x] Update `app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt` — append `repo.payments` to `owners(repo)`

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| `Pixel_5` light, dark (`darkTheme = true`), and `1.3x` font scale visual check via `PreviewActivity` for `FinesScreenPreview` / `FinesScreenDarkPreview`, `PaymentReviewDialogPreview` / `PaymentReviewDialogDarkPreview`, `OnsitePaymentInfoDialogPreview` / `OnsitePaymentInfoDialogDarkPreview`, `PaymentResultInProgressPreview` / `PaymentResultInProgressDarkPreview`, `PaymentResultCompletePreview` / `PaymentResultCompleteDarkPreview`, and `PaymentResultReviewPreview` / `PaymentResultReviewDarkPreview` | PAY-01, PAY-02, PAY-03, PAY-07 (D-16) | Compose modal scrolling, dark-mode contrast, button wrapping, and `1.3x` font scale clipping cannot be verified by JVM unit tests alone; real payments must NEVER be sent to production (`PAY-07`) | Build and install debug APK (`./gradlew :app:installDebug --console=plain`), capture all 12 Light/Dark + 4 `1.3x` seeded `PreviewActivity` PNGs on `Pixel_5` (7s settle wait), inspect every PNG via `read_file`, fix any layout/contrast defects, restore `font_scale 1.0`, `cmd uimode night auto`, `pm clear com.example.stismartlib`, `adb emu kill` |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 45s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-12-10 (Plan 15-05)

---

## Emulator Visual Verification Record (Plan 15-05, 2026-12-10)

Device: `Pixel_5` AVD (Android 16, `1080x2340`, camera-less `-camera-back none -camera-front none -no-snapshot-load`), debug APK via `:app:installDebug`, strictly offline seeded `PreviewActivity` only (`!session.isAuthenticated`). Zero sign-in, zero credentials, zero network calls, zero production payment writes (`PAY-07`, `D-00b`).

Unit suites & static checks: Debug `613/613` across `87` suites passed, Release `613/613` across `87` suites passed, `:app:assembleDebug` passed, static safety scan across `dashboard/payments/`, `ui/payments/`, `data/PaymentRepository.kt`, `data/PaymentRules.kt`, and `dashboard/account/FinesScreen.kt` reported `0` non-comment hits for `android.webkit`, `demo-checkout`, or `Color(0x`.

Screenshots live in git-ignored `build/uishots/phase15/` (absolute: `C:/Users/Ethan/AndroidStudioProjects/STI ILMS/build/uishots/phase15/`). Every PNG below was opened and visually inspected via `read_file`:

| # | Capture | File (`build/uishots/phase15/*.png`) | Size | Result |
|---|---------|--------------------------------------|------|--------|
| 1 | FinesScreen (Light) | `01-fines-light.png`, `01c-fines-mid-light.png`, `01b-fines-scrolled-light.png` | 190 KB / 145 KB / 135 KB | PASS. Updated header & `"How to pay"` banner, Row 1 (`Fine` with `"Pay"`), Row 2 (`LostBook` `"Replacement charge"` with `"View payment"` + inline `PaymentStatusPanel` showing `"Payment in progress"`, `₱465.00`, Check status / Continue payment / Cancel online payment / View details), and `Other service charges` (`"Library card replacement"` with `"Pay"` + collapsible `"Payment records (1)"`) render cleanly |
| 2 | FinesScreen (Dark) | `02-fines-dark.png`, `02c-fines-mid-dark.png`, `02b-fines-scrolled-dark.png` | 192 KB / 148 KB / 136 KB | PASS. All cards, borders, `"How to pay"` banner, `Unpaid` / `Partially Paid` badges, `PaymentStatusPanel`, and `linkInk()` `"Payment records (1)"` have crisp AA contrast |
| 3 | PaymentReviewDialog (Light) | `03-payment-review-light.png` | 182 KB | PASS. `"Review payment"`, `ElmsBannerTone.Warning` Practice mode banner, `"Pay part of the balance"` selected with `"20.00"`, GCash method + `"Prefer to pay onsite?"`, `PaymentSummaryCard` (`Total to pay ₱20.50`, `Balance after payment ₱5.00`), `"Payment limits"` |
| 4 | PaymentReviewDialog (Dark) | `04-payment-review-dark.png`, `04b-payment-review-bottom-dark.png` | 183 KB / 172 KB | PASS. Practice mode `ElmsBannerTone.Warning` highly legible on dark surface; `"Prefer to pay onsite?"`, `"Payment limits"`, `PaymentTrustNote`, and `"Continue to Xendit"` crisp and unobstructed |
| 5 | OnsitePaymentInfoDialog (Light) | `05-onsite-info-light.png` | 80 KB | PASS. `"Pay at the library"`, both exact web paragraphs, full-width primary `"Close"` button |
| 6 | OnsitePaymentInfoDialog (Dark) | `06-onsite-info-dark.png` | 81 KB | PASS. High-contrast card border, body copy, and primary `"Close"` button on dark surface |
| 7 | PaymentResultInProgress (Light) | `07-result-in-progress-light.png`, `07b-result-in-progress-bottom-light.png` | 162 KB / 160 KB | PASS. `"Back to library fines"`, info clock icon, `"Payment in progress"`, summary (`Total to pay ₱25.50`), details card (Manila time + single-line monospace UUID), embedded `PaymentStatusPanel` (no `View details`), trust disclaimer, `"Back to library fines"`, `"Refresh status"`, `PaymentTrustNote` |
| 8 | PaymentResultInProgress (Dark) | `08-result-in-progress-dark.png` | 165 KB | PASS. Info icon, `linkInk()` back link, summary/details cards, dividers, and status panel readable with clean contrast |
| 9 | PaymentResultComplete (Light) | `09-result-complete-light.png` | 154 KB | PASS. Green check hero icon, `"Payment complete"`, `"Total paid ₱25.50"`, `"Paid"` panel with primary `"Download payment record"` button |
| 10 | PaymentResultComplete (Dark) | `10-result-complete-dark.png` | 156 KB | PASS. Dark semantic success icon, `"Payment complete"`, details card, and `"Download payment record"` crisp |
| 11 | PaymentResultReview (Light) | `11-result-review-light.png` | 166 KB | PASS. Warning hero icon, `"Payment needs review"`, `"Replacement charge · Refactoring"`, `"Total to pay ₱465.00"` (no `"Balance after payment"` for `LostBook`), `"Needs review"` panel with warning banner |
| 12 | PaymentResultReview (Dark) | `12-result-review-dark.png` | 166 KB | PASS. Dark semantic warning hero icon and `ElmsBannerTone.Warning` helper banner legible with strong contrast |
| 13 | FinesScreen (`1.3x` font) | `13-fines-130.png` | 194 KB | PASS. Header, stat cards, `"How to pay"` banner, and history heading wrap cleanly with zero clipping or overlap |
| 14 | PaymentReviewDialog (`1.3x` font) | `14-payment-review-130.png` | 199 KB | PASS. Warning banner, radio rows with trailing `₱25.00`, amount input, GCash card, and summary wrap cleanly without overlap |
| 15 | OnsitePaymentInfoDialog (`1.3x` font) | `15-onsite-info-130.png` | 102 KB | PASS. Card grows vertically for scaled body copy; `"Close"` button intact |
| 16 | PaymentResultComplete (`1.3x` font) | `16-result-complete-130.png` | 166 KB | PASS. Heading, summary rows, details rows, and monospace UUID wrap cleanly across two lines with zero clipping |

Teardown confirmed: `settings put system font_scale 1.0` verified (`1.0`), `cmd uimode night auto` verified (`Night mode: auto`), `/sdcard/s.png` removed, `pm clear com.example.stismartlib` returned `Success`, `run-as com.example.stismartlib ls shared_prefs` reported `ls: shared_prefs: No such file or directory`, and `adb emu kill` terminated the emulator cleanly (exit code `0`).
