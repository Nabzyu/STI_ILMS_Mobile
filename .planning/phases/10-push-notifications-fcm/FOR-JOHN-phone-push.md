# Phone push: what I need from you

Hi John. This is the short version of the draft PR `feat/phone-push`. The PR body has the full detail.

## What it does

The STI ILMS Android app can show a phone notification for time-sensitive library events, even when the app is closed. Students and Faculty only. The web's browser push and the emails do not change.

- It pushes exactly these: a new announcement, reservation ready, due soon, overdue, a new fine (only a violation that carries a fine), a clearance change, and a print job ready.
- The message carries only a category code and a count. No name, no book, no amount and no status goes through Google. The app writes its own words.
- A phone registers once and is tied to the sign-in that registered it. If that session ends (password change, deactivation, another phone signing in), the next job run switches the phone off. No sign-out code is touched.
- One phone per account. A shared phone is rebound to the account that signs in last.
- Quiet hours are 21:00 to 07:00 Manila: pushes wait and go out together after 07:00.
- Everything is behind `MOBILE_PUSH_ENABLED`. With the flag off the server runs like `main`, and `/api/health` does not need the new tables, so you can deploy the code before the migration.

## Decisions I need from you

1. **Semester-ended students.** The check does not look at `semesterAccessEnded`. Should an ended semester switch the phone off?
2. **The 400 rule.** A 400 from FCM fails that one delivery and keeps the phone, because it says nothing about the phone. Only `UNREGISTERED` and `SENDER_ID_MISMATCH` retire a phone. OK?
3. **Run caps.** 200 phones, 8 sends in flight, 30 seconds per run. Other values?
4. **Admin label.** I added "Phone alerts" for the job in the Scheduled jobs panel. Rename if you like.
5. **Role scope.** The route is open to every signed-in role, like the web push routes. Do you want the server to refuse anyone but Student and Faculty?
6. **Cleanup of old rows.** Finished deliveries and inactive phones are not purged. Small volume. Want a cleanup job like the Phase 7 one?

## Deploy steps, in order

1. Ethan adds you as an Owner of the `sti-ormoc-library` Firebase project.
2. In that Firebase project, generate **your own** service-account key (Project settings, Service accounts, Generate new private key). Do not reuse Ethan's: his is a local test key and will be deleted. Never commit the key.
3. Review the PR. Rebase onto the current `main` first (see "Rebase" below).
4. Apply `database/supabase/089_phone_push.sql`. It only adds two tables, is safe to run twice, has row level security on and grants nothing to `anon` or `authenticated`. I applied nothing.
5. Merge and deploy with `MOBILE_PUSH_ENABLED` unset.
6. Set `FCM_PROJECT_ID` (the Firebase project id) and `FCM_SERVICE_ACCOUNT_JSON` (your key as one JSON string) as Vercel secrets.
7. Redeploy if Vercel needs it to pick up the secrets, then set `MOBILE_PUSH_ENABLED=true`.

With the flag on, `/api/health` also checks `phone_push_devices` and `phone_push_deliveries`. If the flag is on but a Vercel value is missing, `GET /api/v1/notifications/push/phone` answers 503 and the app keeps its card hidden.

## After you deploy

- The app shows its opt-in card only once `GET /api/v1/notifications/push/phone` answers 200. Before that, nothing changes on the phone.
- Ethan runs the post-deploy emulator check against production (E1: the card appears only on a 200) and the server half of E7 (a `DELETE` leaves the phone row inactive and its pending pushes deleted).
- The target field is the Firebase installation id (`fid`). A real send from this branch's sender reached a killed, locked phone through it, so there is nothing to change.

## What I already checked

- **Tests.** 90 tests in the phone push and sender test files pass, including a dark-deploy test on a database without 089. The whole API suite has 4 failures that fail on `main` too (`attendance-confirmation.service.test.ts`, `paper-pricing.pg.test.ts`, `printing-cash.integration.test.ts`, `printing-deferred.integration.test.ts`). The web suite has 1 failure that `main` already fixed (34dac1a). Typecheck and build are clean.
- **Migration.** 089 applies twice on PGlite, both tables have row level security on, and `anon` and `authenticated` hold no privilege.
- **Reviews.** Plan check, security and database reviews were done inline by the session that built it, plus one independent security review afterwards (see below).
- **Not tested.** Two real database connections racing for the same rows (PGlite has one). The SQL uses `FOR UPDATE SKIP LOCKED` and bumps the retry time in the same short transaction. Worth a look in your database review.

## Independent security review (2026-11-28)

Plan check, security and database reviews were done inline by the session that built it, plus one independent security review afterwards. No CRITICAL or HIGH findings.

- **Fixed before you see it:** the FCM response cap now destroys the request, with a 10 second total-time limit; one failed access-token exchange stops sending for the rest of that run (rows stay Pending with backoff, never Retired); the delivery attempt is counted at claim time so a crash cannot loop a row forever.
- **Accepted by Ethan:** (M1) a phone whose session went idle-expired but not revoked keeps getting type and count pushes until revoke, password change, deactivation or takeover; the owner is the same student. (M2) registration trusts the FCM id with no proof of possession; ids are high-entropy and the payload is a type and a count only.
- **For you:** (a) rate limit on `PUT` and `DELETE /push/phone`, none today, same as the neighbouring routes. (b) ILIKE `%` crosses `:` in the dedupe patterns; keys are server-generated so it is not injectable, an anchored regex would be tighter. (c) Migration 089: `account_id` has no `ON DELETE`, so deleting an account with a phone row fails; no index on `phone_push_devices(session_id)`; please confirm the API's database role grants against `service_role`.

## Rebase

The branch is based on `main` at a8641bd. `main` has since moved (5b76db8, 34dac1a), so a rebase is needed before merge. I did not rebase. Expect a trivial conflict at most in `.cursor/agent-protocol.md` (my Change log row is at the end). Shared code files are edited append-only (`job-runner.jobs.ts`, `schema-readiness.ts`, `ScheduledJobsPanel.tsx`), so a rebase on PR #39 should also be trivial.

## One known limit until PR #39 deploys

Today a web sign-in ends the same student's phone session, so phone push stops until the student signs in on the phone again. After PR #39 (phone and web sessions coexist) that limit is gone.

Thanks. Tell me if you want different caps, a cleanup job, a role gate, or anything renamed.
