# Phase 17: Floor Plan Map - Research

**Researched:** 2026-12-10
**Domain:** Android Compose image viewer polish (zoom buttons, dark-theme backing) plus read-only production checks; no new server contract
**Confidence:** HIGH (code and server facts read this session), MEDIUM (Coil sizing behaviour, Compose 1.7 API surface)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
- **D-01:** Phase 17 is a parity close-out. The app builds no shelf highlight, because production has no coordinates to draw. MAP-01 counts as met by the existing image screen after the checks and polish. MAP-02 counts as met on its fallback path (criterion 4: the text location, no empty or broken map). The highlight half of MAP-02 is recorded as deferred and waits on the server.
- **D-02:** Shelf positions are not hard-coded in the app (option rejected). The app must not invent a server contract: a new image upload would break such boxes without any warning.
- **D-03:** The checks are read-only and have three parts: (a) Server `main` source: the mounted floor-plan routes and the `/location` response shape. (b) Read-only Supabase SQL: whether a current `floor_plan_images` row exists (`is_current = TRUE`), and whether any old layout or shelf-coordinate tables exist and hold published data. (c) An emulator smoke test against production, with Ethan signed in on the dedicated test account. Claude never types credentials. No writes, no uploads, no migrations. If (b) finds published layout data that a mounted route could serve, stop and tell Ethan before planning anything beyond D-01.
- **D-04:** The lookup stays by title only. `bookLocation(titleId)` keeps calling `/location?titleId=`. No `copyId` or `barcode` parameter is added, because the book detail screen already lists each copy's shelf.
- **D-05:** When there is no shelf, the screen keeps today's card: "Shelf: Location not recorded" above the full floor image, word for word as the web shows it. No extra hint line.
- **D-06:** Add zoom in (+), zoom out (−) and Reset view buttons to `ZoomableFloorPlan`, as the web's `FloorMap` toolbar has. Pinch and double-tap reset stay. Buttons need accessible labels ("Zoom in", "Zoom out", "Reset view") and touch targets of at least 48dp. The zoom range stays 1x to `MAX_ZOOM` (5x), and panning stays clamped.
- **D-07:** In dark theme the image sits on a white or light surface inside the card. It is not recolored or inverted. Light theme is unchanged.
- **D-08:** Draft `.planning/phases/17-floor-plan-map/FOR-JOHN-floor-plan-coordinates.md`, modeled on `07-mobile-session-refresh-token/FOR-JOHN-mobile-refresh.md`. It should describe the read-only data a highlight needs: for a title or copy, the shelf's position on the published image, as box coordinates relative to the image size, plus optional column and row. Ethan decides whether and when to send it. Claude does not send it or open a server PR.

### Claude's Discretion
- How the zoom buttons are laid out (overlay on the image or a toolbar row above it), as long as they follow the design system (`PortalButton` or icon buttons, Lucide icons, `MaterialTheme` tokens).
- The exact light backing colour in dark theme, chosen from existing theme tokens. No new raw hex.
- Whether a pure helper for button zoom steps (for example `zoomStep(scale, factor)` clamped to 1..MAX_ZOOM) gets a unit test. New non-trivial logic needs one.

### Deferred Ideas (OUT OF SCOPE)
- **Shelf highlight on the floor image (MAP-02 highlight half).** Blocked until the server publishes read-only shelf coordinates for students and faculty. Tracked by the D-08 note for John. When it lands, port the `FloorMap.tsx` focus and highlight behaviour.
- **Per-copy location (`copyId`/`barcode`).** Rejected for now (D-04). Revisit together with the highlight, since a copy's column and row only matter on a map.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| MAP-01 | The floor plan screen shows the library floor image the web shows | Server `GET /api/v1/floor-plan/image` is the same call the web `FloorPlanImagePage` makes; app already renders it. Work left: read-only checks (3 parts), zoom buttons, light backing in dark theme, optional Coil decode-size fix for readability at zoom |
| MAP-02 | "View location" opens the floor plan with the shelf highlighted; with no coordinates it falls back to the current text location | Per D-01 only the fallback half is delivered. Wiring already exists (BookDetail and Reserve screens, titled route). Work left: confirm the fallback in the emulator, extract a pure `shelfText` helper so criterion 4 gets an automated test, draft the John note (D-08) |
</phase_requirements>

## Summary

Production exposes exactly two floor-plan routes to students and faculty: `GET /image` and `GET /location`. `/location` returns `{ title, shelfLabel, accession, callNumber }` or `null`, with no coordinates. The web's `FloorPlanImagePage` makes the same two calls, and the app's `FloorPlanScreen.kt` already makes them too. The map components (`FloorMap.tsx`, `FloorPlanPage.tsx`) exist in the web tree but call routes that `app.js` does not mount. The `floor_plan_state`, `floor_plan_shelves` and `floor_plan_versions` tables exist in the schema (migration 005) with an unmounted repository, so published layout JSON may exist in the database but nothing serves it. That is the one fact the read-only SQL (D-03b) must settle, and a non-empty published layout is the stop condition in D-03.

