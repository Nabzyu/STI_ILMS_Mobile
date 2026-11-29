# Phase 10: Push Notifications (FCM) - Context

**Gathered:** 2026-11-24
**Status:** Ready for planning

<domain>
## Phase Boundary

Students and faculty get phone notifications for time-sensitive library events through Firebase Cloud Messaging (FCM), even when the app is closed. This reverses the 2026-11-16 "no FCM, SMTP email only" decision (PROJECT.md Key Decisions, 2026-11-24).

The work has two parts:
- **Server (StiOrmocLibrary):** phone push registration, a phone delivery path in the existing job runner, and the FCM sender. All of it goes in a draft PR for JohnBazty branched off `main`, independent of PR #39. No merge, no live migration and no deploy until he approves.
- **App (this repo):** Firebase messaging, the opt-in card, the settings switch, receiving and showing pushes, and removing the phone's registration on sign-out.

Out of this phase: background loading of notification details (needs the Phase 7 refresh token), changes to the email jobs, and changes to the web's browser push.

</domain>

<decisions>
## Implementation Decisions

Carried forward: draft PR for JohnBazty with no live migration until approval (Phase 7 pattern); no secrets in git, the Firebase service-account key lives only as a Vercel secret; no student personal data in logs, docs or the vault; Core Value: one account's data never reaches another.

