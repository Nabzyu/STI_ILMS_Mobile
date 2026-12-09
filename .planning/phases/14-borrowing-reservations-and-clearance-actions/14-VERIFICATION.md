---
phase: 14-borrowing-reservations-and-clearance-actions
verified: 2026-12-10T12:00:00Z
status: human_needed
score: 9/12 must-haves verified
covered_files:
  - ".planning/phases/14-borrowing-reservations-and-clearance-actions/14-01-PLAN.md"
  - ".planning/phases/14-borrowing-reservations-and-clearance-actions/14-01-SUMMARY.md"
  - ".planning/phases/14-borrowing-reservations-and-clearance-actions/14-02-PLAN.md"
  - ".planning/phases/14-borrowing-reservations-and-clearance-actions/14-02-SUMMARY.md"
  - ".planning/phases/14-borrowing-reservations-and-clearance-actions/14-03-PLAN.md"
  - ".planning/phases/14-borrowing-reservations-and-clearance-actions/14-03-SUMMARY.md"
  - ".planning/phases/14-borrowing-reservations-and-clearance-actions/14-04-PLAN.md"
  - ".planning/phases/14-borrowing-reservations-and-clearance-actions/14-04-SUMMARY.md"
  - ".planning/phases/14-borrowing-reservations-and-clearance-actions/14-05-PLAN.md"
  - ".planning/phases/14-borrowing-reservations-and-clearance-actions/14-05-SUMMARY.md"
  - ".planning/phases/14-borrowing-reservations-and-clearance-actions/14-06-PLAN.md"
  - ".planning/phases/14-borrowing-reservations-and-clearance-actions/14-06-SUMMARY.md"
  - "app/src/main/java/dashboard/DashboardRoute.kt"
  - "app/src/main/java/dashboard/DashboardScreen.kt"
  - "app/src/main/java/dashboard/account/ClearanceCalendarCard.kt"
  - "app/src/main/java/dashboard/account/ClearanceScreen.kt"
  - "app/src/main/java/dashboard/catalog/BookCatalogScreen.kt"
  - "app/src/main/java/dashboard/catalog/BookDetailScreen.kt"
  - "app/src/main/java/dashboard/catalog/ScheduleBorrowingSection.kt"
  - "app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt"
  - "app/src/main/java/dashboard/history/ReportLostDialog.kt"
  - "app/src/main/java/dashboard/reserve/BorrowingSchedulesSection.kt"
  - "app/src/main/java/dashboard/reserve/ReserveBookScreen.kt"
  - "app/src/main/java/data/CatalogRepository.kt"
  - "app/src/main/java/data/ClearanceSchedule.kt"
  - "app/src/main/java/data/DashboardListsRepository.kt"
  - "app/src/main/java/data/LibrarySchedule.kt"
  - "app/src/main/java/network/LibraryApi.kt"
  - "app/src/main/java/network/dto/ClearanceDtos.kt"
  - "app/src/main/java/network/dto/LibraryDtos.kt"
  - "app/src/main/java/ui/format/LibraryDates.kt"
  - "app/src/main/java/ui/preview/PreviewScaffold.kt"
  - "app/src/main/java/ui/preview/ScreenPreviews.kt"
  - "app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt"
  - "app/src/test/java/com/example/stismartlib/ClearanceScheduleTest.kt"
  - "app/src/test/java/com/example/stismartlib/LostBookReportContractTest.kt"
  - "app/src/test/java/com/example/stismartlib/ReservationsParityTest.kt"
covered_digest: "v4:sha256:2a4a311893a3107ce924335ef9063c7da989ab42a8f630e3bd7842ee5bfea92d"
behavior_unverified: 0
overrides_applied: 0
human_verification:
  - test: "Open a book's inline Schedule borrowing section, pick a date (do not save), rotate the device, then confirm; also open Report as lost on Borrowing History and rotate while the dialog is open"
    expected: "Selected pickup date and its retry UUID survive rotation (same clientRequestId on retry); the ReportLostDialog target book id and title survive rotation and the dialog is still open for the same loan"
    why_human: "Two plan truths are tagged verification: backstop (rememberSaveable survives configuration change). rememberSaveable is present in the code, but no unit test or emulator pass exercised rotation, so this cannot be shown by presence checks"
  - test: "With a dedicated test account on a non-production or approved read-only path, open GET api/v1/borrowing-schedules/dates (Book Detail > Schedule borrowing) and Requests & reservations"
    expected: "Authenticated reads succeed (available/dates returned, reservations list loads). No create/cancel/report is submitted"
    why_human: "Success criterion 1 was settled only by unauthenticated probes (every /api/v1/* path answers 401 JWT_REQUIRED, including a nonexistent control path) plus /api/health schema readiness and deployed web bundle inspection (14-RESEARCH.md, assumption A1). An authenticated read-only check is the only direct proof the routes are mounted in production. Ethan signs in; Claude must never sign in or send requests to production"
