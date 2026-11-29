# Phase 11: Loan Renewals - Research

**Researched:** 2026-11-29
**Domain:** Android (Kotlin / Compose) client for two live Express endpoints; no server change
**Confidence:** HIGH on the server contract (read from `origin/main` source this session), MEDIUM on the on-the-wire date format (derived from source, not from a live reply)

No CONTEXT.md exists (user skipped discuss-phase), so there is no `## User Constraints` block. The binding constraints are the project rules in `CLAUDE.md` / `.claude/CLAUDE.md` (see Project Constraints) and the ROADMAP Phase 11 goal text.

## Summary

The server work is finished and live: `GET api/v1/borrowing/{id}/renewals/preflight` and `POST api/v1/borrowing/{id}/renewals` are mounted for Student/Faculty at `/api/v1/borrowing` behind `requireJwtRoles('Student','Faculty')` and the library-open guard. The history query already returns `renewalCount`, `maxRenewals`, `canRequestRenewal` on every row. The app needs: 3 DTO fields, 2 Retrofit calls, 2 repository functions, a Renew button plus "Renewed X of Y" on the history row, and a renew dialog. No new dependency, no new account-scoped Compose state (so `LogoutClearsStateTest` is untouched).

**Two corrections to the orchestrator brief and ROADMAP wording** (both verified in `renewal.service.ts`):
1. The refusal status is **`Rejected`, not `Denied`**. `type RenewalDecisionStatus = 'Approved' | 'Rejected'` (web `types.ts` line 3) and the service builds `const status = approved ? 'Approved' as const : 'Rejected' as const`. Parse it as a string; treat anything that is not `Approved` (case-insensitive) as a refusal. ROADMAP.md line 279 says "A `Denied` decision" and should be reworded.
2. A returned loan does **not** produce an HTTP error on preflight. `RENEWAL_LOAN_NOT_ACTIVE` is a **blocker inside a 200 response** (`canRequestRenewal:false`). Also the Renew button is hidden for such rows, so that read-only probe cannot be reached from the UI; see Validation Architecture for how to verify instead.

**Primary recommendation:** Add a stateless `preflightRenewal` / `submitRenewal` pair to `DashboardListsRepository` (facade-delegated), generate the `requestKey` once per dialog with `remember { UUID.randomUUID().toString() }` and reuse it on every retry, treat HTTP-200 `Rejected` as a normal outcome shown in the dialog, and on `Approved` call `reloadAfterWrite` for history and My Books. Put the dialog in a new file `dashboard/history/RenewLoanDialog.kt` so `BorrowingHistoryScreen.kt` (352 lines) stays small.

## Project Constraints (from CLAUDE.md)

- Backend is production-only; the app cannot change server contracts. Server repo is read-only (`git show origin/main:<path>`).
- Keep the `LibraryRepository` facade; screens call the facade, repositories sit behind it.
- Each change keeps existing unit tests green (264 baseline) and new logic gets a test in the same change.
- No secrets, no student personal data in logs/docs/vault. Never type credentials on device; no borrow submits on production without Ethan's say-so.
- Errors: screens call `userFacingMessage(error, fallback)`; never show raw `ApiException.message` text. Throw `ApiException` for local failures. Do not add `!!`. Coroutine code must rethrow `CancellationException`.
- Versions only via `gradle/libs.versions.toml` (no new libraries needed here). Use existing `Elms*` / `Portal*` components and `MaterialTheme.colorScheme` tokens; no raw hex.
- Package names under `ui.*` for UI files (`dashboard/history/*.kt` declares `com.example.stismartlib.ui.dashboard.history`).
- Run `graphify update .` after code changes. Stage by explicit path; never stage Ethan's dirty files (list in CLAUDE.md Implicit Rules).
- Conventional commits (`feat(11): ...`). Files stay under the 800-line soft ceiling; functions under 50 lines.

## Proposed Requirement IDs (add to REQUIREMENTS.md as `### Loan renewals (added 2026-11-29, Phase 11)`)

<phase_requirements>
| ID | Description | Research Support |
|----|-------------|------------------|
| RNW-01 | History rows decode `renewalCount`, `maxRenewals`, `canRequestRenewal`; a row missing them offers no Renew | DTO fields below; absent = null/false |
| RNW-02 | A loan row shows "Renewed X of Y" when both counts are present, and a Renew button only when status is Borrowed and the server's `canRequestRenewal` is true | Server `canRequestRenewal` rule; web `BorrowingHistory.tsx` |
| RNW-03 | Renew opens a dialog that runs preflight and shows current due, proposed due, "X of Y used" and the blocker messages; Confirm is enabled only when `canRequestRenewal` is true | Preflight DTO; web `RenewLoanDialog.tsx` |
| RNW-04 | Confirm sends `POST .../renewals` with a `requestKey` generated once per dialog and reused on every retry, so a retry never renews twice | Server idempotency by `request_key` |
| RNW-05 | An `Approved` decision closes the dialog, shows "renewed until {newDueAt}", and reloads history and My Books through `reloadAfterWrite` (a failed reload never reports the renewal as failed) | `RepositoryHelpers.kt` KDoc; dashboard reads `borrowingHistory` |
| RNW-06 | A `Rejected` decision (HTTP 200) shows the server's `decisionSummary` and blockers, disables Confirm, and does not show success or reload | `renewal.service.ts` submit |
| RNW-07 | `RENEWAL_RATE_LIMITED`, `LIBRARY_CLOSED_VIEW_ONLY`, `RENEWAL_REQUEST_KEY_CONFLICT`, offline and other failures show user-facing copy and leave the dialog usable | Error table below |
| RNW-08 | Unit tests pin the request paths and bodies, DTO parsing, key reuse, reload behaviour and error copy; existing tests, including `LogoutClearsStateTest`, stay green | Validation Architecture |
</phase_requirements>

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Eligibility (blockers, limit, reservations, fines, closed days) | API / Backend | - | Server decides; the app only displays `canRequestRenewal` and `blockers`. Never re-derive rules in the app. |
| Idempotent renewal write | API / Backend (`loan_renewal_requests.request_key`) | App generates the key | Key uniqueness and replay live on the server; app must keep one key per attempt. |
| New due date calculation (operating calendar, extension days) | API / Backend | - | `extendRecordedLoanDeadline` on the server; app shows `proposedDueAt` / `newDueAt` only. |
| Renew entry point and dialog | App UI (`BorrowingHistoryScreen` + `RenewLoanDialog`) | - | Screen-local transient state only. |
| Remote calls, envelope unwrap, error mapping | App data layer (`DashboardListsRepository` via facade, `ApiClient.unwrap`) | - | Matches cancel / report-lost placement. |
| Post-write list refresh | App data layer (`reloadAfterWrite`, `auth.tracked`) | - | Late-reply and account-switch guard already lives in `tracked`. |
| Approval notification row | API / Backend (inserted in the renewal transaction) | App reloads list on next refresh | Server writes it; app does not create notifications. |

