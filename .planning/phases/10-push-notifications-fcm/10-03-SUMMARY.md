---
phase: 10-push-notifications-fcm
plan: 03
subsystem: api
tags: [fcm, push, oauth, pglite, node-crypto]

requires:
  - phase: 10-push-notifications-fcm
    provides: 10-01 tracer (phone-push job, data-only RS256-signed FCM sender, migration 089)
provides:
  - FCM sender with in-memory access-token cache, one retry on 401, FCM error reason parsing, shared fcmSend instance
  - deliver() result table that retires only truly dead phones
  - scripts/send-test-phone-push.ts manual spike sender for plan 10-05
affects: [10-04, 10-05, 10-06, 10-08]

actuals:
  tokens: 8000   # chars/4 over git diff 6a8ead6..HEAD in the server worktree (31846 chars)
  tasks: 3
  commits: 3   # server repo (feat/phone-push): git rev-list --count 6a8ead6..HEAD; the app repo got no production commit from this plan
plan_head_before: 6a8ead66bc96c5694eda2c4b936a07bbec474086   # server worktree HEAD before Task 1
plan_head_after: 6a57af9f4607e5ba89baac1a1a239c51c7eff6bd    # server worktree HEAD after Task 3

tech-stack:
  added: []
  patterns:
    - "Only FCM reasons UNREGISTERED and SENDER_ID_MISMATCH retire a phone; a bare 404 or a 400 never does (a config mistake cannot wipe registrations)"
    - "Sender closure holds {token, expiresAt} and one in-flight promise; cleared via .finally so a synchronous signing failure cannot leave a rejected promise cached"

key-files:
  created:
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/fcm-sender.test.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/scripts/send-test-phone-push.ts
  modified:
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/fcm-sender.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/phone-push.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/src/modules/notifications/phone-push.test.ts
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/apps/api/.env.example
    - C:/Users/Ethan/Documents/github/StiOrmocLibrary-push/docs/mobile-push.md

key-decisions:
  - "A failed OAuth exchange (non-200, no token, unparseable body) still returns {code:503}, so it is retried and never retired; a thrown transport or signing error becomes the generic 'FCM token request failed' or 'FCM send failed'"
  - "Any 400 marks the delivery Failed without retiring or retrying (plan discretion); a 400 on the fid field itself would otherwise deactivate every phone"
  - "Response reads capped at 16 KB (was 64 KB)"

patterns-established:
  - "deliver() maps {code, reason} per device: 2xx Accepted; UNREGISTERED or SENDER_ID_MISMATCH Retired plus device inactive; 400 Failed; everything else Pending with backoff, Failed at attempt 5"

requirements-completed: [SRV-10]

coverage:
  - id: D1
    description: "FCM 404 UNREGISTERED retires the phone and its delivery; nothing is enqueued for it afterwards; 403 SENDER_ID_MISMATCH retires too"
    requirement: SRV-10
    verification:
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.test.ts#FCM 404 UNREGISTERED retires the phone and its delivery, and nothing is enqueued for it afterwards"
        status: pass
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.test.ts#403 SENDER_ID_MISMATCH retires the phone like UNREGISTERED does"
        status: pass
    human_judgment: false
  - id: D2
    description: "A 404 without UNREGISTERED and a 400 never retire a phone; 400 fails the delivery, 404 keeps it Pending with backoff"
    requirement: SRV-10
    verification:
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.test.ts#400 INVALID_ARGUMENT fails the delivery without retiring the phone (T-10-12)"
        status: pass
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.test.ts#404 NOT_FOUND without UNREGISTERED (a wrong project id) retries and never retires the phone (T-10-12)"
        status: pass
    human_judgment: false
  - id: D3
    description: "429, 500, 503 and a throwing send stay Pending with backoff and become Failed on the fifth attempt"
    requirement: SRV-10
    verification:
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.test.ts#429, 500 and 503 leave the delivery Pending with backoff, and the fifth failed attempt makes it Failed"
        status: pass
    human_judgment: false
  - id: D4
    description: "Two sends within an hour make one token request; a send 56 minutes later makes a new one; concurrent first sends share one request; a failed exchange is not cached"
    requirement: SRV-10
    verification:
      - kind: unit
        ref: "apps/api/src/modules/notifications/fcm-sender.test.ts#two sends within the token lifetime make one token request; a send 56 minutes later makes a new one"
        status: pass
      - kind: unit
        ref: "apps/api/src/modules/notifications/fcm-sender.test.ts#two concurrent first sends share one in-flight token request"
        status: pass
      - kind: unit
        ref: "apps/api/src/modules/notifications/fcm-sender.test.ts#a failed token request is not cached: it reports 503 and the next send asks again"
        status: pass
    human_judgment: false
  - id: D5
    description: "A 401 from messages:send drops the cached token and retries once; a second 401 is returned with no third attempt"
    requirement: SRV-10
    verification:
      - kind: unit
        ref: "apps/api/src/modules/notifications/fcm-sender.test.ts#a 401 drops the cached token and retries once; a second 401 is returned without a third attempt"
        status: pass
    human_judgment: false
  - id: D6
    description: "No thrown error, job result or return value contains the push id, access token, private key or account email"
    requirement: SRV-10
    verification:
      - kind: unit
        ref: "apps/api/src/modules/notifications/fcm-sender.test.ts#thrown errors and returned values never carry the id, the access token, the key or the account email"
        status: pass
      - kind: integration
        ref: "apps/api/src/modules/notifications/phone-push.test.ts#a send that throws is retried like a 503, and the result carries no secret"
        status: pass
    human_judgment: false
  - id: D7
    description: "send-test-phone-push.ts without inputs exits 1 with a usage line holding no env value; with inputs it prints only 'FCM status <code> <reason or ok>'"
    requirement: SRV-10
    verification:
      - kind: other
        ref: "env -u FCM_PROJECT_ID -u FCM_SERVICE_ACCOUNT_FILE node apps/api/scripts/send-test-phone-push.ts -> exit 1, 'Usage: ...'"
        status: pass
    human_judgment: true

