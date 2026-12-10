---
phase: "15"
slug: "online-payments"
status: verified
# threats_open = count of OPEN threats at or above workflow.security_block_on severity (the blocking gate)
threats_open: 0
asvs_level: 1
block_on: high
created: "2026-12-10"
---

# Phase 15 — Security

> Per-phase security contract: threat register, accepted risks, and audit trail.
> Register built from `<threat_model>` sections of `15-01-PLAN.md`..`15-05-PLAN.md` and audited post-fixes (`eb07f45..2e09519`).

---

## Trust Boundaries

| Boundary | Description | Data Crossing |
|----------|-------------|---------------|
| API JSON -> Android DTOs / Rules | Untrusted server-returned `checkoutUrl`, `paymentId`, and numeric balances enter `PaymentDtos` and `PaymentRules` before any browser handoff or API call | Checkout URLs, UUIDs, centavo balances, server error codes |
| Gradle build -> Google Maven | External AndroidX artifact `androidx.browser:browser:1.9.0` enters app compile/runtime classpath | `browser-1.9.0.pom` (pure Java) |
| Async network replies -> Repository `MutableState` | In-flight payment option/check responses can arrive after sign-out or account switch | Cached payment options, active payment state, reload state |
| Server error payloads -> UI banners | Unsanitized API/exception text could expose internal server dumps or stack traces | Sanitized user-facing messages |
| Android App -> External Browser / Custom Tab | Untrusted checkout URLs cross an Intent boundary; unverified URLs could phish credentials or open unintended intents | HTTPS provider URL (zero Bearer tokens) |
| Navigation route arg (`paymentId`) -> REST path | Untrusted/malformed `paymentId` could cause path traversal or invalid REST calls if not validated before constructing `api/v1/user/payments/{id}/check` | Canonical UUID `paymentId` |
| Custom Tab lifecycle return -> UI payment state | Returning from browser tab does not prove settlement; trusting return intent alone would spoof paid status | Server-verified payment status |
| Emulator / Preview runtime -> Production API | Offline `PreviewActivity` renders and unauthenticated taps must never contact production (`PAY-07` / `D-00b`) | Guarded by `session.isAuthenticated` |

---

## Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation / Evidence | Status |
|-----------|----------|-----------|----------|-------------|-----------------------|--------|
| T-15-01 | Spoofing / Tampering | `PaymentRules.validateProviderCheckoutUrl` | high | mitigate | `app/src/main/java/data/PaymentRules.kt:13-41` enforces `https://`, exact allowlist `{"dev.xen.to", "checkout-staging.xendit.co"}`, `<= 2048` chars, and rejects `#`/fragment, `@`/userinfo, `:`/explicit port; `resolveCheckoutAction` at `:52-70`; `PaymentCheckoutRulesTest.kt:37-126` | closed |
| T-15-02 | Information Disclosure | `PaymentDtos.kt` & `PaymentQuoteRequest` | medium | mitigate | `PaymentOptionsDto` (`PaymentDtos.kt:46-55`) omits `demoAccounts` (D-01); `PaymentQuoteRequest.amount = null` omitted by Gson (`:62-67`); `PARTIAL_AMOUNT_REGEX`, `parsePartialAmountCentavos`, `formatQuoteAmountParam` (`PaymentRules.kt:20,76-89`); `PaymentEligibilityAndDtoTest.kt:153-198`, `PaymentCheckoutRulesTest.kt:128-160,316-339` | closed |
| T-15-03 | Information Disclosure | `PaymentRepository` / `LibraryRepository.clearFeatureData` | high | mitigate | `MutableState`-only state (`PaymentRepository.kt:33-37`), `!auth.session.isAuthenticated` & `requireAuthenticated()` guards (`:40,101,228-232`), `auth.tracked` / `isStillSignedInAs` under `auth.sessionWriteLock`, `clear()` (`:222-226`), `DashboardListsRepository.kt:282-306`, `LibraryRepository.kt:497-504`, `LogoutClearsStateTest.kt:36,108-122,197-260`, `PaymentRepositoryContractTest.kt:170-185,441-492,804-837` | closed |
| T-15-04 | Tampering / Repudiation | `PaymentRepository.checkoutPayment` & `checkOrReadPayment` | high | mitigate | `PaymentCheckoutRequest(quoteId, requestKey)` (`PaymentRepository.kt:133-150`), `isValidPaymentUuid` check before `/check` (`:157-159`), skips `GET /:id` fallback on 401/`SessionEndingCodes`/`!isStillSignedInAs` (`:165-174`), `succeededReloadedIds` rollback on `CancellationException` (`:277-297`), 5-list `reloadAfterPaymentSucceeded` (`LibraryRepository.kt:307-319`), `PaymentRepositoryContractTest.kt:259-358,405-439,744-802` | closed |
| T-15-05 | Information Disclosure | `UserFacingErrors.kt` | medium | mitigate | Explicit mappings for all 18 payment codes (`UserFacingErrors.kt:68-103`) + `sanitizeApiMessage` (`:110,153-180`); `PaymentRepositoryContractTest.kt:614-647` | closed |
| T-15-06 | Spoofing / Information Disclosure | `CheckoutTabLauncher.kt` & `AndroidManifest.xml` | high | mitigate | `<queries>` `CustomTabsService` (`AndroidManifest.xml:8-12`); `launchCheckoutTab` defense-in-depth `validateProviderCheckoutUrl`, `CustomTabsIntent` `setShowTitle(true)` + `Intent.ACTION_VIEW` fallback, zero `WebView`, zero Bearer token in URL (`CheckoutTabLauncher.kt:27-68`) | closed |
| T-15-07 | Tampering / Repudiation | `PaymentAction.kt`, `PaymentReviewDialog.kt`, `FinesScreen.kt` | high | mitigate | `rememberSaveable` `showReview`/`showOnsite`, single-flight `busyAction`, `reloadPaymentOptionsSafely`, `showPayButton` hides Pay when open payment exists (`PaymentAction.kt:244-248,309,340,386,413,473-490,566-579`); `rememberSaveable` quote/`requestKey`, non-dismissible while `busy`, single-flight `onContinue`, `isAuthenticated` guards (`PaymentReviewDialog.kt:119-144,159-165,209-214,241-286,333`); `ServiceChargeRow` keyed by `charge.id`, `isAuthenticated` guards (`FinesScreen.kt:92,98-123,186,217,313,503`) | closed |
| T-15-08 | Tampering / Repudiation | `PaymentResultScreen.kt` | high | mitigate | Server check via `checkOrReadPayment` on open and `ON_STOP`->`ON_RESUME`, `repeatOnLifecycle(STARTED)` + `runPaymentAutoChecks(maxChecks = 4, delayMs = 15_000L)`, web trust disclaimer (`PaymentResultScreen.kt:92-167,331-335`); `PaymentResultContractTest.kt:244-398` | closed |
| T-15-09 | Tampering | `PaymentResultScreen.kt` / `PaymentRules.isValidPaymentUuid` | medium | mitigate | `PAYMENT_UUID_REGEX` & `isValidPaymentUuid` (`PaymentRules.kt:21,172`) checked in `PaymentResultScreen.kt:65,75,84,93,116-120,138,154,175` and `PaymentRepository.kt:157-159`; `PaymentResultContractTest.kt:118-149` pins 0 HTTP requests on traversal/malformed IDs | closed |
| T-15-10 | Repudiation / Information Disclosure | `PreviewScaffold.kt`, `ScreenPreviews.kt`, `Pixel_5` verification | high | mitigate | Offline `PreviewApp` (`PreviewScaffold.kt:71-97,258-384`; `ScreenPreviews.kt:589-617,1020-1274`), `!isAuthenticated` guards across UI and repository layers, zero prod writes & clean `Pixel_5` teardown recorded in `15-VALIDATION.md:87-114`, `PaymentRepositoryContractTest.kt:170-185,804-837` | closed |
| T-15-SC | Tampering | `androidx.browser:browser:1.9.0` | high | mitigate / accept | `gradle/libs.versions.toml:20,55`, `app/build.gradle.kts:119`, verified `[OK]` official AndroidX artifact in `15-RESEARCH.md`; Plans 02–05 add no new packages | closed |

*Status: open · closed · open — below high threshold (non-blocking)*
*Severity: critical > high > medium > low — only open threats at or above workflow.security_block_on count toward threats_open*
*Disposition: mitigate (implementation required) · accept (documented risk) · transfer (third-party)*

---

## Accepted Risks Log

No accepted risks beyond `T-15-SC` low-severity dependency non-addition notes in Plans 15-02..15-05 (mitigated in Plan 15-01).

---

## Security Audit Trail

| Audit Date | Threats Total | Closed | Open | Run By |
|------------|---------------|--------|------|--------|
| 2026-12-10 | 11 | 11 | 0 | `gsd-security-auditor` (ASVS L1, `block_on: high`) |

---

## Sign-Off

- [x] All threats have a disposition (mitigate / accept / transfer)
- [x] Accepted risks documented in Accepted Risks Log
- [x] `threats_open: 0` confirmed
- [x] `status: verified` set in frontmatter

**Approval:** verified 2026-12-10 (Verdict: `SECURED`, `threats_open: 0`)
