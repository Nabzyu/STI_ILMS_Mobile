---
phase: 17-floor-plan-map
plan: 03
subsystem: ui
tags: [floor-plan, emulator-verification, dark-theme, compose, production-smoke]
status: complete

requires:
  - phase: 17-floor-plan-map
    provides: plan 17-01 zoom toolbar and dark backing; plan 17-02 read-only checks
provides:
  - "Rendered proof of the zoom toolbar (labels, 48dp targets, enabled states) in light, dark, 1.3x font and API 26"
  - "Production smoke test (c) in 17-CHECKS.md and the signed-off 17-VALIDATION.md"
  - "Dark-theme fix: zoom icons tinted with onSurface"
affects: [phase 17 verification, floor plan highlight (deferred by D-01)]

actuals:
  tokens: 400
  tasks: 3
  commits: 2
plan_head_before: c196378f64c8aa101948be402f37fc84c7491d1a
plan_head_after: 5b84b631c070ebe570563aa51735b48d915cd082

tech-stack:
  added: []
  patterns: ["Parent-aware uiautomator check: Compose puts content-desc on a non-clickable child, so enabled state is read from the nearest clickable ancestor"]

key-files:
  created: []
  modified:
    - app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt
    - .planning/phases/17-floor-plan-map/17-CHECKS.md
    - .planning/phases/17-floor-plan-map/17-VALIDATION.md

key-decisions:
  - "Zoom IconButtons get explicit content colors (onSurface, 38% alpha when disabled) because the screen has no Surface and the default icon color is black"
  - "Pinch, two-finger pan and double-tap are recorded as not exercised: adb input cannot send two pointers and two adb taps are too slow for a double-tap"

requirements-completed: [MAP-01, MAP-02]

duration: 2 sessions (Task 1 and checkpoint, then Tasks 3 after Ethan signed in)
completed: 2026-12-10
---

# Phase 17 Plan 03: Floor plan renders and production smoke test Summary

The zoom toolbar was proven on real renders and against production, one real bug (invisible zoom icons in dark theme) was found and fixed, and phase 17 validation is signed off.

## What was done

- **Task 1 (renders, commit 204fa72).** API 26 (Sti_Api26): the toolbar renders and one Zoom in tap enlarges the image. Pixel_5 (density 440): light, dark, empty, 1.3x font in both themes, zoomed and max renders, all opened with the Read tool.
  - Bounds of the clickable parents: Zoom in and Zoom out 132x132 px = 48.0 dp; Reset view 337x144 px = 122.5 x 52.4 dp (400x167 px at 1.3x). All at least 48 dp.
  - Enabled states: at 1x Zoom in enabled, Zoom out and Reset view disabled; after two Zoom in taps all enabled; after Reset view Zoom out and Reset view disabled again (back at 1x); Zoom in disables after exactly 4 taps (5x).
  - Layout: three controls on one row, right-aligned, above the image and unclipped in light, dark and 1.3x font. Card reads "Shelf: Circulation · Shelf A-3"; empty preview still shows "No floor plan yet".
  - D-07 named check (location-dark.png against location-light.png): dark shows the image on a white backing in the rounded frame; light shows no white block, just the transparent frame with its outline.
- **Task 2 (checkpoint).** Ethan signed in on the dedicated test account; no credentials were typed by Claude.
- **Task 3 (production, commit 5b84b63).** Drawer "Library floor plan" loads the real plan. Three Zoom in taps left the plan text legible. A single-finger drag moved the image; two Zoom out taps left no empty edge. Dark theme shows the plan on a white backing with the zoom icons visible. "View location" from a book detail showed "Shelf: <label>" with the accession line above the full image. The test account has no active reservation (request history only), so the reservation entry point was not exercised. Teardown: signed out through the drawer logout (sign-in screen confirmed), font_scale 1.0, uimode night auto, `pm clear` Success, shared_prefs gone, emulators stopped. 17-VALIDATION.md has every map row green, `nyquist_compliant: true`, `wave_0_complete: true`. `graphify update .` ran.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Zoom icons invisible in dark theme**
- **Found during:** Task 1 step 5 (first location-dark.png and location-dark-font130.png)
- **Issue:** `IconButton` icons used the default content color, black, on the dark surface, so + and − were barely visible.
- **Fix:** `IconButtonDefaults.iconButtonColors(contentColor = onSurface, disabledContentColor = onSurface at 0.38 alpha)` on both buttons.
- **Files modified:** `app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt`
- **Verification:** `:app:testDebugUnitTest` and `:app:testReleaseUnitTest` green (625 tests each, 0 failures), reinstalled, light, dark and 1.3x renders re-read, production dark render confirmed.
- **Commit:** 204fa72

**2. [Rule 3 - Plan gate defect] The Task 1 literal grep gate cannot pass**
- **Issue:** the gate greps `content-desc="Zoom out"[^>]*enabled="false"`. Compose emits the content-desc on a non-clickable child Icon node that always reports `enabled="true"`; the disabled flag sits on the clickable IconButton or PortalButton parent.
- **Resolution:** replaced by a parent-aware check (nearest clickable ancestor of each content-desc node, reading enabled and bounds in px and dp), run on toolbar-1x, toolbar-zoomed, toolbar-reset and toolbar-max. It confirmed everything the gate was meant to prove. The three content descriptions exist in every dump. The Task 3 gate on 17-CHECKS.md and 17-VALIDATION.md passes as written.

### Verification gaps

- Pinch zoom, two-finger pan and double-tap were not exercised (the `backstop` truth). `adb input` cannot send two pointers, and two separate `input tap` calls are slower than the double-tap window (an attempt left the image zoomed, which proves nothing). Recorded as not exercised in 17-CHECKS.md; Ethan's hand check (Ctrl+drag in the emulator) remains open.
- "View location" from a reservation: not exercised, the test account has no active reservation (not a fail, per the plan).

## Auth gates

Task 2 was the planned human-action checkpoint: Ethan signed in. Documented as normal flow.

## Known Stubs

None. Preview functions use the `sti_logo` drawable by design (they prove layout, not production content).

## Threat Flags

None. No new endpoint or surface; the only non-GET call was the app's own sign-out at teardown. Screenshots and dumps stay in git-ignored `build/uishots/phase17/`; 17-CHECKS.md holds pass/fail notes with no names, ids, titles or URLs.

## Open item for Ethan

MAP-01 edge assumption flagged in the plan: a current image row whose file fails to download shows an empty bordered frame with the toolbar (no error painter). Unchanged in this phase; confirm that is acceptable or ask for a small follow-up.

## Self-Check: PASSED

- FOUND: app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt (modified, committed 204fa72)
- FOUND: .planning/phases/17-floor-plan-map/17-CHECKS.md and 17-VALIDATION.md (committed 5b84b63)
- Both commits are ancestors of HEAD.
