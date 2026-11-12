---
last_mapped_commit: 652dd7853d4572014f4b658d4b2f685cfb317a54
last_mapped_at: 2026-11-12
---
# Codebase Structure

**Analysis Date:** 2026-11-12

## Directory Layout

```
STI ILMS/                                 # repo root (Gradle root project "STI College Ormoc Integrated Library Management System")
├── app/                                  # the only Gradle module (:app)
│   ├── build.gradle.kts                  # app module build, dependencies, BuildConfig API_BASE_URL
│   ├── proguard-rules.pro                # ProGuard rules referenced by release build
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml       # launcher activity = MainActivity
│       │   ├── assets/                   # favicon.svg, sti-logo.svg
│       │   ├── java/                     # ALL Kotlin source (85 files), see below
│       │   └── res/                      # drawables, mipmaps, values, values-night, xml
│       ├── test/java/com/example/stismartlib/    # JVM unit tests (25 files)
│       └── androidTest/java/com/example/stismartlib/  # instrumented tests
├── build.gradle.kts                      # root plugins block (apply false)
├── settings.gradle.kts                   # includes :app, repository config
├── gradle.properties
├── gradle/                               # version catalog (libs.versions.toml) and wrapper
├── gradlew, gradlew.bat
├── docs/                                 # project documentation (see Special Directories)
│   ├── wiki/                             # architecture and feature wiki (start at README.md)
│   ├── plans/                            # dated design and implementation plans (25 files)
│   ├── bugs/                             # bug reports and deploy checklists
│   └── qa/                               # QA reports, dated folders
├── graphify-out/                         # generated knowledge graph (do not edit by hand)
├── CLAUDE.md                             # project instructions for agents
└── .planning/codebase/                   # these analysis documents
```

## Directory Purposes

**`app/src/main/java/com/example/stismartlib/`:**
- Purpose: Application entry points and the theme.
- Contains: `MainActivity.kt`, `STIOrmocLibraryApp.kt`, and `ui/theme/` (`Color.kt`, `Theme.kt`, `ThemeMode.kt`, `Type.kt`).
- Key files: `app/src/main/java/com/example/stismartlib/MainActivity.kt`, `app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt`, `app/src/main/java/com/example/stismartlib/ui/theme/Theme.kt`

**`app/src/main/java/navigation/`:**
- Purpose: Top-level navigation graph and route constants.
- Contains: `NavGraph.kt` (`AppNavGraph`), `Screen.kt`.
- Key files: `app/src/main/java/navigation/NavGraph.kt`, `app/src/main/java/navigation/Screen.kt`

**`app/src/main/java/auth/`:**
- Purpose: Sign-in, two-step code login, account activation, password reset, role type.
- Contains: `LoginScreen.kt`, `LoginCodeStep.kt`, `ActivateAccountScreen.kt`, `ForgotPasswordScreen.kt`, `LoginRules.kt`, `UserType.kt`.
- Package: `com.example.stismartlib.ui.auth`

**`app/src/main/java/dashboard/`:**
- Purpose: The signed-in student and faculty shell and every feature screen.
- Contains: `DashboardScreen.kt` (shell with inner NavHost, drawer, bottom bar), `DashboardRoute.kt` (inner routes), and feature subfolders listed below.
- Package: `com.example.stismartlib.ui.dashboard`

**`app/src/main/java/dashboard/` feature subfolders:**
- `overview/`: `DashboardOverviewScreen.kt`, `LibraryPulseCards.kt`. Home tab.
- `catalog/`: `BookCatalogScreen.kt`, `BookDetailScreen.kt`, `BookCartScreen.kt`, `CopyDetailsSection.kt`.
- `research/`: `ResearchCatalogScreen.kt`, `ResearchDetailScreen.kt`.
- `mybooks/`: `MyBooksScreen.kt`.
- `history/`: `BorrowingHistoryScreen.kt`, `InLibraryUseSection.kt`.
- `borrow/`: `BorrowProcessScreen.kt`.
- `reserve/`: `ReserveBookScreen.kt`.
- `printing/`: `PrintingServiceScreen.kt`, `PrintingHistoryScreen.kt` (students only).
- `account/`: `ProfileScreen.kt`, `FinesScreen.kt`, `ClearanceScreen.kt`.
- `notifications/`: `NotificationsScreen.kt`.
- `qr/`: `QrLoginScreen.kt`, `AttendanceScreen.kt`.
- `floorplan/`: `FloorPlanScreen.kt`.
- `schedule/`: `LibraryScheduleViews.kt`.
- `search/`: `GlobalSearchScreen.kt`, `SearchPredictions.kt`.
- `staff/`: `StaffHomeScreen.kt` (librarian and admin shell, separate from `DashboardScreen`).
- `components/`: dashboard-only building blocks. `DashboardComponents.kt`, `CatalogViewMode.kt`, `CatalogViewPrefs.kt`, `CatalogViewToggle.kt`.

