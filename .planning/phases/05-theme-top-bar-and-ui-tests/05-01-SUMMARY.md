---
phase: 05-theme-top-bar-and-ui-tests
plan: 01
subsystem: ui
tags: [theme, sharedpreferences, compose, instrumented-test]
requires: []
provides:
  - ThemePrefs (plain prefs file smartlib_theme, key theme_mode) read before the first composed frame
  - ThemeController that saves each real change
  - first androidTest file (ThemePrefsTest), proving the instrumented source set builds and runs on the Pixel_5 AVD
affects: [05-02]
tech-stack:
  added: []
  patterns: ["device setting in plain SharedPreferences, copied from CatalogViewPrefs"]
key-files:
  created:
    - app/src/test/java/com/example/stismartlib/ThemeModeTest.kt
    - app/src/androidTest/java/com/example/stismartlib/ThemePrefsTest.kt
  modified:
    - app/src/main/java/com/example/stismartlib/ui/theme/ThemeMode.kt
    - docs/wiki/ui-design-system.md
    - docs/wiki/known-gaps.md
key-decisions:
  - "Save lives in ThemeController's setter (onChange), wired to ThemePrefs.set by rememberThemeController; MainActivity, DashboardScreen and PreviewScaffold are untouched"
  - "Splash and window background follow the system setting (accepted limit, D-04 amendment 2026-12-08), recorded in known-gaps.md"
requirements-completed: [CLN-05]
duration: 1h 10m
completed: 2026-12-09
status: complete
actuals:
  tokens: 3200
  tasks: 2
  commits: 2
plan_head_before: bf3a4d4dffc0585f4860d80e0a268a6588316a3b
plan_head_after: bc3896eb95ebdfa65e8bca078c0cd64449e151ca
---

# Phase 5 Plan 1: Theme persistence (CLN-05) Summary

The student's Light, Dark or System choice is saved to the plain prefs file `smartlib_theme` (key `theme_mode`) on every real change and read back in `rememberThemeController()` before the first frame, so it survives closing and reopening the app.

## What was built

- `ThemeMode.toStorage()` and `ThemeMode.fromStorage(raw)`: null, blank and unknown words fall back to System (D-01, T-05-01).
- `ThemePrefs(context)`: `get()` / `set()` on `smartlib_theme`, holds only the mode word (D-02, T-05-02). Only `ThemeMode.kt` names the file, so sign-out and session end cannot clear it.
- `ThemeController(initialMode, onChange)`: private state plus a `themeMode` setter that returns early on no change and otherwise calls `onChange`. The constructor never saves. `rememberSaveable` is gone (count 0, was 2).
- `ThemeModeTest` (5 JVM tests) and `ThemePrefsTest` (4 instrumented tests, the first androidTest file).
- Wiki: `ui-design-system.md` describes the saved theme; `known-gaps.md` drops "not persisted", records the splash/window-background limit, and names the theme choice in the backup note.

## Verification results

| Gate | Result |
|------|--------|
| ThemeModeTest (JVM) | 5/5 pass; RED run first failed to compile as expected |
| Unit suites, from result XML | testDebugUnitTest 420 tests, 0 failures, 0 errors; testReleaseUnitTest 420 tests, 0 failures, 0 errors (baseline 415 each, +5) |
| Single-writer / untouched-files gate | pass: no `rememberSaveable`, `smartlib_theme` only in ThemeMode.kt, MainActivity.kt and PreviewScaffold.kt unchanged, DashboardScreen.kt numstat still 7/8 (Ethan's hunks) |
| ThemePrefsTest (connected, Pixel_5 AVD) | 4 run, 4 pass, 0 failed, 0 skipped (freshInstanceReadsWhatWasSaved, missingFileStartsOnSystem, savedModeIsTheControllersStartingMode, controllerChangeReachesDisk) |
| Launch screenshot, saved Dark on light system | pass (sign-in screen drawn dark) |
| Launch screenshot, saved Light on dark system | pass (sign-in screen drawn light) |
| Mean luminance | dark = 0.088, light = 0.937 (gate: dark < 0.5, light > 0.5, gap >= 0.3; gap 0.85) |
| Prefs file read back after the dark launch | still `dark` (launching does not write) |
| Wiki gate | pass |
| Device reset | `cmd uimode night` reports no, `pm clear` done, /data/local/tmp file removed; emulator left running for 05-02 |

## Pending (not run by the executor)

End-of-phase UAT item: on the Pixel_5 debug build Ethan signs in with the dedicated test account, switches to Dark in the drawer, swipes the app away, reopens; repeats with Light; signs out. Pass when the app's own screens reopen in the last chosen theme with no Light frame before the dashboard, and the sign-in screen after sign-out keeps the theme. Splash and window background may follow the system (accepted limit). Harvest into the phase UAT.

## Deviations from Plan

None. The plan was executed as written.

## Decisions Made

- Theme save is wired through the controller setter with a default no-op `onChange`, so `PreviewScaffold`'s `ThemeController(mode)` call compiles unchanged.

## Issues Encountered

None.

## Known Stubs

None.

## Threat Flags

None. No new network, auth or trust-boundary surface; the prefs file holds only the mode word.

## Commits

- 9c771bd feat(05-01): save the theme choice and restore it at launch (ThemeMode.kt, ThemeModeTest.kt)
- bc3896e test(05-01): prove the theme save path on a device and update the wiki (ThemePrefsTest.kt, two wiki files)

## Self-Check: PASSED

- ThemeMode.kt, ThemeModeTest.kt, ThemePrefsTest.kt exist; both commits are on HEAD; the task commits contain only the paths the plan names; none of Ethan's dirty files or hunks were staged.
