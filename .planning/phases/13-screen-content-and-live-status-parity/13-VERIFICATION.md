---
phase: 13-screen-content-and-live-status-parity
verified: 2026-12-10T12:00:00Z
status: gaps_found
score: 59/62 must-haves verified
covered_files:
  - ".planning/phases/13-screen-content-and-live-status-parity/13-01-PLAN.md"
  - ".planning/phases/13-screen-content-and-live-status-parity/13-01-SUMMARY.md"
  - ".planning/phases/13-screen-content-and-live-status-parity/13-02-PLAN.md"
  - ".planning/phases/13-screen-content-and-live-status-parity/13-02-SUMMARY.md"
  - ".planning/phases/13-screen-content-and-live-status-parity/13-03-PLAN.md"
  - ".planning/phases/13-screen-content-and-live-status-parity/13-03-SUMMARY.md"
  - ".planning/phases/13-screen-content-and-live-status-parity/13-04-PLAN.md"
  - ".planning/phases/13-screen-content-and-live-status-parity/13-04-SUMMARY.md"
  - ".planning/phases/13-screen-content-and-live-status-parity/13-05-PLAN.md"
  - ".planning/phases/13-screen-content-and-live-status-parity/13-05-SUMMARY.md"
  - ".planning/phases/13-screen-content-and-live-status-parity/13-06-PLAN.md"
  - ".planning/phases/13-screen-content-and-live-status-parity/13-06-SUMMARY.md"
  - ".planning/phases/13-screen-content-and-live-status-parity/13-07-PLAN.md"
  - ".planning/phases/13-screen-content-and-live-status-parity/13-07-SUMMARY.md"
  - ".planning/phases/13-screen-content-and-live-status-parity/13-08-PLAN.md"
  - ".planning/phases/13-screen-content-and-live-status-parity/13-08-SUMMARY.md"
  - "app/src/main/java/com/example/stismartlib/ui/theme/Color.kt"
  - "app/src/main/java/dashboard/DashboardDrawerItems.kt"
  - "app/src/main/java/dashboard/DashboardScreen.kt"
  - "app/src/main/java/dashboard/account/FinesScreen.kt"
  - "app/src/main/java/dashboard/catalog/BookDetailScreen.kt"
  - "app/src/main/java/dashboard/notifications/NotificationsScreen.kt"
  - "app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt"
  - "app/src/main/java/dashboard/qr/AttendanceScreen.kt"
  - "app/src/main/java/data/CartPolicyMessages.kt"
  - "app/src/main/java/data/Citation.kt"
  - "app/src/main/java/data/DashboardData.kt"
  - "app/src/main/java/data/DashboardListsRepository.kt"
  - "app/src/main/java/data/LiveRefresh.kt"
  - "app/src/main/java/data/StatusTone.kt"
  - "app/src/test/java/com/example/stismartlib/FinesParityTest.kt"
  - "app/src/test/java/com/example/stismartlib/LiveRefreshTest.kt"
