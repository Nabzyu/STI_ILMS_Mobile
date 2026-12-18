---
phase: 14-borrowing-reservations-and-clearance-actions
plan: 06
subsystem: preview-fixtures-and-visual-verification
tags: [android, compose, previews, dark-mode, visual-verification, emulator, testing]

requires:
  - phase: 14-borrowing-reservations-and-clearance-actions
    provides: Plans 14-01..14-05 screens and dialogs (BookCatalogScreen schedule icon, ScheduleBorrowingContent, ReserveBookScreen, ReportLostDialogContent, ClearanceScreen and ClearanceCalendarCard)
provides:
  - Seeded Phase 14 preview fixtures in PreviewScaffold.kt (borrowingSchedules, enriched reservations, multi-window ClearanceStanding with override, loan, fine and lost-book rows)
  - Light and Dark @Preview entry points in ScreenPreviews.kt for every Phase 14 screen and dialog
  - linkInk() helper in PortalUi.kt that keeps brand-blue text and icons legible in dark mode
  - Pixel_5 PreviewActivity visual verification record (light, dark, 1.3x font) with 14-VALIDATION.md signed off (nyquist_compliant true)
affects:
  - /gsd-verify-work for phase 14

actuals:
  tokens: 14000
  tasks: 2
  commits: 3
plan_head_before: 22293aedec0f342640af2711de1d4dcedd11a3153
plan_head_after: 19c5c9096e328d8984779dbe10d8523611d4cc67

tech-stack:
  added: []
  patterns:
    - "linkInk(): StiBrandBlue is the dark-theme primary, so text or icons that use colorScheme.primary vanish on dark surfaces. Use linkInk() (onSurface in dark, primary in light) for link text and icon tints on surfaces"
    - "Preview verification uses PreviewApp(darkTheme = true) composables, never cmd uimode night, because PreviewApp does not follow the system theme"

key-files:
  created: []
  modified:
    - app/src/main/java/ui/preview/PreviewScaffold.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt
    - app/src/main/java/components/PortalUi.kt
    - app/src/main/java/dashboard/history/ReportLostDialog.kt
    - app/src/main/java/dashboard/account/ClearanceScreen.kt
    - app/src/main/java/dashboard/account/ClearanceCalendarCard.kt
    - app/src/main/java/dashboard/catalog/BookCatalogScreen.kt
    - .planning/phases/14-borrowing-reservations-and-clearance-actions/14-VALIDATION.md

key-decisions:
  - "Fixed dark-mode contrast with one shared linkInk() helper instead of per-screen colour edits, scoped to Phase 14 surfaces only. The same primary-on-dark pattern probably exists on pre-Phase-14 screens and was left alone"
  - "Did not change the 1.3x font findings (clipped Request history pill in a scrollable row, wrapped 8:00 / AM clearance dates): both wrap or scroll without hiding content"

requirements-completed: [BRW-01, BRW-02, BRW-03, CLR-01, CLR-02]

duration: ~35 min (continuation after the earlier executor stopped)
completed: 2026-12-10
status: complete
---

# Phase 14 Plan 06: Seeded previews and Pixel_5 visual verification Summary

Seeded Phase 14 Light and Dark previews, verified every screen and dialog on the Pixel_5 emulator in light, dark and 1.3x font, and fixed five dark-mode contrast defects the previews exposed.

## Test results

- `:app:testDebugUnitTest` 493 tests, 0 failures, 0 errors, 0 skipped.
- `:app:testReleaseUnitTest` 493 tests, 0 failures, 0 errors, 0 skipped.
- `:app:assembleDebug` and `:app:installDebug` succeeded (run before and after the dark-mode fix).

## What was done

1. **Task 1 (tracer), commit 8742c18.** Seeded fixtures and Light/Dark previews (done by the earlier executor). Verification re-run in this continuation: full debug and release suites plus assembleDebug green.
2. **Task 2, commits 980777a and 19c5c90.** Booted Pixel_5 camera-less, installed the debug APK, captured every preview through PreviewActivity, read each PNG, fixed the defects found, re-captured, then ran the 1.3x font pass and cleaned up the device. 14-VALIDATION.md now records `status: verified`, `nyquist_compliant: true`, `wave_0_complete: true` and the full capture table.

