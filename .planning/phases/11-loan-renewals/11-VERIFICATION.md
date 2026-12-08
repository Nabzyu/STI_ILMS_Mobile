---
phase: 11-loan-renewals
verified: 2026-12-08T12:26:00Z
status: human_needed
score: 15/18 must-haves verified
covered_files:
  - .planning/phases/11-loan-renewals/11-01-PLAN.md
  - .planning/phases/11-loan-renewals/11-01-SUMMARY.md
  - .planning/phases/11-loan-renewals/11-02-PLAN.md
  - .planning/phases/11-loan-renewals/11-02-SUMMARY.md
  - .planning/phases/11-loan-renewals/11-03-PLAN.md
  - .planning/phases/11-loan-renewals/11-03-SUMMARY.md
  - .planning/phases/11-loan-renewals/11-04-PLAN.md
  - .planning/phases/11-loan-renewals/11-04-SUMMARY.md
  - app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt
  - app/src/main/java/dashboard/history/RenewLoanDialog.kt
  - app/src/main/java/data/DashboardListsRepository.kt
  - app/src/main/java/data/LibraryRepository.kt
  - app/src/main/java/network/LibraryApi.kt
  - app/src/main/java/network/dto/LibraryDtos.kt
  - app/src/main/java/ui/feedback/UserFacingErrors.kt
  - app/src/main/java/ui/preview/ScreenPreviews.kt
  - app/src/test/java/com/example/stismartlib/RenewalContractTest.kt
covered_digest: "v4:sha256:9cc0961485443e6b4e708e6f4c07e77827805f65b5d5c8f30492cc70ce8dfc13"
behavior_unverified: 3
re_verification:
  previous_status: gaps_found
  previous_score: 14/17
  gaps_closed:
    - "After a configuration change while the dialog is open or its POST is in flight, the dialog comes back for the same loan with the same requestKey (WR-02)"
    - "The request key is kept for the dialog's lifetime and dropped only on close (WR-01)"
  gaps_remaining: []
  regressions: []
behavior_unverified_items:
  - truth: "Rotation or process death mid-POST: the rebuilt dialog shows the sent-earlier notice (not 'Renewal blocked') and closing it reloads the lists (RNW-04, WR-02)"
    test: "Ethan approves one real renewal, rotates the phone straight after tapping Confirm, then closes the dialog"
    expected: "Exactly one renewal (N+1, never N+2): either the notice then the new due date after Cancel, or the Success banner if the reply arrived first"
    why_human: "The decision logic (reloadAfterClose, sent-earlier notice, key reuse, reload) is unit-tested, but the saved requestSent marker, the seeded RenewDialogState(sentEarlier = requestSent) and the screen-scope reload are Compose wiring no test drives; WR-01 and WR-02 rest on tests, mutations M1-M5 and source gates only"
  - truth: "Approved decision closes the dialog and shows the Success banner (RNW-05 UI half)"
    test: "On a device, approve one renewal and watch the dialog and Borrowing history"
    expected: "Dialog closes, banner reads '{title} was renewed until {Manila date and time}.', row shows the new due date and updated 'Renewed X of Y'"
    why_human: "onRenewed -> renewTargetId = null / renewNotice is Compose wiring; only confirmRenewal's state and the notice text are unit-pinned"
  - truth: "While the POST is in flight Confirm and Cancel are disabled and dismiss is ignored (RNW-04 concurrency)"
    test: "Tap Confirm, then immediately tap Cancel, Confirm and the back gesture"
    expected: "All ignored until the reply arrives; no second request"
    why_human: "Only source-level guards (state.busy) exist; no device or UI test exercised it"