### Which events push
- **D-01:** Push only time-sensitive notifications: published announcements, reservation ready, due soon, overdue, new fine, clearance updates (cleared or blocked), and print job ready for pickup. Routine ones (check-in/out recorded, book returned, receipts, payment records) stay in the in-app list only.
- **D-02:** Faculty get the same pushes as students.
- **D-03:** A push is triggered by the server's existing `notifications` rows (the audience authority, as the web push already does for announcements). No new notification logic: due-soon timing follows the server's current `scheduled_for` / `delivered_at` rules.
- **D-04:** Quiet hours: pushes created between 9 PM and 7 AM Philippine time (Asia/Manila) wait and go out at 7 AM. The in-app list still updates right away. A held push whose notification was deleted or expired before 7 AM is dropped.
- **D-05:** When several pushes are waiting for one phone at the same time (including the 7 AM batch), they go out as one combined push ("You have 3 library updates"), not one buzz each.
- **D-06:** Only notifications created after the phone registered are pushed. No catch-up push for older unread ones (same rule as the web's `published_at >= created_at`).
- **D-07:** All published announcements push, not only high-priority ones.

### Email vs push
- **D-08:** Emails keep going out exactly as today; push is added on top. The email jobs (`overdue-email.worker`, `book-request-email.worker`, and others) are not changed.
- **D-09:** The web's browser push and the phone push both fire for the same announcement. The existing `web-push.ts` behavior is unchanged.

### Permission and opt-out
- **D-10:** After the first sign-in, the dashboard shows a one-time card ("Get alerts for due dates and reservations", Turn on / Not now). Turn on shows Android's permission prompt on Android 13+ and then registers the phone with the server.
- **D-11:** The same opt-in card is required on Android 8 to 12, where notifications are allowed by default. Nobody gets pushes they didn't choose.
- **D-12:** Never re-ask. After Not now or a denial, only the settings switch turns push on. If Android has blocked notifications, the switch opens the phone's notification settings for the app.
- **D-13:** An in-app switch, "Phone notifications", lives in Profile/settings. Turning it off removes the phone's registration on the server, so pushes stop even if Android still allows them.
- **D-14:** The phone remembers each account's yes/no choice (the choice only, keyed by account ID, no personal data). After sign-out, the same student signing in again gets push back without being asked; a different student on that phone sees the card. The remembered choice is not a secret, but sign-out must still clear everything else (`LogoutClearsStateTest`).
- **D-15:** Sign-out removes the phone's registration on the server as a best-effort background call that never blocks sign-out (extends the Phase 1 `revokeServerSession` pattern). Local data is cleared first. — **Reversibility:** reversible.
- **D-16:** The server drops a phone's push registration whenever that phone's session ends without a sign-out: password change or reset, deactivation, access revoked, or another phone signing in and taking over. A lost or replaced phone stops getting alerts the moment it loses access (matches Phase 7 D-16). — **Reversibility:** costly — ties the registration to `library_login_sessions`, so the session-end paths in StiOrmocLibrary and their tests change too.
- **D-17:** Only the account's latest phone receives pushes (one phone per account, Phase 7 D-15). Registering a new phone moves push to it. A push token that moves to a different account (a shared phone) is rebound to the new account and never keeps sending the old account's alerts.

### What the phone shows
- **D-18:** Unlocked, a push shows a safe category title such as "Reservation ready", "Book due tomorrow" or "New fine", never a book title, name or amount. On a locked phone, Android's private lock-screen mode shows only "STI Library: new update".
- **D-19:** The FCM payload carries only a category code and a count (for example `type=reservation_ready`, `count=1`), never personal data. The app maps the code to its own text. This departs from the web push's empty payload on purpose, and nothing personal passes through Google. — **Reversibility:** one-way — the payload shape is a contract between the deployed server and every installed APK; changing it later needs a coordinated app and server release.
- **D-20:** Tapping a push opens the Notifications list, for both single and combined pushes. If the session has ended, sign-in comes first, then the list.
- **D-21:** Two Android notification channels: "Reminders" (due, overdue, fines, clearance, reservations, printing) and "Announcements". Students can mute announcements in Android settings and keep reminders.
- **D-22:** If the app is open when a push arrives, there is no system banner: the notification list and unread count refresh in place.

### Firebase project
- **D-23:** Ethan creates the Firebase project and adds John as an owner. The app's `google-services.json` comes from it (Claude decides whether it is committed, following Firebase guidance: it holds no secret, but check before committing). John adds the service-account key to Vercel when he deploys. The key never enters git, the chat or the vault.

### Defaults Claude picked (Ethan gave no preference, 2026-11-24; Ethan can override)
- **D-24:** Before PR #39 deploys, today's server ends the phone session when the student signs in on the web, so D-16 also stops phone push until the student next signs in on the phone (which re-registers it per D-14). Accepted as a known limit until #39 lands, after which phone and web sessions coexist (Phase 7 D-14). Document it in the PR note for John.
- **D-25:** Rollout: the server part sits behind a switch (for example `MOBILE_PUSH_ENABLED`, off by default), like `MOBILE_REFRESH_ENABLED`. The app shows the opt-in card and the settings switch only when the server reports phone push as available; a 404 or "disabled" reply hides them, so the APK works against production before John deploys.
- **D-26:** Phones without Google Play services (mostly newer Huawei) cannot get FCM. The app hides the card and the switch on those phones; they keep the in-app list and email.

### Decided after research (Ethan, 2026-11-24)
- **D-27:** "New fine" (D-01) pushes only for a violation record that carries a fine (`conduct:%:recorded` where the incident has a fine). Warnings with no fine, lost-book charges and fine adjustments stay in-app only. Resolves RESEARCH Open Question 2.
- **D-28:** Ethan's uncommitted changes in `dashboard/DashboardScreen.kt` and `dashboard/overview/DashboardOverviewScreen.kt` stay uncommitted and untouched. The opt-in card and the tap handling live in new files; those two dashboard files get only a minimal call-site line, staged by hunk (`git apply --cached` with only our hunk), never with `git add` of the whole file. Resolves RESEARCH Pitfall 9.

### Settled at plan check (orchestrator, 2026-11-24; reconciles D-05 with D-21 and D-15/D-17; Ethan can override)
- **D-29:** Announcements are never merged into a combined reminders push. A run sends each phone at most two pushes: one combined push for reminders (D-05) on the Reminders channel, and one for announcements (combined if several) on the Announcements channel. Muting Announcements in Android settings therefore silences every announcement (D-21).
- **D-30:** A push that arrives while no session is stored on the phone (signed out) is dropped, not shown. Sign-out also cancels the app's notifications already in the tray. D-20's signed-out path still applies to a notification that was in the tray before the session ended server-side.

### Decided during execution (Ethan, 2026-11-28)
- **D-31:** Refines D-18. The lock screen follows each student's Android setting: the notification stays VISIBILITY_PRIVATE with the public version "STI Library: new update", so a phone set to "Hide sensitive content" shows only the public text, while a phone on Android's default (show all content) shows the safe category title (e.g. "Reservation ready"). Titles never carry names, book titles or amounts, so this is acceptable. No code change. Found in 10-05 (E3): the Pixel_5 default `lock_screen_allow_private_notifications=1` shows the private title. Lock-screen checks (E3 and later) must set "Hide sensitive content" to see the public text.

### Decided for John's open PR questions (Ethan, 2026-11-29)
- **D-32:** A student whose semester access ended gets no phone pushes, even while the account is still Active. The push job reuses the server's existing semester-access rule (PR question 1).
- **D-33:** Only Students and Faculty can register a phone: `PUT /push/phone` answers 403 for other roles; `GET`/`DELETE` stay harmless for them (PR question 5).
- **D-34:** Migration 089: `phone_push_devices.account_id` gets `ON DELETE CASCADE` and `phone_push_devices(session_id)` gets an index (PR question 10; grants vs `service_role` stays a confirmation for John).
- **D-35:** Kept as built: a 400 fails that delivery and keeps the phone; run caps 200 phones / 8 in flight / 30 s; admin label "Phone alerts"; concurrency by `FOR UPDATE SKIP LOCKED` (PR questions 2, 3, 4, 7). Decided "not now": rate limit on register/unregister, a cleanup job for finished deliveries, anchored regex instead of ILIKE (PR questions 6, 8, 9).

### Claude's Discretion
- Server shape: extend `web_push_devices` / `web_push_deliveries` with a device kind, or add parallel phone tables, as long as D-16 and D-17 hold and it follows StiOrmocLibrary conventions (migration numbering from the current `main`, which is past `058`).
- FCM HTTP v1 sender: sign the service-account JWT with `node:crypto` like `vapidHeaders`, or add a library, whichever fits the server's no-extra-dependency style best. Retry, backoff and token retirement follow the existing `deliver()` pattern (retire on FCM's unregistered-token reply).
- Endpoint paths and field names under `api/v1/notifications/push...`, and how the server reports "phone push available".
- How the combined-push rule (D-05) picks a channel when a batch mixes reminders and announcements.
- Where the per-account choice (D-14) is stored on the phone, and where the opt-in card sits on the dashboard, using the existing `Elms*` / `Portal*` components.
- Category code list and the exact titles, as long as D-18 and D-19 hold.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Project decisions
- `.planning/PROJECT.md` — Key Decisions; the 2026-11-16 SMTP-only row is marked reversed on 2026-11-24
- `.planning/ROADMAP.md` — Phase 10 goal
- `.planning/phases/07-mobile-session-refresh-token/07-CONTEXT.md` — D-10 best-effort revoke on sign-out, D-14 phone and web coexist, D-15 second phone replaces first, D-16 replaced phone loses trust
- `.planning/phases/07-mobile-session-refresh-token/FOR-JOHN-mobile-refresh.md` — format of the note for John

