---
phase: 13-screen-content-and-live-status-parity
plan: 02
subsystem: live-status-and-schedule
tags: [android, compose, polling, lifecycle, library-schedule, attendance, web-parity]

requires:
  - phase: 13-01
    provides: ElmsBanner warning look, StatusBadge tones, semanticColors, ElmsLoadingBlock label
  - phase: 14-borrowing-reservations-and-clearance-actions
    provides: computeLibraryClosedNow, LibraryOpenState, LibraryClosure startsAt/endsAt
provides:
  - data/LiveRefresh.kt (nextPollDelayMs, pollForever, LiveRefresh composable), foreground-only polling with the web's backoff
  - data/LibraryScheduleDisplay.kt (formatManilaTime12, formatPhDate, ClosureGroup, groupConsecutiveClosures, formatClosureRange)
  - computeLibraryClosedNow returning the web's exact reason text
  - rememberLibraryOpenStatus and LibraryViewOnlyBanner on every dashboard screen
  - Library schedule screen (route, drawer item, web page content)
  - Attendance screen with the web's words, closed notice, 30 s foreground poll
affects: [13-03, 13-06, 13-07, 13-08]

requirements-completed: [VER-03, UIX-06]

actuals:
  tokens: 14000
  tasks: 3
  commits: 3
plan_head_before: e2a2e8177e45687d76e86d5aa1851177ec831c7b
plan_head_after: fd1ecfcd576997fb33583b23b67b2cb1050425db

tech-stack:
  added: []
  patterns:
    - "Live screens use LiveRefresh(accountId, everyMs) { repository.loadX() }; loaders already go through auth.tracked"
    - "Closed-now words come from the one computeLibraryClosedNow; banners and notices read status.reason"

key-files:
  created:
    - app/src/main/java/data/LibraryScheduleDisplay.kt
    - app/src/main/java/data/LiveRefresh.kt
    - app/src/main/java/dashboard/schedule/LibraryOpenStatusViews.kt
    - app/src/main/java/dashboard/schedule/LibraryScheduleScreen.kt
    - app/src/main/java/dashboard/DashboardDrawerItems.kt
    - app/src/main/java/ui/preview/ParityPreviews.kt
    - app/src/test/java/com/example/stismartlib/LibraryOpenStatusTest.kt
    - app/src/test/java/com/example/stismartlib/LiveRefreshTest.kt
  modified:
    - app/src/main/java/data/LibrarySchedule.kt
    - app/src/main/java/data/DashboardListsRepository.kt
    - app/src/main/java/dashboard/schedule/LibraryScheduleViews.kt
    - app/src/main/java/dashboard/DashboardRoute.kt
    - app/src/main/java/dashboard/DashboardScreen.kt
    - app/src/main/java/dashboard/qr/AttendanceScreen.kt
    - app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt

key-decisions:
  - "Schedule polls follow the web's useLiveQuery (30 s foreground, 2/4/8/16/30 s backoff); the pass uses D-04's fallback, a 30 s timer only while the Attendance screen is in the foreground"
  - "Kept GET notifications/schedule (already parsed and tested); the web's library-schedule returns the same shape"
  - "Library schedule drawer item uses the CalendarDays icon so it does not repeat Borrowing history's CalendarClock"

duration: about 45min
completed: 2026-12-10
status: complete
---

# Phase 13 Plan 02: Live status and library schedule Summary

The library's open status and the attendance pass now refresh on their own, only in the foreground and only for the signed-in account, and the closed state reads in the web's exact words on every dashboard screen.

## Tasks and commits

| Task | Commit | What |
|------|--------|------|
| 1 (tracer) | 5ff4c3e | `computeLibraryClosedNow` ported word for word from the web; `LibraryScheduleDisplay.kt`; `rememberLibraryOpenStatus` (60 s local tick) and `LibraryViewOnlyBanner` above the dashboard NavHost; 11 `LibraryOpenStatusTest` cases |
| 2 | 8e01075 | `LiveRefresh` (`repeatOnLifecycle(STARTED)`, keyed on account id) with `nextPollDelayMs` and `pollForever`; schedule polled every 30 s from the shell; pass polled every 30 s on Attendance; Attendance wording, closed notice, loading block; 5 `LiveRefreshTest` cases |
| 3 | fd1ecfc | `LibrarySchedulePageContent` (header chip, Weekly operating hours with Today marker, grouped closures, empty state), `LibraryScheduleScreen`, `DashboardRoute.LibrarySchedule`, drawer list moved to `DashboardDrawerItems.kt`, banner action opens the screen, previews |

