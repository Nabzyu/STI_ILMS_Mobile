---
phase: 05-theme-top-bar-and-ui-tests
plan: 02
subsystem: testing
tags: [mockwebserver, compose-ui-test, instrumented-test, sign-in, session-end]
requires: [05-01]
provides:
  - FakeLibraryServer JUnit rule (MockWebServer wired into ApiClient.apiOverride with the app's own interceptors)
  - SignInAndSessionEndTest (3 instrumented tests on the Pixel_5 AVD)
  - sign-in coroutine scope on Dispatchers.Main.immediate (D-12)
  - CLN-06 top-bar guard
affects: []
tech-stack:
  added: ["com.squareup.okhttp3:mockwebserver 4.12.0 (androidTestImplementation only)"]
  patterns: ["fake API on device through the existing internal ApiClient.apiOverride seam"]
key-files:
  created:
    - app/src/androidTest/java/com/example/stismartlib/FakeLibraryServer.kt
    - app/src/androidTest/java/com/example/stismartlib/SignInAndSessionEndTest.kt
  modified:
    - gradle/libs.versions.toml
    - app/build.gradle.kts
    - app/src/main/java/auth/LoginScreen.kt
    - docs/wiki/build-and-testing.md
    - docs/wiki/known-gaps.md
    - .planning/codebase/TESTING.md
key-decisions:
  - "D-12 (confirmed by Ethan 2026-12-08, 05-CONTEXT.md D-12): LoginScreen's coroutine scope runs on Dispatchers.Main.immediate. A no-op in production, because rememberCoroutineScope already dispatches on the main thread; required because under Compose UI tests the sign-in coroutine resumes on an IO thread after withContext(Dispatchers.IO) and NavController.navigate throws (RESEARCH Pitfall 1)."
  - "Scope-level form used (not the per-launch fallback): committed LoginScreen.kt change is 3 insertions, 1 deletion"
  - "Top-bar guard counts Notifications by click label only; the drawer's Notifications row carries the same content description"
requirements-completed: [TEST-05, CLN-06]
duration: 30m
completed: 2026-12-09
status: complete
actuals:
  tokens: 3400
  tasks: 3
  commits: 3
plan_head_before: f4e968acbbfb7fda2efd1f3389c974963021b6bd
plan_head_after: e63cac8de5a807a8a528dab0d77df75441088ad0
---

# Phase 5 Plan 2: MockWebServer UI tests, top-bar guard, D-12 dispatcher Summary

Three Compose UI tests now run the real app on the camera-less Pixel_5 AVD against an on-device MockWebServer, covering sign-in to the dashboard, a server session end back to sign-in (identity cleared, Dark theme kept), and a one-Notifications / no-Messages top-bar guard; one production line in LoginScreen.kt keeps sign-in navigation on the main thread.

## What was built

- `mockwebserver` 4.12.0 in the version catalog (shared okhttp version ref) and `androidTestImplementation(libs.mockwebserver)`. Nothing else changed in Gradle.
- `FakeLibraryServer`: MockWebServer with a path dispatcher (sign-in reply, `SESSION_EXPIRED` 401 once `expireSession` is set, 404 otherwise), reached through `ApiClient.apiOverride` with `ApiClient.networkInterceptors(false)`. Teardown order: sign out and join (the revoke still reaches the fake), clear the override, shut the server down.
- `SignInAndSessionEndTest`: `signInReachesDashboard`, `topBarHasOneNotificationsAndNoMessages`, `sessionEndReturnsToSignIn`. The session-end test also proves the auth interceptor ran, since a session only ends when the failing request carried the stored token.
- `LoginScreen.kt`: `rememberCoroutineScope { Dispatchers.Main.immediate }`, the `Dispatchers` import and one comment line.
- Docs: new "Instrumented tests" subsection in `docs/wiki/build-and-testing.md` (ThemeModeTest and ThemePrefsTest named), `known-gaps.md` drops the duplicate top-bar bullet and the "no instrumented tests" bullet, `.planning/codebase/TESTING.md` stale statements corrected.

## Verification results

| Gate | Result |
|------|--------|
| Unit suites, executed totals from result XML | testDebugUnitTest 420 tests, 0 failures, 0 errors; testReleaseUnitTest 420 tests, 0 failures, 0 errors |
| Connected run (Pixel_5 AVD), 7 tests, 0 failed, 0 skipped | SignInAndSessionEndTest 3/3 pass (signInReachesDashboard, topBarHasOneNotificationsAndNoMessages, sessionEndReturnsToSignIn); ThemePrefsTest 4/4 pass |
| Dashboard dark check | Used the drawer toggle content description ("Switch to light mode" present, "Switch to dark mode" absent); the luminance fallback was not needed there. Sign-in screen after session end checked by mean luminance < 0.5 |
| LoginScreen.kt staged diff before commit | 3 insertions, 1 deletion, only removed line the old scope line; working file vs index 3/4 (Ethan's) |
| LoginScreen.kt after the commit | `git show --numstat HEAD` 3/1; nothing staged; `git diff --numstat HEAD` 3/4 (Ethan's colour hunk intact); DashboardScreen.kt still 7/8 |
| Release untouched since 6c193cb | pass: no change under network/, res/xml, src/debug or STIOrmocLibraryApp.kt; no `apiOverride =` in app/src/main; app/build.gradle.kts +1/-0; no production host in androidTest; only schoolId in androidTest is TEST0001 |
| Doc gate | pass |
| Device reset | app not installed, `cmd uimode night` reports no, emulator shut down with `adb emu kill` (no device listed) |

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] CLN-06 guard counted the drawer's Notifications row as a second button**
- **Found during:** Task 2, first run of `topBarHasOneNotificationsAndNoMessages` (`expected:<1> but was:<2>`)
- **Issue:** the plan's matcher (`clickLabel("Notifications") or hasContentDescription("Notifications")`) also matches the drawer item, whose icon has `contentDescription = item.label` (DashboardScreen.kt line 289). That is the drawer entry, not a duplicate top-bar icon; the top bar has the single HeaderIconButton (click label "Notifications").
- **Fix:** the Notifications count uses the click label only, with a comment saying why. The Messages check stays broad (click label, content description and text, all expected 0). No production code touched; DashboardScreen.kt unchanged.
- **Known limit:** a future duplicate built as a standard `IconButton` with only a content description would not be caught by the Notifications count; a duplicate built like the current `HeaderIconButton` would be.
- **Files modified:** `SignInAndSessionEndTest.kt`
- **Commit:** 0a7942b

Otherwise the plan was executed as written.

## Decisions Made

- D-12 (confirmed by Ethan 2026-12-08, 05-CONTEXT.md D-12): the sign-in scope in LoginScreen.kt runs on `Dispatchers.Main.immediate`. A no-op in production; required by Compose UI tests (RESEARCH Pitfall 1). Scope-level form worked first time, so the per-launch fallback was not used.
- Only this hunk of LoginScreen.kt is committed, staged through an index copy built from HEAD; Ethan's uncommitted colour edits stay in the working tree.

## Issues Encountered

None beyond the matcher deviation above.

## Known Stubs

None.

## Threat Flags

None. The test seam was already in production code (`internal`, set only from androidTest); no new endpoint, auth path or config.

## Commits

- e312bfa test(05-02): sign in against a fake API on the emulator and keep sign-in navigation on the main thread (libs.versions.toml, build.gradle.kts, LoginScreen.kt, FakeLibraryServer.kt, SignInAndSessionEndTest.kt)
- 0a7942b test(05-02): guard session-end routing and the top bar's single Notifications button (SignInAndSessionEndTest.kt)
- e63cac8 docs(05-02): describe the instrumented tests and how to run them (build-and-testing.md, known-gaps.md, TESTING.md)

## Self-Check: PASSED

- FakeLibraryServer.kt, SignInAndSessionEndTest.kt exist; the three task commits are ancestors of HEAD; each commit holds only the paths the plan names; none of Ethan's dirty files or hunks were staged.
