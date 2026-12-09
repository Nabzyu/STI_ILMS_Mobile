---
phase: 14-borrowing-reservations-and-clearance-actions
plan: 03
subsystem: reservations
tags: [android, compose, reservations, borrowing-schedules, parallel-load, dialogs, testing]

# Dependency graph
requires:
  - phase: 14-borrowing-reservations-and-clearance-actions
    provides: Plan 14-01 borrowing-schedule DTOs, Retrofit endpoints, CatalogRepository loadBorrowingSchedules/cancelBorrowingSchedule, and LibraryDates formatPickupDateLabel/formatDateTimeOrDate/parseServerInstant; Plan 14-02 BookDetail navigation to ReserveBook
provides:
  - Extended ReservationItemDto and Reservation domain model with coverImagePath/coverImageUrl, scheduledPickupDate, waitingExpiresAt, accessionNumber, isActiveRequest, and isHistoryRequest
  - Full ISO timestamp preservation in CatalogRepository.loadReservations() and positive-Int guard in cancelReservation()
  - BorrowingSchedulesSection.kt with visibleBorrowingSchedules filter, CancelActionState, runCancelAction, LazyListScope.borrowingSchedulesItems, and non-dismissible CancelScheduleDialog
  - Upgraded ReserveBookScreen.kt matching StudentReservations.tsx and BorrowingSchedules.tsx verbatim (stacked Scheduled borrowing, independent parallel refresh, Active requests / Request history ElmsPillTab, full card metadata, collapsible Request history timeline, View location button, and non-dismissible CancelRequestDialog)
  - DashboardScreen.kt onViewLocation navigation wiring to DashboardRoute.BookLocation.create(titleId)
  - ReservationsParityTest.kt (8 fake-API JVM unit tests covering DTO/ISO decoding, schedule visibility filter, Active/History partitioning, Manila waiting expiry formatting, independent parallel load errors, cancel error surfacing, reloadAfterWrite, and late-load-after-logout safety)
affects:
  - 14-06-PLAN (seeded Light/Dark/1.3x font scale previews and Pixel_5 emulator visual verification for ReserveBookScreen and BorrowingSchedulesSection)
  - 17-floor-plan-map (View location button on ReserveBookScreen automatically inherits interactive floor-plan shelf highlight via DashboardRoute.BookLocation)

actuals:
  tokens: 17736
  tasks: 2
  commits: 3
plan_head_before: ee2e17958bdb5d279eedbd9365af50d24882e35f
plan_head_after: bb6597278de7a6484ce17ad8687e89bffa807dca

tech-stack:
  added: []
  patterns:
    - "loadRequestsAndSchedulesInParallel runs loadBorrowingSchedules and loadReservations concurrently in coroutineScope, catching per-branch Exception while always rethrowing CancellationException and throwing only if both fail"
    - "CancelActionState + runCancelAction keeps both CancelScheduleDialog and CancelRequestDialog open and non-dismissible while busy and surfaces sanitized userFacingMessage errors inline instead of swallowing failures"
    - "formatWaitingExpiryDate parses full ISO waitingExpiresAt instants in Asia/Manila before calling formatDateMedium while falling back cleanly for 10-char ISO dates"

key-files:
  created:
    - app/src/main/java/dashboard/reserve/BorrowingSchedulesSection.kt
    - app/src/test/java/com/example/stismartlib/ReservationsParityTest.kt
  modified:
    - app/src/main/java/network/dto/LibraryDtos.kt
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/data/CatalogRepository.kt
    - app/src/main/java/dashboard/reserve/ReserveBookScreen.kt
    - app/src/main/java/dashboard/DashboardScreen.kt

key-decisions:
  - "Converted waitingExpiresAt ISO timestamps in Asia/Manila via formatWaitingExpiryDate(raw) before formatDateMedium so ISO timestamps like 2026-12-16T18:00:00.000Z render as Manila medium dates (Dec 17, 2026) instead of falling back to raw ISO text"
  - "Guarded ReserveBookScreen LaunchedEffect(Unit) parallel load with repository.session.isAuthenticated so Compose/PreviewActivity previews render seeded data cleanly without firing network calls"
  - "Matched BorrowingSchedules.tsx:138 verbatim ('Confirm cancellation' / 'Cancelling…') inside CancelScheduleDialog while keeping 'Cancel schedule' on the card button and 'Cancel request' on both request card and CancelRequestDialog"

patterns-established:
  - "Shared CancelActionState + runCancelAction helper in dashboard/reserve/ handles busy state, CancellationException rethrow, and sanitized inline error surfacing for destructive confirmation dialogs"
  - "Prefixed LazyColumn item keys ('schedule-{id}', 'request-{id}') prevent key collisions when stacking BorrowingSchedulesSection above Requests & reservations"

requirements-completed: [BRW-02, BRW-03]

