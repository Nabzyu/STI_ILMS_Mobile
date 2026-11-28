---
phase: 10-push-notifications-fcm
plan: 04
subsystem: api
tags: [fcm, push, postgres, pglite, express, session-lifecycle]

requires:
  - phase: 10-push-notifications-fcm
    provides: 10-01 liveness fragment and register upsert, 10-03 FCM reply handling
provides:
  - Lazy D-16 sweep in deliver(): phones without a live session, account or user are switched off and their Pending pushes Dropped
  - GET and DELETE /api/v1/notifications/push/phone with every reply code pinned by tests
  - Register retry on a lost race for the one-active-phone index (SQLSTATE 23505)
affects: [10-05, 10-06, 10-08]

actuals:
  tokens: 8646   # chars/4 over git diff 6a57af9..HEAD in the server worktree (34585 chars)
  tasks: 3
  commits: 3   # server repo (feat/phone-push): git rev-list --count 6a57af9..HEAD; the app repo got no production commit from this plan
plan_head_before: 6a57af9f4607e5ba89baac1a1a239c51c7eff6bd   # server worktree HEAD before Task 1
plan_head_after: 0209286474acf1b3380cef7ff72855e2e9a4d5ba    # server worktree HEAD after Task 3

tech-stack:
  added: []
  patterns:
    - "D-16 is enforced lazily: the shared LIVE_DEVICE_SQL join (account Active and same auth_version, user Active, exact session not revoked and not past remembered_until) is used by the new sweep, ENQUEUE and CLAIM, so no session-end code is edited"
    - "Sweep = UPDATE active=FALSE where device_id NOT IN (live join), then Pending to Dropped for every inactive phone"

key-files:
  created:
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/phone-push.lifecycle.test.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/phone-push.routes.test.ts
  modified:
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/phone-push.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/notifications.routes.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/phone-push.test.helper.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/docs/mobile-push.md

key-decisions:
  - "The liveness join already existed from 10-01; this plan adds the sweep on top of it and proves each end path, rather than a second predicate"
  - "The sweep's count is not added to the deliver() result (the plan said optional); existing result shape and its tests stay as they are"
  - "A lost 23505 race on register is retried once, then rethrown"

patterns-established:
  - "Lifecycle tests drive the service directly with identityOf(user); route tests mount phonePushHandlers on a stub-auth express app; helper holds usePushEnv, fakeFcm, releaseAnnouncement and the revoke/bump/deactivate/seedSession mutators"

requirements-completed: [SRV-05, SRV-06]

coverage:
  - id: D1
    description: "A phone whose session was revoked gets nothing, is marked inactive and its Pending pushes are Dropped"
    requirement: SRV-06
    verification:
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.lifecycle.test.ts#a phone whose session was revoked gets nothing, is marked inactive and its pending rows are dropped (D-16)"
        status: pass
    human_judgment: false
  - id: D2
    description: "auth_version bump, inactive account, inactive user and a passed remembered_until each silence and sweep the phone; a future remembered_until keeps it live"
    requirement: SRV-06
    verification:
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.lifecycle.test.ts#a bumped auth_version (password change or reset) silences the phone"
        status: pass
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.lifecycle.test.ts#a deactivated account silences the phone"
        status: pass
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.lifecycle.test.ts#a deactivated user silences the phone"
        status: pass
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.lifecycle.test.ts#a passed remembered_until silences the phone"
        status: pass
    human_judgment: false
  - id: D3
    description: "A session idle for two hours still receives (no last_activity_at in phone-push.ts)"
    requirement: SRV-06
    verification:
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.lifecycle.test.ts#a session idle for two hours still receives: no idle clause (Pitfall 1, T-10-19)"
        status: pass
    human_judgment: false
  - id: D4
    description: "One active phone per account: the second registration deactivates the first and only it receives; another sign-in revoking the old session silences the old phone"
    requirement: SRV-06
    verification:
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.lifecycle.test.ts#registering a second phone for the account deactivates the first; only the newest receives (D-17)"
        status: pass
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.lifecycle.test.ts#another phone signing in revokes the old session: the old phone gets nothing, the new one does"
        status: pass
    human_judgment: false
  - id: D5
    description: "An id moving from account A to B is rebound: A's Pending rows deleted, registered_at reset, only B's notifications ever queued for it; another user's notification is never queued (ownership join)"
    requirement: SRV-06
    verification:
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.lifecycle.test.ts#an id that moves from account A to B is rebound: A pending rows deleted, registered_at reset, none of A notifications ever sent (D-17, T-10-16)"
        status: pass
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.lifecycle.test.ts#a notification of another user is never queued for a phone, whatever else matches (ownership join)"
        status: pass
    human_judgment: false
  - id: D6
    description: "GET /push/phone answers 404, 503 or 200 {available:true}; PUT answers 409, 422, 403, 404; DELETE answers 200 idempotently, drops Pending, never touches another account, 404 with the switch off"
    requirement: SRV-05
    verification:
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.routes.test.ts (10 tests)"
        status: pass
    human_judgment: false
  - id: D7
    description: "The web push routes still answer and /push/phone never reaches /:id"
    requirement: SRV-05
    verification:
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.routes.test.ts#the web routes still answer as before and /push/phone never falls through to /:id"
        status: pass
    human_judgment: false

duration: 45min
completed: 2026-11-28
status: complete
---

# Phase 10 Plan 04: Phone lifecycle, rebind and registration routes Summary

