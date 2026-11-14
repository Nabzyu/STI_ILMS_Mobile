---
status: complete
phase: 03-security-hardening
source: [03-VERIFICATION.md]
started: 2026-11-15T00:00:00Z
updated: 2026-11-14T17:39:32.619Z
---

## Current Test

[testing complete]

## Tests

### 1. InMemorySessionStorage parallel read/write (backstop, 03-01)
expected: A reader on an OkHttp thread sees either the old or the new session, never fields mixed from two sign-ins. Accept the @Volatile single-snapshot design or add a concurrency test. (Related: code review WR-01, updateToken racing clear().)
result: pass (resolved by verifier: WR-01 fix 94cde25 adds @Synchronized writes and race test updateTokenRacingClearNeverRevivesTheSession; mutation check confirmed the test detects the defect)

### 2. API 37+ localhost cleartext in release (backstop, 03-03)
expected: Cleartext to localhost and 127.0.0.1 is refused in release. Run the release build on an API 37 device, or accept research assumption A6 in writing (no API 37 image exists).
result: pass (user accepted research assumption A6 in writing on 2026-11-15; not observed on an API 37 device)

### 3. Privacy prohibitions held (SEC-03, SEC-04, SEC-06)
expected: No logcat lines, UI dumps, URLs, school IDs, names, emails, codes or device serials in any file the phase wrote; the 03-05 debug-override sign-in used only the synthetic TEST0001 account. Verifier found no violation; human confirmation needed.
result: issue
reported: "A real account was used"
severity: major

## Summary

total: 3
passed: 2
issues: 1
pending: 0
skipped: 0
blocked: 0

## Gaps

- truth: "Device sign-ins in 03-04 and 03-06 used only a test account (no real student or staff account on an emulator)"
  gap_id: G-03-3
  status: resolved
  resolved_by: 03-07-PLAN.md
  resolved_at: 2026-11-15
  reason: "User reported: A real account was used"
  severity: major
  test: 3
  root_cause: "Operational: a real account signed in on the Pixel_5 (API 36, signed out in 03-05) and Sti_Api26 (API 26, still signed in) emulators. Repo files hold no personal data (scan of SUMMARY, VERIFICATION, REVIEW and wiki found none)."
  artifacts: []
  missing: []
  cleanup: "2026-11-15: user approved; `pm clear com.example.stismartlib` run on Sti_Api26 (API 26) and Pixel_5 (API 36). Both report no shared_prefs afterwards; API 26 cold-starts to the sign-in screen. Server-side device session not touched."
  debug_session: ""
