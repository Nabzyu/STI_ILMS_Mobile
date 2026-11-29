---
phase: 10-push-notifications-fcm
verified: 2026-11-29T03:00:00Z
status: human_needed
score: 22/22 requirements verified in code; 0 failed; 3 review-fix behaviors present but not exercised
covered_files:
  - ".planning/phases/10-push-notifications-fcm/10-01-PLAN.md"
  - ".planning/phases/10-push-notifications-fcm/10-01-SUMMARY.md"
  - ".planning/phases/10-push-notifications-fcm/10-02-PLAN.md"
  - ".planning/phases/10-push-notifications-fcm/10-02-SUMMARY.md"
  - ".planning/phases/10-push-notifications-fcm/10-03-PLAN.md"
  - ".planning/phases/10-push-notifications-fcm/10-03-SUMMARY.md"
  - ".planning/phases/10-push-notifications-fcm/10-04-PLAN.md"
  - ".planning/phases/10-push-notifications-fcm/10-04-SUMMARY.md"
  - ".planning/phases/10-push-notifications-fcm/10-05-PLAN.md"
  - ".planning/phases/10-push-notifications-fcm/10-05-SUMMARY.md"
  - ".planning/phases/10-push-notifications-fcm/10-06-PLAN.md"
  - ".planning/phases/10-push-notifications-fcm/10-06-SUMMARY.md"
  - ".planning/phases/10-push-notifications-fcm/10-07-PLAN.md"
  - ".planning/phases/10-push-notifications-fcm/10-07-SUMMARY.md"
  - ".planning/phases/10-push-notifications-fcm/10-08-PLAN.md"
  - ".planning/phases/10-push-notifications-fcm/10-08-SUMMARY.md"
  - ".planning/phases/10-push-notifications-fcm/10-09-PLAN.md"
  - ".planning/phases/10-push-notifications-fcm/10-09-SUMMARY.md"
  - ".planning/phases/10-push-notifications-fcm/10-10-PLAN.md"
  - ".planning/phases/10-push-notifications-fcm/10-10-SUMMARY.md"
  - ".planning/phases/10-push-notifications-fcm/10-11-PLAN.md"
  - ".planning/phases/10-push-notifications-fcm/10-11-SUMMARY.md"
  - "app/build.gradle.kts"
  - "app/src/main/AndroidManifest.xml"
  - "app/src/main/java/dashboard/PushOpenEffect.kt"
  - "app/src/main/java/dashboard/account/PhoneNotificationsRow.kt"
  - "app/src/main/java/dashboard/overview/PushOptInCard.kt"
  - "app/src/main/java/data/AuthSessionRepository.kt"
  - "app/src/main/java/data/LibraryRepository.kt"
  - "app/src/main/java/data/PushRepository.kt"
  - "app/src/main/java/push/LibraryMessagingService.kt"
  - "app/src/main/java/push/PushClient.kt"
  - "app/src/main/java/push/PushMessage.kt"
  - "app/src/main/java/push/PushNavigation.kt"
  - "app/src/main/java/push/PushNotifier.kt"
  - "app/src/main/java/push/PushPolicy.kt"
  - "app/src/main/java/push/PushPreferences.kt"
  - "gradle/libs.versions.toml"
covered_digest: "v4:sha256:3ccac9bccf3db7a3742df663af7d5462c8d29b174b01d65bf10715686a88417a"
behavior_unverified: 3
overrides_applied: 0
behavior_unverified_items:
  - truth: "WR-05: reopening the app from Recents does not replay an old push tap (PSH-13)"
    test: "Tap a push so the app opens on Notifications, move to another screen, press Home, then reopen the app from Recents (task kept) and confirm it shows the screen it was on, not Notifications"
    expected: "Only a fresh tap opens Notifications; Recents reopen restores the last screen"
    why_human: "FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY and removeExtra live in MainActivity.onCreate/onNewIntent; no JVM test can exercise an Android launch flag"
  - truth: "IN-03: the opt-in card's Turn on error toast is not cancelled when the card leaves composition (PSH-04)"
    test: "On a debug build with the server failing the PUT (offline or push route 5xx), tap Turn on and watch for the toast"
    expected: "The toast 'Phone notifications could not be turned on. Try again later.' appears even though the card disappears"
    why_human: "The scope is now the dashboard destination's lifecycleScope; cancellation-on-recomposition cannot be reproduced on the JVM"
  - truth: "IN-04: the Profile switch shows off while Android blocks notifications, and re-reads on resume (PSH-05)"
    test: "With choice Yes, block the app's notifications in Android settings, return to Profile, check the switch, switch it on"
    expected: "Switch reads off after resume; switching on opens the app's notification settings page; after allowing and returning it reads on"
    why_human: "NotificationManagerCompat.areNotificationsEnabled and LifecycleResumeEffect need a real device"
