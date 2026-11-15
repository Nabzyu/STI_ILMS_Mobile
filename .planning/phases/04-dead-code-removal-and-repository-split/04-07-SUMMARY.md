---
phase: 04-dead-code-removal-and-repository-split
plan: 07
subsystem: data
tags: [repository-split, auth, profile, kotlin, session]
status: complete

requires:
  - phase: 04-dead-code-removal-and-repository-split
    provides: 04-02 applyPreviewSessionEndReason, 04-06 model home (all domain types under data/models/)
provides:
  - AuthSessionRepository owns session state, sign-in (login, verifyLoginCode, switchDevice), recovery, activation, restore, idle, sign-out, the one session lock and the shared load bookkeeping
  - ProfileRepository owns profile state and functions and writes identity back through auth.session
  - LibraryRepository is a facade for both (forwarders read through) and still holds catalog, lists and printing until 04-08 and 04-09
affects: [04-08, 04-09, 04-10]

requirements-completed: [CLN-01]

actuals:
  tokens: 26000
  tasks: 2
  commits: 2
plan_head_before: 8633e950eebd72b82889cb8f70d13dece7132da3
plan_head_after: 67504d5ed6e9fa46dd30f2cbcbe2f7ceb5947625

tech-stack:
  added: []
  patterns:
    - "Feature repositories take AuthSessionRepository in the constructor and call auth.tracked, auth.beginLoad, auth.endLoad, auth.failureOf and synchronized(auth.sessionWriteLock)"
    - "One facade reset: AuthSessionRepository.endLocalSession() calls clearFeatures() (the facade's clearFeatureData()) inside the session lock"

key-files:
  created:
    - app/src/main/java/data/AuthSessionRepository.kt
    - app/src/main/java/data/ProfileRepository.kt
  modified:
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt

key-decisions:
  - "Auth and profile code moved by line-range cut and paste (script), then only the plan's visibility changes (sessionWriteLock, beginLoad, endLoad, failureOf, tracked internal; lastError and lastRefreshFailures internal set)"
  - "The facade holds profile as profileRepository (the facade already has a public profile property); forwarders are get()-only vals or one-line functions, and no forwarder assigns a private-set auth field"
  - "LibraryRepository keeps its private companion MAX_PRINT_DOCUMENT_BYTES; it belongs to printing and moves in 04-09"

duration: 25 min
completed: 2026-11-15
---

# Phase 4 Plan 07: Auth and profile repositories Summary

AuthSessionRepository (one session lock, guarded loads, sign-in including switchDevice, sign-out reset through one facade call) and ProfileRepository (profile state, identity write-back through auth.session) are extracted behind the LibraryRepository facade; screens, previews and the protected tests are untouched.

## Accomplishments

- Task 1 (tracer): moved every auth member verbatim into AuthSessionRepository, including the c39e538 and b7a4830 sign-in calls (unwrapSignIn, deviceCookie, accessTokenCookie, deviceSessionIdOf, DeviceSwitchRequest, finishSignIn, deviceSwitchError, interpretLoginData). endLocalSession() now runs resetSessionState(), which calls clearFeatures() and then auth's own epoch, isLoading, lastRefreshFailures and lastError reset, all inside the same lock as before. logout() still reads the stored token first and never reads session.
- The facade builds `internal val auth`, forwards session (get and set) and every public auth member, replaces clearLocalData() with private clearFeatureData() (non-auth lines verbatim), and names auth explicitly in remaining feature code (auth.tracked, auth.beginLoad, auth.endLoad, auth.failureOf, auth.lastError, auth.lastRefreshFailures, synchronized(auth.sessionWriteLock)).
- Task 2: moved the five profile state fields, applyPreviewProfile, loadProfile, loadProfileAvatar, refreshProfileScreen, saveProfile, uploadProfileAvatar and the two mappers into ProfileRepository; session reads and writes became auth.session. The facade forwards them and calls profileRepository.clear() from clearFeatureData().
- LogoutClearsStateTest: only the owners(repo) helper changed (listOf(repo, repo.auth, repo.profileRepository)); every line from the first @Test to the end is byte-identical to 14fbf32.

## Verification

- `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest` exits 0; 207 @Test methods.
- One lock: `sessionWriteLock = Any()` appears only in AuthSessionRepository.kt; every `synchronized(` in data/ locks sessionWriteLock.
- 46 Compose state declarations across data/*Repository.kt (baseline 46).
- RefreshStudentDataTest, SignOutRevokeTest, SessionEndMappingTest and LateReplyAccountGuardTest are byte-identical to 14fbf32; SessionRoutingTest differs only by the one staff-route line from 04-02.
- The facade holds no sign-in call, finishSignIn, deviceSwitchError or interpretLoginData (grep count 0; baseline 32 lines for the wider pattern).
- `git status --porcelain -- app/src/main/java` shows nothing outside data/; after the last task commit `git status --porcelain -- app/src docs/wiki` prints nothing.
- `graphify update .` run.

Line counts: AuthSessionRepository.kt 472, ProfileRepository.kt 189, LibraryRepository.kt 1107 (was 1619). @Test total 207.

## Deviations from Plan

**1. [Note - acceptance criterion not reachable yet] Facade still over 800 lines**
- **Found during:** Task 1 acceptance check ("every file under data/ is under 800 lines").
- **Issue:** LibraryRepository.kt is 1107 lines after this plan. It still holds catalog, lists and printing, which move in 04-08 and 04-09; no part of this plan's scope can shrink it further without moving those groups early.
- **Fix:** none; the two new files are under 800 lines. The facade reaches the ceiling when 04-08 and 04-09 land.
- **Files modified:** none.

**2. [Rule 1 - Bug, self-introduced] Range slip while cutting applyPreviewProfile**
- **Found during:** Task 2, reading the new ProfileRepository.kt before compiling.
- **Issue:** the cut range took one line too many and carried `cartLimit()` into ProfileRepository.
- **Fix:** removed it there and restored the identical line in the facade before any build or commit; no commit contains the slip.
- **Files modified:** ProfileRepository.kt, LibraryRepository.kt.

**Total deviations:** 1 auto-fixed (self-corrected before commit), 1 note. **Impact:** none on behaviour or tests.

## Known Stubs

None.

## Threat Flags

None. No new network, auth or file surface; T-04-10 to T-04-12 mitigated by the owner-list update, the single lock and the unchanged late-reply tests.

## Follow-ups for the user (not done, out of scope)

Per the plan's move-verbatim rule, loaders without tracked(...) (loadMyBooks, loadInLibraryUses, loadClearance, loadProfile, refreshProfileScreen, the notification mutators) were left as they were.

## Commits

- 12058be refactor(04-07): extract AuthSessionRepository behind the facade
- 67504d5 refactor(04-07): extract ProfileRepository behind the facade

## Self-Check: PASSED

AuthSessionRepository.kt and ProfileRepository.kt exist; commits 12058be and 67504d5 are ancestors of HEAD.
