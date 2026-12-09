---
status: testing
phase: 05-theme-top-bar-and-ui-tests
source: [05-VERIFICATION.md]
started: 2026-12-09T13:38:11Z
updated: 2026-12-09T13:38:11Z
---

## Current Test

number: 1
name: Theme choice survives an app restart (CLN-05)
expected: |
  Signed in on the dedicated test account, switch the drawer to Dark, force-stop or swipe the app away, reopen: the app is dark from its first frame (only the launch splash may follow the system setting). Repeat with Light. Sign out: the theme stays.
awaiting: user response

## Tests

### 1. Theme choice survives an app restart (CLN-05)
expected: Chosen theme shows from the first frame after relaunch; only the splash may follow the system setting; sign-out keeps the theme
result: [pending]

### 2. Theme file holds no account data and is not cleared on sign-out (CLN-05 prohibitions)
expected: smartlib_theme holds only theme_mode; signing out leaves it in place
result: [pending]
