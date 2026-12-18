# Phase 10: Push Notifications (FCM) - Research

**Researched:** 2026-11-24
**Domain:** Android FCM client (Kotlin/Compose, AGP 9.0.1) plus a Node/Express/Postgres FCM sender in StiOrmocLibrary (draft PR for JohnBazty)
**Confidence:** MEDIUM-HIGH. Server design and Android permission/channel behaviour are HIGH (code read, official docs). The Firebase client model is MEDIUM: Firebase deprecated the registration-token API in June 2026, and the replacement (Firebase Installation ID, "FID") is only a few months old and has not been run end to end in this session.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

Carried forward: draft PR for JohnBazty with no live migration until approval (Phase 7 pattern); no secrets in git, the Firebase service-account key lives only as a Vercel secret; no student personal data in logs, docs or the vault; Core Value: one account's data never reaches another.

**Which events push**
- **D-01:** Push only time-sensitive notifications: published announcements, reservation ready, due soon, overdue, new fine, clearance updates (cleared or blocked), and print job ready for pickup. Routine ones (check-in/out recorded, book returned, receipts, payment records) stay in the in-app list only.
- **D-02:** Faculty get the same pushes as students.
- **D-03:** A push is triggered by the server's existing `notifications` rows (the audience authority, as the web push already does for announcements). No new notification logic: due-soon timing follows the server's current `scheduled_for` / `delivered_at` rules.
- **D-04:** Quiet hours: pushes created between 9 PM and 7 AM Philippine time (Asia/Manila) wait and go out at 7 AM. The in-app list still updates right away. A held push whose notification was deleted or expired before 7 AM is dropped.
- **D-05:** When several pushes are waiting for one phone at the same time (including the 7 AM batch), they go out as one combined push ("You have 3 library updates"), not one buzz each.
- **D-06:** Only notifications created after the phone registered are pushed. No catch-up push for older unread ones (same rule as the web's `published_at >= created_at`).
- **D-07:** All published announcements push, not only high-priority ones.

**Email vs push**
- **D-08:** Emails keep going out exactly as today; push is added on top. The email jobs (`overdue-email.worker`, `book-request-email.worker`, and others) are not changed.
- **D-09:** The web's browser push and the phone push both fire for the same announcement. The existing `web-push.ts` behavior is unchanged.

**Permission and opt-out**
- **D-10:** After the first sign-in, the dashboard shows a one-time card ("Get alerts for due dates and reservations", Turn on / Not now). Turn on shows Android's permission prompt on Android 13+ and then registers the phone with the server.
- **D-11:** The same opt-in card is required on Android 8 to 12, where notifications are allowed by default. Nobody gets pushes they didn't choose.
- **D-12:** Never re-ask. After Not now or a denial, only the settings switch turns push on. If Android has blocked notifications, the switch opens the phone's notification settings for the app.
- **D-13:** An in-app switch, "Phone notifications", lives in Profile/settings. Turning it off removes the phone's registration on the server, so pushes stop even if Android still allows them.
- **D-14:** The phone remembers each account's yes/no choice (the choice only, keyed by account ID, no personal data). After sign-out, the same student signing in again gets push back without being asked; a different student on that phone sees the card. The remembered choice is not a secret, but sign-out must still clear everything else (`LogoutClearsStateTest`).
- **D-15:** Sign-out removes the phone's registration on the server as a best-effort background call that never blocks sign-out (extends the Phase 1 `revokeServerSession` pattern). Local data is cleared first. Reversibility: reversible.
- **D-16:** The server drops a phone's push registration whenever that phone's session ends without a sign-out: password change or reset, deactivation, access revoked, or another phone signing in and taking over. A lost or replaced phone stops getting alerts the moment it loses access (matches Phase 7 D-16). Reversibility: costly, ties the registration to `library_login_sessions`, so the session-end paths in StiOrmocLibrary and their tests change too.
- **D-17:** Only the account's latest phone receives pushes (one phone per account, Phase 7 D-15). Registering a new phone moves push to it. A push token that moves to a different account (a shared phone) is rebound to the new account and never keeps sending the old account's alerts.

**What the phone shows**
- **D-18:** Unlocked, a push shows a safe category title such as "Reservation ready", "Book due tomorrow" or "New fine", never a book title, name or amount. On a locked phone, Android's private lock-screen mode shows only "STI Library: new update".
- **D-19:** The FCM payload carries only a category code and a count (for example `type=reservation_ready`, `count=1`), never personal data. The app maps the code to its own text. This departs from the web push's empty payload on purpose, and nothing personal passes through Google. Reversibility: one-way, the payload shape is a contract between the deployed server and every installed APK; changing it later needs a coordinated app and server release.
- **D-20:** Tapping a push opens the Notifications list, for both single and combined pushes. If the session has ended, sign-in comes first, then the list.
- **D-21:** Two Android notification channels: "Reminders" (due, overdue, fines, clearance, reservations, printing) and "Announcements". Students can mute announcements in Android settings and keep reminders.
- **D-22:** If the app is open when a push arrives, there is no system banner: the notification list and unread count refresh in place.

**Firebase project**
- **D-23:** Ethan creates the Firebase project and adds John as an owner. The app's `google-services.json` comes from it (Claude decides whether it is committed, following Firebase guidance: it holds no secret, but check before committing). John adds the service-account key to Vercel when he deploys. The key never enters git, the chat or the vault.

**Defaults Claude picked (Ethan gave no preference, 2026-11-24; Ethan can override)**
- **D-24:** Before PR #39 deploys, today's server ends the phone session when the student signs in on the web, so D-16 also stops phone push until the student next signs in on the phone (which re-registers it per D-14). Accepted as a known limit until #39 lands, after which phone and web sessions coexist (Phase 7 D-14). Document it in the PR note for John.
- **D-25:** Rollout: the server part sits behind a switch (for example `MOBILE_PUSH_ENABLED`, off by default), like `MOBILE_REFRESH_ENABLED`. The app shows the opt-in card and the settings switch only when the server reports phone push as available; a 404 or "disabled" reply hides them, so the APK works against production before John deploys.
- **D-26:** Phones without Google Play services (mostly newer Huawei) cannot get FCM. The app hides the card and the switch on those phones; they keep the in-app list and email.

### Claude's Discretion
- Server shape: extend `web_push_devices` / `web_push_deliveries` with a device kind, or add parallel phone tables, as long as D-16 and D-17 hold and it follows StiOrmocLibrary conventions (migration numbering from the current `main`, which is past `058`).
- FCM HTTP v1 sender: sign the service-account JWT with `node:crypto` like `vapidHeaders`, or add a library, whichever fits the server's no-extra-dependency style best. Retry, backoff and token retirement follow the existing `deliver()` pattern (retire on FCM's unregistered-token reply).
- Endpoint paths and field names under `api/v1/notifications/push...`, and how the server reports "phone push available".
- How the combined-push rule (D-05) picks a channel when a batch mixes reminders and announcements.
- Where the per-account choice (D-14) is stored on the phone, and where the opt-in card sits on the dashboard, using the existing `Elms*` / `Portal*` components.
- Category code list and the exact titles, as long as D-18 and D-19 hold.

### Deferred Ideas (OUT OF SCOPE)
- Loading notification details in the background when a push arrives (needs the Phase 7 refresh token in production).
- Opening the related screen (reservations, fines) from a push instead of the list.
- Push replacing email to cut duplicates.
</user_constraints>

## Project Constraints (from CLAUDE.md)

- **Production API only, no staging.** The APK must work against today's production server (D-25 hides the UI on a 404). [VERIFIED: .claude/CLAUDE.md Constraints]
- **Keep the `LibraryRepository` facade.** Add a feature repository behind it, as the Phase 4 split did; screens read state through `rememberLibraryRepository()`. [VERIFIED: .claude/CLAUDE.md Architecture]
- **minSdk 26 stays.** [VERIFIED: app/build.gradle.kts `minSdk = 26`]
- **No secrets in git; no student personal data in logs, docs or the vault.**
- **Each change keeps the existing unit tests green; new logic gets a test in the same change.** Baseline is 264 tests: `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain`. [CITED: CLAUDE.md Session Learnings]
- **All dependency versions live in `gradle/libs.versions.toml`**, referenced as `libs.*`. [VERIFIED: .claude/CLAUDE.md Code Style]
- **Use existing components** (`ElmsSectionCard`, `ElmsBanner`, `ElmsListRow`, `PortalButton`); tokens from `MaterialTheme.colorScheme`; previews go in `ui/preview/ScreenPreviews.kt`. No new raw colours.
- **Coroutines rethrow `CancellationException`; no raw `ApiException.message` in UI** (`userFacingMessage`); no new `!!`.
- **Kotlin package names differ from folders** (`auth/` declares `...ui.auth`; non-UI packages sit directly under `com.example.stismartlib`).
- **Windows / Git Bash:** `MSYS_NO_PATHCONV=1` for adb (and for `git show origin/main:.dotfile`, which Git Bash otherwise mangles; hit this session). Never stage Ethan's dirty files; stage by explicit path. [CITED: CLAUDE.md]
- **After code changes run `graphify update .`.**
- **Project skills to apply:** `sti-design-system` (UI), `android-design-guidelines`, `mobile-security-coder` (no PII in payload/logs).

## Summary

Phone push fits cleanly beside the existing browser push. On the server, the `notifications` table already holds every event with a reliable `trigger_type` plus a `dedupe_key` shape, so a new job `phone-push` can enqueue deliveries from those rows, group them per phone, respect Manila quiet hours, and send one data-only FCM message per phone. D-16 (drop the registration when the session ends) does not need changes to the many session-end code paths: the registration stores the JWT's `sessionId` and `authVersion`, and every claim re-checks `library_login_sessions.revoked_at IS NULL`, `accounts.auth_version`, and account status in SQL. That single predicate covers password reset, deactivation, access revoked and "another phone took over" (today and after PR #39). One trap: the server's 10-minute idle rule (`last_activity_at`) must NOT be part of the predicate, or a phone put down for ten minutes would stop getting pushes.

