---
phase: 12-account-and-sign-in-parity
plan: 02
subsystem: auth
tags: [change-password, retrofit, compose, kotlin, junit]
status: complete

requires:
  - phase: 12-account-and-sign-in-parity
    provides: passwordFormError and PasswordRules.kt from 12-01
provides:
  - Change password from Profile (POST api/v1/auth/change-password, web snake_case body, stored bearer)
  - Sign-out through logout() on success with a "Password changed" notice on the sign-in screen (PASSWORD_CHANGED_CODE)
  - Screen.ChangePassword route and ChangePasswordScreen, reusable by 12-03 for the forced mode
  - changePasswordError and CHANGE_PASSWORD_FALLBACK in auth/PasswordRules.kt
affects: [12-03, 12-04, account-and-sign-in-parity]

actuals:
  tokens: 7500
  tasks: 2
  commits: 2
plan_head_before: 1189f8cdf866f12fc42120fcd67735e32d4796bd
plan_head_after: 90f4da2bec1562eead015ba80142c1f8b3620cd5
commits: 2

tech-stack:
  added: []
  patterns:
    - "Passwords held in plain remember only, never saveable state or the repository"
    - "Client-side session-end reason code written after logout() under sessionWriteLock so the sign-in screen can show it"

key-files:
  created:
    - app/src/main/java/auth/ChangePasswordScreen.kt
    - app/src/test/java/com/example/stismartlib/ChangePasswordTest.kt
    - app/src/test/java/com/example/stismartlib/ChangePasswordRulesTest.kt
  modified:
    - app/src/main/java/network/dto/AuthDtos.kt
    - app/src/main/java/network/LibraryApi.kt
    - app/src/main/java/data/AuthSessionRepository.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/ui/feedback/UserFacingErrors.kt
    - app/src/main/java/auth/PasswordRules.kt
    - app/src/main/java/navigation/Screen.kt
    - app/src/main/java/navigation/NavGraph.kt
    - app/src/main/java/dashboard/DashboardScreen.kt
    - app/src/main/java/dashboard/account/ProfileScreen.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt

key-decisions:
  - "Success always returns to sign-in: the server revokes every session on a change"
  - "Sign-in notice is the fixed string equal to the server's success message (plan's flagged assumption)"
  - "The screen navigates to Login only when the nav graph has not already done it, so a second hop cannot drop the notice"

requirements-completed: [ACC-01]
---

# Phase 12 Plan 02: Change password from Profile Summary

**Profile now opens a Change password screen that posts the web's body with the bearer, applies the web's local rules, shows the server's own error text, and on success signs out through `logout()` with "Password changed. Sign in with your new password." on the sign-in screen.**

## Accomplishments

- Tracer (`015ba96`): `ChangePasswordRequest` and `ChangePasswordData` DTOs, `changePassword` (Retrofit, `AuthSessionRepository`, facade), `PASSWORD_CHANGED_CODE` with its `sessionEndedMessage` branch, `Screen.ChangePassword` and nav composable, `ChangePasswordScreen`, a Ghost "Change password" button in its own card on Profile (not in the drawer), and `onChangePassword` passed from `NavGraph` through `DashboardScreen`. `ChangePasswordTest` starts with 3 tests: body keys and Bearer with no Cookie, sign-out clears session and token and sets the reason, wrong current password keeps the session, a late `JWT_INVALID` keeps the notice.
- Rules (`90f4da2`): `changePasswordError` (empty current, web's 8-characters-and-match text, then the existing 72-byte rule), `CHANGE_PASSWORD_FALLBACK`, `passwordFormError` for errors, `BackHandler(enabled = isBusy)`, a preview, `ChangePasswordRulesTest` (5 tests) and four more `ChangePasswordTest` cases (validation text, unchanged password, pauses and conflicts pass through with the session kept, 401 ends the session).

## Verification

- `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug --console=plain`: 441 tests per variant (baseline 429 plus 12), 0 failures. `ChangePasswordTest` 7 tests, `ChangePasswordRulesTest` 5 tests. `LogoutClearsStateTest` and `SessionRoutingTest` pass unchanged.
- Tests use `ApiClient.apiOverride` with `routedLibraryApi` and synthetic passwords; nothing was sent to production.
- `graphify update .` ran after the last code change.

## DashboardScreen.kt staging

Ethan's uncommitted diff matched the plan exactly (ElmsCyan import removed and six colour lines changed to `MaterialTheme.colorScheme.onSurface`, seven hunks, nothing else). It was saved as a patch, reversed with `patch -R` against a copy of the working file (all hunks applied, offsets of 1 line), written as a blob with `git hash-object -w --path`, and staged with `git update-index --cacheinfo`. The `comm -12` check printed nothing; the commit holds only the `onChangePassword` parameter and the `ProfileScreen(onChangePassword = ...)` call, and `git diff` still shows his hunks unstaged.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Double navigation to sign-in could lose the success notice**
- **Found during:** Task 1
- **Issue:** On success `AuthSessionRepository` ends the session, which makes `AppNavGraph`'s `LaunchedEffect(isAuthenticated)` navigate to Login (the new route is deliberately not excluded). The plan's screen also navigates to Login. Two hops with `popUpTo(0)` recreate `LoginScreen`, and the first instance consumes the one-shot reason, so the notice could vanish.
- **Fix:** `ChangePasswordScreen` navigates only if the current route is not already Login. Whichever hop runs first wins and the other sees Login and does nothing.
- **Files modified:** `app/src/main/java/auth/ChangePasswordScreen.kt`
- **Commit:** `015ba96`

Commit trailer uses `Co-Authored-By: Claude Sonnet 5.5` (the attribution given for this run) instead of the plan's `Claude Opus 5.5` line.

## Deferred Issues

- The task 2 `human-check` (Ethan signs in on the emulator; capture Profile row and Change password screen in light, dark and large font) was not run: the agent never types credentials. It still needs doing, together with the production change checkpoint in 12-04.
- The two-hop navigation race and the notice display are covered by reasoning and the repository tests, not by a UI test.
- `AuthDtos.kt` keeps a double blank line before the new KDoc (the file already ended with a blank line); cosmetic.

## Known Stubs

None.

## Threat Flags

None. The only new surface is the planned authenticated `change-password` call, already in the plan's threat model (T-12-05 to T-12-09). The fields use plain `remember` (no `rememberSaveable` in the file), the repository keeps no password, and the Cookie header is asserted null.

## Self-Check: PASSED

- FOUND: ChangePasswordScreen.kt, ChangePasswordTest.kt, ChangePasswordRulesTest.kt
- FOUND commits: 015ba96, 90f4da2
