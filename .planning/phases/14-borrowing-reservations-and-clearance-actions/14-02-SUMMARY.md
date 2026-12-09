---
phase: 14-borrowing-reservations-and-clearance-actions
plan: 02
subsystem: borrowing-schedules
tags: [android, compose, borrowing-schedules, guards, navigation, catalog, testing]

# Dependency graph
requires:
  - phase: 14-borrowing-reservations-and-clearance-actions
    provides: Plan 14-01 borrowing-schedule DTOs, Retrofit endpoints, CatalogRepository loadCartState/borrowingSchedules, ScheduleBorrowingSection, and BookDetailScreen integration
provides:
  - ElmsBannerTone.Warning styled with WarningOrange and optional banner title in PortalUi.kt
  - LibraryOpenState, parseClockTime, computeLibraryClosedNow, and startsAt/endsAt closure mapping in LibrarySchedule.kt
  - Duplicate pending schedule and 2-pending schedule cap warning banners, unavailable/empty dates copy, hasUnpaidSchedulingBalance, and scheduleBlockReason in ScheduleBorrowingSection.kt
  - Optional schedule query argument on DashboardRoute.BookDetail wired through DashboardScreen.kt
  - Active cancellation-safe loadCartState() LaunchedEffect and reactive libraryClosed/unpaid-balance guards on BookDetailScreen.kt and BookCatalogScreen.kt
  - 48.dp Lucide.CalendarDays schedule shortcut on BookCatalogScreen list rows and BookCatalogGridTile when totalCopies > 0
  - Expanded BorrowingScheduleContractTest (17 fake-API unit tests) covering open-status boundaries, duplicate/limit guards, unavailable/empty copy, unpaid balance fallback, server error sanitization, reloadAfterWrite, and concurrency/logout safety
affects:
  - 14-03-PLAN (reuses ElmsBannerTone.Warning if needed and ReserveBook route target from ScheduleBorrowingSection "View requests & reservations")
  - 14-06-PLAN (previews and Pixel_5 emulator visual verification for Warning banner, BookDetailScreen guards, and BookCatalogScreen calendar shortcuts in light/dark/1.3x font scale)

actuals:
  tokens: 12806
  tasks: 2
  commits: 2
plan_head_before: 57aa5e8c16ca83a3302d4c376efdc7b293d89fc2
plan_head_after: 5c52b5661216d193d61fbce59f98b27c57d5b2ff

tech-stack:
  added: []
  patterns:
    - "ElmsBannerTone.Warning uses WarningOrange.copy(alpha = 0.12f) background, WarningOrange.copy(alpha = 0.5f) border, Lucide.TriangleAlert icon, and MaterialTheme.colorScheme.onSurface ink for AA contrast in light and dark mode"
    - "Active cancellation-safe LaunchedEffect(Unit) calling repository.loadCartState() when cartOutstandingBalance == null, backed by clearance.totalOutstanding and unpaid fines fallback in hasUnpaidSchedulingBalance"
    - "Reactive scheduleOnOpen collapse via LaunchedEffect(blockReason) so late-resolving unpaid balances cannot bypass guards"

key-files:
  created: []
  modified:
    - app/src/main/java/data/LibrarySchedule.kt
    - app/src/main/java/components/PortalUi.kt
    - app/src/main/java/dashboard/catalog/ScheduleBorrowingSection.kt
    - app/src/main/java/dashboard/DashboardRoute.kt
    - app/src/main/java/dashboard/DashboardScreen.kt
    - app/src/main/java/dashboard/catalog/BookDetailScreen.kt
    - app/src/main/java/dashboard/catalog/BookCatalogScreen.kt
    - app/src/main/java/dashboard/components/CatalogViewToggle.kt
    - app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt

key-decisions:
  - "Used MaterialTheme.colorScheme.onSurface text with WarningOrange tint icon/border in ElmsBannerTone.Warning to maintain AA contrast in both light and dark modes without introducing raw hex colors"
  - "Added optional title parameter to ElmsBanner with default null so warning banners render bold titles above body text while keeping all existing ElmsBanner callers unchanged"
  - "Checked every closure row matching today in computeLibraryClosedNow so multiple partial closures on the same day are all evaluated accurately"

