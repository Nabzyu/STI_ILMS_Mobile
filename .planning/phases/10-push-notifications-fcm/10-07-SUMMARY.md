---
phase: 10-push-notifications-fcm
plan: 07
subsystem: ui
tags: [fcm, push, opt-in, compose, permission, android]

requires:
  - phase: 10-push-notifications-fcm
    provides: 10-05 PushRepository, PhoneNotificationsRow and the FID registration path
provides:
  - GET api/v1/notifications/push/phone availability call; non-200, offline or unsupported phone hides all push UI and never ends the session
  - One-time opt-in card on the Student and Faculty dashboard (PushOptInCard, PushOptInCardContent)
  - PushPolicy pure rules (card, switch, Turn on action, switch action) with never-re-ask and the blocked-notifications settings deep link
  - Debug-only availability switch (BuildConfig.PUSH_DEBUG_AVAILABLE, Gradle property push.debugAvailable); false in release
affects: [10-08, 10-09, 10-11]

actuals:
  tokens: 9614   # chars/4 over git diff 7ae5290..HEAD (38455 chars, 13 files)
  tasks: 3
  commits: 2   # MEASURED: git rev-list --count 7ae5290..HEAD (no per-plan ledger file was written by the first agent; base is the 10-06 docs commit)
plan_head_before: 7ae5290
plan_head_after: 6f89ca6c0e8fa4734e3d98c367224708a886cff4

tech-stack:
  added: []
  patterns:
    - "Self-hiding stateful card plus a stateless Content composable that the previews render"
    - "Availability is Compose state on PushRepository; every non-200, IOException and ApiException maps to Hidden and is written only if still signed in as the same account"
    - "Pure PushPolicy functions hold every show/hide/ask rule so a JVM test covers each row"

key-files:
  created:
    - app/src/main/java/push/PushPolicy.kt
    - app/src/main/java/dashboard/overview/PushOptInCard.kt
    - app/src/main/java/network/dto/PushPhoneDtos.kt
    - app/src/test/java/com/example/stismartlib/PushAvailabilityTest.kt
    - app/src/test/java/com/example/stismartlib/PushPolicyTest.kt
  modified:
    - app/src/main/java/network/LibraryApi.kt
    - app/src/main/java/data/PushRepository.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/dashboard/account/PhoneNotificationsRow.kt
    - app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt
    - app/build.gradle.kts
    - app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt

key-decisions:
  - "Release cannot fake availability: PUSH_DEBUG_AVAILABLE is false in defaultConfig and release; only -Ppush.debugAvailable=true feeds the debug variant, and PushPolicyTest asserts false for release"
  - "push.refresh() runs inside refreshStudentData's coroutineScope but outside the failure count, so a failed availability GET never raises lastRefreshFailures"
  - "A failed Turn on does not hide the card (showPushOptInCard stays true while saving)"

patterns-established:
  - "D-28 hunk staging for a dirty call-site file: commit diff is exactly the call-site lines; the unstaged diff stays at N0"

requirements-completed: [PSH-02, PSH-03, PSH-04, PSH-05]

