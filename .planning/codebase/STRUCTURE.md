---
last_mapped_commit: 3bf96e22ddd56b4d036ddb42c10a1bc5d3353356
last_mapped_at: 2026-12-09
---
# Codebase Structure

**Analysis Date:** 2026-12-09

## Directory Layout

```
STI ILMS/
├── app/                              # The only Gradle module (:app)
│   ├── build.gradle.kts              # SDK levels, dependencies, BuildConfig (API_BASE_URL)
│   ├── proguard-rules.pro            # R8 rules (minify off in release)
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/                 # All Kotlin source (see below)
│       │   └── res/                  # Layouts, values, xml (network security, file paths)
│       ├── test/java/com/example/stismartlib/   # JUnit 4 unit tests
│       └── androidTest/java/         # Instrumented tests (MockWebServer UI tests)
├── gradle/
│   ├── libs.versions.toml            # Version catalog (all versions live here)
│   └── wrapper/                      # Gradle 9.1.0 wrapper
├── docs/                             # Markdown: wiki/, plans/, bugs/, qa/, defense/
├── .planning/                        # GSD planning artifacts (phases, codebase maps)
├── graphify-out/                     # Knowledge graph (graph.json, GRAPH_REPORT.md)
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
└── CLAUDE.md
```

Source tree under `app/src/main/java/`:

```
app/src/main/java/
├── com/example/stismartlib/          # Application, MainActivity, theme
│   ├── STIOrmocLibraryApp.kt         # Application subclass, builds repository
│   ├── MainActivity.kt               # Splash gate, start route, setContent
│   └── ui/theme/                     # Color.kt, Theme.kt, Type.kt, ThemeMode.kt
├── navigation/                       # Top-level routes (Screen.kt, NavGraph.kt)
├── auth/                             # Login, activation, forgot password
├── dashboard/                        # Signed-in shell and all feature screens
│   ├── DashboardScreen.kt            # Inner NavHost, drawer, bottom bar
│   ├── DashboardRoute.kt             # Inner route constants
│   ├── PushOpenEffect.kt             # Consumes push tap -> Notifications
│   ├── overview/                     # Home (DashboardOverviewScreen, LibraryPulseCards, PushOptInCard)
│   ├── catalog/                      # Book catalogue, detail, cart, copy details
│   ├── research/                     # Research catalogue and detail
│   ├── borrow/                       # BorrowProcessScreen
│   ├── history/                      # Borrowing history, in-library use, renew dialog
│   ├── reserve/                      # ReserveBookScreen
│   ├── mybooks/                      # MyBooksScreen
│   ├── printing/                     # PrintingServiceScreen, PrintingHistoryScreen
│   ├── qr/                           # AttendanceScreen (QR pass)
│   ├── notifications/                # NotificationsScreen, NotificationRoute
│   ├── account/                      # Profile, Fines, Clearance, PhoneNotificationsRow
│   ├── floorplan/                    # FloorPlanScreen (also BookLocation deep link)
│   ├── schedule/                     # LibraryScheduleViews (embedded section, no route)
│   ├── search/                       # GlobalSearchScreen, SearchPredictions
│   └── components/                   # Shared dashboard pieces (DashboardComponents, CatalogView*)
├── components/                       # Shared Compose building blocks (Portal*, Elms*, AppDialog)
├── data/                             # Repository facade, feature repositories, pure logic
│   └── models/                       # LibraryModels.kt, UserType.kt
├── network/                          # Retrofit/OkHttp, API interfaces, DTOs
│   └── dto/                          # AuthDtos, LibraryDtos, PrintingDtos, ProfileDtos, ...
├── push/                             # FCM service, notifier, policy, preferences, navigation
├── session/                          # Encrypted session store, idle tracker
└── ui/                               # Cross-cutting UI helpers
    ├── feedback/                     # UserFacingErrors.kt
    ├── format/                       # LibraryDates.kt
    ├── files/                        # PdfShare.kt (FileProvider sharing)
    ├── preview/                      # PreviewScaffold.kt, ScreenPreviews.kt
    └── splash/                       # SplashScreen.kt
```

## Directory Purposes