covered_digest: "v4:sha256:d3427e47029bc85c90d9eaf61f2535f02d7f2c83df4c20675c593b063cfa3ae9"
behavior_unverified: 0
overrides_applied: 0
gaps:
  - truth: "Every fine row shows the web's fields and words, including 'Payments applied' (13-03 truth 2, UIX-03, roadmap criterion 2)"
    status: partial
    reason: "toFineRecord() sets paid = paid + adjusted, so the row's 'Payments applied' shows paid plus waived. The web's StudentFinesPage prints item.paid (the server's raw payment) in that column and the waived amount separately as 'Waived or reduced'. With the test fixture (assessed 100, paid 40, adjusted 10, balance 50) the web row shows 40 and the app row shows 50, so the row also disagrees with the summary card (40 collected). FinesParityTest asserts adjusted but never asserts paid, so the wrong value is not locked by a test but not caught either."
    artifacts:
      - path: "app/src/main/java/data/DashboardListsRepository.kt"
        issue: "line ~562: paid = (paid ?: 0.0) + (adjusted ?: 0.0)  (logic dates from quick task e986010, before this phase; the phase added the web label and the separate waived line on top of it)"
      - path: "app/src/test/java/com/example/stismartlib/FinesParityTest.kt"
        issue: "no assertion on FineRecord.paid for a row with adjusted > 0"
    missing:
      - "Map paid = paid ?: 0.0 (payments only) so the row matches the web's item.paid"
      - "Assert paid == 40.0 and adjusted == 10.0 for the first fixture row in FinesParityTest; check the loadFines summary fallback uses the same raw paid"
  - truth: "No poll runs after the session ends; polls stop on sign-out and never send unauthenticated requests (13-02 truth 4, D-04, D-06; review WR-01)"
    status: partial
    reason: "LiveRefresh restarts its LaunchedEffect when accountId changes and loads immediately. DashboardScreen, DashboardOverviewScreen and AttendanceScreen wrap it in `if (repository.session.isAuthenticated)`; FinesScreen:76, NotificationsScreen:87 and BookDetailScreen:98 do not. If one of those screens is still composed in the frame where the session ends, one request goes out with no token. The late reply is still dropped by auth.tracked, so no data leaks (Core Value holds), but D-06 says updates must stop on sign-out."
    artifacts:
      - path: "app/src/main/java/data/LiveRefresh.kt"
        issue: "no enabled/authenticated guard; call sites guard it inconsistently"
      - path: "app/src/main/java/dashboard/account/FinesScreen.kt"
        issue: "LiveRefresh at line 76 unguarded"
      - path: "app/src/main/java/dashboard/notifications/NotificationsScreen.kt"
        issue: "LiveRefresh at line 87 unguarded"
      - path: "app/src/main/java/dashboard/catalog/BookDetailScreen.kt"
        issue: "LiveRefresh at line 98 unguarded (previewBook == null is the only gate)"
    missing:
      - "Add `enabled: Boolean = true` to LiveRefresh and pass enabled = repository.session.isAuthenticated from all six call sites (one fix in the shared composable, as the review suggests)"
human_verification: []
---

# Phase 13: Screen Content and Live Status Parity Verification Report

**Phase Goal:** Every existing student and faculty screen shows the web's content, wording, states and live status, laid out for a phone with the drawer and bottom bar unchanged
**Verified:** 2026-12-10
**Status:** gaps_found
**Re-verification:** No, initial verification

The goal is largely achieved. Two small, specific defects keep it from `passed`. Both are a few lines to fix and neither affects data safety.

## Goal Achievement

### Roadmap Success Criteria

