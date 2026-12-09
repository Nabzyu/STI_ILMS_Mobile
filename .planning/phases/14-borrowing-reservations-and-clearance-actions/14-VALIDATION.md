---
phase: "14"
slug: "borrowing-reservations-and-clearance-actions"
status: draft
nyquist_compliant: false
wave_0_complete: false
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
| 14-01-01 | 01 | 1 | BRW-01 | T-14-01 | `clientRequestId` UUID reused per `(titleId, date)` on retry; no cross-account writes via `auth.tracked`; sanitized errors via `userFacingMessage` | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.BorrowingScheduleContractTest" --console=plain` | ❌ W0 | ⬜ pending |
| 14-01-02 | 01 | 1 | BRW-02 | T-14-02 | Schedule list & cancel guard against late replies (`auth.tracked`), use `reloadAfterWrite`, and clear on logout (`LogoutClearsStateTest`) | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.BorrowingScheduleContractTest" --tests "com.example.stismartlib.LogoutClearsStateTest" --console=plain` | ❌ W0 | ⬜ pending |
| 14-02-01 | 02 | 1 | BRW-03 | T-14-03 | Reservation cancel surfaces sanitized error (no silent swallow), parallel load isolates schedule/reservation failures | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.ReservationsParityTest" --console=plain` | ❌ W0 | ⬜ pending |
| 14-03-01 | 03 | 1 | CLR-01 | T-14-04 | Lost-book report keeps dialog open while busy, rethrows `CancellationException`, reloads history+clearance+My Books via `reloadAfterWrite`, zero production mutations | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.LostBookReportContractTest" --console=plain` | ❌ W0 | ⬜ pending |
| 14-03-02 | 03 | 1 | CLR-02 | — | `unpaidOverdueFines` decodes fractional PHP currency (`Double`), `ClearanceScheduleDto` decodes `group` + `windows[]`, `OffsetDateTime.parse` handles `+08:00` | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.ClearanceDtoParsingTest" --tests "com.example.stismartlib.ClearanceScheduleTest" --tests "com.example.stismartlib.WebParityTop5Test" --console=plain` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt` — fake-API tests for `BRW-01` and `BRW-02` (dates parsing, `available: false`, UUID reuse/regeneration, 2-pending & duplicate guards, closed/fines guards, schedule list filter, cancel busy/error/`reloadAfterWrite`, `auth.tracked`)
- [ ] `app/src/test/java/com/example/stismartlib/ReservationsParityTest.kt` — fake-API tests for `BRW-03` (DTO parsing of `coverImagePath`/`scheduledPickupDate`/`waitingExpiresAt`/`pickupDeadline`, Active vs History filter, non-swallowed cancel error + `reloadAfterWrite`, parallel load with independent errors)
- [ ] `app/src/test/java/com/example/stismartlib/LostBookReportContractTest.kt` — fake-API tests for `CLR-01` (optimistic `Pending` status, `reloadAfterWrite` of history/clearance/My Books, sign-out guard, `CancellationException` rethrow, `Quoted` + `Book Price` charge filter)
- [ ] Extend existing `ClearanceDtoParsingTest.kt`, `ClearanceScheduleTest.kt`, `WebParityTop5Test.kt`, and verify `LogoutClearsStateTest.kt` stays green for all new repository fields

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Light, dark (`darkTheme = true`), and `font_scale = 1.3` visual check on `Pixel_5` emulator for `BookCatalogScreen` (calendar icon), `BookDetailScreen` (inline schedule expanded), `ReserveBookScreen` (Scheduled borrowing + Active/History tabs + card parity), `BorrowingHistoryScreen` (`ReportLostDialog`), and `ClearanceScreen` (`ClearanceCalendar` windows + filtered charges + footer + links) | BRW-01, BRW-02, BRW-03, CLR-01, CLR-02 (D-16) | Compose visual layout, dark-mode contrast, chip wrapping, and font-scale clipping cannot be verified by JVM unit tests alone; real mutations must NEVER be sent to production (D-00b) | Build debug APK (`./gradlew :app:installDebug --console=plain`), launch seeded `PreviewApp` previews via `adb shell am start -n com.example.stismartlib/androidx.compose.ui.tooling.PreviewActivity -e composable com.example.stismartlib.ui.preview.<PreviewName>`, capture screenshots in light, dark, and `font_scale 1.3`, and inspect via `read_file` |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 45s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