deferred: []
advisory: []
human_verification:
  - test: "One real renewal on production, performed by Ethan, with a rotation straight after Confirm (RNW-05, 11-04 D7)"
    expected: "Success banner (or sent-earlier notice then new due date) with Manila date and time; history, My Books and the dashboard reminder show N+1 renewals, never N+2"
    why_human: "Ethan closed the checkpoint as approved-no-write on 2026-12-08; no live renewal ran and automation must never write to production"
  - test: "Live checks A1 to A3 from 11-RESEARCH.md"
    expected: "Rate-limit status is 429 with RENEWAL_RATE_LIMITED copy; ISO instant renders in Manila time; LIBRARY_CLOSED_VIEW_ONLY copy outside library hours"
    why_human: "Server behavior only observable against production"
  - test: "Double-tap and back during the POST"
    expected: "Ignored until the reply arrives; no second request"
    why_human: "Source-guarded only"
  - test: "Judgment-tier prohibitions (see Prohibitions)"
    expected: "Ethan confirms no account data or request key outlives the screen and no app-side eligibility rules exist"
    why_human: "unverified-prohibition - human review recommended"
---

# Phase 11: Loan Renewals Verification Report

**Phase Goal:** Students and faculty can renew an active loan from Borrowing history, matching the web portal, using the live server endpoints only (preflight GET, renewal POST with a reused requestKey, Rejected and error messages, "Renewed X of Y", Renew only when the server allows, reloadAfterWrite after Approved).
**Verified:** 2026-12-08
**Status:** human_needed
**Re-verification:** Yes, after gap-closure plan 11-04 (WR-01, WR-02)

Judged on committed HEAD a311802. The phase's implementation files and RenewalContractTest.kt are byte-identical to HEAD; Ethan's uncommitted edits are elsewhere (LibraryModels.kt differs by one coverColor line, outside renewal logic).

## Previously failed items

