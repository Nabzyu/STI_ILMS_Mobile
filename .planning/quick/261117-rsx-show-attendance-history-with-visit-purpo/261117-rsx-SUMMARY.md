---
phase: quick-261117-rsx
plan: 01
subsystem: attendance
tags: [attendance, history, compose, gson]
requires: []
provides: [AttendancePass.history, AttendanceVisit, Attendance screen visit list]
affects: [dashboard/qr/AttendanceScreen]
key-files:
  created:
    - app/src/test/java/com/example/stismartlib/AttendanceHistoryTest.kt
  modified:
    - app/src/main/java/network/dto/LibraryDtos.kt
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/data/DashboardListsRepository.kt
    - app/src/main/java/dashboard/qr/AttendanceScreen.kt
decisions:
  - History lives on AttendancePass (no new repository state), so sign-out clearing and the auth.tracked late-reply guard apply unchanged
status: complete
commits: 2
plan_head_before: d8a3a9a21e5003887007b28091e5799d45ff7533
plan_head_after: 31529af41780b56d1cefede0dc137c1d71cf4609
actuals:
  tokens: 5000
  tasks: 2
  commits: 2
---

# Quick 261117-rsx: Attendance history with visit purpose Summary

The Attendance screen now lists the student's real visits from `GET /api/v1/attendance/pass` `history` (date and purpose, In/Out times, Inside/Exited pill, automatic-closing note), and the QR card says staff select the service or visit purpose.

## Commits

- 2f76137 feat(quick-261117-rsx): map attendance history from the pass reply (DTO with snake_case `@SerializedName`, `AttendanceVisit`, mapper, repository wiring, `AttendanceHistoryTest`)
- 31529af feat(quick-261117-rsx): show attendance visits and who picks the purpose (`ElmsListRow` + `StatusBadge` list, empty state kept, QR card copy line)

## Tests

`./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest`: 306 tests per variant, 0 failures (304 baseline + 2 new in `AttendanceHistoryTest`).

## Deviations from Plan

None. The explicit RED run of the filtered test was skipped: the test references `AttendanceVisit`, which did not exist yet, so a compile failure was certain.

## Known Stubs

None.

## Not checked

Emulator check left to the orchestrator, as planned. The three edited main files report LF (not CRLF) line endings in the working tree; Edit preserved whatever was there, and git warns it will convert on next touch.

## Self-Check: PASSED

Commits 2f76137 and 31529af exist on feat/web-parity-gaps; the five planned files were touched and nothing else was staged.

## Orchestrator checks

- Decision (Ethan, 2026-11-17): match the web. Students do not pick a purpose; staff choose it at the scanner. No in-app purpose picker or purpose QR (no server endpoint issues one).
- Emulator Pixel_5, test account: one real visit shows as "Oct 16, 2026 · Borrow books", In/Out times, "Automatic closing checkout" note, Exited badge, in light and dark. QR card shows the staff-select-purpose line. Signed out and app data cleared after.