The code change is small and confined to `FloorPlanScreen.kt`. `ZoomableFloorPlan` gets a toolbar row of three buttons that mutate the same `scale` and `offset` state as the gestures, and a constant white backing. Recommended approach: toolbar row above the image (outside the gesture Box, so no pointer conflicts), **snap** zoom (not animated), a step of 1.5x, `PortalButton` secondary variant with `weight(1f)`, and `LightSurface` as a theme-independent backing. Snap beats animate here because the project's Compose foundation is the 1.7 line (BOM 2024.09.00) while the current docs show newer `transformable` lambda and `animateBy` signatures, and snapping avoids a Reset-versus-running-animation race.

Two non-obvious items for the plan: (1) Coil probably decodes the image at its layout size, so zoom past 1x may look soft. A one-line `ImageRequest.size(...)` cap fixes this and should be gated on the emulator check. (2) Criterion 4 (fallback text) currently lives inline in a composable `when`, so extract it to a pure helper to test it.

**Primary recommendation:** Single plan, three waves worth of work in one file set: (1) read-only checks, (2) `FloorPlanScreen.kt` toolbar + backing + pure helpers with tests + preview updates, (3) emulator verification in light, dark and 1.3x font, then the FOR-JOHN note.

## Project Constraints (from CLAUDE.md)

- Backend is production only. The app cannot change server contracts (`.claude/CLAUDE.md` Constraints).
- No secrets in git; no student personal data in logs, docs or the vault.
- Each change keeps existing unit tests green; new logic gets a test in the same change. Baseline noted in CLAUDE.md session learnings: 264 tests after `ba0e690` (may have grown).
- All versions come from `gradle/libs.versions.toml`. No new dependency is needed here.
- Never write a raw `Color(0xFF...)` in a screen; use `MaterialTheme.colorScheme` or a named token in `Color.kt`.
- Lucide icons preferred; `Portal*` and `Elms*` components before new ones; 48dp minimum touch target; 4dp spacing grid.
- Rethrow `CancellationException`; do not add `!!`; user-facing errors via `userFacingMessage`.
- Comments only for the why; no KDoc restating the signature.
- Every screen needs a `@Preview`; add them to `ui/preview/ScreenPreviews.kt`.
- Run `graphify update .` after code changes. Never stage Ethan's dirty files; stage by explicit path. Worktrees are off (`use_worktrees=false`).
- Device smoke: never type credentials; Ethan signs in; no production writes.
- GSD workflow: edits go through `/gsd-execute-phase`.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Floor image URL and upload history | API / Backend (`GET /floor-plan/image`) | Database / Storage (`floor_plan_images`, Supabase bucket `floor-plan-images`) | The server picks the current row and builds a public storage URL |
| Shelf text for a title | API / Backend (`GET /floor-plan/location`) | Database | Server SQL picks an Available copy first |
| Shelf coordinates | None today (deferred) | Database tables exist, unserved | No mounted route; blocked on John (D-08) |
| Image download and decode | Browser / Client (Coil `AsyncImage`) | CDN / Static (Supabase public storage) | Public URL, no auth header |
| Zoom, pan, clamp, buttons | Client (Compose state) | none | Pure client UI state, reset on leaving the screen |
| Fallback text "Location not recorded" | Client | none | Client renders null/blank `shelfLabel` as the web does |

## Standard Stack

### Core (all already in the project; nothing to install)

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Compose foundation (`transformable`, `detectTapGestures`) | BOM 2024.09.00 [VERIFIED: gradle/libs.versions.toml `composeBom`]; foundation 1.7.0/1.7.2 present in Gradle cache | Gesture zoom and pan | Already used by `ZoomableFloorPlan` |
| Coil `AsyncImage` | 2.7.0 [CITED: project CLAUDE.md Key Dependencies] | Loads the public image URL | Already used |
| `icons-lucide-cmp` | 2.2.1 [CITED: project CLAUDE.md] | `Lucide.ZoomIn`, `Lucide.ZoomOut`, `Lucide.RotateCcw` | House icon set |
| JUnit 4.13.2 | [CITED: project CLAUDE.md] | Pure-helper unit tests | Existing test stack; no Robolectric or Compose unit-test harness |