| Previous gap | Now | Evidence |
|--------------|-----|----------|
| Row 6 / WR-02: rotation mid-POST hides an approved renewal behind "Renewal blocked" with a stale list | Closed in code and unit tests; rotation itself not exercised live | RenewLoanDialog.kt:150 `requestSent` is `rememberSaveable(transactionId)`; :162 `requestSent = true` is the first statement of Confirm, before `busy = true` (:163) and the POST (:165); :151 seeds `RenewDialogState(sentEarlier = requestSent)`; :107 `renewalBlockedLines` returns empty when `sentEarlier`; :115 `renewalSentEarlierNotice`; :171 close passes `reloadAfterClose(requestSent, state)`; BorrowingHistoryScreen.kt:217 `if (reload) scope.launch { repository.reloadAfterRenewal() }` where `scope` is the screen's `rememberCoroutineScope()` (:68), so the reload outlives the dialog. Tests `lostReplyThenCloseShowsTheRenewedLoan`, `sentEarlierShowsNoticeInsteadOfBlocked`, `closeReloadsOnlyWhenTheOutcomeIsUnknown`, `reloadAfterRenewalSwallowsReloadFailures` |
| Row 18 / WR-01: dialog gated on a live `records` lookup, so a list reload disposes it mid-submit | Closed | BorrowingHistoryScreen.kt:84-85 saved `renewTargetId` and `renewTitle`; :210-224 host block `renewTargetId?.let { id -> RenewLoanDialog(...) }` reads no list. The Renew click saves title then id (:370-371). The key is now `rememberSaveable(transactionId)`, so a clear/addAll in `loadBorrowingHistory` cannot dispose the dialog or mint a second key |

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | History item decodes `renewalCount`, `maxRenewals`, `canRequestRenewal`; Borrowed + flag shows Renew (RNW-01/02) | VERIFIED | Regression check: DTO and mapper unchanged since previous pass; `historyRowParsesRenewalFieldsAndOffersRenew` passes |
| 2 | Missing fields decode to null counts and false flag, no Renew (RNW-01) | VERIFIED | `historyRowWithoutRenewalFieldsOffersNoRenew` passes |
| 3 | Renew only when BORROWED and server flag (RNW-02) | VERIFIED | `rowRulesRenewOnlyForBorrowedAndServerAllowed` passes |
| 4 | Renew opens dialog; GET preflight; Confirm only when server flag true and idle (RNW-03) | VERIFIED | `canConfirm` unchanged; preflight tests pass |
| 5 | POST body is `{requestKey}` only, key made once per dialog (RNW-04) | VERIFIED | `rememberSaveable(transactionId) { UUID.randomUUID().toString() }` (RenewLoanDialog.kt:148); `requestKeyIsSentAloneAndReusedOnRetry`, `requestKeyUuidMatchesServerRule` |
| 6 | Same key survives rotation; a rebuilt dialog knows its key may have been sent; re-tap or close recovers the outcome (RNW-04) | PRESENT_BEHAVIOR_UNVERIFIED | Logic proven (see Previously failed items), Compose rotation wiring not driven by any test or device run |
| 7 | Approved: closes dialog, Success banner, reloads history, My Books, notifications via `reloadAfterWrite` (RNW-05) | PRESENT_BEHAVIOR_UNVERIFIED | Repository half verified: `submitRenewal` -> `reloadAfterRenewal()` only when `decision.approved` (DashboardListsRepository.kt:377), three `reloadAfterWrite` calls in order (:382-387), test `approvedRenewalPostsKeyAndReloadsInOrder`. Dialog close and banner (`onRenewed`) unexercised; live proof not done |
| 8 | Failed reload after Approved still returns the decision (RNW-05) | VERIFIED | `approvedFailedReloadStillReturnsTheDecision`, `reloadAfterRenewalSwallowsReloadFailures` |
| 9 | Same loan + key gives byte-identical bodies; replayed Approved is approved (RNW-04) | VERIFIED | `requestKeyIsSentAloneAndReusedOnRetry`, `requestKeyReplayedApprovalIsStillApproved` |
| 10 | Bad loan id throws before any request; key matches server rule | VERIFIED | `requestKeyBadIdSendsNothing`, `requestKeyUuidMatchesServerRule` |
| 11 | Order: preflight, POST, then reloads; none before Approved | VERIFIED | Code order above; `rejectedReturnsDecisionWithoutReload` |
| 12 | Confirm and Cancel disabled and dismiss ignored while POST in flight | PRESENT_BEHAVIOR_UNVERIFIED | `onDismissRequest = { if (!state.busy) onClose() }` (:183), `enabled = state.canConfirm` (:220), `enabled = !state.busy` (:225); no behavioral test |
| 13 | Late reload after sign-out writes nothing; decision still returned (RNW-08) | VERIFIED | Reloads via `auth.tracked` loaders; `approvedLateReloadAfterSignOutWritesNothing` |
| 14 | `LogoutClearsStateTest` and facade tests stay green; no Compose state added to repositories (RNW-08) | VERIFIED | Full suite re-run: 415 debug, 415 release, 0 failures (see Spot-Checks). `reloadAfterRenewal` is a stateless suspend fun |
| 15 | Rejected (HTTP 200) shows `decisionSummary` and blockers, Confirm off, no success, no reload (RNW-06) | VERIFIED | `rejectedDisablesConfirmAndShowsNoSuccess`; `reloadAfterClose` is false after a refusal (`closeReloadsOnlyWhenTheOutcomeIsUnknown`) |
| 16 | `RENEWAL_RATE_LIMITED`, `LIBRARY_CLOSED_VIEW_ONLY`, key conflict, offline, other failures show copy and leave dialog usable (RNW-07) | VERIFIED | `errors*` tests pass. Rate-limit and closed copy are the server's own text through `sanitizeApiMessage` |
| 17 | History row shows "Renewed X of Y" when both counts present (RNW-02) | VERIFIED | `rowRulesRenewedLabelNeedsBothCounts` |
| 18 | Dialog and its request key do not depend on the history list (RNW-04, WR-01) | VERIFIED | Host block reads only saved id and title (BorrowingHistoryScreen.kt:210-224); code reading, deterministic. The plan's mutation M5 (list lookup in host block) turned its source gate red per 11-04-SUMMARY |

