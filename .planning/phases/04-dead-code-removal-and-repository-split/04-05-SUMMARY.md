---
phase: 04-dead-code-removal-and-repository-split
plan: 05
subsystem: data
tags: [model-home, refactor, kotlin, repository-split]
status: complete

requires:
  - phase: 04-dead-code-removal-and-repository-split
    provides: 04-04 model home part 1 (LibraryModels.kt) and 04-02 rewritten UserType
provides:
  - UserType (STUDENT, FACULTY, fromServerRole, isStaffAccountRole) is declared once, in data/models/UserType.kt
affects: [04-06, 04-07, 04-08, 04-09, 04-10]

requirements-completed: [CLN-04]

actuals:
  tokens: 6000
  tasks: 1
  commits: 1
plan_head_before: ce090bb82f14da08bc42aac06d683667e5bf0b50
plan_head_after: d23d02cd799e0efb5f042cbfdfc55cde5b0fdb6d

tech-stack:
  added: []
  patterns:
    - "UserType lives in the model home package com.example.stismartlib.data.models, next to LibraryModels.kt"

key-files:
  created:
    - app/src/main/java/data/models/UserType.kt
  modified:
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/data/CartLimit.kt
    - app/src/main/java/session/SessionStore.kt
    - app/src/main/java/session/InMemorySessionStorage.kt
    - app/src/main/java/dashboard/DashboardScreen.kt
    - app/src/main/java/dashboard/account/ProfileScreen.kt
    - app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt
    - app/src/main/java/navigation/NavGraph.kt
    - app/src/main/java/navigation/Screen.kt
    - app/src/main/java/ui/preview/PreviewScaffold.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt
    - app/src/test/java/com/example/stismartlib/CartFlowTest.kt
    - app/src/test/java/com/example/stismartlib/UserTypeTest.kt
    - app/src/test/java/com/example/stismartlib/PrefsSessionStorageTest.kt
    - app/src/test/java/com/example/stismartlib/SessionStoreFallbackTest.kt
    - app/src/test/java/com/example/stismartlib/WebParityGapsTest.kt
    - app/src/test/java/com/example/stismartlib/support/TestDoubles.kt

key-decisions:
  - "UserType moved by git mv with only its package line changed, so the staff refusal (isStaffAccountRole) is unchanged (T-04-24)"

duration: 6 min
completed: 2026-11-15
---

# Phase 4 Plan 05: Model home part 2 (UserType) Summary

UserType moved by git mv from auth/ to data/models/ with only its package line changed, and all 18 importers now use com.example.stismartlib.data.models.UserType; 207 unit tests still pass.

## Accomplishments

- Task 1 (tracer): `git mv app/src/main/java/auth/UserType.kt app/src/main/java/data/models/UserType.kt`, package line changed to `com.example.stismartlib.data.models`; enum, `fromServerRole` and `isStaffAccountRole` are byte-identical to the 04-02 version (commit d23d02c).
- No typealias or copy is left; `auth/UserType.kt` no longer exists and no file under app/src imports `ui.auth.UserType`.
- LibraryModels.kt dropped its `ui.auth.UserType` import (same package now).

## Screen, preview and test edits (SC3)

Per the SC3 acknowledgement of 2026-11-15 recorded in CONTEXT.md, SC3 is met at the facade level. Every file below changed one import line only; the third verify command (changed lines outside data/ are all imports) passed:

- Screens and navigation: DashboardScreen.kt, ProfileScreen.kt, DashboardOverviewScreen.kt, NavGraph.kt, Screen.kt.
- Session classes: SessionStore.kt, InMemorySessionStorage.kt.
- Previews: PreviewScaffold.kt, ScreenPreviews.kt.
- Tests: UserTypeTest.kt, PrefsSessionStorageTest.kt, SessionStoreFallbackTest.kt, WebParityGapsTest.kt, support/TestDoubles.kt, and CartFlowTest.kt (see Deviations).
- Under data/: CartLimit.kt and LibraryRepository.kt import swap, LibraryModels.kt import deleted.

None of the six D-03 safety-net tests names UserType; none was edited, and the four 14fbf32 byte-identity tests still match 14fbf32.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] CartFlowTest.kt also imported UserType**
- **Found during:** Task 1 (git grep for importers)
- **Issue:** The plan's list of 17 importers missed CartFlowTest.kt; left unswapped, the test source set would not compile.
- **Fix:** Same import-line swap (`ui.auth.UserType` to `data.models.UserType`).
- **Files modified:** app/src/test/java/com/example/stismartlib/CartFlowTest.kt
- **Commit:** d23d02c

**Total deviations:** 1 auto-fixed (1 blocking). **Impact:** none; import line only, 18 importers instead of 17.

## Verification

- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest`: BUILD SUCCESSFUL; 207 `@Test` methods (UserTypeTest and StaffAccountTest included).
- UserType declared once, in data/models/UserType.kt; no `ui.auth.UserType` left under app/src; auth/UserType.kt absent.
- Moved file differs from HEAD's auth/UserType.kt only on the package line.
- `graphify update .` run. After the commit `git status --porcelain -- app/src docs/wiki` prints nothing.
- docs/wiki untouched; 04-06 Task 2 updates the wiki lines that name the UserType path. CLN-04 stays unchecked in REQUIREMENTS.md until 04-06 closes it.

## Known Stubs

None.

## Threat Flags

None.

## Self-Check: PASSED

- FOUND: app/src/main/java/data/models/UserType.kt
- MISSING (intended): app/src/main/java/auth/UserType.kt
- FOUND commit d23d02c
