# Phase 5: Theme, Top Bar and UI Tests - Research

**Researched:** 2026-12-08
**Domain:** Android (Compose) instrumented UI tests with MockWebServer, plus a small SharedPreferences theme preference
**Confidence:** HIGH (the whole test approach was run end to end on the Pixel_5 AVD in a throwaway spike; see "Spike evidence")

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**Theme choice (CLN-05)**
- **D-01:** Keep all three modes, Light, Dark and System. A fresh install starts on System, as today.
- **D-02:** Persist the chosen mode on the device in plain SharedPreferences, following the existing `CatalogViewPrefs` pattern (`app/src/main/java/dashboard/components/CatalogViewPrefs.kt`). It is a device setting, not account data, so it is not encrypted and is NOT cleared on sign-out or session end (it must stay out of the logout clearing that `LogoutClearsStateTest` guards).
- **D-03:** The drawer toggle keeps its current behaviour (Light <-> Dark, `DashboardScreen.kt` around line 332). No new settings screen and no new way to pick System.
- **D-04:** The saved mode is applied before the first frame, so a student who chose Dark does not see a Light flash on launch (the theme is read in `MainActivity` via `rememberThemeController()`).

**Top bar (CLN-06)**
- **D-05:** CLN-06 is treated as already fixed in code: today's dashboard top bar (`DashboardScreen.kt` ~440-500) shows Search, one Notifications bell with the unread badge, and the profile button, with no Messages icon. No UI change in this phase.
- **D-06:** Close CLN-06 with a guard: an instrumented test asserts the dashboard top bar has exactly one Notifications button and no Messages button, so the duplicate cannot come back.

**Fake API for UI tests (TEST-05)**
- **D-07:** Use OkHttp MockWebServer (test-only, `androidTestImplementation`, version matched to OkHttp 4.12.0 via the version catalog). The tests go through the app's real Retrofit/OkHttp stack, auth interceptor and `ApiClient` session-end handling, which is what the session-end test must prove.
- **D-08:** The app must be pointed at the MockWebServer URL for instrumented runs only. Production and release builds keep the production base URL; no test hook may change the release base URL. Cleartext to `127.0.0.1`/`localhost` is already allowed by `network_security_config.xml`.
- **D-09:** Tests use made-up test data only: no production calls, no real accounts or credentials, no student personal data.

**Flows covered (TEST-05)**
- **D-10:** Exactly the roadmap flows plus the top-bar guard:
  - Sign in: the fake server accepts the password with no new-device code step, and the app reaches the dashboard.
  - Session end: a request answered with a session-ending code (for example `SESSION_EXPIRED`) returns the app to sign-in with account data cleared.
  - Top bar: the D-06 assertion.
- **D-11:** Tests run locally on the camera-less Pixel_5 AVD (`-camera-back none -camera-front none -no-snapshot`) with `./gradlew :app:connectedDebugAndroidTest`. No CI in this phase.

### Claude's Discretion
- How the base URL is swapped for instrumented runs (test runner argument, debug-only override, or a test application), as long as D-08 holds.
- How Firebase/FCM (Phase 10) is kept from interfering with instrumented runs.
- Exact preference file and key names, and whether the save happens in `ThemeController` or at its call site.
- Test file names and structure under `app/src/androidTest/java/com/example/stismartlib/`.

### Deferred Ideas (OUT OF SCOPE)
- Instrumented tests for the new-device code step, staff refusal and the 30-day refresh path. A later test phase.
- Running instrumented tests in CI.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| CLN-05 | The student's light/dark theme choice persists across app restarts | `ThemeMode.kt` holds the mode only in `rememberSaveable`; add `ThemePrefs` + a change callback on `ThemeController` (section "Theme persistence"). Only `ThemeMode.kt` plus a new test need to change. |
| CLN-06 | Messages and Notifications no longer show as two top-bar icons opening the same screen with the same count | Already true in code (D-05). Guard = instrumented assertion on the click label "Notifications" (count 1) and "Messages" (count 0). The CONTEXT hook "contentDescription Notifications" is wrong; use the click-label matcher (Pitfall 2). |
| TEST-05 | Instrumented Compose tests cover sign-in to the dashboard, and session end routing back to sign-in, against a fake API | MockWebServer 4.12.0 + the existing `ApiClient.apiOverride` seam + `createEmptyComposeRule` + `ActivityScenario`. Needs ONE small production change (Pitfall 1). Verified working in a spike. |
</phase_requirements>

## Summary

The smallest safe way to run the real app against a fake server is already in the code: `ApiClient.apiOverride` (an `internal var`, documented "production code never sets it", `ApiClient.kt` line ~27) is read on every call through `ApiClient.api`. An instrumented test builds a `Retrofit` pointed at `MockWebServer.url("/")` using the same interceptors (`ApiClient.networkInterceptors(false)`, also `internal`) and assigns it to `apiOverride`. The repository, `ApiClient.unwrap`, `endSessionIfNeeded`, `SessionStore`, navigation and every screen are the real ones. No production source change is needed for the base URL, so D-08 holds trivially (release code is untouched, and androidTest only ever runs against the debug variant). Both `internal` symbols are visible from `androidTest` (compiled in the spike).

The one real surprise: under Compose UI tests, `rememberCoroutineScope()` continuations resume on the **IO thread** after `withContext(Dispatchers.IO)`, because the test environment replaces the composition dispatcher. `LoginScreen`'s sign-in handler then calls `navController.navigate(...)` off the main thread and throws `IllegalStateException: Method setCurrentState must be called on the main thread`, which the handler's `catch (error: Exception)` turns into the banner "Something went wrong. Please try again." The fix is one line per launch site in `LoginScreen.kt`: `scope.launch(Dispatchers.Main.immediate) { ... }`. I verified that fix makes both flows pass. `LoginScreen.kt` currently has Ethan's uncommitted colour edits, so the executor must stage only its own hunk.

Theme persistence needs no `MainActivity` or `DashboardScreen` change: give `ThemeController` an `onChange` callback and have `rememberThemeController()` build it from a new `ThemePrefs(context)` inside `remember { }` (read synchronously in the first composition, before the first frame). CLN-06 needs no UI change, only the guard test.

