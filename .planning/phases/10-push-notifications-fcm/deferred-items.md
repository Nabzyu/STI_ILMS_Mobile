# Phase 10 deferred items

## 10-01 (2026-11-25)

Server suite (`apps/api`, `npm test` on feat/phone-push): 4 failures in modules unrelated to phone push; none imports a file from this phase. Inferred pre-existing, not compared against origin/main.

- `src/modules/attendance/attendance-confirmation.service.test.ts` (PGlite: current transaction is aborted)
- `src/modules/printing/paper-pricing.pg.test.ts` (reading file_path of undefined)
- `src/modules/printing/printing-cash.integration.test.ts`
- `src/modules/printing/printing-deferred.integration.test.ts`

Also: `apps/web/src/features/dashboard/ScheduledJobsPanel.tsx` has no label for the `phone-push` job.
