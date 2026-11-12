---
status: testing
phase: 01-sign-in-contract-and-session-end
source: [01-VERIFICATION.md]
started: 2026-11-12T14:12:59Z
updated: 2026-11-12T14:12:59Z
---

## Current Test

number: 1
name: Real-student sign-in on the live server
expected: |
  Debug build, sign in with a real student password and the emailed code; the dashboard loads. At most one wrong-password attempt, which shows "Invalid Student ID / Employee ID or password." Record pass or fail only, never an ID, name, email or code.
awaiting: user response

## Tests

### 1. Real-student sign-in on the live server
expected: Password plus emailed code signs in and the dashboard loads; a wrong password shows the invalid-credentials message. Record pass or fail only.
result: [pending]

### 2. Redirect to sign-in after a server-ended session
expected: While signed in on the emulator, sign in to the same account on the website, then pull to refresh in the app. The sign-in screen appears within about a second with the revoke banner, with no tap.
result: [pending]

### 3. Next account sees no previous data
expected: Sign in as account A, sign out (and separately force a server end), then sign in as account B. B sees none of A's books, history, fines, notifications, cart, attendance pass or viewer data.
result: [pending]

## Summary

total: 3
passed: 0
issues: 0
pending: 3
skipped: 0
blocked: 0

## Gaps