| # | Criterion | Status | Evidence |
|---|-----------|--------|----------|
| 1 | Dashboard cards, tasks and counts as `UserDashboardPage`; pass and open status update live without restart | VERIFIED | `loadDashboard` reads the full `/dashboard` payload through `auth.tracked` and is polled every 5 s (`DashboardOverviewScreen.kt:60`). Header, KPI strip, task cards, QR pass, live campus status, clearance, announcement and recommendations exist (`DashboardHeader.kt`, `DashboardTaskCards.kt`, `DashboardStatusCards.kt`, `DashboardRecommendations.kt`; strings "Good day, ", "Entrance & desk pass", "Hours & occupancy" confirmed). The old hero, carousel, summary path, `LibraryPulseCards` and `dashboardSummary` are gone (grep returns nothing). The schedule is polled every 30 s in the shell and the attendance pass every 30 s (`DashboardScreen.kt:146`, `AttendanceScreen.kt:80`). The 13-08 device check was approved by Ethan on his test account (live dashboard and closed banner without restart). |
| 2 | Book detail availability and wording; Fines as `StudentFinesPage` | PARTIAL | Book detail: `BookOverviewSections.kt`, `CatalogDetailsPanel.kt`, `BookAvailability.kt` exist with the web's strings ("Complete catalog record", "Individual copies", "Not recorded", "Catalog information & digital books"). Fines: totals, notices, service-charge table present, but the row's "Payments applied" value is wrong when a fine has a waiver (gap 1). |
| 3 | Notifications follow `notification-display.ts`; research citation copy | VERIFIED | `NotificationDisplay.kt` and the "Activity center" / "No notifications yet." wording are in `NotificationsScreen.kt`. `Citation.kt` builds the APA references; the dialog "APA 7th Edition reference" / "Copy to clipboard" is wired in `ResearchDetailScreen.kt` and `BookDetailScreen.kt`. `CitationTest` carries the web vectors. |
| 4 | Status chips, colours, states and cart-policy messages use the web's tokens and wording; checked in light and dark on the emulator | VERIFIED | `resolveStatusTone` maps Error, Warning, Success, Info, Neutral. `Color.kt` holds #0B5EA2, #B42318, #166534, #DC2626; no #003399, #000d2b, #001a4d or #ffb4ab remain in `java` or `res`; no raw `Color(0x...)` outside `ui/theme`. `CartPolicyMessages.kt` and the "You already have this book" / "View my books" dialog are in `BookCartScreen.kt`. 13-08 SUMMARY records 24 emulator captures, light and dark (14 opened, 10 captured but not opened, so about 40% of the evidence is not inspected). |
| 5 | Faculty see every faculty-only item and the faculty wording; drawer and bottom bar unchanged | VERIFIED | `drawerItems()` has no role gate: faculty get Printing service, QR attendance and Library schedule, the same 15 items as students (D-11 as corrected 2026-12-10). "No fixed borrowing limit" is in `DashboardData.kt`. `FacultyParityTest` has 5 tests. |

### Observable Truths (plan must_haves)

| Plan | Truths | Verified | Notes |
|------|--------|----------|-------|
| 13-01 | 7 | 7 | Tone map, light and dark palettes, old palette removed, banners, empty and loading states. Artifacts 4/4, key links 2/2. |
| 13-02 | 8 | 7 | Truth 4 (polls stop, no unauthenticated request) is partial, see gap 2. Artifacts 6/6, key links 3/3. |
| 13-03 | 8 | 7 | Truth 2 (fine row fields) is partial, see gap 1. Artifacts 4/4, key links 3/3. |
| 13-04 | 7 | 7 | Artifacts 4/4, key links 2/2. |
| 13-05 | 7 | 7 | Artifacts 4/4, key links 2/2. |
| 13-06 | 7 | 7 | Artifacts 4/4, key links 2/2. |
| 13-07 | 7 | 7 | Old summary path removed (grep clean). Artifacts 3/3, key links 2/2. |
| 13-08 | 6 | 6 | Faculty drawer, tests, docs, emulator pass, Ethan's approval. Artifacts 2/2, key link 1/1. |

**Score:** 59/62 (4/5 roadmap criteria + 55/57 plan truths; two truths are partial and criterion 2 inherits gap 1).

### Behavior-dependent truths

Late replies after sign-out are dropped: `lateDashboardReplyIsDropped`, `lateFinesReplyIsDropped`, `lateChargesReplyIsDropped` exist and every loader goes through `auth.tracked`. Cadence, backoff and cancellation: `LiveRefreshTest` (`cancellationStopsTheLoop` and the delay tests). Live update on a real device: Ethan's "approved" on the 13-08 blocking check. No truth is left PRESENT_BEHAVIOR_UNVERIFIED. The foreground-only gate (`repeatOnLifecycle(STARTED)`) is verified by code reading only; no test exercises background cancellation.

### Key Link Verification

All plan key links verified by `verify.key-links` (15/15) and all plan artifacts by `verify.artifacts` (31/31).

### Data-Flow Trace (Level 4)

