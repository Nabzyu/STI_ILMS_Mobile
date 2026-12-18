---
phase: 11-loan-renewals
plan: 03
subsystem: borrowing
tags: [kotlin, compose, renewals, previews, emulator-check]

requires:
  - phase: 11-loan-renewals
    provides: RenewLoanDialogContent, RenewDialogState, renewal blockers and failure copy (plans 11-01, 11-02)
provides:
  - renewedRowLabel and the "Renewed X of Y" line on Borrowing history rows
  - Seeded preview loan with Renew enabled and four renewal dialog previews
  - Emulator captures of the row and every dialog state in light, dark and font scale 1.3
  - rowRulesRenewedLabelNeedsBothCounts (RenewalContractTest 27 tests)
affects: [phase 11 verification, dark-theme dialog button contrast]

actuals:
  tokens: 3000    # approximate: chars/4 over the diff (88 lines added across 4 files), not measured with a tool
  tasks: 1        # Task 1 done; Task 2 closed as approved-no-write (no live renewal)
  commits: 1
plan_head_before: 29f3d55461a64a0f4d86ba57abb82f8c5ea21945
plan_head_after: 70f037a5e8504ac7cb4771d58bdb729e08093997

key-files:
  created:
    - .planning/phases/11-loan-renewals/deferred-items.md
  modified:
    - app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt
    - app/src/main/java/ui/preview/PreviewScaffold.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt
    - app/src/test/java/com/example/stismartlib/RenewalContractTest.kt

key-decisions:
  - "The renewal line is appended to the existing row subtitle (subtitleMaxLines 2 to 3) instead of a new component, so the row keeps using ElmsListRow"
  - "The label shows the server's numbers as sent; a faculty row can read 'Renewed 2 of 1' (server quirk, reported to John, not fixed in the app)"
  - "The dark dialog button contrast is theme-wide and left to Ethan's dark-mode work; logged in deferred-items.md, not patched inside the renewal dialog"
  - "BorrowingHistoryScreenDarkPreview already existed at HEAD, so it was reused rather than duplicated"

requirements-completed: [RNW-02, RNW-03, RNW-08]

coverage:
  - id: D1
    description: "A history row shows 'Renewed X of Y' only when both counts are present, with the server's numbers as sent"
    requirement: "RNW-02"
    verification:
      - kind: unit
        ref: "RenewalContractTest#rowRulesRenewedLabelNeedsBothCounts"
        status: pass
      - kind: device
        ref: "build/uishots/renew-BorrowingHistoryScreenPreview.png (Renew button and 'Renewed 1 of 2' on the seeded loan, light and dark, font 1.3)"
        status: pass
    human_judgment: false
  - id: D2
    description: "The dialog's ready, blocked and error states render legibly in light and at font scale 1.3; dark renders but its buttons are low contrast"
    requirement: "RNW-03"
    verification:
      - kind: device
        ref: "build/uishots/renew-RenewLoanDialog{Ready,Blocked,Error}Preview.png, renew-RenewLoanDialogReadyPreview-font13.png"
        status: pass
      - kind: device
        ref: "build/uishots/renew-RenewLoanDialogReadyDarkPreview.png (body text readable; Cancel and Confirm renewal low contrast, see deferred-items.md)"
        status: partial
    human_judgment: false
  - id: D3
    description: "Full debug and release unit suites pass, including LogoutClearsStateTest"
    requirement: "RNW-08"
    verification:
      - kind: unit
        ref: "testDebugUnitTest 411 tests 0 failures; testReleaseUnitTest 411 tests 0 failures on two reruns (one earlier run had a RefreshStudentDataTest flake)"
        status: pass
    human_judgment: false
  - id: D4
    description: "One real renewal on production shows the Success banner and the new due date on history, My Books and the dashboard return reminder"
    requirement: "RNW-05"
    verification: []
    human_judgment: true
    rationale: "Not performed: Ethan resumed the checkpoint with approved-no-write. The Approved path is pinned by unit tests from 11-01, but the live contract is unverified. Still open."
  - id: D5
    description: "Research A1: the live status code of a rate-limited renewal (429 expected)"
    verification: []
    human_judgment: true
    rationale: "No live renewal ran; still open"
  - id: D6
    description: "Research A2: due dates arrive as ISO instants with Z and the dialog shows Manila date and time on a real server response"
    verification: []
    human_judgment: true
    rationale: "Only seeded ISO strings were rendered (Nov 20, 2026 5:00 PM style); the live format is unconfirmed. Still open."
  - id: D7
    description: "Research A3: a Confirm outside library hours returns 403 LIBRARY_CLOSED_VIEW_ONLY and shows the closed-library copy on a device"
    verification: []
    human_judgment: true
    rationale: "Unit-pinned in 11-02 (errorsLibraryClosedKeepsSessionAndCopy); not seen live. Still open."
  - id: D8
    description: "The saved request key survives rotation with the dialog open; Confirm and Cancel stay disabled while the POST is in flight"
    verification: []
    human_judgment: true
    rationale: "Guarded by source assertions only; rotation and in-flight behaviour were not exercised on a device. Still open."
  - id: D9
    description: "After an approval, history, My Books, the dashboard return reminder and Notifications all show the new state on a device"
    verification: []
    human_judgment: true
    rationale: "Reload order is unit-pinned (11-01); the on-device result needs a real approval. Still open."

