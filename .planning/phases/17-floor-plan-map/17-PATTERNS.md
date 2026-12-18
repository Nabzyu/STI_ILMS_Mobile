# Phase 17: Floor Plan Map - Pattern Map

**Mapped:** 2026-12-10
**Files analyzed:** 5 (all edits to existing files except the John note)
**Analogs found:** 5 / 5 (4 are the files themselves; they are their own best analog)

Excerpts already in 17-RESEARCH.md (Pattern 1 toolbar and clamp sketch, Pattern 2 `shelfText`, test examples, SQL) are not repeated. Reference them by section.

## File Classification

| File | Change | Role | Data Flow | Analog | Match |
|------|--------|------|-----------|--------|-------|
| `app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt` | modify | component (screen) | request-response + local gesture state | itself (`ZoomableFloorPlan`, L226-266) | exact |
| `app/src/main/java/data/FloorPlanData.kt` | modify (add `shelfText`) | utility (pure helper) | transform | `detailLine()` in same file, L20-25 | exact |
| `app/src/test/java/com/example/stismartlib/FloorPlanTest.kt` | modify | test | transform | itself, L40-44 (`detailLineNeedsAnAccession`) | exact |
| `app/src/main/java/ui/preview/ScreenPreviews.kt` | likely no edit | preview | n/a | L651-692 floor plan previews | exact |
| `.planning/phases/17-floor-plan-map/FOR-JOHN-floor-plan-coordinates.md` | new | doc | n/a | `.planning/phases/07-mobile-session-refresh-token/FOR-JOHN-mobile-refresh.md` | role-match |

Tracked-source gate: the four code files are tracked (`git ls-files` confirmed for FloorPlanScreen.kt, FloorPlanData.kt, FloorPlanTest.kt). The Phase 07 FOR-JOHN note is untracked (git status `??`) but is a real file, not a mirror. Do not stage it.

## Pattern Assignments

### `FloorPlanScreen.kt` (component, gesture state)

**Analog:** the existing file. Apply RESEARCH.md "Pattern 1" as the target shape. Facts the sketch depends on:

- `MAX_ZOOM` is `private const val` at L64. Make it `internal` (tests need it), and add `ZOOM_STEP`, `zoomedScale`, `panLimit` beside it, top-level.
- Imports already present: `Row`, `Spacer`, `Column`, `PortalButton`, `PortalButtonVariant`, `Shape2Xl`, `Lucide.*` wildcard (covers `Lucide.ZoomIn/ZoomOut/RotateCcw`), `MaterialTheme`. Need to add `androidx.compose.foundation.background`, `androidx.compose.foundation.layout.Arrangement`, and the `LightSurface` import from `com.example.stismartlib.ui.theme` (package dir `app/src/main/java/com/example/stismartlib/ui/theme/Color.kt:90`).
- Existing clamp to replace with the `panLimit` helper (L232-236):
```kotlin
fun clamp(value: Offset, atScale: Float): Offset {
    val maxX = size.width * (atScale - 1f) / 2f
    val maxY = size.height * (atScale - 1f) / 2f
    return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
}
```
- Existing gesture wiring to keep (L237-250): `rememberTransformableState { zoomChange, panChange, _ -> ... }` (3-arg lambda, keep it), `detectTapGestures(onDoubleTap = { scale = 1f; offset = Offset.Zero })` (swap body for shared `reset()`), `.transformable(transform)`.
- Caller at L198: `ZoomableFloorPlan(imageUrl = imageUrl, modifier = Modifier.weight(1f))`. `weight` is `ColumnScope`-only, so after wrapping in a `Column`, keep `modifier` on the outer Column and put `Modifier.weight(1f)` on the inner image Box.
- Modifier order on the Box today (L242-250): `fillMaxWidth().clip(Shape2Xl).border(...).onSizeChanged{}.pointerInput{}.transformable()`. Insert `.background(LightSurface)` right after `.clip(Shape2Xl)`.
- Caption L202 "Pinch to zoom. Double-tap to reset." stays unless Ethan asks (RESEARCH Pitfall 7).

**Button pattern** (verify signature before use; `components/PortalUi.kt:614-654` per RESEARCH): `PortalButton(text, onClick, modifier, variant = PortalButtonVariant.Secondary, enabled, loading, leadingIcon)`; label doubles as `contentDescription`, min 48dp height. Existing in-file call site to copy the call style from: the Refresh button in `FloorPlanContent` (L105-145, same file, uses `PortalButton` with named args).

**Shelf text extraction:** replace L165-168 inline `when` in `BookLocationCard` with `location.shelfText(loading)` and add import `com.example.stismartlib.data.shelfText`. Imports for the data helpers follow the L44-46 style (one `import ...data.<fn>` per line).

**Error handling:** unchanged. Do not touch the `LaunchedEffect` load block (L67-104): it already rethrows `CancellationException` and uses `userFacingMessage`.

---

### `FloorPlanData.kt` (utility, transform)

**Analog:** `detailLine()` in the same file (L20-25). Pattern: top-level extension on the DTO, one-line KDoc stating the output contract, `takeIf { it.isNotBlank() }` for blank handling, no throwing.