coverage:
  - id: E1a
    description: "E1 allow: the card shows after sign-in; Turn on shows the Android prompt; Allow registers, the card disappears, smartlib_push holds yes, the Profile switch is on"
    requirement: PSH-04
    verification:
      - kind: manual
        ref: "Pixel_5 API 36, debug -Ppush.debugAvailable=true; screenshots e1-allow-prompt.png, e1-allow-after.png"
        status: pass
    human_judgment: false
  - id: E1b
    description: "E1 deny / never re-ask: with the permission revoked and choice Unset the card shows; Turn on then Don't allow hides the card and stores no; after force-stop and reopen (session restored) the card stays hidden"
    requirement: PSH-05
    verification:
      - kind: manual
        ref: "Pixel_5; screenshots e1-deny-prompt-light.png, e1-deny-after-light.png, e1-deny-reopen-light.png; smartlib_push choice_46=no"
        status: pass
    human_judgment: false
  - id: E1c
    description: "Switch to settings: with choice no and notifications blocked, tapping the Profile Phone notifications switch opens the app's notification settings page (com.android.settings AppNotificationSettingsActivity, 'You haven't allowed notifications from this app')"
    requirement: PSH-05
    verification:
      - kind: manual
        ref: "Pixel_5; screenshot e1-switch-opens-settings.png"
        status: pass
    human_judgment: false
  - id: E8
    description: "E8: the debug build without the property installed over the signed-in app shows no card and no Profile Phone notifications row (today's production answers 404), no crash, still signed in; checked with choice no and again with choice Unset"
    requirement: PSH-03
    verification:
      - kind: manual
        ref: "Pixel_5; screenshots e8-no-debug-choice-no.png, e8-no-debug-choice-unset.png; the plan's automated adb check printed VERIFY_OK"
        status: pass
    human_judgment: false
  - id: U1
    description: "Truth tables for card, switch, Turn on and switch actions; GET reply mapping (200 yes, 404 route, 404 PHONE_PUSH_DISABLED, 503, IOException, unsupported phone, debug flag, late reply after logout); release BuildConfig false"
    requirement: PSH-02
    verification:
      - kind: unit
        ref: "PushAvailabilityTest (12) and PushPolicyTest (6); full suite 344 per variant, testDebugUnitTest and testReleaseUnitTest green"
        status: pass
    human_judgment: false

duration: continued across three agents
completed: 2026-11-28
status: complete
---

# Phase 10 Plan 07: Opt-in card and availability gate Summary

**The dashboard shows one "Get alerts for due dates and reservations" card only when the server answers 200 available, the phone has Play services and Firebase, and the account's choice is Unset; consent is asked once, and today's production (404) shows nothing.**

## Accomplishments

- **Tracer (Task 1, `6bc63b8`):** availability GET, `PushAvailability` state, the card, Turn on with the Android 13+ prompt then registration, debug-only `PUSH_DEBUG_AVAILABLE`. Two call-site lines in `DashboardOverviewScreen.kt`.
- **Rules (Task 2, `6f89ca6`):** `PushPolicy` pure functions, Profile switch uses `switchOnAction` and opens `ACTION_APP_NOTIFICATION_SETTINGS` when Android blocks notifications and the choice is No, light and dark previews of `PushOptInCardContent`.
- **Device checks (Task 3):** E1 allow, E1 deny and never re-ask, switch to settings, and E8 all pass on Pixel_5 (API 36).

## Task Commits

| Task | Name | Commit |
| ---- | ---- | ------ |
| 1 | Tracer: availability GET, card, Turn on, permission, register | `6bc63b8` |
| 2 | PushPolicy rules, settings deep link, previews | `6f89ca6` |
| 3 | Emulator checks E1 and E8 (no code change) | none |

## Device check results (Task 3)

Screenshots are in `C:/Users/Ethan/AppData/Local/Temp/claude/eab1970b765e7d9e/8a3bc6a5-859d-43db-bedf-4831d8b753a2/scratchpad/`.