**Primary recommendation:** Use `ApiClient.apiOverride` + MockWebServer 4.12.0 + `createEmptyComposeRule()`/`ActivityScenario` (no custom runner, no test Application, no orchestrator), make the `LoginScreen` sign-in coroutines main-dispatched, and put theme persistence inside `ThemeController`/`ThemePrefs` in `ThemeMode.kt`.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Persist theme mode | Device (SharedPreferences) | Browser/Client = Compose UI (reads/applies) | Device setting, not account data (D-02); no server involvement |
| Apply theme before first frame | Compose UI (`MainActivity.setContent` path) | Device prefs | `remember { }` initializer runs synchronously in first composition |
| Top bar icons | Compose UI (`DashboardScreen`) | - | Pure UI; guard is a semantics assertion |
| Fake server for tests | Test source set (MockWebServer) | `ApiClient` test seam | Production network stack is reused; only the transport target changes |
| Session end routing | `ApiClient` (clears token, fires callback) -> `LibraryRepository.onServerSessionEnded` -> `AppNavGraph` effect | Compose navigation | Existing flow; test exercises it unchanged |

## Standard Stack

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `com.squareup.okhttp3:mockwebserver` | 4.12.0 | Fake HTTP server on the device (`androidTestImplementation`) | Same group and version as OkHttp already in the project; 4.12.0 exists on Maven Central [VERIFIED: repo1.maven.org/maven2/com/squareup/okhttp3/mockwebserver/maven-metadata.xml lists 4.12.0]. POM deps are okhttp 4.12.0, junit 4.13.2, kotlin-stdlib-jdk8 1.8.21, all compile scope [VERIFIED: mockwebserver-4.12.0.pom]. |
| `androidx.compose.ui:ui-test-junit4` | BOM 2024.09.00 | Compose test rule | Already declared (`androidTestImplementation`) [VERIFIED: app/build.gradle.kts] |
| `androidx.compose.ui:ui-test-manifest` | BOM 2024.09.00 | Test activity manifest | Already `debugImplementation` [VERIFIED: app/build.gradle.kts] |
| `androidx.test.ext:junit` | 1.3.0 | `AndroidJUnit4` runner | Already declared; spike ran with it |

### Supporting
None. Do not add `androidx.test:orchestrator`, `androidx.test:rules`, or a Retrofit/OkHttp wrapper.

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `ApiClient.apiOverride` | Debug `api.baseUrl` from `local.properties` (exists, `app/build.gradle.kts` `debugApiBaseUrl()`) | MockWebServer port is random; a fixed port plus a developer-local file makes tests depend on a machine setting and points every debug build at localhost |
| `ApiClient.apiOverride` | New `ApiConfig`/`ApiClient` base-URL setter | A settable base URL is exactly the hook D-08 forbids in release code; `ApiConfig.baseUrl` is a `val` read once and `retrofit` is `by lazy`, so it would also need ordering care |
| `ApiClient.apiOverride` | Custom `AndroidJUnitRunner` + test `Application` | `STIOrmocLibraryApp.onCreate` already builds `ApiClient`/repository; a second Application adds surface for no gain |
| Plain process-per-run | Android Test Orchestrator `clearPackageData` | Extra APKs and slower; `logout().join()` in `@After` gives a clean state in one process (spike ran 3 tests back to back) |
| MockWebServer | `routedLibraryApi` fake in androidTest | Skips Retrofit/OkHttp/interceptors; D-07 wants them in the path |

**Installation (gradle/libs.versions.toml + app/build.gradle.kts):**
```toml
# [libraries]
mockwebserver = { group = "com.squareup.okhttp3", name = "mockwebserver", version.ref = "okhttp" }
```
```kotlin
// dependencies { ... } next to the other androidTestImplementation lines
androidTestImplementation(libs.mockwebserver)
```
[VERIFIED: applied in the spike; `compileDebugAndroidTestKotlin` and `connectedDebugAndroidTest` succeeded. Reverted afterwards, so the executor adds it.]

## Package Legitimacy Audit

`gsd-tools package-legitimacy check` supports npm, PyPI and crates only, so it cannot rate a Maven artifact.

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| com.squareup.okhttp3:mockwebserver:4.12.0 | Maven Central | years (4.12.0 is the current 4.x line; 5.5.1 is latest overall) | n/a | github.com/square/okhttp (same groupId as the OkHttp already in the app) | Not rated by seam; first-party sibling of an existing dependency | Approved, test scope only [CITED: repo1.maven.org maven-metadata.xml] |

**Packages removed due to SLOP:** none. **Flagged SUS:** none. Do NOT jump to mockwebserver 5.x: it would pull a newer okhttp onto the test classpath than the app's 4.12.0.

## Architecture Patterns

### System Architecture Diagram

```
 instrumentation thread                             app process (debug variant)
 ----------------------                             ---------------------------------------------
 @Before:                                           STIOrmocLibraryApp.onCreate
   MockWebServer.start()  <-- loopback socket -+      ApiClient.initialize(sessionStore)
   Retrofit(base=server.url) + same            |      LibraryRepository(...)  (singleton)
     interceptors (ApiClient.networkInterceptors)|     ApiClient.onSessionEnded -> repo.onServerSessionEnded
   ApiClient.apiOverride = that LibraryApi ----+--+
   ActivityScenario.launch(MainActivity)          |  MainActivity -> restoreSession (signed out: no network) -> Login route
 test body:                                       |
   type id/password, tap "Sign in" ---------------+--> repository.login -> ApiClient.api (override)
                                                  |      POST /api/v1/auth/login -> MockWebServer Dispatcher -> 200 token JSON
   wait for top-bar bell <------ Dashboard route <-+      completeSignIn -> goToWorkspace -> navigate(dashboard/STUDENT)
                                                  |   DashboardScreen: refreshStudentData -> 11 GETs -> Dispatcher: 404 JSON
   flip "expire" flag, tap "Books" tab -----------+--> catalog load -> 401 {code:SESSION_EXPIRED}
                                                  |      ApiClient.unwrap -> endSessionIfNeeded: sessionStore.clear(),
                                                  |      onSessionEnded -> session.isAuthenticated=false
   wait for banner text <----- Login route <------+      AppNavGraph LaunchedEffect -> navigate(login)
 @After: scenario.close(); repo.logout()?.join(); apiOverride=null; server.shutdown()
```

