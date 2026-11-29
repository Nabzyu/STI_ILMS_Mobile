---
phase: 04-dead-code-removal-and-repository-split
verified: 2026-11-29T12:00:00Z
status: human_needed
score: 5/5 roadmap success criteria verified in code on today's HEAD; SC4 device evidence awaiting Ethan's review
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
covered_digest: "v4:sha256:1693385db9ad2746cfbfe9a001c5b618a801e5ab1ba47fdfcc481ccc478a4e23"
behavior_unverified: 0
overrides_applied: 0
re_verification:
  previous_status: human_needed
  previous_score: "5/5 roadmap success criteria in code (2026-11-17)"
  gaps_closed: []
  gaps_remaining: []
  regressions: []
human_verification:
  - test: "Review the 18 smoke screenshots build/uishots/04-smoke-*.png (git-ignored, on Ethan's disk; all 18 still present)"
    expected: "Dashboard, catalog, book detail, cart, activity, printing quote and sign-out screens look the same as before the split, with no unexpected error banner"
    why_human: "UI E4 (screens render the same states and copy through the facade) and 04-VALIDATION's manual-only row for SC4 name Ethan's visual confirmation as the backstop. It has not happened, and today's code does not resolve it."
  - test: "Submit one print request from a real one-page PDF and cancel it"
    expected: "Request is created and appears in print history; cancel works"
    why_human: "Production rejected both submit attempts with 'The request reference is invalid. Refresh and try again.' Client-side cause ruled out in 04-REVIEW.md (submit body identical to pre-split code, client sends no request reference, text not in the app). Treated as a known server-side item to raise with John; the submit path still has no device proof."
---

# Phase 4: Dead Code Removal and Repository Split Verification Report

