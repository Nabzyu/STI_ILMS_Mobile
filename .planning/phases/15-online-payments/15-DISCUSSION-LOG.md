# Phase 15: Online Payments - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-12-10
**Phase:** 15-online-payments
**Areas discussed:** Checkout launch & demoWalletEnabled behavior, Payment Review & partial-payment UX, Return from Custom Tab & Payment Result flow, Charge scope, auto-refresh & verification

---

## Checkout launch & demoWalletEnabled behavior

### Handling `demoWalletEnabled = true`
| Option | Description | Selected |
|--------|-------------|----------|
| Always use POST /user/payments/checkout + Custom Tab (never collect wallet/PIN in-app) | Honors PAY-02 strictly and works with Bearer auth without web cookies; researcher verifies whether production accepts /checkout when demoWalletEnabled is true | ✓ |
| Open web /payments/wallet?payment=<id> in a Custom Tab when demoWalletEnabled is true | Keeps wallet/PIN out of the app, though Chrome would require a web login session | |
| Treat demoWalletEnabled as onsite-only on mobile | Show "Pay at the library" when demoWalletEnabled is true | |

### Checkout URL allowlist
| Option | Description | Selected |
|--------|-------------|----------|
| Match web's exact providerCheckout() allowlist (dev.xen.to, checkout-staging.xendit.co) | Require https://, exact host match, no username/password/port/fragment; reject anything else with exact web error copy | ✓ |
| Allow both staging and production Xendit hosts | Ready for live Xendit later without an app update | |
| Require HTTPS on any host returned by the server | Trust whatever https:// checkoutUrl the backend sends | |

### Browser tab launch mechanism
| Option | Description | Selected |
|--------|-------------|----------|
| Add androidx.browser:browser (CustomTabsIntent) + ACTION_VIEW fallback (never WebView) | Launch themed Chrome Custom Tab with showTitle=true; fall back to default browser if no Custom Tabs provider exists, error banner on ActivityNotFoundException | ✓ |
| Use plain Intent.ACTION_VIEW external browser only | Avoids adding androidx.browser | |
| You decide | Standard AndroidX Custom Tabs with safe fallback | |

### `practiceCheckout` without `checkoutUrl`
| Option | Description | Selected |
|--------|-------------|----------|
| Match web's payment-navigation.ts branching | Validate allowlist + open Payment Result + launch Custom Tab when checkoutUrl present; open Payment Result directly for practiceCheckout without checkoutUrl; else error banner | ✓ |
| Always require a valid checkoutUrl | Treat missing checkoutUrl as error | |
| You decide | Match payment-navigation.ts | |

**User's choice:** Always use `POST /user/payments/checkout` + AndroidX Custom Tab (never WebView, never wallet/PIN inputs in-app), strict `providerCheckout()` staging allowlist, and exact `payment-navigation.ts` branching.

---

## Payment Review & partial-payment UX

### Review payment presentation
| Option | Description | Selected |
|--------|-------------|----------|
| Full-screen modal dialog / bottom sheet over FinesScreen | Matches web's PaymentReview modal, non-dismissible while submitting, scrolls cleanly on small screens and 1.3x font scale | ✓ |
| Dedicated stacked route (PaymentReview/{kind}/{targetId}) | Full screen with back bar instead of modal overlay | |
| You decide | Compose container avoiding keyboard/scroll cramping | |

### Partial-payment support
| Option | Description | Selected |
|--------|-------------|----------|
| Match web exactly: full + partial balance for Fine & Other, full-only for LostBook | Includes radio options, 2-decimal validation, 250ms debounced quote fetch, and "Balance after payment" row for Fines | ✓ |
| Pay full balance only for all charge types | Simpler UI without custom amount input | |

### When to load `GET /options`
| Option | Description | Selected |
|--------|-------------|----------|
| Match web: load GET /options per unpaid row (with bounded concurrency) to show inline active payment status & exact Pay eligibility | Prevents duplicate starts by surfacing active payments right on the row and gates Pay identically to PaymentAction.tsx | ✓ |
| Lazy-load GET /options only when the user taps Pay | Fewer requests on screen open | |
| You decide | Balance web PaymentAction parity with caching | |

### Duplicate-payment & retry protection
| Option | Description | Selected |
|--------|-------------|----------|
| Reuse rememberSaveable requestKey UUID per quoteId + in-flight busy lock + hide Pay while an active payment exists | Matches PaymentAction.tsx and Phase 11/14 idempotency; retrying sends the exact same requestKey | ✓ |
| Generate a fresh requestKey on each retry | Rely on server-side locking only | |
| You decide | Phase 11/14 rememberSaveable UUID + single-flight guard | |

**User's choice:** Full-screen modal dialog/sheet for PaymentReview (plus OnsitePaymentInfo fallback), exact web full/partial rules, bounded-concurrency per-row `GET /options` loading, and `rememberSaveable` UUID `requestKey` + single-flight busy lock.

---

## Return from Custom Tab & Payment Result flow

### Dedicated Payment Result screen
| Option | Description | Selected |
|--------|-------------|----------|
| Dedicated PaymentResultScreen route (matching PaymentResultPage.tsx) + inline PaymentStatusPanel on FinesScreen | Navigates to PaymentResult/{paymentId} before launching Custom Tab so return lands on verified result; reusable in Phase 16 | ✓ |
| Inline PaymentStatusPanel on FinesScreen only | Stays on FinesScreen when returning | |
| You decide | Reusable PaymentResultScreen | |