coverage:
  - id: D1
    description: "ReservationItemDto & Reservation full field decoding, coverImageUrl mapping, preserved ISO timestamps, and positive-Int cancelReservation validation"
    requirement: "BRW-03"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/ReservationsParityTest.kt#reservationDtoDecodesAllNewFieldsAndPreservesIsoTimestamps"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/ReservationsParityTest.kt#reservationCancelErrorIsSurfacedNotSwallowed"
        status: pass
    human_judgment: false
  - id: D2
    description: "BorrowingSchedulesSection stacked above Requests & reservations (prepared filtered out, hidden when empty and no error) with independent parallel loading and non-dismissible CancelScheduleDialog"
    requirement: "BRW-02"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/ReservationsParityTest.kt#visibleSchedulesFilterHidesPreparedAndShowsScheduledUnfulfilledCancelled"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/ReservationsParityTest.kt#parallelLoadIsolatesIndependentErrors"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/ReservationsParityTest.kt#cancelScheduleActionSurfacesSanitizedErrorAndReloadsOnSuccess"
        status: pass
    human_judgment: false
  - id: D3
    description: "Full Requests & reservations card parity (Active/History tabs, cover thumbnail, queue position, scheduled pickup, pickup deadline in Philippine time, waiting expiry, assigned copy, collapsible Request history, View location navigation, and non-dismissible CancelRequestDialog)"
    requirement: "BRW-03"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/ReservationsParityTest.kt#activeAndHistoryPartitioning"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/ReservationsParityTest.kt#reservationCancelFailedReloadStillSucceeds"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/ReservationsParityTest.kt#lateReservationLoadAfterLogoutWritesNothing"
        status: pass
      - kind: other
        ref: "./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug --console=plain"
        status: pass
    human_judgment: true
    rationale: "Visual layout of stacked Scheduled borrowing cards, Active/History ElmsPillTab row, ReservationCard metadata/collapsible history, and Cancel dialogs in light/dark/1.3x font scale requires Pixel_5 emulator check (planned in Plan 14-06)"

duration: 10min
completed: 2026-12-09
status: complete
---

# Phase 14 Plan 03: Requests & Reservations Parity Summary

**Full web parity on `ReserveBookScreen` with stacked `"Scheduled borrowing"` section, independent parallel loading, `"Active requests"` / `"Request history"` pill tabs, full reservation metadata + `"View location"` navigation, and non-dismissible cancel dialogs that surface sanitized errors via `runCancelAction`.**

## Performance

- **Duration:** 10 min
- **Started:** 2026-12-09T20:09:49Z
- **Completed:** 2026-12-09T20:19:51Z
- **Tasks:** 2
- **Files modified:** 7 (2 created, 5 modified)

_Note on `actuals.commits`: `git rev-list --count ee2e179..bb65972` measures 3 commits because an unrelated concurrent docs commit (`ac24714 docs(13): create phase 13 plans`) landed between Task 1 (`e033ffb`) and Task 2 (`bb65972`). `actuals.tokens` (17,736) measures only Plan 14-03's 2 task commits._

## Accomplishments
- Extended `ReservationItemDto` and `Reservation` with `coverImagePath`/`coverImageUrl`, `scheduledPickupDate`, `waitingExpiresAt`, `accessionNumber`, `isActiveRequest`, and `isHistoryRequest`, preserving full ISO timestamps in `CatalogRepository.loadReservations()` and enforcing a positive-Int guard in `cancelReservation()`.
- Created `BorrowingSchedulesSection.kt` providing `visibleBorrowingSchedules()` (filtering out `prepared` schedules), `CancelActionState`, `runCancelAction()` (sanitized errors + `CancellationException` rethrow), `LazyListScope.borrowingSchedulesItems()` (hidden when empty with no error, exact `BorrowingSchedules.tsx` copy), and non-dismissible `CancelScheduleDialog` (`"Cancel this schedule?"`, `"Keep schedule"`, `"Confirm cancellation"` / `"Cancelling…"`).
- Upgraded `ReserveBookScreen.kt` to match `StudentReservations.tsx` verbatim: `"Requests & reservations"` header, stacked `"Scheduled borrowing"`, independent parallel loading (`loadRequestsAndSchedulesInParallel`) on open and pull-to-refresh, scrollable `"Active requests"` / `"Request history"` `ElmsPillTab`s with counts, `BookCoverPlaceholder` thumbnails, `"Queue position #N"`, `"Scheduled pickup:"`, `"Pickup deadline: ... (Philippine time)"` / `"Pickup timer not started."`, `"Expires on ..."`, `"Assigned copy:"`, collapsible `"Request history"` timeline, `"View location"` button wired to `DashboardRoute.BookLocation.create(titleId)` in `DashboardScreen.kt`, and non-dismissible `CancelRequestDialog` replacing the old silent `runCatching` swallow.
- Created `ReservationsParityTest.kt` with 8 fake-API JVM unit tests (zero production mutations) and confirmed full debug (`483/483`) and release (`483/483`) suites plus `:app:assembleDebug` pass cleanly; ran `graphify update .`.

## Task Commits

Each task was committed atomically:

1. **Task 1 (tracer): Decode full reservation fields, stack Scheduled borrowing section, and wire parallel loading on ReserveBookScreen** - `e033ffb` (feat)
2. **Task 2: Full Requests & reservations card parity, Active/History filter, View location, and non-dismissible Cancel request dialog** - `bb65972` (feat)

