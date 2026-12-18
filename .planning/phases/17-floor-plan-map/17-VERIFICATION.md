---
phase: 17-floor-plan-map
verified: 2026-12-10T12:45:00+08:00
status: human_needed
score: 8/10 must-haves verified
covered_files:
  - ".planning/phases/17-floor-plan-map/17-01-PLAN.md"
  - ".planning/phases/17-floor-plan-map/17-01-SUMMARY.md"
  - ".planning/phases/17-floor-plan-map/17-02-PLAN.md"
  - ".planning/phases/17-floor-plan-map/17-02-SUMMARY.md"
  - ".planning/phases/17-floor-plan-map/17-03-PLAN.md"
  - ".planning/phases/17-floor-plan-map/17-03-SUMMARY.md"
  - "app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt"
  - "app/src/main/java/data/FloorPlanData.kt"
  - "app/src/main/java/network/FloorPlanApi.kt"
  - "app/src/main/java/network/dto/FloorPlanDtos.kt"
  - "app/src/test/java/com/example/stismartlib/FloorPlanTest.kt"
covered_digest: "v4:sha256:61c9786762a624effc72121679fa0b6631b979228980f904657f2dc725ddaa45"
behavior_unverified: 2
overrides_applied: 1
overrides:
  - must_have: "\"View location\" on a book opens the floor plan with that book's shelf highlighted, as the web's ViewLocationButton does"
    reason: "D-01: production serves no shelf coordinates to students or faculty (17-CHECKS.md D-03 stop rule fired); the text shelf card fallback ships and the highlight is deferred until the server publishes read-only coordinates; ask drafted in FOR-JOHN-floor-plan-coordinates.md"
    accepted_by: "Ethan"
    accepted_at: "2026-12-10T12:30:00+08:00"
re_verification:
  previous_status: gaps_found
  previous_score: 7/9
  gaps_closed:
    - "ROADMAP criterion 3 / MAP-02 highlight clause: accepted as override D-01, planning record reworded in c6825dd"
    - "WR-01 zoom buttons drifted off the panned-to point (701b534)"
    - "WR-02 failed lookup read 'Location not recorded' (00ea83a)"
  gaps_remaining: []
  regressions: []
behavior_unverified_items:
  - truth: "Pinch zoom, two-finger pan and double-tap reset still work on real touch input after the toolbar was added (plan 17-01/17-03 backstop truth)"
    test: "On the emulator (Ctrl+drag for two pointers) or a device: open the drawer floor plan, pinch in and out, pan with two fingers, pan with one finger when zoomed, double-tap"
    expected: "Zoom stays within 1x..5x, the image always covers its frame with no empty edge, double-tap returns to 1x with no offset, toolbar buttons enable/disable to match"
    why_human: "adb input cannot send two pointers and two adb taps are too slow for a double-tap; transformable and detectTapGestures are present and wired but never exercised"
  - truth: "The plan area stays at least 240 dp tall and the page scrolls when header, location card and plan do not both fit (landscape, large font) (WR-03, b8e32e9)"
    test: "Open View location from a book detail in landscape, then in portrait at the largest font scale, light and dark"
    expected: "The framed floor plan is never squeezed below about 240 dp, the toolbar stays in its own row above the frame, and the whole page scrolls vertically when the content is taller than the screen; portrait at default font looks as before"
    why_human: "Custom Layout (FillThenScroll) measuring behaviour has no unit test and was never rendered in landscape or at large font. A separate agent is running this render check now; this verifier treats it as not done"
coincidental_reliance_items: []
---

# Phase 17: Floor Plan Map Verification Report

**Phase Goal:** The floor plan shows the library floor image the web shows, and "View location" on a book highlights its shelf on that image
**Verified:** 2026-12-10T12:45:00+08:00
**Status:** human_needed
**Re-verification:** Yes, after gap handling (override accepted, WR-01 to WR-03 fixed)

## Verdict in plain words