On Android, the biggest finding is that Firebase deprecated `getToken()`, `deleteToken()` and `onNewToken()` in firebase-messaging 25.1.0 (June 2026) in favour of Firebase Installation ID (FID) registration (`register()`, `unregister()`, `onRegistered()`, manifest flag `firebase_messaging_installation_id_enabled`), and the HTTP v1 `token` field is marked deprecated in favour of `fid`. Build the new feature on FID, with auto-init off so nothing contacts Google before the student opts in (D-11). `google-services.json` should NOT be committed because this repo is public and Firebase advises against it for open-source projects; apply the plugin only when the file exists so CI and every other checkout still build. `GoogleApiAvailability` (D-26) sits in `play-services-base`, which firebase-messaging only pulls at runtime scope, so add it explicitly (no APK growth).

The server side needs no new npm package: sign the service-account JWT (RS256) with `node:crypto`, exchange it at `oauth2.googleapis.com/token`, cache the access token in memory, and POST to `fcm.googleapis.com/v1/projects/{id}/messages:send` with `node:https`, exactly the web-push precedent.

**Primary recommendation:** Build parallel `phone_push_*` tables (migration 087, flag `MOBILE_PUSH_ENABLED` off) with registration tied to `session_id` + `auth_version` and a lazy liveness check at claim time; send data-only high-priority FCM messages `{type, count}` via a `node:crypto` sender; on the app use FID-mode firebase-messaging 26.0.2 via BoM 35.2.0, auto-init off, a `PushRepository` behind the facade, and a per-account choice in plain SharedPreferences.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Which events push, per-account audience, only-new rule | API / Backend (job runner SQL) | Database | `notifications` rows are the audience authority (D-03); decided in SQL at claim time |
| Quiet hours (Manila), batching, retirement of dead phones | API / Backend (job) | Database | Time and grouping logic must not depend on the phone being awake |
| Registration lifetime tied to session (D-16/D-17) | API / Backend | Database | Liveness is a join on `library_login_sessions` and `accounts`; the app cannot be trusted to unregister |
| FCM credentials and sending | API / Backend | External (Google FCM) | Service-account key is a Vercel secret only (D-23) |
| Feature switch / availability report (D-25) | API / Backend | Client | Server says "available"; client hides UI otherwise |
| Opt-in card, switch, permission prompt (D-10..D-13) | Client (Compose) | n/a | Pure UI plus Android permission APIs |
| Per-account yes/no choice (D-14) | Client (local prefs) | n/a | Not a secret, survives sign-out, keyed by account id |
| Mapping category code to text, channel, lock-screen privacy (D-18/D-19/D-21) | Client (FirebaseMessagingService + NotificationCompat) | n/a | Payload carries no text; nothing personal crosses Google |
| Foreground suppression and in-place refresh (D-22) | Client | n/a | Needs process foreground state and the repository |
| Tap navigation, sign-in first (D-20) | Client (MainActivity + dashboard NavController) | n/a | Intent extra plus a pending-open flag consumed after sign-in |
| Play services detection (D-26) | Client | n/a | `GoogleApiAvailability` |

## Phase Requirements (proposed IDs)

REQUIREMENTS.md has no IDs for this phase. Proposed set, following the existing style (`SES-xx` app, `SRV-xx` server; `SRV-01..03` are Phase 7, so server IDs continue at `SRV-04`). Ethan or the planner adds them to REQUIREMENTS.md; I did not edit that file.

<phase_requirements>
## Phase Requirements

| ID | Description | Decisions | Research Support |
|----|-------------|-----------|------------------|
| **SRV-04** | Additive migration `087_phone_push.sql` (`phone_push_devices`, `phone_push_deliveries`, RLS on, no grants to anon/authenticated), idempotent, not required by `/api/health` while the flag is off | D-25 | Migration numbering, dark-deploy pattern from PR #39 |
| **SRV-05** | Flag `MOBILE_PUSH_ENABLED` (off by default) plus FCM config; `GET /api/v1/notifications/push/phone` reports availability (404 `PHONE_PUSH_DISABLED` when off, 503 when FCM is not configured), `PUT` registers/refreshes, `DELETE` unregisters; registration needs a `sessionId` claim | D-25, D-13, D-15 (server half) | Routes read in `notifications.routes.ts`; `loginDevicesEnabled()` flag pattern |
| **SRV-06** | One active phone per account; an FID/token that moves accounts is rebound and its pending deliveries are dropped; registration stores `session_id` + `auth_version`; every claim re-checks session not revoked, `auth_version` equal, account and user Active | D-16, D-17, D-24 | Lazy liveness predicate; no change to session-end code |
| **SRV-07** | Eligibility and category mapping from `notifications` rows (D-01 set), Student and Faculty alike, only rows with `notification_timestamp >= registered_at` (creation time; `delivered_at` is the release time, revised at plan check), not deleted, not expired, announcement still Published | D-01, D-02, D-03, D-06, D-07 | Category table below |
| **SRV-08** | Quiet hours 21:00-07:00 Asia/Manila: nothing is sent; held rows are re-validated at send time so deleted/expired ones are dropped | D-04 | Pure `isQuietHour(now)` plus claim re-check |
| **SRV-09** | At most two messages per phone per run, each with a count: reminders combined (type `updates` when they mix codes) on Reminders, announcements on their own on Announcements | D-05, D-29 | Batching rule below |
| **SRV-10** | `fcm-sender`: RS256 JWT with `node:crypto`, OAuth token exchange and in-memory cache, data-only message `{type, count}` with `android.priority HIGH`, retire on 404 `UNREGISTERED` (and on 400 only after validation), backoff on 429/5xx; no id, token or personal data in logs or job results | D-19, D-23 | FCM v1 docs |
| **SRV-11** | New job `phone-push` in `JOB_NAMES` and `createJobHandlers` (`counts()` only), admin panel label; email jobs and `web-push.ts` untouched | D-08, D-09 | `job-runner.jobs.ts` read |
| **SRV-12** | Draft PR off `main` for JohnBazty, independent of #39: PGlite tests, FOR-JOHN note, states D-24, no migration applied and nothing deployed | D-24, phase boundary | Phase 7 `07-SERVER-PR.md` format |
| **PSH-01** | Firebase dependencies and `google-services` plugin through `libs.versions.toml`; FID mode; auto-init off; `google-services.json` kept out of git; app still builds and runs without the file | D-23 | Setup docs |
| **PSH-02** | Hide the card and switch when Google Play services is unavailable | D-26 | `GoogleApiAvailability` |
| **PSH-03** | Hide the card and switch unless the server reports phone push available; a 404/disabled/offline reply hides them and never ends the session | D-25 | Availability endpoint |
| **PSH-04** | One-time opt-in card on the dashboard after sign-in; Turn on requests `POST_NOTIFICATIONS` on Android 13+ then registers; the same card on Android 8-12 | D-10, D-11 | Permission docs |
| **PSH-05** | Never re-ask after Not now or denial; the switch re-enables; if Android blocks notifications the switch opens the app's notification settings | D-12 | `ACTION_APP_NOTIFICATION_SETTINGS` (API 26) |
| **PSH-06** | "Phone notifications" switch in Profile; off removes the server registration and FCM registration | D-13 | Profile screen |
| **PSH-07** | Per-account choice (unset / yes / no) in plain prefs keyed by account id, survives sign-out, a different account sees the card; `LogoutClearsStateTest`-style test pins "everything else cleared, the choice kept" | D-14 | Store design below |
| **PSH-08** | Sign-out clears local state first, then best-effort server unregister plus FCM `unregister()`, never blocking; no leak on server session end | D-15, D-17 | `logout()` / `revokeServerSession` read |
| **PSH-09** | After sign-in or restore with a remembered yes, re-register (and refresh on `onRegistered`); a shared phone re-binds to the new account | D-14, D-17 | Registration orchestration |
| **PSH-10** | Receive a data-only message, parse `{type,count}`, build safe local titles, private lock-screen with public text "STI Library: new update", combined text "You have N library updates"; unknown type still shows the generic notice | D-18, D-19 | NotificationCompat |
| **PSH-11** | Two channels "Reminders" and "Announcements" created at app start; type decides the channel | D-21 | Channel rules |
| **PSH-12** | App in foreground and signed in: no banner, refresh notification list and unread count in place | D-22 | `loadNotifications()` |
| **PSH-13** | Tap opens the Notifications list; signed-out tap goes to sign-in first, then the list | D-20 | `singleTop` + pending-open flag |
</phase_requirements>

D-01..D-26 coverage: D-01/02/03/06/07 -> SRV-07; D-04 -> SRV-08; D-05 -> SRV-09; D-08/09 -> SRV-11; D-10/11 -> PSH-04; D-12 -> PSH-05; D-13 -> PSH-06 + SRV-05; D-14 -> PSH-07 + PSH-09; D-15 -> PSH-08 + SRV-05; D-16/17 -> SRV-06 (+ PSH-09); D-18/19 -> PSH-10 + SRV-10; D-20 -> PSH-13; D-21 -> PSH-11; D-22 -> PSH-12; D-23 -> PSH-01 + SRV-10; D-24 -> SRV-12; D-25 -> SRV-05 + PSH-03; D-26 -> PSH-02.

## Standard Stack

