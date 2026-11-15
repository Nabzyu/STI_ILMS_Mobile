---
phase: 04-dead-code-removal-and-repository-split
plan: 02
subsystem: auth
tags: [staff-refusal, dead-code-removal, session-restore, compose-preview, android]

requires:
  - phase: 04-dead-code-removal-and-repository-split
    provides: 04-01 characterization tests and owner-list reflection guard
provides:
  - STAFF_ACCOUNT_MESSAGE as the single copy constant, plus the sessionEndedMessage staff arm
  - restoreSession drops a saved staff session with reason STAFF_ACCOUNT_NOT_SUPPORTED (D-06)
  - isStaffAccountRole as a direct name match, independent of the enum
  - StaffAccountTest (4 tests) and two staff-notice previews
  - StaffHomeScreen, Screen.StaffHome, the librarian UserType and desk-staff predicate removed
affects: [04-03, 04-04, 04-05, 04-06, 04-07, 04-08, 04-09, 04-10]

actuals:
  tokens: 9000
  tasks: 3
  commits: 3
plan_head_before: 93925de5dbcb966b5ff3071c271dd4283596f9bd
plan_head_after: 44f697dc4c4695847f5ed3c99b92f4b5b9d59010

tech-stack:
  added: []
  patterns:
    - "Client-side session-end reasons (idle, staff) stay out of SessionEndingCodes and are set directly on sessionEndReason"

key-files:
  created:
    - app/src/test/java/com/example/stismartlib/StaffAccountTest.kt
  modified:
    - app/src/main/java/auth/UserType.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/ui/feedback/UserFacingErrors.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt
    - app/src/main/java/navigation/Screen.kt
    - app/src/main/java/navigation/NavGraph.kt
    - app/src/main/java/auth/LoginScreen.kt
    - app/src/main/java/com/example/stismartlib/MainActivity.kt
    - app/src/test/java/com/example/stismartlib/UserTypeTest.kt
    - app/src/test/java/com/example/stismartlib/SessionRoutingTest.kt
    - docs/wiki/README.md
    - docs/wiki/architecture.md
    - docs/wiki/authentication-and-session.md
    - docs/wiki/screens.md
    - docs/wiki/startup-and-navigation.md
  deleted:
    - app/src/main/java/dashboard/staff/StaffHomeScreen.kt

key-decisions:
  - "D-06 implemented by setting sessionEndReason in the restoreSession staff branch, not by adding the code to SessionEndingCodes (it is a client-side reason, like the idle code)"
  - "isStaffAccountRole landed as a direct name match in Task 1, before ADMIN was removed in Task 2, so removal cannot route staff roles through the STUDENT default"

patterns-established:
  - "One copy constant (STAFF_ACCOUNT_MESSAGE) shared by userFacingMessage, sessionEndedMessage and the repository throw"

requirements-completed: [CLN-03]

coverage:
  - id: D1
    description: "Admin, Librarian, System Administrator, Staff and Library Staff are refused at sign-in with STAFF_ACCOUNT_NOT_SUPPORTED, nothing saved, not authenticated"
    requirement: CLN-03
    verification:
      - kind: unit
        ref: "StaffAccountTest.aStaffRoleAtSignInIsRefusedAndNothingIsSaved"
        status: pass
    human_judgment: false
  - id: D2
    description: "A saved staff session is dropped at launch with reason STAFF_ACCOUNT_NOT_SUPPORTED and the pinned message; a saved Student session still restores"
    requirement: CLN-03
    verification:
      - kind: unit
        ref: "StaffAccountTest.aSavedStaffSessionAtLaunchIsDroppedWithTheStaffReason, aSavedStudentSessionStillRestores"
        status: pass
    human_judgment: false
  - id: D3
    description: "Pinned copy is one constant with an ASCII apostrophe; role match trims, ignores case, does not normalise inner spacing"
    requirement: CLN-03
    verification:
      - kind: unit
        ref: "StaffAccountTest.theStaffCopyIsOneConstantWithAnAsciiApostrophe, UserTypeTest (3 tests)"
        status: pass
    human_judgment: false
  - id: D4
    description: "Staff notice wraps unclipped at font_scale 2.0, light and dark"
    requirement: CLN-03
    verification:
      - kind: manual
        ref: "build/uishots/LoginScreenStaffNoticePreview-2x.png, LoginScreenStaffNoticeDarkPreview-2x.png on Pixel_5 (API 36)"
        status: pass
    human_judgment: true
  - id: D5
    description: "No staff home, route, librarian type or desk-staff predicate remains under app/src or docs/wiki"
    requirement: CLN-03
    verification:
      - kind: gate
        ref: "git grep gates (exit 1) and absent dashboard/staff directory"
        status: pass
    human_judgment: false

duration: 25min
completed: 2026-11-15
status: complete
---

# Phase 04 Plan 02: Staff refusal finished, staff shell removed Summary

**Staff roles are refused at sign-in and dropped at launch with one pinned "use the library website" message, and the placeholder staff home, its route and the ADMIN user type are gone.**

## Accomplishments