**Score:** 15/18 truths verified; 3 present but behavior-unverified (rows 6, 7, 12). No FAILED truths. The roadmap contract's five goal bullets are covered by rows 1-5, 7, 8, 15, 16.

### Required Artifacts

| Artifact | Status | Details |
|----------|--------|---------|
| `dashboard/history/RenewLoanDialog.kt` | VERIFIED | Contains `rememberSaveable(transactionId) { UUID.randomUUID().toString() }`, `sentEarlier`, `renewalSentEarlierNotice`, `reloadAfterClose` |
| `dashboard/history/BorrowingHistoryScreen.kt` | VERIFIED | Contains `var renewTitle by rememberSaveable` (:85); host block wired to `RenewLoanDialog(` |
| `data/DashboardListsRepository.kt` | VERIFIED | `suspend fun reloadAfterRenewal` (:382), shared with `submitRenewal` |
| `data/LibraryRepository.kt` | VERIFIED | Facade `suspend fun reloadAfterRenewal() = lists.reloadAfterRenewal()` (:310) |
| `RenewalContractTest.kt` | VERIFIED | 31 tests, 0 failures; the four 11-04 tests present (lines 554, 605, 627, 639) |
| `network/LibraryApi.kt`, `network/dto/LibraryDtos.kt`, `ui/feedback/UserFacingErrors.kt`, `ScreenPreviews.kt` | VERIFIED (regression) | Unchanged contract; renewal previews present |

### Key Links

| From | To | Status |
|------|----|--------|
| BorrowingHistoryScreen -> `RenewLoanDialog(` | WIRED |
| BorrowingHistoryScreen `onClose(reload)` -> `repository.reloadAfterRenewal()` (line 217) | WIRED |
| LibraryRepository.reloadAfterRenewal -> `lists.reloadAfterRenewal()` | WIRED |
| submitRenewal -> reloadAfterRenewal (approved only) -> three `reloadAfterWrite` | WIRED |
| RenewLoanDialog Confirm -> `repository.submitRenewal(transactionId, requestKey)` | WIRED |

### Data-Flow Trace (Level 4)

