---
phase: 10-push-notifications-fcm
plan: 08
subsystem: server
tags: [fcm, push, dark-deploy, schema-readiness, pglite, draft-pr, review]

requires:
  - phase: 10-push-notifications-fcm
    provides: 10-01..10-06 server branch feat/phone-push (migration 089, sender, routes, job, categories), 10-05 spike outcome "FID send - fid-ok"
provides:
  - /api/health requires the phone tables only while MOBILE_PUSH_ENABLED=true, so the code deploys before migration 089
  - phone-push.darkdeploy.test.ts (flag-off proof on a database without 089)
  - "Phone alerts" label in the admin Scheduled jobs panel
  - Tracker rows reserving 089 and the closed-out work doc docs/mobile-push.md
  - 10-SERVER-PR.md (draft PR title and body) and FOR-JOHN-phone-push.md (short note)
affects: [10-09, 10-10, 10-11]

actuals:
  tokens: 8100   # chars/4 over the realized diff: server 9316a43..8895fd1 (17740 chars) plus the two planning files (about 14700 chars)
  tasks: 2       # Task 3 (Ethan pushes and opens the draft PR) is still open
  commits: 1     # MEASURED in the app repo: git rev-list --count 32e1e03a7e56db88bbb4aeebab1e03d8c3e2b8a1..HEAD before this summary commit; 2 more commits are in the server worktree (see Task Commits)
plan_head_before: 32e1e03a7e56db88bbb4aeebab1e03d8c3e2b8a1
plan_head_after: fbc110f

tech-stack:
  added: []
  patterns:
    - "Flag-gated schema readiness: required tables join REQUIRED_COLUMNS only under mobilePushEnabled(), like loginDevicesEnabled()"
    - "Dark-deploy proof: a recording pool wrapper asserts no SQL text mentions phone_push while the flag is off"

key-files:
  created:
    - "WT apps/api/src/modules/notifications/phone-push.darkdeploy.test.ts"
    - .planning/phases/10-push-notifications-fcm/10-SERVER-PR.md
    - .planning/phases/10-push-notifications-fcm/FOR-JOHN-phone-push.md
  modified:
    - "WT apps/api/src/core/schema-readiness.ts and schema-readiness.test.ts"
    - "WT apps/api/src/modules/notifications/phone-push.test.helper.ts (migrate:false option)"
    - "WT apps/api/src/modules/notifications/fcm-sender.ts (comment only)"
    - "WT apps/web/src/features/dashboard/ScheduledJobsPanel.tsx"
    - "WT database/supabase/README.md, .cursor/agent-protocol.md, docs/mobile-push.md"

key-decisions:
  - "Migration number is 089, not the plan's 087 (087 and 088 are applied on origin/main); both planning files say 089_phone_push.sql"
  - "FCM_TARGET_FIELD stays 'fid' (10-05: FID send fid-ok); only its stale comment changed"
  - "ScheduledJobsPanel label added (inside this plan's file list), not left as a follow-up"
  - "Role scope, retention and semester end are questions for John, not code changes"

requirements-completed: [SRV-04, SRV-11, SRV-12]

status: complete
checkpoint: "Task 3 awaits Ethan: push feat/phone-push and open the draft PR"
completed: 2026-11-28
---

# Phase 10 Plan 08: Dark deploy proof, reviews and the draft PR package Summary

**With `MOBILE_PUSH_ENABLED` unset the server branch behaves like `main` on a database that has never seen migration 089 (routes 404 `PHONE_PUSH_DISABLED`, job `{configured:false}` with no SQL, `/api/health` green), and the draft PR body and the note for John are ready for Ethan to push.**

Status is **partial**: Tasks 1 and 2 are done and committed; Task 3 is a human action (Ethan pushes and opens the draft PR). Nothing was pushed, merged, deployed or applied.

FID send: fid-ok (10-05). `FCM_TARGET_FIELD` stays `'fid'`, recorded in the PR body and the note for John.

## Accomplishments