Lucide icon names: class files `Zoom_inKt`, `Zoom_outKt`, `PlusKt`, `MinusKt`, `MaximizeKt` exist in the debug API jar [VERIFIED: `unzip -l icons-lucide-cmp-debug-api.jar`]. The Kotlin property names are `Lucide.ZoomIn` / `Lucide.ZoomOut` by the library's naming convention [ASSUMED: compile to confirm]. `Lucide.RotateCcw` is already used in `ElmsEmptyState` code (`components/PortalUi.kt:178`) [VERIFIED: grep].

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Snap zoom (`scale = ...`) | `TransformableState.animateZoomBy` | Smoother, but needs `rememberCoroutineScope`, and Reset must `stopTransformation` or the animation overwrites it. Current docs show a 4-arg `rememberTransformableState` lambda (centroid) and `animateBy`, which are newer than the 1.7 line the project resolves [CITED: developer.android.com TransformableState reference; version mapping ASSUMED]. Not worth the version risk |
| `PortalButton` x3 | Material `IconButton` for +/- and a `PortalButton` for Reset | Saves width at large font scale. `IconButton` has precedent only for password toggles in auth screens. Use only if the emulator 1.3x check shows clipping |
| Overlay buttons on the image | Toolbar row above (recommended) | Overlay sits inside the `transformable` + `pointerInput` Box and risks double-tap and drag conflicts. A row above matches the web toolbar placement |

**Installation:** none.

## Package Legitimacy Audit

No external packages are added in this phase. Audit not applicable; `gsd-tools package-legitimacy check` not run.

## Architecture Patterns

### System Architecture Diagram

```
Entry points
  Drawer "Library floor plan" / overview card / notification  -> route floor_plan            -> FloorPlanScreen(titleId = null)
  BookDetail "View location" / Reserve "View location"        -> book_location/{titleId}    -> FloorPlanScreen(titleId)

FloorPlanScreen (LaunchedEffect keyed on titleId, reloadKey)
  |-- async repository.floorPlanImage()  --GET /api/v1/floor-plan/image-->  data {imageUrl, uploadedAt, uploadedBy} | null
  |-- async titleId?.let bookLocation()  --GET /api/v1/floor-plan/location?titleId=-->  {title, shelfLabel, accession, callNumber} | null
  v
FloorPlanContent
  |-- PageHeader (+ Refresh)
  |-- BookLocationCard  (only when titleId != null)
  |       shelfLabel blank or location null  -> "Shelf: Location not recorded"   [criterion 4 fallback]
  |-- ElmsBanner (error)
  '-- FloorPlanImageArea
        loading -> ElmsLoadingBlock | imageUrl -> ZoomableFloorPlan | failed -> empty "unavailable" | else -> "No floor plan yet"

ZoomableFloorPlan  (state: scale 1..MAX_ZOOM, offset clamped, size)
  |-- Toolbar Row:  [Zoom out] [Zoom in] [Reset view]  --> zoomedScale() + clamp()   (NEW)
  '-- Box (clip, border, LightSurface backing (NEW), transformable, double-tap reset)
        '-- AsyncImage(Fit) with graphicsLayer(scale, translation)
```

### Recommended Project Structure

```
app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt   # edit: toolbar, backing, internal helpers
app/src/main/java/ui/preview/ScreenPreviews.kt             # edit: previews already exist (lines 651-692); re-render only
app/src/test/java/com/example/stismartlib/FloorPlanTest.kt # edit: add helper tests
.planning/phases/17-floor-plan-map/FOR-JOHN-floor-plan-coordinates.md   # new (D-08)
```

`FloorPlanScreen.kt` is 267 lines, so adding about 60 lines stays far under the 800-line ceiling; no new file needed.

### Pattern 1: Buttons and gestures share one state, with the clamp in one place

**What:** Keep `scale` and `offset` as plain state. Define one `zoomBy(factor)` used by the buttons, and make the existing `rememberTransformableState` lambda and the buttons share the same pure helpers. Because the clamp runs after every scale change, zooming out while panned pulls the offset back inside the new limit automatically.
**When to use:** any time buttons and gestures drive one transform.
**Example (sketch for the planner; verify it compiles):**

```kotlin
// pure, internal so FloorPlanTest can reach it
internal const val MAX_ZOOM = 5f            // currently private; make internal
internal const val ZOOM_STEP = 1.5f         // 1 -> 1.5 -> 2.25 -> 3.4 -> 5 (4 taps); web uses 1.25 and unbounded

internal fun zoomedScale(scale: Float, factor: Float): Float = (scale * factor).coerceIn(1f, MAX_ZOOM)

/** Largest pan in px either way that keeps the zoomed image covering a frame of [extent] px. */
internal fun panLimit(extent: Int, scale: Float): Float = extent * (scale - 1f) / 2f

// inside ZoomableFloorPlan
fun clamp(value: Offset, atScale: Float): Offset {
    val maxX = panLimit(size.width, atScale); val maxY = panLimit(size.height, atScale)
    return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
}
fun zoomBy(factor: Float) { scale = zoomedScale(scale, factor); offset = clamp(offset, scale) }
fun reset() { scale = 1f; offset = Offset.Zero }   // double-tap and Reset button share this

Column(modifier = modifier.fillMaxWidth()) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        PortalButton("Zoom out", { zoomBy(1f / ZOOM_STEP) }, Modifier.weight(1f), PortalButtonVariant.Secondary,
            enabled = scale > 1f, leadingIcon = Lucide.ZoomOut)
        PortalButton("Zoom in", { zoomBy(ZOOM_STEP) }, Modifier.weight(1f), PortalButtonVariant.Secondary,
            enabled = scale < MAX_ZOOM, leadingIcon = Lucide.ZoomIn)
        PortalButton("Reset view", ::reset, Modifier.weight(1f), PortalButtonVariant.Secondary,
            enabled = scale > 1f || offset != Offset.Zero, leadingIcon = Lucide.RotateCcw)
    }
    Spacer(Modifier.height(8.dp))
    Box(Modifier.weight(1f).fillMaxWidth().clip(Shape2Xl).background(LightSurface)
        .border(1.dp, MaterialTheme.colorScheme.outline, Shape2Xl)
        /* onSizeChanged, pointerInput(onDoubleTap = { reset() }), transformable as today */) { /* AsyncImage unchanged */ }
}
```

