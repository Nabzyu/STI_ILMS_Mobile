# Phase 5: Theme, Top Bar and UI Tests - Pattern Map

**Mapped:** 2026-12-08
**Files analyzed:** 9
**Analogs found:** 7 / 9 (all analog paths are git-tracked)

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `app/src/main/java/com/example/stismartlib/ui/theme/ThemeMode.kt` (modify: add `ThemePrefs`, `onChange`, storage helpers) | utility/store | CRUD (prefs) | `app/src/main/java/dashboard/components/CatalogViewPrefs.kt` | exact |
| `app/src/test/java/com/example/stismartlib/ThemeModeTest.kt` (new) | test (JVM) | transform | `app/src/test/java/com/example/stismartlib/CatalogViewModeTest.kt` | exact |
| `app/src/androidTest/java/com/example/stismartlib/ThemePrefsTest.kt` (new) | test (instrumented) | CRUD (prefs) | none for androidTest; use `CatalogViewPrefs` API shape | no analog |
| `app/src/androidTest/java/com/example/stismartlib/FakeLibraryServer.kt` (new) | test rule | request-response | `ApiClient.apiOverride` seam + `KnownDeviceSignInTest.kt` canned JSON | role-match |
| `app/src/androidTest/java/com/example/stismartlib/UiTestSupport.kt` (new) | test util | transform | none (RESEARCH Pattern 4 verified in spike) | no analog |
| `app/src/androidTest/java/com/example/stismartlib/SignInAndSessionEndTest.kt` (new) | test (instrumented) | request-response | `KnownDeviceSignInTest.kt` (flow + payloads) | role-match |
| `app/src/main/java/auth/LoginScreen.kt` (modify: `Dispatchers.Main.immediate`) | component | request-response | itself (3 `scope.launch` sites) | exact |
| `gradle/libs.versions.toml`, `app/build.gradle.kts` (modify) | config | n/a | existing `okhttp` entries | exact |
| `docs/wiki/build-and-testing.md` (modify) | docs | n/a | itself | exact |

## Pattern Assignments

### `ThemeMode.kt` (utility, prefs CRUD)

**Analog:** `app/src/main/java/dashboard/components/CatalogViewPrefs.kt` (lines 1-23)

Copy the prefs shape (applicationContext, MODE_PRIVATE, `.apply()`, companion `PREFS_NAME`):
```kotlin
class CatalogViewPrefs(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    fun get(catalogKey: String): CatalogViewMode =
        CatalogViewMode.fromStorage(prefs.getString(storageKey(catalogKey), null))
    fun set(catalogKey: String, mode: CatalogViewMode) {
        prefs.edit().putString(storageKey(catalogKey), mode.toStorage()).apply()
    }
    companion object { const val PREFS_NAME = "smartlib_catalog_view" ... }
}
```
Use file name `smartlib_theme` (same `smartlib_` prefix), key `theme_mode`. Unknown/null falls back to a default (`SYSTEM`), like `fromStorage`.

**Current code to change** (`ThemeMode.kt` lines 30-54): `ThemeController` uses `var themeMode by mutableStateOf(initialMode)` and `rememberThemeController()` uses `rememberSaveable(saver = Saver(...))`. Replace with RESEARCH "Theme persistence" shape: `ThemeController(initialMode, onChange)`, setter fires `onChange` only when value changes, and `rememberThemeController()` becomes `remember { ThemePrefs(context).let { ThemeController(it.get(), it::set) } }` using `LocalContext.current`. Drop now-unused `Saver`/`rememberSaveable` imports; keep `cycleThemeMode` and `LocalThemeController`. `MainActivity`, `DashboardScreen` and `PreviewScaffold` (uses `ThemeController(mode)`) stay unchanged; the default `onChange = {}` keeps that constructor call valid.

### `ThemeModeTest.kt` (JVM test)

**Analog:** `app/src/test/java/com/example/stismartlib/CatalogViewModeTest.kt`

Same package `com.example.stismartlib`, plain JUnit4, naming `fromStorage_nullOrBlankOrGarbage_defaultsToList` style:
```kotlin
@Test
fun toStorage_roundTrip() {
    assertEquals(CatalogViewMode.LIST, CatalogViewMode.fromStorage(CatalogViewMode.LIST.toStorage()))
}
```
Cover: null/garbage -> SYSTEM, each mode round-trips, controller reports changes but not no-ops (RESEARCH "JVM theme tests" block).

