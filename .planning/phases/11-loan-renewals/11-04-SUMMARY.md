---
phase: 11-loan-renewals
plan: 04
subsystem: borrowing
tags: [kotlin, compose, renewals, gap-closure, rotation, request-key]

requires:
  - phase: 11-loan-renewals
    provides: RenewLoanDialog, RenewDialogState, submitRenewal, reloadAfterWrite (plans 11-01 to 11-03)
provides:
  - RenewLoanDialog hosted from saved renewTargetId and renewTitle, never from a history lookup (WR-01)
  - saved requestSent marker set first in Confirm, sentEarlier notice instead of "Renewal blocked" (WR-02)
  - reloadAfterRenewal (repository and facade) shared by submitRenewal and the dialog close path
  - reloadAfterClose rule: reload only when the key was sent and no decision is in hand
  - Four new tests (RenewalContractTest 31) and a Sent earlier dialog preview
affects: [phase 11 re-verification, RNW-05 live proof]

actuals:
  tokens: 9000    # approximate: chars/4 over the diff (about 175 lines added across 6 files), not measured with a tool
  tasks: 2        # Tasks 1 and 2 done; Task 3 closed as approved-no-write
  commits: 3
plan_head_before: aed577f1b10f8026496fd4735bb9b51dfe7038bf
plan_head_after: cdf395c4a0f60b1af18250e6c578a9987e90ab66

key-files:
  created: []
  modified:
    - app/src/main/java/dashboard/history/RenewLoanDialog.kt
    - app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt
    - app/src/main/java/data/DashboardListsRepository.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt
    - app/src/test/java/com/example/stismartlib/RenewalContractTest.kt
    - .planning/phases/11-loan-renewals/11-REVIEW-DISPOSITION.md
    - .planning/phases/11-loan-renewals/deferred-items.md

key-decisions:
  - "WR-01 fixed by gating the dialog on the saved id plus a saved title; atomic list replacement in the loaders was not needed once the dialog stopped reading the list"
  - "WR-02 fixed with a saved request-sent marker set before the POST, a notice instead of 'Renewal blocked', and a close-path reload from the screen's scope; the dialog never resends a POST on its own"
  - "No reload after a Rejected decision (RNW-06); the close-path reload runs only when the outcome is unknown"
  - "WR-03 deferred, FINAL_RENEWAL_CODES unchanged: 11-RESEARCH.md says offer reopen for RENEWAL_CONCURRENT_UPDATE and same-key replay of a stored 409 is unverified"

requirements-completed: [RNW-04]

coverage:
  - id: D1
    description: "A lost reply after Confirm shows the notice (not 'Renewal blocked') in the rebuilt dialog, and closing reloads history, My Books and notifications so the row shows the new due date and count"
    requirement: "RNW-04"
    verification:
      - kind: unit
        ref: "RenewalContractTest#lostReplyThenCloseShowsTheRenewedLoan"
        status: pass
      - kind: unit
        ref: "RenewalContractTest#sentEarlierShowsNoticeInsteadOfBlocked"
        status: pass
    human_judgment: false
  - id: D2
    description: "Close reloads only when the key was sent and no Approved or Rejected decision is in hand"
    requirement: "RNW-05"
    verification:
      - kind: unit
        ref: "RenewalContractTest#closeReloadsOnlyWhenTheOutcomeIsUnknown"
        status: pass
    human_judgment: false
  - id: D3
    description: "The close-path reload never throws into the screen scope when a list fails; Approved still reloads once through the same function"
    requirement: "RNW-08"
    verification:
      - kind: unit
        ref: "RenewalContractTest#reloadAfterRenewalSwallowsReloadFailures, approvedRenewalPostsKeyAndReloadsInOrder, approvedFailedReloadStillReturnsTheDecision"
        status: pass
    human_judgment: false
  - id: D4
    description: "The dialog is hosted from saved state only, and the marker is set before the busy state and the POST"
    requirement: "RNW-04"
    verification:
      - kind: other
        ref: "Source gates (host block reads no list; ordering awk onConfirm, requestSent = true, busy copy within 5 lines) proven red by mutations M4a, M4b, M5"
        status: pass
    human_judgment: false
  - id: D5
    description: "The sent-earlier notice renders legibly on the emulator from seeded data"
    verification:
      - kind: device
        ref: "build/uishots/renew-RenewLoanDialogSentEarlierPreview.png (git-ignored)"
        status: pass
    human_judgment: false
  - id: D6
    description: "Full debug and release unit suites pass, including LogoutClearsStateTest and LibraryRepositoryFacadeTest"
    requirement: "RNW-08"
    verification:
      - kind: unit
        ref: "testDebugUnitTest 415 tests 0 failures; testReleaseUnitTest 415 tests 0 failures"
        status: pass
    human_judgment: false
  - id: D7
    description: "One real renewal on production, with a rotation straight after Confirm, shows exactly one renewal (N+1, never N+2), outcome A or B"
    requirement: "RNW-05"
    verification: []
    human_judgment: true
    rationale: "Not performed: Ethan resumed the checkpoint with approved-no-write. Still open as a follow-up; RNW-05 stays Pending."
  - id: D8
    description: "Research A1 (rate-limit status, 429 expected), A2 (Manila date format on a real response), A3 (closed-library copy)"
    verification: []
    human_judgment: true
    rationale: "No live renewal ran; none checked live. Still open."
  - id: D9
    description: "Confirm, Cancel and back are ignored while the POST is in flight (dismiss-while-busy)"
    verification: []
    human_judgment: true
    rationale: "Stays source-guarded (onDismissRequest and Cancel check state.busy, unchanged since 11-01); not exercised on a device."

