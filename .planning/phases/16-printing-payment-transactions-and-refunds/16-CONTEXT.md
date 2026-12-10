# Phase 16: Printing Payment, Transactions and Refunds - Context

**Gathered:** 2026-12-10
**Status:** Ready for planning

<domain>
## Phase Boundary

Students and faculty pay for print requests online through the Phase 15 Pay flow, confirm a staff-checked final price and a staff-approved pay-later agreement as on the web, see every payment (online and onsite) on a Transactions screen, and request, follow and withdraw refunds. Built and verified against the fake API and seeded previews only, with no print submit, payment or refund request against production. Requirements: PRT-01, PRT-02, PAY-04, PAY-06.

Facts found while scouting (2026-12-10, reading `JohnBazty/StiOrmocLibrary` `origin/main` at `34dac1a` and the Android repo):
- **Roadmap wording corrections.** `PrintPriceReview.tsx` is a **staff** dialog ("Review pages and price", `reviewPrice`). The student-side step is the "Review final price" / "Confirm final price" dialog in `StudentPrintingPage.tsx` (`POST printing/requests/:id/accept-price`). `RefundRequestsNotice.tsx` renders **only for librarians** (`role === 'Librarian'`, `admin/payments/refund-requests-summary`). Students see refund status inline on each Transactions row (`RefundRequestHistory`, `RefundTimeline`). On the web, "pay later" is **not** a student choice. Staff approve a deferral and the student confirms it in `PayLaterNotice.tsx`. PRT-01 and PAY-06 are delivered by the student-side equivalents below. The planner may correct the REQUIREMENTS/ROADMAP wording in the same change.
- **Web document prints are Online.** `PrintRequestForm.tsx` defaults `paymentMethod` to `'Online'`. The "How will you pay?" Cash/Online radios appear only for Photocopy, which the app does not offer (`PrintingRepository` sends `service_kind = "Print"`).
- **Server routes (user side).** `payments.routes.ts`: `GET user/payments/transactions`, `GET user/payments/:id/refund-options[?amount=]`, `POST user/payments/:id/refund-requests`, `POST user/payments/refund-requests/:id/withdraw`. `printing.routes.ts`: `POST printing/requests/:id/accept-price`, `POST printing/requests/:id/pay-later/acknowledge`, `GET printing/requests` (mine). `payment-assurance.routes.ts` exposes `GET /:id/record/pdf` (mount path to be confirmed by research).
- **Android today.** `PrintingServiceScreen.kt` still says "pay cash at the library counter" (lines ~179, ~349). `PrintRequestDto` has no `balance`, `preferred_payment_method`, `pricing_review_state`, `pricing_snapshot`, `page_findings`, `deferred_*`, `pay_later_accepted`, `agreed_payment_date` or `localPaymentId` fields. `LibraryApi.kt` has no transactions, refund, accept-price or pay-later routes yet. Phase 15 added `dashboard/payments/PaymentAction.kt`, `PaymentReviewDialog.kt`, `PaymentResultScreen.kt` and `data/PaymentRepository.kt`.

Before any app code is written, read-only checks must confirm that production mounts the transactions, refund-options, refund-requests, withdraw, accept-price and pay-later/acknowledge routes (success criterion 5). A missing route stops that slice and is reported. Server contracts are not changed.

</domain>

<decisions>
## Implementation Decisions

### Carried forward
- **D-00:** Copy the web's text word for word (Phase 12 D-12 / 13 D-00 / 14 D-00 / 15 D-00): headings, labels, buttons, helper text, dialog copy, status labels and errors. Change only browser-only words and drop staff-portal links. Keep the drawer and bottom bar. No raw hex in screens. No raw server error text (`userFacingMessage`).
- **D-00a:** Every accepted write reloads related lists via `reloadAfterWrite`. Every background load is guarded by `auth.tracked`. Every new repository state field clears on logout or session end and passes `LogoutClearsStateTest` (Core Value).
- **D-00b:** Test-mode safety rule (PAY-07, success criterion 5): print submits, payments, price accepts, pay-later acknowledgements and refund requests and withdrawals run only against the fake API (`routedLibraryApi`) and seeded `PreviewActivity` fixtures. Production checks are read-only route probes. Any real test on production is Ethan's own call on a device.
- **D-00c:** Reuse Phase 15 as built: `PaymentRepository`, `PaymentKind.Printing`, `PaymentAction` (Pay, `PaymentStatusPanel`, `requestKey` reuse, single-flight lock), `PaymentReviewDialog`, `PaymentResultScreen` (`PaymentResult/{paymentId}`), Custom Tab launch and URL allowlist, `ON_RESUME` verification, and `POST user/payments/sync` on load.