Facts behind the sketch:
- `PortalButton(text, onClick, modifier, variant, enabled, loading, leadingIcon)` sets `contentDescription = text`, `role = Button`, and `sizeIn(minWidth = 48.dp, minHeight = 52.dp)`, so the 48dp target and the accessible labels come for free [VERIFIED: `components/PortalUi.kt:614-654` read this session, `.sizeIn(minWidth = 48.dp, minHeight = 52.dp)`, `contentDescription = text`].
- A disabled `PortalButton` is dimmed to 0.45 alpha and ignores clicks (`clickable(enabled = clickable)`) [VERIFIED: PortalUi.kt:638-646].
- `graphicsLayer` default pivot is the centre, so the existing clamp (`size * (scale - 1) / 2`) is exact and zoom is about the frame centre [VERIFIED: FloorPlanScreen.kt:231-239, 258-263; pivot default is [ASSUMED: Compose default `TransformOrigin.Center`]].
- `ZoomableFloorPlan` currently receives `Modifier.weight(1f)` from `FloorPlanImageArea` (a `ColumnScope` function). After wrapping in a `Column`, keep `modifier` on the outer Column and put `weight(1f)` on the inner Box.
- On a 360dp-wide phone each button gets about 104dp (328 - 2x8, divided by 3), which is tight for icon + "Zoom out" at 1.3x font. Plan a fallback: drop `leadingIcon` on the three buttons, or switch +/- to icon-only. Decide from the emulator check.

### Pattern 2: Extract the fallback text so criterion 4 is testable

```kotlin
// FloorPlanData.kt, next to detailLine(); same behaviour as FloorPlanScreen.kt:165-168
fun BookLocationDto?.shelfText(loading: Boolean): String = when {
    loading -> "Loading…"
    else -> this?.shelfLabel?.takeIf { it.isNotBlank() } ?: "Location not recorded"
}
// BookLocationCard: text = "Shelf: ${location.shelfText(loading)}"
```

This is a behaviour-preserving extraction. D-05 is unchanged: the card still reads "Shelf: Location not recorded".

### Anti-Patterns to Avoid

- **Overlaying buttons inside the `transformable` Box.** Pointer events from children interact with the parent's `detectTapGestures` and `transformable`. A row above avoids the question.
- **`animateZoomBy` plus a snapping Reset.** A running animation re-applies after Reset. Use snap for all of them.
- **Branching on `isAppDarkTheme()` for the backing.** A fixed light token is simpler and identical in light theme (see Pitfall 2).
- **Hard-coded shelf boxes (D-02) or a new `copyId` param (D-04).** Locked out.
- **Changing the `FloorPlanApi`/DTOs.** They already match the server. Locked by D-04 and the "no new server contract" rule.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Button with label, 48dp target, disabled state | A custom clickable Box with `Icon` | `PortalButton(variant = Secondary, leadingIcon = ...)` | Has role, `contentDescription`, min size, disabled alpha |
| Pinch/pan | A custom pointer loop | Existing `transformable` + `rememberTransformableState` | Already in place and working |
| Light backing | A new raw `Color(0xFFFFFFFF)` or a new token | `LightSurface` (`ui/theme/Color.kt:90`, `val LightSurface = Color(0xFFFFFFFF) // --sl-bg-elevated`) | Named token exists; skill rule allows a raw token when the colour must stay fixed across themes |
| Unavailable/empty states | Ad-hoc text | Existing `ElmsEmptyState`, `ElmsLoadingBlock`, `ElmsBanner` | Already used in `FloorPlanImageArea` |
| Animated zoom | `Animatable` + custom state | Nothing: snap | See Alternatives |

**Key insight:** this phase adds no capability that needs a library. The risk is regressions in a 267-line file and missing the dark-theme legibility check, not missing tooling.

## Common Pitfalls

### Pitfall 1: Zoomed image looks soft (readability, criterion 2)
**What goes wrong:** At 2x to 5x the floor plan text is blurry even though the file is sharp.
**Why it happens:** Coil's `AsyncImage` sizes the request from layout constraints, so the decoded bitmap is about the frame size and `graphicsLayer` just upscales it [ASSUMED: Coil 2 default size resolution; confirm in emulator]. The server accepts images up to 4 MB, so source resolution is high.
**How to avoid:** If the emulator check shows softness, pass an `ImageRequest` with a bounded size, for example `ImageRequest.Builder(LocalContext.current).data(imageUrl).size(2048, 2048).build()`. Do not use `Size.ORIGINAL`: a 4 MB PNG can decode to a very large bitmap and risk OOM on API 26 devices.
**Warning signs:** Letters in the plan are smooth-blurry at 3x but crisp at 1x.

