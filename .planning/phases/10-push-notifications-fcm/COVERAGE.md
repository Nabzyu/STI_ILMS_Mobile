# Phase 10: API Coverage Matrix (FCM HTTP v1 + Firebase Messaging SDK)

**Written:** 2026-11-24 by the planner. Full coverage by default; every OPT-OUT has a reason tied to CONTEXT.md.
**External APIs:** Firebase Cloud Messaging HTTP v1 (server, StiOrmocLibrary draft PR) and the Firebase Messaging Android SDK 26.0.2 via BoM 35.2.0 (app).

## FCM HTTP v1 (server, `fcm-sender.ts` / `phone-push.ts`)

| capability | decision | reason |
|---|---|---|
| OAuth 2.0 service-account auth (RS256 JWT, `oauth2.googleapis.com/token`) | INTEGRATE | Only supported auth for v1; signed with `node:crypto`, no new dependency (D-23, SRV-10). Plans 10-01, 10-03 |
| `messages:send` to one device | INTEGRATE | At most two messages per phone per run: reminders combined (D-05) and announcements on their own (D-29). Plans 10-01, 10-06 |
| Target field `message.fid` | INTEGRATE | Firebase Installation ID is the current registration model; proven by the 10-05 spike before the app depends on it |
| Target field `message.token` | OPT-OUT | Deprecated in favour of `fid`; kept only as the documented fallback if the 10-05 spike shows `fid` fails (one constant, `FCM_TARGET_FIELD`) |
| `message.data` (string key/values) | INTEGRATE | Carries only `type` and `count` (D-19); nothing personal crosses Google |
| `message.notification` block | OPT-OUT | A notification block would show server text in the tray and bypass the app's safe titles and private lock-screen version (D-18, D-19) |
| `android.priority` | INTEGRATE | `HIGH`, because data messages default to `NORMAL` and these are time-sensitive (D-01) |
| `android.ttl` | INTEGRATE | `21600s` (6 h) so a phone offline for a day does not get stale "due soon" alerts (RESEARCH A1) |
| `android.collapse_key` | OPT-OUT | The app replaces its notification per channel with a fixed id; collapsing would also hide the combined count |
| `android.notification` (AndroidNotification) | OPT-OUT | Same reason as the notification block: data-only (D-18) |
| `android.restricted_package_name` | OPT-OUT | An FID is already scoped to one app instance; the field adds config with no safety gain |
| `android.direct_boot_ok` | OPT-OUT | The app's session store is not available before first unlock, and the lock-screen text is generic anyway |
| `android.fcm_options.analytics_label` / `fcm_options` | OPT-OUT | No analytics in this app (privacy; no Firebase Analytics SDK) |
| `apns` config (iOS) | OPT-OUT | Android only; there is no iOS app |
| `webpush` config | OPT-OUT | Browser push stays in `web-push.ts`, unchanged (D-09) |
| Topic messaging (`message.topic`) and conditions | OPT-OUT | The audience is per account from `notifications` rows (D-03); a topic cannot enforce ownership or session liveness (D-16, Core Value) |
| Device group messaging | OPT-OUT | One phone per account (D-17) |
| Multicast / batch send | OPT-OUT | The legacy batch endpoint is retired; v1 sends one message per call, and the job loops with a small concurrency cap (plan 10-06) |
| `validate_only` (dry run) | OPT-OUT | The payload is constant and the id is regex-checked at registration; 400 never retires a phone (plan 10-03) |
| Error codes `UNREGISTERED` (404), `SENDER_ID_MISMATCH` (403) | INTEGRATE | Retire the phone registration (mirrors `web-push.ts` retire on 404/410). Plan 10-03 |
| Error codes `INVALID_ARGUMENT` (400) | INTEGRATE | Marks the delivery Failed without retiring, so a payload or field problem cannot retire every phone. Plan 10-03 |
| Error codes `QUOTA_EXCEEDED` (429), `UNAVAILABLE` (503), `INTERNAL` (500), timeouts | INTEGRATE | Backoff `5 min * 2^attempts`, Failed after 5 attempts (web-push formula). Plan 10-03 |
| `401` on `messages:send` | INTEGRATE | Drop the cached access token and retry once. Plan 10-03 |
| `THIRD_PARTY_AUTH_ERROR` | OPT-OUT | Only raised for APNs and web push, which this sender never targets; it would map to a plain failed delivery |
| Instance ID / topic management API | OPT-OUT | No topics; the old token-validation API is being decommissioned |
| Upstream (device to server) messages | OPT-OUT | Decommissioned by Firebase |
| Delivery data export (BigQuery, FCM Data API) | OPT-OUT | No analytics; job results keep counts only (`counts()`) |

## Firebase Messaging Android SDK (app, `push/` package)

| capability | decision | reason |
|---|---|---|
| FID registration `register()` / `unregister()` / `onRegistered()` with `firebase_messaging_installation_id_enabled` | INTEGRATE | Current model (registration tokens deprecated in 25.1.0). Plans 10-02, 10-05, 10-09 |
| Registration-token API (get, delete, new-token callback) | OPT-OUT | Deprecated and throws in FID mode; only the documented fallback if the 10-05 spike fails both fields |
| `onMessageReceived` for data messages | INTEGRATE | Maps the code to local text and channel (D-18, D-19, D-21); dropped when no session is stored or the stored account did not choose Yes (D-30, plan 10-09); refresh instead of a banner in the foreground (D-22, plan 10-11). Plan 10-02 |
| Auto-init (`firebase_messaging_auto_init_enabled`) | OPT-OUT | Set to `false`: nothing contacts Google before the student opts in (D-10, D-11) |
| SDK auto-display of notification messages, default channel and default icon meta-data | OPT-OUT | The server sends data-only messages, so the SDK never displays anything itself |
| Topic subscribe / unsubscribe | OPT-OUT | No topics (see server table) |
| `onDeletedMessages` | OPT-OUT | The in-app Notifications list is the source of truth and reloads on open; nothing to recover |
| Message priority getters | OPT-OUT | The app posts a notification for every message it receives (RESEARCH Pitfall 3); priority does not change behaviour |
| Upstream send and its callbacks | OPT-OUT | Decommissioned |
| Delivery metrics export to BigQuery | OPT-OUT | No analytics |
| Firebase Analytics integration | OPT-OUT | Privacy: no analytics SDK in the app |
| Direct boot receipt | OPT-OUT | Same reason as `direct_boot_ok` |
| Android `POST_NOTIFICATIONS` runtime permission (API 33+) | INTEGRATE | Asked only after Turn on (D-10), never re-asked (D-12). Plan 10-07 |
| Notification channels | INTEGRATE | "Reminders" and "Announcements" (D-21). Plan 10-02 |
| Private lock-screen version (`VISIBILITY_PRIVATE` + public version) | INTEGRATE | Locked phone shows only "STI Library: new update" (D-18). Plan 10-02 |
| `GoogleApiAvailability` (play-services-base) | INTEGRATE | Hide the card and switch on phones without Google Play services (D-26). Plan 10-05 |