### Status checking on return
| Option | Description | Selected |
|--------|-------------|----------|
| Match web exactly: ON_RESUME check + up to 4 foreground 15s auto-checks | Checks server on open and ON_RESUME (POST /check with GET fallback), plus up to 4 foreground 15s checks while Active/Prepared/Creating | ✓ |
| ON_RESUME check + manual "Check status" button only | No 15s timer polling | |
| You decide | Match PaymentResultPage.tsx | |

### PaymentStatusPanel actions
| Option | Description | Selected |
|--------|-------------|----------|
| Include all 4 web status actions (Check status, Continue payment, Cancel online payment, Download payment record PDF via sharePdf) | Direct cancel with single-flight busy lock, plus PDF receipt sharing via existing sharePdf() | ✓ |
| Same 4 actions, with a confirm AppDialog before cancel | Extra confirmation dialog before cancelling | |
| Check status, Continue payment, and Cancel only | Defer Download payment record PDF to Phase 16 | |

### Pre-Phase-16 Transactions references
| Option | Description | Selected |
|--------|-------------|----------|
| Back navigates to library fines (defer "Back to Transactions" link to Phase 16) | Zero dead links in Phase 15; bottom button reads "Back to library fines" alongside "Refresh status" | ✓ |
| Also omit "Confirmed payments appear in Transactions" from FinesScreen banner | Adapts banner wording until Phase 16 | |
| You decide | Avoid broken links | |

**User's choice:** Dedicated `PaymentResultScreen` + inline `PaymentStatusPanel`, `ON_RESUME` + up to 4 foreground 15s auto-checks, all 4 status actions including PDF receipt sharing, and back-to-fines navigation until Phase 16 adds `Transactions`.

---

## Charge scope, auto-refresh & verification

### Eligible charge types in Phase 15
| Option | Description | Selected |
|--------|-------------|----------|
| Wire Pay on all three FinesScreen charge types (Fine, LostBook, Other service charges) + View payment + Other-charge receipts | Matches StudentFinesPage.tsx + ServiceChargesPanel.tsx completely; Printing stays in Phase 16 | ✓ |
| Wire Pay on Fine and LostBook rows only | Defer Other service charges Pay to Phase 16 | |
| You decide | Wire all FinesScreen eligible charges | |

### Auto-refresh & sync behavior
| Option | Description | Selected |
|--------|-------------|----------|
| Best-effort POST /user/payments/sync on Fines load + reloadAfterWrite(fines, serviceCharges, clearance, printing, cartState) when Succeeded | Matches PAY-05 and clears Phase 14's cartOutstandingBalance automatically without reporting reload failures as payment failures | ✓ |
| Reload fines and printing only on Succeeded | Skip clearance and cartState | |
| You decide | Keep every balance-dependent screen in sync | |

### Repository ownership
| Option | Description | Selected |
|--------|-------------|----------|
| Dedicated data/PaymentRepository.kt behind LibraryRepository facade | Cleanly isolates payment state/calls for Phase 15 & Phase 16, cleared on logout (LogoutClearsStateTest) | ✓ |
| Add payment methods into DashboardListsRepository.kt | Avoid new repository class | |
| You decide | Follow Phase 4 feature-repository architecture | |

### UI-SPEC & verification strategy
| Option | Description | Selected |
|--------|-------------|----------|
| Same as Phases 13–14: skip UI-SPEC, verify via fake-API JVM tests + Pixel_5 light/dark/1.3x PreviewActivity checks (zero production payment writes) | Read-only route probes first, fake-API unit tests, and emulator visual checks across all new/modified payment UI | ✓ |
| Run /gsd-ui-phase 15 first | Formal 15-UI-SPEC.md before planning | |
| Fake-API JVM unit tests + Compose previews only | Skip emulator visual checks | |

**User's choice:** All 3 `FinesScreen` charge types (`Fine`, `LostBook`, `Other`), best-effort `/sync` + 5-list `reloadAfterWrite` on `Succeeded`, dedicated `PaymentRepository`, skip `UI-SPEC`, and verify strictly with fake-API JVM tests + `Pixel_5` light/dark/1.3x `PreviewActivity` checks.

---

## Claude's Discretion

- Compose layout details for `PaymentReviewDialog`, collapsible disclosure sections, and `PaymentStatusPanel` button wrapping using existing `Elms*`/`Portal*`/`SectionCard` components.
- Concurrency cap for parallel per-row `GET /user/payments/options` loads on `FinesScreen`.
- Plan split, wave structure, and tracer slice ordering.

## Deferred Ideas

- Printing pay-now/pay-later and Pay on unpaid print requests — Phase 16 (`PRT-01`, `PRT-02`).
- `Transactions` screen (`UserPaymentsPage`) and Transactions navigation links — Phase 16 (`PAY-04`).
- Refund requests (`RefundRequestDialog`, `RefundRequestsNotice`) and printing `PaymentProofPanel` — Phase 16 (`PAY-06`).
- Android App Links (`assetlinks.json`) for automatic redirect interception into the app.
