---
last_mapped_commit: 652dd7853d4572014f4b658d4b2f685cfb317a54
last_mapped_at: 2026-11-12
---
<!-- refreshed: 2026-11-12 -->
# Architecture

**Analysis Date:** 2026-11-12

## System Overview

```text
┌──────────────────────────────────────────────────────────────────────┐
│ MainActivity (`app/src/main/java/com/example/stismartlib/MainActivity.kt`)│
│  splash gate → restoreSession() → picks start route                   │
└───────────────────────────────┬──────────────────────────────────────┘
                                │ ProvideLibraryRepository { }
                                ▼
┌──────────────────────────────────────────────────────────────────────┐
│ Top-level NavHost  `navigation/NavGraph.kt` (AppNavGraph)            │
│  login · activate_account · forgot_password · staff_home · dashboard │
├───────────────────────────────┬──────────────────────────────────────┤
│ StaffHomeScreen               │ DashboardScreen (`dashboard/`)        │
│ `dashboard/staff/`            │  own NavHost + drawer + bottom bar    │
│                               │  feature screens in `dashboard/**`    │
│                               │  shared chrome in `components/`       │
└───────────────────────────────┴──────────────────┬───────────────────┘
                                                   │ rememberLibraryRepository()
                                                   ▼
┌──────────────────────────────────────────────────────────────────────┐
│ LibraryRepository (`app/src/main/java/data/LibraryRepository.kt`)     │
│  Compose mutableState fields = UI state + data cache (single instance)│
│  helpers: `data/LoginFlow.kt`, `data/Paging.kt`, `data/CartSync.kt`,  │
│           `data/DashboardSummary.kt`, `data/MyBooks.kt`, …            │
└──────────────┬───────────────────────────────────┬───────────────────┘
               │                                   │
               ▼                                   ▼
┌───────────────────────────────┐   ┌───────────────────────────────────┐
│ ApiClient (`network/ApiClient.kt`)│ │ SessionStore (`session/SessionStore.kt`)│
│  Retrofit + OkHttp + Gson      │   │  EncryptedSharedPreferences: JWT +  │
│  LibraryApi / FloorPlanApi     │   │  identity (role, accountId)         │
└───────────────┬───────────────┘   └───────────────────────────────────┘
                ▼
   https://sti-ormoc-smart-library.vercel.app/api/v1/...
   (base URL from `API_BASE_URL` BuildConfig field; see `network/ApiConfig.kt`)
```

## Pattern Overview

**Overall:** Single-module Android app, Jetpack Compose UI with a Navigation-Compose graph, and one large, Application-scoped repository that acts as both the data source and the observable state holder. There are no ViewModels and no offline database.

**Key Characteristics:**
- One Gradle module, `:app` (`settings.gradle.kts`, `app/build.gradle.kts`). `namespace` and `applicationId` are `com.example.stismartlib`.
- The repository is created once in `STIOrmocLibraryApp.onCreate()` (`app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt`) and lives for the process. No `ViewModel` class exists anywhere under `app/src/main/java` (verified by search).
- Screens read repository state directly through `mutableStateOf` / `mutableStateListOf` properties. Recomposition is driven by Compose snapshot state, not by Flows or LiveData.
- Screens hold only transient UI state (`remember { mutableStateOf(...) }`) and call `suspend` repository functions from `rememberCoroutineScope()` or `LaunchedEffect`.
- Server-driven data with no disk cache. Lists are replaced wholesale on load; only the JWT and basic identity persist.
- The UI shell is chosen by role: staff go to `StaffHomeScreen`; students and faculty go to `DashboardScreen`.

## Layers

**Application / composition root:**
- Purpose: Create the session store, configure the API client, and build the single repository.
- Location: `app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt`, `app/src/main/java/com/example/stismartlib/MainActivity.kt`
- Contains: `Application` subclass with a companion `instance`; `ComponentActivity` that owns splash gating and `setContent`.
- Depends on: `session/SessionStore`, `network/ApiClient`, `data/LibraryRepository`
- Used by: Android framework only.

**Navigation:**
- Purpose: Route between top-level shells and, inside the dashboard, between feature screens.
- Location: `app/src/main/java/navigation/NavGraph.kt` (top level, `AppNavGraph`), `app/src/main/java/navigation/Screen.kt` (route constants), `app/src/main/java/dashboard/DashboardRoute.kt` (inner routes), `app/src/main/java/dashboard/DashboardScreen.kt` (inner `NavHost`, drawer, bottom bar).
- Contains: `composable(...)` declarations, `NavHost`, route strings.
- Depends on: Screen composables.
- Used by: `MainActivity`.

**UI screens:**
- Purpose: Render each feature and collect user input.
- Location: `app/src/main/java/auth/`, `app/src/main/java/dashboard/**`, `app/src/main/java/components/`, `app/src/main/java/dashboard/components/`
- Contains: `@Composable` screens plus file-local helpers. Shared building blocks are `PortalScreen`, `PortalUi`, `PortalButton`, `ElmsBanner`, `SectionCard`, `AppDialog`, `ElmsPullRefresh`, `LoadMoreFooter`, `DetailLoad`.
- Depends on: `LibraryRepository` (via `rememberLibraryRepository()`), `ui/feedback`, `ui/format`, the theme in `com/example/stismartlib/ui/theme/`.
- Used by: navigation layer.

**Repository (state + domain logic):**
- Purpose: Own every remote call, the in-memory cache, pagination cursors, cart sync, and error text for the UI.
- Location: `app/src/main/java/data/LibraryRepository.kt` (about 1,390 lines, one class), with supporting pure-logic files in `app/src/main/java/data/`.
- Contains: `class LibraryRepository(sessionStore)` with observable properties such as `session`, `books`, `booksCursor`, `dashboardSummary`, `profile`, `attendancePass`, `catalogViewer`; methods like `restoreSession()`, `login()`, `refreshStudentData()`, `loadBooks()`, `loadBorrowingHistory()`, `loadFines()`, `loadNotifications()`, `onServerSessionEnded()`, `logout()`, `setUserType()`.
- Depends on: `network/ApiClient.api`, `network/ApiClient.floorPlanApi`, `session/SessionStore`, `data/models/LibraryModels.kt`, `network/dto/*`.
- Used by: every screen through `rememberLibraryRepository()`.

**Pure helpers (data layer, no Android or Compose dependencies where avoidable):**
- Purpose: Logic that unit tests can exercise directly.
- Location: `app/src/main/java/data/` - `LoginFlow.kt` (`interpretLoginData`), `Paging.kt` (`PageCursor`, `fetchPages`, `newItems`), `CartSync.kt`, `CartLimit.kt`, `CopyDetails.kt`, `MyBooks.kt`, `DashboardSummary.kt`, `ClearanceSchedule.kt`, `LibrarySchedule.kt`, `FloorPlanData.kt`.
- Used by: `LibraryRepository` and the test suite under `app/src/test/java/com/example/stismartlib/`.

**Network:**
- Purpose: Turn HTTP into typed results and map failures to app exceptions.
- Location: `app/src/main/java/network/`
- Contains: `ApiClient` (singleton, Retrofit, OkHttp with an auth interceptor, Gson), `LibraryApi` (main Retrofit interface), `FloorPlanApi` (floor-plan endpoints), `ApiConfig` (base URL), `ApiException`, `SessionErrors`, and DTOs in `network/dto/`.
- Depends on: `session/SessionStore` (read the token via `initialize(store)`).
- Used by: `LibraryRepository` only.

**Session persistence:**
- Purpose: Keep the JWT and identity across launches.
- Location: `app/src/main/java/session/SessionStore.kt`, `app/src/main/java/session/SessionActivityTracker.kt`
- Contains: `SessionStore` backed by `EncryptedSharedPreferences` (`androidx.security:security-crypto`), with `getToken()`, `save(...)`, `updateToken(...)`, `clear()`, `userType()`.
- Used by: `STIOrmocLibraryApp`, `ApiClient`, `LibraryRepository`.

## Data Flow

### Cold start and session restore

1. `MainActivity.onCreate()` calls `installSplashScreen()`. `setKeepOnScreenCondition { keepSplashVisible }` holds the system splash (`app/src/main/java/com/example/stismartlib/MainActivity.kt`).
2. A `lifecycleScope` coroutine calls `repository.restoreSession()`. That reads the stored token and calls `GET api/v1/auth/me` to confirm it.
3. `startDestination` is computed: restored staff → `staff_home`; restored student/faculty → `dashboard/{userType}`; otherwise `login`. Then `keepSplashVisible = false`.
4. `setContent` renders the theme, then `ProvideLibraryRepository { AppNavGraph(startDestination) }` (`app/src/main/java/data/RepositoryProvider.kt`).

### Typical screen read or write

1. A screen calls `val repo = rememberLibraryRepository()`.
2. It triggers a load from `LaunchedEffect` or a click handler, for example `repo.loadBooks()` in `app/src/main/java/data/LibraryRepository.kt`.
3. The repository calls `ApiClient.api.<endpoint>()` (`app/src/main/java/network/LibraryApi.kt`). The OkHttp interceptor attaches the bearer token from `SessionStore`.
4. The response is unwrapped with `ApiClient.unwrap` / `unwrapPage` / `unwrapOrNull` (`app/src/main/java/network/ApiClient.kt`). Errors become `ApiException` with user copy from `ui/feedback/UserFacingErrors.kt`.
5. The repository assigns its observable property. Compose recomposes every screen that reads it.

### Dashboard entry

`DashboardScreen` calls `repository.setUserType(userType)` and, keyed on `session.accountId`, runs `refreshStudentData()` (`app/src/main/java/data/LibraryRepository.kt`). That loads each list in sequence. Catalogue, research, and attendance screens load their own data on open.

### Session expiry

`ApiClient.onSessionEnded` is set in `STIOrmocLibraryApp.onCreate()` to call `libraryRepository.onServerSessionEnded(code)`. The API client invokes it when the server reports an ended session (`app/src/main/java/network/ApiClient.kt`). The repository ends the local session and sets `sessionEndReason`, which the login screen consumes once (`app/src/main/java/data/LibraryRepository.kt`).

**State Management:**
- Global, process-wide state lives on `LibraryRepository`. Examples: `session`, `sessionEndReason`, `isLoading`, `lastError`, `booksCursor`, `dashboardSummary`.
- Per-screen state is local `remember` state. Examples: form fields, dialog visibility.
- Persistence beyond the process is limited to `SessionStore` (token and identity). Cart and list data are refetched.

## Key Abstractions

**`LibraryRepository`:**
- Purpose: Single source of truth for the app. It is also the state holder.
- Examples: `app/src/main/java/data/LibraryRepository.kt`
- Pattern: Repository plus observable state, no ViewModel. Accessed through `LocalLibraryRepository` (`app/src/main/java/data/RepositoryProvider.kt`).

**`ApiClient` and the Retrofit interfaces:**
- Purpose: Remote access, unwrapping envelopes, mapping errors.
- Examples: `app/src/main/java/network/ApiClient.kt`, `app/src/main/java/network/LibraryApi.kt`, `app/src/main/java/network/FloorPlanApi.kt`
- Pattern: Singleton object with `by lazy` service instances, plus an `ApiEnvelope<T>` response wrapper.

**`PageCursor` and `fetchPages`:**
- Purpose: Load-more pagination shared by catalogue, research, and history lists.
- Examples: `app/src/main/java/data/Paging.kt`, cursors on `LibraryRepository` (`booksCursor`, `researchCursor`, `historyCursor`)
- Pattern: Cursor value object plus a pure fetch helper that tests cover.

**`PortalScreen` / `PortalUi` / `ElmsBanner`:**
- Purpose: Common page scaffold and visual components.
- Examples: `app/src/main/java/components/PortalScreen.kt`, `app/src/main/java/components/PortalUi.kt`, `app/src/main/java/components/ElmsPullRefresh.kt`
- Pattern: Composable building blocks used across dashboard screens.

**`UserType`:**
- Purpose: Role model that drives shell selection and drawer contents.
- Examples: `app/src/main/java/auth/UserType.kt`
- Pattern: Enum with `fromServerRole(...)`. Stored as an enum name in the nav route.

## Entry Points

**`MainActivity`:**
- Location: `app/src/main/java/com/example/stismartlib/MainActivity.kt`
- Triggers: Launcher intent (declared in `app/src/main/AndroidManifest.xml`).
- Responsibilities: Splash gating, session restore, start-route selection, top-level composition.

**`STIOrmocLibraryApp`:**
- Location: `app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt`
- Triggers: Process start.
- Responsibilities: Build `SessionStore`, `ApiClient`, and `LibraryRepository`; register the session-ended callback.

**`AppNavGraph`:**
- Location: `app/src/main/java/navigation/NavGraph.kt`
- Triggers: Composition from `MainActivity`.
- Responsibilities: Top-level routes: `login`, `activate_account`, `forgot_password`, `staff_home`, `dashboard/{userType}`.

**`DashboardScreen`:**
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

**What happens:** `app/src/main/java/data/LibraryRepository.kt` is about 1,390 lines and holds nearly every feature's state and network calls (books, research, history, fines, printing, profile, floor plan, attendance, notifications).
**Why it's wrong:** Every new feature adds fields and methods to one class. Reviewing and testing it gets harder, and unrelated screens recompose when shared state changes.
**Do this instead:** Put pure parsing and rules in a focused file under `app/src/main/java/data/` (for example `data/Paging.kt` or `data/CartSync.kt`). Add the thin state and `suspend` call in `LibraryRepository` and keep the mapping logic out of it.

### Growing the repository's surface without a convention

**What happens:** The repository is the only supported path to the network, so every new endpoint becomes another method on the same class.
**Why it's wrong:** The class grows with each feature (see above).
**Do this instead:** Keep screens on `rememberLibraryRepository()` and never import `network.ApiClient` from a screen. Only `app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt` and `app/src/main/java/data/` should touch `ApiClient`.

## Error Handling

**Strategy:** The network layer turns failures into `ApiException` (`app/src/main/java/network/ApiException.kt`). The repository stores a user-facing message in `lastError` or a feature-specific error field such as `myBooksError`, `fineReceiptsError`, or `inLibraryError`. The UI shows it through `ElmsBanner` or `AppDialog`.

**Patterns:**
- `ApiClient.unwrap(...)` for required results and `unwrapOrNull(...)` for optional ones (`app/src/main/java/network/ApiClient.kt`).
- `userFacingMessage()` in `app/src/main/java/ui/feedback/UserFacingErrors.kt` turns technical errors into copy. `sanitizeUserMessage()` removes raw server text.
- Expired or revoked sessions are routed through `ApiClient.onSessionEnded` and `SessionErrors` (`app/src/main/java/network/SessionErrors.kt`).

## Cross-Cutting Concerns

**Logging:** OkHttp logging interceptor is a declared dependency (`app/build.gradle.kts`). No app logging framework is in use.
**Validation:** Input rules live in pure functions such as `auth/LoginRules.kt` and `data/CartLimit.kt`. Tests in `app/src/test/java/com/example/stismartlib/` cover them.
**Authentication:** Bearer token attached by the OkHttp interceptor in `ApiClient`. Token and identity persisted in `session/SessionStore.kt` using encrypted preferences. Login uses a two-step code flow (`auth/LoginCodeStep.kt`, `data/LoginFlow.kt`).

---

*Architecture analysis: 2026-11-12*