**Phase Goal:** The codebase is smaller and split by feature, so a change to one feature touches only that feature's repository. Students see no change in behaviour.
**Verified:** 2026-11-29
**Status:** human_needed
**Re-verification:** Yes. The 2026-11-17 report went stale because Phase 7 (refresh token), quick tasks and Phase 10 (push) changed covered files. Phase 4's claims were re-judged against committed HEAD (4d025cb) via `git show` / `git grep`. Ethan's uncommitted WIP (theme, screens) was ignored; the only uncommitted covered file is `LibraryModels.kt` (one default `coverColor` changed, unrelated).
**Tests:** `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` ended BUILD SUCCESSFUL (tasks reported UP-TO-DATE, so the XML results in `app/build/test-results` are the current inputs' own): Debug 381 tests, Release 381 tests, 0 failures, 0 errors, 0 skipped each.

## Goal Achievement

### Observable Truths (ROADMAP success criteria)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | No camera permission or required camera; CameraX, ML Kit, `QrLoginScreen` gone | VERIFIED (static); device per 04-10 | HEAD manifest holds only `uses-permission` INTERNET and POST_NOTIFICATIONS (the latter is Phase 10 push, not camera); no `uses-feature`. `git grep -iE "androidx.camera\|mlkit\|QrLogin\|QrScanner\|permission.CAMERA\|hardware.camera"` over `app/` and `gradle/` at HEAD: no matches. Camera-less cold start rests on 04-10's recorded run (not re-run). |
| 2 | Staff account still gets the "use the website" message at sign-in; no staff home or staff-only path remains | VERIFIED (mechanism changed, outcome holds) | `StaffHome` / `isStaff` absent at HEAD. Commit 5abeda5 replaced the staff-name list (`isStaffAccountRole`) with an allowlist `UserType.fromAllowedRole` (Student/Faculty only; `UserType` has exactly those two entries). `completeSignIn` clears the store, revokes the server session (refresh-token or device logout) and throws `ApiException(UNSUPPORTED_ACCOUNT_MESSAGE, ACCOUNT_ROLE_NOT_SUPPORTED)`; both restore branches (online and offline) call `logout()` and set the end reason. Message reads "This app is for students and faculty only. Please use the library website." `StaffAccountTest` was renamed `UnsupportedAccountTest` (4 tests) and passes. The `STAFF_ACCOUNT_NOT_SUPPORTED` code named in the old report no longer exists; this is a deliberate stricter refinement, not a regression. |
| 3 | `LibraryRepository` is a facade over feature repositories; screens compile unchanged; tests pass | VERIFIED | HEAD `LibraryRepository.kt` is 415 lines: 0 `mutableStateOf`/`mutableStateListOf`, 0 `ApiClient` references; it constructs `auth`, `profileRepository`, `printing`, `lists`, `catalog`, `push`. Feature repositories: Auth 543, Dashboard-lists 551, Catalog 320, Printing 301, Profile 193, Push 222 lines, all under the 800 ceiling. Exactly one `sessionWriteLock = ` in `src/main` (in `AuthSessionRepository`); `PushRepository` reuses `auth.sessionWriteLock`, adds none. 381/381 pass in both variants. |
| 4 | On emulator a student can sign in, browse catalog, use cart, view history, request a print, sign out as before | PARTIAL: routed to human | Unchanged since 04-10 (HEAD 73bbb55 then): dashboard, catalog, book detail, cart, history, print quote, logout PASS, 0 crash lines. Print submit not completed (production error above). Screenshots unreviewed by Ethan. Not re-run: no device smoke here. |
| 5 | No empty package directories; each layer has one model home | VERIFIED | `find app/src/main -type d -empty` prints nothing. `data/models/` holds `LibraryModels.kt` and `UserType.kt`; `auth/` has no model file. |

**Score:** 5/5 verified in code; SC4's visual and print-submit evidence is the open human item.

### Facade state claim, updated to today's numbers

Phase 4's claim was "the facade declares no Compose state or ApiClient call; 46 state declarations live in the five repositories". Counted by `by mutableStateOf` / `= mutableState{List,Map}Of` declaration lines at HEAD:

| Repository | At 593ab07 | Today |
|------------|-----------:|------:|
| AuthSessionRepository | 5 | 5 |
| ProfileRepository | 5 | 5 |
| PrintingRepository | 8 | 9 |
| DashboardListsRepository | 19 | 20 |
| CatalogRepository | 9 | 9 |
| **five Phase 4 repositories** | **46** | **48** |
| PushRepository (Phase 10) | n/a | 4 |
| **all feature repositories** | 46 | **52** |

The facade count is 0, unchanged. The +2 in the original five comes from post-Phase-4 features (one new field each in printing and lists); the +4 is Phase 10 push (`currentChoice`, `isSaving`, `pushError`, `availability`). So the accurate claim today: 52 state declarations live in six feature repositories, none in the facade.

**PushRepository fits the split pattern.** It takes `auth` as its first constructor argument and uses `auth.sessionWriteLock`, `auth.tracked` and `auth.failureOf` (no second lock, no direct session handling); owns its own state and calls `ApiClient` itself (the facade does not); has a `clear()` that resets all four fields; and the facade's `clearFeatureData()` calls `catalog`, `lists`, `printing`, `profileRepository` and `push` `.clear()`. `LogoutClearsStateTest.owners()` lists all seven objects (`repo`, `auth`, `profileRepository`, `printing`, `lists`, `catalog`, `push`) and keeps the `>= 30` floor. The facade holds only forwarding getters and one-line delegates for push (`phonePushChoice`, `isPhonePushSaving`, `declinePhonePush`, `onPushRegistered`), which is the same forwarder pattern as the other features.

### Requirements Coverage (REQUIREMENTS.md: CLN-01..04 all `[x]` and mapped to Phase 4)

| Requirement | Source Plans | Status | Evidence |
|-------------|--------------|--------|----------|
| CLN-01 split into feature repositories behind facade, no behaviour change | 04-01, 04-07, 04-08, 04-09, 04-10 | SATISFIED | SC3 and state table above. 04-REVIEW.md diffed moved bodies against ab04e20 (text-identical bar receiver names). Push added as a sixth repository in the same pattern. |
| CLN-02 camera, ML Kit, QrLoginScreen, CAMERA permission, required camera removed | 04-03, 04-10 | SATISFIED | SC1 evidence; nothing reintroduced by Phases 7 to 10. |
| CLN-03 stub staff home and staff-only paths removed; staff still get message | 04-02, 04-10 | SATISFIED | SC2 evidence (allowlist refinement keeps the outcome). |
| CLN-04 empty packages deleted, one model home per layer | 04-04, 04-05, 04-06, 04-10 | SATISFIED | SC5 evidence. |

Every PLAN frontmatter ID (CLN-01, CLN-02, CLN-03, CLN-04) appears in REQUIREMENTS.md and is mapped to Phase 4. No orphans. CLN-05 and CLN-06 belong to Phase 5.

### Key Link / Wiring

| From | To | Status | Details |
|------|----|--------|---------|
| Facade `clearFeatureData()` | catalog, lists, printing, profile, push `clear()` | WIRED | `AuthSessionRepository` receives `{ clearFeatureData() }`; push sign-out step passed as `pushSignOutStep = { push.signOutStep(it) }`; all five `clear()` bodies exist. |
| `catalog` -> `lists` | history reload after borrow submit | WIRED | `CatalogRepository(auth, lists)`. |
| Facade forwarders -> screens | `rememberLibraryRepository()` | WIRED | Build and 381 tests green on both variants. |

### Anti-Patterns

| File | Pattern | Severity | Impact |
|------|---------|----------|--------|
| `ui/preview/PreviewScaffold.kt:318` | `"02000XXXXXX"` | Info | Placeholder school id in preview seed data, not a debt marker. No TODO/FIXME/TBD in `app/src/main` at HEAD. No dead code reintroduced: no camera, QR-login, or staff-home symbols. |

### Code review findings (04-REVIEW.md) weighed against today's code

- **WR-03** (staff refusal left the server session open): fixed after Phase 4. `completeSignIn` now revokes the refresh token or device session before throwing, and the restore branches call `logout()`. `ReviewWarningFixesTest` covers it.
- **WR-01, WR-02, WR-04:** addressed by later fixes recorded in project notes (`reloadAfterWrite`, loaders routed through `auth.tracked`, `CancellationException` rethrow). They were carried over from the monolith, not Phase 4 regressions.
- **Print submit rejection:** unresolved on the server side; no client cause found. Raise with John.

### Gaps Summary

No code gaps against the phase goal on today's HEAD. The split survived Phases 7 to 10: the facade still has no state and no `ApiClient` call, there is one session lock, camera/QR/staff-home code is absent, and nothing dead came back. Two items stay open for Ethan: (1) review the 18 smoke screenshots as the backstop for "students see no change in behaviour"; (2) decide on the print-submit step (retry with a real one-page PDF, or accept the quote as sufficient for SC4) and raise the production "request reference is invalid" rejection with John.

Not re-run here: the emulator smoke, merged-manifest/aapt2 checks, a clean (non-UP-TO-DATE) test execution.

---

_Verified: 2026-11-29_
_Verifier: Claude (gsd-verifier)_
