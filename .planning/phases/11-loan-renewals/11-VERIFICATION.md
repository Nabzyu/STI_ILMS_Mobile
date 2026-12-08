---
phase: 11-loan-renewals
verified: 2026-12-08T05:00:00Z
status: gaps_found
score: 14/17 must-haves verified
covered_files:
  - .planning/phases/11-loan-renewals/11-01-PLAN.md
  - .planning/phases/11-loan-renewals/11-01-SUMMARY.md
  - .planning/phases/11-loan-renewals/11-02-PLAN.md
  - .planning/phases/11-loan-renewals/11-02-SUMMARY.md
  - .planning/phases/11-loan-renewals/11-03-PLAN.md
  - .planning/phases/11-loan-renewals/11-03-SUMMARY.md
  - app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt
  - app/src/main/java/dashboard/history/RenewLoanDialog.kt
  - app/src/main/java/data/DashboardListsRepository.kt
  - app/src/main/java/network/LibraryApi.kt
  - app/src/main/java/network/dto/LibraryDtos.kt
  - app/src/main/java/ui/feedback/UserFacingErrors.kt
  - app/src/test/java/com/example/stismartlib/RenewalContractTest.kt
covered_digest: "v4:sha256:9b5cef25054a84f241ac48b6199cf7bde5f8e13f620eb7efa516f4bc94a62f42"
behavior_unverified: 2
behavior_unverified_items:
  - truth: "Approved decision closes the dialog and shows the Success banner (RNW-05 UI half)"
    test: "On a device, approve one renewal and watch the dialog and Borrowing history"
    expected: "Dialog closes, banner reads '{title} was renewed until {Manila date and time}.', row shows the new due date and the updated 'Renewed X of Y'"
    why_human: "onRenewed -> renewTargetId = null / renewNotice is Compose wiring no unit test drives; only confirmRenewal's state and the notice text are pinned"
  - truth: "While the POST is in flight Confirm and Cancel are disabled and dismiss is ignored (RNW-04 concurrency, backstop)"
    test: "Tap Confirm, then immediately tap Cancel, Confirm and the back gesture"
    expected: "All ignored until the reply arrives; no second request"
    why_human: "Only source-level (state.busy) checks exist; no device or UI test exercised it"
gaps:
  - truth: "After a configuration change while the dialog is open or its POST is in flight, the dialog comes back for the same loan with the same requestKey, so a re-tap replays the stored decision (RNW-04)"
    status: partial
    reason: "Key is saved with rememberSaveable and the loan id is saved, but the replay path is unreachable when the first POST was approved server-side and used the last renewal: the fresh preflight returns canRequestRenewal=false, Confirm stays off, reloadAfterWrite never ran, and the row keeps the old due date and a Renew button. (11-REVIEW WR-02, open)"
    artifacts:
      - path: "app/src/main/java/dashboard/history/RenewLoanDialog.kt"
        issue: "state is plain remember; scope is cancelled on rotation; no 'submit started' flag survives; no reload from a scope that outlives the dialog"
    missing:
      - "Saved 'submit started' flag; on close with the flag set, run reloadAfterWrite for history, My Books, notifications from a longer-lived scope, and show a 'renewal may already be recorded' notice instead of 'Renewal blocked'"
  - truth: "The request key is kept for the dialog's lifetime and dropped only on close (RNW-04)"
    status: partial
    reason: "The dialog is composed only while records.firstOrNull { it.id == renewTargetId } is non-null. loadBorrowingHistory does clear() then addAll() on an IO thread. A recomposition between the two calls removes the dialog mid-submit: the scope is cancelled (success notice lost), the saved key is disposed, and the dialog returns with a new UUID when the list refills. (11-REVIEW WR-01, open; narrow race, real by code reading)"
    artifacts:
      - path: "app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt"
        issue: "lines 82-84 gate the dialog on a live list lookup"
    missing:
      - "Save id and title together and gate the dialog on that, or wrap clear/addAll in Snapshot.withMutableSnapshot"
deferred: []
advisory: []
---

# Phase 11: Loan Renewals Verification Report

**Phase Goal:** Students and faculty can renew an active loan from Borrowing history, matching the web portal, using the live server endpoints only.
**Verified:** 2026-12-08
**Status:** gaps_found
**Re-verification:** No, initial verification

