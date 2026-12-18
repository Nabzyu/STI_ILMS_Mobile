---
status: testing
phase: 11-loan-renewals
source: [11-VERIFICATION.md]
started: 2026-12-08T12:27:22Z
updated: 2026-12-08T12:27:22Z
---

## Current Test

number: 1
name: One real renewal on production, performed by Ethan, with a rotation straight after Confirm (RNW-05, 11-04 D7)
expected: |
  Success banner (or sent-earlier notice then new due date) with Manila date and time; history, My Books and the dashboard reminder show N+1 renewals, never N+2
awaiting: user response

## Tests

### 1. One real renewal on production, performed by Ethan, with a rotation straight after Confirm (RNW-05, 11-04 D7)
expected: Success banner (or sent-earlier notice then new due date) with Manila date and time; history, My Books and the dashboard reminder show N+1 renewals, never N+2
result: [pending]

### 2. Live checks A1 to A3 from 11-RESEARCH.md
expected: Rate-limit status is 429 with RENEWAL_RATE_LIMITED copy; ISO instant renders in Manila time; LIBRARY_CLOSED_VIEW_ONLY copy outside library hours
result: [pending]

### 3. Double-tap and back during the POST
expected: Ignored until the reply arrives; no second request
result: [pending]

### 4. Judgment-tier prohibitions (see Prohibitions in 11-VERIFICATION.md)
expected: Ethan confirms no account data or request key outlives the screen and no app-side eligibility rules exist
result: [pending]

## Summary

total: 4
passed: 0
issues: 0
pending: 4
skipped: 0
blocked: 0

## Gaps