## Files Created/Modified
- `app/src/main/java/network/dto/LibraryDtos.kt` - Added `coverImagePath`, `scheduledPickupDate`, `waitingExpiresAt`, and `accessionNumber` nullable defaults to `ReservationItemDto`.
- `app/src/main/java/data/models/LibraryModels.kt` - Added `scheduledPickupDate`, `waitingExpiresAt`, `accessionNumber`, `isActiveRequest`, and `isHistoryRequest` to `Reservation`.
- `app/src/main/java/data/CatalogRepository.kt` - Mapped `coverImageUrl`, new reservation fields, and preserved full ISO timestamps in `loadReservations()`; added `> 0` Int guard in `cancelReservation()`.
- `app/src/main/java/dashboard/reserve/BorrowingSchedulesSection.kt` - New composable section (`borrowingSchedulesItems`), `visibleBorrowingSchedules`, `CancelActionState`, `runCancelAction`, and non-dismissible `CancelScheduleDialog`.
- `app/src/main/java/dashboard/reserve/ReserveBookScreen.kt` - Added `loadRequestsAndSchedulesInParallel`, `partitionReservations`, `formatWaitingExpiryDate`, stacked `borrowingSchedulesItems`, Active/History `ElmsPillTab`, full web `ReservationCard`, collapsible `Request history`, `"View location"`, and non-dismissible `CancelRequestDialog`.
- `app/src/main/java/dashboard/DashboardScreen.kt` - Wired `onViewLocation` on `ReserveBookScreen` to `DashboardRoute.BookLocation.create(titleId)`.
- `app/src/test/java/com/example/stismartlib/ReservationsParityTest.kt` - Added 8 fake-API JVM unit tests covering DTO/ISO decoding, schedule filter, Active/History partitioning, Manila waiting expiry formatting, independent parallel error isolation, schedule & reservation cancel error surfacing, `reloadAfterWrite`, and late-load-after-logout safety.

## Decisions Made
- Added `formatWaitingExpiryDate(raw)` in `ReserveBookScreen.kt` to convert full ISO `waitingExpiresAt` instants in `Asia/Manila` before calling `formatDateMedium`, because `formatDateMedium` alone only parses 10-char `yyyy-MM-dd` dates and would otherwise fall back to raw ISO text.
- Guarded `ReserveBookScreen`'s `LaunchedEffect(Unit)` parallel loader with `repository.session.isAuthenticated` so Compose / `PreviewActivity` previews render seeded data without firing unauthenticated network requests.
- Used `Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp))` for the Active/History `ElmsPillTab` strip and vertically stacked `"View location"` / `"Cancel request"` `PortalButton`s (matching `StudentReservations.tsx:42`) so labels remain unclipped at `1.3x` font scale.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed ISO timestamp formatting for `waitingExpiresAt`**
- **Found during:** Task 2 (`ReserveBookScreen.kt` implementation)
- **Issue:** Plan specified `formatDateMedium(reservation.waitingExpiresAt)`, while `loadReservations()` preserves full ISO timestamps (e.g. `2026-12-16T09:30:00.000Z`). `formatDateMedium` calls `LocalDate.parse(trimmed, IsoDate)`, which rejects full ISO timestamps and would have displayed raw ISO strings instead of medium dates.
- **Fix:** Added `internal fun formatWaitingExpiryDate(raw: String)` using `parseServerInstant(raw)` converted to `Asia/Manila` `LocalDate` before calling `formatDateMedium`, falling back directly to `formatDateMedium(raw)` for 10-char ISO dates, and pinned both formats in `ReservationsParityTest.activeAndHistoryPartitioning`.
- **Files modified:** `app/src/main/java/dashboard/reserve/ReserveBookScreen.kt`, `app/src/test/java/com/example/stismartlib/ReservationsParityTest.kt`
- **Verification:** `ReservationsParityTest.activeAndHistoryPartitioning` passed in both debug and release suites.
- **Committed in:** `bb65972` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (1 Rule 1 bug)
**Impact on plan:** Prevented raw ISO timestamp leak in `"Expires on ..."` metadata with zero scope creep and without modifying files outside the plan.

## Issues Encountered
- Initial mock server 500 error strings in `ReservationsParityTest` did not trigger `sanitizeApiMessage` (which checks internal keywords like `sql`, `exception`, `stack`, or 5xx codes) and `ApiClient.unwrap` maps generic 500s to `"The request could not be completed."`. Updated test fixtures to use realistic internal SQL/stack error messages and verified both API error sanitization and non-API fallback wording cleanly.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Scheduled borrowing (`BRW-01`, `BRW-02`) and Requests & reservations (`BRW-03`) are complete and verified against the fake API.
- Plan `14-04` (student lost-book reporting on `BorrowingHistoryScreen`) can proceed next, followed by Plan `14-05` (Clearance calendar & standing) and Plan `14-06` (seeded Light/Dark/1.3x emulator visual verification).

---
*Phase: 14-borrowing-reservations-and-clearance-actions*
*Completed: 2026-12-09*

## Self-Check: PASSED
