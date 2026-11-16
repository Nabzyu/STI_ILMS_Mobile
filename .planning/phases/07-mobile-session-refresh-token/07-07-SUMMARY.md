---
phase: 07-mobile-session-refresh-token
plan: 07
subsystem: auth
tags: [refresh-token, session, postgres, pglite, server]
requires: ["07-05"]
provides:
  - "complete() client option; completeMobileSignIn issues the refresh family and device cookie (SES-01 server side)"
  - "Student/Faculty sign-ins keep auth_version and revoke per client (D-14, option-a), flag-gated"
  - "Second phone replaces the first (D-15) and clears its trusted_since (D-16)"
  - "Guard skips the 10-minute idle check for mobile rows (D-02); resumeDevice blocks mobile rows (T-07-25)"
affects: [07-08, 07-09, 07-10]
actuals:
  tokens: 14000
  tasks: 2
  commits: 1
plan_head_before: 618c9a12e9ce2d6ba8882d4fc9388ac2a6484134
plan_head_after: 287f734e57ddb7d5d6de2cd234a7a3b26493fd14
key-files:
  created:
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/session-coexistence.test.ts"
  modified:
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/login-security.service.ts"
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/jwt-auth.middleware.ts"
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/auth-pglite.test.helper.ts"
key-decisions:
  - "Option-a for D-14 (Ethan, 07-01): no security_epoch; the four option-b files are untouched"
  - "A web logout through /api/auth/logout still bumps auth_version (see A3 list, item 6); reported, not changed"
requirements-completed: []
completed: 2026-11-16
status: complete
---

# Phase 07 Plan 07: Session coexistence Summary

**With MOBILE_REFRESH_ENABLED on, a Student/Faculty phone sign-in gets a 30-day refresh family, a web sign-in no longer ends it, a second phone replaces the first and takes its trust, and the guard has no idle end for phones. Flag off runs the origin/main statements.**

`requirements-completed` is left empty on purpose: SES-07, SES-05 and SRV-01 each have parts in later plans (07-09 password-only path, 07-10 PR), and the A3 gap below needs John's call first.

## What changed (server repo, branch feat/mobile-refresh-token)

