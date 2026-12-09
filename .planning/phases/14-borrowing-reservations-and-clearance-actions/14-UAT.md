---
status: testing
phase: 14-borrowing-reservations-and-clearance-actions
source: [14-VERIFICATION.md]
started: 2026-12-10T05:20:00+08:00
updated: 2026-12-10T05:20:00+08:00
---

## Current Test

number: 1
name: Selected pickup date and Report-lost dialog survive rotation
expected: |
  Selected pickup date and its retry UUID survive rotation (same clientRequestId on retry); the ReportLostDialog target book id and title survive rotation and the dialog is still open for the same loan
awaiting: user response

## Tests

### 1. Selected pickup date and Report-lost dialog survive rotation
Open a book's inline Schedule borrowing section, pick a date (do not save), rotate the device, then confirm; also open Report as lost on Borrowing History and rotate while the dialog is open.
expected: Selected pickup date and its retry UUID survive rotation (same clientRequestId on retry); the ReportLostDialog target book id and title survive rotation and the dialog is still open for the same loan
result: [pending]

### 2. Production routes answer an authenticated read (Ethan signs in)
With the dedicated test account, open Book Detail > Schedule borrowing (GET api/v1/borrowing-schedules/dates) and Requests & reservations. Save, cancel and report nothing.
expected: Authenticated reads succeed (available dates returned, reservations list loads). No create, cancel or report is submitted
result: [pending]

## Summary

total: 2
passed: 0
issues: 0
pending: 2
skipped: 0
blocked: 0

## Gaps