## Screenshots inspected

All in `C:/Users/Ethan/AndroidStudioProjects/STI ILMS/build/uishots/` (git-ignored). Every file was opened and looked at.

- Light: `p14-light-catalog.png`, `p14-light-catalog-fixed.png`, `p14-light-schedule.png`, `p14-light-schedule-warning.png`, `p14-light-reserve.png`, `p14-light-reserve-scroll.png`, `p14-light-reportlost.png`, `p14-light-reportlost-fixed.png`, `p14-light-clearance.png`, `p14-light-clearance-scroll.png`, `p14-light-clearance-fixed.png`
- Dark: `p14-dark-catalog.png`, `p14-dark-catalog-fixed.png`, `p14-dark-schedule.png`, `p14-dark-reserve.png`, `p14-dark-reportlost.png`, `p14-dark-reportlost-fixed.png`, `p14-dark-clearance.png`, `p14-dark-clearance-scroll.png`, `p14-dark-clearance-fixed.png`
- 1.3x font: `p14-font13-schedule.png`, `p14-font13-reserve.png`, `p14-font13-clearance.png`, `p14-font13-clearance-scroll.png`, `p14-font13-reportlost.png`

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Dark-mode contrast defects on Phase 14 surfaces**
- **Found during:** Task 2, dark captures
- **Issue:** `StiBrandBlue` is also the dark-theme `primary`, so `colorScheme.primary` text and icons were dark blue on dark navy. "Keep book record" in the Report lost dialog was nearly invisible. "View active loans" and "View fines" links, the clearance clock and calendar icons, and the catalog schedule icon were dim.
- **Fix:** Added `linkInk()` to `PortalUi.kt` (onSurface in dark, primary in light) and used it at those five sites. Re-captured light and dark and confirmed light output is unchanged and dark is now readable.
- **Files modified:** `components/PortalUi.kt`, `dashboard/history/ReportLostDialog.kt`, `dashboard/account/ClearanceScreen.kt`, `dashboard/account/ClearanceCalendarCard.kt`, `dashboard/catalog/BookCatalogScreen.kt`
- **Commit:** 980777a

**2. [Rule 3 - Blocking] First catalog capture was the launch splash**
- **Issue:** `BookCatalogScreenPreview` needs more than 7 s to render on a cold launch, so the first PNG showed the STI splash.
- **Fix:** Re-captured with a 12 to 14 s wait. Not a code defect.

## Observations (no code change)

- At 1.3x the "Request history" tab pill is clipped at the right edge inside its scrollable row, and clearance window dates wrap as "8:00 / AM". Nothing is hidden or overlapping.
- The clearance "Checked ..." timestamp and the override "Applied by ..." line render with wide letter-spacing (eyebrow style). Readable, left as designed.
- There is no dark variant of `ScheduleBorrowingWarningPreview`, so the Warning banner was only checked in light mode (plus the dark Report lost dialog, which uses the same banner tone). `BookDetailScreen` inline schedule is not in this plan's preview list and was not rendered.
- The same primary-on-dark pattern likely exists on pre-Phase-14 screens. Not audited here.

## Auth gates

None. No sign-in, no credentials, no request sent to production (D-00b). Emulator was driven only through PreviewActivity with seeded in-memory data.

## Device cleanup

`font_scale` back to 1.0, `uimode night auto`, `/sdcard/shot.png` removed, `pm clear com.example.stismartlib` returned `Success`, `run-as ... ls shared_prefs` reported no such directory, `adb emu kill` issued.

## Known Stubs

None added. Preview fixtures are intentional seeded sample data for debug previews only.

## Threat Flags

None. No new network surface, auth path or schema change. T-14-13 mitigation (seeded previews only, `pm clear`, `shared_prefs` absent, emulator stopped) was carried out.

## Self-Check: PASSED

- Files found: `PreviewScaffold.kt`, `ScreenPreviews.kt`, `PortalUi.kt`, `14-VALIDATION.md`.
- Commits found in HEAD: 8742c18, 980777a, 19c5c90.