- `login-security.service.ts`: `DeviceOptions.client/trustedSince`; new `startSession()` (the old bump + revoke statements moved there unchanged for the non-coexist path; the coexist path keeps auth_version, deletes legacy cookie rows only for web, and revokes only the same client's rows); new `completeMobileSignIn()`; `complete()` skips the device-switch lookup for client 'mobile' and adds `AND client='web'` to it when coexisting; `verify()` passes `client: 'mobile'` only when the flag is on and the body says so (verify only ever runs for Student/Faculty); `resumeDevice()` throws DEVICE_EXPIRED for mobile rows.
- `jwt-auth.middleware.ts`: idle predicate is `(client='mobile' OR DEVICE_IDLE_SQL)` only when the flag is on.
- `auth-pglite.test.helper.ts`: `createAuthTestDatabase({ mobileMigration })` and an `auth_sessions` stand-in table.
- `session-coexistence.test.ts` (7 tests).
- One deadline: `completeMobileSignIn` computes `deadline = new Date(now() + MOBILE_REFRESH_MS)` once; it is `remembered_until`, the family's first `expires_at` and `refreshExpiresAt` (asserted equal in the tracer test).
- D-16: `UPDATE ... SET trusted_since=NULL WHERE account_id=? AND client='mobile' AND trusted_since IS NOT NULL` runs before the new row is inserted, in the sign-in transaction; it also catches rows already signed out. `options.trustedSince` is there for 07-09's password-only path (defaults to now).
- Flag-off: the web INSERT statements are untouched; `startSession()` non-coexist branch is the old code verbatim; no SQL names `client` unless the flag is on. The dark-deploy test runs a web sign-in, the guard and `revokeDevice` on a database built without migration 039.
- Function sizes: `complete()` 45 lines (78-122), `completeMobileSignIn()` 8 lines (69-76), `startSession()` 14 lines.

## Verification

- Test first: 7 tests written, run, 5 failed for the right reasons (no mobile branch, switch gate), then green after the change.
- `node --test src/modules/auth/session-coexistence.test.ts`: 7 pass, 0 fail.
- `npm test` in apps/api: 497 pass, 0 fail. `npx tsc -p tsconfig.json --noEmit`: clean.
- Clone C:/Users/Ethan/Documents/github/StiOrmocLibrary still on feat/stocktake-sessions (never touched).

## Option-b files

`password-recovery.service.ts`, `enrollment.service.ts`, `users.repository.ts`, `account-consolidation.service.ts` are untouched. They still bump auth_version at password reset, semester-end deactivation, admin status change and role consolidation (D-07, D-13); their existing tests already pin the bump (`password-recovery.service.test.ts`, `account-consolidation.service.test.ts` asserts versions 2 and 3, `users.repository.test.ts` asserts `auth_version=auth_version+1`). Semester-end also revokes every session row (`enrollment.service.ts`), so phones go too.

## A3: consumers of the sign-in bump (for John)

Checked every `auth_version` / `authVersion` use under apps/api (src and scripts):

1. Guard (`jwt-auth.middleware.ts`): compares the token's version to the account. Safe: the session row (revoked per client) now does the per-client ending.
2. `library_login_sessions.auth_version` (guard, `/auth/activity`, `lockBrowser`): rows store the unbumped version; fine.
3. OTP challenges (`login_otp_challenges.auth_version`, LOGIN_CHANGED in `login()`/`complete()`): a sign-in on another device no longer invalidates a pending code. Behaviour change for Student/Faculty with the flag on; `login()` still consumes the account's earlier open challenges.
4. Device-switch tokens (`login_device_switches.auth_version`, `switchDevice`): a pending switch token now survives another sign-in until its 2-minute expiry. `complete()` still refuses it when the live web session is not the one it was issued for; if that web session had since signed out, the switch completes (the holder already passed password and code).
5. Legacy cookie sessions (`auth.middleware.js` compares `users.auth_version`, `auth_sessions`): `/api/auth/login` is retired (409). Web sign-ins still delete the user's cookie rows; phone sign-ins do not.
6. **Web logout via `/api/auth/logout` with a bearer token (`authController.js` -> `auth-session.repository.ts revokeCurrentVersion`) bumps `accounts.auth_version`.** In device mode (`LOGIN_DEVICES_ENABLED=true`) the web logs out through `/device/logout`, which revokes only its own row, so no problem. With devices off, a Student/Faculty web logout still kills the phone's refresh family (ACCOUNT_ACCESS_REVOKED). Not fixed: `auth-session.repository.ts` is outside this plan's files. Needs a decision: either require LOGIN_DEVICES_ENABLED alongside this flag, or make `revokeCurrentVersion` revoke only the web row when the flag is on (small follow-up).
7. `jwt-auth.service.ts` non-`verifyOnly` login and `authController.login` bump too, but nothing reaches them (`loginSecurityService` always passes `verifyOnly=true`; `/api/auth/login` answers 409).
8. `enrollment-policy.ts restorationEvidence` (`closed_auth_version = auth_version`): after a restoration sign-in the account used to be bumped, now it is not. Safe: it only matters while the account is Deactivated, and a restored account is Active again.
9. Refresh service and 07-09 trust checks read auth_version: unchanged semantics, the number just moves less often.
10. Scripts: `scripts/verify-phase1-logout.js` (live DB, needs the flag off) relies on "a newer login kills the older token via the bump"; with the flag on that sign-in rule differs. Not run (needs a live database). Rerun with the flag off before the PR; the other `verify-*` scripts mint tokens directly and do not depend on the sign-in bump.

## Deviations from Plan

**1. [Rule 3] One commit instead of two.** The tracer and Task 2 share one test file and one service change; commit 287f734 holds both.
**2. [Rule 3] No `expiresIn` cap in the mobile reply.** The plan asked for "expiresIn capped by the time left to the deadline"; the deadline is always 30 days ahead at sign-in, so a cap can never bind. The reply carries the normal 900 s lifetime, and refresh does the real capping near the deadline.
**3. [Rule 3] `mobileRefreshService` singleton imported by `login-security.service.ts`.** It forms an import cycle with `mobile-refresh.service.ts` (which imports `signSessionToken`). It works because the singleton is only read inside `completeMobileSignIn` at call time, never at module load. Do not turn it into a default parameter value.
**4. Test clock.** `session-coexistence.test.ts` uses the real time (as the plan says); the fixed 2026-01-05 clock stays in the 07-01/07-03 tests.

## Known Stubs

None.

## Threat Flags

None new. T-07-25 (resume with a phone cookie), T-07-27 (flag-off path never names `client`, dark-deploy test), T-07-28 (`client:'mobile'` honoured only with the flag on and for Student/Faculty; staff test) and T-07-37 (D-16, row-state test) are covered by tests.

## Needs Ethan / John

- Server commit 287f734 is local only: nothing pushed, no PR, migration 039 not applied.
- Decide the A3 item 6 gap (web logout with devices off).
- `/auth/activity` still uses the 10-minute idle predicate for any row, including mobile: a legacy-style ping from the phone after more than 10 idle minutes answers 401 "session expired". The new app should not ping (07-11 deletes the tracker); until then, tell the app side not to treat that 401 as the end of a refresh-backed session.
- STATE.md and ROADMAP.md not touched (Ethan's uncommitted edits).

## Self-Check: PASSED

- Commit 287f734 is on feat/mobile-refresh-token (1 commit over 618c9a1); 4 files exist; 7 new tests and the full suite (497) pass; tsc clean; clone still on feat/stocktake-sessions.

## Follow-up: web logout (A3 item 6)

2026-11-16, decided by Ethan. With `MOBILE_REFRESH_ENABLED` on, a Student/Faculty web logout through `/api/auth/logout` (bearer token) now ends only that session's `library_login_sessions` row and does not bump `auth_version`, so the same account's phone refresh family survives (D-14). Staff and flag-off logouts are unchanged (still `revokeCurrentVersion`). New `revokeSession` on `auth-session.repository.ts`; the branch is in `authController.js`.

- Server commit: `fe61ca1` on feat/mobile-refresh-token (local only, not pushed).
- Tests: three new cases in `session-coexistence.test.ts` (flag on: phone survives a web logout and web session ends; staff logout still bumps; flag off still bumps). The first failed before the change (version 4, expected 3). `npm test` in apps/api 513 pass, `tsc --noEmit` clean.
- Other bump sites with the flag on: only legacy sign-in paths (`jwt-auth.service.ts` non-verifyOnly login, `authController.login`), unreachable as in item 7, plus the security events (password reset, status change, consolidation, semester end), which stay by design. No other logout path bumps.