### Android app

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `com.google.firebase:firebase-bom` | 35.2.0 (published 2026-11-11) | Aligns Firebase versions | Firebase setup docs `[CITED: firebase.google.com/docs/android/setup]`; version `[VERIFIED: dl.google.com maven-metadata.xml, latest/release 35.2.0]` |
| `com.google.firebase:firebase-messaging` | 26.0.2 via BoM (no version in the dependency line) | FCM client | BoM 35.2.0 maps messaging to 26.0.2 `[VERIFIED: firebase-bom-35.2.0.pom]`; its AAR declares `minSdkVersion="24"` and `minCompileSdk=1`, so minSdk 26 / compileSdk 36 are fine `[VERIFIED: firebase-messaging-26.0.2.aar manifest + aar-metadata.properties]` |
| `com.google.android.gms:play-services-base` | 18.9.0 (latest is 18.11.1) | `GoogleApiAvailability` for D-26 | firebase-messaging's POM lists it with `<scope>runtime</scope>` and publishes no `.module` file (404), so it is on the runtime classpath but NOT the compile classpath `[VERIFIED: firebase-messaging-26.0.2.pom; .module 404]`. Declare it explicitly at 18.9.0 (the version messaging already resolves) so APK size does not change |
| Gradle plugin `com.google.gms.google-services` | 4.6.0 (2026-11-11) | Reads `google-services.json` into resources | Firebase setup docs show `id("com.google.gms.google-services") version "4.6.0" apply false` `[CITED]`. AGP 9.0.1 compatibility is NOT confirmed anywhere I could read (see A4); the first task must prove it with a build |

`libs.versions.toml` additions (the catalog has no BoM or Firebase entries today):
```toml
[versions]
firebaseBom = "35.2.0"
playServicesBase = "18.9.0"
googleServices = "4.6.0"

[libraries]
firebase-bom = { group = "com.google.firebase", name = "firebase-bom", version.ref = "firebaseBom" }
firebase-messaging = { group = "com.google.firebase", name = "firebase-messaging" }
play-services-base = { group = "com.google.android.gms", name = "play-services-base", version.ref = "playServicesBase" }

[plugins]
google-services = { id = "com.google.gms.google-services", version.ref = "googleServices" }
```
Root `build.gradle.kts`: `alias(libs.plugins.google.services) apply false`. App `build.gradle.kts`: `implementation(platform(libs.firebase.bom))`, `implementation(libs.firebase.messaging)`, `implementation(libs.play.services.base)`, and apply the plugin only if the JSON exists:
```kotlin
// Public repo: google-services.json is not committed. Without it the app builds and push stays hidden (PSH-01).
if (file("google-services.json").exists()) apply(plugin = libs.plugins.google.services.get().pluginId)
```
Do NOT add the KTX artifact (`firebase-messaging-ktx`): Firebase says KTX modules are no longer supported and were removed from the BoM in 34.0.0 `[CITED: firebase.google.com/support/release-notes/android]`.

`firebase-messaging`'s manifest already merges `FirebaseMessagingService` (`com.google.firebase.MESSAGING_EVENT`), `POST_NOTIFICATIONS`, `WAKE_LOCK` and `ACCESS_NETWORK_STATE` `[VERIFIED: AAR manifest]`. Still declare `POST_NOTIFICATIONS` in the app manifest (Android docs) and declare your own service subclass.

### Server (StiOrmocLibrary)

No new dependencies. Use `node:crypto` (`createSign('RSA-SHA256')` or `sign('RSA-SHA256', ...)`) and `node:https`, as `web-push.ts` does for VAPID `[VERIFIED: web-push.ts read this session]`. Do not add `firebase-admin` or `google-auth-library`.

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| FID mode | Registration-token mode (`getToken` / `onNewToken` / `deleteToken`) | Works in 26.0.2 today but Firebase says it "will be removed in a future release"; the HTTP v1 `token` field also accepts an FID during the transition, so the server code is the same either way if the id is sent in `token`. Use `fid` (the non-deprecated field). Fallback is one manifest line plus swapping the service callback |
| Parallel `phone_push_*` tables | Add a `kind` column to `web_push_*` | Web tables key deliveries by `announcement_id` + `revision_number` and the endpoint URL; D-09 requires web behaviour unchanged. Parallel tables are lower risk |
| `node:crypto` JWT | `firebase-admin` | Adds ~100 packages and a Vercel bundle cost for one HTTPS call; breaks the web-push "no extra deps" precedent |
| Counter in `Application` for foreground state | `ProcessLifecycleOwner` (`lifecycle-process`) | I could not confirm `lifecycle-process` is on the classpath; a 10-line `ActivityLifecycleCallbacks` counter needs nothing |

**Version verification (this session):** `dl.google.com/dl/android/maven2/.../maven-metadata.xml`: firebase-bom 35.2.0 (2026-11-11), firebase-messaging 26.0.2 (2026-11-11), google-services 4.6.0 (2026-11-11), play-services-base 18.11.1 latest. Release notes: 26.0.0 (2026-10-07) raised firebase-messaging minSdk to 24; 26.0.2 (2026-11-11) restored token-request deduplication `[CITED: firebase.google.com/support/release-notes/android]`.

## Package Legitimacy Audit

`gsd-tools query package-legitimacy check` supports npm, PyPI and crates only; Android artifacts come from Google Maven, so the seam was not run. Existence and versions were confirmed straight from Google's Maven repository, and the coordinates come from the official Firebase setup page. The server adds no npm package.

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| com.google.firebase:firebase-bom / firebase-messaging | Google Maven | years | n/a | github.com/firebase/firebase-android-sdk | not seam-checked; coordinates in official Firebase docs | Approved |
| com.google.android.gms:play-services-base | Google Maven | years | n/a | Google | not seam-checked; already a runtime dependency of firebase-messaging | Approved |
| com.google.gms:google-services (Gradle plugin) | Google Maven | years | n/a | github.com/google/play-services-plugins | not seam-checked; coordinates in official Firebase docs | Approved |

**Packages removed due to [SLOP] verdict:** none. **Packages flagged [SUS]:** none.

## Architecture Patterns

### System Architecture Diagram

```
 Library event (existing code paths)            Existing job runner (pg_cron -> /api/internal/jobs/all, every minute)
 ----------------------------------            ---------------------------------------------------------------
 reservation ready / print ready / fine /      notifications job inserts due-soon, overdue, print, closure rows
 clearance / announcement publish  ----------> notifications table (user_id, trigger_type, dedupe_key,
                                                delivered_at, deleted_at, expires_at)
                                                         |
                                                         v
                                   +---------------- 'phone-push' job (new, after 'announcement-push') ----------------+
                                   | 1 ENQUEUE: for each active phone device whose session is live and account Active: |
                                   |    insert phone_push_deliveries(device, notification, category)                  |
                                   |    where category CASE != NULL, notification_timestamp >= registered_at (D-06)   |
                                   | 2 HOLD:    if Manila hour in [21,07) -> stop (rows stay Pending) (D-04)           |
                                   | 3 CLAIM:   per device, FOR UPDATE SKIP LOCKED, re-validate deleted/expired/       |
                                   |            session/auth_version; push next_attempt_at +2 min                      |
                                   | 4 GROUP:   reminders -> {code or updates, N}; announcements apart (D-29)         |
                                   | 5 SEND:    fcm-sender -> OAuth token (cached) -> FCM v1 messages:send             |
                                   | 6 RESULT:  2xx Accepted | 404 UNREGISTERED / validated 400 -> device inactive     |
                                   |            | 429/5xx/timeout -> backoff, Failed after 5 attempts                  |
                                   +--------------------------------------------------------------------------------+
                                                         |
                                                         v   data-only, android.priority HIGH, ttl 6h
 Google FCM  ---------------------------------------> Phone (Google Play services)
                                                         |
                    FirebaseMessagingService.onMessageReceived(data) [short budget, no network]
                       |-- parse {type,count}; unknown type -> generic notice, never dropped
                       |-- app foreground AND signed in -> no banner; backgroundScope.launch { lists.loadNotifications() }  (D-22)
                       |-- else -> NotificationCompat: channel by type, VISIBILITY_PRIVATE + publicVersion, tap -> MainActivity
                                              |
                       tap -> MainActivity(onNewIntent, singleTop) -> PushNavigation.pendingOpen = true
                              signed in:  DashboardScreen consumes flag -> navigate(Notifications)
                              signed out: LoginScreen -> after sign-in DashboardScreen consumes the flag (D-20)

 Registration path (client): Turn on -> POST_NOTIFICATIONS (API 33+) -> FirebaseMessaging.register()
   -> onRegistered(fid) / FirebaseInstallations id -> PUT /api/v1/notifications/push/phone {fid}
   -> server stores account_id, session_id (from JWT), auth_version; deactivates account's other phones
 Sign-out: local clear -> background [DELETE push/phone (bearer captured before clear)] then revoke session; FirebaseMessaging.unregister()
```

### Recommended Project Structure

