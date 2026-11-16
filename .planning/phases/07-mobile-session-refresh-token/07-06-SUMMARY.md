---
phase: 07-mobile-session-refresh-token
plan: 06
subsystem: auth
tags: [refresh-token, device-cookie, sign-in, sign-out, revoke]
requires: ["07-04"]
provides:
  - "Sign-in identifies the phone: client:mobile, stored device cookie and device_session_id"
  - "Sign-out revokes the refresh token via POST /auth/refresh/revoke in the background"
affects: [07-07, 07-11]
actuals:
  tokens: 9000
  tasks: 2
  commits: 2
plan_head_before: a65afe5d64df3a201f0af51223c0c01bf8f0a731
plan_head_after: c3cbbc14a3f541423bdbd7fd0b9b3abd94b96f49
key-files:
  created:
    - app/src/test/java/com/example/stismartlib/KnownDeviceSignInTest.kt
    - app/src/test/java/com/example/stismartlib/RefreshRevokeTest.kt
  modified:
    - app/src/main/java/data/LoginFlow.kt
    - app/src/main/java/network/dto/AuthDtos.kt
    - app/src/main/java/network/LibraryApi.kt
    - app/src/main/java/data/AuthSessionRepository.kt
    - app/src/test/java/com/example/stismartlib/support/TestDoubles.kt
    - app/src/test/java/com/example/stismartlib/LoginRequestBodyTest.kt
    - app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt
key-decisions:
  - "Revoke and legacy device logout share one background launcher taking the call as a lambda; neither reply is unwrapped"
requirements-completed: [SES-04, SES-06]
completed: 2026-11-16
status: complete
---

# Phase 07 Plan 06: Known-device sign-in and refresh revoke Summary

**The phone now says it is the phone at sign-in (client, device cookie, device_session_id) so a known phone on the new server gets a token with no emailed code, and sign-out clears local state then revokes the refresh token in the background, even with an expired access token.**

## Accomplishments

- `loginRequestFor(schoolId, password, deviceSessionId)` adds `client:"mobile"` and `device_session_id`; `LibraryApi.login` sends the stored cookie as `Cookie`; `verifyLoginCode` also sends `client:"mobile"`. The body still never carries `login_as` or an Authorization header.
- `AuthSessionRepository.login` already handled a token reply through `interpretLoginData`, so a known phone signs in directly and stores its refresh token; an `otpRequired` reply still leads to the code step.
- `logout()` reads the access and refresh token inside the lock, clears local state, then launches either `revokeRefresh(RefreshRequest(refresh))` (no Bearer, no prior refresh) or, for a legacy session, `deviceLogout("Bearer ...")` exactly as before. `isAuthHandshakePath` already listed `/auth/refresh/revoke`, so the interceptors pass it through untouched.

## Verification

- `./gradlew :app:testDebugUnitTest --console=plain`: 248 tests, 0 failures, 0 errors (238 baseline + 10: KnownDeviceSignInTest 3, RefreshRevokeTest 5, LoginRequestBodyTest +1, LogoutClearsStateTest +1). `@Test` count 248, above the 228 floor.
- RED seen first: Task 1 failed to compile against the old signatures; RefreshRevokeTest's three revoke cases failed before the implementation.
- Revoke replies 200, 401, 404, 500 and IOException all leave `onSessionEnded` uncalled and `sessionEndReason` null; a late reply (latch) leaves the next sign-in alone.
- LogoutClearsStateTest diff removes no line of the existing tests (imports and one appended test only). All 200 stubs go through `ok(data)`; identities are synthetic.
- `graphify update .` run after the code changes.

## Commits

| Hash | Subject |
| --- | --- |
| f7eb312 | feat(07-06): sign in as the phone so a known device skips the emailed code |
| c3cbbc1 | feat(07-06): revoke the refresh token in the background on sign-out |

## Deviations from Plan

**1. [Process] Wire-level login test uses `api.login(..., cookie)` directly.** The plan's "recorded /auth/login Cookie header" is asserted in both LoginRequestBodyTest (API level) and KnownDeviceSignInTest (through `repository.login`).

**2. [Process] KnownDeviceSignInTest has a third test** (code check sends `client:"mobile"`, cookie and `device_session_id`), as the plan's last sentence requires.

**3. [Process] STATE.md, ROADMAP.md and REQUIREMENTS.md not updated** (Ethan's uncommitted edits; skipped as instructed).

## Known Stubs

None.

## Threat Flags

None. T-07-22 (single Retrofit client, cleartext forbidden in release), T-07-23 (revoke authenticated by the refresh token itself), T-07-24 (reply never unwrapped, latch test) are in place.

## Needs Ethan

- Revoke is best effort: if the request never lands (offline, app killed right after sign-out) the server session lives on until it expires, and the 30-day refresh token stays valid. Same shortcut as the old device logout, recorded in a code comment.
- Nothing blocking.

## Self-Check: PASSED

- KnownDeviceSignInTest.kt and RefreshRevokeTest.kt exist; commits f7eb312 and c3cbbc1 are on feat/web-parity-gaps; full suite green at 248.