duration: 40min
completed: 2026-12-08
status: complete
---

# Phase 11 Plan 04: Lost Renewal Reply and Dialog Lifetime Gap Closure Summary

**The renewal dialog is now hosted from saved id and title only, Confirm saves a request-sent marker before the POST, a dialog rebuilt after a lost reply shows a notice instead of "Renewal blocked", and closing it reloads history, My Books and notifications from the screen's scope. The live production renewal (RNW-05) was not performed: Ethan answered the checkpoint with `approved-no-write`.**

Resume signal: approved-no-write: Ethan chose to skip the live production renewal for now (2026-12-08)

## Accomplishments

- WR-01: `RenewLoanDialog(transactionId, title, onClose(reload), onRenewed)`; `BorrowingHistoryScreen` saves `renewTitle` next to `renewTargetId` and hosts the dialog in a `renewTargetId?.let { id -> ... }` block that never reads the history list. A reload that clears and refills `borrowingHistory` can no longer dispose the dialog, mint a second request key or cancel the running submit.
- WR-02: `requestSent` is `rememberSaveable(transactionId)` and is the first statement in the Confirm branch. `RenewDialogState.sentEarlier` makes `renewalBlockedLines` return nothing and `renewalSentEarlierNotice` show "Your renewal request may already have been recorded. Close this window to refresh your loans." (Info banner).
- `reloadAfterClose(requestSent, state)` is true only when the key was sent and neither an Approved nor a Rejected decision is in hand. The screen then runs `repository.reloadAfterRenewal()` in its own scope, so the reload finishes after the dialog is gone. No reload after Rejected (RNW-06) and none for a dialog that never sent.
- `reloadAfterRenewal` (repository and facade) wraps the three loads in `reloadAfterWrite`, in the old order, and `submitRenewal` calls it only after Approved. No repository field or Compose state was added.
- Tests: RenewalContractTest 27 to 31. Full suite 415 debug and 415 release, 0 failures.

## Task Commits

1. Task 1 (tracer): `0b56af6` fix(11-04): recover a lost renewal reply and keep the dialog off the history list
2. Task 2: `4be05da` feat(11-04): preview the renewal sent-earlier notice; `cdf395c` docs(11-04): record review dispositions and deferrals
3. Task 3: no commit (checkpoint, closed as approved-no-write)

## TDD and mutation evidence

