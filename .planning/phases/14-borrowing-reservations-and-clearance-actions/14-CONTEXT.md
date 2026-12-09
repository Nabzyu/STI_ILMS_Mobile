# Phase 14: Borrowing, Reservations and Clearance Actions - Context

**Gathered:** 2026-12-10
**Status:** Ready for planning

<domain>
## Phase Boundary

Students and faculty can schedule borrowing pickups for books on open library days, see and cancel scheduled borrows and reservations with full web parity, report a borrowed book as lost through the web's student flow, and read their multi-window clearance schedule, laid out for a phone with the drawer and bottom bar unchanged. Requirements: BRW-01, BRW-02, BRW-03, CLR-01, CLR-02.

Facts found during scouting (2026-12-10, reading `StiOrmocLibrary` `main` and the Android repo):
- **Scheduled borrowing (`BRW-01`, `BRW-02`):** On the web, `ScheduleBorrowingForm` is per-book on Book Detail (`BookOverview.tsx`) with a calendar icon shortcut on Book Catalog cards (`BookCatalog.tsx`) — not in `BookCart.tsx` — and picks an open library date only (next 7 open days via `GET /api/v1/borrowing-schedules/dates`, no time slots, max 2 pending schedules). Pending/unfulfilled/cancelled schedules appear in `BorrowingSchedules` at the top of `StudentReservations`; prepared schedules appear in the regular requests list with `scheduledPickupDate`.
- **Report a lost book (`CLR-01`):** On the web, `ConfirmLossDialog.tsx` is librarian/staff-only (`AdminClearancePage.tsx`). Students report a lost book from **Borrowing History** (`BorrowingHistory.tsx`) using `ReportLostDialog.tsx` (`POST /api/v1/clearance/lost-books/{transactionId}/report`), which sets the report to `Pending` for staff review; `StudentClearancePage.tsx` provides a `"View active loans"` link to Borrowing History and displays confirmed unpaid charges. `BorrowingHistoryScreen.kt` already has a basic `reportLostBook` dialog (so `CONCERNS.md` row 21 was outdated), but it dismisses before the API call and uses older copy.
- **Reservations (`BRW-03`):** `ReserveBookScreen.kt` already displays queue position (`#N`) and cancels reservations, but lacks the top `Scheduled borrowing` section, Active/History filter, `Scheduled pickup` / `Expires on` metadata, cover thumbnail, `"View location"` button, and surfaced error handling on cancel failure.
- **Clearance calendar (`CLR-02`):** `ClearanceScreen.kt` currently shows only a single deadline banner above the hero and `ClearanceScheduleDto` only decodes `deadlineAt`; web's `ClearanceCalendar.tsx` renders a dedicated `"Your clearance schedule"` card below the hero listing every `Opens`/`Closes` window with `Upcoming`/`Open`/`Closed` badges and group metadata.

Online payments (`Pay` on fines/printing, Phase 15–16) and the interactive floor-plan image map (Phase 17) stay out of scope. Before building any item, read-only checks must confirm production mounts the required routes (`borrowing-schedule-api.ts`, `reservation-api.ts`, `clearance-api.ts`); any unmounted route is reported and its item is not built until live.

</domain>

<decisions>
## Implementation Decisions

### Carried forward
- **D-00:** Copy the web's text word for word (Phase 12 D-12 / Phase 13 D-00): headings, labels, buttons, helper text, dialog copy, and empty/loading/error copy. Change only browser-only words and drop staff-portal links. Keep the drawer and bottom bar; no raw hex in screens (`MaterialTheme.colorScheme` / `Color.kt`); no raw server error text (`userFacingMessage`).
- **D-00a:** Every accepted write reloads related lists via `reloadAfterWrite` so a failed reload never reports an accepted write as failed (Phase 2 / Phase 11), and background/reload writes stay guarded by `auth.tracked` so late replies never write another account's data (Core Value).
- **D-00b:** Verification safety (Phase 14 success criterion 5): scheduled borrows, schedule cancels, reservation cancels, and lost-book reports are verified against the fake API only. Never send any of these mutations to production during verification.