The image half of the goal is achieved. The highlight half is not built, and Ethan accepted that on 2026-12-10 ("Yes, both") as locked decision D-01: production serves no shelf coordinates, so "View location" shows the text shelf card above the full image and the highlight waits for a read-only server route. That acceptance is recorded as an override below, and the planning record now says so (c6825dd). The three review warnings are fixed in code. Nothing fails. Two truths are present and wired but never exercised at runtime (touch gestures; the WR-03 landscape/large-font layout), so the phase is `human_needed`, not `passed`.

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | ROADMAP SC1: read-only checks confirm what production serves before any map is built | VERIFIED (with a negative finding) | Unchanged from the initial report. 17-CHECKS.md records the mounted routes (only `GET /image` and `GET /location`), SELECT-only SQL (26 published objects, no coordinate columns on shelves) and the `D-03 stop rule: fired` line. `FloorPlanApi.kt` still has only `image()` and `location(titleId)` |
| 2 | ROADMAP SC2: floor plan screen shows the same image as the web, readable on a phone in light and dark | VERIFIED | `FloorPlanScreen.kt` loads `floorPlanImage()` and renders it in `ZoomableFloorPlan` (Coil, `MAX_DECODE_PX` 2048, `ContentScale.Fit`); dark theme uses a `LightSurface` backing at line 330. Production light/dark pass per 17-CHECKS.md (c); earlier dark screenshot read. Not re-rendered this round |
| 3 | ROADMAP SC3: "View location" on a book opens the floor plan with that book's shelf highlighted, as the web's ViewLocationButton does | PASSED (override) | Override: D-01, production serves no shelf coordinates (17-CHECKS.md D-03 stop rule fired); highlight deferred until the server publishes them. Accepted by Ethan on 2026-12-10T12:30:00+08:00. Still true in code: "View location" navigates to `book_location/{titleId}` (`DashboardScreen.kt:781-784`) and shows the text shelf card; no highlight or coordinate field exists in `FloorPlanScreen.kt` or `FloorPlanDtos.kt`. ROADMAP criterion 3 and MAP-02 were reworded in c6825dd to "fallback met, highlight deferred (D-01)" |
| 4 | ROADMAP SC4: a book with no coordinates falls back to the text location, no empty or broken map | VERIFIED | `shelfText(loading, failed)` in `FloorPlanData.kt:22-24`: loading shows "Loading…"; a non-blank label is shown verbatim; with no label it shows "Unavailable" if the lookup failed, else "Location not recorded". `ApiClient.unwrapOrNull` throws on any failed response (`ApiClient.kt:176-180`), so a failed lookup sets `error` and reaches the card as `failed = true` (`FloorPlanScreen.kt:238`). WR-02 is therefore real, not cosmetic. Tests `missingShelfFallsBackToText`, `shelfLabelIsShownVerbatim`, `failedLookupSaysUnavailableNotUnrecorded` pass. The full image is always rendered below the card |
| 5 | Zoom in, Zoom out and Reset view toolbar with accessible labels and 48 dp targets | VERIFIED | `FloorPlanScreen.kt:359-381`: IconButtons with contentDescriptions "Zoom in" and "Zoom out" (`sizeIn` 48 dp), and the "Reset view" `PortalButton`. 48 dp measurement taken from the 17-03 record. The toolbar is still its own `Row` above the frame |
| 6 | Buttons and gestures share one clamped scale/offset (1x..5x, ZOOM_STEP 1.5); enabled states from `canZoomIn`/`canZoomOut`; button zoom keeps the panned point (WR-01) | VERIFIED | `zoomBy` (lines 340-344) computes the next scale, then `zoomedOffset(offset, scale, next, size)` = `clampedOffset(offset * (to / from), size, to)`. Scaling the offset by `to/from` keeps the frame-centre image point fixed under a centre-origin `graphicsLayer`, then re-clamps. The pinch path (lines 349-352) uses the same `zoomedScale`/`clampedOffset`. Tests `buttonZoomKeepsThePannedPoint` (in and out), the edge-clamp test and the back-to-1x-centres test pass, plus the earlier enabled-state tests. WR-01 is closed |
| 7 | Dark theme backs the image with an existing light token; light theme unchanged; image not recolored; no raw hex | VERIFIED | Line 330 `if (isAppDarkTheme()) LightSurface else Color.Transparent`; applied by `.background(backing)`. No raw hex in the changed files |
| 8 | Lookup stays by title; no hard-coded shelf positions (D-02, D-04); never draw a highlight from coordinates the server does not publish | VERIFIED | `FloorPlanApi.kt` and `FloorPlanDtos.kt` have no commits after the earlier baseline and are in the covered set; `bookLocation(titleId)` is unchanged; no coordinates in app code |
| 9 | Pinch zoom, two-finger pan and double-tap still work after the toolbar was added (backstop) | PRESENT_BEHAVIOR_UNVERIFIED | `transformable(transform)` and `detectTapGestures(onDoubleTap = { reset() })` are present and wired (lines 392-395). The pure scale/offset maths is unit tested, but no test or device run sends two pointers or a double-tap. Human check |
| 10 | The plan area stays at least 240 dp tall and the page scrolls when everything does not fit (WR-03) | PRESENT_BEHAVIOR_UNVERIFIED | `FloorPlanContent` wraps a `verticalScroll` `FillThenScroll` `Layout` in `BoxWithConstraints` (lines 161-211): top part measured loose, plan gets `max(MIN_PLAN_AREA_HEIGHT, viewportHeight - topHeight)`. The NavHost content is not inside another scroll (the drawer scroll at `DashboardScreen.kt:245` is a separate column), so the nested-scroll crash does not apply and portrait height is bounded. The code is sound on reading, but a custom measure policy is a runtime layout invariant that no test exercises and nothing was rendered in landscape or at large font. A separate agent's render check is pending and is treated as not done |

