---
phase: 16-printing-payment-transactions-and-refunds
fixed_at: 2026-12-10T18:32:00Z
review_path: .planning/phases/16-printing-payment-transactions-and-refunds/16-REVIEW.md
iteration: 1
findings_in_scope: 4
fixed: 4
skipped: 0
status: all_fixed
---

# Phase 16: Code Review Fix Report

**Fixed at:** 2026-12-10T18:32:00Z
**Source review:** .planning/phases/16-printing-payment-transactions-and-refunds/16-REVIEW.md
**Iteration:** 1

**Summary:**
- Findings in scope: 4 (`WR-01` to `WR-04`; `IN-01` to `IN-05` are out of scope for `critical_warning`)
- Fixed: 4
- Skipped: 0

Edits and commits were made in the main checkout on `feat/web-parity-gaps` (`workflow.use_worktrees=false`).

## Fixed Issues

### WR-01: Refund and final-price dialogs are tied to list membership, and the list is replaced non-atomically

**Files modified:** `app/src/main/java/data/RepositoryHelpers.kt`, `app/src/main/java/data/PaymentRepository.kt`, `app/src/main/java/data/PrintingRepository.kt`, `app/src/main/java/dashboard/payments/TransactionsScreen.kt`, `app/src/main/java/dashboard/printing/PrintingHistoryScreen.kt`, `app/src/test/java/com/example/stismartlib/TransactionsContractTest.kt`, `app/src/test/java/com/example/stismartlib/PrintingPaymentContractTest.kt`, `app/src/test/java/com/example/stismartlib/ReviewFixesTest.kt`
**Commit:** `a083f30`
**Applied fix:** Added `SnapshotStateList<T>.replaceAllAtomically(rows)` (wrapping `clear()` and `addAll(rows)` inside `Snapshot.withMutableSnapshot`) in `RepositoryHelpers.kt` and replaced the two-step `clear()`/`addAll()` swaps in `PaymentRepository.loadTransactions` and `PrintingRepository.loadPrintHistory` so concurrent readers never observe an empty intermediate list. Added `RetainedDialogItem` and `retainSelectedDialogItem` in `RepositoryHelpers.kt` and wired both `TransactionsScreen` (`refundForId` / `RefundRequestDialog`) and `PrintingHistoryScreen` (`reviewingId` / `ConfirmFinalPriceDialog`) through `derivedStateOf` plus retained last-known row resolution so a refresh or filter change cannot dispose an open dialog, cancel an in-flight write, or drop `rememberSaveable` state. Added unit tests in `TransactionsContractTest.kt`, `PrintingPaymentContractTest.kt`, and `ReviewFixesTest.kt`.

### WR-02: Refund `requestKey` is reused after the user edits the request

**Files modified:** `app/src/main/java/data/RefundRules.kt`, `app/src/main/java/dashboard/payments/RefundRequestDialog.kt`, `app/src/test/java/com/example/stismartlib/RefundRulesTest.kt`
**Commit:** `da38829`
**Applied fix:** Extracted pure payload-binding helpers `refundRequestPayloadFingerprint` (length-prefixed over `paymentId`, `principalCentavos`, `expectedTotalCentavos`, `reasonCode`, and `sanitizeRefundExplanation(explanation)`) and `resolveRefundRequestKey` in `RefundRules.kt`. Updated `RefundRequestDialog` to store `rememberSaveable(id)` `requestKey` and `keyedPayload` and resolve the submit key before calling `repository.createRefundRequest`, reusing the key for identical retries while minting a fresh UUID whenever the user edits the amount, quote total, reason, or explanation. Added `requestKeyIsReusedForIdenticalRetryAndMintedWhenPayloadChanges` in `RefundRulesTest.kt`.

### WR-03: `loadTransactions` checks the session outside the lock, so a late call can write after sign-out

**Files modified:** `app/src/main/java/data/PaymentRepository.kt`, `app/src/test/java/com/example/stismartlib/TransactionsContractTest.kt`
**Commit:** `66edc45`
**Applied fix:** Captured `accountId = auth.session.accountId` before entering `synchronized(auth.sessionWriteLock)` and checked `if (!auth.session.isStillSignedInAs(accountId)) return...` inside the lock before writing `transactionsFilter` or incrementing `transactionsGeneration` in both `loadTransactions` and `setTransactionsFilter`, mirroring `loadPaymentOptions`. Added three unit tests in `TransactionsContractTest.kt` covering signed-out calls and lock-contention across logout and account switches.

### WR-04: Server text rendered without the sanitizer, one of them as an error banner

**Files modified:** `app/src/main/java/data/PaymentRepository.kt`, `app/src/main/java/data/PrintingRepository.kt`, `app/src/main/java/data/RefundRules.kt`, `app/src/main/java/dashboard/payments/RefundRequestDialog.kt`, `app/src/main/java/dashboard/payments/RefundRequestHistory.kt`, `app/src/main/java/dashboard/payments/TransactionsScreen.kt`, `app/src/main/java/dashboard/printing/PrintPaymentSections.kt`, `app/src/test/java/com/example/stismartlib/RefundRulesTest.kt`, `app/src/test/java/com/example/stismartlib/RefundRequestContractTest.kt`, `app/src/test/java/com/example/stismartlib/PrintingPaymentContractTest.kt`
**Commit:** `5664176`
**Applied fix:** Routed `refundRequestReason` (in `toRefundOptions()` and `toPaymentRecord()`), `reviewNote` (in `toRefundRequest()`), and `deferredReason` (in `toPrintRequest()`) through `sanitizeApiMessage(...)` at the mapping layer, and added defense-in-depth `sanitizeApiMessage(...)` guards on the error banner and `FormStep` fallback in `RefundRequestDialog.kt`, `refundReasonNoteVisible` in `RefundRules.kt`, `TransactionsScreen.kt`, `RefundRequestHistory.kt`, and `PrintPaymentSections.kt`. Added unit tests in `RefundRulesTest.kt`, `RefundRequestContractTest.kt`, and `PrintingPaymentContractTest.kt` confirming unsafe HTML/SQL/stack-trace strings are stripped while normal server copy is preserved.

## Verification

Run in the main checkout (`C:\Users\Ethan\AndroidStudioProjects\STI ILMS` on `feat/web-parity-gaps`, `workflow.use_worktrees=false`, not a worktree) after each fix and after all 4 fixes:

- Command: `.\gradlew.bat :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` -> `BUILD SUCCESSFUL`
  - `testDebugUnitTest`: 733 tests, 0 failures, 0 errors, 0 skipped
  - `testReleaseUnitTest`: 733 tests, 0 failures, 0 errors, 0 skipped
- Static diff check (`9cb8def..HEAD -- app/src/main/`): 0 occurrences of `!!` added; `CancellationException` rethrown in every coroutine `catch` block; `LogoutClearsStateTest` and `ReviewFixesTest` green.

---

_Fixed: 2026-12-10T18:32:00Z_
_Fixer: Claude (gsd-code-fixer)_
_Iteration: 1_