---

# Phase 14: Borrowing, Reservations and Clearance Actions Verification Report

**Phase Goal:** A student can schedule a pickup for their cart, see and cancel scheduled borrows and reservations, report a lost book from clearance and read the clearance days, the way the web allows
**Verified:** 2026-12-10
**Status:** human_needed
**Re-verification:** No, initial verification

Note on the goal wording: the roadmap Success Criteria (as amended by D-01 and D-05) are the contract. Scheduling is per book from Book Detail or the Catalog calendar shortcut, not from Cart. The report-lost action lives on Borrowing History; Clearance links to it and shows staff-confirmed charges.

## Goal Achievement

### Observable Truths (ROADMAP Success Criteria first)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| SC1 | Before building, read-only checks confirm production mounts the schedule, reservation and lost-book routes | ? UNCERTAIN (WARNING) | `14-RESEARCH.md` lines 99-143 record unauthenticated probes of all 9 routes plus a negative control and wrong-method control (all 401 JWT_REQUIRED, so the probes alone prove nothing about mounting), corroborated by `/api/health` `databaseSchema.ready: true` and the deployed web bundle. Assumption A1 explicitly leaves the authenticated read unconfirmed. Routes are declared in `LibraryApi.kt` lines 161, 197-214, 292, 348. Routed to human item 2 |
| SC2 | From Book Detail or the Catalog calendar shortcut, pick an open pickup date the server offers and schedule the borrow; date shows where the web shows it, with Cancel where allowed | ✓ VERIFIED | `BookDetailScreen.kt:202-218` renders "Schedule borrowing" when `totalCopies > 0`; `BookCatalogScreen.kt:355-362` renders the `Lucide.CalendarDays` shortcut, calling `onScheduleClick`, wired in `DashboardScreen.kt:618-621` to `BookDetail.create(id, scheduleOnOpen = true)` and read back at `DashboardScreen.kt:644`. `ScheduleBorrowingSection.kt` loads `loadBorrowingScheduleDates()` (no client truncation, `CatalogRepository.kt:252`), restricts submit to `selectedDate in dates`, posts `{titleId, pickupDate, clientRequestId}` via `createBorrowingSchedule` (`CatalogRepository.kt:274`) with a UUID reused per (titleId, date) through `nextScheduleRequestId`. `BorrowingSchedulesSection.kt` shows the date as "Preferred pickup" with "Cancel schedule" only when `isPending`. Cart is untouched. Tests: `createSchedulePostsExactBodyAndReusesClientRequestId`, `datesEndpointParsesAvailableDatesAndSemesterEnd`, `formatPickupDateLabelFormatsExactIsoDateWithoutDayShift` pass |
| SC3 | Reservations show queue position, and Cancel where `StudentReservations` offers it | ✓ VERIFIED | `ReserveBookScreen.kt:445` "Queue position #N" (gated by `showsQueuePosition`, which excludes cart handover), Active/Request history tabs, "Scheduled pickup", "Pickup deadline ... (Philippine time)", "Assigned copy", "View location" (lines 283-578). "Cancel request" opens non-dismissible-while-busy dialog (lines 339-372); `runCancelAction` surfaces sanitized errors and rethrows `CancellationException`; `cancelReservation` validates id > 0 and uses `reloadAfterWrite` (`CatalogRepository.kt:406-411`). Tests `reservationCancelErrorIsSurfacedNotSwallowed`, `reservationCancelFailedReloadStillSucceeds`, `activeAndHistoryPartitioning` pass |
| SC4 | From Borrowing History a student reports a borrowed or overdue book as lost via a confirm step matching `ReportLostDialog`; Clearance links "View active loans" and shows staff-confirmed unpaid replacement charges; Clearance shows clearance days like `ClearanceCalendar` | ✓ VERIFIED | `BorrowingHistoryScreen.kt:355-358` "Report as lost" gated by `canReportLost` (`LibraryModels.kt:72`, Borrowed/Overdue and blank `lostReportStatus`); `ReportLostDialog.kt` copy matches plan ("Report this book as lost?", "Keep book record", "Submit lost report" / "Submitting…", non-dismissible while busy). `reportLostBook` (`DashboardListsRepository.kt:417-437`) validates id, posts to `clearance/lost-books/{id}/report`, sets Pending under `sessionWriteLock` only if still the same account, then three `reloadAfterWrite` reloads. `ClearanceScreen.kt` has `ClearanceCalendarCard` (line 191), "View active loans" (282), "View fines" (384), 3 stat cards, override card. `toClearanceStanding` filters to Confirmed + Unpaid + Quoted/Book Price (`DashboardListsRepository.kt:569-571`, 658). `ClearanceCalendarCard.kt` renders "Your clearance schedule", "{group} · Philippine time", Opens:/Closes:, Upcoming/Open/Closed badges, deadline and empty fallbacks verbatim; `clearanceWindowStatus` is offset-safe. No `ConfirmLossDialog` or `/admin/` references anywhere in `app/src/main`. Tests in `LostBookReportContractTest`, `ClearanceScheduleTest`, `ClearanceDtoParsingTest` pass |
| SC5 | Scheduled borrows, cancels and lost-book reports verified against the fake API only | ✓ VERIFIED | All three contract test classes route through `ApiClient.apiOverride = routedLibraryApi(...)` with `FakeSessionStore`; visual verification used seeded `PreviewActivity` only (`14-VALIDATION.md` record: "No sign-in, no credentials, no request to production"). I sent no request to production |

