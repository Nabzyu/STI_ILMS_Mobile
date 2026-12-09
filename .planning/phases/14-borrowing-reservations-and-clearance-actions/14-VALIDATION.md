---
phase: "14"
slug: "borrowing-reservations-and-clearance-actions"
status: verified
nyquist_compliant: true
wave_0_complete: true
created: "2026-12-10"
---

# Phase 14 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit `4.13.2` (JVM host unit tests; pure Kotlin + OkHttp/Retrofit `routedLibraryApi` fake-API seam, no Robolectric needed) |
| **Config file** | `app/build.gradle.kts` (release host unit tests enabled via `androidComponents.beforeVariants`) |
| **Fake API seam** | `ApiClient.apiOverride = routedLibraryApi(onRequest = ..., reply = ...)` + `FakeSessionStore` (`app/src/test/java/com/example/stismartlib/support/TestDoubles.kt`) |
| **Quick run command** | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.<TestClass>" --console=plain` |
| **Full suite command** | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` |
| **Estimated runtime** | ~32 seconds (cold daemon; faster warm with configuration cache) |

---

## Sampling Rate

- **After every task commit:** Run targeted `:app:testDebugUnitTest --tests "com.example.stismartlib.<RelevantTest>" --console=plain` (plus `LogoutClearsStateTest` whenever repository state changes)
- **After every plan wave:** Run full suite `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain`
- **Before `/gsd-verify-work`:** Full debug + release unit test suite green AND light/dark/fontScale 1.3 emulator visual checks on seeded `PreviewActivity` screens
- **Max feedback latency:** 45 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 14-01-01 | 01 | 1 | BRW-01, BRW-02 | T-14-01, T-14-02, T-14-03 | `clientRequestId` UUID reused per `(titleId, date)` on retry; `loadCartState` & `loadBorrowingSchedules` account-guarded; all new repository fields cleared in `LogoutClearsStateTest` | unit | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.BorrowingScheduleContractTest" --tests "com.example.stismartlib.LogoutClearsStateTest" :app:assembleDebug --console=plain` | ✅ | ✅ green |
| 14-01-02 | 01 | 1 | BRW-01, CLR-01 | — | `REQUIREMENTS.md` and `ROADMAP.md` aligned to D-01 & D-05; full debug + release suites pass | unit | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` | ✅ | ✅ green |
| 14-02-01 | 02 | 2 | BRW-01, BRW-02 | T-14-04, T-14-05 | Closed/fines/limit/duplicate guards, `Warning` banner tone, positive-Int validation, sanitized errors via `userFacingMessage`, `reloadAfterWrite`, late-reply & `CancellationException` guards | unit | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.BorrowingScheduleContractTest" --tests "com.example.stismartlib.LogoutClearsStateTest" --console=plain` | ✅ | ✅ green |
| 14-02-02 | 02 | 2 | BRW-01, BRW-02 | T-14-04, T-14-05 | Active cancellation-safe `loadCartState()` on `BookCatalogScreen` & `BookDetailScreen` + `clearance.totalOutstanding` fallback; `48.dp` `Lucide.CalendarDays` list/grid shortcuts; full suite green | unit + build | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug --console=plain` | ✅ | ✅ green |
| 14-03-01 | 03 | 3 | BRW-02, BRW-03 | T-14-06, T-14-07 | Full reservation DTO decoding with ISO timestamps, stacked `Scheduled borrowing` section (`Confirm cancellation`), parallel load isolating errors independently | unit | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.ReservationsParityTest" --tests "com.example.stismartlib.LogoutClearsStateTest" :app:assembleDebug --console=plain` | ✅ | ✅ green |
| 14-03-02 | 03 | 3 | BRW-03 | T-14-06, T-14-07, T-14-08 | Active/History filter, full card parity, `"View location"`, non-dismissible cancel dialog surfacing sanitized errors (no silent swallow) + `reloadAfterWrite` | unit | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.ReservationsParityTest" --tests "com.example.stismartlib.LogoutClearsStateTest" --console=plain` | ✅ | ✅ green |
| 14-04-01 | 04 | 4 | CLR-01 | T-14-09, T-14-10 | Non-dismissible `ReportLostDialog`, optimistic account-guarded `"Pending"`, 3-list `reloadAfterWrite` (history/clearance/My Books), no staff controls | unit | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.LostBookReportContractTest" --tests "com.example.stismartlib.LogoutClearsStateTest" :app:assembleDebug --console=plain` | ✅ | ✅ green |
| 14-04-02 | 04 | 4 | CLR-01 | T-14-09, T-14-10 | Failed-reload survival, logout race guard, invalid ID rejection, `CancellationException` rethrow, 409/500 retry flow; full debug + release suites green | unit | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` | ✅ | ✅ green |
| 14-05-01 | 05 | 5 | CLR-01, CLR-02 | T-14-11, T-14-12 | `unpaidOverdueFines` `Double` + `PreviewScaffold`/`LibraryRepositoryFacadeTest` alignment, `"Quoted"` + `"Book Price"` filter, multi-window `ClearanceSchedule` + `ClearanceCalendarCard` | unit | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.LibraryRepositoryFacadeTest" --tests "com.example.stismartlib.ClearanceScheduleTest" :app:compileDebugKotlin --console=plain` | ✅ | ✅ green |
| 14-05-02 | 05 | 5 | CLR-01, CLR-02 | T-14-11, T-14-12 | Fractional PHP currency (`25.5`) DTO parsing, multi-window camel/snake decoding, `"Quoted"` + `"Book Price"` confirmed unpaid filter, fake-API `loadClearance()` contract | unit | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.ClearanceDtoParsingTest" --tests "com.example.stismartlib.WebParityTop5Test" --tests "com.example.stismartlib.ClearanceScheduleTest" --tests "com.example.stismartlib.LibraryRepositoryFacadeTest" --console=plain` | ✅ | ✅ green |
| 14-05-03 | 05 | 5 | CLR-01, CLR-02 | T-14-11, T-14-12 | `ClearanceScreen` brand-blue hero, `ClearanceCalendarCard`, PHP stats, override card, `"View active loans"` & `"View fines"` links, `"Total outstanding"` footer | unit + build | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug --console=plain` | ✅ | ✅ green |
| 14-06-01 | 06 | 6 | BRW-01..CLR-02 | T-14-13 | Seeded Phase 14 Light & Dark `@Preview` fixtures compiling cleanly with full debug + release unit suites | unit + build | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug --console=plain` | ✅ | ✅ green |
| 14-06-02 | 06 | 6 | BRW-01..CLR-02 | T-14-13 | `Pixel_5` `PreviewActivity` light (incl. `ScheduleBorrowingWarningPreview`), dark (incl. `BookCatalogScreenDarkPreview`), and `1.3x` font-scale screenshots inspected via `read_file`, zero production mutations, `pm clear` + emulator stopped | visual + unit | `cd "C:/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt` — fake-API tests for `BRW-01` and `BRW-02` (dates parsing, `available: false`, UUID reuse/regeneration, 2-pending & duplicate guards, closed/fines guards, schedule list filter, cancel busy/error/`reloadAfterWrite`, `auth.tracked`)
- [x] `app/src/test/java/com/example/stismartlib/ReservationsParityTest.kt` — fake-API tests for `BRW-03` (DTO parsing of `coverImagePath`/`scheduledPickupDate`/`waitingExpiresAt`/`pickupDeadline`, Active vs History filter, non-swallowed cancel error + `reloadAfterWrite`, parallel load with independent errors)
- [x] `app/src/test/java/com/example/stismartlib/LostBookReportContractTest.kt` — fake-API tests for `CLR-01` (optimistic `Pending` status, `reloadAfterWrite` of history/clearance/My Books, sign-out guard, `CancellationException` rethrow, `Quoted` + `Book Price` charge filter)
- [x] Extend existing `ClearanceDtoParsingTest.kt`, `ClearanceScheduleTest.kt`, `WebParityTop5Test.kt`, and verify `LogoutClearsStateTest.kt` stays green for all new repository fields

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Light, dark (`darkTheme = true`), and `font_scale = 1.3` visual check on `Pixel_5` emulator for `BookCatalogScreen` (calendar icon), `BookDetailScreen` (inline schedule expanded), `ReserveBookScreen` (Scheduled borrowing + Active/History tabs + card parity), `BorrowingHistoryScreen` (`ReportLostDialog`), and `ClearanceScreen` (`ClearanceCalendar` windows + filtered charges + footer + links) | BRW-01, BRW-02, BRW-03, CLR-01, CLR-02 (D-16) | Compose visual layout, dark-mode contrast, chip wrapping, and font-scale clipping cannot be verified by JVM unit tests alone; real mutations must NEVER be sent to production (D-00b) | Build debug APK (`./gradlew :app:installDebug --console=plain`), launch seeded `PreviewApp` previews via `adb shell am start -n com.example.stismartlib/androidx.compose.ui.tooling.PreviewActivity -e composable com.example.stismartlib.ui.preview.<PreviewName>`, capture screenshots in light, dark, and `font_scale 1.3`, and inspect via `read_file` |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 45s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-12-10 (Plan 14-06)

