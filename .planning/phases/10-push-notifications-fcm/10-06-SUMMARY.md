---
phase: 10-push-notifications-fcm
plan: 06
subsystem: api
tags: [fcm, push, postgres, pglite, quiet-hours, notifications]

requires:
  - phase: 10-push-notifications-fcm
    provides: 10-04 liveness join and sweep in deliver(), 10-05 proof that an FID send works (FCM_TARGET_FIELD stays 'fid')
provides:
  - Full D-01 category CASE (PHONE_PUSH_CATEGORY_SQL) with D-27's fine rule and the clearance cleared/blocked/revoked rule
  - Asia/Manila quiet hours (21:00 to 07:00) with a 07:00 release and a drop for rows deleted, expired or unpublished meanwhile
  - At most two pushes per phone per run (reminders combined, announcements apart) and run caps (200 phones, 8 in flight, 30 s)
affects: [10-08, 10-09, 10-11]

actuals:
  tokens: 13632   # chars/4 over git diff 0209286..HEAD in the server worktree (54528 chars)
  tasks: 3
  commits: 3   # server repo (feat/phone-push): git rev-list --count 0209286..HEAD; the app repo got no production commit from this plan
plan_head_before: 0209286474acf1b3380cef7ff72855e2e9a4d5ba   # server worktree HEAD before Task 1
plan_head_after: 9316a43a86608618c24382bfb0b20104e1b4e132    # server worktree HEAD after Task 3

tech-stack:
  added: []
  patterns:
    - "Category is one exported SQL CASE read by ENQUEUE; dedupe patterns are anchored at the start so the staff: copies never match, and the CASE holds no question mark (the SQL layer reads each as a placeholder)"
    - "deliver(now, elapsed): quiet hours return before claim; claim locks devices first (CTE, FOR UPDATE SKIP LOCKED, LIMIT cap), then their due rows; a small worker pool sends; unstarted rows are put back to next_attempt_at = now"
    - "Tests deliver at daytime(): a Manila daytime instant derived from the real clock, so no suite depends on the hour it runs"

key-files:
  created:
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/phone-push.eligibility.test.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/phone-push.rules.test.ts
  modified:
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/phone-push.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/phone-push.rules.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/phone-push.test.helper.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/phone-push.test.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/phone-push.lifecycle.test.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/docs/mobile-push.md

key-decisions:
  - "Quiet hours are judged at run time (now), not at row creation: a push retried after 21:00 also waits until 07:00"
  - "Only the book-request:<id>:ready_for_pickup row pushes for a reservation; the older reservation:<id>:ready_for_pickup row the notification worker writes for the same reservation stays in-app only, so a reservation buzzes once"
  - "ILIKE, not LIKE, in the category SQL: the repo has a guard test (search-case-insensitive) that fails on any bare LIKE in API source"
  - "The reservation dedupe match is an anchored regex with {0,1} instead of ?; LIKE would also treat the underscores in ready_for_pickup as wildcards"

patterns-established:
  - "One fixture per trigger and dedupe pair on a shared PGlite database, one user and phone per case, reading what each phone was sent"
  - "Mutation check after each rule: removing fine_id IS NOT NULL, voided_at IS NULL, the staff anchor, the book-request anchor, the device LIMIT, the budget test, the concurrency cap, the put-back UPDATE or the claim-time drop each made a named test fail"

requirements-completed: [SRV-07, SRV-08, SRV-09]

