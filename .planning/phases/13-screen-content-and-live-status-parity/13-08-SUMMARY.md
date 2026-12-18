---
phase: 13-screen-content-and-live-status-parity
plan: 08
subsystem: navigation-and-faculty-parity
tags: [android, compose, navigation, faculty, docs, web-parity]

requires:
  - phase: 13-02
    provides: Library schedule route and drawer item, LiveRefresh, attendance 30 s poll
  - phase: 13-07
    provides: dashboard status cards and the 5 s refresh
provides:
  - drawerItems() with Printing service for students and faculty and a "QR attendance" item
  - signedInFaculty() synthetic test identity
  - FacultyParityTest (5 cases)
  - Faculty attendance and printing previews, light and dark
  - Docs and CONCERNS rows for the screens this phase closed
affects: [phase-14, phase-16]

requirements-completed: [VER-02, VER-03]

actuals:
  tokens: 7400
  tasks: 3
  commits: 2
plan_head_before: 96fa65cd3e9cc279fa325cea52deb1eb9ec2b1ae
plan_head_after: fd81cdbaac03cd16b3e5c60aecb77e38cafd6900

tech-stack:
  added: []
  patterns:
    - "The drawer list does not branch on role: the web shows students and faculty the same navigation (D-11)"

key-files:
  created:
    - app/src/test/java/com/example/stismartlib/FacultyParityTest.kt
  modified:
    - app/src/main/java/dashboard/DashboardDrawerItems.kt
    - app/src/test/java/com/example/stismartlib/support/TestDoubles.kt
    - app/src/main/java/ui/preview/ParityPreviews.kt
    - docs/wiki/web-vs-mobile-comparison.md
    - docs/wiki/screens.md
    - .planning/codebase/CONCERNS.md

key-decisions:
  - "Drawer order, labels and sections stay as they were; only the web items the app lacked are added (roadmap criterion 5). 'Transactions' waits for Phase 16; 'Notifications' stays in the drawer"
  - "The 'Reservations' label is unchanged: Phase 14 did not rename it"

duration: about 45min
completed: 2026-12-10
status: complete
---

# Phase 13 Plan 08: Faculty parity, docs and live-status device check Summary

Faculty now get every navigation item the web gives them (Printing service and QR attendance join the Library schedule item from 13-02), faculty parity is proven by fake-API tests and previews, the docs match the shipped screens, every screen this phase touched was checked in light and dark on the emulator, and Ethan confirmed the live updates on his test account.

## Tasks and commits

| Task | Commit | What |
|------|--------|------|
| 1 (tracer) | bb9cbea | Student-only branch removed from `drawerItems`; "QR attendance" added right after Printing service; `signedInFaculty()`; `FacultyParityTest` (5 cases); four faculty previews |
| 2 | fd81cdb | Comparison doc, `screens.md` and `CONCERNS.md` updated; full suites; emulator pass |
| 3 | none | Checkpoint: Ethan's device check |

Tracer gate: the verify (FacultyParityTest plus assembleDebug) passed before Task 2; three of the five cases were seen failing first (matches-student-drawer, has-web-items, order). The bottom bar and `DashboardScreen.kt` are untouched (6 `BottomDest` entries).

## Test results

`./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug`: BUILD SUCCESSFUL. Debug 580 tests, Release 580, 0 failures, 0 errors (baseline 575, +5 in `FacultyParityTest`). The doc verify (no "printing is student-only", Library schedule in screens.md, 9 "Done in Phase 13" rows) passed. `graphify update .` ran after the last code change.

## Docs

- `web-vs-mobile-comparison.md`: printing is available to students and faculty; section 5 rows for dashboard, catalog, research, cart, attendance, printing, fines and notifications describe the shipped screens; a library-schedule row was added.
- `screens.md`: Library schedule route added; dashboard, book detail, notifications, attendance, printing (students and faculty) and fines rows updated.
- `CONCERNS.md`: rows 6, 8, 9, 10, 15, 22, 23, 24 and 29 marked "Done in Phase 13"; row 28 notes the navigation pattern was kept by design.

## Emulator pass (Pixel_5 camera-less, no sign-in, PreviewActivity)

24 captures in `build/uishots/13-08/`, light and dark for: attendance, library schedule, notifications, fines, book detail, research detail, cart already-active dialog, dashboard student and faculty, faculty attendance, faculty printing, and login. File sizes all differ, so no splash duplicates. 14 were opened and inspected (all four dashboards, all four faculty attendance and printing shots, schedule dark, notifications dark, fines dark, book detail dark, cart dialog dark, research dark, login light); the other 10 (mostly light twins) were captured but not opened.

What they showed: the web palette in both themes, tinted chips, readable text, the amber closed-library banner legible in both themes, and the faculty header "Manage your teaching loans, research access, print requests, and campus library status." with "No fixed borrowing limit". No unreadable spot, so no component was changed.

Reset: `font_scale 1.0`, `cmd uimode night auto`, `pm clear com.example.stismartlib` printed Success, `run-as ... ls shared_prefs` reported no such directory, emulator stopped with `emu kill`.

## Checkpoint result (Task 3, VER-03)

Resume signal: **"approved"**, relayed by the orchestrator. The live updates showed on Ethan's test account without restarting the app, and he reported nothing wrong in the extra look-over (step 7). No account details are recorded here. I did not sign in, type credentials or send any production request.

## Deviations from Plan

None - plan executed as written. The checkpoint reply did not change any of the choices below.

## Observations (not changed)

1. **Duplicate QR entry in the drawer.** `DashboardScreen.kt` already has a footer row "My QR attendance" that opens the same Attendance route. The plan forbids touching that file, and the new "QR attendance" list item now sits next to it. Harmless; consider dropping one later.
2. **Dark cart dialog contrast.** The "Close" outline button text is brand blue on a dark card: readable but low contrast. It is the shared outlined-button style, not changed by this plan.
3. **Attendance offline spinner (from 13-02).** The attendance preview shows "Preparing your permanent attendance pass..." because previews cannot seed a pass; the QR image is only seen on a signed-in device.
4. **Printing preview banner.** The faculty printing preview shows "The request could not be completed." because the preview has no network; the same happens for the student preview.
5. **Plan wording conflict.** The plan said Phase 14 might rename the reservations label and also said to keep every other label. The label is still "Reservations", so nothing needed resolving.

## Known Stubs

None.

## Threat Flags

None. Showing Printing service and QR attendance to faculty matches the server's role gates (T-13-17, accepted). T-13-18 (production writes) was mitigated: no write was made by the agent, and the checkpoint forbade borrow, reservation, schedule and print submits. T-13-19: docs and this summary name screens and strings only.

## Self-Check: PASSED
