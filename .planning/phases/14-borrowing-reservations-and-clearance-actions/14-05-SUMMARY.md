---
phase: 14-borrowing-reservations-and-clearance-actions
plan: 05
subsystem: clearance-calendar-and-standing
tags: [android, compose, clearance, calendar, currency, dto, navigation, testing]

# Dependency graph
requires:
  - phase: 14-borrowing-reservations-and-clearance-actions
    provides: Plan 14-01 offset-safe parseServerInstant and formatDateTimeOrDate in LibraryDates.kt; Plan 14-04 BorrowingHistoryScreen student lost-book reporting flow linked from ClearanceScreen
provides:
  - Fixed ClearanceSummaryDto.unpaidOverdueFines (Double?) and ClearanceStanding.unpaidOverdueFines (Double) preventing Gson crashes on fractional PHP overdue fines, with PreviewScaffold and LibraryRepositoryFacadeTest aligned to 0.0
  - Extended ClearanceDtos.kt and LibraryModels.kt for multi-window ClearanceSchedule (group, windows[]), ClearanceOverride (appliedBy, appliedAt), fine overdueUnits/rate/notes, loan transactionId/accessionNumber/overdueHours, and lost-book verifiedAt
  - Updated ClearanceSchedule.kt with ClearanceWindowStatus (Upcoming/Open/Closed), offset-safe clearanceWindowStatus, and verbatim web empty-schedule fallback copy
  - Fixed DashboardListsRepository.toClearanceStanding to include both Quoted and Book Price (case-insensitive) Confirmed+Unpaid lost-book charges and preserve full ISO timestamps
  - New ClearanceCalendarCard.kt matching ClearanceCalendar.tsx verbatim (Your clearance schedule, Philippine time, Opens/Closes with StatusBadge, and null/empty fallbacks)
  - Upgraded ClearanceScreen.kt and DashboardScreen.kt matching StudentClearancePage.tsx (brand-blue hero with Checked timestamp, ClearanceCalendarCard below hero, PHP currency StatCards, Authorized override card, loan accession/overdueHours, View active loans & View fines links, fine units/rate, Lost-book replacement rows, Total outstanding footer, cancellation-safe LaunchedEffect)
  - Extended ClearanceScheduleTest.kt, ClearanceDtoParsingTest.kt, and WebParityTop5Test.kt pinning fractional fines, multi-window offset evaluation, Book Price filtering, and end-to-end loadClearance via routedLibraryApi
affects:
  - 14-06-PLAN (seeded Light/Dark/1.3x font scale previews and Pixel_5 emulator visual verification for ClearanceScreen and ClearanceCalendarCard)

actuals:
  tokens: 21386
  tasks: 3
  commits: 3
plan_head_before: bad9b8dbcd7dad50222cd74d290d375756547e71
plan_head_after: 879a30e8b9d081fac1214a2d27571a4fa2b0c44d

tech-stack:
  added: []
  patterns:
    - "Offset-safe clearanceWindowStatus evaluates Upcoming (now < startsAt), Open (startsAt <= now < endsAt), and Closed (now >= endsAt) through parseServerInstant for both Z and +08:00 timestamps"
    - "ClearanceScreen renders a full-bleed MaterialTheme.colorScheme.primary Total outstanding footer inside ElmsSectionCard(contentPadding = 0.dp) with zero raw hex literals"
    - "LaunchedEffect(Unit) clearance reload explicitly rethrows CancellationException before catching non-fatal refresh errors"

key-files:
  created:
    - app/src/main/java/dashboard/account/ClearanceCalendarCard.kt
  modified:
    - app/src/main/java/network/dto/ClearanceDtos.kt
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/data/ClearanceSchedule.kt
    - app/src/main/java/data/DashboardListsRepository.kt
    - app/src/main/java/dashboard/account/ClearanceScreen.kt
    - app/src/main/java/dashboard/DashboardScreen.kt
    - app/src/main/java/ui/preview/PreviewScaffold.kt
    - app/src/test/java/com/example/stismartlib/LibraryRepositoryFacadeTest.kt
    - app/src/test/java/com/example/stismartlib/ClearanceScheduleTest.kt
    - app/src/test/java/com/example/stismartlib/ClearanceDtoParsingTest.kt
    - app/src/test/java/com/example/stismartlib/WebParityTop5Test.kt