### Scheduled borrowing (BRW-01, BRW-02)
- **D-01:** Match the web's exact entry points: per-book scheduling from `BookDetailScreen` (matching `BookOverview.tsx`) and a calendar icon button on `BookCatalogScreen` cards (matching `BookCatalog.tsx`, opening `BookDetailScreen` with the schedule form expanded at top). `BookCartScreen` stays for immediate desk borrowing only. Reword `BRW-01` and Phase 14 success criterion 2 in `REQUIREMENTS.md` / `ROADMAP.md` to reflect per-book open-date scheduling from Book Detail/Catalog (no time slots, not from Cart).
- **D-02:** Present `ScheduleBorrowingForm` as an inline `ElmsSectionCard` section inside `BookDetailScreen` with selectable date chips for the server-provided open pickup dates (`GET /api/v1/borrowing-schedules/dates`, up to 7 open days through semester end), so only valid server-allowed dates can be picked.
- **D-03:** Match the web's two-step confirmation and retry safety: tapping `"Review schedule"` opens a confirm dialog (`"Confirm scheduled pickup?"`, `"Schedule {title} for {date}. Availability is not guaranteed."`, `"Save schedule"` / `"Cancel"`). Generate a `clientRequestId` UUID once per `(titleId, date)` and reuse it on every retry so a retry never creates a duplicate schedule (mirroring Phase 11's `requestKey` pattern). On success, show an `ElmsBanner(Success)` (`"Schedule saved for {date}. No copy is held yet."`) with a `"View requests & reservations"` button.
- **D-04:** Enforce all web client-side guards: disable the Schedule trigger with an inline reason when the library is closed (`"Library is currently closed"`) or the patron has unpaid fines (`"Settle unpaid fines before scheduling"`), and inside the form check `GET /api/v1/borrowing-schedules` to show the web's warning banners for a duplicate pending schedule on the same title or reaching the 2-pending schedule limit (`MAX_PENDING_SCHEDULES = 2`). Load dates and pending schedules on open/retry — no 30-second background polling while the form is open.

### Report a lost book (CLR-01)
- **D-05:** Match the web's exact placement: students report a borrowed/overdue book as lost from `BorrowingHistoryScreen` (when `status` is `Borrowed` or `Overdue` and no `lostReportStatus` exists) via `POST /api/v1/clearance/lost-books/{transactionId}/report`. `ClearanceScreen` adds web's `"View active loans"` link beside `"Unreturned books"` (navigating to `BorrowingHistory`) and `"View fines"` beside `"Outstanding charges"` (navigating to `Fines`). Reword `CLR-01` and Phase 14 success criterion 4 in `REQUIREMENTS.md` / `ROADMAP.md` to reference student `ReportLostDialog` from Borrowing History instead of staff-only `ConfirmLossDialog`.
- **D-06:** Upgrade `BorrowingHistoryScreen`'s existing lost-book dialog to match web's `ReportLostDialog.tsx`: keep the dialog open and non-dismissible while submitting (`"Submitting…"`), show an inline `ElmsBanner(Error)` on failure so the student can retry without losing context, and use the exact web copy (button `"Report as lost"`, title `"Report this book as lost?"`, warning `"Report {title} as lost? Library staff will review the report before confirming any replacement charge."`, buttons `"Keep book record"` / `"Submit lost report"`).
- **D-07:** On a successful lost-book report, optimistically set the loan row's `lostReportStatus` to `"Pending"`, show the web success banner (`"{title} was reported lost. Library staff have been notified."`), close the dialog, and refresh borrowing history, clearance, and My Books via `reloadAfterWrite` so switching to Clearance immediately reflects the update without risking false error reporting on reload failure.
- **D-08:** On `ClearanceScreen`, filter `"Outstanding charges"` to match `StudentClearancePage.tsx`: list only unpaid fines and confirmed unpaid lost-book charges whose resolution is `Quoted` or `Book Price` (`"Lost-book replacement · {title}"` + `"Confirmed {verifiedAt}"`), with the `"Total outstanding"` footer bar and the `"Lost book awaiting quotation"` card when applicable.

