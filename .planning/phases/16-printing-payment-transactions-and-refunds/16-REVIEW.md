---
phase: 16-printing-payment-transactions-and-refunds
reviewed: 2026-12-11T00:00:00Z
depth: standard
files_reviewed: 39
files_reviewed_list:
  - app/src/main/java/components/PortalUi.kt
  - app/src/main/java/dashboard/DashboardDrawerItems.kt
  - app/src/main/java/dashboard/DashboardRoute.kt
  - app/src/main/java/dashboard/DashboardScreen.kt
  - app/src/main/java/dashboard/account/FinesScreen.kt
  - app/src/main/java/dashboard/payments/PaymentResultScreen.kt
  - app/src/main/java/dashboard/payments/RefundRequestDialog.kt
  - app/src/main/java/dashboard/payments/RefundRequestHistory.kt
  - app/src/main/java/dashboard/payments/TransactionsScreen.kt
  - app/src/main/java/dashboard/printing/PrintPaymentSections.kt
  - app/src/main/java/dashboard/printing/PrintingHistoryScreen.kt
  - app/src/main/java/dashboard/printing/PrintingServiceScreen.kt
  - app/src/main/java/data/LibraryRepository.kt
  - app/src/main/java/data/PaymentRepository.kt
  - app/src/main/java/data/PaymentRules.kt
  - app/src/main/java/data/PrintingRepository.kt
  - app/src/main/java/data/PrintingRules.kt
  - app/src/main/java/data/RefundRules.kt
  - app/src/main/java/data/models/LibraryModels.kt
  - app/src/main/java/data/models/PaymentModels.kt
  - app/src/main/java/network/LibraryApi.kt
  - app/src/main/java/network/dto/LibraryDtos.kt
  - app/src/main/java/network/dto/PaymentDtos.kt
  - app/src/main/java/network/dto/PrintingDtos.kt
  - app/src/main/java/ui/feedback/UserFacingErrors.kt
  - app/src/main/java/ui/preview/PreviewScaffold.kt
  - app/src/main/java/ui/preview/PrintingPreviews.kt
  - app/src/main/java/ui/preview/ScreenPreviews.kt
  - app/src/test/java/com/example/stismartlib/FacultyParityTest.kt
  - app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt
  - app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt
  - app/src/test/java/com/example/stismartlib/PrintingPaymentContractTest.kt
  - app/src/test/java/com/example/stismartlib/PrintingPaymentRulesTest.kt
  - app/src/test/java/com/example/stismartlib/RefundRequestContractTest.kt
  - app/src/test/java/com/example/stismartlib/RefundRulesTest.kt
  - app/src/test/java/com/example/stismartlib/TransactionRowRulesTest.kt
  - app/src/test/java/com/example/stismartlib/TransactionsContractTest.kt
  - app/src/test/java/com/example/stismartlib/TransactionsNavigationTest.kt
  - app/src/test/java/com/example/stismartlib/UserFacingErrorsTest.kt
findings:
  critical: 0
  warning: 4
  info: 5
  total: 9
  necessity: 0
status: issues_found
---

# Phase 16: Code Review Report

**Reviewed:** 2026-12-11
**Depth:** standard
**Files Reviewed:** 39
**Status:** issues_found

## Summary

