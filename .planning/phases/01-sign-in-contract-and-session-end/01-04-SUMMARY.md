---
phase: 01-sign-in-contract-and-session-end
plan: 04
subsystem: auth
tags: [session, sign-out, device-logout, retrofit, okhttp]
gap_ids: [G-01-1]
requires:
  - phase: 01-03
    provides: session-end handling and the routedLibraryApi test seam
provides:
  - Sign-out revokes its own server session (POST api/v1/auth/device/logout)
  - authInterceptor keeps a caller-set Authorization header on non-handshake paths
affects: [auth, session, docs/wiki]
tech-stack:
  added: []
  patterns: [fire-and-forget revoke on backgroundScope, reply never unwrapped]
key-files:
  created:
    - app/src/test/java/com/example/stismartlib/SignOutRevokeTest.kt
  modified:
    - app/src/main/java/network/LibraryApi.kt
    - app/src/main/java/network/ApiClient.kt
    - app/src/main/java/data/LibraryRepository.kt
    - docs/wiki/authentication-and-session.md
    - docs/wiki/web-vs-mobile-comparison.md
decisions:
  - "logout() stays synchronous and returns the background revoke Job? (null when no token); the reply is never unwrapped so it cannot fire onSessionEnded"
  - "Revoke carries the token read before the local clear; the interceptor honours that explicit header over the stored one"
metrics:
  tasks: 2
  completed: 2026-11-14
status: complete
commits: 2
plan_head_before: e0f4bb824cdf3fc316cd9253b7776a12ffead9a7
plan_head_after: ff47f07b707571c449098da86490741f7dc77943
actuals:
  tokens: 12000
  tasks: 2
  commits: 2
requirements: [REL-05, TEST-01]
---

# Phase 1 Plan 04: Sign-out revokes the server session Summary

In-app sign-out now sends a best-effort `POST api/v1/auth/device/logout` with the signed-out token, so the server's device gate no longer treats the phone's own old session as "another device" on the next sign-in (gap G-01-1).

## What changed

- `LibraryApi.deviceLogout(bearer, body)`: `@Headers("x-library-device: 1")`, returns `Response<Unit>`.
- `ApiClient.authInterceptor`: on non-handshake paths a request's own `Authorization` wins over the stored token; handshake paths still strip it (`LoginRequestBodyTest` green).
- `LibraryRepository.logout()`: reads the token, clears locally as before, then launches the revoke on `backgroundScope` with `ApiClient.api` captured at call time. Returns `Job?`. Carries the `// shortcut:` comment from the plan.
- `SignOutRevokeTest` (5 tests): wire request (POST, Bearer token-a, `x-library-device: 1`), no-token sends nothing, activity-renewed token is sent, 404/401/500/offline all still clear local state without ending a session, a late reply leaves the next sign-in alone. `@Before` installs the recording stub, so nothing reaches production.
- Wiki: logout rule and `deviceSwitchRequired` note in `authentication-and-session.md`; dated note on `LOGIN_DEVICES_ENABLED` in `web-vs-mobile-comparison.md`.

## Verification

- RED: first run failed to compile (`logout()` returned Unit).
- `./gradlew :app:testDebugUnitTest`: 156 tests, 0 failures, 0 errors (151 prior + 5 new).
- `./gradlew :app:compileDebugKotlin`: success. `graphify update .` ran.
- Human check (UAT Test 1, sign out after an activity ping then sign in again): NOT RUN, needs the emulator against production. Result: pending.

## Deviations from Plan

None. The plan's Task 1 tracer gate: automated verify re-run passed, expansion continued.

## Follow-up (not built)

Option B: complete the device switch (keep `switchToken` from `LoginData`, `POST /auth/device/switch`), optional OkHttp CookieJar / `device_session_id`, and copy for an offline sign-out. Needed if the human re-run still shows the other-device message or if a revoke is lost offline (re-sign-in within 10 minutes).

## Known Stubs

None.

## Threat Flags

None. T-01-11..T-01-14 mitigated as planned; T-01-15 accepted.

## Commits

- d26cf4a fix(01-04): sign-out revokes its own server session
- ff47f07 test(01-04): pin failed and late sign-out revoke replies; correct wiki

## Self-Check: PASSED
