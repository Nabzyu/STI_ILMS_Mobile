---
phase: 07-mobile-session-refresh-token
plan: 09
subsystem: auth
tags: [trusted-device, otp, rate-limit, pglite, server]
requires: ["07-07"]
provides:
  - "trustedPhone() and its call in login(): a known phone signs in with the password only (D-11)"
  - "trusted-device.test.ts: D-11, D-12, D-13, D-16, cap and SRV-03 proofs"
affects: [07-10, 07-11]
actuals:
  tokens: 9000
  tasks: 2
  commits: 1
plan_head_before: 287f734e57ddb7d5d6de2cd234a7a3b26493fd14
plan_head_after: 7721006911776020786f2ee87aba82528dbf65c4
key-files:
  created:
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/trusted-device.test.ts"
  modified:
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/login-security.service.ts"
key-decisions:
  - "No trusted-device cap (Ethan): MOBILE_TRUST_MAX_MS stays null; trustedPhone honours a number if John sets one"
  - "Option-a: the lookup compares accounts.auth_version (no security_epoch)"
requirements-completed: [SES-06, SRV-03]
completed: 2026-11-16
status: complete
---

# Phase 07 Plan 09: Trusted phone, password only Summary

**With MOBILE_REFRESH_ENABLED on, the account's most recent phone signs in with the password only (no code email, no OTP row); a new phone, reinstall, password reset, replaced phone, web cookie or another account's cookie still gets the code, and 8 wrong passwords lock the account on both paths.**

## What changed (server repo, branch feat/mobile-refresh-token, commit 7721006)

- `login-security.service.ts`: exported `trustedPhone(c, verified, browserToken, timestamp, maxMs = MOBILE_TRUST_MAX_MS)` and one guarded call in `login()`, after the password check, the attempt-counter reset, the institutional-email check, the enrollment lock, the auth_version re-check and the semester-end check. The call needs: flag on, `body.client === 'mobile'`, a cookie, semester not ended. It returns `complete(c, verified, null, { browserToken, client: 'mobile', trustedSince })` in the same transaction, so the new row carries the original `trusted_since` (trust never renews itself).
- The lookup: `client='mobile'`, same account, `auth_version` equal to the account's current one, cookie hash equal, `trusted_since IS NOT NULL`, account and linked user `Active`. It does not look at `revoked_at` or `remembered_until`, so the most recent phone still matches after sign-out and after its 30 days (D-16). The optional cap clause (`trusted_since > now - cap`) is added only when the constant is a number.
- `trusted-device.test.ts`: 13 tests (PGlite, synthetic identities, flag on).
- D-16 needed no change in completeMobileSignIn: the 07-07 trust clear already makes the replaced phone fail the lookup.

## Verification

- Test first: the file failed to import (`trustedPhone` missing), then 13/13 green.
- `node --test src/modules/auth/trusted-device.test.ts`: 13 pass, 0 fail (plan asked for 9+; includes the D-16 test and the SRV-03 tests with `LOGIN_PAUSED` and `login_attempt_windows`).
- `npm test` in apps/api: 510 pass, 0 fail. `npx tsc -p tsconfig.json --noEmit`: clean.
- Clone C:/Users/Ethan/Documents/github/StiOrmocLibrary still on feat/stocktake-sessions (never touched).

## Deviations from Plan

**1. [Rule 3] The cap is tested through `trustedPhone` directly.** Ethan chose no cap, so `MOBILE_TRUST_MAX_MS` is `null` and a constant cannot be changed from a test. `trustedPhone` is exported with `maxMs` as a parameter, and the cap test passes a number to it (cap 30 days: a row 1 day old matches, 31 days old does not; null matches at 400 days). Login-level cap behaviour is therefore not tested end to end.
**2. [Rule 3] Active-account check lives in the lookup query**, not in the call condition: the linked-user status needs a join, and an inactive account falls through to today's flow (code sent, `LOGIN_CHANGED` at verify), which the test pins.
**3. One commit** for both tasks (shared file pair), as in 07-07.
**4. Option-a, not option-b.** The plan text says `security_epoch`; the settled design compares `accounts.auth_version`.

## Known Stubs

None.

## Threat Flags

None new. T-07-31 (right password, shared 8-try lock, hash match at current version), T-07-32 (reset bumps auth_version) and T-07-38 (replaced phone gets the code, also after the new phone signs out) are covered by tests.

## Needs Ethan / John

- Server commit 7721006 is local only: nothing pushed, no PR, migration 039 not applied.
- Trusted sign-in returns a new device cookie and ends the phone's previous session row (the same phone's older family). The app must store the new `deviceCookie.token` from every sign-in reply; if a reply is lost, the old cookie no longer matches and the next sign-in asks for the code.
- With no cap, a phone stays trusted until a password reset, a newer phone, or a reinstall. John can set `MOBILE_TRUST_MAX_MS` in `login-device-policy.ts` (days * 24 * 60 * 60_000); the cap counts from the last emailed-code sign-in.
- Still open from 07-07: A3 item 6 (web logout with devices off bumps auth_version and kills the phone).
- STATE.md and ROADMAP.md not touched.

## Self-Check: PASSED

- Commit 7721006 is on feat/mobile-refresh-token (1 commit over 287f734); both files exist; tests, full suite and tsc pass; clone branch unchanged.
