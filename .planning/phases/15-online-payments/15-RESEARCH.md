# Phase 15: Online Payments - Research

**Researched:** 2026-12-10
**Domain:** Android online payments (GCash / Xendit sandbox hosted checkout via Chrome Custom Tabs, authoritative server verification, idempotent checkout, Compose UI parity with `StiOrmocLibrary`)
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
- **D-00:** Copy the web's text word for word (Phase 12 D-12 / Phase 13 D-00 / Phase 14 D-00): headings, labels, buttons, helper text, dialog copy, status labels, trust notes, and error copy. Change only browser-only words and drop staff-portal links. Keep the drawer and bottom bar; no raw hex in screens (`MaterialTheme.colorScheme` / `Color.kt`); no raw server error text (`userFacingMessage`).
- **D-00a:** Every accepted write or completed payment reloads related lists via `reloadAfterWrite`, and every background/async load is guarded by `auth.tracked` so late replies never write another account's data (Core Value). Every new repository state field MUST clear on logout/session end and pass `LogoutClearsStateTest`.
- **D-00b:** Hard test-mode & safety rule (`PAY-07`, Phase 15 success criterion 5): every payment check runs against the fake API (`routedLibraryApi`) and seeded emulator previews only. Never open a real payment or send payment writes against production during development or verification; any real test on production is strictly Ethan's own call on a device.
- **D-01:** Always start checkout through `POST /api/v1/user/payments/checkout` (`{quoteId, requestKey}`) and open the hosted checkout URL in a Chrome Custom Tab — **never** ask for a mobile number, PIN, card, or wallet details inside the app, even if `PaymentOptions.demoWalletEnabled` is `true` (honors `PAY-02` strictly and works with Bearer-token auth without browser cookies). Researcher must verify whether production `/user/payments/checkout` succeeds when `demoWalletEnabled` is `true`, and ensure any server refusal surfaces a clean user-facing message.
- **D-02:** Enforce web's exact `providerCheckout()` URL allowlist in pure Kotlin before opening any browser tab: `https://` scheme only, host strictly in `{"dev.xen.to", "checkout-staging.xendit.co"}`, and no `username`, `password`, explicit `port`, or `#fragment`. Reject any other URL with `"This checkout address could not be verified. Contact the library."` — **Reversibility:** reversible — changing the host allowlist for live Xendit later is a one-line constant update.
- **D-03:** Add `androidx.browser:browser` (stable version via `gradle/libs.versions.toml`) and launch validated checkout URLs via `CustomTabsIntent` (`setShowTitle(true)`, themed with STI brand color). Fall back cleanly to the default external browser (`Intent.ACTION_VIEW`) if no Custom Tabs provider is installed, and show an error banner on `ActivityNotFoundException` — **never** fall back to an in-app `WebView`.
- **D-04:** Match `payment-navigation.ts` branching after `POST /user/payments/checkout` (and `POST /:id/resume`): if `checkoutUrl` is present, validate via D-02, navigate to `PaymentResult/{paymentId}`, and launch the Custom Tab; if `checkoutUrl` is null and `practiceCheckout == true` with state `Active` or `Succeeded`, open `PaymentResult/{paymentId}` directly without opening a browser tab; otherwise stay in place and show an error banner.
- **D-05:** Present `Review payment` (`PaymentReview`) as a full-screen modal dialog / bottom sheet over `FinesScreen`, non-dismissible while checkout is submitting (`"Opening secure checkout…"`). When a student taps `"Pay"` and `!options.enabled || !options.paymentAllowed || options.methods` has no `GCASH`, show web's `OnsitePaymentInfo` dialog (`"Pay at the library"`, no online transaction fee).
- **D-06:** Match web's exact amount-selection rules inside `Review payment`: `Fine` and `Other` offer `"Pay full balance"` (default) and `"Pay part of the balance"` (decimal input validated against `^\d+(\.\d{1,2})?$`, `> 0`, `<= balanceCentavos`, with 250ms debounced `POST /user/payments/quote`), displaying `PaymentSummary` (Total to pay, Payment amount, Transaction fee, and Balance after payment for `Fine`), collapsible `"Prefer to pay onsite?"` and `"Payment limits"` details, and the `"Practice mode — sandbox GCash checkout only. No real money is charged."` banner when `isSample || localPreview || demoWalletEnabled`. `LostBook` is always full balance only (`"Replacement charge"`).
- **D-07:** Match `PaymentAction.tsx`'s per-row option loading: on `FinesScreen`, fetch `GET /api/v1/user/payments/options?kind=...&targetId=...` for each unpaid row (`balance > 0`, bounded concurrency, guarded by `auth.tracked`) so exact `Pay` eligibility (`allowNew && paymentAllowed && balanceCentavos != 0`) and any existing `active` payment (`PaymentStatusPanel` inline on the row) are immediately visible without letting the user start a duplicate payment.
- **D-08:** Guarantee idempotent, duplicate-free checkout (`PAY-05`): generate one `requestKey` UUID per `quote.paymentId` stored in `rememberSaveable` (reused across retries and rotation; regenerated only when `quote.paymentId` changes), enforce a single-flight `busy` lock on `"Continue to Xendit"`, and hide `"Pay"` whenever the charge already has an open payment (`Active`, `Prepared`, `Creating`, `Review`).
- **D-09:** Add a dedicated stacked route `DashboardRoute.PaymentResult` (`PaymentResult/{paymentId}`, matching `PaymentResultPage.tsx`) alongside the inline `PaymentStatusPanel` on `FinesScreen`. Navigate to `PaymentResult/{paymentId}` before launching the Custom Tab so closing/returning from the Custom Tab lands directly on the verified result screen; also reachable via `"View details"` in `PaymentStatusPanel` and `"View payment"` on fine rows with `localPaymentId`, and directly reusable by Phase 16 Printing & Transactions.
- **D-10:** Verify payment status exclusively from the server — never trust browser return alone (`PAY-03`). On `PaymentResultScreen` open AND on every `Lifecycle.Event.ON_RESUME` (when returning from the Custom Tab), call `POST /api/v1/user/payments/{id}/check` (falling back to `GET /api/v1/user/payments/{id}` if `/check` fails). While state is `Active`, `Prepared`, or `Creating`, run up to **4 automatic foreground checks** spaced **15 seconds** apart (stopping immediately on background, sign-out, or terminal state), with manual `"Check status"` and `"Refresh status"` buttons and web's exact trust note (`"Returning from checkout does not confirm payment. Only a verified payment updates this status."`).
- **D-11:** Wire all four `PaymentStatusPanel` actions matching `PaymentAction.tsx`: `"Check status"` (`POST /:id/check`), `"Continue payment"` (`POST /:id/resume` → validate URL & reopen Custom Tab, shown when `!cancellationPending && state in [Active, Prepared]`), direct `"Cancel online payment"` (`POST /:id/cancel`, single-flight busy lock, showing web's `cancellationPending` notice when reserved), and `"Download payment record"` PDF when `Succeeded && receiptId != null` (reusing existing `sharePdf()` for `Fine`/`LostBook` and `Other` service charge receipts).
- **D-12:** Keep zero broken navigation links before Phase 16 builds `Transactions` (`PAY-04`): on `PaymentResultScreen`, top/bottom back navigation returns to `Fines` (`"Back to library fines"` alongside `"Refresh status"`), deferring the `"Back to Transactions"` link and the `FinesScreen` Transactions link button to Phase 16.
- **D-13:** Wire `Pay` (`PaymentAction`) across all three charge types on `FinesScreen` matching `StudentFinesPage.tsx` and `ServiceChargesPanel.tsx`: `Fine` (overdue fines & manual infractions with `balance > 0`), `LostBook` (confirmed replacement charges with `balance > 0`), and `Other` (`"Other service charges"` with `balance > 0 && status != "Cancelled"`), plus `"View payment"` when `localPaymentId != null`, `"Payment records (N)"` PDF sharing on service charges, and updated `"How to pay"` banner wording (`"Select Pay beside an eligible charge, or bring your school ID to pay in cash at the library counter. Confirmed payments appear in Transactions."`). Printing (`kind = Printing`) stays in Phase 16, while `PaymentKind` supports it from day one.
- **D-14:** On `FinesScreen` load / pull-to-refresh, run a best-effort `POST /api/v1/user/payments/sync` (failures ignored so sync errors or rate limits never block loading fines). Whenever any payment reaches `Succeeded` (on `PaymentResultScreen` or inline `PaymentStatusPanel`), trigger `reloadAfterWrite` across **Fines, Service Charges, Clearance, Printing history, and Cart state (`loadCartState`)**, guarded by `auth.tracked`, so every balance-dependent screen (and Phase 14's `cartOutstandingBalance` guard) updates without manual refresh (`PAY-05`).
- **D-15:** Create a dedicated feature repository `app/src/main/java/data/PaymentRepository.kt` behind the `LibraryRepository` facade (following the Phase 4 split) to own payment options cache, quote/checkout/check/resume/cancel/sync calls, active result state, and payment record PDF downloads — cleared completely on logout/session end and guarded by `LogoutClearsStateTest`.
- **D-16:** Planned without a separate `UI-SPEC` (same as Phases 13 and 14): `15-RESEARCH.md` plus the web payment components serve as the design contract. Verify all payment endpoints, states, URL allowlisting, `requestKey` idempotency, `ON_RESUME` / 4-check polling logic, auto-refresh, and logout clearing with JVM fake-API unit tests (`routedLibraryApi`), and visually verify all new/modified UI (`FinesScreen` with Pay & active status, `PaymentReviewDialog`, `OnsitePaymentInfoDialog`, `PaymentResultScreen` across states) on `Pixel_5` via `PreviewActivity` in light, dark (`darkTheme = true`), and `1.3x` font scale with zero production payment writes.

### Claude's Discretion
- Exact Compose layout of `PaymentReviewDialog`, collapsible `"Prefer to pay onsite?"` / `"Payment limits"` disclosures, and `PaymentStatusPanel` button wrapping on compact phones, using existing `Elms*`, `Portal*`, `SectionCard`, `StatusBadge`, and `AppDialog` components.
- Concurrency cap (e.g., semaphore of 4) for parallel per-row `GET /user/payments/options` fetches on `FinesScreen`.
- Plan split, wave ordering, and tracer slice boundaries.

### Deferred Ideas (OUT OF SCOPE)
- Printing pay-now / pay-later flow (`PrintPriceReview`, `PayLaterNotice`, Pay on unpaid print requests) — **Phase 16** (`PRT-01`, `PRT-02`).
- `Transactions` screen (`UserPaymentsPage` + `"Back to Transactions"` links on `PaymentResultScreen` and `FinesScreen`) — **Phase 16** (`PAY-04`).
- Refund requests (`RefundRequestDialog`, `RefundRequestsNotice`, `RefundTimeline` actions) — **Phase 16** (`PAY-06`).
- Printing payment proof upload panel (`PaymentProofPanel` on `PaymentResultPage` for `kind == 'Printing'`) — **Phase 16**.
- Android App Links (`assetlinks.json`) to intercept `https://<web-host>/payments/result?payment=<id>` automatically back into the app (requires server-side `.well-known/assetlinks.json` hosted by John; `ON_RESUME` status verification covers returning from Custom Tab cleanly without server changes).
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| PAY-01 | A student sees a Pay action beside each fine or charge that the server marks payable online, with the same eligibility as the web's `PaymentAction` | Verified `FineObligationDto` (`fineId`, `lostBookReportId`, `paymentAllowed`, `localPaymentId`), `ServiceChargeDto` (`chargeId`, `receipts`), `GET /api/v1/user/payments/options?kind=&targetId=`, and exact `canStart` + `OnsitePaymentInfo` eligibility logic from `PaymentAction.tsx:104-125`, `StudentFinesPage.tsx:67-68`, and `ServiceChargesPanel.tsx:28`. |
| PAY-02 | Pay starts the same checkout the web uses (GCash / online gateway) in a browser tab (Custom Tab), never in a WebView, and never asks for card or wallet details inside the app | Verified `POST /api/v1/user/payments/checkout` works in both gateway and `localPaymentPreview` modes (including when `demoWalletEnabled == true`), `androidx.browser:browser:1.9.0` (pure Java, Kotlin 2.0.21 compatible), `CustomTabsIntent` + `ACTION_VIEW` fallback, and strict `providerCheckout()` URL allowlist (`dev.xen.to`, `checkout-staging.xendit.co`). |
| PAY-03 | Back in the app, the student sees the payment result (paid, pending, failed or expired) read from the server, never trusted from the redirect alone | Verified `PaymentResultPage.tsx` contract: UUID validation, `POST /:id/check` with `GET /:id` fallback, `ON_RESUME` re-check on return from Custom Tab, 4 × 15 s foreground auto-checks for `Active`/`Prepared`/`Creating`, manual `"Check status"` / `"Refresh status"`, exact state icons/headings/status labels, and trust note. |
| PAY-05 | A completed payment updates fines and printing without a manual refresh; tapping Pay again or retrying never creates a second payment for the same charge | Verified `rememberSaveable` per-`quote.paymentId` UUID `requestKey` + single-flight `busy` lock + server-side `PAYMENT_ALREADY_ACTIVE` / `PAYMENT_RETRY_CONFLICT` idempotency, hiding `"Pay"` while open payment exists, and `reloadAfterWrite` fan-out across Fines, Service Charges, Clearance, Printing history, and Cart state (`loadCartState`). |
| PAY-07 | Payment work is tested with the fake server and the gateway's test mode only; the app work never opens a real payment against production | Verified all unit/contract tests run against `routedLibraryApi` + `FakeSessionStore` (zero network), all visual checks run on `Pixel_5` via `PreviewActivity` with seeded `PreviewApp` fixtures (zero production auth or writes), and read-only production probes used unauthenticated requests with zero mutations. |
</phase_requirements>

## Project Constraints (from CLAUDE.md)

- **Test command (`CLAUDE.md:16`):** `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` (baseline 264+ tests; both debug and release host unit tests MUST stay green).
- **Android SDK & emulator (`CLAUDE.md:17`):** Windows; `adb` at `$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe`; camera-less AVD `Pixel_5` (`-camera-back none -camera-front none -no-snapshot` or `-no-snapshot-load`). Always clear app data (`pm clear com.example.stismartlib`) and reset `font_scale` / `uimode` after visual checks.
- **Production & server repo (`CLAUDE.md:18`):** Production API is `https://sti-ormoc-smart-library.vercel.app/`; server repo `JohnBazty/StiOrmocLibrary` is strictly read-only (`C:\Users\Ethan\Documents\github\StiOrmocLibrary`).
- **Git hygiene (`CLAUDE.md:19`):** Never stage Ethan's dirty files (`.gitignore`, `.idea/*`, `.planning/config.json`, `gradle.properties`, `gradle-wrapper.properties`, untracked `.cursor/`, `docs/qa/`, `ponytail/`, `.planning/state.json`); always stage by explicit path.
- **Graphify (`CLAUDE.md:5-9, 20`):** Query `graphify-out/graph.json` before broad searches and run `graphify update .` after code modifications.
- **Safety (`CLAUDE.md:21`, `D-00b`):** Never type credentials or submit mutations against production; zero payment writes against production.
- **Reliability invariants (`CLAUDE.md:26-29`):**
  - Wrap every post-write reload in `reloadAfterWrite` (WR-01).
  - Route every loader through `auth.tracked` and guard identity/state writes under `auth.sessionWriteLock` (WR-02).
  - Always rethrow `kotlinx.coroutines.CancellationException` in coroutine `catch` blocks (WR-04).
- **Design system (`sti-design-system/SKILL.md`):** Never use raw `Color(0xFF...)` in screens/composables; use `MaterialTheme.colorScheme.*`, `MaterialTheme.semanticColors.*`, `linkInk()`, and shared `Portal*` / `Elms*` / `SectionCard` / `StatusBadge` components with Lucide icons (`com.composables.icons.lucide.*`).

## Summary

Phase 15 wires student and faculty online payments onto the Phase 13-reworked `FinesScreen` (covering `Fine`, `LostBook`, and `Other` service charges) and introduces a reusable `PaymentRepository`, `PaymentActionSection` / `PaymentReviewDialog` / `OnsitePaymentInfoDialog`, Chrome Custom Tabs launcher, and `PaymentResultScreen` ready for Phase 16 reuse (Printing & Transactions). All mandatory read-only production probes passed: production is healthy (`databaseSchema.ready: true`), mounts every required `/api/v1/user/payments/*` and receipt route, and serves live frontend bundles invoking those exact endpoints.

Deep backend contract inspection (`StiOrmocLibrary` `main` @ `34dac1a`) settled two crucial questions for planning:
1. **Bearer auth & CSRF:** `requireCsrfForStateChanges` (`auth.middleware.js:35-40`) delegates to `requireJwtCsrf` (`jwt-auth.middleware.ts:45-52`), which bypasses CSRF whenever `authenticationSource !== 'cookie'`. Because `Authorization: Bearer <jwt>` sets `authenticationSource = 'bearer'`, **every `POST /api/v1/user/payments/*` route works with Bearer-token auth alone** — no server changes required.
2. **`demoWalletEnabled` vs `POST /api/v1/user/payments/checkout` (D-01):** In `payments.preview.ts:226-261`, `checkout(actor, body, demo = false)` succeeds even when `demoWalletEnabled == true`. Depending on server provider configuration, it returns either an `Active` payment with a Xendit sandbox `checkoutUrl` (`https://dev.xen.to/...` or `https://checkout-staging.xendit.co/...`) or an `Active` `practiceCheckout == true` payment with `checkoutUrl == null` (`practice-provider.ts:48-57`). Therefore, Android's decision (D-01 + D-04) to always call `POST /api/v1/user/payments/checkout` and never collect mobile numbers, PINs, cards, or wallet details in-app is 100% compatible with every server mode.

Two subtle hazards were also discovered during research and are prevented up front:
- **Web `payments-api.ts:75` path typo vs backend mount:** `payments-api.ts:75` writes `service-charges/receipts/${id}/pdf` (omitting `user/`), whereas `app.js:127` + `service-charges.routes.ts:40` + `ServiceChargesPanel.tsx:12` mount it at **`/api/v1/user/service-charges/receipts/:id/pdf`**. Android MUST use `api/v1/user/service-charges/receipts/{receiptId}/pdf`.
- **`androidx.browser:browser` Kotlin metadata version & `LogoutClearsStateTest` reflection:** `androidx.browser:browser:1.10.0` compiles against `kotlin-stdlib:2.1.20`, which risks metadata incompatibility with this project's Kotlin `2.0.21`; **`androidx.browser:browser:1.9.0`** is pure Java with zero `kotlin-stdlib` dependency and matches `compileSdk 36` / `minSdk 26` / `AGP 9.0.1`. Likewise, `LogoutClearsStateTest` reflects over `MutableState` and `SnapshotStateList` (not `SnapshotStateMap`), so `PaymentRepository` MUST store its options map in `var optionsByTarget by mutableStateOf<Map<PaymentTargetKey, PaymentOptionsState>>(emptyMap())` and register `repo.payments` in `LogoutClearsStateTest.owners(repo)`.

**Primary recommendation:** Build Phase 15 in 4 clean waves: (1) Gradle `androidx.browser:browser:1.9.0` + `PaymentDtos`/`PaymentModels`/`PaymentRules` + `LibraryApi` + `FineObligationDto`/`ServiceChargeDto` extensions, (2) `PaymentRepository` + `LibraryRepository` facade + `LogoutClearsStateTest` + `UserFacingErrors` + contract tests, (3) `CheckoutTabLauncher` + `PaymentActionSection` / `PaymentReviewDialog` / `OnsitePaymentInfoDialog` + `PaymentResultScreen` + `DashboardRoute.PaymentResult` wiring into `FinesScreen` & `DashboardScreen`, and (4) full JVM fake-API test suite + `Pixel_5` `PreviewActivity` light/dark/1.3x visual verification.

## Production Route Probe Verification (Success Criterion 1)

**Probed:** 2026-12-10 against `https://sti-ormoc-smart-library.vercel.app` (unauthenticated read-only `GET` / empty-JSON `POST {}`, zero auth tokens, zero mutations) `[VERIFIED: live curl probes + live Vercel JS bundle + StiOrmocLibrary main]`.

### 1. Health & Schema Readiness
- `GET /api/health` → **HTTP 200 OK**
- Body: `{"success":true,"data":{"service":"sti-library-api","architecture":"modular-monolith","status":"healthy","databaseSchema":{"ready":true,"missingTables":[],"missingColumns":[]}}}`

### 2. Endpoint Probe Matrix

| Method | Path | Unauthenticated Response | Corroboration in Live Vercel JS Bundle (`payments-api-Dex5_Rk8.js`) | Backend Mount (`StiOrmocLibrary` `main`) | Verdict |
|--------|------|--------------------------|--------------------------------------------------------------------|------------------------------------------|---------|
| `GET` | `/api/v1/user/payments/options` | `401 JWT_REQUIRED` | `c+'/options?'+...` | `app.js:129` → `payments.routes.ts:25` | **MOUNTED** |
| `POST` | `/api/v1/user/payments/quote` | `401 JWT_REQUIRED` | `c+'/quote'` | `app.js:129` → `payments.routes.ts:27` | **MOUNTED** |
| `POST` | `/api/v1/user/payments/checkout` | `401 JWT_REQUIRED` | `c+'/checkout'` | `app.js:129` → `payments.routes.ts:28` | **MOUNTED** |
| `POST` | `/api/v1/user/payments/sync` | `401 JWT_REQUIRED` | `c+'/sync'` | `app.js:129` → `payments.routes.ts:26` | **MOUNTED** |
| `GET` | `/api/v1/user/payments/00000000-0000-0000-0000-000000000000` | `401 JWT_REQUIRED` | `c+'/'+encodeURIComponent(e)` | `app.js:129` → `payments.routes.ts:36` | **MOUNTED** |
| `POST` | `/api/v1/user/payments/00000000-0000-0000-0000-000000000000/check` | `401 JWT_REQUIRED` | `c+'/'+encodeURIComponent(e)+'/check'` | `app.js:129` → `payments.routes.ts:33` | **MOUNTED** |
| `POST` | `/api/v1/user/payments/00000000-0000-0000-0000-000000000000/resume` | `401 JWT_REQUIRED` | `c+'/'+encodeURIComponent(e)+'/resume'` | `app.js:129` → `payments.routes.ts:34` | **MOUNTED** |
| `POST` | `/api/v1/user/payments/00000000-0000-0000-0000-000000000000/cancel` | `401 JWT_REQUIRED` | `c+'/'+encodeURIComponent(e)+'/cancel'` | `app.js:129` → `payments.routes.ts:35` | **MOUNTED** |
| `GET` | `/api/v1/user/service-charges/receipts/0/pdf` | `401 JWT_REQUIRED` | Backend snapshot `0b16dd69` + `app.js:127` | `app.js:127` → `service-charges.routes.ts:40` | **MOUNTED** |
| `GET` | `/api/v1/fines/receipts/0.pdf` | `401 JWT_REQUIRED` | `fines/receipts/${t.receiptId}.pdf?download=1` | `app.js:176` → `fines.routes.ts:18` | **MOUNTED** |

### 3. Negative Control Analysis & Live Bundle Parity
- **Negative controls probed:** `GET /api/v1/__nonexistent_probe__`, `GET /api/v1/user/__nonexistent_probe__`, `GET /api/v1/user/payments/__nonexistent_probe__`, `POST /api/v1/user/payments/00000000-0000-0000-0000-000000000000/__nonexistent__` all returned `401 JWT_REQUIRED`, and `GET /api/ __nonexistent_probe__` returned `401 AUTHENTICATION_REQUIRED`. This is expected because `app.use('/api/v1', authenticateJwt, ensureActiveJwtAccount, requireCsrfForStateChanges)` (`app.js:119`) runs globally before route matching (`app.js:189 notFoundBoundary`).
- **Live Vercel JS bundle corroboration:** Fetching `/` → `/assets/index-Csa880-o.js` revealed live deployed chunks `assets/payments-api-Dex5_Rk8.js`, `assets/payment-navigation-7mipH2Ym.js`, `assets/PaymentAction-7Li8tT2x.js`, `assets/PaymentResultPage-ByW_fNaO.js`, and `assets/StudentFinesPage-BJO6diYP.js`. Every single Phase 15 payment route (`options`, `quote`, `checkout`, `sync`, `:id`, `:id/check`, `:id/resume`, `:id/cancel`, `fines/receipts/:id.pdf`), host allowlist (`dev.xen.to`, `checkout-staging.xendit.co`), and 15-second auto-check loop (`15e3`) is active in production.
- **Live-vs-`main` delta (non-blocking):** Live Vercel's `StudentFinesPage-BJO6diYP.js` is slightly behind `origin/main` commit `fb594c8` (the frontend UI refresh that added `ServiceChargesPanel` and client-side PNG receipt canvas to `PaymentAction.tsx`), while the `service-charges` backend routes were already present in Vercel deployment snapshot `0b16dd69`. Because `FinesScreen.kt` already wraps `loadServiceCharges()` in `orNullOnFailure` (Phase 13), service charges soft-fail gracefully if empty/unavailable and work automatically wherever rows exist.
- **Success Criterion 1 status:** **PASSED — proceed with Phase 15 planning.**

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Charge eligibility, fee calculation, quote creation, Xendit session creation, settlement & ledger updates | API / Backend (`StiOrmocLibrary`) | Database / Storage (Supabase / Hosted Preview Store) | Server is the sole authority for balances, fees, GCash availability, and verified payment status (`PAY-01`, `PAY-03`). |
| Hosted GCash / Xendit payment credential entry & authorization | External Payment Provider (Xendit via Chrome Custom Tab) | — | App never renders card/wallet forms or WebViews (`PAY-02`, D-01, D-03). |
| Payment API orchestration, per-row options cache, idempotent checkout/resume/cancel/check/sync calls, multi-list reload, logout reset | Android Data Layer (`PaymentRepository` + `LibraryRepository`) | Network Layer (`LibraryApi`, `PaymentDtos`) | Matches Phase 4 feature-repository architecture (D-15); guards all async writes with `auth.tracked` and clears all state under `sessionWriteLock`. |
| Pure payment business rules (checkout URL allowlist, partial amount validation, status/heading mapping, checkout navigation branching, UUID validation) | Android Domain/Rules (`PaymentRules.kt`) | — | Pure Kotlin with zero Android dependencies — 100% JVM unit-testable (`PAY-02`, `PAY-03`, `PAY-05`). |
| Custom Tabs launching & fallback | Android Platform UI Helper (`CheckoutTabLauncher.kt`) | — | Isolates `CustomTabsIntent` / `Intent.ACTION_VIEW` / `ActivityNotFoundException` from Compose screens and repositories (D-03). |
| Payment UI (`PaymentActionSection`, `PaymentReviewDialog`, `OnsitePaymentInfoDialog`, `PaymentResultScreen`) & lifecycle return polling (`ON_RESUME` + 4×15 s) | Android UI Layer (`dashboard/payments/`, `FinesScreen.kt`, `DashboardScreen.kt`) | — | Hosts `rememberSaveable` `requestKey`, single-flight UI locks, lifecycle observation, and web-parity copy/tokens (D-00, D-05..D-13). |

## Backend Payment Contract & Auth/Mode Analysis

### 1. Authentication, Roles, CSRF, and Rate Limits `[VERIFIED: StiOrmocLibrary]`
- **Global `/api/v1` middleware (`app.js:119`):** `app.use('/api/v1', authenticateJwt, ensureActiveJwtAccount, requireCsrfForStateChanges)`.
- **User payments router (`payments.routes.ts:22-36`):**
  ```ts
  user.use(requireJwtRoles('Student','Faculty'), requireCsrfForStateChanges)
  user.get('/options', controller.options)
  user.post('/sync', writes, controller.sync)
  user.post('/quote', writes, controller.quote)
  user.post('/checkout', writes, controller.prepare)
  user.post('/:id/check', writes, controller.check)
  user.post('/:id/resume', writes, controller.resume)
  user.post('/:id/cancel', writes, controller.cancel)
  user.get('/:id', controller.read)
  ```
- **Bearer token bypasses CSRF cleanly:**
  - `authenticateJwt` (`jwt-auth.middleware.ts:120-132`) calls `requestAccessToken` (`jwt-auth.middleware.ts:33-38`): checks `Authorization: Bearer <token>` first and sets `response.locals.authenticationType = 'jwt'` and `response.locals.authenticationSource = 'bearer'`.
  - `requireCsrfForStateChanges` (`auth.middleware.js:35-40`) delegates `jwt` to `requireJwtCsrf` (`jwt-auth.middleware.ts:45-52`), which executes:
    `if (SAFE_METHODS.has(request.method) || response.locals.authenticationSource !== 'cookie') return next()`
  - **Result:** All `POST /api/v1/user/payments/*` routes work with Android's existing Bearer-token interceptor without CSRF headers or cookies.
- **Rate limit (`payments.routes.ts:17-21`):** `writes` limits `POST /sync`, `/quote`, `/checkout`, `/:id/check`, `/:id/resume`, `/:id/cancel` to **20 requests per 60 s per `accountId`**, returning HTTP `429` with `{"success":false,"code":"PAYMENT_RATE_LIMIT","message":"Wait a moment before reviewing another payment."}`. `GET /options` and `GET /:id` are NOT rate-limited by `writes`.
- **Library closed view-only guard (`app.js:129, 176`):** Notice `enforceLibraryOpen` is applied to `/api/v1/fines` (`app.js:176`), NOT to `/api/v1/user/payments` (`app.js:129`) or `/api/v1/user/service-charges` (`app.js:127`). Online payment routes remain reachable even outside library open hours.

### 2. Critical D-01 Finding: `POST /user/payments/checkout` when `demoWalletEnabled == true` `[VERIFIED: StiOrmocLibrary]`
- In `payments.preview.ts:198`: `const demoWalletEnabled = config.enabled && config.secretKey?.startsWith('xnd_development_')`.
- In `payments.controller.ts:65`: `POST /api/v1/user/payments/checkout` invokes `controller.prepare`, which calls:
  - `localPaymentPreview.checkout(identity, request.body)` (with default `demo = false`) when `localPaymentPreview` is active, OR
  - `gateway.checkout(identity, request.body)` when the database-backed gateway is active.
  - Both respond with HTTP `202` and `{"success":true,"data": <Payment>}`.
- In `payments.preview.ts:226-261`, `checkout(actor, body, demo = false)` **does NOT require demo wallet credentials and does NOT fail when `demoWalletEnabled == true`**. It calls `provider.createSession(...)`:
  - **Case A (Xendit sandbox reachable):** returns `state = "Active"`, `checkoutUrl = "https://dev.xen.to/..."` or `"https://checkout-staging.xendit.co/..."`, `practiceCheckout = false`.
  - **Case B (Hosted ledger practice provider / Xendit 401/403/404 fallback, `practice-provider.ts:48-57, 237`):** returns `state = "Active"`, `checkoutUrl = null`, `practiceCheckout = true`. On subsequent `POST /:id/check`, `practice-provider.ts:65-95` transitions the payment to `Succeeded` (unless expired or cancelled).
  - **Case C (Provider creation error, `payments.preview.ts:259` / `payments.gateway.ts:173-177`):** returns `state = "Review"`, `reviewCode = "PAYMENT_CREATION_UNCERTAIN"`, `checkoutUrl = null`.
- **Conclusion:** D-01 + D-04 handle all three server outcomes cleanly without ever rendering a demo wallet form or calling `/demo-checkout`.

### 3. Exact Endpoint Request & Response Contracts `[VERIFIED: payments.validation.ts, payments.service.ts, payments.preview.ts, payments-api.ts]`

All JSON endpoints wrap responses in `ApiEnvelope<T>` (`{ "success": true, "data": T }`).

#### A. `GET api/v1/user/payments/options?kind={kind}&targetId={targetId}`
- `kind`: `"Fine" | "LostBook" | "Other" | "Printing"` (`payments.validation.ts:72`).
- `targetId`: positive integer (`payments.validation.ts:35-38`).
- Response `PaymentOptionsDto`:
  ```json
  {
    "enabled": true,
    "isSample": true,
    "localPreview": true,
    "demoWalletEnabled": false,
    "paymentAllowed": true,
    "balanceCentavos": 10000,
    "methods": [
      {
        "channelCode": "GCASH",
        "displayName": "GCash",
        "minTotalCentavos": 100,
        "maxTotalCentavos": 1000000
      }
    ],
    "active": null
  }
  ```
  *(Note: `demoAccounts` may also be returned by the server when `demoWalletEnabled == true`; Android intentionally ignores it per D-01/PAY-02.)*

#### B. `POST api/v1/user/payments/quote`
- Request `PaymentQuoteRequest`:
  - Allowed keys ONLY: `["kind", "targetId", "channelCode", "amount"]` (`payments.validation.ts:56`). Any extra key returns `422`.
  - `channelCode`: MUST be `"GCASH"` (`payments.validation.ts:51-53`).
  - `amount`: **omit key** (`null` with default Gson serialization) for full balance; for partial payments (`Fine` or `Other` only — `LostBook` rejects `amount != null` at `payments.preview.ts:208` and `payments.service.ts:113`), send string matching `/^(0|[1-9]\d{0,7})(\.\d{1,2})?$/` (`> 0`, `<= balance`).
- Response: `PaymentDto` with `state = "Quoted"`, `paymentId` (UUID), `principalCentavos`, `feeCentavos`, `totalCentavos`, `remainingCentavos`, `expiresAt`.

#### C. `POST api/v1/user/payments/checkout` (HTTP 202)
- Request `PaymentCheckoutRequest`:
  - Allowed keys ONLY: `["quoteId", "requestKey"]` (`payments.validation.ts:66`).
  - `quoteId`: UUID from `quote.paymentId`.
  - `requestKey`: `/^[A-Za-z0-9:_-]{8,64}$/` — standard `UUID.randomUUID().toString()` (36 chars) generated once per `quote.paymentId` and persisted in `rememberSaveable` (D-08).
- Response: `PaymentDto` (typically `state = "Active"` with `checkoutUrl`, or `practiceCheckout = true` with `checkoutUrl = null`, or `state = "Review"`).
- **Idempotency:** Repeating `{quoteId, requestKey}` for the same quote replays the stored `PaymentDto` (`payments.service.ts:135-139`, `payments.preview.ts:231-233`). Reusing `requestKey` with a *different* `quoteId` returns `409 PAYMENT_RETRY_CONFLICT`.

#### D. `POST api/v1/user/payments/{id}/check` (HTTP 200) & `GET api/v1/user/payments/{id}` (HTTP 200)
- `POST /:id/check` sends empty JSON body `{}` (`emptyMap<String, String>()`). Reconciles with Xendit (throttled to 1 check/min per attempt in gateway mode, or immediate in `localPaymentPreview`) and returns updated `PaymentDto`.
- `GET /:id` reads the saved `PaymentDto` without calling Xendit — used as fallback if `POST /:id/check` fails (D-10, `PaymentResultPage.tsx:41`).

#### E. `POST api/v1/user/payments/{id}/resume` (HTTP 202)
- Sends empty JSON body `{}`. Returns `PaymentDto` with active `checkoutUrl` (or `practiceCheckout` payment) if not cancelled.

#### F. `POST api/v1/user/payments/{id}/cancel` (HTTP 200)
- Sends empty JSON body `{}`. Cancels provider session or marks `cancellationPending = true` until Xendit confirms cancellation (`payments.gateway.ts:202-223`, `payments.preview.ts:263-282`). Returns updated `PaymentDto`.

#### G. `POST api/v1/user/payments/sync` (HTTP 200)
- Sends empty JSON body `{}`. Best-effort reconciles up to 3 pending attempts (`payments.preview.ts:181-193`) and returns `{"checked": N, "failed": M}`. Failure MUST be ignored so fines loading is never blocked (D-14).

#### H. Payment Record & Service Charge Receipt PDFs
- **Fine / LostBook receipt PDF:** `GET api/v1/fines/receipts/{receiptId}.pdf` — **already exists** in `LibraryApi.kt:313-314` (`fineReceiptPdf(receiptId: Long)`), mounted at `fines.routes.ts:18`. (`?download=1` is optional; server returns `application/pdf` with `Content-Disposition`).
- **Other service charge receipt PDF:** `GET api/v1/user/service-charges/receipts/{receiptId}/pdf` — **new Retrofit method** `serviceChargeReceiptPdf(@Path("receiptId") receiptId: Long): Response<ResponseBody>`, mounted at `app.js:127` + `service-charges.routes.ts:40` (matches `ServiceChargesPanel.tsx:12`). **Do NOT copy web `payments-api.ts:75`'s typo `service-charges/receipts/...` (missing `user/`).**
- **Payment `PaymentDto` fields (`payments.service.ts:18-31`, `payments.preview.ts:99-103`, `payments-api.ts:4-8`):**
  - `paymentId: String?`, `kind: String?`, `targetId: Int?`
  - `principalCentavos: Long?`, `feeCentavos: Long?`, `totalCentavos: Long?`, `remainingCentavos: Long?`
  - `channelCode: String?`, `state: String?`, `isSample: Boolean?`, `localPreview: Boolean?`, `practiceCheckout: Boolean?`, `demoWallet: Boolean?`
  - `checkoutUrl: String?`, `cancellationPending: Boolean?`, `refundReview: Boolean?`
  - `receiptId: Long?`, `description: String?`, `payerName: String?`, `schoolId: String?`
  - `createdAt: String?`, `expiresAt: String?`, `reviewCode: String?`
  - `refundStatus: String?`, `refundedCentavos: Long?`, `refundableCentavos: Long?`, `refundEligible: Boolean?` (forward-compatible for Phase 16 `PAY-06` and `paymentStatus()`).

### 4. Server Error Codes to Map in `UserFacingErrors.kt` `[VERIFIED: payments.routes.ts, payments.service.ts, payments.gateway.ts, payments.preview.ts, payments.validation.ts]`

| Server `code` | User-Facing Copy (Verbatim from Backend) |
|---------------|------------------------------------------|
| `PAYMENT_RATE_LIMIT` | `"Wait a moment before reviewing another payment."` |
| `GCASH_UNAVAILABLE` | `"GCash payments are temporarily unavailable."` |
| `ONLINE_PAYMENTS_UNAVAILABLE` | `"Online payments are currently unavailable. You can pay at the library."` |
| `ONLINE_CHECKOUT_PAUSED` | `"New online payments are paused. Existing payments can still be checked."` |
| `ONLINE_CHECKOUT_UNAVAILABLE` | `"This service needs the connected payment checkout."` |
| `PAYMENT_METHOD_UNAVAILABLE` | `"Online payments are available through GCash only."` |
| `PAYMENT_QUOTE_EXPIRED` | `"Review the current amount and payment method again."` |
| `PAYMENT_QUOTE_CHANGED` | `"The balance or fee changed. Review the new total before continuing."` |
| `PAYMENT_ALREADY_ACTIVE` | `"A payment is already being prepared for this bill. Open its existing payment review."` |
| `PAYMENT_RETRY_CONFLICT` | `"This retry key belongs to another payment."` |
| `PAYMENT_CHANNEL_LIMIT` | `"This amount is outside the selected method’s limits. Choose another method or pay cash."` |
| `FINE_STILL_ACCRUING` | `"Return the overdue book before paying its changing fine."` |
| `PAYMENT_NOT_FOUND` | `"This payment record is unavailable."` |
| `PAYMENT_TARGET_NOT_FOUND` | `"This bill or fine is unavailable."` |
| `ONLINE_REFUND_REQUIRED` | `"This payment was captured. The library must review a provider refund."` |
| `PAYMENT_CONFIRMATION_PENDING` | `"Payment confirmation is still pending."` |
| `PAYMENT_PROVIDER_UNAVAILABLE` | `"Payment provider is temporarily unavailable."` |
| `PAYMENT_EVIDENCE_MISMATCH` | `"This payment needs library review."` |

## Web Copy & UI Parity Contract `[VERIFIED: PaymentAction.tsx, PaymentResultPage.tsx, PaymentPresentation.tsx, StudentFinesPage.tsx, ServiceChargesPanel.tsx]`

Every visible string MUST match the web verbatim (D-00):

### `FinesScreen` Updates (`StudentFinesPage.tsx:31-36, 67-68` & `ServiceChargesPanel.tsx:28`)
- **PageHeader description:** `"Review overdue fines and replacement charges, pay eligible balances online, or settle in cash at the counter."` (replaces Phase 13's temporary cash-only description in `FinesScreen.kt:87`).
- **"How to pay" banner title / message (D-13):**
  - Title: `"How to pay"`
  - Message: `"Select Pay beside an eligible charge, or bring your school ID to pay in cash at the library counter. Confirmed payments appear in Transactions."`
  - *(No clickable Transactions link yet — deferred to Phase 16 per D-12.)*
- **Fine / LostBook row (`StudentFinesPage.tsx:67-68`):**
  - If `fine.localPaymentId != null`: secondary button `"View payment"` → navigates to `DashboardRoute.PaymentResult.create(fine.localPaymentId)`.
  - If `fine.balance > 0`: mount `PaymentActionSection` with `kind = if (fine.fineId != null) PaymentKind.Fine else PaymentKind.LostBook`, `targetId = fine.fineId ?: fine.lostBookReportId` (skip if null or `<= 0`), `title = fine.bookTitle`, `allowNew = fine.paymentAllowed`.
- **Service charges row (`ServiceChargesPanel.tsx:28`):**
  - If `charge.balance > 0 && !charge.status.equals("Cancelled", ignoreCase = true)`: mount `PaymentActionSection` with `kind = PaymentKind.Other`, `targetId = charge.id.toIntOrNull()`, `title = charge.description`, `allowNew = true`.
  - Collapsible `"Payment records (${charge.receipts.size})"` section listing each receipt button `"${receipt.receiptNumber} · ${formatPeso(receipt.amountPaid)} · ${receipt.status}"` → calls `loadServiceChargeReceiptPdf(receipt.servicePaymentId)` + `sharePdf(..., "service-payment-${receipt.servicePaymentId}.pdf", "Share payment record")` (reusing `PdfShare.kt`).

### `PaymentActionSection` (`PaymentAction.tsx:104-119`)
- Eligibility:
  - `closed = payment != null && payment.state in setOf("Succeeded", "Expired", "Cancelled")`
  - `canStart = allowNew && options?.paymentAllowed != false && options?.balanceCentavos != 0 && !(payment?.state == "Succeeded" && payment.remainingCentavos == 0L)`
  - Show `"Pay"` button (enabled only when `options != null`) when `canStart && (payment == null || closed)`.
  - Show Ghost button `"Review remaining balance"` beside `"Pay"` when `closed` (reloads options).
  - Error block: error message + `"Retry payment options"` button.
  - Clicking `"Pay"`:
    - If `options.enabled && options.paymentAllowed && options.methods.any { it.channelCode == "GCASH" }` → open `PaymentReviewDialog`.
    - Else → open `OnsitePaymentInfoDialog`.

### `OnsitePaymentInfoDialog` (`PaymentAction.tsx:121-125`)
- Title: `"Pay at the library"`
- Paragraph 1: `"Online checkout is not available for this charge. Bring your school ID and ask library staff to review the bill."`
- Paragraph 2: `"No online transaction fee. After staff confirm your payment, the record appears in Transactions."`
- Button: `"Close"`

### `PaymentReviewDialog` (`PaymentAction.tsx:48-102`, D-05, D-06, D-08)
- Header: `"Review payment"` + charge `title` + close `X` icon button (disabled while `busy`; dialog `dismissOnBackPress = !busy`, `dismissOnClickOutside = !busy`).
- Practice banner (shown when `options.isSample || options.localPreview || options.demoWalletEnabled`):
  `"Practice mode — sandbox GCash checkout only. No real money is charged."` (use `ElmsBannerTone.Warning`).
- Amount section:
  - If `kind != PaymentKind.LostBook` (`Fine` or `Other`):
    - Heading: `"How much would you like to pay?"`
    - Radio 1 (default): `"Pay full balance"` + right-aligned `formatPeso(options.balanceCentavos / 100.0)`
    - Radio 2: `"Pay part of the balance"`
    - When Radio 2 selected: label `"Amount to pay"`, decimal input, helper `"Up to ${formatPeso(options.balanceCentavos / 100.0)}. Fees are added separately."`, validation regex `^\d+(\.\d{1,2})?$` AND `centavos > 0` AND `centavos <= options.balanceCentavos`, inline error when non-blank and invalid: `"Enter an amount within your balance, with up to two decimal places."`
  - If `kind == PaymentKind.LostBook`:
    - Heading: `"Replacement charge"`
    - Copy: `"Pay the full bill amount. Your total includes the transaction fee shown."`
- Payment method:
  - Heading: `"Payment method"`
  - Value: Wallet icon + `"GCash"`
  - Note: `"Pay securely with GCash through Xendit."`
- Collapsible `"Prefer to pay onsite?"`:
  `"Bring your school ID and pay at the library. No online transaction fee applies. Staff record the payment in Transactions."`
- Summary box (`PaymentSummaryCard`, `PaymentAction.tsx:12-19`):
  - Loading / empty placeholder: if `validAmount` → `"Calculating your payment…"` else `"Enter an amount to see your total."`
  - When `quote != null`:
    - Total row: `"Total paid"` (if `state == "Succeeded"`) else `"Total to pay"` → `formatCentavos(totalCentavos)`
    - Principal row: `"Printing bill"` (if `kind == Printing`) else `"Payment amount"` → `formatCentavos(principalCentavos)`
    - Fee row: `"Transaction fee"` → `formatCentavos(feeCentavos)`
    - Balance row (ONLY when `kind == Fine && (!localPreview || state == "Quoted")`): `"Balance after payment"` → `formatCentavos(if (localPreview) maxOf(0L, remainingCentavos - principalCentavos) else remainingCentavos)`
- Collapsible `"Payment limits"` (when GCash method exists):
  `"Total including fees: ${formatCentavos(minTotalCentavos)} to ${formatCentavos(maxTotalCentavos)}."`
- Quote/checkout error block: user-facing message + `"Try again"` button (re-triggers quote fetch).
- Footer:
  - `PaymentTrustNote`: ShieldCheck icon + `"Payment details handled securely by Xendit"`
  - Primary CTA button (enabled when `quote != null && !busy && validAmount`): `if (busy) "Opening secure checkout…" else "Continue to Xendit"` (per D-01 & D-08).

### `PaymentStatusPanel` (`PaymentAction.tsx:21-46`, D-11)
- Heading: `PaymentStateIcon(payment.state)` + `formatPaymentStatus(payment)`:
  - `localPreview && state == "Succeeded"` → `"Payment successful"`
  - `cancellationPending` → `"Waiting for cancellation"`
  - `"Quoted"` → `"Ready to review"`, `"Prepared"` → `"Ready to continue"`, `"Creating"` → `"Waiting for confirmation"`, `"Active"` → `"Payment in progress"`, `"Succeeded"` → `if (remainingCentavos > 0) "Partially paid" else "Paid"`, `"Expired"` → `"Expired"`, `"Cancelled"` → `"Cancelled"`, `"Review"` → `"Needs review"`, default → `"Waiting for confirmation"`.
- Contextual helper notes:
  - `state == "Review"` → `"The library needs to check this payment. Please do not pay again until it is resolved."`
  - `cancellationPending` → `"Your payment stays reserved until Xendit confirms cancellation. Wait before paying cash."`
  - `state == "Creating"` → `"Waiting for the payment provider. Please do not start another payment."`
- Action buttons (single-flight `busy` lock across all actions):
  1. If `!closed`: Secondary `"Check status"` (while checking: `"Checking…"`) → `POST /:id/check`
  2. If `!cancellationPending && state in ["Active", "Prepared"]`: Primary `"Continue payment"` → `POST /:id/resume` → validate URL & launch Custom Tab (or open `PaymentResultScreen` for `practiceCheckout`)
  3. If `!closed && !refundReview`: Ghost `"Cancel online payment"` → `POST /:id/cancel`
  4. If `state == "Succeeded" && receiptId != null`: Primary `"Download payment record"` → download receipt PDF (`fineReceiptPdf` for `Fine`/`LostBook`, `serviceChargeReceiptPdf` for `Other`) + `sharePdf()`
  5. If `showDetails` (inline on `FinesScreen`, hidden on `PaymentResultScreen`): Ghost/link `"View details"` → navigate to `DashboardRoute.PaymentResult.create(payment.paymentId)`

### `PaymentResultScreen` (`PaymentResultPage.tsx:16-82`, D-09..D-12)
- Top back action (D-12): `"Back to library fines"` (pops back to `Fines` / `onBack()`).
- Hero icon: `PaymentStateIcon(payment?.state ?: "Active", large = true)` using `MaterialTheme.semanticColors`:
  - `Succeeded` / `Issued` → `Lucide.Check`, `semanticColors.success`
  - `Review` → `Lucide.CircleAlert`, `semanticColors.warning`
  - `Expired` / `Cancelled` / `Reversed` → `Lucide.X`, `semanticColors.neutral`
  - Default (`Active`, `Prepared`, `Creating`, `Quoted`) → `Lucide.Clock3`, `semanticColors.info`
- Hero heading (`PaymentResultPage.tsx:16-20, 67`):
  - When `payment != null`:
    - `refundStatus != null` → `if (refundStatus == "Refunded") "Payment refunded" else "Payment partially refunded"`
    - `state == "Succeeded"` → `"Payment complete"`
    - `"Expired"` → `"Checkout expired"`, `"Cancelled"` → `"Payment cancelled"`, `"Review"` → `"Payment needs review"`, default → `"Payment in progress"`
  - When `payment == null && error != null` → `"Payment unavailable"`
  - When `payment == null && error == null` → `"Checking your payment"`
- Hero subtitle:
  - If `payment?.localPreview == true`: `"Printing bill"` / `"Replacement charge"` / `"Library service"` / `"Library fine"`
  - Else `payment?.description ?: "STI College Ormoc · Library payments"`
- Loading status text: `"Checking your saved payment…"`
- Malformed UUID error (no network call): `"Choose a payment from your printing or fines page."`
- Details list (`PaymentResultPage.tsx:72`):
  - `"Service"` → `"Printing"` / `"Replacement charge"` / `"Library service"` / `"Library fine"`
  - `"Payment method"` → `"GCash"` (`GCASH`), `"QRPh"` (`QRPH`), else raw `channelCode`
  - `"Started"` → `if (!createdAt.isNullOrBlank()) formatManilaDateTime(createdAt) else "Date unavailable"`
  - `"Payment type"` → `"Online payment"`
  - `"Reference"` → `payment.paymentId` (monospace)
- Embedded `PaymentStatusPanel(payment = ..., showDetails = false)`
- Disclaimer copy: `"Returning from checkout does not confirm payment. Only a verified payment updates this status."`
- Bottom actions: `"Back to library fines"` + Secondary `"Refresh status"` (`disabled = loading`)
- Footer: `PaymentTrustNote` (`"Payment details handled securely by Xendit"`)

## Standard Stack

### Core (Existing + 1 New Jetpack Library)
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `androidx.browser:browser` | `1.9.0` | Chrome Custom Tabs (`CustomTabsIntent`, `CustomTabColorSchemeParams`, `CustomTabsClient`) | Official Android Jetpack Custom Tabs library `[VERIFIED: dl.google.com/dl/android/maven2/androidx/browser/browser/1.9.0/browser-1.9.0.pom]`. Pure Java — avoids `1.10.0`'s `kotlin-stdlib:2.1.20` transitive pull against this repo's Kotlin `2.0.21`. |
| Retrofit + Gson | `2.11.0` | Payment REST endpoints & DTO serialization | Existing project stack (`gradle/libs.versions.toml:16, 47-48`). `[VERIFIED: gradle/libs.versions.toml:16-17]` |
| OkHttp | `4.12.0` | Auth/refresh interceptors + fake-API `routedLibraryApi` tests | Existing project stack (`gradle/libs.versions.toml:17, 49-51`). `[VERIFIED: gradle/libs.versions.toml:17]` |
| Jetpack Compose BOM + Navigation Compose | `2024.09.00` / `2.8.9` | Payment UI, dialogs, `DashboardRoute.PaymentResult` | Existing project stack (`gradle/libs.versions.toml:12-13`). `[VERIFIED: gradle/libs.versions.toml:12-13]` |
| Lucide Icons (`icons-lucide-cmp`) | `2.2.1` | `CreditCard`, `Wallet`, `ShieldCheck`, `RefreshCw`, `ArrowRight`, `ArrowLeft`, `ChevronDown`, `ChevronUp`, `Check`, `CircleAlert`, `Clock3`, `X`, `Download` | Existing primary icon set (`sti-design-system/SKILL.md:131`). `[VERIFIED: gradle/libs.versions.toml:15, 46]` |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `androidx.browser:browser:1.9.0` | `androidx.browser:browser:1.10.0` | `1.10.0` adds `org.jetbrains.kotlin:kotlin-stdlib:2.1.20` (`browser-1.10.0.pom`), which risks Kotlin metadata mismatch with this project's `kotlin = "2.0.21"`. `1.9.0` has identical `CustomTabsIntent` APIs and zero Kotlin dependency. |
| `androidx.browser:browser:1.9.0` | `Intent.ACTION_VIEW` only | Does not satisfy `PAY-02` / D-03 (Custom Tab with STI brand toolbar, seamless return UX). Kept strictly as the fallback when no Custom Tabs provider is installed. |
| `androidx.browser:browser:1.9.0` | In-app `WebView` | **Explicitly forbidden** by `PAY-02`, Success Criterion 3, and D-03. |

**Installation (`gradle/libs.versions.toml` + `app/build.gradle.kts`):**
```toml
# [versions]
browser = "1.9.0"

# [libraries]
androidx-browser = { group = "androidx.browser", name = "browser", version.ref = "browser" }
```
```kotlin
// app/build.gradle.kts dependencies { ... }
implementation(libs.androidx.browser)
```

## Package Legitimacy Audit

> Phase 15 adds **one** external Maven dependency: `androidx.browser:browser:1.9.0` (AndroidX Jetpack official artifact on Google Maven). No npm, PyPI, or crates packages are installed.

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| `androidx.browser:browser:1.9.0` | Google Maven (`dl.google.com/dl/android/maven2`) | 10+ yrs (inceptionYear 2015; 1.9.0 stable release) | Official AndroidX Jetpack core library | `cs.android.com/androidx/platform/frameworks/support` | `[OK]` | Approved `[VERIFIED: browser-1.9.0.pom & browser-1.9.0.module]` |

**Packages removed due to `[SLOP]` verdict:** none
**Packages flagged as suspicious `[SUS]`:** none

## Architecture Patterns

### System Architecture Diagram

```
┌────────────────────────────────────────────────────────────────────────────┐
│ FinesScreen (Fine / LostBook / Other rows)                                 │
│  ├─ onLoad / PullRefresh ──► POST /user/payments/sync (best-effort)        │
│  ├─ loadFines() + loadServiceCharges()                                     │
│  └─ for each unpaid row (Semaphore(4)) ──► GET /user/payments/options      │
│        │                                                                   │
│        ├─ active open payment? ──► Inline PaymentStatusPanel               │
│        │     ├─ Check status ──► POST /:id/check ──► Succeeded? ──┐        │
│        │     ├─ Continue payment ──► POST /:id/resume ────────────┼──┐     │
│        │     ├─ Cancel online payment ──► POST /:id/cancel        │  │     │
│        │     ├─ Download record ──► GET receipt PDF ──► sharePdf  │  │     │
│        │     └─ View details ──► PaymentResult/{paymentId}        │  │     │
│        │                                                          │  │     │
│        └─ eligible & no open payment? ──► [Pay] button            │  │     │
│              ├─ !enabled || !paymentAllowed || no GCASH           │  │     │
│              │     └──► OnsitePaymentInfoDialog ("Pay at library")│  │     │
│              └─ GCASH available ──► PaymentReviewDialog           │  │     │
│                    ├─ full / partial (250ms debounce) ──► /quote  │  │     │
│                    └─ [Continue to Xendit] (saved requestKey)     │  │     │
│                          └──► POST /user/payments/checkout ───────┼──┤     │
│                                                                   │  │     │
│  Checkout/Resume Decision (PaymentRules.resolveCheckoutAction):   │  │     │
│   ├─ checkoutUrl != null ──► validateProviderCheckoutUrl() ◄──────┼──┘     │
│   │    ├─ valid host (dev.xen.to | checkout-staging.xendit.co)    │        │
│   │    │    1. Navigate to PaymentResult/{paymentId}              │        │
│   │    │    2. Launch Chrome Custom Tab (fallback ACTION_VIEW)    │        │
│   │    └─ invalid URL ──► Stay + error banner (no tab opened)     │        │
│   ├─ checkoutUrl == null && practiceCheckout && Active|Succeeded  │        │
│   │    └──► Navigate to PaymentResult/{paymentId} (no browser)    │        │
│   └─ otherwise ──► Stay + update inline status / error banner     │        │
└───────────────────────────────────────────────────────────────────┼────────┘
                                                                    │
┌───────────────────────────────────────────────────────────────────▼────────┐
│ PaymentResultScreen (DashboardRoute.PaymentResult/{paymentId})             │
│  ├─ On open & ON_RESUME (after leaving Custom Tab):                        │
│  │    POST /user/payments/{id}/check  ──(on error)──► GET /user/payments/id│
│  ├─ While Active|Prepared|Creating: up to 4 foreground checks every 15s    │
│  ├─ On first Succeeded observation:                                        │
│  │    reloadAfterWrite(Fines, ServiceCharges, Clearance, Printing, Cart)   │
│  └─ Back ──► Library fines  |  Refresh status ──► checkOrRead(id)          │
└────────────────────────────────────────────────────────────────────────────┘
```

### Recommended Project Structure

```
app/src/main/java/
├── network/
│   ├── LibraryApi.kt                        # Add 8 payment endpoints + serviceChargeReceiptPdf
│   └── dto/
│       ├── LibraryDtos.kt                   # Extend FineObligationDto (+lostBookReportId, +paymentAllowed, +localPaymentId) & ServiceChargeDto (+receipts)
│       └── PaymentDtos.kt                   # NEW: PaymentDto, PaymentMethodDto, PaymentOptionsDto, PaymentQuoteRequest, PaymentCheckoutRequest, PaymentSyncDto
├── data/
│   ├── models/
│   │   ├── LibraryModels.kt                 # Extend FineRecord & ServiceCharge (+ServiceChargeReceipt)
│   │   └── PaymentModels.kt                 # NEW: PaymentKind, PaymentMethod, PaymentRecord, PaymentOptions, PaymentTargetKey, PaymentOptionsState
│   ├── PaymentRules.kt                      # NEW: pure Kotlin URL allowlist, partial amount validation, status/heading formatters, UUID check, checkout navigation resolver
│   ├── PaymentRepository.kt                 # NEW: feature repo behind LibraryRepository facade (D-15)
│   ├── DashboardListsRepository.kt          # Map new FineRecord & ServiceCharge fields + loadServiceChargeReceiptPdf
│   └── LibraryRepository.kt                 # Wire payments repo, facade methods, reloadAfterPaymentSucceeded(), clearFeatureData()
├── ui/
│   ├── feedback/UserFacingErrors.kt         # Add payment error codes
│   ├── payments/CheckoutTabLauncher.kt      # NEW: CustomTabsIntent + ACTION_VIEW fallback + ActivityNotFoundException handling
│   └── preview/
│       ├── PreviewScaffold.kt               # Seed payment fixtures for Fines & PaymentResult previews
│       └── ScreenPreviews.kt                # Add light & dark previews for Fines (with Pay/active), PaymentReview, OnsiteInfo, PaymentResult states
└── dashboard/
    ├── DashboardRoute.kt                    # Add PaymentResult("payment_result/{paymentId}")
    ├── DashboardScreen.kt                   # Register PaymentResult composable + pass onOpenPaymentResult to FinesScreen
    ├── account/FinesScreen.kt               # Wire sync(), per-row options, PaymentActionSection, View payment, ServiceCharge receipts, How to pay copy
    └── payments/
        ├── PaymentAction.kt                 # NEW: PaymentActionSection, PaymentStatusPanel, PaymentSummaryCard, PaymentStateIcon, PaymentTrustNote, OnsitePaymentInfoDialog
        ├── PaymentReviewDialog.kt           # NEW: full-screen modal PaymentReviewDialog + stateless PaymentReviewContent
        └── PaymentResultScreen.kt           # NEW: PaymentResultScreen + stateless PaymentResultContent + ON_RESUME / 4x15s polling
```

### Pattern 1: `LogoutClearsStateTest`-Safe `PaymentRepository` State
**What:** Hold per-row options and active result state in `MutableState` properties (not `SnapshotStateMap`) and write every async result via `auth.tracked` / `synchronized(auth.sessionWriteLock)`.
**Why:** `LogoutClearsStateTest.kt:42-47` reflects over `MutableState` and `SnapshotStateList` across `owners(repo)`. Using `var optionsByTarget by mutableStateOf<Map<PaymentTargetKey, PaymentOptionsState>>(emptyMap())` makes reflection verify logout clearing automatically AND prevents concurrent map mutation when 4 parallel `options` requests finish concurrently.
**Example:**
```kotlin
class PaymentRepository(
    private val auth: AuthSessionRepository,
    private val onPaymentSucceeded: suspend () -> Unit,
) {
    var optionsByTarget by mutableStateOf<Map<PaymentTargetKey, PaymentOptionsState>>(emptyMap())
        private set
    var activeResult by mutableStateOf<PaymentRecord?>(null)
        private set

    internal fun clear() {
        optionsByTarget = emptyMap()
        activeResult = null
    }
}
```
And in `LibraryRepository.kt`:
- Instantiate `internal val payments = PaymentRepository(auth) { reloadAfterPaymentSucceeded() }`
- Add `payments.clear()` inside `clearFeatureData()`
- Add `repo.payments` to `LogoutClearsStateTest.owners(repo)` (`LogoutClearsStateTest.kt:31`).

### Pattern 2: Strict URL Allowlist Before Opening Custom Tab (D-02, D-03)
**What:** Validate `checkoutUrl` in pure Kotlin using `java.net.URI` (not `android.net.Uri`, so it runs in JVM tests!) before touching `CustomTabsIntent`.
**Example:**
```kotlin
// Matches apps/web/src/features/payments/payments-api.ts:33-37
private val ALLOWED_CHECKOUT_HOSTS = setOf("dev.xen.to", "checkout-staging.xendit.co")
const val UNVERIFIED_CHECKOUT_URL_MESSAGE =
    "This checkout address could not be verified. Contact the library."

fun validateProviderCheckoutUrl(raw: String?): String? {
    val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() && it.length <= 2048 } ?: return null
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    if (!uri.scheme.equals("https", ignoreCase = true)) return null
    val host = uri.host?.lowercase(Locale.US) ?: return null
    if (host !in ALLOWED_CHECKOUT_HOSTS) return null
    if (uri.rawUserInfo != null || uri.port != -1 || uri.rawFragment != null) return null
    return uri.toASCIIString()
}
```
*Note on `URI.rawUserInfo` & `port` edge case:* Java's `URI("https://dev.xen.to:443/pay")` reports `port == 443` (`!= -1`), and `URI("https://user@dev.xen.to/pay")` reports `rawUserInfo == "user"` (`!= null`), and `URI("https://dev.xen.to/pay#frag")` reports `rawFragment == "frag"` (`!= null`). Also reject empty fragment `"#"` (`trimmed.contains('#')`) and empty userinfo `"https://@dev.xen.to/pay"` (`uri.rawAuthority?.contains('@') == true`) and explicit `:` in authority (`uri.rawAuthority?.contains(':') == true`), because Java `URI` can return `""` or `-1` on degenerate forms like `https://dev.xen.to:/pay` or `https://dev.xen.to/pay#`! Checking `trimmed.contains('#')`, `uri.rawAuthority?.contains('@') == true`, and `uri.rawAuthority?.contains(':') == true` closes every parser edge case cleanly.

### Pattern 3: Custom Tabs Launch with Fallback & `<queries>` (D-03)
**What:** Add `<queries>` for `android.support.customtabs.action.CustomTabsService` to `AndroidManifest.xml` (required on Android 11+ / `targetSdk 36` for `CustomTabsClient.getPackageName`). Launch `CustomTabsIntent` themed with `StiBrandBlue` (`0xFF0B5EA2`), `setShowTitle(true)`, falling back to `Intent(Intent.ACTION_VIEW, uri)` when no Custom Tabs provider exists, and returning a clean `Result` error string on `ActivityNotFoundException`.
```kotlin
fun launchCheckoutTab(context: Context, verifiedUrl: String): String? {
    val uri = Uri.parse(verifiedUrl)
    val customTabsPkg = CustomTabsClient.getPackageName(context, null)
    if (customTabsPkg != null) {
        val colorParams = CustomTabColorSchemeParams.Builder()
            .setToolbarColor(StiBrandBlue.toArgb())
            .build()
        val intent = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .setDefaultColorSchemeParams(colorParams)
            .build()
        intent.intent.setPackage(customTabsPkg)
        try {
            intent.launchUrl(context, uri)
            return null
        } catch (_: ActivityNotFoundException) {
            // Fall through to standard external browser.
        }
    }
    return try {
        val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(browserIntent)
        null
    } catch (_: ActivityNotFoundException) {
        "No browser app is available to open secure checkout."
    }
}
```

### Pattern 4: `ON_RESUME` + 4×15 s Foreground Polling on `PaymentResultScreen` (D-10)
**What:** Avoid firing duplicate `/check` requests on initial composition while guaranteeing a fresh server check whenever the user returns from the Custom Tab (`ON_RESUME` after `ON_STOP`/`ON_PAUSE`), plus at most 4 automatic checks spaced 15 s apart while in `Active`/`Prepared`/`Creating`.
**Implementation:**
- Use a `LaunchedEffect(paymentId)` for the initial `checkOrRead(paymentId)` (only if `isValidPaymentUuid(paymentId)`, else set `"Choose a payment from your printing or fines page."` with zero network calls).
- Observe `LocalLifecycleOwner.current.lifecycle` in `DisposableEffect(paymentId, lifecycleOwner)`: set `leftForeground = true` on `ON_STOP` (or `ON_PAUSE`), and on `ON_RESUME`, if `leftForeground`, reset `leftForeground = false` and invoke `load()`! (When leaving to a Chrome Custom Tab, `MainActivity` always transitions `ON_PAUSE` → `ON_STOP` → user finishes/closes tab → `ON_START` → `ON_RESUME`.)
- For the 4 automatic checks: extract a pure suspend helper `runPaymentAutoChecks(maxChecks = 4, delayMs = 15_000L, isPending = ..., check = ..., pause = ::delay)` wrapped inside `lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED)` (same pattern as `LiveRefresh.kt:53`!). Because it's a pure suspend function with injectable `pause`, it is 100% deterministic in JVM unit tests!
- Guard the `Succeeded` multi-list reload (`D-14`) with a `remember(paymentId)` announced-signature ref (matching `PaymentResultPage.tsx:26-33`) so repeated polls on an already-`Succeeded` payment trigger `reloadAfterPaymentSucceeded()` exactly once per state transition.

### Anti-Patterns to Avoid
- **Never use `WebView`** for checkout or fallback (`PAY-02`, D-03).
- **Never parse `demoAccounts` or render a wallet number/PIN form** even when `demoWalletEnabled == true` (D-01).
- **Never serialize `"amount": null`** as JSON `null` in `POST /quote` — `payments.validation.ts:61` checks `body.amount === undefined` (not `null`), so Gson's default null-omission MUST remain active (`amount: String? = null` without `serializeNulls()`).
- **Never hit `api/v1/service-charges/receipts/{id}/pdf`** (missing `user/`) — use `api/v1/user/service-charges/receipts/{id}/pdf` (`app.js:127`, `ServiceChargesPanel.tsx:12`).
- **Never show `"Pay"` when `options == null` as clickable, or when an open payment exists** (`Active`, `Prepared`, `Creating`, `Review`) — prevents duplicate payment starts (D-07, D-08).
- **Never trust Custom Tab close/return as payment success** — always read authoritative state from `POST /:id/check` (fallback `GET /:id`) (D-10).
- **Never swallow `CancellationException`** in `sync()`, per-row `options()`, quote debounce, or polling loops (WR-04).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| In-app browser tab for Xendit checkout | Custom `WebView` or raw `Intent` extras | `androidx.browser:browser:1.9.0` (`CustomTabsIntent`) | Shares Chrome cookie/security model, shows verified HTTPS URL bar (`setShowTitle(true)`), complies with `PAY-02` and D-03. |
| PDF viewing / saving for payment records | Custom PDF renderer or storage permissions | Existing `downloadPdf()` (`RepositoryHelpers.kt:8-25`) + `sharePdf()` (`PdfShare.kt:9-19`) | Already wired with `FileProvider`, `cacheDir`, and `Intent.createChooser` — zero storage permissions needed. |
| Currency & Manila timestamp formatting | Custom `SimpleDateFormat` or `NumberFormat.getCurrencyInstance()` | Existing `formatPeso()` (`Money.kt:10-15`) + `formatManilaDateTime()` (`LibraryDates.kt:91-96`) | Avoids Android locale `"PHP"` vs `"₱"` differences and guarantees Asia/Manila time formatting identical to web `fineDate`. |
| Post-write multi-list refresh without failing accepted writes | Manual `try/catch` blocks around each list reload | Existing `reloadAfterWrite()` (`RepositoryHelpers.kt:31-39`) + `auth.tracked()` (`AuthSessionRepository.kt:517-540`) | Preserves WR-01 (failed reload never reports write failed) and WR-02 (late reply never writes after sign-out). |
| Payment error sanitization | Displaying raw `error.message` directly | Existing `userFacingMessage()` + `sanitizeApiMessage()` (`UserFacingErrors.kt:23-144`) | Strips stack traces, HTTP codes, SQL, and internal dumps while preserving exact web payment messages. |

## Common Pitfalls

### Pitfall 1: Gson Serializing `"amount": null` vs Omitting `"amount"` on `POST /user/payments/quote`
**What goes wrong:** `payments.validation.ts:61` checks `body.amount === undefined ? null : centavos(body.amount)`. If `"amount": null` is sent in JSON, `body.amount` is `null` (`!== undefined`), so `centavos(null)` throws `422 Enter a valid peso amount with up to two decimal places.`
**How to avoid:** Keep `amount: String? = null` on `PaymentQuoteRequest` with default Retrofit/Gson (which omits `null` fields) and pin both full-balance (no `"amount"` key in JSON) and partial-balance (`"amount":"40"`) bodies in a JVM unit test.

### Pitfall 2: Double-Firing `/check` or Missing Return Check on `PaymentResultScreen`
**What goes wrong:** Navigating to `PaymentResult/{id}` right before launching the Custom Tab triggers initial composition (`ON_RESUME`) immediately; if `ON_RESUME` always triggers `/check` alongside `LaunchedEffect(paymentId)`, it fires twice before the user even leaves the app, tripping Xendit/rate throttles. Conversely, if `ON_RESUME` is ignored, returning from the Custom Tab never refreshes status until the 15 s timer fires.
**How to avoid:** Track `wasStopped` (set on `ON_STOP` / `ON_PAUSE`) in `DisposableEffect(lifecycleOwner)`. Initial `LaunchedEffect(paymentId)` handles the first check when opened directly (or displays the freshly seeded checkout payment while handing off to Custom Tab); returning from the Custom Tab always triggers `ON_STOP` → `ON_RESUME`, which calls `checkOrRead(paymentId)` immediately!

### Pitfall 3: Partial Payment Floating-Point Drift (`Double * 100`)
**What goes wrong:** In Kotlin/JVM, `"19.99".toDouble() * 100` can evaluate to `1998.9999999999998`, causing off-by-1-centavo rejections or wrong bounds checks.
**How to avoid:** Parse decimal strings using integer arithmetic (`BigDecimal` or split on `.` with `padEnd(2, '0')` — matching `payments.validation.ts:17-18`!) into `Long` centavos. Never use `Double` for centavo math.

### Pitfall 4: `LogoutClearsStateTest` Failure on New Repository Fields
**What goes wrong:** Adding `PaymentRepository` without adding `repo.payments` to `LogoutClearsStateTest.owners(repo)` leaves payment state untested; using `SnapshotStateMap` bypasses `LogoutClearsStateTest`'s reflection filter (`MutableState` / `SnapshotStateList` only).
**How to avoid:** Use `mutableStateOf<Map<...>>(emptyMap())` and `mutableStateOf<PaymentRecord?>(null)` in `PaymentRepository`, clear them in `PaymentRepository.clear()` called from `LibraryRepository.clearFeatureData()`, and add `repo.payments` to `LogoutClearsStateTest.owners(repo)`.

### Pitfall 5: `PaymentAction` Missing `targetId` for LostBook / Fine Rows
**What goes wrong:** Currently `FineObligationDto` (`LibraryDtos.kt:316-329`) only parses `fineId` and omits `lostBookReportId`, `paymentAllowed`, and `localPaymentId`. A confirmed lost-book replacement charge has `fineId = null` and `lostBookReportId = 14`; without adding `lostBookReportId`, `LostBook` rows cannot call `/options` or show `Pay`.
**How to avoid:** Extend `FineObligationDto` and `FineRecord` with `fineId: Int?`, `lostBookReportId: Int?`, `paymentAllowed: Boolean`, and `localPaymentId: String?` (with default values on `FineRecord` so existing previews/tests remain source-compatible). Note that `FinesParityTest.kt` and `PreviewScaffold.kt` construct `FineRecord(...)` directly — defaults prevent breakage.

### Pitfall 6: Dark Mode Invisible Links & Warning Banner Contrast
**What goes wrong:** `StiBrandBlue` (`#0B5EA2`) is also `DarkColorScheme.primary`, which has poor contrast as text/icon ink on `DarkSurface` (`#1E202B`).
**How to avoid:** Always use `linkInk()` (`PortalUi.kt:787`) for text links/icons on surfaces, `MaterialTheme.semanticColors.*` for state icons and badges, and `ElmsBanner(tone = ElmsBannerTone.Warning)` for the Practice mode banner. Verify every new screen/dialog on `Pixel_5` in both light and dark (`darkTheme = true`) plus `1.3x` font scale.

### Pitfall 7: `PaymentResultScreen` Route Back Stack & `DashboardScreen` Highlighting
**What goes wrong:** Opening `PaymentResult/{paymentId}` from `FinesScreen` via `openStackedRoute` leaves `Fines` below it on the back stack. Tapping `"Back to library fines"` should pop back to `Fines` (`popBackStack(DashboardRoute.Fines.route, inclusive = false)` or `popBackStack()`), not push a duplicate `Fines` destination onto the stack.
**How to avoid:** Pass `onBackToFines = { if (!dashboardNavController.popBackStack(DashboardRoute.Fines.route, inclusive = false)) dashboardNavController.openStackedRoute(DashboardRoute.Fines.route) }` in `DashboardScreen.kt`.

## Code Examples

### 1. Retrofit Payment Endpoints (`network/LibraryApi.kt`)
```kotlin
// Source: StiOrmocLibrary/apps/api/src/modules/payments/payments.routes.ts:22-36
//         & apps/api/src/modules/service-charges/service-charges.routes.ts:40
@GET("api/v1/user/payments/options")
suspend fun paymentOptions(
    @Query("kind") kind: String,
    @Query("targetId") targetId: Int,
): Response<ApiEnvelope<PaymentOptionsDto>>

@POST("api/v1/user/payments/quote")
suspend fun quotePayment(
    @Body body: PaymentQuoteRequest,
): Response<ApiEnvelope<PaymentDto>>

@POST("api/v1/user/payments/checkout")
suspend fun checkoutPayment(
    @Body body: PaymentCheckoutRequest,
): Response<ApiEnvelope<PaymentDto>>

@POST("api/v1/user/payments/sync")
suspend fun syncPayments(
    @Body body: Map<String, String> = emptyMap(),
): Response<ApiEnvelope<PaymentSyncDto>>

@GET("api/v1/user/payments/{paymentId}")
suspend fun readPayment(
    @Path("paymentId") paymentId: String,
): Response<ApiEnvelope<PaymentDto>>

@POST("api/v1/user/payments/{paymentId}/check")
suspend fun checkPayment(
    @Path("paymentId") paymentId: String,
    @Body body: Map<String, String> = emptyMap(),
): Response<ApiEnvelope<PaymentDto>>

@POST("api/v1/user/payments/{paymentId}/resume")
suspend fun resumePayment(
    @Path("paymentId") paymentId: String,
    @Body body: Map<String, String> = emptyMap(),
): Response<ApiEnvelope<PaymentDto>>

@POST("api/v1/user/payments/{paymentId}/cancel")
suspend fun cancelPayment(
    @Path("paymentId") paymentId: String,
    @Body body: Map<String, String> = emptyMap(),
): Response<ApiEnvelope<PaymentDto>>

@GET("api/v1/user/service-charges/receipts/{receiptId}/pdf")
suspend fun serviceChargeReceiptPdf(
    @Path("receiptId") receiptId: Long,
): Response<ResponseBody>
```

### 2. Multi-List Auto-Refresh After Payment Succeeds (`data/LibraryRepository.kt`, D-14)
```kotlin
suspend fun reloadAfterPaymentSucceeded() = withContext(Dispatchers.IO) {
    if (!session.isAuthenticated) return@withContext
    coroutineScope {
        listOf<suspend () -> Unit>(
            { reloadAfterWrite { lists.loadFines() } },
            { reloadAfterWrite { lists.loadServiceCharges() } },
            { reloadAfterWrite { lists.loadClearance() } },
            { reloadAfterWrite { printing.loadPrintHistory() } },
            { reloadAfterWrite { catalog.loadCartState() } },
        ).map { task -> async { task() } }.awaitAll()
    }
}
```
*(Every underlying loader already uses `auth.tracked` or checks `isStillSignedInAs` under `sessionWriteLock`, and `reloadAfterWrite` guarantees a single list failure never masks the verified payment success.)*

### 3. Per-Quote `requestKey` UUID Persistence (`PaymentReviewDialog.kt`, D-08)
```kotlin
var savedRequestQuoteId by rememberSaveable { mutableStateOf<String?>(null) }
var savedRequestKey by rememberSaveable { mutableStateOf<String?>(null) }

fun requestKeyFor(quotePaymentId: String): String {
    if (savedRequestQuoteId != quotePaymentId || savedRequestKey.isNullOrBlank()) {
        savedRequestQuoteId = quotePaymentId
        savedRequestKey = UUID.randomUUID().toString()
    }
    return savedRequestKey!!
}
```

## Existing Codebase Diff Map `[VERIFIED: Direct Read This Session]`

Exact existing definitions read this session (verbatim values):

- **`FineObligationDto` (`app/src/main/java/network/dto/LibraryDtos.kt:316-329`):**
  ```kotlin
  data class FineObligationDto(
      val id: String? = null,
      val fineId: Int? = null,
      val type: String? = null,
      val typeLabel: String? = null,
      val title: String? = null,
      val reason: String? = null,
      val assessed: Double? = null,
      val paid: Double? = null,
      val adjusted: Double? = null,
      val balance: Double? = null,
      val status: String? = null,
      val occurredAt: String? = null,
  )
  ```
  → **Add:** `val lostBookReportId: Int? = null`, `val paymentAllowed: Boolean? = null`, `val localPaymentId: String? = null`.

- **`ServiceChargeDto` (`app/src/main/java/network/dto/LibraryDtos.kt:300-307`):**
  ```kotlin
  data class ServiceChargeDto(
      val chargeId: Long? = null,
      val description: String? = null,
      val assessed: Double? = null,
      val paid: Double? = null,
      val balance: Double? = null,
      val status: String? = null,
  )
  ```
  → **Add:** `val receipts: List<ServiceChargeReceiptDto>? = null` (with `servicePaymentId: Long?`, `receiptNumber: String?`, `amountPaid: Double?`, `status: String?`, `receivedAt: String?`).

- **`FineRecord` (`app/src/main/java/data/models/LibraryModels.kt:187-205`):**
  → **Add with defaults:** `val fineId: Int? = null`, `val lostBookReportId: Int? = null`, `val paymentAllowed: Boolean = false`, `val localPaymentId: String? = null`.

- **`ServiceCharge` (`app/src/main/java/data/models/LibraryModels.kt:211-218`):**
  → **Add with default:** `val receipts: List<ServiceChargeReceipt> = emptyList()`.

- **`DashboardRoute` (`app/src/main/java/dashboard/DashboardRoute.kt:3-32`):**
  → **Add:**
  ```kotlin
  object PaymentResult : DashboardRoute("payment_result/{paymentId}") {
      fun create(paymentId: String) = "payment_result/$paymentId"
  }
  ```

- **`LogoutClearsStateTest.owners` (`app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt:31`):**
  `private fun owners(repo: LibraryRepository): List<Any> = listOf(repo, repo.auth, repo.profileRepository, repo.printing, repo.lists, repo.catalog, repo.push)`
  → **Append:** `repo.payments`.

- **`LibraryApi.kt:313-314`:** `@GET("api/v1/fines/receipts/{receiptId}.pdf") suspend fun fineReceiptPdf(@Path("receiptId") receiptId: Long): Response<ResponseBody>` — already exists and is reused directly for `Fine`/`LostBook` payment records.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| OpenJDK (`java`) | Gradle builds & JVM unit tests | ✓ | Temurin `25.0.4.1` LTS | — |
| Gradle Wrapper (`gradlew.bat`) | `:app:testDebugUnitTest`, `:app:testReleaseUnitTest`, `:app:installDebug` | ✓ | Project wrapper (AGP `9.0.1`) | — |
| `adb` (`$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe`) | Emulator visual verification (`PreviewActivity`) | ✓ | `1.0.41` / `35.0.0-11411520` | — |
| Android Emulator AVD (`Pixel_5`) | Light/dark/1.3x visual verification (D-16) | ✓ | `Pixel_5` (also `Sti_Api26`) | — |
| Google Maven (`dl.google.com`) | Resolving `androidx.browser:browser:1.9.0` | ✓ | Verified `browser-1.9.0.pom` | — |

**Missing dependencies with no fallback:** None.
**Missing dependencies with fallback:** None.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4 (`4.13.2`) + OkHttp/Retrofit fake API (`routedLibraryApi` + `FakeSessionStore`, no network) |
| Config file | `app/build.gradle.kts` (`hostTests[UNIT_TEST_TYPE].enable = true` for release too) |
| Quick run command | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.stismartlib.Payment*" --tests "com.example.stismartlib.FinesParityTest" --tests "com.example.stismartlib.LogoutClearsStateTest" --console=plain` |
| Full suite command | `.\gradlew.bat :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| PAY-01 | `FineObligationDto` (`fineId`, `lostBookReportId`, `paymentAllowed`, `localPaymentId`) & `ServiceChargeDto` (`receipts`) parsing; `PaymentAction` eligibility (`allowNew && paymentAllowed && balanceCentavos != 0`, `LostBook` full-only, `Other` non-cancelled, `OnsitePaymentInfo` when disabled/no GCash) | unit | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.stismartlib.PaymentEligibilityAndDtoTest" --console=plain` | ❌ Wave 0 |
| PAY-02 | `validateProviderCheckoutUrl` accepts `https://dev.xen.to/...` & `https://checkout-staging.xendit.co/...`, rejects `http://`, untrusted hosts, userinfo, port, fragment; `resolveCheckoutAction` handles `checkoutUrl`, `practiceCheckout`, and refusal; `POST /checkout` called even when `demoWalletEnabled == true` (never `/demo-checkout`); zero `WebView` usage | unit | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.stismartlib.PaymentCheckoutRulesTest" --console=plain` | ❌ Wave 0 |
| PAY-03 | `PaymentResult` UUID validation (no API call on malformed ID), `POST /:id/check` primary + `GET /:id` fallback, all state headings & status labels (`Paid`, `Partially paid`, `Payment successful`, `Payment in progress`, `Expired`, `Cancelled`, `Needs review`, `Waiting for cancellation`), 4×15 s auto-check cap & immediate stop on terminal state/cancel | unit | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.stismartlib.PaymentResultContractTest" --console=plain` | ❌ Wave 0 |
| PAY-05 | `POST /quote` omits `"amount"` for full balance & validates partial decimal strings without float drift; `POST /checkout` reuses same `requestKey` UUID across retries for same `quoteId` and rotates on new `quoteId`; `POST /:id/resume`, `POST /:id/cancel`, `POST /sync` best-effort; `Succeeded` triggers `reloadAfterWrite` across Fines, Service Charges, Clearance, Printing history, and Cart state; late replies after sign-out dropped; `LogoutClearsStateTest` wipes `repo.payments` | unit | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.stismartlib.PaymentRepositoryContractTest" --tests "com.example.stismartlib.LogoutClearsStateTest" --console=plain` | ❌ Wave 0 (new) / ✅ (`LogoutClearsStateTest`) |
| PAY-07 | Zero production mutations: all automated tests run exclusively against `routedLibraryApi` (`https://example.test/`); visual checks run on `Pixel_5` via `PreviewActivity` with seeded `PreviewApp` fixtures only | unit + emulator preview | `.\gradlew.bat :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` + `Pixel_5` `PreviewActivity` captures | ❌ Wave 0 (previews) |

### Visual Verification Plan (`Pixel_5` via `PreviewActivity`, D-16)
After `:app:installDebug`, capture and inspect via `PreviewActivity` (with `force-stop` + 6 s settle wait, zero production sign-in, zero production writes):
1. `FinesScreenPreview` (light) & `FinesScreenDarkPreview` (`darkTheme = true`) — showing unpaid Fine with `Pay`, LostBook replacement charge with `Pay`, active inline `PaymentStatusPanel` (`Payment in progress` + Check/Continue/Cancel/View details), `View payment` button, and Other service charge with `Pay` + `Payment records (N)`.
2. `PaymentReviewDialogPreview` (light) & `PaymentReviewDialogDarkPreview` (`darkTheme = true`) — showing Practice mode banner, Full vs Partial balance toggle, Amount input, GCash method, `PaymentSummaryCard`, collapsible disclosures, trust note, and `"Continue to Xendit"`.
3. `OnsitePaymentInfoDialogPreview` (light & dark) — showing `"Pay at the library"` copy.
4. `PaymentResultInProgressPreview` (light & dark) & `PaymentResultCompletePreview` (light & dark) & `PaymentResultReviewPreview` (light) — showing hero state icon, summary, details table, status panel, disclaimer, `"Back to library fines"`, `"Refresh status"`, and trust note.
5. `1.3x` font scale pass (`settings put system font_scale 1.3`) on `FinesScreenPreview`, `PaymentReviewDialogPreview`, and `PaymentResultCompletePreview` to confirm wrapping without clipping/overlap.
6. Cleanup: restore `font_scale 1.0`, `uimode night auto`, `pm clear com.example.stismartlib`, `adb emu kill`.

### Sampling Rate
- **Per task commit:** Quick unit test run on affected `Payment*Test` + `FinesParityTest` + `LogoutClearsStateTest`.
- **Per wave merge:** Full debug + release unit test suite (`.\gradlew.bat :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain`).
- **Phase gate:** Full suite green + `Pixel_5` visual inspection in light, dark, and 1.3x font scale + `graphify update .`.

### Wave 0 Gaps
- [ ] `app/src/test/java/com/example/stismartlib/PaymentEligibilityAndDtoTest.kt` — covers PAY-01 DTO decoding & eligibility rules
- [ ] `app/src/test/java/com/example/stismartlib/PaymentCheckoutRulesTest.kt` — covers PAY-02 URL allowlist, partial amount centavo math, checkout navigation branching
- [ ] `app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt` — covers PAY-05 quote/checkout/resume/cancel/sync contracts, `requestKey` idempotency, `Succeeded` 5-list `reloadAfterWrite`, late-reply guard, error mapping
- [ ] `app/src/test/java/com/example/stismartlib/PaymentResultContractTest.kt` — covers PAY-03 UUID validation, `/check` → `/read` fallback, 4×15 s auto-check loop, status/heading mapping
- [ ] Update `app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt` — add `repo.payments` to `owners(repo)`

## Security Domain

### Applicable ASVS Categories (`security_enforcement: true`, Level 1)

| ASVS Category | Applies | Standard Control |
|---------------|---------|------------------|
| V2 Authentication | yes | Existing Bearer JWT + refresh interceptor; never pass tokens into Custom Tab URLs or query parameters. |
| V3 Session Management | yes | `PaymentRepository` clears all cached options/results on `logout()` / `onServerSessionEnded()`; verified by `LogoutClearsStateTest` + `auth.tracked` late-reply guard. |
| V4 Access Control | yes | Server enforces `requireJwtRoles('Student','Faculty')` + owner-scoped `account_id`/`user_id` checks on every payment & receipt route. |
| V5 Input Validation | yes | Strict checkout URL allowlist (`https://`, exact hosts `dev.xen.to` / `checkout-staging.xendit.co`, no userinfo/port/fragment), UUID regex before `/check`/`/read`, exact decimal regex + integer centavo bounds on partial amount, no raw server text rendered (`userFacingMessage`). |
| V6 Cryptography / Sensitive Data | yes | Zero card numbers, wallet numbers, PINs, or payment credentials ever collected, stored, or logged inside the app (`PAY-02`, D-01). |

### Known Threat Patterns for Android Custom Tabs Online Payments

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Open Redirect / Phishing URL launched in Custom Tab | Spoofing / Tampering | Strict `validateProviderCheckoutUrl()` allowlist before launching Custom Tab (D-02); reject all non-HTTPS, non-allowlisted hosts, userinfo (`@`), explicit ports (`:`), and fragments (`#`). |
| In-App Credential Harvesting via WebView or Demo Form | Information Disclosure | Zero `WebView` usage (D-03); never render `DemoWalletCheckout` or parse `demoAccounts` (D-01, `PAY-02`). |
| Forged/Premature Payment Confirmation from Return Intent | Tampering / Repudiation | Never trust browser return alone; always verify authoritative status via `POST /user/payments/{id}/check` (fallback `GET /:id`) (D-10, `PAY-03`). |
| Double-Charge via Double-Tap or Network Retry | Tampering / Repudiation | Per-`quote.paymentId` UUID `requestKey` in `rememberSaveable` + single-flight `busy` lock + hiding `Pay` while any open attempt exists (D-08, `PAY-05`). |
| Cross-Account Data Leak After Sign-Out | Information Disclosure | Guard all payment loads with `auth.tracked`, store repository state in `MutableState`, clear in `clearFeatureData()`, verify in `LogoutClearsStateTest` (D-00a, D-15). |
| Accidental Real-Money Production Payment During Testing | Repudiation / Financial Harm | Strict fake-API (`routedLibraryApi`) + seeded `PreviewActivity` verification only; zero production payment writes (`PAY-07`, D-00b). |

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| — | *(Empty — all critical claims were verified directly against `StiOrmocLibrary` `main`, live production probes/JS bundles, Google Maven metadata, and this Android repo.)* | — | — |

## Open Questions (RESOLVED)

1. **Does `POST /api/v1/user/payments/checkout` succeed when `demoWalletEnabled` is `true`? (D-01 mandate)**
   - **RESOLVED `[VERIFIED: payments.preview.ts:198, 226-261]`:** Yes. `localPaymentPreview.checkout(actor, body, demo = false)` runs cleanly without demo wallet credentials, returning either an `Active` payment with a Xendit sandbox `checkoutUrl` or an `Active` `practiceCheckout == true` payment with `checkoutUrl == null`. Both paths are handled by D-01 + D-04.
2. **Does `requireCsrfForStateChanges` block Bearer-token `POST /api/v1/user/payments/*` calls?**
   - **RESOLVED `[VERIFIED: auth.middleware.js:35-40, jwt-auth.middleware.ts:33-52]`:** No. `requireJwtCsrf` explicitly allows all requests where `authenticationSource !== 'cookie'`, and Bearer auth sets `authenticationSource = 'bearer'`.
3. **Which `androidx.browser:browser` version is compatible with Kotlin `2.0.21` + AGP `9.0.1` + `compileSdk 36`?**
   - **RESOLVED `[VERIFIED: browser-1.9.0.pom vs browser-1.10.0.pom]`:** Use **`1.9.0`** (pure Java, zero Kotlin dependency). Avoid `1.10.0` (pulls `kotlin-stdlib:2.1.20`).
4. **What is the exact path for `Other` service-charge receipt PDFs (`payments-api.ts:75` vs `ServiceChargesPanel.tsx:12`)?**
   - **RESOLVED `[VERIFIED: app.js:127, service-charges.routes.ts:40]`:** **`api/v1/user/service-charges/receipts/{receiptId}/pdf`**. (`payments-api.ts:75` has a web-side typo omitting `user/`.)

## Sources

### Primary (HIGH confidence)
- `StiOrmocLibrary` `main` (`34dac1a`) backend: `apps/api/src/app.js`, `apps/api/src/modules/payments/{payments.routes.ts, payments.controller.ts, payments.service.ts, payments.gateway.ts, payments.preview.ts, payments.validation.ts, demo-wallet.ts, payment-return.ts, gcash-availability.ts, xendit.client.ts, practice-provider.ts, preview-balances.ts, payment-assurance.integration.ts}`, `apps/api/src/modules/auth/{auth.middleware.js, jwt-auth.middleware.ts}`, `apps/api/src/modules/fines/{fines.routes.ts, fines.service.ts}`, `apps/api/src/modules/service-charges/{service-charges.routes.ts, service-charges.service.ts}`
- `StiOrmocLibrary` `main` (`34dac1a`) web: `apps/web/src/features/payments/{payments-api.ts, payment-navigation.ts, PaymentAction.tsx, PaymentResultPage.tsx, PaymentPresentation.tsx, ServiceChargesPanel.tsx, PaymentAction.test.tsx, PaymentResultPage.test.tsx, payment-navigation.test.ts, payments-api.test.ts}`, `apps/web/src/features/fines/{StudentFinesPage.tsx, types.ts}`
- Live production read-only probes (`https://sti-ormoc-smart-library.vercel.app/api/health`, `/api/v1/user/payments/*`, `/assets/payments-api-Dex5_Rk8.js`, `/assets/payment-navigation-7mipH2Ym.js`, `/assets/PaymentAction-7Li8tT2x.js`, `/assets/PaymentResultPage-ByW_fNaO.js`, `/assets/StudentFinesPage-BJO6diYP.js`)
- Google Maven metadata: `https://dl.google.com/dl/android/maven2/androidx/browser/browser/{maven-metadata.xml, 1.9.0/browser-1.9.0.pom, 1.9.0/browser-1.9.0.module, 1.10.0/browser-1.10.0.pom}`
- Android project codebase: `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `network/LibraryApi.kt`, `network/dto/LibraryDtos.kt`, `data/models/LibraryModels.kt`, `data/{LibraryRepository.kt, DashboardListsRepository.kt, AuthSessionRepository.kt, RepositoryHelpers.kt, LiveRefresh.kt, StatusTone.kt}`, `dashboard/{DashboardRoute.kt, DashboardScreen.kt, account/FinesScreen.kt}`, `ui/{files/PdfShare.kt, format/Money.kt, format/LibraryDates.kt, feedback/UserFacingErrors.kt, preview/PreviewScaffold.kt, preview/ScreenPreviews.kt}`, `app/src/test/java/com/example/stismartlib/{LogoutClearsStateTest.kt, FinesParityTest.kt, RenewalContractTest.kt, support/TestDoubles.kt}`

## Metadata

**Confidence breakdown:**
- Production route availability: HIGH — verified via live read-only probes, `/api/health` schema readiness, live Vercel JS bundle chunks, and backend source.
- Backend contract & auth/checkout modes: HIGH — every endpoint, middleware, validation rule, and preview/gateway branch verified verbatim from `StiOrmocLibrary` `main`.
- Android architecture & Custom Tabs stack: HIGH — exact Google Maven POM/module checked (`androidx.browser:browser:1.9.0`) and all Android integration points read verbatim.
- Pitfalls & validation: HIGH — all subtle hazards (Gson null omission, `payments-api.ts:75` path typo, `LogoutClearsStateTest` reflection, `ON_RESUME` double-check guard, `browser:1.10.0` Kotlin 2.1 metadata) identified and resolved.

**Research date:** 2026-12-10
**Valid until:** 2027-01-10 (30 days; re-verify if `StiOrmocLibrary` deploys live-mode Xendit host allowlist changes)
