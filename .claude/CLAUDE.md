<!-- GSD:project-start source:PROJECT.md -->

## Project

**STI ILMS Mobile (STI Ormoc Library app)**

The Android app that students and faculty of STI Ormoc use to work with the school library. It talks to the `sti-ormoc-smart-library` web API: sign-in, the catalog, the cart and borrowing, reservations, fines, print requests, clearance and profile. Feature parity with the web portal is done. This milestone turns the app into a stable, hardened, signed release APK with a codebase that is safe to keep building on.

**Core Value:** A student can sign in, see their own library data and borrow books reliably, with one account's data never leaking to another and the session token never left unprotected.

### Constraints

- **Backend**: Production API only, no staging. Changes must work against the deployed server — the app can't change server contracts
- **Architecture**: The repository split keeps the `LibraryRepository` facade so screens don't all change at once — limits regression risk
- **Compatibility**: minSdk 26 stays; session restore must be re-tested on API 26+ after the crypto upgrade
- **Security**: No secrets in git (signing keystore, passwords); no student personal data in logs, docs or the vault
- **Testing**: Each change keeps the 104 existing unit tests green; new logic gets a test in the same change

<!-- GSD:project-end -->

<!-- GSD:stack-start source:codebase/STACK.md -->

## Technology Stack

## Languages

- Kotlin 2.0.21 (`gradle/libs.versions.toml`, `[versions] kotlin`) - all app code under `app/src/main/java/` (packages `auth`, `dashboard`, `data`, `network`, `session`, `navigation`, `ui`, `components`, `com/example/stismartlib`)
- XML - Android manifest, resources and themes under `app/src/main/AndroidManifest.xml` and `app/src/main/res/`, including `app/src/main/res/xml/network_security_config.xml`, `file_paths.xml`, `data_extraction_rules.xml`, `backup_rules.xml`
- Kotlin DSL - Gradle build scripts `build.gradle.kts`, `settings.gradle.kts`, `app/build.gradle.kts`
- Markdown - project documentation in `docs/` (`docs/wiki/*.md`, `docs/plans/`, `docs/bugs/`, `docs/qa/`)

## Runtime

- Android application, single module `:app` (`settings.gradle.kts`, `include(":app")`)
- `minSdk` 26, `targetSdk` 36, `compileSdk` 36 (`app/build.gradle.kts`, `defaultConfig`)
- `applicationId` / `namespace`: `com.example.stismartlib`
- Bytecode/source level: Java 11 (`compileOptions` in `app/build.gradle.kts`); Kotlin JVM target follows AGP defaults
- `versionCode` 1, `versionName` "1.0"
- Gradle 9.1.0 via wrapper (`gradle/wrapper/gradle-wrapper.properties`, `distributionUrl` for gradle-9.1.0-bin.zip, `validateDistributionUrl=true`)
- Android Gradle Plugin 9.0.1 (`libs.versions.toml`, `[versions] agp`)
- Version catalog: `gradle/libs.versions.toml` (all dependency versions pinned here)
- Repositories: `google()` and `mavenCentral()` in `settings.gradle.kts` (`dependencyResolutionManagement`, `FAIL_ON_PROJECT_REPOS`); `gradlePluginPortal()` for plugins
- Lockfile: Not detected (no `gradle.lockfile` or dependency-locking config)
- Gradle properties (`gradle.properties`): `-Xmx4g -XX:MaxMetaspaceSize=512m`, `org.gradle.parallel=true`, `org.gradle.daemon=true`, `org.gradle.configureondemand=true`
- `local.properties` is present locally (SDK location, git-ignored); its contents are not recorded here

## Frameworks

- Jetpack Compose (UI toolkit) - via Compose BOM `androidx.compose:compose-bom` 2024.09.00; modules `ui`, `ui-graphics`, `runtime`, `runtime-saveable`, `ui-tooling-preview`. Compose compiler applied through the Kotlin plugin `org.jetbrains.kotlin.plugin.compose` 2.0.21 (`buildFeatures { compose = true }`)
- Material 3 - `androidx.compose.material3:material3` (BOM-managed) plus `androidx.compose.material:material-icons-extended` (declared directly in `app/build.gradle.kts`)
- Navigation Compose 2.8.9 - `androidx.navigation:navigation-compose`; routes in `app/src/main/java/navigation/Screen.kt`
- Activity Compose 1.13.0 and Activity KTX 1.9.3 - `setContent`, `ActivityResultContracts` (used for the profile photo picker)
- Lifecycle runtime KTX and LiveData KTX 2.6.1 - lifecycle integration
- Core SplashScreen 1.0.1 - `androidx.core:core-splashscreen`; splash in `app/src/main/java/ui/splash/`
- AndroidX Core KTX 1.17.0
- JUnit 4.13.2 - unit tests in `app/src/test/java/` (for example `UserTypeTest`, `ApiConfigTest` referenced in `docs/wiki/`)
- AndroidX Test JUnit 1.3.0 and Espresso Core 3.7.0 - instrumentation tests in `app/src/androidTest/java/`
- Compose UI test: `androidx.compose.ui:ui-test-junit4` and `ui-test-manifest` (BOM-managed)
- Test runner: `androidx.test.runner.AndroidJUnitRunner` (`defaultConfig.testInstrumentationRunner`)
- No Robolectric, MockK or Turbine declared
- Android Gradle Plugin 9.0.1 (`com.android.application`)
- Kotlin Compose compiler plugin 2.0.21 (`org.jetbrains.kotlin.plugin.compose`)
- ProGuard/R8 config: `app/proguard-rules.pro`; release build has `isMinifyEnabled = false` and uses `proguard-android-optimize.txt` (`app/build.gradle.kts`)
- `buildConfig = true` generates `BuildConfig` used for `API_BASE_URL`

