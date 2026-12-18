---
phase: "17"
slug: "floor-plan-map"
# status lifecycle: draft (seeded by plan-phase) → validated (set by validate-phase §6)
# audit-milestone §5.5 distinguishes NOT-VALIDATED (draft) from PARTIAL (validated + nyquist_compliant: false) (#2117)
status: draft
nyquist_compliant: true
wave_0_complete: true
created: "2026-12-10"
---

# Phase 17 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4.13.2, plain JVM unit tests (no Robolectric, no Compose UI unit tests) |
| **Config file** | none; `app/build.gradle.kts` |
| **Quick run command** | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.FloorPlanTest" --console=plain` |
| **Full suite command** | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` |
| **Estimated runtime** | ~90 seconds (quick), ~240 seconds (full) |

---

## Sampling Rate

- **After every task commit:** Run the quick run command
- **After every plan wave:** Run the full suite command
- **Before `/gsd-verify-work`:** Full suite must be green (debug and release), emulator checks done
- **Max feedback latency:** 240 seconds

---

## Per-Task Verification Map

Filled in by the planner from the PLAN.md tasks (3 plans: 17-01 and 17-02 in wave 1, 17-03 in wave 2).

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 17-01-01 | 01 | 1 | MAP-01 | T-17-SC | Tracer: Zoom in (+), Zoom out (−), Reset view toolbar drives the same clamped scale/offset as pinch and double-tap; `zoomedScale` clamps to 1..`MAX_ZOOM`, `panLimit` is 0 at 1x; enabled states from `canZoomIn` (off only at 5x) and `canZoomOut` (off only at 1x, shared by Reset view), pinned by `zoomInDisabledOnlyAtMax`, `zoomOutAndResetDisabledOnlyAtOneX`, `buttonPathReachesBothDisabledStates` (D-06) | unit + compile | `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin :app:testDebugUnitTest --tests "com.example.stismartlib.FloorPlanTest" --console=plain` + grep gates on `zoomedScale(`, the three labels, `enabled = canZoomIn(scale)` (>=1), `enabled = canZoomOut(scale)` (>=2) and the three enabled-state test names | ✅ `FloorPlanTest.kt` (new cases W0) | ✅ green |
| 17-01-02 | 01 | 1 | MAP-01, MAP-02 | T-17-01, T-17-02, T-17-03 | Dark-only `LightSurface` backing, light theme unchanged (D-07; grep proves presence only, the rendered result is the 17-03-01 named PNG check); decode capped at `MAX_DECODE_PX` 2048; `shelfText` gives "Location not recorded" for null, empty, whitespace-only and no-break-space labels and shows other labels verbatim (D-05); FloorPlanApi/DTOs unchanged (D-04) | unit | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` + grep gates + D-04 `git log 5722ab7..HEAD` preservation gate | ✅ `FloorPlanTest.kt` (new cases W0) | ✅ green |
| 17-02-01 | 02 | 1 | MAP-01, MAP-02 | T-17-04, T-17-05 | Read-only D-03 (a) server source and (b) SELECT-only SQL (aggregates and schema metadata only) recorded in `17-CHECKS.md` with the D-03 stop-rule line | read-only check | grep gates on `17-CHECKS.md` headings, one `D-03 stop rule:` line, no storage URL or host | n/a (created) | ✅ green |
| 17-02-02 | 02 | 1 | MAP-02 | T-17-05, T-17-06 | D-08 John note drafted, untracked, unsent; precondition: stop rule not fired | doc | grep gates on note headings + `git ls-files` empty | n/a (created) | ✅ green |
| 17-03-01 | 03 | 2 | MAP-01 | T-17-SC | PreviewActivity renders (light, dark, 1.3x, API 26), uiautomator content-desc "Zoom in"/"Zoom out"/"Reset view", 48dp bounds, enabled-state flips after taps, Reset view back to 1x; dark-only backing by a named Read of `location-dark.png` (FloorPlanLocationDarkPreview) against `location-light.png` (FloorPlanLocationPreview) | emulator preview + manual PNG read | PNG count >= 7 in `build/uishots/phase17/` + content-desc greps on `toolbar-1x.xml` + `enabled=` greps on `toolbar-1x.xml`, `toolbar-zoomed.xml`, `toolbar-reset.xml`, `toolbar-max.xml` | n/a | ✅ green |
| 17-03-02 | 03 | 2 | (D-03 c) | T-17-07 | Ethan signs in on the test account; Claude never types credentials | manual (checkpoint:human-action) | n/a | n/a | ✅ green |
| 17-03-03 | 03 | 2 | MAP-01, MAP-02 | T-17-07, T-17-08, T-17-09 | Production smoke (c): image, zoom, pan re-clamp, readable when zoomed, dark backing, "View location" fallback; no production write; sign-out, `pm clear`, settings restored | emulator + human-check | 7 result bullets + `- Teardown: done` in `17-CHECKS.md`, no `fail` line, `nyquist_compliant: true` | n/a | ✅ green |

Requirement-to-test mapping kept from research: `imageParsesServerShape` and `detailLineNeedsAnAccession` stay green unchanged (MAP-01, MAP-02). The MAP-02 highlight half is deferred by D-01 and has no test.

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `app/src/test/java/com/example/stismartlib/FloorPlanTest.kt`: add tests for `zoomedScale`, `panLimit`, `canZoomIn`, `canZoomOut`, `shelfText` in the same change as the code (file exists, no framework install)

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Toolbar buttons visible, not clipped; dark image on a light backing | MAP-01 | Compose rendering, no UI test harness; `isAppDarkTheme()` is a @Composable branch JVM tests cannot render | PreviewActivity on `Pixel_5`: `FloorPlanLocationPreview`, `FloorPlanLocationDarkPreview`, `FloorPlanEmptyPreview`; the D-07 check is a Read of `location-dark.png` against `location-light.png` (17-03 Task 1 step 5) |
| Production image shows, zoom buttons and gestures work | MAP-01 | Needs production data and a signed-in session | Ethan signs in on the test account; drawer "Library floor plan"; zoom in to 5x, out to 1x, Reset, pan, pinch, double-tap |
| "View location" fallback | MAP-02 | Navigation and production data | From a book detail and a reservation: `Shelf: <label>` or `Shelf: Location not recorded` above the full image; no writes |
| Dark theme, 1.3x font, API 26 | MAP-01 | Visual | `cmd uimode night yes/no`, font_scale 1.3, `Sti_Api26` spot check; restore settings and clear app data afterwards |

Never type credentials. No production writes (no uploads, no borrow or reserve).

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 240s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** signed off 2026-12-10 (plan 17-03). Pinch, two-finger pan and double-tap were not exercised through adb and stay a human check.
