---
phase: 07-mobile-session-refresh-token
plan: 08
subsystem: auth
tags: [refresh-token, idle-timeout, offline, session-restore, wiki]
requires: ["07-06"]
provides:
  - "Idle tracker and /auth/activity pings run only for sessions without a refresh token"
  - "restoreSession keeps a saved session signed in when the app opens offline"
  - "Wiki pages describe the 30-day phone session, offline launch, revoke, known-phone sign-in and the legacy idle path"
affects: [07-11]
actuals:
  tokens: 14000
  tasks: 3
  commits: 4
plan_head_before: 2aa6e1a
plan_head_after: 994759de3ba8baf431b091877e21a34114e2f190
key-files:
  created:
    - app/src/test/java/com/example/stismartlib/LegacyIdleGateTest.kt
    - app/src/test/java/com/example/stismartlib/RestoreOfflineTest.kt
  modified:
    - app/src/main/java/data/AuthSessionRepository.kt
    - docs/wiki/authentication-and-session.md
    - docs/wiki/networking-and-api.md
key-decisions:
  - "One private startIdleTrackerIfLegacy() serves completeSignIn, the online restore and the offline restore; it returns whether the session is legacy so restore pings only then"
  - "The offline branch calls coroutineContext.ensureActive() first so a cancelled restore throws CancellationException instead of signing in"
requirements-completed: [SES-05, SES-03]
completed: 2026-11-16
status: complete
---

# Phase 07 Plan 08: Idle gate and offline launch Summary

**A session with a refresh token no longer idles out or pings the server, a saved session opens signed in on a phone with no signal, and sessions from today's server (no refresh token) behave exactly as before.**

## Accomplishments

- `AuthSessionRepository.startIdleTrackerIfLegacy()` starts the tracker only when `sessionStore.refreshToken() == null`. `completeSignIn` and `restoreSession` use it, and `restoreSession` sends `/auth/activity` only for a legacy session. `onUserInteraction` and `checkIdleTimeout` already return early when the tracker is inactive, so `MainActivity` is unchanged.
- `restoreSession` has an `IOException` branch: it rebuilds `LibrarySession` from the stored identity, returns true, writes nothing and sets no `sessionEndReason`. A stored staff role still ends the session with `STAFF_ACCOUNT_NOT_SUPPORTED`. A rejected refresh (`ApiException`) still returns false and clears the store.
- Wiki: new "Refresh token and the 30-day phone session" section and a "legacy sessions only" idle section in `authentication-and-session.md`; interceptor chain order, refresh endpoints and handshake paths in `networking-and-api.md`.

## Tests

- `LegacyIdleGateTest` (5): refresh session sends no pings, is still signed in 11 minutes later, restore sends only `/auth/me`; legacy sign-in still pings and idles out with `SESSION_IDLE`; legacy restore still pings and idles out.
- `RestoreOfflineTest` (6): legacy and refresh sessions stay signed in offline; expired access token plus no signal keeps the old pair; stored staff role offline ends the session; rejected refresh at launch signs out; a cancelled restore ends with `CancellationException` and does not sign in.
- Task 1 RED seen first (3 of 5 failed), Task 2 RED seen first (4 of 6 failed), then green.
- Full suite: 259 tests, 0 failures (baseline 248 + 11).

## Deviations from Plan

None - plan executed as written. Small additions beyond the listed behaviour: the `ensureActive()` call (needed for the cancellation truth) and a test for the staff-role-offline case.

## Known Stubs

None.

## Threat Flags

None. Offline restore shows only the stored identity (T-07-29); no list is cached on disk.

## Notes for Ethan

- Until John deploys the refresh server change, production sessions have no refresh token and keep the 10-minute idle rule. Plan 07-11 deletes that path after the route probe.
- An offline-restored session is only confirmed on the next online call; if the server rejects it then, the student returns to sign-in through the normal path.

## Self-Check: PASSED

- LegacyIdleGateTest.kt, RestoreOfflineTest.kt, both wiki pages and AuthSessionRepository.kt exist and are committed (8de3453, f5a66c8, 994759d).
- Full suite green after the last code commit; plan wiki greps pass.