### Plan must-haves not covered by the roadmap criteria

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| P1 | Edge precision: ISO date formatted without timezone day-shift; `parseServerInstant` handles `Z` and `+08:00`; titleId/scheduleId must be positive Int before network; `outstandingBalance` decodes Double | ✓ VERIFIED | `rejectsNonPositiveTitleIdAndScheduleIdWithoutNetworkCall`, `formatPickupDateLabelFormatsExactIsoDateWithoutDayShift` pass; guards seen at `CatalogRepository.kt:278, 295` |
| P2 | Edge concurrency: loaders go through `auth.tracked`, writes guarded by `isStillSignedInAs` under `sessionWriteLock`, `reloadAfterWrite` after writes, logout clears `borrowingSchedules`, `borrowingSchedulesError`, `cartOutstandingBalance` | ✓ VERIFIED | `CatalogRepository.kt:213-248, 261-309, 421-428`; `lateBorrowingSchedulesReplyAfterLogoutIsDropped`, `lateReservationLoadAfterLogoutWritesNothing`, `reportLostBookLateReplyAfterLogoutWritesNothing`, `LogoutClearsStateTest` pass (targeted run, BUILD SUCCESSFUL) |
| P3 | Guards: 2-pending limit, duplicate precedence, closed library, unpaid balance (including lost-book charge fallback), `totalCopies == 0` hides triggers | ✓ VERIFIED | `ScheduleBorrowingSection.kt` (`duplicate`, `limitReached`, `hasUnpaidSchedulingBalance`, `scheduleBlockReason`); `loadCartState` on open in both screens (`BookCatalogScreen.kt:109`, `BookDetailScreen.kt:76`); tests `duplicateAndLimitReachedGuards`, `computeLibraryClosedNowBoundaries`, `scheduleBlockedReasonAndBalanceFallback`, `loadCartStateOutstandingBalanceBlocksSchedulingEvenWithEmptyFinesAndCart` |
| P4 | Parallel load of schedules and reservations with independent errors | ✓ VERIFIED | `loadRequestsAndSchedulesInParallel` (`ReserveBookScreen.kt:101-127`); test `parallelLoadIsolatesIndependentErrors` |
| P5 | Selected pickup date and UUID survive rotation (`verification: backstop`) | ? UNCERTAIN (WARNING) | `rememberSaveable` keys `savedSelectedDate`, `keyDate`, `keyValue` exist (`ScheduleBorrowingSection.kt`), but no test or emulator step exercises rotation. Routed to human item 1 |
| P6 | Open `ReportLostDialog` target survives rotation (`verification: backstop`) | ? UNCERTAIN (WARNING) | `rememberSaveable` `lostTargetId`/`lostTargetTitle` at `BorrowingHistoryScreen.kt:82-83`; not exercised. Routed to human item 1 |
| P7 | Seeded Light/Dark previews for every Phase 14 screen and dialog; emulator checks in light, dark, 1.3x font; no production traffic | ✓ VERIFIED (record) | Previews present in `ScreenPreviews.kt`/`PreviewScaffold.kt`; `14-VALIDATION.md` "Emulator Visual Verification Record" lists inspected captures and three dark-mode fixes (commit `980777a`). Not re-driven on a device by me; accepted as the recorded visual evidence |

