---
phase: 15
review: 15-REVIEW.md
titles: json
findings:
  - id: CR-01
    severity: critical
    disposition: open
    title: "Uncaught exception crash in `PaymentActionSection` when retrying or refreshing payment options (BLOCKER)"
  - id: WR-01
    severity: warning
    disposition: open
    title: "`showReview` / `showOnsite` use `remember` instead of `rememberSaveable`, discarding `requestKey` idempotency on rotation"
  - id: WR-02
    severity: warning
    disposition: open
    title: "`FinesScreen` retains stale `options.balanceCentavos` after partial payment and skips `paymentOptions` refresh on reload"
  - id: WR-03
    severity: warning
    disposition: open
    title: "`succeededReloadedIds` is recorded before `reloadAfterPaymentSucceeded()` completes, dropping reloads on early navigation back"
  - id: WR-04
    severity: warning
    disposition: open
    title: "`PARTIAL_AMOUNT_REGEX` accepts leading zeros rejected by backend `/user/payments/quote` validation"
  - id: WR-05
    severity: warning
    disposition: open
    title: "Interactive actions in unauthenticated previews lack `!session.isAuthenticated` guards (`PAY-07` / `D-00b`)"
  - id: IN-01
    severity: info
    disposition: open
    title: "Impossible-state guard — `uri.rawFragment != null` after `trimmed.contains('#')`"
  - id: IN-02
    severity: info
    disposition: open
    title: "Unused `loadServiceChargeReceiptPdf(receiptId: String)` overload"
  - id: IN-03
    severity: info
    disposition: open
    title: "Uncoordinated single-flight lock between `PaymentResultScreen` refresh and nested `PaymentStatusPanel` `\"Check status\"`"
open: 9
total: 9
recorded: 2026-12-10T04:01:00Z
---

# Phase 15: Code Review Disposition

| Finding | Severity | Disposition | Source |
|---------|----------|-------------|--------|
| CR-01 | critical | open | - |
| WR-01 | warning | open | - |
| WR-02 | warning | open | - |
| WR-03 | warning | open | - |
| WR-04 | warning | open | - |
| WR-05 | warning | open | - |
| IN-01 | info | open | - |
| IN-02 | info | open | - |
| IN-03 | info | open | - |

Dispositions: `open` (recorded, not yet triaged), `fixed`, `skipped`, `deferred`.
Set `deferred` by hand and put the reason in the Source cell; both are preserved. A `|` in the reason is kept as prose and escaped on the next run.
Re-running the gate keeps every row it can. A row the current review no longer reports is kept and its Source cell flagged, so a finding does not leave this record silently. ONE exception: when a finding id is REUSED by a different finding, the earlier decision cannot keep a row — the id is taken — and it is dropped. A RECORDED decision (anything but `open`) is named on the console when that happens; a row still at `open` is replaced silently, because `open` records no decision to lose.
