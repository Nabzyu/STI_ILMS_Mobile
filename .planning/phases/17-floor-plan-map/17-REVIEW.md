---
phase: 17-floor-plan-map
reviewed: 2026-12-10T00:00:00Z
depth: standard
files_reviewed: 3
files_reviewed_list:
  - app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt
  - app/src/main/java/data/FloorPlanData.kt
  - app/src/test/java/com/example/stismartlib/FloorPlanTest.kt
findings:
  critical: 0
  warning: 3
  info: 4
  total: 7
  necessity: 1
status: issues_found
---

# Phase 17: Code Review Report

**Reviewed:** 2026-12-10
**Depth:** standard
**Files Reviewed:** 3 (diff `53e46b8..HEAD -- app/`, commits 4fc9c28, 08c1227, 204fa72)
**Status:** issues_found

## Summary

Phase 17 adds a zoom toolbar (Zoom in, Zoom out, Reset view), a light backing behind the image in dark theme only, a 2048 px decode limit, and the `shelfText` fallback helper. The project rules hold: `CancellationException` is rethrown, there are no new `!!`, the icons are Lucide, and colours come from theme tokens (`LightSurface` is a theme constant and `Color.Transparent` is not a raw hex). The pure helpers are correct and have tests. The `ZOOM_STEP` arithmetic checks out: four taps go 1.5, 2.25, 3.375, then 5 (clamped from 5.06), and four taps back reach 1.

No security issues or blockers. Three warnings:

- Button zoom moves the view away from where the user panned.
- The location card says "Location not recorded" when the lookup actually failed.
- The screen does not scroll. In landscape or at large font sizes, the new toolbar row leaves little or no height for the image.

The `necessity` rubric was read and applied.

## Warnings

### WR-01: Zoom buttons do not keep the visible point in place, so the view jumps away from the shelf the user panned to

**File:** `app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt:269-272`
**Issue:** `graphicsLayer` scales around the frame centre and then translates by `offset`. The content point at the frame centre is `-offset / scale`. `zoomBy` changes `scale` but leaves `offset` unchanged. After a zoom-in tap, the centre shows `-offset / (scale * ZOOM_STEP)`, which is closer to the image centre. Example: the user pans to a shelf in a corner at 2x and taps Zoom in. The view slides toward the middle of the plan, and the user has to pan again at every step. Zoom out moves the view the other way until the clamp stops it. Finding a shelf is the main purpose of the screen (MAP-02 fallback), and the web toolbar this copies keeps the view in place. The code that sets offset is inside the composable, so no test covers it.
**Fix:** Scale the offset by the same ratio, then clamp. Pull the calculation into a pure helper so it can have a test:
```kotlin
/** Offset that keeps the frame-centre point fixed when scale changes from [from] to [to]. */
internal fun zoomedOffset(offset: Offset, from: Float, to: Float): Offset = offset * (to / from)

fun zoomBy(factor: Float) {
    val next = zoomedScale(scale, factor)
    offset = clamp(zoomedOffset(offset, scale, next), next)
    scale = next
}
```
Add a test to `FloorPlanTest`: `zoomedOffset(Offset(100f, -40f), 2f, 3f) == Offset(150f, -60f)`. Add another test: after zooming back to 1x, `clamp` returns `Offset.Zero`.

### WR-02: The location card says "Location not recorded" when the location request failed

**File:** `app/src/main/java/data/FloorPlanData.kt:21-22`, `app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt:162,193`
**Issue:** `shelfText(loading)` has only two states besides loading: there is a label, or "Location not recorded". When `bookLocation` (or `floorPlanImage`, which cancels the sibling `async`) throws, the `LaunchedEffect` (lines 103-120) leaves `location == null` and sets `loading = false` and `error`. The card then shows "Shelf: Location not recorded" under the error banner. That states that the library has no record. In fact the app does not know: the request failed. D-05 requires that exact wording only when the server returns no shelf. A student may give up on a book that is on a shelf. The new helper and its tests (`missingShelfFallsBackToText`) lock in this wrong wording.
**Fix:** Pass the failure state through and give it separate wording:
```kotlin
fun BookLocationDto?.shelfText(loading: Boolean, failed: Boolean = false): String = when {
    loading -> "Loading…"
    this?.shelfLabel?.isNotBlank() == true -> shelfLabel
    failed -> "Unavailable"
    else -> "Location not recorded"
}
```
In `FloorPlanContent`, call `BookLocationCard(location, loading, failed = error != null)`. Add a test: `null.shelfText(loading = false, failed = true) == "Unavailable"`. Also add a case showing that a label is still shown when there is an error.