key-decisions:
  - "Preserved full ISO timestamps on ClearanceStanding.checkedAt, ClearanceLoanItem.dueAt, ClearanceLostBookItem.verifiedAt, and ClearanceOverride.appliedAt in DashboardListsRepository.toClearanceStanding so ClearanceScreen formats them in Asia/Manila time via formatDateTimeOrDate"
  - "Kept ClearanceStanding.activeOverrideReason alongside structured ClearanceOverride for backwards compatibility while ClearanceScreen renders the dedicated Authorized override ElmsSectionCard"
  - "Formatted PHP currency and fine units with Locale.US inside ClearanceScreen so decimal separators stay deterministic across device locales"

patterns-established:
  - "ClearanceScreen remains strictly read-only on GET /api/v1/clearance/me with zero staff-only ConfirmLossDialog controls or /api/v1/admin/* references"
  - "All clearance DTO, schedule, and repository contract tests execute purely in JVM via Gson and routedLibraryApi with zero production mutations"

requirements-completed: [CLR-01, CLR-02]

coverage:
  - id: D1
    description: "ClearanceSummaryDto.unpaidOverdueFines and ClearanceStanding.unpaidOverdueFines decode fractional PHP currency amounts (Double?, e.g. 25.5) in camelCase and snake_case, with PreviewScaffold and LibraryRepositoryFacadeTest aligned to 0.0"
    requirement: "CLR-02"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/ClearanceDtoParsingTest.kt#fractionalUnpaidOverdueFinesDecodesAsDouble"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/ClearanceDtoParsingTest.kt#loadClearanceEndToEndThroughFakeApi"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/LibraryRepositoryFacadeTest.kt#seededStateIsReadLiveThroughTheFacade"
        status: pass
    human_judgment: false
  - id: D2
    description: "DashboardListsRepository.toClearanceStanding filters chargeable lost books to Confirmed + Unpaid + resolution in {'Quoted', 'Book Price'} (case-insensitive) and preserves verifiedAt, accessionNumber, overdueHours, fine overdueUnits/rate/notes, and ClearanceOverride (appliedBy, appliedAt)"
    requirement: "CLR-01"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/WebParityTop5Test.kt#onlyQuotedUnpaidConfirmedLossesAreCharges"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/ClearanceDtoParsingTest.kt#clearanceScheduleAndMetadataDecodeBothCasings"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/ClearanceDtoParsingTest.kt#loadClearanceEndToEndThroughFakeApi"
        status: pass
    human_judgment: false
  - id: D3
    description: "ClearanceScheduleDto/ClearanceSchedule decode group and windows[], clearanceWindowStatus evaluates Upcoming/Open/Closed across exact boundaries and Z/+08:00 offsets, and clearanceScheduleLine returns verbatim web fallback copy"
    requirement: "CLR-02"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/ClearanceScheduleTest.kt#clearanceWindowStatusBoundariesAndOffsets"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/ClearanceScheduleTest.kt#scheduleWithoutDeadline"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/ClearanceScheduleTest.kt#noSchedule"
        status: pass
    human_judgment: false
  - id: D4
    description: "ClearanceCalendarCard and ClearanceScreen align to ClearanceCalendar.tsx and StudentClearancePage.tsx (brand-blue status hero, ClearanceCalendarCard below hero, PHP currency StatCards, Authorized override card, Unreturned books + View active loans link, Outstanding charges + View fines link + Total outstanding footer, zero raw hex, cancellation-safe reload)"
    requirement: "CLR-02"
    verification:
      - kind: other
        ref: "./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug --console=plain"
        status: pass
    human_judgment: true
    rationale: "Visual hierarchy, dark-theme contrast, and 1.3x font scale layout of ClearanceScreen and ClearanceCalendarCard require Pixel_5 emulator verification via PreviewActivity (planned in Plan 14-06)"

duration: 7min
completed: 2026-12-09
status: complete
---

# Phase 14 Plan 05: Clearance Calendar & Standing Parity Summary