- RED (Task 1 Step 1): the four new tests failed to compile (`Unresolved reference reloadAfterClose`, `renewalSentEarlierNotice`, `reloadAfterRenewal`, `No parameter with name 'sentEarlier'`). GREEN after Steps 2 to 4: 31 tests, 0 failures. The source-gate command printed GATES-OK.
- M1 (removed the `sentEarlier` early return in `renewalBlockedLines`): `sentEarlierShowsNoticeInsteadOfBlocked` and `lostReplyThenCloseShowsTheRenewedLoan` went red.
- M2 (`reloadAfterClose` returns `requestSent` alone): `closeReloadsOnlyWhenTheOutcomeIsUnknown` went red.
- M3 (`loadBorrowingHistory` without `reloadAfterWrite` in `reloadAfterRenewal`): `reloadAfterRenewalSwallowsReloadFailures` and `approvedFailedReloadStillReturnsTheDecision` went red.
- M4a (deleted `requestSent = true` from Confirm): the source gate exited 1 with no GATES-OK.
- M4b (moved `requestSent = true` below the busy line): the source gate exited 1 with no GATES-OK.
- M5 (looked the id up in `records` inside the host block): the source gate exited 1 with no GATES-OK.
- Each mutation was restored with `git checkout -- <file>`; the gate printed GATES-OK again and the files were clean.

## Emulator capture (Pixel_5, PreviewActivity, seeded data only)

`RenewLoanDialogSentEarlierPreview` rendered at `build/uishots/renew-RenewLoanDialogSentEarlierPreview.png` (git-ignored, not committed). It shows "Request renewal", `"Clean Code"`, "Current due: Nov 27, 2026 5:00 PM", "Proposed due: Not available", "Renewals: 2 of 2 used" and the Info banner with the exact notice text. There is no "Renewal blocked" heading, Confirm renewal is greyed out, Cancel is enabled and nothing is clipped. The device was reset afterwards (font_scale 1.0, `uimode night auto`, `pm clear` Success) and the emulator shut down. The app was never signed in and production was never touched.

## Task 3 outcome (checkpoint:human-verify, blocking)

Resume signal, verbatim: **"approved-no-write: Ethan chose to skip the live production renewal for now (2026-12-08)"**. No device run, no sign-in and no production write. Outcome is neither A nor B. Research A1 (429 status), A2 (Manila date format on a real response) and A3 (`LIBRARY_CLOSED_VIEW_ONLY` copy) were not checked live.

The live renewal proof for RNW-05 stays open as a follow-up: one real renewal with a rotation straight after Confirm, expecting N+1 and never N+2. WR-01 and WR-02 therefore rest on the unit tests, the M1 to M5 mutation checks and the source gates, not on a device run; the lost-reply notice path was never exercised live.

The dismiss-while-busy check (11-VERIFICATION behavior_unverified item 2) stays source-guarded: `onDismissRequest` and Cancel ignore input while `state.busy`, unchanged since 11-01.

## Deviations from Plan

None - plan executed as written, up to the checkpoint. Task 3 closed as `approved-no-write`.

## Review findings

- WR-01 and WR-02: fixed (0b56af6).
- WR-03: deferred per 11-RESEARCH.md ("offer reopen" for RENEWAL_CONCURRENT_UPDATE; same-key replay of a stored 409 unverified). `FINAL_RENEWAL_CODES` is unchanged and no new copy was added. Suggested server check is in deferred-items.md.
- IN-01 and IN-02: deferred (LibraryModels.kt carries Ethan's uncommitted hunk; the rest is cosmetic). IN-02's request to reload after Rejected is not done on purpose (RNW-06).
- 11-REVIEW-DISPOSITION.md now has `open: 0`; `deferred-items.md` has the "11-04 review triage" section (a) to (e).

## Requirement status

- RNW-04: complete (request key kept for the dialog's life, rotation and lost reply handled).
- RNW-05: stays Pending. The repository half and the close-path reload are proven by tests; the live production proof is open.

## Known Stubs

None.

## Threat Flags

None. No new endpoint, auth path or file access. The key, the marker and the title live in the Borrowing history screen's saved state only.

## Self-Check: PASSED

Commits 0b56af6, 4be05da and cdf395c are ancestors of HEAD. All files listed under key-files exist. Both full suites report 415 tests, 0 failures.
