---
phase: 17-floor-plan-map
plan: 02
subsystem: docs
tags: [floor-plan, read-only-checks, production-sql, server-contract]
status: complete

requires:
  - phase: 17-floor-plan-map
    provides: plan 17-01 zoom toolbar (independent; this plan touches no app code)
provides:
  - "17-CHECKS.md sections (a) and (b): server source facts at 34dac1a and SELECT-only production counts, with the D-03 stop rule line"
  - "FOR-JOHN-floor-plan-coordinates.md: untracked, unsent note asking John for a read-only route that serves shelf coordinates"
affects: [17-03, floor plan highlight (MAP-02 highlight half)]

actuals:
  tokens: 4500
  tasks: 2
  commits: 2
plan_head_before: 75e666b3ecafa64f13f3015b0ed9a0591accd36b
plan_head_after: ecf957f

tech-stack:
  added: []
  patterns: ["Read-only production checks recorded as counts and yes/no only"]

key-files:
  created:
    - .planning/phases/17-floor-plan-map/17-CHECKS.md
    - .planning/phases/17-floor-plan-map/FOR-JOHN-floor-plan-coordinates.md
  modified: []

key-decisions:
  - "D-03 fired (26 published layout objects, 4 versions, no mounted route serves them); Ethan was told and chose to continue with a revised note"
  - "The John note asks for a read-only Student and Faculty route (shelfBox on /location, or a new GET under the same mount), not for the data to be created"

requirements-completed: [MAP-01, MAP-02]

duration: 2 sessions (executor halted at the missing SQL tool, resumed after the orchestrator ran the SQL)
completed: 2026-12-10
---

# Phase 17 Plan 02: Read-only checks and the John note Summary

Production already holds a published floor layout (26 objects, revision 9, 4 versions), but no mounted route serves it to students, so the shelf highlight stays deferred and the note to John asks for a read-only route.

## What was done

- **Task 1 (checks).** Section (a): server `origin/main` is `34dac1a`; the mount is `/api/v1/floor-plan` for Librarian, Student and Faculty; the router registers `GET /image`, `GET /location` and a Librarian-only `POST /image`; `/location` returns `title`, `shelfLabel`, `accession`, `callNumber` and no coordinates; web `viewLocationButtonEnabled` is `false`. Section (b) (run by the orchestrator, SELECT-only): 4 image rows with 1 current; 5 `floor_plan_*` tables; `floor_plan_state` 1 row at revision 9 with 26 published and 26 draft objects; 4 versions; 8 shelves with label, column_count and row_count and no coordinate column; no table has coordinate-like columns. Section (b) ends with `D-03 stop rule: fired`. Commits `5e0db44` (section a and the SQL list) and `ecf957f` (results and the stop-rule line).
- **Task 2 (note).** `FOR-JOHN-floor-plan-coordinates.md` follows the phase 07 note's structure. Revised framing: the layout exists in production but is unserved, so the ask is a read-only Student and Faculty route returning either a `shelfBox` on `/location` (option A) or the published layout under the same mount (option B), in coordinates relative to the image, tied to the image id, with optional column and row. It also says the app will not hard-code shelf boxes (D-02) and keeps the lookup by title (D-04). The note is untracked and unsent (D-08).

## Deviations from Plan

### Auto-fixed Issues

None.

### Process deviations

**1. [Gate override] D-03 fired; Ethan told and chose to continue with a revised note**
- **Found during:** Task 1
- **Issue:** The stop rule fired (published_objects 26, versions 4). Task 2's precondition required "not fired".
- **Resolution:** Ethan was told, and on 2026-12-10 explicitly chose to continue. Task 2 was run with the framing changed from "no data exists" to "data exists but no route serves it". The stop-rule line in 17-CHECKS.md was left unedited.
- **Files:** `FOR-JOHN-floor-plan-coordinates.md`

**2. [Rule 3 - Blocking] The executor had no SQL tool**
- **Found during:** Task 1 (b)
- **Issue:** The Supabase MCP was not in the executor's toolset. No other route to production was tried.
- **Resolution:** The executor committed section (a) and the SELECT list, and halted. The orchestrator ran the SQL and committed the results in `ecf957f`.

## Verification

- Task 1 gate: all three headings present, exactly one `D-03 stop rule:` line, no storage URL or Supabase host in the file. Passed.
- Task 2 gate: `Hi John.`, the three required headings and "relative to the image" present, no storage URL or host, `git ls-files` empty for the note. Passed.
- Every SQL statement was a SELECT; no migration or write tool was called. The server repo was only fetched and read with `git show`. No GitHub call was made.
- The `commits:` frontmatter counts this plan's two commits. A raw `git rev-list --count` from the ledger base also shows `6798a32`, a phase 15 commit made by another session in the same window, which is not part of this plan.

## Known Stubs

None. No app code changed.

## Threat Flags

None. Threat register T-17-04 to T-17-06 mitigations held: SELECT-only, counts and schema only, note untracked and unsent.

## Next

Ethan decides whether and when to send the note to John. Plan 17-03 fills section (c) of 17-CHECKS.md.

## Self-Check: PASSED

- 17-CHECKS.md and FOR-JOHN-floor-plan-coordinates.md exist; commits `5e0db44` and `ecf957f` are ancestors of HEAD.
