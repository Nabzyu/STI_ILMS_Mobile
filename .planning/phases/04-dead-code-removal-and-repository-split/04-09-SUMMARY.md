---
phase: 04-dead-code-removal-and-repository-split
plan: 09
subsystem: data
tags: [repository-split, catalog, facade, kotlin]
status: complete

requires:
  - phase: 04-dead-code-removal-and-repository-split
    provides: 04-08 PrintingRepository and DashboardListsRepository (lists.loadBorrowingHistory, clear())
provides:
  - CatalogRepository owns cart, books, research, bookCategories, both cursors, catalogViewer, reservations and reservationsError with their functions and mappers
  - LibraryRepository is a stateless facade over five repositories; clearFeatureData() is four calls
  - LibraryRepositoryFacadeTest pins "no Compose state on the facade" and "one shared AuthSessionRepository"
  - docs/wiki data-layer, architecture and build-and-testing describe the split
affects: [04-10]

requirements-completed: []

actuals:
  tokens: 45000
  tasks: 2
  commits: 2
plan_head_before: 796ec7478418a49d404de77b20f604cd49961d14
plan_head_after: ae9ef3f13ab747fcb462c0ab10ece1e2a77b774b

tech-stack:
  added: []
  patterns:
    - "Every feature repository takes AuthSessionRepository, exposes internal fun clear(); the facade only forwards, fans out refreshStudentData and calls the four clear() functions"

key-files:
  created:
    - app/src/main/java/data/CatalogRepository.kt
  modified:
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt
    - app/src/test/java/com/example/stismartlib/LibraryRepositoryFacadeTest.kt
    - docs/wiki/data-layer.md
    - docs/wiki/architecture.md
    - docs/wiki/build-and-testing.md

key-decisions:
  - "CatalogRepository was assembled by scripted line-range extraction from the pre-plan facade, so moved code is verbatim; the only edit inside it is session.userType -> auth.session.userType in cartLimit"
  - "CLN-01 left unmarked here; plan 04-10 also declares it and closes it"
  - "data-layer.md refresh paragraph corrected from 'one after another' to parallel while the page was being rewritten (it was stale since the parallel refresh landed)"

duration: 25 min
completed: 2026-11-15
---

# Phase 4 Plan 09: CatalogRepository and the final facade Summary

CatalogRepository takes the last state group; LibraryRepository now declares no Compose state, makes no ApiClient call and forwards every member to AuthSessionRepository, CatalogRepository, DashboardListsRepository, PrintingRepository or ProfileRepository.

## Tasks

| Task | Commit | Result |
|---|---|---|
| 1. CatalogRepository + facade | 5b3a139 | 46 state declarations across the repositories, one sessionWriteLock, owners(repo) gains repo.catalog |
| 2. Facade tests + wiki | ae9ef3f | two new tests, three wiki pages |

## Verification

- `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest` passes; 209 `@Test` methods (207 + 2).
- Task 1 gates: facade has 0 state declarations and 0 `ApiClient.` lines; 46 declarations across `*Repository.kt`; lock declared only in AuthSessionRepository.kt; sign-in calls only in AuthSessionRepository.kt; nothing outside data/ changed under app/src/main/java; the four protected tests byte-identical to 14fbf32; LogoutClearsStateTest identical from the first @Test; SessionRoutingTest differs only by the staff-route line.
- Discrimination (temporary, reverted, not committed): a `mutableStateOf` field added to the facade made `facadeDeclaresNoComposeState` fail; constructing CatalogRepository with a second AuthSessionRepository made `featureRepositoriesShareOneAuth` fail.
- `graphify update .` run.

## data/ line counts

AuthSessionRepository 472, CartLimit 21, CartSync 19, CatalogRepository 263, ClearanceSchedule 30, CopyDetails 26, DashboardListsRepository 478, DashboardSummary 30, FloorPlanData 25, LibraryRepository 335, LibrarySchedule 41, LoginFlow 63, MyBooks 32, Paging 47, PrintingRepository 246, ProfileRepository 189, RepositoryHelpers 30, RepositoryProvider 26. All under 800.

## Deviations from Plan

None - plan executed as written. (A stray hung shell command mid-task 2 left the test file unedited the first time; the edit was redone, no files affected.)

## Known Stubs

None.

## Threat Flags

None.

## Self-Check: PASSED

CatalogRepository.kt exists; commits 5b3a139 and ae9ef3f are on HEAD; `git status --porcelain -- app/src docs/wiki` is clean.
