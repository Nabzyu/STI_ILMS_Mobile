---
phase: 13-screen-content-and-live-status-parity
plan: 06
subsystem: dashboard
tags: [android, compose, dashboard, polling, web-parity]

requires:
  - phase: 13-02
    provides: LiveRefresh, formatManilaTime12
  - phase: 13-03
    provides: formatPeso
  - phase: 13-05
    provides: repository.cart, DashboardScreen.kt held at 800 lines
provides:
  - network/dto UserDashboardDto with the web's full GET api/v1/dashboard payload
  - data/DashboardData.kt (DashboardData models, toDashboardData, limitNote, reservationNote, unreadNote, finesNote, firstName, dashboardSubtitle, todayChip, manilaToday)
  - repository.dashboard, dashboardError, loadDashboard() (tracked, keeps last data on failure), applyPreviewDashboard
  - DashboardHeader, DashboardKpiStrip, CurrentLoanCard, BookRequestCard, PrintServiceCard, RecentBorrowingCard, LatestUpdateCard
  - Rebuilt DashboardOverviewScreen (5 s foreground refresh, D-03 states) for students and faculty alike
affects: [13-07, 13-08]

requirements-completed: [UIX-01, VER-03]

actuals:
  tokens: 14350
  tasks: 3
  commits: 3
plan_head_before: c8e5b7bc2329c2d606ad177af2c51ee5efbb53f3
plan_head_after: 172a41b837d99409710baf1c23f3b896b0b2ec2d

tech-stack:
  added: []
  patterns:
    - "One GET feeds both the new dashboard state and the old dashboardSummary until 13-07 removes the summary"
    - "Dashboard polling is skipped while signed out, so previews and the login screen send no request"

key-files:
  created:
    - app/src/main/java/data/DashboardData.kt
    - app/src/main/java/dashboard/overview/DashboardHeader.kt
    - app/src/main/java/dashboard/overview/DashboardTaskCards.kt
    - app/src/test/java/com/example/stismartlib/DashboardParityTest.kt
  modified:
    - app/src/main/java/network/dto/LibraryDtos.kt
    - app/src/main/java/data/DashboardListsRepository.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt
    - app/src/main/java/dashboard/DashboardScreen.kt
    - app/src/main/java/ui/preview/PreviewScaffold.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt
    - app/src/main/java/ui/preview/ParityPreviews.kt

key-decisions:
  - "PushOptInCard stays below the KPI strip: push is an app feature from Phase 10 and the web has none to mirror"
  - "The web's violet tone for Requests & reservations maps to the app's Info tone"
  - "Latest update shows the notification's title and message only, as the web does (the plan also listed a type and date line the web does not print)"
  - "loadDashboardSummary() is removed now (nothing called it after the faculty branch went); 13-07 only has the remaining summary path to delete"

duration: about 40min
completed: 2026-12-10
status: complete
---

# Phase 13 Plan 06: Dashboard parity Summary

The dashboard now reads the web's whole payload, shows its header, KPI strip and five task cards in its words for students and faculty alike, and refreshes every 5 s while the screen is in the foreground.

## Tasks and commits

| Task | Commit | What |
|------|--------|------|
| 1 (tracer) | bf584bd | Full `UserDashboardDto`; `DashboardData` and the web's text helpers; `loadDashboard()` through `auth.tracked` (keeps last data on failure, one reply also fills the old summary); `DashboardHeader` and `DashboardKpiStrip`; 5 s `LiveRefresh`; loading, "Dashboard unavailable" + Try again, error banner over last data; 9 `DashboardParityTest` cases |
| 2 | 5aa30b4 | Five task cards; hero, carousel, pill tabs, QuickStat, Recommended row, FacultyOverview and old printing card removed; overview screen 531 to 153 lines; routes wired (cart, my books, fines, reservations, history, printing, notifications) |
| 3 | 172a41b | Synthetic preview seed, four student/faculty light/dark previews, emulator pass |

Tracer gate: Task 1's verify (DashboardParityTest, DashboardSummaryTest, RefreshStudentDataTest, LogoutClearsStateTest plus assembleDebug) passed before Task 2 started.

## Test results

`./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug`: BUILD SUCCESSFUL. Debug 569 tests, Release 569, 0 failures, 0 errors (baseline 560 + 9). `DashboardParityTest` 9: full payload, partial payload, KPI notes, greeting, subtitles, today chip, failure keeps last data, student and faculty share one payload, late reply after sign-out dropped. `LogoutClearsStateTest` (reflection guard) passes with the two new state fields.

