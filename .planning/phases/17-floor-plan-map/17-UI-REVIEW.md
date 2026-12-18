# Phase 17 — UI Review

**Audited:** 2026-12-10
**Baseline:** 17-CONTEXT.md D-05..D-07 + sti-design-system skill (no UI-SPEC.md)
**Screenshots:** captured earlier on emulator (build/uishots/phase17/: location-light, location-dark, location-dark-font130, location-light-zoomed); no new capture (Android app, no web dev server)
**Interaction captures:** off (Android app; zoomed state taken from the existing render)
**Scope:** `git diff 53e46b8..HEAD -- app/` → `app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt`

---

## Pillar Scores

| Pillar | Score | Key Finding |
|--------|-------|-------------|
| 1. Copywriting | 3/4 | Hint line only covers gestures, not the new buttons; error message shown twice |
| 2. Visuals | 2/4 | Zoomed image paints over the frame border; toolbar mixes borderless icons with a bordered button |
| 3. Color | 3/4 | D-07 met; disabled "Reset view" looks the same as enabled; white panel is harsh in dark theme |
| 4. Typography | 3/4 | Shelf line uses `FontWeight.Black` and title overrides `titleSmall` with Bold (pre-existing, not phase 17) |
| 5. Spacing | 3/4 | On the 4dp grid; toolbar row adds about 72dp of height above the map |
| 6. Experience Design | 3/4 | D-06 met (labels, 48dp, 1x..5x, clamp); upscaled image goes soft at high zoom; no way to see the current zoom level |

**Overall: 17/24**

---

## Top 3 Priority Fixes

1. **WARNING — Zoomed image covers the frame border** (location-light-zoomed.png: the outline vanishes on all four sides). The frame edge disappears, so the map looks unframed and runs into the page. Fix: in `ZoomableFloorPlan`, move `.border(1.dp, outline, Shape2Xl)` after the content, e.g. draw the border on a sibling overlay `Box(Modifier.matchParentSize().border(...))` inside the frame, or use `drawWithContent { drawContent(); drawOutline }`.
2. **WARNING — Disabled "Reset view" looks enabled at 1x** (location-light.png / location-dark.png: the minus icon is greyed, while Reset view has full-contrast text and border). Users tap it and nothing happens. Fix: dim the disabled `PortalButton` Secondary (content alpha 0.38, like `iconColors.disabledContentColor`), or always enable Reset view.
3. **WARNING — Toolbar styles do not match** (+/− are bare `IconButton`s, Reset is a bordered `PortalButton` Secondary). The row reads as two control groups. Fix: put all three in the same style: either outlined icon buttons with the same border/shape as PortalButton Secondary, or make + and − `PortalButton` Secondary with icon-only content and the labels kept as `contentDescription`.

---

## Detailed Findings

### Pillar 1: Copywriting (3/4)
- D-05 copy "Shelf: Location not recorded" is kept through `shelfText(loading)`; it was not changed. PASS.
- D-06 labels "Zoom in", "Zoom out", "Reset view" are present (FloorPlanScreen.kt, the `Icon(... contentDescription=...)` calls and the `PortalButton` text). PASS.
- WARNING: The hint "Pinch to zoom. Double-tap to reset." (FloorPlanImageArea) is now partly stale. It does not mention the buttons, and Reset view now does the same as double-tap. A shorter "Pinch or use + and − to zoom." would cover both.
- WARNING: When loading fails, `ElmsBanner(error)` and `ElmsEmptyState("Floor plan unavailable", "Unable to load the floor plan.")` both appear, so the user reads the same message twice. This is pre-existing, not phase 17.
- Minor: the empty-state body "Floor plan image not available yet." repeats its title "No floor plan yet".

### Pillar 2: Visuals (2/4)
- WARNING: The modifier order is `.clip(Shape2Xl).background(backing).border(...)`, then the AsyncImage child. Children draw after the border modifier, so the image draws over the border once scaled (location-light-zoomed.png). At 1x in light theme the yellow image also touches the left and right border. See Fix 1.
- WARNING: The toolbar mixes styles (bare icons and an outlined button). The right-aligned row also leaves the left half empty at 1x font size. See Fix 3.
- In dark theme the white frame (D-07) is the brightest thing on screen and pulls focus away from the shelf card, which is the actual answer. That was the decision accepted in D-07; a softer light surface (e.g. `LightSurfaceVariant`-type token) would soften it without recolouring the image.
- Focal point: in location mode the shelf card leads with the bold "Shelf: Circulation · Shelf A-3", which is good. The icon has `contentDescription = null` and is decorative, which is correct.

### Pillar 3: Color (3/4)
- Only theme tokens are used: `onSurface`, `onSurfaceVariant` and `outline`. `LightSurface` is used for the dark backing. No raw hex values were added. PASS.
- The phase fixed a real bug: `iconColors` sets `contentColor = onSurface` so + and − are visible in dark theme (commit 204fa72, location-dark.png). PASS.
- WARNING: The disabled appearance is inconsistent: the − icon is at 0.38 alpha, while the disabled Reset view (PortalButton Secondary) is not visibly dimmed. See Fix 2.

### Pillar 4: Typography (3/4)
- Phase 17 added no new type styles. The toolbar uses PortalButton's own text style.
- WARNING (pre-existing): BookLocationCard overrides `titleSmall` with `FontWeight.Bold` and `titleMedium` with `FontWeight.Black`. That puts three weights in one small card, and Black is not used elsewhere in the system. Use the theme weights instead.
- At 130% font (location-dark-font130.png), the detail line wraps cleanly and Reset view still fits on one line. PASS.

### Pillar 5: Spacing (3/4)
- All values are on the grid (8dp toolbar gap, 8dp spacers, 16dp page padding), which matches the skill's 4dp rule. PASS.
- WARNING: The 48dp toolbar plus an 8dp spacer take about 56–72dp away from the map frame. At 130% font the map shrinks noticeably (location-dark-font130.png). You could overlay the controls inside the frame's top-right corner, as web FloorMap does, so the map keeps that height.

### Pillar 6: Experience Design (3/4)
- D-06: the buttons are kept at least 48dp with `sizeIn(48.dp)`. The `canZoomIn`/`canZoomOut` limits are unit-tested (FloorPlanTest.kt). Pan is clamped after a button zoom (`zoomBy` re-clamps the offset). Pinch and double-tap are kept. PASS.
- D-07: backing is applied only in dark theme, and the image is not recoloured. PASS.
- WARNING: The image is decoded at a maximum of 2048px (`MAX_DECODE_PX`) and then scaled up to 5x with `graphicsLayer`. The zoomed render is visibly soft (location-light-zoomed.png), which hurts the point of zooming in to read shelf labels on a real plan. Consider re-requesting a larger size when scale > 2, or accept it and document the limit.
- Minor: zoom level is not shown (web has no readout either). Screen readers get no feedback when + is tapped. Add a `stateDescription` such as "2.3x" on the frame.
- Minor: `pointerInput(Unit)` double-tap plus `transformable` work. However, once zoomed, a one-finger drag pans the image inside a non-scrolling Column, which is fine here.
- Loading, error (retry) and empty states all exist (pre-existing). Refresh is disabled while loading.

---

## Files Audited
- app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt
- app/src/main/java/data/FloorPlanData.kt (diff only)
- .planning/phases/17-floor-plan-map/17-CONTEXT.md (D-05..D-07)
- .claude/skills/sti-design-system/SKILL.md (spacing/component sections)
- build/uishots/phase17/location-light.png, location-dark.png, location-dark-font130.png, location-light-zoomed.png