coverage:
  - id: D1
    description: "Rows created 21:00 to 07:00 Manila are queued but not sent; the first run at or after 07:00 sends them as one combined push; a row deleted before then is Dropped"
    requirement: SRV-08
    verification:
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.eligibility.test.ts#reminders created at 22:00 Manila wait, a deleted one is dropped, and 07:00 sends one combined push (D-04, D-05)"
        status: pass
      - kind: unit
        ref: "apps/api/src/modules/notifications/phone-push.rules.test.ts#isQuietHour (20:59, 21:00, 06:59, 07:00 Manila, midnight, midday)"
        status: pass
    human_judgment: false
  - id: D2
    description: "Exactly the D-01 set pushes (announcement, reservation ready, due soon, overdue released, fine with an incident fine, clearance granted or revoked, print ready); every other trigger and dedupe shape stays in-app only; Faculty like Student"
    requirement: SRV-07
    verification:
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.eligibility.test.ts (21 fixture tests, one per trigger and dedupe pair, pushing and not pushing, plus a category-SQL check)"
        status: pass
    human_judgment: false
  - id: D3
    description: "D-27: a violation with fine_id and no voided_at pushes; a warning, a voided record, fine receipts, fine adjustments and lost-book charges do not"
    requirement: SRV-07
    verification:
      - kind: integration
        ref: "phone-push.eligibility.test.ts#a violation that carries a fine pushes \"fine\" (D-27) and #a warning with no fine, and a voided record, stay in-app only (D-27)"
        status: pass
    human_judgment: false
  - id: D4
    description: "Clearance: granted Cleared, granted Not Cleared and revoked each push one {type:clearance, count:1} with no status text; the staff:clearance-override copy and an unknown event push nothing"
    requirement: SRV-07
    verification:
      - kind: integration
        ref: "phone-push.eligibility.test.ts (four clearance tests, T-10-48)"
        status: pass
    human_judgment: false
  - id: D5
    description: "D-06: a queued overdue reminder created after registration pushes once the real publishQueuedOverdueReminders releases it; one created before registration never pushes; both hold under SET TIME ZONE 'Asia/Manila'"
    requirement: SRV-07
    verification:
      - kind: integration
        ref: "phone-push.eligibility.test.ts#a queued overdue reminder created after registration ... and #created before registration ... and #the registration comparison holds when the database session runs in Asia/Manila"
        status: pass
    human_judgment: false
  - id: D6
    description: "At most two sends per phone per run (D-29), at most PHONE_PUSH_DEVICE_CAP phones per run with the rest next run, at most PHONE_PUSH_CONCURRENCY in flight, no new send after PHONE_PUSH_BUDGET_MS and unsent rows due again at once"
    requirement: SRV-09
    verification:
      - kind: integration
        ref: "phone-push.eligibility.test.ts (four cap tests) and phone-push.rules.test.ts#groupForSend (six tests)"
        status: pass
    human_judgment: false

duration: 100min
completed: 2026-11-28
status: complete
---

# Phase 10 Plan 06: Categories, quiet hours and run caps Summary