### Pitfall 2: Image invisible or low-contrast in dark theme (D-07)
**What goes wrong:** A floor plan with a transparent background or dark linework disappears on `DarkSurface`/`DarkBackground`.
**Why it happens:** The Box has no background today, so the card colour shows through.
**How to avoid:** `.background(LightSurface)` on the Box, after `.clip(Shape2Xl)` so corners stay rounded. `LightSurface` equals `colorScheme.surface` in light theme, so light theme is visually unchanged. Alternatives, in order: `colorScheme.onSurface` in dark is `#E9EEF8` (off-white, slightly blue) which seams against a pure white opaque image; `colorScheme.surface` would be dark in dark theme (wrong).
**Warning signs:** Dark preview shows the logo or plan with no visible background; a white flash while Coil loads is expected and acceptable (note it in the verification).

### Pitfall 3: Stale pan after zoom-out
**What goes wrong:** After zoom-out by button the image sits off-centre with empty edges.
**Why it happens:** Offset is clamped only on gestures.
**How to avoid:** `zoomBy()` re-clamps `offset` at the new scale, as in Pattern 1.

### Pitfall 4: Layout break at large font scale
**What goes wrong:** Three labelled buttons wrap or clip at 1.3x font on a 360dp screen.
**How to avoid:** `weight(1f)` on each, check at `font_scale 1.3` (android-visual-verification step 5); fall back to icon-less or icon-only buttons.

### Pitfall 5: Rotation or refresh resets the zoom
**Fact:** `remember` (not `rememberSaveable`) holds the zoom, and Refresh swaps in `ElmsLoadingBlock`, which disposes it. This is today's behaviour and acceptable; do not add saving.

### Pitfall 6: "View location" for a title the server cannot find
**Fact:** `bookLocation()` returns null for a non-numeric or non-positive id and the server returns `data: null` for no active copy [VERIFIED: FloorPlanData.kt:15-18; floor-plan-image.service.ts `location()` ends `rows[0] ? {...} : null`]. Both render "Shelf: Location not recorded" over the full image. An HTTP error (422 for an invalid id) throws and shows the banner plus the image if it had already loaded; `FloorPlanScreen` assigns `image` before awaiting `location`. Do not change this.

### Pitfall 7: Hint copy no longer matches the screen
**Fact:** The caption under the image says "Pinch to zoom. Double-tap to reset." (FloorPlanScreen.kt:202). With buttons, "Pinch to zoom, or use the buttons. Double-tap to reset." is clearer, but D-05/D-06 do not cover it. Leave as is unless Ethan wants the change; mention it in the plan as an optional one-liner.

## Code Examples

### Pure-helper tests (JUnit4, same style as `FloorPlanTest.kt`)

```kotlin
// Add to app/src/test/java/com/example/stismartlib/FloorPlanTest.kt
// imports: com.example.stismartlib.ui.dashboard.floorplan.{MAX_ZOOM, ZOOM_STEP, zoomedScale, panLimit}, com.example.stismartlib.data.shelfText
@Test fun zoomInStopsAtMax() = assertEquals(MAX_ZOOM, zoomedScale(4f, ZOOM_STEP), 0f)
@Test fun zoomOutStopsAtOne() = assertEquals(1f, zoomedScale(1.2f, 1f / ZOOM_STEP), 0f)
@Test fun panLimitIsZeroAtOneX() = assertEquals(0f, panLimit(1000, 1f), 0f)
@Test fun panLimitIsHalfTheExtraWidth() = assertEquals(2000f, panLimit(1000, 5f), 0f)   // 1000 * 4 / 2
@Test fun missingShelfFallsBackToText() {
    assertEquals("Location not recorded", null.shelfText(loading = false))
    assertEquals("Location not recorded", BookLocationDto(shelfLabel = "  ").shelfText(loading = false))
    assertEquals("A-3", BookLocationDto(shelfLabel = "A-3").shelfText(loading = false))
    assertEquals("Loading…", null.shelfText(loading = true))
}
```
`internal` top-level members of `main` are visible to the module's `test` source set in Kotlin Android projects [ASSUMED: standard Kotlin module semantics; `FloorPlanContent` is already `internal` and used from `ScreenPreviews.kt` in main]. If the compiler disagrees, make the helpers `fun` (public) as `detailLine()` is.

### Read-only checks (D-03), exact commands

(a) Server source on `main` (already read this session; re-run to record the commit):