coincidental_reliance_items: []
human_verification:
  - test: "Mark server PR #48 ready for review (JohnBazty/StiOrmocLibrary, branch feat/phone-push, head 6397326)"
    expected: "PR is no longer a draft (project rule since 2026-11-29, commit 198d04a); the title may drop '(draft for review)'. Nothing is merged, applied or deployed."
    why_human: "The PR was opened at 2026-11-29T01:55Z as a draft, 21 minutes before the rule change; only Ethan can change its state. This replaces the earlier 'Task 3 not done' status: the push and PR already exist."
  - test: "WR-05 Recents reopen does not replay an old push tap (see behavior_unverified_items)"
    expected: "Opens on the last screen, not Notifications"
    why_human: "Android launch flag, no JVM test"
  - test: "IN-03 Turn on error toast survives the card leaving (see behavior_unverified_items)"
    expected: "Toast is shown"
    why_human: "Lifecycle scope behavior, no JVM test"
  - test: "IN-04 Profile switch reads off while Android blocks notifications (see behavior_unverified_items)"
    expected: "Switch off, then settings page on tap"
    why_human: "System notification state, no JVM test"
  - test: "After John deploys: E1 against real production (card appears only on a real 200)"
    expected: "Card and switch appear only when GET /api/v1/notifications/push/phone answers 200; hidden on any other reply"
    why_human: "Needs John's migration 089, secrets and MOBILE_PUSH_ENABLED=true; not testable before deploy"
  - test: "After John deploys: server half of E7 (DELETE /push/phone leaves the row inactive; no push reaches a signed-out phone)"
    expected: "phone_push_devices.active=false after sign-out; a send after sign-out creates no notification on the phone"
    why_human: "Needs the deployed server and the flag"
---

# Phase 10: Push Notifications (FCM) Verification Report