### Recommended Project Structure
```
app/src/androidTest/java/com/example/stismartlib/
├── FakeLibraryServer.kt      # MockWebServer + Dispatcher + wiring of ApiClient.apiOverride (a JUnit rule)
├── UiTestSupport.kt          # clickLabel() matcher, signIn() helper, text constants
├── SignInAndSessionEndTest.kt # sign in -> dashboard; session end -> sign-in (+ top-bar guard)
└── ThemePrefsTest.kt         # ThemePrefs round trip on a real Context (optional, see Validation)
app/src/test/java/com/example/stismartlib/
└── ThemeModeTest.kt          # pure JVM: fromStorage/toStorage, controller callback
```
One test class may hold all three D-10 flows if the planner wants fewer files; keep the rule/helpers separate so later phases reuse them.

### Pattern 1: Point the real stack at MockWebServer (no production change)
**What:** build Retrofit in the test with the app's own interceptors and assign `ApiClient.apiOverride`.
**When to use:** every instrumented test in this phase.
```kotlin
// Verified in the spike (compiled and passed on Pixel_5, API 36).
val client = OkHttpClient.Builder().apply {
    ApiClient.networkInterceptors(false).forEach { addInterceptor(it) }   // refresh + auth interceptors, no logging
}.build()
ApiClient.apiOverride = Retrofit.Builder()
    .baseUrl(server.url("/"))
    .client(client)
    .addConverterFactory(GsonConverterFactory.create(Gson()))
    .build()
    .create(LibraryApi::class.java)
```
The interceptors read the real `SessionStore`, so the `Authorization: Bearer` header, the refresh interceptor and `ApiClient.endSessionIfNeeded` behave exactly as in production. The only differences from production are the base URL and timeouts/logging.

### Pattern 2: Launch order and compose rule
Use `createEmptyComposeRule()` and `ActivityScenario.launch(MainActivity::class.java)` inside `@Before`, after the server and override exist. (`createAndroidComposeRule<MainActivity>()` launches the activity before `@Before`; with a signed-out store that is harmless, but it hides ordering bugs. It hits the same dispatcher problem, so it was not used for the passing runs.) [VERIFIED: spike used createEmptyComposeRule + ActivityScenario]. Using `createAndroidComposeRule` with the Pitfall 1 fix is [ASSUMED] to work equally.

### Pattern 3: Dispatcher-based fake server
```kotlin
// Spike dispatcher (shape verified). Keep paths exact; everything unlisted is a JSON 404.
override fun dispatch(request: RecordedRequest): MockResponse {
    val path = request.requestUrl!!.encodedPath
    return when {
        path == "/api/v1/auth/login" -> MockResponse().setBody(
            """{"success":true,"data":{"token":"test-token","tokenType":"Bearer","expiresIn":900,"user":{"id":1,"accountId":1,"schoolId":"TEST0001","fullName":"Test Student","role":"Student"}}}""")
        expireSession.get() -> MockResponse().setResponseCode(401).setBody(
            """{"success":false,"code":"SESSION_EXPIRED","message":"Session expired"}""")
        else -> MockResponse().setResponseCode(404).setBody("""{"success":false,"code":"NOT_FOUND","message":"nope"}""")
    }
}
```
Start the server on the instrumentation thread (JUnit `@Before` is not the main thread, so no `NetworkOnMainThreadException`) [VERIFIED: spike]. `server.url("/")` resolved and was accepted by the debug cleartext config [VERIFIED: spike passed; `app/src/debug/res/xml/network_security_config.xml` allows `10.0.2.2`, `localhost`, `127.0.0.1`].

### Pattern 4: Compose hooks for this app (all verified in the spike)
```kotlin
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull        // needed, not in SemanticsActions

fun clickLabel(label: String) = SemanticsMatcher("onClick label == $label") {
    it.config.getOrNull(SemanticsActions.OnClick)?.label == label
}

// Sign-in screen
waitUntil(10_000) { onAllNodesWithText("WELCOME BACK").fetchSemanticsNodes().isNotEmpty() }
onAllNodes(hasSetTextAction())[0].performTextInput("TEST0001")   // Student/Employee ID field
onAllNodes(hasSetTextAction())[1].performTextInput("pw")         // Password field (fake)
onNode(hasText("Sign in") and hasClickAction()).performClick()   // "Sign in" is ALSO the heading text

// Dashboard reached + top-bar guard
waitUntil(10_000) { onAllNodes(clickLabel("Notifications")).fetchSemanticsNodes().isNotEmpty() }
assertEquals(1, onAllNodes(clickLabel("Notifications")).fetchSemanticsNodes().size)
assertEquals(0, onAllNodes(clickLabel("Messages")).fetchSemanticsNodes().size)

// Session end trigger and assertion
expireSession.set(true)
onAllNodes(hasText("Books") and hasClickAction())[0].performClick()   // bottom-bar tab loads the catalog -> 401
waitUntil(15_000) { onAllNodesWithText("Your session has ended. Please sign in again.").fetchSemanticsNodes().isNotEmpty() }
assertNull(STIOrmocLibraryApp.instance.sessionStore.getToken())
assertFalse(STIOrmocLibraryApp.instance.libraryRepository.session.isAuthenticated)
```

