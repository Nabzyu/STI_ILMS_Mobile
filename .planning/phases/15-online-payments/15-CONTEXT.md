# Phase 15: Online Payments - Context

**Gathered:** 2026-12-10
**Status:** Ready for planning

<domain>
## Phase Boundary

Students and faculty can pay an eligible library fine, confirmed lost-book replacement charge, or other service charge online through the web's GCash/Xendit checkout in an Android Chrome Custom Tab (never a WebView, never collecting card or wallet details inside the app), see the authoritative payment result read from the server after returning, and have balances update automatically without a manual refresh — built and verified in fake-API / test mode only, with zero real money moved. Requirements: PAY-01, PAY-02, PAY-03, PAY-05, PAY-07.

Facts found during scouting (2026-12-10, reading `StiOrmocLibrary` `main` and the Android repo):
- **Web payment endpoints (`apps/api/src/modules/payments/payments.routes.ts`):** All student/faculty routes live under `/api/v1/user/payments`: `GET /options?kind=&targetId=`, `POST /quote`, `POST /checkout`, `POST /:id/check`, `POST /:id/resume`, `POST /:id/cancel`, `GET /:id`, `POST /sync` (plus `GET /transactions` and refund routes deferred to Phase 16). Write routes carry a 20 req/min per-account `PAYMENT_RATE_LIMIT`.
- **Two checkout modes on the web (`PaymentAction.tsx`, `PaymentWalletPage.tsx`):** Standard hosted checkout (`POST /user/payments/checkout` with `{quoteId, requestKey}`) returns an `Active` payment with `checkoutUrl` allowlisted to `https://dev.xen.to` or `https://checkout-staging.xendit.co` (`providerCheckout()` in `payments-api.ts:33-37`). The web also has a `"Practice mode"` demo wallet (`demoWalletEnabled: true` → `/payments/wallet` with a 3-step demo mobile number/PIN form calling `/demo-checkout`).
- **Return URL & lifecycle (`payment-return.ts`):** Server-configured `paymentReturnUrl` always redirects to `https://<web-host>/payments/result?payment=<id>`. Because the Android app cannot change server contracts and has no App Links (`assetlinks.json`), returning from the Custom Tab resumes the Activity (`ON_RESUME`), which triggers authoritative server verification (`POST /:id/check` falling back to `GET /:id`).
- **Android readiness (`FinesScreen.kt`, `libs.versions.toml`):** Phase 13 already aligned `FinesScreen.kt` with `StudentFinesPage.tsx` and `ServiceChargesPanel.tsx` (fines, lost-book charges, other service charges, digital receipts via `sharePdf`). `androidx.browser:browser` is not in `gradle/libs.versions.toml` yet and must be added for `CustomTabsIntent`.

Printing payment choice / pay-now / pay-later (`PRT-01`, `PRT-02`), the `Transactions` screen (`PAY-04`), and refund requests (`PAY-06`) stay in **Phase 16** (though `PaymentRepository`, `PaymentKind`, and `PaymentResultScreen` are designed so Phase 16 reuses them cleanly). Before writing any app code, read-only checks must confirm production mounts the checkout and status routes; any missing route stops the phase and is reported rather than changing server contracts.

</domain>

<decisions>
## Implementation Decisions

### Carried forward
- **D-00:** Copy the web's text word for word (Phase 12 D-12 / Phase 13 D-00 / Phase 14 D-00): headings, labels, buttons, helper text, dialog copy, status labels, trust notes, and error copy. Change only browser-only words and drop staff-portal links. Keep the drawer and bottom bar; no raw hex in screens (`MaterialTheme.colorScheme` / `Color.kt`); no raw server error text (`userFacingMessage`).
- **D-00a:** Every accepted write or completed payment reloads related lists via `reloadAfterWrite`, and every background/async load is guarded by `auth.tracked` so late replies never write another account's data (Core Value). Every new repository state field MUST clear on logout/session end and pass `LogoutClearsStateTest`.
- **D-00b:** Hard test-mode & safety rule (`PAY-07`, Phase 15 success criterion 5): every payment check runs against the fake API (`routedLibraryApi`) and seeded emulator previews only. Never open a real payment or send payment writes against production during development or verification; any real test on production is strictly Ethan's own call on a device.