```bash
git -C "C:\Users\Ethan\Documents\github\StiOrmocLibrary" fetch -q
git -C "C:\Users\Ethan\Documents\github\StiOrmocLibrary" log -1 --format=%h origin/main          # 34dac1a when researched
git -C "C:\Users\Ethan\Documents\github\StiOrmocLibrary" show origin/main:apps/api/src/app.js | grep -n -i floor
git -C "C:\Users\Ethan\Documents\github\StiOrmocLibrary" show origin/main:apps/api/src/modules/floor-plan/floor-plan.routes.ts
```
Observed: `app.use('/api/v1/floor-plan', requireJwtRoles('Librarian', 'Student', 'Faculty'), floorPlanRouter)` at app.js:153 [VERIFIED: grep output]. The router is the file shown in Sources; it registers `GET /image`, `GET /location`, and a Librarian-only `POST /image`. There are no `/floor-plan`, `/books`, `/editor`, `/versions`, `/shelves` or `/background` routes in the router [VERIFIED: floor-plan.routes.ts read this session].

(b) Read-only SQL via the Supabase MCP `execute_sql` (SELECT only, no DDL/DML; execution-time task):

```sql
-- 1. Exactly one current image, and what it points at
SELECT id, storage_path, original_name, mime_type, uploaded_at, is_current
FROM floor_plan_images WHERE is_current = TRUE;               -- expect 1 row (the partial unique index allows at most 1)
SELECT count(*) AS image_rows FROM floor_plan_images;

-- 2. Which floor_plan tables exist
SELECT table_name FROM information_schema.tables
WHERE table_schema = 'public' AND table_name LIKE 'floor_plan%' ORDER BY 1;

-- 3. Does any published layout hold objects (coordinates live in layout JSON: objects[].x,y,width,height,shelfId)
SELECT id, revision, updated_at,
       published IS NOT NULL AS has_published,
       CASE WHEN published IS NULL THEN NULL ELSE jsonb_array_length((published::jsonb)->'objects') END AS published_objects,
       jsonb_array_length((draft::jsonb)->'objects') AS draft_objects
FROM floor_plan_state;
SELECT count(*) AS versions, max(created_at) AS latest FROM floor_plan_versions;

-- 4. Shelves are text labels with a grid, no x/y columns
SELECT column_name, data_type FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'floor_plan_shelves' ORDER BY ordinal_position;
SELECT count(*) AS shelves FROM floor_plan_shelves;
```
The default `floor_plan_state` row is seeded with `{"areas":[...],"objects":[]}` and `published` NULL [VERIFIED: 005_main_product_gapfill.sql:49-56, 94-96, quoted: `VALUES (1, '{"areas":[{"id":"main","name":"Main Library","width":1200,"height":800,"background":null}],"objects":[]}')`]. Expected result: `published_objects` NULL or 0, so no coordinates exist. If `published_objects > 0` or `versions > 0`, apply the D-03 stop rule: no mounted route serves it, but report to Ethan before planning anything beyond D-01, and use the finding in the D-08 note. The `::jsonb` cast can error on malformed text; that is harmless on a SELECT, just report it.

Do not read `storage_path` values into the repo or the vault beyond a yes/no. The bucket is public by design (the server builds public URLs) but there is no need to record paths.

(c) Emulator smoke test, see Validation Architecture.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Web `FloorMap` SVG with shelf boxes | Web `FloorPlanImagePage`: a plain image plus text shelf card | Production main today | The app already mirrors the live page; the map is unreachable on prod |
| Web `ViewLocationButton` | Switched off (`viewLocationButtonEnabled = false`) | Server main | The app's "View location" is ahead of the web; D-01 keeps it |
| `rememberTransformableState { zoom, pan, rotation -> }` | Newer docs show a 4-arg lambda with `centroid` and `animateBy` | Compose foundation newer than the 1.7 line [version mapping ASSUMED] | Do not copy the newest docs sample verbatim; stay with the existing 3-arg lambda |

**Deprecated/outdated:** nothing to migrate.

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | `Lucide.ZoomIn` / `Lucide.ZoomOut` property names (class files `Zoom_inKt` / `Zoom_outKt` exist) | Standard Stack | Compile error; fix by using `Lucide.Plus` / `Lucide.Minus` (their classes exist) |
| A2 | Coil 2.7 `AsyncImage` decodes at layout size, so zoom upscales a frame-sized bitmap | Pitfall 1 | If wrong, the `ImageRequest.size` change is unnecessary; the emulator check decides, so cost is one extra look |
| A3 | `graphicsLayer` pivot defaults to centre, so the clamp formula is exact | Pattern 1 | Pan limits slightly off; existing behaviour already relies on it |
| A4 | Compose foundation resolved by BOM 2024.09.00 is the 1.7 line (cache holds 1.7.0, 1.7.2, 1.9.4) | Alternatives, State of the Art | If newer, `animateBy` would be available, but snap still works |
| A5 | `internal` helpers in `main` are visible to unit tests | Code Examples | Make them public like `detailLine()` |
| A6 | Production `floor_plan_state.published` is NULL or has no objects | Read-only checks | If objects exist, the D-03 stop rule fires; this is what the SQL is for |
| A7 | The Pixel_5 AVD boots camera-less per CLAUDE.md flags and the app works there | Validation | Use `Sti_Api26` (also installed) for the API 26 spot check |

