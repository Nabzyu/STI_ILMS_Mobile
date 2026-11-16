---
phase: 04-dead-code-removal-and-repository-split
plan: 10
subsystem: testing
tags: [phase-gate, smoke-test, emulator, repository-split]
status: complete

requires:
  - phase: 04-dead-code-removal-and-repository-split
    provides: 04-01 to 04-09 (dead code removed, repository split into five repositories behind a stateless facade)
provides:
  - Pass or fail record for every Phase 4 build and static gate on the final Phase 4 code (593ab07)
  - Device evidence on a camera-less emulator that sign-in, dashboard, catalog, book detail, cart, history, print quote and sign-out work after the split
affects: [phase-4-verification, 05]

requirements-completed: [CLN-01, CLN-02, CLN-03, CLN-04]

actuals:
  tokens: 0
  tasks: 3
  commits: 0
plan_head_before: 73bbb559075aaea6be8f0fb8937e76d9ea100f18
plan_head_after: 73bbb559075aaea6be8f0fb8937e76d9ea100f18

key-files:
  created: []
  modified: []

key-decisions:
  - "ROADMAP SC3 is recorded as met at the facade level (Ethan's acknowledgement of 2026-11-15 in 04-CONTEXT.md under D-03)"
  - "Print submit step (h) is recorded as not completed: the server rejected two submit attempts and created no request; the code path is unchanged from 14fbf32, so it is not attributed to the split"

patterns-established: []
---

# Phase 4 Plan 10: Phase gate and device smoke Summary

**Every Phase 4 build and static gate passes on the final code, and the split app runs on a camera-less emulator through sign-in, dashboard, catalog, book detail, cart add and remove, borrowing history, print quote and sign-out with no crash. The one print submit Ethan approved was rejected by the production server (no request created), so that step is open.**

No tracked file changed in this plan (`commits: 0` is correct: docs and device checks only). The device smoke ran on HEAD 73bbb55, which is Phase 4 plus later Phase 7 commits. The Task 1 gates ran earlier on 593ab07, the final Phase 4 code. Both are recorded as such; Task 1 was not re-run.

## Task 1: phase gates (run 2026-11-15 on 593ab07), all PASS

| Gate | Result |
|------|--------|
| 1. `testDebugUnitTest`, `testReleaseUnitTest`, `assembleRelease`, `assembleDebug` | PASS, BUILD SUCCESSFUL; 209 `@Test` methods (at least 209 required) |
| 2. ROADMAP SC1 (static): merged release manifest, aapt2 badging, `releaseRuntimeClasspath` | PASS, no camera, ML Kit, barcode, vision or play-services entry; retrofit control line present |
| 3. ROADMAP SC2 and SC5: no staff or QR-login names in `app/src` or `docs/wiki`, no `isStaff`; the 13 moved types declared only under `data/models/`; no empty directories under `app/src/main` | PASS |
| 4. ROADMAP SC3 and D-03: facade holds no Compose state and calls no `ApiClient.`; 46 state declarations across the five repositories; one `sessionWriteLock` (in `AuthSessionRepository`); files changed outside `data/` since 14fbf32 are exactly the 22 sanctioned files; `AttendanceScreen.kt` and the four protected tests byte-identical to 14fbf32; `LogoutClearsStateTest` identical from its first `@Test`; `SessionRoutingTest` differs only by the removed staff-route assertion; `applyPreviewSessionEndReason` has no production caller | PASS |
| 5. ROADMAP SC1 on device: camera-less Pixel_5 (camera service 0 devices), `installDebug` ok, cold start ok, app alive after 8 s, 0 crash lines, sign-in screen shown | PASS |

**ROADMAP SC3 is met at the facade level**, as Ethan acknowledged on 2026-11-15 (04-CONTEXT.md, under D-03). Outside `data/` only the 22 sanctioned files changed. The screen, preview and test edits among them are the staff and QR removals (04-02, 04-03) and the D-08 import or qualifier lines (04-04 to 04-06: the three `AddToCartResult` qualifiers in `BookDetailScreen.kt`, the `UserType` import swaps, and the sign-in type import swaps), with no screen logic change.

**The D-03 safety-net tests** differ from 14fbf32 only in the ways the 2026-11-15 amendment allows (gate 4): four are byte-identical, `LogoutClearsStateTest` is identical from its first `@Test` (only its owner-list helpers changed), and `SessionRoutingTest` loses one staff-route assertion.

## Task 2: sign-in checkpoint