- `STAFF_ACCOUNT_MESSAGE` is one public constant in `ui/feedback/UserFacingErrors.kt`; the second copy in `LibraryRepository`'s companion is deleted. `sessionEndedMessage("STAFF_ACCOUNT_NOT_SUPPORTED")` now returns it.
- `restoreSession()` sets `sessionEndReason = "STAFF_ACCOUNT_NOT_SUPPORTED"` after `endLocalSession()`, so the sign-in screen shows the notice through the unchanged `consumeSessionEndReason()` path (D-06; before this plan the reason stayed null).
- `isStaffAccountRole` is a direct match on the five names (trimmed, `equals(ignoreCase = true)`), no longer through `fromServerRole`.
- Deleted: `StaffHomeScreen.kt`, `Screen.StaffHome` and its NavGraph composable, the `ADMIN` entry, `isStaff`, `isDeskStaffRole`, the staff branches in `LoginScreen.goToWorkspace()` and `MainActivity`, and the staff-home preview. `UserType` is STUDENT and FACULTY only.
- `applyPreviewSessionEndReason(code)` preview seed plus `LoginScreenStaffNoticePreview` and `LoginScreenStaffNoticeDarkPreview`.
- Five wiki pages corrected (README also had a stale line 8 about a "placeholder staff home", fixed in the same edit).

## TDD evidence (StaffAccountTest)

- RED 1 (compile): `StaffAccountTest.kt:10:44 Unresolved reference 'STAFF_ACCOUNT_MESSAGE'` from `compileDebugUnitTestKotlin`, because the constant was private in the repository companion.
- RED 2 (assertion), after the constant moved and before the restore change: `StaffAccountTest > aSavedStaffSessionAtLaunchIsDroppedWithTheStaffReason FAILED`, `AssertionError at StaffAccountTest.kt:82` (the `sessionEndReason` was null); the other three passed.
- GREEN: all four pass after the `restoreSession` change.

## D-03 safety-net tests

- `SessionRoutingTest` differs from 14fbf32 by exactly one removed line (`assertTrue(shouldReturnToSignIn(false, Screen.StaffHome.route))`), D-03 amendment (b); gate exits 0.
- `LogoutClearsStateTest` `@Test` region is byte-identical to 14fbf32 (amendment (a), unchanged since 04-01). `RefreshStudentDataTest`, `SignOutRevokeTest`, `LateReplyAccountGuardTest`, `SessionEndMappingTest` are byte-identical to 14fbf32.

## Verification

- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest` succeeded; 207 `@Test` annotations under `app/src/test/java` (204 + 4 new - 1 from the UserTypeTest merge).
- Device (Pixel_5, API 36), `font_scale` 2.0: the accessibility tree of both previews contains "Please use the library website." and both PNGs are saved under `build/uishots/`. Judgment from reading both: in light and dark the whole sentence wraps over four lines inside the Info banner, nothing is clipped and there is no ellipsis. `font_scale` read back 1.0 afterwards.
- Acceptance greps: `const val STAFF_ACCOUNT_MESSAGE` 1; "can't use the app yet" 1 in UserFacingErrors, 0 in LibraryRepository; `sessionEndReason = "STAFF_ACCOUNT_NOT_SUPPORTED"` 1; `fromServerRole(role)` 0 in UserType; nothing in `SessionErrors.kt`; `isStaffAccountRole` referenced only in UserType and the two repository sites.
- Staff git grep gates under `app/src` and `docs/wiki` exit 1 (no match); `dashboard/staff` is gone; `git status --porcelain -- app/src docs/wiki` is empty after the last commit.

## Task Commits

1. Task 1 (tracer): `995f428` feat(04-02): refuse staff at sign-in and drop staff sessions at launch with the website notice
2. Task 2: `df74900` refactor(04-02): remove the staff home, its route and the librarian user type
3. Task 3: `44f697d` docs(04-02): describe the app without the staff home

Tracer gate: StaffAccountTest, UserTypeTest, SessionErrorsTest and UserFacingErrorsTest passed and both previews rendered on the device before Task 2.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] First light-mode uiautomator dump failed with "null root node"**
- **Found during:** Task 1 device step
- **Issue:** the dump ran before the preview activity had a window (flake); the verify command reported the copy missing for the light preview.
- **Fix:** re-ran the same verify loop with a 9 s wait; it exited 0 for both previews. No code change.

**2. [Rule 1 - Stale docs] docs/wiki/README.md line 8 and a "Logout from either shell" line in startup-and-navigation.md** still described the staff home; fixed in the same Task 3 edit. No file outside the five named pages was touched.

**Total deviations:** 2, none affecting behaviour or gates.

## Authentication Gates

None.

## Known Stubs

None. The one new production method, `applyPreviewSessionEndReason`, is a preview seed with the same shape as the existing ones (T-04-05, accepted; no production caller, checked again in 04-10).

## Threat Flags

None. T-04-03 and T-04-04 mitigations applied and covered by StaffAccountTest.

## Self-Check: PASSED

- FOUND: StaffAccountTest.kt, build/uishots/LoginScreenStaffNoticePreview-2x.png, build/uishots/LoginScreenStaffNoticeDarkPreview-2x.png; StaffHomeScreen.kt deleted
- FOUND commits: 995f428, df74900, 44f697d (3 commits since plan_head_before)