### Server (StiOrmocLibrary `origin/main`; clone at `C:/Users/Ethan/Documents/github/StiOrmocLibrary`, read with `git show origin/main:<path>`; work in a separate worktree as in Phase 7)
- `apps/api/src/modules/notifications/web-push.ts` — existing browser push: device table, delivery queue, claim with `SKIP LOCKED`, backoff, retire on 404/410, empty payload rule
- `apps/api/src/modules/notifications/notifications.routes.ts` — `/push`, `/push/status` routes and the notification list routes
- `apps/api/src/modules/job-runner/job-runner.jobs.ts` — `JOB_NAMES`, the `announcement-push` job, `counts()` keeps results free of personal data
- `database/supabase/058_push_and_document_retention.sql` — `web_push_devices` / `web_push_deliveries` schema
- `apps/api/src/modules/notifications/notification.worker.ts` — when notifications get `delivered_at`
- `apps/api/src/modules/auth/login-security.service.ts` — `library_login_sessions`, session end paths for D-16

### App
- `docs/wiki/networking-and-api.md` — API conventions

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `data/AuthSessionRepository.kt` `logout()` (line ~447) and `revokeServerSession()` (line ~459): the best-effort server call on sign-out that D-15 extends.
- `data/AuthSessionRepository.kt` `onServerSessionEnded()`: server-side session end, where the local push choice must not leak to another account.
- `dashboard/notifications/NotificationsScreen.kt` and `DashboardListsRepository` `loadNotifications`: the tap target (D-20) and the in-place refresh (D-22).
- `network/LibraryApi.kt` notifications endpoints (line ~209): add the phone push register/unregister calls here.
- `dashboard/account/ProfileScreen.kt`: home for the "Phone notifications" switch (D-13).
- `ElmsSectionCard` / `ElmsBanner` / `PortalButton`: the opt-in card (D-10).

### Established Patterns
- Server: no personal data in job results or logs, parameterized SQL, feature switches read from env, PGlite tests.
- App: `ApiClient.unwrap`, `userFacingMessage`, rethrow `CancellationException`, `auth.tracked` guard so late replies never write for the wrong account (Phase 4 WR-02).
- `LogoutClearsStateTest`: sign-out clears all account state; the per-account push choice (D-14) is the one deliberate exception and needs a test saying so.

### Integration Points
- New: Firebase messaging service in the manifest, `POST_NOTIFICATIONS` permission, the two channels, the `google-services` Gradle plugin through `gradle/libs.versions.toml`.
- Sign-in success: re-register when the account's remembered choice is yes (D-14).
- Server job runner: a phone delivery job next to `announcement-push`, with the quiet-hours hold (D-04) and batching (D-05).

</code_context>

<specifics>
## Specific Ideas

- Card copy: "Get alerts for due dates and reservations" with Turn on / Not now.
- Switch label: "Phone notifications".
- Combined push: "You have 3 library updates".
- Locked phone: "STI Library: new update".
- Quiet hours 9 PM to 7 AM, Asia/Manila.

</specifics>

<deferred>
## Deferred Ideas

- Loading notification details in the background when a push arrives (needs the Phase 7 refresh token in production).
- Opening the related screen (reservations, fines) from a push instead of the list.
- Push replacing email to cut duplicates.

</deferred>

---

*Phase: 10-push-notifications-fcm*
*Context gathered: 2026-11-24*
