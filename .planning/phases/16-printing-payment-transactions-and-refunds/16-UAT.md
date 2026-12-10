---
status: testing
phase: 16-printing-payment-transactions-and-refunds
source: [16-VERIFICATION.md]
started: 2026-12-11T02:40:00+08:00
updated: 2026-12-11T02:40:00+08:00
---

## Current Test

number: 1
name: Request refund on a real, eligible payment
expected: |
  Request refund shows only on a row whose payment is refund-allowed; form, Review request (server quote), Submit refund request, then Request submitted; the new request appears under Refund requests with status, RR reference and Withdraw request while Pending
awaiting: user response

## Tests

### 1. Request refund on a real, eligible payment
expected: Request refund shows only on a row whose payment is refund-allowed; form, Review request (server quote), Submit refund request, then Request submitted; the new request appears under Refund requests with status, RR reference and Withdraw request while Pending
result: [pending]

### 2. Confirm final price and the pay-later notice on a matching print request
expected: An Awaiting-confirmation request shows the price breakdown and Review final price; Accept shows "Price accepted. Payment options are now available." and Pay appears. A staff-approved pay-later request shows the notice, the checkbox and Confirm pay-later agreement
result: [pending]

### 3. Payment record PDF share from a Transactions row
expected: Payment record downloads the server PDF for a Printing GCash payment and opens the share sheet; a Printing receipt row downloads the receipt PDF
result: [pending]

### 4. Visual check of the new screens in dark mode and 1.3x font scale
expected: Transactions, refund dialog, refund history, print history rows, final-price dialog and pay-later notice are readable with no clipping
result: [pending]

## Summary

total: 4
passed: 0
issues: 0
pending: 4
skipped: 0
blocked: 0

## Gaps