### `FakeLibraryServer.kt` (test rule, request-response)

**Seam:** `app/src/main/java/network/ApiClient.kt` lines 24-29 and 71:
```kotlin
@Volatile
internal var apiOverride: LibraryApi? = null
val api: LibraryApi get() = apiOverride ?: defaultApi
internal fun networkInterceptors(debug: Boolean): List<Interceptor> = ...
```
Both `internal` symbols are visible from androidTest. Build Retrofit with `server.url("/")`, `ApiClient.networkInterceptors(false)`, `GsonConverterFactory`, assign `apiOverride` (RESEARCH Pattern 1, spike-verified). Rule teardown order: close scenario, `repository.logout()?.join()`, then `apiOverride = null`, then `server.shutdown()` (RESEARCH Pitfall 4).

**Canned payload analog:** `KnownDeviceSignInTest.kt` lines 55-59, wrapped in `{"success":true,"data":...}` for the envelope; omit `refreshToken` and `otpRequired`:
```json
{"token":"token-a","tokenType":"Bearer","expiresIn":900,
 "user":{"id":1,"accountId":1,"schoolId":"TEST0001","fullName":"Test Student","role":"Student"}}
```
Session end reply: 401 `{"success":false,"code":"SESSION_EXPIRED","message":"Session expired"}`; everything else 404 JSON.

### `SignInAndSessionEndTest.kt` and `UiTestSupport.kt`

**Analog:** `KnownDeviceSignInTest.kt` for what to assert (token stored, `repository.session.isAuthenticated`, request path `/api/v1/auth/login`, no `Authorization` header on login). No androidTest analog exists; copy RESEARCH Patterns 2 and 4 (`createEmptyComposeRule()` + `ActivityScenario.launch(MainActivity::class.java)` last in `@Before`; `clickLabel()` SemanticsMatcher on `SemanticsActions.OnClick` label; `hasText("Sign in") and hasClickAction()`; fields by `hasSetTextAction()` index). Test names from RESEARCH: `signInReachesDashboard`, `sessionEndReturnsToSignIn`, `topBarHasOneNotificationsAndNoMessages`. Use fake ID `TEST0001` only; no production host (`grep -rn vercel.app app/src/androidTest` must be empty).

### `LoginScreen.kt` (component)

Change the password sign-in `scope.launch {` to `scope.launch(Dispatchers.Main.immediate) {` and import `kotlinx.coroutines.Dispatchers`; same token on the two other `goToWorkspace()` launch sites. Keep `catch` blocks and `CancellationException` handling untouched. File has Ethan's uncommitted colour edits: stage only the dispatcher hunk (patch via `git apply --cached`), never the whole file.

### Gradle

**Analog:** `gradle/libs.versions.toml` line 49-50 (`okhttp = { group = "com.squareup.okhttp3", name = "okhttp", version.ref = "okhttp" }`). Add `mockwebserver = { group = "com.squareup.okhttp3", name = "mockwebserver", version.ref = "okhttp" }` and `androidTestImplementation(libs.mockwebserver)` after line 129 of `app/build.gradle.kts`. Do not stage Ethan's dirty `gradle.properties` or `gradle-wrapper.properties`.

## Shared Patterns

### Device prefs are not account data
**Source:** `CatalogViewPrefs.kt`; `LogoutClearsStateTest` scans repository state only. Theme prefs must not be touched by logout or session end.

### Error handling / threading
**Source:** `.claude/CLAUDE.md` Error Handling: coroutines rethrow `CancellationException`; do not add `!!`.

### Staging
Stage by explicit path only. Dirty files to avoid: `.gitignore`, `.idea/*`, `.planning/state.json`, `.planning/config.json`, `CLAUDE.md`, `gradle.properties`, `gradle-wrapper.properties`, and Ethan's other modified UI files.

## No Analog Found

| File | Role | Data Flow | Reason |
|------|------|-----------|--------|
| `ThemePrefsTest.kt`, `UiTestSupport.kt`, `FakeLibraryServer.kt` (structure) | androidTest | request-response | `app/src/androidTest/` holds no tests yet; use RESEARCH Patterns 1-4 |

## Metadata

**Analog search scope:** `app/src/main/java/dashboard/components`, `ui/theme`, `network`, `app/src/test`, Gradle files
**Files scanned:** 6
**Pattern extraction date:** 2026-12-08