patterns-established:
  - "hasUnpaidSchedulingBalance(cartOutstandingBalance, clearanceTotalOutstanding, unpaidFinesTotal) prefers live server cart-state balance when loaded and falls back to maxOf(clearance.totalOutstanding, unpaidFinesTotal)"
  - "scheduleBlockReason(libraryClosed, hasUnpaidFines) centralizes exact web trigger-block strings with libraryClosed taking precedence"

requirements-completed: [BRW-01, BRW-02]

coverage:
  - id: D1
    description: "ElmsBannerTone.Warning, computeLibraryClosedNow boundary logic, startsAt/endsAt closure mapping, and ScheduleFormState duplicate/limit/unavailable/empty guards"
    requirement: "BRW-01"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt#computeLibraryClosedNowBoundaries"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt#duplicateAndLimitReachedGuards"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt#unavailableAndEmptyDatesCopy"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt#scheduleBlockedReasonAndBalanceFallback"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt#serverErrorCodesSanitized"
        status: pass
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt#reloadAfterWriteAndConcurrencyGuards"
        status: pass
    human_judgment: false
  - id: D2
    description: "Active cancellation-safe loadCartState() and closed/unpaid-balance guard wiring on BookDetailScreen and BookCatalogScreen plus 48.dp Lucide.CalendarDays list/grid shortcuts"
    requirement: "BRW-02"
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt#loadCartStateOutstandingBalanceBlocksSchedulingEvenWithEmptyFinesAndCart"
        status: pass
      - kind: other
        ref: "./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug --console=plain"
        status: pass
    human_judgment: true
    rationale: "Visual rendering of Warning banner, disabled trigger opacity/reasons, and 48.dp list/grid calendar shortcuts in light/dark/1.3x font scale requires Pixel_5 emulator check (planned in Plan 14-06)"

duration: 9min
completed: 2026-12-09
status: complete
---

# Phase 14 Plan 02: Scheduled Borrowing Guards & Catalog Calendar Shortcut Summary

**Client-side web scheduling guards (`computeLibraryClosedNow`, active `loadCartState()` with `clearance.totalOutstanding` fallback, duplicate and 2-pending warning banners with `ElmsBannerTone.Warning`) and 48.dp `Lucide.CalendarDays` list/grid catalog shortcuts wired into `BookDetailScreen`.**

## Performance

- **Duration:** 9 min
- **Started:** 2026-12-09T19:58:25Z
- **Completed:** 2026-12-09T20:07:42Z
- **Tasks:** 2
- **Files modified:** 9 (0 created, 9 modified)

## Accomplishments
- Added `ElmsBannerTone.Warning` (styled with `WarningOrange`, `Lucide.TriangleAlert`, and AA-readable `MaterialTheme.colorScheme.onSurface` ink) and optional `title` support to `ElmsBanner` in `PortalUi.kt`.
- Implemented `LibraryOpenState`, `parseClockTime`, `computeLibraryClosedNow`, and `startsAt`/`endsAt` partial-closure mapping in `LibrarySchedule.kt`, matching web's `useLibraryOpenStatus.ts` exact boundary semantics (`[opensAt, closesAt)`, partial closure `[startsAt, endsAt)`, full-day closure, closed weekday, and `null` schedule open).
- Extended `ScheduleBorrowingSection.kt` with duplicate-title and 2-pending limit `ElmsBanner(Warning)` states (duplicate taking precedence over limit), unavailable (`"Scheduled borrowing is not available yet."`) and empty-dates (`"No open pickup dates are available this semester."`) copy, plus pure helpers `hasUnpaidSchedulingBalance` and `scheduleBlockReason`.
- Extended `DashboardRoute.BookDetail` with optional `?schedule={schedule}` query parameter and wired `onScheduleClick`, `scheduleOnOpen`, and `onViewReservations` in `DashboardScreen.kt`.
- Added cancellation-safe `LaunchedEffect(Unit)` `loadCartState()` calls and reactive closed/unpaid-balance guards on both `BookDetailScreen.kt` (disabling `"Schedule borrowing"` with inline reason and collapsing `scheduleOnOpen` if a balance resolves) and `BookCatalogScreen.kt` / `CatalogViewToggle.kt` (adding `48.dp` `Lucide.CalendarDays` icon buttons on list rows and 2-column grid tiles when `totalCopies > 0`).
- Expanded `BorrowingScheduleContractTest.kt` to 17 fake-API unit tests (zero production mutations) and confirmed full debug (`475/475`) and release (`475/475`) unit suites plus `:app:assembleDebug` pass cleanly; ran `graphify update .`.