### Anti-Patterns to Avoid
- **Settable production base URL / test-only build flag in `ApiConfig`:** violates D-08.
- **`onNodeWithContentDescription("Notifications")`:** matches nothing (Pitfall 2).
- **Nulling `apiOverride` before `logout().join()`:** `logout()` fires a best-effort revoke call through `ApiClient.api`; with the override already null it would go to the **production** host (Pitfall 4).
- **A real account or a production URL anywhere in androidTest** (D-09).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Fake HTTP server | Own `ServerSocket` / Retrofit `Call` fakes | MockWebServer 4.12.0 `Dispatcher` | Real socket, real OkHttp pipeline, headers (`Authorization`) checkable via `RecordedRequest` |
| Per-test clean state | pm clear scripts / orchestrator | `repository.logout()?.join()` + `scenario.close()` in `@After` | One process, one install, deterministic |
| Base-URL swap | New config/flag/runner/Application | existing `ApiClient.apiOverride` | Already the documented test seam, zero release impact |
| Prefs persistence | New storage layer | `SharedPreferences` file like `CatalogViewPrefs` | D-02 |
| Canned sign-in JSON | New fixtures from scratch | Copy shapes from `KnownDeviceSignInTest.kt` (`aKnownPhoneIsSignedInStraightAwayAndKeepsItsRefreshToken`) and `LoginFlow.interpretLoginData` | Already matches `LoginData`/`LoginUser` DTOs |

**Key insight:** the production code already contains every seam this phase needs. The risk is not missing plumbing, it is test-environment threading (Pitfall 1) and wrong semantics hooks (Pitfall 2).

## Sign-in and session-end API facts (for writing the fake responses)

- Sign-in: `POST /api/v1/auth/login` (`LibraryApi.kt`: `@POST("api/v1/auth/login") suspend fun login(@Body body: LoginRequest, @Header("Cookie") deviceCookie: String? = null): Response<ApiEnvelope<LoginData>>`). Body keys `school_id`, `password`, `portal:"user"`, `client:"mobile"`, optional `device_session_id` [VERIFIED: network/dto/AuthDtos.kt `LoginRequest`, data/LoginFlow.kt `loginRequestFor`].
- Envelope: `ApiEnvelope(success, message, code, data, details, meta)`; success needs `success == true` and non-null `data` [VERIFIED: AuthDtos.kt, ApiClient.kt `unwrap`].
- No code step: reply `data` with `token`, `expiresIn`, `user{id|accountId, schoolId, fullName, role}` and NO `otpRequired`. `interpretLoginData` returns `LoginStep.Authenticated` when `otpRequired` is not true and `deviceSwitchRequired` is not true; the token must be non-blank and `user` present [VERIFIED: LoginFlow.kt lines 16-51]. `role` must map through `UserType.fromAllowedRole`; `"Student"` works (unit tests use it) [VERIFIED: KnownDeviceSignInTest.kt; spike passed].
- Do NOT include `refreshToken` in the fake login: with one, `RefreshInterceptor` would try `POST /auth/refresh` on a 401 `JWT_INVALID`; without it the session is the legacy kind (`startIdleTrackerIfLegacy`), which only pings `/auth/activity` after 30 s of interaction and ignores failures [VERIFIED: RefreshInterceptor.kt, AuthSessionRepository.kt `sendActivity`].
- Session-ending codes: `SESSION_EXPIRED`, `SESSION_UPGRADE_REQUIRED`, `JWT_REQUIRED`, `JWT_INVALID`, `ACCOUNT_ACCESS_REVOKED`, `ACCOUNT_DEACTIVATED`. Sign-in handshake paths never end a session (`/auth/login` etc.). A bare 401 on a non-handshake path resolves to `SESSION_EXPIRED` [VERIFIED: network/SessionErrors.kt lines 4-12, `resolveErrorCode`].
- Routing: `ApiClient.unwrap` -> `endSessionIfNeeded` -> only if the request carried the CURRENT stored token: `sessionStore.clear()` then `onSessionEnded?.invoke(code)`; `STIOrmocLibraryApp.onCreate` wires that to `libraryRepository.onServerSessionEnded(code)`, which ends the local session and sets `sessionEndReason`; `AppNavGraph`'s `LaunchedEffect(isAuthenticated)` navigates to login; `LoginScreen` shows `sessionEndedMessage(code)`. Text for `SESSION_EXPIRED`: "Your session has ended. Please sign in again." [VERIFIED: ApiClient.kt, STIOrmocLibraryApp.kt, NavGraph.kt, UserFacingErrors.kt lines 86-90].
- After sign-in, `DashboardScreen` runs `refreshStudentData()` (11 parallel loads: books, research, borrowing history, reservations, fines, notifications, print history, print receipts, library schedule, dashboard summary, attendance pass) plus a background push check [VERIFIED: LibraryRepository.kt `refreshStudentData`]. A 404 JSON for every path is enough for "reach the dashboard": failures are recorded per list and `runCatching` swallows the all-failed throw [VERIFIED: DashboardScreen.kt line ~141; spike].
- Starting signed out: `MainActivity` calls `restoreSession()`, which returns false with no network when the store is empty [VERIFIED: AuthSessionRepository.kt `restoreSession` first line `sessionStore.getSession() ?: return false`].

## Theme persistence (CLN-05)

Current state: `ThemeController(initialMode)` with `var themeMode by mutableStateOf(initialMode)`; `rememberThemeController()` uses `rememberSaveable` so the mode survives rotation and process death but not a restart [VERIFIED: ui/theme/ThemeMode.kt]. Callers: `MainActivity` (provider), `DashboardScreen` (sets `themeController.themeMode = ...` at ~332), `PreviewScaffold` (`ThemeController(if (darkTheme) ThemeMode.DARK else ThemeMode.LIGHT)`) [VERIFIED: grep].

