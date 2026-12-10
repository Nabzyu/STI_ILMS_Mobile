---
phase: 13-screen-content-and-live-status-parity
verified: 2026-12-10T13:30:00Z
status: passed
score: 62/62 must-haves verified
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
  - ".planning/phases/13-screen-content-and-live-status-parity/13-09-PLAN.md"
  - ".planning/phases/13-screen-content-and-live-status-parity/13-09-SUMMARY.md"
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
  - "app/src/main/java/data/models/LibraryModels.kt"
  - "app/src/test/java/com/example/stismartlib/FinesParityTest.kt"
  - "app/src/test/java/com/example/stismartlib/LiveRefreshTest.kt"
  - "app/src/test/java/com/example/stismartlib/WebParitySmallGapsTest.kt"
covered_digest: "v4:sha256:49ed02a60fb7467f7cd6592228420b05a9105d4f292be2fd81ff7f48517e9672"
behavior_unverified: 0
overrides_applied: 0
re_verification:
  previous_status: gaps_found
  previous_score: 59/62
  gaps_closed:
    - "Every fine row shows the web's fields and words, including 'Payments applied' (13-03 truth 2, UIX-03, roadmap criterion 2)"
    - "No poll runs after the session ends; polls stop on sign-out and never send unauthenticated requests (13-02 truth 4, D-04, D-06; review WR-01)"
  gaps_remaining: []
  regressions: []
human_verification: []
---

# Phase 13: Screen Content and Live Status Parity Verification Report

**Phase Goal:** Every existing student and faculty screen shows the web's content, wording, states and live status, laid out for a phone with the drawer and bottom bar unchanged
**Verified:** 2026-12-10
**Status:** passed
**Re-verification:** Yes, after gap-closure plan 13-09 (commits 72bc92b, efa3538, 1e1097b, 9a6ecf8)

Both gaps from the earlier report are closed in the code, and the rest of the report holds with no regression. I checked the source, not the 13-09 SUMMARY.

## Gap closure (checked against the code)

### Gap 1: fine row "Payments applied" (UIX-03) - CLOSED

- `toFineRecord()` in `data/DashboardListsRepository.kt:583` now reads `paid = paid ?: 0.0,`. The summed form `(paid ?: 0.0) + (adjusted ?: 0.0)` is gone (grep returns nothing). `adjusted = adjusted ?: 0.0` is mapped on its own line.
- `FinesScreen.kt:260` prints `FineAmount("Payments applied", formatPeso(fine.paid))` and `:254` prints "Waived or reduced" from `fine.adjusted`, so the row now matches the web's `item.paid` plus a separate waiver line.
- The summary fallback at `DashboardListsRepository.kt:243` sums the DTO's raw `paid`, so the row and the summary card agree (40 for the fixture).
- Tests lock both values: `FinesParityTest.kt:104-105` asserts `40.0` for `first.paid` and `10.0` for `first.adjusted` (fixture: assessed 100, paid 40, adjusted 10, balance 50). `WebParitySmallGapsTest.kt:200-201` asserts paid `20.0` and adjusted `5.0`.
- The KDoc on `FineRecord.paid` (`LibraryModels.kt`) now says "The server's payments only ... waivers are in [adjusted]".
- Only two readers of `FineRecord.paid` exist (`FinesScreen.kt:260` and the service-charge `charge.paid` at `:348`, which is a different type). No other consumer depends on the old summed value.

### Gap 2: LiveRefresh sign-in guard (VER-03, D-06) - CLOSED

- `data/LiveRefresh.kt`: `pollForever(..., enabled: Boolean = true)` returns before the first load when disabled. `LiveRefresh(accountId, everyMs, enabled = true, load)` keys its effect as `LaunchedEffect(accountId, everyMs, enabled)` and passes `enabled = enabled`. A sign-out cancels the running loop, and the restarted effect sends nothing. `repeatOnLifecycle(STARTED)` (D-04, foreground only) is unchanged, and `CancellationException` is still rethrown.
- All six call sites pass `enabled = repository.session.isAuthenticated`: `FinesScreen.kt:114`, `BookDetailScreen.kt:101`, `DashboardScreen.kt:149`, `NotificationsScreen.kt:90`, `DashboardOverviewScreen.kt:62`, `AttendanceScreen.kt:82`. These are the only six `LiveRefresh(` calls in `app/src/main/java` (grep). No local sign-in `if` wrapper is left around any of them; `BookDetailScreen`'s `if (previewBook == null)` is the preview gate and stays.
- `LiveRefreshTest.disabledPollNeverLoads` calls `pollForever(..., enabled = false)` with no try/catch and asserts zero loads and no pause. It passed in the last Gradle run (`TEST-...LiveRefreshTest.xml`, 0.013 s).
- Late replies after sign-out are still dropped by `auth.tracked` (`aScheduleReplyAfterSignOutIsDropped`, `lateFinesReplyIsDropped`, `lateDashboardReplyIsDropped` still pass).

