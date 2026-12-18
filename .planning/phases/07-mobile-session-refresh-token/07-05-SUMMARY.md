---
phase: 07-mobile-session-refresh-token
plan: 05
subsystem: auth
tags: [refresh-token, revoke, rate-limit, migration, readiness, server]
requires: ["07-03"]
provides:
  - "mobileRefreshService.revoke(token) and POST /api/v1/auth/refresh/revoke (always 200 signedOut:true, no Bearer)"
  - "refreshLimiters(), loginLimiters(), otpLimiters(), byFlag(on, off) in jwt-auth.routes.ts; code REFRESH_RATE_LIMITED"
  - "Readiness entries for library_login_sessions.client/trusted_since and mobile_refresh_tokens, gated by mobileRefreshEnabled()"
  - "mobile-refresh.migration.test.ts: 039 reruns safely, RLS on, no anon/authenticated privilege"
affects: [07-07, 07-09, 07-10]
actuals:
  tokens: 11000
  tasks: 3
  commits: 3
plan_head_before: afcf1e5fd27834ea7b6b0bc3e7cc570bd927e090
plan_head_after: 618c9a1
key-files:
  created:
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/refresh-routes.test.ts"
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/mobile-refresh.migration.test.ts"
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/refresh-limits.test.ts"
  modified:
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/mobile-refresh.service.ts"
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/jwt-auth.routes.ts"
    - "StiOrmocLibrary-refresh/apps/api/src/core/schema-readiness.ts"
    - "StiOrmocLibrary-refresh/apps/api/src/core/schema-readiness.test.ts"
key-decisions:
  - "Refresh and refresh/revoke each get their own refreshLimiters() instance (separate counters); the flag-off sign-in limiters are origin/main's options copied verbatim"
requirements-completed: [SRV-01, SRV-03, SES-04]
completed: 2026-11-16
status: complete
---

# Phase 07 Plan 05: Revoke, migration safety, readiness and S4 limits Summary

**A phone can sign out with only its refresh token (works after the access token expired), the migration is proven rerunnable and locked, health stays 200 when code deploys before the migration, and refresh and shared-IP sign-in are limited by failures per IP, with sign-in limits switched on only by MOBILE_REFRESH_ENABLED.**

## Accomplishments

- Revoke: `revoke(token)` returns false without a query for a malformed token; otherwise one parameterized UPDATE sets `revoked_at` on the token's session, whichever token of the family is sent. `createRevokeHandler` always answers 200 `{ signedOut: true }` (database errors still go to `next`), ignores any Authorization header, and is not behind the flag.
- Migration test: grant SELECT/INSERT/UPDATE/DELETE to anon and authenticated, apply 039 again, no error, `relrowsecurity` true, no privilege left; `client` defaults to `web`, `'tablet'` is rejected. It passed on first run because 039 (07-01) was already written safe; no migration change.
- Readiness: `client`, `trusted_since` and a `mobile_refresh_tokens` entry are required only when `MOBILE_REFRESH_ENABLED=true`, same style as `loginDevicesEnabled()`.
- Limits (per IP per 10 minutes, memory store, default key generator): refresh 20 failures + 600 ceiling (429 `REFRESH_RATE_LIMITED`); flag on: login 60 failures + 300 ceiling, verify/resend 30 failures (429 `TOO_MANY_LOGIN_ATTEMPTS`); flag unset: origin/main's 60 and 30 limiters unchanged (successes count, one shared counter for verify and resend, default 429 reply). The flag is read per request through `byFlag`. Per-account lock untouched. Numbers sit in one comment line in `jwt-auth.routes.ts`.

## Verification

- `refresh-routes.test.ts`: 4 pass. `mobile-refresh.migration.test.ts` + `schema-readiness.test.ts`: 4 pass. `refresh-limits.test.ts`: 6 pass (includes both flag-unset cases and a live flag flip). Tests were written first; the revoke, readiness and limits tests were seen failing before the code.
- `npm test` in apps/api: 490 pass, 0 fail. `npx tsc -p tsconfig.json --noEmit`: clean.
- Acceptance greps: `skipSuccessfulRequests: true` x3; `byFlag(` count on origin/main is 0. Clone C:/Users/Ethan/Documents/github/StiOrmocLibrary still on feat/stocktake-sessions, untouched.

## Commits

| Repo | Hash | Subject |
| --- | --- | --- |
| StiOrmocLibrary-refresh (feat/mobile-refresh-token) | 09e4e1d | feat(auth): sign out a phone session by refresh token at POST /api/v1/auth/refresh/revoke |
| StiOrmocLibrary-refresh (feat/mobile-refresh-token) | c5ad72c | test(auth): prove migration 039 is rerunnable and locked, gate its health readiness on the flag |
| StiOrmocLibrary-refresh (feat/mobile-refresh-token) | 618c9a1 | feat(auth): failure-only per-IP limits on refresh and sign-in, sign-in limits behind the flag |

## Deviations from Plan

- The Express test-app builder was not moved out of `mobile-refresh.service.test.ts`; `refresh-routes.test.ts` builds its own 10-line app (the plan allowed either). Not worth touching a passing test file.
- Plan said "mount ...refreshLimiters() on /refresh and /refresh/revoke": each route got its own instance, so revoke traffic does not share the refresh failure counter.

## Known Stubs

None.

## Threat Flags

None. T-07-17 to T-07-21 mitigated as planned.

## Needs Ethan

- Server commits are local only: nothing pushed, no PR, migration 039 not applied.
- Limits use express-rate-limit's memory store (per serverless instance), like every limiter on origin/main; for John's PR description (07-10): swap in a shared store when fix/shared-rate-limit merges.
- Flag-on sign-in limits count only responses below 400, so a sign-in step that answers 200 (e.g. "code sent") does not count as a failure.
- STATE.md and ROADMAP.md carry Ethan's uncommitted edits, so progress was not recorded there.

## Self-Check: PASSED

- 09e4e1d, c5ad72c and 618c9a1 are on feat/mobile-refresh-token (3 commits over afcf1e5); all plan files exist; tests and tsc pass.
