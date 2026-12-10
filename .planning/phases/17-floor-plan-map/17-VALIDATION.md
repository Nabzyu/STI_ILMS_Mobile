---
phase: "17"
slug: "floor-plan-map"
# status lifecycle: draft (seeded by plan-phase) → validated (set by validate-phase §6)
# audit-milestone §5.5 distinguishes NOT-VALIDATED (draft) from PARTIAL (validated + nyquist_compliant: false) (#2117)
status: draft
nyquist_compliant: false
wave_0_complete: false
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

Filled in by the planner from the PLAN.md tasks. Requirement-to-test mapping from research:

| Requirement | Behavior | Test Type | Automated Command | File Exists | Status |
|-------------|----------|-----------|-------------------|-------------|--------|
| MAP-01 | Image DTO parses the server shape; `data: null` means nothing published | unit | `--tests "*FloorPlanTest.imageParsesServerShape"` | ✅ `FloorPlanTest.kt` | ⬜ pending |
| MAP-01 | Zoom steps clamp to 1..MAX_ZOOM; pan limit is 0 at 1x | unit | `--tests "*FloorPlanTest.zoom*" --tests "*FloorPlanTest.panLimit*"` | ❌ W0 | ⬜ pending |
| MAP-01 | Production serves the image the web uses | read-only check | server source (a) + SELECT-only SQL (b) + emulator (c) | n/a | ⬜ pending |
| MAP-02 | No shelf, blank shelf or null location gives "Location not recorded" | unit | `--tests "*FloorPlanTest.missingShelfFallsBackToText"` | ❌ W0 | ⬜ pending |
| MAP-02 | `detailLine` text unchanged | unit | `--tests "*FloorPlanTest.detailLineNeedsAnAccession"` | ✅ | ⬜ pending |
| MAP-02 | "View location" opens the titled floor plan with the shelf text and no broken map | manual/emulator | see below | n/a | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `app/src/test/java/com/example/stismartlib/FloorPlanTest.kt`: add tests for `zoomedScale`, `panLimit`, `shelfText` in the same change as the code (file exists, no framework install)

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Toolbar buttons visible, not clipped; dark image on a light backing | MAP-01 | Compose rendering, no UI test harness | PreviewActivity on `Pixel_5`: `FloorPlanLocationPreview`, `FloorPlanLocationDarkPreview`, `FloorPlanEmptyPreview` |
| Production image shows, zoom buttons and gestures work | MAP-01 | Needs production data and a signed-in session | Ethan signs in on the test account; drawer "Library floor plan"; zoom in to 5x, out to 1x, Reset, pan, pinch, double-tap |
| "View location" fallback | MAP-02 | Navigation and production data | From a book detail and a reservation: `Shelf: <label>` or `Shelf: Location not recorded` above the full image; no writes |
| Dark theme, 1.3x font, API 26 | MAP-01 | Visual | `cmd uimode night yes/no`, font_scale 1.3, `Sti_Api26` spot check; restore settings and clear app data afterwards |

Never type credentials. No production writes (no uploads, no borrow or reserve).

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 240s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