**Student/faculty `ClearanceScreen` and `ClearanceCalendarCard` brought to full `ClearanceCalendar.tsx` / `StudentClearancePage.tsx` parity, fixing the fractional `unpaidOverdueFines` currency DTO crash, adding `"Book Price"` confirmed lost-book charge filtering, decoding multi-window schedules in Philippine time, and wiring `"View active loans"` and `"View fines"` links.**

## Performance

- **Duration:** 7 min
- **Started:** 2026-12-09T20:30:11Z
- **Completed:** 2026-12-09T20:36:58Z
- **Tasks:** 3
- **Files modified:** 12 (1 created, 11 modified)

## Accomplishments
- Fixed the `ClearanceSummaryDto.unpaidOverdueFines` (`Int?` → `Double?`) and `ClearanceStanding.unpaidOverdueFines` (`Int` → `Double`) currency bug so fractional PHP fines (e.g. `25.5`) decode cleanly without Gson errors, updating compile-affected callers in `PreviewScaffold.kt` and `LibraryRepositoryFacadeTest.kt`.
- Extended `ClearanceDtos.kt`, `LibraryModels.kt`, `ClearanceSchedule.kt`, and `DashboardListsRepository.kt` to decode multi-window schedules (`group`, `windows[]`), evaluate `ClearanceWindowStatus` (`Upcoming`/`Open`/`Closed`) across `Z` and `+08:00` offsets, include both `"Quoted"` and `"Book Price"` (case-insensitive) Confirmed + Unpaid lost-book charges, and preserve `verifiedAt`, `accessionNumber`, `overdueHours`, fine `overdueUnits`/`rate`/`notes`, and full `ClearanceOverride` (`appliedBy`, `appliedAt`).
- Created `app/src/main/java/dashboard/account/ClearanceCalendarCard.kt` matching `ClearanceCalendar.tsx` verbatim (`"Your clearance schedule"`, `"{group ?? All groups} · Philippine time"`, `Opens:` / `Closes:` with `StatusBadge`, and verbatim empty-windows and null-schedule fallbacks) with zero raw hex colors.
- Aligned `ClearanceScreen.kt` and `DashboardScreen.kt` to `StudentClearancePage.tsx`: brand-blue `MaterialTheme.colorScheme.primary` status hero with `"Checked {checkedAt}"`, `ClearanceCalendarCard` placed directly below the hero (replacing the old top deadline banner), PHP currency `StatCard` metrics, dedicated `"Authorized override"` card, `"Unreturned books"` with `"View active loans"` link to `BorrowingHistory` + `accessionNumber` + `"{overdueHours} hours"`, `"Outstanding charges"` with `"View fines"` link to `Fines` + fine units/rate + `"Lost-book replacement · {title}"` (`"Confirmed {verifiedAt}"`) + brand-blue `"Total outstanding"` footer, and cancellation-safe `LaunchedEffect(Unit)`.
- Pinned all new contracts with unit and fake-API tests in `ClearanceScheduleTest.kt` (5/5), `ClearanceDtoParsingTest.kt` (5/5), `WebParityTop5Test.kt` (17/17), and `LibraryRepositoryFacadeTest.kt` (6/6), verified full debug (`493/493`, 73 suites) and release (`493/493`, 73 suites) unit test suites plus `:app:assembleDebug` pass with zero production mutations, and ran `graphify update .`.

## Task Commits

Each task was committed atomically:

1. **Task 1 (tracer): Fix Clearance DTO/models, Book Price filter, multi-window schedule helpers, compile callers, and ClearanceCalendarCard** - `f344009` (fix)
2. **Task 2: Pin fractional currency DTO decoding, Book Price charge filtering, and end-to-end loadClearance contract tests** - `e1d7e7e` (test)
3. **Task 3: Align ClearanceScreen and DashboardScreen links to StudentClearancePage and run full suite** - `879a30e` (feat)

