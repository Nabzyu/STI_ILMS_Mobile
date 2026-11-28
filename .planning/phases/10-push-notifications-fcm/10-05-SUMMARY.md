---
phase: 10-push-notifications-fcm
plan: 05
subsystem: push
tags: [fcm, firebase-installations, push, profile, compose, spike]

requires:
  - phase: 10-push-notifications-fcm
    provides: 10-02 Firebase wiring and safe notification, 10-03 server sender script, 10-04 /push/phone routes
provides:
  - Profile switch "Phone notifications" wired through PushRepository to FCM register/unregister and PUT/DELETE /api/v1/notifications/push/phone
  - PushClient interface (NoPushClient, FirebasePushClient in FID mode), PushPreferences (per-account yes/no choice)
  - Spike result: the server's own sender reaches this phone's FID while the app is killed and the screen is locked
affects: [10-06, 10-07, 10-08, 10-09, 10-10, 10-11]

actuals:
  tokens: 8351   # chars/4 over git diff plan_head_before..HEAD in the app repo (33405 chars)
  tasks: 3
  commits: 1   # MEASURED: git rev-list --count 264490877097c4e55d5061e864fb1725df240864..HEAD
plan_head_before: 264490877097c4e55d5061e864fb1725df240864
plan_head_after: 12f74870ce70ea1c84844687f4f36eaa6f11317d

tech-stack:
  added: []
  patterns:
    - "PushRepository sits behind the LibraryRepository facade like the other sub-repositories; writes go through auth.tracked with an account re-check right before the call (WR-02)"
    - "PushClient hides FID versus token mode; a failed spike would only change FirebasePushClient"

key-files:
  created:
    - app/src/main/java/push/PushClient.kt
    - app/src/main/java/push/PushPreferences.kt
    - app/src/main/java/data/PushRepository.kt
    - app/src/main/java/network/dto/PushPhoneDtos.kt
    - app/src/main/java/dashboard/account/PhoneNotificationsRow.kt
    - app/src/test/java/com/example/stismartlib/PushRepositoryTest.kt
    - app/src/test/java/com/example/stismartlib/support/PushDoubles.kt
  modified:
    - app/src/main/java/network/LibraryApi.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt
    - app/src/main/java/dashboard/account/ProfileScreen.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt
    - app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt

key-decisions:
  - "FID mode works: the server's own sender (apps/api/scripts/send-test-phone-push.ts, default id field) delivered to the killed app; FCM_TARGET_FIELD stays the FID field and 10-08 does not flip it"
  - "PushRepository.loadChoice() and LibraryRepository.loadPhonePushChoice() added (outside the plan file list) so the switch shows the stored choice after a restart; a LaunchedEffect keyed on the account id calls it"

requirements-completed: [PSH-06, PSH-10, PSH-11]

coverage:
  - id: D1
    description: "Switch on stores Yes, registers once with FCM and sends one PUT {id}; off stores No, sends one DELETE and unregisters once"
    requirement: PSH-06
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/PushRepositoryTest.kt (enable and disable cases)"
        status: pass
      - kind: device
        ref: "Pixel_5 AVD: toggle off then on issued DELETE then PUT /api/v1/notifications/push/phone (logcat okhttp lines, both 404 from today's production)"
        status: pass
    human_judgment: false
  - id: D2
    description: "A failed PUT (404, 503, offline) keeps Yes, shows the error through userFacingMessage and never ends the session; a reply after logout writes nothing"
    requirement: PSH-06
    verification:
      - kind: unit
        ref: "PushRepositoryTest (404 body {\"message\":\"Route not found.\"}, IOException, reply after logout(), CancellationException)"
        status: pass
      - kind: device
        ref: "Pixel_5: 404 shows 'This feature is not available right now.' in the row, switch stays on, session intact"
        status: pass
    human_judgment: false
  - id: D3
    description: "LogoutClearsStateTest scans the push repository's Compose state"
    requirement: PSH-06
    verification:
      - kind: unit
        ref: "LogoutClearsStateTest (repo.push in owners)"
        status: pass
    human_judgment: false
  - id: D4
    description: "One real data message to the killed, locked app posts 'Reservation ready' on the reminders channel with private visibility; the lock screen shows only 'STI Library: new update'"
    requirement: PSH-10
    verification:
      - kind: device
        ref: "dumpsys notification --noredact on Pixel_5 (API 36): pkg=com.example.stismartlib, android.title=Reservation ready, channel=reminders, vis=PRIVATE; public title 'STI Library: new update'"
        status: pass
      - kind: device
        ref: "Lock-screen screenshot with 'Hide sensitive content' (see Spike result for the path)"
        status: pass
    human_judgment: true
  - id: D5
    description: "Full app suite green"
    requirement: PSH-06
    verification:
      - kind: unit
        ref: "./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest: 326 tests per variant, 0 failures, 0 errors (baseline 316, +10 PushRepositoryTest)"
        status: pass
    human_judgment: false

