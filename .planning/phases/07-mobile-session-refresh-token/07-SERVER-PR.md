# Draft PR for JohnBazty/StiOrmocLibrary

Branch: `feat/mobile-refresh-token` (base `main`). Open as a **draft**. Ethan pushes and opens it (plan 07-10, Task 3). Copy only the part below "Title" into `gh pr create`: the title goes in `--title`, everything from "## What and why" to the end goes in `--body-file`.

## Title

feat(auth): mobile refresh token for the STI ILMS app (draft for review)

## Body

## What and why

The STI ILMS Android app signs students and faculty out all the time. Its access token lasts 15 minutes and the app has no way to renew it without the password and an emailed code. This PR lets the phone stay signed in for 30 days, in plain words:

- **Sign-in** from the phone (`client: "mobile"`) returns the normal 15 minute access token plus a refresh token. The 30 days run from sign-in and never slide (D-04).
- **Refresh** (`POST /api/v1/auth/refresh`) trades a refresh token for a new access token and a new refresh token. The old refresh token stops working (D-05). Only a hash of each token is stored.
- **Reuse** of an already-used refresh token revokes the whole sign-in (D-06). A lost reply can be retried with the old token for 10 seconds.
- **Account changes end it** (D-07): a password reset, deactivation, admin status change, role consolidation or semester end stops every refresh token for that account.
- **Sign-out** (`POST /api/v1/auth/refresh/revoke`) revokes the session from the refresh token alone, so it works after the access token expired. It always answers the same 200.
- **No 10 minute idle end for phone sessions** (D-02). Web sessions keep it.
- **Emailed code only on a new phone** (D-11). The account's most recent phone signs in with the password alone. A reinstall, a password reset, a web sign-in cookie or another account's cookie still gets the code.
- **A second phone replaces the first** after the emailed code (D-15). The replaced phone also loses its device trust (D-16): it needs the emailed code again even after the new phone signs out. Reason: a lost or sold old phone plus a known password must not take over the account silently.
- **Phone and web sessions coexist** (D-14). A web sign-in no longer ends the phone session.

## Safe deploy order

Everything new is behind `MOBILE_REFRESH_ENABLED`. With the flag unset the server behaves like `main`: same SQL statements, same sign-in limiters, `POST /api/v1/auth/refresh` answers 404 `REFRESH_DISABLED`, and `/api/health` does not require the new columns.

1. Apply `database/supabase/039_mobile_refresh_tokens.sql` (additive, safe to run twice, RLS on, no grants for `anon` or `authenticated`).
2. Deploy the code with the flag off.
3. Turn `MOBILE_REFRESH_ENABLED=true` on.

With the flag on, `/api/health` requires `library_login_sessions.client`, `library_login_sessions.trusted_since` and the `mobile_refresh_tokens` table. The S4 sign-in limits (below) also switch on with the flag; with it off, sign-in keeps `main`'s limiters unchanged.

**No migration applied, nothing deployed, nothing merged.** The migration number 039 is tentative: 038 and 040 to 045 are taken on other branches. I added a Change log row to `.cursor/agent-protocol.md` reserving 039; the applied and next numbers there are unchanged.

**Live database check (read-only, 2026-11-16).** Production's migration history holds a `037_mobile_sessions` (applied 2026-11-12) that is on no branch of this repo. It added `library_login_sessions.client` (text NOT NULL DEFAULT 'web', CHECK web/mobile, exactly as 039 defines it), plus `refresh_token_hash`, `previous_refresh_token_hash`, `refresh_expires_at` and two partial indexes. No code uses those three columns and every live row has them NULL (all sessions are `client='web'`). Effect on this PR: 039 runs cleanly on top of it (its `ADD COLUMN IF NOT EXISTS client` is skipped, `trusted_since` and `mobile_refresh_tokens` are added). The three unused columns can stay or be dropped in a later migration; this PR does not read them. Every table the new code uses (`accounts`, `auth_sessions`, `library_login_sessions`, `login_attempt_windows`, `login_device_switches`, `login_otp_challenges`, `users`) exists live, and `mobile_refresh_tokens` does not yet. Device cookies are in use on 95 live session rows, so the device sign-in flow is already on in production.

## D-14: how phone and web coexist (approved by Ethan, 2026-11-16)

Chosen (option a): a Student or Faculty sign-in no longer bumps `accounts.auth_version`. A web sign-in revokes only `client='web'` session rows and a phone sign-in only `client='mobile'` rows. Password reset, deactivation, admin status change, role consolidation and semester end still bump `auth_version` (and semester end still revokes every session row). Staff keep today's bump. A Student or Faculty web logout through `/api/auth/logout` with the flag on ends only that session's row and does not bump (commit `fe61ca1`), so it cannot kill the same account's phone.