Judged on committed HEAD (bd6ba80). Ethan's uncommitted edits were ignored.

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | History item decodes `renewalCount`, `maxRenewals`, `canRequestRenewal`; Borrowed + flag shows Renew (RNW-01/02) | VERIFIED | `BorrowingItemDto` (LibraryDtos.kt) carries the three fields; mapped at DashboardListsRepository.kt:194-196; `canRenew` in LibraryModels.kt:77; button gated `if (record.canRenew)` in BorrowingHistoryScreen.kt; test `historyRowParsesRenewalFieldsAndOffersRenew` |
| 2 | Missing fields decode to null counts and false flag, no Renew (RNW-01) | VERIFIED | DTO defaults null; mapper `== true`; test `historyRowWithoutRenewalFieldsOffersNoRenew` |
| 3 | Renew only when BORROWED and server flag; never Overdue/Returned/Pending/Cancelled (RNW-02) | VERIFIED | `canRenew` expression; test `rowRulesRenewOnlyForBorrowedAndServerAllowed`. Note IN-01: the KDoc says "server flag only" but the BORROWED gate is also applied |
| 4 | Renew opens dialog; GET preflight; shows current, proposed, renewals used; Confirm only when server flag true and idle (RNW-03) | VERIFIED | `@GET("api/v1/borrowing/{transactionId}/renewals/preflight")` LibraryApi.kt:186; `loadRenewalPreflight`; `RenewDialogState.canConfirm`; tests `preflightConfirmOnlyWhenEligibleAndIdle`, `preflightBlockersKeepServerOrder`, `preflightNotEligibleWithoutBlockersShowsFallback` |
| 5 | POST body is `{requestKey}` only, key made once per dialog (RNW-04) | VERIFIED | `RenewalRequestDto(val requestKey: String)`; `rememberSaveable(target.id) { UUID.randomUUID().toString() }`; tests `requestKeyIsSentAloneAndReusedOnRetry`, `requestKeyUuidMatchesServerRule` |
| 6 | Same key survives rotation; re-tap replays decision (RNW-04, backstop) | FAILED (partial) | See gap 1. Key saved, but the replay path dead-ends when the approval used the last renewal |
| 7 | Approved: closes dialog, Success banner, reloads history, My Books, notifications via `reloadAfterWrite` (RNW-05) | PRESENT_BEHAVIOR_UNVERIFIED | Repository half verified: `submitRenewal` runs three `reloadAfterWrite` calls only when `decision.approved` (DashboardListsRepository.kt:372-385); test `approvedRenewalPostsKeyAndReloadsInOrder`. Dialog close and banner (`onRenewed`) are unexercised Compose wiring; live proof not done |
| 8 | Failed reload after Approved still returns the decision (RNW-05) | VERIFIED | `reloadAfterWrite` swallows non-cancellation errors; test `approvedFailedReloadStillReturnsTheDecision` |
| 9 | Same loan + key gives byte-identical bodies; replayed Approved is approved (RNW-04) | VERIFIED | Tests `requestKeyIsSentAloneAndReusedOnRetry`, `requestKeyReplayedApprovalIsStillApproved` |
| 10 | Bad loan id throws before any request; key matches `^[A-Za-z0-9_-]{1,64}$` | VERIFIED | `toIntOrNull() ?: throw ApiException`; tests `requestKeyBadIdSendsNothing`, `requestKeyUuidMatchesServerRule` |
| 11 | Request order: preflight, POST, then reloads; none before Approved | VERIFIED | Code order above; test `approvedRenewalPostsKeyAndReloadsInOrder`, `rejectedReturnsDecisionWithoutReload` |
| 12 | Confirm and Cancel disabled and dismiss ignored while POST is in flight (backstop) | PRESENT_BEHAVIOR_UNVERIFIED | `onDismissRequest = { if (!state.busy) onClose() }`, `enabled = state.canConfirm`, `enabled = !state.busy` present; no behavioral test or device run |
| 13 | Late reload after sign-out writes nothing; decision still returned (RNW-08) | VERIFIED | Reloads go through `auth.tracked`; test `approvedLateReloadAfterSignOutWritesNothing` |
| 14 | `LogoutClearsStateTest` and facade tests stay green; no Compose state added to repositories | VERIFIED | Ran `RenewalContractTest` (27), `UserFacingErrorsTest` (7), `LogoutClearsStateTest` (7): 0 failures. Renewal repo methods are stateless |
| 15 | Rejected (HTTP 200) shows `decisionSummary` and blockers, Confirm off, no success, no reload (RNW-06) | VERIFIED | `confirmRenewal` sets `refusal`; `renewalBlockedLines`; tests `rejectedDisablesConfirmAndShowsNoSuccess`, `rejectedUnknownStatusIsNotApproved` |
| 16 | `RENEWAL_RATE_LIMITED`, `LIBRARY_CLOSED_VIEW_ONLY`, key conflict, offline, other failures show copy and leave dialog usable (RNW-07) | VERIFIED (see WR-03 caveat) | Tests `errorsRateLimitKeepsServerCopy`, `errorsLibraryClosedKeepsSessionAndCopy`, `errorsKeyConflictMapsToCloseAndRetryCopy`, `errorsServerFailureStaysRetryable`, `errorsOfflineShowsOfflineCopy`. Rate-limit and closed copy are the server's own text through `sanitizeApiMessage`, not fixed app copy |
| 17 | History row shows "Renewed X of Y" when both counts are present (RNW-02) | VERIFIED | `renewedRowLabel` + row subtitle; test `rowRulesRenewedLabelNeedsBothCounts` |

