---
phase: 13-screen-content-and-live-status-parity
reviewed: 2026-12-10T00:00:00Z
depth: standard
files_reviewed: 61
files_reviewed_list:
  - app/src/main/java/com/example/stismartlib/ui/theme/Color.kt
  - app/src/main/java/com/example/stismartlib/ui/theme/Theme.kt
  - app/src/main/java/components/DetailLoad.kt
  - app/src/main/java/components/PortalUi.kt
  - app/src/main/java/dashboard/DashboardDrawerItems.kt
  - app/src/main/java/dashboard/DashboardRoute.kt
  - app/src/main/java/dashboard/DashboardScreen.kt
  - app/src/main/java/dashboard/account/FinesScreen.kt
  - app/src/main/java/dashboard/catalog/BookCartScreen.kt
  - app/src/main/java/dashboard/catalog/BookCatalogScreen.kt
  - app/src/main/java/dashboard/catalog/BookDetailScreen.kt
  - app/src/main/java/dashboard/catalog/BookOverviewSections.kt
  - app/src/main/java/dashboard/catalog/CatalogDetailsPanel.kt
  - app/src/main/java/dashboard/components/DashboardComponents.kt
  - app/src/main/java/dashboard/notifications/NotificationsScreen.kt
  - app/src/main/java/dashboard/overview/DashboardHeader.kt
  - app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt
  - app/src/main/java/dashboard/overview/DashboardRecommendations.kt
  - app/src/main/java/dashboard/overview/DashboardStatusCards.kt
  - app/src/main/java/dashboard/overview/DashboardTaskCards.kt
  - app/src/main/java/dashboard/qr/AttendanceScreen.kt
  - app/src/main/java/dashboard/research/ResearchCatalogScreen.kt
  - app/src/main/java/dashboard/research/ResearchDetailScreen.kt
  - app/src/main/java/dashboard/schedule/LibraryOpenStatusViews.kt
  - app/src/main/java/dashboard/schedule/LibraryScheduleScreen.kt
  - app/src/main/java/dashboard/schedule/LibraryScheduleViews.kt
  - app/src/main/java/data/BookAvailability.kt
  - app/src/main/java/data/CartPolicyMessages.kt
  - app/src/main/java/data/CatalogRepository.kt
  - app/src/main/java/data/Citation.kt
  - app/src/main/java/data/DashboardData.kt
  - app/src/main/java/data/DashboardListsRepository.kt
  - app/src/main/java/data/DashboardSummary.kt
  - app/src/main/java/data/LibraryRepository.kt
  - app/src/main/java/data/LibrarySchedule.kt
  - app/src/main/java/data/LibraryScheduleDisplay.kt
  - app/src/main/java/data/LiveRefresh.kt
  - app/src/main/java/data/NotificationDisplay.kt
  - app/src/main/java/data/StatusTone.kt
  - app/src/main/java/data/models/LibraryModels.kt
  - app/src/main/java/network/LibraryApi.kt
  - app/src/main/java/network/dto/LibraryDtos.kt
  - app/src/main/java/ui/format/LibraryDates.kt
  - app/src/main/java/ui/format/Money.kt
  - app/src/main/java/ui/preview/ParityPreviews.kt
  - app/src/main/java/ui/preview/PreviewScaffold.kt
  - app/src/main/java/ui/preview/ScreenPreviews.kt
  - app/src/main/res/values/colors.xml
  - app/src/test/java/com/example/stismartlib/BookAvailabilityTest.kt
  - app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt
  - app/src/test/java/com/example/stismartlib/CartPolicyMessagesTest.kt
  - app/src/test/java/com/example/stismartlib/CitationTest.kt
  - app/src/test/java/com/example/stismartlib/DashboardParityTest.kt
  - app/src/test/java/com/example/stismartlib/DashboardSummaryTest.kt
  - app/src/test/java/com/example/stismartlib/FacultyParityTest.kt
  - app/src/test/java/com/example/stismartlib/FinesParityTest.kt
  - app/src/test/java/com/example/stismartlib/LibraryOpenStatusTest.kt
  - app/src/test/java/com/example/stismartlib/LibraryRepositoryFacadeTest.kt
  - app/src/test/java/com/example/stismartlib/LiveRefreshTest.kt
  - app/src/test/java/com/example/stismartlib/NotificationDisplayTest.kt
  - app/src/test/java/com/example/stismartlib/RefreshStudentDataTest.kt
  - app/src/test/java/com/example/stismartlib/StatusToneTest.kt
  - app/src/test/java/com/example/stismartlib/support/TestDoubles.kt
findings:
  critical: 0
  warning: 2
  info: 8
  total: 10
  necessity: 0
status: issues_found
---

# Phase 13: Code Review Report

**Reviewed:** 2026-12-10
**Depth:** standard
**Files Reviewed:** 61
**Status:** issues_found

## Summary

I reviewed the phase 13 diff (`389610d..HEAD`) for the listed files. The core live-status plumbing is sound:

