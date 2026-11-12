---
last_mapped_commit: 652dd7853d4572014f4b658d4b2f685cfb317a54
last_mapped_at: 2026-11-12
---
# Coding Conventions

**Analysis Date:** 2026-11-12

## Naming Patterns

**Files:**
- One primary concept per file, named in PascalCase after it: `app/src/main/java/auth/LoginScreen.kt`, `app/src/main/java/dashboard/catalog/BookDetailScreen.kt`.
- Non-screen Kotlin files use PascalCase nouns or small lowercase-free helper names: `app/src/main/java/data/CartSync.kt`, `app/src/main/java/data/Paging.kt`, `app/src/main/java/auth/LoginRules.kt`.
- Pure logic lives in top-level functions in files named for the domain, not in classes: `app/src/main/java/data/ClearanceSchedule.kt`, `app/src/main/java/data/LibrarySchedule.kt`.
- Screens are named `<Feature>Screen.kt`; their route/nav helpers live in `app/src/main/java/navigation/` (`Screen.kt`, `NavGraph.kt`).
- DTOs are named `<Thing>Dto` and grouped by server area under `app/src/main/java/network/dto/` (`AuthDtos.kt`, `PrintingDtos.kt`, `ClearanceDtos.kt`).

**Packages:**
- Root is `com.example.stismartlib`. Package names mirror the directory tree under `app/src/main/java/`, but UI packages are nested under `ui.`: `auth/` declares `com.example.stismartlib.ui.auth`, `dashboard/catalog/` declares `com.example.stismartlib.ui.dashboard.catalog`, and `components/` declares `com.example.stismartlib.ui.components`.
- Non-UI packages (`data`, `network`, `session`, `navigation`) sit directly under the root.
- Keep this mapping when adding a file. Tests import the `ui.*` package names (see `app/src/test/java/com/example/stismartlib/LoginRulesTest.kt`).

**Functions:**
- Composables are PascalCase and return `Unit`: `LoginScreen(...)` in `app/src/main/java/auth/LoginScreen.kt`, `ElmsBanner(...)` in `app/src/main/java/components/PortalUi.kt`.
- Shared Compose components use one of two prefixes. `Elms*` covers the newer system (`ElmsBanner`, `ElmsEmptyState`, `ElmsLoadingBlock`, `ElmsSectionCard`, `ElmsListRow`, `ElmsPillTab`, `ElmsCountBadge`, `ElmsPullRefresh`). `Portal*` covers buttons and fields (`PortalButton`, `PortalField`, `PortalScreen`, `PortalUi.kt`). Use the existing component before adding a new one.
- Pure helpers are camelCase verbs or predicates: `loginSchoolIdError`, `normalizeSchoolId`, `isValidLoginCode`, `newPasswordError`, `cartAfterSync`, `fetchPages`, `newItems`, `sanitizeUserMessage`, `resolveErrorCode`.
- Validation helpers return `String?` (null means valid) rather than throwing: `loginSchoolIdError("...") == null` means accepted (`app/src/main/java/auth/LoginRules.kt`).

**Variables and state:**
- camelCase for locals and properties. Booleans use `is`/`has`/`can` prefixes: `isLoading`, `isProfileSaving`, `isAvatarUploading`, `hasMore`, `isClearanceLoading`.
- Repository UI state is exposed as public `var ... by mutableStateOf(...)` on `LibraryRepository` (`app/src/main/java/data/LibraryRepository.kt`, lines 90–170). Error fields end in `Error` or `lastError`: `profileActionError`, `printActionError`, `clearanceError`, `myBooksError`.
- Constants are `UPPER_SNAKE_CASE` for error codes and status strings (`SESSION_EXPIRED`, `INVALID_CREDENTIALS`, `ACCOUNT_DEACTIVATED`) defined in `app/src/main/java/network/SessionErrors.kt`. Compile-time config uses `API_BASE_URL` via `BuildConfig`.
- Enum-like UI tones and modes are nested enums: `ElmsBannerTone.Error`, `ThemeMode` (Light / Dark / System), `AppDialogType` (`INFO`, `SUCCESS`, `CONFIRM`, `LOGOUT`, ...) in `app/src/main/java/components/AppDialog.kt`.