### Printing payment choice (PRT-01)
- **D-01:** Mirror the web. Document print requests submit as online payment, with no Cash/Online choice on the print form. Remove all "cash at the library counter" copy from `PrintingServiceScreen.kt` and use the web's printing wording instead. Paying cash at the counter remains possible through the existing fines "How to pay" wording. No app-only payment picker.
- **D-02:** Pay later matches the web exactly. `PayLaterNotice` shows on a printing history row only when `deferred_approved_at` is set, `deferred_revoked_at` is not set, `payment_status != 'Paid'` and `job_status != 'Cancelled'`. It shows "Pay later is available" or "Pay-later agreement", the remaining balance, the deferral reason and the agreed payment date. While `job_status == 'Pending'` and the deferral isn't yet accepted, it offers the "I agree to pay the remaining balance." checkbox and "Confirm pay-later agreement" (`POST printing/requests/:id/pay-later/acknowledge`, single-flight). Once accepted it shows "You acknowledged this balance. It remains payable." The student cannot start pay later on their own.
- **D-03:** Include final-price confirmation. When `pricing_review_state == 'Pending'` the row shows "Waiting for staff page review". When it is `'Awaiting confirmation'` the row shows "Final price ready for your confirmation" with the `PrintAnalysisSummary` breakdown and "Review final price". That opens the "Confirm final price" dialog ("Accept this price to enable payment. You can cancel an unpaid request instead." / "Accept ₱X"), which calls `POST printing/requests/:id/accept-price`. On success the dialog closes, shows "Price accepted. Payment options are now available." and reloads.

### Printing history row (PRT-02)
- **D-04:** Match all of `StudentPrintingPage.tsx`'s row logic: payment and job status badges, "Total ₱X" with "Due ₱Y" when `Partially Paid`, and "View payment" when `localPaymentId != null` (opens `PaymentResult/{id}`). Pay (`PaymentAction kind = Printing, targetId = request_id`) shows only when the pricing review is not set or is `'Ready'`, `payment_status` is `Unpaid` or `Partially Paid`, and `job_status != 'Cancelled'`. When `preferred_payment_method == 'Cash'` the row shows "Selected payment: Pay cash at library counter. Present this request to library staff to settle in cash." instead of Pay. Keep the existing Cancel for `Pending` + `Unpaid`. Add the footer "Your online and onsite payment records are in Transactions." linking to Transactions. Run `paymentsApi.sync` before loading `printing/requests`, as the web does. A completed print payment already reloads printing history (Phase 15 D-14).

