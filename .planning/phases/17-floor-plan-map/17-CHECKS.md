# Phase 17: Production checks (read-only)

Date: 2026-12-10. Status: (a) done, (b) done (stop rule fired, waiting on Ethan), (c) done (plan 17-03).

## (a) Server source (origin/main)

- Server repo commit read: `34dac1a` (origin/main after `git fetch`, same as at research time, so no re-check was needed).
- Mount: `app.use('/api/v1/floor-plan', requireJwtRoles('Librarian', 'Student', 'Faculty'), floorPlanRouter)` at `apps/api/src/app.js` line 153. Students and faculty can reach the mount.
- Routes the router registers (`floor-plan.routes.ts`), and only these:
  - `GET /image`, roles from the mount (Librarian, Student, Faculty)
  - `GET /location`, roles from the mount (Librarian, Student, Faculty)
  - `POST /image`, Librarian only (upload; the app never calls it)
- `GET /location?titleId=` returns `{ title, shelfLabel, accession, callNumber }` or `null`. None of the four keys is a coordinate. A bad `titleId` gives HTTP 422 `BOOK_LOCATION_INVALID`.
- No mounted route returns coordinates. There is no `/floor-plan`, `/books`, `/editor`, `/versions`, `/shelves` or `/background` route in the router.
- Web `ViewLocationButton.tsx`: `viewLocationButtonEnabled = false`, so the web itself hides the "View location" button (D-03a flag).

## (b) Production database (SELECT-only)

Run 2026-12-10 by the orchestrator through the Supabase MCP `execute_sql` tool, SELECT-only (statements combined into two SELECTs; no write, no migration). Every statement is a SELECT over counts or schema metadata, so no path, file name, uploader id or URL is returned.

```sql
-- 1. image rows and current rows
SELECT count(*) AS image_rows, count(*) FILTER (WHERE is_current) AS current_rows FROM floor_plan_images;

-- 2. which floor_plan tables exist
SELECT table_name FROM information_schema.tables
WHERE table_schema = 'public' AND table_name LIKE 'floor_plan%' ORDER BY 1;

-- 3. only if floor_plan_state exists
SELECT revision, updated_at,
       published IS NOT NULL AS has_published,
       CASE WHEN published IS NULL THEN NULL ELSE jsonb_array_length((published::jsonb)->'objects') END AS published_objects,
       jsonb_array_length((draft::jsonb)->'objects') AS draft_objects
FROM floor_plan_state;

-- 4. only if floor_plan_versions exists
SELECT count(*) AS versions FROM floor_plan_versions;

-- 5. only if floor_plan_shelves exists
SELECT column_name, data_type FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'floor_plan_shelves' ORDER BY ordinal_position;
SELECT count(*) AS shelves FROM floor_plan_shelves;

-- 6. any floor, shelf, layout or map table with coordinate-like columns
SELECT table_name, column_name FROM information_schema.columns
WHERE table_schema = 'public'
  AND column_name IN ('x', 'y', 'width', 'height', 'pos_x', 'pos_y', 'bbox', 'coordinates')
  AND (table_name ILIKE '%floor%' OR table_name ILIKE '%shelf%' OR table_name ILIKE '%layout%' OR table_name ILIKE '%map%')
ORDER BY 1, 2;
-- then, for each table_name returned: SELECT count(*) FROM <that table>;
```

Results:

- 1. image_rows 4, current_rows 1 (a current floor plan image exists).
- 2. Tables present: floor_plan_events, floor_plan_images, floor_plan_shelves, floor_plan_state, floor_plan_versions.
- 3. floor_plan_state: 1 row, revision 9, last updated 2026-09-23, has_published yes, published_objects 26, draft_objects 26.
- 4. floor_plan_versions: 4 rows.
- 5. floor_plan_shelves: 8 rows; columns id, label, column_count, row_count, created_at, updated_at (no coordinate column).
- 6. No floor, shelf, layout or map table has a coordinate-like column (x, y, width, height, pos_x, pos_y, bbox, coordinates).

D-03 stop rule fires if: published_objects above 0, versions above 0, any query 6 table has rows, or (a) shows a route that returns coordinates. Note: the published layout lives in floor_plan_state JSON, and (a) shows no mounted route that serves it today.

D-03 stop rule: fired (published_objects 26 and floor_plan_versions 4; the layout data exists in production but no mounted route serves it to the app)

## (c) Emulator smoke test

Date: 2026-12-10. Pixel_5 signed in by Ethan on the dedicated test account; navigation and reads only, no write action ran. Screenshots stay in the git-ignored `build/uishots/phase17/`.

- Floor plan from drawer: pass (drawer "Library floor plan" loads the current floor image with the upload line; no empty or unavailable state)
- Zoom buttons and limits: pass (3 Zoom in taps enlarged the image; Zoom out and Reset view enabled when zoomed and disabled at 1x; button path through Reset view back to 1x confirmed by dump; 4 taps reach the 5x limit on the preview)
- Pan re-clamped after zoom out: pass (single-finger drag at 3.4x moved the image; two Zoom out taps left the image covering the frame with no empty edge)
- Readable when zoomed: pass (plan text legible after 3 Zoom in taps)
- Dark theme backing: pass (dark theme shows the image on a white backing, controls visible; light theme unchanged)
- View location from book detail: pass (titled floor plan with "Shelf: <label>" above the full image, no broken map)
- View location from reservation: not exercised (no reservation on the test account)
- Pinch, two-finger pan and double-tap: not exercised (adb input cannot send two pointers; two back-to-back adb taps are too slow to count as a double-tap). Left for Ethan's hand check in the emulator.
- Teardown: done (signed out through the drawer logout, font_scale 1.0, uimode night auto, app data cleared with Success, emulators stopped)