- **Tracer (Task 1, server `c99a499`).** Test first: `schema-readiness.test.ts` got two cases (red before the change: flag on did not report the phone tables). `schema-readiness.ts` now requires `phone_push_devices` (device_id, account_id, fcm_id, session_id, auth_version, active, registered_at) and `phone_push_deliveries` (delivery_id, device_id, notification_id, category, state, attempts, next_attempt_at) only inside `mobilePushEnabled()`. `phone-push.darkdeploy.test.ts` (3 tests) builds the base database without 089 (new `migrate: false` option on the test helper), sets the FCM env but not the flag, and proves GET, PUT and DELETE answer 404 `PHONE_PUSH_DISABLED`, the job returns `{sent:0,retired:0,failed:0,held:0,configured:false}`, and no recorded SQL mentions `phone_push`; the third test shows the same database does reach the phone tables once the flag is on. `ScheduledJobsPanel.tsx` labels the job "Phone alerts". The tracer feedback gate ran in interactive end-of-phase mode with an automated-only verify: re-run, 12 of 12 pass, expansion continued.
- **[BLOCKING] gate (Task 2).** `phone-push.test.ts` (includes "migration applies twice, both tables have row level security and anon and authenticated hold no privilege"): 12 of 12 pass. Phone push files: 85 of 85 pass (seven files). Full API suite `npm test`: 1317 tests, 1313 pass, 4 fail, and the 4 are exactly the known baseline files (`attendance-confirmation.service.test.ts`, `paper-pricing.pg.test.ts`, `printing-cash.integration.test.ts`, `printing-deferred.integration.test.ts`); none is in code this branch touches. Because the API script fails, root `npm test` stops before the web suite, so I ran `npm test -w @sti-library/web`: 894 tests, 893 pass, 1 fails (`MoveCopiesDialog.test.tsx`, "blocks a move into a full destination"); origin/main already fixes that exact assertion in 34dac1a, so it is a base-commit failure, not this branch. `npm run typecheck` exit 0 and `npm run build` exit 0. The gate is passed with those pre-existing failures named.
- **Trackers and work doc (server `8895fd1`).** `.cursor/agent-protocol.md` and `database/supabase/README.md` each got one Change log row reserving 089 (draft, not applied); applied and next numbers unchanged. `docs/mobile-push.md`: the stale item "10-08 Session-end paths drop the registration" is replaced by this plan's real scope and ticked, the spike result and the health-check behaviour are written down, final Change log row added; Status stays `inprogress`.
- **Packaging (app repo `fbc110f`).** `10-SERVER-PR.md` (title "feat(notifications): phone push for the STI ILMS app (draft for review)", body with every item the plan lists plus the open questions and the rebase note) and `FOR-JOHN-phone-push.md` (What it does, Decisions I need from you, Deploy steps in order, after-deploy checks). Gates: `grep -ci "@johnbazty"` prints 0 on both; no other `@` outside backticks; no FID, key or student data; the PR file contains "draft", "MOBILE_PUSH_ENABLED", "FCM_SERVICE_ACCOUNT_JSON", "089_phone_push.sql" and "No migration applied". Worktree `git status --porcelain` prints nothing.

## Reviews

**Honesty note:** this executor has no sub-agent tool, so plan-verifier, security-reviewer and database-reviewer were run by this agent inline, in that order, following each agent definition (the server `plan-verifier.md` steps for the first; the CLAUDE.md "combined security review" scope over `git diff origin/main...HEAD` for the second; concurrency, SKIP LOCKED, indexes and timestamp comparisons for the third). They are not independent reviews. John's review remains the real second look. A separate reviewer pass by Ethan or another session would be better if time allows.

### 1. plan-verifier: READY (Status stays `inprogress` for a draft PR)

| Tracking item | Status | Evidence |
| --- | --- | --- |
| 10-01 tracer, migration, rules, sender, PUT, job | PASS | `phone-push.test.ts` (migration twice, signed data-only request, flag-off) |
| 10-03 token cache, reply handling, retire on unregistered | PASS | `fcm-sender.test.ts`, `phone-push.test.ts:173-222` |
| 10-04 liveness sweep, one phone per account, rebind, GET and DELETE | PASS | `phone-push.lifecycle.test.ts`, `phone-push.routes.test.ts` |
| 10-06 six more categories, quiet hours, combining, caps | PASS | `phone-push.eligibility.test.ts`, `phone-push.rules.test.ts` |
| 10-08 dark deploy | PASS | `phone-push.darkdeploy.test.ts`, `schema-readiness.test.ts` |

- Test script glob `src/**/*.test.ts` covers every new test file. Migration `089_phone_push.sql` is the only migration and shows status `A`; no applied file edited. `package.json` and lockfile diffs are empty (T-10-SC). Tracker rows added without changing applied or next numbers.
- **Finding P1 (LOW, FIXED, `8895fd1`):** the last tracking item was unticked and described a different task. Reworded and ticked.
- **Finding P2 (LOW, FIXED, `8895fd1`):** the contract text said the spike "may switch" the target field; it now records the spike result. The matching comment in `fcm-sender.ts` was updated too.
- **Finding P3 (INFO, not changed):** root `README.MD` and `docs/schema-context.md` already disagree with the tracker on the latest migration number (they are stale on `main`); they are outside this branch and were not touched.

