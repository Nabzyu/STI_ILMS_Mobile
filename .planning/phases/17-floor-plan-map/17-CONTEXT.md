# Phase 17: Floor Plan Map - Context

**Gathered:** 2026-12-10
**Status:** Ready for planning

<domain>
## Phase Boundary

Phase 17 closes MAP-01 and MAP-02 as parity with what production serves today. It is not a new interactive map.

Facts found before the discussion (server `JohnBazty/StiOrmocLibrary` `main` @ `34dac1a`, read-only):
- Production mounts only `GET /api/v1/floor-plan/image` and `GET /api/v1/floor-plan/location` (`apps/api/src/app.js:153`, `apps/api/src/modules/floor-plan/floor-plan.routes.ts`). `/location` returns `{ title, shelfLabel, accession, callNumber }`: a text shelf label and no coordinates.
- Students and faculty on the web get `FloorPlanImagePage`, which shows the image plus the text shelf card. `FloorMap.tsx`, the SVG of shelves with a highlight, and `FloorPlanPage.tsx` call `/floor-plan`, `/books`, `/editor`, `/versions`, `/shelves` and `/background`. None of these is mounted on main; they exist only on stale branches (`fix/critical-security-login-ux`, `cursor/enable-supabase-cursor-plugin`).
- The web's `ViewLocationButton.tsx` is switched off (`viewLocationButtonEnabled = false`).
- The app's `FloorPlanScreen.kt` already shows what the web shows: the same endpoints, header, location card and image.

Phase 17 delivers:
1. Read-only checks that confirm the facts above against production.
2. Polish of the existing image viewer: zoom buttons and a readable image in dark theme.
3. MAP-02 closed on its fallback path: "View location" opens the floor plan with the text shelf.
4. A drafted note for John that asks for read-only shelf coordinates.

The shelf highlight itself is deferred until the server publishes coordinates.

</domain>

<decisions>
## Implementation Decisions

### Scope
- **D-01:** Phase 17 is a parity close-out. The app builds no shelf highlight, because production has no coordinates to draw. MAP-01 counts as met by the existing image screen after the checks and polish. MAP-02 counts as met on its fallback path (criterion 4: the text location, no empty or broken map). The highlight half of MAP-02 is recorded as deferred and waits on the server.
- **D-02:** Shelf positions are not hard-coded in the app (option rejected). The app must not invent a server contract: a new image upload would break such boxes without any warning.

### Production checks (success criterion 1)
- **D-03:** The checks are read-only and have three parts:
  - (a) Server `main` source: the mounted floor-plan routes and the `/location` response shape.
  - (b) Read-only Supabase SQL: whether a current `floor_plan_images` row exists (`is_current = TRUE`), and whether any old layout or shelf-coordinate tables exist and hold published data.
  - (c) An emulator smoke test against production, with Ethan signed in on the dedicated test account. Claude never types credentials.

  No writes, no uploads, no migrations. If (b) finds published layout data that a mounted route could serve, stop and tell Ethan before planning anything beyond D-01.

### Location lookup
- **D-04:** The lookup stays by title only. `bookLocation(titleId)` keeps calling `/location?titleId=`. No `copyId` or `barcode` parameter is added, because the book detail screen already lists each copy's shelf.
- **D-05:** When there is no shelf, the screen keeps today's card: "Shelf: Location not recorded" above the full floor image, word for word as the web shows it. No extra hint line.

### Image viewer
- **D-06:** Add zoom in (+), zoom out (−) and Reset view buttons to `ZoomableFloorPlan`, as the web's `FloorMap` toolbar has. Pinch and double-tap reset stay. Buttons need accessible labels ("Zoom in", "Zoom out", "Reset view") and touch targets of at least 48dp. The zoom range stays 1x to `MAX_ZOOM` (5x), and panning stays clamped.
- **D-07:** In dark theme the image sits on a white or light surface inside the card. It is not recolored or inverted. Light theme is unchanged.

### Deferred highlight
- **D-08:** Draft `.planning/phases/17-floor-plan-map/FOR-JOHN-floor-plan-coordinates.md`, modeled on `07-mobile-session-refresh-token/FOR-JOHN-mobile-refresh.md`. It should describe the read-only data a highlight needs: for a title or copy, the shelf's position on the published image, as box coordinates relative to the image size, plus optional column and row. Ethan decides whether and when to send it. Claude does not send it or open a server PR.

