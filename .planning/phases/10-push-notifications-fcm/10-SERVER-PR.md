# PR for JohnBazty/StiOrmocLibrary (ready for review)

Branch: `feat/phone-push` (base `main`). Open as a normal PR, ready for review (not a draft; decided 2026-11-29). Ethan pushes and opens it (plan 10-08, Task 3). Copy only the part below "Title" into `gh pr create`: the title goes in `--title`, everything from "## What and why" to the end goes in `--body-file`.

## Title

feat(notifications): phone push for the STI ILMS app (ready for review)

## Body

## What and why

The STI ILMS Android app can now show a phone notification when something time-sensitive happens, even with the app closed. The web's browser push and the emails are unchanged. This PR is the server half. It is for Students and Faculty: `PUT /push/phone` answers 403 `PHONE_PUSH_ROLE_NOT_ALLOWED` for other roles.

What gets a push (the set is fixed, decided with Ethan): a new announcement, a reservation ready for pickup, a loan due soon (12 hours and 1 hour reminders, also after a renewal), an overdue loan, a new fine, a clearance change (cleared, blocked or revoked), and a print job ready for pickup. Fines follow one rule: a violation pushes only when it carries a fine. A warning with no fine stays in the in-app list only. Everything else (attendance, returns, receipts, payments, system notices, other reservation and print statuses) stays in-app only.

How it works in short: a phone registers once (`PUT /api/v1/notifications/push/phone`, body `{id}`) and the existing `notifications` rows decide who is told. A new job, `phone-push`, runs on the existing job runner and sends through Firebase Cloud Messaging (FCM, HTTP v1). The phone switches itself off or on with `DELETE` and `PUT`; `GET` tells the app whether the server offers phone push at all.

## Payload contract (read by every installed APK, so it is one-way)

- FCM message, **data only, no `notification` block**: `message.fid` is the phone's Firebase installation id, `message.data = {type, count}` with `count` a string `"1"` to `"999"`, `android.priority` `HIGH`, `android.ttl` `21600s`.
- `type` is a code, never text: `announcement`, `reservation_ready`, `due_soon`, `overdue`, `fine`, `clearance`, `print_ready`, or `updates` for a batch of reminders with mixed codes. The app writes its own words. **Nothing personal goes through Google**: no name, no school id, no book title, no amount, no fine, no clearance status.
- **Target field: `fid`** (`FCM_TARGET_FIELD` in `fcm-sender.ts`). A real send from this branch's sender reached a killed, screen-locked phone through that field on 2026-11-28, so the constant stays `fid`.
- Each phone gets at most two pushes per run: reminders combined into one, announcements on their own.

## The switch and the safe deploy order

Everything new is behind `MOBILE_PUSH_ENABLED`. With the flag unset the server behaves like `main`: `GET`, `PUT` and `DELETE` on `/push/phone` answer 404 `PHONE_PUSH_DISABLED`, the `phone-push` job returns `{configured:false}` without running any SQL, and `/api/health` does not require the new tables. So the code can be deployed before the migration is applied.

1. Apply `database/supabase/089_phone_push.sql` (additive, safe to run twice, row level security on, no access for `anon` or `authenticated`, account foreign key `ON DELETE CASCADE`, index on `session_id`).
2. Deploy the code with the flag off.
3. Set `FCM_PROJECT_ID` and `FCM_SERVICE_ACCOUNT_JSON` as Vercel secrets. The second one is a service-account key for the Firebase project, as one JSON string. Never put it in git.
4. Turn `MOBILE_PUSH_ENABLED=true` on.

With the flag on, `/api/health` requires `phone_push_devices` and `phone_push_deliveries` with their key columns (it did not before). Delivery also needs both FCM values: with the flag on but a value missing, `GET` answers 503 `PUSH_UNAVAILABLE` and the job returns `{configured:false}`. The app shows its opt-in card only once `GET` answers 200.

**No migration applied, nothing deployed, nothing merged.** The migration number 089 is the next free one on `main` as of 2026-11-28 (087 and 088 are applied there). I added a Change log row to `.cursor/agent-protocol.md` and `database/supabase/README.md` reserving 089; the applied and next numbers in them are unchanged.

## How a phone stays tied to its sign-in (D-16, D-17)

