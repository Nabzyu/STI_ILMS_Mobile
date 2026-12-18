---
phase: 10-push-notifications-fcm
plan: 10
subsystem: android-push
tags: [fcm, push, navigation, notification-tap, singletop, e5]

requires:
  - phase: 10-push-notifications-fcm
    provides: 10-02 PushNotifier content intent, 10-05 sender and FID path, 10-09 sign-out safety
provides:
  - A tapped push opens the Notifications list from background, killed and signed-out states (D-20)
  - PushNavigation one-shot open request held outside the repository, consumed once by the dashboard
  - MainActivity singleTop with onNewIntent handling; the content PendingIntent carries open_notifications
  - Device check E5 passed on Pixel_5 (API 36)
affects: [10-11]

actuals:
  tokens: 2485   # chars/4 over git diff plan_head_before..HEAD (9938 chars; includes one other agent's docs commit)
  tasks: 2
  commits: 2   # MEASURED: git rev-list --count 1c0c9df..HEAD; one is this plan's (1c6cb2d), one is another agent's docs commit (836164b)
plan_head_before: 1c0c9df7564d25f94196e850b5b146e30e866488
plan_head_after: 836164b2b35358976670c893516cad98d71fd07a

tech-stack:
  added: []
  patterns:
    - "One-shot UI routing request as Compose state on a small object, not on the repository, so it survives the sign-in screen and needs no sign-out clearing"
    - "Dirty call-site file staged by building the index blob from HEAD (hash-object + update-index --cacheinfo)"

key-files:
  created:
    - app/src/main/java/push/PushNavigation.kt
    - app/src/main/java/dashboard/PushOpenEffect.kt
    - app/src/test/java/com/example/stismartlib/PushNavigationTest.kt
  modified:
    - app/src/main/java/com/example/stismartlib/MainActivity.kt
    - app/src/main/AndroidManifest.xml
    - app/src/main/java/push/PushNotifier.kt
    - app/src/main/java/dashboard/DashboardScreen.kt

key-decisions:
  - "The open request is read only on a fresh launch (savedInstanceState == null) and in onNewIntent, so a rotation cannot replay it"
  - "A plain launch never clears a pending request; only the dashboard consumes it, so a tap before sign-in still lands on the list after sign-in"

requirements-completed: [PSH-13]

status: complete
completed: 2026-11-29
---

# Phase 10 Plan 10: Notification tap opens the Notifications list Summary

**Tapping a phone notification now opens the Notifications list, after sign-in when needed: `PushNavigation` holds a one-shot request that `MainActivity` sets (fresh launch and `onNewIntent`, launchMode singleTop) and `PushOpenEffect` in the dashboard consumes once. Device check E5 passed for signed out, background, killed and rotation.**

## Accomplishments

- **Tracer (Task 1, `1c6cb2d`).** `PushNavigation` (`EXTRA_OPEN_NOTIFICATIONS = "open_notifications"`, `pendingOpen`, `onLaunch`, `consume`), `MainActivity` reads the extra in `onCreate` (only when `savedInstanceState` is null) and `onNewIntent`, manifest `launchMode="singleTop"`, `PushNotifier` puts the extra on the explicit, FLAG_IMMUTABLE content intent, `PushOpenEffect` runs `onOpen()` when `consume()` returns true, and `DashboardScreen` got exactly one line after `rememberNavController()`.
- **Tests.** `PushNavigationTest` has 4 cases: no extra leaves nothing pending, consume is true once, a later plain launch does not cancel a pending request (the signed-out path), and the extra name. `LogoutClearsStateTest` still passes (PushNavigation is not an owner).
- **Suite.** `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest`: 370 tests per variant, 0 failures, 0 errors (baseline 366, +4). `graphify update .` run.

## Task Commits

| Task | Name | Commit |
| ---- | ---- | ------ |
| 1 | Tracer: notification tap to Notifications list | `1c6cb2d` |
| 2 | Device check E5 (no code change) | none |

## Device check E5 (Pixel_5 emulator, API 36)