**`app/src/main/java/components/`:**
- Purpose: Shared UI used by more than one feature.
- Contains: `PortalScreen.kt`, `PortalUi.kt`, `AppDialog.kt`, `DetailLoad.kt`, `ElmsPullRefresh.kt`, `LoadMoreFooter.kt`.
- Key files: `app/src/main/java/components/PortalUi.kt` (buttons, cards, banners), `app/src/main/java/components/AppDialog.kt`

**`app/src/main/java/data/`:**
- Purpose: Repository and pure data logic. This is where business rules belong.
- Contains: `LibraryRepository.kt` (state and network, about 1,390 lines), `RepositoryProvider.kt` (CompositionLocal), and helpers: `LoginFlow.kt`, `Paging.kt`, `CartSync.kt`, `CartLimit.kt`, `CopyDetails.kt`, `MyBooks.kt`, `DashboardSummary.kt`, `ClearanceSchedule.kt`, `LibrarySchedule.kt`, `FloorPlanData.kt`.
- `data/models/LibraryModels.kt`: domain models such as `AvatarApprovalStatus`, `ProfileAvatar`, `apaCitation()`, `availabilityLabel()`.

**`app/src/main/java/network/`:**
- Purpose: HTTP client, Retrofit interfaces, exceptions.
- Contains: `ApiClient.kt` (singleton with `api` and `floorPlanApi`), `LibraryApi.kt`, `FloorPlanApi.kt`, `ApiConfig.kt`, `ApiException.kt`, `SessionErrors.kt`.
- `network/dto/`: request and response DTOs. `AuthDtos.kt`, `LibraryDtos.kt`, `ClearanceDtos.kt`, `FloorPlanDtos.kt`, `PrintingDtos.kt`, `ProfileDtos.kt`.

**`app/src/main/java/session/`:**
- Purpose: Persistent identity and token.
- Contains: `SessionStore.kt` (encrypted prefs), `SessionActivityTracker.kt`.

**`app/src/main/java/ui/`:**
- Purpose: Cross-cutting UI helpers.
- `ui/feedback/UserFacingErrors.kt`: error copy (`userFacingMessage()`).
- `ui/format/LibraryDates.kt`: date formatting.
- `ui/files/PdfShare.kt`: share PDF intent.
- `ui/preview/PreviewScaffold.kt`, `ui/preview/ScreenPreviews.kt`: `@Preview` fixtures with seeded in-memory repository.
- `ui/splash/SplashScreen.kt`: preview-only splash, not used at real cold start.

**`app/src/main/res/`:**
- `values/` and `values-night/`: `themes.xml` (`Theme.STIOrmocLibrary`), colours, strings.
- `drawable/`, `mipmap-*`: icons and launcher art.
- `xml/`: backup and data-extraction rules.

**`app/src/test/java/com/example/stismartlib/`:**
- Purpose: Unit tests for pure logic.
- Contains: 25 files named `<Subject>Test.kt` (for example `LoginFlowTest.kt`, `PagingTest.kt`, `CartSyncTest.kt`, `FloorPlanTest.kt`, `WebParityGapsTest.kt`). All files use the single package `com.example.stismartlib`.

**`app/src/androidTest/java/com/example/stismartlib/`:**
- Purpose: Instrumented tests (Espresso and Compose UI test dependencies in `app/build.gradle.kts`).

**`docs/`:**
- Purpose: Project knowledge. `docs/wiki/` is the architecture reference. Its `architecture.md`, `startup-and-navigation.md`, `data-layer.md`, and `networking-and-api.md` pages are good starting points.
- `docs/plans/`: dated `YYYY-MM-DD-<topic>.md` design and implementation plans.
- `docs/bugs/`: dated bug reports and deploy checklists.
- `docs/qa/`: dated QA reports.

## Key File Locations

**Entry Points:**
- `app/src/main/java/com/example/stismartlib/MainActivity.kt`: launcher activity, splash and session restore.
- `app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt`: `Application` class. Builds the repository.
- `app/src/main/AndroidManifest.xml`: declares both.

**Configuration:**
- `app/build.gradle.kts`: `minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`, Java 11 target, Compose on, `API_BASE_URL` BuildConfig field.
- `settings.gradle.kts`: plugin and dependency repositories. `FAIL_ON_PROJECT_REPOS` is set, so declare repositories here only.
- `gradle/` (version catalog): `libs.*` aliases used in `app/build.gradle.kts`.
- `local.properties`: local SDK path. Do not commit.

**Core Logic:**
- `app/src/main/java/data/LibraryRepository.kt`: all remote state and actions.
- `app/src/main/java/network/ApiClient.kt`: HTTP client and envelope unwrapping.
- `app/src/main/java/network/LibraryApi.kt`: endpoint declarations.
- `app/src/main/java/navigation/NavGraph.kt`: top-level routes.
- `app/src/main/java/dashboard/DashboardScreen.kt`: dashboard shell.