**`app/src/main/java/com/example/stismartlib/`:**
- Purpose: application bootstrap and theme.
- Contains: `STIOrmocLibraryApp.kt`, `MainActivity.kt`, `ui/theme/*`.
- Key files: `MainActivity.kt` (start route), `ui/theme/Theme.kt` (`STIOrmocLibraryTheme`), `ui/theme/Color.kt` (brand colours; do not add raw colours in screens).

**`app/src/main/java/navigation/`:**
- Purpose: top-level routes.
- Key files: `Screen.kt` (`login`, `activate_account`, `forgot_password`, `dashboard/{userType}`), `NavGraph.kt` (`AppNavGraph`).

**`app/src/main/java/dashboard/`:**
- Purpose: everything reached after sign-in.
- Key files: `DashboardScreen.kt` (shell), `DashboardRoute.kt` (inner routes), `drawerItems` inside `DashboardScreen.kt`.
- Subfolders map to features; see the table in "Where to Add New Code".

**`app/src/main/java/auth/`:**
- Purpose: signed-out screens and their pure validators.
- Key files: `LoginScreen.kt`, `LoginCodeStep.kt`, `LoginRules.kt`, `ActivateAccountScreen.kt`, `ForgotPasswordScreen.kt`. The `UserType` enum is in `data/models/UserType.kt`.

**`app/src/main/java/components/`:**
- Purpose: shared visual building blocks used by many screens.
- Key files: `PortalScreen.kt`, `PortalUi.kt`, `AppDialog.kt`, `ElmsPullRefresh.kt`, `LoadMoreFooter.kt`, `DetailLoad.kt`.

**`app/src/main/java/data/`:**
- Purpose: state and server access.
- Key files: `LibraryRepository.kt` (facade), `AuthSessionRepository.kt`, `ProfileRepository.kt`, `CatalogRepository.kt`, `DashboardListsRepository.kt`, `PrintingRepository.kt`, `PushRepository.kt`, `RepositoryHelpers.kt`, `RepositoryProvider.kt`.
- Pure logic (unit-tested, no Android dependency): `Paging.kt`, `CartSync.kt`, `CartLimit.kt`, `CopyDetails.kt`, `MyBooks.kt`, `DashboardSummary.kt`, `ClearanceSchedule.kt`, `LibrarySchedule.kt`, `FloorPlanData.kt`, `LoginFlow.kt`.

**`app/src/main/java/network/`:**
- Purpose: HTTP.
- Key files: `ApiClient.kt`, `LibraryApi.kt` (main Retrofit interface), `FloorPlanApi.kt`, `RefreshInterceptor.kt`, `ApiConfig.kt`, `ApiException.kt`, `SessionErrors.kt`.

**`app/src/main/java/push/`:**
- Purpose: Firebase Cloud Messaging.
- Key files: `LibraryMessagingService.kt` (FCM entry), `PushClient.kt` (device registration calls), `PushNotifier.kt` (tray notifications), `PushPolicy.kt`, `PushPreferences.kt`, `PushMessage.kt`, `PushNavigation.kt`.

**`app/src/main/java/session/`:**
- Purpose: token and identity persistence.
- Key files: `SessionStore.kt` (encrypted prefs, `smartlib_session`), `SessionActivityTracker.kt`, `InMemorySessionStorage.kt`.

**`app/src/main/java/ui/`:**
- Purpose: cross-cutting UI helpers that are not screens.
- Key files: `feedback/UserFacingErrors.kt` (`userFacingMessage`), `format/LibraryDates.kt`, `files/PdfShare.kt`, `preview/PreviewScaffold.kt`, `splash/SplashScreen.kt`.

**`app/src/test/java/com/example/stismartlib/`:**
- Purpose: JVM unit tests for pure logic and review fixes (for example `LoginRulesTest.kt`, `ReviewFixesTest.kt`).

**`app/src/androidTest/java/`:**
- Purpose: instrumented tests (Espresso, Compose UI test, MockWebServer).

**`docs/`:**
- Purpose: project documentation. `docs/wiki/architecture.md` and `docs/wiki/screens.md` are the human-written counterparts of this map.
- Generated: No. Committed: Yes (some `docs/qa/` and `docs/defense/` are untracked working files).

**`.planning/codebase/`:**
- Purpose: these mapper documents.
- Generated: Yes (by `/gsd-map-codebase`). Committed: Yes.

**`graphify-out/`:**
- Purpose: knowledge graph. Generated: Yes. Committed: Yes, `graph.json` is rewritten whole on rebuild and large diffs are expected.