### Checkout launch & `demoWalletEnabled` (PAY-02)
- **D-01:** Always start checkout through `POST /api/v1/user/payments/checkout` (`{quoteId, requestKey}`) and open the hosted checkout URL in a Chrome Custom Tab — **never** ask for a mobile number, PIN, card, or wallet details inside the app, even if `PaymentOptions.demoWalletEnabled` is `true` (honors `PAY-02` strictly and works with Bearer-token auth without browser cookies). Researcher must verify whether production `/user/payments/checkout` succeeds when `demoWalletEnabled` is `true`, and ensure any server refusal surfaces a clean user-facing message.
- **D-02:** Enforce web's exact `providerCheckout()` URL allowlist in pure Kotlin before opening any browser tab: `https://` scheme only, host strictly in `{"dev.xen.to", "checkout-staging.xendit.co"}`, and no `username`, `password`, explicit `port`, or `#fragment`. Reject any other URL with `"This checkout address could not be verified. Contact the library."` — **Reversibility:** reversible — changing the host allowlist for live Xendit later is a one-line constant update.
- **D-03:** Add `androidx.browser:browser` (stable version via `gradle/libs.versions.toml`) and launch validated checkout URLs via `CustomTabsIntent` (`setShowTitle(true)`, themed with STI brand color). Fall back cleanly to the default external browser (`Intent.ACTION_VIEW`) if no Custom Tabs provider is installed, and show an error banner on `ActivityNotFoundException` — **never** fall back to an in-app `WebView`.
- **D-04:** Match `payment-navigation.ts` branching after `POST /user/payments/checkout` (and `POST /:id/resume`): if `checkoutUrl` is present, validate via D-02, navigate to `PaymentResult/{paymentId}`, and launch the Custom Tab; if `checkoutUrl` is null and `practiceCheckout == true` with state `Active` or `Succeeded`, open `PaymentResult/{paymentId}` directly without opening a browser tab; otherwise stay in place and show an error banner.

### Payment Review & partial payments (PAY-01, PAY-05)
- **D-05:** Present `Review payment` (`PaymentReview`) as a full-screen modal dialog / bottom sheet over `FinesScreen`, non-dismissible while checkout is submitting (`"Opening secure checkout…"`). When a student taps `"Pay"` and `!options.enabled || !options.paymentAllowed || options.methods` has no `GCASH`, show web's `OnsitePaymentInfo` dialog (`"Pay at the library"`, no online transaction fee).
- **D-06:** Match web's exact amount-selection rules inside `Review payment`: `Fine` and `Other` offer `"Pay full balance"` (default) and `"Pay part of the balance"` (decimal input validated against `^\d+(\.\d{1,2})?$`, `> 0`, `<= balanceCentavos`, with 250ms debounced `POST /user/payments/quote`), displaying `PaymentSummary` (Total to pay, Payment amount, Transaction fee, and Balance after payment for `Fine`), collapsible `"Prefer to pay onsite?"` and `"Payment limits"` details, and the `"Practice mode — sandbox GCash checkout only. No real money is charged."` banner when `isSample || localPreview || demoWalletEnabled`. `LostBook` is always full balance only (`"Replacement charge"`).
- **D-07:** Match `PaymentAction.tsx`'s per-row option loading: on `FinesScreen`, fetch `GET /api/v1/user/payments/options?kind=...&targetId=...` for each unpaid row (`balance > 0`, bounded concurrency, guarded by `auth.tracked`) so exact `Pay` eligibility (`allowNew && paymentAllowed && balanceCentavos != 0`) and any existing `active` payment (`PaymentStatusPanel` inline on the row) are immediately visible without letting the user start a duplicate payment.
- **D-08:** Guarantee idempotent, duplicate-free checkout (`PAY-05`): generate one `requestKey` UUID per `quote.paymentId` stored in `rememberSaveable` (reused across retries and rotation; regenerated only when `quote.paymentId` changes), enforce a single-flight `busy` lock on `"Continue to Xendit"`, and hide `"Pay"` whenever the charge already has an open payment (`Active`, `Prepared`, `Creating`, `Review`).