### 2. security-reviewer: no CRITICAL, HIGH or MEDIUM

| # | Severity | Finding | Disposition |
| --- | --- | --- | --- |
| S1 | PASS | Routes sit behind `requireJwtRoles`; identity (account, session, auth version) comes from the token, only `id` comes from the body and is shape-checked; all SQL parameterised, the only interpolated values are numeric constants | none needed |
| S2 | PASS | Transport is HTTPS to two allow-listed Google hosts, no redirects, 4 s timeout, 16 KB body cap, project id URL-encoded; errors are fixed strings (test proves no id, token, key or email in any thrown or returned value) | none needed |
| S3 | PASS | Key and project id only from env; `.env.example` holds blanks; the spike script prints only a status line; payload is a code and a count (D-19) | none needed |
| S4 | LOW | An id that moves accounts is rebound, so a signed-in user who knew another phone's installation id could take that phone's registration. Installation ids are random, never shown to other users and never returned by any route | not changed: no way to prove ownership without an FCM round trip; stated here for John |
| S5 | LOW | `/api/v1/notifications` is open to Student, Faculty, Librarian, Staff and Admin (same mount as web push), so a staff account could register a phone by calling the API; only rows matching D-01 and that user's own notices would push | not changed: server-side role gate is a product decision (question 5 in the PR and the note); the app only offers it to Students and Faculty |
| S6 | LOW | No route-specific rate limit on `PUT /push/phone` (each call is one short transaction, authenticated) | not changed: same as the neighbouring web push routes; the plan adds no limiter |
| S7 | INFO | Job claim sends after the claim transaction commits; a crash mid-send re-sends after the 2 minute bump (at-least-once, a duplicate push is possible and harmless) | accepted |

### 3. database-reviewer: no CRITICAL, HIGH or MEDIUM

| # | Severity | Finding | Disposition |
| --- | --- | --- | --- |
| D1 | PASS | 089 is additive and re-runnable (`IF NOT EXISTS`), RLS on, tables and sequences revoked from PUBLIC, anon, authenticated; CHECKs on category and state; `UNIQUE(device_id,notification_id)` makes enqueue idempotent; the partial unique index enforces one active phone per account | none needed |
| D2 | PASS | `CLAIM_SQL`: devices locked with `FOR UPDATE OF d SKIP LOCKED` (LIMIT 200), due rows with `FOR UPDATE OF p SKIP LOCKED`, and `next_attempt_at` bumped 2 minutes in the same short transaction before the sends, so overlapping runs cannot send the same row; every state update is guarded by `state='Pending'` | none needed |
| D3 | LOW | The SKIP LOCKED behaviour is argued from the SQL; PGlite has one connection and no local Postgres exists here, so no two-connection test ran | not changed: listed as question 7 in the PR so John checks it on a branch database |
| D4 | PASS | `notification_timestamp` and `delivered_at` are `TIMESTAMP`, `registered_at` and `next_attempt_at` are `TIMESTAMPTZ`; the comparison uses the session time zone on both sides; a test runs the comparison under an Asia/Manila session; the "now" placeholders are all the job clock | none needed |
| D5 | PASS | Index use: `notifications` is entered by `(user_id, deleted_at, notification_timestamp)` (005); `phone_push_pending` is partial on Pending; `fcm_id` unique | none needed |
| D6 | LOW | No index on `phone_push_devices(session_id)` or `phone_push_deliveries(notification_id)` for the cascade deletes | not changed: nothing in the API hard-deletes sessions or notifications (checked with grep), so the cascades do not fire in practice; 089 is still an unapplied draft if John wants them |
| D7 | LOW | `SWEEP_DEVICES_SQL` uses `NOT IN (subquery)` where `NOT EXISTS` is the usual form | not changed: `device_id` is a primary key, so no NULL trap, and the table is small |
| D8 | LOW | Finished deliveries and inactive phone rows are never purged | not changed: volume is a few rows per phone per day; asked as question 6 (a Phase 7 style purge job can follow) |
| D9 | INFO | Register can lose a race on the one-active-phone index; it retries once, a second loss returns an error the app retries | accepted |

No code change followed the reviews beyond the two doc fixes, because every LOW is either a product question for John or has no practical effect today; each is listed in the PR body or the note, not hidden.

## Independent security review and hardening (2026-11-28, Ethan approved)