### Transactions screen (PAY-04)
- **D-05:** Add `DashboardRoute.Transactions` as a drawer item next to Fines and Printing, with the web header "Transactions" / "All your library payment activity, in one place." and a refresh action. Add the links Phase 15 deferred: the Fines "How to pay" text, the Printing history footer, and "Back to Transactions" on `PaymentResultScreen` (Phase 15 D-12). Bottom bar unchanged.
- **D-06:** Paginate with the app's Load more pattern (`LoadMoreFooter`, `PageCursor`/`fetchPages`), server page size 12. Pull to refresh resets to page 1 and runs a best-effort `sync` first, as the web does. Show the "{N} matching transaction(s)" count.
- **D-07:** Include the web toolbar: "All transactions" / "Online" / "Onsite" filter chips (channel) and the "Search reference or service" field (250 ms debounce, 120 characters max). Changing a filter or search resets paging. Empty states copy the web: "No transactions yet." / "No matching transactions.", "Confirmed onsite payments and online checkout attempts appear here.", plus "Clear filters" or "Open printing service". Include the "Need to pay a bill?" links to Printing service and Fines.
- **D-08:** Each row matches the web: Printing or receipt icon, description (or the web's local-preview titles), reference, date · method ("GCash"/"QRPh"), channel chip (Online/Onsite), status chip (`paymentStatus(payment)` or "Payment received" for `Issued`), amount, and fee note ("Includes ₱X transaction fee" / "No online transaction fee"). Actions: "View status" (opens `PaymentResult/{id}` when `payment != null`) and "Payment record" when a `receiptId` exists. Receipts are PDFs through `sharePdf`, never a recreated receipt image: printing receipt PDF for `Printing`, service-charge receipt PDF for `Other`, fines receipt PDF for `Fine`/`LostBook`. Rows with a `payment` but no kind receipt use the payment record PDF if research confirms the user route. Download errors show on that row only, with a single download at a time.

### Refunds (PAY-06)
- **D-09:** Match the web's two-step `RefundRequestDialog` as a full-screen dialog over Transactions. Step 1: load `GET user/payments/:id/refund-options`, show "Payment available to refund", or the server's `refundRequestReason` when not allowed. Offer "Full remaining payment" / "Part of the payment" (amount regex `^(0|[1-9]\d{0,7})(\.\d{1,2})?$`, greater than 0 and at most `refundableCentavos`, with the web's error copy). Show "Refund reason" with the web's four reason codes and labels, and "Explain your request" (10 to 500 characters, live "N / 10 minimum characters." note). "Review request" re-fetches options with `?amount=` and stops if it's no longer allowed. Step 2: "Review your request" shows the principal, fee and total, then "Edit request" / "Submit refund request" (`POST user/payments/:id/refund-requests` with `amount, reasonCode, reason, requestKey, expectedTotalCentavos`). Then "Request submitted" / "Pending librarian review" with the web's "No refund has been sent…" copy and "Done". The `requestKey` UUID is held in `rememberSaveable` for the dialog's life. A single-flight lock covers both steps. "Retry refund options" appears on load failure. The dialog cannot be dismissed while busy.
- **D-10:** "Request refund" appears only on Transactions rows where `payment.refundRequestAllowed` is true. When a succeeded payment has a `refundRequestReason`, show it under the row. There is no refund entry point on `PaymentResultScreen` or elsewhere.
- **D-11:** Refund status is shown inline on each Transactions row, as on the web. "Refund requests" (`RefundRequestHistory`) lists each request's status label (server `status`, for example "Pending librarian review" or "Partially refunded"), the requested total, the `RR-` reference, the Manila date-time, the "Librarian note: …" and "Approved refund: ₱X (including transaction fee)". A collapsible "Refund history" (`RefundTimeline`) appears when `payment.refunds` is non-empty. There is no student banner. `RefundRequestsNotice` is staff-only and out of scope (roadmap wording correction).
- **D-12:** Include withdraw. A `PendingReview` request shows "Withdraw request", which opens an `AppDialog` confirm ("Withdraw this request? Your payment will stay applied." / "Confirm withdrawal of request" / "Keep request"). It calls `POST user/payments/refund-requests/:id/withdraw` with `{version}` under a single-flight lock, then `reloadAfterWrite` on Transactions. A version conflict shows the user-facing error and reloads.

### Architecture & verification
- **D-13:** Transactions and refund calls live in the existing `PaymentRepository` (no new repository). Accept-price and pay-later acknowledge live in `PrintingRepository`. Transactions list state, cursor, filters and refund dialog state clear on logout or session end (`LogoutClearsStateTest`). New DTOs go in `network/dto/PaymentDtos.kt` (`TransactionDto`, `RefundRequestDto`, `RefundRequestOptionsDto`) and in the printing DTOs (extra `PrintRequestDto` fields, `pricing_snapshot`, `page_findings`), all nullable with defaults.
- **D-14:** No separate UI-SPEC (same as Phases 13 to 15). `16-RESEARCH.md` plus the web components are the design contract. Verify with JVM fake-API tests (`routedLibraryApi`): route shapes, row eligibility rules, refund amount/reason validation, `requestKey` reuse, single-flight, withdraw version, paging/filter reset and logout clearing. Visually verify the new and changed UI (print form copy, printing history rows in each payment and pricing state including PayLaterNotice, Confirm final price, Transactions with filters/empty/rows with refunds, both refund dialog steps, withdraw confirm) on `Pixel_5` via `PreviewActivity` in light, dark and 1.3x font scale.

### Claude's Discretion
- Compose layout of Transactions rows and their actions on compact phones, the refund dialog form controls (radio group, reason dropdown as `ExposedDropdownMenu` or radio list), and the "Refund history" disclosure, using existing `Elms*`/`Portal*`/`SectionCard`/`StatusBadge`/`AppDialog`.
- Whether Transactions also auto-refreshes on `LiveRefresh` (with the Phase 13 `enabled` guard) beyond pull to refresh and payment-success reloads.
- Plan split, wave order and tracer-slice boundaries.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Web & API source (JohnBazty/StiOrmocLibrary `origin/main`, read-only, via local clone `C:\Users\Ethan\Documents\github\StiOrmocLibrary` with `git show origin/main:<path>`)
- `apps/web/src/features/printing/StudentPrintingPage.tsx` — student row logic, Pay eligibility, cash notice, Due, View payment, pricing review states, Confirm final price dialog, Transactions footer (D-03, D-04)
- `apps/web/src/features/printing/PayLaterNotice.tsx` — pay-later visibility, copy and acknowledge (D-02)
- `apps/web/src/features/printing/PrintRequestForm.tsx` — Online default for document prints (D-01)
- `apps/web/src/features/printing/PrintAnalysisSummary.tsx` — final-price breakdown shown before accept (D-03)
- `apps/web/src/features/printing/printing-api.ts` — `PrintRequest` shape, `acceptPrice`, `acknowledgeDeferred` (D-02 to D-04, D-13)
- `apps/web/src/features/printing/PrintPriceReview.tsx` — staff-only; read only to confirm it is out of scope
- `apps/web/src/features/payments/UserPaymentsPage.tsx` — Transactions layout, filters, search, rows, receipts, refund entry (D-05 to D-08, D-10)
- `apps/web/src/features/payments/RefundRequestDialog.tsx` — refund dialog steps, validation, copy, `RefundRequestHistory` and withdraw (D-09, D-11, D-12)
- `apps/web/src/features/payments/RefundReview.tsx` — `RefundTimeline`, `MoneyOutDialog` (D-09, D-11)
- `apps/web/src/features/payments/refund-requests-api.ts` — refund DTO shapes and user routes (D-13)
- `apps/web/src/features/payments/RefundRequestsNotice.tsx` — librarian-only; confirms it is out of scope (D-11)
- `apps/web/src/features/payments/payments-api.ts` — `Transaction`, `Payment.refundRequestAllowed/refundRequestReason/refundRequests/refunds`, `transactions()` query params
- `apps/api/src/modules/payments/payments.routes.ts`, `payments.controller.ts`, `transactions.service.ts`, `refund-request.rules.ts` — transactions and refund contract, status labels, rate limits
- `apps/api/src/modules/printing/printing.routes.ts`, `printing.controller.ts`, `printing-deferred.service.ts`, `printing-payment-view.ts` — accept-price, pay-later acknowledge, `mine` row fields
- `apps/api/src/modules/printing/payment-assurance.routes.ts` — payment record PDF route and its mount path (D-08)

### Project
- `.planning/REQUIREMENTS.md` — PRT-01, PRT-02, PAY-04, PAY-06 (wording corrections per Phase Boundary)
- `.planning/ROADMAP.md` — Phase 16 goal and success criteria
- `.planning/phases/15-online-payments/15-CONTEXT.md` — Phase 15 decisions reused (D-00c) and deferrals picked up here
- `.planning/phases/15-online-payments/15-RESEARCH.md`, `15-PATTERNS.md` — payment DTOs, `PaymentRepository` patterns, fake-API test setup
- `.planning/phases/13-screen-content-and-live-status-parity/13-CONTEXT.md` — D-00 wording rule, palette tokens, `LiveRefresh` guard
- `.claude/skills/sti-design-system/SKILL.md` — shared components and theme tokens
- `.claude/skills/android-visual-verification/SKILL.md` — Pixel_5 light/dark/1.3x protocol (D-14)

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `app/src/main/java/dashboard/payments/PaymentAction.kt`, `PaymentReviewDialog.kt`, `PaymentResultScreen.kt` — Pay flow for `kind = Printing` on history rows, and the result screen target for "View payment" / "View status"
- `app/src/main/java/data/PaymentRepository.kt` — home for transactions and refund calls (D-13)
- `app/src/main/java/data/PrintingRepository.kt` — home for accept-price and pay-later acknowledge; currently sends `service_kind = "Print"`
- `app/src/main/java/dashboard/printing/PrintingServiceScreen.kt` (cash copy to replace) and `PrintingHistoryScreen.kt` (row rework)
- `app/src/main/java/components/LoadMoreFooter.kt` and `data/Paging.kt` (`PageCursor`, `fetchPages`) — Transactions paging, as in `BookCatalogScreen`/`BorrowingHistoryScreen`
- `app/src/main/java/ui/files/SharePdf.kt` and the existing receipt PDF routes in `LibraryApi.kt` (`printing/receipts/{id}/pdf`, `fines/receipts/{id}.pdf`, `user/service-charges/receipts/{id}/pdf`)
- `components/PortalUi.kt` (`ElmsBanner`, `ElmsPillTab`, `ElmsEmptyState`, `SectionCard`, `StatusBadge`, `PortalButton`, `PortalField`), `components/AppDialog.kt`, `ElmsPullRefresh`
- `ui/format` peso and Manila date-time formatters; `data/RepositoryHelpers.kt` (`reloadAfterWrite`); `data/LiveRefresh.kt`

### Established Patterns
- Feature repositories behind the `LibraryRepository` facade, no ViewModels; `ApiEnvelope` + `ApiClient.unwrap`; `CancellationException` rethrown
- `rememberSaveable` UUID `requestKey` plus single-flight lock for idempotent writes (Phases 11, 14, 15)
- Fake-API JVM tests via `ApiClient.apiOverride = routedLibraryApi(...)` + `FakeSessionStore`; `LogoutClearsStateTest` reflection over repository state

### Integration Points
- `network/LibraryApi.kt` — add `user/payments/transactions`, `user/payments/{id}/refund-options`, `user/payments/{id}/refund-requests`, `user/payments/refund-requests/{id}/withdraw`, `printing/requests/{id}/accept-price`, `printing/requests/{id}/pay-later/acknowledge`, and the payment record PDF if confirmed
- `network/dto/PaymentDtos.kt`, `network/dto/LibraryDtos.kt` (`PrintRequestDto`) / `PrintingDtos.kt`
- `dashboard/DashboardRoute.kt`, `dashboard/DashboardScreen.kt` (drawer item + NavHost), `dashboard/account/FinesScreen.kt` (Transactions link), `PaymentResultScreen.kt` ("Back to Transactions")
- `ui/preview/PreviewScaffold.kt`, `ScreenPreviews.kt` — seeded transactions, refund requests and printing rows in every state for visual checks

</code_context>

<specifics>
## Specific Ideas

- Read-only route probe first: confirm production mounts every new route listed under Integration Points before wiring it. Stop and report any missing one.
- The roadmap/requirements wording (`PrintPriceReview`, `RefundRequestsNotice`, "choose pay now or pay later") describes web components that are staff-only or not student choices. Phase 16 delivers the student-side equivalents, and the planner should update that wording when closing the phase.

</specifics>

<deferred>
## Deferred Ideas

- Printing proof-of-payment upload (`PaymentProofPanel`, "Send proof of payment", `POST user/payments/:id/proofs`, 3 MB receipt image, private image view). Payment status follows Xendit verification anyway. Backlog.
- Photocopy requests, including the web's Cash/Online "How will you pay?" choice. Not in the app today. Backlog if ever wanted.
- Android App Links back into the app from the web payment result page (carried from Phase 15).

</deferred>

---

*Phase: 16-printing-payment-transactions-and-refunds*
*Context gathered: 2026-12-10*
