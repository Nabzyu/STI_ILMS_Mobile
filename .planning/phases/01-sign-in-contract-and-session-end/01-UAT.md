---
status: complete
phase: 01-sign-in-contract-and-session-end
source: [01-VERIFICATION.md]
started: 2026-11-12T14:12:59Z
updated: 2026-11-14T11:46:10.516Z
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
  status: failed
  reason: "User reported: i signed in and signed out and then on the entry code page it said the account is signed in on another device. sign out there, or switch  devices from the library website i am not signed in to any other devices right now"
  severity: major
  test: 1
  artifacts: []
  missing: []
