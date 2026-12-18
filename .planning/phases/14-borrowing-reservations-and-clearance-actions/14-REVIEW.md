---
phase: 14-borrowing-reservations-and-clearance-actions
reviewed: 2026-12-10T00:00:00Z
depth: standard
files_reviewed: 23
files_reviewed_list:
  - app/src/main/java/components/PortalUi.kt
  - app/src/main/java/dashboard/DashboardRoute.kt
  - app/src/main/java/dashboard/DashboardScreen.kt
  - app/src/main/java/dashboard/account/ClearanceCalendarCard.kt
  - app/src/main/java/dashboard/account/ClearanceScreen.kt
  - app/src/main/java/dashboard/catalog/BookCatalogScreen.kt
  - app/src/main/java/dashboard/catalog/BookDetailScreen.kt
  - app/src/main/java/dashboard/catalog/ScheduleBorrowingSection.kt
  - app/src/main/java/dashboard/components/CatalogViewToggle.kt
  - app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt
  - app/src/main/java/dashboard/history/ReportLostDialog.kt
  - app/src/main/java/dashboard/reserve/BorrowingSchedulesSection.kt
  - app/src/main/java/dashboard/reserve/ReserveBookScreen.kt
  - app/src/main/java/data/CatalogRepository.kt
  - app/src/main/java/data/ClearanceSchedule.kt
  - app/src/main/java/data/DashboardListsRepository.kt
  - app/src/main/java/data/LibraryRepository.kt
  - app/src/main/java/data/LibrarySchedule.kt
  - app/src/main/java/data/models/LibraryModels.kt
  - app/src/main/java/network/LibraryApi.kt
  - app/src/main/java/network/dto/ClearanceDtos.kt
  - app/src/main/java/network/dto/LibraryDtos.kt
  - app/src/main/java/ui/format/LibraryDates.kt
findings:
  critical: 0
  warning: 6
  info: 4
  total: 10
  necessity: 2
status: issues_found
---

# Phase 14: Code Review Report

**Reviewed:** 2026-12-10
**Depth:** standard
**Files Reviewed:** 23
**Status:** issues_found

## Summary

Reviewed the diff `a9178ae..HEAD` for the 23 scoped files in full context. The account guards
(`auth.tracked`, `sessionWriteLock` + `isStillSignedInAs`), `CancellationException` rethrows,
reset-in-`clear()` for the three new `CatalogRepository` states, and the raw-hex rule are all honored.
No `!!` was added (the one in `BorrowingHistoryScreen.kt:123` is pre-existing). No security issues found.

The defects are functional: one stale-gate bug that can block scheduling for a whole session, one
idempotency-key reuse path that can silently return a cancelled schedule, a few places where server
data can be silently dropped or mislabeled, and a dark-mode contrast regression the phase itself set
out to fix. Necessity was assessed (reference file `necessity-review.md` not read; findings rest on
repo evidence only).

## Structural Findings (fallow)

None provided.

## Narrative Findings (AI reviewer)

## Warnings

### WR-01: `cartOutstandingBalance` is cached for the whole session and overrides fresher data

**File:** `app/src/main/java/dashboard/catalog/BookCatalogScreen.kt:106`, `app/src/main/java/dashboard/catalog/BookDetailScreen.kt:75`, `app/src/main/java/data/CatalogRepository.kt:213`
**Issue:** Both screens call `loadCartState()` only `if (repository.cartOutstandingBalance == null)`. After the first
success the value is only rewritten by `syncCartWithServer()`, which runs only from `BookCartScreen` and only when the
cart is non-empty (`BookCartScreen.kt:70`). `hasUnpaidSchedulingBalance` then prefers this cached value over
`clearance.totalOutstanding` / `repository.fines` (`ScheduleBorrowingSection.kt:106`). A student who pays a fine at
the counter and refreshes Clearance or Fines still sees "Settle unpaid fines before scheduling" and a disabled
Schedule button until sign-out or app restart. The reverse (new fine not seen) is covered by server validation, so
the failure mode is a false block.
**Fix:** Refresh on entry instead of only when null, e.g. drop the null guard:
```kotlin
LaunchedEffect(Unit) { repository.loadCartState() }   // Double? , never throws
```
and/or also update `cartOutstandingBalance` from `loadClearance()` / `loadFines()`, or set it to `null` when those
loaders report a zero total so the fallback takes over.