duration: 2 sessions (Task 1, then the device spike)
completed: 2026-11-28
status: complete
---

# Phase 10 Plan 05: Phone notifications switch and the FID spike Summary

**The Profile switch "Phone notifications" now registers this phone with FCM (Firebase installation id) and the server through every app layer, and a real data message from the server's own sender reached the killed, PIN-locked emulator and showed only "STI Library: new update" on the lock screen.**

FID send: fid-ok

## Spike result

- **Outcome line:** `FID send: fid-ok` (the first attempt, default id field; no `--field token` rerun was needed).
- **Who ran the sends:** the continuation executor agent, authorised by Ethan through the orchestrator. Ethan did the human steps (signed in with the dedicated test account, turned the switch on, tapped Allow). The service-account key was passed only as a path through `FCM_SERVICE_ACCOUNT_FILE` and never opened, printed or copied.
- **Device:** AVD Pixel_5, API 36, google_apis, camera-less, project `sti-ormoc-library`.
- **Script output (both sends):** `FCM status 200 ok`.
- **Conditions:** app process killed with `am kill` (confirmed `pidof` empty), PIN 1234 set, screen locked, then one `reservation_ready` message sent. A new process appeared within seconds and posted the notification.
- **Dumpsys tokens on API 36 (reuse for E4 to E7):** the NotificationRecord line reads `NotificationRecord(...: pkg=com.example.stismartlib user=UserHandle{0} id=1001 tag=null importance=3 key=0|com.example.stismartlib|1001|null|10216: Notification(channel=reminders ... flags=AUTO_CANCEL ... vis=PRIVATE publicVersion=Notification(channel=reminders ... vis=PRIVATE)))`. Further down, `android.title=String (Reservation ready)` for the private version and `android.title=String (STI Library: new update)` for the public version. The plan's verify tokens matched unchanged: `pkg=com.example.stismartlib`, `Reservation ready`, `channel=reminders`, `vis=PRIVATE` (all four grep OK; a second send confirmed it). The `vis=0` line inside the block is the numeric form; `vis=PRIVATE` is the first line's form.
- **Lock-screen screenshot:** `C:/Users/Ethan/AppData/Local/Temp/claude/eab1970b765e7d9e/8a3bc6a5-859d-43db-bedf-4831d8b753a2/scratchpad/lock-e3-hidden.png` shows the card "STI Library: new update" and nothing else from the app (not committed; scratch only). The scratch-only FID file and raw dumps stay in that same scratch folder; no FID, key or token value is in this file.
- **Important device setting (finding for E4 to E7 and 10-11):** the AVD default is `lock_screen_allow_private_notifications=1` (show all content). With that default the lock screen showed the full private title "Reservation ready" (screenshot `lock-e3.png` in the same folder). Android only swaps in the public version ("STI Library: new update") when the user chooses "Hide sensitive content". For the check I set `settings put secure lock_screen_allow_private_notifications 0`, re-sent, and restored it to `1` afterwards. So `vis=PRIVATE` plus the public version works as designed, but a student on the default setting will see "Reservation ready" on a locked phone. The title is generic (no book, no name) so no personal data leaks either way. Later device checks that look at the lock screen must set that setting first.
- **Cleanup:** PIN cleared (`locksettings clear --old 1234`, `get-disabled` true), setting restored, screen unlocked, app still signed in, no sign-out.
- **No fallback needed:** 10-08 must NOT flip the server `FCM_TARGET_FIELD`; FID stays the target.

## Accomplishments