- **Lazy liveness, no session-end path changed.** Nothing hooks sign-out, password reset or deactivation. Each run of the job first switches off every phone whose account, user or exact sign-in session (`library_login_sessions` row, `revoked_at`, `remembered_until`) is no longer live, and drops every pending push of an inactive phone. There is no idle-time clause: a session that has been quiet for hours still receives (a test pins this). The liveness predicate reads `remembered_until` (migration 032, written at sign-in by `login-security.service.ts`) the same way `DEVICE_DEADLINE_SQL` does, so PR #39's 30-day value applies with no change here.
- **Semester end (D-32).** While enrollment is on, a Student or Faculty whose latest semester ended or passed its scheduled end is not live either (same rule as `semesterAccessEnded`).
- **One phone per account.** Registering a new phone moves push to it. A partial unique index enforces it; a lost race is retried once.
- **A shared phone is rebound.** An id that moves to another account is rebound to the new one, its registration time is reset, and the old account's pending pushes are deleted, so the old account's alerts never reach it.
- **Only notifications created after the phone registered can push** (`notification_timestamp`, the creation time, not `delivered_at`). A student never gets a flood of old notices on first opt-in, and a notice queued for the desk before registration never pushes even if released after.

## D-24 in plain words: until PR #39 deploys

Today's `main` ends a phone's sign-in session when the same student signs in on the web, because a web sign-in bumps `accounts.auth_version`. With D-16 that also stops phone push: the phone's row is no longer live and the next run switches it off. Push resumes the next time the student signs in on the phone (the app registers again). Once PR #39 (mobile refresh token, where phone and web sessions coexist) is deployed, this limit goes away. This branch does not depend on PR #39 and PR #39 does not depend on it.

## Quiet hours and run limits

- **Quiet hours 21:00 to 07:00 Asia/Manila.** The job still queues pushes in that window but sends nothing; the first run at or after 07:00 sends what is waiting, combined. A waiting push whose notice was deleted, expired or (announcements) unpublished meanwhile is marked Dropped, not sent late. Quiet hours are judged when the job runs, not when the notice was created, and Manila is UTC+8 with no daylight saving, so the code uses plain hour arithmetic.
- **Run caps** (constants in `phone-push.rules.ts`): at most 200 phones locked per run, 8 sends in flight, no new send after 30 seconds, inside Vercel's 60 second limit. Whatever a run did not reach is due again at once, so the next minute's run takes it; about 700 phones drain in four runs.
- Pushes are only for notices released within the last 24 hours, so a long outage never floods phones.

## FCM replies and why 400 does not retire a phone

| FCM reply | Delivery row | Phone |
| --- | --- | --- |
| 2xx | Accepted | stays active |
| 404 with `UNREGISTERED`, 403 `SENDER_ID_MISMATCH` | Retired | made inactive |
| 400 `INVALID_ARGUMENT` | Failed, no retry | stays active |
| 404 without `UNREGISTERED` (for example a wrong `FCM_PROJECT_ID`) | Pending, backoff | stays active |
| 401 after one retry, 429, 500, 503, timeout, failed token exchange | Pending, backoff; Failed after 5 attempts | stays active |

Only the two reasons that prove a phone is gone retire it, so a configuration mistake (wrong project id, a revoked key) cannot deactivate every registration. A 400 means FCM rejected the request shape, which says nothing about the phone, and will not improve on retry, so it fails that delivery once and keeps the phone. The access token is cached in memory until 5 minutes before it expires (one OAuth call per hour per warm instance) and a 401 on send drops it and retries once. The transport only talks HTTPS to `oauth2.googleapis.com` and `fcm.googleapis.com`, follows no redirects and never keeps provider text.

## Tests

- **Dark deploy** (`phone-push.darkdeploy.test.ts`, 3 tests): on a PGlite database built without 089 and with the FCM settings present but `MOBILE_PUSH_ENABLED` unset, `GET`, `PUT` and `DELETE` answer 404 `PHONE_PUSH_DISABLED` and the job returns `{sent:0,retired:0,failed:0,held:0,configured:false}`; the recorded SQL contains no `phone_push` statement. A third test shows the same database does reach the phone tables once the flag is on, so the proof is not vacuous.
- **Health check** (`schema-readiness.test.ts`): flag off, the phone tables are not required; flag on, missing tables and key columns are reported.
- **Migration** (`phone-push.test.ts`): 089 applies twice on PGlite, both tables have row level security on, `anon` and `authenticated` hold no privilege, the `session_id` index exists, and deleting an account removes its phone row and that phone's deliveries.
- **Behaviour** on a real Postgres (PGlite): `phone-push.eligibility.test.ts` (one fixture per category row, D-06 timestamps, quiet hours, caps), `phone-push.lifecycle.test.ts` (revoked session, bumped `auth_version`, deactivated account or user, `remembered_until`, one phone per account, rebind, ownership join), `phone-push.routes.test.ts` (every reply code), `phone-push.rules.test.ts`, `fcm-sender.test.ts` (token cache, 401 retry, no secret in any error).
- 99 tests across those phone push files and the sender tests pass (the semester, role and migration cases are in `phone-push.lifecycle.test.ts`, `phone-push.routes.test.ts` and `phone-push.test.ts`). Whole API suite on this branch: 1331 tests, 1327 pass. The 4 failures are on `main` too and unrelated: `attendance-confirmation.service.test.ts`, `paper-pricing.pg.test.ts`, `printing-cash.integration.test.ts`, `printing-deferred.integration.test.ts`. Web: 894 tests, 893 pass; the one failure (`MoveCopiesDialog.test.tsx`) is already fixed on `main` by 34dac1a. `npm run typecheck` and `npm run build` are clean.