Recommended shape (only `ThemeMode.kt` changes; `MainActivity`, `DashboardScreen`, `PreviewScaffold` untouched):
```kotlin
// ThemeMode.kt additions
fun ThemeMode.toStorage(): String = name.lowercase()            // "light" | "dark" | "system"
fun themeModeFromStorage(raw: String?): ThemeMode =              // unknown/null -> SYSTEM (D-01)
    ThemeMode.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ThemeMode.SYSTEM

class ThemePrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("smartlib_theme", Context.MODE_PRIVATE)
    fun get(): ThemeMode = themeModeFromStorage(prefs.getString("theme_mode", null))
    fun set(mode: ThemeMode) { prefs.edit().putString("theme_mode", mode.toStorage()).apply() }
}

class ThemeController(initialMode: ThemeMode = ThemeMode.SYSTEM, private val onChange: (ThemeMode) -> Unit = {}) {
    private var mode by mutableStateOf(initialMode)
    var themeMode: ThemeMode
        get() = mode
        set(value) { if (value != mode) { mode = value; onChange(value) } }
    fun cycleThemeMode() { themeMode = when (themeMode) { LIGHT -> DARK; DARK -> SYSTEM; SYSTEM -> LIGHT } }
}

@Composable fun rememberThemeController(): ThemeController {
    val context = LocalContext.current
    return remember { ThemePrefs(context).let { prefs -> ThemeController(prefs.get(), prefs::set) } }
}
```
Why this satisfies D-04: `remember { }` runs its initializer synchronously during the first composition of `MainActivity.setContent`, so the first composed frame already uses the stored mode (a small file read on the main thread, the same cost class as `CatalogViewPrefs`). Dropping `rememberSaveable` is safe because every recreation re-reads the file the last change wrote (`apply()` is flushed on activity stop; commit is not needed for a UI preference). [ASSUMED: apply() flush behaviour is standard Android; not tested here.]

Known limit to record, not fix: the splash screen and window background are static theme resources (`Theme.STIOrmocLibrary`: `windowSplashScreenBackground=@color/light_background`; `Theme.STIOrmocLibrary.Main`: `android:windowBackground=@color/light_background`, with a `values-night` folder present) [VERIFIED: res/values/themes.xml]. They follow the system, not the saved choice, so a Dark-choosing student on a light system still sees the light splash. The content composed after the splash is correctly dark. D-04 is about the composed frame; do not widen scope.

