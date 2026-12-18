---
phase: 13-screen-content-and-live-status-parity
plan: 01
subsystem: ui-theme-and-shared-components
tags: [android, compose, theme, design-tokens, status-chips, dark-mode, web-parity]

requires:
  - phase: 14-borrowing-reservations-and-clearance-actions
    provides: ElmsBannerTone.Warning, linkInk(), Phase 14 screens that call StatusBadge and ElmsBanner
provides:
  - data/StatusTone.kt (StatusTone, resolveStatusTone, statusBadgeLabel), a port of the web's status tone map
  - ToneColors, SemanticColors, LightSemanticColors, DarkSemanticColors, MaterialTheme.semanticColors
  - Light and dark palette mapped to web main index.css values (brand #0b5ea2, dark #14151b / #1e202b)
  - Tone-aware StatusBadge, web-style ElmsBanner, StatCard tone accent, ElmsEmptyState icon tile, ElmsLoadingBlock label
affects: [13-02, 13-03, 13-04, 13-05, 13-06]

requirements-completed: [UIX-06]

actuals:
  tokens: 6500
  tasks: 3
  commits: 3
plan_head_before: 389610d66301a398c6fd714a05eb372cb65526a2
plan_head_after: e92804a73285eaa585a52e8d8483e1aa818c0736

tech-stack:
  added: []
  patterns:
    - "Status chips take colour and icon from resolveStatusTone(label); screens pass only the label"
    - "Tone colours (soft, ink, ring, icon) live in MaterialTheme.semanticColors, not in screen files"

key-files:
  created:
    - app/src/main/java/data/StatusTone.kt
    - app/src/test/java/com/example/stismartlib/StatusToneTest.kt
  modified:
    - app/src/main/java/com/example/stismartlib/ui/theme/Color.kt
    - app/src/main/java/com/example/stismartlib/ui/theme/Theme.kt
    - app/src/main/res/values/colors.xml
    - app/src/main/java/components/PortalUi.kt
    - app/src/main/java/dashboard/account/FinesScreen.kt
    - app/src/main/java/dashboard/components/DashboardComponents.kt
    - app/src/main/java/data/models/LibraryModels.kt
    - .claude/skills/sti-design-system/SKILL.md
    - docs/wiki/ui-design-system.md

key-decisions:
  - "Error banner and dark-mode error use MaterialTheme.colorScheme.error (ErrorRed #b42318 in light, DarkErrorRed #dc2626 in dark) so the solid banner matches web dark --sl-error (D-09)"
  - "StatusBadge keeps an old (label, warning) overload where the web map wins, so all 18 existing call sites compile unchanged"
  - "Chip text is not CSS-capitalised (web does that); app chips hold sentences and server statuses already arrive capitalised"

patterns-established:
  - "New status colours go through StatusTone and semanticColors"

duration: about 40min
completed: 2026-12-10
status: complete
---

# Phase 13 Plan 01: Web tokens, tones and state components Summary

Web main's `--sl-*` palette, the web's status tone map and the web's banner, stat card, empty and loading looks are now in the theme and shared components, proven on the Fines chips.

## Tasks and commits

| Task | Commit | What |
|------|--------|------|
| 1 (tracer) | cb0f054 | `StatusTone.kt` pure map plus 7 `StatusToneTest` tests; `ToneColors`/`SemanticColors` tokens and `MaterialTheme.semanticColors`; `StatusBadge(label, tone)` with the web chip (pill, ring, tone icon); Fines chips use the one-argument form |
| 2 | 7d7f3c7 | Palette re-mapped to web main (light #f7f9fc / #ffffff / #f1f5f9, text #1e293b; dark #14151b / #1e202b, text #e9eef8, border white 14%, dark error #dc2626); `colors.xml`; `ElmsBanner` solid error and success, soft warning and info, icons, optional title and action, polite live region; `StatCard(tone)` with warning and error left accent; `ElmsEmptyState(icon)` tile; `ElmsLoadingBlock(label)`; last raw hex in a screen file and the last older-palette `Book.coverColor` replaced |
| 3 | e92804a | `sti-design-system` skill and `docs/wiki/ui-design-system.md` updated; full suites run; light and dark emulator pass |

Tracer gate: the Task 1 verify (StatusToneTest plus assembleDebug) passed end to end before Task 2 started.

## Test results

`./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest`: BUILD SUCCESSFUL. Debug 504 tests, 0 failures, 0 errors; Release 504 tests, 0 failures, 0 errors. `StatusToneTest` 7 of 7. The plan's "at least 465" figure predates Phase 14's added tests; the real baseline before this plan was 497 per variant.

## Emulator captures (Pixel_5, PreviewActivity, build/uishots/13-01/)

All eight PNGs are distinct sizes (not the splash).

- `FinesScreenPreview` / `FinesScreenDarkPreview`: light background reads #f7f9fc with slate text; dark #14151b with #1e202b cards. The Unpaid chip is the tinted red pill with the alert icon (light: pale red fill, dark red ink; dark: translucent red fill, light red ink). Both readable.
- `NotificationsScreenPreview` / `NotificationsScreenDarkPreview`: the info banner is the soft brand-tint fill with the Info icon in both themes; cards and the library-schedule tiles sit on the new surfaces. Readable.
- `DashboardOverviewStudentPreview` / `DashboardOverviewStudentDarkPreview`: brand-blue #0b5ea2 pill tab, hero card and count badges; dark cards #1e202b on #14151b. Readable.
- `LoginScreenPreview` / `LoginScreenDarkPreview`: #f7f9fc and #14151b backgrounds, brand-blue Sign in button, fields on card colour. Readable.

Reset done: `font_scale 1.0`, `cmd uimode night auto`, `pm clear com.example.stismartlib` printed Success, `emu kill`, `adb devices` empty. No sign-in occurred and no request went to production.

## Deviations from Plan

- **Commit trailer:** the plan text says `Co-Authored-By: Claude Opus 5.5`; the session attribution instruction names `Claude Sonnet 5.5`, which takes precedence, so commits carry Sonnet 5.5.
- **RED step:** `StatusToneTest` and `StatusTone.kt` were written together and first run green; the plan's "seen failing" step was not run as a separate compile-failure run (the test cannot compile without the file). The test file is in the same commit.
- **Banner error colour:** used `MaterialTheme.colorScheme.error` instead of a fixed `ErrorRed` so dark mode gets #dc2626 (D-09). Light mode is identical to the plan.
- **Acceptance wording:** `grep -c 'semanticColors.warning'` is satisfied by `MaterialTheme.semanticColors.warning` in the banner branch.
- No auto-fix rules (1 to 3) were needed.

## Known Stubs

None.

## Deferred / observations (not fixed, out of scope)

- Fines "Outstanding balance" `StatCard` still passes `highlight = true`; in dark mode the yellow-35% tile is olive with a brand-blue icon, low contrast. Plan 13-03 reworks Fines and should pass `tone = StatusTone.Warning` there.
- The notification list item draws a square backing rectangle behind its rounded card in both themes (pre-existing in `NotificationListItem`).
- `FineStatus` import in `FinesScreen.kt` may now be unused (compiles with a warning at most).
- Files in the working tree emit "LF will be replaced by CRLF" warnings on commit; not changed here.

## Threat Flags

None. No new endpoints, auth paths or trust-boundary files. T-13-01 (server status text picks a chip colour) accepted as planned: label rendered as plain `Text`, unknown labels fall to Neutral.

## Self-Check: PASSED

- Files exist: StatusTone.kt, StatusToneTest.kt, 13-01-SUMMARY.md, eight PNGs in build/uishots/13-01/.
- Commits exist: cb0f054, 7d7f3c7, e92804a (all ancestors of HEAD).
