---
status: complete
phase: 10-push-notifications-fcm
source: [10-VERIFICATION.md]
started: 2026-11-29T11:10:00+08:00
updated: 2026-11-29T11:15:00+08:00
---

## Current Test

[testing complete]

## Tests

### 1. PR #48 marked ready for review
expected: `gh pr view 48 --repo JohnBazty/StiOrmocLibrary --json isDraft` prints false.
result: pass — gh pr view: isDraft false, title ends "(ready for review)" (Ethan)

### 2. WR-05: reopening from Recents does not replay a push tap
expected: Tap a push (Notifications opens), go back to the overview, leave the app, reopen it from Recents: the app shows the overview, not the Notifications list again.
result: pass — Pixel_5 API 36: push tap opened Notifications (Mark all as read present); back -> overview; Home; reopen from Recents -> overview, not Notifications. Note: the first send after a cold boot was lost while Play services started (FcmRetry); the second arrived.

### 3. IN-03: Turn on error toast survives the card leaving
expected: With the server answering non-200 (today's production, debug build with -Ppush.debugAvailable=true), tap Turn on on the opt-in card: the "could not be turned on" toast still appears after the card disappears.
result: pass — choice reset, card Turn on tapped (debug build, production 404): card left and the toast "This feature is not available right now." still showed (screenshot uat3-1.png); choice stored yes.

### 4. IN-04: Profile switch follows Android's notification permission
expected: With the choice Yes but Android notifications blocked for the app, Profile > Phone notifications reads off; after allowing them in Android settings and returning, it reads on (re-read on resume); tapping it while blocked opens the app's notification settings.
result: pass — choice yes + POST_NOTIFICATIONS revoked: Profile switch checked=false; tap opened AppNotificationSettingsActivity; after granting and returning (resume) switch checked=true.

## Summary

total: 4
passed: 4
issues: 0
pending: 0
skipped: 0
blocked: 0

## Gaps

Post-deploy (after John deploys and sets MOBILE_PUSH_ENABLED=true; not part of this UAT): E1 against a real production 200, and the server half of E7 (a DELETE leaves the phone row inactive and its pending pushes deleted).