---

## Emulator Visual Verification Record (Plan 14-06, 2026-12-10)

Device: `Pixel_5` AVD (camera-less, no snapshot), debug APK via `:app:installDebug`, seeded `PreviewActivity` only. No sign-in, no credentials, no request to production. Unit suites: debug 493/493 and release 493/493 passed, `:app:assembleDebug` passed (after the dark-mode fix commit `980777a`).

Screenshots live in git-ignored `build/uishots/` (absolute: `C:/Users/Ethan/AndroidStudioProjects/STI ILMS/build/uishots/`). Every PNG below was opened and inspected.

| Capture | File (`p14-*.png`) | Result |
|---------|--------------------|--------|
| Catalog, light | `light-catalog`, `light-catalog-fixed` | PASS. First capture was the launch splash (retaken at 14 s). `Lucide.CalendarDays` icon on both rows, Available/Reserved badges readable |
| Schedule borrowing, light | `light-schedule` | PASS. Date chips scroll horizontally (third chip clipped by design), semester-end caption, Review schedule + Cancel |
| Schedule duplicate warning, light | `light-schedule-warning` | PASS. Orange Warning banner legible, View requests & reservations + Cancel |
| Reserve parity, light | `light-reserve`, `light-reserve-scroll` | PASS. Scheduled/Unfulfilled cards, Active requests 3 / Request history 1 tabs, pickup deadline, assigned copy, Cancel request, Back |
| Report lost dialog, light | `light-reportlost`, `light-reportlost-fixed` | PASS. Warning banner, inline error banner, red Submit lost report, blue Keep book record |
| Clearance parity, light | `light-clearance`, `light-clearance-scroll`, `light-clearance-fixed` | PASS. Brand-blue hero, multi-window schedule (Open / Upcoming), PHP 25.50 fines, loans with ACC-0011 and 14 hours, charges 25.50 + 450.00, Total outstanding 475.50 footer |
| Catalog, dark | `dark-catalog`, `dark-catalog-fixed` | FIXED. Calendar icon was dim brand blue on navy; now onSurface |
| Schedule borrowing, dark | `dark-schedule` | PASS |
| Reserve parity, dark | `dark-reserve` | PASS. Status pills and tabs readable |
| Report lost dialog, dark | `dark-reportlost`, `dark-reportlost-fixed` | FIXED. Keep book record was dark blue on dark surface (near invisible); now onSurface |
| Clearance parity, dark | `dark-clearance`, `dark-clearance-scroll`, `dark-clearance-fixed` | FIXED. View active loans / View fines links and clock/calendar icons were dark blue on navy; now onSurface. Override card (Authorized override: Cleared, Graduating review, Maria Cruz) readable |
| Schedule, 1.3x font | `font13-schedule` | PASS. Text wraps, buttons intact, chips scroll |
| Reserve, 1.3x font | `font13-reserve` | PASS. Cards grow, no overlap. Request history tab clips at the right edge inside a scrollable pill row |
| Clearance, 1.3x font | `font13-clearance`, `font13-clearance-scroll` | PASS. Hero, window dates wrap onto extra lines (8:00 / AM) without clipping, charges and footer intact |
| Report lost dialog, 1.3x font | `font13-reportlost` | PASS. Wraps cleanly |

Not rendered on screen: the `Warning` banner in dark mode (no dark variant of `ScheduleBorrowingWarningPreview` exists in the plan) and `BookDetailScreen` inline schedule (not in this plan's preview list).

Cleanup: `font_scale` restored to 1.0, `cmd uimode night auto`, `/sdcard/shot.png` removed, `pm clear com.example.stismartlib` returned `Success`, `run-as ... ls shared_prefs` reported no such directory, `adb emu kill` issued.
