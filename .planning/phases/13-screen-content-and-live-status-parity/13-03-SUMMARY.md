---
phase: 13-screen-content-and-live-status-parity
plan: 03
subsystem: fines-and-notifications
tags: [android, compose, fines, service-charges, notifications, web-parity]

requires:
  - phase: 13-01
    provides: StatCard tone, StatusBadge tones, ElmsBanner title, semanticColors
  - phase: 13-02
    provides: LiveRefresh, formatManilaTime12, formatPhDate
provides:
  - Fines screen with the server's summary, the web's row fields and words, How to pay notice
  - Other service charges section (GET api/v1/user/service-charges)
  - ui/format/Money.kt formatPeso and formatManilaDateTime
  - data/NotificationDisplay.kt notificationIconKind
  - Notifications screen with the web's header, Inbox, icons, priority chip, unread dot, dialogs
  - 12-hour schedule cards on Notifications
affects: [13-06, 13-07, 13-08]

requirements-completed: [UIX-03, UIX-04, UIX-06]

actuals:
  tokens: 21000
  tasks: 3
  commits: 3
plan_head_before: 9dafd64e64f06a232adac79024f58480e31d6ea0
plan_head_after: 50800cc9dac7190d0fa1590fd8c1852aef817f8e

tech-stack:
  added: []
  patterns:
    - "Screens with two loaders poll one reload lambda; the secondary loader runs through orNullOnFailure so its failure never blocks the primary list"

key-files:
  created:
    - app/src/main/java/ui/format/Money.kt
    - app/src/main/java/data/NotificationDisplay.kt
    - app/src/test/java/com/example/stismartlib/FinesParityTest.kt
    - app/src/test/java/com/example/stismartlib/NotificationDisplayTest.kt
  modified:
    - app/src/main/java/network/dto/LibraryDtos.kt
    - app/src/main/java/network/LibraryApi.kt
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/data/DashboardListsRepository.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/ui/format/LibraryDates.kt
    - app/src/main/java/dashboard/account/FinesScreen.kt
    - app/src/main/java/dashboard/notifications/NotificationsScreen.kt
    - app/src/main/java/dashboard/schedule/LibraryScheduleViews.kt
    - app/src/main/java/ui/preview/PreviewScaffold.kt

key-decisions:
  - "Fines totals come from the server's FineList.summary; rows are summed only when an older server sends none (collected sums raw paid, not paid plus adjusted)"
  - "formatPeso is hand-built (DecimalFormat, Locale.US, fixed peso sign) so older Android currency data cannot change the output"
  - "Service charges load first page only, independent of the fines load, with their own error"
  - "NotificationCategory removed; the server's type and priority drive the icon, chip and meta"

duration: about 50min
completed: 2026-12-10
status: complete
---

# Phase 13 Plan 03: Fines and Notifications parity Summary

Fines and Notifications now read and word things the way the web does: the server's own totals, row fields, service charges, notification icons, priority chips and Manila date-times, with both screens refreshing every 30 s in the foreground.

## Tasks and commits

| Task | Commit | What |
|------|--------|------|
| 1 (tracer) | d7ef35c | `FineList.summary`, `typeLabel`, 100 rows; `FineSummary` state reset in `clear()`; `formatPeso`, `formatManilaDateTime`; stat cards (Info / Error-or-Success / Success tones), How to pay notice, web row fields, 30 s `LiveRefresh`; 7 `FinesParityTest` cases |
| 2 | 546cb63 | `GET api/v1/user/service-charges`, `ServiceCharge` model, `loadServiceCharges` through `auth.tracked`, "Other service charges" card; 4 more `FinesParityTest` cases |
| 3 | 50800cc | `notificationIconKind`, `NotificationItem.type/priority` (category enum deleted), web header, Inbox, unread count, icon tile, priority chip, unread dot, dialog words, 12-hour schedule cards, 30 s `LiveRefresh`; 3 `NotificationDisplayTest` cases |