**Testing:**
- `app/src/test/java/com/example/stismartlib/`: JVM unit tests.
- `app/src/androidTest/java/com/example/stismartlib/`: instrumented tests.

## Naming Conventions

**Files:**
- Kotlin files are `PascalCase.kt`. Screens end with `Screen.kt` (for example `FinesScreen.kt`), and shared components use descriptive names (for example `PortalUi.kt`, `ElmsPullRefresh.kt`).
- Test files are `<Subject>Test.kt` in `app/src/test/java/com/example/stismartlib/`.
- Tests are named after the pure logic they cover, not the screen (for example `LoginRulesTest.kt` covers `auth/LoginRules.kt`).
- Docs in `docs/plans/` and `docs/bugs/` are `YYYY-MM-DD-kebab-topic.md`.

**Directories:**
- Lowercase, single-word feature names under `dashboard/` (`catalog`, `history`, `printing`), and lowercase package-style folders at the top of `app/src/main/java/` (`auth`, `data`, `network`, `session`, `navigation`, `components`).
- Only `com/example/stismartlib/` follows the full package path. Other folders do not match their package declarations.

**Code identifiers (observed):**
- Composables: `PascalCase` functions, for example `DashboardScreen()`, `PortalButton()`.
- Pure helpers: `camelCase` top-level functions, for example `userFacingMessage()`, `interpretLoginData()`.
- Enums: `UserType`, `ThemeMode`, `CatalogViewMode`, with `UPPER_CASE` constants such as `STUDENT`, `GRID_2`.
- Routes: `snake_case` strings in `Screen` and `DashboardRoute`, for example `book_detail/{bookId}`.

## Where to Add New Code

**New feature screen (dashboard):**
- Screen: `app/src/main/java/dashboard/<feature>/<Feature>Screen.kt`
- Add a route constant to `app/src/main/java/dashboard/DashboardRoute.kt`, register it in the inner `NavHost` in `app/src/main/java/dashboard/DashboardScreen.kt`, and add a drawer or bottom-bar entry there.
- Data: add a `suspend` method and observable state on `app/src/main/java/data/LibraryRepository.kt`. Put non-trivial parsing or rules in a new file under `app/src/main/java/data/`.
- Endpoint: add to `app/src/main/java/network/LibraryApi.kt` and DTOs to `app/src/main/java/network/dto/`.
- Tests: `app/src/test/java/com/example/stismartlib/<Feature>Test.kt`.

**New top-level screen (outside the dashboard):**
- Screen: `app/src/main/java/auth/` for sign-in-related screens, or a new folder for other flows.
- Route: `app/src/main/java/navigation/Screen.kt` plus a `composable(...)` in `app/src/main/java/navigation/NavGraph.kt`.

**New reusable UI component:**
- Used by more than one feature: `app/src/main/java/components/`.
- Used only by the dashboard: `app/src/main/java/dashboard/components/`.
- Add a `@Preview` in `app/src/main/java/ui/preview/ScreenPreviews.kt`.

**New data model or DTO:**
- Domain model: `app/src/main/java/data/models/LibraryModels.kt`.
- Server shape: `app/src/main/java/network/dto/<Area>Dtos.kt`.

**Utilities:**
- Formatting: `app/src/main/java/ui/format/`.
- Error copy: `app/src/main/java/ui/feedback/UserFacingErrors.kt`.
- Pure logic shared by repository and tests: `app/src/main/java/data/`.

## Special Directories

**`build/` (repo root):**
- Purpose: Gradle output. `.gitignore` excludes the root `/build` only.
- Generated: Yes.
- Committed: No.

**`.gradle/`, `.kotlin/`, `.idea/`:**
- Purpose: Local tool caches and IDE settings.
- Generated: Yes.
- Committed: Partly. `.gitignore` excludes `.gradle`, `.idea/caches`, `.idea/workspace.xml` and similar, not all of `.idea/`.

**`graphify-out/`:**
- Purpose: Knowledge graph (`graph.json`, `GRAPH_REPORT.md`, `graph.html`). Query it with `graphify query "<question>"` before grepping for codebase questions.
- Generated: Yes, by `graphify update .`.
- Committed: `.gitignore` lists `graphify-out/`, but the project `CLAUDE.md` describes a committed `graph.json`. Check `git ls-files graphify-out` before assuming either.

**`app/src/main/assets/`:**
- Purpose: Static SVG assets.
- Generated: No.
- Committed: Yes.

**`docs/`:**
- Purpose: Human-written design and QA records. `docs/wiki/` summarizes the code and links to source.
- Generated: No.
- Committed: Yes.

**Untracked, not part of the app:** `.cursor/`, `.ua/`, `ponytail/`, and a root-level PNG are present in the working tree but are not app source. Ignore them when mapping the codebase.

---

*Structure analysis: 2026-11-12*