Debug build with `-Ppush.debugAvailable=true` installed from `1c6cb2d`; POST_NOTIFICATIONS granted; test account signed in by Ethan; I typed no credentials. Screenshots and dumps are in `C:/Users/Ethan/AppData/Local/Temp/claude/eab1970b765e7d9e/8a3bc6a5-859d-43db-bedf-4831d8b753a2/scratchpad/`. Dumps contain the test account's name and notices, so they stay in scratch and are not copied here.

- **E5 signed out: PASS.** Signed out, `am start -n com.example.stismartlib/.MainActivity --ez open_notifications true` showed the sign-in screen (`e5-signedout-login.png`); after Ethan signed in with the process kept alive, the app landed on the Notifications list (`e5-signedout-landing.png`, `e5-notif-dump.xml`). The intent stands in for tapping a tray notice whose session ended server-side (D-30).
- **E5 background: PASS.** App on the overview, sent Home, `reservation_ready` sent (`FCM status 200 ok`); the dumpsys count of "Reservation ready" went 0 to 1; tapping the notification in the shade (`e5-bg-shade.png`) opened the Notifications list (`e5-bg-landed.png`, `e5-bg-landed.xml`, marker present).
- **E5 killed: PASS.** `am kill` (not force-stop), pidof empty, send answered `FCM status 200 ok`, count 0 to 1. The push woke a process, so I `am kill`ed it again (pidof empty) before the tap, making the tap a true cold start. The tap opened the Notifications list (`e5-killed-landed.png`, `e5-killed-landed.xml`); the plan's automated check printed VERIFY_OK.
- **Rotation: PASS.** From the overview (after the list had been opened and left), rotating to landscape and back to portrait left the overview showing; the Notifications list did not open again. Auto-rotate restored to 1. `adb logcat -b crash` has no entry for the app.
- **NOTIF_MARK = `Mark all as read`** (content-desc and text on the Notifications list only). It is absent from the overview dump (`e5-overview-dump.xml`, count 0) and present in the list dump (`e5-notif-dump.xml`, count 1).
- Server script run only from the worktree `StiOrmocLibrary-push` on branch `feat/phone-push` (not edited); the key was passed by path and never opened; no output line contained "private_key". The FID scratch file was deleted.

## Deviations from Plan

### Auto-fixed Issues

**1. [Process] D-28 staging used the blob route, not `git apply --cached`.** Given 10-07's finding, the index blob for `DashboardScreen.kt` was built from HEAD (insert the line after `rememberNavController()`, `git hash-object -w`, `git update-index --cacheinfo`). `git diff --cached` showed only the one line at HEAD line 148.

**2. [Scope] API 26 not run.** The plan names Sti_Api26 as well; the orchestrator decided it is not required for this plan (nothing here is API-specific; 10-11 covers Sti_Api26). Only Pixel_5 was used.

**3. [Process] First FID read hung.** An `adb shell run-as ... sh -c` call with an unquoted glob hung through the Windows path layer; reran it with the whole command quoted for the device shell. No code or result impact.

## D-28 (Ethan's uncommitted dashboard edits)

N0 = 15 changed lines in `DashboardScreen.kt` before editing. Commit `1c6cb2d` changes exactly one line in that file, naming `PushOpenEffect`. After the commit the working-tree diff for the file is still 15 changed lines, the index is empty, and the dirty-file list is unchanged. `NotificationsScreen.kt` was not edited.

## Known Stubs

None.

## Threat Flags

None. T-10-44 held: the request is consumed only by `DashboardScreen`, which exists only after sign-in (E5 signed out). T-10-45: the content intent is explicit, FLAG_IMMUTABLE, one request code per channel. No new dependency.

## Notes for 10-11

Production still has no push routes, so the Profile switch shows "not available" after sign-in; this does not affect E5 because the sender targets the FID through FCM. The signed-in session on the emulator was Ethan's sign-in at about 01:55; sessions expire after about 40 minutes.

## Self-Check: PASSED

- `1c6cb2d` is an ancestor of HEAD.
- `PushNavigation.kt`, `PushOpenEffect.kt`, `PushNavigationTest.kt` exist; the manifest contains `launchMode="singleTop"`; `PushNotifier.kt` contains `EXTRA_OPEN_NOTIFICATIONS`.
- Screenshots listed above exist in the scratchpad.