**Score:** 9/12 truths verified (SC2-SC5, P1-P4, P7); 3 uncertain (SC1 route-mount proof, P5 and P6 rotation backstops), 0 present-but-behavior-unverified. All uncertain items are routed to the two human items above.

Prohibitions (judgment tier unless noted):
- No scheduling/cancel/report mutation sent to production: held for tests and previews (SC5). Flag: autonomous LLM-judge verdict, not authoritative; human review recommended.
- No late reply may overwrite another account's state: backed by tests (P2).
- No pickup date outside the server array or client truncation: `canReview` requires `selectedDate in dates`; dates list is only trimmed/filtered for blanks (`CatalogRepository.kt:254-258`).
- No staff-only `ConfirmLossDialog`/admin endpoints in the app: grep of `app/src/main` finds none.
- Cancel dialogs not dismissible while in flight and errors not swallowed: confirmed in code and tests.

### Required Artifacts

| Artifact | Status | Details |
|----------|--------|---------|
| `dashboard/catalog/ScheduleBorrowingSection.kt` (512 lines) | ✓ VERIFIED | Substantive, wired into `BookDetailScreen`, data flows from `LibraryApi` |
| `network/LibraryApi.kt` schedule/cart-state/lost-book calls | ✓ VERIFIED | Lines 203-214, 292, 348 |
| `ui/format/LibraryDates.kt` | ✓ VERIFIED | `formatPickupDateLabel`, `parseServerInstant` used by schedule and clearance code |
| `data/LibrarySchedule.kt` | ✓ VERIFIED | `computeLibraryClosedNow` with boundary test |
| `dashboard/DashboardRoute.kt` | ✓ VERIFIED | `book_detail/{bookId}?schedule={schedule}` |
| `dashboard/reserve/BorrowingSchedulesSection.kt`, `ReserveBookScreen.kt` | ✓ VERIFIED | Wired (`borrowingSchedulesItems`, dialogs) |
| `dashboard/history/ReportLostDialog.kt` | ✓ VERIFIED | Hosted by `BorrowingHistoryScreen` |
| `dashboard/account/ClearanceCalendarCard.kt`, `data/ClearanceSchedule.kt`, `network/dto/ClearanceDtos.kt` | ✓ VERIFIED | Wired into `ClearanceScreen` |
| `ui/preview/PreviewScaffold.kt`, `ScreenPreviews.kt` | ✓ VERIFIED | Seeded Phase 14 fixtures and Light/Dark previews |
| Test classes (Borrowing 702, Reservations 448, LostBook 306 lines) | ✓ VERIFIED | Exist and pass |

`verify.artifacts`: 18/18 passed across the six plans.

### Key Link Verification

`verify.key-links`: 14/15 reported verified. The single miss is plan 02's `BookCatalogScreen.kt -> DashboardRoute.kt` pattern `BookDetail\.create\(`. This is a plan-pattern mismatch, not a broken link: the catalog calls `onScheduleClick(book.id)` and `DashboardScreen.kt:618-621` performs `DashboardRoute.BookDetail.create(it, scheduleOnOpen = true)`. Verified manually as WIRED.

### Data-Flow Trace (Level 4)

