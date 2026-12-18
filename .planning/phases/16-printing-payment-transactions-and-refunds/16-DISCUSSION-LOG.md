# Phase 16: Printing Payment, Transactions and Refunds - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-12-10
**Phase:** 16-printing-payment-transactions-and-refunds
**Areas discussed:** Pay now / pay later, Proof of payment upload, Transactions screen shape, Refund request flow

---

## Pay now / pay later

| Option | Description | Selected |
|--------|-------------|----------|
| Mirror web: Online | Document prints submit as online payment; Pay on history row; drop cash copy | ✓ |
| Add Cash/Online radios | App-only choice on document prints (web shows it only for Photocopy) | |

| Option | Description | Selected |
|--------|-------------|----------|
| Match web exactly | PayLaterNotice only when staff approved a deferral, with acknowledge | ✓ |
| Show notice, no acknowledge | Read-only deferral details | |

| Option | Description | Selected |
|--------|-------------|----------|
| Include final-price confirmation | Review final price + Accept ₱X (accept-price) | ✓ |
| Show status only | Accepting stays on the web | |

| Option | Description | Selected |
|--------|-------------|----------|
| Match all of the history row | Eligibility, cash notice, Due, View payment, Cancel, Transactions footer | ✓ |
| Pay button only | Pay and badge only | |

**Notes:** Scouting found that the roadmap's `PrintPriceReview` is a staff dialog and that pay later is staff-approved, not a student choice.

---

## Proof of payment upload

| Option | Description | Selected |
|--------|-------------|----------|
| Defer to backlog | Status follows Xendit anyway; keep phase to its four requirements | ✓ |
| Build it in Phase 16 | Full PaymentProofPanel parity with image upload | |
| Read-only proof status | Show proofs sent from the web, no upload | |

---

## Transactions screen shape

| Option | Description | Selected |
|--------|-------------|----------|
| Drawer item + links | Drawer entry plus Fines, Printing footer, Back to Transactions links | ✓ |
| Links only | No drawer item | |

| Option | Description | Selected |
|--------|-------------|----------|
| Load more | Reuse LoadMoreFooter / PageCursor, page size 12 | ✓ |
| Numbered pages like web | Previous / Page X of Y / Next | |

| Option | Description | Selected |
|--------|-------------|----------|
| Filters and search | All/Online/Onsite chips plus search | ✓ |
| Filters only | No search box | |

| Option | Description | Selected |
|--------|-------------|----------|
| Payment record PDF | Reuse receipt PDFs via sharePdf | ✓ |
| Recreate the receipt image | Draw the web's image on device | |

---

## Refund request flow

| Option | Description | Selected |
|--------|-------------|----------|
| Match web two-step | Options, amount, reason, review, submit; rememberSaveable requestKey | ✓ |
| Single step, no review | Submit straight from form | |

| Option | Description | Selected |
|--------|-------------|----------|
| Transactions rows only | Server `refundRequestAllowed` decides | ✓ |
| Also on PaymentResultScreen | App-only extra entry | |

| Option | Description | Selected |
|--------|-------------|----------|
| Inline on rows like web | RefundRequestHistory + Refund history; RefundRequestsNotice is staff-only | ✓ |
| Inline + student banner | App-only pending banner | |

| Option | Description | Selected |
|--------|-------------|----------|
| Include withdraw | Confirm dialog, version check, single-flight | ✓ |
| Leave out | Withdraw on the web | |

---

## Claude's Discretion

- Row and dialog layout on compact phones, form controls, and the Refund history disclosure
- Whether Transactions also uses LiveRefresh auto-refresh
- Plan split and wave order

## Deferred Ideas

- Printing proof-of-payment upload (PaymentProofPanel)
- Photocopy requests and their Cash/Online choice
- Android App Links back from the web payment result page (from Phase 15)
