# Phase 13: Screen Content and Live Status Parity - Research

**Researched:** 2026-12-10
**Domain:** Android (Kotlin, Compose, Retrofit) screen parity with the web portal's React pages: dashboard, book detail, fines, notifications, citation, tokens and states, faculty, live status
**Confidence:** HIGH on web behaviour (read from the web source, clone of JohnBazty/StiOrmocLibrary `main` at 34dac1a), MEDIUM on production deployment (only unauthenticated probes were allowed)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
- **D-00:** Copy the web's text word for word (Phase 12 D-12): headings, labels, buttons, helper text, empty/loading/error copy. Change only words that make no sense in the app (browser-only words) and drop staff-portal links. Same content, mobile layout (PROJECT.md decision 2026-12-09).
- **D-01:** The dashboard shows every card, task and count that the web's `UserDashboardPage` shows for the same account, stacked in the web's order. Analytics charts become simple phone-sized versions of the same data, not dropped.
- **D-02:** Strict parity: app-only dashboard content that the web dashboard does not show (for example the Library pulse cards: occupancy, announcements) is removed from the dashboard, unless the web shows that content elsewhere, in which case it moves to the matching app screen. The researcher lists each app-only card and where (if anywhere) the web shows it. — **Reversibility:** costly — bringing removed cards back means restoring their composables, previews and repository loads.
- **D-03:** When one card's data fails to load, that card shows the web's own error or empty state and wording for it; the other cards keep loading (Phase 2's per-list errors stay).
- **D-04:** The attendance pass and the library open status use the web's own update mechanism (`attendance-updates.ts`, `useLibraryOpenStatus.ts`) if a Bearer-token phone session can use it; the researcher must check this against production (no cookies, see PROJECT.md S3). If it cannot, refresh on a short timer only while the screen is in the foreground, stopping when it is not. Report what the web actually does (realtime channel, polling interval, or refetch on focus) before choosing.
- **D-05:** Live updates apply everywhere these values appear: the dashboard, the attendance screen and the library schedule screen, without restarting the app.
- **D-06:** When updates cannot connect (offline, server down), keep showing the last known pass or status, retry quietly in the background, and add no extra notice unless the web shows one. Updates must stop on sign-out and must never write another account's data (Core Value; use the existing `auth.tracked` account guard).
- **D-07:** The web's tokens are the reference for colours, status chips, and empty, loading and error states. They are mapped into `Color.kt` and `MaterialTheme`; no raw hex in screens.
- **D-08:** Ethan's uncommitted retheme (17 files: navy `#003399`, the web's dark backgrounds, error `#b42318`/dark `#ffb4ab`, success `#166534`) is committed as its own change BEFORE Phase 13 planning starts, after a build and test run, so plans build on it and executors no longer stage around it. — **Reversibility:** reversible — a single commit that can be reverted.
- **D-09:** The dark theme matches the web's dark palette exactly. Screens are checked on the emulator in light and dark, not only in previews (success criterion 4).
- **D-10:** Faculty items and wording are proven with fake-API tests and previews that use a faculty session, plus an emulator check of those previews. No faculty sign-in on production in this phase.
- **D-11:** Faculty see exactly what the web's faculty routes show (`App.tsx` faculty routes). Items the web hides from faculty (for example printing, student-only on the web) are hidden for faculty in the drawer and on the dashboard. "Drawer and bottom bar stay as they are" (success criterion 5) means the navigation pattern, not the item list. — **Reversibility:** reversible — a role check per item.

### Claude's Discretion
- How each web card is laid out on a phone (stacking, chart style), using `ElmsSectionCard`, `ElmsBanner`, `ElmsEmptyState`, `ElmsLoadingBlock` and the other house components.
- The polling interval if D-04 falls back to a timer, chosen from what the web does and battery cost.
- Citation copy interaction (copy button, toast or snackbar), as long as the text equals `research-citation.ts` output.
- Plan split and order.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| UIX-01 | The dashboard shows the same cards, tasks and counts as the web's `UserDashboardPage`, stacked for a phone | Section "Dashboard inventory": card list, data source (one `GET /api/v1/dashboard`), exact copy, app-only cards |
| UIX-02 | Book detail shows the same availability information and wording as the web (`BookAvailabilityInfo`, `CatalogDetailsPanel`) | Section "Book detail": `bookAvailabilityMessage`, metadata grid, copies list, public titles endpoint (probed, 200 unauthenticated) |
| UIX-03 | Fines show violation progress and the fine terms like `StudentFinesPage` and `ViolationProgress` | Section "Fines": finding that `ViolationProgress` and fine terms are staff-only on the web; student parity is the page itself. Open Question 2 |
| UIX-04 | Notifications follow the web's display rules (labels, grouping, wording) from `notification-display.ts` | Section "Notifications": the web has no grouping; icon by raw type, priority badge, exact copy |
| UIX-05 | Research items offer the web's citation copy (`research-citation.ts`) | Section "Citation": exact port plus test vector from the web's own test |
| UIX-06 | Status chips, colours and empty, loading and error states use the web's tokens and wording; cart-policy messages match `catalog-cart-policy.ts` | Sections "Tokens", "Cart policy messages" |
| VER-02 | Faculty see every faculty-only item and the faculty wording the web shows on its faculty routes | Section "Faculty": the web's faculty nav equals the student nav; D-11 premise about printing is wrong. Open Question 6 |
| VER-03 | The attendance pass and the library open status update the way the web's do, without restarting the app | Section "Live status": the web only polls; a Bearer phone can do the same; lifecycle plus `auth.tracked` design |
</phase_requirements>

## Project Constraints (from CLAUDE.md)

- Graphify first for codebase questions (`graphify query`), run `graphify update .` after code changes. [VERIFIED: `CLAUDE.md` Rules, "run `graphify query ...` before your first grep"]
- Never stage Ethan's dirty files (`.gitignore`, `.idea/*`, `.planning/config.json`, `gradle.properties`, `gradle-wrapper.properties`, `.cursor/`, `docs/qa/`, `ponytail/`, `.planning/state.json`); stage by explicit path. [VERIFIED: `CLAUDE.md` Session Learnings, "Implicit Rules"]
- Core Value: one account's data never leaks to another; session token never unprotected. All loads go through `auth.tracked`. [VERIFIED: `.claude/CLAUDE.md` "Core Value"]
- Production API only; the app cannot change server contracts. No credentialed device smoke by agents; no borrow submits on production. [VERIFIED: `.claude/CLAUDE.md` "Backend" constraint and `CLAUDE.md` "Device smoke"]
- Every change keeps existing unit tests green; new logic gets a test in the same change. Baseline commands: `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` (458 tests per variant per the invoking brief).
- Conventions: package names `com.example.stismartlib.ui.*` do not match folders; use `Elms*`/`Portal*` components; `MaterialTheme.colorScheme` tokens not raw hex; no `!!`; rethrow `CancellationException`; screens show `userFacingMessage(error, fallback)`, never raw `ApiException.message`; new `@Preview`s go in `ui/preview/ScreenPreviews.kt`; versions only via `gradle/libs.versions.toml`.
- Any new `mutableStateOf` list on a repository must be cleared by `clear()`, or `LogoutClearsStateTest` (reflection guard) fails.
- No emojis, no secrets, no student personal data in docs. Files should stay under about 800 lines (`DashboardListsRepository.kt` is 614, `DashboardScreen.kt` 784: do not grow them; extract new files).

## Summary

The web dashboard is one request, `GET /api/v1/dashboard`, that feeds every card at once. The app today assembles its dashboard from six separate list loads plus app-only content (a "Welcome" hero, a loan carousel, a "Recommended" strip of the first five catalog books, quick-stat tiles). Parity means rebuilding the student and faculty overview around the web's single payload and card order, and deleting the app-only content. Faculty get the same payload and the same page on the web; the app's `FacultyOverview` stub must be replaced by the shared dashboard with faculty wording.

The web has no realtime channel. Everything "live" is HTTP polling of plain REST GETs: the dashboard every 5 s while visible, the library schedule every 30 s (plus a local 60 s recompute of "closed now" in Manila time), the pending attendance confirmation every 3 s. All of these are Bearer-compatible (`requireJwtRoles`, GET is not blocked by `enforceLibraryOpen`). So D-04 is satisfied by replicating the polling in a lifecycle-aware foreground loop routed through `auth.tracked`; no separate fallback mechanism is needed. The app has no closed-now computation, no view-only banner, and loads the pass once per account.

Five premises in CONTEXT.md do not match the web source and need Ethan's decision before or during planning (see Open Questions): (1) the committed retheme (`#003399`, `#000d2b`) is not the web `main` palette (`#0b5ea2`, `#14151b`); (2) UIX-03's "violation progress and fine terms" are staff-only on the web; (3) D-11's "printing is hidden from faculty" is false, the web shows printing to faculty; (4) D-02's example (occupancy and announcement) is wrong, the web dashboard shows both; (5) D-03's per-card failure has no web equivalent because there is a single request.