| Artifact | Data variable | Source | Real data | Status |
|----------|---------------|--------|-----------|--------|
| `DashboardOverviewScreen` | `repository.dashboard` | `loadDashboard` -> `ApiClient.api.userDashboard()` -> `toDashboardData()` | Yes | FLOWING |
| `FinesScreen` | `fineSummary`, fines, service charges | `loadFines`, `loadServiceCharges` via `auth.tracked` | Yes, but the row `paid` value is mis-mapped | FLOWING (value defect, gap 1) |
| `LibraryOpenStatusViews` | `librarySchedule` | `loadLibrarySchedule` -> `computeLibraryClosedNow` | Yes | FLOWING |
| `AttendanceScreen` | `attendancePass` | `loadAttendancePass` polled | Yes | FLOWING |

### Requirements Coverage

| Requirement | Source Plans | Status | Evidence |
|-------------|--------------|--------|----------|
| UIX-01 | 13-06, 13-07 | SATISFIED | Dashboard cards and counts, 5 s refresh |
| UIX-02 | 13-04 | SATISFIED | Book detail availability and catalog panel |
| UIX-03 | 13-03 | PARTIAL | Fines parity except the row "Payments applied" value (gap 1) |
| UIX-04 | 13-03 | SATISFIED | Notifications display rules |
| UIX-05 | 13-05 | SATISFIED | Citation builders and dialog |
| UIX-06 | 13-01 to 13-05 | SATISFIED | Tokens, chips, states, cart policy |
| VER-02 | 13-08 | SATISFIED | Faculty drawer, wording, tests |
| VER-03 | 13-02, 13-06, 13-07, 13-08 | SATISFIED with gap 2 as a caveat | Live pass and open status; unguarded pollers on three screens |

All eight IDs appear in plan frontmatter and in REQUIREMENTS.md (marked Complete there). No orphaned Phase 13 requirements. VER-01 belongs to Phase 12 and is not claimed here.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| `data/DashboardListsRepository.kt` | ~562 | `paid + adjusted` | Warning | Gap 1 |
| `FinesScreen.kt`, `NotificationsScreen.kt`, `BookDetailScreen.kt` | 76, 87, 98 | Unguarded `LiveRefresh` | Warning | Gap 2 |
| `ui/preview/PreviewScaffold.kt` | 429 | "02000XXXXXX" | Info | Masked school ID in a preview, not a debt marker |

No TBD, FIXME or XXX debt markers in production code. Review items IN-01 to IN-08 are Info and do not break a must-have (error banner flicker during an outage, catalog panel stuck on loading for a bad id, unguarded `openUri`, fabricated capacity of 1, duplicate `toneColors`, `catch (Exception)` in the receipt share, only the first closure of the day evaluated, plus the three known items). IN-07 is worth a look before a release because a second closure window could report "open" while closed, but it follows the web's `find` and is not a must-have failure.

### Review warnings weighed

- **WR-01** breaks the partial D-06/13-02 truth, so it is gap 2. No data leaks.
- **WR-02** I checked against the web source (`StudentFinesPage.tsx`: `fineMoney(item.paid)` in the Payments applied column, `item.adjusted` on its own line). The app adds adjusted into paid, so the value differs from the web. Confirmed, gap 1.

### Human Verification Required

None outstanding. Ethan approved the live-update device check. The 10 emulator captures that were taken but not opened are a residual risk, not a blocker.

### Gaps Summary

1. Fines row "Payments applied" shows paid plus waived instead of the web's raw paid. Fix the mapping in `toFineRecord()` and add a `paid` assertion to `FinesParityTest`.
2. `LiveRefresh` on Fines, Notifications and Book detail is not gated on sign-in. Add an `enabled` parameter to `LiveRefresh` and pass `session.isAuthenticated` from all six call sites.

Both fit in one small gap-closure plan. Phase 15 (Pay on Fines) depends on the Fines screen, so gap 1 is best closed first.

---

_Verified: 2026-12-10_
_Verifier: Claude (gsd-verifier)_
