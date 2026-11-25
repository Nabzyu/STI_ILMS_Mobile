---
phase: 10-push-notifications-fcm
plan: 01
subsystem: api
tags: [fcm, push, postgres, pglite, express, node-crypto]

requires:
  - phase: 07-mobile-session-refresh-token
    provides: library_login_sessions session ids carried in the JWT (sessionId)
provides:
  - Approved push payload and phone registration contract (option-a)
  - Server worktree StiOrmocLibrary-push on feat/phone-push (draft, nothing pushed)
  - Migration 089_phone_push.sql (phone_push_devices, phone_push_deliveries)
  - PUT /api/v1/notifications/push/phone, phone-push job, data-only RS256-signed FCM sender, PGlite tests
affects: [10-02, 10-03, 10-04, 10-05, 10-06, 10-07, 10-08, 10-09, 10-10, 10-11]

actuals:
  tokens: 10647
  tasks: 3
  commits: 1   # server repo (feat/phone-push): git rev-list --count a8641bd..HEAD; the app repo got no production commit from this plan
plan_head_before: a8641bd3eefd995b9fdf8353d431104bb6e3ae0e   # server worktree HEAD before Task 3
plan_head_after: 6a8ead66bc96c5694eda2c4b936a07bbec474086    # server worktree HEAD after Task 3

tech-stack:
  added: []
  patterns:
    - "Phone push reuses the web-push shape: ENQUEUE insert with ON CONFLICT DO NOTHING, CLAIM with FOR UPDATE SKIP LOCKED plus a 2-minute bump, backoff on failure"
    - "ENQUEUE and CLAIM share one liveness SQL fragment (account, user, exact sign-in session) so a phone is judged the same way in both"
    - "PGlite test database built on createNoticeTestDatabase(ddl) with Supabase default grants modelled, so a missing REVOKE fails the test"

key-files:
  created:
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/database/supabase/089_phone_push.sql
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/phone-push.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/phone-push.rules.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/fcm-sender.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/phone-push.test.helper.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/phone-push.test.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/docs/mobile-push.md
  modified:
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/notifications.routes.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/job-runner/job-runner.jobs.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/job-runner/job-runner.jobs.test.ts

key-decisions:
  - "Contract checkpoint: option-a (payload and registration contract exactly as written in Task 1; no v key)"
  - "Migration number: 089 (087 and 088 taken on origin/main as of 2026-11-25); later plans use 089, not 087"
  - "A failed OAuth exchange reports code 503 from the sender, so it is retried and never mistaken for an unregistered phone"
  - "CLAIM re-checks notification_timestamp >= registered_at, so a phone that is re-registered never pushes rows created before the new registration"

patterns-established:
  - "Server commits go to feat/phone-push in C:/Users/Ethan/Documents/github/StiOrmocLibrary-push with the message in a file outside the worktree"

requirements-completed: [SRV-04, SRV-05, SRV-11]

coverage:
  - id: D1
    description: "A phone registers through the real PUT /push/phone route and one active row stores the JWT's sessionId and authVersion"
    requirement: SRV-05
    verification:
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.test.ts#a registered phone gets one signed, data-only FCM request for a new announcement, once"
        status: pass
    human_judgment: false
  - id: D2
    description: "A published announcement produces exactly one data-only FCM request (fid, type and count, HIGH priority, 21600s ttl) through the phone-push job, and a second run sends nothing"
    requirement: SRV-04
    verification:
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.test.ts#a registered phone gets one signed, data-only FCM request for a new announcement, once"
        status: pass
    human_judgment: false
  - id: D3
    description: "The service-account assertion is an RS256 JWT that verifies with the public key and carries iss, scope, aud, iat and exp = iat + 3600"
    requirement: SRV-04
    verification:
      - kind: unit
        ref: "apps/api/src/modules/notifications/phone-push.test.ts#a registered phone gets one signed, data-only FCM request for a new announcement, once"
        status: pass
    human_judgment: false
  - id: D4
    description: "A notification created before registration never pushes even when released after it (D-06)"
    requirement: SRV-11
    verification:
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.test.ts#a notification created before the phone registered never pushes, even when released after registration (D-06)"
        status: pass
    human_judgment: false
  - id: D5
    description: "With MOBILE_PUSH_ENABLED unset the route answers 404 PHONE_PUSH_DISABLED and the job returns configured:false with no SQL"
    requirement: SRV-04
    verification:
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.test.ts#with MOBILE_PUSH_ENABLED unset the route answers 404 and the job touches no database"
        status: pass
      - kind: unit
        ref: "apps/api/src/modules/job-runner/job-runner.jobs.test.ts#every job name has a handler that calls its service on the given database"
        status: pass
    human_judgment: false
  - id: D6
    description: "Migration 089 applies twice, has row level security on both tables, and anon and authenticated hold no privilege"
    requirement: SRV-04
    verification:
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.test.ts#migration applies twice, both tables have row level security and anon and authenticated hold no privilege"
        status: pass
    human_judgment: false