| Artifact | Data | Source | Real data | Status |
|----------|------|--------|-----------|--------|
| ScheduleBorrowingSection | `dates`, `pendingSchedules` | `GET borrowing-schedules/dates`, `GET borrowing-schedules` via `CatalogRepository` | Yes | ✓ FLOWING |
| ReserveBookScreen | schedules, reservations | `loadBorrowingSchedules`, `loadReservations` (Retrofit) | Yes | ✓ FLOWING |
| ClearanceScreen / CalendarCard | `standing.schedule.windows`, charges | `clearanceMe()` mapped in `toClearanceStanding` | Yes | ✓ FLOWING |
| BorrowingHistoryScreen report action | `lostReportStatus` | server history plus optimistic Pending then reload | Yes | ✓ FLOWING |

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Phase 14 contract tests + logout-clear guard | `./gradlew :app:testDebugUnitTest --tests BorrowingScheduleContractTest --tests ReservationsParityTest --tests LostBookReportContractTest --tests ClearanceScheduleTest --tests ClearanceDtoParsingTest --tests LogoutClearsStateTest` | BUILD SUCCESSFUL | ✓ PASS |
| Full debug + release suites (493 each) and `assembleDebug` | not re-run; reported by the orchestrator and `14-VALIDATION.md` | per record | accepted, not independently re-run |

### Probe Execution

Step 7c skipped: Phase 14 declares no `probe-*.sh` scripts.

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|-------------|--------|----------|
| BRW-01 | 14-01, 14-02, 14-06 | Schedule borrowing from Book Detail or Catalog calendar shortcut, server-offered open dates | ✓ SATISFIED | SC2, P1, P3 |
| BRW-02 | 14-01, 14-02, 14-03, 14-06 | Scheduled borrow shows its date and can be cancelled where the web allows | ✓ SATISFIED | SC2, `BorrowingSchedulesSection.kt`, `cancelBorrowingScheduleUpdatesOptimisticallyAndReloadsSafely` |
| BRW-03 | 14-03, 14-06 | Reservations show queue position and allow cancel | ✓ SATISFIED | SC3 |
| CLR-01 | 14-01, 14-04, 14-05, 14-06 | Report lost from Borrowing History; staff-confirmed charges on Clearance | ✓ SATISFIED | SC4 |
| CLR-02 | 14-05, 14-06 | Clearance days shown like `ClearanceCalendar` | ✓ SATISFIED | SC4 |

All five IDs appear in PLAN frontmatter and in REQUIREMENTS.md (lines 133-140, traceability 274-278, marked Complete). No orphaned Phase 14 requirements. Wording was amended to D-01 and D-05 in both REQUIREMENTS.md and ROADMAP.md.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| `ui/preview/PreviewScaffold.kt` | 422 | `"02000XXXXXX"` placeholder school ID | ℹ️ Info | A masked sample ID in preview data, not a debt marker |

No TBD/FIXME/TODO/HACK markers, no raw `Color(0x...)` literals, no `!!`-style stubs in the phase-modified files. ℹ️ The plan describes the schedule confirm dialog as "non-dismissible"; the code blocks dismissal only while busy (`ScheduleBorrowingSection.kt`, `ConfirmScheduledPickupDialog`), which matches the cancel and report dialogs and is not a defect.

### Human Verification Required

#### 1. Rotation survival (two backstop truths)

**Test:** In a seeded/dev build, open Schedule borrowing, pick a date, rotate; then open Report as lost and rotate with the dialog open.
**Expected:** Date and retry UUID persist; the lost-report dialog reopens for the same loan.
**Why human:** `verification: backstop` truths, no test or emulator pass covers configuration change.

#### 2. Authenticated production route mount (SC1 residual, read-only)

**Test:** Ethan signs in with the dedicated test account and opens Book Detail > Schedule borrowing and Requests & reservations. Do not save, cancel or report anything.
**Expected:** Pickup dates and reservations load without "Route not found".
**Why human:** Unauthenticated probes cannot distinguish a mounted route from a missing one (all return 401). Claude must not sign in or call production.

### Gaps Summary

No blocking gaps. All code for BRW-01, BRW-02, BRW-03, CLR-01 and CLR-02 exists, is substantive, wired and data-flowing, and the fake-API contract tests pass. The phase is held at `human_needed` only because two items cannot be proven from the codebase: rotation persistence (backstop truths) and an authenticated production confirmation that the three route groups are mounted.

---

_Verified: 2026-12-10_
_Verifier: Claude (gsd-verifier)_