- `LiveRefresh` uses `repeatOnLifecycle(STARTED)`, so polling stops in the background. It also stops on a covered back-stack entry, because the lifecycle owner is the `NavBackStackEntry`.
- `pollForever` rethrows `CancellationException`.
- Every poller I checked goes through `auth.tracked`, which drops late replies after sign-out. That covers `loadDashboard`, `loadFines`, `loadServiceCharges`, `loadNotifications`, `loadAttendancePass` and `loadLibrarySchedule`.
- No raw `ApiException` messages reach the UI. Screens use `userFacingMessage` or the `tracked` fallbacks.
- No raw hex colours appear in screens. All colours live in `ui/theme/Color.kt`.
- No student data is logged.

I found no critical issues. There are two warnings:

- Three `LiveRefresh` call sites are not gated on sign-in, unlike the other three.
- Fines rows can show amounts that do not add up.

The Info items are minor robustness, duplication and UX points.

Known items, recorded only as Info (see IN-08): duplicate QR attendance entry (drawer vs footer), dark cart dialog Close-button contrast, attendance spinner never ends if the first pass load fails offline.

## Warnings

### WR-01: Three `LiveRefresh` pollers are not gated on sign-in and can send an unauthenticated request when the session ends

**File:** `app/src/main/java/dashboard/account/FinesScreen.kt:76`, `app/src/main/java/dashboard/notifications/NotificationsScreen.kt:87`, `app/src/main/java/dashboard/catalog/BookDetailScreen.kt:98`
**Issue:** `DashboardScreen.kt:145`, `DashboardOverviewScreen.kt:59` and `AttendanceScreen.kt:79` wrap `LiveRefresh` in `if (repository.session.isAuthenticated)`. These three call sites do not.

`LiveRefresh` restarts its `LaunchedEffect` whenever `accountId` changes, and `pollForever` loads at once. When the session ends (sign-out or `SESSION_EXPIRED`), `accountId` changes and `isAuthenticated` flips to false in the same frame. If these screens are still composed, a fresh poll fires with no token. The effect restarts in the same composition pass that observes the change, so it can launch before the nav layer pops the screen. The result is at least one unauthenticated `/fines/me`, `/notifications` or `/catalog/books/{id}` request, and possibly a second `onSessionEnded`.

This is the "polling must not send unauthenticated requests" risk, and the app handles it inconsistently. Putting the guard in `LiveRefresh` would fix all six call sites and stop future ones from forgetting it.

**Fix:**
```kotlin
// LiveRefresh.kt: gate once, centrally
@Composable
fun LiveRefresh(accountId: Int, everyMs: Long, enabled: Boolean = true, load: suspend () -> Unit) {
    val latest by rememberUpdatedState(load)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(accountId, everyMs, enabled) {
        if (!enabled) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { pollForever(everyMs, { latest() }) }
    }
}
// call sites: LiveRefresh(repository.session.accountId, 30_000L, enabled = repository.session.isAuthenticated, load = reload)
```
`previewBook == null` in `BookDetailScreen` can be folded into `enabled` the same way.

### WR-02: Fines row shows "Payments applied" that includes waived amounts, so row and card totals disagree

**File:** `app/src/main/java/data/DashboardListsRepository.kt:562` (mapping), `app/src/main/java/dashboard/account/FinesScreen.kt:~125` and `FineRow` (display)
**Issue:** `toFineRecord()` sets `paid = (paid ?: 0.0) + (adjusted ?: 0.0)`. `FineRow` shows that value under "Payments applied" and also prints "Waived or reduced: <adjusted>". The summary card "Payments applied" uses the server's `collected`, which excludes adjustments.

With the `FinesParityTest` data (assessed 100, paid 40, adjusted 10, balance 50):
- The row shows Payments applied ₱50, Waived ₱10 and Balance ₱50. That adds up to ₱110 against an assessed ₱100.
- The summary card shows ₱40 collected.

So the waived amount is counted twice on the row, and the row disagrees with the card. The `summary` fallback in `loadFines` (sum of raw `paid`) also uses the unadjusted figure, so the card and the row differ even on older servers. The old comment says this matches the web's Paid column, but the phase 13 label and the extra waived line were added afterwards. Please verify against the web's `StudentFinesPage`.

**Fix:** Keep `paid` as the raw payment and let the row show `paid` and `adjusted` separately:
```kotlin
paid = paid ?: 0.0,           // payments only
adjusted = adjusted ?: 0.0,   // shown as "Waived or reduced"
```
If the web really folds adjustments into Paid, drop the separate "Waived or reduced" line instead. Update `FinesParityTest` either way.

## Info

### IN-01: Per-poll `setError(null)` makes error banners blink during an outage