**Score:** 8/10 truths verified (7 VERIFIED + 1 PASSED by override); 2 present, behavior-unverified.

### Deferred Items

None. The highlight is not deferred to a later roadmap phase. It is carried as an accepted override with the server request (`FOR-JOHN-floor-plan-coordinates.md`, untracked, unsent) as its unblocker.

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `app/src/main/java/dashboard/floorplan/FloorPlanScreen.kt` | Toolbar, shared zoom helpers, `zoomedOffset`, dark backing, decode cap, scroll-safe layout | VERIFIED | `internal fun zoomedOffset` line 105, `FillThenScroll` line 190; all used |
| `app/src/main/java/data/FloorPlanData.kt` | `shelfText(loading, failed)` | VERIFIED | Line 22; used at `FloorPlanScreen.kt:268` |
| `app/src/test/java/com/example/stismartlib/FloorPlanTest.kt` | Tests for zoom, offset, fallback, failed lookup | VERIFIED | 22 tests, 0 failures when run by this verifier |
| `17-CHECKS.md`, `17-VALIDATION.md`, `FOR-JOHN-floor-plan-coordinates.md` | Production checks, sign-off, unsent server ask | VERIFIED | Present as in the initial report |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| `BookLocationCard` | `shelfText` | `location.shelfText(loading, failed)` | WIRED | line 268; `failed = error != null` at line 238 |
| `zoomBy` | `zoomedOffset` / `zoomedScale` | direct | WIRED | lines 340-344 |
| Pinch transform | `zoomedScale` / `clampedOffset` | `rememberTransformableState` | WIRED | lines 349-352 |
| Button `enabled` | `canZoomIn` / `canZoomOut` | direct | WIRED | lines 361, 369, 379 |
| `FloorPlanContent` | `FillThenScroll` | `top` and `plan` slots | WIRED | lines 168-181 |
| "View location" (book detail, reservation) | `FloorPlanScreen(titleId)` | `DashboardRoute.BookLocation` | WIRED | `DashboardScreen.kt:781-784` |
| `FloorPlanScreen(titleId)` | shelf highlight | none | NOT_WIRED, accepted | Override D-01 |

### Data-Flow Trace (Level 4)