Commands, from the repo root:

```
npm test
npm run typecheck
cd apps/api && node --test src/modules/notifications/phone-push.darkdeploy.test.ts src/core/schema-readiness.test.ts
```

## Decided with Ethan (2026-11-29)

Ethan answered the open questions before this PR was opened. They are no longer open; John may still ask for a change.

1. **Semester-ended students: built.** A Student or Faculty whose latest semester ended, or passed its scheduled end, gets no push. The phone-push liveness SQL reuses the rule of `semesterAccessEnded` (`enrollment-policy.ts`) and applies it only while enrollment is on, as that function does. Enqueue, claim and the sweep all share the liveness SQL, so the next run switches the phone off. Faculty are not exempt, because the existing rule does not exempt them.
2. **The 400 rule: kept as built.** A 400 fails that one delivery and keeps the phone.
3. **Run caps: kept as built.** 200 phones, 8 in flight, 30 seconds.
4. **Admin label: kept as built.** "Phone alerts".
5. **Role scope: built.** `PUT /push/phone` answers 403 `PHONE_PUSH_ROLE_NOT_ALLOWED` for every role except Student and Faculty. `GET` and `DELETE` stay open to all roles, so a staff app never gets stuck.
6. **Retention: decided not now.** No cleanup job for finished deliveries and inactive phones. A Phase 7 style purge can follow if you want one.
7. **Concurrent runs: kept as built.** `FOR UPDATE SKIP LOCKED` plus the retry bump in the same short transaction. Argued from the SQL, not by a two-connection test (PGlite has one connection).
8. **Rate limit on `PUT` and `DELETE`: decided not now.** Same as the neighbouring web push routes.
9. **Dedupe patterns (ILIKE `%` crossing `:`): decided not now.** Keys are server-generated, so this is not injectable; an anchored regex would be tighter.
10. **Migration 089: built.** `phone_push_devices.account_id` is `ON DELETE CASCADE` (deleting an account removes its phone row and, through the existing cascade, its deliveries), and `phone_push_devices(session_id)` has an index (`phone_push_devices_session_idx`). Still a confirmation for John: the grants for the API's database role against `service_role`.

## Independent security review (2026-11-28)

Plan check, security and database reviews were done inline by the session that built the branch. One independent security review followed. Result: no CRITICAL or HIGH findings.

Fixed before this PR (server commit "fix(notifications): harden phone push after independent security review"):

- The FCM response cap now destroys the request and fails the call, and a 10 second total-time limit sits beside the 4 second idle one, so a server that drips bytes cannot hold a run open.
- After one failed access-token exchange (a bad key, or a 401 whose refresh also fails) the run stops sending: the remaining claimed rows stay Pending with the normal backoff (never Retired) and the token endpoint is not called again in that run.
- The delivery attempt is counted when the row is claimed, so a run that crashes after claiming cannot retry a row forever; a row claimed five times with no recorded result becomes Failed. A normal send still ends Failed after five attempts.

Accepted by Ethan, so you know they are deliberate:

- **M1.** A phone whose session went idle-expired but was not revoked keeps getting type and count pushes until revoke, password change, deactivation or takeover. The owner is the same student (RESEARCH Pitfall 1).
- **M2.** Registration trusts the FCM id with no proof of possession. Ids are high-entropy and the payload is only a type and a count, so nothing leaks.

The three review questions (rate limit, dedupe patterns, migration notes) are answered in "Decided with Ethan" above.

## Independence from PR #39 and rebase

Independent of PR #39 (mobile refresh token). Shared files are edited append-only: `job-runner.jobs.ts` (one name and one handler), `schema-readiness.ts` (one conditional block) and `ScheduledJobsPanel.tsx` (one label). Expect a trivial rebase if either branch merges first. The branch is based on `main` at a8641bd and `main` has since moved two commits (5b76db8, 34dac1a): **rebase needed before merge** (I did not rebase; `.cursor/agent-protocol.md` is touched by both, my row is appended at the end of the Change log).

No migration applied. Nothing deployed. Nothing merged. `MOBILE_PUSH_ENABLED` stays off until you approve.

🤖 Generated with [Claude Code](https://claude.com/claude-code)