duration: 40min
completed: 2026-11-25
status: complete
---

# Phase 10 Plan 03: FCM reply handling Summary

**The FCM sender now reuses its OAuth token for an hour, retries once on 401, and only retires a phone when FCM says `UNREGISTERED` or `SENDER_ID_MISMATCH`; a wrong project id or a bad request can never deactivate registrations. A one-command spike sender is ready for plan 10-05.**

## Accomplishments

- `fcm-sender.ts`: access token cached in the sender closure until 5 minutes before `expires_in`, one shared in-flight request, failures not cached; 401 drops the token and retries once; `send()` returns `{code, reason}` where `reason` is the first `details[].errorCode` of FCM's error JSON (`fcmReason`); generic `FCM token request failed` / `FCM send failed` errors; response reads capped at 16 KB; `fcmSend` shared instance is now the default sender of `createPhonePush`.
- `phone-push.ts`: per-device mapping of the FCM reply (table in `docs/mobile-push.md`). Results stay counts only.
- `scripts/send-test-phone-push.ts`: reads the key from `FCM_SERVICE_ACCOUNT_FILE` and the push id from `--id-file`, sends once through `createFcmSender`, prints only `FCM status <code> <reason or ok>`; no database, no value ever printed. Exits 1 with the usage line when inputs are missing or invalid.
- `.env.example` gets `MOBILE_PUSH_ENABLED=false`, `FCM_PROJECT_ID=`, `FCM_SERVICE_ACCOUNT_JSON=`; `docs/mobile-push.md` ticks 10-03 and documents the reply table and script.
- Tests: 8 sender tests plus 6 new deliver() tests; phone-push and fcm-sender files report 20 of 20 passing. `npm run typecheck` (api and web) clean; `package.json` and the lockfile are untouched.

## Task Commits

| Task | Name | Commit | Repo |
| ---- | ---- | ------ | ---- |
| 1 | Tracer: dead phone retired end to end | `a9b6a4c` | StiOrmocLibrary-push, feat/phone-push |
| 2 | Token cache, 401 retry, error table, no-secret errors | `8e71878` | same |
| 3 | Manual spike sender, env example, work doc | `6a57af9` | same |

Tracer gate: Task 1's verify passed and was re-run as part of Tasks 2 and 3 (20 of 20, then the full suite), so the expansion was safe (`⚡ Tracer verified end-to-end`).

## Deviations from Plan

- **Orchestrator-directed: migration number.** `.env.example` says `Requires 089_phone_push.sql` (the plan text says 087; 087 and 088 were taken on origin/main).
- **[Rule 1 - Bug caught while writing] In-flight promise cleanup.** A first draft cleared `inFlight` in a `finally` inside the async function; a synchronous failure (unreadable private key) would have run that before the assignment and cached a rejected promise forever. Cleared with `.finally()` on the outside instead; covered by the "not a key" case in the no-secret test.
- A 400 fails the delivery whatever the reason (plan: "400 INVALID_ARGUMENT"); a 400 with no readable reason is treated the same, since it says nothing about the phone.
- The delivery update for a retired phone targets the claimed rows only. A second, same-run group for the same phone (announcement vs reminders) is still sent once more; its answer is also a retire or a harmless no-op, and the phone is inactive from the first answer so nothing is claimed later. Other Pending rows of that phone stay Pending but are never claimed again.

## Issues Encountered

- Full server suite (`npm test` in `apps/api`): 1250 tests, 1246 pass, **4 fail**, the known baseline from 10-01 (attendance confirmation, paper pricing, printing cash, printing deferred). No new failure.
- The spike script's success path (a real send) was not run: it needs a real key and id, which is plan 10-05's human step. Only the missing-input and bad-input exits were exercised.
- Mutation check was not repeated for the new tests; the 404-without-reason and 400 tests would fail if the retire condition were widened (they assert `active` stays true).

## Known Stubs

None.

## User Setup Required

None for this plan. Plan 10-05 needs the service-account key file and the phone's id in a file, both outside any repo.

## Threat Flags

None beyond the plan's threat model (T-10-11 to T-10-15, T-10-SC). Mitigations in place: generic error strings and a leak test (T-10-11), retire only on the two dead-phone reasons with tests pinning 404 and 400 (T-10-12), token only in process memory and dropped on 401 (T-10-13), 16 KB capped parsed-in-try responses over fixed hosts with a 4-second timeout (T-10-14), script reads key and id from files and prints status only (T-10-15), no dependency added (T-10-SC).

## Next Phase Readiness

Plan 10-05 can run `send-test-phone-push.ts` (usage in `docs/mobile-push.md`). Plans 10-04 and 10-06 build on `deliver()` as it now stands; the held counter is still always 0 until quiet hours land.

## Self-Check: PASSED

- `fcm-sender.test.ts` and `send-test-phone-push.ts` exist in the server worktree; commits `a9b6a4c`, `8e71878`, `6a57af9` are on `feat/phone-push`; worktree status clean.
