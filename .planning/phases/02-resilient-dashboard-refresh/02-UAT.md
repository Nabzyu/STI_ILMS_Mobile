---
status: testing
phase: 02-resilient-dashboard-refresh
source: [02-VERIFICATION.md]
started: 2026-11-14T00:00:00Z
updated: 2026-11-14T00:00:00Z
---

## Current Test

number: 1
name: REL-02 "faster" is met by the emulator timing
expected: |
  Ethan accepts "phase median below baseline median in one sitting" as the meaning of faster for REL-02.
  Recorded in 02-03-SUMMARY.md: baseline median 2505 ms, phase median 707 ms (about 3.5x), 0 replies of 429.
awaiting: user response

## Tests

### 1. REL-02 "faster" is met by the emulator timing
expected: Ethan accepts "phase median below baseline median in one sitting" as REL-02's bar; baseline 2505 ms vs phase 707 ms (02-03-SUMMARY.md).
result: [pending]

### 2. Failure-drill screenshots show one banner only
expected: In git-ignored build/uishots/drill-*.png, only the Reserve screen shows an error banner; Overview, Fines, History and Notifications show data with no banner; the Reserve banner is unclipped in dark mode and at 1.3x font. (Screenshots show a real student's first name — do not copy them anywhere committed.)
result: [pending]

## Summary

total: 2
passed: 0
issues: 0
pending: 2
skipped: 0
blocked: 0

## Gaps