Stays out of logout clearing: `LogoutClearsStateTest` scans Compose state fields on the repository owners only (`owners(repo)` list), and nothing in `main` deletes arbitrary prefs files on logout (the only `deleteSharedPreferences` call is `SessionStore`'s own two files) [VERIFIED: LogoutClearsStateTest.kt lines 24-48; grep]. A theme held in `ThemeController`/`ThemePrefs` is therefore never touched. Add one assertion anyway (see Validation).

## Common Pitfalls

### Pitfall 1: Sign-in navigation crashes off the main thread under Compose tests
**What goes wrong:** Tapping Sign in under `createEmptyComposeRule`/`createAndroidComposeRule` leaves the app on the login screen with banner "Something went wrong. Please try again." The server received exactly one request and the session is authenticated.
**Why it happens:** `LoginScreen`'s click handler runs in `rememberCoroutineScope().launch { ... repository.login(...) ... goToWorkspace() }`. In production that scope dispatches on the UI thread. In Compose UI tests the composition coroutine context is replaced by the test environment's, so the continuation after `withContext(Dispatchers.IO)` resumes on the IO thread and `NavController.navigate` throws `IllegalStateException: Method setCurrentState must be called on the main thread`, caught by the generic `catch (error: Exception)`. Passing `effectContext = Dispatchers.Main` to the rule does not change this. [VERIFIED: spike logcat stack from `LoginScreenKt.LoginScreen$goToWorkspace(LoginScreen.kt:105)` under `androidx.compose.ui.test.ApplyingContinuationInterceptor`; also reproduced with `createEmptyComposeRule` + `ActivityScenario`.]
**How to avoid:** In `LoginScreen.kt`, change the sign-in `scope.launch {` to `scope.launch(Dispatchers.Main.immediate) {` (import `kotlinx.coroutines.Dispatchers`). Verified: with that change on the password sign-in launch, sign-in and session-end tests pass. The same one-token change applies to the two other launches that end in `goToWorkspace()` (the code-verify handler near line 141 and the device-switch/verify handler near line 222) for consistency; those paths are not exercised in this phase [ASSUMED same behaviour]. In production `Main.immediate` on the main thread is a no-op dispatch.
**Warning signs:** banner "Something went wrong. Please try again." after the first and only login request.
**Staging warning:** `app/src/main/java/auth/LoginScreen.kt` and `app/src/main/java/dashboard/DashboardScreen.kt` already have uncommitted edits by Ethan (colour/theme work: `ElmsCyan` -> `MaterialTheme.colorScheme.onSurface`, 7 changed lines in LoginScreen). The executor must stage only its own hunk (for example `git apply --cached` of a patch containing just the `scope.launch(Dispatchers.Main.immediate)` hunk, or ask Ethan to commit his WIP first). Never `git add` the whole file and never stage the other dirty files listed in `.claude/CLAUDE.md`.

### Pitfall 2: The "Notifications" test hook in CONTEXT.md does not exist as a content description
**What goes wrong:** `onNodeWithContentDescription("Notifications")` finds nothing.
**Why:** `HeaderIconButton` uses `Modifier.clickable(onClick = onClick, onClickLabel = contentDescription)` and the inner `Icon` has `contentDescription = null`; the string is the click action's label, not a `ContentDescription` semantic [VERIFIED: DashboardScreen.kt lines 768-783 (`HeaderIconButton`) and 465-480 (bell)].
**How to avoid:** match `SemanticsActions.OnClick` label (Pattern 4). Verified count: exactly 1 node with click label "Notifications" on the dashboard (the drawer's "Notifications" row does not carry that click label), and 0 with "Messages" [VERIFIED: spike]. Optional production nicety (not required, do not do unless asked): also set `semantics { contentDescription = ... }` so TalkBack announces the button name; out of scope for D-05 "no UI change".

### Pitfall 3: Activity launched before the override is installed
`createAndroidComposeRule<MainActivity>()` starts the activity before `@Before`. Use `createEmptyComposeRule()` and launch the scenario last in `@Before` (Pattern 2).

### Pitfall 4: Leaking state or hitting production between tests
`STIOrmocLibraryApp`, `ApiClient` and the repository are process singletons. A test that signs in leaves `session.isAuthenticated = true` and a stored token, so the next test would start on the dashboard via `restoreSession` (and call `/auth/me`). In `@After`, in this order: `scenario?.close()`, `runBlocking { repository.logout()?.join() }` (the revoke goes to the mock because the override is still set), then `ApiClient.apiOverride = null`, then `server.shutdown()`. If the override were nulled first, the revoke (`/auth/refresh/revoke` or `/auth/device/logout`) would reach the production URL (debug builds use `BuildConfig.API_BASE_URL`, production unless `local.properties` overrides it) [VERIFIED: AuthSessionRepository.kt `logout`/`revokeServerSession`, app/build.gradle.kts]. The spike ran 3 tests in one process this way without cross-contamination.

### Pitfall 5: `floorPlanApi` and cover images still use the production base URL
`ApiClient.floorPlanApi` is built from the lazy production `retrofit`, and `coverImageUrl(path, ApiConfig.baseUrl)` builds image URLs for Coil from the production host [VERIFIED: ApiClient.kt, CatalogRepository.kt line 159, DashboardListsRepository.kt line 186]. The three flows never open the floor plan and the canned data has no cover paths, so nothing leaves the device. Do not add a flow that opens the floor plan or returns cover paths without extending the seam.

### Pitfall 6: Duplicate "Sign in" text
The login screen has "Sign in" as heading and as button label; use `hasText("Sign in") and hasClickAction()`. Fields are found by index of `hasSetTextAction()` (0 = ID, 1 = password); the label `Text` nodes ("Student ID / Employee ID", "Password") are not the editable nodes [VERIFIED: spike semantics dump].

### Pitfall 7: No device
`connectedDebugAndroidTest` needs a booted device; with none it fails. Start the AVD first (below). The task also wipes the app afterwards by default (uninstalls), so a persisted theme from a manual smoke run will not survive a connected-test run [ASSUMED: AGP default uninstall-after-test].

### Pitfall 8: Docs drift
`docs/wiki/build-and-testing.md` states "No instrumented tests exist" and "there is still no MockWebServer". Update it in the same phase (new commands, the `apiOverride` pattern, the emulator start line).

## Firebase / FCM in instrumented runs

- Manifest sets `firebase_messaging_auto_init_enabled=false`, so nothing registers with FCM until the student opts in [VERIFIED: AndroidManifest.xml].
- `FirebasePushClient` is only invoked from `enable()`/`disable()` and `isSupported()`; the tests never opt in. `STIOrmocLibraryApp.onCreate` merely constructs it [VERIFIED: STIOrmocLibraryApp.kt, push/PushClient.kt].
- `app/google-services.json` exists locally (git-ignored); the build applies the google-services plugin only when it exists [VERIFIED: file present; app/build.gradle.kts]. The spike ran with it present: no crash, no interference. On a fresh clone without it, `FirebaseApp.getApps()` is empty so `isSupported()` is false and push UI stays hidden; also fine.
- The background push check after dashboard entry calls the API through `ApiClient.api` and therefore hits the mock, which answers 404 [expected from `refreshStudentData` code; the spike's tests passed with the blanket 404].
- Recommendation: do nothing special. Do not add a no-op `PushClient` injection; `NoPushClient` is not reachable without changing `STIOrmocLibraryApp`. Firebase's own startup traffic (installations) uses its own HTTP stack, not the app's, and is not asserted on [ASSUMED: not observed].

## Gradle / emulator facts

- Wrapper in the working tree is Gradle 9.9.0 (dirty `gradle-wrapper.properties`), AGP 9.0.1, JDK 25 on PATH; the spike built and ran fine on that combination [VERIFIED: gradle-wrapper.properties, `java -version`, spike runs]. No AGP 9 specific workaround was needed for androidTest.
- Dependencies needed: only `mockwebserver` is new; `ui-test-junit4`, `ui-test-manifest` (debugImplementation), `androidx.test.ext:junit`, espresso are already there [VERIFIED: app/build.gradle.kts]. No `testOptions`/orchestrator block is needed.
- AVDs present: `Pixel_5`, `Sti_Api26`; the spike used Pixel_5 (reports API 36) [VERIFIED: `emulator -list-avds`, connected task output "Pixel_5(AVD) - 16"].
- Start (boot took well under 2 minutes; `-no-window` is optional):
  `"$LOCALAPPDATA/Android/Sdk/emulator/emulator.exe" -avd Pixel_5 -camera-back none -camera-front none -no-snapshot` then wait for `adb shell getprop sys.boot_completed` = 1 (use `MSYS_NO_PATHCONV=1` in Git Bash).
- Run: `./gradlew :app:connectedDebugAndroidTest` (all) or `./gradlew :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.stismartlib.<Class>#<method>"` (one test). Spike builds/runs took 32-50 s once warm; first compile of androidTest took 1m38s [VERIFIED: spike logs].
- `compileDebugAndroidTestKotlin` accepts `ApiClient.apiOverride` and `ApiClient.networkInterceptors(...)` (both `internal`) from `androidTest` [VERIFIED: spike compile succeeded; errors were only my own missing import and member call].
- Unit tests unaffected: JVM `ThemeController` tests need no Android classes except the `LocalContext`-using composable, which stays untested on the JVM.

## Code Examples

### Rule that owns the server and the seam (shape for `FakeLibraryServer.kt`)
```kotlin
class FakeLibraryServer : ExternalResource() {
    val server = MockWebServer()
    val expireSession = AtomicBoolean(false)

    override fun before() {
        server.dispatcher = /* Pattern 3 */
        server.start()
        ApiClient.apiOverride = /* Pattern 1 */
    }

    override fun after() {
        // order matters: logout's revoke call must still reach the mock (Pitfall 4)
        runBlocking { STIOrmocLibraryApp.instance.libraryRepository.logout()?.join() }
        ApiClient.apiOverride = null
        server.shutdown()
    }
}
```
Use `RuleChain.outerRule(fake).around(composeRule)` and launch the scenario in the test (or in a small `@Before`) so the activity is closed before `after()` runs: close the scenario explicitly at the start of the rule's `after()`, or keep `scenario.close()` in the test class `@After` which runs before the outer rule's `after()`.

### JVM theme tests (no Android needed)
```kotlin
@Test fun unknownOrMissingStorageMeansSystem() {
    assertEquals(ThemeMode.SYSTEM, themeModeFromStorage(null))
    assertEquals(ThemeMode.SYSTEM, themeModeFromStorage("sepia"))
}
@Test fun everyModeRoundTrips() = ThemeMode.entries.forEach { assertEquals(it, themeModeFromStorage(it.toStorage())) }
@Test fun controllerReportsEveryChangeButNotNoOps() {
    val seen = mutableListOf<ThemeMode>()
    val c = ThemeController(ThemeMode.SYSTEM) { seen += it }
    c.themeMode = ThemeMode.DARK; c.themeMode = ThemeMode.DARK; c.cycleThemeMode()
    assertEquals(listOf(ThemeMode.DARK, ThemeMode.SYSTEM), seen)
}
```
`mutableStateOf` works in JVM unit tests (already used by `LogoutClearsStateTest`'s repository) [VERIFIED: LogoutClearsStateTest.kt imports/uses Compose state].

## State of the Art

| Old Approach | Current Approach | Impact |
|--------------|------------------|--------|
| `rememberSaveable` for a device preference | `remember` + SharedPreferences read in the initializer | survives process death and restarts |
| mockwebserver 3/4 package `okhttp3.mockwebserver` | `mockwebserver3` exists in 4.12 and 5.x | stay on the `okhttp3.mockwebserver` artifact `mockwebserver:4.12.0` matching the app's OkHttp |

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | `createAndroidComposeRule<MainActivity>()` works the same as `createEmptyComposeRule` + `ActivityScenario` once Pitfall 1 is fixed | Pattern 2 | Executor picks the verified `createEmptyComposeRule` shape anyway |
| A2 | The two other `scope.launch` sites ending in `goToWorkspace()` in `LoginScreen.kt` need the same `Dispatchers.Main.immediate` change | Pitfall 1 | Only matters if a later phase tests the code-step flow |
| A3 | `SharedPreferences.apply()` is flushed reliably enough for a UI preference across app close | Theme persistence | A choice made right before a hard kill might be lost; switch to `commit()` if observed |
| A4 | `connectedDebugAndroidTest` uninstalls the app afterwards (wipes prefs) | Pitfall 7 | Only affects manual smoke ordering |
| A5 | Firebase init makes no meaningful network traffic that matters to the tests | Firebase | None for correctness; mock is not involved |

## Open Questions (RESOLVED)

1. **Add `semantics { contentDescription }` to `HeaderIconButton`?** (RESOLVED)
   - What we know: TalkBack currently gets only the click label; the CONTEXT hook name is misleading. 
   - Recommendation: not in scope (D-05 says no UI change). Mention to Ethan as a later accessibility fix.
   - RESOLVED: out of scope per D-05; deferred as a later accessibility fix (not planned in Phase 5).
2. **Commit order for Ethan's WIP in `LoginScreen.kt`.** (RESOLVED)
   - Recommendation: planner should add a first task or a note: stage only the dispatcher hunk by patch; do not include his colour edits.
   - RESOLVED: 05-02 Task 1 stages LoginScreen.kt through an index copy built from HEAD (`git hash-object -w --path` + `git update-index --cacheinfo`), which replaces the stage-by-patch recommendation because his removed import sits next to the new `Dispatchers` import and would share a hunk.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| Android emulator + AVD `Pixel_5` | `connectedDebugAndroidTest` | yes | API 36 AVD (listed with `Sti_Api26`) | `Sti_Api26` for an API 26 pass |
| adb | install/run, boot check | yes | `$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe` | none needed |
| JDK | Gradle | yes | Temurin 25.0.4.1 | - |
| Gradle wrapper / AGP | build | yes | 9.9.0 wrapper (working tree) / AGP 9.0.1 | - |
| `app/google-services.json` | Firebase plugin | yes (git-ignored) | - | build still works without it |
| Maven Central access | download mockwebserver 4.12.0 | yes (resolved in the spike) | 4.12.0 | - |

**Missing dependencies with no fallback:** none. The emulator is not running by default; the executor starts it (command above) and should shut it down afterwards.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4.13.2 (JVM), AndroidX Test JUnit 1.3.0 + Compose ui-test-junit4 (BOM 2024.09.00) + MockWebServer 4.12.0 (device) |
| Config file | none; `testInstrumentationRunner = androidx.test.runner.AndroidJUnitRunner` already set in `app/build.gradle.kts` |
| Quick run command | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.ThemeModeTest"` |
| Full suite command | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:connectedDebugAndroidTest --console=plain` (baseline 264 unit tests per project notes, plus the new ones) |

### Phase Requirements -> Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| CLN-05 | unknown/missing storage -> SYSTEM; every mode round-trips | unit (JVM) | `./gradlew :app:testDebugUnitTest --tests "*ThemeModeTest"` | Wave 0 |
| CLN-05 | controller reports each change once, not no-ops, includes `cycleThemeMode` | unit (JVM) | same | Wave 0 |
| CLN-05 | `ThemePrefs` writes and a new instance reads the same mode (real SharedPreferences) | instrumented, no activity | `./gradlew :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.stismartlib.ThemePrefsTest"` | Wave 0 |
| CLN-05 | theme survives sign-out / session end (not cleared) | instrumented (set DARK, run the session-end flow, read prefs) or unit with fake | within `SignInAndSessionEndTest` or `ThemePrefsTest` | Wave 0 |
| CLN-05 | applied before first frame / after real restart | manual smoke per `.claude/skills/android-visual-verification/SKILL.md`: choose Dark, `adb shell am force-stop com.example.stismartlib`, relaunch, screenshot | manual-only (needs visual check; justified: the splash is a separate static window) | - |
| CLN-06 | exactly one Notifications button, zero Messages on the dashboard top bar | instrumented | `./gradlew :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.stismartlib.SignInAndSessionEndTest#topBarHasOneNotificationsAndNoMessages"` | Wave 0 |
| TEST-05 | sign in (no code step) reaches the dashboard through MockWebServer | instrumented | `...#signInReachesDashboard` | Wave 0 |
| TEST-05 | session-ending reply routes to sign-in, token cleared, session unauthenticated, banner shown | instrumented | `...#sessionEndReturnsToSignIn` | Wave 0 |
| TEST-05 | request recorded by the mock carries `Authorization: Bearer` after sign-in (proves real interceptor path) | instrumented (`server.takeRequest()`), optional extra assert | same class | Wave 0 |
| D-08 | release base URL unchanged | unit | `./gradlew :app:testReleaseUnitTest --tests "com.example.stismartlib.ApiConfigTest"` | exists |
| D-09 | no production host in androidTest | review grep: `grep -rn "vercel.app" app/src/androidTest` returns nothing | manual/CI-less check | - |

### Sampling Rate
- **Per task commit:** quick JVM command for the touched area; `./gradlew :app:testDebugUnitTest --console=plain` after the `ThemeMode.kt` change (keeps the 264-test baseline green; also check `PreviewScaffold` still compiles).
- **Per wave merge:** full unit suites (`testDebugUnitTest`, `testReleaseUnitTest`) plus `:app:connectedDebugAndroidTest` on a booted Pixel_5.
- **Phase gate:** all of the above green, plus the manual theme smoke on the emulator before `/gsd-verify-work`.

### Wave 0 Gaps
- [ ] `app/src/androidTest/java/com/example/stismartlib/FakeLibraryServer.kt` and `UiTestSupport.kt`
- [ ] `app/src/androidTest/java/com/example/stismartlib/SignInAndSessionEndTest.kt` - covers TEST-05, CLN-06
- [ ] `app/src/androidTest/java/com/example/stismartlib/ThemePrefsTest.kt` - covers CLN-05 round trip
- [ ] `app/src/test/java/com/example/stismartlib/ThemeModeTest.kt` - covers CLN-05 logic
- [ ] `mockwebserver` entry in `gradle/libs.versions.toml` and `androidTestImplementation` in `app/build.gradle.kts`

## Security Domain

`security_enforcement` is enabled in `.planning/config.json` (level 1, block on high).

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no change | sign-in logic untouched; tests use fake credentials only |
| V3 Session Management | tested, not changed | the session-end test asserts the token is cleared and the session unauthenticated |
| V4 Access Control | no | - |
| V5 Input Validation | no new input | theme value parsed with a safe default (unknown -> SYSTEM) |
| V6 Cryptography | no | theme is not secret; plain prefs per D-02; session token stays in `EncryptedSharedPreferences` |
| V9 Communications | yes | cleartext only in the debug network config (loopback + emulator host); release config keeps `cleartextTrafficPermitted="false"` and spells out `localhost`/`127.0.0.1` as off [VERIFIED: src/main and src/debug network_security_config.xml] |

### Known Threat Patterns

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Test hook that redirects release traffic | Tampering | None added: `apiOverride` is existing, `internal`, test-only; no new production base-URL setter; `ApiConfigTest` (release) stays green |
| Tests calling production with real accounts | Information disclosure | Override installed before launch; `logout().join()` before nulling override; fake IDs (`TEST0001`); `grep` for the production host in androidTest |
| Session token left in the emulator keystore after tests | Information disclosure | Fake token only; `@After` logout clears it; connected tasks uninstall by default [ASSUMED] |
| Production `LoginScreen` change weakens error handling | Tampering | Only the dispatcher changes; `catch` blocks and `CancellationException` rules untouched |

## Sources

### Primary (HIGH confidence)
- Project files read this session: `.planning/phases/05-.../05-CONTEXT.md`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `app/src/main/AndroidManifest.xml`, both `network_security_config.xml`, `STIOrmocLibraryApp.kt`, `MainActivity.kt`, `ui/theme/ThemeMode.kt`, `network/ApiClient.kt`, `ApiConfig.kt`, `SessionErrors.kt`, `RefreshInterceptor.kt`, `data/AuthSessionRepository.kt`, `LibraryRepository.kt`, `LoginFlow.kt`, `navigation/NavGraph.kt`, `auth/LoginScreen.kt`, `dashboard/DashboardScreen.kt`, `components/PortalUi.kt`, `session/SessionStore.kt`, `push/PushClient.kt`, `res/values/themes.xml`, `ui/feedback/UserFacingErrors.kt`, unit tests `KnownDeviceSignInTest.kt`, `LogoutClearsStateTest.kt`, `CatalogViewModeTest.kt`, `support/TestDoubles.kt`
- Spike (throwaway, reverted): `compileDebugAndroidTestKotlin` and `connectedDebugAndroidTest` on Pixel_5 AVD (API 36): sign in -> dashboard, top-bar assertions, session end -> sign-in with banner, token cleared. Logcat stack proving Pitfall 1.
- repo1.maven.org Maven metadata and POM for `com.squareup.okhttp3:mockwebserver`

### Secondary / Tertiary
- None; no external tutorials relied on.

## Spike evidence (what was run, what was reverted)

Temporarily added `mockwebserver` to the catalog and `app/build.gradle.kts`, created `app/src/androidTest/.../SpikeTest.kt`, and temporarily edited `LoginScreen.kt` (diagnostic log, then `scope.launch(Dispatchers.Main.immediate)`). Results: without the dispatcher change, sign-in fails with the main-thread `IllegalStateException`; with it, `signInReachesDashboard` and the two-stage `sessionEndGoesBackToSignIn` (sign in, flip the flag, tap "Books", land on sign-in with "Your session has ended. Please sign in again.", token null, `isAuthenticated` false) pass. All spike edits were reverted (`git checkout` of the two clean Gradle files, deleted the test, restored `LoginScreen.kt` to Ethan's version: diff unchanged at 3 insertions / 4 deletions). The emulator was shut down.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH - resolved and run in the spike.
- Architecture (apiOverride seam, rule order, hooks): HIGH - run end to end on the target AVD.
- Pitfalls: HIGH for 1, 2, 4, 6 (reproduced); MEDIUM for 7 and the Firebase notes.
- Theme persistence design: MEDIUM-HIGH - straightforward, derived from reading the code, not compiled in this session.

**Research date:** 2026-12-08
**Valid until:** 2027-01-07 (stable stack; re-check if Compose BOM or AGP is bumped, since Pitfall 1 depends on the Compose test dispatcher)