**Primary recommendation:** Expand `UserDashboardDto` to the web's full `UserDashboardData` and build the overview as web-ordered cards from that one payload (whole-dashboard error state with last-good data retained), add a lifecycle-scoped poll helper (5 s dashboard, 30 s schedule, 60 s local recompute) routed through `auth.tracked`, port the pure web functions (citation, availability message, closed-now, cart-policy messages, notification display, status-tone map) as tested top-level Kotlin functions, and re-map `Color.kt` to the web `--sl-*` values after Ethan confirms.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Dashboard card data | API / Backend (`GET /api/v1/dashboard`, server formats dates) | Phone (parse, render) | Server computes counts, limits and clearance; phone must not recompute them |
| Library open/closed "now" | Phone (pure function over the schedule, Manila time) | API (schedule source) | Web recomputes locally every 60 s between 30 s fetches; same here |
| Live refresh | Phone (foreground poll) | API (plain GETs) | No server push exists on the web |
| Book availability text | Phone (pure function) | API (counts, copies) | Web computes it client side from counts |
| Citation text | Phone (pure function) | — | Web builds it client side |
| Cart-policy messages | Phone (pure function, `CartLimit.kt`) | API (cart-state, server rejects) | Web checks client side first |
| Status chip tone and colour | Phone (token map) | — | Presentation only |
| Fine totals | API (`fines/me` `summary`) | Phone | Web shows server summary; app sums locally today (drift risk) |
| Role gating of nav items | Phone (role check per item) | API (`requireJwtRoles` is the real boundary) | UI gating only hides; server enforces |
| Account isolation of live data | Phone (`auth.tracked`, `sessionWriteLock`) | — | Core Value |

## Standard Stack

No new dependencies. Everything is existing Kotlin, Compose, Retrofit, Gson, coroutines.

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Compose BOM / Material 3 | 2024.09.00 | UI, tokens via `MaterialTheme.colorScheme` | Already the app's UI toolkit [VERIFIED: `gradle/libs.versions.toml` read in session, `compose-bom` ref] |
| Retrofit + Gson | 2.11.0 | New DTO fields and the one new GET (`api/public/catalog/titles/{id}`) | Existing seam, `routedLibraryApi` fake works with it |
| kotlinx-coroutines-android | 1.9.0 | Poll loop (`delay`), `CancellationException` rule | Existing |
| androidx.lifecycle runtime ktx | 2.6.1 | Foreground gating. Declared: `androidx-lifecycle-runtime-ktx` ref `lifecycleRuntimeKtx = "2.6.1"` [VERIFIED: libs.versions.toml:8,31] | See Pitfall 4 |
| `java.time` (`Asia/Manila`) | JDK | Closed-now and 12-hour time formatting | `CampusZone`, `campusToday()` already in `data/LibrarySchedule.kt` |

### Supporting
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| JUnit 4.13.2 | 4.13.2 | Unit tests for all pure ports | Every new pure function |
| `routedLibraryApi` fake | in-repo | Repository tests with canned JSON | Dashboard parse, poll, late-reply |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| In-screen `LaunchedEffect` + `repeatOnLifecycle` | A Foreground service / WorkManager | Overkill; polling only matters while visible. Rejected |
| `lifecycle-runtime-compose` (`collectAsStateWithLifecycle`, `LocalLifecycleOwner`) | Plain `LifecycleEventObserver` | `PushOptInCard.kt` already imports `androidx.lifecycle.compose.LocalLifecycleOwner` [VERIFIED: PushOptInCard.kt:28], so the artifact resolves today; no new dependency |

**Installation:** none. **Version verification:** not applicable (no new packages; no registry installs).

## Package Legitimacy Audit

No external packages are installed by this phase. **Packages removed due to SLOP:** none. **Packages flagged SUS:** none. The audit table is not applicable.

## Architecture Patterns

### System Architecture Diagram

```
                      Foreground only (Lifecycle STARTED) and signed in
  +--------------------------+      tick 5 s / 30 s / 60 s local
  | Compose screen           |<---------------------------------+
  | (Dashboard, Attendance,  |                                  |
  |  Schedule, Notifications)|  reads mutableStateOf            |
  +-----------+--------------+                                  |
              | LaunchedEffect(accountId) + repeatOnLifecycle   |
              v                                                 |
  +--------------------------+   auth.tracked(fetch, setError)  |
  | LiveRefresh loop helper  |--------------------------------->+
  | (delay, backoff, stop on |        |
  |  cancel / sign-out)      |        v
  +--------------------------+  +-----------------------------+
                                | DashboardListsRepository     |
                                |  dashboard, librarySchedule, |
                                |  attendancePass (+ errors)   |
                                +-------------+---------------+
                                              | ApiClient.api (Bearer, no cookies)
                                              v
        GET /api/v1/dashboard (5 s)   GET /api/v1/library-schedule or notifications/schedule (30 s)
        GET /api/v1/attendance/pass (on enter + on focus)   GET /api/v1/notifications (30 s)
                                              |
        write only if session.isStillSignedInAs(accountId)  (late reply after sign-out dropped)
                                              v
              pure functions: computeLibraryClosedNow(schedule, now)  [60 s local tick]
              bookAvailabilityMessage, citation, cartPolicyMessage, notificationDisplay, statusTone
                                              v
              ElmsBanner (view-only), StatusBadge (tone map), cards
```

### Recommended Project Structure

```
app/src/main/java/
  data/
    LibraryOpenStatus.kt      # computeLibraryClosedNow + formatManilaTime12 (pure)
    LiveRefresh.kt            # poll loop helper (pure scheduling, testable with a fake clock/delay)
    BookAvailability.kt       # bookAvailabilityMessage (pure)
    Citation.kt               # buildApaResearchReference, buildApaBookReference (pure)
    CartPolicyMessages.kt     # strings (or extend CartLimit.kt)
    NotificationDisplay.kt    # icon-by-type + date format + priority (pure)
    StatusTone.kt             # resolveStatusTone(label) -> StatusTone enum (pure)
    DashboardData.kt          # UI model for the web payload + mapper
  network/dto/LibraryDtos.kt  # expand UserDashboardDto, closure startsAt/endsAt, book copies fields
  dashboard/overview/         # web-ordered cards; delete app-only cards
  components/PortalUi.kt      # StatusBadge tone, ElmsBanner solid error/success (plan 1 only)
app/src/test/java/com/example/stismartlib/
  LibraryOpenStatusTest, CitationTest, BookAvailabilityTest, StatusToneTest, NotificationDisplayTest,
  DashboardParityTest (fake API), LiveRefreshTest, FacultyParityTest
```

### Dashboard inventory (UIX-01, D-01 to D-03)

Source: `apps/web/src/features/dashboard/UserDashboardPage.tsx` (883 lines) and `features/dashboard/types.ts`. [VERIFIED: read this session from the web clone; file at `apps/web/src/features/dashboard/UserDashboardPage.tsx`]

Data: one `dashboardApi.user()` = `GET /api/v1/dashboard`. Payload `UserDashboardData`: `summary{activeLoans, activeBookCount, borrowingLimit|null, activeReservations, unreadNotifications, outstandingFines, clearanceStatus, clearanceComputedStatus?}`, `occupancy`, `currentLoan`, `reservation`, `printRequest`, `latestNotification`, `announcement`, `recentHistory[4]`, `recommendations[3]`, `profile{schedule[], nextClosure, mapPath}`, `clearanceSchedule?` (Students only: the controller adds it only when `actor.role === 'Student'` [VERIFIED: apps/api/src/modules/dashboard/dashboard.controller.ts:48-51]). Dates arrive preformatted as `'YYYY-MM-DD HH12:MI AM'` strings; faculty get the same payload with `borrowingLimit: null`.

Load behaviour: loads on mount; polls every 5 s while the tab is visible (`usePaymentUpdates(load, 5000)`), plus on focus and visibilitychange; `useAttendanceRefresh(load)` refetches on same-browser attendance events only.
- Loading: skeleton blocks.
- Failure with no data: card titled "Dashboard unavailable", a `NoticeBanner` (error), a "Try again" button.
- Failure with data: error banner above the retained data.
- There is no per-card failure on the web. Recommendation for D-03: show the web's whole-dashboard failure states; keep the last good payload (D-06); Phase 2's per-list errors stay for the other screens.

Order (top to bottom) and copy, all word for word:

