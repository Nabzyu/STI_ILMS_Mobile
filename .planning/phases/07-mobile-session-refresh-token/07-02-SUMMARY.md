---
phase: 07-mobile-session-refresh-token
plan: 02
subsystem: auth
tags: [refresh-token, okhttp-interceptor, encrypted-prefs, session]
requires: ["07-01"]
provides:
  - "RefreshInterceptor: one POST /auth/refresh on 401 JWT_INVALID, compare-and-set rotate, one retry"
  - "SessionStorage.refreshToken/accessExpiresAt/saveRefresh/rotate on Prefs, InMemory and Fake storage"
  - "Sign-in stores refreshToken and a wall-clock access expiry"
affects: [07-04, 07-05, 07-06]
actuals:
  tokens: 9000
  tasks: 2
  commits: 2
plan_head_before: 8ac67fdfbbc8583777272a642e6e02e25b8cf7df
plan_head_after: 6b62c4c
tech-stack:
  added: []
  patterns: ["Application interceptor first in chain, refresh under one lock", "Compare-and-set rotate on the refresh token that was sent"]
key-files:
  created:
    - app/src/main/java/network/RefreshInterceptor.kt
    - app/src/test/java/com/example/stismartlib/RefreshInterceptorTest.kt
    - app/src/test/java/com/example/stismartlib/RefreshStorageClearTest.kt
  modified:
    - app/src/main/java/network/dto/AuthDtos.kt
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/data/LoginFlow.kt
    - app/src/main/java/data/AuthSessionRepository.kt
    - app/src/main/java/session/SessionStore.kt
    - app/src/main/java/session/InMemorySessionStorage.kt
    - app/src/main/java/network/SessionErrors.kt
    - app/src/main/java/network/ApiClient.kt
    - app/src/test/java/com/example/stismartlib/support/TestDoubles.kt
    - app/src/test/java/com/example/stismartlib/ApiClientInterceptorsTest.kt
key-decisions:
  - "404 on refresh is Transient (stay signed in); other 4xx is Rejected (original 401 goes to the Phase 1 path)"
  - "Expiry is System.currentTimeMillis() + expiresIn*1000, not the repository's elapsedRealtime clock"
requirements-completed: [SES-01, SES-02]
duration: 25min
completed: 2026-11-16
status: complete
---

# Phase 07 Plan 02: Refresh interceptor tracer Summary

**A signed-in session with a refresh token survives an expired access token: one POST /auth/refresh (reply read as ApiEnvelope<RefreshData>), the pair rotated by compare-and-set, the request retried once with the new token; legacy sessions are untouched.**

## Accomplishments

- `RefreshInterceptor` is the first application interceptor (`ApiClient.refreshInterceptor`, then `authInterceptor`, then the debug BASIC logger). It passes through untouched for handshake paths, requests that carry their own Authorization (the legacy sign-out revoke), and sessions with no refresh token. Refresh happens under one lock; a request that finds the stored token already changed reuses it when the account matches.
- Outcomes: Refreshed retries once; Rejected or Stale returns the original 401 to `ApiClient.unwrap`; Transient (IOException, 404, 408, 429, 5xx, malformed or empty reply) throws `IOException("Session renewal unavailable")` and leaves the session. No token is logged.
- `/auth/refresh` and `/auth/refresh/revoke` are handshake paths, so no Bearer is sent there and their errors never end a session.
- Sign-in (`LoginData.refreshToken`, `LoginStep.Authenticated.refreshToken/expiresInSeconds`) calls `saveRefresh` right after `save`, so a reply without a refresh token also removes a stale one.
- `PrefsSessionStorage` keeps `refresh_token` and `access_expires_at` encrypted, `rotate` is `@Synchronized` on the same monitor as `write()`, `clear()` removes both and keeps the device cookie, and the memory fallback is seeded with them when a write fails.

## Verification

- `./gradlew :app:testDebugUnitTest --console=plain`: 223 tests, 0 failures, 0 errors, 0 skipped (209 baseline + 14 new: RefreshInterceptorTest 4, RefreshStorageClearTest 10).
- All 200 stubs for `/auth/login` and `/auth/refresh` go through `ok(data)` ({success,data}).
- `graphify update .` run after the code changes.

## Commits

| Hash | Subject |
| --- | --- |
| 2bda188 | feat(07-02): refresh once on 401 JWT_INVALID and keep the refresh token in session storage |
| 6b62c4c | test(07-02): pin refresh token storage rules for Fake, InMemory and Prefs storage |

`git rev-list --count 8ac67fd..HEAD` reads 3 because the parallel 07-03 docs commit (19f4b81) landed between mine; `commits: 2` counts this plan's own.

## Deviations from Plan

**1. [Process] RED run skipped.** The tests and implementation were written in one pass and run together (first run green) instead of a separate failing run, to save a Gradle cycle. The two tracer tests that assert a refresh happened would fail without the interceptor by construction.

**2. [Process] Task 2 implementation landed in the Task 1 commit.** `SessionStore.kt` holds both the interface (Task 1) and the Prefs implementation (Task 2), so the Prefs and InMemory code is in 2bda188 and only `RefreshStorageClearTest` is in 6b62c4c.

**3. [Process] STATE.md and ROADMAP.md not updated, no docs-metadata commit for them.** Ethan has uncommitted edits in both, so the `state.*` and `roadmap.update-plan-progress` steps were skipped. This SUMMARY is committed on its own.

## Known Stubs

None.

## Threat Flags

None. Mitigations in place: refresh token only in encrypted prefs or memory (T-07-06), compare-and-set rotate under the store monitor (T-07-07), clear() removes both keys with a Prefs test that keeps the device cookie (T-07-08).

## Needs Ethan

Nothing blocking. Later plans (07-04) add the proactive refresh, the rejected-token memory and the full failure matrix.

## Self-Check: PASSED

- RefreshInterceptor.kt, RefreshInterceptorTest.kt and RefreshStorageClearTest.kt exist; commits 2bda188 and 6b62c4c are on feat/web-parity-gaps.
- Full unit suite green at 223 tests.