## Key Dependencies

- `com.squareup.retrofit2:retrofit` 2.11.0 and `converter-gson` 2.11.0 - HTTP API client, interfaces in `app/src/main/java/network/LibraryApi.kt` and `network/FloorPlanApi.kt`; built in `app/src/main/java/network/ApiClient.kt`
- `com.squareup.okhttp3:okhttp` 4.12.0 and `logging-interceptor` 4.12.0 - HTTP transport, auth header interceptor and BASIC logging in `network/ApiClient.kt`; also used for multipart uploads in `app/src/main/java/data/LibraryRepository.kt`
- Gson (transitive via `converter-gson`) - JSON (de)serialization; DTOs in `app/src/main/java/network/dto/`
- `org.jetbrains.kotlinx:kotlinx-coroutines-android` 1.9.0 - async work and repository suspend functions
- `androidx.security:security-crypto` 1.1.0-alpha06 - `EncryptedSharedPreferences` and `MasterKey` (AES256_GCM) for the session token in `app/src/main/java/session/SessionStore.kt`
- `io.coil-kt:coil-compose` 2.7.0 and `coil-svg` 2.7.0 - image loading (`AsyncImage`) and SVG decoding (`SvgDecoder` in `app/src/main/java/dashboard/catalog/CopyDetailsSection.kt`)
- `com.composables:icons-lucide-cmp` 2.2.1 - Lucide icon set (`com.composables.icons.lucide.*`) used across `auth/` and `dashboard/` screens
- `androidx.camera` 1.4.0 (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`) and `com.google.mlkit:barcode-scanning` 17.2.0 - declared in `app/build.gradle.kts` and `gradle/libs.versions.toml`, but no source usage was found under `app/src/main/java/`. The `CAMERA` permission is also declared in `app/src/main/AndroidManifest.xml`. See INTEGRATIONS.md, "Not integrated".
- `androidx.core:core-ktx`, `androidx.activity:activity-ktx` - platform helpers, including `FileProvider` (`androidx.core.content.FileProvider`) declared in the manifest with `res/xml/file_paths.xml`, used for sharing PDFs (`app/src/main/java/ui/files/PdfShare.kt`)
- Android Photo Picker (`ActivityResultContracts.PickVisualMedia`) used by `app/src/main/java/dashboard/account/ProfileScreen.kt` for avatar selection (no runtime camera permission needed)

## Configuration

- No `.env` files or runtime environment-variable loader in the project. Configuration is compile-time through Gradle
- Backend base URL is a `BuildConfig` field `API_BASE_URL` declared in `app/build.gradle.kts` for `defaultConfig`, `debug` and `release`. It currently points at the hosted web app (value recorded in `docs/wiki/networking-and-api.md`). Read through `app/src/main/java/network/ApiConfig.kt`
- Session secrets (bearer token, account id, school id, role) are stored at runtime in encrypted SharedPreferences `smartlib_session` (`session/SessionStore.kt`), falling back to plain prefs `smartlib_session_fallback` if encryption fails
- Cleartext HTTP is blocked by default; allowed only for `10.0.2.2`, `localhost` and `127.0.0.1` (`app/src/main/res/xml/network_security_config.xml`)
- Backup rules: `app/src/main/res/xml/backup_rules.xml` and `data_extraction_rules.xml` (`allowBackup="true"` in the manifest)
- Git ignores `/local.properties`, `/build`, `.gradle`, `.idea/caches`, `graphify-out/` (`.gitignore`)
- `build.gradle.kts` (root): declares plugins `android.application` and `kotlin.compose` with `apply false`
- `settings.gradle.kts`: project name "STI College Ormoc Integrated Library Management System", repository configuration
- `app/build.gradle.kts`: SDK levels, build types, dependencies, BuildConfig fields
- `gradle/libs.versions.toml`: version catalog
- `gradle.properties`: JVM and daemon settings
- `gradle/wrapper/gradle-wrapper.properties`: Gradle distribution
- `app/proguard-rules.pro`: R8 rules (minify disabled in release)

## Platform Requirements

- Android Studio with AGP 9.0.1 support, JDK capable of Java 11 source/target
- Gradle wrapper (`gradlew`, `gradlew.bat`) provides Gradle 9.1.0
- Android SDK with platform 36 installed
- Build and test steps: `docs/wiki/build-and-testing.md`
- Distributed as an Android APK/AAB; `applicationId` `com.example.stismartlib`, `versionCode` 1
- Runs on Android 8.0 (API 26) and later
- Talks to the hosted backend over HTTPS (see INTEGRATIONS.md)

<!-- GSD:stack-end -->

<!-- GSD:conventions-start source:CONVENTIONS.md -->

## Conventions

## Naming Patterns

- One primary concept per file, named in PascalCase after it: `app/src/main/java/auth/LoginScreen.kt`, `app/src/main/java/dashboard/catalog/BookDetailScreen.kt`.
- Non-screen Kotlin files use PascalCase nouns or small lowercase-free helper names: `app/src/main/java/data/CartSync.kt`, `app/src/main/java/data/Paging.kt`, `app/src/main/java/auth/LoginRules.kt`.
- Pure logic lives in top-level functions in files named for the domain, not in classes: `app/src/main/java/data/ClearanceSchedule.kt`, `app/src/main/java/data/LibrarySchedule.kt`.
- Screens are named `<Feature>Screen.kt`; their route/nav helpers live in `app/src/main/java/navigation/` (`Screen.kt`, `NavGraph.kt`).
- DTOs are named `<Thing>Dto` and grouped by server area under `app/src/main/java/network/dto/` (`AuthDtos.kt`, `PrintingDtos.kt`, `ClearanceDtos.kt`).
- Root is `com.example.stismartlib`. Package names mirror the directory tree under `app/src/main/java/`, but UI packages are nested under `ui.`: `auth/` declares `com.example.stismartlib.ui.auth`, `dashboard/catalog/` declares `com.example.stismartlib.ui.dashboard.catalog`, and `components/` declares `com.example.stismartlib.ui.components`.
- Non-UI packages (`data`, `network`, `session`, `navigation`) sit directly under the root.
- Keep this mapping when adding a file. Tests import the `ui.*` package names (see `app/src/test/java/com/example/stismartlib/LoginRulesTest.kt`).
- Composables are PascalCase and return `Unit`: `LoginScreen(...)` in `app/src/main/java/auth/LoginScreen.kt`, `ElmsBanner(...)` in `app/src/main/java/components/PortalUi.kt`.
- Shared Compose components use one of two prefixes. `Elms*` covers the newer system (`ElmsBanner`, `ElmsEmptyState`, `ElmsLoadingBlock`, `ElmsSectionCard`, `ElmsListRow`, `ElmsPillTab`, `ElmsCountBadge`, `ElmsPullRefresh`). `Portal*` covers buttons and fields (`PortalButton`, `PortalField`, `PortalScreen`, `PortalUi.kt`). Use the existing component before adding a new one.
- Pure helpers are camelCase verbs or predicates: `loginSchoolIdError`, `normalizeSchoolId`, `isValidLoginCode`, `newPasswordError`, `cartAfterSync`, `fetchPages`, `newItems`, `sanitizeUserMessage`, `resolveErrorCode`.
- Validation helpers return `String?` (null means valid) rather than throwing: `loginSchoolIdError("...") == null` means accepted (`app/src/main/java/auth/LoginRules.kt`).
- camelCase for locals and properties. Booleans use `is`/`has`/`can` prefixes: `isLoading`, `isProfileSaving`, `isAvatarUploading`, `hasMore`, `isClearanceLoading`.
- Repository UI state is exposed as public `var ... by mutableStateOf(...)` on `LibraryRepository` (`app/src/main/java/data/LibraryRepository.kt`, lines 90–170). Error fields end in `Error` or `lastError`: `profileActionError`, `printActionError`, `clearanceError`, `myBooksError`.
- Constants are `UPPER_SNAKE_CASE` for error codes and status strings (`SESSION_EXPIRED`, `INVALID_CREDENTIALS`, `ACCOUNT_DEACTIVATED`) defined in `app/src/main/java/network/SessionErrors.kt`. Compile-time config uses `API_BASE_URL` via `BuildConfig`.
- Enum-like UI tones and modes are nested enums: `ElmsBannerTone.Error`, `ThemeMode` (Light / Dark / System), `AppDialogType` (`INFO`, `SUCCESS`, `CONFIRM`, `LOGOUT`, ...) in `app/src/main/java/components/AppDialog.kt`.
- Data transfer objects are `data class` with nullable fields and defaults so partial server payloads still parse: `BorrowingHistoryDataDto` in `app/src/main/java/network/dto/LibraryDtos.kt` uses `val summary: BorrowingSummaryDto? = null`.
- Domain models live in `app/src/main/java/data/models/LibraryModels.kt` and in the feature files under `app/src/main/java/data/`.
- Sealed/object types are used for variants (118 `object`/`sealed`/`data class` declarations across `app/src/main`).

## Code Style

- Android Studio / IntelliJ default Kotlin style: 4-space indent, trailing commas in multi-line parameter lists (most files), and Compose modifiers as the first optional parameter.
- No `.editorconfig`, ktlint, or Spotless config is committed. Follow the existing files.
- Named arguments are used for multi-parameter calls, especially for component configuration (`ElmsBanner(message = ..., tone = ...)`).
- No lint or static-analysis config is committed beyond the Android Gradle defaults (`app/build.gradle.kts`).
- Compiler: Kotlin 2.0.21 with the Compose compiler plugin (`alias(libs.plugins.kotlin.compose)`). Java/JVM target 11.
- All versions come from the version catalog `gradle/libs.versions.toml`. Add new libraries there and reference them with `libs.*` aliases in `app/build.gradle.kts`. Do not hard-code versions in `app/build.gradle.kts`, except the one `material-icons-extended` coordinate with no version ref.

## Import Organization

- None. Kotlin imports are fully qualified.

## Error Handling

- All API calls return an `ApiEnvelope<T>` and are unwrapped by `ApiClient.unwrap(...)` (`app/src/main/java/network/ApiClient.kt`, around line 74). `unwrap` either returns `data` or throws `ApiException`.
- `ApiException` (`app/src/main/java/network/ApiException.kt`) carries `message`, `code` (default `REQUEST_FAILED`), `fieldErrors: Map<String, String>`, and `httpStatus`.
- Server messages pass through `sanitizeUserMessage`. Anything that looks internal (contains `exception`, `stack`, `sql`, `at com.`, `traceback`, `{`, `</`) is dropped and replaced with a status-based default.
- Session-ending codes (`SESSION_EXPIRED`, `ACCOUNT_DEACTIVATED`, `JWT_INVALID`, and others) clear the stored session and notify the repository on non-sign-in requests.
- Screens call `userFacingMessage(error, fallback)` from `app/src/main/java/ui/feedback/UserFacingErrors.kt`. Do not show raw `ApiException.message` strings in UI.
- `IOException` maps to the offline copy. Anything unknown maps to the caller's `fallback`.
- Forms catch `ApiException`, show an `ElmsBanner`, and map `fieldErrors` onto fields by API key (`school_id`, `password`, `email`).
- Background loads use `runCatching { ... }` and surface failure through a `*Error` state field on the repository. Example: `profileActionError`, `clearanceError` in `app/src/main/java/data/LibraryRepository.kt`. `runCatching` appears 29 times in `app/src/main`.
- One-off detail-screen actions report success or failure with `Toast`.
- Throw `ApiException` for local failures too (empty cart, missing token, invalid id). There are 32 `throw ApiException` sites.
- Prefer `?.`, `?:`, and `takeIf`. The non-null assertion `!!` is rare (6 uses across `app/src/main`); do not add new ones.
- Coroutine code must rethrow `CancellationException`. Tests in `app/src/test/java/com/example/stismartlib/ReviewFixesTest.kt` enforce this (`cancellationStillPropagates`).

## Logging

## Comments

- Comment the *why* that the code cannot show. Examples: `// Saved across rotation and process death: the ID and code step, never the password.` in `app/src/main/java/auth/LoginScreen.kt` and the server-parity notes in `app/src/test/java/com/example/stismartlib/LoginRulesTest.kt`.
- Test cases document server rules with inline comments (`// 36 two-byte characters = 72 bytes is fine; 37 is 74 bytes.`).
- There are no TODO or FIXME markers in `app/src/main` or `app/src/test` today.
- Use `/** ... */` on public helpers whose behavior is not obvious. Examples: `PageCursor` and `fetchPages` in `app/src/main/java/data/Paging.kt`.
- Do not write KDoc that restates the signature.

## Function Design

- Composables take `modifier: Modifier = Modifier` as the first optional parameter when they emit UI. Most reusable components follow this (`ElmsBanner`).
- Screen entry points take `navController: NavHostController` and read state from `rememberLibraryRepository()` (`LocalLibraryRepository`), not from constructor arguments.
- Preview hooks are optional parameters with defaults (`previewChallenge: LoginChallenge? = null` on `LoginScreen`).
- Pure validation returns `String?` (null for valid). Parsers return nullable DTOs or sealed results.
- Paging helpers return `Pair<List<T>, PageCursor>`.

## State and Composition

- Screen-local form state uses `rememberSaveable { mutableStateOf(...) }` (7 files use `rememberSaveable`). Secrets are never saved; `LoginScreen` saves the school ID and code step only.
- Shared app state lives on `LibraryRepository` as `mutableStateOf` properties, obtained via `rememberLibraryRepository()` (`app/src/main/java/data/RepositoryProvider.kt`). There are no ViewModels in the project.
- Coroutines run through `rememberCoroutineScope()` in screens and `withContext(Dispatchers.IO)` in repository methods (`LibraryRepository.refreshStudentData`).
- Theme: `STIOrmocLibraryTheme(darkTheme)` in `app/src/main/java/com/example/stismartlib/ui/theme/Theme.kt`. Use `MaterialTheme.colorScheme` tokens, not raw hex colors, in new screens.

## Module Design

## Previews

- Every screen should have a `@Preview` (60 preview annotations in `app/src/main`). Previews run against `PreviewApp(userType, seedSampleData, darkTheme)` in `app/src/main/java/ui/preview/PreviewScaffold.kt`, which provides an in-memory `LibraryRepository` with sample data.
- Add new previews to `app/src/main/java/ui/preview/ScreenPreviews.kt` to keep them in one place.

## Resources

- Colours and theme tokens: `app/src/main/java/com/example/stismartlib/ui/theme/Color.kt`. Brand blue is `#0B5EA2` (`StiBrandBlue`). Do not add new raw colours in screens.
- Icons: Lucide (`com.composables:icons-lucide-cmp`) and Material extended. Prefer Lucide for new icons to match the existing screens.
- String resources exist in `app/src/main/res/values/strings.xml`, but most screen copy is in Kotlin. New user-facing copy should follow the existing pattern in `ui/feedback/UserFacingErrors.kt` unless it is shared with XML.

## Git and Commit Style

- Conventional-commit prefixes are used in recent history: `feat:`, `fix(auth):`, `fix:`. See `git log` (for example `652dd78 fix(auth): simplify sign-in screen wording`).

<!-- GSD:conventions-end -->

<!-- GSD:architecture-start source:ARCHITECTURE.md -->

## Architecture

## System Overview

```text

```

## Pattern Overview

- One Gradle module, `:app` (`settings.gradle.kts`, `app/build.gradle.kts`). `namespace` and `applicationId` are `com.example.stismartlib`.
- The repository is created once in `STIOrmocLibraryApp.onCreate()` (`app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt`) and lives for the process. No `ViewModel` class exists anywhere under `app/src/main/java` (verified by search).
- Screens read repository state directly through `mutableStateOf` / `mutableStateListOf` properties. Recomposition is driven by Compose snapshot state, not by Flows or LiveData.
- Screens hold only transient UI state (`remember { mutableStateOf(...) }`) and call `suspend` repository functions from `rememberCoroutineScope()` or `LaunchedEffect`.
- Server-driven data with no disk cache. Lists are replaced wholesale on load; only the JWT and basic identity persist.
- The UI shell is chosen by role: staff go to `StaffHomeScreen`; students and faculty go to `DashboardScreen`.

## Layers

- Purpose: Create the session store, configure the API client, and build the single repository.
- Location: `app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt`, `app/src/main/java/com/example/stismartlib/MainActivity.kt`
- Contains: `Application` subclass with a companion `instance`; `ComponentActivity` that owns splash gating and `setContent`.
- Depends on: `session/SessionStore`, `network/ApiClient`, `data/LibraryRepository`
- Used by: Android framework only.
- Purpose: Route between top-level shells and, inside the dashboard, between feature screens.
- Location: `app/src/main/java/navigation/NavGraph.kt` (top level, `AppNavGraph`), `app/src/main/java/navigation/Screen.kt` (route constants), `app/src/main/java/dashboard/DashboardRoute.kt` (inner routes), `app/src/main/java/dashboard/DashboardScreen.kt` (inner `NavHost`, drawer, bottom bar).
- Contains: `composable(...)` declarations, `NavHost`, route strings.
- Depends on: Screen composables.
- Used by: `MainActivity`.
- Purpose: Render each feature and collect user input.
- Location: `app/src/main/java/auth/`, `app/src/main/java/dashboard/**`, `app/src/main/java/components/`, `app/src/main/java/dashboard/components/`
- Contains: `@Composable` screens plus file-local helpers. Shared building blocks are `PortalScreen`, `PortalUi`, `PortalButton`, `ElmsBanner`, `SectionCard`, `AppDialog`, `ElmsPullRefresh`, `LoadMoreFooter`, `DetailLoad`.
- Depends on: `LibraryRepository` (via `rememberLibraryRepository()`), `ui/feedback`, `ui/format`, the theme in `com/example/stismartlib/ui/theme/`.
- Used by: navigation layer.
- Purpose: Own every remote call, the in-memory cache, pagination cursors, cart sync, and error text for the UI.
- Location: `app/src/main/java/data/LibraryRepository.kt` (about 1,390 lines, one class), with supporting pure-logic files in `app/src/main/java/data/`.
- Contains: `class LibraryRepository(sessionStore)` with observable properties such as `session`, `books`, `booksCursor`, `dashboardSummary`, `profile`, `attendancePass`, `catalogViewer`; methods like `restoreSession()`, `login()`, `refreshStudentData()`, `loadBooks()`, `loadBorrowingHistory()`, `loadFines()`, `loadNotifications()`, `onServerSessionEnded()`, `logout()`, `setUserType()`.
- Depends on: `network/ApiClient.api`, `network/ApiClient.floorPlanApi`, `session/SessionStore`, `data/models/LibraryModels.kt`, `network/dto/*`.
- Used by: every screen through `rememberLibraryRepository()`.
- Purpose: Logic that unit tests can exercise directly.
- Location: `app/src/main/java/data/` - `LoginFlow.kt` (`interpretLoginData`), `Paging.kt` (`PageCursor`, `fetchPages`, `newItems`), `CartSync.kt`, `CartLimit.kt`, `CopyDetails.kt`, `MyBooks.kt`, `DashboardSummary.kt`, `ClearanceSchedule.kt`, `LibrarySchedule.kt`, `FloorPlanData.kt`.
- Used by: `LibraryRepository` and the test suite under `app/src/test/java/com/example/stismartlib/`.
- Purpose: Turn HTTP into typed results and map failures to app exceptions.
- Location: `app/src/main/java/network/`
- Contains: `ApiClient` (singleton, Retrofit, OkHttp with an auth interceptor, Gson), `LibraryApi` (main Retrofit interface), `FloorPlanApi` (floor-plan endpoints), `ApiConfig` (base URL), `ApiException`, `SessionErrors`, and DTOs in `network/dto/`.
- Depends on: `session/SessionStore` (read the token via `initialize(store)`).
- Used by: `LibraryRepository` only.
- Purpose: Keep the JWT and identity across launches.
- Location: `app/src/main/java/session/SessionStore.kt`, `app/src/main/java/session/SessionActivityTracker.kt`
- Contains: `SessionStore` backed by `EncryptedSharedPreferences` (`androidx.security:security-crypto`), with `getToken()`, `save(...)`, `updateToken(...)`, `clear()`, `userType()`.
- Used by: `STIOrmocLibraryApp`, `ApiClient`, `LibraryRepository`.

## Data Flow

### Cold start and session restore

### Typical screen read or write

### Dashboard entry

### Session expiry

- Global, process-wide state lives on `LibraryRepository`. Examples: `session`, `sessionEndReason`, `isLoading`, `lastError`, `booksCursor`, `dashboardSummary`.
- Per-screen state is local `remember` state. Examples: form fields, dialog visibility.
- Persistence beyond the process is limited to `SessionStore` (token and identity). Cart and list data are refetched.

## Key Abstractions

- Purpose: Single source of truth for the app. It is also the state holder.
- Examples: `app/src/main/java/data/LibraryRepository.kt`
- Pattern: Repository plus observable state, no ViewModel. Accessed through `LocalLibraryRepository` (`app/src/main/java/data/RepositoryProvider.kt`).
- Purpose: Remote access, unwrapping envelopes, mapping errors.
- Examples: `app/src/main/java/network/ApiClient.kt`, `app/src/main/java/network/LibraryApi.kt`, `app/src/main/java/network/FloorPlanApi.kt`
- Pattern: Singleton object with `by lazy` service instances, plus an `ApiEnvelope<T>` response wrapper.
- Purpose: Load-more pagination shared by catalogue, research, and history lists.
- Examples: `app/src/main/java/data/Paging.kt`, cursors on `LibraryRepository` (`booksCursor`, `researchCursor`, `historyCursor`)
- Pattern: Cursor value object plus a pure fetch helper that tests cover.
- Purpose: Common page scaffold and visual components.
- Examples: `app/src/main/java/components/PortalScreen.kt`, `app/src/main/java/components/PortalUi.kt`, `app/src/main/java/components/ElmsPullRefresh.kt`
- Pattern: Composable building blocks used across dashboard screens.
- Purpose: Role model that drives shell selection and drawer contents.
- Examples: `app/src/main/java/auth/UserType.kt`
- Pattern: Enum with `fromServerRole(...)`. Stored as an enum name in the nav route.

## Entry Points

- Location: `app/src/main/java/com/example/stismartlib/MainActivity.kt`
- Triggers: Launcher intent (declared in `app/src/main/AndroidManifest.xml`).
- Responsibilities: Splash gating, session restore, start-route selection, top-level composition.
- Location: `app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt`
- Triggers: Process start.
- Responsibilities: Build `SessionStore`, `ApiClient`, and `LibraryRepository`; register the session-ended callback.
- Location: `app/src/main/java/navigation/NavGraph.kt`
- Triggers: Composition from `MainActivity`.
- Responsibilities: Top-level routes: `login`, `activate_account`, `forgot_password`, `staff_home`, `dashboard/{userType}`.
- Location: `app/src/main/java/dashboard/DashboardScreen.kt`
- Triggers: `dashboard/{userType}` route.
- Responsibilities: Inner `NavHost` (start `overview`), bottom bar, drawer, logout confirmation, data refresh.

## Architectural Constraints

- **Threading:** Coroutines throughout. Network calls are `suspend` Retrofit functions. Repository state is written from coroutine contexts and read on the main thread through Compose snapshot state. No worker threads or background services are declared.
- **Global state:** `STIOrmocLibraryApp.instance` (companion `lateinit`), `ApiClient` singleton (`network/ApiClient.kt`) including mutable `onSessionEnded` callback, and the `LibraryRepository` instance created in `app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt`.
- **Circular imports:** The graph report (`graphify-out/GRAPH_REPORT.md`) reports no import cycles.
- **Single-module build:** All features compile into `:app`. There are no feature modules, so any change rebuilds the whole app.
- **Package names differ from folders:** For example, `app/src/main/java/auth/LoginScreen.kt` declares `package com.example.stismartlib.ui.auth`. Find files by name, not by package path.
- **Preview-only wiring:** `ui/preview/PreviewScaffold.kt` provides a seeded in-memory repository through the same `LocalLibraryRepository`, so screens render in `@Preview` without the network.

## Anti-Patterns

### Growing `LibraryRepository` into a god object

### Growing the repository's surface without a convention

## Error Handling

- `ApiClient.unwrap(...)` for required results and `unwrapOrNull(...)` for optional ones (`app/src/main/java/network/ApiClient.kt`).
- `userFacingMessage()` in `app/src/main/java/ui/feedback/UserFacingErrors.kt` turns technical errors into copy. `sanitizeUserMessage()` removes raw server text.
- Expired or revoked sessions are routed through `ApiClient.onSessionEnded` and `SessionErrors` (`app/src/main/java/network/SessionErrors.kt`).

## Cross-Cutting Concerns

<!-- GSD:architecture-end -->

<!-- GSD:skills-start source:skills/ -->

## Project Skills

| Skill | Description | Path |
|-------|-------------|------|
| android-design-guidelines | Material Design 3 and Android platform guidelines. Use when building Android apps with Jetpack Compose or XML layouts, implementing Material You, navigation, or accessibility. Triggers on tasks involving Android UI, Compose components, dynamic color, or Material Design compliance. | `.claude/skills/android/SKILL.md` |
| android-visual-verification | Build, install, drive, and screenshot the STI ILMS Android app on an emulator so UI changes can be visually confirmed before reporting them as done. Use after any change to a Compose screen, theme, colour, layout, or component, or when asked to check how a screen actually looks in light mode, dark mode, or at large font scale. | `.claude/skills/android-visual-verification/SKILL.md` |
| api-authentication | API authentication patterns including JWT, OAuth 2.0, API keys, and session-based auth. Covers token generation, validation, refresh strategies, security best practices, and when to use each pattern. Use when implementing API authentication, choosing auth strategy, securing endpoints, or debugging auth issues. Prevents common vulnerabilities like token theft, replay attacks, and insecure storage. | `.claude/skills/api-authentication/SKILL.md` |
| api-route-deploy-gap | Diagnose STI ILMS mobile errors like "This feature is not available right now", "Route not found", or profile/reserve 404s by checking whether the hosted API (Vercel main) mounts the route the app calls. Use when Profile, reservations, or any LibraryApi path fails after a successful login JWT, or when comparing mobile endpoints to JohnBazty/StiOrmocLibrary. | `.claude/skills/api-route-deploy-gap/SKILL.md` |
| api-security-best-practices | "Implement secure API design patterns including authentication, authorization, input validation, rate limiting, and protection against common API vulnerabilities" | `.claude/skills/api-security-best-practices/SKILL.md` |
| auto-mobile |  | `.claude/skills/auto-mobile/SKILL.md` |
| backend-dev-guidelines | Opinionated backend development standards for Node.js + Express + TypeScript microservices. Covers layered architecture, BaseController pattern, dependency injection, Prisma repositories, Zod validation, unifiedConfig, Sentry error tracking, async safety, and testing discipline. | `.claude/skills/backend-dev-guidelines/SKILL.md` |
| brainstorming | "You MUST use this before any creative work - creating features, building components, adding functionality, or modifying behavior. Explores user intent, requirements and design before implementation." | `.claude/skills/brainstorming/SKILL.md` |
| coding-standards | Universal coding standards, best practices, and patterns for TypeScript, JavaScript, React, and Node.js development. | `.claude/skills/cc-skill-coding-standards/SKILL.md` |
| code-refactoring-refactor-clean | "You are a code refactoring expert specializing in clean code principles, SOLID design patterns, and modern software engineering best practices. Analyze and refactor the provided code to improve its quality, maintainability, and performance." | `.claude/skills/code-refactoring-refactor-clean/SKILL.md` |
| reviewing-code | Review code for quality, maintainability, and correctness. Use when reviewing pull requests, evaluating code changes, or providing feedback on implementations. Focuses on API design, patterns, and actionable feedback. | `.claude/skills/code-review/SKILL.md` |
| code-review-checklist | "Comprehensive checklist for conducting thorough code reviews covering functionality, security, performance, and maintainability" | `.claude/skills/code-review-checklist/SKILL.md` |
| compose-ui-audit | Structured UI/UX review of the STI ILMS Compose screens that produces prioritised, evidence-backed findings and an implementation plan. Use when asked to improve, audit, review, polish, or find problems in the app's UI/UX, or before starting a batch of visual changes. | `.claude/skills/compose-ui-audit/SKILL.md` |
| content-research-writer | Assists in writing high-quality content by conducting research, adding citations, improving hooks, iterating on outlines, and providing real-time feedback on each section. Transforms your writing process from solo effort to collaborative partnership. | `.claude/skills/content-research-writer/SKILL.md` |
| "context-memory" | > Saves and searches past Claude Code sessions so context, decisions, and code persist across conversations. Use when user says 'remember this', 'save this session', 'recall', 'search past sessions', 'what did we discuss about', or 'find previous work on'. Do NOT use for general file storage, note-taking, or bookmark management. | `.claude/skills/context-memory/SKILL.md` |
| create-pr | ALWAYS use this skill when creating pull requests — never create a PR directly without it. Follows Sentry conventions for PR titles, descriptions, and issue references. Trigger on any create PR, open PR, submit PR, make PR, push and create PR, or prepare changes for review task. | `.claude/skills/create-pr/SKILL.md` |
| error-handling-patterns | Master error handling patterns across languages including exceptions, Result types, error propagation, and graceful degradation to build resilient applications. Use when implementing error handling, designing APIs, or improving application reliability. | `.claude/skills/error-handling-patterns/SKILL.md` |
| Ethical Hacking Methodology | This skill should be used when the user asks to "learn ethical hacking", "understand penetration testing lifecycle", "perform reconnaissance", "conduct security scanning", "exploit vulnerabilities", or "write penetration test reports". It provides comprehensive ethical hacking methodology and techniques. | `.claude/skills/ethical-hacking-methodology/SKILL.md` |
| improve-agent |  | `.claude/skills/improve-agent/SKILL.md` |
| mobile-design | Mobile-first design and engineering doctrine for iOS and Android apps. Covers touch interaction, performance, platform conventions, offline behavior, and mobile-specific decision-making. Teaches principles and constraints, not fixed layouts. Use for React Native, Flutter, or native mobile apps. | `.claude/skills/mobile-design/SKILL.md` |
| mobile-developer | Develop React Native, Flutter, or native mobile apps with modern architecture patterns. Masters cross-platform development, native integrations, offline sync, and app store optimization. Use PROACTIVELY for mobile features, cross-platform code, or app optimization. | `.claude/skills/mobile-developer/SKILL.md` |
| mobile-security-coder | Expert in secure mobile coding practices specializing in input validation, WebView security, and mobile-specific security patterns. Use PROACTIVELY for mobile security implementations or mobile security code reviews. | `.claude/skills/mobile-security-coder/SKILL.md` |
| Pentest Checklist | This skill should be used when the user asks to "plan a penetration test", "create a security assessment checklist", "prepare for penetration testing", "define pentest scope", "follow security testing best practices", or needs a structured methodology for penetration testing engagements. | `.claude/skills/pentest-checklist/SKILL.md` |
| "playwright" | "Use when the task requires automating a real browser from the terminal (navigation, form filling, snapshots, screenshots, data extraction, UI-flow debugging) via `playwright-cli` or the bundled wrapper script." | `.claude/skills/playwright/SKILL.md` |
| powershell-windows | PowerShell Windows patterns. Critical pitfalls, operator syntax, error handling. | `.claude/skills/powershell-windows/SKILL.md` |
| prompt-engineer | "Transforms user prompts into optimized prompts using frameworks (RTF, RISEN, Chain of Thought, RODES, Chain of Density, RACE, RISE, STAR, SOAP, CLEAR, GROW)" | `.claude/skills/prompt-engineer/SKILL.md` |
| reverse-engineer | Expert reverse engineer specializing in binary analysis, disassembly, decompilation, and software analysis. Masters IDA Pro, Ghidra, radare2, x64dbg, and modern RE toolchains. Handles executable analysis, library inspection, protocol extraction, and vulnerability research. Use PROACTIVELY for binary analysis, CTF challenges, security research, or understanding undocumented software. | `.claude/skills/reverse-engineer/SKILL.md` |
| Security Scanning Tools | This skill should be used when the user asks to "perform vulnerability scanning", "scan networks for open ports", "assess web application security", "scan wireless networks", "detect malware", "check cloud security", or "evaluate system compliance". It provides comprehensive guidance on security scanning tools and methodologies. | `.claude/skills/scanning-tools/SKILL.md` |
| security-auditor | Expert security auditor specializing in DevSecOps, comprehensive cybersecurity, and compliance frameworks. Masters vulnerability assessment, threat modeling, secure authentication (OAuth2/OIDC), OWASP standards, cloud security, and security automation. Handles DevSecOps integration, compliance (GDPR/HIPAA/SOC2), and incident response. Use PROACTIVELY for security audits, DevSecOps, or compliance implementation. | `.claude/skills/security-auditor-skill/SKILL.md` |
| security-scanning-security-sast | Static Application Security Testing (SAST) for code vulnerability analysis across multiple languages and frameworks | `.claude/skills/security-scanning-security-sast/SKILL.md` |
| senior-architect | Comprehensive software architecture skill for designing scalable, maintainable systems using ReactJS, NextJS, NodeJS, Express, React Native, Swift, Kotlin, Flutter, Postgres, GraphQL, Go, Python. Includes architecture diagram generation, system design patterns, tech stack decision frameworks, and dependency analysis. Use when designing system architecture, making technical decisions, creating architecture diagrams, evaluating trade-offs, or defining integration patterns. | `.claude/skills/senior-architect/SKILL.md` |
| skill-developer | Create and manage Claude Code skills following Anthropic best practices. Use when creating new skills, modifying skill-rules.json, understanding trigger patterns, working with hooks, debugging skill activation, or implementing progressive disclosure. Covers skill structure, YAML frontmatter, trigger types (keywords, intent patterns, file paths, content patterns), enforcement levels (block, suggest, warn), hook mechanisms (UserPromptSubmit, PreToolUse), session tracking, and the 500-line rule. | `.claude/skills/skill-developer/SKILL.md` |
| SQL Injection Testing | This skill should be used when the user asks to "test for SQL injection vulnerabilities", "perform SQLi attacks", "bypass authentication using SQL injection", "extract database information through injection", "detect SQL injection flaws", or "exploit database query vulnerabilities". It provides comprehensive techniques for identifying, exploiting, and understanding SQL injection attack vectors across different database systems. | `.claude/skills/sql-injection-testing/SKILL.md` |
| sti-design-system | Design tokens, shared Compose components, and UI conventions for the STI ILMS Android app (STIOrmocLibraryTheme, ElmsCyan/StiYellow tokens, Portal* and Elms* components). Use when adding or changing any screen, composable, colour, typography, spacing, or shape in this app, or when reviewing UI code for design consistency. | `.claude/skills/sti-design-system/SKILL.md` |
| stitch-ui-design | Expert guide for creating effective prompts for Google Stitch AI UI design tool. Use when user wants to design UI/UX in Stitch, create app interfaces, generate mobile/web designs, or needs help crafting Stitch prompts. Covers prompt structure, specificity techniques, iteration strategies, and design-to-code workflows for Stitch by Google. | `.claude/skills/stitch-ui-design/SKILL.md` |
| student-portal-p0 | Implement STI ILMS Student/Faculty P0 portal parity — real printing (quote/submit/cancel/history), official clearance status via GET /clearance/me, and Profile only after backend deploy. Use when working on printing service, clearance, student portal gaps, or user-side P0 from the web-vs-app comparison. | `.claude/skills/student-portal-p0/SKILL.md` |
| student-portal-p1 | Implement STI ILMS Student/Faculty P1 portal gaps — Profile post-deploy smoke, notification mark/delete, cancel pending borrow, print receipts/PDF, report lost book, shelf location text. Use when planning or building remaining user-side gaps after P0 printing/clearance. | `.claude/skills/student-portal-p1/SKILL.md` |
| threat-modeling-expert | "Expert in threat modeling methodologies, security architecture review, and risk assessment. Masters STRIDE, PASTA, attack trees, and security requirement extraction. Use for security architecture reviews, threat identification, and secure-by-design planning." | `.claude/skills/threat-modeling-expert/SKILL.md` |
| ui-ux-pro-max | "UI/UX design intelligence. 50 styles, 21 palettes, 50 font pairings, 20 charts, 9 stacks (React, Next.js, Vue, Svelte, SwiftUI, React Native, Flutter, Tailwind, shadcn/ui). Actions: plan, build, create, design, implement, review, fix, improve, optimize, enhance, refactor, check UI/UX code. Projects: website, landing page, dashboard, admin panel, e-commerce, SaaS, portfolio, blog, mobile app, .html, .tsx, .vue, .svelte. Elements: button, modal, navbar, sidebar, card, table, form, chart. Styles: glassmorphism, claymorphism, minimalism, brutalism, neumorphism, bento grid, dark mode, responsive, skeuomorphism, flat design. Topics: color palette, accessibility, animation, layout, typography, font pairing, spacing, hover, shadow, gradient. Integrations: shadcn/ui MCP for component search and examples." | `.claude/skills/ui-ux-pro-max/SKILL.md` |
| unit-testing-test-generate | Generate comprehensive, maintainable unit tests across languages with strong coverage and edge case focus. | `.claude/skills/unit-testing-test-generate/SKILL.md` |
| verification-before-completion | Use when about to claim work is complete, fixed, or passing, before committing or creating PRs - requires running verification commands and confirming output before making any success claims; evidence before assertions always | `.claude/skills/verification-before-completion/SKILL.md` |
| writing-plans | Use when you have a spec or requirements for a multi-step task, before touching code | `.claude/skills/writing-plans/SKILL.md` |
<!-- GSD:skills-end -->

<!-- GSD:workflow-start source:GSD defaults -->

## GSD Workflow Enforcement

Before using Edit, Write, or other file-changing tools, start work through a GSD command so planning artifacts and execution context stay in sync.

Use these entry points:
- `/gsd-fast` for a trivial task inline, with no subagents and no PLAN.md
- `/gsd-quick` for small fixes, doc updates, and ad-hoc tasks
- `/gsd-debug` for investigation and bug fixing
- `/gsd-execute-phase` for planned phase work

Do not make direct repo edits outside a GSD workflow unless the user explicitly asks to bypass it.
<!-- GSD:workflow-end -->

<!-- GSD:profile-start -->

## Developer Profile

> Profile not yet configured. Run `/gsd-profile-user` to generate your developer profile.
> This section is managed by `generate-claude-profile` -- do not edit manually.
<!-- GSD:profile-end -->
