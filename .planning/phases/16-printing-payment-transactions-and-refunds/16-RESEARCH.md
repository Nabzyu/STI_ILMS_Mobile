# Phase 16: Printing Payment, Transactions and Refunds - Research

**Researched:** 2026-12-10
**Domain:** Android (Kotlin / Jetpack Compose) parity work against an existing Express/Postgres server: printing payment states, a Transactions list, refund requests. No new libraries.
**Confidence:** HIGH for server contracts and web copy (read from `origin/main` source and corroborated in the live production bundle); MEDIUM for "is the refund path functional on production" (needs one authenticated read by Ethan, see Open Questions).

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### Carried forward
- **D-00:** Copy the web's text word for word (Phase 12 D-12 / 13 D-00 / 14 D-00 / 15 D-00): headings, labels, buttons, helper text, dialog copy, status labels and errors. Change only browser-only words and drop staff-portal links. Keep the drawer and bottom bar. No raw hex in screens. No raw server error text (`userFacingMessage`).
- **D-00a:** Every accepted write reloads related lists via `reloadAfterWrite`. Every background load is guarded by `auth.tracked`. Every new repository state field clears on logout or session end and passes `LogoutClearsStateTest` (Core Value).
- **D-00b:** Test-mode safety rule (PAY-07, success criterion 5): print submits, payments, price accepts, pay-later acknowledgements and refund requests and withdrawals run only against the fake API (`routedLibraryApi`) and seeded `PreviewActivity` fixtures. Production checks are read-only route probes. Any real test on production is Ethan's own call on a device.
- **D-00c:** Reuse Phase 15 as built: `PaymentRepository`, `PaymentKind.Printing`, `PaymentAction` (Pay, `PaymentStatusPanel`, `requestKey` reuse, single-flight lock), `PaymentReviewDialog`, `PaymentResultScreen` (`PaymentResult/{paymentId}`), Custom Tab launch and URL allowlist, `ON_RESUME` verification, and `POST user/payments/sync` on load.

#### Printing payment choice (PRT-01)
- **D-01:** Mirror the web. Document print requests submit as online payment, with no Cash/Online choice on the print form. Remove all "cash at the library counter" copy from `PrintingServiceScreen.kt` and use the web's printing wording instead. Paying cash at the counter remains possible through the existing fines "How to pay" wording. No app-only payment picker.
- **D-02:** Pay later matches the web exactly. `PayLaterNotice` shows on a printing history row only when `deferred_approved_at` is set, `deferred_revoked_at` is not set, `payment_status != 'Paid'` and `job_status != 'Cancelled'`. It shows "Pay later is available" or "Pay-later agreement", the remaining balance, the deferral reason and the agreed payment date. While `job_status == 'Pending'` and the deferral isn't yet accepted, it offers the "I agree to pay the remaining balance." checkbox and "Confirm pay-later agreement" (`POST printing/requests/:id/pay-later/acknowledge`, single-flight). Once accepted it shows "You acknowledged this balance. It remains payable." The student cannot start pay later on their own.
- **D-03:** Include final-price confirmation. When `pricing_review_state == 'Pending'` the row shows "Waiting for staff page review". When it is `'Awaiting confirmation'` the row shows "Final price ready for your confirmation" with the `PrintAnalysisSummary` breakdown and "Review final price". That opens the "Confirm final price" dialog ("Accept this price to enable payment. You can cancel an unpaid request instead." / "Accept ₱X"), which calls `POST printing/requests/:id/accept-price`. On success the dialog closes, shows "Price accepted. Payment options are now available." and reloads.

#### Printing history row (PRT-02)
- **D-04:** Match all of `StudentPrintingPage.tsx`'s row logic: payment and job status badges, "Total ₱X" with "Due ₱Y" when `Partially Paid`, and "View payment" when `localPaymentId != null` (opens `PaymentResult/{id}`). Pay (`PaymentAction kind = Printing, targetId = request_id`) shows only when the pricing review is not set or is `'Ready'`, `payment_status` is `Unpaid` or `Partially Paid`, and `job_status != 'Cancelled'`. When `preferred_payment_method == 'Cash'` the row shows "Selected payment: Pay cash at library counter. Present this request to library staff to settle in cash." instead of Pay. Keep the existing Cancel for `Pending` + `Unpaid`. Add the footer "Your online and onsite payment records are in Transactions." linking to Transactions. Run `paymentsApi.sync` before loading `printing/requests`, as the web does. A completed print payment already reloads printing history (Phase 15 D-14).