### Requests & reservations parity (BRW-03)
- **D-09:** Organize `ReserveBookScreen` to match `StudentReservations.tsx` + `BorrowingSchedules.tsx`: stack the `"Scheduled borrowing"` section (pending, unfulfilled, and cancelled schedules — hidden when empty and no error; prepared schedules move into the requests list below) above the requests list, and filter requests between `"Active requests"` (`pending`, `approved`, `ready_for_pickup`, default) and `"Request history"` (`claimed`, `cancelled`, `expired`) using `ElmsPillTab`.
- **D-10:** Keep both `"Cancel schedule"` and `"Cancel request"` confirmation dialogs open and non-dismissible while the cancel API call is in flight (`"Cancelling…"`), display sanitized failures via `userFacingMessage` (fixing `ReserveBookScreen`'s current silent `runCatching` swallow), reload via `reloadAfterWrite`, and match the web's exact dialog copy (`"Cancel this schedule?"` / `"Keep schedule"` / `"Cancel schedule"` and `"Cancel this book request?"` / `"Cancelling frees your borrowing slot and releases your place in the queue."` / `"Keep request"` / `"Cancel request"`).
- **D-11:** Adopt full web card parity on `ReserveBookScreen`: book cover thumbnail (`BookCoverPlaceholder`), `"Requests & reservations"` header copy, `"Queue position #N"` (for non-`CartHandover` pending reservations), `"Scheduled pickup: {date}"` when `scheduledPickupDate` is present, `"Pickup deadline: {date} (Philippine time)"` or `"Pickup timer not started."`, `"Expires on {date}"` when `waitingExpiresAt` is present, `"Assigned copy: {barcode}"`, collapsible `"Request history"` timeline, and a `"View location"` button wired to the existing `BookLocation/{titleId}` route (shows text location now and gains map highlight automatically in Phase 17).
- **D-12:** Load scheduled borrows (`GET /api/v1/borrowing-schedules`) and book requests (`GET /api/v1/reservations`) in parallel on open and pull-to-refresh with independent error fields (`borrowingSchedulesError` / `reservationsError`, following Phase 2), so a schedule endpoint failure or empty list never blocks or hides the Requests & reservations list. Show `ScheduleBorrowingForm`'s exact messages when `available` is `false` (`"Scheduled borrowing is not available yet."`) or `dates` is empty (`"No open pickup dates are available this semester."`).

### Clearance schedule & verification (CLR-02)
- **D-13:** Replace `ClearanceScreen`'s top deadline banner with a `"Your clearance schedule"` `ElmsSectionCard` placed directly below the clearance status hero (matching `ClearanceCalendar.tsx`). Extend `ClearanceScheduleDto` and domain models to decode `group` and `windows` (`id`, `startsAt`, `endsAt`), rendering each window's `Opens:` and `Closes:` timestamps in Philippine time with an `Upcoming`, `Open`, or `Closed` `StatusBadge`.
- **D-14:** Match `ClearanceCalendar.tsx`'s fallback states and copy verbatim: `"{group ?? 'All groups'} · Philippine time"` header, `"Clearance deadline: {date} (Philippine time)"` or `"No clearance schedule has been set for your group."` when `windows` is empty, and `"Your current library requirements are listed below."` when `schedule` is `null` (keeping initial loading clean with `ElmsLoadingBlock` until clearance loads).
- **D-15:** Align the rest of `ClearanceScreen` to `StudentClearancePage.tsx` while touching it: brand-blue status hero using `MaterialTheme.colorScheme.primary` with web's exact badge/headline and `"Checked {checkedAt}"` timestamp, dedicated authorized-override card (`appliedBy` + `appliedAt`), loan accession number and `"{overdueHours} hours"` overdue on unreturned book rows, and verified summary stat formatting (researcher to verify whether `summary.unpaidOverdueFines` from production is a peso amount or count, as web formats it as PHP currency).
- **D-16:** Planned without a separate `UI-SPEC` (same as Phase 13): `14-RESEARCH.md` plus the web source files serve as the design contract. Verify all mutations and edge cases via JVM fake-API unit tests (keeping `LogoutClearsStateTest` and all existing tests green) and check the updated screens on the emulator in light and dark theme using seeded previews / fake API.

### Claude's Discretion
- Exact Compose layout of the date-chip selector (FlowRow vs horizontal LazyRow) and collapsible Request history row, using existing `Elms*`, `Portal*`, and `AppDialog` components.
- Where borrowing schedule state lives in the feature repository split (`DashboardListsRepository` vs `CatalogRepository`, exposed through the `LibraryRepository` facade and cleared on logout/session end).
- Plan split, wave structure, and tracer slice ordering.
- Researcher should check whether any other web screen (e.g., `UserDashboardPage.tsx`, `MyBooksPage.tsx`) renders `scheduledPickupDate` or `borrowingScheduleApi` so `BRW-02` covers every place the web displays a scheduled date.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Web source (JohnBazty/StiOrmocLibrary `main`, read-only, via local clone `C:\Users\Ethan\Documents\github\StiOrmocLibrary` or `gh api repos/JohnBazty/StiOrmocLibrary/contents/<path>`)
- `apps/web/src/features/reservations/ScheduleBorrowingForm.tsx` — per-book scheduling form, open-date rules, 2-pending limit, duplicate warning, confirm dialog, `clientRequestId` UUID reuse, exact copy (D-01 to D-04)
- `apps/web/src/features/reservations/BorrowingSchedules.tsx` — Scheduled borrowing section, status badges, Cancel schedule dialog, wording (D-09, D-10, D-12)
- `apps/web/src/features/reservations/borrowing-schedule-api.ts` — `GET /api/v1/borrowing-schedules/dates`, `GET /api/v1/borrowing-schedules`, `POST /api/v1/borrowing-schedules`, `PUT /api/v1/borrowing-schedules/{id}/cancel`, `pickupDateLabel`
- `apps/web/src/features/reservations/StudentReservations.tsx` & `reservation-api.ts` — Requests & reservations screen, Active/History filter, queue position, `scheduledPickupDate`, `waitingExpiresAt`, Cancel request dialog, wording (D-09 to D-12)
- `apps/web/src/features/catalog/BookOverview.tsx` & `BookCatalog.tsx` — where Schedule borrowing opens (`scheduleOnOpen`, calendar icon button, closed/fines disabled guards) (D-01, D-04)
- `apps/web/src/features/circulation/ReportLostDialog.tsx` & `BorrowingHistory.tsx` — student lost-book report dialog, button eligibility, optimistic `Pending` state, success/error wording (D-05 to D-07)
- `apps/web/src/features/clearance/StudentClearancePage.tsx`, `ClearanceCalendar.tsx`, `clearance-api.ts`, `types.ts` — clearance schedule windows, fallback copy, filtered unpaid lost-book charges, `"Total outstanding"`, `"View active loans"` / `"View fines"` links, hero & override card (D-05, D-08, D-13 to D-15)
- `apps/api/src/modules/` — server route definitions for borrowing schedules, reservations, and clearance/lost-books (to verify exact live request/response DTOs and read-only route mount checks)

### Project
- `.planning/REQUIREMENTS.md` — `BRW-01`, `BRW-02`, `BRW-03`, `CLR-01`, `CLR-02` (reword `BRW-01` and `CLR-01` per D-01, D-05)
- `.planning/ROADMAP.md` — Phase 14 goal and success criteria (reword criteria 2 and 4 per D-01, D-05)
- `.planning/codebase/CONCERNS.md` — "Web parity gaps" rows 11, 12, 20, 21
- `.planning/phases/11-loan-renewals/` — `requestKey` idempotency and `reloadAfterWrite` patterns
- `.planning/phases/12-account-and-sign-in-parity/12-CONTEXT.md` — D-12 wording rule
- `.planning/phases/13-screen-content-and-live-status-parity/13-CONTEXT.md` — D-00 wording rule, D-08a web `main` tokens, D-09 light/dark emulator check
- `.claude/skills/sti-design-system/SKILL.md` — shared `Elms*` / `Portal*` / `AppDialog` components and theme tokens
- `.claude/skills/android-visual-verification/SKILL.md` — emulator light/dark verification workflow (D-16)

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `app/src/main/java/dashboard/catalog/BookDetailScreen.kt` & `BookCatalogScreen.kt` — hosts for the inline `ScheduleBorrowingForm` section and the catalog card calendar icon (D-01, D-02)
- `app/src/main/java/dashboard/reserve/ReserveBookScreen.kt` — existing reservations screen with queue position and cancel; expand with `BorrowingSchedules` section, `ElmsPillTab` Active/History filter, full card parity, and non-swallowed cancel errors (D-09 to D-12)
- `app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt` — already has `lostTarget` + `repository.reportLostBook(target.id)`; upgrade dialog to match `ReportLostDialog.tsx` with busy state, inline error, optimistic `Pending`, and `reloadAfterWrite` (D-05 to D-07)
- `app/src/main/java/dashboard/account/ClearanceScreen.kt`, `data/ClearanceSchedule.kt`, `network/dto/ClearanceDtos.kt` — extend schedule DTO/logic for `group` and `windows`, replace top banner with `ClearanceCalendar` card, filter lost-book charges, add navigation links, and align hero/override/loan details (D-08, D-13 to D-15)
- `app/src/main/java/components/PortalUi.kt` (`ElmsSectionCard`, `ElmsPillTab`, `ElmsBanner`, `ElmsEmptyState`, `ElmsLoadingBlock`, `StatusBadge`, `PortalButton`), `components/AppDialog.kt`, `dashboard/components/BookCoverPlaceholder`
- `app/src/main/java/data/RepositoryHelpers.kt` (`reloadAfterWrite`), `ui/feedback/UserFacingErrors.kt` (`userFacingMessage`), `ui/preview/PreviewScaffold.kt` & `ScreenPreviews.kt`

### Established Patterns
- Feature repositories (`CatalogRepository`, `DashboardListsRepository`) behind the `LibraryRepository` facade; no ViewModels.
- Every new in-memory list or error state on repositories MUST be cleared in logout/session-end and remains guarded by `LogoutClearsStateTest`.
- Per-list `*Error` fields and parallel `coroutineScope` fan-out (Phase 2); rethrow `CancellationException` in all `runCatching` / `try-catch` blocks; `auth.tracked` account guard on loads.
- Idempotency key generated once per action target and reused across retries (Phase 11 `RenewLoanDialog` `requestKey` → Phase 14 `ScheduleBorrowingForm` `clientRequestId`).

### Integration Points
- `network/LibraryApi.kt` & `network/dto/` — new borrowing-schedule endpoints/DTOs, verify `reservations` DTO includes `scheduledPickupDate` / `waitingExpiresAt` / `coverImagePath` / `titleId`, verify `clearance/me` DTO includes `schedule.group`, `schedule.windows`, `lostBooks[].verifiedAt`, and `summary.unpaidOverdueFines` type, verify `reportLostBook` endpoint matches `POST clearance/lost-books/{transactionId}/report`.
- `dashboard/DashboardScreen.kt` & `dashboard/DashboardRoute.kt` — pass optional `scheduleOnOpen` flag when navigating from `BookCatalogScreen`'s calendar icon to `BookDetail`, pass navigation callbacks from `ClearanceScreen` (`"View active loans"` → `BorrowingHistory`, `"View fines"` → `Fines`), and wire `"View location"` on `ReserveBookScreen` to `BookLocation/{titleId}`.

</code_context>

<specifics>
## Specific Ideas

- **Read-only route probe first (success criterion 1):** Before implementing any feature slice, verify with read-only checks that production (`https://sti-ormoc-smart-library.vercel.app/api/v1`) mounts the schedule-borrowing, reservation, and lost-book routes; report and skip any route not yet live.
- **Zero production mutations (success criterion 5):** All schedule creation, schedule/reservation cancellation, and lost-book report verification runs strictly against the fake API in tests and seeded previews on the emulator.
- **No `ConfirmLossDialog` in the student app:** `ConfirmLossDialog.tsx` is librarian-only (choosing Pay vs Replace and entering book price); student/faculty users only submit a report via `ReportLostDialog` and see staff-confirmed results on Clearance.

</specifics>

<deferred>
## Deferred Ideas

- Online `Pay` action on unpaid fines/lost-book charges on Clearance/Fines — Phase 15.
- Interactive library floor-plan image with highlighted shelf for `"View location"` — Phase 17 (Phase 14 wires the button to the existing `BookLocation/{titleId}` text-location screen so Phase 17 upgrades it automatically).

</deferred>

---

*Phase: 14-borrowing-reservations-and-clearance-actions*
*Context gathered: 2026-12-10*
