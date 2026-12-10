---
phase: 17-floor-plan-map
fixed_at: 2026-12-10T00:00:00Z
review_path: .planning/phases/17-floor-plan-map/17-REVIEW.md
iteration: 1
findings_in_scope: 3
fixed: 3
skipped: 0
status: all_fixed
---

# Phase 17: Code Review Fix Report

**Fixed at:** 2026-12-10
**Source review:** .planning/phases/17-floor-plan-map/17-REVIEW.md
**Iteration:** 1

**Summary:**
- Findings in scope: 3 (WR-01, WR-02, WR-03; Ethan approved them in chat on 2026-12-10)
- Fixed: 3
- Skipped: 0

Out of scope: IN-01 to IN-04 and the UI review findings. They remain open in their source documents.

## Fixed Issues

### WR-01: Zoom buttons do not keep the visible point in place

**Files modified:** `app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt`, `app/src/test/java/com/example/stismartlib/FloorPlanTest.kt`
**Commit:** 701b534
**Applied fix:** I added two pure helpers next to `panLimit`. `clampedOffset(value, size, scale)` is the old local clamp moved out of the composable. `zoomedOffset(offset, from, to, size)` scales the offset by `to / from` and clamps it again. `zoomBy` now computes the next scale first and calls `zoomedOffset`. The pinch path is unchanged. I added three tests: one checks that the point is kept in both directions, one checks the clamp at the frame edge, and one checks that zooming back to 1x centres the image.

### WR-02: The location card says "Location not recorded" when the request failed

**Files modified:** `app/src/main/java/data/FloorPlanData.kt`, `app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt`, `app/src/test/java/com/example/stismartlib/FloorPlanTest.kt`
**Commit:** 00ea83a
**Applied fix:** `shelfText(loading, failed = false)` now returns "Unavailable" when the lookup failed and no label is known. A known label is still shown. "Location not recorded" is kept for a successful lookup with no shelf (D-05). `BookLocationCard` now receives `failed = error != null`. The existing test expectations are unchanged. I added two tests: one for the failure case and one for a label shown during a failure.

### WR-03: The image can shrink to 0 dp in landscape or at large font sizes

**Files modified:** `app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt`
**Commit:** b8e32e9
**Applied fix:** `FloorPlanContent` is now a `BoxWithConstraints` around a vertically scrolling `FillThenScroll` layout. The layout measures the top part (header, location card, banner) and gives the plan area (toolbar, frame, caption) the rest of the viewport, with a minimum of `MIN_PLAN_AREA_HEIGHT` (240 dp). When the top part and the minimum plan area do not both fit, the page scrolls. In portrait the remaining height is larger than 240 dp, so the measurements are the same as the old weighted column. The toolbar stays in its own row, not over the image. This fix adds no pure logic, so it has no new test. This is a layout change, so a person must check it on a device.

## Verification

- The gates ran in the main checkout, because `workflow.use_worktrees` is false. No worktree was created.
- `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain`: BUILD SUCCESSFUL. Debug ran 630 tests and release ran 630, with 0 failures, 0 errors and 0 skipped. `FloorPlanTest` went from 17 to 22 tests.
- `graphify update .` ran after the changes.
- No emulator render was made for WR-03 in landscape or at large font sizes. Plan 17-03 already needs Ethan's sign-in for device smoke tests.

---

_Fixed: 2026-12-10_
_Fixer: Claude (gsd-code-fixer)_
_Iteration: 1_