Tracer gate: Task 1's verify (FinesParityTest, LogoutClearsStateTest, LibraryRepositoryFacadeTest plus assembleDebug) passed before Task 2 started.

## Test results

`./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug`: BUILD SUCCESSFUL. Debug 534 tests, 0 failures, 0 errors; Release 534, 0 failures, 0 errors (baseline 520 + 11 + 3). `FinesParityTest` 11, `NotificationDisplayTest` 3, `LogoutClearsStateTest` green.

## Deviations from Plan

- **[Rule 1 - Bug] Collected fallback.** The plan's fallback summed `FineRecord.paid`, which already includes the waived amount, so it would overstate "Payments applied". The fallback sums the raw `paid` from the DTO instead.
- **Error text test.** The plan's `chargesFailureSetsTheWebError` assumed a 500 gives "Unable to load service charges.". `userFacingMessage` keeps the app's own text for any `ApiException` ("The request could not be completed.") and uses the fallback only for non-API errors. The test uses a wrong-shape reply for the web text and a second test checks a 500 leaves the list empty with a message. The plan's flagged assumption that a 404 shows the web's text is therefore not exact: it shows "This feature is not available right now." for a missing route.
- **Loading-failed copy.** The empty-with-error line reads "Notifications could not be loaded. Pull down to refresh and try again." instead of "Choose Refresh...", because the app has no Refresh button (same no-sense rule the plan applied to How to pay).
- **Unread tint.** Row padding moved from the card to the inner row, because a background passed through `ElmsSectionCard`'s modifier is painted over by the card's own surface fill.
- **Previews.** `ParityPreviews.kt` was not changed: `Notifications`, `Notifications · Dark` and `Fines · Dark` previews already exist in `ScreenPreviews.kt`, and `PreviewScaffold` now seeds an "Announcement" with an "Important" chip so they show the new states.
- **`formatPeso`** was built by hand instead of `NumberFormat.getCurrencyInstance` plus a fallback; one code path, same output.
- **RED step.** Tests were written before the code, but the first run was not made against missing symbols (they cannot compile); the first real run was after implementation. `chargesFailureSetsTheWebError` and `missingSummaryFallsBackToRowSums` each failed once and were corrected as above.
- **Commit trailer:** `Co-Authored-By: Claude Sonnet 5.5` per the session attribution instruction (the plan text says Opus 5.5).
- **Carry-forward:** the Fines "Outstanding balance" card now uses `StatusTone.Error`/`Success` (no more `highlight`); the Notifications schedule section now uses `formatManilaTime12`.

## Not verified here

- No emulator or device pass was run; the live check is Ethan's in 13-08. Server 34dac1a behavior (`summary`, `typeLabel`, the service-charges route on production) is assumed from the plan, not requested.

## Notes for later plans

- `LibraryHoursCard` (13-07) still prints `DayHours.label` in 24-hour time.
- Service charges show page 1 only (25 rows); add load-more if needed.
- Digital receipts stay on Fines until Transactions (Phase 16); Pay is Phase 15.
- Receipts still use `formatDateMedium`; other screens still format pesos inline and can move to `formatPeso` when touched.

## Known Stubs

None.

## Threat Flags

None. T-13-05 to T-13-07 mitigations are in place: server text is rendered only as Compose `Text`; fines, charges and notifications load through `auth.tracked`; `fineSummary`, `serviceCharges` and `serviceChargesError` are reset in `clear()`; `lateFinesReplyIsDropped` and `lateChargesReplyIsDropped` prove it; `ServiceChargeDto` does not parse `userName` or `schoolId`; the notification `actionPath` allowlist is unchanged.

## Self-Check: PASSED

- Files exist: Money.kt, NotificationDisplay.kt, FinesParityTest.kt, NotificationDisplayTest.kt.
- Commits exist: d7ef35c, 546cb63, 50800cc (ancestors of HEAD).
