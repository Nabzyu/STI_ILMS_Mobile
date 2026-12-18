---
phase: 16-printing-payment-transactions-and-refunds
plan: 08
subsystem: validation
tags: [validation, device-smoke, requirements, roadmap]
requires:
  - phase: 16-printing-payment-transactions-and-refunds
    provides: 16-01 to 16-07 (data, production gate, Transactions, refunds, print payment UI)
provides:
  - Phase 16 validation sign-off (nyquist_compliant and wave_0_complete true)
  - PRT-01, PAY-06 and the Phase 16 roadmap text corrected to what the web does
  - Read-only device smoke of Transactions and print history on Pixel_5
affects: []
commits: 1
actuals:
  tokens: 6000
  tasks: 2
  commits: 1
plan_head_before: 710211bab33a80ef3b62c9062787cc0d36ea8a95
plan_head_after: 8de0b74f0e5edca282209d0146038fd56dba4379
tech-stack:
  added: []
  patterns: []
key-files:
  created: []
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/phases/16-printing-payment-transactions-and-refunds/16-VALIDATION.md
key-decisions:
  - "Wording correction approved by Ethan (relayed by the coordinator) and applied exactly as proposed to PRT-01, PAY-06 and ROADMAP Phase 16 bullet, goal, criteria 1 and 4"
  - "Checkboxes and the traceability table left to the phase verification step"
requirements-completed: [PRT-01, PRT-02, PAY-04, PAY-06]
duration: about 30min
status: complete
---

# Phase 16 Plan 08: Validation sign-off, device smoke and wording correction Summary

Phase 16 is closed: 722 tests pass on debug and release, the static scans are clean, Transactions and print history render real data on Pixel_5 with navigation taps only, the requirement and roadmap wording now matches the web, and 16-VALIDATION.md is signed off.

## What was done

- **Task 1 (tracer, no commit):** `testDebugUnitTest`, `testReleaseUnitTest` and `assembleDebug` passed (722 tests per variant, 0 failures). The four static scans passed (no counter-cash wording on the print form, no raw hex in the four new screen files, no `!!` in the six new source files, no refund entry on `PaymentResultScreen.kt`). The debug app was installed on the running Pixel_5 and reached the sign-in screen.
- **Task 2 (checkpoint, human-action):** Ethan signed in on Pixel_5 himself, approved the best-effort payment sync (sync ok=yes) and approved the wording change. The reply reached this run through the coordinator, not directly from Ethan.
- **Task 3:** Read-only smoke, in-app sign-out, wording edits, validation sign-off and the commit below.

## Device smoke (Pixel_5, signed in by Ethan)

Taps were limited to the drawer, filter chips, the search field, back, View history and scrolling. Transactions rendered real rows with amount, fee note and status chips; the All, Online and Onsite chips changed the list and count; search narrowed it; the Online list ended after three rows so no Load more control appeared. Printing service showed Recent requests, and Print history showed payment and status chips, View payment on paid rows, Share invoice PDF, the Transactions pointer and the Receipts empty state. The session was signed out through the drawer (the app returned to the sign-in screen). Font scale (1.0) and night mode (auto) were never changed. Screenshots were deleted. Production received only Ethan's sign-in, the approved payment sync and the sign-out.

Not exercised on the device: Request refund (the account has no eligible payment), final-price confirmation and the pay-later notice (no matching request). Those flows are covered by fake-server tests and previews.

## Production refund state

Production refunds: on (plan 16-04 gate: transaction rows carry `refundRequestAllowed`, `refundRequests` and `refunds`; `refund-options` returned a business 404, so it is mounted). The Request refund entry can therefore reach students whose payments are eligible. The device smoke could not show it because the test account has no eligible payment.

## Deviations from Plan

None in the work itself. Differences from the plan text:

- The Pixel_5 emulator was not killed and the app data was not cleared, on the coordinator's instruction (the emulator is not owned by this run). The app was signed out through the drawer, which revokes the refresh token, so no server session was left orphaned.
- The `/sdcard/s.png` removal was not needed (no file was created there).

## Known Stubs

None.

## Threat Flags

None.

## Issues noted outside this plan

- `app/src/main/java/dashboard/DashboardScreen.kt` shows 30 uncommitted added lines in the working tree. This run did not touch it and did not stage it.

## Self-Check: PASSED

- 16-VALIDATION.md, REQUIREMENTS.md and ROADMAP.md edits present; commit 8de0b74 lists exactly those three files.
- `nyquist_compliant: true`, `Production refunds: on` and `Wording change: approved by Ethan` present in 16-VALIDATION.md.
- `build/uishots/phase16-device` is gone.