duration: 35min
completed: 2026-11-25
status: complete
---

# Phase 10 Plan 01: Push contract, server worktree and tracer Summary

**A phone that registers through `PUT /api/v1/notifications/push/phone` receives exactly one RS256-authenticated, data-only FCM request (`{fid, type:'announcement', count:'1'}`) for a new announcement through the new `phone-push` job, proven on PGlite on branch `feat/phone-push`.**

## Performance

- **Duration:** about 35 min for the executor part (Tasks 1 and 2 were done earlier by the orchestrator and Ethan)
- **Completed:** 2026-11-25
- **Tasks:** 3 of 3 (Task 1 decision, Task 2 human action, Task 3 tracer)
- **Files:** 10 server files in one commit (7 new, 3 modified); no app-repo code

## Records required by the plan

- Contract checkpoint: option-a
- Migration number: 089 (087 and 088 taken on origin/main as of 2026-11-25; the orchestrator scanned every local and remote branch and 089 had no file)
- Worktree: `C:/Users/Ethan/Documents/github/StiOrmocLibrary-push`, branch `feat/phone-push`, based on HEAD `a8641bd` (= origin/main). Created by Ethan; node_modules present, no `.env` copied.
- Server commit: `6a8ead6` feat(notifications): phone push tracer for announcements through FCM (draft)

## Accomplishments