| # | Card | Content and exact copy | Empty state |
|---|------|------------------------|-------------|
| 1 | Header | Chip `{role} workspace` (indigo for Faculty), program chip, today chip "Open · h:mm AM – h:mm PM" or "Closed today"; "Good day, {first}!"; subtitle Student: "Track your borrowing slots, reservations, fines, clearance standing, and today’s library hours." Faculty: "Manage your teaching loans, research access, print requests, and campus library status."; buttons "Browse catalog", "Browse research", "Borrow cart ({n})", "Refresh dashboard" | — |
| 2 | Banners | error banner, success notice with "Open borrow cart" | — |
| 3 | KPI strip (4 `StatCard`) | "Active loans" (note "No fixed borrowing limit" or "{n} slot(s) remaining"); "Requests & reservations" (notes "Ready for pickup" / "Active in queue" / "No active requests"); "Unread updates" ("Needs review" / "All caught up"); "Outstanding fines" (peso; "Settle before borrowing" / "All settled") | — |
| 4 | "Recommended for {program ?? 'you'}" / "Available to borrow" | up to 3 books; "{n} available"; View details; Borrow / In cart / Adding…; link "View all". Banners: "Settle your unpaid balance of {peso} before borrowing books." (action "View fines"); "Borrowing limit reached ({n} of {limit}). Return a book or remove an item from your cart to borrow another." (action "View my books") | "No available recommendations right now." |
| 5 | "Current loan" / "Return reminder" | StatusBadge, Due, shelf or barcode; link "Open my books" | "You have no active borrowed books." |
| 6 | "Book request" / "Cart and reservations" | "Queue position #n" / "Awaiting staff handover" / "Pickup by …"; link "View requests & reservations" | "No active book request." |
| 7 | "Print service" / "Latest request" | fileName, "{copies} copies · {printType}", status, cost, "View request" | "No active print request." + "Submit a print job" |
| 8 | "Recent borrowing" / "History preview" | 4 rows | "No borrowing history yet." |
| 9 | "Latest update" / "Notifications" | latest notification | "You are all caught up." |
| 10 | `DashboardQrPass` | "Entrance & desk pass", "Your permanent library QR", role chip; "ID · {schoolId}"; "Show this QR at the library entrance or service desk. Use the same code every visit."; link "Open QR attendance"; loading "Loading QR…"; error "Your QR could not be loaded. Open QR attendance to try again." | — |
| 11 | "Live campus status" / "Hours & occupancy" | Occupancy gauge (>= 85% "Very busy" red, >= 60% "Moderate" amber, else "Seats available" green), "{current} / {capacity}"; "{Day}: hours" or "Closed"; "Next closure: {date} · {reason}" or "No upcoming closure is posted."; links "Full schedule", "View library map" / "Floor plan" | — |
| 12 | "Clearance status" | "Approved by override" / "Requirements complete" / "Clearance overdue" / "Requirements to complete"; "Deadline: …" / "Keep your library obligations up to date." / "No schedule yet for clearance day." | — |
| 13 | "Library announcement · {priority}" | title, message; shown only if present | hidden |

Number 11's "View library map" and the Floor plan link: floor-plan is Phase 17; keep the existing floor-plan route link, add nothing new.

**App-only cards on the current app dashboard** (`dashboard/overview/DashboardOverviewScreen.kt`, 531 lines) and where the web shows each (D-02):

| App card | Web equivalent | Disposition |
|----------|----------------|-------------|
| "Welcome" hero ("Your library, made smarter" / "Books, requests, and visits in one place." / "Explore catalog") | none | Remove |
| Active loans carousel with "Bring this book to the library counter to return it…" | web "Current loan" card is a single card without that text | Replace with web card 5, drop the text |
| "Recommended" = first 5 catalog books | web uses server `recommendations[3]` ("Available to borrow") | Replace |
| Pill tabs "Dashboard" / "Updates" | none | Remove |
| QuickStat Unread / Fines tiles | web KPI strip (4 StatCards) | Replace |
| Printing card based on `readyPrint` | web "Latest request" (latest open request) | Replace |
| `LibraryPulseCards` occupancy and announcement | The web dashboard DOES show both (cards 11 and 13). CONTEXT D-02's example is wrong | Rework to web wording; keep, do not remove |
| `LibraryHoursCard` | web "Live campus status" hours line | Merge into card 11 |
| `PushOptInCard` | web has `DeviceNotifications` on the notifications page, not the dashboard | App-only (Phase 10 decision D-10/D-11). Open Question 11: keep since Phase 10 owns it |
| Buttons "Borrow cart / My QR / Browse research" | header buttons | Replace with header buttons |
| `FacultyOverview` stub ("Welcome to your dashboard") | same dashboard as students, faculty wording | Delete; use the shared page |

Data plan: add the missing fields to `UserDashboardDto` (`summary`, `currentLoan`, `reservation`, `printRequest`, `latestNotification`, `recentHistory`, `recommendations`, `profile`, `clearanceSchedule`), map them in `data/DashboardSummary.kt` (or a new `DashboardData.kt`), and hold them as one `dashboard` state on `DashboardListsRepository` with a `dashboardError` field; clear in `clear()`. Cart count and "In cart/Borrow" state come from the existing cart on `CatalogRepository`.

### Live status (VER-03, D-04 to D-06)

What the web does (all read this session from the web clone):

| Value | Mechanism | Interval | Notes |
|-------|-----------|----------|-------|
| Dashboard | `usePaymentUpdates(load, 5000)`: poll while visible + focus + visibilitychange | 5 s | Also `useAttendanceRefresh` (same-browser window events; `notifyAttendanceUpdated()` dispatches window events and a localStorage key; no server push) |
| Library open status | `useLibraryOpenStatus` -> `useLiveQuery('library-schedule', GET /api/v1/library-schedule)` | 30 s (`LIVE_REFRESH_MS = 30_000`) while `!document.hidden && navigator.onLine`; refetch on focus, online, offline, visibilitychange; failure backoff `min(30s, 1s * 2^failures)`; keeps last snapshot on error, no extra notice | Plus a 60 s tick recomputing `computeLibraryClosedNow(schedule, now)`; Student and Faculty only |
| View-only banner | `PortalLayout` fetches schedule on mount and every 60 s | 60 s | Title `Library Closed — View-Only Mode ({reason})`; body "Borrowing, reservations, check-ins, and printing transactions are disabled while the library is closed. You can continue viewing the catalog, your history, and library schedule."; link "View library schedule" |
| Attendance confirmation prompt | `AttendanceConfirmationPrompt` polls `GET /api/v1/attendance/confirmations/pending` | 3 s | New action; see Open Question 5 |
| Notifications inbox and schedule | `useLiveQuery` | 30 s | |

There is no WebSocket, SSE or push on the web for any of these. [VERIFIED: attendance-updates.ts and useLiveQuery.ts read in session; no EventSource/WebSocket usage in the files examined]

Bearer feasibility: production probes with a deliberately invalid Bearer token (no credentials, no sign-in) returned HTTP 401 `{"success":false,"code":"JWT_INVALID","message":"The access token is invalid or expired."}` for `api/v1/library-schedule`, `api/v1/notifications/schedule`, `api/v1/attendance/pass`, `api/v1/attendance/confirmations/pending`, `api/v1/dashboard`, `api/v1/user/service-charges` and `api/v1/fines/terms`. That proves each route is mounted and JWT-guarded (a Bearer header is what the guard reads), not that a real token succeeds. A real-token call was out of scope (no credentialed calls). Server code: user routes use `requireJwtRoles`; `enforceLibraryOpen` blocks only non-GET writes (403 `LIBRARY_CLOSED_VIEW_ONLY`); Bearer requests skip CSRF. [CITED: read from apps/api in the web clone; probes run 2026-12-10]

Recommendation (D-04 satisfied by replicating the polling): a foreground loop per screen, no extra fallback.

| Value | App interval | Where applied |
|-------|--------------|---------------|
| Dashboard payload | 5 s while Dashboard route is STARTED | Overview |
| Library schedule | 30 s fetch plus a 60 s local `computeLibraryClosedNow` recompute | Dashboard header chip, a view-only banner on the screens the web shows it on, Schedule |
| Attendance pass | on screen entry, on resume, and each 30 s while the Attendance screen is STARTED | AttendanceScreen, dashboard QR card |
| Notifications inbox | 30 s while Notifications screen STARTED | Notifications |

The pass is a permanent QR; what changes is the profile and the history. Matching the web, the attendance page refetches on focus. The 5 s dashboard poll costs one small GET; stop it when the route leaves STARTED to protect battery. [ASSUMED: acceptable battery cost; web uses the same 5 s]

Compose tie-in (design for the plan):
```kotlin
// shortcut: poll helper lives in data/LiveRefresh.kt so tests drive it without Compose
@Composable
fun LiveRefresh(accountId: Int, everyMs: Long, load: suspend () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(accountId, everyMs) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var failures = 0
            while (true) {
                val ok = try { load(); true } catch (e: CancellationException) { throw e } catch (_: Exception) { false }
                failures = if (ok) 0 else failures + 1
                delay(if (ok) everyMs else minOf(30_000L, 1_000L shl failures.coerceAtMost(5)))
            }
        }
    }
}
```
`load` calls the repository loader, which already wraps the fetch in `auth.tracked(fetch, setError, fallback) { write }`. `tracked` resets the error, fetches, and writes only `if (session.isStillSignedInAs(accountId))`, so a reply that arrives after sign-out or an account switch is dropped. [VERIFIED: AuthSessionRepository.kt:513-540, quoted: `synchronized(sessionWriteLock) { if (!session.isStillSignedInAs(accountId)) return` then `apply(value)`]. Keying `LaunchedEffect` on `accountId` cancels the loop when the account changes or the screen leaves composition. The loop runs only in STARTED, so it stops in the background (D-04) and on sign-out the whole dashboard shell leaves composition.

Backoff matches the web: `min(30s, 1s * 2^failures)`. On failure keep the old state, add no banner (D-06). Do not call `setError` visibly for poll failures once data exists (the web keeps the last snapshot silently for the schedule; for the dashboard it shows an error banner above retained data, so show that banner only on the dashboard).

Missing today in the app [VERIFIED by grep this session]: no `repeatOnLifecycle`, `ON_RESUME` or `LifecycleEventObserver` usage in `app/src/main/java` (only `PushOptInCard.kt` imports `LocalLifecycleOwner`). `LibraryApi` lacks `library-schedule`; the app uses `notifications/schedule` (both are mounted; they return the same shape on the web side. Open Question 9). `LibraryClosureDto` carries only `date` and `reason` so closure `startsAt`/`endsAt` are dropped. The closed-now algorithm to port, exact:

