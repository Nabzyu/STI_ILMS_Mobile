---
phase: 15-online-payments
reviewed: 2026-12-10T04:00:00Z
depth: standard
files_reviewed: 29
files_reviewed_list:
  - app/build.gradle.kts
  - app/src/main/AndroidManifest.xml
  - app/src/main/java/dashboard/DashboardRoute.kt
  - app/src/main/java/dashboard/DashboardScreen.kt
  - app/src/main/java/dashboard/account/FinesScreen.kt
  - app/src/main/java/dashboard/payments/PaymentAction.kt
  - app/src/main/java/dashboard/payments/PaymentResultScreen.kt
  - app/src/main/java/dashboard/payments/PaymentReviewDialog.kt
  - app/src/main/java/data/DashboardListsRepository.kt
  - app/src/main/java/data/LibraryRepository.kt
  - app/src/main/java/data/PaymentRepository.kt
  - app/src/main/java/data/PaymentRules.kt
  - app/src/main/java/data/models/LibraryModels.kt
  - app/src/main/java/data/models/PaymentModels.kt
  - app/src/main/java/network/LibraryApi.kt
  - app/src/main/java/network/dto/LibraryDtos.kt
  - app/src/main/java/network/dto/PaymentDtos.kt
  - app/src/main/java/ui/feedback/UserFacingErrors.kt
  - app/src/main/java/ui/payments/CheckoutTabLauncher.kt
  - app/src/main/java/ui/preview/PreviewScaffold.kt
  - app/src/main/java/ui/preview/ScreenPreviews.kt
  - app/src/test/java/com/example/stismartlib/FinesParityTest.kt
  - app/src/test/java/com/example/stismartlib/LibraryRepositoryFacadeTest.kt
  - app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt
  - app/src/test/java/com/example/stismartlib/PaymentCheckoutRulesTest.kt
  - app/src/test/java/com/example/stismartlib/PaymentEligibilityAndDtoTest.kt
  - app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt
  - app/src/test/java/com/example/stismartlib/PaymentResultContractTest.kt
  - gradle/libs.versions.toml
findings:
  critical: 1
  warning: 5
  info: 3
  total: 9
  necessity: 1
status: issues_found
---

# Phase 15: Code Review Report

**Reviewed:** 2026-12-10T04:00:00Z
**Depth:** standard
**Files Reviewed:** 29
**Status:** issues_found

## Summary

Reviewed all 29 source and test files changed across Phase 15 commits `9a5db57..f3d3c35` (ignoring `.planning/` docs and Phase 17 commits). Severity breakdown: **1 Critical (BLOCKER)**, **5 Warning** (2 High, 3 Medium), **3 Info** (including 1 necessity).

What holds up well:
- **Checkout URL security (`PAY-02`, D-02, D-03):** `validateProviderCheckoutUrl` and `launchCheckoutTab` enforce `https://`, exact host allowlist (`dev.xen.to`, `checkout-staging.xendit.co`), no userinfo/port/fragment, zero `WebView` usage, Custom Tabs with `ACTION_VIEW` fallback, and check `launchError` before dismissing or navigating.
- **Server-truth verification & lifecycle (`PAY-03`, D-10):** `PaymentResultScreen` validates UUIDs before network calls, uses `POST /:id/check` with `GET /:id` fallback (skipping fallback on 401/`SessionEndingCodes`), observes `ON_STOP -> ON_RESUME` without initial double-firing, and bounds foreground polling to 4 x 15 s under `repeatOnLifecycle(STARTED)`.
- **Logout clearing, error mapping, theming, and cancellation safety:** `PaymentRepository` owns `MutableState` cleared in `clear()` and covered by `LogoutClearsStateTest`; all 18 payment error codes map verbatim in `UserFacingErrors.kt`; zero raw `Color(0x...)` literals were added; `CancellationException` is rethrown in all new repository/UI `catch` blocks.

Defects found:
- One **BLOCKER** crash in `PaymentActionSection.reloadOptions` when `"Retry payment options"` or `"Review remaining balance"` fails (because `auth.tracked` rethrows and the caller has no `catch`).
- Five **WARNING** issues covering `remember` vs `rememberSaveable` losing dialog/idempotency state on rotation, stale `balanceCentavos` / `paymentOptionsByTarget` on `FinesScreen` after partial payment or pull-to-refresh, premature `succeededReloadedIds` deduplication if `PaymentResultScreen` is closed mid-reload, leading-zero partial amounts failing backend validation, and missing `!session.isAuthenticated` guards on interactive preview actions.

