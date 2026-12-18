---
phase: 16
review: 16-REVIEW.md
titles: json
findings:
  - id: WR-01
    severity: warning
    disposition: fixed
    title: "Refund and final-price dialogs are tied to list membership, and the list is replaced non-atomically"
  - id: WR-02
    severity: warning
    disposition: fixed
    title: "Refund `requestKey` is reused after the user edits the request"
  - id: WR-03
    severity: warning
    disposition: fixed
    title: "`loadTransactions` checks the session outside the lock, so a late call can write after sign-out"
  - id: WR-04
    severity: warning
    disposition: fixed
    title: "Server text rendered without the sanitizer, one of them as an error banner"
  - id: IN-01
    severity: info
    disposition: open
    title: "Wrong copy for invalid request key and request id"
  - id: IN-02
    severity: info
    disposition: open
    title: "Preview-only parameters on production composables"
  - id: IN-03
    severity: info
    disposition: open
    title: "\"Due\" and \"Remaining balance\" fall back to the full total when `balance` is null"
  - id: IN-04
    severity: info
    disposition: open
    title: "Exceptions caught without rethrowing `CancellationException` in print history"
  - id: IN-05
    severity: info
    disposition: open
    title: "Redundant Boolean comparison"
open: 5
total: 9
recorded: 2026-12-10T18:34:00Z
---

# Phase 16: Code Review Disposition

| Finding | Severity | Disposition | Source |
|---------|----------|-------------|--------|
| WR-01 | warning | fixed | 16-REVIEW-FIX.md |
| WR-02 | warning | fixed | 16-REVIEW-FIX.md |
| WR-03 | warning | fixed | 16-REVIEW-FIX.md |
| WR-04 | warning | fixed | 16-REVIEW-FIX.md |
| IN-01 | info | open | - |
| IN-02 | info | open | - |
| IN-03 | info | open | - |
| IN-04 | info | open | - |
| IN-05 | info | open | - |

Dispositions: `open` (recorded, not yet triaged), `fixed`, `skipped`, `deferred`.
Set `deferred` by hand and put the reason in the Source cell; both are preserved. A `|` in the reason is kept as prose and escaped on the next run.
Re-running the gate keeps every row it can. A row the current review no longer reports is kept and its Source cell flagged, so a finding does not leave this record silently. ONE exception: when a finding id is REUSED by a different finding, the earlier decision cannot keep a row — the id is taken — and it is dropped. A RECORDED decision (anything but `open`) is named on the console when that happens; a row still at `open` is replaced silently, because `open` records no decision to lose.