```
manilaParts(now): shifted = now + 8h; date = ISO date; time = "HH:mm"; dayOfWeek = Sunday?7:getUTCDay
computeLibraryClosedNow(schedule, now):
  if schedule null or weekly not array -> closed=false, reason=""
  closure = upcomingClosures.find(date == today)
  if closure:
    if closure.startsAt && closure.endsAt:
      if time >= startsAt && time < endsAt -> closed, "{reason} ({h:mm AM} – {h:mm PM} Manila time)"
    else -> closed, "{reason} (Closed all day)"
  todayRule = weekly.find(dayOfWeek)
  if !todayRule || !isOpen || !opensAt || !closesAt -> closed, "Scheduled weekly closed day"
  if time < opensAt || time >= closesAt -> closed, "Outside library operating hours ({open} – {close} Manila time)"
  else open
```
[VERIFIED: apps/web/src/features/notifications/useLibraryOpenStatus.ts:16-61, copied above] and `formatManilaTime12`: `hours24 % 12 || 12`, minutes unchanged, `AM`/`PM` by `hours24 >= 12`, `'—'` for empty [VERIFIED: LibrarySchedulePage.tsx:194-200].

Where the web shows the closed state (so the app does the same, no new actions): banner in `PortalLayout`; `BookCatalog` ("The library is currently closed ({reason}). You can browse the catalog, but borrowing, reservations, and scheduling are disabled until the library reopens."); `BookCart` ("The library is currently closed ({reason}). Checking out borrow requests is disabled until the library reopens."); `StudentPrintingPage`; `UserAttendancePage` ("The library is currently closed ({reason}). Attendance check-in is disabled until the library reopens."). Disabling the borrow/reserve buttons while closed is a behaviour the web has and the app does not; the server enforces it too (non-GET writes get 403 `LIBRARY_CLOSED_VIEW_ONLY`), so the app only needs the banner and disabled buttons, not new server contracts. Printing and attendance are Phase 14+ territory only for new actions; the banner text for them is parity content and can land here.

### Book detail (UIX-02)

Web `BookOverview.tsx` (the patron detail) [VERIFIED: read in session]: eyebrow "Book overview", title "Complete catalog record"; category chip; availability StatusBadge (success if `available>0`, error if `total==0`, else warning); metadata grid ISBN, Category, Publication year, Publisher, Shelf location, Current condition, "Available stock" = "{available} of {total} copies" (each "Not recorded" when empty); "View location" button; `BookAvailabilityInfo`; `CatalogDetailsPanel`; "Schedule borrowing" (Phase 14, leave out); "Individual copies" table with columns "Accession & barcode", availability badge, "Condition", "Shelf" / "Dewey: {code ?? 'Not assigned'} {desc}" and empty "No active copies are recorded."; "Generate APA reference" (dialog "APA 7th Edition reference", "Copy to clipboard" / "Copied"); footer shelf location or "Shelf not recorded"; buttons "Borrow book" / "Reserve book" / "In borrow cart" / "Reserved" / "Please wait…"; side panel "Availability {a} / {t} copies" with "Ask desk for shelf location". Refetches every 30 s while visible and on focus.

`bookAvailabilityMessage`, exact [VERIFIED: apps/web/src/features/catalog/BookAvailabilityInfo.tsx]:
```
if (available>0) return null
if (total<=0) 'No physical copies are recorded.'
if (borrowed===total) 'All copies are currently borrowed.'
if (reserved===total) 'All copies are currently reserved.'
if (borrowed>0) 'No copies available. Some copies are still borrowed.'
else 'No copies are currently available.'
```

`CatalogDetailsPanel` (patron, read-only): "Catalog information & digital books"; "Copyright year" ("Not recorded"), "Edition / pages" ("{edition || 'Not recorded'} · {pages ?? 'Unknown'} pages"), "Resource type", "Programs / courses" ("Not assigned"), Synopsis, Glossary, "Physical copies" ("Each keeps its own shelf assignment." with "{shelf}, Column {c}, Row {r} · {availability}"), "Digital files" ("Download {name}" linking `/api/public/catalog/files/:id`, or "No digital file uploaded."), loading "Loading catalog information…".

Data: `GET /api/public/catalog/titles/:id`, public and unauthenticated. Probed against production without credentials: HTTP 200, keys `id,title,kind,coverImagePath,isbn,publisher,publicationYear,callNumber,category,department,author,copyrightYear,edition,pages,synopsis,glossary,version,typeId,resourceType,programs,courses,copyCount,borrowed,reserved,available,abstract,copies,files`, with `copies[]` rows `{deweyCode, deweyDescription, id, accession, barcode, shelf, shelfColumn, shelfRow, version, condition, availability}` (counts arrive as strings). [VERIFIED: curl probe 2026-12-10, response parsed with python]. This one endpoint supplies the borrowed/reserved counts, condition, copies and Dewey that the app's `BookCatalogItemDto` lacks; the authenticated `GET /api/v1/catalog/books/:id` also returns `borrowedCopiesCount`, `reservedCopiesCount`, `currentConditionStatus`, `copies[...]` [CITED: web `fetchBookOverview`; field names not re-probed]. Use the public endpoint for the details panel (no token needed, but still call it through the account guard so nothing writes after sign-out), and the existing `GET catalog/copies/{barcode}` for the barcode view that `CopyDetailsSection` already covers (the web's `BookDetailDrawer` equivalent).

App today (`BookDetailScreen.kt`, 206 lines, read this session): simple StatusBadge ("Available"/"Reserved"), `availabilityLabel()` "n of m available", InfoLine fields, `CopyDetailsSection(previewBarcode)`, buttons APA, view on floor plan, add to cart, view cart, reserve; Toasts for cart messages; no live refresh, copies list, condition or Dewey.

### Fines (UIX-03)

`StudentFinesPage.tsx` [VERIFIED: read in session]: eyebrow "Account payments", title "Library fines", description "Review overdue fines and replacement charges, pay eligible balances online, or settle in cash at the counter."; StatCards "Total assessed", "Outstanding balance", "Payments applied" from the server `summary.assessed / outstanding / collected` (`GET /api/v1/fines/me?...period=custom&from=2000-01-01&to=<today>&page=1&limit=100`); info banner "How to pay": "Select Pay beside an eligible charge, or bring your school ID to pay in cash at the library counter. Confirmed payments appear in Transactions." (action link "Transactions"); table "Fine and replacement-charge history" / "All overdue fines, infractions, and replacement charges on your account" with columns "Charge & reason", "Type & date" ("{typeLabel} · {date}"), "Assessed", "Payments applied", "Balance", "Status", "Actions"; "Waived or reduced: {fineMoney}" when adjusted > 0; empty "You have no fine records."; plus `ServiceChargesPanel` ("Other service charges" / "Only received money counts as collections." / "No other service charges." / "Loading service charges…") from `GET /api/v1/user/service-charges?page=`. The web calls `paymentsApi.sync()` first (Phase 15, leave out).

Critical finding: `ViolationProgress.tsx` is used only by the staff `ViolationRecordForm`, and `finesApi.terms()` is not used on the student page. So the student web page has no "violation progress" widget or "fine terms" panel. The student-visible equivalent is the Infraction rows in the fine history (type label) and the "How to pay" text. UIX-03 as worded cannot be met literally. Recommend: implement the student page's content (summary from the server, "How to pay", history columns/wording, "Waived or reduced"), and record the requirement as met by parity with `StudentFinesPage`. Open Question 2.

App `FinesScreen.kt` (221 lines) is close but differs: stat label "Cash payments recorded" (should be "Payments applied"), totals summed locally (should use server `summary`; drift risk), no description under the title, copy "No fines" / "You're all clear…" (should be "You have no fine records."), and a "Cash payment at the library counter… Online payment is not available" card. Phase 15 adds Pay: leave a slot for the row action and use the web's "How to pay" banner only when Pay ships; before that, show the cash-only wording the app has but note the web's text mentions "Pay" (Open Question 3). Do not build the Pay button.

### Notifications (UIX-04)

Web `notification-display.ts` and `NotificationCenterPage.tsx` [VERIFIED: read in session]. There is NO grouping on the web: a flat list in server order. Display rules:
- Icon by `type`: 'Due Date' and 'Overdue Penalty' -> CalendarClock; 'Reservation Arrival' -> BookMarked; 'Printing Update' -> Printer; 'Announcement' -> Megaphone; anything else -> Bell. (The server also emits types such as 'Clearance' and 'Return' [VERIFIED: grep of `triggerType:` in apps/api/src], which get the Bell fallback.)
- Meta line "{type} · {date}" with the raw type string, a priority `StatusBadge` (Normal / Important / Urgent), an unread dot, a per-item delete button.
- `formatNotificationDate`: en-US medium date + short time, Asia/Manila.
- Page: eyebrow "Activity center", title "Notifications", description "Due reminders, reservation updates, printing progress, schedules, and announcements."; buttons "Mark all read", "Delete all"; confirm dialog title "Delete all notifications?", body "This will clear every notification currently in your inbox. This action cannot be undone." and "You can continue receiving new alerts and announcements after clearing your inbox.", buttons "Cancel" / "Delete notifications" ("Deleting…"); sections "Inbox", "{n} unread", "Loading notifications…", error "Notifications could not be loaded. Choose Refresh to try again.", empty "No notifications yet."; "Library schedule" card ("Campus hours (12-hour AM/PM)", days, "Closed") and "Upcoming closures" card (date, `· h:mm – h:mm` or `· All day`, reason; "No upcoming closures are recorded."). Polls every 30 s.

