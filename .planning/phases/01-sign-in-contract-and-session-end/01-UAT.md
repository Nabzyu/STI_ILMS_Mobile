---
status: complete
phase: 01-sign-in-contract-and-session-end
source: [01-VERIFICATION.md]
started: 2026-11-12T14:12:59Z
updated: 2026-11-14T14:30:00Z
---

## Current Test

[testing complete]

## Tests

### 1. Real-student sign-in on the live server
expected: Password plus emailed code signs in and the dashboard loads; a wrong password shows the invalid-credentials message. Record pass or fail only.
result: issue
reported: "i signed in and signed out and then on the entry code page it said the account is signed in on another device. sign out there, or switch  devices from the library website i am not signed in to any other devices right now"
severity: major

### 2. Redirect to sign-in after a server-ended session
expected: While signed in on the emulator, sign in to the same account on the website, then pull to refresh in the app. The sign-in screen appears within about a second with the revoke banner, with no tap.
result: pass

### 3. Next account sees no previous data
expected: Sign in as account A, sign out (and separately force a server end), then sign in as account B. B sees none of A's books, history, fines, notifications, cart, attendance pass or viewer data.
result: pass

## Summary

total: 3
passed: 2
issues: 1
pending: 0
skipped: 0
blocked: 0

## Gaps

- gap_id: G-01-1
  truth: "After signing out in the app, signing in again (password plus emailed code) on the same device succeeds and the dashboard loads"
  status: resolved
  resolved_by: 01-04-PLAN.md
  resolved_at: 2026-11-14
  reason: "User reported: i signed in and signed out and then on the entry code page it said the account is signed in on another device. sign out there, or switch  devices from the library website i am not signed in to any other devices right now"
  severity: major
  test: 1
  root_cause: "Production has LOGIN_DEVICES_ENABLED on. App sign-out is local only (LibraryRepository.logout -> endLocalSession), so the app's own server session stays un-revoked and active for up to 10 minutes; the app keeps no device cookie and sends no device_session_id, so /auth/login/verify sees it as another device and returns deviceSwitchRequired, which LoginFlow maps to the 'signed in on another device' copy."
  artifacts:
    - path: "app/src/main/java/data/LibraryRepository.kt"
      issue: "logout()/endLocalSession() never revoke the server session"
    - path: "app/src/main/java/network/LibraryApi.kt"
      issue: "no POST api/v1/auth/device/logout route"
    - path: "app/src/main/java/data/LoginFlow.kt"
      issue: "deviceSwitchRequired copy is a dead end when the 'other device' is this phone"
    - path: "app/src/main/java/network/dto/AuthDtos.kt"
      issue: "LoginData drops the server's switchToken"
  missing:
    - "Best-effort POST api/v1/auth/device/logout (Bearer token, header x-library-device: 1) in logout() before clearing the local session; ignore 404 DEVICE_DISABLED and network errors; must not trigger onSessionEnded"
    - "Unit test that logout calls the revoke route and still clears local data when it fails"
  debug_session: ".planning/debug/resign-in-after-signout-another-device.md"

## Re-test

- 2026-11-14: Test 1 re-run on the emulator after 01-04 (sign in, sign out, sign in again on the same device). User reported: pass. G-01-1 confirmed resolved.