**A phone's pushes now live and die with its session and account: `deliver()` switches off any phone whose session, account or user is no longer live and drops its Pending pushes, one phone per account holds, a shared id is rebound without leaking, and `GET` and `DELETE /push/phone` answer the codes the app relies on.**

## Accomplishments

- **Tracer (Task 1):** the liveness join was already in `phone-push.ts` from 10-01 and used by ENQUEUE and CLAIM, so a revoked session already sent nothing. What was missing was the row saying so: `deliver()` now starts with a sweep (`SWEEP_DEVICES_SQL`, `active=FALSE` for devices not in the live join) followed by `DROP_INACTIVE_PENDING_SQL`. The tracer test failed first on the device row, then passed. `last_activity_at` count in non-comment code of `phone-push.ts`: 0.
- **Every end path (Task 2):** 13 lifecycle tests: revoke, `auth_version` bump, inactive account, inactive user, past `remembered_until` (and a future one stays live), idle two hours still sends, another sign-in takes over, one phone per account, A-to-B rebind, ownership join, Faculty like Student, lost race on the unique index. Mutation checks: removing the `auth_version` clause, the rebind `DELETE` of Pending rows, or the `n.user_id=u.user_id` ownership join each made at least one test fail.
- **Routes (Task 3):** `status()` and `unregister(identity)` share `assertAvailable()` (flag, then FCM config) with `register`; `DELETE` is keyed by the verified `accountId`, deactivates, then deletes the account's Pending pushes, and is idempotent. Routes sit next to `PUT`, above `GET /`. 10 supertest tests.
- `docs/mobile-push.md`: contract lines for `GET` and `DELETE` completed, 10-04 ticked, change-log row added.

## Task Commits

| Task | Name | Commit | Repo |
| ---- | ---- | ------ | ---- |
| 1 | Tracer: revoked phone stops receiving and is swept inactive | `d2af25e` | StiOrmocLibrary-push, feat/phone-push |
| 2 | Every end path, idle case, one phone per account, safe rebind | `bdbc6b2` | same |
| 3 | GET and DELETE /push/phone and the reply codes | `0209286` | same |

Tracer gate: Task 1's verify passed (13 of 13 including the 10-01/10-03 file) and was re-run in Tasks 2 and 3 (30 of 30, then the full suite), so the expansion was safe (`⚡ Tracer verified end-to-end`).

## Notes required by the orchestrator

- **Concurrent register (10-01 note): closed.** `register` retries its transaction once when the insert fails with SQLSTATE 23505, so the loser of a race replaces the winner's phone instead of returning 500. Proven by a test that makes the first insert throw `{code:'23505'}` (a real two-connection race cannot be staged on the single-connection PGlite wrapper).
- **Retired phone's other Pending rows (10-03 note): closed.** `DROP_INACTIVE_PENDING_SQL` covers every inactive phone, retired ones included, so those rows become `Dropped` at the next run instead of staying Pending forever.

## Deviations from Plan

- **[Plan addition] The sweep count is not returned from `deliver()`.** The plan said "for example swept" (optional). Adding a field would have changed the exact result shape that 20 existing assertions compare; nothing needs the number. If John wants it in the job log, add it with those assertions.
- **[Scope] 10-04's work-doc line previously said "Quiet hours, combined pushes".** This plan's file list has neither; the line now reads what this plan did and says quiet hours are not in it. Quiet hours and the `held` counter (still always 0) remain unassigned in the work doc, so check the later plans cover them.
- **[Plan addition] Helper grew** (`usePushEnv`, `fakeFcm`, `releaseAnnouncement`, `identityOf`, `seedSession`, plus `revokeSession`, `bumpAuthVersion`, `deactivate`) so the two new test files do not copy the 40 lines of setup in `phone-push.test.ts`. That older file is untouched.
- The plan's first task described extracting the liveness fragment; it already existed as `LIVE_DEVICE_SQL` from 10-01, so Task 1 reused it (it appears once).

## Issues Encountered

- Full server suite (`npm test` in `apps/api`): 1268 tests, 1264 pass, **4 fail**, the known baseline (attendance confirmation, paper pricing, printing cash, printing deferred). No new failure. `npm run typecheck` (api and web) clean.
- `git diff origin/main` lists no file under `modules/auth`, `users` or `enrollment`, and `web-push.ts` is unchanged.
- No real FCM, database or deploy was touched; nothing pushed.

## Known Stubs

None.

## User Setup Required

None.

## Threat Flags

None beyond the plan's threat model (T-10-16 to T-10-20, T-10-SC). Mitigations in place: rebind deletes the old account's Pending rows, resets `registered_at` and the ownership join holds at enqueue and claim (T-10-16); lazy liveness on session, `auth_version`, account, user and `remembered_until` with a sweep (T-10-17); DELETE keyed by the verified `accountId` with an other-account test (T-10-18); no idle clause, grep gate 0 and a two-hour idle test (T-10-19); no package added (T-10-SC).

## Next Phase Readiness

10-05 (spike) and 10-06 (category mappings) build on the swept `deliver()`. Plan 10-08 can document D-24 (before PR #39 a web sign-in ends the phone session) as falling out of the same predicate. `ScheduledJobsPanel.tsx` still has no label for `phone-push` (noted in 10-01).

## Self-Check: PASSED

- `phone-push.lifecycle.test.ts` and `phone-push.routes.test.ts` exist in the server worktree; commits `d2af25e`, `bdbc6b2`, `0209286` are on `feat/phone-push`; worktree status clean.