An independent security review followed the inline reviews above and found no CRITICAL or HIGH issues. Three small fixes landed in the server worktree before the push, test first (red, then green), in one commit, server `3605062` (`fix(notifications): harden phone push after independent security review`):

1. `fcm-sender.ts`: a response past the 16 KB cap now destroys the request and rejects with the generic error (it is never a success); a 10 second total-time timer sits beside the 4 second idle one. `httpsTransport` is now built by `createHttpsTransport` so tests can drive it with a stub requester.
2. Circuit break: `send()` reports `tokenFailed` when the OAuth exchange fails or a 401 retry's refresh fails (a thrown exchange is an `FcmTokenError`); `deliver()` then sends nothing more that run. Remaining rows go through the normal 503 backoff (Pending, never Retired). Test: 20 phones with a bad key make at most two token calls and every row stays Pending.
3. `phone-push.ts`: the claim bump now increments `attempts`; result updates no longer do; the failure branch fails at 5 and keeps the same backoff schedule; rows never started (time budget) get the attempt handed back; a sweep fails rows claimed five times with no result. Test: five claim-then-crash runs leave `attempts=5`, and the next run marks the row Failed without sending.

Results: sender plus phone push files 90 of 90 (was 85, plus 5 new); full API suite 1322 tests, 1318 pass, the same 4 baseline failures (`attendance-confirmation.service.test.ts`, `paper-pricing.pg.test.ts`, `printing-cash.integration.test.ts`, `printing-deferred.integration.test.ts`); `npm run typecheck` clean.

Accepted by Ethan (recorded in `10-SERVER-PR.md` and `FOR-JOHN-phone-push.md`): M1 idle-expired but unrevoked sessions keep receiving type and count pushes (same owner); M2 registration has no proof of possession (high-entropy ids, type and count only). Open for John: rate limit on the phone routes, ILIKE `%` crossing `:` in dedupe patterns, migration 089 notes (no `ON DELETE` on `account_id`, no `session_id` index, role grants versus `service_role`). The statement that reviews were only inline is replaced by: inline by the building session, plus one independent security review.

Task 3 (Ethan pushes and opens the draft PR) is still pending; status stays partial. Nothing pushed.

## Decided questions built (2026-11-29, D-32 to D-35)

Ethan answered John's open PR questions (10-CONTEXT.md D-32..D-35). Tests first (7 red), then code, one server commit `6397326` (`feat(notifications): phone push skips ended semesters, Students and Faculty only, migration cascade`).