## Key File Locations

**Entry Points:**
- `app/src/main/java/com/example/stismartlib/MainActivity.kt`: launcher activity.
- `app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt`: `Application`.
- `app/src/main/java/push/LibraryMessagingService.kt`: FCM service.

**Configuration:**
- `gradle/libs.versions.toml`: all dependency versions.
- `app/build.gradle.kts`: `API_BASE_URL` BuildConfig field and build types.
- `app/src/main/res/xml/network_security_config.xml`: cleartext policy.
- `app/src/main/res/xml/file_paths.xml`: FileProvider paths.

**Core Logic:**
- `app/src/main/java/data/LibraryRepository.kt`: facade.
- `app/src/main/java/network/ApiClient.kt`: HTTP client.

**Testing:**
- `app/src/test/java/com/example/stismartlib/`: unit tests.
- `app/src/androidTest/java/`: instrumented tests.

## Naming Conventions

**Files:**
- Screens: `<Feature>Screen.kt` (for example `BookCartScreen.kt`, `FinesScreen.kt`). Route helpers live in `navigation/` and `dashboard/DashboardRoute.kt`.
- Repositories: `<Area>Repository.kt` (for example `PrintingRepository.kt`).
- Pure logic: domain nouns or helpers (`CartSync.kt`, `Paging.kt`, `LoginRules.kt`).
- DTOs: `<Area>Dtos.kt` under `network/dto/`, classes named `<Thing>Dto`.

**Directories:**
- Lowercase, feature-named (`dashboard/printing/`, `dashboard/qr/`).

**Packages:**
- Root `com.example.stismartlib`. Non-UI packages (`data`, `network`, `session`, `navigation`, `push`) sit directly under the root.
- UI packages are nested under `ui.` in the declaration (for example `auth/` declares `com.example.stismartlib.ui.auth`). Keep this mapping when adding a file.

**Compose components:**
- `Elms*` for the newer system (`ElmsBanner`, `ElmsEmptyState`). `Portal*` for buttons and fields (`PortalButton`, `PortalField`). Use the existing component first.

## Where to Add New Code

**New user screen (student or faculty):**
- Implementation: `app/src/main/java/dashboard/<feature>/<Feature>Screen.kt`, with `@Preview` added to `app/src/main/java/ui/preview/ScreenPreviews.kt`.
- Route: add a constant to `app/src/main/java/dashboard/DashboardRoute.kt` and a `composable(...)` in `DashboardScreen.kt`. Add a drawer or bottom-bar entry in `drawerItems` if it needs navigation.
- Tests: pure logic in `app/src/test/java/com/example/stismartlib/`.
- Also update the mapping table in `ARCHITECTURE.md` ("User screens vs web portal pages").

**New server call for an existing feature:**
- Add to the matching feature repository (`data/<Area>Repository.kt`). Expose on `LibraryRepository` only if a screen needs it.
- Add the endpoint to `network/LibraryApi.kt` and DTOs to `network/dto/<Area>Dtos.kt`.

**New feature area:**
- Create `data/<Area>Repository.kt`, add `internal val` on `LibraryRepository` (`LibraryRepository.kt`, around lines 51-56), and pass `auth` to it.

**Pure logic (validation, paging, schedules):**
- `app/src/main/java/data/<Domain>.kt` with a unit test. Keep it free of Android imports.

**Shared UI component:**
- `app/src/main/java/components/`, or `dashboard/components/` if only dashboard screens use it.

**Utilities:**
- Platform helpers: `app/src/main/java/ui/` (`format/`, `files/`, `feedback/`).

**Dependencies:**
- Add the version to `gradle/libs.versions.toml`, then reference via `libs.*` in `app/build.gradle.kts`.

## Special Directories

**`app/build/`:**
- Generated: Yes. Committed: No (git-ignored).

**`.gradle/`, `.idea/caches`:**
- Generated: Yes. Committed: No.

**`local.properties`:**
- Holds the SDK path. Generated: Yes. Committed: No.

**`.planning/phases/`:**
- GSD phase artifacts (plans, context, research). Committed: Yes, with some untracked working directories.

**`ponytail/`, `.cursor/`, `.handoff/`:**
- Untracked local tooling directories. Not part of the app.

---

*Structure analysis: 2026-12-09*