### Claude's Discretion
- How the zoom buttons are laid out (overlay on the image or a toolbar row above it), as long as they follow the design system (`PortalButton` or icon buttons, Lucide icons, `MaterialTheme` tokens).
- The exact light backing colour in dark theme, chosen from existing theme tokens. No new raw hex.
- Whether a pure helper for button zoom steps (for example `zoomStep(scale, factor)` clamped to 1..MAX_ZOOM) gets a unit test. New non-trivial logic needs one.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Phase scope
- `.planning/ROADMAP.md` §"Phase 17: Floor Plan Map": goal and the four success criteria
- `.planning/REQUIREMENTS.md`: MAP-01, MAP-02
- `.planning/phases/14-borrowing-reservations-and-clearance-actions/14-CONTEXT.md`: "View location" is already wired to the floor plan route with `titleId`

### Server (read-only, `C:\Users\Ethan\Documents\github\StiOrmocLibrary`, `git show origin/main:<path>`)
- `apps/api/src/modules/floor-plan/floor-plan.routes.ts`: the only mounted floor-plan routes
- `apps/api/src/modules/floor-plan/floor-plan-image.service.ts`: `current()` and `location()` SQL and response shapes
- `apps/api/src/app.js:153`: mount and roles (Librarian, Student, Faculty)
- `apps/web/src/features/floor-plan/FloorPlanImagePage.tsx`: the web page the app mirrors
- `apps/web/src/features/floor-plan/FloorMap.tsx`: the SVG highlight design for the future (unused on main); its +/−/Reset toolbar is the model for D-06
- `apps/web/src/features/floor-plan/ViewLocationButton.tsx`: switched off on the web
- `apps/web/src/features/floor-plan/floor-plan-api.ts`: the old layout types (`MapObject` x/y/width/height/shelfId), a reference for the D-08 note

### Precedent
- `.planning/phases/07-mobile-session-refresh-token/FOR-JOHN-mobile-refresh.md`: format for the D-08 note

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt`: `FloorPlanScreen(titleId)`, `FloorPlanContent`, `BookLocationCard`, `FloorPlanImageArea`, `ZoomableFloorPlan` (pinch, double-tap, clamp). D-06 and D-07 change only `ZoomableFloorPlan` and its frame.
- `app/src/main/java/data/FloorPlanData.kt`: `floorPlanImage()`, `bookLocation()`, `detailLine()`. No change under D-04.
- `app/src/main/java/network/FloorPlanApi.kt` and `network/dto/FloorPlanDtos.kt`: no change.
- `app/src/main/java/ui/preview/ScreenPreviews.kt`: floor plan light and dark previews. Update them for the new buttons and backing.

### Established Patterns
- Compose state on the screen, repository extension functions with `withContext(Dispatchers.IO)`, `ApiClient.unwrapOrNull`. Errors go through `userFacingMessage`, and `CancellationException` is rethrown.
- Design system: `PortalButton`, `ElmsEmptyState`, `SectionCard`, `Shape2Xl`, Lucide icons, `MaterialTheme.colorScheme` only.

### Integration Points
- Routes: `DashboardRoute.FloorPlan` (drawer, overview card, notifications) and the titled route in `DashboardScreen.kt:756-763`, called by "View location" in `BookDetailScreen.kt:130` and `ReserveBookScreen.kt:579`.
- Visual check through the `android-visual-verification` skill in light and dark theme.

</code_context>

<specifics>
## Specific Ideas

- Follow the web's toolbar wording: "Zoom in", "Zoom out", "Reset view".
- Keep the card copy word for word as the web shows it: "Shelf: Location not recorded", "Accession A · Call number C".

</specifics>

<deferred>
## Deferred Ideas

- **Shelf highlight on the floor image (MAP-02 highlight half).** Blocked until the server publishes read-only shelf coordinates for students and faculty. Tracked by the D-08 note for John. When it lands, port the `FloorMap.tsx` focus and highlight behaviour.
- **Per-copy location (`copyId`/`barcode`).** Rejected for now (D-04). Revisit together with the highlight, since a copy's column and row only matter on a map.

</deferred>

---

*Phase: 17-floor-plan-map*
*Context gathered: 2026-12-10*
