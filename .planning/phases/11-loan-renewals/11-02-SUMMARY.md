---
phase: 11-loan-renewals
plan: 02
subsystem: borrowing
tags: [kotlin, compose, renewals, error-handling]

requires:
  - phase: 11-loan-renewals
    provides: RenewLoanDialog, confirmRenewal, loadRenewalPreflight, RenewalContractTest (plan 11-01)
provides:
  - renewalBlockedLines and the "Renewal blocked" section (preflight blockers and Rejected decisions)
  - RenewDialogState.stopped and the final-code set that turns Confirm off
  - RENEWAL_REQUEST_KEY_CONFLICT user copy
  - 13 more tests (RenewalContractTest 26, UserFacingErrorsTest 7)
affects: [11-03 live check]

actuals:
  tokens: 8000    # approximate: chars/4 over the diff, not measured with a tool
  tasks: 2
  commits: 2
plan_head_before: a6a5fb7371694b2570d45d379d28a3e4dbd37fd5
plan_head_after: 97c8a72ebde728ba51ca340d5dea0b8b4c70297d

key-files:
  created: []
  modified:
    - app/src/main/java/dashboard/history/RenewLoanDialog.kt
    - app/src/main/java/ui/feedback/UserFacingErrors.kt
    - app/src/test/java/com/example/stismartlib/RenewalContractTest.kt
    - app/src/test/java/com/example/stismartlib/UserFacingErrorsTest.kt

key-decisions:
  - "A refusal shows the server's reasons in server order with repeats dropped (distinct), under one 'Renewal blocked' heading"
  - "Retryable (same key, Confirm usable): rate limit 429, library closed 403, offline, 5xx, unknown codes. Final (Confirm off): key conflict, concurrent update, inconsistent state, loan not found, validation failed, profile not linked"
  - "Only RENEWAL_REQUEST_KEY_CONFLICT needed new copy; the other server messages are already user-safe"

requirements-completed: [RNW-03, RNW-06, RNW-07, RNW-08]

coverage:
  - id: D1
    description: "Preflight blockers and Rejected decisions show server reasons, Confirm off, no success, no reload; non-Approved statuses are refusals"
    requirement: "RNW-03, RNW-06"
    verification:
      - kind: unit
        ref: "RenewalContractTest#rejectedReturnsDecisionWithoutReload, rejectedDisablesConfirmAndShowsNoSuccess, rejectedUnknownStatusIsNotApproved, preflightBlockersKeepServerOrder, preflightNotEligibleWithoutBlockersShowsFallback, preflightEligibleShowsNoBlockedLines"
        status: pass
    human_judgment: false
  - id: D2
    description: "Failures show user copy; retryable keep Confirm and the same key, final codes stop Confirm, 403 closed library keeps the session"
    requirement: "RNW-07, RNW-08"
    verification:
      - kind: unit
        ref: "RenewalContractTest#errorsRateLimitKeepsServerCopy, errorsLibraryClosedKeepsSessionAndCopy, errorsKeyConflictMapsToCloseAndRetryCopy, errorsFinalCodesStopConfirm, errorsServerFailureStaysRetryable, errorsOfflineShowsOfflineCopy, errorsPreflightFailureLeavesConfirmDisabled; UserFacingErrorsTest#renewalKeyConflict, renewalRateLimitedKeepsServerCopy, libraryClosedKeepsServerCopy"
        status: pass
    human_judgment: false
  - id: D3
    description: "The Renewal blocked heading and banner look right in the real dialog (light and dark)"
    verification: []
    human_judgment: true
    rationale: "Compose rendering is not covered by unit tests; checked live at the 11-03 checkpoint"

duration: 15min
completed: 2026-11-29
status: complete
---

# Phase 11 Plan 02: Renewal Refusals and Failures Summary

**A blocked or Rejected renewal now shows the server's reasons under "Renewal blocked" with Confirm off, and failures show readable copy: retryable ones keep the same request key, final ones (key conflict, concurrent update, missing loan and similar) stop Confirm.**

## Accomplishments

- `renewalBlockedLines(state)` returns the server's reasons in order (decisionSummary plus blockers for a refusal, blockers for an ineligible preflight, a fixed fallback line when there are none), repeats dropped.
- `RenewDialogState.stopped` is set by confirmRenewal when the ApiException code is one of six final renewal codes; `canConfirm` includes `!stopped`.
- One new branch in `userFacingMessage` for `RENEWAL_REQUEST_KEY_CONFLICT`. No branch added for rate limit, library closed, concurrent update, inconsistent state or loan not found: their server messages pass through unchanged.
- Tests: RenewalContractTest 13 to 26, UserFacingErrorsTest 4 to 7. Full suite 410 tests debug and 410 release, 0 failures (was 394). No production call.

## Task Commits

1. Task 1: `73b1174` feat(11-02): show renewal blockers and refusals
2. Task 2: `97c8a72` feat(11-02): user copy for renewal failures

## Research claim check

`errorsLibraryClosedKeepsSessionAndCopy` passed first time: a 403 `LIBRARY_CLOSED_VIEW_ONLY` does not end the session (`isAuthenticated` stays true, the token stays), so no ApiClient change was needed.

## Mutation checks (Task 2 files, reverted after each)

| Mutation | Test that went red |
|----------|--------------------|
| `.distinct()` removed from `renewalBlockedLines` | `rejectedDisablesConfirmAndShowsNoSuccess` |
| `stopped` never set in confirmRenewal | `errorsKeyConflictMapsToCloseAndRetryCopy`, `errorsFinalCodesStopConfirm` |
| `RENEWAL_REQUEST_KEY_CONFLICT` copy branch renamed | `UserFacingErrorsTest#renewalKeyConflict`, `errorsKeyConflictMapsToCloseAndRetryCopy` |

## Deviations from Plan

None - plan executed exactly as written. One note: the failing-first step was a compile failure (Task 1 helper missing, Task 2 `stopped` missing) rather than assertion failures, which is the same red signal.

## Known Stubs

None.

## Threat Flags

None. T-11-07 to T-11-11 are covered by the tests above; T-11-09 by `errorsLibraryClosedKeepsSessionAndCopy`.

## Issues Encountered

- My first Python edit rewrote the two files with CRLF line endings (HEAD is LF) and the joinToString newline escape broke the build; I converted both back to LF and fixed the escape before committing, so the commits carry LF content only.

## Next Phase Readiness

Ready for 11-03 (live check). Not yet verified by a person: how the "Renewal blocked" section and the stopped dialog look on a device, and the real 429 status (research A1).

## Self-Check: PASSED

- Files exist: 11-02-SUMMARY.md and the four modified source files.
- Commits `73b1174` and `97c8a72` are ancestors of HEAD.
- Acceptance greps and result XML counts (RenewalContractTest 26, UserFacingErrorsTest 7, failures 0) checked.
