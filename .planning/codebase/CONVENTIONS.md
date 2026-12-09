---
last_mapped_commit: 3bf96e22ddd56b4d036ddb42c10a1bc5d3353356
last_mapped_at: 2026-12-09
---
# Coding Conventions

**Analysis Date:** 2026-12-09

## Naming Patterns

**Files:**
- One primary concept per file, PascalCase: `app/src/main/java/auth/LoginScreen.kt`, `app/src/main/java/dashboard/catalog/BookDetailScreen.kt`.
- Pure logic files are named for the domain, with top-level functions and no class: `app/src/main/java/data/CartSync.kt`, `app/src/main/java/data/Paging.kt`, `app/src/main/java/auth/LoginRules.kt`, `app/src/main/java/data/ClearanceSchedule.kt`.
- Screens are `<Feature>Screen.kt`. Navigation helpers live in `app/src/main/java/navigation/` (`Screen.kt`, `NavGraph.kt`).
- DTOs are `<Thing>Dto` (`data class`), grouped by server area: `app/src/main/java/network/dto/AuthDtos.kt`, `PrintingDtos.kt`, `ClearanceDtos.kt`.

**Packages:**
- Root is `com.example.stismartlib`. UI packages are nested under `ui.`: `auth/` declares `com.example.stismartlib.ui.auth`, `components/` declares `com.example.stismartlib.ui.components`, `dashboard/catalog/` declares `com.example.stismartlib.ui.dashboard.catalog`.
- Non-UI packages (`data`, `network`, `session`, `navigation`) sit directly under the root.
- Package names do not match folders for UI code. Find files by name. Tests import the `ui.*` names (`app/src/test/java/com/example/stismartlib/LoginRulesTest.kt`).

**Functions:**
- Composables are PascalCase and return `Unit`: `LoginScreen(...)`, `ElmsBanner(...)`.
- Pure helpers are camelCase verbs or predicates: `loginSchoolIdError`, `normalizeSchoolId`, `isValidLoginCode`, `cartAfterSync`, `fetchPages`, `newItems`, `sanitizeApiMessage`, `userFacingMessage`.
- Validation helpers return `String?` (null means valid) and do not throw: `loginSchoolIdError(...) == null` means accepted.

**Variables and properties:**
- camelCase. Booleans use `is`/`has`/`can`: `isLoading`, `isProfileSaving`, `hasMore`, `isClearanceLoading`.
- Repository UI state is public `var ... by mutableStateOf(...)` on `LibraryRepository` (`app/src/main/java/data/LibraryRepository.kt`). Error fields end in `Error` or `lastError`: `profileActionError`, `printActionError`, `clearanceError`, `myBooksError`.

**Constants:**
- `UPPER_SNAKE_CASE` for error codes and status strings: `SESSION_EXPIRED`, `INVALID_CREDENTIALS`, `ACCOUNT_DEACTIVATED`, defined in `app/src/main/java/network/SessionErrors.kt`.
- Compile-time config is `BuildConfig.API_BASE_URL` (`app/build.gradle.kts`).

**Types:**
- Enum-like tones and modes are nested or top-level enums: `ElmsBannerTone.Error`, `PortalButtonVariant.Primary`, `AppDialogType.INFO` (`app/src/main/java/components/AppDialog.kt`).
- Domain models: `app/src/main/java/data/models/LibraryModels.kt`.
- DTOs use nullable fields with defaults so partial server payloads still parse: `val summary: BorrowingSummaryDto? = null` in `app/src/main/java/network/dto/LibraryDtos.kt`.

## Code Style

**Formatting:**
- Android Studio / IntelliJ default Kotlin style: 4-space indent, trailing commas in multi-line parameter lists, Compose `modifier` as the first optional parameter.
- No `.editorconfig`, ktlint or Spotless config is committed. Follow the surrounding file.

**Linting:**
- No lint or static-analysis config beyond Android Gradle defaults (`app/build.gradle.kts`).

**Kotlin rules in practice:**
- Prefer `?.`, `?:`, `takeIf`. The `!!` operator is rare (6 uses in `app/src/main`). Do not add new ones.
- Named arguments for multi-parameter calls, especially component configuration: `ElmsBanner(message = ..., tone = ElmsBannerTone.Error)`.
- Early returns over deep nesting (project limit is 4 levels).
- Immutable style is preferred for new data (`copy(...)`), but repository state is mutable by design (Compose snapshot state).

## Import Organization

**Order:** Kotlin imports are fully qualified in most files. Within a file, imports are alphabetical, grouped by `androidx.*`, then `com.example.*`, then third-party. Path aliases are not used.

**Aliases:** None.

## Error Handling

