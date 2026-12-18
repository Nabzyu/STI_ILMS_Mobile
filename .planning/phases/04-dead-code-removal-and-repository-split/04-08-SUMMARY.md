---
phase: 04-dead-code-removal-and-repository-split
plan: 08
subsystem: data
tags: [repository-split, printing, dashboard-lists, kotlin]
status: complete

requires:
  - phase: 04-dead-code-removal-and-repository-split
    provides: 04-07 AuthSessionRepository (tracked, beginLoad, endLoad, failureOf, the one session lock)
provides:
  - PrintingRepository owns the eight print state fields, all print functions, the print mappers and the 4 MB, 1..50 copies and service-off guards
  - DashboardListsRepository owns history, my books, in-library uses, fines and receipts, notifications, schedule, summary, pass and clearance with loaders, mutators and mappers, plus the top-level toFineReceipt
  - RepositoryHelpers.kt holds the shared internal downloadPdf and formatDate
  - LibraryRepository now holds only catalog, cart and reservation code besides forwarders
affects: [04-09, 04-10]

requirements-completed: [CLN-01]

actuals:
  tokens: 40000
  tasks: 2
  commits: 2
plan_head_before: 572b065e07d64003b8729dabdb98641834e33bf7
plan_head_after: 2f6fb78b39ac2aee9c9be0865e99e0ccec55b85b

tech-stack:
  added: []
  patterns:
    - "Feature repositories take AuthSessionRepository and expose internal fun clear(); the facade's clearFeatureData() calls printing.clear() and lists.clear()"
    - "Facade forwarders read through (get()-only vals keep SnapshotStateList types so previews can still seed them)"

key-files:
  created:
    - app/src/main/java/data/RepositoryHelpers.kt
    - app/src/main/java/data/PrintingRepository.kt
    - app/src/main/java/data/DashboardListsRepository.kt
  modified:
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt

key-decisions:
  - "Code moved by scripted line-range cut and paste; a multiset diff of every line against the pre-plan facade shows only the intended edits (session -> auth.session in loadAttendancePass, lists. prefixes in refreshStudentData and submitBorrowCart, forwarders, clear() calls)"
  - "MAX_PRINT_DOCUMENT_BYTES became a private top-level const in PrintingRepository.kt (value 4 * 1024 * 1024 unchanged), so the facade no longer has a companion"
  - "applyPreviewPaging stays in the facade for the two catalog cursors and calls lists.applyPreviewHistoryPaging() for the history cursor"
  - "Preview-seeded lists (printHistory, printReceipts) are forwarded without a narrowed type so PreviewScaffold keeps compiling unchanged"

duration: 35 min
completed: 2026-11-15
---

# Phase 4 Plan 08: Printing and dashboard-lists repositories Summary

Printing and the dashboard lists are now their own feature repositories behind the `LibraryRepository` facade; the shared PDF and date helpers are internal top-level functions.

## Accomplishments

- Task 1 (3f2d84b): PrintingRepository created with eight state fields, eight functions, two mappers, `toDocumentPart` and both `toFormBody` overloads moved verbatim; `downloadPdf` and `formatDate` moved to RepositoryHelpers.kt; facade forwards and calls `printing.clear()`; `LogoutClearsStateTest` owner list extended.
- Task 2 (2f6fb78): DashboardListsRepository created with the nineteen list state fields, every loader, mutator and mapper, three preview seeds plus `applyPreviewHistoryPaging()`, `clear()` and the top-level `toFineReceipt`; `refreshStudentData` fans out to `lists.*` and `printing.*`; `submitBorrowCart` reloads through `lists.loadBorrowingHistory()`; owner list extended again.

## Verification

- `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest` exit 0; 207 tests run, 0 failures, in both variants (@Test count 207).
- 46 Compose state declarations across `data/*Repository.kt`; `sessionWriteLock = Any()` declared only in AuthSessionRepository.kt.
- RefreshStudentDataTest, SignOutRevokeTest, SessionEndMappingTest, LateReplyAccountGuardTest byte-identical to 14fbf32; LogoutClearsStateTest identical from its first @Test to the end; SessionRoutingTest differs only by the one staff-route line removed in 04-02.
- Only files under app/src/main/java/data/ and LogoutClearsStateTest.kt changed; screens untouched.
- `auth.tracked(` count in DashboardListsRepository is 7 (history, fines, fine receipts, notifications, summary, schedule, pass); loaders without the guard at 14fbf32 still have none. `BitmapFactory` count in the facade is 0.
- `graphify update .` run.

## Line counts (data/*Repository.kt)

| File | Lines |
|------|-------|
| AuthSessionRepository.kt | 472 |
| DashboardListsRepository.kt | 478 |
| LibraryRepository.kt | 514 |
| PrintingRepository.kt | 246 |
| ProfileRepository.kt | 189 |

@Test total: 207.

## Deviations from Plan

None - plan executed exactly as written. Two scripting slips (a class-closing brace carried across a range cut, and over-eager unused-import pruning that dropped the `getValue`/`setValue` delegate imports) were caught by the compiler and fixed before the Task 2 commit.

## Known Stubs

None.

## Threat Flags

None. Both new classes are cleared by the one facade reset and scanned by LogoutClearsStateTest; print upload guards are unchanged and PrintingGuardsTest is green.

## Next

Ready for 04-09 (catalog extraction, which also finishes CLN-01; this plan did not close it on its own).

## Self-Check: PASSED

Created files exist; commits 3f2d84b and 2f6fb78 are on the branch.