## Open Questions (RESOLVED)

1. **Are the production image and the SQL row consistent?**
   - What we know: server code builds `imageUrl` from the storage path with a public URL, or `null` if Supabase env is missing.
   - What's unclear: whether a current row exists today.
   - Recommendation: the SQL query 1 plus the emulator step answer it. If no row exists, MAP-01 is met by the "No floor plan yet" empty state matching the web ("Floor plan image not available yet."), and the zoom polish cannot be seen on production; use the PreviewActivity render for the visual check and say so.
   - RESOLVED: 17-02 Task 1 runs SQL query 1 (image_rows, current_rows) under the D-03 gate; 17-03 Task 3 confirms on production that the drawer floor plan loads the image, records a missing current row as a production-data reason, and 17-03 Task 1 PreviewActivity renders give the visual check either way.
2. **Zoom step: 1.5x or the web's 1.25x?** Recommendation 1.5x (4 taps to max). Ethan's discretion; the unit test uses the `ZOOM_STEP` constant, so changing it is free.
   - RESOLVED: 17-01 Task 1 sets `internal const val ZOOM_STEP = 1.5f`, a one-line reversible constant (Claude's discretion).
3. **Update the caption to mention the buttons?** Optional (Pitfall 7).
   - RESOLVED: 17-01 keeps the caption "Pinch to zoom. Double-tap to reset." unchanged.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| adb | Emulator smoke test | Yes | `platform-tools/adb.exe` present [VERIFIED: ls] | none needed |
| Android emulator + AVD | Smoke test, PreviewActivity renders | Yes | AVDs `Pixel_5`, `Sti_Api26` [VERIFIED: `emulator -list-avds`]; no device currently running | Boot per the visual-verification skill |
| Gradle wrapper / SDK 36 | Build and unit tests | Yes (project builds per CLAUDE.md) | Gradle 9.1.0, AGP 9.0.1 | none |
| Server repo (read-only) | Check (a) | Yes | `origin/main` at `34dac1a` [VERIFIED: git log] | none |
| Supabase MCP (`execute_sql`) | Check (b) | Present in session MCP list; project ref not confirmed | — | Ethan runs the SELECTs in the Supabase SQL editor and pastes results |
| Dedicated test account | Check (c) | Ethan's | — | Check (c) cannot run without Ethan; PreviewActivity gives the visual half |

**Missing with no fallback:** none. Check (c) needs Ethan present to sign in.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4.13.2, plain JVM unit tests (no Robolectric, no Compose UI unit tests) |
| Config file | none; `app/build.gradle.kts` |
| Quick run command | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.FloorPlanTest" --console=plain` |
| Full suite command | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` |

### Phase Requirements to Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| MAP-01 | Image DTO parses the server shape; `data: null` means nothing published | unit | `./gradlew :app:testDebugUnitTest --tests "*FloorPlanTest.imageParsesServerShape"` | Yes (`FloorPlanTest.kt`) |
| MAP-01 | Zoom steps clamp to 1..MAX_ZOOM; pan limit is 0 at 1x | unit | `--tests "*FloorPlanTest.zoom*" --tests "*FloorPlanTest.panLimit*"` | Wave 0: add to `FloorPlanTest.kt` |
| MAP-01 | Production serves the image the web uses | read-only check | SQL query 1 + server source (a) + emulator (c) | n/a, manual evidence recorded in the phase summary |
| MAP-02 | No shelf, blank shelf, or null location gives "Location not recorded" | unit | `--tests "*FloorPlanTest.missingShelfFallsBackToText"` | Wave 0: add |
| MAP-02 | `detailLine` text unchanged | unit | `--tests "*FloorPlanTest.detailLineNeedsAnAccession"` | Yes |
| MAP-02 | "View location" opens the titled floor plan, card shows shelf text, no empty/broken map | manual/emulator | see below | n/a |
| MAP-02 | Highlight half | not built (D-01); recorded as deferred and in the John note | n/a | n/a |

### Manual and emulator checks (camera-less `Pixel_5`; never type credentials; no production writes)
1. Boot: `emulator -avd Pixel_5 -no-snapshot-load -camera-back none -camera-front none`; use `MSYS_NO_PATHCONV=1` with adb in Git Bash.
2. Render without login: PreviewActivity with `-e composable com.example.stismartlib.ui.preview.ScreenPreviewsKt.FloorPlanLocationPreview`, then `FloorPlanLocationDarkPreview`, then `FloorPlanEmptyPreview`. Wait at least 6 seconds after `force-stop`. Check: three toolbar buttons visible and not clipped; dark image sits on a white backing; empty state unchanged. Previews pass `PreviewFloorPlanImage` (drawable `sti_logo`), so this verifies layout and backing, not production content.
3. Real app, Ethan signs in on the test account, then: drawer "Library floor plan" shows the image and the three buttons; tap Zoom in until it disables at 5x; Zoom out until it disables at 1x; Reset view; pan, then Zoom out and confirm no empty edge; pinch and double-tap still work.
4. "View location" from a book detail (catalog) and from a reservation: card shows `Shelf: <label>` or `Shelf: Location not recorded`, plus the full image. No reserve, borrow, or any write action.
5. Dark: `cmd uimode night yes`, repeat 3 (floor plan legible); light: `cmd uimode night no`, light theme unchanged. Font scale 1.3: toolbar not clipped. Restore: `font_scale 1.0`, `uimode night auto`, clear app data on each emulator used.
6. API 26 spot check on `Sti_Api26`: screen renders and buttons respond (minSdk constraint).
7. Record observations: image sharpness at 3x (Pitfall 1) decides whether the `ImageRequest.size` change ships.

### Sampling Rate
- **Per task commit:** the quick run command.
- **Per wave merge:** the full suite command.
- **Phase gate:** full suite green (both debug and release), emulator checks 2-5 done, before `/gsd-verify-work`.

### Wave 0 Gaps
- [ ] New tests in `app/src/test/java/com/example/stismartlib/FloorPlanTest.kt` for `zoomedScale`, `panLimit`, `shelfText` (file exists; tests added in the same change as the code, per project rule).
- No framework install needed.

## Security Domain

`security_enforcement` is enabled in `.planning/config.json` [VERIFIED: grep shows `"security_enforcement": true`].

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Unchanged; both calls reuse the existing bearer interceptor |
| V3 Session Management | no | Unchanged |
| V4 Access Control | no (server-side) | Server mounts the router with `requireJwtRoles('Librarian','Student','Faculty')`; the app calls read-only GETs only |
| V5 Input Validation | yes, minimal | `bookLocation()` parses `titleId` with `toLongOrNull()` and requires `> 0` before the request, as today |
| V6 Cryptography | no | none |
| V10 Communications | yes | HTTPS only for the Supabase public URL; cleartext is already blocked by `network_security_config.xml` |

### Known Threat Patterns

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Accidental production write during smoke test | Tampering | No POST `/image` (Librarian-only anyway); SELECT-only SQL; no borrow/reserve actions during checks |
| Credentials or student data captured in screenshots or notes | Information disclosure | Ethan signs in; do not record names, IDs, or storage paths in docs or the vault; crop or discard screenshots showing account data |
| Remote image URL from the server | Spoofing/Tampering | URL comes from the authenticated API response; Coil loads it over HTTPS. No change needed |
| Raw server error text in UI | Information disclosure | Keep `userFacingMessage` for the error banner (already used) |

## Sources

### Primary (HIGH confidence, read this session)
- `app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt` (all 267 lines), `data/FloorPlanData.kt`, `network/FloorPlanApi.kt`, `network/dto/FloorPlanDtos.kt`, `ui/preview/ScreenPreviews.kt:651-692`, `FloorPlanTest.kt`, `dashboard/DashboardScreen.kt:633-637, 669-673, 756-764`, `dashboard/DashboardRoute.kt`, `BookDetailScreen.kt:126-136`, `ReserveBookScreen.kt:574-585`, `components/PortalUi.kt:614-660`, `ui/theme/Theme.kt`, `ui/theme/Color.kt:88-106`
- Server `origin/main` @ `34dac1a` (read-only `git show`): `apps/api/src/modules/floor-plan/floor-plan.routes.ts`, `floor-plan-image.service.ts`, `apps/api/src/app.js:153`, `database/supabase/005_main_product_gapfill.sql:36-96`, `010_phase3_archive_floor_image.sql`, `apps/web/src/features/floor-plan/FloorPlanImagePage.tsx`, `ViewLocationButton.tsx`, `FloorMap.tsx` (toolbar line: "Zoom in" `zoom(.8)`, "Zoom out" `zoom(1.25)`, "Reset view"), `floor-plan-api.ts`
- `.claude/skills/sti-design-system/SKILL.md`, `.claude/skills/android-visual-verification/SKILL.md`
- Lucide jar class listing (Gradle transforms cache)

### Secondary (MEDIUM confidence)
- developer.android.com `TransformableState` reference (current docs; `animateZoomBy`, `zoomBy`, `stopTransformation` exist, newer lambda signature than the project's version line)

### Tertiary (LOW confidence)
- Coil default size-resolution behaviour (from memory, flagged A2)

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH, nothing new; all pieces already in the code
- Architecture: HIGH, one file edit plus a tiny extraction, patterns read from the source
- Pitfalls: MEDIUM, Coil sharpness and button width are decided by the emulator check
- Server facts: HIGH, read from `origin/main` this session; production database state is unverified until the SQL is run

**Research date:** 2026-12-10
**Valid until:** 2026-12-24 for server facts (John may merge route changes; re-run check (a) at execution time); code findings valid until the files change