Alternative (option b, not built): keep bumping `auth_version` on every sign-in and add a `security_epoch` column on `accounts` that only security events bump, so refresh tokens compare against the epoch. It leaves the sign-in code alone but adds a second version column and touches four more files (`password-recovery.service.ts`, `enrollment.service.ts`, `users.repository.ts`, `account-consolidation.service.ts`). Say so if you prefer it.

## Values you can tune

| Value | Now | Where |
| --- | --- | --- |
| `MOBILE_REFRESH_MS` (refresh family and session deadline) | 30 days, fixed from sign-in | `login-device-policy.ts` |
| `REFRESH_REUSE_GRACE_MS` (retry a lost reply with the old token) | 10 000 ms (0 = strict reuse) | `login-device-policy.ts` |
| `MOBILE_TRUST_MAX_MS` (how long a phone skips the emailed code) | `null`: no cap, until a password reset, a newer phone or a reinstall. Set days * 24 * 60 * 60_000 to cap it | `login-device-policy.ts` |
| Refresh limits per IP per 10 minutes | 20 failures, 600 total | `jwt-auth.routes.ts` |
| `REVOKED_FAMILY_KEEP_MS` (how long a signed-out phone's token rows stay before the purge) | 7 days | `mobile-refresh-purge.service.ts` |
| Sign-in limits per IP per 10 minutes (flag on) | 60 failures + 300 total; code verify and resend 30 failures | `jwt-auth.routes.ts` |

Failure-only means a success does not count toward the failure limit. The per-account lock (8 wrong passwords) is untouched and also applies to the password-only phone path.

## Tests

- S3, `api-v1-bearer-only.test.ts`: walks the route stack of `createApp()` and sends each of 112 Student and Faculty `/api/v1` routes with only `Authorization: Bearer`. No route may answer a guard code (`JWT_REQUIRED`, `JWT_INVALID`, `INVALID_CSRF_TOKEN`, `AUTHENTICATION_REQUIRED`, `DEVICE_ORIGIN`, `SESSION_UPGRADE_REQUIRED`, `ACCOUNT_ACCESS_REVOKED`, `SESSION_EXPIRED`) or the catch-all 404. A control request without the header must answer `JWT_REQUIRED`, and a source check fails if an `/api/v1` mount line adds `verifyCsrfToken` or `sameOrigin`. The route walk and role table are copied from the unmerged branch `chore/api-v1-guard-matrix` so this PR does not wait for it; swap to that file once it merges.
- S4, `refresh-limits.test.ts` (6): failure-only limits, both flag-off cases and a live flag flip.
- Refresh service on a real Postgres (PGlite): `mobile-refresh.service.test.ts`, `mobile-refresh.migration.test.ts`, `refresh-routes.test.ts`, `session-coexistence.test.ts`, `trusted-device.test.ts` (rotation, reuse, grace, fixed deadline, account checks, rerunnable locked migration, coexistence, replace-by-second-phone, D-11 to D-16, flag-off dark deploy on a database without migration 039).
- Row retention, `mobile-refresh-purge.service.test.ts` (6): expired and long-revoked families are deleted, every row of a live family (rotated ones included) is kept, batching resumes on the next run, reuse detection still works after a purge, flag-off no-op, missing-table no-op.
- Results on this branch: `npm test` 523 api tests and 312 web tests pass, `npm run typecheck` is clean.

## Row retention (built in this PR, `c8e5acc`)

New job `mobile-refresh-purge` on the existing job runner. It has no schedule of its own: it runs inside the `smartlib-jobs-all` call (every minute, own 90 s lease) and shows in the admin Scheduled jobs panel as "Phone sign-in token cleanup". With the flag off it does nothing; without migration 039 it reports `tableMissing`. It deletes `mobile_refresh_tokens` rows whose family deadline (`expires_at`) has passed, and rows whose session was revoked more than 7 days ago (`REVOKED_FAMILY_KEEP_MS`). It never deletes rotated rows of a live family, because reuse detection needs them. Deletes run in batches of 500, at most 10 batches per run. Times use the job clock, not SQL `NOW()`. Notes: there is no index on `expires_at`, so each run scans the table (cheap while small; add an index or run hourly if it grows large). After a purge, a dead family's token answers `REFRESH_TOKEN_INVALID` instead of `REFRESH_TOKEN_EXPIRED`; both are 401 and the app ends the session on either.

Commands, from the repo root:

```
npm test
npm run typecheck
cd apps/api && node --test src/core/api-v1-bearer-only.test.ts
```

## Questions for John

1. **Sign-in no longer bumps `auth_version` for Student and Faculty (option a).** Two behaviour changes with the flag on, found by checking every `auth_version` use under `apps/api` (the A3 list below). Are they acceptable? Our read (items 3 and 4 below, checked against `LoginPage.tsx` and `login-security.service.ts`): both are harmless. A pending emailed code now lives its full 10 minutes even if the account signs in elsewhere; an attacker still needs the password and the code (one challenge a minute, 3 tries, the 8-password lock), and the old bump only ever shortened the window by chance. A device-switch token now survives another sign-in for its 2 minutes; it is only issued to a caller who already passed password and code. If you want a belt anyway, the smallest guard is `UPDATE login_device_switches SET expires_at = NOW() WHERE account_id = $1` in `completeMobileSignIn`; we did not add it.
2. **Shared rate-limit store.** The new limits use `express-rate-limit`'s memory store, like every limiter on `main`, so counters are per serverless instance. Swap in the shared store when `fix/shared-rate-limit` merges. Also, limits are per IP: on the school's shared Wi-Fi 20 failed refreshes inside 10 minutes block refreshes for everyone on that IP for up to 10 minutes. The app treats that 429 as temporary and keeps the student signed in. Our suggestion: keep 20 failures (a healthy phone fails at most once per revoked token, then never resends it) but raise the 600 total ceiling. Each active phone refreshes about once per 15 minutes, so 600 per 10 minutes covers only about 900 phones behind one school NAT; 3000 leaves room for the whole campus.
3. **The copied guard-matrix helper** in `api-v1-bearer-only.test.ts` (see Tests).
4. **`feat/sign-in-hardening` (migration 036) is live:** `login_otp_challenges` and the other sign-in hardening tables exist in production (checked 2026-11-16). The S4 sign-in limits sit next to its limiters; `main`'s limiters stay when the flag is off.
5. **Migration number.** 039 has no file on any branch and nothing named 039 is applied live. Note the live `037_mobile_sessions` described in the deploy section.
6. **Trusted-device cap and reuse grace.** Ethan chose no cap and a 10 second grace; the values are named constants.

## A3: every consumer of the old sign-in `auth_version` bump

Checked under `apps/api` (src and scripts), for Student and Faculty with the flag on:

1. Guard (`jwt-auth.middleware.ts`): compares the token's version to the account. Safe: the session row, revoked per client, now ends the right sessions.
2. `library_login_sessions.auth_version` (guard, `/auth/activity`, `lockBrowser`): rows store the unbumped version. Fine.
3. **OTP challenges** (`login_otp_challenges.auth_version`, `LOGIN_CHANGED` in `login()` and `complete()`): a sign-in on another device no longer invalidates a pending emailed code. Behaviour change. `login()` still consumes the account's earlier open challenges.
4. **Device-switch tokens** (`login_device_switches.auth_version`, `switchDevice`): a pending switch token now survives another sign-in until its 2 minute expiry. `complete()` still refuses it when the live web session is not the one it was issued for; if that web session had signed out, the switch completes (the holder already passed password and code). Behaviour change.
5. Legacy cookie sessions (`auth.middleware.js`, `auth_sessions`): `/api/auth/login` is retired (409). Web sign-ins still delete the user's cookie rows; phone sign-ins do not.
6. Web logout through `/api/auth/logout` with a bearer token: bumped `auth_version`. Fixed for Student and Faculty with the flag on (`fe61ca1`); staff and flag-off logouts are unchanged. With `LOGIN_DEVICES_ENABLED=true` the web logs out through `/device/logout`, which already revokes only its own row.
7. `jwt-auth.service.ts` non-`verifyOnly` login and `authController.login` bump too, but nothing reaches them.
8. `enrollment-policy.ts` `restorationEvidence` (`closed_auth_version = auth_version`): matters only while the account is Deactivated, and a restored account is Active again.
9. Refresh service and the trusted-phone lookup read `auth_version`: same meaning, the number just moves less often.
10. `scripts/verify-phase1-logout.js` (live database) relies on "a newer login kills the older token via the bump". **Needs a rerun against a live database with the flag off before merge**; I did not run it.

## Known limits (not blockers)

- `/auth/activity` still applies the 10 minute idle check to any session row, phone rows included. The current app version pings it only for old-style sessions without a refresh token; the app change that removes the pings (plan 07-11) lands after this deploys.
- Import cycle: `login-security.service.ts` imports the `mobileRefreshService` singleton from `mobile-refresh.service.ts`, which imports `signSessionToken` back. It works because the singleton is only read inside `completeMobileSignIn` at call time, never at module load. Do not turn it into a default parameter value.
- A trusted phone's sign-in returns a new device cookie and ends that phone's previous session row. If the reply is lost, the old cookie no longer matches and the next sign-in asks for the emailed code.
- Revoke is by refresh token alone: anyone holding any token of a family (even an already-rotated one) can end that session. They already hold the credential.

## Follow-ups (accepted, not in this PR)

- Swap the memory rate-limit store for the shared one (`fix/shared-rate-limit`).
- Replace the copied route walk in `api-v1-bearer-only.test.ts` with the one from `chore/api-v1-guard-matrix` once it merges.

No migration applied. Nothing deployed. Nothing merged. `MOBILE_REFRESH_ENABLED` stays off until you approve.

🤖 Generated with [Claude Code](https://claude.com/claude-code)
