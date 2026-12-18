---
phase: 04-dead-code-removal-and-repository-split
plan: 03
subsystem: build
tags: [camera-removal, manifest, gradle, dead-code-removal, qr-attendance, android]
status: complete

requires:
  - phase: 04-dead-code-removal-and-repository-split
    provides: 04-02 staff shell removal
provides:
  - Manifest declares INTERNET only; no camera permission or hardware feature
  - CameraX and ML Kit dependencies and catalog entries removed
  - DashboardRoute.Attendance ("attendance") replaces the QR-login route name
  - QrLoginScreen, its preview and QrScannerPlaceholder deleted
affects: [04-04, 04-10]

requirements-completed: [CLN-02]

actuals:
  tokens: 6000
  tasks: 3
  commits: 3
plan_head_before: 73e0f1993e4e3907b4dd5e94212df551601368fd
plan_head_after: 3459a5c5476d65d25b1a503c129839c165eb8f56

tech-stack:
  added: []
  patterns:
    - "Camera-less verification: boot Pixel_5 with -camera-back none -camera-front none and check dumpsys media.camera reports zero devices"

key-files:
  created: []
  modified:
    - app/src/main/AndroidManifest.xml
    - app/build.gradle.kts
    - gradle/libs.versions.toml
    - app/src/main/java/dashboard/DashboardRoute.kt
    - app/src/main/java/dashboard/DashboardScreen.kt
    - app/src/main/java/dashboard/components/DashboardComponents.kt
    - app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt
    - docs/wiki/build-and-testing.md
    - docs/wiki/known-gaps.md
    - docs/wiki/screens.md
    - docs/wiki/startup-and-navigation.md
    - docs/wiki/ui-design-system.md
  deleted:
    - app/src/main/java/dashboard/qr/QrLoginScreen.kt

key-decisions:
  - "Route renamed to attendance to match the screen it renders (D-10); AttendanceScreen.kt and its labels untouched (D-09)"

duration: 20 min
completed: 2026-11-15
---

# Phase 4 Plan 03: Camera and QR login removal Summary

Unused CameraX and ML Kit stack, the camera permission and both camera hardware features, and the preview-only QR login screen are gone; the release APK dropped from 35,962,250 to 14,328,798 bytes and the debug build cold-starts on an emulator with zero cameras.

## Accomplishments

- **Task 1 (fe9ad44, tracer):** deleted manifest lines for CAMERA, `android.hardware.camera` (required) and `camera.autofocus`; deleted 5 Gradle implementation lines and 7 catalog entries (versions `camerax`, `mlkitBarcode` plus five aliases).
- **Task 2 (cec6a9a):** deleted `QrLoginScreen.kt`, its preview and `QrScannerPlaceholder`; `DashboardRoute.QrLogin("qr_login")` is now `DashboardRoute.Attendance("attendance")`; callback is `onNavigateToAttendance`. Drawer label "My QR attendance", content description "My QR" and overview label "My QR" unchanged. `AttendanceScreen.kt` byte-identical to 14fbf32.
- **Task 3 (3459a5c):** five wiki pages corrected (dependency row, permissions, known gaps, route name, placeholder list).

## Verification evidence

| Check | Result |
|---|---|
| Release merged manifest grep `camera\|mlkit\|barcode\|vision\|play-services` | exit 1 (no match); INTERNET present |
| `aapt2 dump badging` of release APK grep camera | exit 1 (no match); package line present |
| `releaseRuntimeClasspath` grep camera/mlkit/vision/barcode (retrofit control line present) | exit 1 (no match) |
| Release APK size before / after | 35,962,250 / 14,328,798 bytes (measured at 73e0f19, the 04-02 end state, and after Task 1) |
| Camera-less emulator (Pixel_5, `-camera-back none -camera-front none -no-snapshot`) | `dumpsys media.camera`: `Number of camera devices: 0` |
| `pm list features` (information only) | still lists `android.hardware.camera`, `.any`, `.autofocus`, `.front`, `.flash`, `.concurrent`, `.level.full`, `.capability.*`: the emulator system image advertises camera features even with no camera devices, so the service count is the real check |
| Debug cold start on that emulator | `am start -W` Status ok, LaunchState COLD, 2033 ms; pid alive after 8 s; crash buffer 0 lines naming the app |
| `:app:compileDebugKotlin :app:testDebugUnitTest` | BUILD SUCCESSFUL; 207 `@Test` methods |
| Old QR names under `app/src` (git grep) | none (exit 1); baseline had 18 lines |
| `DashboardRoute.Attendance.route` refs in DashboardScreen | 4 |
| Old names / camera stack under `docs/wiki` | none; `attendance` named in screens.md and startup-and-navigation.md |
| `git status --porcelain -- app/src docs/wiki` after last task | empty |
| App data cleared (`pm clear` Success), emulator stopped (`adb devices` empty), `graphify update .` run | done |

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking/cleanliness] Removed three imports left unused by placeholder deletion**
- **Found during:** Task 2
- **Issue:** Deleting `QrScannerPlaceholder` left `aspectRatio`, `border` and `AccentYellow` imports unused in `DashboardComponents.kt` (plan allowed removing imports that become unused).
- **Fix:** Removed those three imports; compile and tests green.
- **Commit:** cec6a9a

Line numbers in Task 2 had shifted from the plan's (04-02 edits); located by symbol instead. No behaviour impact.

**Total deviations:** 1 minor. **Impact:** none.

## Auth Gates

None.

## Known Stubs

None added. Wiki pages still carry pre-existing "local only" notes unrelated to this plan.

## Threat Flags

None. T-04-06 and T-04-07 mitigated by the manifest, badging and classpath gates above; T-04-08 accepted (AttendanceScreen untouched).

## Next Phase Readiness

Ready for 04-04. The release APK is now 14.3 MB, which also shrinks the 04-10 smoke install.

## Self-Check: PASSED

- fe9ad44, cec6a9a, 3459a5c present on the branch; QrLoginScreen.kt absent; all modified files exist.