## Structural Findings (fallow)

None provided.

## Narrative Findings (AI reviewer)

## Critical Issues

### CR-01: Uncaught exception crash in `PaymentActionSection` when retrying or refreshing payment options (BLOCKER)

**File:** `app/src/main/java/dashboard/payments/PaymentAction.kt:475-486`
**Issue:** `reloadOptions` launches a coroutine on `rememberCoroutineScope()` with `try { repository.loadPaymentOptions(kind, targetId) } finally { reloadingOptions = false }` and no `catch` block (unlike `FinesScreen.kt:135-141`). However, `PaymentRepository.loadPaymentOptions` (`PaymentRepository.kt:55-81`) delegates to `auth.tracked(...)` (`AuthSessionRepository.kt:517-540`), which writes the error string to `optionsByTarget[key].error` and **rethrows** every non-cancellation `Exception` (`AuthSessionRepository.kt:533`). Because `rememberCoroutineScope()` has no `CoroutineExceptionHandler`, tapping `"Retry payment options"` (`PaymentAction.kt:539`) while offline/5xx or tapping `"Review remaining balance"` (`PaymentAction.kt:526`) during a failure throws an unhandled exception on the main thread and crashes the app.
**Fix:** Catch non-cancellation exceptions inside `reloadOptions` (the error banner is already populated by `auth.tracked`'s `setError`):
```kotlin
    val reloadOptions: () -> Unit = {
        if (!reloadingOptions && repository.session.isAuthenticated) {
            reloadingOptions = true
            scope.launch {
                try {
                    repository.loadPaymentOptions(kind, targetId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // loadPaymentOptions records the user-facing error in paymentOptionsByTarget.
                } finally {
                    reloadingOptions = false
                }
            }
        }
    }
```

## Warnings

### WR-01: `showReview` / `showOnsite` use `remember` instead of `rememberSaveable`, discarding `requestKey` idempotency on rotation

**File:** `app/src/main/java/dashboard/payments/PaymentAction.kt:471-472`, `app/src/main/java/dashboard/payments/PaymentReviewDialog.kt:120,127-128`
**Issue:** `MainActivity` does not declare `android:configChanges` (`app/src/main/AndroidManifest.xml:26-31`), so configuration changes recreate the activity. Because `PaymentActionSection` stores `showReview` and `showOnsite` in `remember(kind, targetId)`, rotating the device closes `PaymentReviewDialog`, destroys its composition node, and discards `savedRequestQuoteId`, `savedRequestKey`, and any partial-payment input — defeating the `rememberSaveable` persistence (`D-08`). In addition, `quote` (`PaymentReviewDialog.kt:120`) uses `remember`, so even with `showReview` preserved, rotation re-triggers `LaunchedEffect` and creates a new quote (`quoteId`) and `requestKey` (risking `409 PAYMENT_ALREADY_ACTIVE` if a checkout request was interrupted by rotation).
**Fix:** Persist `showReview` and `showOnsite` with `rememberSaveable(kind, targetId)`:
```kotlin
    var showReview by rememberSaveable(kind, targetId) { mutableStateOf(false) }
    var showOnsite by rememberSaveable(kind, targetId) { mutableStateOf(false) }
```
Optionally keep the active `quote` (or its `paymentId`/amounts) across configuration changes or pass `options` safely when re-quoting.

### WR-02: `FinesScreen` retains stale `options.balanceCentavos` after partial payment and skips `paymentOptions` refresh on reload

**File:** `app/src/main/java/dashboard/account/FinesScreen.kt:92-99,106-146`, `app/src/main/java/data/PaymentRepository.kt:222-253`
**Issue:** `FinesScreen` keys its options loader `LaunchedEffect` on `unpaidTargets` (`List<PaymentTargetKey>` of `(kind, targetId)`), and `FinesScreen.reload()` (used by pull-to-refresh and 30 s `LiveRefresh`) only calls `syncPayments()`, `loadServiceCharges()`, and `loadFines()`. When a partial payment reaches `Succeeded` (`remainingCentavos > 0`), `applyPaymentRecord()` updates `options.active` to `Succeeded` without updating `options.balanceCentavos`, and `unpaidTargets` remains unchanged. Tapping `"Pay"` directly on that row opens `PaymentReviewDialog` with the stale pre-payment `balanceCentavos` (wrong `"Pay full balance"` amount and partial-amount upper bound) until the user manually taps `"Review remaining balance"` or leaves and re-enters `FinesScreen`.
**Fix:** Refresh `paymentOptions` for `unpaidTargets` inside `FinesScreen.reload()` (or include each target's current balance in the `LaunchedEffect` key so a balance change automatically re-fetches `loadPaymentOptions(kind, targetId)`), and/or clear/update `balanceCentavos` from `record.remainingCentavos` on `Succeeded` in `applyPaymentRecord`.

### WR-03: `succeededReloadedIds` is recorded before `reloadAfterPaymentSucceeded()` completes, dropping reloads on early navigation back

**File:** `app/src/main/java/data/PaymentRepository.kt:255-268`
**Issue:** `triggerReloadOnceForSucceeded` adds `record.paymentId` to `succeededReloadedIds` at line 261 **before** calling `onPaymentSucceeded()` (`reloadAfterPaymentSucceeded()`) at line 266. Because `checkOrReadPayment` executes in the UI's `rememberCoroutineScope()` (`PaymentResultScreen.kt:140,176` or `PaymentAction.kt:310`), pressing Back on `PaymentResultScreen` right after `POST /:id/check` returns `Succeeded` cancels `reloadAfterPaymentSucceeded()` with `CancellationException` before all 5 list reloads finish. Because `paymentId` is already in `succeededReloadedIds`, subsequent checks will never re-trigger the 5-list reload, leaving Clearance, Printing history, and `cartOutstandingBalance` stale.
**Fix:** Either run `onPaymentSucceeded()` on a repository-owned `CoroutineScope` (checking `auth.session.isStillSignedInAs(accountId)` via `auth.tracked`, already present in the loaders), or roll back `succeededReloadedIds` if `onPaymentSucceeded()` throws `CancellationException`:
```kotlin
        if (shouldReload) {
            try {
                onPaymentSucceeded()
            } catch (cancelled: CancellationException) {
                synchronized(auth.sessionWriteLock) {
                    succeededReloadedIds = succeededReloadedIds - record.paymentId
                }
                throw cancelled
            }
        }
```

### WR-04: `PARTIAL_AMOUNT_REGEX` accepts leading zeros rejected by backend `/user/payments/quote` validation

**File:** `app/src/main/java/data/PaymentRules.kt:20,76-85`, `app/src/main/java/dashboard/payments/PaymentReviewDialog.kt:167`
**Issue:** `PARTIAL_AMOUNT_REGEX` (`^\d+(\.\d{1,2})?$`) accepts strings with leading zeros such as `"05"`, `"00.50"`, or `"010.00"`, and `PaymentReviewDialog.kt:167` sends the raw `trimmed` input to `POST /api/v1/user/payments/quote`. Backend validation (`payments.validation.ts`, `15-RESEARCH.md:193`) requires `/^(0|[1-9]\d{0,7})(\.\d{1,2})?$/` and rejects leading zeros with HTTP 422.
**Fix:** Format `amountParam` canonically from `parsed` centavos in `PaymentReviewDialog.kt:167` (or tighten `PARTIAL_AMOUNT_REGEX` to `^(0|[1-9]\d*)(\.\d{1,2})?$`) so only canonical decimal strings reach `/quote`:
```kotlin
val amountParam = if (effectiveFull) {
    null
} else {
    "${parsed / 100L}.${(parsed % 100L).toString().padStart(2, '0')}"
}
```

### WR-05: Interactive actions in unauthenticated previews lack `!session.isAuthenticated` guards (`PAY-07` / `D-00b`)

**File:** `app/src/main/java/dashboard/payments/PaymentReviewDialog.kt:153-176`, `app/src/main/java/dashboard/payments/PaymentAction.kt:306-431,475-486`, `app/src/main/java/dashboard/account/FinesScreen.kt:208-229`, `app/src/main/java/data/PaymentRepository.kt:111-208`
**Issue:** `FinesScreen` (`reload`, options `LaunchedEffect`), `PaymentRepository.loadPaymentOptions`, `PaymentRepository.syncPayments`, and `PaymentResultScreen` all guard on `session.isAuthenticated`, preventing network calls during `PreviewActivity` renders. However, `PaymentReviewDialog.LaunchedEffect` (`quotePayment`), `PaymentStatusPanel` buttons (`check`, `resume`, `cancel`, `download`), `FinesScreen` service-charge receipt PDF downloads, and `PaymentRepository`'s `quotePayment`/`checkoutPayment`/`checkOrReadPayment`/`resumePayment`/`cancelPayment`/`loadPaymentRecordPdf` do not short-circuit when `!session.isAuthenticated`. Because `PreviewApp` (`PreviewScaffold.kt:79-88`) leaves `ApiClient.api` pointed at the production Retrofit client while seeding `"Pay"`, `PaymentStatusPanel`, and `ServiceChargeReceipt` rows in `FinesScreenPreview`, tapping those buttons during emulator preview inspection issues real HTTP requests toward production.
**Fix:** Short-circuit all `PaymentRepository` operations (or throw a local preview-safe message) when `!auth.session.isAuthenticated`, and guard `PaymentReviewDialog`'s `LaunchedEffect` and `PaymentStatusPanel`/`FinesScreen` action handlers on `repository.session.isAuthenticated`.

## Info

### IN-01: Impossible-state guard — `uri.rawFragment != null` after `trimmed.contains('#')`

**File:** `app/src/main/java/data/PaymentRules.kt:32,39`
**Category:** necessity
**Issue:** `validateProviderCheckoutUrl` returns `null` at line 32 whenever `trimmed.contains('#')`. Because `java.net.URI` only populates `rawFragment` when `#` appears in the input string, `if (uri.rawFragment != null) return null` at line 39 is provably unreachable.
**Fix:** Remove the redundant line 39 check (`if (uri.rawFragment != null) return null`).

### IN-02: Unused `loadServiceChargeReceiptPdf(receiptId: String)` overload

**File:** `app/src/main/java/data/DashboardListsRepository.kt:293-297`, `app/src/main/java/data/LibraryRepository.kt:275`
**Issue:** Both `DashboardListsRepository.loadServiceChargeReceiptPdf(receiptId: String)` and its `LibraryRepository` facade forwarder have zero callers across `main` and `test`; all call sites invoke the `Long` overload (`FinesScreen.kt:214`, `FinesParityTest.kt:310`, `PaymentRepositoryContractTest.kt:503`).
**Fix:** Remove the unused `String` overloads from `DashboardListsRepository` and `LibraryRepository`.

### IN-03: Uncoordinated single-flight lock between `PaymentResultScreen` refresh and nested `PaymentStatusPanel` `"Check status"`

**File:** `app/src/main/java/dashboard/payments/PaymentResultScreen.kt:93-112,321-358`, `app/src/main/java/dashboard/payments/PaymentAction.kt:242,304-325`, `app/src/main/java/dashboard/payments/PaymentReviewDialog.kt:132`
**Issue:** `PaymentResultScreen` guards `"Refresh status"`, `ON_RESUME`, and 4 x 15 s auto-checks with `inFlight`, whereas its nested `PaymentStatusPanel` guards `"Check status"` with its own independent `busyAction`, allowing concurrent `POST /:id/check` requests if `"Check status"` is tapped during an in-flight refresh. Separately, `PaymentReviewDialog.kt:132` uses `savedRequestKey!!` rather than a safe null-coalescing expression.
**Fix:** Pass an optional `externalBusy: Boolean = false` (or delegate `"Check status"` on `PaymentResultScreen` through `inFlight`) so both controls share one single-flight lock, and replace `savedRequestKey!!` with `val existing = savedRequestKey; if (savedRequestQuoteId == quoteId && !existing.isNullOrBlank()) return existing`.

---

_Reviewed: 2026-12-10T04:00:00Z_
_Reviewer: Claude (gsd-code-reviewer)_
_Depth: standard_