Server (`StiOrmocLibrary`, in a worktree off `origin/main`, never the user's clone):
```
database/supabase/087_phone_push.sql              # next free number: README + .cursor/agent-protocol.md say 087
apps/api/src/modules/notifications/
  phone-push.ts            # createPhonePush(): status/register/unregister/deliver (mirrors web-push.ts)
  phone-push.rules.ts      # pure: isQuietHour, groupForSend, valid id regex, PHONE_PUSH_CATEGORY_SQL
  fcm-sender.ts            # service-account JWT, token cache, sendFcm(); injectable like sendPush
  phone-push.test.ts       # PGlite tests (pattern: job-runner pglite-pool.test.helper.ts)
  fcm-sender.test.ts       # signing + request shape + error mapping with a fake transport
apps/api/src/modules/notifications/notifications.routes.ts   # + 3 routes BEFORE '/:id'
apps/api/src/modules/job-runner/job-runner.jobs.ts           # + 'phone-push'
apps/api/src/core/schema-readiness.ts                         # require the two tables only when the flag is on
apps/web/src/features/dashboard/ScheduledJobsPanel.tsx        # label (PR #39 did this too)
docs/mobile-push.md and apps/api/.env.example                 # flags + FCM env names (no values)
```
App:
```
app/src/main/java/push/            # package com.example.stismartlib.push
  PushMessage.kt          # parse Map<String,String> -> PushMessage?; titles; channel; combined text (pure)
  PushPolicy.kt           # pure: cardVisible(...), permissionState(...), switch state
  PushPreferences.kt      # plain SharedPreferences "smartlib_push": choice per account id; fake in tests
  PlayServices.kt         # fun interface PlayServicesCheck + GoogleApiAvailability impl
  PushNotifier.kt         # channels + NotificationCompat posting (thin, device-tested)
  LibraryMessagingService.kt  # onRegistered/onUnregistered/onMessageReceived -> delegate
  PushNavigation.kt       # pending-open flag (Compose state, NOT in the repository)
app/src/main/java/data/PushRepository.kt   # availability, register, unregister, enable/disable; behind LibraryRepository
app/src/main/java/network/LibraryApi.kt    # + pushPhoneStatus / registerPushPhone / unregisterPushPhone
app/src/main/java/network/dto/             # PushPhoneDtos.kt
app/src/main/java/components/PushOptInCard.kt  (or dashboard/components/)
app/src/main/res/drawable/ic_stat_library.xml  # monochrome status-bar icon (none exists today)
```

### Pattern 1: Lazy session liveness for D-16 (no change to session-end code)

**What:** Store `session_id` (uuid) and `auth_version` from the JWT at registration. Every enqueue and claim joins the live state. Any of "password reset/change" (auth_version bump), "deactivation" (account_status), "access revoked", "another phone signed in" (the old row's `revoked_at` set) makes the join fail, so the phone silently stops, with no hook in the many end paths.
**When to use:** always for phone push eligibility.
```sql
-- Source: modeled on web-push.ts deliver() and jwt-auth.middleware.ts createActiveJwtAccountGuard (read 2026-11-24)
FROM phone_push_devices d
JOIN accounts a ON a.account_id=d.account_id AND a.account_status='Active' AND a.auth_version=d.auth_version
JOIN users u ON u.user_id=a.user_id AND u.account_status='Active'
JOIN library_login_sessions s ON s.session_id=d.session_id AND s.account_id=d.account_id
     AND s.revoked_at IS NULL AND (s.remembered_until IS NULL OR s.remembered_until>NOW())
-- NOT: s.last_activity_at > NOW() - INTERVAL '10 minutes'   (the idle rule would stop a closed phone)
JOIN notifications n ON n.user_id=u.user_id        -- ownership join: a row can never reach another account's phone
```
The guard in `jwt-auth.middleware.ts` uses `DEVICE_IDLE_SQL` (`last_activity_at>NOW()-INTERVAL '10 minutes'`) for API calls `[VERIFIED: login-device-policy.ts, jwt-auth.middleware.ts]`; push is the opposite case, so leave it out. Whether `remembered_until` is set for mobile sessions after PR #39 must be checked in `completeMobileSignIn` (see Open Questions 5).

### Pattern 2: Category mapping from `notifications` rows (D-01)

The audience is decided by `trigger_type` plus a `dedupe_key` shape, because several different events share `trigger_type` (for example `'Due Date'` is also used for "Borrow confirmed" and "Loan renewal approved"). Values below are quoted from the code on `origin/main` (read this session):

| Category code (payload `type`) | Match on `notifications` | Source line (verbatim values) | Channel |
|---|---|---|---|
| `announcement` | `trigger_type='Announcement'` | notification.worker.ts: `'Announcement', 'Announcement', ?, '/student/notifications'`; also join `announcements` Published / not archived / not expired as `web-push.ts` does | Announcements |
| `reservation_ready` | `trigger_type='Reservation Arrival'` AND `dedupe_key LIKE 'book-request:%:ready_for_pickup%'` | book-request-events.ts: `'Reservation Arrival','Reservation'` and `` `book-request:${id}:${status}${copyKey}` `` with status `ready_for_pickup` | Reminders |
| `due_soon` | `trigger_type='Due Date'` AND (`dedupe_key LIKE '%:due-12h'` OR `'%:due-1h'`) | notification.worker.ts `loanReminderKey('due-12h')` / `('due-1h')`, which yields `loan:{id}:due-12h` or `loan:{id}:renewal:{n}:due-12h` | Reminders |
| `overdue` | `trigger_type='Overdue Penalty'` AND `delivered_at IS NOT NULL` | notification.worker.ts `'Overdue Penalty','Borrow Transaction'`; queued desk reminders use `scheduled_for='infinity'` and `delivered_at NULL` until released (queued-overdue-reminders.ts), so the `delivered_at` test is required | Reminders |
| `fine` | `trigger_type='Fine'` AND `source_type='Fine'` AND `dedupe_key LIKE 'conduct:%:recorded'` (see Open Question 2) | conduct.service.ts: title `'Library violation recorded'`, dedupe `conduct:${id}:recorded`. Excluded: `source_type='Fine Receipt'` (cash received / reversed) and `fine:%:adjustment:%` | Reminders |
| `clearance` | `trigger_type='Clearance'` AND `source_type='Clearance Override'` | clearance.service.ts `notifyClearanceChange`: title `'Clearance updated'`, dedupe `clearance-override:${id}:${event}` | Reminders |
| `print_ready` | `trigger_type='Printing Update'` AND `dedupe_key LIKE 'print:%:ready-for-pickup'` | printing.service.ts and notification.worker.ts both produce `print:${id}:ready-for-pickup` from `Ready for Pickup` | Reminders |

Everything else (attendance `'Attendance'`, `'Return'`, `'Fine Receipt'`, `'System'` refunds, `'Collection Review'`, `'Library Schedule'`, `'Circulation Case'`, `'Lost Book'`, other reservation statuses, print status other than ready) stays in-app only (D-01). Pin this table with one PGlite fixture row per trigger/dedupe pair, asserting both what pushes and what must not.

Combined push (D-05; revised by D-29 at plan check): per phone per run the rows split into two groups. Reminder rows: exactly one row -> `{type:<code>, count:1}`; N rows of one code -> `{type:<code>, count:N}`; mixed reminder codes -> `{type:"updates", count:N}`. Announcement rows always go as their own `{type:"announcement", count:N}` on the Announcements channel and are never merged into a reminders push, so a phone gets at most two pushes per run and muting Announcements silences every announcement (D-21). The app maps `updates` to the Reminders channel. This stays inside D-19 (code + count only).

### Pattern 3: Server FCM sender with `node:crypto` (no dependency)

```ts
// Source: [CITED: developers.google.com/identity/protocols/oauth2/service-account#jwt-auth] and
// [CITED: firebase.google.com/docs/cloud-messaging/auth-server]; shape follows web-push.ts vapidHeaders/sendPush
import {sign} from 'node:crypto'
import {request} from 'node:https'

const SCOPE = 'https://www.googleapis.com/auth/firebase.messaging'
export function serviceAccountJwt(account:{client_email:string;private_key:string},now=new Date()){
 const b64=(o:unknown)=>Buffer.from(JSON.stringify(o)).toString('base64url')
 const iat=Math.floor(now.getTime()/1000)
 const unsigned=`${b64({alg:'RS256',typ:'JWT'})}.${b64({iss:account.client_email,scope:SCOPE,aud:'https://oauth2.googleapis.com/token',iat,exp:iat+3600})}`
 return `${unsigned}.${sign('RSA-SHA256',Buffer.from(unsigned),account.private_key).toString('base64url')}`
}
// POST https://oauth2.googleapis.com/token  body: grant_type=urn:ietf:params:oauth:grant-type:jwt-bearer&assertion=<jwt>
//   -> { access_token, expires_in: 3600 }.  Cache in module memory until expires_at - 5 min; one in-flight promise.
// POST https://fcm.googleapis.com/v1/projects/{FCM_PROJECT_ID}/messages:send   Authorization: Bearer <access_token>
const body=(id:string,type:string,count:number)=>({message:{fid:id,   // `token` also accepts an FID during the transition
  data:{type,count:String(count)},                                    // data values must be strings
  android:{priority:'HIGH',ttl:'21600s'}}})                           // no `notification` block: data-only (D-18/D-19)
```
Facts: JWT header RS256, claims `iss/scope/aud/iat/exp`, max lifetime one hour; token endpoint `https://oauth2.googleapis.com/token`; `expires_in` 3600 `[CITED: Google OAuth service-account page]`. Message `data` is string key/values; reserved keys are `from`, `message_type`, `google.*`, `gcm.notification.*` (so `type` and `count` are safe); `android.priority` is `NORMAL | HIGH` (data messages default to NORMAL, so set HIGH explicitly); `ttl` is a duration string, max 4 weeks `[CITED: firebase.google.com/docs/reference/fcm/rest/v1/projects.messages]`. Keep `fid` as a one-line constant so switching to `token` is trivial.

Credentials: read `FCM_SERVICE_ACCOUNT_JSON` (the downloaded key file pasted whole, ~2.4 KB, within Vercel's env limits; `web-push.ts` already keeps `WEB_PUSH_PRIVATE_JWK` as a JSON env var) and `FCM_PROJECT_ID`. Parse once, never log. Like `sendPush`: fixed hostnames, no redirects, 4 s per-request timeout, catch and return a status code without the provider body.

Error mapping `[CITED: firebase.google.com/docs/reference/fcm/rest/v1/ErrorCode]`: `UNREGISTERED` 404 -> retire device. `INVALID_ARGUMENT` 400 -> retire only when the payload is known valid (Firebase says it can also mean a bad payload; since our payload is constant, treat 400 as retire after validating the id regex up front). `SENDER_ID_MISMATCH` 403 -> retire. `QUOTA_EXCEEDED` 429, `UNAVAILABLE` 503, `INTERNAL` 500, network/timeout -> `Pending` with backoff (reuse the web formula `5 minutes * 2^LEAST(attempts,5)`). `401` from `messages:send` -> drop the cached access token and retry once; if config is wrong it surfaces as a failed count, not as retired phones.

### Pattern 4: Claim and send without exceeding Vercel limits

`vercel.json` gives `api/index.mjs` `maxDuration: 60` `[VERIFIED: vercel.json]`; the runner calls `/api/internal/jobs/all` every minute with a per-job lease `[CITED: docs/runbooks/durable-job-runner.md, 07-SERVER-PR.md]`. Budget the job at about 35 s: claim at most 60 devices per run, send with concurrency about 8, stop starting sends after 30 s, leave the rest `Pending` for the next minute. This also bounds the 7 AM wave. Use the web pattern: transaction, `FOR UPDATE OF d SKIP LOCKED`, bump `next_attempt_at` by 2 minutes inside the claim so an overlapping run skips the row, then send outside the transaction. Return only counts (`{sent, retired, failed, held, configured}`); `counts()` already strips everything else, but do not rely on it for secrets.

### Pattern 5: Registration endpoints

```
GET    /api/v1/notifications/push/phone   -> 200 {available:true, registered:boolean}
                                              404 PHONE_PUSH_DISABLED  (flag off)  |  503 PUSH_UNAVAILABLE (flag on, FCM env missing)
PUT    /api/v1/notifications/push/phone   body {id:"<fid>"}  idempotent register / refresh (sets last_seen_at)
DELETE /api/v1/notifications/push/phone   no body; deactivates THIS account's phone (keyed by account)
```
Register all three before `GET /` and the `/:id` routes (they sit at lines after `/push` today `[VERIFIED: notifications.routes.ts]`). `/push/phone` has two segments so it cannot collide with `/:id`. Old production has no such route, so the app sees a 404 and hides the UI (D-25). The handler needs `response.locals.authenticatedUser.sessionId`; without it answer 409 (a session-less legacy token cannot be tied to a session). `PUT` in one transaction: deactivate the account's other active phones (partial unique index `ON phone_push_devices(account_id) WHERE active`), then upsert by id: `ON CONFLICT (fcm_id) DO UPDATE SET account_id, session_id, auth_version, active=TRUE, last_seen_at=NOW(), created_at=CASE WHEN account_id changed OR NOT active THEN NOW() ELSE created_at END` and, when the account changed, `DELETE FROM phone_push_deliveries WHERE device_id=? AND state='Pending'` (D-17: never keeps sending the old account's alerts). Validate the id (`^[A-Za-z0-9_:-]{8,512}$`, ASSUMED shape) at the boundary.

Feature flag: `const mobilePushEnabled = () => process.env.MOBILE_PUSH_ENABLED === 'true'` next to `loginDevicesEnabled` (`LOGIN_DEVICES_ENABLED === 'true'` is the existing pattern `[VERIFIED: login-device-policy.ts]`; `.env.example` lists `LOGIN_DEVICES_ENABLED=false`). Flag off: the job returns `{configured:false}` early, routes answer 404, and `schema-readiness.ts` does not require the new tables (PR #39's dark-deploy rule, so `/api/health` is unaffected until John applies 087).

### Pattern 6: App - FID registration, auto-init off

Manifest additions:
```xml
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
<application ...>
  <meta-data android:name="firebase_messaging_installation_id_enabled" android:value="true" />
  <meta-data android:name="firebase_messaging_auto_init_enabled" android:value="false" />
  <meta-data android:name="com.google.firebase.messaging.default_notification_icon" android:resource="@drawable/ic_stat_library" />
  <service android:name=".push.LibraryMessagingService" android:exported="false">
    <intent-filter><action android:name="com.google.firebase.MESSAGING_EVENT" /></intent-filter>
  </service>
  <activity android:name=".MainActivity" android:launchMode="singleTop" ... />   <!-- tap -> onNewIntent -->
```
`[CITED: firebase.google.com/docs/cloud-messaging/android/get-started]` for the flag, `onRegistered(installationId: String)`, and manual `FirebaseMessaging.getInstance().register()` when auto-init is off. Auto-init off means the SDK never contacts Google until the student opts in (D-11), and the existing `android:allowBackup="false"` already prevents the restore-from-backup 404 trap `[VERIFIED: AndroidManifest.xml; CITED: firebase troubleshooting]`.

Flow: `PushRepository.enable()` (after permission): `FirebaseMessaging.getInstance().register()` then read the id via `FirebaseInstallations.getInstance().id` (reading the FID does not by itself register with FCM, so `register()` must come first; Customer.io guide, MEDIUM) and `PUT` it. `onRegistered(fid)` fires after `register()`, on FID change, and on routine sync; if the account is signed in with choice yes, `PUT` again (this also refreshes the server's `last_seen_at`). `PushRepository.disable()` / sign-out: `unregister()` plus `DELETE`. Wrap the Firebase calls behind a small `PushClient` interface so JVM tests use a fake.

In FID mode `getToken()` / `deleteToken()` throw `IllegalStateException` `[CITED: FirebaseMessaging reference]`, so never mix the two models.

### Pattern 7: App - permission, channels, private notification

```kotlin
// Source: [CITED: developer.android.com/develop/ui/views/notifications/notification-permission and build-notification]
val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> onResult(granted) }
// API 33+: launcher.launch(Manifest.permission.POST_NOTIFICATIONS); API 26-32: skip, notifications are allowed by default
// Blocked check (both): NotificationManagerCompat.from(context).areNotificationsEnabled()
// Open settings (API 26 == minSdk, no version guard):
Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

// Channels at Application.onCreate (idempotent): "reminders" (IMPORTANCE_DEFAULT), "announcements" (IMPORTANCE_LOW or DEFAULT)
//   each setLockscreenVisibility(Notification.VISIBILITY_PRIVATE)
val publicVersion = NotificationCompat.Builder(ctx, channel).setSmallIcon(R.drawable.ic_stat_library)
    .setContentTitle("STI Library: new update").build()
NotificationCompat.Builder(ctx, channel)
    .setSmallIcon(R.drawable.ic_stat_library).setContentTitle(title).setAutoCancel(true)
    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(publicVersion)
    .setContentIntent(PendingIntent.getActivity(ctx, 0, openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
// notify() with a FIXED id per channel so a second push replaces the first instead of stacking
```
Targeting 36 the app controls when the permission dialog appears; Android 13+ installs start with notifications off; the app must do its own `areNotificationsEnabled()` check; a swipe-away does not change state `[CITED: notification-permission page]`. Deny state: do not rely on `shouldShowRequestPermissionRationale` to decide "never ask again" for D-12; D-12 is satisfied by the app's own stored choice (`no`) after any denial, and the switch deep-links to settings when `areNotificationsEnabled()` is false. Nothing else needed from `shouldShowRequestPermissionRationale`.

### Pattern 8: Per-account choice and sign-out (D-14, D-15)

`PushPreferences`: a separate plain `SharedPreferences("smartlib_push")` with keys `choice_<accountId>` = `yes|no` (absent = unset). Not in `SessionStorage` (so the encrypted store, its fakes and `clear()` stay untouched) and not Compose state (so `LogoutClearsStateTest`'s reflection scan ignores it), which is exactly the deliberate exception D-14 asks to be tested. Backup is already off for all prefs. Add a test: seed a choice, call `logout()`, assert (a) every Compose state field cleared, (b) `choice_<id>` still `yes`, (c) another account id reads `unset`.

`logout()` today captures the token and refresh token, clears local state, then `revokeServerSession { ... }` on `backgroundScope` `[VERIFIED: AuthSessionRepository.kt:447-470]`. Extend it: before clearing, capture `pushRegistered`; after clearing, the same background job does `DELETE push/phone` using the captured bearer (explicit `Authorization` header like `deviceLogout("Bearer $token")`), then the existing revoke call. Order matters: unregister while the access token still works, then revoke. If the access token already expired the DELETE 401s harmlessly, and the lazy liveness check (Pattern 1) still stops pushes once the revoke lands. Also call `FirebaseMessaging.getInstance().unregister()` locally (best-effort; guard for FID mode and for "not initialised"). `onServerSessionEnded` -> `endLocalSession()` needs no extra call: the server already considers that session dead, and the next `onRegistered` is ignored because nobody is signed in.

The session captured in `onRegistered` must be validated: only `PUT` if `session.isAuthenticated` and the stored choice for `session.accountId` is `yes` (use `auth.tracked`-style account re-check so a late reply never writes for another account, as WR-02 requires).

### Pattern 9: Foreground suppression and tap navigation (D-22, D-20)

- Foreground state: `Application.registerActivityLifecycleCallbacks` with a started-activity counter in `STIOrmocLibraryApp` (zero dependencies). `onMessageReceived` runs on a worker thread with a short budget (docs: "several seconds"; the class reference says about 20 s `[CITED]`); Firebase says to do anything long in WorkManager. Do not await the network there: `if (foreground && signedIn) STIOrmocLibraryApp.instance.libraryRepository.lists.loadNotifications()` launched on the app's background scope, return immediately. Foreground but signed out: show the normal notification (there is nothing to refresh).
- Tap: `PendingIntent` to `MainActivity` with an extra (for example `open_notifications=true`); `launchMode="singleTop"`; both `onCreate` (cold start) and `onNewIntent` set a Compose flag held in a small `PushNavigation` object (not in `LibraryRepository`, so it needs no clearing and does not trip `LogoutClearsStateTest`). `DashboardScreen` consumes it in a `LaunchedEffect` and calls the existing `openStackedRoute(DashboardRoute.Notifications.route)` (already used at lines ~265, 466, 600). Signed-out tap: `restoreSession()` returns false, the Login screen shows, and the flag survives until the next `DashboardScreen` composition after sign-in (D-20). Clear the flag when consumed.

### Anti-Patterns to Avoid
- **Adding an idle clause to the liveness predicate** - silences every closed phone.
- **A `notification` block in the FCM message** - when the app is backgrounded the system tray would show the server's text, bypassing the local safe titles and the private lock-screen version (D-18/D-19). Data-only only.
- **Registering with FCM on app start** (auto-init) - contacts Google before consent.
- **Mixing `getToken()` and FID mode** - throws `IllegalStateException`.
- **Putting the choice into `SessionStorage` or a repository `mutableStateOf`** - gets cleared at sign-out or fails the logout scan.
- **Relying on `INSERT ... ON CONFLICT` for dedupe alone across accounts** - always also join `n.user_id = account's user_id` at claim time.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Service-account OAuth for FCM | A general Google auth client | The ~25-line RS256 JWT + token POST above with `node:crypto`/`node:https` | Precedent `vapidHeaders`; Google documents the exact claim set |
| Permission dialog | Custom permission flow | `ActivityResultContracts.RequestPermission` | Official Compose pattern |
| Lock-screen privacy | Own redaction logic | `VISIBILITY_PRIVATE` + `setPublicVersion` + channel `lockscreenVisibility` | System enforces it |
| Play services check | Package-manager probing | `GoogleApiAvailability.isGooglePlayServicesAvailable(...) == ConnectionResult.SUCCESS` | Handles disabled/outdated services |
| Delivery queue / retry / backoff | New scheduler | The `web_push_deliveries` shape (`state`, `attempts`, `next_attempt_at`, `SKIP LOCKED`) | Proven in this codebase |
| Timezone math | A date library | Manila is a fixed UTC+8 with no DST: `(utcHour + 8) % 24`, in one tested pure function | No dependency needed; test the 20:59/21:00/06:59/07:00 edges |
| FCM request retries | Custom queue | `phone_push_deliveries.next_attempt_at` | Already the model |

**Key insight:** push only has to answer three questions per phone per minute (is it live, what is new, is it a good time), and all three are SQL over rows that already exist.

## Runtime State Inventory

Not a rename/refactor/migration phase (greenfield feature). Omitted, with one carry-over: production has a live `library_login_sessions` table (and an unmatched migration `037_mobile_sessions`, per 07-SERVER-PR.md) that migration 087 only references by foreign key; no stored data is renamed.

## Common Pitfalls

### Pitfall 1: Idle sign-out predicate kills push
**What goes wrong:** Phones stop receiving pushes ten minutes after the app closes.
**Why:** The API guard requires `last_activity_at>NOW()-INTERVAL '10 minutes'`; copying it into the claim query makes every closed phone "dead".
**Avoid:** Liveness = `revoked_at IS NULL` + `auth_version` + Active (+ `remembered_until` if set). Test: a session with `last_activity_at` an hour old still receives.
**Warning sign:** Pushes only arrive within 10 minutes of using the app.

### Pitfall 2: FID mode vs token mode confusion
**What goes wrong:** `IllegalStateException` from `getToken()`, or the server sends to an FID in a field Google ignores.
**Avoid:** Commit to FID: manifest flag, `register()`/`unregister()`/`onRegistered`, server `fid` field. The first server+device check must send one real message to an FID (Open Question 1).

### Pitfall 3: High priority data messages that show nothing
**What goes wrong:** FCM may lower priority for apps whose high-priority messages do not produce a user-visible notification (it looks at 7 days of behaviour per app instance) `[CITED: firebase.google.com/docs/cloud-messaging/android-message-priority]`.
**Avoid:** Always post a notification, including for an unknown `type`, except the deliberate foreground case (D-22). Never swallow a message. The server should only send HIGH for these user-facing categories (it does).

### Pitfall 4: Work done inside `onMessageReceived`
**What goes wrong:** Network in the callback runs past the allowed window and the process is killed.
**Avoid:** Post the notification first; hand refresh to a background coroutine.

### Pitfall 5: Cross-account leakage on a shared phone
**What goes wrong:** Phone shared by student A and B; A's registration keeps delivering after B signs in (Core Value).
**Avoid:** FID/id is unique in the table; `PUT` rebinds `account_id`/`session_id`, resets the baseline, deletes the old account's `Pending` deliveries; claim joins `n.user_id` to the device account's user; app calls `unregister()` + `DELETE` on sign-out. PGlite test: register under A, enqueue A's notification, re-register under B, run job, assert nothing for A is sent.

### Pitfall 6: Out-of-order commits and duplicates
**Avoid:** Per-(device, notification) rows with `UNIQUE(device_id, notification_id)` and `ON CONFLICT DO NOTHING` (a high-water mark by `notification_id` could skip a row whose transaction commits late).

### Pitfall 7: `google-services.json` in a public repo
**What goes wrong:** The file is public by Firebase's own account ("considered public") but Firebase "generally do[es] not recommend including the app's Firebase config file ... in source control" for open-source projects `[CITED: firebase.google.com/docs/projects/learn-more]`. `Nabzyu/STI_ILMS_Mobile` is PUBLIC `[VERIFIED: gh repo view]`.
**Avoid:** Keep `app/google-services.json` untracked via `app/.gitignore` (the root `.gitignore` is one of Ethan's dirty files; do not stage it), conditional plugin apply, and a short doc step ("download from the Firebase console to `app/`"). Restrict the Firebase API key in Google Cloud to the package and Firebase APIs.

### Pitfall 8: Route collisions and merge conflicts with PR #39
**Avoid:** `/push/phone` is two segments, no `/:id` clash. PR #39 also edits `job-runner.jobs.ts` (adds `mobile-refresh-purge` to `JOB_NAMES` and handlers), `job-runner.jobs.test.ts`, `ScheduledJobsPanel.tsx` and `schema-readiness.ts`; keep our edits to appended lines and expect a trivial rebase for whichever merges second. PR #39's migration is `039_mobile_refresh_tokens.sql` and says its number is tentative; main's README and `.cursor/agent-protocol.md` both say the next free number is `087` `[VERIFIED: README tail, agent-protocol.md line 109]`. Add a Change log row reserving 087 as Phase 7 did.

### Pitfall 9: Dirty working tree in this repo
`DashboardScreen.kt` and `DashboardOverviewScreen.kt` (the two natural places for the opt-in card and the tap handler) are already modified by Ethan (`git status`). Interactive `git add -p` is unavailable here. Before editing them, either Ethan commits/stashes his UI edits or the executor builds a patch of only its own hunks and stages with `git apply --cached`. Put new UI in new files and touch these two with the smallest possible hooks. Also modified: `.gitignore`, `gradle.properties`, `.planning/config.json` (never stage).

### Pitfall 10: Emulator without Google services
The AVDs are `google_apis` images with `PlayStore.enabled=false` (`Pixel_5` API 36, `Sti_Api26`) `[VERIFIED: ~/.android/avd config.ini]`. FCM clients need Android 7.0+ with Google Play services or an emulator with Google APIs `[CITED: FCM get-started]`, so they should work, but this is unproven here; keep a physical phone as fallback.

## Code Examples

### Pure message parsing (unit-testable, no Android types)
```kotlin
// Source: design from D-18/D-19/D-21; titles are Claude's discretion
data class PushMessage(val type: String, val count: Int)
enum class PushChannel(val id: String) { Reminders("reminders"), Announcements("announcements") }

fun parsePush(data: Map<String, String>): PushMessage =
    PushMessage(
        type = data["type"].orEmpty().take(32),
        count = data["count"]?.toIntOrNull()?.coerceIn(1, 999) ?: 1,
    )                                                    // never throws; unknown type still notifies

fun PushMessage.channel() = if (type == "announcement") PushChannel.Announcements else PushChannel.Reminders
fun PushMessage.title(): String = if (count > 1) "You have $count library updates" else when (type) {
    "reservation_ready" -> "Reservation ready"
    "due_soon" -> "Book due soon"
    "overdue" -> "Book overdue"
    "fine" -> "New fine"
    "clearance" -> "Clearance update"
    "print_ready" -> "Print job ready"
    "announcement" -> "New announcement"
    else -> "STI Library: new update"                  // also the lock-screen text via setPublicVersion
}
```

### Card visibility and switch state (pure)
```kotlin
enum class PushChoice { Unset, Yes, No }
fun showOptInCard(playServices: Boolean, serverAvailable: Boolean, choice: PushChoice, signedIn: Boolean) =
    signedIn && playServices && serverAvailable && choice == PushChoice.Unset        // D-10/D-12/D-25/D-26
fun showSwitch(playServices: Boolean, serverAvailable: Boolean, signedIn: Boolean) =
    signedIn && playServices && serverAvailable
```

### Quiet hours (pure, server)
```ts
// Manila is UTC+8 all year (no DST). Held while 21:00 <= hour < 07:00 (D-04).
export const manilaHour=(now:Date)=>(now.getUTCHours()+8)%24
export const isQuietHour=(now:Date)=>{const h=manilaHour(now);return h>=21||h<7}
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `getToken()` / `onNewToken()` / `deleteToken()` registration tokens | `register()` / `onRegistered(fid)` / `unregister()` with Firebase Installation ID and manifest flag | Deprecated in firebase-messaging 25.1.0 (2026-06-16) `[CITED: release notes]` | Build the new feature on FID |
| HTTP v1 `message.token` | `message.fid` (token field still accepts an FID during the transition) | Reference marks `token` deprecated `[CITED: REST reference]` | Server stores one generic id column and sends it as `fid` |
| `firebase-messaging-ktx` | Plain `firebase-messaging` | KTX removed from BoM in 34.0.0 | Do not add KTX |
| Legacy FCM send API / server keys | HTTP v1 with OAuth2 access token | Legacy shut down earlier | Use only v1 |
| InstanceId token validation API | HTTP v1 `validate_only` | The old API is decommissioned 2027-09-29 `[CITED: troubleshooting]` | Do not use it |

**Deprecated/outdated:** `onMessageSent`, `onSendError`, `FirebaseMessaging.send` (upstream messaging decommissioned).

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | FCM `ttl` of 6 h (`21600s`) is a sensible stale-limit for time-sensitive reminders | Pattern 3 | Low; a constant, easy to change. A phone offline for a day would otherwise get stale "due soon" |
| A2 | FCM default send quota (about 600k messages/min/project) is far above school scale | Pitfalls | None at this scale; the real limit is the 60 s Vercel function, handled by the batch cap |
| A3 | Data messages are not delivered to a force-stopped app (standard Android behaviour); not covered by the Firebase pages I read | Pattern 9 / validation | Manual test expectation; the student must open the app once after a force-stop |
| A4 | `google-services` 4.6.0 works with AGP 9.0.1 and `org.gradle.configureondemand=true` | Standard Stack | Build break at the first task; fallback is google-services 4.5.0, then initialising `FirebaseApp` with `FirebaseOptions` built in code (no plugin) |
| A5 | Server id format `^[A-Za-z0-9_:-]{8,512}$` fits both FIDs and legacy tokens | Pattern 5 | A too-strict regex would reject real ids; loosen after seeing a real FID |
| A6 | `VISIBILITY_PRIVATE` + `setPublicVersion` shows only the public text on a secure lock screen; an unsecured lock screen shows full content regardless | Pattern 7 | Verify on the emulator with a PIN set |
| A7 | `ProcessLifecycleOwner`/`lifecycle-process` may not be on the classpath, so an `ActivityLifecycleCallbacks` counter is used | Pattern 9 | Either works; counter is the safe choice |
| A8 | Reading the FID via `FirebaseInstallations.getInstance().id` after `register()` is the right way to get the value to upload when `onRegistered` has not fired yet | Pattern 6 | If `onRegistered` always fires after `register()`, the explicit read is redundant; upload from `onRegistered` only |
| A9 | `google_apis` AVD images receive FCM without a signed-in Google account | Environment | Falls back to a physical phone |
| A10 | The in-app `Fine` mapping (violation records, not adjustments, not lost-book charges) matches what Ethan means by "new fine" | Pattern 2 | Wrong audience for the `fine` push; see Open Question 2 |
| A11 | `lostbook` and `fine adjusted` rows deliberately do not push | Pattern 2 | Same as A10 |

## Open Questions (RESOLVED)

All seven are resolved, each inline below (plan check, 2026-11-24). None is left open for planning or execution.

1. **FID send is not proven end to end.** RESOLVED: by the plan 10-05 spike (Tasks 2-3), which records exactly one of `FID send: fid-ok`, `FID send: token-field-ok` or `FID send: failed`. Documented fallback: `token-field-ok` switches the server constant `FCM_TARGET_FIELD` to `token` in plan 10-08; `failed` stops for Ethan with the token-mode change (app registration-token API, manifest FID flag removed) as a gap to approve.
   - Known: client API and `fid` field are documented; the REST page says `token` also accepts an FID.
   - Unclear: nothing here has been run; no Firebase project exists yet.
   - Recommendation: Wave 0 spike once Ethan's Firebase project exists: register on an emulator/phone, upload the FID, send one data message with the server's `fcm-sender` (a small `apps/api/scripts/send-test-phone-push.ts` reading the key from an untracked file). If `fid` fails, send the same id in `token`; if both fail, switch to token mode (remove the manifest flag, use `getToken`/`onNewToken`). Server tables are id-agnostic.

2. **What counts as a "new fine" (D-01)?** RESOLVED by D-27 (Ethan): only a violation record whose incident carries a fine pushes `fine`; warnings with no fine, lost-book charges and fine adjustments stay in-app only. Implemented and pinned by fixtures in plan 10-06 Task 2.
   - Known: the only student-facing "fine issued" notice is "Library violation recorded" (`conduct:{id}:recorded`), which is also sent for warnings with no fine (the row's `source_id` is either the fine id or the incident id, so the two cannot be told apart in the notification row). "Fine adjusted" may be a reduction. "Lost book charge confirmed" (`Lost Book`, `lost-report:{id}:confirmed`) is a money charge.
   - Recommendation: map `conduct:%:recorded` to `fine` with the neutral title "New fine" being slightly wrong for warnings; either accept it, or tighten by joining `conduct_incidents.fine_id IS NOT NULL` through the incident id (needs one more read of the schema). Ask Ethan whether lost-book charges should also push. Planner should present this as a decision checkpoint, not guess.

3. **Dirty working tree overlap** (Pitfall 9): who commits Ethan's `DashboardScreen.kt` / `DashboardOverviewScreen.kt` edits first? RESOLVED by D-28: his edits stay uncommitted; our call-site lines are staged by hunk in plans 10-07 and 10-10, with commit-diff gates.

4. **Students whose semester has ended.** On `main`, semester end is a computed check (`semesterAccessEnded`) in the API guard, not a stored revoke (PR #39 adds revokes). The claim query does not evaluate it. Recommendation: accept (they get no more due-date pushes only if the session is revoked); ask John whether to call `semesterAccessEnded` per account in the job. RESOLVED: accepted as a known limit for this draft; plan 10-08 lists it as a question for John in the PR body and FOR-JOHN note. No plan calls `semesterAccessEnded` in the job.

5. **`remembered_until` on phone sessions.** Check PR #39 `completeMobileSignIn` (login-security.service.ts line ~72 inserts `remembered_until`) for the value, so the liveness predicate matches the 30-day deadline and push stops with the session. RESOLVED (checked on `origin/main`): migration `032_login_devices.sql` adds `library_login_sessions.remembered_until timestamptz`, `login-security.service.ts` writes it at sign-in, and `login-device-policy.ts` exports `DEVICE_DEADLINE_SQL = (remembered_until IS NULL OR remembered_until>NOW())`. The plan 10-01 liveness predicate uses the same clause (with the job's injected clock), so whatever deadline PR #39 writes applies with no change; plan 10-08 states this as a fact, not a question.

6. **Notification small icon.** No monochrome status-bar icon exists (only a launcher foreground). Task: add `drawable/ic_stat_library.xml` (a bell vector); without it Android renders the launcher icon as a white square. RESOLVED by plan 10-02 Task 2 (`res/drawable/ic_stat_library.xml`).

7. **Emulator/device:** which device does Ethan test on (see Pitfall 10)? RESOLVED in the plans: AVDs `Pixel_5` (API 36) and `Sti_Api26` (API 26), both `google_apis`; if an AVD cannot receive FCM, plan 10-05 Task 2 switches to Ethan's physical phone and records the device used.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| Node.js | Server tests / typecheck | yes | v24.22.0 | none needed |
| Java (JDK) | Gradle | yes | OpenJDK 25.0.4.1 | none needed |
| adb | Device checks | not on PATH in the shell used | present at `$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe` per CLAUDE.md | use full path with `MSYS_NO_PATHCONV=1` |
| Emulator images | Push receive tests | `Pixel_5` (API 36) and `Sti_Api26` (API 26), both `google_apis`, `PlayStore.enabled` off | n/a | physical Android phone with Google Play services |
| Firebase project + `google-services.json` | Any device test | no (Ethan creates it, D-23) | n/a | Server and JVM tests proceed without it; device checks wait |
| Service-account key | Real FCM send | no (John, Vercel secret) | n/a | Fake sender in tests; Ethan can use his own project's key locally for the spike, kept out of git |
| StiOrmocLibrary clone | Server work | yes, read-only at `C:/Users/Ethan/Documents/github/StiOrmocLibrary` | `origin/main` at `91f0f50` | Create a separate worktree for the PR (never touch the clone's working tree) |
| `gh` | Draft PR | yes (authenticated for this repo) | n/a | none |

**Missing with no fallback:** Firebase project (blocks device verification only).

## Validation Architecture

> `workflow.nyquist_validation` is `true` in `.planning/config.json`.

### Test Framework
| Property | Server | App |
|----------|--------|-----|
| Framework | `node:test` + PGlite (`@electric-sql/pglite`) | JUnit 4.13.2 (no Robolectric, MockK or Turbine) |
| Config file | `apps/api/package.json` scripts | `app/build.gradle.kts` |
| Quick run | `cd apps/api && node --test src/modules/notifications/phone-push.test.ts` | `./gradlew :app:testDebugUnitTest --tests "*Push*" --console=plain` |
| Full suite | `npm test` and `npm run typecheck` at repo root (`npm test -w @sti-library/api`) | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` (264 baseline) |

### Phase Requirements -> Test Map
| Req ID | Behavior | Test Type | Automated Command / Check | File Exists? |
|--------|----------|-----------|---------------------------|--------------|
| SRV-04 | Migration is rerunnable, RLS on, no grants; `/api/health` not affected with flag off | PGlite | `node --test .../phone-push.migration.test.ts` | Wave 0 |
| SRV-05 | 404 disabled / 503 unconfigured / 200 available; register idempotent; delete works; no `sessionId` -> 409 | PGlite + route test | `phone-push.routes.test.ts` | Wave 0 |
| SRV-06 | Second phone replaces first; id moved to another account rebinds and drops pending; revoked session / bumped `auth_version` / deactivated account stops sends; idle 1 h still sends | PGlite | `phone-push.test.ts` | Wave 0 |
| SRV-07 | One fixture per trigger/dedupe pair: pushes exactly the D-01 set, Faculty included, nothing for receipts/attendance/returns; only `notification_timestamp >= registered_at` (a row created before registration and released after it does not push); deleted/expired/unpublished announcement excluded; ownership join | PGlite | `phone-push.eligibility.test.ts` | Wave 0 |
| SRV-08 | `isQuietHour` at 20:59/21:00/06:59/07:00 Manila; held rows send at 07:00; row deleted before 07:00 is dropped | unit + PGlite with injected clock | `phone-push.rules.test.ts` | Wave 0 |
| SRV-09 | 1 row -> count 1; 3 same type -> count 3; mixed reminders -> `updates`; announcements separate; at most two sends per device per run (D-29) | PGlite + fake sender | `phone-push.rules.test.ts`, `phone-push.eligibility.test.ts` | Wave 0 |
| SRV-10 | JWT claims/signature verify with the matching public key; message body has only `fid`, `data.type`, `data.count` (strings), `android.priority HIGH`; 404 retires, 429/503 backs off, token cached and refreshed on 401; no id in thrown messages | unit with fake transport | `fcm-sender.test.ts` | Wave 0 |
| SRV-11 | `JOB_NAMES` contains `phone-push`; handler returns numbers/booleans only; flag off returns `{configured:false}`; web push and email jobs unchanged | unit | `job-runner.jobs.test.ts` | exists, edit |
| SRV-12 | Draft PR body, FOR-JOHN note, no migration applied | manual review | PR checklist | Wave 0 |
| PSH-01 | App builds with and without `google-services.json`; manifest merge has service, flag, no `getToken` use | build | `./gradlew :app:assembleDebug` with file moved away and back | Wave 0 |
| PSH-02/03 | `showOptInCard` / `showSwitch` truth table; availability mapping (200 / 404 / 503 / IOException -> hidden, session untouched) | JVM unit + fake API (`routedLibraryApi`) | `PushPolicyTest`, `PushAvailabilityTest` | Wave 0 |
| PSH-04/05 | Permission state function (API level, granted, notifications enabled) and "never re-ask" rule; opening settings intent built correctly | JVM unit (pure) + emulator for the dialog | `PushPolicyTest`; emulator check E2 | Wave 0 |
| PSH-06 | Switch off calls `DELETE` and `unregister`; switch on re-registers | JVM unit with fake `PushClient` + fake API | `PushRepositoryTest` | Wave 0 |
| PSH-07 | Choice per account survives `logout()`, everything else cleared, other account reads unset | JVM unit extending `LogoutClearsStateTest` style | `PushChoiceSurvivesLogoutTest` | Wave 0 |
| PSH-08 | Sign-out issues `DELETE` with the captured bearer before the revoke, never blocks, `CancellationException` rethrown | JVM unit (pattern `SignOutRevokeTest`) | `PushSignOutTest` | Wave 0 |
| PSH-09 | Sign-in/restore with choice yes registers; with unset/no does not; a late `onRegistered` after account switch writes nothing for the old account | JVM unit | `PushRegistrationGuardTest` | Wave 0 |
| PSH-10/11 | `parsePush`, `title`, `channel` tables including unknown/garbage input, count clamp, combined text | JVM unit | `PushMessageTest` | Wave 0 |
| PSH-12 | Foreground rule (`foreground && signedIn` -> no banner) as a pure decision function | JVM unit; behaviour on emulator E4 | `PushMessageTest` | Wave 0 |
| PSH-13 | Pending-open flag set by intent, consumed once, survives sign-in | JVM unit on `PushNavigation`; flow on emulator E5 | `PushNavigationTest` | Wave 0 |

Emulator / device checks (cannot be JVM tested; `MSYS_NO_PATHCONV=1`; never type credentials, Ethan signs in with the dedicated test account; no borrow submits on production):
- **E1** Android 13+ AVD: card -> Turn on -> system dialog -> registered; deny path shows nothing again (D-12).
- **E2** Android 8-12 AVD (`Sti_Api26`): same card, no dialog.
- **E3** Real data message from the spike script: background and app-killed delivery, safe title, channel, secure lock screen shows only "STI Library: new update" (PIN set).
- **E4** App open: no banner, list and unread count update.
- **E5** Tap in all three states (background, killed, signed out -> sign in -> list) via a real notification and, for signed out, via `adb shell am start -n com.example.stismartlib/.MainActivity --ez open_notifications true` (under D-30 a sign-out empties the tray, so the signed-out case stands for a notice left after a server-side session end).
- **E6** Mute the Announcements channel in Android settings; an announcement shows nothing, a reminder and an `updates` push still show (D-21; under D-29 `updates` never carries an announcement).
- **E7** Positive control first: a send while signed in shows. Then sign-out (the tray empties, D-30) and a send to the old id: the sender prints 404 UNREGISTERED or 200, and nothing shows; the server half (registration inactive) waits for John's deploy.
- **E8** Production APK against the real (unchanged) server: card and switch are hidden, nothing crashes, session unaffected (D-25).

### Sampling Rate
- **Per task commit:** the quick command for the touched side.
- **Per wave merge:** server `npm test` + `npm run typecheck`; app full Gradle command (264+ green).
- **Phase gate:** both suites green, E1-E8 recorded, `graphify update .` run, before `/gsd-verify-work`.

### Wave 0 Gaps
- [ ] Server worktree off `origin/main`, branch for the draft PR, migration `087_phone_push.sql` and all test files above.
- [ ] Firebase project from Ethan, then the FID send spike (Open Question 1) before the app work depends on the FID field.
- [ ] `PushClient`, `PlayServicesCheck`, `PushPreferences` as interfaces with fakes in `app/src/test/.../support/`.
- [ ] First app build proving google-services 4.6.0 + AGP 9.0.1 (A4).
- [ ] Decision on Open Question 2 (what counts as a fine) and on dirty-tree handling (Pitfall 9).

## Security Domain

`security_enforcement` is not disabled in config, so this applies.

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | yes | Registration routes behind the existing JWT guard; tied to `sessionId` so an ended session cannot keep receiving |
| V3 Session Management | yes | Liveness joins `library_login_sessions.revoked_at` and `auth_version`; sign-out unregisters |
| V4 Access Control | yes | Registration acts only on the caller's `account_id`; claim joins `n.user_id` to the device owner; RLS on both new tables with `REVOKE ALL ... FROM PUBLIC, anon, authenticated` like 058 |
| V5 Input Validation | yes | Regex + length on the id; `type`/`count` parsed defensively on the phone; parameterized SQL only |
| V6 Cryptography | yes | RS256 via `node:crypto`, never hand-rolled primitives; no secrets in code |
| V7 Error Handling / Logging | yes | No FID, token, key or message text in logs, errors or job results (`counts()`); redaction as in `cleanJobError` |
| V8 Data Protection | yes | Payload carries only category code and count (D-19); app text is local; nothing personal in FCM |
| V12/V13 API / Config | yes | Service-account key only in Vercel env; fixed Google hostnames, no redirects, short timeouts |

### Known Threat Patterns

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Shared/sold phone keeps receiving the previous account's alerts | Information disclosure | Rebind on `PUT`, drop pending, ownership join, `unregister()` on sign-out, lazy session liveness |
| Attacker registers a victim's id under their own account | Spoofing / Tampering | Ids are device-generated and not guessable; payload has no personal data, so worst case is a wrong category count; document |
| Lock-screen shoulder surfing | Information disclosure | `VISIBILITY_PRIVATE` + public version; safe titles only |
| Service-account key leakage | Information disclosure | Vercel secret only; never in git, chat or vault; not logged; JWT/token only in memory |
| Notification text injection / oversized `type` | Tampering | Local mapping table; unknown -> generic notice; clamp count; length cap |
| Push spam / abuse of the send path | DoS | Only the job sends; per-run device cap; per-device grouping; no public send endpoint |
| Stale or restored FID after restore-from-backup | Tampering | `allowBackup=false` already set; 404 `UNREGISTERED` retires the row |
| PII in the public repo | Information disclosure | `google-services.json` untracked; no real ids in tests or docs |

## Sources

### Primary (HIGH confidence)
- StiOrmocLibrary `origin/main` (read this session via `git show`): `web-push.ts`, `notifications.routes.ts`, `job-runner.jobs.ts`, `notification.worker.ts`, `queued-overdue-reminders.ts`, `book-request-events.ts`, `conduct.service.ts`, `clearance.service.ts`, `printing.service.ts`, `jwt-auth.middleware.ts`, `login-device-policy.ts`, `login-security.service.ts`, `058_push_and_document_retention.sql`, `001_from_baseline.sql` (notifications table), `vercel.json`, `.cursor/agent-protocol.md`, `database/supabase/README.md`, `docs/runbooks/durable-job-runner.md`.
- `origin/feat/mobile-refresh-token` (PR #39): `mobile-refresh.service.ts`, `039_mobile_refresh_tokens.sql`, diffstat.
- This repo: `AuthSessionRepository.kt`, `SessionStore.kt`, `LibraryApi.kt`, `MainActivity.kt`, `NavGraph.kt`, `STIOrmocLibraryApp.kt`, `LogoutClearsStateTest.kt`, `TestDoubles.kt`, `AndroidManifest.xml`, `libs.versions.toml`, `app/build.gradle.kts`.
- Google Maven metadata and POM/AAR for firebase-bom 35.2.0, firebase-messaging 26.0.2, google-services 4.6.0, play-services-base.
- https://firebase.google.com/support/release-notes/android (25.1.0 deprecations, 26.0.x)
- https://firebase.google.com/docs/cloud-messaging/android/get-started (FID, `onRegistered`, `register()`)
- https://firebase.google.com/docs/reference/android/com/google/firebase/messaging/FirebaseMessaging and `.../FirebaseMessagingService`
- https://firebase.google.com/docs/reference/fcm/rest/v1/projects.messages and `.../ErrorCode`
- https://firebase.google.com/docs/cloud-messaging/manage-tokens (staleness, UNREGISTERED handling)
- https://firebase.google.com/docs/cloud-messaging/android-message-priority
- https://firebase.google.com/docs/cloud-messaging/auth-server and https://developers.google.com/identity/protocols/oauth2/service-account
- https://firebase.google.com/docs/android/setup (BoM, plugin 4.6.0)
- https://firebase.google.com/docs/projects/learn-more (config file is public; not recommended in open-source source control)
- https://developer.android.com/develop/ui/views/notifications/notification-permission and `.../build-notification`; https://developer.android.com/reference/android/provider/Settings (`ACTION_APP_NOTIFICATION_SETTINGS`, API 26)

### Secondary (MEDIUM confidence)
- https://docs.customer.io/integrations/sdk/android/whats-new/fid-migration.md (FID mode pitfalls: reading the FID does not register; `getToken` not returned)

### Tertiary (LOW confidence)
- None used for decisions; every `[ASSUMED]` item is in the Assumptions Log.

## Metadata

**Confidence breakdown:**
- Server design and SQL: HIGH. Read the code and schema, patterns copied from `web-push.ts` and PR #39.
- Standard stack versions: HIGH for versions; MEDIUM for google-services on AGP 9.0.1 (unproven).
- FCM FID model: MEDIUM. Documented by Firebase, new, not run.
- Android permission/channel/lock-screen behaviour: HIGH from official docs; lock-screen rendering needs a device check.
- Notification category mapping: MEDIUM-HIGH. Values quoted from code; `fine` semantics need Ethan's decision.
- Pitfalls: HIGH.

**Research date:** 2026-11-24
**Valid until:** 2026-12-08 (14 days). Firebase is mid-migration (FID), and PR #39 and `main` move quickly.