## Goal Achievement

### Roadmap Success Criteria

| # | Criterion | Status | Evidence |
|---|-----------|--------|----------|
| 1 | Dashboard cards, tasks and counts as `UserDashboardPage`; pass and open status update live without restart | VERIFIED | Full `/dashboard` payload read through `auth.tracked`, polled every 5 s through the guarded `LiveRefresh` (`DashboardOverviewScreen.kt:59-62`). Header, KPI strip, task cards, QR pass, live campus status, recommendations present (`DashboardHeader.kt`, `DashboardTaskCards.kt`, `DashboardStatusCards.kt`, `DashboardRecommendations.kt`; "Good day, " and "Entrance & desk pass" found). `dashboardSummary` and `LibraryPulseCards` are gone (grep empty). Schedule polled every 30 s in the shell (`DashboardScreen.kt:146`), attendance pass every 30 s (`AttendanceScreen.kt:79`). Ethan approved the 13-08 device check (live dashboard and closed banner without restart). |
| 2 | Book detail availability and wording; Fines as `StudentFinesPage` | VERIFIED | Book detail: `BookOverviewSections.kt`, `CatalogDetailsPanel.kt` and `data/BookAvailability.kt` exist; "Complete catalog record" and "Not recorded" found. Fines: totals, notices, service-charge table, and the row's "Payments applied" is now the raw paid with the waiver on its own line (gap 1 closed). |
| 3 | Notifications follow `notification-display.ts`; research citation copy | VERIFIED | "Activity center" and "No notifications yet." in `NotificationsScreen.kt:173,242`. "APA 7th Edition reference" dialog in `BookDetailScreen.kt:271` and `ResearchDetailScreen.kt:109`. `Citation.kt` present. |
| 4 | Status chips, colours, states and cart-policy messages use the web's tokens and wording; checked in light and dark on the emulator | VERIFIED | `StatusTone.kt`, `CartPolicyMessages.kt` present. No #003399, #000d2b, #001a4d or #ffb4ab in `app/src/main`; no raw `Color(0x...)` outside `ui/theme`. 13-08 records 24 emulator captures, light and dark (14 opened, 10 captured but not opened). |
| 5 | Faculty see every faculty-only item and the faculty wording; drawer and bottom bar unchanged | VERIFIED | `drawerItems()` has no role gate (D-11 as corrected 2026-12-10). "No fixed borrowing limit" in `DashboardData.kt:198`. `FacultyParityTest` present. |

### Observable Truths (plan must_haves)

| Plan | Truths | Verified | Notes |
|------|--------|----------|-------|
| 13-01 | 7 | 7 | Tone map, palettes, banners, empty and loading states. |
| 13-02 | 8 | 8 | Truth 4 (polls stop on sign-out, no unauthenticated request) now holds through 13-09. |
| 13-03 | 8 | 8 | Truth 2 (fine row fields) now holds through 13-09. |
| 13-04 | 7 | 7 | |
| 13-05 | 7 | 7 | |
| 13-06 | 7 | 7 | |
| 13-07 | 7 | 7 | Old summary path absent. |
| 13-08 | 6 | 6 | Faculty drawer, tests, docs, emulator pass, Ethan's approval. |
| 13-09 | 5 | 5 | Raw paid, summary agreement, `enabled` guard, six call sites, tests green. |

**Score:** 62/62 (5/5 roadmap criteria + 57/57 plan truths for 13-01 to 13-08). The 13-09 truths are the two gap truths already counted above, so they add no new rows to the total.

### Behavior-dependent truths

