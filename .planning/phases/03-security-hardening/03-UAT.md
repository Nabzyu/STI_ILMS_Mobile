---
status: testing
phase: 03-security-hardening
source: [03-VERIFICATION.md]
started: 2026-11-15T00:00:00Z
updated: 2026-11-15T00:00:00Z
---

## Current Test

number: 1
name: InMemorySessionStorage parallel read/write (backstop, 03-01)
expected: |
  A reader on an OkHttp thread sees either the old or the new session, never fields mixed from two sign-ins.
  Accept the single @Volatile immutable snapshot design, or add a concurrent save/read test.
awaiting: user response

## Tests

### 1. InMemorySessionStorage parallel read/write (backstop, 03-01)
expected: A reader on an OkHttp thread sees either the old or the new session, never fields mixed from two sign-ins. Accept the @Volatile single-snapshot design or add a concurrency test. (Related: code review WR-01, updateToken racing clear().)
result: [pending]

### 2. API 37+ localhost cleartext in release (backstop, 03-03)
expected: Cleartext to localhost and 127.0.0.1 is refused in release. Run the release build on an API 37 device, or accept research assumption A6 in writing (no API 37 image exists).
result: [pending]

### 3. Privacy prohibitions held (SEC-03, SEC-04, SEC-06)
expected: No logcat lines, UI dumps, URLs, school IDs, names, emails, codes or device serials in any file the phase wrote; the 03-05 debug-override sign-in used only the synthetic TEST0001 account. Verifier found no violation; human confirmation needed.
result: [pending]

## Summary

total: 3
passed: 0
issues: 0
pending: 3
skipped: 0
blocked: 0

## Gaps