**Phase Goal:** Students get phone notifications (reservation ready, due soon, overdue) through Firebase Cloud Messaging, even with the app closed. Server side (StiOrmocLibrary, PR for JohnBazty off main, independent of PR #39; migration only after his approval): device-token table, register/unregister endpoints, FCM sends from the existing cron jobs. App side: Firebase messaging, Android 13+ notification permission, token unregistered on sign-out so a shared phone never gets the previous account's notifications, safe lock-screen text with details loaded in the app.
**Verified:** 2026-11-29
**Status:** human_needed
**Re-verification:** No, initial verification

No requirement failed. The code, the migration and the tests exist and behave as the plans claim. Status is `human_needed` because three review fixes have no JVM test and were not re-checked on a device, one human step is still open (PR #48 is a draft), and two checks cannot run until John deploys.

## Correction to the briefing

The brief said plan 10-08 Task 3 (push the branch, open the PR) was not done. It is done: `git ls-remote origin feat/phone-push` shows 6397326 on JohnBazty/StiOrmocLibrary, and PR #48 is open (author Nabzyu, base `main`, head 6397326, created 2026-11-29T01:55Z, **isDraft: true**, 23 files). It was opened 21 minutes before commit 198d04a changed the rule to "ready for review". The one human step left is therefore "mark #48 ready for review", not "push and open". The orchestrator has since closed the bookkeeping (commit ecb4169): 10-08-SUMMARY frontmatter is `status: complete` with `requirements-completed: [SRV-04, SRV-11, SRV-12]` and a "Task 3: PR opened by Ethan" section recording PR #48; the human items are persisted in `10-UAT.md`. The older body text in 10-08-SUMMARY ("status is partial", "Awaiting: Task 3") is stale history, not a status.

## Goal Achievement

### Observable Truths (22 requirements, grouped by evidence)

| # | Requirement | Status | Evidence |
|---|-------------|--------|----------|
| 1 | SRV-04 migration, RLS on, no grants, idempotent, not required while flag off | VERIFIED | `database/supabase/089_phone_push.sql`: `CREATE TABLE/INDEX IF NOT EXISTS`, `ENABLE ROW LEVEL SECURITY` on both tables, `REVOKE ALL ... FROM PUBLIC,anon,authenticated` incl. sequences. `schema-readiness.ts` adds the two tables only under `mobilePushEnabled()`. PGlite tests "migration applies twice..." and `phone-push.darkdeploy.test.ts` pass. |
| 2 | SRV-05 flag, availability, register, unregister, session required | VERIFIED | `phone-push.ts`: `mobilePushEnabled()` is off unless `'true'`; `assertAvailable()` 404 `PHONE_PUSH_DISABLED` / 503 `PUSH_UNAVAILABLE`; `register` needs `identity.sessionId` (409) and a valid id (422). Routes `GET/PUT/DELETE /push/phone` mounted in `notifications.routes.ts`. `phone-push.routes.test.ts` passes. |
| 3 | SRV-06 one active phone, rebind drops old pending, sends stop with the session | VERIFIED | `register` transaction deactivates other phones, deletes Pending rows of a moved id, partial unique index `phone_push_one_active_per_account`. `LIVE_DEVICE_SQL` joins `library_login_sessions` (`revoked_at IS NULL`, `remembered_until`), account status and `auth_version`; `SWEEP_DEVICES_SQL` switches dead phones off. `phone-push.lifecycle.test.ts` passes. |
| 4 | SRV-07 only the D-01 set, D-27 fine rule, Student/Faculty, only created after registration | VERIFIED | `PHONE_PUSH_CATEGORY_SQL` (anchored `~` for reservation_ready, fine only when `conduct_incidents.fine_id IS NOT NULL`, staff copies excluded); `CREATED_AFTER_REGISTRATION_SQL` on `notification_timestamp`; D-32 semester rule; D-33 403 for other roles. `phone-push.eligibility.test.ts` passes. |
| 5 | SRV-08 quiet hours 21:00-07:00 Manila, re-checked at send time | VERIFIED | `isQuietHour`/`manilaHour` (UTC+8); `deliver()` returns `{held}` without claiming in quiet hours; `DROP_STALE_SQL` drops deleted/expired/unpublished rows after the hold. `phone-push.rules.test.ts` and eligibility tests pass. |
| 6 | SRV-09 at most two pushes per phone per run, with a count | VERIFIED | `deliver()` splits claimed rows into non-announcement and announcement parts per device; `groupForSend` returns `{type, count<=999}`, `updates` for mixed codes. Caps 200 phones / 8 in flight / 30 s. Tests pass. |
| 7 | SRV-10 FCM HTTP v1, no new dependency, data-only `{type,count}`, dead registrations retired, no ids or personal data in logs | VERIFIED | `fcm-sender.ts` uses only `node:crypto` and `node:https`; body is `{message:{fid, data:{type,count}, android}}` with no `notification` block; retire only on `UNREGISTERED`/`SENDER_ID_MISMATCH`; transport allow-lists Google hosts; errors carry no provider text; `phone-push.ts` has no `console`/logger calls. `fcm-sender.test.ts` passes. |
| 8 | SRV-11 `phone-push` job, email jobs and browser push unchanged | VERIFIED | `job-runner.jobs.ts` adds `'phone-push'` to `JOB_NAMES` and a handler returning `counts(...)`. Diff a8641bd..6397326 touches no `web-push.ts` or email worker. `job-runner.jobs.test.ts` passes. |
| 9 | SRV-12 PR off `main` for JohnBazty, independent of #39, tests and a note; nothing applied or deployed | VERIFIED (pending item) | PR #48 exists (draft, base `main`, head 6397326), 14 commits on top of a8641bd, body and `FOR-JOHN-phone-push.md` written, no secrets found. Branch is not stacked on #39. The 2026-11-29 rule says opened ready for review: still a draft, see Human Verification. |
| 10 | PSH-01 Firebase via catalog, FID mode, auto-init off, key out of git, builds without it | VERIFIED | `libs.versions.toml` (firebase-bom 35.2.0, google-services plugin); manifest `firebase_messaging_installation_id_enabled=true`, `firebase_messaging_auto_init_enabled=false`; `app/.gitignore` ignores `google-services.json` (`git check-ignore` confirms, `git ls-files` finds none); `build.gradle.kts` applies the plugin only `if (file("google-services.json").exists())`. Device E1/E2 run on the built APK. |
| 11 | PSH-02 hidden without Google Play services | VERIFIED | `FirebasePushClient.isSupported()` needs a Firebase app and `ConnectionResult.SUCCESS`; `showPhoneSwitch(signedIn, supported, available)` gates card and switch; `PushPolicyTest` passes. |
| 12 | PSH-03 hidden unless server reports available; check never ends the session | VERIFIED | `PushRepository.askServer()` maps any exception to `Hidden`, rethrows only cancellation; `PushAvailabilityTest` passes. Device E8 passed on today's production (hidden). |
| 13 | PSH-04 one-time opt-in card, same on 8-12 and 13+, asks permission on 13+ | VERIFIED | `PushOptInCard.kt` + `turnOnAction(sdk, granted)`; `POST_NOTIFICATIONS` in manifest. Device E1 (allow/deny) on API 36 and E2 on API 26 (no dialog) passed per summaries. |
| 14 | PSH-05 never re-ask; switch re-enables and opens settings if blocked | VERIFIED | `switchOnAction` returns `OpenSettings` when blocked and choice is not Unset; `decline()` stores No with no server call. WR-05-class edge for IN-04 listed under human verification. |
| 15 | PSH-06 Profile "Phone notifications" switch, off removes server and FCM registration | VERIFIED | `PhoneNotificationsRow.kt`; `PushRepository.disable()` calls `unregisterPushPhone()` then `client.unregister()`; `PushRepositoryTest` passes. |
| 16 | PSH-07 per-account choice kept across sign-out, everything else cleared | VERIFIED | `PushChoiceStore` keyed by account id; `clear()` resets only on-screen state; `PushChoiceSurvivesLogoutTest` and `LogoutClearsStateTest` pass. |
| 17 | PSH-08 sign-out clears local state first, removes registration best effort, never blocks | VERIFIED | `AuthSessionRepository.logout()`: `endLocalSession()` first, then in a background job push DELETE with the old bearer, the session revoke, then the FCM unregister, each wrapped by `bestEffort`; `PushSignOutTest` (incl. cancelled-Firebase-task and ordering tests from WR-01) passes. Device E7 client half passed. |
| 18 | PSH-09 remembered Yes re-registers; late reply never writes for the wrong account | VERIFIED | `refresh()` re-registers only on `Available` and stored Yes; `onRegistered` guarded by `canRegister`; `fcmLock` stops a signed-out account's late unregister undoing the next register (WR-02); `PushRegistrationGuardTest` passes. |
| 19 | PSH-10 data-only message shows safe fixed title, private on lock screen, combined text | VERIFIED | `PushMessage.title()` uses fixed strings, `count > 1` gives "You have N library updates"; `PushNotifier` sets `VISIBILITY_PRIVATE` plus a public version "STI Library: new update". `PushMessageTest` passes. Per D-31 the phone's own lock-screen setting decides which one shows (E3 verified this on Pixel_5). |
| 20 | PSH-11 two channels Reminders and Announcements | VERIFIED | `PushChannel` enum, `PushNotifier.createChannels` in `STIOrmocLibraryApp.onCreate`; E6 device check muted Announcements while reminders still showed. |
| 21 | PSH-12 no banner while open and signed in; list refreshes in place | VERIFIED | `pushDisplayFor(...)` returns `Refresh` when foreground; service calls `refreshNotificationsInBackground()`; `PushBackgroundRefreshTest` passes (assertions strengthened in WR-06). Device E4 passed. |
| 22 | PSH-13 tap opens Notifications list, after sign-in if signed out | VERIFIED (WR-05 pending) | `PushNotifier` PendingIntent extra, `PushNavigation`, `PushOpenEffect` wired in `DashboardScreen` (one call-site line, commit 1c6cb2d); `PushNavigationTest` passes. Device E5 (background, killed, signed out) passed. The WR-05 Recents fix is PRESENT_BEHAVIOR_UNVERIFIED. |

**Score:** 22/22 requirements verified in code (0 failed). 3 review-fix behaviors (WR-05, IN-03, IN-04) are present and wired but have no test exercising them: behavior_unverified = 3.

### Goal Statement Check

| Part of the goal | Result |
|------------------|--------|
| Notifications for reservation ready, due soon, overdue even with the app closed | Met: server job sends the data message, `FirebaseMessagingService` shows it with the app killed (E3/E5). Real FCM FID send reached a killed locked phone on 2026-11-28 (10-05 spike). |
| Device-token table, register/unregister endpoints, FCM sends from the job runner | Met: 089 migration, `/push/phone`, `phone-push` job. |
| Migration only after John's approval | Met: not applied anywhere; code deploys dark before the migration. |
| Token unregistered on sign-out so a shared phone never gets the previous account's pushes | Met with two guards: server D-16 sweep (session revoked drops the phone) and app D-30 (push dropped when nobody is signed in or the signed-in account chose No). Known accepted limit: an offline sign-out leaves the server session live until it expires; the app still drops the push locally. |
| Safe lock-screen text, details loaded in the app | Met: fixed titles only, payload is `{type,count}`. |

### Deferred Items

None. Items deferred in CONTEXT (background loading of details, deep links, push replacing email) belong to no later roadmap phase and are not gaps for Phase 10.

### Required Artifacts

| Artifact | Status | Details |
|----------|--------|---------|
| `database/supabase/089_phone_push.sql` (server) | VERIFIED | Substantive; RLS, revokes, cascade (D-34), session index. Renumbered from 087; recorded deviation, not a gap. |
| `apps/api/src/modules/notifications/phone-push.ts`, `phone-push.rules.ts`, `fcm-sender.ts` | VERIFIED | Real queries and transport, not stubs. |
| `notifications.routes.ts`, `job-runner.jobs.ts`, `schema-readiness.ts`, `ScheduledJobsPanel.tsx` | VERIFIED | Wired (routes mounted, job handler registered, flag-gated readiness, admin label). |
| `app/src/main/java/push/*` (7 files) | VERIFIED | Wired from manifest, `STIOrmocLibraryApp`, `LibraryRepository`. |
| `data/PushRepository.kt`, `PhoneNotificationsRow.kt`, `PushOptInCard.kt`, `PushOpenEffect.kt` | VERIFIED | Imported and used (`LibraryRepository`, `ProfileScreen`, `DashboardOverviewScreen`, `DashboardScreen`). |
| `app/google-services.json` | NOT IN GIT (by design) | Ignored, never tracked. |

### Key Link Verification

| From | To | Status | Details |
|------|----|--------|---------|
| `LibraryMessagingService` | `pushChoiceForSignedIn()` / `pushDisplayFor` | WIRED | Reads the stored session, so a killed app decides correctly (D-30). |
| `AuthSessionRepository.logout()` | `PushRepository.signOutStep` | WIRED | Constructor hook `pushSignOutStep = { push.signOutStep(it) }`; order local clear, push DELETE, revoke, FCM unregister. |
| `PushRepository.refresh()` | `refreshStudentData` | WIRED | Started in the background (WR-03) so it cannot hold the spinner. |
| `PushOptInCard` / `PushOpenEffect` | Dashboard screens | WIRED | Two committed call-site lines only (6bc63b8, 1c6cb2d). |
| `notifications.routes.ts` | `phonePushHandlers()` | WIRED | GET/PUT/DELETE `/push/phone`. |
| `job-runner.jobs.ts` | `createPhonePush().deliver` | WIRED | Handler `phone-push`. |
| `schema-readiness.ts` | `mobilePushEnabled()` | WIRED | Tables required only with the flag on. |

### Data-Flow Trace (Level 4)

| Artifact | Data | Source | Real data | Status |
|----------|------|--------|-----------|--------|
| Push title/count shown | `message.data` `{type,count}` | FCM payload built from `phone_push_deliveries` rows (category from `notifications` via `PHONE_PUSH_CATEGORY_SQL`) | Yes (device E3, E4, E6 with real FCM sends) | FLOWING |
| Opt-in card / switch state | `PushRepository.availability`, `currentChoice` | `GET /push/phone` and `PushPreferences` | Yes; hidden on production today (E8) as designed | FLOWING |

### Behavioral Spot-Checks (run by the verifier today)

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| App unit tests, both variants | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --rerun --console=plain` | build successful; result XMLs written 10:52 and 10:57 show 381 tests, 0 failures, 0 errors, 0 skipped per variant | PASS |
| Server push suites | `node --test src/modules/notifications/phone-push*.test.ts fcm-sender.test.ts src/core/schema-readiness.test.ts src/modules/job-runner/job-runner.jobs.test.ts` | 108 tests, 108 pass | PASS |
| Server full suite | `npm test` in `apps/api` on feat/phone-push | 1331 tests, 1327 pass, 4 fail: attendance-confirmation, printing cash/deferred/paper-pricing files, none touching push (same as the recorded baseline) | PASS (baseline failures only) |
| Server typecheck | `npm run typecheck` in `apps/api` | exits clean, no errors | PASS |
| Secrets scan | grep for private key and `AIza` patterns in `.planning`, `docs`, `app/src`, server diff, PR #48 body | no matches (only the words "private_key" in three summaries describing that it never appeared) | PASS |
| D-28 | `git show 1c6cb2d`, `6bc63b8` on the two dashboard files; `git diff HEAD` on them | committed hunks are only `PushOpenEffect {...}` and the `PushOptInCard()` lines; the working-tree changes (Ethan's) contain no push lines and remain uncommitted | PASS |

### Probe Execution

SKIPPED: the phase declares no `probe-*.sh` scripts.

### Requirements Coverage

All 22 IDs in the phase plans' `requirements` fields (10-01 SRV-04/05/11; 10-02 PSH-01/10/11; 10-03 SRV-10; 10-04 SRV-05/06; 10-05 PSH-06/10/11; 10-06 SRV-07/08/09; 10-07 PSH-02/03/04/05; 10-08 SRV-12/04/11; 10-09 PSH-07/08/09; 10-10 PSH-13; 10-11 PSH-12/04/11) appear in REQUIREMENTS.md and in the roadmap list. No orphaned requirement: REQUIREMENTS.md maps exactly SRV-04..SRV-12 and PSH-01..PSH-13 to Phase 10, and every one is claimed by at least one plan.

| Requirement | REQUIREMENTS.md box | Verified | Note |
|-------------|--------------------|----------|------|
| SRV-04 | `[x]` Complete (ecb4169) | Satisfied | Verified in code and PGlite tests. |
| SRV-05..SRV-10 | `[x]` | Satisfied | |
| SRV-11 | `[x]` Complete (ecb4169) | Satisfied | Verified in code and tests. |
| SRV-12 | `[x]`, traceability "In PR JohnBazty/StiOrmocLibrary#48" (ecb4169) | Satisfied | Draft PR #48 exists, nothing applied or deployed. The 2026-11-29 rule wants it marked ready for review (human item 1). |
| PSH-01..PSH-13 | `[x]` | Satisfied | |

### Anti-Patterns Found

| File | Pattern | Severity | Impact |
|------|---------|----------|--------|
| all phase files (app and server) | TBD / FIXME / XXX / TODO | none found | clean |
| `PushClient.kt` | `shortcut: Tasks.await is not cancellable` comment | Info | documented limit, acceptable |
| `phone-push.rules.ts` | `shortcut: shape guess from the FCM id format` | Info | validated by real FID send; loosen only if a real id fails the regex |
| `AuthSessionRepository.revokeServerSession` | offline sign-out leaves the server session live | Info | accepted limit; app-side D-30/D-17 drops mismatched pushes locally |

No stubs, no hollow props, no static fallbacks: every rendered value traces to the push payload, the server status call or the stored choice.

### Human Verification Required

1. **Mark PR #48 ready for review.** Test: on GitHub, `Ready for review`; title may drop "(draft for review)". Expected: not a draft, still unmerged, no migration applied. Why human: only Ethan can change it; it was opened as a draft before the 2026-11-29 rule.
2. **WR-05 Recents reopen** does not replay an old push tap. Why human: Android launch flag, no JVM test.
3. **IN-03 toast** survives the card leaving composition after a failed Turn on. Why human: lifecycle behavior, no JVM test.
4. **IN-04 Profile switch** reads off while Android blocks notifications and re-reads on resume; switching on opens settings. Why human: system notification state, needs a device.
5. **After John deploys:** E1 against real production 200 and the server half of E7 (DELETE leaves `active=false`, nothing reaches a signed-out phone). Why human: needs migration 089, FCM secrets and `MOBILE_PUSH_ENABLED=true`, none of which exist yet.

### Gaps Summary

No code gaps. Phase 10 delivers its goal in code and tests on both sides:

- Server: the dark-deployable `feat/phone-push` branch (migration 089, `/push/phone`, FCM sender, `phone-push` job, quiet hours, caps, semester and role rules), 108 push tests green, typecheck clean, full suite equal to the recorded baseline.
- App: 381/381 tests per variant, Firebase wiring that builds without the key file, opt-in card, Profile switch, safe notifications, sign-out safety, foreground refresh and tap routing, with E1 to E8 device checks recorded as passing in the summaries.

What remains is human: ready-for-review state of PR #48, three post-fix device checks, and the two post-deploy checks. Planning bookkeeping (REQUIREMENTS.md boxes, 10-08-SUMMARY status, 10-UAT.md) was applied by the orchestrator in ecb4169 and re-read here: SRV-04, SRV-11 and SRV-12 are ticked, 10-08 is complete, and the four human items plus the post-deploy E1/E7 note are in 10-UAT.md.

---

_Verified: 2026-11-29_
_Verifier: Claude (gsd-verifier)_
