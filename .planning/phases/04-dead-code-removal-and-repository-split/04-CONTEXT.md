# Phase 4: Dead Code Removal and Repository Split - Context

**Gathered:** 2026-11-15
**Status:** Ready for planning

<domain>
## Phase Boundary

Make the codebase smaller and split by feature, with no change students can see:
- Remove CameraX, ML Kit, `QrLoginScreen`, the `CAMERA` permission and the camera `uses-feature` entries (CLN-02).
- Remove the stub staff home and staff-only code paths; staff accounts still get the "use the website" message at sign-in (CLN-03).
- Split `LibraryRepository` (1,573 lines) into feature repositories behind the existing facade, so screens compile unchanged (CLN-01).
- Delete empty package directories and keep one model home per layer (CLN-04).

Theme persistence and the Messages/Notifications icon fix (CLN-05, CLN-06) are Phase 5, not here.

</domain>

<decisions>
## Implementation Decisions

Ethan asked for an explanation and recommendations, then locked all four in one step (2026-11-15).

### Repository split shape (CLN-01)
- **D-01:** Each feature repository owns its own state (`mutableStateOf` / `mutableStateListOf` fields) and its own suspend functions. `LibraryRepository` becomes a thin facade that forwards properties and calls, so screens and `rememberLibraryRepository()` keep compiling unchanged. Keeping the state in the facade is rejected because the facade would stay large. **Reversibility:** costly. Undoing it means moving the state back across every feature file.
- **D-02:** Use the five groups the roadmap names: auth/session, catalog, dashboard lists, printing, profile. Cart, reservations, fines, clearance and notifications go into "catalog" or "dashboard lists", whichever fits best (planner decides). Do not split finer than five.
- **D-03:** Sign-out and server-ended sessions clear every feature through one facade call that resets each feature repository. The existing logout and account-guard safety-net tests (`LogoutClearsStateTest`, `LateReplyAccountGuardTest`, `SignOutRevokeTest`, `RefreshStudentDataTest`, `SessionRoutingTest`) must still pass unchanged, or with only import or constructor changes.
  - **Amended 2026-11-15 (Ethan, at plan check):** two named exceptions are allowed. (a) `LogoutClearsStateTest` may have its field-discovery helpers rewritten to find state on the feature repositories (owner list); every assertion, the six named fields and the `>= 30` floor stay. (b) `SessionRoutingTest` may drop its `Screen.StaffHome.route` assertion, because D-04 deletes that screen. No other body change to the five tests is allowed.
  - **SC3 acknowledged 2026-11-15 (Ethan):** ROADMAP success criterion 3 ("screens compile against it unchanged") counts as met at the facade level. D-08 may change import or qualifier lines only in screens, previews and tests (including the three `AddToCartResult` references in `BookDetailScreen.kt`); no screen logic changes. The phase SUMMARY must record this.

### Staff removal depth (CLN-03)
- **D-04:** Delete `dashboard/staff/StaffHomeScreen.kt`, `Screen.StaffHome`, its `composable` in `NavGraph.kt`, its preview in `ui/preview/ScreenPreviews.kt`, and the staff branches in `LoginScreen.goToWorkspace()` and `MainActivity` start-route selection.
- **D-05:** Remove `UserType.ADMIN` and `isStaff`. Keep the role-name check (Admin, Librarian, System Administrator, Staff, Library Staff → staff account) as a function such as `isStaffAccountRole`, so sign-in still throws `STAFF_ACCOUNT_NOT_SUPPORTED` with the existing "use the website" copy. Update `UserTypeTest` to match.
- **D-06:** If a saved session at launch belongs to a staff role, clear it and open the sign-in screen with the same "use the website" message. Never route it to a dashboard. Staff support can come back later from the `archive/librarian-sign-in` and `archive/desk-staff-support` branches.

### Package and model homes (CLN-04)
- **D-07:** Keep the current package layout. Delete the empty directories `app/src/main/java/{books,model,profile,repository,utils}`. Do not move code under `com.example.stismartlib`; that would touch almost every file and help no student.
- **D-08:** One model home per layer: `network/dto/` for server (wire) shapes and `data/models/` for app (domain) models. Move domain types declared elsewhere (for example inside `LibraryRepository.kt` or the feature helper files) into `data/models/` when the split touches them. New feature repositories go in `data/` next to the existing helpers.
  - **Clarified 2026-11-15 (Ethan, at plan check):** D-08 includes the sign-in types `LoginChallenge`, `LoginStep`, `LoginOutcome`, `PasswordResetChallenge`, `ActivationAvailability` (now in `data/LoginFlow.kt`) and `UserType` (now in `auth/UserType.kt`). They move into `data/models/`; screens, previews and tests get import-only edits under the SC3 acknowledgement. `PageCursor` and `StoredSession` stay where they are as helper types (research A4 for those two only).
  - **Plan-size waivers 2026-11-15 (Ethan, at plan check):** accepted as recorded risk — 04-05 (UserType move) at 19 files, because the move and its 17 importers must land together to keep the build green; 04-02 at 17 files and 04-03 at 14 (mostly deletions and wiki lines); 04-07 and 04-08 (auth/profile and printing/lists extractions) at about 80k and 85k estimated tokens, within the 100k budget.