### WR-02: Idempotency key `clientRequestId` is never cleared after a successful schedule

**File:** `app/src/main/java/dashboard/catalog/ScheduleBorrowingSection.kt:159-161,224-237` (`submitScheduledBorrowing` at 134-147)
**Issue:** `keyDate`/`keyValue` are `rememberSaveable(titleId)` and are reused whenever the chosen date equals `keyDate`.
On success they are left in place (the repository's existing reserve flow does `reserveSubmitKey = null` after success,
`CatalogRepository.kt:401`). Path: schedule book X for date D -> View requests -> cancel that schedule -> navigate back
to the same BookDetail back-stack entry (saveable state is restored, `scheduling` is still true) -> pick D again.
The same `clientRequestId` is sent, so an idempotent server can replay the original (now cancelled) schedule as
success and no new schedule is created while the UI shows "Schedule saved".
**Fix:** Clear the key on success:
```kotlin
val next = submitScheduledBorrowing(state) { ... }
if (next.saved) { keyDate = ""; keyValue = "" }
```

### WR-03: Reservations whose status is outside the two hard-coded sets disappear from both tabs

**File:** `app/src/main/java/data/models/LibraryModels.kt:171-176`, `app/src/main/java/dashboard/reserve/ReserveBookScreen.kt:79-82,146-147`
**Issue:** `partitionReservations` keeps only `pending|approved|ready_for_pickup` (active) and
`claimed|cancelled|expired` (history). Any other status the server returns (`waiting`, `received`, `preparing`,
`rejected`, `completed`, ... ; `reservationStageLabel` itself already knows `waiting`, `received`, `preparing`)
is in neither list, so the row is silently invisible and counted nowhere, while the old code showed every row.
**Fix:** Make one side the complement, e.g. `history = items.filter { it.isHistoryRequest }` and
`active = items.filterNot { it.isHistoryRequest }` (cancellation stays gated on `isActiveRequest`).

### WR-04: Duplicate `LazyColumn` keys (and a crash) when a schedule row has no `scheduleId`

**File:** `app/src/main/java/data/CatalogRepository.kt:312`, `app/src/main/java/dashboard/reserve/BorrowingSchedulesSection.kt:99`
**Issue:** `id = (scheduleId ?: 0).toString()` turns every id-less row into `"0"`; `items(visible, key = { "schedule-${it.id}" })`
then throws `IllegalArgumentException: Key "schedule-0" was already used` as soon as two such rows arrive (DTO fields
are all nullable by project convention). Even one row would offer a Cancel that always fails the `id > 0` guard.
`titleId`/`reservationId` have the same 0-default pattern.
**Fix:** Drop rows that cannot be addressed:
```kotlin
ApiClient.unwrap(ApiClient.api.borrowingSchedules()).mapNotNull { dto ->
    if ((dto.scheduleId ?: 0) <= 0) null else dto.toBorrowingSchedule()
}
```

### WR-05: Unknown or `prepared` schedule status is labeled "Cancelled"

**File:** `app/src/main/java/data/models/LibraryModels.kt:235-241`
**Issue:** `statusBadgeLabel`'s `else -> "Cancelled"` makes every status other than `scheduled`/`unfulfilled` read as
cancelled, including `prepared` (currently filtered upstream, but `isPrepared` is a first-class property) and any
future status. Showing "Cancelled" for a live prepared copy would mislead a student into not collecting a book.
**Fix:** Map `"cancelled"` explicitly and fall back to the capitalized raw status:
```kotlin
"cancelled" -> "Cancelled"
"prepared" -> "Prepared"
else -> status.trim().replaceFirstChar { it.uppercase() }.ifBlank { "Unknown" }
```