```kotlin
/** "Accession A · Call number C", or null when there is no accession number. */
fun BookLocationDto.detailLine(): String? {
    val accessionNumber = accession?.takeIf { it.isNotBlank() } ?: return null
```
Add `shelfText` as in RESEARCH "Pattern 2". Note the receiver must be nullable (`BookLocationDto?`) because the screen holds a nullable location. Keep it public (like `detailLine`).

---

### `FloorPlanTest.kt` (test, transform)

**Analog:** the file itself. Conventions to copy:
- Package `com.example.stismartlib`, class `FloorPlanTest`, one JUnit4 `@Test fun camelCaseBehaviour()` per case.
- Imports are explicit `org.junit.Assert.assertEquals` / `assertNull` (no wildcard). Add the new helper imports: `com.example.stismartlib.data.shelfText` and `com.example.stismartlib.ui.dashboard.floorplan.{MAX_ZOOM, ZOOM_STEP, zoomedScale, panLimit}` (note the `ui.dashboard.floorplan` package, not the folder path).
- Float asserts need a delta: `assertEquals(expected, actual, 0f)`.
- Style sample (L40-44):
```kotlin
@Test
fun detailLineNeedsAnAccession() {
    assertEquals("Accession 7", BookLocationDto(accession = "7", callNumber = " ").detailLine())
    assertNull(BookLocationDto(accession = "", callNumber = "QA1").detailLine())
}
```
Test bodies are in RESEARCH "Pure-helper tests". Fallback if `internal` is not visible to the test source set: make the helpers public.

---

### `ScreenPreviews.kt` (preview)

**Analog:** L651-692 already has `FloorPlanLocationPreview`, `FloorPlanLocationDarkPreview`, `FloorPlanEmptyPreview` calling `FloorPlanContent(true, PreviewFloorPlanImage, PreviewBookLocation, loading = false, error = null, onRefresh = {})`. If `FloorPlanContent`'s signature does not change, no edit is needed; the buttons and backing show up automatically. Only edit if a parameter is added. Per CLAUDE.md, previews stay in this file. Render check goes through PreviewActivity (RESEARCH Validation step 2).

---

### `FOR-JOHN-floor-plan-coordinates.md` (doc)

**Analog:** `.planning/phases/07-mobile-session-refresh-token/FOR-JOHN-mobile-refresh.md` (64 lines). Structure to copy, in order:
1. `# <Title>: what I need from you` (L1), then `Hi John.` plus a one-sentence summary (L3).
2. `## What it does` / context bullets, short plain sentences (L5-16). For phase 17: production serves only `/image` and `/location`, `/location` has no coordinates, so no highlight is possible.
3. `## Decisions I need from you` numbered list with an options-A/B pattern and the tradeoff stated (L18-33). For phase 17: where the coordinates live (extend `/location` response vs new route), format (box x/y/width/height relative to image size, optional column and row), and image-replace behaviour (coordinates must be tied to the image id).
4. `## What I already checked` with verified facts, no speculation (L44-53). Cite server `main` commit and the read-only SQL results from check (b).
5. `## Follow-ups, not in this PR` (L55-58) and `## After you deploy` (L60-62): app will port the `FloorMap.tsx` highlight once published.
6. Closing one-liner (L64): "Thanks. Tell me if you want ... different ... or anything renamed."

Style rules observed: plain language, short bullets, bold only for key terms, markdown tables only for tunable values, no emojis, no student data, no storage paths (RESEARCH security note). Do not send it or open a server PR (D-08).

## Shared Patterns

### No raw colours; named token for fixed light backing
**Source:** `ui/theme/Color.kt:90` `val LightSurface = Color(0xFFFFFFFF)` (per RESEARCH; confirm line before citing). **Apply to:** the image Box in `ZoomableFloorPlan`.

### Cancellation and error copy
**Source:** `FloorPlanScreen.kt` L67-104 (already compliant). **Apply to:** leave untouched. Any new coroutine code must rethrow `CancellationException`.

### Package vs folder naming
`dashboard/floorplan/` declares `com.example.stismartlib.ui.dashboard.floorplan`; `data/` declares `com.example.stismartlib.data`. Tests import the package names.

### Staging
Stage by explicit path only. Ethan's dirty files (`.gitignore`, `.idea/*`, `.planning/state.json`, `CLAUDE.md`, etc.) must not be staged.

## No Analog Found

None. No new Kotlin files are created.

## Metadata

**Analog search scope:** `app/src/main/java/dashboard/floorplan`, `data/`, `app/src/test`, `ui/preview`, Phase 07 and 15 planning docs
**Files read:** FloorPlanScreen.kt (L1-70, 146-267), FloorPlanData.kt, FloorPlanTest.kt, ScreenPreviews.kt L648-695, FOR-JOHN-mobile-refresh.md
**Not re-verified:** `PortalButton` parameter order and `LightSurface` line number (taken from RESEARCH, which read them this session)
**Pattern extraction date:** 2026-12-10