**File:** `app/src/main/java/data/AuthSessionRepository.kt:525`, used by `DashboardOverviewScreen.kt:113`, `FinesScreen.kt:~92`
**Issue:** `tracked` clears the error at the start of every load and re-sets it on failure. With the dashboard polling every 5 s, and failures backing off 2, 4, 8, 16 then 30 s, "last data stays under an error banner" turns into a banner that disappears and reappears on each retry. Clear the error only on success, or only if no earlier error was shown for the same load.
**Fix:** In `tracked`, drop the pre-fetch `setError(null)` for pollers, or add a parameter such as `clearErrorOnStart = false` for `loadDashboard`, `loadFines` and `loadNotifications`.

### IN-02: `CatalogDetailsPanel` shows "Loading catalog information…" forever for a null result and never retries after a failure

**File:** `app/src/main/java/dashboard/catalog/CatalogDetailsPanel.kt:44-62`
**Issue:** `fetchCatalogDetails` returns `null` for a non-numeric or non-positive id. The panel then has `details == null` and `error == null`, so it shows the loading text indefinitely. A failed read is kept until the user leaves the screen, because the effect runs once per `(titleId, accountId)`. Elsewhere on the same screen (`BookDetailScreen`) a failed read recovers through polling.
**Fix:** Set `error = "Catalog information is not available."` when the fetch returns `null`. Add a "Try again" button, or reuse `LiveRefresh`.

### IN-03: `uriHandler.openUri` is unguarded

**File:** `app/src/main/java/dashboard/catalog/CatalogDetailsPanel.kt:104`
**Issue:** `LocalUriHandler.openUri` throws `IllegalArgumentException` when no activity can handle the URL (no browser installed or restricted profile), which crashes the app. The URL is built safely from the base URL and an int id, so this is robustness only.
**Fix:** Wrap in `runCatching { ... }` and show a toast on failure.

### IN-04: `DashboardOccupancy` fabricates a capacity of 1 when the server omits it

**File:** `app/src/main/java/data/DashboardData.kt:181`
**Issue:** `capacity ?: 1` turns a missing capacity into "N / 1", 100% and "Very busy". A zero capacity is passed through and shows "N / 0". The old `toSummary()` also clamped to 1. It is now rendered as a status, so it is more visible.
**Fix:** Return `occupancy = null` when `capacity` is null or <= 0, so `LiveCampusStatusCard` hides the gauge (it already does `data.occupancy?.let`).

### IN-05: Duplicate `toneColors` mapping and duplicated overview fetch

**File:** `app/src/main/java/components/PortalUi.kt` (`private fun toneColors`), `app/src/main/java/dashboard/overview/DashboardStatusCards.kt:73` (`internal fun toneColors`), `app/src/main/java/data/CatalogRepository.kt:~140-150`
**Issue:** The `StatusTone` to `ToneColors` mapping exists twice in different packages. `fetchBookOverview` repeats the id parse and `bookOverview(...).toBook()` body of `findOrFetchBook`.
**Fix:** Make the `PortalUi` copy `internal`, or move it next to `semanticColors` in `Theme.kt`, and delete the other. Have `findOrFetchBook` call `fetchBookOverview` on a cache miss.

### IN-06: Pre-existing `catch (Exception)` swallows `CancellationException` in a file this phase touched

**File:** `app/src/main/java/dashboard/account/FinesScreen.kt:148`
**Issue:** The receipt share `scope.launch` catches `Exception` without rethrowing `CancellationException`, against the project rule. It already existed before phase 13. Impact is low, because it only sets state on a screen that is leaving.
**Fix:** Add `if (error is CancellationException) throw error` before assigning `receiptError`.

### IN-07: Only the first closure posted for today is evaluated

**File:** `app/src/main/java/data/LibrarySchedule.kt:59`
**Issue:** The comment says the web uses `find`, so the change is intentional. But if a day has two closure rows (for example a 12-1 PM window and a later one) and `now` is inside the second, the app reports "open" while the library is closed. Borrowing and check-in buttons would be enabled; only server enforcement would block them. The nested wording also reads "(Outside library operating hours (8:00 AM – 5:00 PM Manila time))" in `LibraryViewOnlyBanner` and the catalog banners.
**Fix:** If the web's behaviour is confirmed, keep it and say so in a test. Otherwise iterate all of today's closures. The nested parentheses could be fixed by formatting the reason once.

### IN-08: Known recorded items (not re-analysed)

**File:** `app/src/main/java/dashboard/DashboardDrawerItems.kt:27`, `app/src/main/java/dashboard/qr/AttendanceScreen.kt:~150`, `app/src/main/java/dashboard/catalog/BookCartScreen.kt`
**Issue:** Per the review brief: the duplicate QR attendance entry in the drawer vs the footer, the dark cart dialog Close-button contrast, and the attendance spinner that never ends if the first pass load fails offline. The last one is now a retrying poll that keeps the spinner (`pass == null` shows `ElmsLoadingBlock`), so the user still sees no error message. Only the first-load failure is affected.
**Fix:** Already tracked; no new action.

---

_Reviewed: 2026-12-10_
_Reviewer: Claude (gsd-code-reviewer)_
_Depth: standard_
