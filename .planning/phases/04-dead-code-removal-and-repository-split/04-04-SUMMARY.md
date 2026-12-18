---
phase: 04-dead-code-removal-and-repository-split
plan: 04
subsystem: data
tags: [model-home, refactor, kotlin, repository-split]
status: complete

requires:
  - phase: 04-dead-code-removal-and-repository-split
    provides: 04-03 camera and QR login removal
provides:
  - AddToCartResult is a top-level enum in data/models/LibraryModels.kt
  - MyBook, DashboardSummary, LibraryAnnouncement, LibrarySchedule, DayHours and LibraryClosure are declared once, in data/models/LibraryModels.kt
affects: [04-05, 04-06, 04-07, 04-08, 04-09, 04-10]

requirements-completed: [CLN-04]

actuals:
  tokens: 9000
  tasks: 2
  commits: 2
plan_head_before: a16de446bdaa5f5e2059d8a02819b7c9a50da11c
plan_head_after: dd3189f19715b8587b987b85d4c73adbcfcb5d06

tech-stack:
  added: []
  patterns:
    - "Domain models live in data/models/LibraryModels.kt; data/ helper files keep only the mappers and import the models"

key-files:
  created: []
  modified:
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/data/MyBooks.kt
    - app/src/main/java/data/DashboardSummary.kt
    - app/src/main/java/data/LibrarySchedule.kt
    - app/src/main/java/dashboard/catalog/BookDetailScreen.kt
    - app/src/main/java/dashboard/mybooks/MyBooksScreen.kt
    - app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt
    - app/src/main/java/dashboard/overview/LibraryPulseCards.kt
    - app/src/main/java/dashboard/schedule/LibraryScheduleViews.kt
    - app/src/main/java/ui/preview/PreviewScaffold.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt
    - app/src/test/java/com/example/stismartlib/CartFlowTest.kt
    - app/src/test/java/com/example/stismartlib/DashboardSummaryTest.kt
    - app/src/test/java/com/example/stismartlib/LibraryRepositoryFacadeTest.kt

key-decisions:
  - "Seven types moved by verbatim cut and paste so property order, defaults and copy()/componentN() are unchanged (T-04-09)"

duration: 12 min
completed: 2026-11-15
---

# Phase 4 Plan 04: Model home part 1 Summary

The cart result enum and six helper-file data classes (my books, dashboard summary, library schedule) now have one home in data/models/LibraryModels.kt, so the later repository extractions are pure cut and paste; 207 unit tests still pass.

## Accomplishments

- Task 1 (tracer): AddToCartResult moved from a nested enum in LibraryRepository to a top-level enum next to CartItem; BookDetailScreen and CartFlowTest dropped the `LibraryRepository.` qualifier (commit d1b8395).
- Task 2: MyBook, DashboardSummary, LibraryAnnouncement, LibrarySchedule (with hoursFor), DayHours (with label) and LibraryClosure moved verbatim into LibraryModels.kt, which gained java.time.DayOfWeek and LocalDate imports; MyBooks.kt, DashboardSummary.kt and LibrarySchedule.kt keep their mappers and import the models (commit dd3189f).
- LibraryModels.kt is now 355 lines (limit 800).

## Screen, preview and test edits (SC3)

Per the SC3 acknowledgement of 2026-11-15 recorded in CONTEXT.md, SC3 is met at the facade level and these files changed import or qualifier lines only (diff gates passed):

- BookDetailScreen.kt: three `LibraryRepository.AddToCartResult.` qualifiers became `AddToCartResult.`; added the model import; removed the now-unused `LibraryRepository` import.
- MyBooksScreen.kt, DashboardOverviewScreen.kt, LibraryPulseCards.kt, LibraryScheduleViews.kt, PreviewScaffold.kt, ScreenPreviews.kt: import lines only.
- Tests: CartFlowTest.kt (qualifiers and import), DashboardSummaryTest.kt and LibraryRepositoryFacadeTest.kt (import lines only).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] LibraryRepositoryFacadeTest.kt also named moved types**
- **Found during:** Task 2
- **Issue:** The plan's file list missed LibraryRepositoryFacadeTest.kt (created in 04-01), which imported DashboardSummary, DayHours and LibrarySchedule from the old package, so the unit-test source set failed to compile.
- **Fix:** Changed three import lines to `data.models`. It is not one of the six D-03 safety-net tests.
- **Files modified:** app/src/test/java/com/example/stismartlib/LibraryRepositoryFacadeTest.kt
- **Commit:** dd3189f

**Total deviations:** 1 auto-fixed (1 blocking). **Impact:** one extra import-only test edit; no scope change.

## Verification

- `./gradlew :app:testDebugUnitTest` exits 0; 207 @Test methods.
- Import-only diff gate (Task 2, including the facade test) passed; Task 1 BookDetailScreen gate passed.
- D-03: RefreshStudentDataTest, SignOutRevokeTest, SessionEndMappingTest and LateReplyAccountGuardTest identical to 14fbf32.
- `git grep` shows each of the six data classes declared once (all in data/models/LibraryModels.kt) and one `enum class AddToCartResult`, also there; no `LibraryRepository.AddToCartResult` remains under app/src.
- `graphify update .` run.

## Known Stubs

None.

## Threat Flags

None.

## Self-Check: PASSED

- LibraryModels.kt contains all seven declarations (FOUND).
- Commits d1b8395 and dd3189f exist on the branch (FOUND).