DashboardScreen.kt: 800 lines before, 784 after (the overview call went from 27 lines to 14).

## Emulator check (Pixel_5, no sign-in, PreviewActivity)

Shots in `build/uishots/13-06/` (12 PNGs, top, scrolled and bottom per preview). Checked:
- Student light and dark: "Student workspace" and "BSIT" chips, green "Open · 8:00 AM – 5:00 PM", "Good day, Test!", the student subtitle with the curly apostrophe, four buttons, KPI tiles ("1 slot remaining", "Active in queue", "Needs review" with amber edge, "Settle before borrowing" with red edge and ₱25.00), then Current loan, Book request (Queue position #2, pending chip), Print service (file, copies, queued chip, ₱12.50), Recent borrowing, Latest update (amber eyebrow while unread), then the old occupancy, announcement and hours cards.
- Faculty light and dark: "Faculty workspace", no program chip, the faculty subtitle, "No fixed borrowing limit", ₱0.00 "All settled" in green, and the print card shows.
- First capture showed staggered KPI tiles and uneven button heights; fixed with equal-height rows and recaptured.

Reset: `pm clear com.example.stismartlib` printed Success, `run-as ... ls shared_prefs` reported no such directory, emulator stopped with `emu kill`. `graphify update .` ran after the last code change.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 2 - Missing critical functionality] Polling only while signed in**
- **Found during:** Task 3 (emulator pass)
- **Issue:** `LiveRefresh` in the screen would fire `GET api/v1/dashboard` from previews and any signed-out state, which means unauthenticated requests to production.
- **Fix:** wrapped the call in `if (repository.session.isAuthenticated)`.
- **Files modified:** DashboardOverviewScreen.kt
- **Commit:** 172a41b

**2. [Rule 1 - Bug] KPI tiles and header buttons uneven heights**
- **Found during:** Task 3 screenshots
- **Fix:** `IntrinsicSize.Min` rows with `fillMaxHeight()` children.
- **Files modified:** DashboardHeader.kt
- **Commit:** 172a41b

### Plan departures

- `applyPreviewDashboard` (repository and facade) landed in Task 1's commit, not Task 3's, because the preview seed needed it only later but it sat naturally beside the other state. Task 3 therefore touched PreviewScaffold, ParityPreviews, DashboardHeader and DashboardOverviewScreen.
- `loadDashboardSummary()` removed in Task 1 (unused once the faculty branch went) instead of waiting for 13-07.
- `onNavigateToBorrowProcess` and `onLogout` dropped from `DashboardOverviewScreen` (nothing needs them). `onNavigateToAttendance` stays with a default for 13-07's QR pass; it is unused in this plan.
- Latest update card omits the "type · date" line the plan listed, to match the web, which prints title and message only.
- Recent borrowing shows at most four rows per the plan; the web prints whatever the server sends.
- Acceptance count `grep -cE 'dashboard = null|dashboardError = null'` prints 2, not 3 or more: the two resets in `clear()` are the only literal matches. The reflection test `LogoutClearsStateTest` proves both are reset.
- The red phase of the Task 1 tests was not observed separately; the tests were written before the code but first run after it.

## Known Stubs

None. The old `LibraryPulseCards` and `LibraryHoursCard` stay below Latest update until 13-07 replaces them (intentional, named in the plan).

## Notes for 13-07 and 13-08

- `loadDashboardSummary()` is already gone. Delete the rest of the summary path as 13-07 lists, including the `dashboardSummary = dto.toSummary()` line in `loadDashboard`.
- `DashboardData` already carries `recommendations`, `counts.clearanceStatus`, `clearanceComputedStatus`, `clearanceDeadlineAt` and the schedule days. The DTO also parses `profile.seatCapacity`, `mapPath` and `nextClosure`, which are not mapped into `DashboardData` yet.
- Card order in `DashboardOverviewScreen`: header, notices, KPI strip, PushOptInCard, Current loan, Book request, Print service, Recent borrowing, Latest update; 13-07 adds recommendations before Current loan and the right-column cards after Latest update.
- DashboardScreen.kt is at 784 lines; the overview call there is compact (`val nav = dashboardNavController`).
- The preview seed lives in `PreviewScaffold.kt` (`previewDashboard(userType)`), applied by `PreviewApp` when `seedSampleData` is true.

## Self-Check: PASSED

Created files present (DashboardData.kt, DashboardHeader.kt, DashboardTaskCards.kt, DashboardParityTest.kt); commits bf584bd, 5aa30b4 and 172a41b are ancestors of HEAD; `commits: 3` measured from the ledger.