### WR-03: The toolbar row takes about 56 dp from a weighted image in a column that does not scroll, so the image can shrink to nothing in landscape or at large font sizes

**File:** `app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt:141-170, 281-314`
**Issue:** `FloorPlanContent` is a `fillMaxSize` `Column` with no scroll, and the image gets only the height left over (`weight(1f)` at line 221 and again at line 314). This phase adds a fixed 48 dp toolbar row and an 8 dp spacer above the frame. The manifest does not lock orientation (`AndroidManifest.xml` has no `screenOrientation`). In landscape, the dashboard top and bottom bars leave roughly 200 to 250 dp. The header, the location card on the "View location" route, the banner, the toolbar and the two-line caption need more than that. The weighted frame then measures 0 dp, and the rest of the content is clipped with no way to scroll. Large font scale on a short phone gives the same result. Plan 17-03 checked only portrait renders on a Pixel 5 at 1.3x, so this is untested. It is inferred from the layout code, not seen on a device.
**Fix:** Draw the toolbar over the image instead of in the column. CONTEXT D-06 explicitly allows "overlay on the image". Then it uses no column height. Also give the frame a minimum height:
```kotlin
Box(modifier = modifier.fillMaxWidth().heightIn(min = 200.dp)) {
    Box(/* frame: clip, background, border, gestures */ Modifier.matchParentSize()) { AsyncImage(...) }
    Row(Modifier.align(Alignment.TopEnd).padding(8.dp), ...) { /* Zoom in, Zoom out, Reset view */ }
}
```
If the frame can still be squeezed below its minimum, make the parent column scroll only when the space is too small (for example, `BoxWithConstraints` with `maxHeight < 480.dp` → `verticalScroll`). Check with an emulator render in landscape on the titled route.

## Info

### IN-01: Already defended elsewhere: `sizeIn(minWidth = 48.dp, minHeight = 48.dp)` repeats what M3 `IconButton` already does

**File:** `app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt:291, 299`
**Category:** necessity
**Issue:** Material3 `IconButton` (BOM 2024.09.00, `gradle/libs.versions.toml:12`) already applies `minimumInteractiveComponentSize()`, which gives a 48 dp touch target. The 48 dp bounds measured in 17-03 come from that. The extra `sizeIn` does nothing. This rests on the library internals, not on code in this repository, so it is Info.
**Fix:** Remove both `sizeIn` modifiers and the `sizeIn` import. Keep the 48 dp check in the visual verification step.

### IN-02: The leaf composable reads `LocalThemeController` to decide dark mode

**File:** `app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt:255`
**Issue:** `isAppDarkTheme()` reads `LocalThemeController`, whose default is `error("ThemeController not provided")` (`ThemeMode.kt:79-81`). A Compose UI test or preview that wraps `FloorPlanContent` only in `STIOrmocLibraryTheme(darkTheme = …)` crashes. Such a wrapper could also show a backing that does not match the colour scheme. `PreviewApp` provides the controller today, so nothing is broken yet.
**Fix:** Decide from the active colour scheme so the backing always matches the theme that is drawn: `val backing = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) LightSurface else Color.Transparent`.

### IN-03: The toolbar row cannot wrap at the largest font scales

**File:** `app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt:282-310`
**Issue:** Two 48 dp icon buttons and a text `PortalButton` sit in a `Row` that cannot wrap. At 1.3x font the Reset view button is already 400 px (about 145 dp). At Android 14's 2.0x font on a 360 dp wide screen (288 dp after the 16 dp padding on each side), the row can exceed the width and clip "Reset view". This judgment is untested on a device.
**Fix:** Use a `FlowRow` with `Arrangement.End`, or make Reset view an icon button with `contentDescription = "Reset view"` (the web wording stays in the label).

### IN-04: The pan offset is not re-clamped when the frame changes size

**File:** `app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt:319`
**Issue:** `onSizeChanged { size = it }` updates the bounds but not `offset`. If the frame shrinks while the image is zoomed and panned to an edge (multi-window resize, a foldable, or the WR-03 layout squeeze), the offset goes past `panLimit`. An empty strip shows until the next gesture. This existed before phase 17. `panLimit` is new but makes the same assumption.
**Fix:** `.onSizeChanged { size = it; offset = clamp(offset, scale) }`.

---

_Reviewed: 2026-12-10_
_Reviewer: Claude (gsd-code-reviewer)_
_Depth: standard_