#### Transactions screen (PAY-04)
- **D-05:** Add `DashboardRoute.Transactions` as a drawer item next to Fines and Printing, with the web header "Transactions" / "All your library payment activity, in one place." and a refresh action. Add the links Phase 15 deferred: the Fines "How to pay" text, the Printing history footer, and "Back to Transactions" on `PaymentResultScreen` (Phase 15 D-12). Bottom bar unchanged.
- **D-06:** Paginate with the app's Load more pattern (`LoadMoreFooter`, `PageCursor`/`fetchPages`), server page size 12. Pull to refresh resets to page 1 and runs a best-effort `sync` first, as the web does. Show the "{N} matching transaction(s)" count.
- **D-07:** Include the web toolbar: "All transactions" / "Online" / "Onsite" filter chips (channel) and the "Search reference or service" field (250 ms debounce, 120 characters max). Changing a filter or search resets paging. Empty states copy the web: "No transactions yet." / "No matching transactions.", "Confirmed onsite payments and online checkout attempts appear here.", plus "Clear filters" or "Open printing service". Include the "Need to pay a bill?" links to Printing service and Fines.
- **D-08:** Each row matches the web: Printing or receipt icon, description (or the web's local-preview titles), reference, date · method ("GCash"/"QRPh"), channel chip (Online/Onsite), status chip (`paymentStatus(payment)` or "Payment received" for `Issued`), amount, and fee note ("Includes ₱X transaction fee" / "No online transaction fee"). Actions: "View status" (opens `PaymentResult/{id}` when `payment != null`) and "Payment record" when a `receiptId` exists. Receipts are PDFs through `sharePdf`, never a recreated receipt image: printing receipt PDF for `Printing`, service-charge receipt PDF for `Other`, fines receipt PDF for `Fine`/`LostBook`. Rows with a `payment` but no kind receipt use the payment record PDF if research confirms the user route. Download errors show on that row only, with a single download at a time.

#### Refunds (PAY-06)
- **D-09:** Match the web's two-step `RefundRequestDialog` as a full-screen dialog over Transactions. Step 1: load `GET user/payments/:id/refund-options`, show "Payment available to refund", or the server's `refundRequestReason` when not allowed. Offer "Full remaining payment" / "Part of the payment" (amount regex `^(0|[1-9]\d{0,7})(\.\d{1,2})?$`, greater than 0 and at most `refundableCentavos`, with the web's error copy). Show "Refund reason" with the web's four reason codes and labels, and "Explain your request" (10 to 500 characters, live "N / 10 minimum characters." note). "Review request" re-fetches options with `?amount=` and stops if it's no longer allowed. Step 2: "Review your request" shows the principal, fee and total, then "Edit request" / "Submit refund request" (`POST user/payments/:id/refund-requests` with `amount, reasonCode, reason, requestKey, expectedTotalCentavos`). Then "Request submitted" / "Pending librarian review" with the web's "No refund has been sent…" copy and "Done". The `requestKey` UUID is held in `rememberSaveable` for the dialog's life. A single-flight lock covers both steps. "Retry refund options" appears on load failure. The dialog cannot be dismissed while busy.
- **D-10:** "Request refund" appears only on Transactions rows where `payment.refundRequestAllowed` is true. When a succeeded payment has a `refundRequestReason`, show it under the row. There is no refund entry point on `PaymentResultScreen` or elsewhere.
- **D-11:** Refund status is shown inline on each Transactions row, as on the web. "Refund requests" (`RefundRequestHistory`) lists each request's status label (server `status`, for example "Pending librarian review" or "Partially refunded"), the requested total, the `RR-` reference, the Manila date-time, the "Librarian note: …" and "Approved refund: ₱X (including transaction fee)". A collapsible "Refund history" (`RefundTimeline`) appears when `payment.refunds` is non-empty. There is no student banner. `RefundRequestsNotice` is staff-only and out of scope (roadmap wording correction).
- **D-12:** Include withdraw. A `PendingReview` request shows "Withdraw request", which opens an `AppDialog` confirm ("Withdraw this request? Your payment will stay applied." / "Confirm withdrawal of request" / "Keep request"). It calls `POST user/payments/refund-requests/:id/withdraw` with `{version}` under a single-flight lock, then `reloadAfterWrite` on Transactions. A version conflict shows the user-facing error and reloads.

#### Architecture & verification
- **D-13:** Transactions and refund calls live in the existing `PaymentRepository` (no new repository). Accept-price and pay-later acknowledge live in `PrintingRepository`. Transactions list state, cursor, filters and refund dialog state clear on logout or session end (`LogoutClearsStateTest`). New DTOs go in `network/dto/PaymentDtos.kt` (`TransactionDto`, `RefundRequestDto`, `RefundRequestOptionsDto`) and in the printing DTOs (extra `PrintRequestDto` fields, `pricing_snapshot`, `page_findings`), all nullable with defaults.
- **D-14:** No separate UI-SPEC (same as Phases 13 to 15). `16-RESEARCH.md` plus the web components are the design contract. Verify with JVM fake-API tests (`routedLibraryApi`): route shapes, row eligibility rules, refund amount/reason validation, `requestKey` reuse, single-flight, withdraw version, paging/filter reset and logout clearing. Visually verify the new and changed UI (print form copy, printing history rows in each payment and pricing state including PayLaterNotice, Confirm final price, Transactions with filters/empty/rows with refunds, both refund dialog steps, withdraw confirm) on `Pixel_5` via `PreviewActivity` in light, dark and 1.3x font scale.

### Claude's Discretion
- Compose layout of Transactions rows and their actions on compact phones, the refund dialog form controls (radio group, reason dropdown as `ExposedDropdownMenu` or radio list), and the "Refund history" disclosure, using existing `Elms*`/`Portal*`/`SectionCard`/`StatusBadge`/`AppDialog`.
- Whether Transactions also auto-refreshes on `LiveRefresh` (with the Phase 13 `enabled` guard) beyond pull to refresh and payment-success reloads.
- Plan split, wave order and tracer-slice boundaries.

### Deferred Ideas (OUT OF SCOPE)
- Printing proof-of-payment upload (`PaymentProofPanel`, "Send proof of payment", `POST user/payments/:id/proofs`, 3 MB receipt image, private image view). Payment status follows Xendit verification anyway. Backlog.
- Photocopy requests, including the web's Cash/Online "How will you pay?" choice. Not in the app today. Backlog if ever wanted.
- Android App Links back into the app from the web payment result page (carried from Phase 15).
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| PRT-01 | A print request shows the web's price review and lets the student choose pay now or pay later, with the same notices; "cash at counter only" copy gone | Student-side equivalents only (see Roadmap Wording Corrections). Cash copy is at `PrintingServiceScreen.kt:194` and `:350-351`. Confirm-final-price + `PayLaterNotice` contracts, copy and bodies in "Server Contract: Printing". `PrintAnalysisSummary` copy captured. |
| PRT-02 | Printing history shows each request's payment state; unpaid request offers Pay | `GET printing/requests` row fields (verified), Pay eligibility predicate, `PaymentActionSection(kind = Printing, allowNew = true)` reuse, N+1 options note, `localPaymentId` camelCase key. |
| PAY-04 | Transactions screen lists payments with amount, status, date, receipt like `UserPaymentsPage` | `GET user/payments/transactions` contract, row id/kind/status values, receipt routing per kind (and the Phase 15 `loadPaymentRecordPdf` Printing bug), paging, filters, rate-limit pitfall for `sync`. |
| PAY-06 | Student can request a refund for an eligible payment and see each request's status | `refund-options` / `refund-requests` / `withdraw` contracts, strict body key sets, eligibility reasons verbatim, status labels, reason codes, input pitfalls (control chars, string amount, integer version), hosted-practice dependency. |
</phase_requirements>

## Summary

Phase 16 is a parity phase: every route it needs already exists on the server and is already used by the live web bundle. The Android work is (1) widen `PrintRequestDto`/`PrintRequest` with the payment, pricing-review and pay-later fields and rework the printing history row, (2) add one screen (Transactions) plus a refund dialog backed by new `PaymentRepository` methods, and (3) wire a handful of Phase 15 deferrals (links, back targets, a Printing receipt route fix). No new dependency is needed. All six new routes plus the record-PDF route are confirmed in server source at `origin/main` (`34dac1a`) and in the live Vercel JS bundle. Unauthenticated probes cannot prove mounting because the global `authenticateJwt` returns `401 JWT_REQUIRED` for every `/api/v1/*` path, including a nonexistent negative control (same limitation recorded in Phase 15).

Three facts reshape the work versus the roadmap wording. First, the refund routes only work when the server runs its hosted/local payment-preview ledger: `moneyOut()` throws `503 MONEY_OUT_SETUP_REQUIRED` otherwise, and every refund-related field (`refundRequestAllowed`, `refundRequests`, `refunds`) is only attached by that preview path. The app must therefore treat absent refund fields as "no refund UI", not as an error. Second, the web's own Transactions page renders a client-generated PNG receipt for rows that have a `payment`; the locked decision (D-08) replaces that with server PDFs, and the confirmed user route `GET user/payments/{id}/record/pdf` exists only for succeeded provider payments. Third, Phase 15's `PaymentRepository.loadPaymentRecordPdf` routes every non-`Other` kind to the fines receipt endpoint, which is wrong for `Printing` and must be fixed in this phase or Printing "Payment record" downloads will 404.

**Primary recommendation:** Build in this order, each slice verifiable offline: (a) DTO/model/API widening plus pure rule functions with tests (Wave 0); (b) `PrintingRepository` accept-price/acknowledge and the printing history row rework; (c) `PaymentRepository` transactions + refund methods and Transactions screen; (d) refund dialog and withdraw; (e) navigation links, `PaymentResultScreen` back targets, and preview fixtures for the visual pass. Keep all new Compose state out of the repository except list/cursor/filter state, so `LogoutClearsStateTest` stays trivially green.

## Roadmap Wording Corrections (carried from CONTEXT, re-verified)

| Roadmap/Requirement text | What the web actually does | Evidence |
|---|---|---|
| "PrintPriceReview" price review | `PrintPriceReview.tsx` is a staff dialog. The student step is the "Confirm final price" dialog in `StudentPrintingPage.tsx`. | `printing-api.ts:70` `acceptPrice` posts to `/api/v1/printing/requests/${row.request_id}/accept-price`; admin-only `review-price` route in `printing.routes.ts`. [VERIFIED: StiOrmocLibrary origin/main] |
| "choose pay now or pay later" | Pay later is not a student choice. Staff approve (`POST admin/printing/requests/:id/pay-later`), the student acknowledges. Document prints are Online. | `printing-phase-one.service.ts:119` `const paymentMethodRaw=body.payment_method===undefined||body.payment_method===''?'Online':String(body.payment_method)`; `PrintRequestForm.tsx` sends `payment_method:kind==='Photocopy'?paymentMethod:'Online'`. [VERIFIED] |
| "RefundRequestsNotice" | Librarian-only banner. Students see refund status inline per Transactions row. | CONTEXT D-11; `payments.routes.ts:47-48` `admin.get('/refund-requests'...)`, `admin.get('/refund-requests-summary'...)`. [VERIFIED] |

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Refund eligibility (`refundRequestAllowed`, reasons) | API / Backend | - | Server computes 180-day window, GCash-only, pending, printing-started. The app only displays the verdict and reason. |
| Refund amount/fee quote and `expectedTotalCentavos` check | API / Backend | Client (display, pre-validation) | Server recomputes fee and rejects `REFUND_QUOTE_CHANGED`. Client pre-validates only to avoid a wasted round trip. |
| Idempotency (`requestKey`) | Client generates, API enforces | - | Same pattern as Phase 15 checkout. |
| Print price review / acceptance | API / Backend | Client (display, confirm) | Server owns `pricing_review_state`, `row_version` optimistic check. |
| Pay-later approval and acknowledgement | API / Backend | Client | Staff approve; student acknowledges with `{version, accepted:true}`. |
| Pay (checkout) for a print request | Reuse Phase 15 (`PaymentRepository` + Custom Tab) | - | No new tier work. |
| Transactions list, filter, search, paging | API / Backend | Client (cursor, debounce, UI state) | Filtering/paging is server-side (`channel`, `search`, `page`, `limit`). |
| Receipt/record PDFs | API / Backend (generates) | Client (`downloadPdf` + `sharePdf` via FileProvider) | Never recreate a receipt image on device (D-08). |
| Cross-account cleanup | Client (`LibraryRepository.clearFeatureData`) | - | Core Value; guarded by `LogoutClearsStateTest`. |

## Standard Stack

### Core (all already in the project; no additions)

| Library | Version | Purpose | Source |
|---------|---------|---------|--------|
| Kotlin | 2.0.21 | App code | [CITED: .claude/CLAUDE.md Technology Stack] |
| Jetpack Compose BOM | 2024.09.00 | UI | [CITED: .claude/CLAUDE.md] |
| Retrofit + converter-gson | 2.11.0 | HTTP + JSON (new `@GET/@POST` methods in `LibraryApi.kt`) | [CITED: .claude/CLAUDE.md] |
| OkHttp | 4.12.0 | Transport | [CITED: .claude/CLAUDE.md] |
| kotlinx-coroutines-android | 1.9.0 | Async | [CITED: .claude/CLAUDE.md] |
| androidx.browser | 1.9.0 | Custom Tabs (Phase 15, reused as is) | [VERIFIED: 15-01-SUMMARY.md] |
| JUnit 4 | 4.13.2 | Unit tests | [CITED: .claude/CLAUDE.md] |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Hand-built load-more | Paging 3 | Project convention is `PageCursor`/`fetchPages`/`LoadMoreFooter`; Paging 3 would add a dependency and a second pattern. Do not add. |
| Compose date/number formatting | New libs | `formatPeso`, `formatManilaDateTime` already match the web. |

**Installation:** none.

**Version verification:** not applicable, no package is added. `gsd_run query package-legitimacy check` was not run because the phase installs no external package.

## Package Legitimacy Audit

No external packages are installed by this phase. Audit table intentionally empty.

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| (none) | - | - | - | - | - | - |

**Packages removed due to [SLOP] verdict:** none
**Packages flagged as suspicious [SUS]:** none

## Architecture Patterns

### System Architecture Diagram

```
PRINT FLOW (PRT-01, PRT-02)
 PrintingServiceScreen (form: online-only copy, no cash)
        |  submit (service_kind=Print, [payment_method=Online optional])
        v
 GET printing/requests  <--- sync first (POST user/payments/sync, best effort)
        |
        v
 PrintingRepository.printHistory (PrintRequest + new fields)
        |
        v   per row (PrintingHistoryScreen)
  pricing_review_state? --Pending-----------> "Waiting for staff page review"
        |            \--Awaiting confirmation-> summary + "Review final price" -> dialog -> POST accept-price {version, amount}
        |                                                                           \-> reload history
        +--deferred_approved_at & !revoked & !Paid & !Cancelled -> PayLaterNotice -> POST pay-later/acknowledge {version, accepted:true}
        +--(no review or Ready) & Unpaid|Partially Paid & !Cancelled
              preferred_payment_method=='Cash' -> static cash-notice text
              else -> PaymentActionSection(kind=Printing, targetId=request_id)  [Phase 15]
                         |-> quote/checkout -> Custom Tab -> PaymentResult/{id} -> Succeeded -> reloadAfterPaymentSucceeded (already reloads printHistory)
        +--localPaymentId != null -> "View payment" -> PaymentResult/{id}

TRANSACTIONS + REFUNDS (PAY-04, PAY-06)
 Drawer "Transactions" -> TransactionsScreen
   (channel chips, search 250ms/120 chars, pull-to-refresh)
        |  best-effort POST sync (initial + pull only)
        v
 GET user/payments/transactions?channel=&search=&page=  (limit default 12)
        v
 PaymentRepository.transactions (+ cursor, filters)  -- LoadMoreFooter appends page+1
        v per row
   View status -> PaymentResult/{payment.paymentId}
   Payment record -> PDF by kind (printing/receipts, fines/receipts, user/service-charges/receipts, user/payments/{id}/record/pdf)
   payment.refundRequestAllowed -> RefundRequestDialog
        step1: GET user/payments/{id}/refund-options            (shows refundableCentavos / reason)
        "Review request": GET ...refund-options?amount=12.50   (re-check + quote)
        step2: POST user/payments/{id}/refund-requests {amount,reasonCode,reason,requestKey,expectedTotalCentavos}
   payment.refundRequests[] -> RefundRequestHistory -> PendingReview -> POST user/payments/refund-requests/{rid}/withdraw {version}
   payment.refunds[]        -> collapsible RefundTimeline
```

### Recommended Project Structure

```
app/src/main/java/
├── network/dto/PaymentDtos.kt            # + TransactionDto, TransactionsPageDto, RefundRequestDto, RefundRequestOptionsDto, MoneyOutRecordDto; PaymentDto gains refund fields
├── network/dto/LibraryDtos.kt            # PrintRequestDto widened (or move to PrintingDtos.kt)
├── network/dto/PrintingDtos.kt           # PrintBillDto, PageFindingDto; PrintQuotePricingDto widened (optional)
├── network/LibraryApi.kt                 # 4 payment routes + 2 printing routes (+ record pdf)
├── data/models/PaymentModels.kt          # Transaction, RefundRequest, RefundOptions, MoneyOutRecord; PaymentRecord gains refund fields
├── data/models/LibraryModels.kt          # PrintRequest widened
├── data/PaymentRules.kt (or TransactionRules.kt)  # pure: refund amount/reason validation, row labels, receipt routing, formatPaymentStatus refunds
├── data/PaymentRepository.kt             # loadTransactions/loadMoreTransactions, refund options/create/withdraw, PDF fix
├── data/PrintingRepository.kt            # acceptPrice, acknowledgePayLater, DTO mapping
├── dashboard/DashboardRoute.kt           # + Transactions
├── dashboard/payments/TransactionsScreen.kt, RefundRequestDialog.kt
├── dashboard/printing/PrintingHistoryScreen.kt   # row rework (+ PrintPaymentSection, PayLaterNotice, ConfirmFinalPriceDialog, PrintAnalysisSummary)
```

### Pattern 1: Pure rules first, composables thin
Phase 15 put all predicates in `PaymentRules.kt` (pure Kotlin, JVM-tested). Keep that: `printRowPayEligible(row)`, `payLaterNoticeVisible(row)`, `refundAmountError(raw, refundableCentavos)`, `refundReasonLabel(code)`, `transactionReceiptTarget(row)`, `transactionTitle(row)`. These are the unit-test surface.

### Pattern 2: Repository functions stateless for dialog flows
`quotePayment` in Phase 15 returns the record and holds no dialog state. Do the same for `loadRefundOptions(paymentId, amount?)`, `createRefundRequest(...)`, `withdrawRefundRequest(...)`: return values, no repository state. Dialog state (`requestKey`, busy lock, form) is composable-local (`rememberSaveable` for the key). Only the Transactions list, cursor and filters live in `PaymentRepository` (as `mutableStateOf` / `mutableStateListOf` so `LogoutClearsStateTest` auto-discovers them).

### Pattern 3: `auth.tracked` + `reloadAfterWrite`
Loads: `auth.tracked(fetch, setError, fallback) { apply }` (`AuthSessionRepository.kt:517`). Writes: perform the write, then `reloadAfterWrite { loadTransactions(...) }` so a failed reload never reports a write failure (`RepositoryHelpers.kt`). [VERIFIED: code read this session]

### Pattern 4: Load-more as in `DashboardListsRepository.loadBorrowingHistory`
`fetchPages(upTo, key){ page -> items to totalPages }`, then `PageCursor(page,totalPages,query)`, and `loadMoreX` that no-ops unless `cursor.hasMore` and discards the reply if the cursor changed (`if (historyCursor != from) return@tracked`). Transactions pagination is `{page, limit, total}` inside `data`, so `totalPages = max(1, ceil(total / limit))`. Encode `channel|search` in `PageCursor.query` and use `isLoadedFor(query)`.

### Anti-Patterns to Avoid
- **Calling `sync` on every filter change or keystroke.** The web does; `POST /sync` sits behind the 20/min per-account `writes` limiter (below). Sync on first load and pull-to-refresh only.
- **Sending `amount` as a JSON `Double`.** Use a two-decimal string (see Pitfall 3).
- **Putting refund dialog state in `PaymentRepository`.** It would need clearing and would widen the `LogoutClearsStateTest` surface for no benefit.
- **Recreating a receipt image on device** (the web's `downloadPaymentReceiptImage`). Use PDFs (D-08).

## Server Contract

All claims below were read from `JohnBazty/StiOrmocLibrary` `origin/main` at `34dac1a` (2026-11-25) via `git show origin/main:<path>` this session, then cross-checked against the live production JS bundle (index `assets/index-Csa880-o.js`) on 2026-12-10. Envelope on success: `{"success":true,"data":...}`; errors `{"success":false,"code":"...","message":"..."}`.

### Route table and production mount evidence

| Method | Path (under `/api/v1/`) | Server source | In live prod bundle | Mounted? |
|---|---|---|---|---|
| GET | `user/payments/transactions?channel&search&page[&limit]` | `payments.routes.ts:24` `user.get('/transactions',controller.transactions)` | `payments-api-Dex5_Rk8.js` contains `/transactions?` | Source: yes. Prod: bundle-corroborated, not auth-proven |
| GET | `user/payments/:id/refund-options[?amount=]` | `payments.routes.ts:30` | `refund-requests-api-C5Z_62vE.js`: ``refund-options${i===void 0?``:`?amount=`+encodeURIComponent(i)}`` | same |
| POST | `user/payments/:id/refund-requests` | `payments.routes.ts:31` (`writes` limiter) | `refund-requests` template in `refund-requests-api` chunk | same |
| POST | `user/payments/refund-requests/:id/withdraw` | `payments.routes.ts:32` (`writes` limiter) | ``refund-requests/${t}/withdraw`` | same |
| POST | `printing/requests/:id/accept-price` | `printing.routes.ts` `userPrintingV1Router.post('/requests/:id/accept-price',printingController.acceptPrice)` | `printing-api-DC9PfHdj.js` contains `accept-price` | same |
| POST | `printing/requests/:id/pay-later/acknowledge` | `printing.routes.ts` `userPrintingV1Router.post('/requests/:id/pay-later/acknowledge',printingController.acknowledgeDeferred)` | `printing-api` chunk contains `pay-later/acknowledge` | same |
| GET | `user/payments/:id/record/pdf` | `payment-assurance.routes.ts:30` `router.get('/:id/record/pdf',...)`, mounted by `app.js:125` `app.use('/api/v1/user/payments', paymentAssuranceRouters.user)` (before `paymentRouters.user` at `app.js:129`) | `payments-api` chunk contains `/record/pdf` | same |
| GET | `printing/requests` (mine) | existing in app | - | existing |

Unauthenticated GET probes this session (read-only, no auth, no body): `user/payments/transactions?...`, `user/payments/<zero-uuid>/refund-options`, `user/payments/<zero-uuid>/record/pdf`, `printing/requests`, `printing/receipts/0/pdf` all returned `401 {"success":false,"code":"JWT_REQUIRED","message":"Sign in to continue."}`; the negative control `user/__nonexistent_probe__` returned the identical 401, so these probes do **not** prove mounting. `GET /api/health` returned `databaseSchema.ready: true`. Success criterion 5 is therefore met as far as an unauthenticated agent can: source + live bundle agree on every route, no production write was made. The one residual check that needs a sign-in (authenticated GET of `transactions`) belongs to Ethan (same residual as Phase 15 UAT item 1) and also settles Open Question 1.

`app.js:174`: `app.use('/api/v1/printing', requireJwtRoles('Student', 'Faculty'), enforceLibraryOpen, userPrintingV1Router)`. `enforceLibraryOpen` rejects non-GET requests from students/faculty while the library is closed with code `LIBRARY_CLOSED_VIEW_ONLY` (`library-schedule-guard.ts:36`). Payments routes are not behind it. So print submit, cancel, accept-price and pay-later acknowledge fail with 403 while closed; Pay, transactions and refunds do not.

### Transactions

`transactions.service.ts:5-13`, verbatim filter rules:
```
const channel = query.channel ?? 'all', search = query.search ?? ''
const page = Number(query.page ?? 1), limit = Number(query.limit ?? 12)
if (!['all', 'Online', 'Onsite'].includes(String(channel)) || typeof channel !== 'string'
    || typeof search !== 'string' || search.length > 120
    || !Number.isSafeInteger(page) || page < 1 || page > 10000
    || !Number.isSafeInteger(limit) || limit < 1 || limit > 50) throw paymentError('Choose valid transaction filters.')
```
Response `data`: `{ items: [...], pagination: { page, limit, total } }`. Item keys (from the `items: rows.map(row => ({ ... }))` block): `id, channel, kind, description, reference, method, status, date, amountCentavos, principalCentavos, feeCentavos, receiptId, payment`. Verified values:

| Field | Values (verbatim from SQL) |
|---|---|
| `id` | `'${kind}:'||r.${id}` for onsite (`Fine:`, `Printing:`), `'Other:'||p.service_payment_id`, `'Online:'||p.payment_id`; preview rows `'Test:' + row.paymentId` |
| `channel` | `'Onsite'` or `'Online'` |
| `kind` | onsite `Fine`/`Printing`/`Other`; online `CASE WHEN p.print_request_id IS NOT NULL THEN 'Printing' WHEN p.fine_id IS NOT NULL THEN 'Fine' ELSE 'LostBook' END` |
| `status` | onsite `r.receipt_status` (web checks `'Issued'`), online `p.state` (`Succeeded`, etc.) |
| `method` | onsite `r.payment_method` / `'Cash'`; online `p.channel_code` (`GCASH`, `QRPH`) |
| `reference` | `COALESCE(r.receipt_number,'Payment record')` (onsite), receipt number or `'Online payment'` (online), preview `'PAY-' + paymentId.slice(0,8).toUpperCase()` |
| `receiptId` | `print_receipt_id` / `fine_payment_receipt_id` / `service_payment_id` / null |
| `payment` | `null` for onsite rows; for online rows `publicPayment(...)`; for preview rows the decorated attempt (with refund fields) |

Ordering `ORDER BY occurred_at DESC,id`. Dedup client-side by `id` when appending pages (new rows can shift page boundaries).

The web calls `paymentsApi.sync()` (errors ignored) and then `transactions({channel,search,page})` on every change of channel, search (250 ms debounce), page or refresh version. [VERIFIED: `UserPaymentsPage.tsx` useEffect]

### `payment` object on a Transactions row (refund-relevant fields)

`payments-api.ts` `Payment` type (verbatim excerpt): `refundRequests?:import('./refund-requests-api').RefundRequest[];refundRequestAllowed?:boolean;refundRequestReason?:string|null; demoWallet?:boolean;refundStatus?:string|null;refundedCentavos?:number;refundableCentavos?:number;refundEligible?:boolean;refunds?:import('./money-out-api').MoneyOutRecord[]`. These are optional on the wire. The plain `publicPayment(...)` (non-preview gateway path, `payments.service.ts:18`) does not emit any of them; only `decorations(...)` in the preview/hosted ledger does (`money-out.service.ts:350`). Android DTOs must default all of them to null/empty and the UI must show no refund affordance when `refundRequestAllowed != true`.

`paymentStatus(payment)` (web, `payments-api.ts:16`), verbatim, which `formatPaymentStatus` must be extended to match (the Phase 15 version at `PaymentRules.kt:122` handles only `refundStatus`):
```
if(payment.refunds?.some(row=>row.state==='Review'))return 'Refund needs review'
if(payment.refunds?.some(row=>row.state==='Processing'))return 'Refund processing'
if(payment.refunds?.some(row=>row.state==='Draft'))return 'Refund review'
if(payment.refundStatus)return payment.refundStatus
if(payment.localPreview&&payment.state==='Succeeded')return 'Payment successful'
if(payment.cancellationPending)return 'Waiting for cancellation'
```
then the state map `Quoted:'Ready to review',Prepared:'Ready to continue',Creating:'Waiting for confirmation',Active:'Payment in progress',Succeeded:payment.remainingCentavos>0?'Partially paid':'Paid',Expired:'Expired',Cancelled:'Cancelled',Review:'Needs review'`, default `'Waiting for confirmation'`. The server's `stateFor` produces the same precedence in `refundStatus` already, so adding `refunds: List<MoneyOutRecord>` to `PaymentRecord` is for exactness, low risk.

### Refunds

**Eligibility** (`money-out.service.ts` `requestOptions`, verbatim reason strings, in precedence order):
1. `'Wait until this payment is confirmed before requesting a refund.'` (state != Succeeded)
2. `'Refund requests are available for GCash payments only.'`
3. `'The refund window has ended.'` (180 days from `capturedAt ?? createdAt`)
4. `'A refund request is already in progress.'`
5. `'This payment has already been refunded.'`
6. `'Printing has already started or the original bill is unavailable.'`
Otherwise `refundRequestAllowed: true, refundRequestReason: null`.

**`GET user/payments/:id/refund-options[?amount=12.50]`** returns the `requestOptions` state plus `principalCentavos, feeCentavos, kind, quote:{principalCentavos,feeCentavos,totalCentavos}`; fields consumed by the web (`RefundRequestOptions`): `refundRequestAllowed, refundRequestReason, refundableCentavos, principalCentavos, feeCentavos, quote{principalCentavos,feeCentavos,totalCentavos}`. Without `amount` the quote is for the full `refundableCentavos`. If the payment is not `Succeeded` (or lacks provider ids) `ownedPayment` throws `409 REFUND_PAYMENT_UNAVAILABLE` ("Choose a confirmed online payment."), another reason the button must be gated on `refundRequestAllowed`.

**`POST user/payments/:id/refund-requests`** body keys are strictly `['amount','reason','reasonCode','requestKey','expectedTotalCentavos']` (`money-out.rules.ts:39-42` `inputObject` throws on any other key). Validation (verbatim): `refundReasons = ['REQUESTED_BY_CUSTOMER', 'DUPLICATE', 'INCORRECT_CHARGE', 'OTHER']`; reason via `text(input.reason, 'a refund explanation with at least 10 characters', 10, 500)` which rejects trimmed length outside 10..500 and any control character `/[\x00-\x1f]/` (so a newline in the explanation is rejected with "Enter a refund explanation with at least 10 characters."); `requestKey` must be a UUID (`paymentId()`); `expectedTotalCentavos` is compared with strict `!==` to the server total, so it must be a JSON integer. Server error codes (verbatim messages in parentheses):
- `REFUND_REQUEST_CONFLICT` 409 ("This request was already used. Open the saved refund request.")
- `REFUND_REQUEST_UNAVAILABLE` 409 (the eligibility reason)
- `REFUND_REQUEST_PENDING` 409 ("A refund request for this bill is already pending.")
- `REFUND_REQUEST_REJECTED` 409 ("Contact the librarian about the rejected request before submitting again.")
- `REFUND_REQUEST_LIMIT` 429 ("Contact the librarian before making more refund requests today.") (10 per 24 h)
- `REFUND_QUOTE_CHANGED` 409 ("The refundable amount changed. Review the updated total first.")
- 201 on success, `data` = `requestPublic(row)`.

Idempotency: a repeat call with the same `requestKey` and identical `principal/reason/reasonCode` returns the saved request instead of creating another; a differing repeat is `REFUND_REQUEST_CONFLICT`. So `requestKey` is created once per dialog and reused across retries (Phase 15 pattern).

**`POST user/payments/refund-requests/:id/withdraw`** body keys strictly `['version']`; the check is `input.version !== row.version` (strict, so version must be a JSON number). Already `Withdrawn` returns the row (idempotent); not `PendingReview` or stale version throws `REFUND_REQUEST_CHANGED` 409 ("This request changed. Refresh before continuing."). Not found: `REFUND_REQUEST_NOT_FOUND` 404.

**Request status labels** (`refund-request.rules.ts:13-20`, verbatim): `PendingReview` -> `'Pending librarian review'`; `Rejected` -> `'Rejected'`; `Withdrawn` -> `'Request withdrawn'`; Approved maps the operation state: `Draft:'Awaiting final approval', Processing:'Processing refund', Review:'Needs review', Succeeded:` `operation.principal < row.principal ? 'Partially refunded' : 'Refunded'`, `Failed:'Refund failed', Cancelled:'Refund review cancelled', Reversed:'Refund reversed'`, default `'Needs review'`. The server sends the finished label in `status`; the app displays `status` as is.

**`requestPublic` shape** (`refund-request.rules.ts:22-27`): the safe spread of the row plus `requestedPrincipalCentavos, requestedFeeCentavos, approvedPrincipalCentavos, approvedFeeCentavos, approvedTotalCentavos, status, reference: 'RR-' + id.slice(0,8).toUpperCase(), events[{at,state,note}]`. Web type: `id, paymentId, reference, kind, version, state, status, createdAt, updatedAt, requestedPrincipalCentavos, requestedFeeCentavos, approvedPrincipalCentavos?, approvedFeeCentavos?, approvedTotalCentavos?, reasonCode, reason, reviewNote?, operationId?, events`. Requested total shown = `requestedPrincipalCentavos + requestedFeeCentavos`. "Approved refund" line is shown only when `approvedTotalCentavos !== undefined` (JSON key absent), i.e. a null `Long?` in Gson.

**Refund history record** (`moneyOutPublic`, `money-out.rules.ts:61-68`): `id, type, state, paymentId, principalCentavos, feeCentavos, totalCentavos, appliedPrincipalCentavos, decision ('Restore'|'Cancel'), rail, reason, reasonCode, requestId, approvedAt, createdAt, expiresAt, providerState, providerReference, checkedAt, destination, reference ('REF-'+id8), events`. `RefundTimeline` shows `moneyOutStatus(state)`: `Draft:'Ready to review',Processing:'Processing',Succeeded:'Refunded',Failed:'Failed',Review:'Needs review',Cancelled:'Review cancelled',Reversed:'Transfer reversed'`, default `'Needs review'` (type Refund).

**When refunds are not enabled.** `payments.controller.ts:23-26`: `function moneyOut() { if (!localPaymentPreview) throw paymentError('Refunds and transfers are not enabled for this installation.', 'MONEY_OUT_SETUP_REQUIRED', 503) ...}`. `localPaymentPreview` is non-null only when `HOSTED_PAYMENT_PREVIEW === 'true'` (`payments.preview.ts:340`) or local-dev flags. On a pure gateway deployment, `refund-options`, `refund-requests` and `withdraw` all return 503 and no transaction row carries refund fields.

### Printing

**`GET printing/requests`** returns `data: PrintRequest[]` (no pagination) for the signed-in account, newest first. Select list (`printing.repository.ts:58`) includes `request_id, documents_expired_at, document_retention_hold, row_version, service_kind, output_mode, pricing_review_state, pricing_snapshot, page_findings, paper_brand_snapshot, file_name, number_of_copies, print_type, paper_size, page_count, total_sheets, calculated_cost, payment_status, job_status, created_at, ..., cancelled_reason` plus `paymentFields`, and receipt columns `print_receipt_id, receipt_number, verification_code, receipt_status, receipt_issued_at`. `paymentFields` (`printing.repository.ts:22-26`), verbatim: `AS amount_paid`, `AS balance`, `COALESCE(to_jsonb(pr)->>'preferred_payment_method','Online') AS preferred_payment_method`, `AS proof_payment_id`, `d.version AS deferred_version, d.reason AS deferred_reason, d.agreed_payment_date, d.approved_at AS deferred_approved_at, d.acknowledged_at AS deferred_acknowledged_at, d.revoked_at AS deferred_revoked_at`, `AS pay_later_accepted`. When a hosted preview ledger has credits, `previewPrint(...)` (`preview-balances.ts:25-32`) overlays `balance`, `payment_status` (`Paid`/`Partially Paid`/`Refunded`) and `localPaymentId` (camelCase) and may force `job_status:'Cancelled'`.

Web `PrintRequest` type (`printing-api.ts`, verbatim fields the app needs): `preferred_payment_method?:'Cash'|'Online'`, `row_version?:number`, `pricing_review_state?:'Ready'|'Pending'|'Awaiting confirmation'`, `pricing_snapshot?:PrintBill`, `page_findings?:PageFinding[]`, `localPaymentId?:string`, `balance?:number|string`, `deferred_version?:number`, `deferred_reason?:string`, `agreed_payment_date?:string|null`, `deferred_approved_at?:string`, `deferred_acknowledged_at?:string`, `deferred_revoked_at?:string`, `pay_later_accepted?:boolean`, `payment_status:'Unpaid'|'Partially Paid'|'Paid'|'Refund pending'|'Refunded'`, `job_status:'Pending'|'Printing'|'Ready for Pickup'|'Completed'|'Cancelled'`, `print_receipt_id?:number|null`, `receipt_number?:string|null`. `PrintBill`: `monoPages, colorPages, images[], pageCount, coloredPages[], baseCentavos, imageCentavos, totalCentavos, monoRate, colorRate, imageFeeMono, imageFeeColor, settingsVersion, mode, copies`. `PageFinding`: `page, hasImage, hasGraphics?, hasColor, imageReview`.

**Accept price** `POST printing/requests/:id/accept-price`, web body `{version:row.row_version, amount:row.calculated_cost}`. Server (`printing-phase-one.service.ts:155`): rejects with `409 PRINT_REVIEW_REQUIRED` "This price changed. Refresh and review it again." unless `pricing_review_state==='Awaiting confirmation'`, `job_status==='Pending'`, `Number(row.row_version)===Number(body.version)` and `amountCents(body.amount)===amountCents(row.calculated_cost)`. `amountCents` (`printing-phase-one.rules.ts:18`) does `String(value)` and requires `/^\d+(\.\d{1,2})?$/`. Success `data = {request_id, pricing_review_state:'Ready'}`.

**Acknowledge pay later** `POST printing/requests/:id/pay-later/acknowledge`, web body `{version:row.deferred_version, accepted:true}`. Server (`printing-deferred.service.ts`): `409 PRINT_PAY_LATER_REVIEW` unless approval exists, not revoked, `Number(approval.version)===positiveId(body.version)`; requires `job_status==='Pending'`, `pricing_review_state==='Ready'`, snapshot/amount unchanged ("The bill changed. Ask the librarian to review pay later again."); `body.accepted!==true` gives `422` "Confirm that you agree to pay the remaining balance."; already acknowledged returns `{request_id, status:'Acknowledged', version}` (idempotent).

**Document prints default to Online.** `printing-phase-one.service.ts:119` defaults `payment_method` to `'Online'` when omitted. Android's `printSubmitFields` omits it today, so the server stores Online already. Adding `"payment_method" to "Online"` mirrors the web body exactly but changes the `printSubmitFields` map pinned by `PrintingContractTest.kt:112`. Optional, see Open Question 3.

### Rate limits and gating
- `user.use(requireJwtRoles('Student','Faculty'),requireCsrfForStateChanges)`; `writes` limiter 20 requests/minute per account on `sync`, `quote`, `checkout`, `refund-requests` POST, `withdraw`, `check`, `resume`, `cancel` (`payments.routes.ts:16-20`, message `PAYMENT_RATE_LIMIT`). Phase 15's `userFacingMessage` already maps `PAYMENT_RATE_LIMIT`. `transactions` and `refund-options` GET are not limited.
- Printing quote/submit limiter is separate (8/min), not touched by this phase.

## Web Copy and Layout Facts (design contract, D-00 / D-14)

Source files: `StudentPrintingPage.tsx`, `PayLaterNotice.tsx`, `PrintAnalysisSummary.tsx`, `UserPaymentsPage.tsx`, `RefundRequestDialog.tsx`, `RefundReview.tsx`, `PaymentResultPage.tsx`. Copy is verbatim; browser-only words are noted.

### Print form (`PrintRequestForm.tsx` + Android `PrintingServiceScreen.kt`)
- Android lines to change: description `"Upload a PDF or DOCX, confirm the server price, then pay cash at the library counter."` (`PrintingServiceScreen.kt:194`) and `"${it.totalSheets} total printed sheets · Cash payment at the library counter"` / `"Cash payment at the library counter"` (`:350-351`). Replace with the web's wording: page description `Upload a PDF or DOCX for automatic page pricing, or request photocopying and track pickup readiness.` is the web's header (photocopy is out of scope, so the planner should use the web's first clause and keep the app's existing eyebrow/title). Under the price, the web shows `{quote.total_sheets} sheets · {quote.printable_file_name}` and `· Converted for printing` when the file name differs; it has no payment-method text for document prints.
- Success texts already match the web: `Request submitted for page review. The final price will appear in your requests.` / `Request submitted. Payment options are available in your requests.` (`PrintingServiceScreen.kt:396,398`).
- Web `PrintAnalysisSummary` is also rendered under the quote on the form (`<PrintAnalysisSummary bill={quote.pricing} pages={quote.pages} review={quote.needs_review}/>`). Android shows only "Calculated cost"/"Estimated total". Recommended: reuse the shared composable here once `PrintQuoteDto.pricing` is widened (cheap; see Open Question 2).

### `PrintAnalysisSummary` (`money = cents → ₱x.xx`)
Rows: `Monochrome pages` = `{monoPages} × ₱{monoRate/100} × {copies}`; `Colored pages` = `{colorPages} × ₱{colorRate/100} × {copies}`; `Page subtotal` = `₱{baseCentavos/100}`; `Image-page additions` = `₱{imageCentavos/100}`; total row labelled `Estimated total` when `review` else `Total`. Collapsible `Page details`: `Images detected on pages: {list|None}`, `Color detected on pages: {list|None}`, `Possible graphics on pages: {list|None}`, note `Images can include scanned text and logos. Staff reviews uncertain pages before adding image charges.` When `review`: `Staff will verify the pages. You’ll review and accept the final price before paying.` (curly apostrophe in the web source). Renders nothing when `bill` is absent.

### Printing history row (`StudentPrintingPage.tsx`)
- Header line: `{file_name}` (+ `Document expired · history retained` when `documents_expired_at`), sub line `{service_kind ?? 'Print'} · {page_count} pages · {number_of_copies} copies · {output_mode ?? print_type} · {paper_size}`, badges payment then job status.
- Totals line: `Total ₱{calculated_cost:0.00}` and, only when `payment_status === 'Partially Paid'`, `Due ₱{(balance ?? calculated_cost):0.00}`.
- Actions: `View payment` when `localPaymentId`; `View transaction` when `print_receipt_id` (links to Transactions with `search=receipt_number`, **not listed in D-04**, see Open Question 4); `Cancel` when `Pending` + `Unpaid`.
- Pricing review block when `pricing_review_state && !== 'Ready' && job_status !== 'Cancelled'`: heading `Waiting for staff page review` (state `Pending`) or `Final price ready for your confirmation` (`Awaiting confirmation`, plus summary and `Review final price`).
- Confirm dialog: title `Confirm final price`; line `Request #{request_id} · {file_name}`; summary; `Accept this price to enable payment. You can cancel an unpaid request instead.`; button `Accept ₱{calculated_cost:0.00}` / `Saving…`. Success banner `Price accepted. Payment options are now available.`; failure banner falls back to `Unable to accept price.` and the list is reloaded in both cases.
- Pay section shown when `(!pricing_review_state || pricing_review_state==='Ready') && ['Unpaid','Partially Paid'].includes(payment_status) && job_status !== 'Cancelled'`: Cash text `Selected payment: Pay cash at library counter. Present this request to library staff to settle in cash.` (the words `Pay cash at library counter` are bold) when `preferred_payment_method === 'Cash'`, else `PaymentAction kind="Printing" targetId={request_id} title={file_name}` (`allowNew` defaults true).
- Footer: `Your online and onsite payment records are in Transactions.` with `Transactions` as a link.
- Cancel dialog (already in app): `Cancel this print request?` / `Unpaid pending print requests can be cancelled before printing begins.` / `Keep request` / `Cancel print request`.

### `PayLaterNotice`
Hidden when `!deferred_approved_at || deferred_revoked_at || payment_status==='Paid' || job_status==='Cancelled'`. Heading `Pay-later agreement` (`pay_later_accepted`) or `Pay later is available`; `Remaining balance: ₱{(balance ?? calculated_cost):0.00}.` (amount bold); `{deferred_reason}`; `Agreed payment date: {first 10 chars}` when present; accepted -> `You acknowledged this balance. It remains payable.`; else if `job_status==='Pending'` -> checkbox `I agree to pay the remaining balance.` and button `Confirm pay-later agreement` (`Confirming…` while busy, disabled until checked); fallback error `Unable to confirm. Refresh and try again.`

### Transactions (`UserPaymentsPage.tsx`)
- Header: `Transactions` / `All your library payment activity, in one place.`; refresh label `Refresh transactions`.
- `Need to pay a bill?` + links `Printing service` and `Fines`.
- Filter chips `All transactions` / `Online` / `Onsite`; search placeholder `Search reference or service` (maxLength 120).
- Count: `{total} matching transaction{s}` (singular when 1). Error: the server message or `Transactions could not load. Try again.` with `Try again`. Loading skeleton, label `Loading transactions…`.
- Row title: if `payment?.localPreview` then `Printing payment` / `Replacement charge` (LostBook) / `Library service payment` (Other) / `Library fine payment`; else `row.description`. Meta: `{reference}`, then `{fineDate(date)} · {method}` where `GCASH` -> `GCash`, `QRPH` -> `QRPh`, else raw. Chips: channel (`Online`/`Onsite`), status (`paymentStatus(payment)` if payment else `Payment received` for `Issued` else raw status; success tone when status is `Issued` or `Succeeded`). Amount label `Amount` + peso. Footer note `Includes ₱{fee} transaction fee` or `No online transaction fee`.
- Row actions: `Request refund` (`payment.refundRequestAllowed`), `View status` (`payment` present), `Payment record` (aria label `Download {reference}`; `Downloading…` while busy) shown when `receiptId` or (`payment.localPreview && kind==='Printing' && payment.state==='Succeeded'`). Row-scoped error text on failure, default `The payment record could not download.`; guard `if (downloading || (!row.receiptId && !(...)))`.
- Under row: `payment.refundRequestReason` when `payment.state==='Succeeded'` (note style); `RefundRequestHistory` when `payment.refundRequests?.length`; `<details>` `Refund history` -> `RefundTimeline` when `payment.refunds?.length`.
- Empty: heading `No matching transactions.` (search or non-`all` channel) else `No transactions yet.`; body `Confirmed onsite payments and online checkout attempts appear here.`; action `Clear filters` or link `Open printing service`.
- Web paging is Previous/Next with `Page {n} of {pages}`; the app uses Load more (D-06).

### Refund dialog (`RefundRequestDialog.tsx`)
- Title `Request refund`. Loading `Loading refund options…`. Load error shows the server message (fallback `Refund options could not load.`) plus `Retry refund options` while no options loaded.
- Step 1: line `{payment.description ?? 'Library payment'} · PAY-{paymentId first 8, uppercased}`; `Payment available to refund` + peso; if not allowed show `refundRequestReason`; else fieldset legend `Amount to request` with radios `Full remaining payment` / `Part of the payment`; part -> `Amount in pesos` field, error `Enter an amount greater than ₱0.00 up to {refundable peso}.`; select label `Refund reason`, placeholder `Choose a reason`, options (value -> label): `REQUESTED_BY_CUSTOMER` -> `Cancel unstarted printing / requested cancellation`, `DUPLICATE` -> `Duplicate payment or overpayment`, `INCORRECT_CHARGE` -> `Incorrect fine / found or returned book`, `OTHER` -> `Other`; textarea `Explain your request` (maxLength 500); note `{n} / 10 minimum characters. ` (only while < 10) + `Use at least 10 characters. A reason alone does not cancel a charge or confirm a book return.`; button `Review request` / `Checking…`; enabled when allowed, reasonCode chosen, trimmed length >= 10 and amount valid.
- "Review request" re-fetches `options(paymentId, amount)` where `amount` is the typed string for a part, or `(refundableCentavos/100).toFixed(2)` for full; if `!latest.refundRequestAllowed` it errors with `latest.refundRequestReason ?? 'This payment cannot be refunded.'`.
- Step 2: `Review your request`; rows `Payment amount requested`, `Transaction fee included`, `Total requested`; text `Returns through the original GCash payment if approved.`; `Reason: {reason}`; note `The librarian checks your request before deciding. Sending this request does not return money automatically.`; buttons `Edit request` / `Submit refund request` (`Submitting…`). Submit body amount is `(review.principalCentavos/100).toFixed(2)`, `expectedTotalCentavos: review.totalCentavos`.
- Saved: `Request submitted`, status line `Pending librarian review`, `{reference}. No refund has been sent. Your original payment stays applied until a refund is confirmed.`, button `Done`.
- Fallback submit error: `The request could not be saved. Please try again.`
- `RefundRequestHistory`: heading `Refund requests`; per request `{status}` + peso total, `{reference} · {Manila date-time}`, `Librarian note: {reviewNote}`, `Approved refund: {₱} (including transaction fee)`; for `PendingReview`: `Withdraw request` -> (web inline; app uses `AppDialog` per D-12) `Withdraw this request? Your payment will stay applied.` / `Confirm withdrawal of request` (`Withdrawing…`) / `Keep request`; fallback error `The request could not be withdrawn.`
- `RefundTimeline` heading `Refund history`; per record `moneyOutStatus(state)` + peso `totalCentavos`; `{reference} · {Manila date}`; `{₱principal} payment + {₱fee} transaction fee`; `The refunded part of the bill becomes unpaid after confirmation.` (decision `Restore`) else `The refunded part of the charge is cancelled after confirmation.`; for `Processing`/`Review` also `The original payment stays applied until the refund is confirmed.`

### `PaymentResultPage.tsx` links (Phase 15 deferrals)
Top link `Back to Transactions`; bottom link `Back to printing` when `payment.kind === 'Printing'` else `Back to library fines`, and `Refresh status`. Android currently has only `Back to library fines` (`PaymentResultScreen.kt:228, 339`, param `onBackToFines`). Web also shows `PaymentProofPanel` for Printing (deferred).

### Fines banner
Web `StudentFinesPage.tsx:34` shows `How to pay` with an action link `Transactions`; Android's banner (`FinesScreen.kt:156-157`) already carries the same sentence but has no action. `ElmsBanner` accepts `actionLabel`/`onAction`.

### Navigation order (web)
Student nav order (test in `PortalLayout.revisions.test.tsx:79`): `...,'printing','attendance','fines','transactions','clearance'`. Drawer item goes after Fines, before Clearance. The web refreshes Transactions and Printing on a 30 s interval while visible (`usePaymentUpdates(refresh, interval = 30_000)`), supporting `LiveRefresh(everyMs = 30_000L, enabled = repository.session.isAuthenticated)` on both (answers the Discretion item; recommended yes).

## Existing Android Code Facts (verified by reading this session)

| Fact | Where | Consequence |
|---|---|---|
| `PrintRequestDto` has only 10 fields (`request_id` ... `created_at`) | `network/dto/LibraryDtos.kt:404-427` | Widen with all fields above, all nullable. `localPaymentId` is camelCase on the wire (no `@SerializedName` needed; keep `alternate` style used elsewhere). |
| `PrintRequest` model has `amountPaid = if Paid cost else 0.0` | `PrintingRepository.kt` `toPrintRequest()` | Replace with `amount_paid`/`balance` from the DTO. |
| `PrintRequest.canCancel` = `PENDING && Unpaid` | `LibraryModels.kt:379-381` | Equals web rule; keep. |
| History screen uses `PrintQueueCard(request, footer)`; `PrintingServiceScreen` also shows top 5 plain cards | `PrintingHistoryScreen.kt`, `PrintingServiceScreen.kt:432` | New row sections go in the history screen footer; the 5-card preview stays plain. |
| `PrintRequest.id: String`; preview id is `"preview-print-1"` | `PreviewScaffold.kt:504-516` | `PaymentActionSection` needs `Int`; use `id.toIntOrNull()` and skip Pay otherwise. Preview fixtures must use numeric ids. |
| `loadPaymentRecordPdf`: `Other` -> service-charge route; everything else -> `fineReceiptPdf` | `PaymentRepository.kt:205-215` | Wrong for `Printing`. Add `Printing` -> `printReceiptPdf(id: Int)` and, when no `receiptId` but succeeded provider payment, `user/payments/{id}/record/pdf`. |
| `PaymentRecord` and `PaymentDto` carry `refundStatus/refundedCentavos/refundableCentavos/refundEligible/refundReview` only | `PaymentDtos.kt`, `PaymentModels.kt` | Add `refundRequestAllowed: Boolean?`, `refundRequestReason: String?`, `refundRequests: List<RefundRequestDto>?`, `refunds: List<MoneyOutRecordDto>?`. |
| `PaymentActionSection(kind, targetId, title, allowNew, onOpenPaymentResult, modifier)` | `dashboard/payments/PaymentAction.kt:456` | Reuse directly for Printing (`allowNew = true`). Options must be loaded into `paymentOptionsByTarget` via `reloadPaymentOptionsSafely`, as `FinesScreen` does with `Semaphore(4)` (`FinesScreen.kt:507-520`). |
| `LibraryApi` receipt PDFs: `fineReceiptPdf(Long)`, `printReceiptPdf(Int)`, `serviceChargeReceiptPdf(Long)`, `printInvoicePdf(Int)` | `LibraryApi.kt:241,365-376` | No new receipt routes except the record PDF. `receiptId` is `Long?`; `printReceiptPdf` needs `Int` (use `toInt()` after range check). |
| Payment POSTs send `@Body body: Map<String,String> = emptyMap()` | `LibraryApi.kt:260-286` | For `refund-requests` and `accept-price` use small data-class bodies; for `withdraw` and `acknowledge` too (typed Int/Boolean, see Pitfall 3). |
| Drawer + nav | `DashboardDrawerItems.kt`, `DashboardScreen.kt:160-170, 678-720` | Add `Transactions` item and route; extend the selected-item rule so `payment_result/*` highlights the right item (it currently always highlights Fines). |
| State guard | `LogoutClearsStateTest.owners(...)` already lists `repo.printing` and `repo.payments` | New `mutableStateOf`/`mutableStateListOf` in those two classes are auto-scanned; new `clear()` lines are mandatory. |
| Date/money helpers | `formatManilaDateTime(raw)`, `formatPeso(Double)`, `formatCentavos(Long)`, `formatQuoteAmountParam(Long)` | Reuse. `agreed_payment_date`: use `formatDate()` (`take(10)`) not a parser, as the web slices 10 chars. |
| Status tones | `data/StatusTone.kt` already knows `unpaid`, `partially_paid`, `refund_pending`, `refund_needs_review`, `issued`, etc. | `StatusBadge(label)` is enough. |

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Pay flow for print requests | New checkout code | `PaymentActionSection(kind = PaymentKind.Printing, ...)` + `PaymentResultScreen` | Phase 15 already handles quote, requestKey reuse, Custom Tab, allowlist, verification, single-shot reloads. |
| Paging | Paging 3 or a new paging class | `PageCursor`, `fetchPages`/`newItems`, `LoadMoreState`/`LoadMoreFooter` | Established, tested (`PagingTest`, `LoadMoreStateTest`). |
| Receipt sharing | Custom file IO | `downloadPdf` + `sharePdf` (FileProvider) | Existing, session-end aware. |
| Refund fee/amount math | Client-side fee calculation | Server `quote` from `refund-options?amount=` | The server's cumulative-rounding fee is authoritative; `expectedTotalCentavos` must equal it exactly. |
| Peso/centavo strings | Double math | `parsePartialAmountCentavos`-style integer parse and `formatQuoteAmountParam` | Phase 15 pattern avoids Double drift. |
| Error text | Showing `ApiException.message` | `userFacingMessage(error, fallback)` | Project rule; unknown codes fall to `sanitizeApiMessage`. |
| Dialog | New dialog chrome | `AppDialog` (confirm), existing `PaymentReviewDialog` as the full-screen dialog template | Consistent. |

**Key insight:** this phase adds almost no new mechanism. Every risk is a contract detail (strict body shapes, optional refund fields, receipt route per kind), not an architectural unknown.

## Common Pitfalls

### Pitfall 1: Printing "Payment record" downloads the wrong receipt
**What goes wrong:** Phase 15's `loadPaymentRecordPdf` sends every non-`Other` kind to `fines/receipts/{id}.pdf`. A printing receipt id on that route returns 404/another account's number space.
**Why:** Phase 15 only had Fine/LostBook/Other charges.
**Avoid:** Route by kind: `Printing` -> `printReceiptPdf(id)`, `Other` -> `serviceChargeReceiptPdf`, `Fine`/`LostBook` -> `fineReceiptPdf`; `payment != null && receiptId == null && kind==Printing && state==Succeeded` -> `user/payments/{paymentId}/record/pdf`. Pin with a contract test per kind.
**Warning signs:** "This feature is not available right now." on a printing row.

### Pitfall 2: Refund UI shown or failing on a deployment without the money-out ledger
**What goes wrong:** On a pure gateway deployment refund routes return `503 MONEY_OUT_SETUP_REQUIRED` and no row has refund fields; a UI keyed on anything but `refundRequestAllowed == true` would show a dead button or a raw server sentence.
**Avoid:** Default all refund fields to absent; show "Request refund" only when `refundRequestAllowed == true`; map `MONEY_OUT_SETUP_REQUIRED` to friendly copy in `UserFacingErrors`; keep Transactions fully usable without refund data.

### Pitfall 3: Body shapes the server rejects (strict key sets, integer/boolean types)
**What goes wrong:** `refund-requests` rejects any extra or missing key via `inputObject`; `withdraw` rejects anything but `{version}`; `version`/`expectedTotalCentavos` compared with `!==` need JSON numbers; `accepted` must be boolean `true`; accept-price `amount` is stringified server-side and must match `^\d+(\.\d{1,2})?$`.
**Avoid:** dedicated data classes with exactly these members (`amount: String`, `reasonCode: String`, `reason: String`, `requestKey: String`, `expectedTotalCentavos: Long`; `version: Int`; `accepted: Boolean`). Send accept-price `amount` as a two-decimal string built from centavos (`formatQuoteAmountParam`), never `calculatedCost: Double`. Add request-body assertions in the fake-API tests (read `request.body` like `PaymentRepositoryContractTest` does for checkout).

### Pitfall 4: Explanation text with newlines or control characters
**What goes wrong:** Server `text()` rejects `/[\x00-\x1f]/`, so a multiline explanation fails with "Enter a refund explanation with at least 10 characters." even though it is long enough.
**Avoid:** Use a single-line field with `maxLength` 500 (`KeyboardOptions` with `ImeAction.Done`, no newline), or strip/replace control characters before validation and sending; count the trimmed length for the live `N / 10 minimum characters.` note.

### Pitfall 5: `sync` on every keystroke exhausts the 20/min write limiter
**What goes wrong:** The web calls `paymentsApi.sync()` before every transactions fetch; a debounced search plus chip taps can hit `PAYMENT_RATE_LIMIT` quickly, and `sync` also runs on Fines and Printing.
**Avoid:** best-effort `sync` only on first open and pull-to-refresh; filter/search/load-more call only `transactions`. Swallow `sync` failures (`orNullOnFailure`).

### Pitfall 6: Stale or shifting pages when appending
**What goes wrong:** New payments change `ORDER BY occurred_at DESC` boundaries between page fetches; duplicate row ids crash `LazyColumn` keys.
**Avoid:** `newItems(existing, next){ it.id }` and discard a late page reply when `cursor` or filters changed (`if (cursor != from) return@tracked`).

### Pitfall 7: Printing options N+1 and stale options after reload
**What goes wrong:** One `GET user/payments/options` per eligible row; options cached in `optionsByTarget` go stale after a history reload (web uses `refreshKey`).
**Avoid:** load options only for rows passing the Pay predicate (unpaid/partial, review not pending, not cancelled), `Semaphore(4)`, guarded by `session.isAuthenticated`, and reload options after each history reload (mirror `FinesScreen.loadUnpaidPaymentOptions`).

### Pitfall 8: Library closed makes printing POSTs 403
**What goes wrong:** While the library is closed, accept-price, acknowledge, submit and cancel return `403 LIBRARY_CLOSED_VIEW_ONLY` (long server sentence), while Pay still works.
**Avoid:** let `userFacingMessage` pass the sanitized server message (or add a short mapping); do not treat it as a session end. The existing `LibraryOpenStatus` state can disable the buttons, but the web does not, so keep parity and show the error.

### Pitfall 9: Numbers as strings and dates as timestamps
**What goes wrong:** `calculated_cost`, `balance`, `amount_paid` are Postgres `numeric` and may arrive as strings (the existing pricing test already sends `"2.00"`); `agreed_payment_date` is a `date` that may serialize as `2026-12-15T00:00:00.000Z`.
**Avoid:** Gson `Double?` fields accept numeric strings; compare money in centavos; show the date with `take(10)` like the web. `pay_later_accepted` can be null when no approval joins, treat null as false.

### Pitfall 10: Back navigation and drawer highlight for Printing payments
**What goes wrong:** `PaymentResultScreen` always pops to Fines and the drawer highlights Fines for every `payment_result/*` route (`DashboardScreen.kt:168`).
**Avoid:** pass the payment kind (or origin) so Printing returns to `PrintingHistory` ("Back to printing") and add "Back to Transactions"; adjust the highlight rule.

### Pitfall 11: Transactions `payment.paymentId` vs row `id`
**What goes wrong:** Row `id` is `Online:<uuid>` / `Test:<uuid>` / `Fine:<n>`; navigating `PaymentResult/{row.id}` fails the UUID check.
**Avoid:** use `payment.paymentId` for View status, refund and PDF calls; never the row id.

### Pitfall 12: Cross-account leakage via new state
**What goes wrong:** Late transactions/refund replies after sign-out repopulate lists (Core Value).
**Avoid:** every load through `auth.tracked`; new list/cursor/filter fields cleared in `PaymentRepository.clear()` and `PrintingRepository.clear()`; add a populated-state case to `LogoutClearsStateTest` and a late-reply latch test like `PaymentRepositoryContractTest`'s.

## Code Examples

Shapes below use only values quoted verbatim in the Server Contract section above.

### Retrofit additions (`LibraryApi.kt`)
```kotlin
// Source: routes verified in payments.routes.ts:24,30-32 and printing.routes.ts (userPrintingV1Router)
@GET("api/v1/user/payments/transactions")
suspend fun paymentTransactions(
    @Query("channel") channel: String,
    @Query("search") search: String,
    @Query("page") page: Int,
): Response<ApiEnvelope<TransactionsPageDto>>

@GET("api/v1/user/payments/{paymentId}/refund-options")
suspend fun refundOptions(
    @Path("paymentId") paymentId: String,
    @Query("amount") amount: String? = null,   // null is omitted by Retrofit
): Response<ApiEnvelope<RefundRequestOptionsDto>>

@POST("api/v1/user/payments/{paymentId}/refund-requests")
suspend fun createRefundRequest(
    @Path("paymentId") paymentId: String,
    @Body body: RefundRequestBody,
): Response<ApiEnvelope<RefundRequestDto>>

@POST("api/v1/user/payments/refund-requests/{requestId}/withdraw")
suspend fun withdrawRefundRequest(
    @Path("requestId") requestId: String,
    @Body body: WithdrawRefundBody,
): Response<ApiEnvelope<RefundRequestDto>>

@GET("api/v1/user/payments/{paymentId}/record/pdf")
suspend fun paymentRecordPdf(@Path("paymentId") paymentId: String): Response<ResponseBody>

@POST("api/v1/printing/requests/{requestId}/accept-price")
suspend fun acceptPrintPrice(@Path("requestId") requestId: Int, @Body body: AcceptPriceBody): Response<ApiEnvelope<Any>>

@POST("api/v1/printing/requests/{requestId}/pay-later/acknowledge")
suspend fun acknowledgePayLater(@Path("requestId") requestId: Int, @Body body: AcknowledgePayLaterBody): Response<ApiEnvelope<Any>>
```
Empty `search` must still be sent as `search=` (the web always sends it: `new URLSearchParams({...filters,page})`); the server defaults a missing one to `''` anyway.

### Bodies (exact key sets)
```kotlin
// Source: money-out.service.ts inputObject keys ['amount','reason','reasonCode','requestKey','expectedTotalCentavos']
data class RefundRequestBody(
    val amount: String,                 // "12.50" via formatQuoteAmountParam(centavos)
    val reasonCode: String,             // one of REQUESTED_BY_CUSTOMER | DUPLICATE | INCORRECT_CHARGE | OTHER
    val reason: String,                 // trimmed, 10..500, no control characters
    val requestKey: String,             // UUID, created once per dialog (rememberSaveable)
    val expectedTotalCentavos: Long,    // quote.totalCentavos from the "Review request" fetch
)
data class WithdrawRefundBody(val version: Int)            // inputObject keys ['version']
data class AcceptPriceBody(val version: Int, val amount: String)          // printing-api.ts acceptPrice
data class AcknowledgePayLaterBody(val version: Int, val accepted: Boolean = true) // printing-api.ts acknowledgeDeferred
```

### Pure rules to unit-test (sketch)
```kotlin
// Source: web partAmountValid + RefundRequestDialog valid; PrintingPage Pay predicate
val REFUND_AMOUNT = Regex("""^(0|[1-9]\d{0,7})(\.\d{1,2})?${'$'}""")
fun refundPartAmountValid(raw: String, refundableCentavos: Long): Boolean =
    REFUND_AMOUNT.matches(raw) && (parsePartialAmountCentavos(raw, refundableCentavos) ?: return false) > 0
fun printPayEligible(r: PrintRequest) =
    (r.pricingReviewState == null || r.pricingReviewState == "Ready") &&
    r.paymentStatus in setOf("Unpaid", "Partially Paid") && r.status != PrintStatus.CANCELLED
fun payLaterNoticeVisible(r: PrintRequest) =
    r.deferredApprovedAt != null && r.deferredRevokedAt == null &&
    !r.paymentStatus.equals("Paid", true) && r.status != PrintStatus.CANCELLED
```
(`parsePartialAmountCentavos(raw, balanceCentavos)` already exists in `PaymentRules.kt:76`; confirm it returns null for out-of-range before reusing for the `<= refundable` bound.)

## State of the Art

Not a technology-churn phase. The only "currency" issue is that the roadmap text predates the web's current student/staff split (see Roadmap Wording Corrections). The web payment UI is on the hosted practice-checkout model (`isSample: true`, `environment: 'test'` in `publicPayment`), consistent with Phase 15.

## Runtime State Inventory

Not a rename/refactor/migration phase. Omitted.

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | The production API is deployed from a commit equivalent to `origin/main@34dac1a` for these modules (evidence: the live web bundle contains the same route strings and UI copy; backend deployment commit not observable unauthenticated). | Server Contract | A route could be missing/changed in production; mitigated by Ethan's authenticated read and by the app showing friendly errors. |
| A2 | Production runs the hosted payment-preview ledger (`HOSTED_PAYMENT_PREVIEW=true`) so refund routes work and rows carry refund fields. Not observable without sign-in. | Refunds / Pitfall 2 | If false, `refund-options`/`refund-requests`/`withdraw` return 503 and no refund UI ever appears; PAY-06 cannot be exercised on a device even though code is correct. |
| A3 | `agreed_payment_date` and other timestamps serialize as ISO strings whose first 10 chars are the local date. | Pitfall 9 | Off-by-one display if the server TZ is not UTC; low. |
| A4 | `pay_later_accepted` serializes as JSON boolean or null. | Pitfall 9 | Minor parse mismatch; `Boolean?` + null-as-false is tolerant either way. |
| A5 | `GET user/payments/:id/record/pdf` works for any succeeded provider payment of the owner (the web uses it only for `localPreview` Printing). | Receipts | If it is Printing-only, non-Printing payment rows without `receiptId` simply show no "Payment record" button (same as the web). |
| A6 | Showing `PrintAnalysisSummary` on the print form and a "View transaction" link on printing rows is wanted though neither is a locked decision. | Open Questions 2, 4 | Planner scope creep vs. parity gap; both are small. |

## Open Questions (RESOLVED)

All five were resolved at planning (2026-12-10, plan revision 1) with the defaults below; the plans implement them.

1. **Does production run the refund-capable payment ledger?**
   - Known: refund routes require `localPaymentPreview`; source proves it, bundle proves the UI ships; nothing unauthenticated can prove the runtime mode.
   - Unclear: whether `GET user/payments/transactions` rows carry `refundRequestAllowed`.
   - Recommendation: add a human-verify checkpoint (Ethan, signed in, read-only GET of `transactions` on a device or via the web DevTools, no writes) next to Phase 15's UAT item 1. Code ships either way; only device UAT of PAY-06 depends on it. Do not let an agent sign in or call production.
   - **RESOLVED:** the code ships either way. Refund UI shows only when a row's payment has `refundRequestAllowed == true`, so with refunds off (fields absent, or 503 `MONEY_OUT_SETUP_REQUIRED`) it stays hidden. Ethan answers the runtime question with signed-in read-only GETs at the plan 16-04 gate, before any UI plan, and the plan 16-08 device smoke shows it on the device.
2. **Show the breakdown on the print form too?** Web does (`PrintAnalysisSummary` under the quote). CONTEXT D-01/D-03 only lock it for the confirm dialog/row. Recommendation: include, since the composable is shared and success criterion 1 says "web's price review". Needs `PrintQuoteDto.pricing` widened (keep `monoRate`/`colorRate` as `String` for the submit echo, add the numeric breakdown fields).
   - **RESOLVED:** included. Plan 16-01 widens the quote pricing; plan 16-07 shows `PrintAnalysisSummary` under the price on the print form.
3. **Add `payment_method=Online` to the submit body?** Server defaults it, so behaviour is identical; adding it mirrors the web but requires updating `PrintingContractTest.kt:112` (pins the field map). Recommendation: skip (ponytail), note in the summary.
   - **RESOLVED:** no `payment_method` field. The submit body is unchanged and the server stores Online (plan 16-01 Task 2 and plan 16-07 Task 3 check it stays out).
4. **"View transaction" link on printing rows** (web: when `print_receipt_id`, to `transactions?search=<receipt_number>`). Not in D-04. Recommendation: include; it is one button and the Transactions screen already needs an initial-search argument for deep links. Confirm with Ethan or record as deviation.
   - **RESOLVED:** included as web parity. Plan 16-07 adds "View transaction", which presets the Transactions search through `setTransactionsFilter` (no route argument).
5. **Library-closed behaviour for accept/acknowledge buttons.** Web does not disable them; keep parity unless the planner prefers disabling via existing open-status state.
   - **RESOLVED:** no closed-library disabling, as on the web. A 403 `LIBRARY_CLOSED_VIEW_ONLY` passes through `userFacingMessage` unmapped, so the server's own sentence shows (plan 16-03 Task 3).

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK | Gradle | yes | OpenJDK 25.0.4.1 (project builds with the wrapper, Gradle 9.1.0) | - |
| Gradle wrapper | tests/build | yes | `gradlew` present | - |
| Android SDK, adb, emulator | visual verification | yes | `adb.exe`, `emulator.exe` under `%LOCALAPPDATA%/Android/Sdk` | - |
| AVDs | visual verification | yes | `Pixel_5`, `Sti_Api26` (project rule: start camera-less: `-camera-back none -camera-front none -no-snapshot`) | - |
| Server clone (read-only) | contract reading | yes | `C:\Users\Ethan\Documents\github\StiOrmocLibrary`, `origin/main` = `34dac1a` (2026-11-25) | `git show origin/main:<path>` only; never push/modify |
| curl | read-only prod probes | yes | 8.15.0 | - |
| Production API | probes only | reachable | `/api/health` healthy, `databaseSchema.ready: true` | - |

**Missing dependencies with no fallback:** none.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4.13.2 on the JVM, fake server via `routedLibraryApi` + `FakeSessionStore` (`app/src/test/java/com/example/stismartlib/support/TestDoubles.kt:98`). No Robolectric/MockK/Turbine. |
| Config file | `app/build.gradle.kts` (release host unit tests enabled, see Phase 15 VALIDATION) |
| Quick run command | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.Transactions*" --tests "com.example.stismartlib.Refund*" --tests "com.example.stismartlib.PrintingPayment*" --tests "com.example.stismartlib.LogoutClearsStateTest" --console=plain` |
| Full suite command | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` (baseline recorded after Phase 15: 637 per variant, per `15-VERIFICATION.md`) |

### Phase Requirements -> Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| PRT-01 | `PrintRequestDto` parses review/pay-later fields; `AcceptPriceBody`/`AcknowledgePayLaterBody` exact JSON (`version` int, `amount` two-decimal string, `accepted` true); accept/acknowledge single-flight; reload after write; error on 409 keeps list reload | contract (fake API) | `--tests "com.example.stismartlib.PrintingPaymentContractTest"` | Wave 0 |
| PRT-01 | Pure `payLaterNoticeVisible`, `printPayEligible`, `printReviewState` rules; web copy constants equal quoted strings | unit | `--tests "com.example.stismartlib.PrintingPaymentRulesTest"` | Wave 0 |
| PRT-01 | "cash at the library counter" print-form copy removed | unit (reads source text) or grep gate | `PrintingPaymentRulesTest.cashCounterCopyIsGoneFromThePrintForm` (reads `app/src/main/java/dashboard/printing/PrintingServiceScreen.kt`, asserts no `Cash payment at the library counter` and no `then pay cash at the library counter`; Fines banner text must stay) | Wave 0 |
| PRT-02 | History row eligibility matrix (every payment x pricing x job state), `Due` only when Partially Paid, `View payment` only with `localPaymentId`, cash notice when `preferred_payment_method == 'Cash'` | unit | `PrintingPaymentRulesTest` | Wave 0 |
| PRT-02 | History load runs sync first, then `printing/requests`; sync failure does not block; unauthenticated makes 0 requests | contract | `PrintingPaymentContractTest` | Wave 0 |
| PAY-04 | `transactions` URL has `channel`, `search`, `page`; `pagination` -> `PageCursor`; load more appends and dedups by `id`; filter/search change resets to page 1; late reply after sign-out dropped; logout clears list/cursor/filters; unauthenticated 0 requests | contract | `--tests "com.example.stismartlib.TransactionsContractTest"` | Wave 0 |
| PAY-04 | Row labels (title, method `GCash`/`QRPh`, fee note, status chip incl. `Payment received`), receipt target per kind (incl. Printing record fix, record/pdf for succeeded provider payment, none otherwise) | unit | `--tests "com.example.stismartlib.TransactionRowRulesTest"` | Wave 0 |
| PAY-04 | `loadPaymentRecordPdf` routes: Printing -> `printing/receipts/{id}/pdf`; Other -> service-charges; Fine/LostBook -> `fines/receipts/{id}.pdf`; fallback `user/payments/{id}/record/pdf` | contract | `PaymentRepositoryContractTest` (extend) | exists (extend) |
| PAY-06 | Refund amount regex + bounds, reason length 10..500 (trimmed), control-char rejection, reason labels, `N / 10` note | unit | `--tests "com.example.stismartlib.RefundRulesTest"` | Wave 0 |
| PAY-06 | `refund-options` with/without `?amount=`; create body is exactly the 5 keys with `expectedTotalCentavos` as number; `requestKey` reused on retry; single-flight; `REFUND_QUOTE_CHANGED`/`REFUND_REQUEST_PENDING`/`MONEY_OUT_SETUP_REQUIRED` map to user-facing copy; withdraw body `{"version":N}` numeric; version conflict reloads | contract | `--tests "com.example.stismartlib.RefundRequestContractTest"` | Wave 0 |
| PAY-06 | DTO parse of a Transactions row with refund fields present AND with them absent (no refund UI); status labels (`formatPaymentStatus` with `refunds` states) | unit | `TransactionsContractTest` / `PaymentEligibilityAndDtoTest` (extend) | Wave 0 / exists |
| All | New repository state cleared on logout and session end | unit | `--tests "com.example.stismartlib.LogoutClearsStateTest"` (extend with populated transactions) | exists (extend) |
| All | Error mapping additions | unit | `--tests "com.example.stismartlib.UserFacingErrorsTest"` (extend) | exists (extend) |
| PAY-04/PRT-02 | `PaymentResultScreen` back target for Printing, "Back to Transactions", drawer highlight | unit (pure helper) | `PaymentResultContractTest` (extend) | exists (extend) |

Visual verification (not automatable in JVM): `Pixel_5` via `PreviewActivity`, light, dark, 1.3x font, per `.claude/skills/android-visual-verification/SKILL.md`. Needed fixtures (seed in `PreviewScaffold.kt`, add previews to `ScreenPreviews.kt`): print rows in each state (Unpaid+Ready with Pay, Partially Paid with Due, review Pending, review Awaiting confirmation with summary, Cash notice, pay-later available unaccepted, pay-later accepted, Paid with View payment, Cancelled); Confirm final price dialog; Transactions with filters, empty, no-match, rows (online succeeded, onsite, with refund request pending/approved, with Refund history, with refund reason note); both refund dialog steps and the saved state; withdraw confirm. Fixture print ids must be numeric strings.

### Sampling Rate
- **Per task commit:** the targeted `--tests` for the touched area, plus `LogoutClearsStateTest` whenever repository state changes.
- **Per wave merge:** `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain`.
- **Phase gate:** full suite green on debug and release, plus the Pixel_5 matrix with zero production writes, before `/gsd-verify-work`.

### Wave 0 Gaps
- [ ] `PrintingPaymentRulesTest.kt` - PRT-01/PRT-02 pure rules and the cash-copy gate
- [ ] `PrintingPaymentContractTest.kt` - PRT-01/PRT-02 DTO parsing, accept-price/acknowledge bodies, sync-before-load
- [ ] `TransactionsContractTest.kt` - PAY-04 route/query/paging/filters/logout/late reply, refund-fields-absent parse
- [ ] `TransactionRowRulesTest.kt` - PAY-04 labels and receipt routing per kind
- [ ] `RefundRulesTest.kt` and `RefundRequestContractTest.kt` - PAY-06
- [ ] Extend: `PaymentRepositoryContractTest`, `LogoutClearsStateTest`, `UserFacingErrorsTest`, `PaymentResultContractTest`, `LibraryRepositoryFacadeTest`
- [ ] Preview fixtures in `ui/preview/PreviewScaffold.kt` + `ScreenPreviews.kt` (applyPreviewTransactions-style seed on `PaymentRepository`, richer `printHistory`)
- Framework install: none (JUnit already configured)

## Security Domain

`security_enforcement` is `true` in `.planning/config.json`.

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no (no new sign-in) | existing session handling |
| V3 Session Management | yes | every load via `auth.tracked`; new state cleared on logout/session end; `requireAuthenticated()` guard on new writes (Phase 15 pattern) |
| V4 Access Control | yes | Server enforces ownership (`ownedPayment`, `user_id` joins). Client uses only ids returned by the server for the signed-in account; never builds ids from user text (use `payment.paymentId`). |
| V5 Input Validation | yes | Pre-validate refund amount (regex + bounds in integer centavos), reason (trim, 10..500, no control chars), search (<=120). Server remains the authority. |
| V6 Cryptography | no | none added |
| V7 Error Handling | yes | `userFacingMessage` only; map `MONEY_OUT_SETUP_REQUIRED`, `REFUND_*`; never show raw server text. |
| V8 Data Protection | yes | Receipt/record PDFs shared via existing `sharePdf` (FileProvider, cache). No student names, ids or reasons in logs, docs or the vault; fixtures use fake data. |
| V13 API | yes | Strict request shapes; idempotency key on refund create; single-flight locks. |

### Known Threat Patterns

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Duplicate refund request from retry/double tap | Tampering / DoS | `requestKey` UUID created once per dialog and reused; single-flight lock; server dedup returns the saved request. |
| Amount tampering between review and submit | Tampering | `expectedTotalCentavos` from the "Review request" quote; server rejects `REFUND_QUOTE_CHANGED`. |
| Previous account's transactions visible to next sign-in | Information disclosure | `auth.tracked` + `clear()` + `LogoutClearsStateTest`; late-reply latch test. |
| Production writes during development | Tampering | D-00b: writes only through `routedLibraryApi`/previews; probes unauthenticated GET only. |
| Opening arbitrary URL from a payment record | Spoofing | Reuse Phase 15 checkout URL allowlist; no new URL launches in this phase. |
| Rate-limit abuse by sync spam | DoS | sync on open/pull only (Pitfall 5). |
| Reason text injection into logs/UI | Tampering | Display as plain `Text`; no HTML/markdown rendering; strip control characters before send. |

## Project Constraints (from CLAUDE.md)

From `./CLAUDE.md` and `./.claude/CLAUDE.md` (actionable directives):
- Codebase navigation: run `graphify query "<question>"` before the first grep/source read for a codebase question; read raw files only for located lines; run `graphify update .` after code changes; put this rule in any subagent prompt.
- No ViewModels; `LibraryRepository` facade over feature repositories; shared state as `mutableStateOf` on repositories; screens read via `rememberLibraryRepository()`.
- Errors: `ApiClient.unwrap`; `ApiException` for local failures; `userFacingMessage(error, fallback)`; never raw `ApiException.message`; rethrow `CancellationException`; no new `!!`.
- Reuse `Elms*`/`Portal*` components; no raw `Color(0xFF...)` in screens; `MaterialTheme.colorScheme` tokens; Lucide icons preferred; add `@Preview` entries to `ui/preview/ScreenPreviews.kt`.
- Packages: UI packages are `com.example.stismartlib.ui.*` regardless of folder; non-UI (`data`, `network`, `session`, `navigation`) sit under the root.
- Versions only in `gradle/libs.versions.toml`; no new dependency needed here.
- Tests: each change keeps existing tests green; new logic gets a test in the same change. Run `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain`.
- Git hygiene: never stage Ethan's dirty files (`.gitignore`, `.idea/*`, `.planning/config.json`, `gradle.properties`, `gradle-wrapper.properties`, untracked `.cursor/`, `docs/qa/`, `ponytail/`, `.planning/state.json`); stage by explicit path. Conventional commits.
- Production safety: API is production only, no staging; never submit prints, payments or refunds against it; device smoke tests use Ethan's dedicated test account, never type credentials.
- Security: no secrets, no student personal data in git, logs, docs or the vault.
- Work through a GSD workflow before editing files.

## Sources

### Primary (HIGH confidence)
- `JohnBazty/StiOrmocLibrary` `origin/main@34dac1a` via `git show` (read-only): `apps/api/src/modules/payments/{payments.routes,payments.controller,transactions.service,money-out.service,money-out.rules,refund-request.rules,payments.preview,payments.service}.ts`, `apps/api/src/modules/printing/{printing.routes,printing.controller,printing.repository,printing-deferred.service,printing-phase-one.service,printing-phase-one.rules,printing-payment-view,payment-assurance.routes,payment-assurance.service}.ts`, `apps/api/src/modules/payments/preview-balances.ts`, `apps/api/src/app.js`, `apps/api/src/modules/notifications/library-schedule-guard.ts`; web: `apps/web/src/features/printing/{StudentPrintingPage,PayLaterNotice,PrintAnalysisSummary,PrintRequestForm,printing-api}.tsx/.ts`, `apps/web/src/features/payments/{UserPaymentsPage,RefundRequestDialog,RefundReview,refund-requests-api,payments-api,money-out-api,PaymentResultPage,PaymentAction,payment-navigation,payment-updates}`, `apps/web/src/features/fines/StudentFinesPage.tsx`.
- Live production (read-only, 2026-12-10): `GET /api/health`; `GET /` index; static chunks `index-Csa880-o.js`, `payments-api-Dex5_Rk8.js`, `printing-api-DC9PfHdj.js`, `UserPaymentsPage-DdIzlK27.js`, `RefundRequestDialog-B06Tk7GO.js`, `refund-requests-api-C5Z_62vE.js`, `StudentPrintingPage-BJu2aCPy.js`; unauthenticated GETs returning `401 JWT_REQUIRED` (inconclusive for mounting, see Server Contract).
- This repo, read this session: `16-CONTEXT.md`, Phase 15 `15-01..05-SUMMARY.md`, `15-VALIDATION.md`, `PrintingRepository.kt`, `PaymentRepository.kt`, `PaymentRules.kt`, `PaymentDtos.kt`, `PaymentModels.kt`, `LibraryApi.kt` (payment/printing sections), `PrintingHistoryScreen.kt`, `PrintingServiceScreen.kt` (copy and card), `FinesScreen.kt` (reload/options pattern), `DashboardRoute.kt`, `DashboardDrawerItems.kt`, `DashboardScreen.kt` (nav), `LogoutClearsStateTest.kt`, `TestDoubles.kt`, `UserFacingErrors.kt`, `Paging.kt`, `LoadMoreFooter.kt`, `RepositoryHelpers.kt`, `AuthSessionRepository.tracked`, `.claude/skills/sti-design-system/SKILL.md`.

### Secondary / Tertiary
- None. No external library documentation was needed (no new libraries). The research-plan/Context7 seam was not used for the same reason.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH, no change.
- Server contracts and eligibility rules: HIGH, read from source and matched to the live bundle.
- Production runtime mode for refunds (A2): LOW until Ethan's authenticated read.
- Architecture/pitfalls: HIGH, derived from existing code and server validation.
- Web copy: HIGH, quoted from source; curly apostrophe noted.

**Research date:** 2026-12-10
**Valid until:** 2026-12-24 (server `main` moves; re-run `git show origin/main:...` for the six route files and `money-out.service.ts` if the clone's `origin/main` advances past `34dac1a`).
