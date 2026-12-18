---
phase: 03
review: 03-REVIEW.md
titles: json
findings:
  - id: WR-01
    severity: warning
    disposition: fixed
    title: "InMemorySessionStorage.updateToken can resurrect a session cleared concurrently"
  - id: WR-02
    severity: warning
    disposition: fixed
    title: "Reads and writes on the encrypted store are unguarded; only `create` has the recovery path"
  - id: WR-03
    severity: warning
    disposition: fixed
    title: "A bad `api.baseUrl` in local.properties fails the release build"
  - id: WR-04
    severity: warning
    disposition: fixed
    title: "Debug override accepts URLs the debug network config will then block"
  - id: IN-01
    severity: info
    disposition: open
    title: "Nothing verifies that `okHttp` passes `BuildConfig.DEBUG` into `networkInterceptors`"
  - id: IN-02
    severity: info
    disposition: open
    title: "Fallback tests assert weakly, and the Prefs path has no test"
  - id: IN-03
    severity: info
    disposition: open
    title: "Duplicated save/userType logic between the two stores"
  - id: IN-04
    severity: info
    disposition: open
    title: "`SessionStore(context)` in `PreviewApp` runs the wipe-and-retry path"
open: 4
total: 8
recorded: 2026-11-14T16:45:38.697Z
---

# Phase 03: Code Review Disposition

| Finding | Severity | Disposition | Source |
|---------|----------|-------------|--------|
| WR-01 | warning | fixed | 03-REVIEW-FIX.md |
| WR-02 | warning | fixed | 03-REVIEW-FIX.md |
| WR-03 | warning | fixed | 03-REVIEW-FIX.md |
| WR-04 | warning | fixed | 03-REVIEW-FIX.md |
| IN-01 | info | open | - |
| IN-02 | info | open | - |
| IN-03 | info | open | - |
| IN-04 | info | open | - |

Dispositions: `open` (recorded, not yet triaged), `fixed`, `skipped`, `deferred`.
Set `deferred` by hand and put the reason in the Source cell; both are preserved. A `|` in the reason is kept as prose and escaped on the next run.
Re-running the gate keeps every row it can. A row the current review no longer reports is kept and its Source cell flagged, so a finding does not leave this record silently. ONE exception: when a finding id is REUSED by a different finding, the earlier decision cannot keep a row — the id is taken — and it is dropped. A RECORDED decision (anything but `open`) is named on the console when that happens; a row still at `open` is replaced silently, because `open` records no decision to lose.
