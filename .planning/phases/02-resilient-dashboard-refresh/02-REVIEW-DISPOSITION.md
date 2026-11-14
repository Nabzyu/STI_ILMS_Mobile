---
phase: 02
review: 02-REVIEW.md
titles: json
findings:
  - id: WR-01
    severity: warning
    disposition: fixed
    title: "Overview pull-to-refresh reports success when most loads fail"
  - id: WR-02
    severity: warning
    disposition: fixed
    title: "`isLoading` is a shared flag with unsynchronised writers"
  - id: WR-03
    severity: warning
    disposition: fixed
    title: "Per-list errors are not reset when a retry starts"
  - id: WR-04
    severity: warning
    disposition: fixed
    title: "The tests never reach the \"another account signed in\" branch of the guard"
  - id: IN-01
    severity: info
    disposition: open
    title: "`failureOf` duplicates `orNullOnFailure`, and `CancellationException` is fully qualified three times"
  - id: IN-02
    severity: info
    disposition: open
    title: "The error that `refreshStudentData` throws depends on list order, not on the cause"
  - id: IN-03
    severity: info
    disposition: open
    title: "The session-end lock covers `logout` and server ends, but not the idle path, and the ApiClient check-then-clear is not atomic"
  - id: IN-04
    severity: info
    disposition: open
    title: "Test seam in production code, and wall-clock-based tests"
  - id: IN-05
    severity: info
    disposition: open
    title: "Pull on the Overview now also resets the research catalog, and `loadFines` continues after a dropped write"
open: 5
total: 9
recorded: 2026-11-14T00:00:00.000Z
---

# Phase 02: Code Review Disposition

| Finding | Severity | Disposition | Source |
|---------|----------|-------------|--------|
| WR-01 | warning | fixed | 00ec00b: lastRefreshFailures + overview banner; 33717b7: 404s left out of the count (see 02-REVIEW-FIX.md) |
| WR-02 | warning | fixed | 0efb4ec: load counter + sign-out epoch; needs human verification (concurrency) |
| WR-03 | warning | fixed | 8e3d6a5: tracked() clears list error on retry start |
| WR-04 | warning | fixed | de80f69: lateRepliesAfterAccountSwitchWriteNothing in RefreshStudentDataTest (red-checked against isStillSignedInAs ignoring accountId) |
| IN-01 | info | open | - |
| IN-02 | info | open | - |
| IN-03 | info | open | - |
| IN-04 | info | open | - |
| IN-05 | info | open | - |

Dispositions: `open` (recorded, not yet triaged), `fixed`, `skipped`, `deferred`.
Set `deferred` by hand and put the reason in the Source cell; both are preserved. A `|` in the reason is kept as prose and escaped on the next run.
Re-running the gate keeps every row it can. A row the current review no longer reports is kept and its Source cell flagged, so a finding does not leave this record silently. ONE exception: when a finding id is REUSED by a different finding, the earlier decision cannot keep a row — the id is taken — and it is dropped. A RECORDED decision (anything but `open`) is named on the console when that happens; a row still at `open` is replaced silently, because `open` records no decision to lose.
