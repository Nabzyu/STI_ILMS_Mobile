---
phase: 07-mobile-session-refresh-token
plan: 03
subsystem: auth
tags: [refresh-token, reuse-detection, postgres, pglite, server]
requires: ["07-01"]
provides:
  - "REFRESH_REUSE_GRACE_MS and MOBILE_TRUST_MAX_MS in login-device-policy.ts"
  - "Full refresh(): reuse revokes the family, fixed 30-day deadline, account and session checks"
  - "createMobileRefreshService(database, now, semesterEnded, graceMs)"
affects: [07-05, 07-07, 07-09, 07-10]
actuals:
  tokens: 9000
  tasks: 3
  commits: 1
plan_head_before: c8ea36d8232e38cb3c6ed347818bd08e936506ba
plan_head_after: afcf1e5
key-files:
  modified:
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/mobile-refresh.service.ts"
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/login-device-policy.ts"
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/mobile-refresh.service.test.ts"
key-decisions:
  - "Session policy checkpoint: option-b"
requirements-completed: [SRV-01]
completed: 2026-11-16
status: complete
---

# Phase 07 Plan 03: Refresh reuse, expiry and account rules Summary

**A refresh token works once, for at most 30 days from sign-in, kills its family when replayed (10 s grace for a lost reply), and stops the moment the account's access changes.**

## Session policy (Ethan, 2026-11-16, option-b)

- Reuse grace ms: 10000
- Trusted-device cap: none

Both are named constants in `apps/api/src/modules/auth/login-device-policy.ts` (`REFRESH_REUSE_GRACE_MS = 10_000`, `MOBILE_TRUST_MAX_MS = null`). Plan 07-09 applies the cap (none) when it reads `MOBILE_TRUST_MAX_MS`.

## Accomplishments

- Reuse: a rotated token presented again answers 401 `REFRESH_TOKEN_REUSED` and sets `library_login_sessions.revoked_at` for the session. The rejection is returned from the transaction (not thrown), so the revoke commits; the newest token of the family then answers `REFRESH_TOKEN_INVALID`.
- Grace: the immediate predecessor, inside 10 s of its `rotated_at`, with an unused successor, gets a fresh pair; the lost successor is marked rotated with no successor of its own, so presenting it later is reuse. A second retry of the same predecessor, a retry after the window, or a retry after the successor was used is reuse. Grace 0 disables it.
- Fixed deadline: expiry compared in JS against the injected `now()`; every rotation copies `expires_at` (tested over rotations at +1 and +29 days; at +30 days -1 s still rotates with `expiresIn` 1; at +30 days +1 s answers `REFRESH_TOKEN_EXPIRED`).
- Account checks under one `FOR UPDATE OF a` lock: account status, linked users status, `auth_version` vs the token row, Student semester end (`ACCOUNT_ACCESS_REVOKED`); revoked or non-mobile session row answers `REFRESH_TOKEN_INVALID`.
- Malformed input (`short`, undefined, 43 chars with `.`) answers `REFRESH_TOKEN_INVALID` with zero pool calls (counting-pool test).

## Verification

- `node --test src/modules/auth/mobile-refresh.service.test.ts`: 10 pass, 0 fail (tests written first and seen failing before the service change).
- `npm test` in apps/api: 478 pass, 0 fail. `npx tsc -p tsconfig.json --noEmit`: clean.
- Clone C:/Users/Ethan/Documents/github/StiOrmocLibrary still on feat/stocktake-sessions, untouched.

## Commits

| Repo | Hash | Subject |
| --- | --- | --- |
| StiOrmocLibrary-refresh (feat/mobile-refresh-token) | afcf1e5 | feat(auth): refresh reuse detection, fixed 30-day deadline and account checks |

## Deviations from Plan

**1. [Rule 1 - Correctness] `auth_version` compared, not `security_epoch`.** The plan text says "security_epoch under option-b", but 07-01 recorded the design checkpoint as option-a (no per-sign-in `auth_version` bump for Student/Faculty), so `accounts.auth_version` is the right column and no `security_epoch` exists.

**2. Grace marks the successor rotated only after the access checks pass.** Doing it earlier would have killed the lost successor on a request that then failed on expiry or account state.

**3. `semesterEnded` defaults to `semesterAccessEnded` and is the third trailing argument; `graceMs` the fourth** (07-01 deviation 1 resolved). `semesterAccessEnded` returns false before any query unless enrollment is enabled, so existing tests are unaffected.

## Known Stubs

None.

## Threat Flags

None. T-07-09 to T-07-12 mitigated: revoke commits on reuse, locked account re-check before any token, grace bounded and disableable, no query on bad input.

## Needs Ethan

- Server commit is local only: nothing pushed, no PR, migration 039 not applied.
- `.planning/STATE.md` and `ROADMAP.md` carry Ethan's uncommitted edits, so progress was not recorded there.

## Self-Check: PASSED

- afcf1e5 is on feat/mobile-refresh-token (1 commit over c8ea36d); the three plan files exist; tests and tsc pass.
