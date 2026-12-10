# Phase 17: Production checks (read-only)

Date: 2026-12-10. Status: (a) done, (b) pending (no SQL tool was available to the executor), (c) filled by plan 17-03.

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

Not run. The Supabase tools are not connected to the executor agent, and no other route to production was used. Ethan runs the statements below in the Supabase SQL editor (one at a time, the editor shows only the last result) and pastes the results; the plan continues from there. Every statement is a SELECT over counts or schema metadata, so no path, file name, uploader id or URL is returned.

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

Results: pending.

D-03 stop rule fires if: published_objects above 0, versions above 0, any query 6 table has rows, or (a) shows a route that returns coordinates. From (a) alone, no mounted route returns coordinates, so that condition is clear. The other three conditions need the results above. The stop-rule line is added once they are recorded.

## (c) Emulator smoke test

Plan 17-03 Task 3 fills this in.
