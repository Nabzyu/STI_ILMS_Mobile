# Phase 14: Borrowing, Reservations and Clearance Actions - Research

**Researched:** 2026-12-09
**Domain:** Android (Jetpack Compose / Retrofit / Gson) web-parity feature work against the STI Ormoc Smart Library Express/PostgreSQL API (`JohnBazty/StiOrmocLibrary` `main`)
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
#### Carried forward
- **D-00:** Copy the web's text word for word (Phase 12 D-12 / Phase 13 D-00): headings, labels, buttons, helper text, dialog copy, and empty/loading/error copy. Change only browser-only words and drop staff-portal links. Keep the drawer and bottom bar; no raw hex in screens (`MaterialTheme.colorScheme` / `Color.kt`); no raw server error text (`userFacingMessage`).
- **D-00a:** Every accepted write reloads related lists via `reloadAfterWrite` so a failed reload never reports an accepted write as failed (Phase 2 / Phase 11), and background/reload writes stay guarded by `auth.tracked` so late replies never write another account's data (Core Value).
- **D-00b:** Verification safety (Phase 14 success criterion 5): scheduled borrows, schedule cancels, reservation cancels, and lost-book reports are verified against the fake API only. Never send any of these mutations to production during verification.

#### Scheduled borrowing (BRW-01, BRW-02)
- **D-01:** Match the web's exact entry points: per-book scheduling from `BookDetailScreen` (matching `BookOverview.tsx`) and a calendar icon button on `BookCatalogScreen` cards (matching `BookCatalog.tsx`, opening `BookDetailScreen` with the schedule form expanded at top). `BookCartScreen` stays for immediate desk borrowing only. Reword `BRW-01` and Phase 14 success criterion 2 in `REQUIREMENTS.md` / `ROADMAP.md` to reflect per-book open-date scheduling from Book Detail/Catalog (no time slots, not from Cart).
- **D-02:** Present `ScheduleBorrowingForm` as an inline `ElmsSectionCard` section inside `BookDetailScreen` with selectable date chips for the server-provided open pickup dates (`GET /api/v1/borrowing-schedules/dates`, up to 7 open days through semester end), so only valid server-allowed dates can be picked.
- **D-03:** Match the web's two-step confirmation and retry safety: tapping `"Review schedule"` opens a confirm dialog (`"Confirm scheduled pickup?"`, `"Schedule {title} for {date}. Availability is not guaranteed."`, `"Save schedule"` / `"Cancel"`). Generate a `clientRequestId` UUID once per `(titleId, date)` and reuse it on every retry so a retry never creates a duplicate schedule (mirroring Phase 11's `requestKey` pattern). On success, show an `ElmsBanner(Success)` (`"Schedule saved for {date}. No copy is held yet."`) with a `"View requests & reservations"` button.
- **D-04:** Enforce all web client-side guards: disable the Schedule trigger with an inline reason when the library is closed (`"Library is currently closed"`) or the patron has unpaid fines (`"Settle unpaid fines before scheduling"`), and inside the form check `GET /api/v1/borrowing-schedules` to show the web's warning banners for a duplicate pending schedule on the same title or reaching the 2-pending schedule limit (`MAX_PENDING_SCHEDULES = 2`). Load dates and pending schedules on open/retry — no 30-second background polling while the form is open.

#### Report a lost book (CLR-01)
- **D-05:** Match the web's exact placement: students report a borrowed/overdue book as lost from `BorrowingHistoryScreen` (when `status` is `Borrowed` or `Overdue` and no `lostReportStatus` exists) via `POST /api/v1/clearance/lost-books/{transactionId}/report`. `ClearanceScreen` adds web's `"View active loans"` link beside `"Unreturned books"` (navigating to `BorrowingHistory`) and `"View fines"` beside `"Outstanding charges"` (navigating to `Fines`). Reword `CLR-01` and Phase 14 success criterion 4 in `REQUIREMENTS.md` / `ROADMAP.md` to reference student `ReportLostDialog` from Borrowing History instead of staff-only `ConfirmLossDialog`.
- **D-06:** Upgrade `BorrowingHistoryScreen`'s existing lost-book dialog to match web's `ReportLostDialog.tsx`: keep the dialog open and non-dismissible while submitting (`"Submitting…"`), show an inline `ElmsBanner(Error)` on failure so the student can retry without losing context, and use the exact web copy (button `"Report as lost"`, title `"Report this book as lost?"`, warning `"Report {title} as lost? Library staff will review the report before confirming any replacement charge."`, buttons `"Keep book record"` / `"Submit lost report"`).
- **D-07:** On a successful lost-book report, optimistically set the loan row's `lostReportStatus` to `"Pending"`, show the web success banner (`"{title} was reported lost. Library staff have been notified."`), close the dialog, and refresh borrowing history, clearance, and My Books via `reloadAfterWrite` so switching to Clearance immediately reflects the update without risking false error reporting on reload failure.
- **D-08:** On `ClearanceScreen`, filter `"Outstanding charges"` to match `StudentClearancePage.tsx`: list only unpaid fines and confirmed unpaid lost-book charges whose resolution is `Quoted` or `Book Price` (`"Lost-book replacement · {title}"` + `"Confirmed {verifiedAt}"`), with the `"Total outstanding"` footer bar and the `"Lost book awaiting quotation"` card when applicable.

