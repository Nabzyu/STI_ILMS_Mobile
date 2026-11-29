---
phase: 10-push-notifications-fcm
plan: 11
subsystem: android-push
tags: [fcm, push, foreground-refresh, channels, e2, e4, e6, wiki]

requires:
  - phase: 10-push-notifications-fcm
    provides: 10-05 sender and FID path, 10-09 sign-out safety and stored-choice check, 10-10 notification tap
provides:
  - An open, signed-in app reloads the notification list in place instead of posting a banner (D-22)
  - PushDisplay.Refresh, the foreground parameter of pushDisplayFor, STIOrmocLibraryApp.isInForeground
  - LibraryRepository.refreshNotificationsInBackground
  - Device checks E2 (API 26), E4 and E6 passed
  - Wiki pages describe phone push, the sign-out behaviour and what waits for John's deploy
affects: []

actuals:
  tokens: 4234   # chars/4 over git diff 469d8ab..39a764c (16937 chars; my two commits only)
  tasks: 2
  commits: 2   # MEASURED: rev-list 469d8ab..HEAD is 3; one is another agent's docs commit (2ab294a), so 2 are this plan's code and docs commits (b854b1d, 39a764c)
plan_head_before: 469d8ab5c6bfc519e4dafe5a6b24ccac5d9a4a7d
plan_head_after: 2ab294a4f340798d21f91aad76edde96c62dc249

tech-stack:
  added: []
  patterns:
    - "Foreground state from a started-activity counter in Application, no lifecycle-process dependency"
    - "Background refresh on a SupervisorJob IO scope that swallows non-cancellation failures; the FCM callback returns at once"

key-files:
  created:
    - app/src/test/java/com/example/stismartlib/PushBackgroundRefreshTest.kt
  modified:
    - app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt
    - app/src/main/java/push/PushMessage.kt
    - app/src/main/java/push/LibraryMessagingService.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/test/java/com/example/stismartlib/PushMessageTest.kt
    - docs/wiki/networking-and-api.md
    - docs/wiki/authentication-and-session.md
    - docs/wiki/known-gaps.md

key-decisions:
  - "Signed-out and not-Yes drops are evaluated before the foreground rule, so nothing refreshes or shows for them"
  - "refreshNotificationsInBackground returns its Job so tests can join it; the callback ignores it"

requirements-completed: [PSH-12, PSH-04, PSH-11]

status: complete
completed: 2026-11-29
---

# Phase 10 Plan 11: Foreground refresh and the last device checks Summary

**A push that arrives while the app is open and signed in now reloads the notification list quietly (`PushDisplay.Refresh`, `STIOrmocLibraryApp.isInForeground`, `LibraryRepository.refreshNotificationsInBackground`); E2, E4 and E6 passed on the emulators and the wiki records how phone push works.**

## Accomplishments

- **Tracer (Task 1, `b854b1d`).** `pushDisplayFor(data, signedIn, signedInChoseYes, foreground)` returns Drop for signed out or not Yes (whatever the foreground state), Refresh when foreground, otherwise Show. `LibraryMessagingService.onMessageReceived` launches the refresh and returns at once. NotificationsScreen.kt, DashboardScreen.kt and DashboardOverviewScreen.kt were not touched.
- **Tests.** `PushMessageTest` covers the four display rows plus the refresh case (signed out and not-Yes in both foreground states). `PushBackgroundRefreshTest` (3 cases): one `GET api/v1/notifications` is sent and the list fills; a 500 and an IOException throw nothing and never call `onSessionEnded`. Suite: 375 tests per variant (baseline 370, +5), 0 failures, 0 errors, rerun at the end after the docs commit.
- **Wiki (`39a764c`).** `networking-and-api.md` (the push/phone GET, PUT and DELETE, hide-on-any-non-200, payload codes, at most two pushes per phone per run, D-29), `authentication-and-session.md` (sign-out removes the registration and empties the tray; signed-out pushes dropped, D-30; per-account choice kept, D-14), `known-gaps.md` (E1 and the server half of E7 after John deploys; D-24 until PR #39). The plan's automated grep check passed.
- `graphify update .` ran after the code change.

## Task Commits

| Task | Name | Commit |
| ---- | ---- | ------ |
| 1 | Tracer: an open, signed-in app reloads the list in place | `b854b1d` |
| 2 | Device checks E2, E4, E6 and the wiki | `39a764c` (wiki; device checks need no code) |

## Device checks

Debug build with `-Ppush.debugAvailable=true` installed from `b854b1d` on both emulators. Ethan signed in; I typed no credentials. Screenshots, logs and dumps are in `C:/Users/Ethan/AppData/Local/Temp/claude/eab1970b765e7d9e/8a3bc6a5-859d-43db-bedf-4831d8b753a2/scratchpad/` (they hold the test account's name, so they stay in scratch).

- **E2 (Sti_Api26, Android 8.0.0): PASS.** After deleting `smartlib_push.xml` the overview showed the card ("Get alerts for due dates and reservations", Turn on, Not now; `e2-dash.xml`, `e2-card.png`). Tapping Turn on showed no permission dialog (`e2-after.xml` has no permission-controller text, `e2-after-turnon.png`), the card left, `smartlib_push.xml` holds `yes`, `no_backup/PersistedInstallation*.json` was created, and logcat shows `PUT api/v1/notifications/push/phone` answered 404 (expected, production has no push routes). No crash entry in `logcat -b crash`. Play services is present and usable on this image, so the D-26 hidden-card path did not apply.
- **E4 (Pixel_5, app open on the dashboard): PASS.** Two `reservation_ready` sends returned `FCM status 200 ok`; the dumpsys count of "Reservation ready" stayed 0; after 12 quiet seconds with 0 GETs, one `GET api/v1/notifications?limit=100` -> 200 appeared within 6 s of the send (`e4-log.txt`, `e4-before.png`, `e4-after.png`).
- **E6 (Pixel_5, app sent Home): PASS.** Announcements muted through the channel settings screen (dumpsys `mImportance=0`, original 3). `announcement --count 2` produced no notification record. `reservation_ready` showed on `channel=reminders` ("Reservation ready"). `updates --count 2` showed on `channel=reminders` ("You have 2 library updates", replacing the earlier one). The channel was restored afterwards (`mImportance=3`). Evidence: `e6-settings.png`, `e6-after.png`. The server half of D-29 is pinned by the 10-06 PGlite test.
- Sends ran only from the worktree `StiOrmocLibrary-push` on branch `feat/phone-push` (branch checked before each run, not edited); the key was passed by path and never opened; no output line contained "private_key"; the FID scratch file was deleted. Both emulators were left running and signed in.

## Deviations from Plan

### Auto-fixed Issues

**1. [Process] `pushDisplayFor` takes `foreground` as a required parameter.** The two existing 10-09 test calls were updated to pass `foreground = false`; behaviour for them is unchanged.

**2. [Process] Docs commit before the summary.** The wiki edits were committed (`39a764c`) while waiting for Ethan's sign-in on Sti_Api26, so the checkpoint left a clean tree. The commit count above excludes another agent's docs commit (`2ab294a`).

## Known Stubs

None. Production has no push routes, so release builds hide the card and Profile switch until John deploys (recorded in known-gaps.md); this is the plan's intended state.

## Threat Flags

None beyond the plan's threat model (T-10-46, T-10-47 mitigated as planned; no new dependency).

## Self-Check: PASSED

- b854b1d and 39a764c are ancestors of HEAD.
- Created and modified files exist, including `PushBackgroundRefreshTest.kt` and this summary.
- Ethan's dirty files remain unstaged and unedited.
