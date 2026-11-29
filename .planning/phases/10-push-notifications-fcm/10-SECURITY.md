---
phase: "10"
slug: "push-notifications-fcm"
status: verified
# threats_open = count of OPEN threats at or above workflow.security_block_on severity (the blocking gate)
threats_open: 0
asvs_level: 1
created: "2026-11-29"
---

# Phase 10 — Security

> Per-phase security contract: threat register, accepted risks, and audit trail.
> Path keys: `A/` = app `app/src/main/java/`, `AT/` = app `app/src/test/java/com/example/stismartlib/`, `S/` = server `apps/api/src/modules/notifications/`, `SR/` = server repo root (StiOrmocLibrary `feat/phone-push`, PR JohnBazty/StiOrmocLibrary#48). Line numbers as of app HEAD after the review fixes and server 6397326.

---

## Trust Boundaries

| Boundary | Description | Data Crossing |
|----------|-------------|---------------|
| phone -> GET/PUT/DELETE /api/v1/notifications/push/phone | Authenticated caller, untrusted input; acts only on the caller's own account | FCM installation id, bearer JWT (session id, auth_version from the token) |
| API -> oauth2.googleapis.com / fcm.googleapis.com | Service-account assertion and push id leave the server; replies are untrusted | RS256 assertion, access token, FID, `{type,count}` |
| API -> Postgres (phone_push_* tables) | Registration and delivery rows; Supabase anon/authenticated must not read them | account_id, fcm_id, session_id, delivery state |
| notifications table -> push audience | Rows written by many modules decide who is pushed | category code only |
| session lifecycle -> push eligibility | Revoked/replaced session or ended semester must stop delivery | revoked_at, auth_version, account/user status, remembered_until |
| Google FCM -> phone (LibraryMessagingService) | Data-only payload from the network; its text is never shown | `type`, `count` |
| FCM -> shared phone / phone with no stored session | A push names no account; the phone decides whether to show it | `type`, `count` |
| notification -> lock screen | Anyone holding the locked phone | fixed category title, or the public text |
| sign-out -> server | The old bearer is used once more after local data is gone | old bearer, refresh token |
| onRegistered (Firebase thread) -> repository | Callback can arrive any time, including during an account switch | FID |
| other apps -> exported MainActivity / notification tap -> navigation | Any app can send `open_notifications`; a tap must not bypass sign-in | boolean extra |
| app repo / server PR -> public GitHub | Firebase config, keys, FIDs and student data must not be published | google-services.json, PR body, notes |
| agent -> Ethan's dirty tree / server clone / live DB | Agent work must not include his edits or touch a live database | git index, migrations |

---

## Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation | Status |
|-----------|----------|-----------|----------|-------------|------------|--------|
| T-10-01 | Info disclosure | phone-push ENQUEUE | high | mitigate | Ownership join `n.user_id=u.user_id` (`S/phone-push.ts:30`) at enqueue and claim; payload only `{type,count}` (`S/fcm-sender.ts:108`); exact-body test `S/phone-push.test.ts` | closed |
| T-10-02 | Spoofing | register() | medium | mitigate | JWT guard (`SR/apps/api/src/app.js:177`); identity from `response.locals.authenticatedUser`; 409 without session id; `S/phone-push.routes.test.ts` | closed |
| T-10-03 | Tampering | register input id | medium | mitigate | `validPhonePushId` (`S/phone-push.rules.ts:22`) before any SQL; parameterized SQL | closed |
| T-10-04 | Info disclosure | fcm-sender credentials | high | mitigate | Key from env only (`S/fcm-sender.ts:21-29`); no logging; fixed hosts; generic errors; per-run test keys | closed |
| T-10-05 | Info disclosure | phone_push_* tables | high | mitigate | `SR/database/supabase/089_phone_push.sql:32-35` RLS on, REVOKE ALL from PUBLIC/anon/authenticated; test in `phone-push.test.ts` | closed |
| T-10-06 | Repudiation | live DB / server clone | high | mitigate | Work only in worktree `feat/phone-push`; migration header "not applied"; no package change | closed |
| T-10-SC/01 | Tampering | npm | high | mitigate | No `package.json`/lockfile change a8641bd..HEAD | closed |
| T-10-07 | Tampering | parsePush | medium | mitigate | `A/push/PushMessage.kt:17-21` trim/cap type, clamp count 1..999; fixed title table; `AT/PushMessageTest.kt` | closed |
| T-10-08 | Info disclosure | lock screen | medium | mitigate | `A/push/PushNotifier.kt` channel + notification VISIBILITY_PRIVATE, public version "STI Library: new update" (D-31) | closed |
| T-10-09 | Info disclosure | google-services.json | medium | mitigate | `app/.gitignore`; untracked; plugin applied only if file exists (`app/build.gradle.kts`) | closed |
| T-10-10 | EoP | LibraryMessagingService | low | mitigate | Service `exported="false"`, MESSAGING_EVENT filter only | closed |
| T-10-SC/02 | Tampering | Gradle | medium | mitigate | firebase-bom 35.2.0, play-services-base 18.9.0, google-services 4.6.0 pinned in `gradle/libs.versions.toml` | closed |
| T-10-11 | Info disclosure | fcm-sender errors/results | high | mitigate | Generic errors, reply body never stored; `fcm-sender.test.ts` asserts no id/token/key/email | closed |
| T-10-12 | DoS | mass retire | high | mitigate | Retire only on `DEAD_PHONE_REASONS`; 400 fails delivery, keeps phone; tests in `phone-push.test.ts` | closed |
| T-10-13 | Spoofing | OAuth token reuse | low | mitigate | Closure-held token, 5-min early refresh, dropped on 401 | closed |
| T-10-14 | Tampering | provider responses | low | mitigate | 16 KB cap destroys request; 4 s idle + 10 s total timeout; fixed hosts; no redirects | closed |
| T-10-15 | Info disclosure | spike script | medium | mitigate | `SR/apps/api/scripts/send-test-phone-push.ts` reads key/id from files, prints status only | closed |
| T-10-SC/03 | Tampering | npm | high | mitigate | No package change | closed |
| T-10-16 | Info disclosure | shared phone rebind | high | mitigate | Rebind deletes old account's Pending rows, resets registered_at; `lifecycle.test.ts` | closed |
| T-10-17 | EoP | lost/replaced phone | high | mitigate | `LIVE_DEVICE_SQL` (revoked_at, auth_version, account/user status, remembered_until, D-32 semester); sweep; `lifecycle.test.ts` | closed |
| T-10-18 | Tampering | DELETE /push/phone | medium | mitigate | Keyed by `identity.accountId`; `routes.test.ts` | closed |
| T-10-19 | DoS | idle phones silenced | medium | mitigate | No `last_activity_at` in push liveness; idle test passes | closed |
| T-10-20 | Spoofing | registering a victim's id | low | accept | AR-01 | closed |
| T-10-SC/04 | Tampering | npm | high | mitigate | No package change | closed |
| T-10-21 | Info disclosure | late PUT after account switch | high | mitigate | `A/data/PushRepository.kt` re-checks `isStillSignedInAs` before PUT inside `auth.tracked`; `AT/PushRepositoryTest.kt` | closed |
| T-10-22 | DoS | PUT failure ending session | medium | mitigate | Failures only set an error; tests assert no session end | closed |
| T-10-23 | Info disclosure | per-account choice store | low | accept | AR-02 | closed |
| T-10-24 | Info disclosure | spike key and FID | high | mitigate | Key by path only, FID in deleted scratch files; no key/FID patterns in the diff | closed |
| T-10-25 | Spoofing | consent before contacting Google | medium | mitigate | Auto-init off; `client.register()` only after enable() or a stored Yes | closed |
| T-10-SC/05 | Tampering | Gradle | medium | mitigate | No dependency change after 39eb6f7 | closed |
| T-10-26 | Info disclosure | category mapping | medium | mitigate | No message_title/body in push files; only the CASE code leaves the server | closed |
| T-10-27 | DoS | 7 AM wave | medium | mitigate | Caps 200 phones / 8 in flight / 30 s; unsent rows due again; tests | closed |
| T-10-28 | Tampering | stale held pushes | low | mitigate | `DROP_STALE_SQL` and claim re-check | closed |
| T-10-29 | Repudiation | "New fine" audience | low | mitigate | Fine rule requires `fine_id IS NOT NULL AND voided_at IS NULL` (D-27); fixtures | closed |
| T-10-48 | Info disclosure | clearance staff copy | low | mitigate | Anchored `'clearance-override:%:granted'/'…:revoked'`; staff copy fixture | closed |
| T-10-SC/06 | Tampering | npm | high | mitigate | No package change, no date library | closed |
| T-10-30 | DoS | availability check ending sessions | medium | mitigate | Every exception maps to Hidden; `AT/PushAvailabilityTest.kt` asserts session stays | closed |
| T-10-31 | Spoofing | push without consent | medium | mitigate | Same card on all SDKs; never re-ask (`A/push/PushPolicy.kt`); auto-init off; `PushPolicyTest.kt` | closed |
| T-10-32 | EoP | debug availability in release | medium | mitigate | `PUSH_DEBUG_AVAILABLE` false in release; only debug reads `push.debugAvailable`; release test | closed |
| T-10-33 | Tampering | Ethan's dashboard edits | high | mitigate | Committed hunks are only the call-site lines (6bc63b8: 2, 1c6cb2d: 1); his edits remain uncommitted | closed |
| T-10-SC/07 | Tampering | Gradle | medium | mitigate | 6bc63b8 changes only a buildConfig field | closed |
| T-10-34 | DoS | /api/health after code-first deploy | high | mitigate | Tables required only when `mobilePushEnabled()`; dark-deploy test without 089 | closed |
| T-10-35 | Repudiation | push/PR/migration/deploy | high | mitigate | Deploy order in 10-SERVER-PR.md; PR #48 opened by Ethan; migration/secrets/flag left to John | closed |
| T-10-36 | Info disclosure | PR body and note | medium | mitigate | No `@`, keys or FIDs in 10-SERVER-PR.md, FOR-JOHN note, mobile-push.md | closed |
| T-10-37 | Tampering | review gaps | medium | mitigate | Inline reviews plus one independent security review with 3 fixes (server 3605062) | closed |
| T-10-SC/08 | Tampering | npm | high | mitigate | No package change across the branch | closed |
| T-10-38 | Info disclosure | shared phone after sign-out | high | mitigate | `A/data/AuthSessionRepository.kt` logout: local clear -> DELETE with captured bearer -> revoke -> FCM unregister (guarded by fcmLock); `AT/PushSignOutTest.kt` | closed |
| T-10-39 | Info disclosure | late onRegistered | high | mitigate | `canRegister` (account, stored Yes, availability) re-run before PUT in `auth.tracked`; `AT/PushRegistrationGuardTest.kt` | closed |
| T-10-40 | DoS | sign-out blocked by network | medium | mitigate | `endLocalSession()` first; `bestEffort` swallows failures; test | closed |
| T-10-41 | EoP | DELETE reply ending next session | medium | mitigate | Explicit header, `Response<Unit>` never unwrapped, refresh skipped; test covers 500/401/offline | closed |
| T-10-42 | Info disclosure | alert to wrong student / after sign-out | medium | mitigate | `pushDisplayFor` drops first (D-30); sign-out cancels the tray; tests | closed |
| T-10-SC/09 | Tampering | Gradle | medium | mitigate | No dependency change | closed |
| T-10-43 | Spoofing | open_notifications extra | low | accept | AR-03 | closed |
| T-10-44 | EoP | tap while signed out | medium | mitigate | Only consumer `PushOpenEffect` exists after sign-in; Recents replay guarded (`MainActivity.kt`) | closed |
| T-10-45 | Tampering | PendingIntent hijack | medium | mitigate | Explicit intent, FLAG_IMMUTABLE, request code per channel | closed |
| T-10-SC/10 | Tampering | Gradle | medium | mitigate | No dependency change | closed |
| T-10-46 | DoS | onMessageReceived work | low | mitigate | `refreshNotificationsInBackground()` on its own scope; `AT/PushBackgroundRefreshTest.kt` | closed |
| T-10-47 | Info disclosure | foreground refresh while signed out | low | mitigate | Drop branch before foreground branch; test | closed |
| T-10-SC/11 | Tampering | Gradle | medium | mitigate | No dependency change | closed |

*Status: open · closed · open — below high threshold (non-blocking)*
*Severity: critical > high > medium > low — only open threats at or above workflow.security_block_on count toward threats_open*
*Disposition: mitigate (implementation required) · accept (documented risk) · transfer (third-party)*

---

## Accepted Risks Log

| Risk ID | Threat Ref | Rationale | Accepted By | Date |
|---------|------------|-----------|-------------|------|
| AR-01 | T-10-20 | FCM ids are device-generated and high-entropy, no proof of possession; payload is type/count only, so the worst case is a wrong count on the attacker's own binding | Plan 10-04; Ethan (review M2) | 2026-11-28 |
| AR-02 | T-10-23 | `smartlib_push` holds only a yes/no per account id, no personal data; backups off (`allowBackup="false"`) | Plan 10-05; Ethan via D-14 | 2026-11-24 |
| AR-03 | T-10-43 | The extra only opens the signed-in student's own Notifications list; sign-in still comes first | Plan 10-10 | 2026-11-24 |
| AR-04 | T-10-19 / T-10-17 residual | An idle-expired but unrevoked session keeps receiving type/count pushes until revoke, password change, deactivation or takeover; same student | Ethan (review M1) | 2026-11-28 |
| AR-05 | T-10-38 residual | An offline or killed sign-out leaves the server session live until it expires; the app still drops pushes while signed out (D-30) | Ethan (review fixes WR-01) | 2026-11-29 |
| AR-06 | T-10-42 residual | WR-02 limit: if the next account chose No/Unset, the phone stays FCM-registered with no server row; nothing is sent and D-30 drops strays | Ethan (review fixes WR-02) | 2026-11-29 |
| AR-07 | T-10-08 residual | Lock screen follows the phone's setting; with "show all content" the safe category title is visible | Ethan via D-31 | 2026-11-28 |
| AR-08 | T-10-17 availability | Until PR #39 deploys, a web sign-in ends phone push until the next phone sign-in | Ethan via D-24 | 2026-11-24 |
| AR-09 | none (D-35 "not now") | No rate limit on PUT/DELETE `/push/phone`, no cleanup of finished deliveries, ILIKE instead of anchored regex (server-generated keys) | Ethan via D-35 | 2026-11-29 |

Not yet proven (non-blocking): Android API key package/SHA-1 restriction deferred to Phase 6; John confirms DB role grants vs `service_role`; the server half of E7 and E1 against a real 200 wait on John's deploy; a very narrow window where a register PUT could carry the next account's bearer (binds to the account actually signed in; D-30 and type/count payload mean nothing leaks).

---

## Security Audit 2026-11-29

| Metric | Count |
|--------|-------|
| Threats found | 59 |
| Closed | 59 |
| Open | 0 |

Auditor: gsd-security-auditor (independent agent), ASVS L1, block_on high. Register built from the 11 plans' threat models (T-10-01..T-10-48 plus T-10-SC per plan). Verdict: SECURED.