### Return from Custom Tab & Payment Result flow (PAY-03)
- **D-09:** Add a dedicated stacked route `DashboardRoute.PaymentResult` (`PaymentResult/{paymentId}`, matching `PaymentResultPage.tsx`) alongside the inline `PaymentStatusPanel` on `FinesScreen`. Navigate to `PaymentResult/{paymentId}` before launching the Custom Tab so closing/returning from the Custom Tab lands directly on the verified result screen; also reachable via `"View details"` in `PaymentStatusPanel` and `"View payment"` on fine rows with `localPaymentId`, and directly reusable by Phase 16 Printing & Transactions.
- **D-10:** Verify payment status exclusively from the server — never trust browser return alone (`PAY-03`). On `PaymentResultScreen` open AND on every `Lifecycle.Event.ON_RESUME` (when returning from the Custom Tab), call `POST /api/v1/user/payments/{id}/check` (falling back to `GET /api/v1/user/payments/{id}` if `/check` fails). While state is `Active`, `Prepared`, or `Creating`, run up to **4 automatic foreground checks** spaced **15 seconds** apart (stopping immediately on background, sign-out, or terminal state), with manual `"Check status"` and `"Refresh status"` buttons and web's exact trust note (`"Returning from checkout does not confirm payment. Only a verified payment updates this status."`).
- **D-11:** Wire all four `PaymentStatusPanel` actions matching `PaymentAction.tsx`: `"Check status"` (`POST /:id/check`), `"Continue payment"` (`POST /:id/resume` → validate URL & reopen Custom Tab, shown when `!cancellationPending && state in [Active, Prepared]`), direct `"Cancel online payment"` (`POST /:id/cancel`, single-flight busy lock, showing web's `cancellationPending` notice when reserved), and `"Download payment record"` PDF when `Succeeded && receiptId != null` (reusing existing `sharePdf()` for `Fine`/`LostBook` and `Other` service charge receipts).
- **D-12:** Keep zero broken navigation links before Phase 16 builds `Transactions` (`PAY-04`): on `PaymentResultScreen`, top/bottom back navigation returns to `Fines` (`"Back to library fines"` alongside `"Refresh status"`), deferring the `"Back to Transactions"` link and the `FinesScreen` Transactions link button to Phase 16.

### Charge scope, architecture & verification (PAY-01, PAY-05, PAY-07)
- **D-13:** Wire `Pay` (`PaymentAction`) across all three charge types on `FinesScreen` matching `StudentFinesPage.tsx` and `ServiceChargesPanel.tsx`: `Fine` (overdue fines & manual infractions with `balance > 0`), `LostBook` (confirmed replacement charges with `balance > 0`), and `Other` (`"Other service charges"` with `balance > 0 && status != "Cancelled"`), plus `"View payment"` when `localPaymentId != null`, `"Payment records (N)"` PDF sharing on service charges, and updated `"How to pay"` banner wording (`"Select Pay beside an eligible charge, or bring your school ID to pay in cash at the library counter. Confirmed payments appear in Transactions."`). Printing (`kind = Printing`) stays in Phase 16, while `PaymentKind` supports it from day one.
- **D-14:** On `FinesScreen` load / pull-to-refresh, run a best-effort `POST /api/v1/user/payments/sync` (failures ignored so sync errors or rate limits never block loading fines). Whenever any payment reaches `Succeeded` (on `PaymentResultScreen` or inline `PaymentStatusPanel`), trigger `reloadAfterWrite` across **Fines, Service Charges, Clearance, Printing history, and Cart state (`loadCartState`)**, guarded by `auth.tracked`, so every balance-dependent screen (and Phase 14's `cartOutstandingBalance` guard) updates without manual refresh (`PAY-05`).
- **D-15:** Create a dedicated feature repository `app/src/main/java/data/PaymentRepository.kt` behind the `LibraryRepository` facade (following the Phase 4 split) to own payment options cache, quote/checkout/check/resume/cancel/sync calls, active result state, and payment record PDF downloads — cleared completely on logout/session end and guarded by `LogoutClearsStateTest`.
- **D-16:** Planned without a separate `UI-SPEC` (same as Phases 13 and 14): `15-RESEARCH.md` plus the web payment components serve as the design contract. Verify all payment endpoints, states, URL allowlisting, `requestKey` idempotency, `ON_RESUME` / 4-check polling logic, auto-refresh, and logout clearing with JVM fake-API unit tests (`routedLibraryApi`), and visually verify all new/modified UI (`FinesScreen` with Pay & active status, `PaymentReviewDialog`, `OnsitePaymentInfoDialog`, `PaymentResultScreen` across states) on `Pixel_5` via `PreviewActivity` in light, dark (`darkTheme = true`), and `1.3x` font scale with zero production payment writes.

### Claude's Discretion
- Exact Compose layout of `PaymentReviewDialog`, collapsible `"Prefer to pay onsite?"` / `"Payment limits"` disclosures, and `PaymentStatusPanel` button wrapping on compact phones, using existing `Elms*`, `Portal*`, `SectionCard`, `StatusBadge`, and `AppDialog` components.
- Concurrency cap (e.g., semaphore of 4) for parallel per-row `GET /user/payments/options` fetches on `FinesScreen`.
- Plan split, wave ordering, and tracer slice boundaries.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Web & API source (JohnBazty/StiOrmocLibrary `main`, read-only, via local clone `C:\Users\Ethan\Documents\github\StiOrmocLibrary` or `gh api repos/JohnBazty/StiOrmocLibrary/contents/<path>`)
- `apps/web/src/features/payments/PaymentAction.tsx` — `PaymentAction`, `PaymentReview`, `PaymentSummary`, `PaymentStatusPanel`, `OnsitePaymentInfo`, exact copy, eligibility, partial-amount validation, 250ms debounced quote, `requestKey` UUID reuse (D-05 to D-08, D-11)
- `apps/web/src/features/payments/PaymentResultPage.tsx` — headings, details list, `ON_RESUME`/focus check, 15s × 4 polling cap, trust note, actions (D-09 to D-12)
- `apps/web/src/features/payments/PaymentPresentation.tsx` — `PaymentStateIcon`, `PaymentTrustNote`, state tones/copy
- `apps/web/src/features/payments/payments-api.ts` — exact DTO shapes (`Payment`, `PaymentMethod`, `PaymentOptions`, `PaymentKind`), `paymentMoney`, `paymentStatus`, `providerCheckout` allowlist, `downloadPaymentRecord`, and all `user/payments/*` routes (D-01, D-02, D-11)
- `apps/web/src/features/payments/payment-navigation.ts` — `openPaymentReviewResult` & `handoffToProvider` branching for `checkoutUrl` vs `practiceCheckout` (D-04)
- `apps/web/src/features/fines/StudentFinesPage.tsx` — `PaymentAction` mounting on `Fine` & `LostBook` rows (`allowNew = item.paymentAllowed`), `localPaymentId` `"View payment"`, `"How to pay"` banner, `paymentsApi.sync()` on load (D-07, D-13, D-14)
- `apps/web/src/features/payments/ServiceChargesPanel.tsx` — `PaymentAction(kind = "Other")` mounting and `"Payment records (N)"` receipt PDF download (D-13)
- `apps/api/src/modules/payments/payments.routes.ts`, `payments.controller.ts`, `payments.service.ts`, `payments.gateway.ts`, `payments.validation.ts`, `payment-return.ts` — exact server contract, Bearer-token/CSRF behavior, rate limits, error codes, `demoWalletEnabled` vs `/checkout` behavior (Success Criterion 1, D-01, D-02)

### Project
- `.planning/REQUIREMENTS.md` — `PAY-01`, `PAY-02`, `PAY-03`, `PAY-05`, `PAY-07`
- `.planning/ROADMAP.md` — Phase 15 goal and success criteria
- `.planning/codebase/CONCERNS.md` — "Web parity gaps" rows 15–17
- `.planning/phases/11-loan-renewals/` & `.planning/phases/14-borrowing-reservations-and-clearance-actions/` — `rememberSaveable` UUID `requestKey` idempotency, `reloadAfterWrite`, `auth.tracked`, and `PreviewActivity` visual verification patterns
- `.planning/phases/13-screen-content-and-live-status-parity/13-CONTEXT.md` — D-00 wording rule, D-08a web `main` palette tokens, Phase 13 `FinesScreen` rework
- `.claude/skills/sti-design-system/SKILL.md` — shared `Elms*` / `Portal*` / `AppDialog` components and theme tokens
- `.claude/skills/android-visual-verification/SKILL.md` — `Pixel_5` light/dark/1.3x verification protocol (D-16)

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `app/src/main/java/dashboard/account/FinesScreen.kt` — Phase 13 reworked fines + other service charges + digital receipts screen with `LiveRefresh` (30s) and `sharePdf`; primary host for `PaymentAction` and `"How to pay"` copy update (D-07, D-13, D-14)
- `app/src/main/java/ui/files/SharePdf.kt` — existing PDF share helper reused for `"Download payment record"` and `"Payment records (N)"` service charge receipts (D-11, D-13)
- `app/src/main/java/ui/format/LibraryDates.kt` & peso formatters (`formatPeso`, `formatManilaDateTime`, `formatDateMedium`) — currency and Philippine-time formatting
- `app/src/main/java/data/RepositoryHelpers.kt` (`reloadAfterWrite`), `data/LiveRefresh.kt`, `ui/feedback/UserFacingErrors.kt` (`userFacingMessage`)
- `app/src/main/java/components/PortalUi.kt` (`ElmsBanner`, `ElmsBannerTone`, `ElmsEmptyState`, `ElmsLoadingBlock`, `ElmsSectionCard`, `SectionCard`, `StatusBadge`, `PortalButton`, `PortalField`), `components/AppDialog.kt`
- `app/src/main/java/ui/preview/PreviewScaffold.kt` & `ScreenPreviews.kt` — seeded preview fixtures for emulator visual checks

### Established Patterns
- Feature repositories (`AuthSessionRepository`, `CatalogRepository`, `DashboardListsRepository`, `PrintingRepository`, `ProfileRepository`, `PushRepository`) behind `LibraryRepository` facade; no ViewModels — Phase 15 adds `PaymentRepository` cleanly (D-15).
- `LogoutClearsStateTest` reflects over repository state fields to ensure logout/session-end wipes all user data — `PaymentRepository.clear()` must clear every new state field and cache.
- All Retrofit calls use `ApiEnvelope<T>` + `ApiClient.unwrap(...)`; `CancellationException` is always rethrown; fake-API JVM tests use `ApiClient.apiOverride = routedLibraryApi(...)` + `FakeSessionStore`.

### Integration Points
- `gradle/libs.versions.toml` & `app/build.gradle.kts` — add `androidx.browser:browser` for Chrome Custom Tabs (D-03).
- `network/LibraryApi.kt` & new `network/dto/PaymentDtos.kt` — add `user/payments/*` endpoints, receipt PDF endpoints, and verify `FineItemDto` exposes `fineId`, `lostBookReportId`, `paymentAllowed`, `localPaymentId` and `ServiceChargeDto` exposes `chargeId`, `receipts`.
- `data/PaymentRepository.kt` & `data/LibraryRepository.kt` — wire `PaymentRepository` into facade, logout clear callback, and multi-list `reloadAfterWrite` on `Succeeded` (D-14, D-15).
- `dashboard/DashboardRoute.kt` & `dashboard/DashboardScreen.kt` — register `DashboardRoute.PaymentResult` (`PaymentResult/{paymentId}`) and pass navigation callbacks from `FinesScreen` (D-09, D-12).

</code_context>

<specifics>
## Specific Ideas

- **Read-only route probe first (success criterion 1):** Before writing app code, confirm production mounts `/api/v1/user/payments/{options,quote,checkout,sync,:id,:id/check,:id/resume,:id/cancel}` and check Bearer-token compatibility (including `requireCsrfForStateChanges` bypass for Bearer auth in `auth.middleware.js`). Stop and report if any required route is missing.
- **No card or wallet details inside the app (`PAY-02`):** Even if `demoWalletEnabled` is enabled on the server, the Android app never renders `DemoWalletCheckout` or collects mobile numbers/PINs.
- **Zero real money / zero production payment writes (`PAY-07`):** All automated and emulator checks use `routedLibraryApi` and seeded `PreviewApp` fixtures only.

</specifics>

<deferred>
## Deferred Ideas

- Printing pay-now / pay-later flow (`PrintPriceReview`, `PayLaterNotice`, Pay on unpaid print requests) — **Phase 16** (`PRT-01`, `PRT-02`).
- `Transactions` screen (`UserPaymentsPage` + `"Back to Transactions"` links on `PaymentResultScreen` and `FinesScreen`) — **Phase 16** (`PAY-04`).
- Refund requests (`RefundRequestDialog`, `RefundRequestsNotice`, `RefundTimeline` actions) — **Phase 16** (`PAY-06`).
- Printing payment proof upload panel (`PaymentProofPanel` on `PaymentResultPage` for `kind == 'Printing'`) — **Phase 16**.
- Android App Links (`assetlinks.json`) to intercept `https://<web-host>/payments/result?payment=<id>` automatically back into the app (requires server-side `.well-known/assetlinks.json` hosted by John; `ON_RESUME` status verification covers returning from Custom Tab cleanly without server changes).

</deferred>

---

*Phase: 15-online-payments*
*Context gathered: 2026-12-10*