**`phone-push` now pushes exactly the D-01 set (with D-27's fine rule), holds everything from 21:00 to 07:00 Manila and releases it as one combined push per kind at 07:00, and a run is capped at 200 phones, 8 sends in flight and 30 seconds.**

## Accomplishments

- **Tracer (Task 1):** reminders created at 22:00 Manila stay queued through 22:00, 23:30 and 06:59 (`held` counts them, nothing is sent); a row deleted at 06:00 is Dropped at the 07:00 run, which sends one `{type:'updates', count:'2'}`; the next run sends nothing. Mutation check: disabling the `isQuietHour` branch makes this test fail. The tracer also carried the claim rewrite and send loop (caps), because the quiet-hours return and the claim share one function.
- **Categories (Task 2):** `PHONE_PUSH_CATEGORY_SQL` maps announcement, `reservation_ready`, `due_soon`, `overdue`, `fine`, `clearance` and `print_ready` from `trigger_type`, `source_type` and anchored `dedupe_key` shapes. 21 fixture tests pin what pushes and what must not.
- **Rules and caps (Task 3):** 12 pure tests for `manilaHour`, `isQuietHour` and `groupForSend`; four PGlite tests for the 200-phone cap (200 then 5), the 8-in-flight peak, the time budget with put-back rows, and two sends for a fine plus two announcements. `docs/mobile-push.md` carries the category table, combining rule, quiet hours and caps.

## Task Commits

| Task | Name | Commit | Repo |
| ---- | ---- | ------ | ---- |
| 1 | Tracer: reminders created at 22:00 Manila wait and leave at 07:00 as one combined push | `988befb` | StiOrmocLibrary-push, feat/phone-push |
| 2 | One fixture per trigger and dedupe pair, D-27 fine rule | `3a2eaa0` | same |
| 3 | Pure rule tests, run-cap tests, docs | `9316a43` | same |

Tracer gate: Task 1's verify passed (26 of 26 across the eligibility, base and lifecycle suites) and the full tracer test was re-run in Tasks 2 and 3, so the expansion was safe (`⚡ Tracer verified end-to-end`).

## Notes required by the orchestrator

- **origin/main drift (087/088) checked, no difference for D-27.** A violation that carries a fine is still detected the same way: `conduct.service.ts` inserts the notification as trigger `Fine`, source `Fine`, dedupe `conduct:<incident_id>:recorded`, and `conduct_incidents.fine_id` is non-null exactly when `action = 'Fine issued'` (the CHECK from 056 stays in 088). 088 only widens the warning labels to `Warning N`, which still have `fine_id` NULL. 087 and 088 touch `violation_settings` and `violation_categories`, nothing the push reads. A fined incident cannot be voided by the service (it answers 409), so `voided_at IS NULL` is a defensive clause, and the fixture inserts a voided fined row directly to pin it.
- **`held`** is now real: during quiet hours it is the number of Pending rows for live phones with a still-visible notice. Outside quiet hours it is `0`; rows left for the next run by the budget are not "held".
- **`deliver(now, elapsed)`** gained an optional second parameter (a clock that returns milliseconds since the run started, default based on `Date.now`) so tests can pass the budget.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Existing phone-push tests depended on the real clock**
- **Found during:** Task 1 (the run started at 20:57 Manila, three minutes before quiet hours)
- **Issue:** the older suites called `deliver(Date.now() + n minutes)`, which started failing the moment the real hour entered 21:00 to 07:00 Manila
- **Fix:** helper `daytime(minutes)` returns a moment that is never quiet (now between 07:00 and 15:30 Manila, otherwise the next 07:00) and is never more than 16 hours ahead of the database clock, so the 24-hour lookback holds; the two older suites use it. The retry-backoff test now steps 60 minutes per run instead of 1000 so five runs stay inside daytime.
- **Files modified:** phone-push.test.helper.ts, phone-push.test.ts, phone-push.lifecycle.test.ts
- **Commit:** `988befb`

**2. [Rule 1 - Bug] The API's case-insensitive search guard rejects a bare LIKE**
- **Found during:** Task 3 full-suite run (`src/modules/search-case-insensitive.test.ts`)
- **Fix:** the category SQL uses `ILIKE`. Dedupe keys are fixed lowercase strings, so behavior is the same.
- **Commit:** `9316a43`. Commits `988befb` and `3a2eaa0` are therefore not individually green for that one guard test.

### Plan additions and clarifications

- **Legacy reservation row stays in-app only.** `notification.worker.ts` also writes `reservation:<id>:ready_for_pickup` (trigger `Reservation Arrival`, source `Reservation`) for the same reservation as `book-request:<id>:ready_for_pickup`. The plan and RESEARCH name only the `book-request:` key, so only it pushes; pushing both would buzz twice. A fixture pins it.
- **Claim restructured.** The old `CLAIM_LIMIT = 100` row cap is gone: a combined push needs all of a phone's rows, so the claim now locks up to `PHONE_PUSH_DEVICE_CAP` phones and takes all their due rows. This landed in Task 1's commit with the quiet-hours return (one function); Task 3 adds the tests and docs.
- **Helper DDL** gained `conduct_incidents` and `borrow_transactions` (only the columns read), so the real `publishQueuedOverdueReminders` runs in the D-06 fixtures instead of a hand-made UPDATE.
- The reservation match uses a regex with `{0,1}` because a `?` inside the CASE is read by the SQL layer as a placeholder, and a test asserts the CASE has none.

## Issues Encountered

- Full server suite (`npm test` in `apps/api`): 1312 tests; the only failures are the four known baseline ones (attendance confirmation, paper pricing, printing cash, printing deferred), confirmed by running those four files alone (4 of 10 fail, same names). `npm run typecheck` (api and web) clean.
- `git diff origin/main` lists no change to `notification.worker.ts`, `web-push.ts`, `overdue-email.worker.ts`, `book-request-email.worker.ts` or `apps/api/package.json`. No package added.
- No real FCM, database or deploy was touched; nothing pushed. The app repo was not touched by this plan apart from this SUMMARY and the planning state files.

## Known Stubs

None.

## User Setup Required

None.

## Threat Flags

None beyond the plan's threat model (T-10-26 to T-10-29, T-10-48, T-10-SC). Mitigations in place: only the category code and count leave the server and no message text is read into the payload (T-10-26); device, concurrency and 30 s caps with unsent rows back to due (T-10-27); claim-time drop of rows deleted, expired or unpublished (T-10-28); fine rule pinned by warning, voided, receipt, adjustment and lost-book fixtures (T-10-29); clearance anchored to `clearance-override:` with event granted or revoked, staff copy fixture (T-10-48); no package added (T-10-SC).

## Notes for John

- The enqueue query now reads `conduct_incidents` (migration 056, already on `main`), so the job needs that table to exist, as it does today.
- `PHONE_PUSH_DEVICE_CAP`, `PHONE_PUSH_CONCURRENCY` and `PHONE_PUSH_BUDGET_MS` are named constants in `phone-push.rules.ts` if other values suit production better; the 7 AM wave of about 700 phones drains in four one-minute runs.
- Quiet hours are judged when the job runs. A push that FCM rejected at 20:58 and is retried at 21:03 waits until 07:00.

## Next Phase Readiness

10-08 can document the category table, quiet hours and caps from `docs/mobile-push.md` (already written in the work doc). `ScheduledJobsPanel.tsx` still has no label for `phone-push` (noted in 10-01).

## Self-Check: PASSED

- `phone-push.eligibility.test.ts`, `phone-push.rules.test.ts`, `phone-push.rules.ts` and `phone-push.ts` exist in the server worktree; commits `988befb`, `3a2eaa0`, `9316a43` are on `feat/phone-push`; worktree status clean.
