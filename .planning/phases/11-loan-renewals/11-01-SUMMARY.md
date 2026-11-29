---
phase: 11-loan-renewals
plan: 01
subsystem: borrowing
tags: [kotlin, compose, retrofit, renewals, idempotency]

requires:
  - phase: 04-review-fixes
    provides: reloadAfterWrite helper and auth.tracked loaders
provides:
  - Renewal DTOs, preflight and request Retrofit calls
  - Stateless preflightRenewal and submitRenewal on the repository facade
  - RenewLoanDialog and a Renew button on Borrowing history rows
  - RenewalContractTest (13 tests) pinning the request contract
affects: [11-02 refusal and error polish, 11-03 live check]

actuals:
  tokens: 9000    # approximate: chars/4 over the diff, not measured with a tool
  tasks: 2
  commits: 2      # my commits only; ef44177 (docs, not mine) landed on the branch before my first commit
plan_head_before: ef44177
plan_head_after: 22527a219c87178a28466df3275f9cd71c29b111

tech-stack:
  added: []
  patterns:
    - "One request key per dialog via rememberSaveable(target.id), reused on every Confirm"
    - "Stateless repository calls: dialog owns its error text, no Compose state added to any repository"
    - "Dialog logic as pure top-level functions (loadRenewalPreflight, confirmRenewal) so tests need no Compose"

key-files:
  created:
    - app/src/main/java/dashboard/history/RenewLoanDialog.kt
    - app/src/test/java/com/example/stismartlib/RenewalContractTest.kt
  modified:
    - app/src/main/java/network/dto/LibraryDtos.kt
    - app/src/main/java/network/LibraryApi.kt
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/data/DashboardListsRepository.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt

key-decisions:
  - "Renew follows the server's canRequestRenewal and Borrowed status only; the app never re-derives eligibility"
  - "Reloads (history, My Books, notifications) run only after an Approved decision, each through reloadAfterWrite"
  - "LibraryModels.kt staged with option A (index copy keeping Ethan's coverColor line out of the commit)"

requirements-completed: [RNW-01, RNW-02, RNW-03, RNW-04, RNW-05, RNW-08]

coverage:
  - id: D1
    description: "History rows decode renewal fields and show Renew only for Borrowed loans the server allows"
    requirement: "RNW-01, RNW-02"
    verification:
      - kind: unit
        ref: "RenewalContractTest#historyRowParsesRenewalFieldsAndOffersRenew, historyRowWithoutRenewalFieldsOffersNoRenew, rowRulesRenewOnlyForBorrowedAndServerAllowed"
        status: pass
    human_judgment: false
  - id: D2
    description: "Preflight, Confirm with one saved requestKey, Approved decision and ordered reloads"
    requirement: "RNW-03, RNW-04, RNW-05"
    verification:
      - kind: unit
        ref: "RenewalContractTest#approvedRenewalPostsKeyAndReloadsInOrder, requestKeyIsSentAloneAndReusedOnRetry, requestKeyReplayedApprovalIsStillApproved, approvedFailedReloadStillReturnsTheDecision"
        status: pass
    human_judgment: false
  - id: D3
    description: "No renewal state survives sign-out; late reloads write nothing"
    requirement: "RNW-08"
    verification:
      - kind: unit
        ref: "RenewalContractTest#approvedLateReloadAfterSignOutWritesNothing, LogoutClearsStateTest"
        status: pass
    human_judgment: false
  - id: D4
    description: "Dialog looks right, Confirm and Cancel stay disabled while the POST is in flight, key survives rotation"
    verification: []
    human_judgment: true
    rationale: "Compose rendering, rotation and in-flight dismissal are guarded by source assertions only; checked live at the 11-03 checkpoint"

duration: 7min
completed: 2026-11-29
status: complete
---

# Phase 11 Plan 01: Renew a Loan from Borrowing History Summary

**Borrowing history now offers Renew on server-approved loans: a preflight dialog, one saved requestKey per dialog, and ordered reloads of history, My Books and notifications after an Approved decision.**

## Performance

- **Duration:** about 7 min
- **Tasks:** 2 (1 tracer, 1 test task)
- **Files:** 8 touched (2 created)

## Accomplishments

- DTOs, two Retrofit calls, models (`canRenew`, `RenewalPreflight`, `RenewalDecision.approved`), stateless `preflightRenewal` and `submitRenewal`, facade delegates, `RenewLoanDialog`, and the Renew button with Success banner on `BorrowingHistoryScreen`.
- `RenewalContractTest` has 13 tests, all through the public repository API with `routedLibraryApi`; no production call.
- Full suite: 394 tests debug and 394 release, 0 failures; `:app:assembleDebug` succeeds.

## Task Commits

1. Task 1 (tracer): `12f2ccc` feat(11-01): renew an eligible loan from borrowing history
2. Task 2: `22527a2` test(11-01): pin renewal request contract edges (no defect found, so no fix commit)

## Ethan's staging choice for LibraryModels.kt

Option A. The working diff was exactly his one `coverColor` line. I staged an index copy with that line put back to the HEAD value `0xFF0B5EA2`; HEAD has 0 occurrences of `0xFF003399`, and `git diff` still shows his line unstaged in the working tree.

## Mutation checks (Task 2)

Each mutation was applied to `DashboardListsRepository.kt`, the suite run, then reverted with `git checkout`.

| Mutation | Test that went red |
|----------|--------------------|
| Key generated inside `submitRenewal` (`UUID.randomUUID()` instead of the passed key) | `requestKeyIsSentAloneAndReusedOnRetry` (and `approvedRenewalPostsKeyAndReloadsInOrder`) |
| `toIntOrNull` guard removed from `submitRenewal` (`?: 0`) | `requestKeyBadIdSendsNothing` |
| History reload called without `reloadAfterWrite` | `approvedFailedReloadStillReturnsTheDecision` |

## Deviations from Plan

None - plan executed exactly as written.

Note: `commits: 2` is my own count. The ledger range `1b6bf5e..HEAD` shows 3 because another author's docs commit `ef44177` landed before my first commit; `plan_head_before` is set to that commit.

## Known Stubs

None.

## Threat Flags

None. The two new endpoints and the saved request key are covered by T-11-01 and T-11-02 in the plan.

## Issues Encountered

- A bash heredoc carrying the extra tests failed to parse, so nothing was written; I rewrote the test file with the Write tool instead.

## Next Phase Readiness

Ready for 11-02 (refusal and error polish). Not yet verified by a person: rotation keeping the key, Confirm and Cancel disabled mid-POST, and real dates from the live server (11-03).

## Self-Check: PASSED

- Created files exist: RenewLoanDialog.kt, RenewalContractTest.kt.
- Commits `12f2ccc` and `22527a2` are ancestors of HEAD.
- Acceptance greps for Task 1 all returned the expected lines; RenewalContractTest.xml shows tests="13" failures="0".