duration: 25min
completed: 2026-12-08
status: complete
---

# Phase 11 Plan 03: Renewals Used on History Rows and the Live Check Summary

**Borrowing history rows now read "Renewed X of Y" under the dates when the server sends both counts, and the Renew row and every dialog state were confirmed on the emulator from seeded data. The one live production renewal was not performed: Ethan answered the checkpoint with `approved-no-write`.**

## Accomplishments

- `renewedRowLabel(renewalCount, maxRenewals)` returns "Renewed X of Y" only when both counts exist, shown as sent. The row subtitle appends it on a new line and `subtitleMaxLines` is 3.
- Seeded `preview-loan-1` has `renewalCount = 1`, `maxRenewals = 2`, `canRequestRenewal = true`, so previews show Renew and "Renewed 1 of 2".
- Four new previews (`RenewLoanDialogReadyPreview`, `RenewLoanDialogBlockedPreview`, `RenewLoanDialogErrorPreview`, `RenewLoanDialogReadyDarkPreview`) built on a private sample preflight and a private dialog helper. The existing `BorrowingHistoryScreenDarkPreview` covers the dark history row.
- Tests: RenewalContractTest 26 to 27 (RED was a compile failure on the missing helper, then GREEN). Full suite 411 debug and 411 release, 0 failures.

## Task Commits

1. Task 1: `70f037a` feat(11-03): show renewals used on history rows and add renewal previews
2. Task 2: no commit (checkpoint, closed as approved-no-write)

## Task 2 outcome (checkpoint:human-verify, blocking)

Ethan's resume signal, verbatim: **"approved-no-write"**. He gave no reason and no live observations. No production renewal ran, nothing was sent to production, and no credentials were typed. The unverified live items are recorded in `coverage` D4 to D9 as `human_judgment` and are still open: RNW-05's live proof, research A1 (429 status), A2 (Manila date format on a real response), A3 (`LIBRARY_CLOSED_VIEW_ONLY`), the request key surviving rotation, Confirm and Cancel disabled mid-POST, and the post-approval reloads on a device.

## Emulator captures (Pixel_5, PreviewActivity, seeded in-memory data only)

