---
phase: 13-screen-content-and-live-status-parity
plan: 07
subsystem: dashboard
tags: [android, compose, dashboard, polling, web-parity]

requires:
  - phase: 13-06
    provides: DashboardData, repository.dashboard, 5 s LiveRefresh, task cards
  - phase: 13-05
    provides: cartAddMessage, repository.cart
provides:
  - DashboardQrPassCard, OccupancyGauge, LiveCampusStatusCard, ClearanceStatusCard, AnnouncementCard (DashboardStatusCards.kt)
  - RecommendationsCard, RecommendationBorrowState, RecommendationBorrowBanners (DashboardRecommendations.kt)
  - Pure web-text helpers in DashboardData.kt (occupancy, clearance, borrow block, closure date, day name)
  - DashboardData occupancy, nextClosure, announcement, hasMapPath
affects: [13-08]

requirements-completed: [UIX-01, VER-03]

actuals:
  tokens: 17331
  tasks: 3
  commits: 3
plan_head_before: ca964d474a9c5ea9ae6eb63b0e5c19b7d3c7abb7
plan_head_after: 1254b13bf89d5ad8a05c1f75605f669b89e1ebbe

tech-stack:
  added: []
  patterns:
    - "Occupancy gauge is a Canvas half-arc in the semantic tone colours, with a TonePill for the label"
    - "Recommendation Borrow runs through a small state holder (RecommendationBorrowState) so the screen file stays short"

key-files:
  created:
    - app/src/main/java/dashboard/overview/DashboardStatusCards.kt
    - app/src/main/java/dashboard/overview/DashboardRecommendations.kt
  modified:
    - app/src/main/java/data/DashboardData.kt
    - app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt
    - app/src/main/java/dashboard/overview/DashboardTaskCards.kt
    - app/src/main/java/dashboard/DashboardScreen.kt
    - app/src/main/java/data/DashboardListsRepository.kt
    - app/src/main/java/data/DashboardSummary.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/dashboard/schedule/LibraryScheduleViews.kt
    - app/src/main/java/ui/preview/PreviewScaffold.kt
    - app/src/test/java/com/example/stismartlib/DashboardParityTest.kt
    - app/src/test/java/com/example/stismartlib/DashboardSummaryTest.kt
    - app/src/test/java/com/example/stismartlib/LibraryRepositoryFacadeTest.kt
    - app/src/test/java/com/example/stismartlib/RefreshStudentDataTest.kt
  deleted:
    - app/src/main/java/dashboard/overview/LibraryPulseCards.kt

key-decisions:
  - "The recommendations banner uses the web's longer wording (borrowBlockBanner); the shorter borrowBlockReason is kept as the plan's pure helper"
  - "Next closure date prints in the web's medium form (Dec 25, 2026), not the long form the plan text used"
  - "QR card shows Loading QR when no pass exists yet and the could-not-load text when a pass exists without a bitmap (the repository has no separate failure flag)"
  - "Map link label follows the web (View library map when the payload has a mapPath, else Floor plan) but both open the in-app floor plan"

duration: about 50min
completed: 2026-12-10
status: complete
---

# Phase 13 Plan 07: Dashboard status cards and recommendations Summary

The dashboard now has every card the web's UserDashboardPage has: recommendations with the web's balance and limit guards, the permanent QR pass, a live occupancy gauge with hours and next closure, the clearance status box and the library announcement. The old summary path is gone.

## Tasks and commits

| Task | Commit | What |
|------|--------|------|
| 1 (tracer) | 0476677 | `DashboardData` gains occupancy, next closure, announcement and map flag; pure helpers `occupancyLabel/Tone`, `clearanceLabel/Tone/Line`, `dayName`, `closureDateText`; five cards in `DashboardStatusCards.kt`; wired after Latest update; 5 new tests |
| 2 | 6c88474 | `borrowBlockReason`, `borrowBlockBanner`, `recommendationAddedNotice`; `RecommendationsCard` first after the KPI strip and push card; success and error banners with the header banners; 5 new tests |
| 3 | 1254b13 | Old summary path deleted (see below); preview seed fills the new fields; tests moved to `dashboard`; emulator pass |

Tracer gate: Task 1's verify (DashboardParityTest plus assembleDebug) passed before Task 2 started; auto mode, so no human checkpoint.

## Test results

`./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug`: BUILD SUCCESSFUL. Debug 575 tests, Release 575, 0 failures, 0 errors (baseline 569, +10 in `DashboardParityTest`, -4 deleted). `DashboardParityTest` has 19 cases.

Deleted tests (old summary mapping, replaced by `statusCardFieldsMap`): `DashboardSummaryTest.mapsOccupancyAndAnnouncement`, `nullAnnouncement`, `missingOccupancyMeansNoSummary`, `serverNullDateIsBlankNotTheWordNull`. `percentIsClamped` stays in `DashboardSummaryTest`.

DashboardScreen.kt: 784 lines before, 787 after (three nav lambdas); under the 800 ceiling.

## Removed

