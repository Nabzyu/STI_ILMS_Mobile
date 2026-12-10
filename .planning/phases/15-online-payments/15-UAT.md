---
status: testing
phase: 15-online-payments
source: [15-VERIFICATION.md]
started: 2026-12-10T12:01:00+08:00
updated: 2026-12-10T12:01:00+08:00
---

## Current Test

number: 1
name: Authenticated read-only route mount check on production (SC1 residual)
expected: |
  Ethan signs in with his dedicated test account on a non-mutating read path and opens Library fines: GET /api/v1/user/payments/options and GET /api/v1/user/service-charges respond normally without 'Route not found' or 500 errors. Do NOT submit a live checkout or real payment unless intentionally testing on your own device.
awaiting: user response

## Tests

### 1. Authenticated read-only route mount check on production (SC1 residual)
With Ethan's dedicated test account on a non-mutating read path, open Library fines and confirm GET /api/v1/user/payments/options and GET /api/v1/user/service-charges respond normally. Do NOT submit a live checkout or real payment unless intentionally testing in sandbox mode.
expected: Routes load cleanly without 'Route not found' or HTTP 500 errors.
result: [pending]

### 2. End-to-end sandbox Custom Tab checkout and ON_RESUME server verification (PAY-02, PAY-03, PAY-05)
In a sandbox/test-mode environment on a device (only when Ethan chooses to test live checkout), tap Pay on an eligible charge, verify Review payment (and Pay at the library for ineligible charges), tap Continue to Xendit, confirm Chrome Custom Tab opens dev.xen.to or checkout-staging.xendit.co (never WebView, no in-app wallet/PIN inputs), complete or cancel in sandbox, and return to the app.
expected: Returning to the app opens PaymentResultScreen, triggers ON_STOP -> ON_RESUME server verification (and up to 4x15s foreground checks while Active), displays Paid/Pending/Expired/Cancelled/Review strictly from the server, disables Pay while open, and refreshes Fines, Service Charges, Clearance, Printing history, and Cart state automatically once Succeeded.
result: [pending]

### 3. PaymentReviewDialog configuration-change survival and UI double-tap lock (PAY-05)
Open Review payment on an eligible charge, select Pay part of the balance, enter an amount, rotate the device, and tap Continue to Xendit twice quickly (note: see CR-01 / WR-01 in 15-REVIEW.md before running).
expected: Partial/full selection, entered amount, open dialog state, and saved requestKey UUID survive rotation; single-flight busy lock prevents duplicate checkout requests.
result: [pending]

### 4. Backstop teardown & judgment-tier prohibition review (Plan 15-05 & ADR-550 D4)
Review the recorded teardown results in 15-VALIDATION.md (font_scale 1.0, uimode night auto, /sdcard/s.png removed, pm clear com.example.stismartlib Success, shared_prefs absent, adb emu kill exit 0) and the four judgment-tier prohibitions in 15-VERIFICATION.md (no WebView/in-app credentials, no production payment writes, no redirect-only confirmation, no cross-account data leak).
expected: Teardown record and prohibition checks are accepted by human review.
result: [pending]

## Summary

total: 4
passed: 0
issues: 0
pending: 4
skipped: 0
blocked: 0

## Gaps