Tracer gate: the Task 1 verify (LibraryOpenStatusTest, LibraryScheduleTest, BorrowingScheduleContractTest plus assembleDebug) passed end to end before Task 2 started.

## Test results

`./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug`: BUILD SUCCESSFUL. Debug 520 tests, 0 failures, 0 errors; Release 520, 0 failures, 0 errors (baseline 504 + 11 + 5). `LibraryOpenStatusTest` 11, `LiveRefreshTest` 5 (includes `aScheduleReplyAfterSignOutIsDropped`), `LibraryScheduleTest` 3, `BorrowingScheduleContractTest` 20.

DashboardScreen.kt line count: 822 before Task 3, 798 after (809 at plan start, 13 lines added by Tasks 1 and 2).

## Changed strings (D-00 parity fixes to Phase 14's wording)

| Was | Now |
|-----|-----|
| closure reason alone, e.g. "Staff meeting" | "Staff meeting (12:00 PM – 1:00 PM Manila time)" (timed) or "Holiday (Closed all day)" |
| "Closed today" | "Scheduled weekly closed day" |
| "Outside library hours" | "Outside library operating hours (8:00 AM – 5:00 PM Manila time)" |

Two assertions in `BorrowingScheduleContractTest` that pinned the old closure reasons were updated. Behavior also now matches the web in one more place: only the first closure posted for today is read (`find`), then the weekly rule applies.

## Deviations from Plan

- **[Rule 1 - Bug] Pass poll could blank the QR.** `loadAttendancePass` replaced the whole pass, so a poll whose PNG request failed set `qrBitmap` to null and the QR vanished. Now `qrBitmap = png ?: attendancePass?.qrBitmap` (D-06, keep last data). File `DashboardListsRepository.kt`, in commit 8e01075 (not in the plan's file list).
- **Drawer icon:** `CalendarDays` instead of the plan's `CalendarClock`, to avoid two identical icons in the drawer.
- **Attendance:** no "Preparing image..." button state, because the app saves through the system file dialog and has no preparing step. The web's confirmation-prompt sentence is left out as the plan said.
- **Header chip:** shown for a schedule that has no row for today as "Closed today" (plan wording); the web shows nothing in that case.
- **Commit trailer:** `Co-Authored-By: Claude Sonnet 5.5` per the session attribution instruction (the plan text says Opus 5.5), same as 13-01.
- **RED step:** `LibraryOpenStatusTest` was run first and failed 7 of 11 on the old reason strings. `LiveRefreshTest` was written together with `LiveRefresh.kt` and first run green (the test cannot compile without the file).

## Not verified here

- No emulator or device pass was run for the new banner, Library schedule screen or Attendance (the plan's tasks do not require one; the live device check is Ethan's in 13-08). Previews `Library schedule`, `Library schedule · Dark` and `Attendance · Dark` exist in `ParityPreviews.kt`.

## Notes for later plans

- The dashboard shell and Attendance now start a schedule or pass load at once on entry, in addition to `refreshStudentData` (a duplicate first schedule request at startup; harmless).
- The Attendance loading block shows until the first pass arrives; there is no error field for the pass, so an offline first load keeps the spinner (a later pass-error state would fit 13-08 or 14-style error wiring).
- 13-03 owns `LibraryScheduleSection` (Notifications) and 13-07 `LibraryHoursCard`; both still use the older 24-hour `DayHours.label` and can switch to `formatManilaTime12`.
- 13-06 adds the dashboard's own 5 s poll; reuse `LiveRefresh(accountId, 5_000L) { ... }`.
- 13-08 aligns drawer order and labels; the "Library schedule" item sits after "Research & thesis" for now.

## Known Stubs

None.

## Threat Flags

None. No new endpoints or trust-boundary files; T-13-02 to T-13-04 mitigations are in place (account-guarded loaders, lifecycle-gated polls, capped backoff, `aScheduleReplyAfterSignOutIsDropped`).

## Self-Check: PASSED

- Files exist: LibraryScheduleDisplay.kt, LiveRefresh.kt, LibraryOpenStatusViews.kt, LibraryScheduleScreen.kt, DashboardDrawerItems.kt, ParityPreviews.kt, LibraryOpenStatusTest.kt, LiveRefreshTest.kt.
- Commits exist: 5ff4c3e, 8e01075, fd1ecfc (all ancestors of HEAD).
