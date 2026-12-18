# API Coverage — STI Ormoc Library API, loan renewal surface

> Full coverage by default. Opt-outs are explicit, reasoned decisions.
> Surface from `sti-ormoc-smart-library` `origin/main`: `apps/api/src/modules/circulation/circulation.routes.ts` lines 27-28 (user router at `/api/v1/borrowing`) and 51-52 (admin router at `/api/v1/admin`), the history item map in `circulation.service.ts`, and the reply shapes in `renewal.service.ts` (11-RESEARCH.md, Server Contract). The server is unchanged by this phase.

| capability | decision | reason |
|---|---|---|
| GET borrowing/{id}/renewals/preflight | INTEGRATE | |
| POST borrowing/{id}/renewals (requestKey) | INTEGRATE | |
| history renewalCount, maxRenewals, canRequestRenewal | INTEGRATE | |
| decision replay by requestKey | INTEGRATE | |
| renewal-approved notification row | INTEGRATE | read through the existing GET api/v1/notifications; reloaded after an approval so the unread badge is current |
| submit body staffNote | OPT-OUT | explicitly out of scope: the server rejects any non-empty note from Student/Faculty with 422 |
| GET admin/borrowing/{id}/renewals/preflight | OPT-OUT | explicitly out of scope: staff-only route and the app refuses staff accounts |
| POST admin/borrowing/{id}/renewals | OPT-OUT | explicitly out of scope: staff-only route and the app refuses staff accounts |
| history initialDueAt and lastRenewal* fields | OPT-OUT | not needed: the web history row shows only "Renewed N of M"; RNW-01..RNW-08 do not ask for initialDueAt, lastRenewalStatus, lastRenewalDecisionSummary, lastRenewalAt or lastRenewalDecisionSource |
| history remainingRenewals | OPT-OUT | not needed: the row label uses renewalCount and maxRenewals (RNW-02) |
| preflight remainingRenewals, policyVersionId, transactionId | OPT-OUT | not needed: the dialog shows current due, proposed due, renewals used and blockers only (RNW-03) |
| decision metadata fields | OPT-OUT | not needed: the app reads only status, decisionSummary, newDueAt and blockers (RNW-05, RNW-06); ids, codes, counts, policy and timestamps are ignored |
