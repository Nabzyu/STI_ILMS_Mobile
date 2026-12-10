---
phase: 16-printing-payment-transactions-and-refunds
plan: 04
subsystem: api-coverage
tags: [production-check, coverage, gate]
requires: [16-01, 16-02, 16-03]
provides: [production mount evidence for every Phase 16 route, clean UI baseline]
affects: [16-05, 16-06, 16-07]
key-files:
  created: []
  modified:
    - .planning/phases/16-printing-payment-transactions-and-refunds/COVERAGE.md
key-decisions:
  - "Ethan asked Claude to send the four read-only GETs from the browser pane after he signed in himself, instead of typing them; still GET only, no credentials typed by Claude"
  - "Refunds are ON in production: payment rows carry refundRequestAllowed, refundRequests and refunds"
requirements-completed: []
duration: 15min
completed: 2026-12-11
---

# Phase 16 Plan 04: Production route gate Summary

**Every Phase 16 route is mounted or evidenced in production, refunds are on, and the six shared UI files start from a clean baseline.**

## Results

| Route | Production mount |
| --- | --- |
| GET user/payments/transactions | MOUNTED (200) |
| GET user/payments/{id}/refund-options | MOUNTED (404 PAYMENT_NOT_FOUND) |
| GET user/payments/{id}/record/pdf | MOUNTED (404 PAYMENT_NOT_FOUND) |
| GET printing/requests | MOUNTED (200, row_version, pricing_review_state, deferred_version present) |
| POST refund-requests, withdraw | EVIDENCED via the payments user router |
| POST accept-price, pay-later/acknowledge | EVIDENCED via the printing router with fields present |
| GET printing/receipts/{id}/pdf, POST user/payments/sync | MOUNTED (in use since Phase 13/15) |

No row is BLOCKED, so plan 16-05 may start.

## Task 1: Baseline and signed-in check

- Baseline: Ethan staged his UI work and asked Claude to commit it; committed as `1e25df1` (37 files plus UiRefinementsTest). `git status --porcelain -- app/` is empty; 711 tests green in debug and release.
- Route check: Ethan signed in with his test student account in the desktop browser pane; Claude sent four read-only GETs from that page and kept only status codes, error codes and key presence.

## Deviations from Plan

- Plan said Ethan types the URLs himself. At his request Claude sent the same four GETs from his signed-in page after he signed in. No credentials were typed by Claude and no write was sent.
- The baseline was committed (by Claude at Ethan's request), not stashed.

## Next

Plan 16-05: Transactions screen and navigation.