#### Requests & reservations parity (BRW-03)
- **D-09:** Organize `ReserveBookScreen` to match `StudentReservations.tsx` + `BorrowingSchedules.tsx`: stack the `"Scheduled borrowing"` section (pending, unfulfilled, and cancelled schedules — hidden when empty and no error; prepared schedules move into the requests list below) above the requests list, and filter requests between `"Active requests"` (`pending`, `approved`, `ready_for_pickup`, default) and `"Request history"` (`claimed`, `cancelled`, `expired`) using `ElmsPillTab`.
- **D-10:** Keep both `"Cancel schedule"` and `"Cancel request"` confirmation dialogs open and non-dismissible while the cancel API call is in flight (`"Cancelling…"`), display sanitized failures via `userFacingMessage` (fixing `ReserveBookScreen`'s current silent `runCatching` swallow), reload via `reloadAfterWrite`, and match the web's exact dialog copy (`"Cancel this schedule?"` / `"Keep schedule"` / `"Cancel schedule"` and `"Cancel this book request?"` / `"Cancelling frees your borrowing slot and releases your place in the queue."` / `"Keep request"` / `"Cancel request"`).
- **D-11:** Adopt full web card parity on `ReserveBookScreen`: book cover thumbnail (`BookCoverPlaceholder`), `"Requests & reservations"` header copy, `"Queue position #N"` (for non-`CartHandover` pending reservations), `"Scheduled pickup: {date}"` when `scheduledPickupDate` is present, `"Pickup deadline: {date} (Philippine time)"` or `"Pickup timer not started."`, `"Expires on {date}"` when `waitingExpiresAt` is present, `"Assigned copy: {barcode}"`, collapsible `"Request history"` timeline, and a `"View location"` button wired to the existing `BookLocation/{titleId}` route (shows text location now and gains map highlight automatically in Phase 17).
- **D-12:** Load scheduled borrows (`GET /api/v1/borrowing-schedules`) and book requests (`GET /api/v1/reservations`) in parallel on open and pull-to-refresh with independent error fields (`borrowingSchedulesError` / `reservationsError`, following Phase 2), so a schedule endpoint failure or empty list never blocks or hides the Requests & reservations list. Show `ScheduleBorrowingForm`'s exact messages when `available` is `false` (`"Scheduled borrowing is not available yet."`) or `dates` is empty (`"No open pickup dates are available this semester."`).

#### Clearance schedule & verification (CLR-02)
- **D-13:** Replace `ClearanceScreen`'s top deadline banner with a `"Your clearance schedule"` `ElmsSectionCard` placed directly below the clearance status hero (matching `ClearanceCalendar.tsx`). Extend `ClearanceScheduleDto` and domain models to decode `group` and `windows` (`id`, `startsAt`, `endsAt`), rendering each window's `Opens:` and `Closes:` timestamps in Philippine time with an `Upcoming`, `Open`, or `Closed` `StatusBadge`.
- **D-14:** Match `ClearanceCalendar.tsx`'s fallback states and copy verbatim: `"{group ?? 'All groups'} · Philippine time"` header, `"Clearance deadline: {date} (Philippine time)"` or `"No clearance schedule has been set for your group."` when `windows` is empty, and `"Your current library requirements are listed below."` when `schedule` is `null` (keeping initial loading clean with `ElmsLoadingBlock` until clearance loads).
- **D-15:** Align the rest of `ClearanceScreen` to `StudentClearancePage.tsx` while touching it: brand-blue status hero using `MaterialTheme.colorScheme.primary` with web's exact badge/headline and `"Checked {checkedAt}"` timestamp, dedicated authorized-override card (`appliedBy` + `appliedAt`), loan accession number and `"{overdueHours} hours"` overdue on unreturned book rows, and verified summary stat formatting (researcher to verify whether `summary.unpaidOverdueFines` from production is a peso amount or count, as web formats it as PHP currency).
- **D-16:** Planned without a separate `UI-SPEC` (same as Phase 13): `14-RESEARCH.md` plus the web source files serve as the design contract. Verify all mutations and edge cases via JVM fake-API unit tests (keeping `LogoutClearsStateTest` and all existing tests green) and check the updated screens on the emulator in light and dark theme using seeded previews / fake API.

### Claude's Discretion
- Exact Compose layout of the date-chip selector (FlowRow vs horizontal LazyRow) and collapsible Request history row, using existing `Elms*`, `Portal*`, and `AppDialog` components.
- Where borrowing schedule state lives in the feature repository split (`DashboardListsRepository` vs `CatalogRepository`, exposed through the `LibraryRepository` facade and cleared on logout/session end).
- Plan split, wave structure, and tracer slice ordering.
- Researcher should check whether any other web screen (e.g., `UserDashboardPage.tsx`, `MyBooksPage.tsx`) renders `scheduledPickupDate` or `borrowingScheduleApi` so `BRW-02` covers every place the web displays a scheduled date.

### Deferred Ideas (OUT OF SCOPE)
- Online `Pay` action on unpaid fines/lost-book charges on Clearance/Fines — Phase 15.
- Interactive library floor-plan image with highlighted shelf for `"View location"` — Phase 17 (Phase 14 wires the button to the existing `BookLocation/{titleId}` text-location screen so Phase 17 upgrades it automatically).
</user_constraints>

## Project Constraints (from CLAUDE.md)

Extracted from `C:\Users\Ethan\AndroidStudioProjects\STI ILMS\CLAUDE.md` [VERIFIED: CLAUDE.md:1-32], `.claude/skills/sti-design-system/SKILL.md`, and `.claude/skills/android-visual-verification/SKILL.md`:

- **Build & test command:** `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` (on Windows PowerShell: `.\gradlew.bat :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain`). Baseline is 264+ tests; all existing tests including `LogoutClearsStateTest` MUST remain green [VERIFIED: CLAUDE.md:16].
- **Graphify hygiene:** `graphify-out/graph.json` exists. After modifying code, run `graphify update .` to keep the graph current [VERIFIED: CLAUDE.md:9,20].
- **Git staging hygiene:** Never stage Ethan's dirty files (`.gitignore`, `.idea/*`, `.planning/config.json`, `gradle.properties`, `gradle-wrapper.properties`, untracked `.cursor/`, `docs/qa/`, `ponytail/`, `.planning/state.json`); always stage by explicit path [VERIFIED: CLAUDE.md:19].
- **No worktrees:** `workflow.use_worktrees=false` because worktrees lack git-ignored `local.properties` so Gradle cannot locate the Android SDK [VERIFIED: CLAUDE.md:24].
- **Write & reload invariants (WR-01/WR-02/WR-04):**
  - Every post-write reload MUST be wrapped in `reloadAfterWrite` (`app/src/main/java/data/RepositoryHelpers.kt:31-39`) so a failed reload never reports an accepted write as failed [VERIFIED: CLAUDE.md:26].
  - All loaders MUST run through `auth.tracked` so late replies after sign-out never write another account's data [VERIFIED: CLAUDE.md:27].
  - Every `try-catch` / `runCatching` in coroutine code MUST rethrow `CancellationException` [VERIFIED: CLAUDE.md:29].
- **Design system rules (`sti-design-system`):**
  - Never write raw `Color(0xFF…)` in screens or components; use `MaterialTheme.colorScheme.*` or named tokens from `Color.kt`. Avoid deprecated `PrimaryBlue*` and legacy light-only `Brand*` aliases [VERIFIED: sti-design-system/SKILL.md:44-47].
  - Prefer Lucide icons (`com.composables.icons.lucide.*`) and `ui.components` (`PortalUi.kt`: `ElmsSectionCard`, `ElmsPillTab`, `ElmsBanner`, `ElmsEmptyState`, `ElmsLoadingBlock`, `StatusBadge`, `PortalButton`, `StatCard`) over duplicate `DashboardComponents.kt` versions [VERIFIED: sti-design-system/SKILL.md:102-128].
  - Minimum touch target `48.dp`; spacing on a `4.dp` grid (`8.dp`, `12.dp`, `16.dp`, `20.dp`, `24.dp`) [VERIFIED: sti-design-system/SKILL.md:88-96].
- **Visual verification (`android-visual-verification`):**
  - Compose previews are not proof; verify updated screens on emulator (`Pixel_5`) via `PreviewActivity` in light mode, dark mode (`darkTheme = true`), and `font_scale = 1.3`, inspecting captured PNGs via `read_file` [VERIFIED: android-visual-verification/SKILL.md:8,63-81,129-187].
  - Never use `adb exec-out screencap -p > file.png` in PowerShell; always `screencap -p /sdcard/shot.png` then `adb pull` [VERIFIED: android-visual-verification/SKILL.md:117].
  - Reset `font_scale` to `1.0`, `uimode night auto`, clear app data (`pm clear com.example.stismartlib`), and stop emulator when done [VERIFIED: android-visual-verification/SKILL.md:140-156].
  - Never run `com.android.compose.screenshot` plugin (broken no-op on AGP 9.0.1 / Gradle 9) [VERIFIED: android-visual-verification/SKILL.md:12].

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| **BRW-01** | Per-book open-date scheduling from Book Detail (`BookOverview.tsx`) and Catalog calendar shortcut (`BookCatalog.tsx`) matching `ScheduleBorrowingForm` (reworded from cart/slots per D-01; `REQUIREMENTS.md` & `ROADMAP.md` updated in Wave 1) | `GET /api/v1/borrowing-schedules/dates`, `GET /api/v1/borrowing-schedules`, `POST /api/v1/borrowing-schedules`; `clientRequestId` UUID reuse; `MAX_PENDING_SCHEDULES = 2`; `libraryClosed` + `hasUnpaidFines` guards; `ScheduleBorrowingSection` + `ConfirmScheduledPickupDialog` |
| **BRW-02** | A scheduled borrow shows its date wherever the web shows it, and can be cancelled where the web allows | Exhaustive web audit confirmed ONLY 4 student/faculty surfaces use scheduled dates (`BookOverview`, `BookCatalog`, `BorrowingSchedules`, `StudentReservations`). Displays `Preferred pickup` in `BorrowingSchedules` + `Scheduled pickup` on prepared requests in `ReserveBookScreen`; `PUT /api/v1/borrowing-schedules/{scheduleId}/cancel` |
| **BRW-03** | Reservations show queue position and allow cancel the way `StudentReservations` does | `GET /api/v1/reservations` + `PUT /api/v1/reservations/{id}/cancel`; `Scheduled borrowing` section stacked above requests; `ElmsPillTab` Active/History filter; full card parity (`coverImagePath`, `scheduledPickupDate`, `waitingExpiresAt`, `pickupDeadline`, `barcode`, collapsible `Request history`, `"View location"` -> `BookLocation/{titleId}`); non-dismissible cancel dialogs with surfaced errors |
| **CLR-01** | Student reports a borrowed/overdue book as lost from Borrowing History via `ReportLostDialog` (`POST /api/v1/clearance/lost-books/{transactionId}/report`), sees optimistic `Pending` status, and sees staff-confirmed charges on Clearance (reworded from staff-only `ConfirmLossDialog` per D-05) | Upgraded `ReportLostDialog` with busy state + inline retryable `ElmsBanner(Error)` + optimistic `Pending` + `reloadAfterWrite` of history/clearance/myBooks; Clearance `"View active loans"` & `"View fines"` links; `Quoted` + `Book Price` filter fix in `toClearanceStanding` |
| **CLR-02** | Clearance shows the clearance days the way the web's `ClearanceCalendar` does | Extended `ClearanceScheduleDto` (`group`, `windows[]`) + `ClearanceCalendarCard` below brand-blue hero; `Upcoming`/`Open`/`Closed` status badges; exact fallback copy; fixed `unpaidOverdueFines: Double` peso currency bug + `ClearanceLoanItem` (`accessionNumber`, `overdueHours`) + dedicated override card |
</phase_requirements>

## Summary

Phase 14 brings full student/faculty web parity to four tightly connected library workflows—**Scheduled Borrowing** (`BRW-01`, `BRW-02`), **Requests & Reservations** (`BRW-03`), **Lost-Book Reporting** (`CLR-01`), and **Clearance Schedule & Standing** (`CLR-02`)—without adding any third-party dependencies or changing the mobile drawer/bottom-bar navigation shell. Every endpoint in scope is mounted in the `JohnBazty/StiOrmocLibrary` `main` API (`apps/api/src/app.js:161-175`), works natively with **Bearer-token authentication** without CSRF cookies (`jwt-auth.middleware.ts:45-52`), and uses standard `{ success, data }` JSON envelopes already unwrapped by `ApiClient.unwrap`.

Research uncovered **four high-impact defects in the current Android codebase** that must be resolved during Phase 14:
1. **Critical DTO type mismatch on `clearance/me`:** `ClearanceSummaryDto.unpaidOverdueFines` is declared `Int?` (`ClearanceDtos.kt:40`), and `ClearanceScreen.kt:173-175` formats `totalOutstanding` under `"Outstanding fines"` with `"$unpaidOverdueFines overdue fine item(s)"`. The live API (`clearance.service.ts:232,257`) returns `unpaidOverdueFines` as a **PHP currency float sum** (e.g. `25.5`), which will crash Gson parsing on any fractional fine and misreports amounts as item counts.
2. **Dropped `"Book Price"` lost-book charges on Clearance:** `DashboardListsRepository.kt:555-559` filters chargeable lost books to `"Quoted"` only, silently omitting `"Book Price"` resolutions that the web includes (`StudentClearancePage.tsx:41`, `clearance.service.ts:15`).
3. **Truncated timestamps and missing fields on Reservations:** `ReservationItemDto` omits `coverImagePath`, `scheduledPickupDate`, `waitingExpiresAt`, and `accessionNumber`; `CatalogRepository.kt:230-232` truncates `reservedAt` and `pickupDeadline` to 10-char `yyyy-MM-dd` via `formatDate()`, losing time-of-day required for `"Pickup deadline: {date} (Philippine time)"`; and `formatDateTime()` in `LibraryDates.kt:39-43` uses `Instant.parse()` instead of `OffsetDateTime.parse()`, which fails if the server sends `+08:00` offsets.
4. **Silent error swallowing and premature dialog dismissal:** `ReserveBookScreen.kt:83-86` closes the cancel dialog before calling `runCatching { repository.cancelReservation(id) }` and discards all errors; `BorrowingHistoryScreen.kt:184-200` closes the lost-book dialog before the POST completes and skips reloading `myBooks`.

**Primary recommendation:** Split Phase 14 into four clean, independently testable vertical slices—(1) DTO/model/repository contracts + `REQUIREMENTS.md`/`ROADMAP.md` rewording, (2) Scheduled Borrowing (`BookCatalogScreen` + `BookDetailScreen`), (3) Requests & Reservations (`ReserveBookScreen` + `BorrowingSchedules`), and (4) Lost-Book Reporting & Clearance Calendar (`BorrowingHistoryScreen` + `ClearanceScreen`)—with all mutations verified exclusively via JVM fake-API unit tests (`routedLibraryApi`) and emulator visual checks via seeded `PreviewActivity` in light, dark, and 1.3x font scale.

---

## Mandatory Production Route Mount & Auth Audit (Success Criterion 1)

### 1. Read-Only Unauthenticated Probes (`https://sti-ormoc-smart-library.vercel.app/api/v1`)

Executed 2026-12-09 with `curl.exe` (no auth header, empty `{}` JSON body on POST/PUT, zero mutations) [VERIFIED: live read-only HTTP probe]:

| Method | Path | HTTP Status | Response Body | Assessment |
|--------|------|-------------|---------------|------------|
| `GET` | `/api/v1/borrowing-schedules/dates` | `401` | `{"success":false,"code":"JWT_REQUIRED","message":"Sign in to continue."}` | Auth-gated (see note below) |
| `GET` | `/api/v1/borrowing-schedules` | `401` | `{"success":false,"code":"JWT_REQUIRED","message":"Sign in to continue."}` | Auth-gated |
| `POST` | `/api/v1/borrowing-schedules` | `401` | `{"success":false,"code":"JWT_REQUIRED","message":"Sign in to continue."}` | Auth-gated |
| `PUT` | `/api/v1/borrowing-schedules/0/cancel` | `401` | `{"success":false,"code":"JWT_REQUIRED","message":"Sign in to continue."}` | Auth-gated |
| `GET` | `/api/v1/reservations` | `401` | `{"success":false,"code":"JWT_REQUIRED","message":"Sign in to continue."}` | Auth-gated |
| `PUT` | `/api/v1/reservations/0/cancel` | `401` | `{"success":false,"code":"JWT_REQUIRED","message":"Sign in to continue."}` | Auth-gated |
| `GET` | `/api/v1/clearance/me` | `401` | `{"success":false,"code":"JWT_REQUIRED","message":"Sign in to continue."}` | Auth-gated |
| `GET` | `/api/v1/clearance/schedule` | `401` | `{"success":false,"code":"JWT_REQUIRED","message":"Sign in to continue."}` | Auth-gated |
| `POST` | `/api/v1/clearance/lost-books/0/report` | `401` | `{"success":false,"code":"JWT_REQUIRED","message":"Sign in to continue."}` | Auth-gated |
| `GET` | `/api/v1/does-not-exist-probe-xyz` *(negative control)* | `401` | `{"success":false,"code":"JWT_REQUIRED","message":"Sign in to continue."}` | Global JWT middleware intercepts before routing |
| `DELETE` | `/api/v1/borrowing-schedules/0/cancel` *(wrong-method control)* | `401` | `{"success":false,"code":"JWT_REQUIRED","message":"Sign in to continue."}` | Global JWT middleware intercepts before routing |

### 2. Why Unauthenticated 401 Alone Is Not Sufficient — and Corroborating Live Production Evidence

In `apps/api/src/app.js:119` [VERIFIED: StiOrmocLibrary/apps/api/src/app.js:119], Express mounts global JWT auth middleware on `/api/v1` **before** any sub-router:
```js
app.use('/api/v1', authenticateJwt, ensureActiveJwtAccount, requireCsrfForStateChanges)
```
Because of this, an unauthenticated request to *any* `/api/v1/*` path (mounted or nonexistent) stops at `401 JWT_REQUIRED` before route matching. To verify production actually runs the monorepo build that mounts these routes without signing in or mutating production, we ran two additional **read-only** production probes [VERIFIED: live read-only HTTP probe]:

1. **`GET https://sti-ormoc-smart-library.vercel.app/api/health`** → `HTTP 200 OK`:
   ```json
   {"success":true,"data":{"service":"sti-library-api","architecture":"modular-monolith","status":"healthy","databaseSchema":{"ready":true,"missingTables":[],"missingColumns":[]}}}
   ```
   Confirms production Supabase has all required tables and columns applied (`missingTables: []`, `missingColumns: []`), matching `StiOrmocLibrary` `main` (migration 088 recorded on `main`).
2. **Live Vercel production frontend bundle (`GET /` → `/assets/*.js`, deployed from the same monorepo build)**:
   - `assets/borrowing-schedule-api-BfYiqze4.js` (526 chars) contains `/api/v1/borrowing-schedules`, `/dates`, `/cancel`
   - `assets/reservation-api-DKx6IhwS.js` (1888 chars) contains `/api/v1/reservations`, `/cancel`
   - `assets/clearance-api-B3rZog-i.js` (1780 chars) contains `/api/v1/clearance/me`, `/api/v1/clearance/lost-books/`
   - `assets/BookCatalog-CnHAys3e.js` (9138 chars) contains `Schedule borrowing`
   - `assets/StudentClearancePage-CiGA-jAV.js` (10337 chars) contains `Your clearance schedule`
3. **Server router mounts on `main`** [VERIFIED: StiOrmocLibrary/apps/api/src/app.js:161-175]:
   - Line 161: `app.use('/api/v1/reservations', requireJwtRoles('Student', 'Faculty'), enforceLibraryOpen, userReservationsV1Router)`
   - Line 162: `app.use('/api/v1/borrowing-schedules', requireJwtRoles('Student', 'Faculty'), enforceLibraryOpen, createBorrowingScheduleRouter())`
   - Line 175: `app.use('/api/v1/clearance', requireJwtRoles('Student', 'Faculty'), userClearanceV1Router)`

**Conclusion for Success Criterion 1:** All three route groups (`borrowing-schedules`, `reservations`, `clearance` + `lost-books`) are mounted in the deployed monorepo and their database schema is ready. *(Caveat logged in Assumptions Log A1: an authenticated `GET /api/v1/borrowing-schedules/dates` was not executed to avoid credential use; the app still handles `available: false` and `503 SCHEDULE_NOT_CONFIGURED` / `404` gracefully per D-12.)*

### 3. Bearer-Token & CSRF Compatibility (S3 Verification)

Verified directly in `StiOrmocLibrary/apps/api/src/modules/auth/auth.middleware.js:35-40` and `jwt-auth.middleware.ts:33-52` [VERIFIED]:
- `requestAccessToken(request)` reads `Authorization: Bearer <token>` first and sets `response.locals.authenticationSource = 'bearer'`.
- `requireCsrfForStateChanges` delegates JWT requests to `requireJwtCsrf`, whose line 46 is:
  ```ts
  if (SAFE_METHODS.has(request.method) || response.locals.authenticationSource !== 'cookie') return next()
  ```
- **Result:** Every Phase 14 read (`GET`) and write (`POST`, `PUT`) route works with `Authorization: Bearer <token>` alone—**no cookies and no `X-CSRF-Token` header are required** for the Android app.
- **Library closed guard (`enforceLibraryOpen`):** Applied to `POST`/`PUT` on `/api/v1/reservations` and `/api/v1/borrowing-schedules` (`app.js:161-162`), returning `HTTP 403` with `code: "LIBRARY_CLOSED_VIEW_ONLY"` (`library-schedule-guard.ts:34-39`). **Not** applied to `/api/v1/clearance` (`app.js:175`), so students can still report a lost book even when the library is closed.

---

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Open pickup date calculation & semester cutoff | API / Backend | — | Only the server owns `library_operating_schedule`, `library_closed_days`, and active semester dates (`borrowing-schedule-calendar.ts`). Client only renders server-returned `dates`. |
| Duplicate schedule, 2-pending cap, & idempotency (`clientRequestId`) | API / Backend | Browser / Client (Android UI) | Backend enforces authoritatively in a DB transaction (`borrowing-schedule.service.ts:91-106`); client mirrors `duplicate` / `limitReached` warnings from `GET /api/v1/borrowing-schedules` and reuses UUID per `(titleId, date)` (D-03, D-04). |
| Library closed & unpaid fines UI guards | Browser / Client (Android UI) | API / Backend | Client evaluates `librarySchedule` (`computeLibraryClosedNow`) + `outstandingBalance` (`cart-state` / `fines`) to disable triggers with inline reasons (D-04); server enforces `LIBRARY_CLOSED_VIEW_ONLY` / eligibility on write. |
| Reservation queue position, waiting expiry & status labels | API / Backend | Browser / Client (Android UI) | Server computes `queuePosition`, `waitingExpiresAt`, `statusLabel`, `instructions`, `events`, and `scheduledPickupDate` (`reservation.service.ts:43-53`); client maps and displays without re-deriving queue order. |
| Lost-book report creation & optimistic `Pending` row state | API / Backend | Browser / Client (Android UI) | `POST /api/v1/clearance/lost-books/{id}/report` inserts `Pending` report for librarian review (`clearance.service.ts:373-427`); client optimistically marks the row `"Pending"` after 201 and reloads history, clearance, and My Books via `reloadAfterWrite` (D-07). |
| Clearance standing, charge filtering & multi-window calendar | API / Backend | Browser / Client (Android UI) | Server computes `computedStatus`, `summary`, `loans`, `fines`, `lostBooks`, `activeOverride`, and `schedule.windows` (`clearance.service.ts`, `clearance-schedule.service.ts`); client evaluates each window's live `Upcoming`/`Open`/`Closed` status against `Instant.now()` and filters unpaid confirmed `Quoted` + `Book Price` charges (D-08, D-13). |

---

## Standard Stack

No new external libraries are required. Phase 14 builds exclusively on the existing verified Android stack [VERIFIED: `gradle/libs.versions.toml:1-63`, `app/build.gradle.kts:96-133`]:

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Jetpack Compose BOM (`androidx.compose:compose-bom`) | `2024.09.00` | Declarative UI (`Material3`, `FlowRow`, `LazyColumn`, `AlertDialog`) | Existing app UI stack (`app/build.gradle.kts:103`) |
| Navigation Compose (`androidx.navigation:navigation-compose`) | `2.8.9` | Dashboard routes (`BookDetail`, `ReserveBook`, `BorrowingHistory`, `Clearance`, `BookLocation`, `Fines`) | Existing dashboard `NavHost` (`DashboardScreen.kt:571`) |
| Retrofit + Gson (`com.squareup.retrofit2:retrofit`, `converter-gson`) | `2.11.0` | Typed REST client & JSON DTO decoding (`LibraryApi.kt`) | Existing networking layer |
| OkHttp (`com.squareup.okhttp3:okhttp`) | `4.12.0` | HTTP transport, auth/refresh interceptors, and fake-API `Interceptor` seam in tests | Existing transport & `routedLibraryApi` seam |
| Kotlin Coroutines (`kotlinx-coroutines-android`) | `1.9.0` | `Dispatchers.IO`, `coroutineScope` parallel fan-out, `CancellationException` safety | Existing concurrency layer |
| Lucide Icons (`com.composables:icons-lucide-cmp`) | `2.2.1` | Icons (`Lucide.CalendarDays`, `Lucide.MapPin`, `Lucide.BadgeCheck`, `Lucide.Clock3`, `Lucide.ChevronDown`, `Lucide.ChevronUp`, etc.) | Primary project icon set (`sti-design-system/SKILL.md:127`) |
| Coil (`io.coil-kt:coil-compose`) | `2.7.0` | Book cover thumbnails inside `BookCoverPlaceholder` | Existing image loader |
| JUnit 4 (`junit:junit`) | `4.13.2` | JVM host unit tests (`:app:testDebugUnitTest`, `:app:testReleaseUnitTest`) | Existing unit test runner |

### Installation
None — zero new dependencies to install.

## Package Legitimacy Audit

No external packages are added in Phase 14. Existing dependencies in `gradle/libs.versions.toml` remain unchanged.

---

## Exact API, DTO & Domain Contracts

### 1. Scheduled Borrowing (`BRW-01`, `BRW-02`)

#### Endpoints (`apps/api/src/modules/reservations/borrowing-schedule.routes.ts:11-14`) [VERIFIED]
1. **`GET api/v1/borrowing-schedules/dates`**
   - Response `data` (`borrowing-schedule.service.ts:71-75`):
     ```json
     { "available": true, "dates": ["2026-12-10", "2026-12-11"], "semesterEnd": "2027-03-31" }
     ```
   - When table not configured: `{ "available": false, "dates": [], "semesterEnd": null }` (HTTP 200).
   - **Important detail (`borrowing-schedule-calendar.ts:24-33`):** The server returns *all* open library days from Manila tomorrow through `semesterEnd` (`MAX_SCHEDULE_DAYS = 200`), NOT capped to 7 days—even though `ScheduleBorrowingForm.tsx:98` helper copy says `"Choose within the next seven open days..."`. Do NOT truncate `dates` on the client; render all server-returned dates in selectable chips (e.g., horizontal `LazyRow` or `FlowRow` when small / scrollable strip when many) so any valid server-returned date can be chosen.
2. **`GET api/v1/borrowing-schedules`**
   - Response `data` (`borrowing-schedule.service.ts:52-59,76-83`): JSON array of `BorrowingScheduleDto`:
     ```json
     [
       {
         "scheduleId": 12,
         "titleId": 5,
         "title": "Clean Code",
         "pickupDate": "2026-12-11",
         "status": "scheduled",
         "reservationId": null,
         "reason": null
       }
     ]
     ```
   - **Exact status values (`borrowing-schedule.service.ts:52-59`):**
     - Raw DB statuses: `"scheduled"`, `"prepared"`, `"cancelled"`, `"unfulfilled"`.
     - **Server projection quirk:** If `status === "prepared"` and its linked reservation has status `"claimed"`, `"cancelled"`, or `"expired"`, the server returns `status: "claimed"`, `"cancelled"`, or `"unfulfilled"` respectively!
     - **Visibility rule (`BorrowingSchedules.tsx:68`):** `const visible = items.filter(r => r.status !== 'prepared')`. Note: if `status === "claimed"`, `BorrowingSchedules.tsx:91` falls into the `else` branch (`Cancelled`); on Android, keep `status != "prepared"` (and map `"scheduled" -> "Scheduled"`, `"unfulfilled" -> "Unfulfilled"`, `"claimed" -> "Collected"`, else `"Cancelled"` or match web's 3-way badge `"Scheduled" / "Unfulfilled" / "Cancelled"`). Recommend filtering `status != "prepared"` and checking `status == "scheduled"` for `isPending` / `canCancel` (matching `BorrowingSchedules.tsx:68,95` and `ScheduleBorrowingForm.tsx:48`).
3. **`POST api/v1/borrowing-schedules`** (returns HTTP `201`)
   - Request body (`borrowing-schedule-api.ts:11`, `borrowing-schedule.service.ts:86-87`):
     ```json
     { "titleId": 5, "pickupDate": "2026-12-11", "clientRequestId": "550e8400-e29b-41d4-a716-446655440000" }
     ```
   - `clientRequestId` validation regex (`borrowing-schedule.service.ts:87`): `/^[A-Za-z0-9_-]{16,64}$/`. Standard `UUID.randomUUID().toString()` is 36 chars of `[a-f0-9-]` and always matches.
   - Idempotent replay (`borrowing-schedule.service.ts:91-95`): Same `(userId, clientRequestId)` with same `(titleId, pickupDate)` returns the existing schedule (HTTP 201). Same `clientRequestId` with different `(titleId, pickupDate)` returns `409 REQUEST_KEY_REUSED`.
   - Server error codes (`borrowing-schedule.service.ts:67,87-105`, `library-schedule-guard.ts:36`):
     - `503 SCHEDULE_NOT_CONFIGURED` — `"Scheduled borrowing is not available yet."`
     - `422 REQUEST_KEY_INVALID` — `"The request confirmation ID is invalid."`
     - `409 REQUEST_KEY_REUSED` — `"This confirmation belongs to another schedule."`
     - `422 SCHEDULE_DATE_INVALID` — `"Choose an open library date within the current semester."` / `"Scheduling opens once the library sets up the current semester."`
     - `422 SCHEDULE_LIMIT_REACHED` — `"You already have two pending schedules. Cancel one before scheduling another book."`
     - `422 SCHEDULE_ALREADY_EXISTS` — `"You already have a pending schedule for this title."`
     - `422 BOOK_ALREADY_IN_ACCOUNT` — `"You already have this title in a book request or active loan."`
     - `422 SCHEDULE_TITLE_UNAVAILABLE` — `"This title has no active book copy for scheduled borrowing."`
     - `403 LIBRARY_CLOSED_VIEW_ONLY` — Library closed view-only error.
4. **`PUT api/v1/borrowing-schedules/{scheduleId}/cancel`** (returns HTTP `200`, empty body)
   - Response `data`: updated `BorrowingScheduleDto` with `status: "cancelled"`, `reason: "Cancelled by you."`.
   - Idempotent if already `cancelled` (`borrowing-schedule.service.ts:119`).
   - Error codes: `404 SCHEDULE_NOT_FOUND`, `422 SCHEDULE_NOT_PENDING` (`"This schedule has already progressed. Manage its book request instead."`), `503 SCHEDULE_NOT_CONFIGURED`, `403 LIBRARY_CLOSED_VIEW_ONLY`.

#### Exhaustive Web Audit of Scheduled Date Display (`BRW-02`, Claude's Discretion)
Searched every `*.ts` / `*.tsx` file under `StiOrmocLibrary/apps/web/src/features/` for `scheduledPickupDate`, `borrowingSchedule`, `borrowing-schedules`, and `pickupDateLabel` [VERIFIED: PowerShell `Select-String`]:
- **Student/Faculty files (4 files total):**
  1. `catalog/BookCatalog.tsx:144,205` — Calendar icon button (`Lucide.CalendarDays`, `aria-label="Schedule borrowing for {title}"`) shown when `totalCopies > 0`, disabled when `libraryClosed || hasUnpaidFines`, opens Book Detail with `scheduleOnOpen = true`.
  2. `catalog/BookOverview.tsx:199-210,254-281` — `"Schedule borrowing"` button (disabled with reason when `libraryClosed` or `hasUnpaidFines`) and inline `ScheduleBorrowingForm` (expanded at top when `scheduleOnOpen && scheduling`, or inline below details when toggled).
  3. `reservations/BorrowingSchedules.tsx:68-158` — `"Scheduled borrowing"` section at the top of `StudentReservations` showing `Preferred pickup: {pickupDateLabel(r.pickupDate)}`, status badge, `reason`, and `"Cancel schedule"` button + dialog.
  4. `reservations/StudentReservations.tsx:28,36` — Embeds `<BorrowingSchedules />` at top and renders `"Scheduled pickup: {pickupDateLabel(item.scheduledPickupDate)}"` on any request row where `scheduledPickupDate` is non-null.
- **Confirmed NOT used on:** `UserDashboardPage.tsx`, `MyBooksPage.tsx`, `BorrowingHistory.tsx`, `BookCart.tsx`. (Only staff-side `AdminReservationQueuePage.tsx` and `AdminScheduledBorrowing.tsx` also reference it.)

#### Date Formatting (`pickupDateLabel`)
Web (`borrowing-schedule-api.ts:14`) formats `YYYY-MM-DD` as:
```ts
new Date(`${date}T12:00:00+08:00`).toLocaleDateString('en-PH', { timeZone: 'Asia/Manila', weekday: 'short', month: 'short', day: 'numeric', year: 'numeric' })
```
Example: `"Fri, Dec 11, 2026"`. In Kotlin (`ui/format/LibraryDates.kt`), add:
```kotlin
private val PickupDateLabelFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)

fun formatPickupDateLabel(raw: String): String = try {
    LocalDate.parse(raw.trim().take(10), IsoDate).format(PickupDateLabelFormat)
} catch (_: DateTimeParseException) {
    raw.trim()
}
```
And for `semesterEnd` caption (`ScheduleBorrowingForm.tsx:175`: `calendarDayLabel(semesterEnd).replace(/^\w+, /, '')`), format `"MMM d, yyyy"` (existing `formatDateMedium(semesterEnd)` -> `"Mar 31, 2027"`):
`"Open library days through ${formatDateMedium(semesterEnd)}, the end of this semester."`

#### Client-Side Guards (`D-04`): `libraryClosed` and `hasUnpaidFines`
1. **`libraryClosed`:** Currently Android decodes `LibraryScheduleDto` (`LibraryDtos.kt:164-180`) without `startsAt`/`endsAt` on `LibraryClosureDto` and has no `isLibraryClosedNow` helper.
   - Extend `LibraryClosureDto` & `LibraryClosure` with optional `startsAt: String? = null` and `endsAt: String? = null` (`HH:mm` or `HH:mm:ss`).
   - Add pure helper `computeLibraryClosedNow(schedule: LibrarySchedule?, now: Instant = Instant.now()): LibraryOpenState` mirroring `useLibraryOpenStatus.ts:26-61` [VERIFIED: `StiOrmocLibrary/apps/web/src/features/notifications/useLibraryOpenStatus.ts:26-61`]:
     - Null schedule → `closed = false` (never block before schedule loads).
     - Manila `ZonedDateTime = now.atZone(CampusZone)`, `today = zdt.toLocalDate()`, `time = zdt.toLocalTime()` (`HH:mm`).
     - Match closure on `today`: if `startsAt != null && endsAt != null`, closed when `time >= startsAt && time < endsAt`; else closed all day.
     - Else find `weekly` entry for `today.dayOfWeek`: closed if missing, `!isOpen`, or `opensAt`/`closesAt` null, or `time < opensAt || time >= closesAt`.
2. **`hasUnpaidFines`:** Web (`BookCatalog.tsx:58,71,135` + `book-cart-api.ts:14-19`) reads `outstandingBalance` from `GET /api/v1/borrow/cart-state`.
   - Extend `CartStateDto` (`LibraryDtos.kt:83`) with `val outstandingBalance: Double? = null`!
   - Store `var cartOutstandingBalance by mutableStateOf<Double?>(null)` in `CatalogRepository` (cleared in `clear()`!) populated by `syncCartWithServer()` / `loadCartState()`.
   - Compute `hasUnpaidFines`: `(catalog.cartOutstandingBalance ?: lists.fines.filter { it.paymentStatus == FineStatus.UNPAID }.sumOf { it.amount }) > 0.0` (so even before `cart-state` loads, already-loaded unpaid fines guard immediately, and once `cart-state` loads, it matches the web's exact `outstandingBalance > 0` including confirmed unpaid lost-book charges!).

#### Exact Copy Discrepancy to Note (D-00 vs D-10)
- On `BorrowingSchedules.tsx:106` the card button reads **`"Cancel schedule"`**.
- On `BorrowingSchedules.tsx:138` the confirmation dialog danger button reads **`"Confirm cancellation"`** (`busy !== null ? 'Cancelling…' : 'Confirm cancellation'`), while `14-CONTEXT.md` D-10 wrote `"Cancel schedule"` in passing.
- Per D-00 ("Copy the web's text word for word"), the planner should use **`"Confirm cancellation"`** inside the schedule-cancel dialog (matching `BorrowingSchedules.tsx:138`) and **`"Cancel schedule"`** on the schedule card button (`BorrowingSchedules.tsx:106`), while `"Cancel request"` is used on both the card and dialog in `StudentReservations.tsx:42,57`.

---

### 2. Requests & Reservations (`BRW-03`)

#### Exact Server Payload (`apps/api/src/modules/reservations/reservation.service.ts:43-53`) [VERIFIED]
```json
{
  "requestKind": "Reservation",
  "reservationId": 42,
  "title": "Clean Code",
  "titleId": 5,
  "coverImagePath": "covers/clean-code.jpg",
  "queuePosition": 2,
  "status": "pending",
  "reservedAt": "2026-12-09T09:30:00.000Z",
  "pickupDeadline": null,
  "scheduledPickupDate": "2026-12-12",
  "requestStatus": "waiting",
  "statusLabel": "Waiting for a copy",
  "instructions": "You are on the ordered waiting list. We will notify you when a copy is being prepared.",
  "waitingExpiresAt": "2026-12-16T09:30:00.000Z",
  "events": [{ "status": "received", "at": "2026-12-09T09:30:00.000Z" }],
  "emailStatus": null,
  "accessionNumber": null,
  "barcode": null,
  "conditionStatus": null
}
```

#### Gaps in Current Android DTO & Model (`LibraryDtos.kt:104-120`, `LibraryModels.kt:152-200`, `CatalogRepository.kt:213-243`) [VERIFIED]
1. **Add to `ReservationItemDto`:**
   - `val coverImagePath: String? = null`
   - `val scheduledPickupDate: String? = null`
   - `val waitingExpiresAt: String? = null`
   - `val accessionNumber: String? = null`
2. **Add to `Reservation` domain model:**
   - `val scheduledPickupDate: String? = null`
   - `val waitingExpiresAt: String? = null`
   - `val accessionNumber: String? = null`
   - Populate `book.coverImageUrl = coverImageUrl(item.coverImagePath, ApiConfig.baseUrl)` (currently missing in `CatalogRepository.kt:216-228`!).
   - Keep full ISO timestamps on `dateReserved` (or `reservedAt`), `pickupDeadline`, `waitingExpiresAt`, and `ReservationEvent.at` instead of slicing with `formatDate()` (`take(10)`) so `formatDateTime()` can display `"Dec 9, 2026, 5:30 PM"` (Philippine time) matching `StudentReservations.tsx:15,34,37,41`! For backward compatibility with existing tests/previews that pass `"2026-10-16"` (10-char ISO date), `formatDateTimeOrDate(raw)` should parse `OffsetDateTime` first, then `LocalDate` fallback!
3. **Add `isActive` / `isHistory` helpers on `Reservation` (`StudentReservations.tsx:23`):**
   - `val isActiveRequest: Boolean get() = normalizedStatus in setOf("pending", "approved", "ready_for_pickup")` (same set as `isCancellable`).
   - `val isHistoryRequest: Boolean get() = normalizedStatus in setOf("claimed", "cancelled", "expired")`.
4. **Add `onViewLocation: (titleId: String) -> Unit = {}` parameter to `ReserveBookScreen`:**
   - Wire in `DashboardScreen.kt:654-661` to `dashboardNavController.navigate(DashboardRoute.BookLocation.create(titleId))`.
   - Show `"View location"` button on `ReservationCard` when `reservation.book.id.toIntOrNull()?.let { it > 0 } == true` (matching `StudentReservations.tsx:42`).
5. **Exact web copy on `ReserveBookScreen` (`StudentReservations.tsx:27-65`):**
   - Header: eyebrow `"My library"`, title `"Requests & reservations"`, description `"Track carts awaiting handover and reservations for unavailable books. Reservation pickup timers start only when staff mark a copy ready."`, action `"Find a book"`.
   - Filter tabs (`ElmsPillTab`): `"Active requests"` (default, with count), `"Request history"` (with count).
   - Card fields:
     - Cover thumbnail (`BookCoverPlaceholder`) + title + `"Current condition: ${reservation.conditionStatus ?: "Awaiting copy assignment"}"`
     - Kind: `"Cart handover"` or `"Reservation"` + `"Requested ${formatDateTimeOrDate(reservation.dateReserved)}"`
     - `StatusBadge(reservation.statusBadgeLabel, ...)`
     - If `reservation.showsQueuePosition`: `"Queue position #${reservation.queuePosition}"`
     - Instructions box: `reservation.instructionsText`
     - If `!reservation.scheduledPickupDate.isNullOrBlank()`: `"Scheduled pickup: ${formatPickupDateLabel(reservation.scheduledPickupDate)}"`
     - If `reservation.pickupDeadline != null`: `"Pickup deadline: ${formatDateTimeOrDate(reservation.pickupDeadline)} (Philippine time)"`
     - Else if `reservation.showsPickupTimerNotStarted`: `"Pickup timer not started."`
     - If `!reservation.waitingExpiresAt.isNullOrBlank()`: `"Expires on ${formatDateMedium(reservation.waitingExpiresAt)}"`
     - If `!reservation.barcode.isNullOrBlank()`: `"Assigned copy: ${reservation.barcode}"`
     - If `reservation.emailDelayed`: `"Email notice is delayed. Your request and in-app updates are saved."`
     - If `reservation.events.isNotEmpty()`: collapsible `"Request history"` disclosure row (collapsed by default, matching `<details><summary>Request history</summary>`) expanding to stage label + timestamp per event.
   - Empty state (`StudentReservations.tsx:44`): `"No requests in this view. Choose Find a book to browse the catalog."`
   - Cancel request dialog (`StudentReservations.tsx:46-65`):
     - Title: `"Cancel this book request?"`
     - Body: `{cancelTarget.title}` + `"Cancelling frees your borrowing slot and releases your place in the queue."`
     - Inline `ElmsBanner(Error)` if cancel fails (and keep dialog open so user can retry or close!)
     - Buttons: `"Keep request"` (disabled while busy) / `if (busy) "Cancelling…" else "Cancel request"` (disabled while busy)
     - Non-dismissible while `busy`.
   - Parallel load on open and pull-to-refresh (`D-12`):
     - Run `catalog.loadBorrowingSchedules()` and `catalog.loadReservations()` in parallel inside `coroutineScope` via independent `async` calls with separate `borrowingSchedulesError` and `reservationsError` state fields.

---

### 3. Report a Lost Book (`CLR-01`)

#### Exact Server Contract (`apps/api/src/modules/clearance/clearance.service.ts:373-427`) [VERIFIED]
- **Endpoint:** `POST api/v1/clearance/lost-books/{transactionId}/report` (already in `LibraryApi.kt:329-332`, no request body).
- **Success (HTTP 201):** `{ "success": true, "data": { "lostBookReportId": 14, "status": "Pending" } }` (or `{ ..., "alreadyReported": true }` when already `Pending`).
- **Errors:**
  - `403 LOST_BOOK_REPORT_FORBIDDEN` — `"Only the borrower or library staff can report a lost book."`
  - `404 LOST_BOOK_LOAN_NOT_FOUND` — `"The active borrowing record was not found."`
  - `422 LOST_BOOK_REPORT_INVALID` — `"Only a currently borrowed or overdue book can be reported lost."`
  - `409 LOST_BOOK_ALREADY_REPORTED` — `"This book has already been reported lost."`

#### Required Changes in `DashboardListsRepository.kt:414-425` & `BorrowingHistoryScreen.kt:170-208,378-387`
1. **Repository (`DashboardListsRepository.reportLostBook`):**
   - After `ApiClient.unwrap(ApiClient.api.reportLostBook(id))` succeeds, **immediately apply optimistic state** on `borrowingHistory`:
     ```kotlin
     val idx = borrowingHistory.indexOfFirst { it.id == transactionId }
     if (idx >= 0) {
         borrowingHistory[idx] = borrowingHistory[idx].copy(lostReportStatus = "Pending")
     }
     ```
     (Important: mutate `SnapshotStateList` safely on main or inside `withContext(Dispatchers.Main.immediate)` / snapshot-safe update, or guard with `auth.session.isStillSignedInAs(accountId)` before updating `borrowingHistory` so a late reply after sign-out never writes into a signed-out/different account's list!)
   - Then run `reloadAfterWrite` for ALL three affected lists (`D-07`):
     - `reloadAfterWrite { loadBorrowingHistory(pages = historyCursor.page) }`
     - `reloadAfterWrite { loadClearance() }`
     - `reloadAfterWrite { loadMyBooks() }`
   - Do NOT swallow `CancellationException`.
2. **UI (`BorrowingHistoryScreen.kt` + extracted `ReportLostDialog.kt`):**
   - Row button (`BorrowingHistory.tsx:98`): `"Report as lost"` (currently `"Report lost"`), shown only when `record.canReportLost` (`(BORROWED || OVERDUE) && lostReportStatus.isNullOrBlank()`).
   - Dialog (`ReportLostDialog.tsx:11-28`):
     - Non-dismissible while `busy`: `onDismissRequest = { if (!busy) onCancel() }`.
     - Title: `"Report this book as lost?"`
     - Warning banner: `"Report ${title} as lost? Library staff will review the report before confirming any replacement charge."`
     - Inline error banner (`ElmsBanner(Error)`) inside dialog when `error != null` (dialog stays open on failure so student can retry!).
     - Dismiss button: `"Keep book record"` (disabled when `busy`).
     - Confirm button: `if (busy) "Submitting…" else "Submit lost report"` (disabled when `busy`, destructive/error tint).
   - On success: close dialog and show `ElmsBanner(Success)` with `"${title} was reported lost. Library staff have been notified."` (replacing current `ElmsBannerTone.Info` `"Lost book report submitted."`).

---

### 4. Clearance Schedule & Standing (`CLR-02`, D-08, D-13–D-15)

#### Exact Server Payload (`clearance.controller.ts:15`, `clearance.service.ts:254-263`, `clearance-schedule.service.ts:28-35`) [VERIFIED]
```json
{
  "student": { "userId": 7, "schoolId": "02000123456", "name": "Ana Santos", "program": "BSIT", "section": "3A", "accountStatus": "Active" },
  "status": "Not Cleared",
  "computedStatus": "Not Cleared",
  "reason": "1 unreturned book; PHP 25.50 unpaid overdue fines",
  "checkedAt": "2026-12-09T10:00:00.000Z",
  "summary": {
    "activeLoans": 1,
    "unpaidOverdueFines": 25.5,
    "unpaidReplacementCharges": 450.0,
    "totalOutstanding": 475.5,
    "blockCount": 3
  },
  "loans": [
    { "transactionId": 11, "title": "Clean Code", "accessionNumber": "ACC-0011", "status": "Overdue", "borrowedAt": "2026-11-01T01:00:00.000Z", "dueAt": "2026-11-08T09:00:00.000Z", "overdueHours": 14, "currentFine": 25.5 }
  ],
  "fines": [
    { "fineId": 3, "transactionId": 11, "title": "Clean Code", "amount": 25.5, "basis": "Daily", "overdueUnits": 3, "rate": 8.5, "appliedAt": "2026-11-09T09:00:00.000Z", "notes": null }
  ],
  "lostBooks": [
    { "lostBookReportId": 4, "transactionId": 12, "titleId": 8, "title": "Refactoring", "status": "Confirmed", "chargeResolution": "Book Price", "resolutionReason": null, "quotationId": null, "quotedAmount": null, "titlePrice": 450.0, "replacementCharge": 450.0, "paymentStatus": "Unpaid", "reportedAt": "2026-11-10T01:00:00.000Z", "verifiedAt": "2026-11-11T02:00:00.000Z" }
  ],
  "activeOverride": { "overrideId": 2, "status": "Cleared", "reason": "Graduating review", "appliedAt": "2026-11-12T04:00:00.000Z", "expiresAt": null, "appliedBy": "Maria Cruz" },
  "schedule": {
    "termId": -5,
    "academicYear": "2026-2027",
    "termName": "1st Semester",
    "deadlineAt": "2026-12-18T09:00:00.000Z",
    "version": 0,
    "group": "BSIT",
    "selected": { "id": 9, "group": "BSIT", "startsAt": "2026-12-14T00:00:00.000Z", "endsAt": "2026-12-18T09:00:00.000Z", "version": 1, "status": "Upcoming" },
    "windows": [
      { "id": 9, "group": "BSIT", "startsAt": "2026-12-14T00:00:00.000Z", "endsAt": "2026-12-18T09:00:00.000Z", "version": 1, "status": "Upcoming" }
    ]
  }
}
```
Note for **Faculty** (`clearance-schedule.service.ts:29`): `clearanceScheduleService.mine()` returns `null` for non-`Student` roles, so `schedule` is `null` for Faculty! `ClearanceCalendar` renders `"Your current library requirements are listed below."` when `schedule == null`.

#### DTO & Domain Model Upgrades (`ClearanceDtos.kt`, `LibraryModels.kt`, `ClearanceSchedule.kt`, `DashboardListsRepository.kt`)
1. **`ClearanceSummaryDto.unpaidOverdueFines`**: Change `Int?` → **`Double?`** (`ClearanceDtos.kt:40`). Change `ClearanceStanding.unpaidOverdueFines` `Int` → **`Double`** (`LibraryModels.kt:280`). Fallback: `summary?.unpaidOverdueFines ?: fines.orEmpty().sumOf { it.amount ?: 0.0 }`.
2. **`ClearanceScheduleDto` + `ClearanceWindowDto`**:
   - Add `val group: String? = null`, `val windows: List<ClearanceWindowDto>? = null`, `val selected: ClearanceWindowDto? = null`, `val version: Int? = null`.
   - New `ClearanceWindowDto(val id: Long? = null, val group: String? = null, val startsAt: String? = null, val endsAt: String? = null, val version: Int? = null, val status: String? = null)` (with snake_case `alternate` annotations just in case).
   - Domain models: `ClearanceSchedule(group: String?, deadlineAt: String?, windows: List<ClearanceWindow>)` and `ClearanceWindow(id: Long, group: String?, startsAt: String, endsAt: String)` + pure helper `clearanceWindowStatus(window, now: Instant): ClearanceWindowStatus` (`Upcoming` if `now < startsAt`, `Closed` if `now >= endsAt`, else `Open`, matching `ClearanceCalendar.tsx:15` and `clearance-schedule.rules.ts:9-11`).
3. **`ClearanceFineDto` & `ClearanceFineItem`**:
   - Add `overdueUnits: Double? = null` (`@SerializedName("overdue_units", alternate = ["overdueUnits"])`), `rate: Double? = null`, `notes: String? = null`.
   - Web charge row subtitle (`StudentClearancePage.tsx:99-100`):
     - Title: `if (fine.basis.equals("Manual", ignoreCase = true)) "Library infraction · ${fine.title}" else "Overdue fine · ${fine.title}"`
     - Subtitle: `if (fine.basis.equals("Manual", ignoreCase = true)) (fine.notes ?: "Documented library infraction") else "${formatUnits(fine.overdueUnits)} ${fine.basis.lowercase()} units at ₱${"%.2f".format(fine.rate)}"`
4. **`ClearanceLostBookDto` & `ClearanceLostBookItem`**:
   - Add `@SerializedName(value = "verified_at", alternate = ["verifiedAt"]) val verifiedAt: String? = null`.
   - Fix `DashboardListsRepository.kt:555-559` filter to include BOTH `"Quoted"` and `"Book Price"` (case-insensitive):
     ```kotlin
     val resolution = lostBookResolution(it)
     it.status.equals("Confirmed", ignoreCase = true) &&
         (resolution.equals("Quoted", ignoreCase = true) || resolution.equals("Book Price", ignoreCase = true)) &&
         it.paymentStatus.equals("Unpaid", ignoreCase = true)
     ```
   - Web row text (`StudentClearancePage.tsx:108-109`): `"Lost-book replacement · ${item.title}"` + `"Confirmed ${formatDateTimeOrDate(item.verifiedAt)}"`.
5. **`ClearanceLoanItem`**:
   - Add `transactionId: Int = 0`, `accessionNumber: String? = null`, `overdueHours: Int = 0`.
   - Web row (`StudentClearancePage.tsx:69-72`): title, subtitle `loan.accessionNumber ?: "Transaction ${loan.transactionId}"`, `"Due ${formatDateTimeOrDate(loan.dueAt)}"`, `"${loan.overdueHours} hours"`, `StatusBadge(loan.status)`.
6. **`ClearanceOverride`**:
   - Replace `activeOverrideReason: String?` with `activeOverride: ClearanceOverride?` (`status: String`, `reason: String`, `appliedBy: String`, `appliedAt: String?`, `expiresAt: String?`) so `ClearanceScreen` renders the dedicated authorized-override `ElmsSectionCard` (`"Authorized override: ${override.status}"`, `override.reason`, `"Applied by ${override.appliedBy} · ${formatDateTimeOrDate(override.appliedAt)}"`, matching `StudentClearancePage.tsx:50`).
7. **`ClearanceScreen` alignment (`D-05`, `D-08`, `D-13`–`D-15`)**:
   - Accept navigation callbacks `onViewActiveLoans: () -> Unit = {}` and `onViewFines: () -> Unit = {}` (wired in `DashboardScreen.kt:723-725` to `DashboardRoute.BorrowingHistory.route` and `DashboardRoute.Fines.route`).
   - Status hero: always brand-blue (`MaterialTheme.colorScheme.primary`), badge with `Lucide.BadgeCheck` + `AccentYellow` tint (`"Approved by override"` / `"Requirements complete"` / `"Clearance overdue"` / `"Requirements to complete"`), exact headline, reason, and `"Checked ${formatDateTimeOrDate(standing.checkedAt)}"`!
   - Directly below hero: `"Your clearance schedule"` `ElmsSectionCard` (replacing the old top `ElmsBanner`).
   - 3 stat cards: `"Unreturned books"` (`standing.activeLoans`), `"Outstanding fines"` (`"₱${"%.2f".format(standing.unpaidOverdueFines)}"`), `"Lost-book charges"` (`"₱${"%.2f".format(standing.unpaidReplacementCharges)}"`).
   - `"Unreturned books"` card header shows `"View active loans"` link when `standing.loans.isNotEmpty()`.
   - `"Outstanding charges"` card header shows `"View fines"` link when `hasUnpaidCharges`, lists unpaid fines + confirmed unpaid `Quoted`/`Book Price` lost-book charges, and renders the `"Total outstanding"` brand-blue footer bar with `"₱${"%.2f".format(standing.totalOutstanding)}"`.
   - Update `ClearanceScheduleTest.kt:24`: web's empty-windows copy is `"No clearance schedule has been set for your group."` (was `"No schedule yet for clearance day."`).

---

## Architecture Patterns

### System Architecture Diagram

```
[BookCatalogScreen] ──(CalendarDays icon, schedule=true)──┐
                                                          ▼
[BookDetailScreen] ──► [ScheduleBorrowingSection] ──► [CatalogRepository] ──► GET /borrowing-schedules/dates
        │                       │                            │             ──► GET /borrowing-schedules
        │                       │ (Review -> Confirm dialog, │             ──► POST /borrowing-schedules
        │                       │  UUID clientRequestId)     │
        │                       └────────────────────────────┴──(on success: ElmsBanner + "View requests & reservations")
        ▼
[ReserveBookScreen] ──(parallel load on open & pull-to-refresh)──► [CatalogRepository]
        │                                                               ├──► GET /borrowing-schedules (borrowingSchedulesError)
        │                                                               └──► GET /reservations        (reservationsError)
        ├──► [BorrowingSchedulesSection] ──(Cancel dialog)──► PUT /borrowing-schedules/{id}/cancel ──► reloadAfterWrite
        └──► [RequestsList (Active/History)] ──(Cancel dialog)──► PUT /reservations/{id}/cancel   ──► reloadAfterWrite
                                             ──(View location)──► DashboardRoute.BookLocation/{titleId}

[BorrowingHistoryScreen] ──("Report as lost" -> ReportLostDialog)──► [DashboardListsRepository]
                                                                          ├──► POST /clearance/lost-books/{id}/report
                                                                          ├──► Optimistic row.lostReportStatus = "Pending"
                                                                          └──► reloadAfterWrite(history, clearance, myBooks)

[ClearanceScreen] ──► [DashboardListsRepository.loadClearance()] ──► GET /clearance/me
        ├──► Status Hero (primary brand blue + Checked timestamp)
        ├──► ClearanceCalendarCard (schedule.group + windows[Upcoming|Open|Closed])
        ├──► 3 StatCards (activeLoans, PHP unpaidOverdueFines, PHP unpaidReplacementCharges)
        ├──► Unreturned Books ("View active loans" ──► BorrowingHistory)
        └──► Outstanding Charges ("View fines" ──► Fines) + Total outstanding footer
```

### Repository State Placement Recommendation (Claude's Discretion)

Place **borrowing schedules state and methods in `CatalogRepository`** (right beside `reservations` and `reservationsError`), exposed through the `LibraryRepository` facade:
- `val borrowingSchedules = mutableStateListOf<BorrowingSchedule>()`
- `var borrowingSchedulesError by mutableStateOf<String?>(null) private set`
- `var cartOutstandingBalance by mutableStateOf<Double?>(null) private set`
- Methods:
  - `suspend fun loadBorrowingScheduleDates(): BorrowingScheduleDates` (stateless read for `ScheduleBorrowingSection`, like `preflightRenewal`)
  - `suspend fun loadBorrowingSchedules()` (`auth.tracked`, sets `borrowingSchedulesError`)
  - `suspend fun createBorrowingSchedule(titleId: String, pickupDate: String, clientRequestId: String): BorrowingSchedule` (reloads `borrowingSchedules` via `reloadAfterWrite`)
  - `suspend fun cancelBorrowingSchedule(scheduleId: String): BorrowingSchedule` (updates list optimistically + reloads `borrowingSchedules` via `reloadAfterWrite`)
- **Why `CatalogRepository`:** `CatalogRepository` already owns `reservations`, `reservationsError`, `syncCartWithServer()`, and `cancelReservation()`, and `LogoutClearsStateTest` already scans `repo.catalog` by reflection (`LogoutClearsStateTest.kt:31`). Clearing `borrowingSchedules.clear()`, `borrowingSchedulesError = null`, and `cartOutstandingBalance = null` in `CatalogRepository.clear()` keeps `LogoutClearsStateTest` automatically enforcing zero cross-account leaks!
- Also add `{ catalog.loadBorrowingSchedules() }` to `LibraryRepository.refreshStudentData()` (or load on `ReserveBookScreen` + `ScheduleBorrowingSection` open — adding it to `refreshStudentData()` is optional; note `RefreshStudentDataTest` may assert exact startup load count, so **check `RefreshStudentDataTest.kt` before editing `refreshStudentData()`**! Loading on `ReserveBookScreen` open + `ScheduleBorrowingSection` open matches the web, where `BorrowingSchedules` and `ScheduleBorrowingForm` fetch `/api/v1/borrowing-schedules` on mount, without adding an extra startup call or breaking existing startup-count tests).

### Navigation Contract Updates (`DashboardRoute.kt`, `DashboardScreen.kt`)

- `DashboardRoute.BookDetail`: extend with optional query parameter:
  ```kotlin
  object BookDetail : DashboardRoute("book_detail/{bookId}?schedule={schedule}") {
      fun create(bookId: String, scheduleOnOpen: Boolean = false) =
          if (scheduleOnOpen) "book_detail/$bookId?schedule=true" else "book_detail/$bookId"
  }
  ```
  Define `navArgument("schedule") { type = NavType.BoolType; defaultValue = false }` in `DashboardScreen.kt:620-634`. All existing `BookDetail.create(id)` callers continue working unchanged!
- `BookCatalogScreen`: add optional `onScheduleClick: (String) -> Unit = {}` callback (keeps all existing previews compiling cleanly), add `Lucide.CalendarDays` icon button on both list rows and `BookCatalogGridTile` when `book.totalCopies > 0`, disabled when `libraryClosed || hasUnpaidFines`.
- `BookDetailScreen`: add optional `scheduleOnOpen: Boolean = false` and `onViewReservations: () -> Unit = {}` parameters.
- `ReserveBookScreen`: add optional `onViewLocation: (titleId: String) -> Unit = {}` parameter.
- `ClearanceScreen`: add optional `onViewActiveLoans: () -> Unit = {}` and `onViewFines: () -> Unit = {}` parameters.

### Pattern: Pure State Reducers + Thin Composable Dialogs (from Phase 11 `RenewLoanDialog.kt`)

Follow the exact pattern proven in `app/src/main/java/dashboard/history/RenewLoanDialog.kt:33-135` [VERIFIED]:
- Put all state transitions (`ScheduleFormState`, `ReportLostState`, `CancelActionState`), date-guard rules, and error mapping into `internal` pure/suspend functions outside `@Composable`.
- Keep `clientRequestId` in `rememberSaveable(titleId, selectedDate)` (or keyed pair `(titleId, date) -> UUID` in `rememberSaveable`), resetting only when `(titleId, date)` changes so retries reuse the same UUID (`D-03`).
- Every composable dialog takes `busy` and sets `onDismissRequest = { if (!busy) onDismiss() }`.
- Every `try-catch` explicitly rethrows `CancellationException`.

### Anti-Patterns to Avoid
- **Never dismiss a mutation dialog before `await` finishes:** Causes silent failures (`ReserveBookScreen.kt:83-86` bug) and loses retry context (`BorrowingHistoryScreen.kt:184` bug).
- **Never use `runCatching` in coroutine code without rethrowing `CancellationException`:** `runCatching` catches `CancellationException` and converts coroutine cancellation into fake UI error banners (WR-04).
- **Never put `clientRequestId` in `LibraryRepository` or `SessionStorage`:** Keep it scoped to the scheduling form's `rememberSaveable` state (just like `RenewLoanDialog`'s `requestKey`), keyed by `(titleId, date)`.
- **Never parse server ISO timestamps with `Instant.parse()` alone:** Use `OffsetDateTime.parse(raw).toInstant()` (like `ClearanceSchedule.kt:14-18`) so both `...Z` and `...+08:00` work on API 26+.
- **Never write raw hex colors or `PrimaryBlue*`/`Brand*` aliases in new/edited screens:** Use `MaterialTheme.colorScheme.*` or `Color.kt` tokens (`StiBrandBlue`, `AccentYellow`, `WarningOrange`, `ErrorRed`, `SuccessGreen`).

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Post-write list refresh safety | Ad-hoc `try/catch` around reloads | `reloadAfterWrite { ... }` (`data/RepositoryHelpers.kt:31`) | Preserves `CancellationException`, guarantees a failed reload never reports an accepted write as failed |
| Account-switch / sign-out race protection | Manual `if (session.isAuthenticated)` checks after awaits | `auth.tracked(fetch = ..., setError = ..., fallback = ...) { ... }` | Synchronizes under `sessionWriteLock` and drops stale replies from prior accounts |
| Error message sanitization | Raw `error.message` in banners | `userFacingMessage(error, fallback)` (`ui/feedback/UserFacingErrors.kt:23`) | Strips stack traces, SQL, tokens, and internal 5xx text; maps known server codes |
| Pull-to-refresh & banners & cards | Custom M3 wrappers | `ElmsPullRefresh`, `ElmsSectionCard`, `ElmsPillTab`, `ElmsBanner`, `ElmsEmptyState`, `ElmsLoadingBlock`, `StatusBadge`, `PortalButton`, `StatCard` (`components/PortalUi.kt`) | Ensures dark-mode support, 48dp touch targets, and visual consistency |
| Book cover image + initials fallback | Raw `AsyncImage` | `BookCoverPlaceholder` (`dashboard/components/DashboardComponents.kt`) | Handles Coil loading + fallback initials + sizing consistently |
| Fake HTTP server for JVM unit tests | Mockito / hand-rolled `LibraryApi` subclasses | `ApiClient.apiOverride = routedLibraryApi(...)` (`support/TestDoubles.kt:94`) | Exercises real Retrofit + Gson + `ApiClient.authInterceptor` + `ApiClient.unwrap` with zero network I/O |

---

## Common Pitfalls

### Pitfall 1: Gson `JsonSyntaxException` on Fractional `unpaidOverdueFines`
**What goes wrong:** `ClearanceSummaryDto.unpaidOverdueFines` is currently `Int?` (`ClearanceDtos.kt:40`). If a student has `25.5` PHP in overdue fines, Gson throws `NumberFormatException: Expected an int but was 25.5` and the entire `ClearanceScreen` fails to load!
**Why it happens:** Early Android DTO assumed `unpaidOverdueFines` was an item count, whereas `clearance.service.ts:232,257` sums `fine_amount` in PHP pesos.
**How to avoid:** Change both `ClearanceSummaryDto.unpaidOverdueFines` and `ClearanceStanding.unpaidOverdueFines` to `Double?` / `Double`, format with `"₱${"%.2f".format(standing.unpaidOverdueFines)}"`, and add a fractional-peso test (`25.5`) to `ClearanceDtoParsingTest.kt`.
**Warning signs:** `ClearanceScreen` showing `"Unable to load your clearance status."` only for accounts with decimal fines.

### Pitfall 2: `Instant.parse` Failing on `+08:00` Offsets or 10-Char Dates
**What goes wrong:** `LibraryDates.kt:40` calls `Instant.parse(raw.trim())`, which throws `DateTimeParseException` on ISO strings with offsets (`2026-12-10T17:00:00+08:00`) or plain dates (`2026-12-10`). Meanwhile `CatalogRepository.kt:230-232` slices `reservedAt` and `pickupDeadline` to 10 chars, erasing the time.
**How to avoid:** Add a `parseServerInstant(raw: String): Instant?` helper using `OffsetDateTime.parse(it).toInstant()` (falling back to `Instant.parse`), and a `formatDateTimeOrDate(raw: String)` helper that formats timestamps in `Asia/Manila` (`"MMM d, yyyy, h:mm a"` or `"MMM d, yyyy h:mm a"`) and falls back gracefully to `formatDateMedium` for date-only strings. Preserve full ISO strings on `Reservation.dateReserved`, `Reservation.pickupDeadline`, `Reservation.waitingExpiresAt`, `ReservationEvent.at`, `ClearanceStanding.checkedAt`, `ClearanceLoanItem.dueAt`, `ClearanceLostBookItem.verifiedAt`, and `ClearanceOverride.appliedAt`.

### Pitfall 3: `LogoutClearsStateTest` Reflection Guard Failing on New State Fields
**What goes wrong:** `LogoutClearsStateTest` scans every `MutableState` and `SnapshotStateList` field across `repo`, `repo.auth`, `repo.profileRepository`, `repo.printing`, `repo.lists`, `repo.catalog`, `repo.push` (`LogoutClearsStateTest.kt:31-50`). Any newly added state field (e.g., `borrowingSchedules`, `borrowingSchedulesError`, `cartOutstandingBalance`) not reset in `clear()` immediately fails `logoutResetsEveryStateFieldAndList` and `serverSessionEndResetsEverythingAndKeepsTheReason`.
**How to avoid:** Always clear every new state property inside `CatalogRepository.clear()` / `DashboardListsRepository.clear()` in the same commit that introduces the field, and run `LogoutClearsStateTest` right away.

### Pitfall 4: Optimistic `Pending` Mutation Racing with Sign-Out or Background Reload
**What goes wrong:** Setting `borrowingHistory[idx] = ...copy(lostReportStatus = "Pending")` after `reportLostBook()` returns could mutate state for the wrong account if the user signed out while the POST was in flight, or fail if called off the main snapshot thread without synchronizing.
**How to avoid:** Capture `val accountId = auth.session.accountId` before the POST; after `ApiClient.unwrap(...)` succeeds, check `auth.session.isStillSignedInAs(accountId)` before applying the optimistic update, then call `reloadAfterWrite` for `loadBorrowingHistory`, `loadClearance`, and `loadMyBooks` (each already guarded by `auth.tracked`).

### Pitfall 5: `BookDetailScreen` Opening with `scheduleOnOpen = true` While `libraryClosed` or `hasUnpaidFines`
**What goes wrong:** `BookOverview.tsx:255` and `BookCatalog.tsx:205` guard `scheduleOnOpen` so the form does not expand if the library is closed or the patron has unpaid fines.
**How to avoid:** Compute `val scheduleBlocked = libraryClosed || hasUnpaidFines` and initialize `var scheduling by rememberSaveable(bookId, scheduleOnOpen) { mutableStateOf(scheduleOnOpen && !scheduleBlocked) }`. If blocked, render the disabled `"Schedule borrowing"` button with the inline reason (`"Library is currently closed"` or `"Settle unpaid fines before scheduling"`).

### Pitfall 6: `ElmsBannerTone` Lacks a `Warning` Tone Today
**What goes wrong:** `PortalUi.kt:382` defines `enum class ElmsBannerTone { Error, Success, Info }`—there is no `Warning` tone yet, whereas `ScheduleBorrowingForm` (duplicate / limit-reached banners) and `ReportLostDialog` use warning banners!
**How to avoid:** Add `Warning` to `ElmsBannerTone` in `PortalUi.kt` using `WarningOrange` (or `WarningOrange.copy(alpha = 0.12f)` background + legible ink in both light and dark themes — verify contrast in dark mode!). Never use `StiYellow` as a warning text color on white (poor contrast; `sti-design-system/SKILL.md:48`: "Yellow is brand chrome, not a status colour. Use `WarningOrange` for warnings.").

### Pitfall 7: Existing Unit Tests That Pin Old Copy or Signatures
**What goes wrong:** Existing tests in `app/src/test/` may fail when DTOs/models/copy change:
- `ClearanceScheduleTest.kt:24` asserts `"No schedule yet for clearance day."` → must update to `"No clearance schedule has been set for your group."` (D-14).
- `WebParityTop5Test.kt:209` (`onlyQuotedUnpaidConfirmedLossesAreCharges`) tests `ClearanceLostBookDto` filtering → update/extend to verify `"Book Price"` is ALSO included alongside `"Quoted"` (D-08)!
- `ClearanceDtoParsingTest.kt:27,67` sets `"unpaidOverdueFines": 0` → still parses cleanly as `Double`, add a decimal test (`25.5`).
- `PreviewScaffold.kt:233` constructs `ClearanceStanding(..., unpaidOverdueFines = 0, ...)` → update `0` → `0.0` (and seed sample clearance `windows` and `borrowingSchedules` for emulator visual verification!).
- `RefreshStudentDataTest.kt` → check before modifying `LibraryRepository.refreshStudentData()` (recommended: keep `refreshStudentData()` load list unchanged and load `borrowingSchedules` on `ReserveBookScreen` & `ScheduleBorrowingSection` open).

---

## Code Examples

### 1. Borrowing Schedule DTOs & Retrofit Routes (`LibraryDtos.kt`, `LibraryApi.kt`)
```kotlin
// Source: StiOrmocLibrary/apps/api/src/modules/reservations/borrowing-schedule.routes.ts:11-14
//         StiOrmocLibrary/apps/api/src/modules/reservations/borrowing-schedule.service.ts:52-87
data class BorrowingScheduleDatesDto(
    val available: Boolean? = null,
    val dates: List<String>? = null,
    val semesterEnd: String? = null,
)

data class BorrowingScheduleDto(
    val scheduleId: Int? = null,
    val titleId: Int? = null,
    val title: String? = null,
    val pickupDate: String? = null,
    val status: String? = null,
    val reservationId: Int? = null,
    val reason: String? = null,
)

data class CreateBorrowingScheduleRequest(
    val titleId: Int,
    val pickupDate: String,
    val clientRequestId: String,
)

// In LibraryApi.kt:
@GET("api/v1/borrowing-schedules/dates")
suspend fun borrowingScheduleDates(): Response<ApiEnvelope<BorrowingScheduleDatesDto>>

@GET("api/v1/borrowing-schedules")
suspend fun borrowingSchedules(): Response<ApiEnvelope<List<BorrowingScheduleDto>>>

@POST("api/v1/borrowing-schedules")
suspend fun createBorrowingSchedule(
    @Body body: CreateBorrowingScheduleRequest,
): Response<ApiEnvelope<BorrowingScheduleDto>>

@PUT("api/v1/borrowing-schedules/{scheduleId}/cancel")
suspend fun cancelBorrowingSchedule(
    @Path("scheduleId") scheduleId: Int,
): Response<ApiEnvelope<BorrowingScheduleDto>>
```

### 2. Clearance Window DTO & Live Status Calculation (`ClearanceDtos.kt`, `ClearanceSchedule.kt`)
```kotlin
// Source: StiOrmocLibrary/apps/web/src/features/clearance/ClearanceCalendar.tsx:14-17
//         StiOrmocLibrary/apps/api/src/modules/clearance/clearance-schedule.rules.ts:9-11
data class ClearanceWindowDto(
    val id: Long? = null,
    val group: String? = null,
    @SerializedName(value = "startsAt", alternate = ["starts_at"])
    val startsAt: String? = null,
    @SerializedName(value = "endsAt", alternate = ["ends_at"])
    val endsAt: String? = null,
    val version: Int? = null,
    val status: String? = null,
)

enum class ClearanceWindowStatus(val label: String) {
    Upcoming("Upcoming"),
    Open("Open"),
    Closed("Closed"),
}

fun clearanceWindowStatus(startsAt: String, endsAt: String, now: Instant = Instant.now()): ClearanceWindowStatus {
    val start = parseServerInstant(startsAt) ?: return ClearanceWindowStatus.Upcoming
    val end = parseServerInstant(endsAt) ?: return ClearanceWindowStatus.Upcoming
    return when {
        now.isBefore(start) -> ClearanceWindowStatus.Upcoming
        !now.isBefore(end) -> ClearanceWindowStatus.Closed
        else -> ClearanceWindowStatus.Open
    }
}
```

### 3. `clientRequestId` Reuse Pattern (`ScheduleBorrowingSection.kt`, mirroring `RenewLoanDialog.kt`)
```kotlin
// Source: StiOrmocLibrary/apps/web/src/features/reservations/ScheduleBorrowingForm.tsx:29,71-73
// Key generated once per (titleId, date) and reused on every retry; never stored in repository or SessionStore.
var keyDate by rememberSaveable(titleId) { mutableStateOf("") }
var keyValue by rememberSaveable(titleId) { mutableStateOf("") }

fun requestIdFor(date: String): String {
    if (keyDate != date || keyValue.isBlank()) {
        keyDate = date
        keyValue = UUID.randomUUID().toString()
    }
    return keyValue
}
```

---

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Authenticated `GET /api/v1/borrowing-schedules/dates` on production returns `{ available: true, dates: [...] }` (unauthenticated probes hit global `authenticateJwt` middleware at `app.js:119`; corroborated via live `/api/health` `databaseSchema.ready: true` and live Vercel web bundle containing `borrowing-schedule-api`). | Production Route Audit | Low — if `borrowing_schedules` is ever disabled or returns `available: false`, `ScheduleBorrowingForm` cleanly displays `"Scheduled borrowing is not available yet."` (D-12) without crashing or breaking other features. |
| A2 | `BorrowingSchedules.tsx:138` dialog confirm button copy (`"Confirm cancellation"`) is preferred over `14-CONTEXT.md` D-10's passing summary (`"Cancel schedule"`) per D-00's word-for-word web rule. | Exact API & Copy Contracts | Very low — cosmetic button label only; both are clear, and matching the web verbatim aligns with D-00. |

---

## Open Questions

1. **Schedule-cancel dialog confirm button text (`Confirm cancellation` vs `Cancel schedule`):**
   - What we know: `BorrowingSchedules.tsx:106` uses `"Cancel schedule"` on the card button, and `BorrowingSchedules.tsx:138` uses `"Confirm cancellation"` on the dialog danger button; D-10 briefly summarized it as `"Cancel schedule"`.
   - Recommendation: Use `"Cancel schedule"` on the card button and `"Confirm cancellation"` in the dialog per D-00 (word-for-word web copy).
2. **`BookCatalogScreen` calendar icon placement on compact 2-column grid tiles (`BookCatalogGridTile`):**
   - What we know: `BookCatalogScreen` supports both List (`ElmsListRow`) and 2-column Grid (`BookCatalogGridTile`) modes (`CatalogViewToggle.kt:93-126`). Both need the `Lucide.CalendarDays` shortcut (min `48.dp` touch target) without crowding the status badge.
   - Recommendation: In List mode, place the `48.dp` calendar icon button beside the `StatusBadge` in `trailing`. In Grid mode, place `StatusBadge` and the `48.dp` calendar icon button in a bottom `Row(Arrangement.SpaceBetween, Alignment.CenterVertically)` inside `BookCatalogGridTile`.

---

## Environment Availability

Verified on 2026-12-09 via tool probes:

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| OpenJDK (`java`) | Gradle build & JVM unit tests | ✓ | Temurin 25.0.4.1 LTS | — |
| Gradle Wrapper (`gradlew.bat`) | `:app:testDebugUnitTest`, `:app:testReleaseUnitTest`, `:app:installDebug` | ✓ | Gradle 9.9.0 / AGP 9.0.1 | — |
| Android Debug Bridge (`adb.exe`) | Emulator visual verification (`PreviewActivity`) | ✓ | 1.0.41 | — |
| Android Emulator (`emulator.exe`) | Light/dark/1.3x font scale captures | ✓ | AVDs: `Pixel_5`, `Sti_Api26` | — |
| `graphify` CLI | Post-edit knowledge graph update (`CLAUDE.md`) | ✓ | Installed at `C:\Users\Ethan\.local\bin\graphify.exe` | — |
| Read-only web/backend repo | Canonical web & API source | ✓ | `C:\Users\Ethan\Documents\github\StiOrmocLibrary` (`main` @ `34dac1a`) | `gh api` |

**Missing dependencies with no fallback:** None.

---

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit `4.13.2` (JVM host unit tests; no Robolectric needed—pure Kotlin + OkHttp/Retrofit `routedLibraryApi` seam) |
| Config file | `app/build.gradle.kts` (release host tests enabled via `androidComponents.beforeVariants`) |
| Fake API seam | `ApiClient.apiOverride = routedLibraryApi(onRequest = ..., reply = ...)` + `FakeSessionStore` (`app/src/test/java/com/example/stismartlib/support/TestDoubles.kt`) |
| Quick run command | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.stismartlib.<TestClass>" --console=plain` |
| Full suite command | `.\gradlew.bat :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` |
| Verified baseline timing | ~32s cold daemon, faster warm with Gradle configuration cache (`LogoutClearsStateTest` passed 2026-12-09) |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|--------------|
| **BRW-01** | `GET /borrowing-schedules/dates` parsing (`available: true/false`, empty dates, `semesterEnd`); `POST /borrowing-schedules` payload (`titleId`, `pickupDate`, `clientRequestId`); UUID reuse on retry & regeneration on date change; `MAX_PENDING_SCHEDULES = 2` & duplicate title guard; `computeLibraryClosedNow` & `hasUnpaidFines` guards; `REQUEST_KEY_REUSED` / `SCHEDULE_LIMIT_REACHED` / `LIBRARY_CLOSED_VIEW_ONLY` error handling | unit (fake API) | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.stismartlib.BorrowingScheduleContractTest" --console=plain` | ❌ Wave 0 |
| **BRW-02** | `GET /borrowing-schedules` DTO parsing & filtering (`prepared` hidden, `scheduled`/`unfulfilled`/`cancelled` shown); `PUT /borrowing-schedules/{id}/cancel` idempotency, surfaced errors, `reloadAfterWrite`, late-reply `auth.tracked` guard, `pickupDateLabel` formatting; `scheduledPickupDate` rendered on prepared reservations | unit (fake API) | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.stismartlib.BorrowingScheduleContractTest" --console=plain` | ❌ Wave 0 |
| **BRW-03** | `GET /reservations` parsing (`coverImagePath`, `scheduledPickupDate`, `waitingExpiresAt`, `pickupDeadline` time, `events`, `barcode`, `queuePosition`); Active vs History filtering; `PUT /reservations/{id}/cancel` surfaced error handling (no silent swallow) + `reloadAfterWrite`; parallel load of schedules + reservations with independent errors | unit (fake API) | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.stismartlib.ReservationsParityTest" --console=plain` | ❌ Wave 0 |
| **CLR-01** | `POST /clearance/lost-books/{id}/report` optimistic `"Pending"` row update, `reloadAfterWrite` of borrowing history + clearance + My Books (failed reload never reports write as failed), late-reply sign-out guard, `ReportLostState` busy/retry/error copy, `CancellationException` rethrow; `Quoted` + `Book Price` filter on Clearance | unit (fake API) | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.stismartlib.LostBookReportContractTest" --console=plain` | ❌ Wave 0 |
| **CLR-02** | `ClearanceSummaryDto.unpaidOverdueFines` fractional `Double` parsing (`25.5`); `ClearanceScheduleDto` `group` + `windows[]` parsing; `clearanceWindowStatus` (`Upcoming`/`Open`/`Closed`); fallback copy (`null` schedule, empty `windows`, `deadlineAt` only); `ClearanceLoanItem` (`accessionNumber`, `overdueHours`) & `ClearanceOverride` (`appliedBy`, `appliedAt`) | unit (fake API) | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.stismartlib.ClearanceDtoParsingTest" --tests "com.example.stismartlib.ClearanceScheduleTest" --tests "com.example.stismartlib.WebParityTop5Test" --console=plain` | ✅ (extend existing) |
| **Core Value / D-00a** | Logout and server session end clear all new Compose state fields (`borrowingSchedules`, `borrowingSchedulesError`, `cartOutstandingBalance`) | unit (reflection) | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.stismartlib.LogoutClearsStateTest" --console=plain` | ✅ |
| **Visual / D-16** | Light, dark (`darkTheme = true`), and `font_scale = 1.3` visual check on `Pixel_5` emulator via `PreviewActivity` for `BookCatalogScreen`, `BookDetailScreen` (schedule expanded), `ReserveBookScreen` (scheduled borrowing + active/history), `BorrowingHistoryScreen` (`ReportLostDialog`), and `ClearanceScreen` (`ClearanceCalendar` + charges + footer) | manual-emulator (`PreviewActivity` — zero production mutations) | `.\gradlew.bat :app:installDebug --console=plain` + `adb shell am start -n com.example.stismartlib/androidx.compose.ui.tooling.PreviewActivity -e composable ...` | ✅ (`ScreenPreviews.kt`, add Phase 14 light/dark previews) |

### Sampling Rate
- **Per task commit:** Targeted `:app:testDebugUnitTest --tests "..."` + `LogoutClearsStateTest`
- **Per wave merge:** Full `:app:testDebugUnitTest :app:testReleaseUnitTest --console=plain`
- **Phase gate:** Full unit suite green (debug + release), `graphify update .` run, and emulator light/dark/1.3x visual verification screenshots inspected with `read_file` + app data cleared on emulator before `/gsd-verify-work`. **Zero mutations ever sent to production (D-00b).**

### Wave 0 Gaps
- [ ] `app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt` — covers `BRW-01`, `BRW-02` (dates, create, UUID reuse, duplicate/limit guards, `computeLibraryClosedNow`, cancel, `reloadAfterWrite`, `auth.tracked` late reply, `pickupDateLabel`)
- [ ] `app/src/test/java/com/example/stismartlib/ReservationsParityTest.kt` — covers `BRW-03` (DTO parsing of new fields, Active/History filters, cancel error surfacing, parallel load independence)
- [ ] `app/src/test/java/com/example/stismartlib/LostBookReportContractTest.kt` — covers `CLR-01` (optimistic `Pending`, `reloadAfterWrite` of history/clearance/myBooks, retryable dialog state, `CancellationException` rethrow, `Quoted` + `Book Price` charge filtering)
- [ ] Extend `ClearanceDtoParsingTest.kt`, `ClearanceScheduleTest.kt`, and `WebParityTop5Test.kt` for `CLR-02` (`unpaidOverdueFines: Double`, multi-window `ClearanceCalendar`, `"Book Price"` resolution, updated empty-windows copy)

---

## Security Domain

`security_enforcement` is enabled (`security_asvs_level: 1`, `security_block_on: "high"` in `.planning/config.json:49-51`).

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|------------------|
| V2 Authentication | yes | Existing Bearer JWT + `ApiClient.authInterceptor` / `refreshInterceptor`; no new credentials handled; server session-ending codes (`JWT_INVALID`, `JWT_REQUIRED`, `ACCOUNT_ACCESS_REVOKED`, `ACCOUNT_DEACTIVATED`) still handled automatically by `ApiClient.unwrap`. |
| V3 Session Management | yes | `auth.tracked` account-ID guard on all loaders; `session.isStillSignedInAs(accountId)` before optimistic updates; `LogoutClearsStateTest` reflection gate proves every new repository state field (`borrowingSchedules`, `borrowingSchedulesError`, `cartOutstandingBalance`) clears on sign-out and session end. |
| V4 Access Control | yes | Student/Faculty routes only (`userReservationsV1Router`, `createBorrowingScheduleRouter`, `userClearanceV1Router`); staff-only `ConfirmLossDialog` / `/api/v1/admin/*` routes are strictly excluded from the app (D-05). |
| V5 Input Validation | yes | Only server-provided `dates` are selectable in `ScheduleBorrowingForm` (D-02); positive integer validation (`toIntOrNull()?.takeIf { it > 0 }`) before hitting path-param endpoints (`scheduleId`, `reservationId`, `transactionId`); `clientRequestId` is generated via `UUID.randomUUID()` matching server regex `/^[A-Za-z0-9_-]{16,64}$/`; all API error text passes through `userFacingMessage` / `sanitizeApiMessage`. |
| V6 Cryptography | no | Standard `UUID.randomUUID()` for idempotency keys only; no custom crypto. |

### Known Threat Patterns for Android / Compose / Retrofit Client

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Cross-account data leak from late async reply after sign-out / account switch | Information Disclosure | Route every loader through `auth.tracked`, guard optimistic writes with `isStillSignedInAs(accountId)`, clear all new state in `CatalogRepository.clear()`, verified by `LogoutClearsStateTest` + late-reply unit tests |
| Duplicate schedule creation on network timeout / retry | Tampering / Integrity | Reuse one `clientRequestId` UUID per `(titleId, date)` in `rememberSaveable` across retries (`POST /api/v1/borrowing-schedules`), mirroring Phase 11 `requestKey` |
| Accidental production data mutation during automated or manual verification | Integrity | All Phase 14 write tests use `ApiClient.apiOverride = routedLibraryApi(...)`; visual verification uses `PreviewActivity` with seeded `PreviewApp` (D-00b, Success Criterion 5) |
| Server internal error / stack trace leaked to UI | Information Disclosure | Every error banner uses `userFacingMessage(error, fallback)` (`UserFacingErrors.kt`), never raw `error.message` or HTTP bodies |

---

## Sources

### Primary (HIGH confidence)
- `C:\Users\Ethan\Documents\github\StiOrmocLibrary\apps\api\src\app.js` (lines 119, 161-175) — Express router mounts & middleware ordering
- `C:\Users\Ethan\Documents\github\StiOrmocLibrary\apps\api\src\modules\auth\jwt-auth.middleware.ts` (lines 33-52) & `auth.middleware.js` (lines 35-40) — Bearer-token CSRF bypass verification
- `C:\Users\Ethan\Documents\github\StiOrmocLibrary\apps\api\src\modules\reservations\borrowing-schedule.routes.ts`, `borrowing-schedule.service.ts`, `borrowing-schedule-calendar.ts` — borrowing schedule API & error contracts
- `C:\Users\Ethan\Documents\github\StiOrmocLibrary\apps\api\src\modules\reservations\reservations.routes.ts`, `reservation.service.ts`, `book-request.service.ts`, `book-request-events.ts` — reservations list & cancel contracts
- `C:\Users\Ethan\Documents\github\StiOrmocLibrary\apps\api\src\modules\clearance\clearance.routes.ts`, `clearance.controller.ts`, `clearance.service.ts`, `clearance-schedule.service.ts`, `clearance-schedule.rules.ts` — clearance standing, `unpaidOverdueFines` float verification, lost-book report, & multi-window schedule contracts
- `C:\Users\Ethan\Documents\github\StiOrmocLibrary\apps\web\src\features\reservations\{ScheduleBorrowingForm.tsx,BorrowingSchedules.tsx,StudentReservations.tsx,borrowing-schedule-api.ts,reservation-api.ts,types.ts}` — exact web copy, state machines, and API calls
- `C:\Users\Ethan\Documents\github\StiOrmocLibrary\apps\web\src\features\catalog\{BookOverview.tsx,BookCatalog.tsx,book-cart-api.ts}` — exact scheduling triggers, guards, and `cart-state` `outstandingBalance`
- `C:\Users\Ethan\Documents\github\StiOrmocLibrary\apps\web\src\features\circulation\{ReportLostDialog.tsx,BorrowingHistory.tsx}` — exact student lost-book report dialog & optimistic flow
- `C:\Users\Ethan\Documents\github\StiOrmocLibrary\apps\web\src\features\clearance\{StudentClearancePage.tsx,ClearanceCalendar.tsx,clearance-api.ts,types.ts}` — exact clearance calendar, links, hero, override card, and charge filter
- `C:\Users\Ethan\Documents\github\StiOrmocLibrary\apps\web\src\features\notifications\useLibraryOpenStatus.ts` & `apps\api\src\modules\notifications\library-schedule.service.ts` — exact `computeLibraryClosedNow` logic
- `C:\Users\Ethan\AndroidStudioProjects\STI ILMS` source files (`LibraryApi.kt`, `LibraryDtos.kt`, `ClearanceDtos.kt`, `LibraryModels.kt`, `ClearanceSchedule.kt`, `LibrarySchedule.kt`, `RepositoryHelpers.kt`, `CatalogRepository.kt`, `DashboardListsRepository.kt`, `LibraryRepository.kt`, `BookCatalogScreen.kt`, `BookDetailScreen.kt`, `ReserveBookScreen.kt`, `BorrowingHistoryScreen.kt`, `RenewLoanDialog.kt`, `ClearanceScreen.kt`, `DashboardScreen.kt`, `DashboardRoute.kt`, `PortalUi.kt`, `LibraryDates.kt`, `UserFacingErrors.kt`, `Color.kt`, `PreviewScaffold.kt`, `ScreenPreviews.kt`, `LogoutClearsStateTest.kt`, `TestDoubles.kt`, `ClearanceDtoParsingTest.kt`, `ClearanceScheduleTest.kt`, `WebParityTop5Test.kt`, `RenewalContractTest.kt`)
- Live read-only production HTTP probes against `https://sti-ormoc-smart-library.vercel.app/` (`/api/v1/*`, `/api/health`, deployed `/assets/*.js` chunks)

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — verified directly from `gradle/libs.versions.toml` and `app/build.gradle.kts`; zero new dependencies
- Architecture & API contracts: HIGH — verified directly from both `StiOrmocLibrary` `main` API/web source files and current Android source files with exact line ranges
- Production route probes: HIGH (with documented caveat A1) — unauthenticated probes + negative control proved global JWT middleware runs first; `/api/health` (`databaseSchema.ready: true`) and live Vercel JS chunks proved the current monorepo with all Phase 14 routes is deployed
- Pitfalls: HIGH — 4 real bugs found directly in existing Android source files (`unpaidOverdueFines: Int?`, missing `"Book Price"`, truncated timestamps / `Instant.parse`, silent cancel error swallow)

**Research date:** 2026-12-09
**Valid until:** 2027-01-08 (30 days; re-check if `StiOrmocLibrary` `main` ships breaking changes to borrowing-schedule or clearance endpoints)
