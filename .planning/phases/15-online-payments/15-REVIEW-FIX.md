---
phase: 15-online-payments
fixed_at: 2026-12-10T10:55:00Z
review_path: .planning/phases/15-online-payments/15-REVIEW.md
iteration: 1
findings_in_scope: 6
fixed: 6
skipped: 0
status: all_fixed
---

# Phase 15: Code Review Fix Report

**Fixed at:** 2026-12-10T10:55:00Z
**Source review:** .planning/phases/15-online-payments/15-REVIEW.md
**Iteration:** 1

**Summary:**
- Findings in scope: 6 (`CR-01`, `WR-01` to `WR-05`; `IN-01` to `IN-03` are out of scope for `critical_warning`)
- Fixed: 6
- Skipped: 0

Edits and commits were made in the main checkout on `feat/web-parity-gaps` (`workflow.use_worktrees=false`).

## Fixed Issues

### CR-01: Uncaught exception crash in `PaymentActionSection` when retrying or refreshing payment options (BLOCKER)

**Files modified:** `app/src/main/java/dashboard/payments/PaymentAction.kt`, `app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt`
**Commit:** `eb07f45`
**Applied fix:** Extracted `reloadPaymentOptionsSafely(repository, kind, targetId)` to guard on `repository.session.isAuthenticated`, rethrow `CancellationException`, and catch non-cancellation `Exception`s (since `loadPaymentOptions` already records the user-facing error in `paymentOptionsByTarget`), and wired `PaymentActionSection.reloadOptions` through it. Added `reloadPaymentOptionsSafelySwallowsNetworkAndApiFailuresAndGuardsSession` in `PaymentRepositoryContractTest.kt`.

### WR-01: `showReview` / `showOnsite` use `remember` instead of `rememberSaveable`, discarding `requestKey` idempotency on rotation

**Files modified:** `app/src/main/java/dashboard/account/FinesScreen.kt`, `app/src/main/java/dashboard/payments/PaymentAction.kt`, `app/src/main/java/dashboard/payments/PaymentReviewDialog.kt`, `app/src/test/java/com/example/stismartlib/PaymentCheckoutRulesTest.kt`
**Commit:** `27a449a`
**Applied fix:** Changed `showReview` and `showOnsite` in `PaymentActionSection` to `rememberSaveable(kind, targetId)`, keyed `ServiceChargeRow` by `charge.id` in `FinesScreen.kt`, and added `PaymentRecordSaver`, `buildPaymentQuoteSignature`, and `rememberSaveable` state (`retryNonce`, `quote`, `quotedSignature`) in `PaymentReviewDialog.kt` so an active quote and `requestKey` survive configuration changes without re-quoting unnecessarily. Added `paymentRecordSaverAndQuoteSignaturePreserveQuoteAcrossRotation` in `PaymentCheckoutRulesTest.kt`.

### WR-02: `FinesScreen` retains stale `options.balanceCentavos` after partial payment and skips `paymentOptions` refresh on reload

**Files modified:** `app/src/main/java/dashboard/account/FinesScreen.kt`, `app/src/main/java/data/PaymentRepository.kt`, `app/src/test/java/com/example/stismartlib/FinesParityTest.kt`, `app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt`
**Commit:** `0dc363d`
**Applied fix:** Added `unpaidPaymentTargetSnapshots(fines, serviceCharges)` (keyed by `(PaymentTargetKey, balance)`) and `loadUnpaidPaymentOptions(...)` in `FinesScreen.kt` so both `FinesScreen.reload()` (pull-to-refresh / 30 s `LiveRefresh`) and balance changes refresh `paymentOptions` while deduplicating immediate post-reload `LaunchedEffect` runs via `lastReloadedOptionSnapshots`. Updated `PaymentRepository.updatedOptionsWithRecord` so `applyPaymentRecord` immediately updates `options.balanceCentavos` from `record.remainingCentavos` when `record.state == "Succeeded"`. Added `unpaidPaymentTargetSnapshotsTrackBalanceChangesForOptionsRefresh` (`FinesParityTest.kt`) and `partialAndFullSucceededUpdatesOptionsBalanceCentavosImmediately` (`PaymentRepositoryContractTest.kt`).

### WR-03: `succeededReloadedIds` is recorded before `reloadAfterPaymentSucceeded()` completes, dropping reloads on early navigation back