## Task Commits

Each task was committed atomically:

1. **Task 1 (tracer): Add Warning banner tone, computeLibraryClosedNow, schedule guards, and BRW-01/BRW-02 edge tests** - `910b820` (feat)
2. **Task 2: Wire active cart-state guard loads on BookDetail & BookCatalog plus Catalog calendar shortcut** - `5c52b56` (feat)

## Files Created/Modified
- `app/src/main/java/components/PortalUi.kt` - Added `ElmsBannerTone.Warning` using `WarningOrange` + `Lucide.TriangleAlert` and optional `title` parameter on `ElmsBanner`.
- `app/src/main/java/data/LibrarySchedule.kt` - Mapped `startsAt`/`endsAt` in `toSchedule()` and added `LibraryOpenState`, `computeLibraryClosedNow`, and `parseClockTime`.
- `app/src/main/java/dashboard/catalog/ScheduleBorrowingSection.kt` - Added duplicate/2-pending warning banners, unavailable/empty dates copy, `hasUnpaidSchedulingBalance`, and `scheduleBlockReason`.
- `app/src/main/java/dashboard/DashboardRoute.kt` - Added optional `schedule` query argument to `BookDetail` route with backward-compatible `create(bookId, scheduleOnOpen = false)`.
- `app/src/main/java/dashboard/DashboardScreen.kt` - Passed `onScheduleClick` to `BookCatalogScreen` and `scheduleOnOpen`/`onViewReservations` to `BookDetailScreen`.
- `app/src/main/java/dashboard/catalog/BookDetailScreen.kt` - Added cancellation-safe `loadCartState()`, reactive `blockReason` collapse of `scheduleOnOpen`, disabled `"Schedule borrowing"` button + inline reason, and `totalCopies > 0` gating.
- `app/src/main/java/dashboard/catalog/BookCatalogScreen.kt` - Added cancellation-safe `loadCartState()`, closed/unpaid-balance guards, and `48.dp` `Lucide.CalendarDays` list-row shortcut.
- `app/src/main/java/dashboard/components/CatalogViewToggle.kt` - Added `48.dp` `Lucide.CalendarDays` schedule button beside `StatusBadge` in `BookCatalogGridTile` when `book.totalCopies > 0`.
- `app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt` - Expanded from 10 to 17 fake-API unit tests covering open-status boundaries, duplicate/limit/unavailable/empty guards, balance fallback + `loadCartState()` lost-book block, 5 error codes + sanitization, `reloadAfterWrite`, late cancel after logout, and `CancellationException` rethrow.

## Decisions Made
- Used `MaterialTheme.colorScheme.onSurface` text alongside `WarningOrange` icon and border in `ElmsBannerTone.Warning` so warning copy maintains AA contrast across both light and dark themes with zero raw hex literals.
- Added an optional `title: String? = null` parameter to `ElmsBanner` so warning banners render bold titles over explanatory body copy without affecting any existing callers.
- Evaluated all matching closures for `today` in `computeLibraryClosedNow` so multiple partial closures on the same campus date are all respected.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Scheduled borrowing (`BRW-01`, `BRW-02`) entry points and client-side guards on `BookCatalogScreen` and `BookDetailScreen` are complete and tested against the fake API.
- Plan `14-03` can now build the `"Scheduled borrowing"` section and full `"Requests & reservations"` parity on `ReserveBookScreen` (already wired as the `"View requests & reservations"` navigation target).

---
*Phase: 14-borrowing-reservations-and-clearance-actions*
*Completed: 2026-12-09*

## Self-Check: PASSED