All files are in `C:\Users\Ethan\AndroidStudioProjects\STI ILMS\build\uishots\` (git-ignored, not committed), eight distinct sizes:

| File | What it showed |
|------|----------------|
| `renew-BorrowingHistoryScreenPreview.png` | Row with dates, "Renewed 1 of 2" on its own line, Renew button |
| `renew-BorrowingHistoryScreenDarkPreview.png` | Same on dark surfaces, readable |
| `renew-RenewLoanDialogReadyPreview.png` | Current and proposed due as "Nov 20, 2026 5:00 PM" style text, "Renewals: 1 of 2 used", Cancel and Confirm renewal |
| `renew-RenewLoanDialogBlockedPreview.png` | "Renewal blocked" with both messages in order, Confirm greyed |
| `renew-RenewLoanDialogErrorPreview.png` | Rate-limit banner readable, Confirm still usable |
| `renew-RenewLoanDialogReadyDarkPreview.png` | Dark surface and body text fine; Cancel and Confirm renewal low contrast (see Deferred Issues) |
| `renew-RenewLoanDialogReadyPreview-font13.png` | Dates wrap to a second line, nothing clipped |
| `renew-BorrowingHistoryScreenPreview-font13.png` | Three-line subtitle fits, no overlap |

The emulator was reset afterwards: font scale 1.0, night mode auto, `pm clear` printed Success. Before the clear, app data held a `smartlib_session.xml` from an earlier state (this run never signed in). It was cleared locally without a sign-out, so confirm no orphaned server session blocks Ethan's website sign-in.

## Findings for John (server repo JohnBazty/StiOrmocLibrary, no app change)

1. The history query uses `policy.maxRenewals` for every role while preflight uses the faculty limit (`roleMaxRenewals`, null means unlimited). A faculty row can read "Renewed 2 of 1" and hide Renew while preflight would allow it.
2. Rejected submits count toward the 10-per-15-minutes renewal rate limit, so a student who retries after refusals can be locked out for 15 minutes.

## Backlog note (not fixed in Phase 11)

`formatDate` in `data/RepositoryHelpers.kt` takes the first 10 characters of an ISO instant, which is the UTC date. A due time between 00:00 and 07:59 Manila would show the previous day on history rows and the dashboard return reminder.

## Deviations from Plan

None to the code. Notes:

- `BorrowingHistoryScreenDarkPreview` already existed, so I did not add a second one; the acceptance grep still lists five previews.
- `ScreenPreviews.kt` is now about 826 lines, over the 800-line soft ceiling. Deliberate: it is the project's single preview catalogue.
- Task 2 closed as `approved-no-write` rather than `approved`, so RNW-05 stays open (see Requirements).

## Deferred Issues

- **Dark-theme dialog button contrast:** in the dark scheme `TextButton` uses `colorScheme.primary` (`StiBrandBlue`), so Cancel and Confirm renewal are dark blue on a dark surface and barely readable. It is theme-wide and pre-existing (the Cancel request and Report lost dialogs use the same `TextButton`) and belongs in `Theme.kt` and `AppDialog.kt`, which carry Ethan's uncommitted dark-mode work. Logged in `.planning/phases/11-loan-renewals/deferred-items.md`.
- **Intermittent release test:** `RefreshStudentDataTest > sessionEndingReplyMidRefreshLeavesNothingBehind` failed once in `testReleaseUnitTest` (411 tests, 1 failed) in a file this plan does not touch. Two full release reruns passed. Not investigated; likely a timing race.

## Requirements

- RNW-02: complete (label rules unit-tested, Renew and "Renewed X of Y" confirmed on a device from seeded data).
- RNW-03, RNW-08: complete (RNW-03 dialog states confirmed on a device in light and large font; full suite green).
- RNW-05: stays Pending. The Approved flow is unit-pinned (11-01), but the plan's live proof did not happen.

## Known Stubs

None. The preview data is synthetic by design and only reachable through PreviewActivity.

## Threat Flags

None. T-11-12 to T-11-15 held: no automated production write, no credentials typed, captures hold synthetic data only, emulator state reset.

## Issues Encountered

- The working tree is CRLF under autocrlf and the index is LF, so my first scripted edits failed their line-ending assertion; I redid them preserving CRLF.
- A `\n` I wrote into the edit script collapsed into a real newline inside a Kotlin string; I caught it in the diff and fixed it before the first build.
- The saved root-pin script was removed with the old scratchpad before this finish step, so the pin check was run inline against the same pinned root.

## Next Phase Readiness

Code complete. Not verified by a person: the live renewal contract and the device items in `coverage` D4 to D9. Phase verification should treat RNW-05's live proof as open.

## Self-Check: PASSED

- Files exist: the four modified source files, `11-03-SUMMARY.md` and `deferred-items.md`.
- Commit `70f037a` is an ancestor of HEAD; `commits: 1` measured from `29f3d55..HEAD`.
- RenewalContractTest result XML shows tests=27, failures=0; eight renew-*.png captures exist.
