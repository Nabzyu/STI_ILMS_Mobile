---
phase: 12-account-and-sign-in-parity
plan: 01
subsystem: auth
tags: [password-recovery, retrofit, compose, kotlin, junit]
status: complete

requires:
  - phase: 07-mobile-session-refresh-token
    provides: sign-in code step and handshake-path rules the link request reuses
provides:
  - Forgot password as the web's emailed-link flow (POST api/v1/auth/password-recovery/link)
  - auth/PasswordRules.kt shared form rules (wait, labels, identifier check, passwordFormError)
  - removal of the in-app code reset (calls, DTOs, repository and facade methods, reset token)
  - recovery error copy aligned to the server's words
affects: [12-02, 12-03, 12-04, account-and-sign-in-parity]

actuals:
  tokens: 8600
  tasks: 3
  commits: 3
plan_head_before: 40b20d9466fe3f58a37341a6b97e463fcaec9239
plan_head_after: f9ae599cb08cb6ecaf6ae84aeac9dd698c5afaab
commits: 3

tech-stack:
  added: []
  patterns:
    - "Pure form rules in auth/PasswordRules.kt, tested without Compose"
    - "Saveable wait counter driven by LaunchedEffect(waitSecondsLeft) so rotation keeps the 60 s wait"

key-files:
  created:
    - app/src/main/java/auth/PasswordRules.kt
    - app/src/test/java/com/example/stismartlib/PasswordResetLinkTest.kt
  modified:
    - app/src/main/java/auth/ForgotPasswordScreen.kt
    - app/src/main/java/network/dto/AuthDtos.kt
    - app/src/main/java/network/LibraryApi.kt
    - app/src/main/java/data/AuthSessionRepository.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt
    - app/src/main/java/ui/feedback/UserFacingErrors.kt
    - app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt
    - app/src/test/java/com/example/stismartlib/SessionErrorsTest.kt

key-decisions:
  - "Web intro sentence naming Staff and the library administrator kept verbatim (D-12, per plan)"
  - "Success message passed through sanitizeApiMessage; the wait starts only after a success, as on the web"
  - "clearPendingRecovery and the activation grant kept; only the reset token went"

requirements-completed: [ACC-02, ACC-03]
---

# Phase 12 Plan 01: Forgot password as the web link flow Summary

**Forgot password now posts `{identifier}` to password-recovery/link with no token, shows the server's neutral message and waits 60 seconds; the in-app code reset is gone.**

## Accomplishments

- Tracer (`102ef47`): DTOs, `passwordRecoveryLink`, `requestPasswordResetLink` (repository and facade), `PasswordRules.kt`, a one-step `ForgotPasswordScreen` with the web's wording and 60 s wait, the two code-step previews removed, and `PasswordResetLinkTest` (7 tests: body has one trimmed key, case kept, no Authorization header with a stored session, 429 leaves the session, button labels, wait, blank check, validation text).
- Deletion (`711625d`): the three code-reset Retrofit calls, six DTOs, three repository methods and their facades, `PasswordResetChallenge`, and the in-memory reset token. The activation grant, `clearPendingRecovery`, `LoginCodeStep`, `newPasswordError` and `isValidLoginCode` stay. The negative grep over `app/src` is clean.
- Copy (`f9ae599`): `RECOVERY_RATE_LIMITED` reads "Too many code requests. Please wait 15 minutes." and `PASSWORD_UNCHANGED` reads "Choose a password different from your current password."; three dead recovery-code branches removed. `PasswordResetLinkTest` is now 9 tests; `SessionErrorsTest` pins the `/link` handshake path.

## Verification

- `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain`: 429 tests each, 0 failures, 0 skipped. `:app:assembleDebug` succeeds.
- Tests use `ApiClient.apiOverride` with `routedLibraryApi` and synthetic identifiers; nothing was sent to production.
- `graphify update .` ran after the last code change.

## LibraryModels.kt staging

Ethan's uncommitted Book `coverColor` line (0xFF0B5EA2 to 0xFF003399) was the only diff there, as the plan expected. It was staged through an index copy (his patch reversed with `patch -R`, blob via `git hash-object -w --path`, `git update-index --cacheinfo`). The commit holds only the `PasswordResetChallenge` removal; `git diff` still shows his line unstaged.

## Deviations from Plan

None - plan executed exactly as written.

Commit trailer uses `Co-Authored-By: Claude Sonnet 5.5` (the attribution given for this run) instead of the plan's `Claude Opus 5.5` line.

## Deferred Issues

- `docs/wiki/authentication-and-session.md` (lines 44-45), `docs/wiki/error-handling.md` (line 35) and `docs/plans/2026-10-19-library-revision-parity.md` still describe the removed code reset and the three removed codes. Outside this plan's file list; a docs pass should update them.
- Visual check of the new screen on an emulator was not run; the browser half of the reset is Ethan's check in 12-04.

## Known Stubs

None.

## Threat Flags

None. The only new surface is the planned unauthenticated `/link` route, already in the plan's threat model.

## Self-Check: PASSED

- FOUND: PasswordRules.kt, PasswordResetLinkTest.kt, ForgotPasswordScreen.kt
- FOUND commits: 102ef47, 711625d, f9ae599
