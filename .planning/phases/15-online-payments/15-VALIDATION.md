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
| 15-01-01 | 01 | 1 | PAY-01, PAY-02 | T-15-01 | `validateProviderCheckoutUrl` accepts only `https://dev.xen.to` / `https://checkout-staging.xendit.co` (no userinfo/port/fragment); `POST /quote` omits null `"amount"`; `POST /checkout` runs even when `demoWalletEnabled == true` (never `/demo-checkout`); zero `WebView` | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.PaymentCheckoutRulesTest" --tests "com.example.stismartlib.PaymentEligibilityAndDtoTest" --console=plain` | ❌ W0 | ⬜ pending |
| 15-02-01 | 02 | 2 | PAY-05 | T-15-02 | `PaymentRepository` clears all `MutableState` fields on logout (`LogoutClearsStateTest` covers `repo.payments`); `auth.tracked` drops late cross-account replies; `requestKey` UUID reused per `quoteId`; `Succeeded` runs 5-list `reloadAfterWrite` | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.PaymentRepositoryContractTest" --tests "com.example.stismartlib.LogoutClearsStateTest" --console=plain` | ❌ W0 | ⬜ pending |
| 15-03-01 | 03 | 3 | PAY-01, PAY-02 | T-15-03 | `FinesScreen` mounts `PaymentAction` on `Fine`, `LostBook`, and `Other` charges with bounded-concurrency `GET /options`; `PaymentReviewDialog` supports full/partial rules + Practice mode banner + `OnsitePaymentInfo`; Custom Tab launch uses `androidx.browser:browser:1.9.0` + `ACTION_VIEW` fallback | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.PaymentEligibilityAndDtoTest" --tests "com.example.stismartlib.FinesParityTest" --console=plain` | ❌ W0 / ✅ | ⬜ pending |
| 15-04-01 | 04 | 4 | PAY-03 | T-15-04 | `PaymentResultScreen` validates payment UUID before network call, runs `POST /:id/check` with `GET /:id` fallback on open and `ON_RESUME`, enforces 4×15s foreground auto-check cap, wires all 4 status actions including `/user/service-charges/receipts/{id}/pdf` | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.PaymentResultContractTest" --console=plain` | ❌ W0 | ⬜ pending |
| 15-05-01 | 05 | 5 | PAY-07 | T-15-05 | Seeded Phase 15 previews + full debug/release unit test suite + `Pixel_5` `PreviewActivity` light/dark/1.3x visual verification with zero production payment writes | unit + emulator preview | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug --console=plain` | ✅ (`ScreenPreviews.kt`) | ⬜ pending |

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
| `Pixel_5` light, dark (`darkTheme = true`), and `1.3x` font scale visual check via `PreviewActivity` for `FinesScreenPreview` / `FinesScreenDarkPreview`, `PaymentReviewDialogPreview` / `PaymentReviewDialogDarkPreview`, `OnsitePaymentInfoDialogPreview` (light & dark), `PaymentResultInProgressPreview` (light & dark), `PaymentResultCompletePreview` (light & dark), and `PaymentResultReviewPreview` | PAY-01, PAY-02, PAY-03, PAY-07 (D-16) | Compose modal scrolling, dark-mode contrast, button wrapping, and `1.3x` font scale clipping cannot be verified by JVM unit tests alone; real payments must NEVER be sent to production (`PAY-07`) | Build and install debug APK (`./gradlew :app:installDebug --console=plain`), capture seeded `PreviewActivity` PNGs on `Pixel_5` (6s settle wait), inspect every PNG via `read_file`, fix any layout/contrast defects, restore `font_scale 1.0`, `pm clear com.example.stismartlib`, `adb emu kill` |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 45s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