- **Tracer (Task 1, commit 12f7487):** `PushClient` (interface, `NoPushClient`, `FirebasePushClient` doing `FirebaseMessaging.register()` then the installation id with a 20 s timeout), `PushPreferences` (plain prefs `smartlib_push`, key `choice_<accountId>`, outside `SessionStore` per D-14), `PushRepository` (enable, disable, clear, Compose state `currentChoice`, `isSaving`, `pushError`), facade members on `LibraryRepository`, `registerPushPhone` and `unregisterPushPhone` in `LibraryApi`, and the Profile row `PhoneNotificationsRow` (stateful) with `PhoneNotificationsRowContent` (stateless, light and dark previews). PushRepositoryTest has 10 tests; LogoutClearsStateTest includes `repo.push`; a mutation check was done.
- **Device (Task 2):** with the debug APK from 12f7487, the switch stores `choice_46=yes`, registers with FCM and sends `PUT /api/v1/notifications/push/phone` (31-byte body, matches `{"id":"<22 chars>"}`). Production answers 404, the row shows "This feature is not available right now.", the switch stays on and the session stays up, as intended before 10-07.
- **Full suite:** `:app:testDebugUnitTest :app:testReleaseUnitTest` both 326 tests, 0 failures (baseline 316).

## Task Commits

| Task | Name | Commit |
| ---- | ---- | ------ |
| 1 | Tracer: Profile switch on -> FCM register -> PUT /push/phone; off -> DELETE + unregister | `12f7487` |
| 2 | Human-action: key, sign-in, switch on | no commit (device state; verified) |
| 3 | Spike send to the killed, locked app | no commit (device check; result recorded above) |

## Deviations from Plan

**1. [Rule 2 - Missing critical] Stored choice reloaded after restart.** `PushRepository.loadChoice()` and `LibraryRepository.loadPhonePushChoice()` were added (outside the plan's file list, inside `PushRepository.kt` and `LibraryRepository.kt`, which are on the list), and the row calls them from a `LaunchedEffect` keyed on the account id. Without it the switch showed off after a process restart even though Yes was stored.

**2. [Plan defect, not an app bug] Task 2's automated verify looks in the wrong directory.** It runs `ls files | grep PersistedInstallation`, but Firebase Installations writes `PersistedInstallation.<hash>.json` to the app's `no_backup/` directory on this version, so the verify fails even when registration worked. The first continuation run stopped on that, then a logcat-captured off/on toggle showed the app sent DELETE then PUT correctly. Verified with the corrected check: `ls no_backup` shows `PersistedInstallation*` and `smartlib_push.xml` contains `>yes<`. Later plans that check for the FID file (10-09, 10-10) should use `no_backup/`. The FID was read from that JSON with `sed` straight into a scratch file and never printed (22 characters).

**3. [Plan addition] Lock-screen setting** `lock_screen_allow_private_notifications` set to 0 for the lock-screen assertion and restored (see Spike result).

**Documented shortcut:** `FirebasePushClient.register` awaits the Google `Task` with `Tasks.await` on `Dispatchers.IO` under a 20-second timeout; `Tasks.await` is not cancellable, so a cancelled caller waits out the timeout in the background. Upgrade to a callback-based suspend wrapper if cancellation latency ever matters.

## Issues Encountered

- First verify of Task 2 appeared to fail (see Deviation 2); resolved without code change.
- The emulator screen shows black for a few seconds after wake while the lock UI redraws; the lock-screen screenshot was retaken after waiting.

## Known Stubs

None. (Until 10-07 adds the availability check, the switch shows for any signed-in user on a Play-services phone and today's production answers 404; this is the intermediate state the plan describes, not a stub.)

## User Setup Required

The spike used a service-account key outside every repo. Ethan may delete that key in the Firebase console after the spikes in 10-09 and 10-10; John makes his own for Vercel.

## Threat Flags

None beyond the plan's threat model. T-10-24 held: the key was passed by path only, the FID lived only in a scratch file, and no output line contained "private_key".

## Next Phase Readiness

10-06 and 10-07 build on the proven FID mode. 10-07 should add the server availability check behind `showPhoneSwitch`. For later device checks (E4 to E7): FID file is under `no_backup/`; dumpsys tokens are listed above; set `lock_screen_allow_private_notifications` to 0 before judging the lock-screen text and restore it afterwards.

## Self-Check: PASSED

- Commit `12f7487` is an ancestor of HEAD; `10-05-SUMMARY.md`, `PushRepository.kt`, `PushClient.kt`, `PushPreferences.kt`, `PhoneNotificationsRow.kt` and `PushRepositoryTest.kt` exist.
- `git rev-list --count` from the plan-head ledger to HEAD printed 1 before this summary commit.