Gaps in `NotificationsScreen.kt` (361 lines) and `DashboardListsRepository.loadNotifications()`: invents categories (Books/Printing/Reminders/General) by substring match instead of showing the raw type; ignores `priority` (the DTO has it, unused); uses a Bell for all rows; wording differs ("You're all caught up", "Mark all as read", "Clear all"); closure rows ignore `startsAt`/`endsAt`; schedule times are 24-hour (`DayHours.label` "08:00 – 17:00"). Phase 10 notification tap routing (`NotificationRoute.kt` allowlist) stays as is.

The schedule page on the web (`LibrarySchedulePage.tsx`): "Regular hours" / "Weekly operating hours" / "All times shown in 12-hour Manila time (PHT)."; today's row marked "Today"; day pill "{open} – {close}" or "Closed"; "Schedule exceptions" / "Upcoming closures & time windows" / "These dates and closure hours override the regular weekly hours."; consecutive closure dates are grouped (`groupConsecutiveClosures`, `formatClosureRange`), with "Library closed for {n} days: {reason}" and "All day" or "{start} – {end}"; empty "Regular weekly hours apply" / "No upcoming closures are scheduled."; header "Library schedule" / "Weekly hours, closure dates, and closure time windows in Manila time (PHT)." and today chip "Open today · {open} – {close}" / "Closed today"; loading "Loading library schedule…". [VERIFIED: LibrarySchedulePage.tsx:186-372,490-540]

### Citation (UIX-05)

Port exactly [VERIFIED: apps/web/src/features/catalog/research-citation.ts and book-citation.ts, read in session]:
```kotlin
private fun period(v: String) = if (Regex("[.!?]$").containsMatchIn(v)) v else "$v."

fun buildApaResearchReference(authors: String, publicationYear: Int?, title: String, department: String): String =
    "${period(authors.trim().ifEmpty { "Unknown author" })} (${publicationYear ?: "n.d."}). *${title.trim()}* " +
        "[Unpublished undergraduate thesis, ${department.trim()}]. STI College Ormoc."

fun buildApaBookReference(author: String, year: Int?, title: String, publisher: String?): String =
    "${period(author.ifBlank { "Unknown author" })} (${year ?: "n.d."}). ${period(title)}" +
        (publisher?.takeIf { it.isNotBlank() }?.let { " ${period(it)}" } ?: "")
```
Test vectors (the web's own tests): research: authors `Dela Cruz, J. P., & Santos, M. R.`, year 2026, title `SmartLib: A web and mobile-based smart library system`, department `BS Information Technology` -> `Dela Cruz, J. P., & Santos, M. R. (2026). *SmartLib: A web and mobile-based smart library system* [Unpublished undergraduate thesis, BS Information Technology]. STI College Ormoc.` Book: `Martin, R. C. (2008). Clean code. Prentice Hall.` The literal `*` asterisks are kept (the web shows them as text). Add edge cases: null year -> `n.d.`, blank author -> `Unknown author.`, author already ending in a period/question mark, trailing whitespace.

Today's app strings are wrong and must be replaced: `Book.apaCitation() = "$author ($yearPublished). $title. $publisher."` and `Research.apaCitation() = "$author ($yearPublished). $title. $schoolName."` in `data/models/LibraryModels.kt` around lines 394-400 [VERIFIED by summary of earlier read; re-read before editing]. A "Generate APA reference" AppDialog with a Copy button already exists on book and research detail; keep the interaction (discretion) and swap the text source. The research detail also needs the web's `ResearchOverview` labels: Department, Year ("Not recorded"), Shelf location, Adviser, Abstract section, "View only" chip + access badge, error title "Research details unavailable", "Loading research details…"; `ResearchCatalog` page text "Search undergraduate theses and capstone papers for in-library reference and APA citation.", "APA reference guide", "APA 7: Author. (Year). Title [Unpublished undergraduate thesis, Department]. STI College Ormoc.", "In-library reference only. Select any paper to read its abstract and generate an APA citation."

### Tokens, states, cart-policy messages (UIX-06, D-07, D-09)

Web `--sl-*` tokens (main branch `index.css`, read in session) [VERIFIED: apps/web/src/index.css]:

```
Light:  brand #0b5ea2 (hover #094e87, active #073e6c, soft rgba(11,94,162,.10)); accent #FFF200; accent-ink #132a3f; sidebar #132a3f
        bg #f7f9fc; elevated #ffffff; subtle #f1f5f9; muted/hover rgba(19,42,63,.045)
        text-header #132a3f; text #1e293b; secondary #475569; muted #64748b
        border rgba(19,42,63,.12); strong .24
        error #b42318 (soft #fef2f2, border #fecaca, ink #991b1b)
        success #166534 (soft #f0fdf4, border #bbf7d0)
        warning #b45309 (soft #fffbeb, border #fde68a, ink #92400e)
        info #0b5ea2; teal #0f766e; indigo #4f46e5
Dark:   bg #14151b; elevated #1e202b; subtle rgba(255,255,255,.06); muted/hover .08
        text-header #f7f9ff; text #e9eef8; secondary rgba(247,249,255,.78); muted .60
        border rgba(255,255,255,.14); strong .26
        error #dc2626 (soft rgba(180,35,24,.24), ink #fca5a5)
        success #166534 (soft rgba(22,101,52,.26), ink #86efac)
        warning #d97706 (soft rgba(180,83,9,.26), ink #fcd34d)
        info #3892e0 (soft rgba(56,146,224,.22), ink #93c5fd)
```

Retheme discrepancy (decision needed): commit e331fb1 ("align colours with the web's STI navy and dark palette") set brand `#003399`, dark background `#000d2b`, elevated `#001a4d`, dark error `#ffb4ab`. Web `main` (34dac1a) uses `#0b5ea2`, `#14151b`, `#1e202b`. `#003399` and `#000d2b` appear only on older web branches (about 48 branches searched) and a few legacy admin components, and on main only in `index.html`'s dark `theme-color` meta and the LoginPage gradient. The pre-retheme `Color.kt` already matched `#0B5EA2`/`#14151B`/`#22232E` and `.claude/skills/sti-design-system/SKILL.md` still documents those. D-07 and D-09 require an exact match to the web, so plan 1 re-maps `Color.kt`/`Theme.kt` to the `--sl-*` values above. Keep what the retheme got right: error `#b42318`, success `#166534`. Open Question 1; do this only after Ethan confirms, since D-08 assumed the older palette.

Status chip tone map (`resolveStatusTone`, input normalised to lowercase with underscores) [VERIFIED: apps/web/src/components/ui.tsx]:
- Error: overdue, blocked, unpaid, not_cleared, failed, lost, damaged, for_repair, mismatch, rejected, reversed, out_of_stock, empty, urgent
- Warning: due_today, low_stock, accruing, pending, queued, printing, partially_paid, reserved, refund_pending, refund_needs_review, needs_review, preparing, awaiting_handover, waiting_for_a_copy, pending_pickup, in_request_queue, processing, fair, important, upcoming
- Success: available, in_stock, cleared, paid, completed, collected, claimed, ready_for_pickup, ready, published, open, good, resolved, verified, approved, qr_ready
- Info: active, borrowed, scheduled, in_progress, inside, available_for_viewing, issued, recorded
- Neutral (default for unknown): returned, archived, deactivated, cancelled, canceled, expired, waived, voided, superseded, unfulfilled, closed, inactive, unavailable, not_registered, exited, draft, refunded, qr_unavailable, normal

Chip colours: error `#fef2f2`/`#991b1b` ring `#fecaca` (dark rgba(180,35,24,.26)/`#fca5a5`); warning `#fffbeb`/`#92400e`/`#fde68a` (dark rgba(180,83,9,.28)/`#fcd34d`); success `#f0fdf4`/`#166534`/`#bbf7d0` (dark rgba(22,101,52,.28)/`#86efac`); info rgba(11,94,162,.10)/`#0b5ea2` (dark rgba(56,146,224,.22)/`#93c5fd`); neutral `#f1f5f9`/`#475569`/`#cbd5e1` (dark white 10% / `#cbd5e1`). Label = value with underscores replaced by spaces, with an icon. `NoticeBanner`: error and success are SOLID fills (`#b42318` and `#166534`, white text); warning soft amber; info soft info. `StatCard`: warning and error get a 3 px left accent border. `EmptyState`: icon tile + title + description.

Current app components [VERIFIED: PortalUi.kt read this session]: `StatusBadge(label, warning: Boolean)` has only two looks (surfaceVariant or `AccentYellow35`); `ElmsBanner` has tones Error/Success/Info with `error.copy(alpha=.12)` backgrounds, not the web's solid fills; `StatCard(label, value, note, icon, highlight)` has no warning/error accent; `ElmsEmptyState(title, description, actionLabel, onAction)` has no icon tile; `ElmsLoadingBlock` is a spinner (web uses skeleton blocks). `StatusBadge` has 17 call sites across screens (ClearanceScreen, FinesScreen x2, ProfileScreen, BookCartScreen, BookCatalogScreen, BookDetailScreen, CatalogViewToggle, BorrowingHistoryScreen, MyBooksScreen, DashboardOverviewScreen, PrintingServiceScreen x2, AttendanceScreen, ResearchCatalogScreen, ResearchDetailScreen, ReserveBookScreen, GlobalSearchScreen). Plan: add `StatusBadge(label)` that derives the tone from `resolveStatusTone(label)` and keep an overload for the old `warning` parameter until callers migrate, so one plan does not have to touch 17 files at once. There is one raw colour in a screen file: `DashboardComponents.kt:388 isCompleted -> Color(0xFF166534)` [VERIFIED: grep]; move to a token. Add a Warning and Info token set (`warningSoft`, `infoSoft`, etc.) as extra properties (an `extended colours` object read via a `CompositionLocal`) because `MaterialTheme.colorScheme` has no warning/success slot.

Cart-policy messages (web `catalog-cart-policy.ts`, `book-cart.ts`, `TitleAlreadyActiveDialog.tsx`) [VERIFIED: read in session]:
- `'Research and thesis records are view only and cannot be added to a borrowing cart.'` (code `RESEARCH_VIEW_ONLY`)
- `'This book is already in your borrow cart.'`
- `` `Your cart can hold ${limit} books. Remove one before adding another.` ``
- `` `You already have ${title}. Another copy of the same book cannot be borrowed while it is on an active loan or request.` `` and, for several titles, `You already have these books: {titles}. Another copy of the same book cannot be borrowed while it is on an active loan or request.`; dialog title "You already have this book", extra line "Find it in My books or Borrowing history.", buttons "View my books" / "Close"
- Default limit: Student 2, Faculty none (null)
- Cart page: "Your cart is empty"; banners "Settle the outstanding library balance of ₱{amount} before borrowing." (action "View fines") and "One or more books in your cart no longer have an available copy. Uncheck or remove unavailable books before checking out."
The app today has only the "Your cart can hold…" string (`BookDetailScreen.kt:139`), the Toast "Book is already in cart" (wording differs), and `AddToCartResult { Success, AlreadyInCart, LimitReached }` (`data/models/LibraryModels.kt:328`, `CatalogRepository.addToCart`). `CartLimit.kt` has `cartLimitFor`/`cartLimitDescription`. Put the message strings in a pure function and test them; the "already on an active loan" case uses `syncCartWithServer` / `cartAfterSync` (`CartFlowTest` covers sync) and `GET borrow/cart-state` `activeTitleIds`.

### Faculty (VER-02, D-10, D-11)

The web's faculty routes (`App.tsx` ~193-212) are the same page set as student routes; `userNav(role)` produces the same 15 items with only the route prefix changing: Dashboard; Library catalog; Research & thesis; Library schedule; Library floor plan; Book cart; Requests & reservations; My books; Borrowing history; Printing service; QR attendance; Fines; Transactions; Clearance status; My profile. [VERIFIED: App.tsx and PortalLayout.tsx read in session]. Faculty-only differences on the web: dashboard chip "Faculty workspace" (indigo `#4f46e5`), the faculty subtitle, `/faculty` prefix, no fixed borrowing limit (cart limit null; "No fixed borrowing limit"), and notification action-path rewriting `/student/` to `/faculty/` (the app's `NotificationRoute.kt` already accepts both roots). Server: `/api/v1/printing` allows Student and Faculty.

