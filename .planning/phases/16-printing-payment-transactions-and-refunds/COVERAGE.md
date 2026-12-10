# Phase 16 API Coverage Matrix

Phase 16 integrates the transactions list, refund requests, the printing price confirmation and the pay-later acknowledgement. Server evidence comes from a read-only `git show` of the server clone at `origin/main` (short hash `34dac1a`); no request was sent to production.

| Capability | Decision | Reason | Evidence | Production mount |
| --- | --- | --- | --- | --- |
| `GET api/v1/user/payments/transactions` | INTEGRATE | PAY-04, D-06, D-07 | `apps/api/src/modules/payments/payments.routes.ts` line 24 (`user.get('/transactions')`), `origin/main` 34dac1a | MOUNTED (signed-in GET: 200) |
| `GET api/v1/user/payments/{paymentId}/refund-options` | INTEGRATE | PAY-06, D-09 | `payments.routes.ts` line 30 (`user.get('/:id/refund-options')`), `origin/main` 34dac1a | MOUNTED (signed-in GET: 404 PAYMENT_NOT_FOUND) |
| `POST api/v1/user/payments/{paymentId}/refund-requests` | INTEGRATE | PAY-06, D-09 | `payments.routes.ts` line 31 (`user.post('/:id/refund-requests')`), `origin/main` 34dac1a | EVIDENCED (source + live bundle + payments user router answers: transactions GET) |
| `POST api/v1/user/payments/refund-requests/{requestId}/withdraw` | INTEGRATE | PAY-06, D-12 | `payments.routes.ts` line 32 (`user.post('/refund-requests/:id/withdraw')`), `origin/main` 34dac1a | EVIDENCED (source + live bundle + payments user router answers: transactions GET) |
| `POST api/v1/printing/requests/{requestId}/accept-price` | INTEGRATE | PRT-01, D-03 | `apps/api/src/modules/printing/printing.routes.ts` line 17, `origin/main` 34dac1a | EVIDENCED (source + live bundle + printing router answers: printing/requests GET, fields present) |
| `POST api/v1/printing/requests/{requestId}/pay-later/acknowledge` | INTEGRATE | PRT-01, D-02 | `printing.routes.ts` line 16, `origin/main` 34dac1a | EVIDENCED (source + live bundle + printing router answers: printing/requests GET, fields present) |
| `GET api/v1/user/payments/{paymentId}/record/pdf` | INTEGRATE | PAY-04, D-08; Printing GCash payments only (`checkAttempt` in `payment-assurance.service.ts`) | `apps/api/src/modules/printing/payment-assurance.routes.ts` line 30 (`/:id/record/pdf`), mounted at `/api/v1/user/payments` in `apps/api/src/app.js` line 125, `origin/main` 34dac1a | MOUNTED (signed-in GET: 404 PAYMENT_NOT_FOUND) |
| `GET api/v1/printing/receipts/{receiptId}/pdf` | INTEGRATE | PAY-04, D-08; fixes the Phase 15 Printing receipt routing | `printing.routes.ts` line 26 (`/receipts/:id/pdf`), mounted at `/api/v1/printing` in `app.js` line 174, `origin/main` 34dac1a | MOUNTED (in use since Phase 13/15) |
| `POST api/v1/user/payments/sync` | INTEGRATE | PRT-02, PAY-04, D-04, D-06; reused on first open and pull to refresh only | `payments.routes.ts` line 26 (`user.post('/sync')`), `origin/main` 34dac1a | MOUNTED (in use since Phase 13/15) |
| `GET api/v1/printing/requests` | INTEGRATE | PRT-02; reused with widened fields | `printing.routes.ts` line 23 (`/requests`), `origin/main` 34dac1a | MOUNTED (signed-in GET: 200, rows carry row_version, pricing_review_state, deferred_version) |
| `POST api/v1/user/payments/{paymentId}/proofs` and `GET .../proofs` | OPT-OUT | Proof-of-payment upload is deferred | `payment-assurance.routes.ts` lines 28 and 36 | n/a |
| `GET api/v1/admin/payments/refund-requests` and `refund-requests-summary` | OPT-OUT | Librarian-only `RefundRequestsNotice` (D-11) | `payments.routes.ts` lines 47-48 | n/a |
| `POST api/v1/admin/printing/requests/{id}/pay-later` | OPT-OUT | Staff-only: staff approve pay later, the student only acknowledges | `printing.routes.ts` line 51 | n/a |
| `POST api/v1/admin/printing/requests/{id}/review-price` | OPT-OUT | Staff-only price review | `printing.routes.ts` line 43 | n/a |
| Photocopy `payment_method` Cash or Online on submit | OPT-OUT | Deferred; document prints default to Online (D-01) | `StudentPrintingPage.tsx`, `16-RESEARCH.md` | n/a |

## Mount evidence

Source and the live web bundle agree (`16-RESEARCH.md`). Unauthenticated probes return 401 for every path, so they cannot prove a route is mounted. The remaining evidence is Ethan's signed-in read-only check, taken in plan 16-04 (a blocking checkpoint before the first UI plan, 16-05), which filled in each Production mount cell (see "Signed-in check" below). The data plans 16-01 to 16-03 may add routes to `LibraryApi.kt` before it because only fake-server tests call them.

Every route string above was found in `origin/main` source; no row is blocked.

## Signed-in check

2026-12-11. Ethan signed in to the web portal with his dedicated test student account in the Claude desktop browser pane; Claude then sent four read-only GETs from that signed-in page (no write, no page button, no payment sync sent by Claude) and kept only status codes, error codes and key presence. The plan named Ethan as the one to type the URLs; he asked Claude to run them after signing in himself.

- `user/payments/transactions`: 200 with data. Payment rows carry `refundRequestAllowed`, `refundRequests` and `refunds`, so refunds are ON.
- `printing/requests`: 200 with rows that carry `row_version`, `pricing_review_state` and `deferred_version`.
- `user/payments/{placeholder}/refund-options`: 404 `PAYMENT_NOT_FOUND` (a business code, not the catch-all `Route not found.`), so mounted.
- `user/payments/{placeholder}/record/pdf`: 404 `PAYMENT_NOT_FOUND`, so mounted.

Evidence rule for POST routes that cannot be probed read-only: EVIDENCED only when the route string is in server source at `origin/main`, the live web bundle carries it, and a signed-in read-only GET served by the same production router answers (transactions GET for the refund writes; printing/requests GET, with the row fields those writes act on, for accept-price and pay-later acknowledge).