## Standard Stack

No new packages. Everything uses what is already in `gradle/libs.versions.toml` (Retrofit 2.11.0 + Gson, OkHttp 4.12.0, Compose BOM 2024.09.00, Material 3, JUnit 4.13.2). `UUID` is `java.util.UUID` (already used in `CatalogRepository.kt` and `PrintingRepository.kt`). [VERIFIED: `.claude/CLAUDE.md` Technology Stack; `CatalogRepository.kt:27` `import java.util.UUID`]

**Package Legitimacy Audit:** not required. This phase installs no external packages. `slopcheck` / `package-legitimacy` not run. Packages removed: none. Packages flagged SUS: none.

## Server Contract (verified this session against `origin/main`, 2026-11-25 tip `34dac1a`; renewal files last changed `a3b27a77` 2026-11-20)

### Mounting [VERIFIED: apps/api/src/app.js:163]
`app.use('/api/v1/borrowing', requireJwtRoles('Student', 'Faculty'), enforceLibraryOpen, userCirculationRouter)`

- `enforceLibraryOpen` skips `GET/HEAD/OPTIONS` (`READ_METHODS = new Set(['GET', 'HEAD', 'OPTIONS'])`) and for Student/Faculty POSTs when the library is closed returns **HTTP 403, code `LIBRARY_CLOSED_VIEW_ONLY`**, message "The library is currently closed (${status.reason}). Student and faculty accounts are in view-only mode and cannot submit borrowing, check-in, reservation, or printing transactions until the library reopens." [VERIFIED: `library-schedule-guard.ts:6-40`]. So preflight works when closed, **the POST does not**. The app has no handling for this code today (`grep LIBRARY_CLOSED` in `app/src` is empty); the server message already passes `sanitizeApiMessage`, so showing it through `userFacingMessage` is enough.
- Routes [VERIFIED: circulation.routes.ts:27-28]:
  `router.get('/:transactionId/renewals/preflight', controller.preflightRenewal)` and
  `router.post('/:transactionId/renewals', renewalSubmitLimiter(), controller.submitRenewal)`.
- Rate limit: `RENEWAL_SUBMIT_LIMIT = 10` per 15 min, keyed by account; reply `{ success:false, code:'RENEWAL_RATE_LIMITED', message:'Too many renewal requests. Please wait 15 minutes.' }`. HTTP status is the express-rate-limit default 429 [ASSUMED: status not set explicitly in `message`; `rateLimit` default is 429]. Every submit that reaches the service stores a decision row, so **Rejected submits also count toward the 10**.
- Success envelope: `response.json({ success: true, message: data.decisionSummary, data })`. An approval and a refusal are both HTTP 200 `success:true`.

### Preflight reply `data` [VERIFIED: renewal.service.ts `preflight`; web `RenewalPreflightData` types.ts:88-98]
Quoted verbatim from the service return:
```
transactionId, currentDueAt: result.loan.dueAt, proposedDueAt: result.proposedDueAt,
renewalCount: result.loan.renewalCount, maxRenewals, remainingRenewals, policyVersionId: result.policy?.versionId ?? null,
blockers: result.blockers, canRequestRenewal: result.blockers.length === 0 && result.proposedDueAt !== null
```
Types (web): `currentDueAt: string` (non-null: a loan with no due date throws 409 `RENEWAL_STATE_INCONSISTENT`), `proposedDueAt: string | null`, `maxRenewals: number | null`, `remainingRenewals: number | null`, `policyVersionId: number | null`, `blockers: {code: string; message: string}[]`, `canRequestRenewal: boolean`. `maxRenewals` is null when no policy resolves or for a Faculty role with `facultyMaxRenewals` null (unlimited) via `roleMaxRenewals`. Web label: `maxRenewals === null ? "N used" : "N of M used"`.

Blocker codes and messages (use the server `message`; do not re-map): `RENEWAL_ACCOUNT_INACTIVE`, `RENEWAL_LOAN_NOT_ACTIVE` ("Only a currently borrowed book can be renewed."), `RENEWAL_ALREADY_OVERDUE`, `RENEWAL_LIMIT_REACHED`, `RENEWAL_MATERIAL_NOT_ELIGIBLE`, `RENEWAL_COPY_BLOCKED`, `RENEWAL_TITLE_ARCHIVED`, `RENEWAL_RESERVATION_WAITING` ("Another borrower is waiting for this title."), `RENEWAL_OUTSTANDING_FINE`, `RENEWAL_LOST_CHARGE_UNPAID`, `RENEWAL_LOST_REPORT_OPEN`, `RENEWAL_POLICY_UNAVAILABLE`, `RENEWAL_CALENDAR_UNAVAILABLE`.

