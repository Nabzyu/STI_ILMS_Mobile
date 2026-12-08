---
phase: 11
review: 11-REVIEW.md
titles: json
findings:
  - id: WR-01
    severity: warning
    disposition: open
    title: "Dialog presence depends on a live `records` lookup, so a list reload can destroy the dialog mid-submit and drop its request key"
  - id: WR-02
    severity: warning
    disposition: open
    title: "Rotation or cancellation mid-submit loses an approved renewal and can leave the list stale with Confirm blocked"
  - id: WR-03
    severity: warning
    disposition: open
    title: "`RENEWAL_CONCURRENT_UPDATE` is treated as permanent, and the other final codes show unmapped server text"
  - id: IN-01
    severity: info
    disposition: open
    title: "`canRenew` comment contradicts the code (BORROWED is gated in the app)"
  - id: IN-02
    severity: info
    disposition: open
    title: "Small UI staleness and inconsistency around renewal"
open: 5
total: 5
recorded: 2026-12-08T04:30:51.450Z
---

# Phase 11: Code Review Disposition

| Finding | Severity | Disposition | Source |
|---------|----------|-------------|--------|
| WR-01 | warning | open | - |
| WR-02 | warning | open | - |
| WR-03 | warning | open | - |
| IN-01 | info | open | - |
| IN-02 | info | open | - |

Dispositions: `open` (recorded, not yet triaged), `fixed`, `skipped`, `deferred`.
Set `deferred` by hand and put the reason in the Source cell; both are preserved. A `|` in the reason is kept as prose and escaped on the next run.
Re-running the gate keeps every row it can. A row the current review no longer reports is kept and its Source cell flagged, so a finding does not leave this record silently. ONE exception: when a finding id is REUSED by a different finding, the earlier decision cannot keep a row — the id is taken — and it is dropped. A RECORDED decision (anything but `open`) is named on the console when that happens; a row still at `open` is replaced silently, because `open` records no decision to lose.