- **D-32 semester ended.** The rule of `semesterAccessEnded` (`enrollment-policy.ts`: the account's latest `enrollment_semester_members` row, semester `ended_at` set or `scheduled_end_at` passed) is now a clause of the shared `LIVE_DEVICE_SQL`, so ENQUEUE, CLAIM, the held count and the sweep all use it; the sweep switches the phone off on the next run. Choice: inside the shared liveness SQL (not a separate sweep), because every statement already composes it. It applies to Student and Faculty (the existing rule exempts neither) and only while `ENROLLMENT_ROSTER_ENABLED` is on, like the function (`bind()` strips the clause otherwise, since the SQL cannot read the env). One difference: it compares with the job clock instead of `clock_timestamp()`, so tests can fix the time; in production they are equal.
- **D-33 roles.** `register` throws 403 `PHONE_PUSH_ROLE_NOT_ALLOWED` for any identity role except Student and Faculty (after the availability check, before the session check). `GET` and `DELETE` unchanged.
- **D-34 migration 089** (still an unapplied draft): `account_id ... ON DELETE CASCADE` written into the `CREATE TABLE`, plus `CREATE INDEX IF NOT EXISTS phone_push_devices_session_idx`. Safe to run twice (tested).
- **Tests added (9):** ended-early and past-scheduled-end for Student and Faculty get no push and the phone goes inactive (4), a running semester still pushes, only the latest semester counts, enrollment off changes nothing (3), role matrix on `PUT` (Student, Faculty 200; Librarian, Staff, Admin 403, with `GET` and `DELETE` 200), migration index plus account-delete cascade.
- **Results:** phone push files plus `fcm-sender.test.ts` 99 of 99 (was 90); full API suite 1331 tests, 1327 pass, the same 4 baseline failures (`attendance-confirmation.service.test.ts`, `paper-pricing.pg.test.ts`, `printing-cash.integration.test.ts`, `printing-deferred.integration.test.ts`); `npm run typecheck` clean. `docs/mobile-push.md` updated.
- **Planning docs:** `10-SERVER-PR.md` and `FOR-JOHN-phone-push.md` now carry a "Decided with Ethan (2026-11-29)" list instead of open questions: 1, 5, 10 built; 2, 3, 4, 7 kept as built; 6, 8, 9 decided not now (John may still ask). Grants against `service_role` remain a confirmation for John.

## Task Commits

| Task | Name | Commit |
| ---- | ---- | ------ |
| 1 | Tracer: flag off on a database without 089 behaves like main | server `c99a499` |
| 2a | Trackers, work doc, field comment | server `8895fd1` |
| 2b | PR body and the note for John | app `fbc110f` |
| 2c | Security hardening (three fixes, tests first) | server `3605062` |
| 2d | Decided questions built: semester end, role gate, migration cascade and index (D-32..D-34) | server `6397326` |
| 3 | Ethan pushes feat/phone-push and opens the draft PR | pending (human action) |

## Deviations from Plan

**1. [Plan fact, not a bug] Migration number.** The plan and its verify command say `087_phone_push.sql`; the branch carries `089_phone_push.sql` (087 and 088 are applied on main). Both planning files name 089. The plan's own grep for "087_phone_push.sql" in `FOR-JOHN-phone-push.md` would fail by design; the check I ran uses 089.

**2. [Rule 3 - blocking] Root `npm test` cannot reach the web suite.** The root script is `api && web`, and the API suite has 4 baseline failures, so the web suite never runs. I ran the web suite and the typecheck separately.

**3. [Rule 2 - test infrastructure] `phone-push.test.helper.ts`** (not in the plan's file list) got a `migrate: false` option so the dark-deploy test can build a database without 089.

**4. [Process] Reviews were done inline, not by three separate agents** (no sub-agent tool in this runtime); see the honesty note.

**5. [Base drift] origin/main moved** from a8641bd (the worktree base) to 34dac1a (two commits: 5b76db8 docs, 34dac1a notification fix). Per instruction I did not rebase or merge. Both planning files say "rebase needed before merge".

## Issues Encountered

- Suite results include 4 API baseline failures and 1 web failure that origin/main already fixes (see the gate above). Nothing in this plan changed those files.
- No local Postgres, so SKIP LOCKED was not exercised with two connections (D3).

## Known Stubs

None.

## Threat Flags

None beyond the plan's threat model (T-10-34 to T-10-37 and T-10-SC held: dark-deploy test, nothing pushed or applied, grep gates on both planning files, review findings recorded, no package change).

## Authentication Gates

None.

## Awaiting: Task 3 (Ethan)

Pushing and opening a PR reach John's repository, so they are Ethan's step. Needs internet.

1. `git -C "C:/Users/Ethan/Documents/github/StiOrmocLibrary-push" push -u origin feat/phone-push`
2. Copy the part of `.planning/phases/10-push-notifications-fcm/10-SERVER-PR.md` from "## What and why" to the end into a file (for example `pr-body.md`), then: `gh pr create --repo JohnBazty/StiOrmocLibrary --draft --base main --head feat/phone-push --title "feat(notifications): phone push for the STI ILMS app (draft for review)" --body-file pr-body.md`
3. Send John `.planning/phases/10-push-notifications-fcm/FOR-JOHN-phone-push.md` (or paste it as the first PR comment). Ethan must first add John as a Firebase Owner of `sti-ormoc-library` (deploy step 1 in the note).

Do not apply the migration, set Vercel secrets, merge or set `MOBILE_PUSH_ENABLED`; those wait for John.

Draft PR: (URL pending)
Pushed by Ethan: (pending)

## Self-Check: PASSED

- Server commits `c99a499`, `8895fd1` and `3605062` are ancestors of the worktree HEAD (`3605062`); app commit `fbc110f` is an ancestor of the app HEAD.
- Files exist: `10-SERVER-PR.md`, `FOR-JOHN-phone-push.md`, and in the worktree `phone-push.darkdeploy.test.ts`, `schema-readiness.ts`, `docs/mobile-push.md`.
- Worktree `git status --porcelain` prints nothing; the clone `C:/Users/Ethan/Documents/github/StiOrmocLibrary` was only read.

## Task 3: PR opened by Ethan (recorded 2026-11-29)

- Pushed by Ethan: `feat/phone-push` at 6397326 on JohnBazty/StiOrmocLibrary.
- PR: https://github.com/JohnBazty/StiOrmocLibrary/pull/48 (open). It was created as a draft with the old "(draft for review)" title, 21 minutes before the rule changed to "ready for review" (198d04a); Ethan marks it ready and may retitle it.
- Nothing merged, no migration applied, nothing deployed. John has the FOR-JOHN note; Ethan adds him as Firebase Owner before deploy.