**Score:** 14/17 verified. Row 6 is a partial failure (gap 1), rows 7 and 12 are present but behavior-unverified (2 items). The roadmap contract's 5 bullets are all covered by rows 1-5, 7, 8, 15, 16.

### Required Artifacts

| Artifact | Status | Details |
|----------|--------|---------|
| `dashboard/history/RenewLoanDialog.kt` | VERIFIED (wired, see gaps) | Contains `rememberSaveable(target.id) { UUID.randomUUID().toString() }`; hosted from BorrowingHistoryScreen.kt |
| `network/LibraryApi.kt` | VERIFIED | `renewalPreflight`, `requestRenewal` at lines 186-195 |
| `data/DashboardListsRepository.kt` | VERIFIED | `preflightRenewal`, `submitRenewal`, mappers; facade at LibraryRepository.kt:305-308 |
| `RenewalContractTest.kt` | VERIFIED | 547 lines, 27 tests, passing |
| `ScreenPreviews.kt` / `PreviewScaffold.kt` renewal previews | VERIFIED | Seeded `canRequestRenewal = true`, dialog previews present |

### Key Links

| From | To | Status |
|------|----|--------|
| BorrowingHistoryScreen -> `RenewLoanDialog(` | WIRED |
| RenewLoanDialog -> `repository.submitRenewal(` / `preflightRenewal(` | WIRED |
| DashboardListsRepository -> `reloadAfterWrite { loadMyBooks() }` | WIRED |
| ScreenPreviews -> `RenewLoanDialogContent(` | WIRED |

### Data-Flow Trace (Level 4)

Dialog values come from `ApiClient.api.renewalPreflight` / `requestRenewal` through DTO mappers; no static fallbacks. History row counts come from `BorrowingItemDto`. FLOWING.

### Dashboard reload claim

