---
phase: 04-dead-code-removal-and-repository-split
verified: 2026-12-08T06:00:00Z
status: passed
score: 5/5 roadmap success criteria verified (SC4 device evidence closed by 04-UAT.md; print submit unproven on device, server-side, accepted in UAT)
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
  - "app/src/main/java/data/PushRepository.kt"
  - "app/src/main/java/data/models/LibraryModels.kt"
  - "app/src/main/java/data/models/UserType.kt"
  - "app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt"
  - "app/src/test/java/com/example/stismartlib/UnsupportedAccountTest.kt"
  - "gradle/libs.versions.toml"
covered_digest: "v4:sha256:415318813dcf34272a01c43ae92879fec29654e5cd2c90040f0c1224b54c2296"
behavior_unverified: 0
overrides_applied: 0
re_verification:
  previous_status: human_needed
  previous_score: "5/5 roadmap success criteria in code; SC4 device evidence pending (2026-11-29)"
  gaps_closed:
    - "SC4 screenshot review: Ethan reviewed all 18 smoke screenshots (04-UAT.md test 1, pass, 2026-11-29)"
  gaps_remaining: []
  regressions: []
---

# Phase 4: Dead Code Removal and Repository Split Verification Report

**Phase Goal:** The codebase is smaller and split by feature, so a change to one feature touches only that feature's repository. Students see no change in behaviour.
**Verified:** 2026-12-08
**Status:** passed
**Re-verification:** Yes. The 2026-11-29 report went stale because Phase 10 (push) and Phase 11 (loan renewals) changed `DashboardListsRepository.kt`, `LibraryRepository.kt` and `LibraryModels.kt`. Phase 4's claims were re-judged against committed HEAD (e8d1a8c) with `git show HEAD:` / `git grep HEAD`, and the delta since the last verified code commit (4d025cb) was read directly.