**Types:**
- Data transfer objects are `data class` with nullable fields and defaults so partial server payloads still parse: `BorrowingHistoryDataDto` in `app/src/main/java/network/dto/LibraryDtos.kt` uses `val summary: BorrowingSummaryDto? = null`.
- Domain models live in `app/src/main/java/data/models/LibraryModels.kt` and in the feature files under `app/src/main/java/data/`.
- Sealed/object types are used for variants (118 `object`/`sealed`/`data class` declarations across `app/src/main`).

## Code Style

**Formatting:**
- Android Studio / IntelliJ default Kotlin style: 4-space indent, trailing commas in multi-line parameter lists (most files), and Compose modifiers as the first optional parameter.
- No `.editorconfig`, ktlint, or Spotless config is committed. Follow the existing files.
- Named arguments are used for multi-parameter calls, especially for component configuration (`ElmsBanner(message = ..., tone = ...)`).

**Linting:**
- No lint or static-analysis config is committed beyond the Android Gradle defaults (`app/build.gradle.kts`).
- Compiler: Kotlin 2.0.21 with the Compose compiler plugin (`alias(libs.plugins.kotlin.compose)`). Java/JVM target 11.

**Dependencies:**
- All versions come from the version catalog `gradle/libs.versions.toml`. Add new libraries there and reference them with `libs.*` aliases in `app/build.gradle.kts`. Do not hard-code versions in `app/build.gradle.kts`, except the one `material-icons-extended` coordinate with no version ref.

## Import Organization

**Order (observed):**
1. `androidx.*` and `kotlinx.*` framework imports (for example `androidx.compose.runtime.*`, `androidx.compose.material3.*`).
2. Third-party imports (`com.composables.icons.lucide.*`, `com.google.mlkit.*`, `retrofit2.*`).
3. Project imports (`com.example.stismartlib.*`).
4. Individual `java.*` / `kotlin.*` imports as needed.

Imports are explicit. Wildcard imports are not used in the sampled files, except a handful of `Modifier`/`Icons` extended sets.

**Path Aliases:**
- None. Kotlin imports are fully qualified.

## Error Handling

The app has one error model. Follow it for any new network or repository code.

**Network layer:**
- All API calls return an `ApiEnvelope<T>` and are unwrapped by `ApiClient.unwrap(...)` (`app/src/main/java/network/ApiClient.kt`, around line 74). `unwrap` either returns `data` or throws `ApiException`.
- `ApiException` (`app/src/main/java/network/ApiException.kt`) carries `message`, `code` (default `REQUEST_FAILED`), `fieldErrors: Map<String, String>`, and `httpStatus`.
- Server messages pass through `sanitizeUserMessage`. Anything that looks internal (contains `exception`, `stack`, `sql`, `at com.`, `traceback`, `{`, `</`) is dropped and replaced with a status-based default.
- Session-ending codes (`SESSION_EXPIRED`, `ACCOUNT_DEACTIVATED`, `JWT_INVALID`, and others) clear the stored session and notify the repository on non-sign-in requests.

**Mapping errors to user copy:**
- Screens call `userFacingMessage(error, fallback)` from `app/src/main/java/ui/feedback/UserFacingErrors.kt`. Do not show raw `ApiException.message` strings in UI.
- `IOException` maps to the offline copy. Anything unknown maps to the caller's `fallback`.

**Screen patterns:**
- Forms catch `ApiException`, show an `ElmsBanner`, and map `fieldErrors` onto fields by API key (`school_id`, `password`, `email`).
- Background loads use `runCatching { ... }` and surface failure through a `*Error` state field on the repository. Example: `profileActionError`, `clearanceError` in `app/src/main/java/data/LibraryRepository.kt`. `runCatching` appears 29 times in `app/src/main`.
- One-off detail-screen actions report success or failure with `Toast`.
- Throw `ApiException` for local failures too (empty cart, missing token, invalid id). There are 32 `throw ApiException` sites.

**Null-safety:**
- Prefer `?.`, `?:`, and `takeIf`. The non-null assertion `!!` is rare (6 uses across `app/src/main`); do not add new ones.

**Cancellation:**
- Coroutine code must rethrow `CancellationException`. Tests in `app/src/test/java/com/example/stismartlib/ReviewFixesTest.kt` enforce this (`cancellationStillPropagates`).

## Logging

