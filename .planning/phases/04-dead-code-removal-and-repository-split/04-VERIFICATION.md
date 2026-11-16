---
phase: 04-dead-code-removal-and-repository-split
verified: 2026-11-17T12:00:00Z
status: human_needed
score: 5/5 roadmap success criteria verified in code; SC4 device evidence awaiting Ethan's review
covered_files:
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-01-PLAN.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-01-SUMMARY.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-02-PLAN.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-02-SUMMARY.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-03-PLAN.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-03-SUMMARY.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-04-PLAN.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-04-SUMMARY.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-05-PLAN.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-05-SUMMARY.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-06-PLAN.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-06-SUMMARY.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-07-PLAN.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-07-SUMMARY.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-08-PLAN.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-08-SUMMARY.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-09-PLAN.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-09-SUMMARY.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-10-PLAN.md"
  - ".planning/phases/04-dead-code-removal-and-repository-split/04-10-SUMMARY.md"
  - "app/build.gradle.kts"
  - "app/src/main/AndroidManifest.xml"
  - "app/src/main/java/data/AuthSessionRepository.kt"
  - "app/src/main/java/data/CatalogRepository.kt"
  - "app/src/main/java/data/DashboardListsRepository.kt"
  - "app/src/main/java/data/LibraryRepository.kt"
  - "app/src/main/java/data/PrintingRepository.kt"
  - "app/src/main/java/data/ProfileRepository.kt"
  - "app/src/main/java/data/models/LibraryModels.kt"
  - "app/src/main/java/data/models/UserType.kt"
  - "app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt"
  - "app/src/test/java/com/example/stismartlib/StaffAccountTest.kt"
  - "gradle/libs.versions.toml"
covered_digest: "v4:sha256:9bac8a973eb88316b0f242f1be55b30e9e9eb24bc057ef090c13df143041b0f7"
behavior_unverified: 0
overrides_applied: 0
human_verification:
  - test: "Review the 18 smoke screenshots build/uishots/04-smoke-*.png (git-ignored, on Ethan's disk)"
    expected: "Dashboard, catalog, book detail, cart, activity, printing quote and sign-out screens look the same as before the split, with no unexpected error banner"
    why_human: "UI E4 (screens render the same states and copy through the facade) and 04-VALIDATION's manual-only row for SC4 name Ethan's visual confirmation as the backstop. It has not happened."
  - test: "Submit one print request from a real one-page PDF and cancel it"
    expected: "Request is created and appears in print history; cancel works"
    why_human: "Production rejected both submit attempts with 'The request reference is invalid. Refresh and try again.' ROADMAP SC4 words it as 'request a print'; the plan made submit optional (quote required). Client-side cause ruled out by 04-REVIEW.md and by my diff check, but the submit path has no device proof."
---

# Phase 4: Dead Code Removal and Repository Split Verification Report