Ethan signed in with the dedicated test account on the camera-less emulator (re-booted 2026-11-17, debug build of HEAD 73bbb55) and replied "signed in, submit". His print choice was **submit**: one print request, cancelled at once. The Task 2 verify found the Dashboard tab on screen. Nothing personal is recorded here.

## Task 3: student smoke on HEAD 73bbb55 (camera-less Pixel_5, dark theme, system default)

Screenshots are in the git-ignored `build/uishots/04-smoke-NN-*.png` (18 files, each one read).

| Step | Result | Screenshot |
|------|--------|------------|
| (a) Dashboard overview | PASS: tabs, occupancy card, welcome card and active-loans empty state all render | 01-dashboard |
| (b) Book catalog list | PASS: search, availability and category filters, list with status chips and the cart button | 02-catalog |
| (c) One book's detail | PASS: title, authors, availability, ISBN, category, shelf and condition render | 03-book-detail |
| (d) Add to cart, open cart | PASS: button changed to "Already in cart", cart showed the book | 04-added-to-cart, 05-cart |
| (e) Remove it so the cart is empty | PASS: cart shows its empty state; no borrow request was submitted | 06-cart-empty |
| (f) Borrowing history | PASS: Activity tab shows counts, borrowed and fines cards and the history list | 07-activity |
| (g) Printing: pick the test PDF through the system picker, 1 copy, reach the quote | PASS: picker listed the file, quote showed 1 page and a cost | 08-printing, 09-picker, 10-pdf-chosen, 11-quote |
| (h) Submit one print request and cancel it | **NOT COMPLETED**: see below | 12-submitted, 13-after-submit-top, 14-print-history, 15-submit-retry |
| (i) Drawer, Log out, confirm, sign-in screen | PASS: confirmation dialog, then the sign-in screen with "For students and faculty"; crash buffer 0 lines | 16-logout-dialog, 17-signed-out |

**Step (h).** Submitting the quoted request failed on the production server with the banner "The request reference is invalid. Refresh and try again." A second attempt after re-picking a second generated blank PDF, re-quoting and re-submitting failed the same way. Print history afterwards shows only the two older requests, so no request was created and there was nothing to cancel. Exactly one submit was approved, and none succeeded, so at most one request could ever have existed. The submit code in `PrintingRepository.submitPrint` is the pre-split `LibraryRepository.submitPrint` body, the `submitPrintRequest` API declaration is unchanged since 14fbf32 and nothing under `dashboard/printing/` changed, so the split is not the cause. The likely causes are the production server rejecting my hand-built PDFs, or a server contract mismatch; neither was verified. ROADMAP SC4 makes the submit optional (quote is the required step), so SC4 is met through the quote. Ethan should re-try a submit from a real one-page PDF if he wants that path proven.

The same error banner also showed twice on the Printing screen and once on Print history after the failure, because it is shared repository state (`printActionError`); that matches the unchanged screen code, so it is not a split regression.

UI E4 (screens render the same states and copy through the facade forwarders): the screens above rendered data or their normal empty state, with no unexpected error banner except the step (h) server rejection, and Compose recomposed through the facade on every screen. Ethan's visual confirmation of the screenshots is still the backstop for UI E4.

## Cleanup (as planned)

- Signed out through the app (step i), which revokes the server session.
- `pm clear com.example.stismartlib`: **Success**; `run-as ... ls shared_prefs` reported no such directory.
- Test PDFs and dump files deleted from `/sdcard`; `font_scale` is 1.0 and night mode is `auto` (neither was changed).
- Emulator stopped with `emu kill`; `adb devices` lists none.
- `graphify update .` run.
- Production data created: one blank-PDF quote upload per quote step (two quotes, possible quote records, not verified). No print request, no borrow request.

## Deviations from Plan

### Auto-fixed Issues

None - plan executed as written, with two environment differences:

1. **[Context] Branch advanced after the checkpoint.** Task 2 and Task 3 ran on HEAD 73bbb55 (Phase 4 plus Phase 7 commits), not on 593ab07 used for Task 1. Noted above.
2. **[Context] Task 2 verify text.** The plan's verify greps for a "Dashboard" tab, which the app shows as the Dashboard pill on the Home tab; it was found.

## Deferred Issues

- Print submit rejected by the production server (step h), cause not established. Logged for Ethan, not fixed: out of scope for a no-code-change plan and not caused by the split.

## Known Stubs

None. No tracked file changed.

## Threat Flags

None.

## Self-Check: PASSED

- 18 smoke screenshots exist under `build/uishots/` (at least 8 required); crash buffer 0 lines after sign-out; sign-in screen text present.
- No tracked file created or modified, so no file or commit claims beyond this SUMMARY.