Reviewed the Phase 16 diff (`a1c666a..HEAD`, treating commit `1e25df1` as Ethan's baseline) for the payment, refund, Transactions and print-pricing changes. `DashboardScreen.kt` was reviewed from the committed HEAD version, not the working tree. The data layer is in good shape on the priority concerns:

- Every new write (refund create, refund withdraw, accept-price, pay-later acknowledge) either carries a caller-owned idempotency key (`requestKey`) or an optimistic version, and the post-write reload is wrapped in `reloadAfterWrite`, so a failed reload cannot be reported as a failed write.
- `CancellationException` is rethrown everywhere new code catches `Exception`.
- Loaders go through `auth.tracked`, which guards the account.
- Error copy goes through `userFacingMessage`.
- No personal data appears in logs or previews.

Four issues remain. They are an UI-lifetime race that can cancel an in-flight refund write and lose its idempotency key, an unguarded `requestKey` reuse across edited payloads, one pre-lock account check in `loadTransactions`, and a few server strings that bypass the sanitizer. No critical issues.

Necessity was assessed per `necessity-review.md`; no necessity findings.

## Warnings

### WR-01: Refund and final-price dialogs are tied to list membership, and the list is replaced non-atomically

**File:** `app/src/main/java/dashboard/payments/TransactionsScreen.kt:276-278` (also `app/src/main/java/data/PaymentRepository.kt:171-172`, `app/src/main/java/dashboard/printing/PrintingHistoryScreen.kt:95-104`, `app/src/main/java/data/PrintingRepository.kt:111-112`)
**Issue:** `RefundRequestDialog` is only composed while `rows.firstOrNull { it.id == refundForId }` finds a row. `ConfirmFinalPriceDialog` has the same dependency on `history.firstOrNull { it.id == reviewingId }`. Both lists are refreshed every 30 s by `LiveRefresh`, and the repositories refresh them with `list.clear()` then `list.addAll(rows)`. Those are two separate writes to the global snapshot, so a recomposition on the main thread can run between them and see an empty list. The lookup then returns null and the dialog leaves composition.

When that happens mid-request:
- The dialog's `rememberCoroutineScope` is cancelled, so an in-flight `createRefundRequest` or `acceptPrintPrice` is cancelled without the user being told whether the write landed.
- The dialog's `rememberSaveable` state is dropped, including the refund `requestKey`. Reopening mints a new key, which defeats the D-09 "retry returns the saved request" guarantee. Only the server's `REFUND_REQUEST_PENDING` guard stands between the user and a duplicate request.
- The same applies to a row that legitimately disappears while the dialog is open (for example, a filter change).

The window is narrow, but the whole point of the key is to survive exactly this kind of retry.
**Fix:** Make the list swap atomic and stop deriving dialog lifetime from the list.
```kotlin
// PaymentRepository.loadTransactions apply block (and PrintingRepository.loadPrintHistory)
Snapshot.withMutableSnapshot {
    transactions.clear()
    transactions.addAll(rows)
}
```
In `TransactionsScreen`, keep the last non-null row for the open dialog so a missing row does not dispose it:
```kotlin
val refundRow by remember { derivedStateOf { rows.firstOrNull { it.id == refundForId } } }
var lastRefundRow by remember { mutableStateOf<PaymentTransaction?>(null) }
if (refundForId == null) lastRefundRow = null else refundRow?.let { lastRefundRow = it }
lastRefundRow?.payment?.let { RefundRequestDialog(it, lastRefundRow?.description, onDismiss = { refundForId = null }) }
```
Apply the same pattern to `reviewingId` in `PrintingHistoryScreen`.

### WR-02: Refund `requestKey` is reused after the user edits the request

**File:** `app/src/main/java/dashboard/payments/RefundRequestDialog.kt:105, 171-185` (edit path at `:171`)
**Issue:** `requestKey` lives for the dialog's whole life. After a failed submit (for example a lost response or a timeout), the user can tap "Edit request", change the amount, reason or explanation, and submit again with the same key but a different body. The server treats the key as bound to the first payload, so the likely result is `REFUND_REQUEST_CONFLICT`. The mapped copy then says "Open the saved refund request", but the dialog has no way to open it. The only exit is to dismiss and reopen the dialog, which silently regenerates the key.

The reuse is correct for an identical retry, and wrong for an edited one. The key should be bound to the payload.
**Fix:** Mint a new key whenever the submitted payload changes, and keep it for identical retries.
```kotlin
var requestKey by rememberSaveable(id) { mutableStateOf(UUID.randomUUID().toString()) }
var keyedPayload by rememberSaveable(id) { mutableStateOf<String?>(null) }
// in onSubmit, before the call:
val payload = "$id|${priced.principalCentavos}|$reasonCode|${sanitizeRefundExplanation(explanation)}"
if (keyedPayload != null && keyedPayload != payload) requestKey = UUID.randomUUID().toString()
keyedPayload = payload
```
The server's `REFUND_REQUEST_PENDING` guard still protects against a double-save when the first attempt did land.

### WR-03: `loadTransactions` checks the session outside the lock, so a late call can write after sign-out

**File:** `app/src/main/java/data/PaymentRepository.kt:148-153`
**Issue:** `isAuthenticated` is checked before `synchronized(auth.sessionWriteLock)`, and the block then assigns `transactionsFilter = wanted` and bumps the generation without re-checking the account. If sign-out and `clear()` run between the check and the lock, the previous account's filter (including its typed search text) is written back into the freshly cleared repository. The next account to sign in then opens Transactions with the previous account's search text pre-filled. `loadPaymentOptions` in the same class does this correctly: it captures `accountId` and checks `isStillSignedInAs` inside the lock. Account isolation after sign-out is a stated priority.
**Fix:**
```kotlin
val accountId = auth.session.accountId
val generation = synchronized(auth.sessionWriteLock) {
    if (!auth.session.isStillSignedInAs(accountId)) return@withContext
    transactionsFilter = wanted
    ++transactionsGeneration
}
```
Apply the same check in `setTransactionsFilter`.

### WR-04: Server text rendered without the sanitizer, one of them as an error banner

**File:** `app/src/main/java/dashboard/payments/RefundRequestDialog.kt:209, 281`
**Issue:** `refundRequestReason` comes from the server's `refund-options` reply and is shown unfiltered in two places. On Review, `error = latest.reason ?: ...` sets an error banner with the raw text. In `FormStep`, `options.reason` is rendered directly. The project rule is that screens show `userFacingMessage` or `sanitizeApiMessage` output, never raw server strings. The same applies to the other server-authored free text rendered raw: `TransactionsScreen.kt:432` (`payment.refundRequestReason`), `RefundRequestHistory.kt:113` (`reviewNote`), and `PrintPaymentSections.kt:218` (`deferredReason`). These are intended copy, but a misbehaving server or proxy page would pass straight through, and the error-banner path is the clearest violation.
**Fix:** Route the error-banner path through the sanitizer, and optionally the others.
```kotlin
!latest.allowed -> error = sanitizeApiMessage(latest.reason) ?: REFUND_NOT_ALLOWED_FALLBACK
```
Apply `sanitizeApiMessage(...)` in `toRefundOptions()` so every consumer gets the filtered value once.

## Info

### IN-01: Wrong copy for invalid request key and request id

**File:** `app/src/main/java/data/PaymentRepository.kt:250, 265`
**Issue:** An invalid `requestKey` (line 250) and an invalid refund `requestId` (line 265) both throw "Choose a confirmed online payment." That message describes the payment id, not these values. Unreachable from the UI today, but misleading if it ever surfaces.
**Fix:** Use a neutral message such as "This refund request could not be sent. Refresh and try again." for those two branches.

### IN-02: Preview-only parameters on production composables

**File:** `app/src/main/java/dashboard/payments/RefundRequestDialog.kt:98-100`, `app/src/main/java/dashboard/payments/RefundRequestHistory.kt:67-68`
**Issue:** `RefundRequestDialog` carries `previewOptions`, `previewQuote` and `previewSaved`, and `RefundRequestHistory` carries `previewConfirmRequestId` and `previewExpanded`, so production control flow branches on preview seeds (for example the initial `step` and `reasonCode` at lines 108-112). The project's existing pattern (`LoginScreen.previewChallenge`) allows this, but each added parameter widens the production surface for a `@Preview` convenience.
**Fix:** Optional. Wrap the stateful body in an internal `RefundRequestDialogContent(initial...)` that previews call directly.

### IN-03: "Due" and "Remaining balance" fall back to the full total when `balance` is null

**File:** `app/src/main/java/data/PrintingRules.kt:36-37`, `app/src/main/java/dashboard/printing/PrintPaymentSections.kt:271`
**Issue:** `printDueAmount` and `buildPayLaterBalance` use `request.balance ?: request.totalCost`. For a Partially Paid row with a missing `balance`, this shows the whole total as the amount still due, which overstates what the student owes.
**Fix:** Fall back to `(request.totalCost - request.amountPaid).coerceAtLeast(0.0)`, or hide the Due figure when `balance` is null.

### IN-04: Exceptions caught without rethrowing `CancellationException` in print history

**File:** `app/src/main/java/dashboard/printing/PrintingHistoryScreen.kt:145, 262, 282`
**Issue:** The receipt, invoice and cancel handlers `catch (error: Exception)` with no `CancellationException` rethrow, which the project requires. These lines pre-date Phase 16 and are low impact, since the scope is already cancelled when the screen leaves composition. They sit next to the new, correct handlers, so the inconsistency is visible.
**Fix:** Add `catch (cancelled: CancellationException) { throw cancelled }` before each generic catch.

### IN-05: Redundant Boolean comparison

**File:** `app/src/main/java/dashboard/payments/TransactionsScreen.kt:392`
**Issue:** `payment.refundRequestAllowed == true` compares a non-null `Boolean` (`PaymentRecord.refundRequestAllowed: Boolean = false`) to `true`.
**Fix:** `if (payment != null && payment.refundRequestAllowed)`.

---

_Reviewed: 2026-12-11_
_Reviewer: Claude (gsd-code-reviewer)_
_Depth: standard_