D-11 premise is false. The web does not hide printing from faculty; the app's `drawerItems()` hides `PrintingService` unless `userType == UserType.STUDENT` (`DashboardScreen.kt:757`). Per D-11's own rule ("faculty see exactly what the web shows"), printing must be SHOWN to faculty. `docs/wiki/web-vs-mobile-comparison.md` line 67 ("printing is student-only in both") is also wrong and should be corrected. Other faculty gating to review: `DashboardOverviewScreen.kt:78` (faculty gets the stub `FacultyOverview`), `ProfileScreen.kt:66` (`isStudent`; the web profile page is shared), `CartLimit.kt:12` (`UserType.STUDENT` limit 2, faculty none: correct). Item-by-item drawer check: the app drawer lacks "Library schedule", "QR attendance" and "Transactions" entries that the web nav has; schedule is embedded in Notifications and attendance is reached from the dashboard; Transactions is Phase 16. Adding a "Library schedule" drawer item is a small nav addition inside parity scope (Open Question 10); do not add Transactions.

Faculty proof (D-10): fake-API tests with a faculty session (`signedInSession` with a faculty role, `UserType.FACULTY` from `fromServerRole`) asserting the shared dashboard payload maps with `borrowingLimit = null` ("No fixed borrowing limit"), the faculty subtitle and chip, printing present in `drawerItems`, and the cart limit null; previews via `PreviewApp(UserType.FACULTY, ...)` in `ScreenPreviews.kt`; one emulator check of those previews in light and dark. No faculty sign-in on production.

### Anti-Patterns to Avoid
- Building the dashboard from many list loads again: the web is one request; keep one `dashboard` state and one error.
- Recomputing totals locally (fines, borrowing limit, clearance status): use the server values like the web.
- A `while(true)` poll in a screen without `repeatOnLifecycle` or without `auth.tracked`: it keeps polling in the background and can write after sign-out.
- Adding new `mutableStateOf` state without clearing it in `clear()`.
- Hard-coding hex in screens; add tokens.
- Catching `Exception` in the poll loop without rethrowing `CancellationException` (breaks cancellation; `ReviewFixesTest.cancellationStillPropagates` enforces this style).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Account-safe loading | A new guard | `auth.tracked(fetch, setError, fallback) { write }` | Already drops late replies after sign-out [VERIFIED: AuthSessionRepository.kt:517-540] |
| Error text | Raw `ApiException.message` | `userFacingMessage(error, fallback)` | Project rule |
| Manila date/time | Custom offset maths | `CampusZone`/`campusToday()` and `java.time` | Existing `data/LibrarySchedule.kt` |
| 12-hour time | Locale formatter | A 5-line `formatManilaTime12` port | Matches the web byte for byte; `ui/format/LibraryDates.kt` formatters do not cover `HH:mm` strings |
| Status chip colour | Per-screen `when` | One `resolveStatusTone` | One source for the web's map |
| Test API | Mockito | `routedLibraryApi` fake + `ApiClient.apiOverride` | No MockK/Robolectric in the project |
| Clipboard | A new helper | existing APA dialog Copy | Already built |

**Key insight:** Parity here is mostly copying small, exact web functions and strings; the risk is drift from the web text and from the account-isolation rule, not algorithmic difficulty.

## Common Pitfalls

### Pitfall 1: Palette mismatch hides in "matches the web"
**What goes wrong:** The retheme is already committed and looks right in isolation, but the values are not the web's.
**Why:** D-08 was written against an older palette. **How to avoid:** Re-map to `--sl-*` after Ethan confirms; compare on the emulator in light and dark. **Warning signs:** brand `#003399` or dark bg `#000d2b` in `Color.kt`.

### Pitfall 2: D-03 per-card errors cannot exist on a single payload
**What goes wrong:** Plans promise per-card error states that the web does not have. **How to avoid:** Whole-dashboard failure state ("Dashboard unavailable", error banner, "Try again") with last-good data retained.

### Pitfall 3: Polling writes after sign-out or account switch
**How to avoid:** Every poll body goes through `auth.tracked`; key the effect on `accountId`; test with `LateReplyAccountGuardTest`'s pattern (a reply that arrives after `logout` must not land).

### Pitfall 4: Polling in the background
**What goes wrong:** `LaunchedEffect` alone keeps running when the app is backgrounded but the route is still composed. **How to avoid:** `repeatOnLifecycle(STARTED)`. `repeatOnLifecycle` needs lifecycle-runtime-ktx 2.4+; the catalog has 2.6.1 [VERIFIED: libs.versions.toml:8]. If `androidx.lifecycle.compose.LocalLifecycleOwner` is unavailable at that version, use `LocalContext`-free `LocalLifecycleOwner` from `androidx.compose.ui.platform`; the existing import in `PushOptInCard.kt` shows what compiles today.

### Pitfall 5: `LogoutClearsStateTest` failures
New `mutableStateOf` fields (dashboard, dashboardError, schedule snapshot) must be reset in `clear()`.

### Pitfall 6: 24-hour vs 12-hour and the missing closure window
`toSchedule()` drops `startsAt`/`endsAt`; add them to `LibraryClosureDto` and `LibraryClosure`, then update `LibraryScheduleTest`.

### Pitfall 7: Preformatted server dates
The dashboard payload already carries `'YYYY-MM-DD HH12:MI AM'` strings; do not re-parse them with `formatDateTime` (ISO instant only) or they fall back to the raw string. Show them as the web does.

### Pitfall 8: Release variant
`isMinifyEnabled = false` today so Gson DTOs survive; if Phase 13 adds DTO classes keep the project's nullable-with-default pattern so partial payloads parse. Run both `testDebugUnitTest` and `testReleaseUnitTest`.

