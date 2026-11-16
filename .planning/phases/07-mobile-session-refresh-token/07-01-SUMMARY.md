---
phase: 07-mobile-session-refresh-token
plan: 01
subsystem: auth
tags: [refresh-token, postgres, pglite, express, supertest, server]
requires: []
provides:
  - "Server migration 039 (library_login_sessions.client/trusted_since, mobile_refresh_tokens) on feat/mobile-refresh-token"
  - "createMobileRefreshService issue()/refresh() and POST /api/v1/auth/refresh behind MOBILE_REFRESH_ENABLED"
  - "PGlite auth test helper (createAuthTestDatabase, seedMobileSession)"
affects: [07-02, 07-03, 07-05, 07-07, 07-09, 07-10]
actuals:
  tokens: 6500
  tasks: 3
  commits: 1
plan_head_before: b0dc64454d6ccf7253756c54cdbefb839753eb8b
plan_head_after: c8ea36d8232e38cb3c6ed347818bd08e936506ba
tech-stack:
  added: []
  patterns: ["Injected now() for every written/compared timestamp", "Service rejections returned as { error } from inside tx so a later revoke can commit"]
key-files:
  created:
    - "StiOrmocLibrary-refresh/database/supabase/039_mobile_refresh_tokens.sql"
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/mobile-refresh.service.ts"
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/mobile-refresh.service.test.ts"
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/auth-pglite.test.helper.ts"
    - "StiOrmocLibrary-refresh/docs/mobile-refresh-token.md"
  modified:
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/login-device-policy.ts"
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/jwt-auth.routes.ts"
key-decisions:
  - "Design checkpoint: option-a (D-14 by dropping the Student/Faculty sign-in auth_version bump)"
  - "Migration number: 039"
requirements-completed: []
duration: 30min
completed: 2026-11-16
status: complete
---

# Phase 07 Plan 01: Refresh endpoint tracer Summary

**One refresh token rotates end to end on a real Postgres (PGlite): POST /api/v1/auth/refresh returns a verifiable access token and a new 43-character refresh token while the 30-day family deadline stays fixed.**

`requirements-completed` is left empty on purpose: SRV-01 (the server contract) is only proven for the happy path here. Reuse, expiry and account checks land in 07-03.

## Checkpoint answers (folded in from 07-01-CHECKPOINTS.md)

- Design checkpoint: option-a (Student/Faculty sign-ins stop bumping auth_version; a web sign-in revokes only client='web' rows, a phone sign-in only client='mobile' rows; password reset, deactivation, admin status change and role consolidation keep bumping; staff keep today's bump). Answered by Ethan 2026-11-16.
- Migration number: 039 (no 039_ file on any local or remote branch of the StiOrmocLibrary clone; taken: 037 x2, 038, 040-045). Re-checked free by Ethan after creating the worktree.
- Server worktree: C:/Users/Ethan/Documents/github/StiOrmocLibrary-refresh on branch feat/mobile-refresh-token, HEAD at start b0dc644 (= origin/main), created by Ethan with packages installed (Task 2 verify passed). The clone C:/Users/Ethan/Documents/github/StiOrmocLibrary is still on feat/stocktake-sessions.

## Accomplishments

- Migration 039: `library_login_sessions.client` (web/mobile, default web) and `trusted_since`; table `mobile_refresh_tokens` with hashes only, index on session_id, RLS on, REVOKE ALL FROM PUBLIC, anon, authenticated. Hand-written, safe to run twice, not applied anywhere.
- `createMobileRefreshService(database, now)`: `issue(c, { accountId, authVersion, sessionId, expiresAt })` stores the caller's family deadline unchanged; `refresh(token)` locks the row, inserts the next row with the same expires_at, sets rotated_at and replaced_by, signs the access token with `signSessionToken` and `expiresIn = min(JWT lifetime, seconds to family deadline)`.
- `POST /api/v1/auth/refresh` via `createRefreshHandler(service)`, mounted on `jwtAuthRouter` before the global guard; Cache-Control no-store; 404 REFRESH_DISABLED while `MOBILE_REFRESH_ENABLED` is not `true`; 401 REFRESH_TOKEN_INVALID for a malformed or unknown token.
- `MOBILE_REFRESH_MS`, `mobileRefreshEnabled()` and hash kind `'refresh'` in login-device-policy.ts.
- PGlite helper that loads 029, 032 and 039 against minimal accounts/users/academic_terms stand-ins.
- Work doc docs/mobile-refresh-token.md (status inprogress) with the accepted purge follow-up line.

## Verification

- Test written first and seen failing (module not found), then green.
- `cd C:/Users/Ethan/Documents/github/StiOrmocLibrary-refresh/apps/api && node --test src/modules/auth/mobile-refresh.service.test.ts`: 2 pass, 0 fail. The clock is fixed at 2026-01-05, months before the real database clock, so any SQL NOW() use would fail the deadline and rotated_at assertions.
- `npm test` in apps/api: 470 pass, 0 fail. `npx tsc -p tsconfig.json --noEmit`: clean.
- Test asserts: 200; expiresIn between 1 and 900; new token 43 chars and different; refreshExpiresAt equals the deadline; both rows' expires_at equal the deadline; old row rotated_at = t0 and replaced_by = new hash; access token passes verifyAccessToken with accountId, role, authVersion and sessionId; no column holds a raw token; flag unset gives 404 REFRESH_DISABLED and zero rows.

## Commits

| Repo | Hash | Subject |
| --- | --- | --- |
| StiOrmocLibrary-refresh (feat/mobile-refresh-token) | c8ea36d | feat(auth): rotate mobile refresh tokens at POST /api/v1/auth/refresh |

## Deviations from Plan

**1. [Rule 3 - Blocking] `semesterEnded` parameter omitted from `createMobileRefreshService`.** The plan's signature has a third `semesterEnded` argument, but the tracer handles only the happy path and nothing reads it. Left out to avoid dead code; 07-03 appends it when it adds the account checks (trailing argument, so no caller changes).

**2. [Rule 3 - Blocking] PoolConnection cast in the test helper.** `tsc` rejected the PGlite connection object (missing `ping`), so the helper casts it to `PoolConnection`, like the existing job-runner helper does for `Pool`.

Not done, outside the plan's file list: the migration tracker table in `.cursor/agent-protocol.md` (Latest/Next number) was not updated, because other branches also claim numbers there. Flag for 07-10 or John.

## Known Stubs

None.

## Threat Flags

None beyond the plan's threat model. T-07-01 to T-07-05 mitigations in place for this slice: hash-only storage, 43-character token check before any query, parameterized SQL, claims read from account and session rows, no live migration, work only in the worktree.

## Needs Ethan

- Server commit is local only: nothing pushed, no PR, migration 039 not applied (all behind later checkpoints).
- STATE.md and ROADMAP.md carry Ethan's uncommitted edits, so this plan's progress was not committed there (see the report).

## Self-Check: PASSED

- Worktree commit c8ea36d is on feat/mobile-refresh-token (1 commit over b0dc644); clone still on feat/stocktake-sessions.
- All 7 plan files exist in the worktree; the 2 tests and the full API suite pass.