### Camera and QR attendance (CLN-02)
- **D-09:** Keep "My QR attendance" (`dashboard/qr/AttendanceScreen.kt`) working exactly as it is. It shows the student's pass and uses no camera. Delete `dashboard/qr/QrLoginScreen.kt` and its preview.
- **D-10:** Rename the route `DashboardRoute.QrLogin` (`"qr_login"`) to `DashboardRoute.Attendance` (`"attendance"`), and update every caller in `DashboardScreen.kt` and `DashboardOverviewScreen.kt` (`onNavigateToQrLogin`).
- **D-11:** Remove the five CameraX/ML Kit `implementation(...)` lines from `app/build.gradle.kts`, their entries in `gradle/libs.versions.toml`, and the three camera lines in `AndroidManifest.xml` (`CAMERA` permission, `android.hardware.camera` required, `camera.autofocus`). Check that the merged manifest of the release build declares no camera permission or feature. No library may still pull them in transitively. **Reversibility:** reversible. Removing `required="true"` widens Play eligibility, and adding the camera back would be a new feature.

### Claude's Discretion
- How to order the work and commits (for example dead-code removal first, so the split has less code to move, then one feature repository per plan or task).
- The exact names of the feature repositories and how the facade builds them, as long as `LibraryRepository(sessionStore)` construction in `STIOrmocLibraryApp` and `PreviewScaffold` keeps working.
- How to verify: the unit suite stays green throughout, the merged-manifest check, and an emulator smoke test (sign in, catalog, cart, history, print request, sign out) per success criterion 4.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Scope and requirements
- `.planning/ROADMAP.md` §Phase 4: goal and the five success criteria
- `.planning/REQUIREMENTS.md`: CLN-01 to CLN-04 (and CLN-05/06, which are out of scope here)
- `.planning/PROJECT.md`: constraints (keep the facade, minSdk 26, tests stay green)

### Codebase analysis
- `.planning/codebase/CONCERNS.md`: monolithic repository, empty packages, unused CameraX/ML Kit, stub staff home
- `.planning/codebase/ARCHITECTURE.md`: the repository-as-state-holder pattern and the facade constraint
- `.planning/codebase/TESTING.md`: test layout and the safety-net suites

### Prior phase decisions
- `.planning/phases/03-security-hardening/03-CONTEXT.md`: session storage behaviour (`SessionStorage` interface, memory-only fallback) that the auth/session repository must preserve

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- Pure helpers already outside the class: `data/LoginFlow.kt`, `Paging.kt`, `CartSync.kt`, `CartLimit.kt`, `MyBooks.kt`, `DashboardSummary.kt`, `ClearanceSchedule.kt`, `LibrarySchedule.kt`, `CopyDetails.kt`, `FloorPlanData.kt`. Feature repositories should call these, not copy them.
- `session/SessionStorage` + `InMemorySessionStorage`: the test seam for building repositories without Android.
- `app/src/test/java/com/example/stismartlib/support/`: shared test fakes.

### Established Patterns
- State is held in Compose snapshot state on the repository; there are no ViewModels. Screens read `rememberLibraryRepository()` (`data/RepositoryProvider.kt`).
- `ApiClient.unwrap` and `ApiException` handle errors; `CancellationException` must be rethrown (`ReviewFixesTest`).
- The staff block is `LibraryRepository` around line 359 (`STAFF_ACCOUNT_NOT_SUPPORTED`) with `STAFF_ACCOUNT_MESSAGE` around line 452. The error copy is in `ui/feedback/UserFacingErrors.kt`.

### Integration Points
- `STIOrmocLibraryApp.onCreate()` builds the repository; `ui/preview/PreviewScaffold.kt` builds a seeded one. Both must keep working.
- Staff routing: `auth/LoginScreen.kt` `goToWorkspace()` and `MainActivity` start destination (`restored && ...isStaff`).
- QR route: `dashboard/DashboardRoute.kt`, `dashboard/DashboardScreen.kt` (drawer item, overview callback, `composable`), `dashboard/overview/DashboardOverviewScreen.kt`.

</code_context>

<specifics>
## Specific Ideas

- Students must see no change: same screens, same copy, same flows. The only change visible to anyone is that devices without a camera can install the app.

</specifics>

<deferred>
## Deferred Ideas

- Moving all packages under `com.example.stismartlib`: rejected for this milestone (D-07).
- Reviving staff/librarian support on mobile: parked on the `archive/*` branches.
- Replacing the repository-as-state-holder with ViewModels: out of scope per REQUIREMENTS.md.

</deferred>

---

*Phase: 04-dead-code-removal-and-repository-split*