**Network layer:**
- All API calls return `ApiEnvelope<T>`, unwrapped by `ApiClient.unwrap(...)` (required results) or `unwrapOrNull(...)` (optional) in `app/src/main/java/network/ApiClient.kt`.
- `ApiException` (`app/src/main/java/network/ApiException.kt`) carries `message`, `code` (default `REQUEST_FAILED`), `fieldErrors: Map<String, String>`, `httpStatus`.
- Throw `ApiException` for local failures too (empty cart, missing token, invalid id).
- Session-ending codes (`SESSION_EXPIRED`, `ACCOUNT_DEACTIVATED`, `JWT_INVALID`) clear the stored session and call `ApiClient.onSessionEnded`.

**Message sanitising:**
- Server text passes through `sanitizeApiMessage` (`app/src/main/java/ui/feedback/UserFacingErrors.kt`). Text that looks internal (contains `exception`, `stack`, `sql`, `at com.`, `traceback`, `{`, `</`) is dropped and replaced with a status-based default.
- Screens call `userFacingMessage(error, fallback)` (same file). Never show raw `ApiException.message` in UI.
- `IOException` maps to the offline copy. Unknown errors map to the caller's `fallback`.

**Form and screen errors:**
- Forms catch `ApiException`, show an `ElmsBanner(tone = ElmsBannerTone.Error)`, and map `fieldErrors` onto fields by API key (`school_id`, `password`, `email`).

**Background loads:**
- Use `runCatching { ... }` and surface the failure through a `*Error` state field on the repository (`clearanceError`, `myBooksError`). `runCatching` appears about 29 times in `app/src/main`.
- Coroutine code must rethrow `CancellationException`. Enforced by `cancellationStillPropagates` in `app/src/test/java/com/example/stismartlib/ReviewFixesTest.kt`. Do not swallow it inside `runCatching`; check `e is CancellationException` and rethrow.
- Detail-screen one-off actions report success or failure with `Toast`.

## Logging

**Framework:** None in app code. Network logging is OkHttp `HttpLoggingInterceptor` at BASIC level in debug builds only (`app/src/main/java/network/ApiClient.kt`; release adds none, verified by `ApiClientInterceptorsTest`).

**Patterns:**
- Do not log tokens, account IDs, school IDs or any student data. Project rule.
- Only two `Log`/`println` calls exist in `app/src/main/java`; use `Log` with a tag if you must add one, not `println`.

## Comments

**When to comment:**
- Comment the *why* that code cannot show. Example: `// Saved across rotation and process death: the ID and code step, never the password.` in `app/src/main/java/auth/LoginScreen.kt`.
- Server-parity notes cite the server rule (`app/src/test/java/com/example/stismartlib/LoginRulesTest.kt`).
- No TODO or FIXME markers in `app/src/main` or `app/src/test`.

**KDoc:**
- Use `/** ... */` on public helpers whose behaviour is not obvious (`PageCursor`, `fetchPages` in `app/src/main/java/data/Paging.kt`).
- Do not write KDoc that restates the signature.

## Function Design

**Size:** Keep functions under about 50 lines. Split screens into file-local `@Composable` helpers.

**Parameters:**
- Composables that emit UI take `modifier: Modifier = Modifier` as the first optional parameter.
- Screen entry points take `navController: NavHostController` and read state from `rememberLibraryRepository()`, not from constructor arguments.
- Preview hooks are optional defaulted parameters: `previewChallenge: LoginChallenge? = null` on `LoginScreen`.

**Return values:**
- Pure validation returns `String?`. Parsers return nullable DTOs or sealed results.
- Paging helpers return `Pair<List<T>, PageCursor>`.

## Module Design

**Exports:** Top-level functions in domain files. Repository is one class, `LibraryRepository` (about 1,390 lines), kept as a facade so screens did not change during the repository split.

**Barrel files:** None.

**State and composition:**
- Screen-local form state uses `rememberSaveable { mutableStateOf(...) }`. Secrets are never saved; `LoginScreen` saves the school ID and code step only.
- Shared app state lives on `LibraryRepository` as `mutableStateOf` properties, obtained via `rememberLibraryRepository()` (`app/src/main/java/data/RepositoryProvider.kt`). There are no ViewModels.
- Coroutines run through `rememberCoroutineScope()` or `LaunchedEffect` in screens, and `withContext(Dispatchers.IO)` in repository methods.

## Previews

- Every screen should have a `@Preview`. Previews use `PreviewApp(userType, seedSampleData, darkTheme)` in `app/src/main/java/ui/preview/PreviewScaffold.kt`, which provides an in-memory `LibraryRepository` with sample data.
- Add new previews to `app/src/main/java/ui/preview/ScreenPreviews.kt`.

## UI/UX conventions