Dialog values come from `ApiClient.api.renewalPreflight` / `requestRenewal` through DTO mappers; row counts from `BorrowingItemDto`; sentEarlier from a saved marker set by a real Confirm. No static fallbacks. FLOWING.

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Full suites, including RenewalContractTest (31), LogoutClearsStateTest, LibraryRepositoryFacadeTest | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --offline` | Tasks UP-TO-DATE on unchanged inputs; result XML: debug 415 tests, 0 failures, 0 errors; release 415 tests, 0 failures, 0 errors | PASS |

### Probe Execution

None declared. Skipped.

### Requirements Coverage

| Requirement | Source Plan | Status | Evidence |
|-------------|-------------|--------|----------|
| RNW-01 | 11-01 | SATISFIED | Rows 1-2 |
| RNW-02 | 11-01, 11-03 | SATISFIED | Rows 3, 17 |
| RNW-03 | 11-01 | SATISFIED | Row 4 |
| RNW-04 | 11-01, 11-04 | SATISFIED in code (rotation recovery is human-unverified, row 6) | Rows 5, 9, 10, 18; REQUIREMENTS.md already marks it Complete |
| RNW-05 | 11-01, 11-03, 11-04 | NOT SATISFIED pending live proof | Repository half and close-path reload proven by tests; Approved UI path and production renewal not observed. REQUIREMENTS.md correctly keeps it Pending |
| RNW-06 | 11-02 | SATISFIED | Row 15 |
| RNW-07 | 11-02 | SATISFIED | Row 16 |
| RNW-08 | 11-01, 11-02, 11-04 | SATISFIED | Rows 13, 14 |

All eight RNW IDs appear in plan frontmatter and in REQUIREMENTS.md; no orphans.

Bookkeeping: REQUIREMENTS.md traceability still shows "Gaps Found" for RNW-01, 02, 03, 06, 07, 08 and unchecked boxes for them. That text is stale after this pass (the code satisfies them); RNW-05 should stay Pending. This verifier did not edit REQUIREMENTS.md.

### Prohibitions

| Prohibition | Tier | Result |
|-------------|------|--------|
| No production write from automation, no typed credentials (11-04) | judgment | NON-AUTHORITATIVE LLM judgment: consistent with the record, since Task 3 closed `approved-no-write` and this verification made no sign-in, write or emulator run. `unverified-prohibition - human review recommended` |
| Key, request-sent marker and title only in the open screen's saved state; no reload for another account (11-04) | judgment | NON-AUTHORITATIVE LLM judgment: all three live in `rememberSaveable` in the dialog and screen; `reloadAfterRenewal` has no fields and goes through tracked loaders. `unverified-prohibition - human review recommended` |
| No app-side eligibility rules (11-01) | judgment | NON-AUTHORITATIVE LLM judgment: `canConfirm` reads the server flag; Renew is additionally gated on BORROWED (IN-01, deferred). `unverified-prohibition - human review recommended` |

### Anti-Patterns Found

| File | Pattern | Severity |
|------|---------|----------|
| RenewLoanDialog.kt:66-73 | WR-03: `RENEWAL_CONCURRENT_UPDATE` treated as final; other final codes show unmapped server text. Deferred with reason in 11-REVIEW-DISPOSITION.md and deferred-items.md (research says "offer reopen"; same-key 409 replay unverified) | WARNING (deferred, not a goal blocker) |
| LibraryModels.kt:76 | IN-01 KDoc contradicts code; deferred (file carries Ethan's uncommitted hunk) | INFO |
| BorrowingHistoryScreen.kt | IN-02 stale `renewNotice`, "Renewed 0 of N" on non-active rows; deferred as cosmetic. Reload after Rejected intentionally not done (RNW-06) | INFO |
| deferred-items.md | Dark-theme dialog TextButton contrast, theme-wide, deferred | INFO |

No TBD/FIXME/XXX markers in the phase files; no new `!!`. 11-REVIEW-DISPOSITION.md: `open: 0` of 5 (WR-01, WR-02 fixed in 0b56af6; WR-03, IN-01, IN-02 deferred with reasons).

### Human Verification Required

1. **Live renewal with rotation (RNW-05, D7).** Ethan performs one real renewal on production and rotates the phone straight after Confirm. Expected: exactly N+1 renewals, the Success banner or the sent-earlier notice then the new due date; history, My Books and the dashboard reminder updated. Why human: skipped at the checkpoint (`approved-no-write`); automation must not write to production.
2. **Research A1 to A3.** Rate-limit status (429), Manila date format on a real response, `LIBRARY_CLOSED_VIEW_ONLY` copy.
3. **Dismiss-while-busy.** Tap Confirm, then Cancel, Confirm and back during the POST; all ignored.
4. **Judgment-tier prohibitions** above.

### Gaps Summary

No code gaps remain. WR-01 and WR-02 are closed in code with unit tests and source evidence, the full debug and release suites (415 each) pass, all five review findings are triaged, and no regression appeared in the previously verified rows. The phase is not `passed` because the Approved UI path, the rotation recovery and the production renewal were never observed live (Ethan skipped the live check on 2026-12-08). RNW-05 stays Pending until Ethan runs it. Optional follow-ups: refresh the stale "Gaps Found" traceability rows in REQUIREMENTS.md, and read the server's renewal service to settle WR-03.

---

_Verified: 2026-12-08_
_Verifier: Claude (gsd-verifier)_