| Artifact | Data Variable | Source | Produces Real Data | Status |
|----------|---------------|--------|--------------------|--------|
| `ZoomableFloorPlan` | `imageUrl` | `floorPlanImage()` -> `GET /floor-plan/image` | Yes (production smoke, 17-CHECKS.md) | FLOWING |
| `BookLocationCard` | `location` | `bookLocation()` -> `GET /floor-plan/location?titleId=` | Yes (production smoke, book-detail path) | FLOWING |

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Floor plan helpers, offset, fallback and failed-lookup text | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.FloorPlanTest"` | tests=22, skipped=0, failures=0, errors=0 | PASS |
| Full suites (debug and release, 630 each) | not re-run by this verifier | 630 each, 0 failures per 17-REVIEW-FIX.md | SKIP (taken from the fixer's record) |
| Landscape / large-font render of WR-03 | none run | pending in a separate agent | NOT DONE |

### Probe Execution

No probes declared. Step 7c: SKIPPED.

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|-------------|--------|----------|
| MAP-01 | 17-01, 17-02, 17-03 | The floor plan screen shows the library floor image the web shows | SATISFIED | Truths 1, 2, 5-7 |
| MAP-02 | 17-01, 17-02, 17-03 | "View location" opens the floor plan with the shelf highlighted; with no coordinates it falls back to the text location | SATISFIED for the fallback clause; highlight clause accepted as deferred (override, D-01) | Truths 3 and 4. REQUIREMENTS.md now reads "Fallback met; highlight deferred (D-01, accepted 2026-12-10)" (c6825dd), so the tick no longer overstates the build |

No orphaned requirements: REQUIREMENTS.md maps only MAP-01 and MAP-02 to Phase 17.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| FloorPlanScreen.kt / FloorPlanData.kt / FloorPlanTest.kt | n/a | TBD/FIXME/XXX debt markers | none found | clean |
| FloorPlanScreen.kt | 359-373 | `sizeIn(48 dp)` redundant with M3 `IconButton` (IN-01) | Info | harmless |
| FloorPlanScreen.kt | 298-309 | Hint text still reads "Pinch to zoom. Double-tap to reset." and omits the buttons; zoomed image paints over the frame border; disabled Reset view not dimmed (17-UI-REVIEW.md) | Warning | Polish, open by design (out of scope for the fixer); not goal-blocking |

WR-01, WR-02 and WR-03 are no longer open as code findings. IN-01 to IN-04 and the UI review polish items remain open in their source documents.

### Human Verification Required

#### 1. Pinch, two-finger pan, double-tap

**Test:** Open the drawer floor plan on the emulator (Ctrl+drag for the second pointer) or a device. Pinch in and out, pan with two fingers, pan with one finger while zoomed, double-tap.
**Expected:** Zoom stays within 1x..5x, no empty edge ever shows, double-tap returns to 1x with no offset, and the toolbar buttons' enabled states follow.
**Why human:** adb cannot send two pointers or a fast double-tap; the code is wired but never exercised.

#### 2. Landscape and large-font layout (WR-03)

**Test:** Open View location from a book detail in landscape, then in portrait at the largest font scale, in light and dark.
**Expected:** The framed plan stays about 240 dp or taller, the toolbar remains a separate row above the frame, and the page scrolls when the content is taller than the screen. Portrait at default font looks as before.
**Why human:** the custom `Layout` has no test and was never rendered in these conditions. The separate render check is still running; record its result here or in 17-UAT before closing.

#### 3. Reservation "View location" path (optional)

**Test:** With an account that has a reservation, tap "View location" from the reservation.
**Expected:** Titled floor plan with `Shelf: <label>` or `Shelf: Location not recorded` above the full image.
**Why human:** needs production data the test account lacks (route shared with book detail, so risk is low).

### Gaps Summary

No gaps. The one earlier gap, the shelf highlight, is closed by an accepted override (D-01, Ethan, 2026-12-10) and the planning record matches. WR-01 and WR-02 are closed with unit tests that pass. WR-03 is fixed in code but is a layout behaviour that only a render can prove, as is the gesture truth. The phase can close once Ethan, or the pending render check, confirms those two items. The shelf highlight itself remains blocked on the server publishing read-only coordinates (unsent ask in `FOR-JOHN-floor-plan-coordinates.md`); no further app work is possible until then.

---

_Verified: 2026-12-10T12:45:00+08:00_
_Verifier: Claude (gsd-verifier)_