**Files modified:** `app/src/main/java/data/PaymentRepository.kt`, `app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt`
**Commit:** `253176f`
**Applied fix:** Wrapped `onPaymentSucceeded()` inside `PaymentRepository.triggerReloadOnceForSucceeded` in `try { onPaymentSucceeded() } catch (cancelled: CancellationException)` and removed `record.paymentId` from `succeededReloadedIds` under `auth.sessionWriteLock` before rethrowing `cancelled`, so cancelling mid-reload allows subsequent checks for the same `paymentId` to re-trigger the 5-list reload. Added `cancelledPostSucceededReloadRollsBackDeduplicationAndRetriesOnNextCheck` in `PaymentRepositoryContractTest.kt`.

### WR-04: `PARTIAL_AMOUNT_REGEX` accepts leading zeros rejected by backend `/user/payments/quote` validation

**Files modified:** `app/src/main/java/data/PaymentRules.kt`, `app/src/main/java/dashboard/payments/PaymentReviewDialog.kt`, `app/src/test/java/com/example/stismartlib/PaymentCheckoutRulesTest.kt`
**Commit:** `6d76475`
**Applied fix:** Tightened `PARTIAL_AMOUNT_REGEX` in `PaymentRules.kt` to `^(0|[1-9]\d{0,7})(\.\d{1,2})?$` to reject leading-zero inputs (e.g., `"05"`, `"00.50"`, `"010.00"`) and added `formatQuoteAmountParam(centavos)` so `PaymentReviewDialog` sends canonical decimal strings (`"0.50"`, `"40.50"`, `"100.00"`) to `/user/payments/quote`. Added `leadingZeroPartialAmountsAreRejectedAndQuoteParamFormatsCanonically` in `PaymentCheckoutRulesTest.kt`.

### WR-05: Interactive actions in unauthenticated previews lack `!session.isAuthenticated` guards (`PAY-07` / `D-00b`)

**Files modified:** `app/src/main/java/data/PaymentRepository.kt`, `app/src/main/java/data/DashboardListsRepository.kt`, `app/src/main/java/dashboard/payments/PaymentReviewDialog.kt`, `app/src/main/java/dashboard/payments/PaymentAction.kt`, `app/src/main/java/dashboard/account/FinesScreen.kt`, `app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt`
**Commit:** `2e09519`
**Applied fix:** Added `requireAuthenticated()` in `PaymentRepository` (`quotePayment`, `checkoutPayment`, `checkOrReadPayment`, `resumePayment`, `cancelPayment`, `loadPaymentRecordPdf`) and `!auth.session.isAuthenticated` guards in `DashboardListsRepository` (`loadFineReceiptPdf`, `loadServiceChargeReceiptPdf`) to fail locally with `ApiException("Sign-in is required.", httpStatus = 401)` before any Retrofit call. Guarded `PaymentReviewDialog` (`LaunchedEffect` quote trigger and `onContinue`), `PaymentStatusPanel` buttons (`check`, `resume`, `cancel`, `download`), and `FinesScreen` receipt PDF handlers (`onShareServiceReceiptPdf`, `onSharePdf`) on `repository.session.isAuthenticated`. Added `unauthenticatedSessionShortCircuitsAllPaymentWritesChecksAndPdfDownloads` in `PaymentRepositoryContractTest.kt`.

## Verification

Run in the main checkout (`C:\Users\Ethan\AndroidStudioProjects\STI ILMS` on `feat/web-parity-gaps`, not a worktree) after all 6 fixes:

- Command: `.\gradlew.bat :app:compileDebugKotlin :app:compileReleaseKotlin :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` -> `BUILD SUCCESSFUL`
  - `testDebugUnitTest`: 637 tests, 0 failures, 0 errors, 0 skipped
  - `testReleaseUnitTest`: 637 tests, 0 failures, 0 errors, 0 skipped
- Static check across `app/src/main/java/dashboard/payments`, `app/src/main/java/dashboard/account/FinesScreen.kt`, `app/src/main/java/ui/payments`, `app/src/main/java/data/PaymentRepository.kt`, `app/src/main/java/data/PaymentRules.kt`: 0 matches for `android.webkit`, `demo-checkout`, or `Color(0x`.

---

_Fixed: 2026-12-10T10:55:00Z_
_Fixer: Claude (gsd-code-fixer)_
_Iteration: 1_
