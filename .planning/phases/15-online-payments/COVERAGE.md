# Phase 15 API Coverage Matrix

Phase 15 integrates only the project's own backend payment endpoints (which issue hosted Xendit/GCash checkout URLs opened externally in a Chrome Custom Tab) per `15-RESEARCH.md`:

| Capability | Decision | Reason |
| --- | --- | --- |
| `GET api/v1/user/payments/options` | INTEGRATE | Phase 15 (`PAY-01`) |
| `POST api/v1/user/payments/quote` | INTEGRATE | Phase 15 (`PAY-02`, `PAY-05`) |
| `POST api/v1/user/payments/checkout` | INTEGRATE | Phase 15 (`PAY-02`, `PAY-05`) |
| `POST api/v1/user/payments/sync` | INTEGRATE | Phase 15 (`PAY-03`, `PAY-05`) |
| `GET api/v1/user/payments/{paymentId}` | INTEGRATE | Phase 15 (`PAY-03`) |
| `POST api/v1/user/payments/{paymentId}/check` | INTEGRATE | Phase 15 (`PAY-03`) |
| `POST api/v1/user/payments/{paymentId}/resume` | INTEGRATE | Phase 15 (`PAY-02`, `PAY-05`) |
| `POST api/v1/user/payments/{paymentId}/cancel` | INTEGRATE | Phase 15 (`PAY-01`, `PAY-05`) |
| `GET api/v1/user/payments/{paymentId}/pdf` | INTEGRATE | Phase 15 (`PAY-03`) |
| `GET api/v1/user/service-charges/receipts/{receiptId}/pdf` | INTEGRATE | Phase 15 (`PAY-01`) |
| `POST api/v1/user/payments/demo-checkout` | OPT-OUT | Excluded (`D-01` / `PAY-02`: no in-app wallet simulation or PIN entry) |
| `GET api/v1/user/payments` (Transactions list), refunds, printing pay | OPT-OUT | Deferred to Phase 16 (`PAY-04`, `PAY-06`, `PRT-01`, `PRT-02`) |