### WR-06: Dark-mode link/icon contrast regression: `colorScheme.primary` used where `linkInk()` was introduced

**File:** `app/src/main/java/dashboard/components/CatalogViewToggle.kt:143`, `app/src/main/java/dashboard/reserve/ReserveBookScreen.kt:531,536`, `app/src/main/java/dashboard/catalog/ScheduleBorrowingSection.kt:451-453`
**Issue:** The phase added `linkInk()` because brand blue is the dark-mode primary surface and primary-tinted text/icons
become illegible (commit `980777a`). `BookCatalogScreen.kt` uses it for the list-row calendar icon, but the grid tile's
calendar icon (`CatalogViewToggle.kt:143`) and the "Request history" link text and chevron in `ReserveBookScreen.kt`
still use `colorScheme.primary`, so the same icon looks different between list and grid view in dark mode.
**Fix:** Use `linkInk()` in those three sites (`tint = linkInk().copy(alpha = ...)`, `color = linkInk()`).

## Info

### IN-01: Redundant try/catch around `loadCartState()` (necessity)

**File:** `app/src/main/java/dashboard/catalog/BookCatalogScreen.kt:106-114`, `app/src/main/java/dashboard/catalog/BookDetailScreen.kt:75-83`
**Category:** necessity
**Issue:** `loadCartState()` wraps the call in `orNullOnFailure` (`data/CartSync.kt:13`), which already rethrows
`CancellationException` and converts every other `Exception` to `null`, so the `catch (_: Exception)` branch cannot run.
Evidence: `CatalogRepository.kt:215`. The block is duplicated verbatim in two screens.
**Fix:** Call `repository.loadCartState()` directly inside the `LaunchedEffect`.

### IN-02: Unused `scheduleLine` parameter kept alive with `@Suppress` (necessity)

**File:** `app/src/main/java/dashboard/account/ClearanceCalendarCard.kt:35-41`
**Category:** necessity
**Issue:** `scheduleLine` is never read; `@Suppress("UNUSED_PARAMETER")` hides it. The call site passes
`standing.scheduleLine` for nothing, and the card re-implements the no-schedule wording itself. The
`ClearanceCalendarCard` also takes `now = Instant.now()` as a default evaluated at composition only, so window badges
do not flip Upcoming -> Open -> Closed while the screen stays open.
**Fix:** Remove the parameter and the suppress; optionally `remember` a ticking `now` if live status is wanted.

### IN-03: Clearance loan rows show "N hours" even for loans that are not overdue

**File:** `app/src/main/java/dashboard/account/ClearanceScreen.kt:343-348`
**Issue:** `"${loan.overdueHours} hours"` is rendered unconditionally; a loan not yet due shows "0 hours" beside the due
date with no "overdue" wording, and `1 hours` is ungrammatical. Likewise `loan.accessionNumber ?: "Transaction ${loan.transactionId}"`
prints "Transaction 0" when both are missing (default `0`).
**Fix:** Render only when `loan.overdueHours > 0` as "Overdue ${h}h" and skip the transaction fallback when id is 0.

### IN-04: Library-open evaluation fails closed on unparseable times and treats one-sided partial closures as full-day

**File:** `app/src/main/java/data/LibrarySchedule.kt:55-76`
**Issue:** `parseClockTime` accepts only `H:mm[:ss]`. If the server ever sends fractional seconds or a full timestamp for
`opensAt`/`closesAt`, `computeLibraryClosedNow` returns "Closed today" and disables every Schedule trigger all day.
For closures, a row with only one of `startsAt`/`endsAt` (or an unparseable one) falls into the `else` branch and closes the
whole day. The tests cover `08:00` and `08:00:00` only.
**Fix:** If either bound fails to parse, treat the schedule as unknown (open, server enforces) rather than closed, or widen the
formatter to `H:mm[:ss[.SSS]]`.

---

_Reviewed: 2026-12-10_
_Reviewer: Claude (gsd-code-reviewer)_
_Depth: standard_