### Submit request [VERIFIED: renewal.validation.ts]
Body `{ "requestKey": "<1-64 chars [A-Za-z0-9_-]>" }`. Trimmed; fails 422 `RENEWAL_VALIDATION_FAILED` otherwise. For non-staff, **any non-empty `staffNote` is rejected** (422 `RENEWAL_VALIDATION_FAILED`), so never send the field. A `UUID.randomUUID().toString()` (36 chars incl. hyphens) is valid.

### Submit reply `data` [VERIFIED: renewal.service.ts `submit` return + `decisionDto`; web `RenewalDecisionData` types.ts:100-119]
```
renewalRequestId, requestKey, transactionId, status: 'Approved' | 'Rejected', decisionCode, decisionSummary,
decisionSource: 'System' | 'Staff', staffNote: string | null, previousDueAt: string, newDueAt: string | null,
renewalNumber, maxRenewals: number | null, remainingRenewals: number | null, policyVersionId: number | null,
requestedAt, decidedAt, blockers: {code,message}[], idempotent: boolean
```
- Approved: `decisionCode 'RENEWAL_APPROVED'`, `decisionSummary 'The loan was renewed successfully.'`, `newDueAt` set, `blockers` empty.
- Rejected: `decisionCode = blockers[0].code`, `decisionSummary = blockers[0].message`, `newDueAt` null, `blockers` populated.
- **Replay:** same key returns the stored decision with `idempotent: true` (including a stored `Rejected`). So a lost-reply retry of an approved renewal returns `Approved` again with the same `newDueAt`, never a second renewal. A Rejected key stays Rejected on replay; a deliberate re-attempt after a refusal needs a **new key** (new dialog).
- Same key on another loan or another account: 409 `RENEWAL_REQUEST_KEY_CONFLICT` "This request key is already in use." (technical wording, map it).

### Error statuses [VERIFIED: renewal.service.ts / renewal.validation.ts]
| HTTP | Code | When | App copy |
|------|------|------|----------|
| 404 | `RENEWAL_LOAN_NOT_FOUND` | not the caller's loan | server message ("The borrowing record was not found.") is fine |
| 409 | `RENEWAL_STATE_INCONSISTENT` | no due date, or approved count != `renewal_count` | server message ("...No changes were made.") is fine |
| 409 | `RENEWAL_CONCURRENT_UPDATE` | loan changed mid-renewal | server message ("The loan changed during renewal. No changes were made.") fine; offer reopen |
| 409 | `RENEWAL_REQUEST_KEY_CONFLICT` | key reused on another loan/account | map to "This renewal could not be completed. Close this window and try again." |
| 422 | `RENEWAL_VALIDATION_FAILED` / `RENEWAL_PROFILE_NOT_LINKED` | bad id or key / no circulation profile | server message passes; generic fallback otherwise |
| 429 | `RENEWAL_RATE_LIMITED` | >10 submits in 15 min | server message "Too many renewal requests. Please wait 15 minutes." passes through `sanitizeUserMessage` and `sanitizeApiMessage` unchanged |
| 403 | `LIBRARY_CLOSED_VIEW_ONLY` | POST while library closed | server message passes through; not in `SessionEndingCodes`, so it does not sign the user out |

`ApiClient.unwrap` keeps the server code via `parseError`, so `ApiException.code` carries these values; 429 with a server `code` does not take the `TOO_MANY_LOGIN_ATTEMPTS` fallback in `resolveErrorCode` because `serverCode` is present. [VERIFIED: `SessionErrors.kt` `resolveErrorCode`, `ApiClient.kt` `unwrap`]

### History row fields [VERIFIED: circulation.service.ts `history`, items map; web `RenewalHistoryFields`]
Always present on every `/api/v1/borrowing/history` item (never null/absent from this server): `initialDueAt`, `renewalCount` (int), `maxRenewals` (int, `policy.maxRenewals`), `remainingRenewals`, `lastRenewalStatus`, `lastRenewalDecisionSummary`, `lastRenewalAt`, `lastRenewalDecisionSource` (these four nullable), `canRequestRenewal` (boolean). The app needs only the first three named in the roadmap. Quote of the eligibility rule:
```
const canRequestRenewal = status === 'Borrowed'
  && dueAt !== null
  && (!policy.blockRenewalIfOverdue || clock() < dueAt)
  && renewalCount < policy.maxRenewals
  && isMaterialBorrowable(...) && ... no waiting reservation / fines / lost charge / lost report
```
- `status` is the computed one: a `Borrowed` loan past due is reported `Overdue`, so **overdue rows never get Renew** (consistent with `RENEWAL_ALREADY_OVERDUE`).
- `GET /borrowing/my-books` rows carry **no** renewal fields (its map returns only transactionId/titleId/title/author/coverImagePath/accessionNumber/barcode/borrowDate/dueDate/returnDate/status/lostReportStatus). Renew belongs on Borrowing history only. [VERIFIED: circulation.service.ts `myBooks`]
- Known server quirk (do not "fix" in the app): history uses `policy.maxRenewals` for every role, while preflight uses `roleMaxRenewals` (Faculty can be unlimited = null). A Faculty row can therefore read "Renewed 2 of 1" and hide Renew while preflight would allow it. Follow the server flag, as the web does. Worth telling John; not an app task.

### Date wire format [VERIFIED: apps/api/src/config/env.js:12 `process.env.TZ = 'Asia/Manila'`; MEDIUM: not seen on a live reply]
Queries return `(col AT TIME ZONE 'Asia/Manila')` (naive Manila wall time); `pg` parses naive timestamps in the process zone, which is forced to Manila, so JSON serialises true instants: `"2026-11-20T09:00:00.000Z"` for a 5:00 PM Manila due time. This matches the app's own fixture `"nextDueAt":"2026-11-20T09:00:00Z"` (`WebParityTop5Test.kt:42`) and `formatDateTime`'s `Instant.parse` contract.