## Files Created/Modified
- `app/src/main/java/dashboard/account/ClearanceCalendarCard.kt` - New composable rendering multi-window clearance periods (`Opens:` / `Closes:` in Philippine time with `Upcoming`/`Open`/`Closed` `StatusBadge`) and verbatim web fallback copy.
- `app/src/main/java/network/dto/ClearanceDtos.kt` - Changed `ClearanceSummaryDto.unpaidOverdueFines` to `Double?`; added `ClearanceWindowDto`, `ClearanceScheduleDto.group`/`windows`/`selected`/`version`, `ClearanceFineDto.overdueUnits`/`rate`, and `ClearanceLostBookDto.verifiedAt`.
- `app/src/main/java/data/models/LibraryModels.kt` - Added `ClearanceWindow`, `ClearanceSchedule`, `ClearanceOverride`; changed `ClearanceStanding.unpaidOverdueFines` to `Double` and added `schedule`/`activeOverride`; extended `ClearanceLoanItem`, `ClearanceFineItem`, and `ClearanceLostBookItem`.
- `app/src/main/java/data/ClearanceSchedule.kt` - Added `ClearanceWindowStatus` and offset-safe `clearanceWindowStatus`; updated empty-deadline fallback copy in `clearanceScheduleLine` to `"No clearance schedule has been set for your group."`.
- `app/src/main/java/data/DashboardListsRepository.kt` - Updated `toClearanceStanding` to filter `"Quoted"` + `"Book Price"` (case-insensitive) confirmed unpaid losses, map `Double` overdue fines, multi-window schedules, `ClearanceOverride`, and preserve full ISO timestamps.
- `app/src/main/java/dashboard/account/ClearanceScreen.kt` - Upgraded layout, hero, calendar card placement, PHP currency stat cards, authorized override card, unreturned loans with accession/overdue hours + `"View active loans"`, outstanding charges + `"View fines"` + `"Total outstanding"` footer, and cancellation-safe reload.
- `app/src/main/java/dashboard/DashboardScreen.kt` - Wired `ClearanceScreen` callbacks `onViewActiveLoans` → `DashboardRoute.BorrowingHistory.route` and `onViewFines` → `DashboardRoute.Fines.route`.
- `app/src/main/java/ui/preview/PreviewScaffold.kt` - Updated `ClearanceStanding.unpaidOverdueFines` from `0` to `0.0`.
- `app/src/test/java/com/example/stismartlib/LibraryRepositoryFacadeTest.kt` - Updated `ClearanceStanding.unpaidOverdueFines` from `0` to `0.0`.
- `app/src/test/java/com/example/stismartlib/ClearanceScheduleTest.kt` - Updated empty-deadline assertion and added `clearanceWindowStatusBoundariesAndOffsets` covering exact boundaries and `+08:00` offsets.
- `app/src/test/java/com/example/stismartlib/ClearanceDtoParsingTest.kt` - Added camelCase/snake_case fractional `unpaidOverdueFines` (`25.5`), schedule/metadata casing, and end-to-end `LibraryRepository.loadClearance()` fake-API contract tests.
- `app/src/test/java/com/example/stismartlib/WebParityTop5Test.kt` - Expanded `onlyQuotedUnpaidConfirmedLossesAreCharges` to verify `"Quoted"` and `"Book Price"` (case-insensitive) inclusion, `verifiedAt` preservation, and exclusion of Paid/Waived/Reported/Pending/Awaiting Quotation rows.

## Decisions Made
- Preserved full ISO timestamps on `checkedAt`, `ClearanceLoanItem.dueAt`, `ClearanceLostBookItem.verifiedAt`, and `ClearanceOverride.appliedAt` in `toClearanceStanding` so `ClearanceScreen` renders full Philippine-time date/time labels via `formatDateTimeOrDate`.
- Kept `ClearanceStanding.activeOverrideReason` alongside `ClearanceOverride` to avoid breaking any legacy callers while rendering the full `"Authorized override: {status}"` card from `activeOverride`.
- Used `Locale.US` when formatting PHP amounts and fine unit counts in `ClearanceScreen` for consistent decimal formatting across locales.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- All functional Phase 14 plans (`14-01` through `14-05`) are complete and verified by 493 debug and 493 release JVM unit tests plus `:app:assembleDebug`.
- Ready for Plan `14-06` (seeded Light/Dark/1.3x font scale previews and `Pixel_5` emulator visual verification via `PreviewActivity`).
- `CLR-01` and `CLR-02` remain unchecked in `REQUIREMENTS.md` per the Shared-ID gate until Plan `14-06` completes visual verification.

---
*Phase: 14-borrowing-reservations-and-clearance-actions*
*Completed: 2026-12-09*

## Self-Check: PASSED