**Theme tokens:**
- Source: `app/src/main/java/com/example/stismartlib/ui/theme/Color.kt` and `Theme.kt`. Use `MaterialTheme.colorScheme` roles in screens. Do not add raw hex colours in screens.
- Brand navy `StiBrandBlue` = `#003399` (aliased as `ElmsCyan` and `PrimaryBlue`, both deprecated names). Soft variants `StiBrandBlueSoft` (5%), `StiBrandBlueMedium` (10%), `StiBrandBlueStrong` (40%).
- Brand yellow `StiYellow` = `#FFF200` (`AccentYellow`). Yellow fills take navy text (`StiMarkBlue`).
- `SuccessGreen` `#166534`, `ErrorRed` `#B42318`, `WarningOrange` `#F76707`.
- Dark surfaces and ink come from the same file (for example `DarkOnSurface`). `STIOrmocLibraryTheme(darkTheme)` in `Theme.kt` picks `LightColorScheme` or `DarkColorScheme`.
- Web parity: the header of `Color.kt` records the web `index.css` tokens as `--sl-brand` and `--sl-text` light `#003399`, `--sl-accent` `#FFF200`, dark `--sl-bg` `#000d2b`, `--sl-bg-elevated` `#001a4d`, `--sl-text` `#f7f9ff`, errors `#b42318` (dark `#ffb4ab`), success `#166534`. Those values were copied from the web source by the app author and were not re-verified in this mapping pass. Check `apps/web/src/index.css` in `JohnBazty/StiOrmocLibrary` with `gh api` before relying on them.

**Shared components (`app/src/main/java/components/`):**
- `Elms*` prefix, newer system: `ElmsBanner` (`PortalUi.kt`), `ElmsEmptyState`, `ElmsLoadingBlock`, `ElmsSectionCard`, `ElmsListRow`, `ElmsPillTab`, `ElmsCountBadge`, `ElmsPullRefresh` (`ElmsPullRefresh.kt`).
- `Portal*` prefix, buttons and fields and page scaffold: `PortalButton` (variants `Primary`, `Secondary`, `Ghost`, `Yellow`), `PortalField`, `PortalScreen` (`PortalScreen.kt`), `PageHeader`, `SectionCard`, `StatCard`, `StatusBadge` (`PortalUi.kt`).
- Dialogs: `AppDialog` with `AppDialogType` `INFO`, `SUCCESS`, `WARNING`, `ERROR`, `CONFIRM`, `LOGOUT` (`app/src/main/java/components/AppDialog.kt`). Use it for confirmations and results rather than custom `AlertDialog`s.
- Load-more: `rememberLoadMoreState()` and `LoadMoreFooter(state, onLoadMore)` (`app/src/main/java/components/LoadMoreFooter.kt`). Paging logic is `PageCursor` and `fetchPages` in `app/src/main/java/data/Paging.kt`.
- Detail loading: `DetailLoad` (`app/src/main/java/components/DetailLoad.kt`).
- Use the existing component before adding a new one.

**Banners (inline status):**
- `ElmsBanner(message, tone = ElmsBannerTone.Error | Success | Info)`. Error tone uses `MaterialTheme.colorScheme.error` at 12% alpha. Place it above the form or section it concerns.

**Empty states:**
- `ElmsEmptyState(...)` (`PortalUi.kt`). It can include a `PortalButton` action. Use it for empty lists, not a blank screen.

**Loading states:**
- `ElmsLoadingBlock(modifier)` for initial loads. Lists use `ElmsPullRefresh` for pull-to-refresh and `LoadMoreFooter` for paging. Do not add a second spinner pattern.

**Error presentation rules:**
1. Inline form or section error: `ElmsBanner` with `userFacingMessage(error, fallback)`.
2. Field validation: map `ApiException.fieldErrors` to `PortalField` supporting text.
3. Session end: routed through `sessionEndedMessage(code)` and the session-ended handler; do not show a generic error.
4. One-off action (cancel, save detail): `Toast` on failure or success, or `AppDialog` with `AppDialogType.SUCCESS` or `ERROR` when the user must acknowledge.
5. Never show raw server or exception text.

**Icons:** Lucide (`com.composables:icons-lucide-cmp`, `com.composables.icons.lucide.*`) for new icons. Material extended icons are also used (for example `Icons.Outlined.Info` in `AppDialog.kt`).

**Strings:** `app/src/main/res/values/strings.xml` exists, but most screen copy is in Kotlin. Follow `ui/feedback/UserFacingErrors.kt` for new user-facing copy unless the text is shared with XML.

**Web parity guidance:** When matching the web portal, copy the web's copy, status wording and flow order, and map its colours to the tokens above. Do not hard-code web colours in screens.

## Git and Commit Style

- Conventional commits: `feat:`, `fix(auth):`, `fix:`, `docs(05):`. See `git log`.

---

*Convention analysis: 2026-12-09*