- Migration `089_phone_push.sql`: `phone_push_devices` (one active phone per account through a partial unique index, row bound to the sign-in `session_id` with `ON DELETE CASCADE`) and `phone_push_deliveries` (UNIQUE device + notification, state and category checks). RLS on, REVOKE from PUBLIC, anon, authenticated on tables and sequences, safe to run twice. Not applied anywhere.
- `fcm-sender.ts`: no new dependency; `fcmConfiguration`, `serviceAccountJwt` (RS256 via `node:crypto`), `createFcmSender` with an injectable transport, `httpsTransport` limited to `oauth2.googleapis.com` and `fcm.googleapis.com` over HTTPS with a 4-second timeout and generic error text. `FCM_TARGET_FIELD = 'fid'` for plan 10-05's spike.
- `phone-push.ts`: `register` (flag, config, session, id, owner checks, then one transaction that retires the account's other phone, drops pending deliveries when an id moves accounts, and upserts), `deliver` (ENQUEUE, CLAIM with `SKIP LOCKED`, at most two sends per phone per run, counts only), `phonePushHandlers`.
- `phone-push.rules.ts`: `PHONE_PUSH_CODES`, `validPhonePushId`, `groupForSend` (cap 999), `PHONE_PUSH_CATEGORY_SQL` (announcement only for now).
- Route added before `GET /` with web push lines untouched; `phone-push` appended last to `JOB_NAMES` and the handler map.
- 6 new tests plus the updated job test: 10 of 10 pass. A mutation check (comparing `delivered_at` instead of `notification_timestamp`) made the D-06 test fail, so that test does guard the rule.

## Task Commits

| Task | Name | Commit | Repo |
| ---- | ---- | ------ | ---- |
| 1 | Approve contract (decision) | none, orchestrator and Ethan chose option-a | n/a |
| 2 | Server worktree (human action) | none, Ethan created it | server |
| 3 | Tracer | `6a8ead6` | StiOrmocLibrary-push, feat/phone-push |

## Deviations from Plan

### Auto-fixed / noted

**1. [Orchestrator-directed] Migration renumbered 087 to 089**
- **Found during:** Task 1 scan, before this executor started
- **Issue:** 087_shared_violation_warning_rules.sql and 088_violation_warnings_any_number.sql landed on origin/main after planning; `.cursor/agent-protocol.md` on main now says next available is 089
- **Fix:** file is `089_phone_push.sql`; the work doc and the test helper use 089. The plan text and plans 10-02 to 10-11 still say 087 wherever they name the file; later plans must read it as 089.
- **Commit:** `6a8ead6`

**2. [Rule 3 - Blocking/clarity] `seedPhoneUser` and `insertNotice` take the PGlite instance, not the pool wrapper**
- **Found during:** Task 3 helper
- **Issue:** the pool wrapper's `execute` returns differently shaped results for writes, which makes `RETURNING` clumsy
- **Fix:** both helpers take `pg` (the PGlite handle that `createNoticeTestDatabase` already returns); the service under test still gets the wrapped pool, so the production code path is unchanged
- **Files modified:** `phone-push.test.helper.ts`

**3. [Plan addition] Extra tests and one defensive recheck**
- Added a rules test (`validPhonePushId`, `groupForSend` incl. the 999 cap and the announcements-apart rule) and a transport host-allowlist test (6 tests instead of the 4 the plan requires)
- CLAIM also requires `notification_timestamp >= registered_at` (the plan names the check only for ENQUEUE). Without it a phone that is re-registered later could still push older pending rows.

**Total deviations:** 1 orchestrator-directed, 1 helper-signature change, 1 small hardening. **Impact:** none on the contract.

## Issues Encountered

- Task 3 is a tracer and its own verify passed, so no expansion gate stopped it: `<verify>` re-run after the commit gave 10 of 10 passing (`⚡ Tracer verified end-to-end`).
- Full server suite (`npm test` in `apps/api`): 1236 tests, 1232 pass, **4 fail**, all outside this plan and in modules that import none of the new files: `attendance-confirmation.service.test.ts` (PGlite "transaction is aborted"), `paper-pricing.pg.test.ts`, `printing-cash.integration.test.ts`, `printing-deferred.integration.test.ts`. They run in their own Node process, so the new env settings and files cannot reach them. I did not check origin/main side by side (cannot run tests in the read-only clone), so "pre-existing" is inferred, not proven. Logged in `deferred-items.md`.
- `apps/web/src/features/dashboard/ScheduledJobsPanel.tsx` has a label map for job names with no entry for `phone-push`. Not in this plan's file list; a later plan or John may add a label.
- Two concurrent registers for one account with different ids could hit the partial unique index and surface a 500 instead of a clean replace. Rare, not handled in the tracer; a later plan can catch SQLSTATE 23505 and retry.
- `validPhonePushId` regex is a shape guess (RESEARCH A5); loosen after a real FID is seen (code comment says so).

## Not done on purpose (later plans)

Seven other category mappings (10-06), quiet hours and combined holds (10-04), `GET` and `DELETE` routes (10-04), the access-token cache and FCM reply handling with retire-on-unregistered (10-03), session-end paths dropping the registration (10-08), the app work (10-02 onward). No push, merge, deploy or live migration happened.

## User Setup Required

None for this plan. For later: `MOBILE_PUSH_ENABLED=true`, `FCM_PROJECT_ID` and `FCM_SERVICE_ACCOUNT_JSON` are set by John as Vercel secrets when he deploys; none of them is in git.

## Threat Flags

None beyond the plan's threat model (T-10-01 to T-10-06, T-10-SC). Mitigations in place: ownership join (`n.user_id = u.user_id`), payload test asserts the exact body, id regex before any SQL, parameterized SQL only, credentials from env only with generic error text, RLS and REVOKE asserted by test, `package.json` untouched, clone `C:/Users/Ethan/Documents/github/StiOrmocLibrary` still on `main`.

## Next Phase Readiness

Plan 10-02 onward can read the contract in `docs/mobile-push.md` on `feat/phone-push`. Plans that name `087_phone_push.sql` mean `089_phone_push.sql`.

## Self-Check: PASSED
