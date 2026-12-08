---
phase: "5"
slug: "theme-top-bar-and-ui-tests"
# status lifecycle: draft (seeded by plan-phase) → validated (set by validate-phase §6)
# audit-milestone §5.5 distinguishes NOT-VALIDATED (draft) from PARTIAL (validated + nyquist_compliant: false) (#2117)
status: draft
nyquist_compliant: false
wave_0_complete: false
created: "2026-12-08"
---

# Phase 5 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4.13.2 (JVM unit tests); AndroidX Test JUnit 1.3.0 + Compose ui-test-junit4 (BOM 2024.09.00) + MockWebServer 4.12.0 (instrumented, added in 05-02) |
| **Config file** | none; `testInstrumentationRunner = androidx.test.runner.AndroidJUnitRunner` already in `app/build.gradle.kts` |
| **Quick run command** | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.ThemeModeTest" --console=plain` |
| **Full suite command** | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` then `./gradlew :app:connectedDebugAndroidTest --console=plain` on a booted Pixel_5 AVD |
| **Estimated runtime** | unit suites ~1-2 min; connected run ~1 min warm (first androidTest compile ~1m40s) |

---

## Sampling Rate

- **After every task commit:** the task's own `<automated>` commands (ThemeModeTest, or the single instrumented test or class)
- **After every plan wave:** both unit suites; after 05-02 also the full connected run
- **Before `/gsd-verify-work`:** full suite green, plus the 05-01 human-check (drawer toggle and restart with the test account)
- **Max feedback latency:** Gradle-bound, about 2 minutes (accepted for this project since Phase 1; no faster runner exists for instrumented tests)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 5-01-01 | 01 | 1 | CLN-05 | T-05-01, T-05-02 | Unknown stored value falls back to System; prefs hold only the mode word | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.ThemeModeTest" --console=plain` | ❌ W0 (created in task) | ⬜ pending |
| 5-01-02 | 01 | 1 | CLN-05 | T-05-02, T-05-03 | Real save path on a device (ThemePrefs round trip, controller change on disk, saved mode as start); test deletes its prefs file; device reset after the launch check (night mode off, app data cleared) | instrumented + device screenshot + doc grep | `./gradlew :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.stismartlib.ThemePrefsTest" --console=plain`, then `test -s build/uishots/theme-saved-dark.png && test -s build/uishots/theme-saved-light.png && ! cmp -s build/uishots/theme-saved-dark.png build/uishots/theme-saved-light.png`, then the PowerShell System.Drawing mean-luminance gate (dark < 0.5, light > 0.5, light at least 0.3 brighter) | ❌ W0 (ThemePrefsTest and screenshots created in task) | ⬜ pending |
| 5-02-01 | 02 | 2 | TEST-05 | T-05-04, T-05-05, T-05-07, T-05-08, T-05-SC | Fake server wired before launch; logout before the seam is cleared; only this plan's LoginScreen.kt hunk staged (staged and committed diff exactly 3/1, or 5/3 under the fallback; Ethan's 3/4 stays unstaged) | instrumented + git gates | `./gradlew :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.stismartlib.SignInAndSessionEndTest#signInReachesDashboard" --console=plain` | ❌ W0 (created in task) | ⬜ pending |
| 5-02-02 | 02 | 2 | TEST-05, CLN-06 | T-05-05 | Session end clears token, stored session and identity; Dark saved before launch is drawn on the dashboard and still drawn and saved after session end | instrumented | `./gradlew :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.stismartlib.SignInAndSessionEndTest" --console=plain` | ❌ W0 (created in 5-02-01) | ⬜ pending |
| 5-02-03 | 02 | 2 | TEST-05 | T-05-04, T-05-06, T-05-09 | Release code untouched since 6c193cb; app uninstalled and emulator shut down | unit (executed-result XML: ≥420 per variant, 0 failures/errors) + instrumented (≥3 SignInAndSessionEndTest and ≥4 ThemePrefsTest) + grep | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` and `./gradlew :app:connectedDebugAndroidTest --console=plain` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `app/src/test/java/com/example/stismartlib/ThemeModeTest.kt` — CLN-05 storage words, System fallback, save on change (05-01 Task 1, written before the code)
- [ ] `app/src/androidTest/java/com/example/stismartlib/ThemePrefsTest.kt` — CLN-05 real-device save path; first file of the androidTest source set, no new dependency (05-01 Task 2)
- [ ] `mockwebserver` in `gradle/libs.versions.toml` and `androidTestImplementation(libs.mockwebserver)` in `app/build.gradle.kts` — 05-02 Task 1
- [ ] `app/src/androidTest/java/com/example/stismartlib/FakeLibraryServer.kt` — shared fake-API rule (05-02 Task 1)
- [ ] `app/src/androidTest/java/com/example/stismartlib/SignInAndSessionEndTest.kt` — TEST-05, the CLN-06 guard and the D-02 theme check; test helpers (`clickLabel`, `signIn`, `launchApp`, `meanLuminance`) are private in this file, so there is no `UiTestSupport.kt` (05-02 Tasks 1-2)

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Drawer toggle choice survives closing and reopening, with no Light frame before the dashboard (launch splash and window background may follow the system setting) | CLN-05 (D-04 as amended 2026-12-08) | Reaching the drawer needs a production sign-in that only Ethan may type; a one-frame flash is not visible in a screenshot | 05-01 Task 2 human-check: sign in with the test account on the Pixel_5 AVD, switch to Dark, swipe the app away, reopen; repeat with Light; sign out and confirm the sign-in screen keeps the theme |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 5s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** {pending / approved YYYY-MM-DD}