- **E1 allow: PASS.** Card shown (`e1-start.png` dark, `e1-card-light.png` light); Turn on showed "Allow STI ILMS to send you notifications?" (`e1-allow-prompt.png`); Allow left POST_NOTIFICATIONS granted, the card gone (`e1-allow-after.png`), `choice_46` = yes, Profile "Phone notifications" switch checked.
- **E1 deny / never re-ask: PASS.** Permission revoked, flags cleared, prefs deleted, app reopened with the session restored: card shown. Turn on then Don't allow (`e1-deny-prompt-light.png`) left granted=false, `choice_46` = no, card gone (`e1-deny-after-light.png`); force-stop and reopen kept it hidden (`e1-deny-reopen-light.png`, 0 "Get alerts" nodes, still signed in).
- **Switch to settings: PASS.** Profile switch was off; tapping it opened `com.android.settings/...AppNotificationSettingsActivity` showing "You haven't allowed notifications from this app" (`e1-switch-opens-settings.png`).
- **E8: PASS.** Debug build without `-Ppush.debugAvailable` installed over the signed-in app: no card, no "Phone notifications" row in Profile, no crash (`adb logcat -b crash` empty), still signed in. Checked with choice no (`e8-no-debug-choice-no.png`) and with choice Unset (`e8-no-debug-choice-unset.png`), so the hiding comes from the server 404, not from the stored choice. The plan's automated check printed VERIFY_OK after choice no was restored.
- **Visual check:** card at font scale 1.3 in dark (`e1-card-dark-large.png`) and light (`e1-card-light-large.png`): title and body wrap, nothing clipped, both buttons visible. Dark mode: text and buttons legible. Observation, not fixed: the Lucide bell icon on the card is dark blue on the navy dark surface, so it is faint in dark mode (decorative; the title carries the meaning). Left for a later polish pass.
- **Not captured:** the Profile "Phone notifications" row at large font and in dark, because the Profile screen also shows the test account's school ID and email and no image-crop tool was available. Its on/off state and the settings jump were read from the UI hierarchy instead.
- **Observed, expected:** after Allow, the Profile row shows "This feature is not available right now." because registration hits today's production, which has no push route (404). The stored choice is yes and the switch reads on; the next plan wave and John's deploy resolve this.
- Device end state: Pixel_5 signed in on the dashboard, app data kept, night mode auto, font scale 1.0, POST_NOTIFICATIONS revoked, `smartlib_push` choice = no, installed build is debug without the debug-availability property. The emulator was not cleared or stopped because the orchestrator asked for it to stay signed in.

## D-28 (Ethan's uncommitted dashboard edits)

N0 = 9 changed lines in `DashboardOverviewScreen.kt` before editing. Commit `6bc63b8` changes exactly two lines in that file, both naming `PushOptInCard`. After the plan, `git diff -U0` for the file still gives 9 changed lines, and the index is empty. Nothing of Ethan's dirty list is staged or committed by this plan.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] push.refresh() placed outside the failure count**
- **Found during:** Task 1 (RefreshStudentDataTest)
- **Issue:** adding `push.refresh()` to the loads list would have counted a failed availability check as a refresh failure.
- **Fix:** launched inside `refreshStudentData`'s coroutineScope but outside the failure count; it never throws except CancellationException.
- **Commit:** `6bc63b8`

**2. [Design choice] showPushOptInCard stays true while Turn on is saving**
- The card shows its loading button rather than disappearing mid-request; on failure the card is still there to retry.

**3. [Known limit] Rare toast race on failed enable**
- A failed enable reports through a Toast and the Profile row shows the same error, so the message can appear twice in a rare ordering. Left as is.

**4. [Process] Hunk staging fell back to the blob route**
- The first `git apply --cached --unidiff-zero` landed one line early. The index blob was rebuilt from HEAD (`git hash-object -w` then `git update-index --cacheinfo`), and the staged diff then showed only the two PushOptInCard lines. This is the plan's own fallback route.

**5. [Process] No per-plan ledger file**
- The first agent did not write `gsd-plan-head-before-10-07`; `plan_head_before` is the 10-06 docs commit `7ae5290`, the HEAD at plan start, and `commits: 2` is measured from it.

## Test results

`./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest`: 344 tests per variant, 0 failures (baseline 326, +12 PushAvailabilityTest, +6 PushPolicyTest). Release `PUSH_DEBUG_AVAILABLE` is false.

## Known Stubs

None.

## Threat Flags

None. The only new network call is the availability GET to an existing API prefix, and it fails closed.

## Self-Check: PASSED

- `6bc63b8` and `6f89ca6` are ancestors of HEAD.
- `PushOptInCard.kt`, `PushPolicy.kt`, `PushAvailabilityTest.kt`, `PushPolicyTest.kt` exist.
- Screenshots listed above exist in the scratchpad.