## Architecture Patterns

### System Architecture Diagram
```
BorrowingHistoryScreen (history rows from repository.borrowingHistory)
   | row: status BORROWED && canRequestRenewal  -> "Renewed X of Y" + [Renew]
   v tap Renew -> renewTarget = record
RenewLoanDialog (key = remember { UUID }, local state: Loading | Error | Ready(preflight) | Busy)
   | LaunchedEffect(transactionId) --> repo.preflightRenewal(id) --GET .../renewals/preflight--> Server
   |        Ready: current due, proposed due, "X of Y used", blockers[]; Confirm enabled iff canRequestRenewal
   | tap Confirm (busy=true, dialog not dismissible)
   v repo.submitRenewal(id, key) --POST .../renewals {requestKey}--> Server (rate limit 10/15min, closed-hours guard)
        |-- Approved (200) --> reloadAfterWrite{ loadBorrowingHistory(pages = historyCursor.page) }
        |                      reloadAfterWrite{ loadMyBooks() }  -> screen shows Success banner "renewed until ..."
        |-- Rejected (200) --> dialog stays: decisionSummary banner + blockers, Confirm disabled, NO reload
        |-- ApiException  --> dialog stays: userFacingMessage; SAME key kept so Confirm is a safe retry
        |-- IOException   --> same as ApiException (offline copy); SAME key
   Dashboard "Return reminder" and My Books read repository.borrowingHistory / myBooks, so they update with the reload.
```

### Recommended file layout
```
app/src/main/java/
  network/dto/LibraryDtos.kt          # BorrowingItemDto +3 fields; RenewalPreflightDto, RenewalDecisionDto, RenewalBlockerDto, RenewalRequestDto
  network/LibraryApi.kt               # +2 endpoints
  data/models/LibraryModels.kt        # BorrowingRecord +renewalCount/maxRenewals/canRequestRenewal; RenewalPreflight, RenewalDecision
  data/DashboardListsRepository.kt    # toBorrowingRecord mapping; preflightRenewal(), submitRenewal()
  data/LibraryRepository.kt           # facade delegation (2 one-liners next to cancelBorrowRequest, line ~300)
  dashboard/history/RenewLoanDialog.kt        # NEW, dialog + pure helpers
  dashboard/history/BorrowingHistoryScreen.kt # Renew button, "Renewed X of Y", notice, dialog host
  ui/feedback/UserFacingErrors.kt     # one new `when` branch: RENEWAL_REQUEST_KEY_CONFLICT
  ui/preview/ScreenPreviews.kt        # a renewable-row preview (project rule)
app/src/test/java/com/example/stismartlib/
  RenewalContractTest.kt              # NEW
```

### Pattern 1: stateless repository calls, key owned by the dialog
**What:** The repository holds **no** renewal state (no key, no busy flag). The dialog owns the key through `remember`, which is exactly the web's `useState(createRequestKey)` "once per dialog". **Why:** `LogoutClearsStateTest` reflects over every Compose state field on `LibraryRepository` and its owners and fails by name for any uncleared field; stateless calls add none, and a dialog that leaves composition on sign-out takes its key with it. The only writes into repository state go through `reloadAfterWrite { loadBorrowingHistory(...) }` -> `auth.tracked`, which already drops late replies for a different account (WR-02). [VERIFIED: `LogoutClearsStateTest.kt:33-47`, `DashboardListsRepository.kt:122-142`]

**Alternative considered and rejected:** the `keyFor(...)` field pattern in `CatalogRepository` (`@Volatile reserveSubmitKey`). It survives dialog dismissal, but a renewal key outliving the dialog buys nothing (a reopened dialog re-runs preflight) and it would need a `clear()` entry and a plain-field case in the logout test.

### Pattern 2: placement mirrors cancel / report lost
`cancelBorrowRequest` / `reportLostBook` in `DashboardListsRepository` do `ApiClient.unwrap(...)` then `reloadAfterWrite { loadBorrowingHistory(pages = historyCursor.page) }`, and the facade delegates (`LibraryRepository.kt:300-303`). The screen follows the `cancelTarget` / `lostTarget` + `busyId` + `actionMessage` / `actionError` pattern in `BorrowingHistoryScreen.kt:74-198`. Success copy goes through the existing `actionMessage` banner (`ElmsBannerTone.Info` there; use `ElmsBannerTone.Success` for the renewal notice, it exists in `PortalUi.kt:382`).