### Pitfall 9: Disabling borrow while closed only client-side
The server already refuses non-GET writes (`LIBRARY_CLOSED_VIEW_ONLY`); client disable is UX only. A stale local clock must not block a valid borrow permanently: recompute every 60 s and re-fetch every 30 s.

## Code Examples

### Closed-now (port), signature
```kotlin
data class LibraryOpenStatus(val closed: Boolean, val reason: String)
fun computeLibraryClosedNow(schedule: LibrarySchedule?, now: Instant = Instant.now()): LibraryOpenStatus
```
Test with fixed instants: closure all-day, timed closure inside/outside, weekly closed day (Sunday = 7), before open, at close boundary (`time >= closesAt` is closed), schedule null (open, empty reason), midnight rollover at Manila +08:00.

### Status tone
```kotlin
enum class StatusTone { Error, Warning, Success, Info, Neutral }
fun resolveStatusTone(raw: String): StatusTone {
    val key = raw.trim().lowercase().replace(Regex("[\\s-]+"), "_")
    return when (key) { /* the five sets above */ else -> StatusTone.Neutral }
}
```
[ASSUMED: the web's normalisation regex; read `resolveStatusTone` in `components/ui.tsx` and copy its normalisation exactly before coding]

### Fake-API repository test pattern
```kotlin
// Source: app/src/test/java/com/example/stismartlib/AttendanceHistoryTest.kt (read in session)
ApiClient.apiOverride = routedLibraryApi(reply = ::reply)
private fun reply(request: Request): Pair<Int, String> = when (request.url.encodedPath) {
    "/api/v1/dashboard" -> 200 to """{"success":true,"data":$dashboardJson}"""
    else -> 404 to ""        // unknown paths fail loudly
}
```
Setup: `FakeSessionStore(signedInSession())`, `ApiClient.initialize(store)`, `LibraryRepository(store, clock = { 0L })`, `repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")`; teardown nulls `apiOverride` and `onSessionEnded`. [VERIFIED: CartFlowTest.kt:1-60 and AttendanceHistoryTest.kt:1-60]

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| App-only dashboard assembled from six lists | One `GET /api/v1/dashboard` payload, web card order | This phase | Remove hero, carousel, tabs, quick stats |
| Load pass once per account | Refetch on resume and every 30 s while visible | This phase | Pass wording on `AttendanceScreen` is stale: "Staff select the service or visit purpose." vs web "Show this QR at the entrance or service desk. Keep this account open when scanned so you can confirm your visit purpose and exit." |
| Local category inference for notifications | Raw type + priority + per-type icon | This phase | Delete category tabs |
| `StatusBadge(warning)` | Six-tone map | This phase | Callers migrate gradually |

**Deprecated:** the app's `Research.apaCitation()` / `Book.apaCitation()` formats (replace with the ports).

## Runtime State Inventory

Not a rename or migration phase. None — no stored data, service config, OS registration, secrets or build artifacts carry a renamed string. Verified by scope: the phase changes UI content and adds read-only loads.

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | A 5 s dashboard poll is acceptable battery cost while the route is STARTED | Live status | Could drain battery; mitigate with a 15 s interval (Ethan's call, D-04 discretion) |
| A2 | `resolveStatusTone` normalisation regex is `lowercase + spaces/hyphens to underscore` | Code Examples | A status with a space or hyphen maps to Neutral wrongly; read the web source line before coding |
| A3 | `notifications/schedule` and `library-schedule` return the same shape and values | Live status, Open Question 9 | Closed-now could differ between screens; probe is not possible without a token, so port from the DTO the app already parses and verify the field names (`dayOfWeek`, `isOpen`, `opensAt`, `closesAt`) in `LibraryDtos.kt:164-180` before coding |
| A4 | Production runs the web `main` at 34dac1a (the clone) | whole doc | Production could lag; unauthenticated probes confirm routes exist (401 not 404) but not payload shape |
| A5 | The student web attendance page copy was read correctly for the pass wording | State of the Art | Minor wording drift |
| A6 | `lifecycle-runtime-ktx` 2.6.1 provides `repeatOnLifecycle` and `androidx.lifecycle.compose.LocalLifecycleOwner` resolves (existing import compiles) | Pitfall 4 | Fall back to `androidx.compose.ui.platform.LocalLifecycleOwner` |
| A7 | Dashboard card "Clearance status" for faculty is absent because `clearanceSchedule` is Student-only | Dashboard inventory | If the web hides the whole card for Faculty, the app should too; check the card's render guard in `UserDashboardPage.tsx` |

## Open Questions

1. **Retheme palette vs web main (needs Ethan).**
   - Known: e331fb1 uses `#003399`/`#000d2b`/`#001a4d`; web main uses `#0b5ea2`/`#14151b`/`#1e202b`.
   - Unclear: whether Ethan wants the older Lumo navy deliberately.
   - Recommendation: re-map to web main in plan 1 (D-07 and D-09 say exact match). Ask before executing.
2. **UIX-03 wording.** Violation progress and fine terms are staff-only on the web. Recommendation: reinterpret as parity with `StudentFinesPage` (summary, history, "How to pay", "Waived or reduced") and amend REQUIREMENTS.md and ROADMAP SC2 text.
3. **Fines "How to pay" text before Pay exists (Phase 15) and "Other service charges".** Recommend: show the web banner text only once Pay ships; until then keep a cash-only line. Include the read-only "Other service charges" list? It is read-only content the web shows today; recommend include (`GET api/v1/user/service-charges`) or defer to Phase 15/16, Ethan's choice.
4. **D-03 per-card errors.** Single request on the web; recommend whole-dashboard error state with retained data.
5. **Attendance confirmation prompt** (`attendance/confirmations/pending`, polled every 3 s; shows a modal where the patron picks purpose and confirms entry or exit after staff scan their QR; `POST .../{id}/confirm` and `.../cancel`). The app has no equivalent and `LibraryApi` lacks it. It is a new action, outside "no new actions" scope. Recommend defer to its own phase and tell Ethan, because without it a student's QR scan flow on the web has a step the phone cannot do.
6. **Faculty printing.** Show it (web shows it). Confirm.
7. **Closure `startsAt`/`endsAt`.** Server returns them; add to the DTO and model.
8. **Book APA** (`book-citation.ts`) is included with research citation.
9. **Which schedule endpoint to poll.** The web polls `GET /api/v1/library-schedule`; the app uses `notifications/schedule`. Recommend keep `notifications/schedule` (already parsed and tested) unless a token-bearing check shows differing payloads.
10. **"Library schedule" drawer item.** The web nav has it; the app embeds it in Notifications. Recommend add a drawer item (nav pattern unchanged).
11. **`PushOptInCard` on the dashboard** is app-only (Phase 10 decision). Recommend keep; it is a Phase 10 deliverable, not parity content.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK | Gradle tests | yes | OpenJDK 25.0.4.1 (project targets Java 11 source) | — |
| Gradle wrapper | builds, tests | yes | `gradlew.bat` present (9.1.0 per project docs) | — |
| Node | none needed | yes | v24.22.0 | — |
| adb | emulator checks | yes | 35.0.0-11411520 | — |
| AVDs | VER emulator checks | yes | `Pixel_5`, `Sti_Api26` | — |
| Running emulator | light/dark checks | no (none attached at probe time) | — | Boot `Pixel_5` per android-visual-verification |
| `gh` | web source reading | yes | 2.101.0 | local clone in scratchpad |
| Production API | unauthenticated probes | yes | HTTP 200/401 as above | — |
| Credentialed account | live payload shape, faculty | not allowed | — | fake-API tests and previews (D-10) |

**Missing with fallback:** a running emulator (boot it). **Blocking:** none.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4.13.2 (no Robolectric, MockK or Turbine) |
| Config file | none; `app/build.gradle.kts` test deps |
| Quick run command | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.<Class>" --console=plain` |
| Full suite command | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` (458 per variant baseline) |

### Phase Requirements -> Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| UIX-01 | `/dashboard` payload maps to all cards; empty/loaded/failed states; faculty payload | unit (fake API) | `--tests "...DashboardParityTest"` | Wave 0 |
| UIX-01 | Card order, no app-only cards | emulator (light and dark) | manual per android-visual-verification | manual |
| UIX-02 | `bookAvailabilityMessage` all six outputs; public title payload maps | unit | `--tests "...BookAvailabilityTest"` | Wave 0 |
| UIX-03 | Fines use server summary; labels "Payments applied", empty text | unit (fake API) | `--tests "...FinesParityTest"` | Wave 0 |
| UIX-04 | Icon-by-type, date format, priority labels, wording constants | unit | `--tests "...NotificationDisplayTest"` | Wave 0 |
| UIX-05 | Research and book citation exact strings and edge cases | unit | `--tests "...CitationTest"` | Wave 0 |
| UIX-06 | `resolveStatusTone` all five sets plus unknown; cart-policy strings; `AddToCartResult` mapping | unit | `--tests "...StatusToneTest"`, `"...CartPolicyMessagesTest"`, `CartFlowTest` | Wave 0 / exists |
| UIX-06 | Chips, banners, empty/loading/error look, light and dark | emulator | manual | manual |
| VER-02 | Faculty drawer includes printing; shared dashboard; cart limit null | unit | `--tests "...FacultyParityTest"` | Wave 0 |
| VER-02 | Faculty previews render | emulator | manual (PreviewActivity) | manual |
| VER-03 | `computeLibraryClosedNow`; poll helper cadence/backoff/stop on cancel; late reply after logout dropped | unit | `--tests "...LibraryOpenStatusTest"`, `"...LiveRefreshTest"`, `LateReplyAccountGuardTest` | Wave 0 / exists |
| VER-03 | Screen changes after server change without restart | emulator | not automatable without a credentialed server; verified by a dedicated test account by Ethan (device smoke rule) | manual |

### Sampling Rate
- **Per task commit:** quick command for the touched test class.
- **Per wave merge:** full suite, both variants.
- **Phase gate:** full suite green plus emulator light/dark pass (previews via PreviewActivity: wait at least 6 s after `force-stop`, check PNG sizes differ).

### Wave 0 Gaps
- [ ] `LibraryOpenStatusTest`, `LiveRefreshTest`, `CitationTest`, `BookAvailabilityTest`, `StatusToneTest`, `CartPolicyMessagesTest`, `NotificationDisplayTest`, `DashboardParityTest`, `FinesParityTest`, `FacultyParityTest`
- [ ] A faculty `signedInSession` helper (check `support/TestDoubles.kt` for a role parameter; add one if absent)
- [ ] Framework install: none

## Security Domain

### Applicable ASVS Categories
| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no change (poll uses the existing Bearer interceptor) | `ApiClient` auth interceptor |
| V3 Session Management | yes | Polling stops on sign-out; `auth.tracked` drops late replies |
| V4 Access Control | yes | UI hides by role but server `requireJwtRoles` is the boundary; never rely on hiding |
| V5 Input Validation | yes | Treat all server strings as untrusted (`sanitizeUserMessage`, `userFacingMessage`); notification `actionPath` stays behind the `NotificationRoute.kt` allowlist |
| V6 Cryptography | no | none |
| V8 Data Protection | yes | No student personal data in logs, previews or docs; previews use synthetic data |

### Known Threat Patterns
| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Cross-account data after sign-out | Information disclosure | `auth.tracked` + `isStillSignedInAs`, effect keyed on `accountId`, `clear()` resets |
| Poll loop retained after logout | Information disclosure | `repeatOnLifecycle` + cancel on account change; test it |
| Server HTML/markup in announcement or notification text | Tampering | Render as plain `Text`; no HTML rendering |
| Unbounded retry against production | Denial of service | Backoff capped at 30 s, foreground only |
| Digital-file download links (`/api/public/catalog/files/:id`) | Tampering | Open only via the system viewer for the app's own host; no new download action is required for parity (display name only), recommend defer downloads |

## Plan split and file ownership (item 10)

Plans run sequentially. Ownership keeps shared files from colliding (one plan edits a shared file; later plans only add calls).

| Plan | Goal (tracer first) | Owns (edits) | Tests | Verify |
|------|--------------------|--------------|-------|--------|
| 13-01 Tokens tracer | After Ethan confirms palette: remap `Color.kt`/`Theme.kt` to `--sl-*`; add tone tokens; `resolveStatusTone`; new `StatusBadge`, solid `ElmsBanner`, `StatCard` accent, `ElmsEmptyState` icon, skeleton loading. One screen (Fines chips) adopts it end to end | `ui/theme/Color.kt`, `Theme.kt`, `components/PortalUi.kt`, `data/StatusTone.kt`, `dashboard/components/DashboardComponents.kt` (raw hex), `FinesScreen.kt` chips only | `StatusToneTest` | Full suite; emulator light and dark on Fines |
| 13-02 Live-status tracer | DTO closure `startsAt/endsAt`; `LibraryOpenStatus.kt`; `LiveRefresh`; schedule 12-hour format and closure grouping; view-only banner in `DashboardScreen` shell; attendance pass refresh | `network/dto/LibraryDtos.kt` (closure part), `data/LibrarySchedule.kt`, `data/LibraryOpenStatus.kt`, `data/LiveRefresh.kt`, `dashboard/schedule/LibraryScheduleViews.kt`, `dashboard/qr/AttendanceScreen.kt`, `DashboardListsRepository.kt` (schedule and pass poll hooks), `DashboardScreen.kt` (banner call site only) | `LibraryOpenStatusTest`, `LiveRefreshTest`, `LibraryScheduleTest`, `LateReplyAccountGuardTest` | Full suite; emulator: schedule screen, banner |
| 13-03 Dashboard | Expand `UserDashboardDto`; `DashboardData.kt`; rebuild overview in web order; header chips; faculty subtitle; remove app-only cards; 5 s poll | `network/dto/LibraryDtos.kt` (dashboard part), `data/DashboardSummary.kt`, `data/DashboardData.kt`, `DashboardListsRepository.kt` (dashboard state + `clear()`), `dashboard/overview/*` (delete `FacultyOverview`, hero, carousel, tabs), `ui/preview` seed | `DashboardParityTest`, `DashboardSummaryTest` updates, `LogoutClearsStateTest` | Full suite; emulator light and dark, student and faculty previews |
| 13-04 Book detail, research, citation, cart policy | `BookAvailability.kt`, `Citation.kt`, `CartPolicyMessages.kt`; public titles endpoint + DTO; detail panel, copies list, 30 s refresh; research labels; replace `apaCitation()` | `LibraryApi.kt` (one new GET), `dashboard/catalog/BookDetailScreen.kt`, `CopyDetailsSection.kt`, `dashboard/research/*`, `data/models/LibraryModels.kt` (citations), `CatalogRepository.kt`, `CartLimit.kt` | `CitationTest`, `BookAvailabilityTest`, `CartPolicyMessagesTest`, `CartFlowTest` | Full suite; emulator |
| 13-05 Fines and notifications | Server summary; wording; "Other service charges" if decided; notification display rules, priority, icons, wording, delete-all dialog, 30 s poll | `FinesScreen.kt`, `DashboardListsRepository.kt` (fines/notifications parts only), `NotificationsScreen.kt`, `data/NotificationDisplay.kt`, `network/dto` (priority use) | `FinesParityTest`, `NotificationDisplayTest` | Full suite; emulator |
| 13-06 Faculty and gate | Show printing for faculty; drawer "Library schedule" item (if approved); faculty previews; `docs/wiki` correction; final full verification | `DashboardScreen.kt` (`drawerItems`), `ProfileScreen.kt` if needed, `ui/preview/ScreenPreviews.kt`, `docs/wiki/web-vs-mobile-comparison.md` | `FacultyParityTest` | Full suite both variants; emulator light and dark pass over every touched screen; `graphify update .` |

`DashboardListsRepository.kt` (614 lines) is touched by plans 02, 03 and 05: because plans are sequential this is safe, but extract new state into new files where practical to keep it under the 800-line ceiling.

## Sources

### Primary (HIGH confidence)
- Web repo JohnBazty/StiOrmocLibrary `main` (34dac1a), read-only local clone: `apps/web/src/features/dashboard/UserDashboardPage.tsx`, `types.ts`; `features/attendance/attendance-updates.ts`, `AttendanceConfirmationPrompt.tsx`; `features/notifications/useLibraryOpenStatus.ts`, `LibrarySchedulePage.tsx`, `NotificationCenterPage.tsx`, `notification-display.ts`; `features/catalog/BookAvailabilityInfo.tsx`, `BookOverview.tsx`, `CatalogDetailsPanel.tsx`, `BookDetailDrawer.tsx`, `research-citation.ts`, `book-citation.ts`, `catalog-cart-policy.ts`, `book-cart.ts`, `TitleAlreadyActiveDialog.tsx`, `BookCart.tsx`, `BookCatalog.tsx`; `features/fines/StudentFinesPage.tsx`; `components/ui.tsx`; `index.css`; `App.tsx`; `layouts/PortalLayout.tsx`; `hooks/useLiveQuery.ts`; `apps/api/src/modules/dashboard/dashboard.controller.ts` and `dashboard.repository.ts`
- This repo (read this session): `components/PortalUi.kt`, `AuthSessionRepository.kt` (`tracked`), `LibraryRepository.kt` (`refreshStudentData`), `DashboardScreen.kt`, `LibraryDtos.kt`, tests `CartFlowTest.kt`, `AttendanceHistoryTest.kt`, `support/TestDoubles.kt`, `gradle/libs.versions.toml`, `13-CONTEXT.md`, `REQUIREMENTS.md`, `ROADMAP.md`
- Production unauthenticated probes 2026-12-10 against `https://sti-ormoc-smart-library.vercel.app`: seven JWT-guarded routes returned 401 `JWT_INVALID` for an invalid Bearer; `api/public/catalog/titles/1` returned 200 with the keys listed above

### Secondary (MEDIUM confidence)
- Phase 12 `12-RESEARCH.md` format and server-contract style; `.claude/skills/android-visual-verification/SKILL.md`, `sti-design-system/SKILL.md`

### Tertiary (LOW confidence)
- Battery and polling-interval judgement (A1)

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH, no new dependencies
- Architecture: HIGH for web behaviour, MEDIUM for the Compose poll wiring (not compiled)
- Pitfalls: HIGH, each traced to a read file or test
- Production payload shapes: MEDIUM, only one public payload probed

**Research date:** 2026-12-10
**Valid until:** 2026-12-24 (web `main` is moving; re-read `UserDashboardPage.tsx` and `index.css` if the web branch advances before planning)
