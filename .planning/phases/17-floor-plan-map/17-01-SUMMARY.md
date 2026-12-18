---
phase: 17-floor-plan-map
plan: 01
subsystem: floor-plan
tags: [compose, coil, zoom, dark-theme, kotlin]
requires: []
provides:
  - Zoom toolbar (Zoom in, Zoom out, Reset view) on the floor plan image
  - Pure helpers zoomedScale, panLimit, canZoomIn, canZoomOut
  - BookLocationDto?.shelfText(loading) fallback helper
affects: [17-02, 17-03]
tech-stack:
  added: []
  patterns: [pure internal helpers for gesture math tested on the JVM, dark-only LightSurface backing]
key-files:
  created: []
  modified:
    - app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt
    - app/src/main/java/data/FloorPlanData.kt
    - app/src/test/java/com/example/stismartlib/FloorPlanTest.kt
key-decisions:
  - "ZOOM_STEP = 1.5f so four taps go 1x to 5x; snap zoom, no animation"
  - "LightSurface backing only in dark theme, light theme unchanged (D-07)"
  - "Coil request size bounded at MAX_DECODE_PX = 2048"
requirements-completed: [MAP-01, MAP-02]
duration: 15min
completed: 2026-12-10
status: complete
actuals:
  tokens: 6000
  tasks: 2
  commits: 2
plan_head_before: 53e46b8fc34372ec08b64ec28cb677efa4d07004
plan_head_after: 08c122790729bb18cdd5d5b346557f4034ca9680
commits: 2
---

# Phase 17 Plan 01: Floor plan zoom toolbar, dark backing and shelf fallback Summary

Floor plan viewer gains a web-style zoom toolbar sharing one clamped scale/offset state with pinch and double-tap, a dark-theme-only light backing, a 2048 px decode bound, and a unit-tested "Location not recorded" fallback.

## Tasks

| Task | Commit | Result |
|------|--------|--------|
| 1 Tracer: zoom toolbar | 4fc9c28 | Zoom in/out IconButtons and Reset view PortalButton; `zoomBy` and `reset` shared with gestures; enabled states from `canZoomIn`/`canZoomOut`; 9 new tests |
| 2 Backing, decode, fallback | 08c1227 | `.background(backing)` after the clip (dark only); `ImageRequest.size(MAX_DECODE_PX)`; `shelfText` extracted; 3 new tests |

## Verification

- `:app:testDebugUnitTest :app:testReleaseUnitTest` green; FloorPlanTest runs 17 tests, 0 failures, in both variants.
- Task 1 and Task 2 grep gates passed. FloorPlanApi.kt and FloorPlanDtos.kt untouched since 5722ab7 (D-04).
- `graphify update .` run after the code change.

## Deviations from Plan

None - plan executed as written. Task 1 RED was the unresolved-reference state (tests written before the helpers existed); no separate red Gradle run was made.

## Not verified here (routed to 17-03)

- Dark backing on a real render (Read of location-dark.png vs location-light.png).
- Reset view returning to 1x on device, and pinch, pan, double-tap feel (17-03 Task 1 and Task 3).

## Known Stubs

None.

## Threat Flags

None. T-17-01 (decode bound) and T-17-02 (userFacingMessage path untouched) are in place.

## Self-Check: PASSED

Files exist (FloorPlanScreen.kt, FloorPlanData.kt, FloorPlanTest.kt); commits 4fc9c28 and 08c1227 are ancestors of HEAD.