### Anti-Patterns to Avoid
- **New key per Confirm tap.** Defeats idempotency: a lost reply followed by a retry would renew twice (until the limit). One key per dialog, held in `remember`.
- **Treating `Rejected` as an exception or as success.** It is HTTP 200 `success:true`. Branch on `status`. Unknown status strings must not be treated as approved.
- **Sending `staffNote`.** Server rejects it for students/faculty.
- **Recomputing eligibility locally** (fines, reservations, overdue). Only `canRequestRenewal` / `blockers` decide.
- **Reloading after a Rejected decision.** Nothing changed server-side; reloading wastes a call and hides the dialog's reason on slow lists.
- **Reporting a failed reload as a failed renewal.** Use `reloadAfterWrite` (WR-01); the user would retry on a renewal the server already granted.
- **Dismissing the dialog while the POST is in flight.** The screen coroutine scope would cancel the call and the user would not learn the outcome. Disable dismiss and Cancel while busy.
- **Using `formatDate`/`take(10)` for the proposed/new due in the dialog.** Use `ui.format.formatDateTime` (Manila, includes time) like the web (`formatLoanDate`).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Idempotency key | Custom counter / timestamp | `java.util.UUID.randomUUID().toString()` | Matches `[A-Za-z0-9_-]{1,64}`; already the project's pattern |
| Envelope unwrap / error codes | Manual JSON parsing | `ApiClient.unwrap` | Keeps `code`, `httpStatus`, sanitises messages, ends session on session codes |
| Post-write refresh | try/catch around reload | `reloadAfterWrite` | Swallows reload failure, rethrows `CancellationException` |
| Account-switch guard | Own account-id compare | `auth.tracked` (inside `loadBorrowingHistory` / `loadMyBooks`) | Already handles late replies after sign-out |
| User copy for errors | New message table | `userFacingMessage` + one branch | Server messages for this feature are already user-safe |
| Manila date-time display | `SimpleDateFormat` / manual offset | `ui.format.formatDateTime(raw)` | `Instant.parse` + `Asia/Manila`, falls back to the raw string |
| Eligibility rules | Local fine/reservation/overdue logic | Server `canRequestRenewal` + `blockers` | Rules live in policy versions on the server |
| Banner / dialog chrome | New composables | `ElmsBanner`, `PortalButton`, `AlertDialog` (as cancel/report-lost) | Project design-system rule |

## Common Pitfalls

### Pitfall 1: key regenerated per recomposition or per tap
**What goes wrong:** double renewals after a lost reply. **How to avoid:** `val requestKey = remember { UUID.randomUUID().toString() }` inside the dialog composable (not in the lambda that runs on Confirm). **Warning sign:** the test that submits twice sees two different `requestKey`s.

### Pitfall 2: assuming `Denied`
The brief and ROADMAP say `Denied`; the server sends `Rejected`. A `== "Denied"` check would treat a refusal as approval or fall through. Check `status.equals("Approved", ignoreCase = true)` and treat everything else as a refusal.

### Pitfall 3: replayed Rejected looks "stuck"
After a `Rejected`, retrying with the same key returns the same Rejected (`idempotent:true`). The dialog already disables Confirm after a refusal; a fresh attempt means closing and reopening (new key, fresh preflight). Do not add an in-dialog "try again" that reuses the key.

### Pitfall 4: Renew visible but POST refused while the library is closed
`canRequestRenewal` and preflight are readable when closed, the POST is not (403 `LIBRARY_CLOSED_VIEW_ONLY`). Expect this at night/weekends; the dialog must show the server message and stay open. This is also the most likely reason a smoke test "fails" outside library hours.

### Pitfall 5: `take(10)` date shows the UTC date
`formatDate` (`RepositoryHelpers.kt:41-44`) is `value.take(10)` on an ISO-`Z` instant, i.e. the **UTC** date. A due time between 00:00 and 07:59 Manila would show the previous day on the history row and dashboard "Due ..." line. Library due times are normally late afternoon (09:00Z), so this is latent, not new. Do not widen Phase 11 to fix it; flag it (Open Question 2). Use `formatDateTime` in the dialog and success notice so those are correct regardless.

### Pitfall 6: Gson and non-null Kotlin types
Declare every new DTO field nullable with a default (`Int? = null`, `Boolean? = null`, `List<...>? = null`), as the rest of `LibraryDtos.kt` does, so a partial payload still parses. Map `canRequestRenewal = dto.canRequestRenewal == true`.

### Pitfall 7: status mapping hides the Renew rule
`toBorrowingRecord` maps unknown/`Borrowed`/`Active` all to `BORROWED`. The Renew rule is `borrowStatus == BORROWED && canRequestRenewal && lostReportStatus.isNullOrBlank()`; the server already excludes lost reports (`blocking_lost_reports`), the extra check is harmless. Keep the rule as a pure property on `BorrowingRecord` (like `canReportLost`) so it is unit-testable.

### Pitfall 8: 429 counting
Rejected submits and approved submits both count toward 10 per 15 minutes per account. Do not auto-retry; show the message and stay put.

## Code Examples