**Working-tree note.** The only uncommitted covered file is `app/src/main/java/data/models/LibraryModels.kt`: one line, `Book.coverColor` default `0xFF0B5EA2` to `0xFF003399` (Ethan's theme work). It is a default value, no structure. `covered_digest` is computed over the working tree, so it includes that line; all structural checks were made on HEAD.

## Goal Achievement

### Observable Truths (ROADMAP success criteria)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | No camera permission or required camera; CameraX, ML Kit, `QrLoginScreen` gone | VERIFIED | HEAD manifest has only `uses-permission` INTERNET and POST_NOTIFICATIONS (Phase 10 push, not camera) and no `uses-feature`. `git grep -niE "androidx.camera\|mlkit\|QrLogin\|QrScanner\|permission.CAMERA\|hardware.camera\|camera-"` over `app/` and `gradle/` at HEAD, tests excluded: no matches. Phases 10 and 11 did not reintroduce any. Camera-less cold start rests on 04-10's recorded run (not re-run here, no emulator). |
| 2 | Staff account still gets the "use the website" message at sign-in; no staff home or staff-only path remains | VERIFIED | `git grep -nE "StaffHome\|isStaff\b\|staff_home\|isStaffAccountRole"` at HEAD over `app/src/main`: no matches. Refusal is the allowlist `UserType.fromAllowedRole` (Student/Faculty only) with revoke-then-throw in `completeSignIn`, covered by `UnsupportedAccountTest` (4 tests, present and green). Unchanged by Phases 10 and 11. |
| 3 | `LibraryRepository` is a facade over feature repositories; screens compile unchanged; tests pass | VERIFIED | HEAD `LibraryRepository.kt` is 422 lines with 0 `mutableStateOf`/`mutableStateListOf`/`mutableStateMapOf` and 0 `ApiClient` references. Its only body-bearing code is the pre-existing `refreshStudentData` orchestration and the push refresh scope. Sizes at HEAD: Auth 543, Catalog 320, DashboardLists 614, Printing 301, Profile 193, Push 222, all under the 800 ceiling. Exactly one `sessionWriteLock = ` in `src/main` (`AuthSessionRepository`). Tests: see below. |
| 4 | On emulator a student can sign in, browse catalog, use cart, view history, request a print, sign out as before | VERIFIED with one accepted caveat | 04-10 smoke: dashboard, catalog, book detail, cart, history, print quote, logout pass, no crash lines. 04-UAT.md (status complete, 2026-11-29): Ethan reviewed all 18 screenshots and they match pre-split screens (pass). Print submit/cancel was skipped in UAT: the production quote endpoint answered 422 `PRINT_ANALYSIS_UNAVAILABLE` for a normal one-page PDF, a server fault raised with John (PR JohnBazty/StiOrmocLibrary#49, `FOR-JOHN-print-analysis.md`); the app's submit contract matches the server snapshot. The submit step has no device proof, and that is a server-side item, not a Phase 4 code gap. Not re-requested here because the code behind it (submit body) did not change in Phases 10 and 11. |
| 5 | No empty package directories; each layer has one model home | VERIFIED | `find app/src/main -type d -empty` prints nothing. `data/models/` holds `LibraryModels.kt` and `UserType.kt`; `auth/` holds only screens and rules, no model file. |

**Score:** 5/5.

### Regression check on the split (the re-verification question)

**No feature leaked back into the facade.** `git diff 4d025cb HEAD -- LibraryRepository.kt` adds exactly three delegates and nothing else:

- `preflightRenewal(transactionId) = lists.preflightRenewal(transactionId)`
- `submitRenewal(transactionId, requestKey) = lists.submitRenewal(transactionId, requestKey)`
- `reloadAfterRenewal() = lists.reloadAfterRenewal()`

The renewal logic itself (the `ApiClient.api.renewalPreflight` / `requestRenewal` calls, +63 lines) landed in `DashboardListsRepository`, the feature owner, which is the intended split pattern. The facade still holds no state and makes no `ApiClient` call. `LibraryModels.kt` gained 28 lines (renewal models) in the shared model home, no new file.

**State stays in feature repositories** (declaration lines matching `by mutableStateOf` / `= mutableState{List,Map}Of` at HEAD): Auth 5, Profile 5, Printing 9, DashboardLists 20, Catalog 9, Push 4, total 52 in six feature repositories, 0 in the facade. These are the same numbers as the 2026-11-29 report; Phase 11 added renewal state without adding a declaration line in a repository, and nothing moved into the facade.

**Sign-out still clears every owner.** `LogoutClearsStateTest.owners()` lists `repo`, `auth`, `profileRepository`, `printing`, `lists`, `catalog`, `push` and keeps the `>= 30` state-field floor, so a new field in any repository is checked for reset on logout.

**Safety-net tests green.** `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` ended BUILD SUCCESSFUL (all 54 tasks UP-TO-DATE, so the XML results written 2026-12-08 13:06 are the current inputs' own). Counted from `app/build/test-results`: Debug 415 tests, Release 415 tests, 0 failures, 0 errors, 0 skipped each. The count grew from 381 because of Phase 11 (`RenewalContractTest`, 646 lines, and others), and `LogoutClearsStateTest` and `UnsupportedAccountTest` are in the green set.

### Requirements Coverage

| Requirement | Source Plans | Status | Evidence |
|-------------|--------------|--------|----------|
| CLN-01 split into feature repositories behind facade, no behaviour change | 04-01, 04-07, 04-08, 04-09, 04-10 | SATISFIED | SC3 and regression section above; UAT screenshot review. |
| CLN-02 camera, ML Kit, QrLoginScreen, CAMERA permission, required camera removed | 04-03, 04-10 | SATISFIED | SC1. |
| CLN-03 stub staff home and staff-only paths removed; staff still get message | 04-02, 04-10 | SATISFIED | SC2. |
| CLN-04 empty packages deleted, one model home per layer | 04-04, 04-05, 04-06, 04-10 | SATISFIED | SC5. |

All four IDs (CLN-01 to CLN-04) appear in REQUIREMENTS.md as `[x]` and `Phase 4 / Complete`. No orphans; CLN-05 and CLN-06 belong to Phase 5.

### Key Link / Wiring

| From | To | Status | Details |
|------|----|--------|---------|
| Facade `clearFeatureData()` | catalog, lists, printing, profile, push `clear()` | WIRED | Unchanged; exercised by `LogoutClearsStateTest`. |
| Facade renewal delegates | `DashboardListsRepository` renewal functions | WIRED | One-line forwarders; targets exist and compile (build and tests green). |
| Facade forwarders -> screens | `rememberLibraryRepository()` | WIRED | Both variants compile and pass. |

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| `ui/preview/PreviewScaffold.kt` | 321 | `"02000XXXXXX"` | Info | Placeholder school ID in preview seed data, not a debt marker. No TODO/FIXME/TBD in `app/src/main` at HEAD. |

### Human Verification Required

None open. 04-UAT.md is complete (1 pass, 1 skipped for a documented server fault). Both original human items are accounted for: the screenshot review passed, and the print submit is carried as a server-side follow-up with John, not a Phase 4 item.

### Gaps Summary

No gaps. The repository split survived Phases 10 and 11: new features landed in their feature repositories with only one-line facade delegates, state stays out of the facade, one session lock, no camera/QR/staff code, no empty packages, 415/415 tests green in both variants.

Not re-run here: emulator smoke, a clean (non-UP-TO-DATE) test execution, merged-manifest checks. Residual risk: print submit has never worked end to end on a device (production quote endpoint fault), so SC4's "request a print" rests on the quote step plus contract comparison.

---

_Verified: 2026-12-08_
_Verifier: Claude (gsd-verifier)_