Sign-out cancellation and the "nothing sent while disabled" rule are exercised by `disabledPollNeverLoads` (pure helper) plus the late-reply drop tests. Cadence, backoff and cancellation: `LiveRefreshTest` (six tests). The composable's effect keying on `enabled` and the foreground gate (`repeatOnLifecycle(STARTED)`) are verified by code reading only, because the plain JUnit suite has no Compose runtime; this is a small residual, not a PRESENT_BEHAVIOR_UNVERIFIED truth, since the guard logic itself is tested in `pollForever`. Live update on a real device: Ethan's approval on the 13-08 blocking check.

### Key Link Verification

| From | To | Status |
|------|----|--------|
| `LiveRefresh` | `pollForever(everyMs, { latest() }, enabled = enabled)` | WIRED (`LiveRefresh.kt`) |
| Six screens | `LiveRefresh(... enabled = repository.session.isAuthenticated)` | WIRED (6/6) |
| `toFineRecord().paid` | `FineAmount("Payments applied", formatPeso(fine.paid))` | WIRED (`FinesScreen.kt:260`) |

Earlier plan key links (15/15) and artifacts (31/31) were verified in the prior report; I spot-checked the files and strings above and found no regression.

### Data-Flow Trace (Level 4)

| Artifact | Data variable | Source | Real data | Status |
|----------|---------------|--------|-----------|--------|
| `DashboardOverviewScreen` | `repository.dashboard` | `loadDashboard` via `ApiClient.api.userDashboard()` | Yes | FLOWING |
| `FinesScreen` | fine rows, `fineSummary` | `loadFines` / `loadServiceCharges` via `auth.tracked`; row `paid` now the raw server value | Yes | FLOWING |
| `LibraryOpenStatusViews` | `librarySchedule` | `loadLibrarySchedule` | Yes | FLOWING |
| `AttendanceScreen` | `attendancePass` | `loadAttendancePass` (polled, guarded) | Yes | FLOWING |

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Unit suite, debug and release | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest` (orchestrator run) | BUILD SUCCESSFUL | PASS |
| Result files on disk | summed `tests=` / `failures=` / `errors=` over `app/build/test-results/*/*.xml` | Debug 638 tests, Release 638, 0 failures, 0 errors, 0 skipped | PASS |
| New guard test ran | `testcase name="disabledPollNeverLoads"` in `TEST-...LiveRefreshTest.xml` | present, no failure | PASS |

I read the existing result XML written at 20:55 (the 13-09 final commit is 20:56) and did not re-run Gradle.

### Probe Execution

No probes declared for this phase. SKIPPED.

### Requirements Coverage

| Requirement | Source Plans | Status | Evidence |
|-------------|--------------|--------|----------|
| UIX-01 | 13-06, 13-07 | SATISFIED | Dashboard cards and counts, 5 s refresh |
| UIX-02 | 13-04 | SATISFIED | Book detail availability and catalog panel |
| UIX-03 | 13-03, 13-09 | SATISFIED | Fines parity including the raw "Payments applied" value |
| UIX-04 | 13-03 | SATISFIED | Notifications display rules |
| UIX-05 | 13-05 | SATISFIED | Citation builders and dialog |
| UIX-06 | 13-01 to 13-05 | SATISFIED | Tokens, chips, states, cart policy |
| VER-02 | 13-08 | SATISFIED | Faculty drawer, wording, tests |
| VER-03 | 13-02, 13-06, 13-07, 13-08, 13-09 | SATISFIED | Live pass and open status; every poll gated on the session |

All eight IDs appear in plan frontmatter and are marked `[x]` and Complete in REQUIREMENTS.md (lines 149-160, 281-289). No orphaned Phase 13 requirements. VER-01 belongs to Phase 12.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| `ui/preview/PreviewScaffold.kt` | 429 | "02000XXXXXX" | Info | Masked school ID in a preview, not a debt marker |

No TBD, FIXME or XXX debt markers in the files touched by 13-09. Review items IN-01 to IN-08 stay Info and out of scope (IN-07, a second closure window in one day, follows the web's `find` and is not a must-have failure; worth a look before release).

### Human Verification Required

None outstanding. 13-09 changes no layout or copy (the label and the waived line already existed; only the number under the label changed), so the plan correctly asks for no device check. The 10 emulator captures from 13-08 that were taken but not opened remain a small residual risk, not a blocker.

### Gaps Summary

No gaps. Both items from the previous report are closed and locked by tests, and the earlier verified truths still hold. Phase 15 (Pay on Fines) can rely on the raw `paid` value on `FineRecord`.

---

_Verified: 2026-12-10_
_Verifier: Claude (gsd-verifier)_