Endpoint shapes (values are the verified ones above):
```kotlin
// network/LibraryApi.kt  (next to cancelBorrowRequest)
@GET("api/v1/borrowing/{transactionId}/renewals/preflight")
suspend fun renewalPreflight(@Path("transactionId") transactionId: Int): Response<ApiEnvelope<RenewalPreflightDto>>

@POST("api/v1/borrowing/{transactionId}/renewals")
suspend fun requestRenewal(
    @Path("transactionId") transactionId: Int,
    @Body body: RenewalRequestDto,
): Response<ApiEnvelope<RenewalDecisionDto>>
```
```kotlin
// network/dto/LibraryDtos.kt
data class RenewalRequestDto(val requestKey: String)   // never add staffNote
data class RenewalBlockerDto(val code: String? = null, val message: String? = null)
data class RenewalPreflightDto(
    val transactionId: Int? = null,
    val currentDueAt: String? = null,
    val proposedDueAt: String? = null,
    val renewalCount: Int? = null,
    val maxRenewals: Int? = null,          // null = unlimited / no policy
    val remainingRenewals: Int? = null,
    val blockers: List<RenewalBlockerDto>? = null,
    val canRequestRenewal: Boolean? = null,
)
data class RenewalDecisionDto(
    val status: String? = null,            // "Approved" | "Rejected"
    val decisionCode: String? = null,
    val decisionSummary: String? = null,
    val previousDueAt: String? = null,
    val newDueAt: String? = null,
    val renewalNumber: Int? = null,
    val maxRenewals: Int? = null,
    val remainingRenewals: Int? = null,
    val blockers: List<RenewalBlockerDto>? = null,
    val idempotent: Boolean? = null,
)
// BorrowingItemDto: add  val renewalCount: Int? = null,  val maxRenewals: Int? = null,  val canRequestRenewal: Boolean? = null
```
```kotlin
// data/DashboardListsRepository.kt  (stateless; mirrors cancelBorrowRequest)
suspend fun preflightRenewal(transactionId: String): RenewalPreflight = withContext(Dispatchers.IO) {
    val id = transactionId.toIntOrNull() ?: throw ApiException("This loan could not be renewed.")
    ApiClient.unwrap(ApiClient.api.renewalPreflight(id)).toRenewalPreflight()
}

suspend fun submitRenewal(transactionId: String, requestKey: String): RenewalDecision = withContext(Dispatchers.IO) {
    val id = transactionId.toIntOrNull() ?: throw ApiException("This loan could not be renewed.")
    val decision = ApiClient.unwrap(ApiClient.api.requestRenewal(id, RenewalRequestDto(requestKey))).toRenewalDecision()
    if (decision.approved) {   // Rejected: nothing changed on the server, so no reload
        reloadAfterWrite { loadBorrowingHistory(pages = historyCursor.page) }
        reloadAfterWrite { loadMyBooks() }
    }
    decision
}
```
```kotlin
// dashboard/history/RenewLoanDialog.kt  (shape only)
@Composable
fun RenewLoanDialog(target: BorrowingRecord, onClose: () -> Unit, onRenewed: (RenewalDecision) -> Unit) {
    val repository = rememberLibraryRepository()
    val requestKey = remember { UUID.randomUUID().toString() }   // once per dialog, reused on retry
    var preflight by remember { mutableStateOf<RenewalPreflight?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    // LaunchedEffect(target.id): preflight with runCatching-style error -> userFacingMessage (rethrow CancellationException)
    // Confirm: busy = true; submitRenewal(target.id, requestKey);
    //   approved -> onRenewed(decision)   refused -> error = decision.summary; preflight = preflight.copy(blockers = decision.blockers, canRequest = false)
    //   catch (e: Exception) -> if CancellationException throw; error = userFacingMessage(e, "The renewal request could not be submitted.")
    // onDismissRequest = { if (!busy) onClose() }
}
```
Row UI: subtitle line "Renewed ${renewalCount} of ${maxRenewals}" under the due date when both are non-null; a `PortalButton(text = "Renew", variant = PortalButtonVariant.Secondary, enabled = busyId == null)` shown when `record.canRenew`. Success notice: `"${title} was renewed until ${formatDateTime(newDueAt)}."` via `ElmsBanner(tone = ElmsBannerTone.Success)`.

Web reference copy to mirror (verified `RenewLoanDialog.tsx` / `BorrowingHistory.tsx`): title "Request renewal", rows "Current due" / "Proposed due", "Renewals: N of M used" (or "N used" when max is null), blocker banner "Renewal blocked", confirm "Confirm renewal", success "{title} was renewed until {date}.", row label "Renewed N of M".

## Other app state that must reflect a new due date

- **Dashboard "Return reminder":** `DashboardOverviewScreen.kt:92` builds `activeLoans` from `repository.borrowingHistory`, and line 248 renders `"Due ${loan.dueDate}"`. [VERIFIED: file read this session] So reloading history is sufficient; `loadDashboardSummary` carries only occupancy and announcement (`UserDashboardDto` has `occupancy`, `announcement` only), no due data.
- **My Books:** `MyBooksScreen.kt:128` shows `book.dueOn` from `loadMyBooks()`, so call `reloadAfterWrite { loadMyBooks() }` too.
- **History summary "Next due":** `borrowingSummary.nextDueAt` comes from the same `loadBorrowingHistory`; covered.
- **Notifications:** the server inserts a "Loan renewal approved" notification row inside the renewal transaction (`insertApprovalNotification`, `trigger_type 'Due Date'`). Optional cheap extra: `reloadAfterWrite { loadNotifications() }` so the unread list is current. Not required by the roadmap; recommend skipping unless the notifications badge is driven from `repository.notifications` (planner to decide; zero risk either way).
- **Phase 10 push / Phase 9 offline QR:** neither touches due dates in app code (`grep renew` in `app/src` found nothing relevant; the QR work is attendance). Whether the new notification row also triggers a push depends on John's PR #48 dispatcher, which is not on `origin/main`; not investigated, not needed for this phase.

## State of the Art

