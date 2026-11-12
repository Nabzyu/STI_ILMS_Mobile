---
phase: 01
review: 01-REVIEW.md
titles: json
findings:
  - id: WR-01
    severity: warning
    disposition: fixed
    title: "Attendance-pass write-back guard checks \"signed in\", not \"same account\""
  - id: WR-02
    severity: warning
    disposition: open
    title: "`restoreSession` signs the user out on any `ApiException`, including non-session failures"
  - id: WR-03
    severity: warning
    disposition: open
    title: "New repository glue has no test (project rule: new logic gets a test in the same change)"
  - id: IN-01
    severity: info
    disposition: open
    title: "`endSessionIfNeeded` check-then-clear is not atomic"
  - id: IN-02
    severity: info
    disposition: open
    title: "Public `endSessionIfNeeded` default argument consumes the error body"
  - id: IN-03
    severity: info
    disposition: open
    title: "`loginRequestFor` re-normalizes input the caller already normalized"
  - id: IN-04
    severity: info
    disposition: open
    title: "Test hygiene — global `ApiClient` state leaks between tests, and the state guard overclaims"
open: 6
total: 7
recorded: 2026-11-12T14:10:36.174Z
---

# Phase 01: Code Review Disposition

| Finding | Severity | Disposition | Source |
|---------|----------|-------------|--------|
| WR-01 | warning | fixed | fb8dbfa: LibrarySession.isStillSignedInAs guards the pass write-back; LateReplyAccountGuardTest |
| WR-02 | warning | open | - |
| WR-03 | warning | open | - |
| IN-01 | info | open | - |
| IN-02 | info | open | - |
| IN-03 | info | open | - |
| IN-04 | info | open | - |

Dispositions: `open` (recorded, not yet triaged), `fixed`, `skipped`, `deferred`.
Set `deferred` by hand and put the reason in the Source cell; both are preserved. A `|` in the reason is kept as prose and escaped on the next run.
Re-running the gate keeps every row it can. A row the current review no longer reports is kept and its Source cell flagged, so a finding does not leave this record silently. ONE exception: when a finding id is REUSED by a different finding, the earlier decision cannot keep a row — the id is taken — and it is dropped. A RECORDED decision (anything but `open`) is named on the console when that happens; a row still at `open` is replaced silently, because `open` records no decision to lose.