**Framework:** None. There are no `Log.*` or `println` calls in `app/src/main`. The `okhttp` logging interceptor is wired in `app/src/main/java/network/ApiClient.kt` for debugging.

**Rule:** Do not log tokens, passwords, or personal data. Surface problems through the error state fields, not logs.

## Comments

**When to Comment:**
- Comment the *why* that the code cannot show. Examples: `// Saved across rotation and process death: the ID and code step, never the password.` in `app/src/main/java/auth/LoginScreen.kt` and the server-parity notes in `app/src/test/java/com/example/stismartlib/LoginRulesTest.kt`.
- Test cases document server rules with inline comments (`// 36 two-byte characters = 72 bytes is fine; 37 is 74 bytes.`).
- There are no TODO or FIXME markers in `app/src/main` or `app/src/test` today.

**KDoc:**
- Use `/** ... */` on public helpers whose behavior is not obvious. Examples: `PageCursor` and `fetchPages` in `app/src/main/java/data/Paging.kt`.
- Do not write KDoc that restates the signature.

## Function Design

**Size:** Keep Composables focused. Extract sections into private `@Composable` functions in the same file (`LoginCodeStep.kt` is split out of `LoginScreen.kt`). Under the project rule of 50 lines per function and 800 lines per file as soft ceilings.

**Parameters:**
- Composables take `modifier: Modifier = Modifier` as the first optional parameter when they emit UI. Most reusable components follow this (`ElmsBanner`).
- Screen entry points take `navController: NavHostController` and read state from `rememberLibraryRepository()` (`LocalLibraryRepository`), not from constructor arguments.
- Preview hooks are optional parameters with defaults (`previewChallenge: LoginChallenge? = null` on `LoginScreen`).

**Return Values:**
- Pure validation returns `String?` (null for valid). Parsers return nullable DTOs or sealed results.
- Paging helpers return `Pair<List<T>, PageCursor>`.

## State and Composition

- Screen-local form state uses `rememberSaveable { mutableStateOf(...) }` (7 files use `rememberSaveable`). Secrets are never saved; `LoginScreen` saves the school ID and code step only.
- Shared app state lives on `LibraryRepository` as `mutableStateOf` properties, obtained via `rememberLibraryRepository()` (`app/src/main/java/data/RepositoryProvider.kt`). There are no ViewModels in the project.
- Coroutines run through `rememberCoroutineScope()` in screens and `withContext(Dispatchers.IO)` in repository methods (`LibraryRepository.refreshStudentData`).
- Theme: `STIOrmocLibraryTheme(darkTheme)` in `app/src/main/java/com/example/stismartlib/ui/theme/Theme.kt`. Use `MaterialTheme.colorScheme` tokens, not raw hex colors, in new screens.

## Module Design

**Exports:** Top-level functions and public classes; no `internal` modifiers are used broadly.

**Barrel Files:** None. Import each symbol from its file.

**Feature grouping:** Organize by feature/domain (`dashboard/catalog`, `dashboard/printing`, `dashboard/account` for clearance, fines and profile), not by layer type. Shared UI goes in `components/` and `dashboard/components/`.

## Previews

- Every screen should have a `@Preview` (60 preview annotations in `app/src/main`). Previews run against `PreviewApp(userType, seedSampleData, darkTheme)` in `app/src/main/java/ui/preview/PreviewScaffold.kt`, which provides an in-memory `LibraryRepository` with sample data.
- Add new previews to `app/src/main/java/ui/preview/ScreenPreviews.kt` to keep them in one place.

## Resources

- Colours and theme tokens: `app/src/main/java/com/example/stismartlib/ui/theme/Color.kt`. Brand blue is `#0B5EA2` (`StiBrandBlue`). Do not add new raw colours in screens.
- Icons: Lucide (`com.composables:icons-lucide-cmp`) and Material extended. Prefer Lucide for new icons to match the existing screens.
- String resources exist in `app/src/main/res/values/strings.xml`, but most screen copy is in Kotlin. New user-facing copy should follow the existing pattern in `ui/feedback/UserFacingErrors.kt` unless it is shared with XML.

## Git and Commit Style

- Conventional-commit prefixes are used in recent history: `feat:`, `fix(auth):`, `fix:`. See `git log` (for example `652dd78 fix(auth): simplify sign-in screen wording`).

---

*Convention analysis: 2026-11-12*