**Phase Goal:** The codebase is smaller and split by feature, so a change to one feature touches only that feature's repository. Students see no change in behaviour.
**Verified:** 2026-11-17
**Status:** human_needed
**Re-verification:** No, initial verification
**Method:** Phase 4 code judged at 593ab07 via `git show`/`git grep`; HEAD (with Phase 7) re-checked for each invariant. Unit tests run on HEAD (Gradle reported all 26 tasks up to date, so the XML results in `app/build/test-results/testDebugUnitTest` are HEAD's own: 259 tests, 0 failures, 0 errors, 0 skipped; `@Test` count 209 at 593ab07, 259 at HEAD).

## Goal Achievement

### Observable Truths (ROADMAP success criteria)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | No camera permission or required camera; CameraX, ML Kit, `QrLoginScreen` gone; runs on camera-less emulator | VERIFIED (static) / device per 04-10 | 593ab07 and HEAD manifest: only `<uses-permission INTERNET>`, no `uses-feature`. `git grep -i "androidx.camera\|mlkit\|QrLogin\|QrScanner\|permission.CAMERA\|hardware.camera"` finds nothing in `app/` or `gradle/` at either commit (only unrelated `Lucide.Camera` icon and book `barcode` fields). No camera lines in `app/build.gradle.kts` or `libs.versions.toml`. `QrLoginScreen.kt` absent from the tree; `dashboard/qr/AttendanceScreen.kt` byte-identical to 14fbf32. Merged-manifest, aapt2 and classpath proofs and the camera-less cold start are recorded in 04-10 (not re-run by me). |
| 2 | Staff account still gets the "use the website" message at sign-in; no staff home or staff-only path remains | VERIFIED | `UserType` has only STUDENT and FACULTY plus `isStaffAccountRole` (5 names, trimmed, case-insensitive). `completeSignIn` clears the store and throws `STAFF_ACCOUNT_NOT_SUPPORTED` with `STAFF_ACCOUNT_MESSAGE`; `restoreSession` drops staff sessions and sets the end reason (HEAD also covers the offline-restore branch). `git grep "StaffHome\|isStaff\b"` empty in `app/` and `docs/wiki` at 593ab07 and HEAD; `StaffHomeScreen.kt` gone. `StaffAccountTest` has 4 tests and passes. |
| 3 | `LibraryRepository` is a facade over feature repositories; screens compile unchanged; all unit tests pass incl. Phase 1-2 safety net | VERIFIED (facade level, as acknowledged by Ethan 2026-11-15) | 593ab07 `LibraryRepository.kt` is 335 lines: constructs `auth`, `profileRepository`, `printing`, `lists`, `catalog`; 0 `mutableStateOf`/`mutableStateListOf`/`ApiClient.` matches, also 0 at HEAD. Five repositories exist, largest 478 lines (under the 800 ceiling). Exactly one `sessionWriteLock = Any()`, in `AuthSessionRepository` (also at HEAD). Changed files outside `data/` since 14fbf32 (non-test, non-docs): 25 paths, all staff/QR removal, `UserType` move, and import or `AddToCartResult` qualifier edits; the non-import diff in dashboard/auth/ui/com is only route rename, staff-branch removal and the three qualifiers. Protected tests `RefreshStudentDataTest`, `SignOutRevokeTest`, `SessionEndMappingTest`, `LateReplyAccountGuardTest` byte-identical to 14fbf32; `SessionRoutingTest` differs by exactly the one removed `Screen.StaffHome` line; `LogoutClearsStateTest` owner list covers all five repositories and keeps the `>= 30` floor. 259/259 pass on HEAD. |
| 4 | On emulator a student can sign in, browse catalog, use cart, view history, request a print, sign out as before | PARTIAL: routed to human | Per 04-10 on HEAD 73bbb55 (camera-less Pixel_5): dashboard, catalog, book detail, add and remove cart, activity/history, print quote, logout all PASS with 0 crash lines. Print submit NOT completed: production rejected it twice ("The request reference is invalid. Refresh and try again.") and no request was created. I could not re-run the device smoke. Cause assessment below. Screenshots not yet reviewed by Ethan. |
| 5 | No empty package directories; each layer has one model home | VERIFIED | `find app/src/main -type d -empty` prints nothing. The 13 domain types (12 in `data/models/LibraryModels.kt`, `UserType` in `data/models/UserType.kt`) are declared once each at 593ab07; `auth/UserType.kt` is gone. |

**Score:** 4 of 5 fully verified in code; SC4 verified through the required steps (quote) with the optional-in-plan submit step open.

### Requirements Coverage (REQUIREMENTS.md, all four marked Complete and mapped to Phase 4)

| Requirement | Source Plans | Status | Evidence |
|-------------|--------------|--------|----------|
| CLN-01 split into feature repositories behind facade, no behaviour change | 04-01, 04-07, 04-08, 04-09, 04-10 | SATISFIED | SC3 evidence. 04-REVIEW.md diffed moved bodies against ab04e20: text-identical bar receiver names; `clearLocalData` fully covered by the five `clear()` calls. |
| CLN-02 camera, ML Kit, QrLoginScreen, CAMERA permission, required camera removed | 04-03, 04-10 | SATISFIED | SC1 evidence. |
| CLN-03 stub staff home and staff-only paths removed; staff still get message | 04-02, 04-10 | SATISFIED | SC2 evidence. |
| CLN-04 empty packages deleted, one model home per layer | 04-04, 04-05, 04-06, 04-10 | SATISFIED | SC5 evidence. |

No orphaned IDs: REQUIREMENTS.md maps only CLN-01..04 to Phase 4 and every PLAN frontmatter ID is in that set. CLN-05 and CLN-06 belong to Phase 5.

### Key Link / Wiring

| From | To | Status | Details |
|------|----|--------|---------|
| Facade `clearFeatureData()` | catalog, lists, printing, profile `clear()` | WIRED | `AuthSessionRepository` is constructed with `{ clearFeatureData() }` and calls it inside the session lock; `LogoutClearsStateTest` scans all five owners. |
| `catalog` -> `lists` | history reload after borrow submit | WIRED | `CatalogRepository(auth, lists)`; covered by `CartFlowTest`. |
| Facade forwarders -> screens | `rememberLibraryRepository()` | WIRED | Screens unchanged beyond imports; 259 tests, build green on HEAD. |

### Phase 7 regression check

HEAD `AuthSessionRepository` changed (refresh token, revoke by refresh token), but the Phase 4 invariants still hold: facade holds no state and no `ApiClient` call, one `sessionWriteLock`, staff refusal at sign-in and both restore paths, `UserType` unchanged, 259 tests green including `LogoutClearsStateTest` and `StaffAccountTest`. No regression found.

### Anti-Patterns

| File | Pattern | Severity | Impact |
|------|---------|----------|--------|
| `ui/preview/PreviewScaffold.kt:274` | `"02000XXXXXX"` | Info | Placeholder school id in preview seed data, not a debt marker. No TODO/FIXME/TBD in `app/src/main` at 593ab07. |

### Code review findings weighed (04-REVIEW.md: 0 critical, 4 warnings, 3 info)

- **WR-03 (staff refusal does not revoke the server session it opened):** does not contradict a Phase 4 must-have. The must-haves require the refusal message, nothing saved, `isAuthenticated` false; all hold. 14fbf32 `completeSignIn` has the identical `sessionStore.clear(); throw` with no revoke, so this is carried-over behaviour, not a regression, and the code comment notes the user portal does not return staff roles today. Recommend a follow-up fix (revoke before refusing) but it does not block the phase.
- **WR-01 / WR-02 / WR-04:** carried verbatim from the monolith (review diffed against ab04e20). Not Phase 4 regressions. WR-02 (late replies on profile, my-books, clearance loads can repopulate after sign-out) touches the Core Value but is pre-existing; recommend scheduling it before release (Phase 6) rather than treating it as a Phase 4 gap.
- **Print submit rejection:** 04-REVIEW.md found no client-side cause (submit body identical to the pre-split code, no request reference sent by the client, error text not in the app or local server clone). I accept that as consistent with the diff checks above. It is unresolved on the server side.

### Gaps Summary

No code gaps against the phase goal. Two items need Ethan before this can be called passed: (1) his review of the 04-10 smoke screenshots, which the plan and 04-VALIDATION name as the backstop for "students see no change in behaviour"; (2) a decision on the print-submit step, either re-trying with a real one-page PDF or accepting the quote as sufficient for SC4. The unresolved production rejection of print submit should be raised with John regardless.

I did not re-run the emulator smoke, the merged-manifest/aapt2 checks or a full build; those rely on 04-10's recorded results on 593ab07 and 73bbb55.

---

_Verified: 2026-11-17_
_Verifier: Claude (gsd-verifier)_