The phase goal says "history and dashboard reload". `DashboardSummary` holds only occupancy and the announcement; the dashboard return reminder reads `repository.borrowingHistory` (DashboardOverviewScreen.kt:92), so reloading history refreshes it. No separate `loadDashboardSummary` is needed. REQUIREMENTS.md RNW-05 itself says history and My Books. Accepted.

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Renewal contract, error copy, logout isolation | `./gradlew :app:testDebugUnitTest --tests '*RenewalContractTest' --tests '*UserFacingErrorsTest' --tests '*LogoutClearsStateTest' --offline` | 27 + 7 + 7 tests, 0 failures | PASS |
| Full suite 411 tests debug and release | not re-run (orchestrator's claim) | taken from orchestrator | NOT RE-VERIFIED |

### Probe Execution

None declared. Step 7c skipped.

### Requirements Coverage

| Requirement | Plan | Status | Evidence |
|-------------|------|--------|----------|
| RNW-01 | 11-01 | SATISFIED | Rows 1-2 |
| RNW-02 | 11-01, 11-03 | SATISFIED | Rows 3, 17 |
| RNW-03 | 11-01 | SATISFIED | Row 4 |
| RNW-04 | 11-01 | PARTIAL | Key and body verified (rows 5, 9, 10); rotation and key lifetime in gaps 1 and 2 (REQUIREMENTS.md marks it Complete; that is optimistic) |
| RNW-05 | 11-01, 11-03 | NOT SATISFIED | REQUIREMENTS.md correctly says Pending. Repository half proven; UI half and live production proof not done (checkpoint closed `approved-no-write`) |
| RNW-06 | 11-02 | SATISFIED | Row 15 |
| RNW-07 | 11-02 | SATISFIED | Row 16 |
| RNW-08 | 11-01, 11-02 | SATISFIED | Rows 13, 14 |

All 8 IDs appear in plan frontmatter and in REQUIREMENTS.md; no orphans.

### Prohibitions

| Prohibition | Tier | Result |
|-------------|------|--------|
| No account data or request key after sign-out or account switch | judgment | LLM judgment, NON-AUTHORITATIVE: key lives in dialog saved state only; repo methods stateless; reloads tracked. `unverified-prohibition - human review recommended` |
| No app-side eligibility rules (fines, reservations, due dates) | judgment | LLM judgment, NON-AUTHORITATIVE: `canConfirm` uses server flag only; Renew additionally gated on BORROWED (IN-01). `unverified-prohibition - human review recommended` |
| No production write from automation (11-03) | judgment | Consistent with the record: no live renewal ran. `unverified-prohibition - human review recommended` |

### Anti-Patterns Found

| File | Pattern | Severity |
|------|---------|----------|
| RenewLoanDialog.kt:65-72 | `RENEWAL_CONCURRENT_UPDATE` treated as final; other renewal codes show unmapped server text (WR-03) | WARNING |
| LibraryModels.kt:76 | KDoc contradicts code (IN-01) | INFO |
| BorrowingHistoryScreen.kt | Stale `renewNotice`, "Renewed 0 of N" on non-active rows, no history reload after Rejected (IN-02) | INFO |
| deferred-items.md | Dark-theme dialog TextButton contrast, theme-wide, deferred with reason | INFO |

No TBD/FIXME/XXX markers found in the phase files. No new `!!`.

### Human Verification Required

1. **Live renewal on production (RNW-05, research A1 to A3).** Ethan performs one approved renewal. Expected: Success banner with Manila date and time, new due date on history, My Books and the dashboard reminder. Also confirm the live rate-limit status (429 expected), ISO instant format, and `LIBRARY_CLOSED_VIEW_ONLY` copy outside library hours. Why human: no live renewal ran.
2. **Rotation with dialog open and mid-POST**, and **double-tap / back during POST** (see behavior_unverified_items).
3. **Judgment-tier prohibitions** above.

### Gaps Summary

The renewal path is built and wired: DTOs, endpoints, stateless repository calls, key-once-per-dialog, Rejected handling, error copy, row label, Renew gating. The 27 renewal tests pass and the contract is well pinned at the repository level.

The goal is not yet fully achieved for two reasons.

1. Two open review warnings break the phase's own request-key guarantees and are real by reading the code. WR-01 (dialog gated on a live list lookup, so a list reload can drop the dialog and its key mid-submit) and WR-02 (rotation mid-submit can hide an approved renewal behind "Renewal blocked" with a stale list). WR-03 is a lesser warning (a transient conflict treated as final, unmapped server text) and does not block. All five review findings are still `open`; none was fixed or deferred.
2. RNW-05 has no live proof. Ethan chose `approved-no-write`, so the Approved UI path and the on-device reloads are unobserved, and REQUIREMENTS.md rightly keeps RNW-05 Pending.

Suggested next step: run `/gsd-plan-phase 11 --gaps` for WR-01 and WR-02 (small, local fixes), triage WR-03, IN-01 and IN-02, then do the live check. If Ethan judges WR-01 and WR-02 acceptable for a first release, record them as `deferred` in `11-REVIEW-DISPOSITION.md` with a reason and the phase drops to `human_needed`.

---

_Verified: 2026-12-08_
_Verifier: Claude (gsd-verifier)_
