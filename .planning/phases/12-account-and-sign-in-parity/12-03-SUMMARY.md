---
phase: 12-account-and-sign-in-parity
plan: 03
subsystem: auth
tags: [forced-password-change, session-routing, retrofit, compose, kotlin, junit]
status: complete

requires:
  - phase: 12-account-and-sign-in-parity
    provides: ChangePasswordScreen, Screen.ChangePassword and PASSWORD_CHANGED_CODE from 12-02
provides:
  - mustChangePassword on LoginData, MeUser, LoginStep.Authenticated and LibrarySession (memory only, never on disk)
  - homeRouteFor(session) and shouldOpenForcedChange(session, route) in NavGraph
  - Forced mode on ChangePasswordScreen (temporary-password copy, "Temporary password" label, Log out button, back signs out)
  - ApiClient.onPasswordChangeRequired hook for 403 PASSWORD_CHANGE_REQUIRED on the current token
  - Restore from GET /auth/me reads the flag; offline start learns it from the first refusal
affects: [12-04, account-and-sign-in-parity]

actuals:
  tokens: 14500
  tasks: 3
  commits: 3
plan_head_before: e6ef8ae2e9667d36730ca34f705c6f4348063565
plan_head_after: 703a90a1d7300ec516e82fb056a6333c6b987ea5
commits: 3

tech-stack:
  added: []
  patterns:
    - "Forced mode is derived from session.mustChangePassword, never a nav argument, so a restored back stack cannot turn it off"
    - "Flag lives inside the LibrarySession value, so every sign-out and server end resets it with no extra repository state"
    - "403 hook fires only when the request carried the current stored token and only marks an authenticated session"

key-files:
  created:
    - app/src/test/java/com/example/stismartlib/MustChangePasswordTest.kt
  modified:
    - app/src/main/java/network/dto/AuthDtos.kt
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/data/LoginFlow.kt
    - app/src/main/java/data/AuthSessionRepository.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/network/SessionErrors.kt
    - app/src/main/java/network/ApiClient.kt
    - app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt
    - app/src/main/java/com/example/stismartlib/MainActivity.kt
    - app/src/main/java/navigation/NavGraph.kt
    - app/src/main/java/auth/LoginScreen.kt
    - app/src/main/java/auth/ChangePasswordScreen.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt
    - app/src/test/java/com/example/stismartlib/SessionRoutingTest.kt

key-decisions:
  - "Exit button on the forced screen reads Log out (the drawer's wording); the web page has no such button"
  - "403 PASSWORD_CHANGE_REQUIRED is not added to SessionEndingCodes: it marks the session, it does not end it"

requirements-completed: [ACC-01]
---

# Phase 12 Plan 03: Forced password change Summary

**A temporary-password account can no longer reach the dashboard: sign-in, code verify, device switch, an app restart and a mid-session 403 all land on the Change password screen in its forced mode, and leaving it signs out.**

## Accomplishments

- Tracer (`bd5575c`): the flag on `LoginData`, `LoginStep.Authenticated` and `LibrarySession`; `homeRouteFor`; `LoginScreen.goToWorkspace` navigates to it; `ChangePasswordScreen` forced mode with the web's wording ("The library set a temporary password for you. Choose your own password to continue.", "Temporary password"), a Ghost "Log out" button, and `BackHandler(enabled = forced || isBusy)` signing out through `logout()` (D-10). Tests: 4 in `MustChangePasswordTest` (verify, ordinary and absent field, device switch, sign-out and server end clear the flag) and 3 in `SessionRoutingTest`.
- Restore (`f652678`): `MeUser.mustChangePassword` read into the session on an online restore, `MainActivity` starts on `homeRouteFor`, and a "Change password · temporary · Dark" preview. Two more tests (written first, one failed before the change).
- Mid-session (`703a90a`): `PASSWORD_CHANGE_REQUIRED_CODE`, `ApiClient.onPasswordChangeRequired` called from `endSessionIfNeeded` for a current-token reply, `AuthSessionRepository.onPasswordChangeRequired` (authenticated sessions only), facade method, wiring in `STIOrmocLibraryApp.onCreate`, `shouldOpenForcedChange` and a `LaunchedEffect` in `AppNavGraph`. Four more `MustChangePasswordTest` cases (marks signed-in session, older token ignored, signed-out ignored, offline start learns it) and two `SessionRoutingTest` cases.

## Verification

- `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug --console=plain`: 456 tests per variant (baseline 441 plus 15), 0 failures. `MustChangePasswordTest` 10, `SessionRoutingTest` 9, `SessionEndMappingTest` 14, `RestoreOfflineTest`, `UnsupportedAccountTest`, `LogoutClearsStateTest` pass unchanged.
- No-persistence guard: `grep -c mustChangePassword session/SessionStore.kt` prints 0.
- Tests use `ApiClient.apiOverride` with `routedLibraryApi`, synthetic users; nothing was sent to production.
- `graphify update .` ran after the last code change.

## Staging of guarded files

Both diffs matched the plan exactly before the first edit. LibraryModels.kt: only the `coverColor 0xFF003399` line. LoginScreen.kt: the ElmsCyan import removal and three colour lines (four hunks). Each was saved as a patch, reversed with `patch -R` against a copy (all hunks applied, LoginScreen with 1-line offsets), written with `git hash-object -w --path`, and staged with `git update-index --cacheinfo`. The `comm -12` check printed nothing for both. The Task 1 commit holds only this plan's hunks (the flag fields in LibraryModels.kt; the `homeRouteFor` import and navigate line in LoginScreen.kt), and `git diff` still shows all of Ethan's hunks unstaged.

## Deviations from Plan

None - plan executed as written. Commit trailer is `Co-Authored-By: Claude Sonnet 5.5` (the attribution given for this run) instead of the plan's `Claude Opus 5.5` line. In Task 1 the implementation edits were made before the tracer tests were written (the plan lists tests as "written first"); Tasks 2 and 3 saw their tests fail first.

## Deferred Issues

- The Task 3 `human-check` (Ethan opens the "Change password · temporary · Dark" preview in Android Studio) was not run by the agent. The on-device forced flow needs John to set a temporary password on Ethan's test account (12-04 checkpoint).
- The forced-screen navigation and the dashboard redirect effect are covered by pure-function tests and reasoning, not a UI test.
- `leaveForced()` navigates to Login directly while the nav graph's own session-end effect may also try; the effect no-ops once the route is Login (same shape as the dashboard's `onLogout`).

## Known Stubs

None.

## Threat Flags

None. The only new surface is the planned handling of the server's must-change signal (T-12-10 to T-12-13). The flag is not written to `SessionStore`, is reset by every sign-out and server end, and the 403 hook ignores older-token and signed-out replies.

## Self-Check: PASSED

- FOUND: MustChangePasswordTest.kt
- FOUND commits: bd5575c, f652678, 703a90a