| Old approach | Current approach | When | Impact |
|--------------|------------------|------|--------|
| (none: app had no renewal) | Server policy-driven renewals with idempotent decision log | on `origin/main` since 2026-11-20 | App only needs to display decisions and keep one key per attempt |

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Rate-limit reply uses HTTP 429 (express-rate-limit default; status not set in the message object) | Server Contract | Low: `ApiException.code` already carries `RENEWAL_RATE_LIMITED` and the message passes through; copy does not depend on the status |
| A2 | Due/new-due strings arrive as ISO instants with `Z` (derived from `process.env.TZ='Asia/Manila'` + pg parsing, matches the app's own fixture) | Date wire format | Low-medium: `formatDateTime` falls back to the raw string if not parseable; verify on first live reply (the first device run, or a captured history row) |
| A3 | Library hours (the 403 guard) will be the usual reason a live POST fails during manual testing | Pitfall 4 | Low: wording only |
| A4 | Skipping the notifications reload is acceptable | Other app state | Low: only the unread count staleness until next refresh |

All other claims above are tagged `[VERIFIED]` against files opened this session (server `renewal.service.ts`, `renewal.validation.ts`, `renewal.repository.ts`, `circulation.routes.ts`, `circulation.controller.ts`, `circulation.service.ts`, `app.js`, `library-schedule-guard.ts`, `env.js`; web `types.ts`, `circulation-api.ts`, `RenewLoanDialog.tsx`, `BorrowingHistory.tsx`, `loan-time.ts`; app `DashboardListsRepository.kt`, `RepositoryHelpers.kt`, `BorrowingHistoryScreen.kt`, `LibraryDtos.kt`, `ApiClient.kt`, `SessionErrors.kt`, `UserFacingErrors.kt`, `LogoutClearsStateTest.kt`, `TestDoubles.kt`).

## Open Questions (RESOLVED)

1. **Live approved-renewal UAT.**
   - Known: a real approval needs a Borrowed loan on the test account (a librarian checks a book out), and a renewal writes to production (decision row, `renewal_count+1`, staff notification). That is a production write, close to the "no borrow submits on production" rule.
   - Unclear: whether Ethan will accept one real renewal on a librarian-checked-out loan during library hours.
   - Recommendation: make it a single `checkpoint:human-verify` task at the end of the phase; everything else is covered by unit tests with `routedLibraryApi`.
   - **RESOLVED:** Ethan accepted one real renewal, approved by him and performed by him: 11-03-PLAN.md Task 2 (`checkpoint:human-verify`, gate blocking).
2. **History date shows the UTC date (`take(10)`).** Latent for early-morning due times; outside Phase 11. Recommend noting it in a backlog item, not fixing here.
   - **RESOLVED:** not fixed in Phase 11; recorded as the backlog note required in the 11-03-PLAN.md `<output>` (11-03-SUMMARY.md).
3. **Faculty "Renewed X of Y" mismatch with preflight.** Server-side inconsistency (history uses `policy.maxRenewals`, preflight uses the faculty role limit). Tell John; app follows the server flag.
   - **RESOLVED:** the app shows the server's numbers as sent (11-03-PLAN.md Task 1, `renewedRowLabel`); reported under "Findings for John" in the 11-03-PLAN.md `<output>` (11-03-SUMMARY.md).
4. **ROADMAP wording:** change "A `Denied` decision (HTTP 200)" to "A `Rejected` decision". One-line doc edit by the planner/orchestrator.
   - **RESOLVED:** the ROADMAP.md Phase 11 goal already says "A `Rejected` decision (HTTP 200)"; no edit needed. The app treats anything but Approved as a refusal (11-01-PLAN.md Task 1 step 3, 11-02-PLAN.md Task 1).
5. **Phase 10 push for the renewal notification** (from "Other app state"): whether the server's renewal-approved notification row also triggers a phone push.
   - **RESOLVED:** out of scope for Phase 11; it depends on John's PR #48 dispatcher, which is not on `origin/main`. The app only reloads the notifications list after an approval (11-01-PLAN.md Task 1 step 4).

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| Gradle wrapper + JDK | unit tests (`:app:testDebugUnitTest`) | yes (baseline 264 tests run per CLAUDE.md) | Gradle 9.1.0 wrapper | - |
| adb | optional emulator visual check | yes (`$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe`) | not probed further | `@Preview` + `PreviewApp` |
| Server repo checkout (read-only) | contract reference | yes (`C:/Users/Ethan/Documents/github/StiOrmocLibrary`, `git show origin/main:`) | `origin/main` @ `34dac1a` | - |
| A Borrowed loan on the test account | live approve UAT | no (needs a librarian checkout) | - | unit tests only; human-verify checkpoint |
| Library open hours | any live POST | time-dependent | - | none; schedule the manual check in hours |

**Missing dependency with no fallback:** none blocking implementation. Live approval UAT depends on a librarian and opening hours.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4.13.2, no MockK/Robolectric; HTTP faked with `routedLibraryApi` + `FakeSessionStore` (`app/src/test/java/com/example/stismartlib/support/TestDoubles.kt`) |
| Config file | none (Gradle defaults) |
| Quick run command | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.RenewalContractTest" --tests "com.example.stismartlib.UserFacingErrorsTest" --tests "com.example.stismartlib.LogoutClearsStateTest" --console=plain` |
| Full suite command | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` (baseline 264 tests + new) |

### Phase Requirements -> Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| RNW-01 | Gson parses a history row with the 3 fields; a row without them -> `canRequestRenewal == false`, counts null | unit | `./gradlew :app:testDebugUnitTest --tests "*RenewalContractTest.historyRow*"` | Wave 0 |
| RNW-02 | `canRenew` only for BORROWED + `canRequestRenewal`; OVERDUE/RETURNED/PENDING false; label "Renewed 1 of 2" only when both counts present | unit (pure property + label helper) | `--tests "*RenewalContractTest.rowRules*"` | Wave 0 |
| RNW-03 | Preflight GET path `/api/v1/borrowing/{id}/renewals/preflight`; DTO with null `maxRenewals`/`proposedDueAt` and blockers maps correctly; usage text "N used" vs "N of M used" | unit | `--tests "*RenewalContractTest.preflight*"` | Wave 0 |
| RNW-04 | POST path and body are exactly `{"requestKey":"<key>"}` (no `staffNote`); two submits with the same key send identical bodies; `UUID.randomUUID().toString()` matches `^[A-Za-z0-9_-]{1,64}$` | unit | `--tests "*RenewalContractTest.requestKey*"` | Wave 0 |
| RNW-05 | Approved triggers one `/borrowing/history` and one `/borrowing/my-books` GET; reload returning 500 does not throw (accepted write not reported as failed) | unit | `--tests "*RenewalContractTest.approved*"` | Wave 0 |
| RNW-06 | Rejected (200, `status:"Rejected"`) returns the decision, makes **no** reload request; unknown status is not treated as approved | unit | `--tests "*RenewalContractTest.rejected*"` | Wave 0 |
| RNW-07 | 429 `RENEWAL_RATE_LIMITED` -> `ApiException.code` and message survive `userFacingMessage`; 403 `LIBRARY_CLOSED_VIEW_ONLY` message passes and does not end the session; `RENEWAL_REQUEST_KEY_CONFLICT` maps to the new copy; `IOException` -> offline copy | unit | `--tests "*RenewalContractTest.errors*" --tests "*UserFacingErrorsTest"` | Wave 0 (+ extend existing file) |
| RNW-08 | No new account-scoped state: logout still clears every Compose state field | unit (existing) | `--tests "*LogoutClearsStateTest"` | yes |
| (UI) | Renew button, "Renewed X of Y", dialog states, success banner in light/dark and large font | visual | `@Preview` in `ScreenPreviews.kt` + `android-visual-verification` skill on the emulator (camera-less Pixel_5 AVD) | Wave 0 (preview) |
| (UAT) | One real approved renewal on production | human-verify | librarian checks a book out to the test account; Ethan signs in; during library hours | manual, end-of-phase |

Compose UI tests are not declared in the project's test suite for screens (no Robolectric/Turbine); keep decision logic in pure functions/properties so the above unit tests cover it, and cover layout visually.

### Sampling Rate
- **Per task commit:** the quick run command above.
- **Per wave merge:** full suite (`testDebugUnitTest` + `testReleaseUnitTest`).
- **Phase gate:** full suite green and `graphify update .` run before `/gsd-verify-work`.

### Wave 0 Gaps
- [ ] `app/src/test/java/com/example/stismartlib/RenewalContractTest.kt` - covers RNW-01..RNW-07 using `routedLibraryApi` (record request path/method/body in `onRequest`; reply 200/403/409/429/500 bodies as JSON strings, e.g. `{"success":true,"data":{"status":"Rejected",...}}`).
- [ ] Extend `UserFacingErrorsTest.kt` for the `RENEWAL_REQUEST_KEY_CONFLICT` branch and pass-through of the 429/403 messages.
- [ ] A renewable-row preview in `ui/preview/ScreenPreviews.kt` (seed one `BorrowingRecord` with `renewalCount = 1, maxRenewals = 2, canRequestRenewal = true`).
- Framework install: none.

## Security Domain

`security_enforcement` is not set to false in `.planning/config.json` (key absent), so this section applies.

### Applicable ASVS Categories
| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no (no new auth surface) | existing bearer + refresh interceptor |
| V3 Session Management | yes | `ApiClient.unwrap` ends the session on session codes; late replies guarded by `auth.tracked`; `LIBRARY_CLOSED_VIEW_ONLY` / `RENEWAL_*` do not end sessions |
| V4 Access Control | yes (server-enforced) | server returns 404 `RENEWAL_LOAN_NOT_FOUND` for another user's loan; app sends only the transactionId from the signed-in account's own list |
| V5 Input Validation | yes | `transactionId.toIntOrNull()` before the call (throw `ApiException` like cancel); `requestKey` is a locally generated UUID so it always satisfies the server regex |
| V7 Error handling / logging | yes | `userFacingMessage` only; no key, id or token in logs or UI; BASIC-only debug logging unchanged |
| V6 Cryptography | no | none introduced |

### Known Threat Patterns
| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Double submit / replay after a lost reply | Tampering | one `requestKey` per dialog; server replays the stored decision (`idempotent:true`) |
| Renewing someone else's loan (IDOR) | Elevation | server ownership check (404); the app never builds ids from user text |
| Cross-account data after sign-out | Information disclosure | no renewal state on the repository; list reloads go through `auth.tracked`; `LogoutClearsStateTest` stays green |
| Internal text in error UI | Information disclosure | `userFacingMessage` / `sanitizeApiMessage`; map the one technical server message (`RENEWAL_REQUEST_KEY_CONFLICT`) |
| Abuse / rate limit exhaustion | Denial of service | server cap 10 per 15 min per account; no client auto-retry, Confirm disabled after a refusal and while busy |

## Sources

### Primary (HIGH confidence)
- Server source read from `origin/main` (`git show`, 2026-11-29): `apps/api/src/modules/circulation/{renewal.service.ts, renewal.validation.ts, renewal.repository.ts, circulation.routes.ts, circulation.controller.ts, circulation.service.ts}`, `apps/api/src/app.js`, `apps/api/src/modules/notifications/library-schedule-guard.ts`, `apps/api/src/config/env.js`, `apps/api/src/config/pg-pool.js`.
- Web reference read from `origin/main`: `apps/web/src/features/circulation/{types.ts, circulation-api.ts, RenewLoanDialog.tsx, BorrowingHistory.tsx, loan-time.ts}`.
- App source read this session: `data/DashboardListsRepository.kt`, `data/RepositoryHelpers.kt`, `dashboard/history/BorrowingHistoryScreen.kt`, `network/dto/LibraryDtos.kt`, `network/ApiClient.kt`, `network/SessionErrors.kt`, `ui/feedback/UserFacingErrors.kt`, `ui/format/LibraryDates.kt`, `data/MyBooks.kt`, `data/CatalogRepository.kt` (key pattern), and tests `LogoutClearsStateTest.kt`, `ReviewWarningFixesTest.kt`, `PrintingContractTest.kt`, `support/TestDoubles.kt`.
- graphify queries (`BorrowingHistoryScreen`, `reloadAfterWrite`) to locate the above.

### Secondary / Tertiary
- None needed; no web search or Context7 used (no new library; the contract is in repo source).

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH, nothing new is installed.
- Server contract: HIGH, read from source on `origin/main`. The only unverified piece is the live wire date format (A2) and the 429 status code (A1).
- Architecture: HIGH, copies the cancel/report-lost pattern and the existing `keyFor`/UUID convention.
- Pitfalls: HIGH for 1-4, 6-8; MEDIUM for 5 (depends on A2).

**Research date:** 2026-11-29
**Valid until:** 2026-12-13 (server could change renewal files; re-run `git log origin/main -- apps/api/src/modules/circulation/renewal.service.ts` before executing, last change was `a3b27a77` on 2026-11-20)
