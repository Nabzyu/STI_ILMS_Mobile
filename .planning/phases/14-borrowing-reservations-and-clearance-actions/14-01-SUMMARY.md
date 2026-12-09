---
phase: 14-borrowing-reservations-and-clearance-actions
plan: 01
subsystem: borrowing-schedules
tags: [android, compose, retrofit, borrowing-schedules, idempotency, session-safety, dates]

# Dependency graph
requires:
  - phase: 04-repository-split-and-cleanup
    provides: CatalogRepository + LibraryRepository facade + LogoutClearsStateTest reflection guard
  - phase: 11-loan-renewals
    provides: reloadAfterWrite pattern and rememberSaveable UUID idempotency dialog pattern
provides:
  - Borrowing-schedule DTOs (BorrowingScheduleDatesDto, BorrowingScheduleDto, CreateBorrowingScheduleRequest) plus CartStateDto.outstandingBalance and LibraryClosureDto.startsAt/endsAt
  - Retrofit endpoints for GET/POST/PUT api/v1/borrowing-schedules/*
  - Domain models BorrowingScheduleDates, BorrowingSchedule, and LibraryClosure.startsAt/endsAt
  - Offset-safe date helpers parseServerInstant, formatPickupDateLabel, formatDateTimeOrDate, and offset-safe formatDateTime
  - Account-guarded CatalogRepository & LibraryRepository methods (loadCartState, updated syncCartWithServer, loadBorrowingScheduleDates, loadBorrowingSchedules, createBorrowingSchedule, cancelBorrowingSchedule) with logout/session-end clearing
  - Inline ScheduleBorrowingSection and non-dismissible ConfirmScheduledPickupDialog wired into BookDetailScreen
  - BorrowingScheduleContractTest (10 fake-API tests) covering dates, UUID reuse, reloadAfterWrite, loadCartState, and logout clearing
  - REQUIREMENTS.md (BRW-01, CLR-01) and ROADMAP.md (Phase 14 criteria 2 & 4) aligned to verified web contracts (D-01, D-05)
affects:
  - 14-02-PLAN (adds Warning banner tone, closed/fines/duplicate/limit guards, and Catalog calendar shortcut on top of ScheduleBorrowingSection and loadCartState)
  - 14-03-PLAN (consumes borrowingSchedules, borrowingSchedulesError, cancelBorrowingSchedule, and formatPickupDateLabel on ReserveBookScreen)
  - 14-04-PLAN (reuses parseServerInstant and formatDateTimeOrDate)

actuals:
  tokens: 15488
  tasks: 2
  commits: 2
plan_head_before: a9178aeba0204576a8d222b9f5919edbd5f84f41
plan_head_after: 3593178ea733cf43df7d4b6cbc30b2fc2c082395

tech-stack:
  added: []
  patterns:
    - "rememberSaveable (keyDate, keyValue) clientRequestId UUID reuse per (titleId, pickupDate) across retries"
    - "Account-guarded cart-state and optimistic cancel writes under synchronized(auth.sessionWriteLock) with isStillSignedInAs(accountId)"
    - "OffsetDateTime.parse with Instant.parse fallback in parseServerInstant for +08:00 and Z server timestamps"

key-files:
  created:
    - app/src/main/java/dashboard/catalog/ScheduleBorrowingSection.kt
    - app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt
  modified:
    - app/src/main/java/network/dto/LibraryDtos.kt
    - app/src/main/java/network/LibraryApi.kt
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/ui/format/LibraryDates.kt
    - app/src/main/java/data/CatalogRepository.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/dashboard/catalog/BookDetailScreen.kt
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md

key-decisions:
  - "Rendered all server-returned pickup dates in a horizontal LazyRow of 48.dp Pill chips without truncating to 7 days, since the server returns up to 200 open days through semester end"
  - "Kept ScheduleBorrowingSection's selected pickupDate alongside keyDate/keyValue in rememberSaveable(titleId) so both selection and idempotency UUID survive screen rotation"
  - "Left LibraryRepository.refreshStudentData() startup load list unchanged so RefreshStudentDataTest stays intact; borrowing schedules and cart-state load on demand"

patterns-established:
  - "nextScheduleRequestId + submitScheduledBorrowing pure helpers isolate UUID reuse and error mapping for JVM unit testing without Compose"
  - "formatPickupDateLabel parses exact YYYY-MM-DD via LocalDate.parse to prevent timezone day-shift"

requirements-completed: [BRW-01, BRW-02, CLR-01]

coverage:
  - id: D1
    description: "Borrowing-schedule DTOs, Retrofit routes, domain models, offset-safe date helpers, and account-guarded CatalogRepository/LibraryRepository methods (including loadCartState and logout clearing)"
    requirement: "BRW-01"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt#datesEndpointParsesAvailableDatesAndSemesterEnd"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt#createSchedulePostsExactBodyAndReusesClientRequestId"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt#loadCartStatePopulatesOutstandingBalanceAndRespectsSessionGuard"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt"
        status: pass
    human_judgment: false
  - id: D2
    description: "Inline ScheduleBorrowingSection with selectable open pickup dates, two-step non-dismissible confirm dialog, and BookDetailScreen integration"
    requirement: "BRW-02"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt#formatPickupDateLabelFormatsExactIsoDateWithoutDayShift"
        status: pass
      - kind: other
        ref: "./gradlew :app:assembleDebug :app:testDebugUnitTest :app:testReleaseUnitTest"
        status: pass
    human_judgment: true
    rationale: "Visual layout in light/dark mode and rotation persistence of rememberSaveable state require emulator verification (planned in Plan 14-06)"
  - id: D3
    description: "REQUIREMENTS.md (BRW-01, CLR-01) and ROADMAP.md (Phase 14 criteria 2 and 4) aligned to verified web contracts (D-01, D-05)"
    requirement: "CLR-01"
    verification:
      - kind: other
        ref: "Select-String .planning/REQUIREMENTS.md and .planning/ROADMAP.md"
        status: pass
    human_judgment: false

duration: 7min
completed: 2026-12-09
status: complete
---

# Phase 14 Plan 01: Scheduled Borrowing Foundation & BookDetail Tracer Summary

**Per-book scheduled borrowing vertical slice from Retrofit DTOs and account-guarded CatalogRepository through inline ScheduleBorrowingSection on BookDetailScreen, with UUID retry idempotency, offset-safe date parsing, dedicated loadCartState(), and aligned BRW-01/CLR-01 planning contracts.**

## Performance

- **Duration:** 7 min
- **Started:** 2026-12-09T19:49:05Z
- **Completed:** 2026-12-09T19:56:10Z
- **Tasks:** 2
- **Files modified:** 11 (2 created, 9 modified)

## Accomplishments
- Added `BorrowingScheduleDatesDto`, `BorrowingScheduleDto`, `CreateBorrowingScheduleRequest`, `CartStateDto.outstandingBalance`, and `LibraryClosureDto.startsAt`/`endsAt` alongside all four `api/v1/borrowing-schedules/*` Retrofit routes and domain models.
- Upgraded `LibraryDates.kt` with `parseServerInstant` (`OffsetDateTime.parse` + `Instant.parse` fallback), offset-safe `formatDateTime`, `formatDateTimeOrDate`, and timezone-shift-free `formatPickupDateLabel` (`"EEE, MMM d, yyyy"`).
- Implemented account-guarded `loadCartState()`, updated `syncCartWithServer()`, `loadBorrowingScheduleDates()`, `auth.tracked` `loadBorrowingSchedules()`, `createBorrowingSchedule()`, and optimistic `cancelBorrowingSchedule()` with `reloadAfterWrite` and complete `CatalogRepository.clear()` cleanup.
- Built `ScheduleBorrowingSection.kt` (`MAX_PENDING_SCHEDULES`, `ScheduleFormState`, `nextScheduleRequestId`, `submitScheduledBorrowing`, `ScheduleBorrowingSection`, `ScheduleBorrowingContent`, `ConfirmScheduledPickupDialog`) and wired it into `BookDetailScreen.kt` (also removing the unused deprecated `PrimaryBlue` import).
- Added `BorrowingScheduleContractTest.kt` (10 fake-API unit tests, zero production mutations) and confirmed full debug (468/468) and release (468/468) unit test suites plus `:app:assembleDebug` pass cleanly.
- Reworded `BRW-01`, `CLR-01`, and Phase 14 success criteria 2 & 4 in `.planning/REQUIREMENTS.md` and `.planning/ROADMAP.md` per D-01 and D-05, and ran `graphify update .`.

## Task Commits

Each task was committed atomically:

1. **Task 1 (tracer): Schedule a book pickup from Book Detail end to end** - `a50286e` (feat)
2. **Task 2: Align REQUIREMENTS.md and ROADMAP.md wording to verified web contracts (D-01, D-05) and run full suite** - `3593178` (docs)

## Files Created/Modified
- `app/src/main/java/network/dto/LibraryDtos.kt` - Added `BorrowingScheduleDatesDto`, `BorrowingScheduleDto`, `CreateBorrowingScheduleRequest`, `CartStateDto.outstandingBalance`, and `LibraryClosureDto.startsAt`/`endsAt`.
- `app/src/main/java/network/LibraryApi.kt` - Declared the 4 `api/v1/borrowing-schedules` Retrofit endpoints beside `reservations()`.
- `app/src/main/java/data/models/LibraryModels.kt` - Added `BorrowingScheduleDates`, `BorrowingSchedule` (with `normalizedStatus`, `isPending`, `isPrepared`, `statusBadgeLabel`), and optional `startsAt`/`endsAt` on `LibraryClosure`.
- `app/src/main/java/ui/format/LibraryDates.kt` - Added `parseServerInstant`, `formatPickupDateLabel`, `formatDateTimeOrDate`, and fixed `formatDateTime` for `+08:00` offsets.
- `app/src/main/java/data/CatalogRepository.kt` - Added `borrowingSchedules`, `borrowingSchedulesError`, `cartOutstandingBalance`, `loadCartState`, updated `syncCartWithServer`, `loadBorrowingScheduleDates`, `loadBorrowingSchedules`, `createBorrowingSchedule`, `cancelBorrowingSchedule`, and `clear()` resets.
- `app/src/main/java/data/LibraryRepository.kt` - Exposed facade delegates for borrowing schedules and cart outstanding balance without modifying `refreshStudentData()`.
- `app/src/main/java/dashboard/catalog/ScheduleBorrowingSection.kt` - Created inline scheduling card, horizontal date chip selector, UUID retry helper, pure submit reducer, and non-dismissible confirm dialog.
- `app/src/main/java/dashboard/catalog/BookDetailScreen.kt` - Added `scheduleOnOpen` and `onViewReservations` parameters, `"Schedule borrowing"` trigger, inline `ScheduleBorrowingSection` rendering, and removed unused `PrimaryBlue` import.
- `app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt` - Added 10 fake-API unit tests pinning DTOs, date formatting, UUID reuse, `reloadAfterWrite`, `loadCartState`, session-guard drops, and ID validation.
- `.planning/REQUIREMENTS.md` - Aligned `BRW-01` and `CLR-01` wording to `ScheduleBorrowingForm` (D-01) and `ReportLostDialog` (D-05).
- `.planning/ROADMAP.md` - Aligned Phase 14 success criteria 2 and 4 to D-01 and D-05.

## Decisions Made
- Rendered all server-returned open pickup dates in a horizontal `LazyRow` of `48.dp` pill chips rather than truncating to 7 items, preserving full server date availability (up to 200 days through semester end).
- Saved `selectedDate` alongside `keyDate` and `keyValue` in `rememberSaveable(titleId)` so configuration changes preserve both the picked date and its `clientRequestId` UUID.
- Kept `LibraryRepository.refreshStudentData()` unchanged to preserve `RefreshStudentDataTest`; schedule and cart-state endpoints load on demand when scheduling or opening catalog/reservations.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Plan `14-02` can now layer `ElmsBannerTone.Warning`, `computeLibraryClosedNow`, active `loadCartState()` + clearance fallback guards, duplicate/2-pending limit warning banners in `ScheduleBorrowingSection`, and the `BookCatalogScreen` calendar shortcut directly on top of this tracer slice.
- Plan `14-03` can immediately consume `borrowingSchedules`, `borrowingSchedulesError`, `cancelBorrowingSchedule`, `formatPickupDateLabel`, and `formatDateTimeOrDate`.

---
*Phase: 14-borrowing-reservations-and-clearance-actions*
*Completed: 2026-12-09*

## Self-Check: PASSED