`toSummary()`, `DashboardSummary`, `LibraryAnnouncement`, `dashboardSummary` (state, clear line, facade getter), `applyPreviewDashboardSummary` (repository, facade, PreviewScaffold call), `LibraryPulseCards.kt`, `LibraryHoursCard` (and its unused `ClosureDate` formatter and imports). `occupancyPercent` stays. `OccupancyDto` and `AnnouncementDto` stay because `UserDashboardDto` still uses them. A grep for the old names over `app/src` prints 0.

## Emulator check (Pixel_5 camera-less, no sign-in, PreviewActivity)

Shots in `build/uishots/13-07/` (top, four scrolled steps, bottom and bottom-up per preview, 4 previews). Checked in student and faculty, light and dark:
- Recommendations: eyebrow "Recommended for BSIT", red banner "Settle your unpaid balance of ₱25.00 before borrowing books." with View fines, three rows with "n available" pills, View details and a disabled Borrow (balance blocks).
- QR card: eyebrow, title, "Loading QR…" (previews have no pass), "ID · 02000XXXXXX", instruction line, "Open QR attendance". The QR image itself was not seen on device (no preview seed for a pass).
- Live campus status: green arc at 53%, "42 / 80", "Seats available" pill, "Thursday: 8:00 AM – 5:00 PM", "Next closure: Dec 25, 2026 · Christmas Day", links Full schedule and Floor plan. Dark mode arc and pill use the dark tone colours and are legible.
- Clearance: amber "Requirements to complete" with "Deadline: Dec 20, 2026, 5:00 PM" for the student and "No schedule yet for clearance day." for faculty.
- Announcement: megaphone, "LIBRARY ANNOUNCEMENT · IMPORTANT", title and message.

Reset: `pm clear com.example.stismartlib` printed Success, `run-as ... ls shared_prefs` reported no such directory, emulator stopped with `emu kill`. `graphify update .` ran after the last code change.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Shared card pieces made internal**
- **Found during:** Task 1
- **Issue:** `TaskCardShell`, `InsetPanel`, `CardLink` and `Cover` were private to `DashboardTaskCards.kt`; the new cards need the same chrome.
- **Fix:** made them `internal` (`CardLink` also gained an optional icon). `DashboardTaskCards.kt` is therefore in the Task 1 and 2 commits, and `DashboardStatusCards.kt` `TonePill` and `toneColors` are internal for the recommendations row.
- **Commits:** 0476677, 6c88474

**2. [Rule 1 - Bug avoided] Web banner wording**
- **Found during:** Task 2
- **Issue:** the plan shows the banner as `reason`, but the web's banners use longer text ("...before borrowing books." and the limit line with "Return a book or remove an item from your cart to borrow another.").
- **Fix:** added `borrowBlockBanner` with the web's wording; `borrowBlockReason` keeps the shorter button-title wording from the plan's behaviour list.

### Plan departures

- `clearanceLabel` and `clearanceTone` signatures: `clearanceTone(status, deadlineAt, now)` drops the unused computed-status argument (override implies status "Cleared", which is already success).
- `DashboardQrPassCard(pass, schoolId, onOpenAttendance)` takes the pass only; the bitmap is `pass.qrBitmap`.
- Next closure uses the web's medium date form (plan text said `formatPhDate(date)` long form).
- Extra test beyond the plan: `borrowingARecommendationAddsItToTheLocalCartOnce` (adds once, already-in-cart message, unfetchable id) and `statusCardFieldsMap`. The borrow state also ignores a reply that lands after an account switch (not in the plan; follows the Core Value rule).
- Task 3 was first committed with only the deletion because a `git add` listed the already-staged deleted path and aborted; the commit was amended (local, unpushed) to include the other ten files. The resulting commit is 1254b13.
- The red phase of the new tests was not observed separately; tests were written before the code but first run after it (same as 13-06).
- The plan's first task says the commit lists only five paths; it lists six because of the visibility change above.

## Known Stubs

None. The QR card shows "Loading QR…" in previews only because previews seed no attendance pass; in the app the pass comes from `refreshStudentData` and the Attendance screen.

## Threat Flags

None. T-13-15 (plain Text only), T-13-16 (pass read from `repository.attendancePass`, school ID from the session) and T-13-20 (map label opens the in-app floor plan, `mapPath` is only tested for blank) are applied as planned.

## Notes for 13-08

- Dashboard is complete: header, banners, KPI strip, PushOptInCard, Recommendations, Current loan, Book request, Print service, Recent borrowing, Latest update, QR pass, Live campus status, Clearance status, Announcement.
- `repository.dashboard` carries occupancy, nextClosure, announcement and hasMapPath; `profile.seatCapacity` is still parsed in the DTO but unused (the web does not show it).
- `onNavigateToBookDetail`, `onNavigateToClearance`, `onNavigateToSchedule` were added to `DashboardOverviewScreen` with defaults.
- `occupancyPercent` lives alone in `data/DashboardSummary.kt`; file name is now a misnomer, safe to rename or move later.
- The recommendation Borrow adds only to the local cart; no server write happens from the dashboard.

## Self-Check: PASSED

Created files present (DashboardStatusCards.kt, DashboardRecommendations.kt); `LibraryPulseCards.kt` absent; commits 0476677, 6c88474 and 1254b13 are ancestors of HEAD; `commits: 3` measured from the ledger.
