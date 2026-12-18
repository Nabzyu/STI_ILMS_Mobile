---
last_mapped_commit: 3bf96e22ddd56b4d036ddb42c10a1bc5d3353356
last_mapped_at: 2026-12-09
---
<!-- refreshed: 2026-12-09 -->
# Architecture

**Analysis Date:** 2026-12-09

## System Overview

```text
┌──────────────────────────────────────────────────────────────────────┐
│ Entry: MainActivity (splash gate, start route)                       │
│ `app/src/main/java/com/example/stismartlib/MainActivity.kt`          │
├──────────────────────────────────────────────────────────────────────┤
│ Top-level NavHost: AppNavGraph                                       │
│ `app/src/main/java/navigation/NavGraph.kt`                           │
│   login · activate_account · forgot_password · dashboard/{userType}  │
├──────────────────────────────────────────────────────────────────────┤
│ Dashboard shell + inner NavHost: DashboardScreen                     │
│ `app/src/main/java/dashboard/DashboardScreen.kt`                     │
│ drawer, bottom bar, logout, push-open effect                         │
│   feature screens: `app/src/main/java/dashboard/**`                  │
├──────────────────────────────────────────────────────────────────────┤
│ Facade: LibraryRepository (observable state, UI-facing API)          │
│ `app/src/main/java/data/LibraryRepository.kt`                        │
│   ├─ AuthSessionRepository   `data/AuthSessionRepository.kt`         │
│   ├─ ProfileRepository       `data/ProfileRepository.kt`             │
│   ├─ CatalogRepository       `data/CatalogRepository.kt`             │
│   ├─ DashboardListsRepository `data/DashboardListsRepository.kt`     │
│   ├─ PrintingRepository      `data/PrintingRepository.kt`            │
│   └─ PushRepository          `data/PushRepository.kt`                │
├──────────────────────────────────────────────────────────────────────┤
│ Pure logic: `data/*.kt` (paging, cart sync, schedules, login flow)   │
├──────────────────────────────────────────────────────────────────────┤
│ Network: ApiClient, LibraryApi, FloorPlanApi, RefreshInterceptor     │
│ `app/src/main/java/network/`                                         │
├──────────────────────────────────────────────────────────────────────┤
│ Session: SessionStore (encrypted prefs), SessionActivityTracker      │
│ `app/src/main/java/session/`                                         │
├──────────────────────────────────────────────────────────────────────┤
│ Push (FCM): LibraryMessagingService, PushClient, PushNotifier,       │
│ PushPolicy, PushPreferences, PushNavigation                          │
│ `app/src/main/java/push/`                                            │
└──────────────────────────────────────────────────────────────────────┘
```

## Pattern Overview

**Overall:** Single-module Android app (Jetpack Compose UI) with a repository facade over feature repositories. There is no ViewModel layer. Screens read Compose snapshot state held on the repository and call `suspend` functions from `rememberCoroutineScope()` or `LaunchedEffect`.

**Key Characteristics:**
- One Gradle module `:app` (`settings.gradle.kts`), namespace `com.example.stismartlib`.
- Scope is student and faculty only. Staff and admin roles were removed from the app and are not part of this map except where a `UserType` value remains for routing.
- The repository is created once in `app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt` and lives for the process. It is provided to composables through `LocalLibraryRepository` (`app/src/main/java/data/RepositoryProvider.kt`, `rememberLibraryRepository()`).
- `LibraryRepository` keeps its public surface so screens did not have to change during the split. Internally it delegates to feature repositories declared as `internal val` properties (`LibraryRepository.kt`, lines 51-56): `auth`, `profileRepository`, `printing`, `lists`, `catalog`, `push`.
- Server-driven data with no disk cache. Lists are replaced on load. Only the session (tokens and identity) persists across launches.
- Session handling includes a refresh-token path (`network/RefreshInterceptor.kt`, `data/AuthSessionRepository.kt`) and an idle-timeout / server-ended path that returns the user to sign-in.

## Layers

**Bootstrap and entry:**
- Purpose: build the process-wide object graph and gate the first frame.
- Location: `app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt`, `app/src/main/java/com/example/stismartlib/MainActivity.kt`
- Contains: `Application` subclass with a companion `instance`; `ComponentActivity` with splash gating (`ui/splash/SplashScreen.kt`) and `setContent`.
- Depends on: `session/SessionStore`, `network/ApiClient`, `data/LibraryRepository`.
- Used by: Android framework only.

**Navigation (top level):**
- Purpose: route between auth screens and the single dashboard destination.
- Location: `app/src/main/java/navigation/NavGraph.kt` (`AppNavGraph`), `app/src/main/java/navigation/Screen.kt` (route constants).
- Contains: `Screen.Login` (`login`), `Screen.ActivateAccount` (`activate_account`), `Screen.ForgotPassword` (`forgot_password`), `Screen.Dashboard` (`dashboard/{userType}`, defaults to `STUDENT`).
- Behaviour: a `LaunchedEffect` on `session.isAuthenticated` navigates to login when the session ends on a screen that needs one (`shouldReturnToSignIn`).

**Navigation (dashboard):**
- Purpose: inner `NavHost` for every signed-in feature screen, with drawer and bottom bar.
- Location: `app/src/main/java/dashboard/DashboardRoute.kt` (route constants), `app/src/main/java/dashboard/DashboardScreen.kt` (inner `NavHost`, `drawerItems(userType)`, bottom destinations).
- Contains: `openStackedRoute(...)` for screens reached from overview or push that sit above the bottom-bar tabs, and `navigateDashboardRoute(...)` for tab switches.
- Start destination: `DashboardRoute.Overview` (`"Dashboard"`).

**Feature screens (UI):**
- Purpose: render each feature and collect input.
- Location: `app/src/main/java/auth/`, `app/src/main/java/dashboard/**`, `app/src/main/java/components/`, `app/src/main/java/dashboard/components/`.
- Shared building blocks: `components/PortalScreen.kt`, `components/PortalUi.kt`, `components/AppDialog.kt`, `components/ElmsPullRefresh.kt`, `components/LoadMoreFooter.kt`, `components/DetailLoad.kt`, `dashboard/components/DashboardComponents.kt`.
- Depends on: `LibraryRepository` via `rememberLibraryRepository()`, `ui/feedback`, `ui/format`, theme in `app/src/main/java/com/example/stismartlib/ui/theme/`.

**Repository facade and feature repositories:**
- Purpose: own remote calls, in-memory state, pagination cursors, cart sync, and error text for the UI.
- Facade location: `app/src/main/java/data/LibraryRepository.kt` (`class LibraryRepository`, line 42). It exposes observable state (`session`, `books`, `booksCursor`, `dashboardSummary`, `profile`, and similar) and methods used by screens (`restoreSession()`, `login()`, `refreshStudentData()`, `loadBooks()`, `loadBorrowingHistory()`, `loadFines()`, `loadNotifications()`, `logout()`).
- Feature repositories:
  - `data/AuthSessionRepository.kt` (`class AuthSessionRepository`, line 50): session state, sign-in, refresh, logout. Receives `pushSignOutStep` and a clear-feature-data callback from the facade.
  - `data/ProfileRepository.kt` (line 25): profile and avatar; writes identity under the session write lock.
  - `data/CatalogRepository.kt` (line 30): book catalogue, research, cart, copy details; uses `DashboardListsRepository`.
  - `data/DashboardListsRepository.kt` (line 54): borrowing history, reservations, fines, notifications, clearance lists.
  - `data/PrintingRepository.kt` (line 74): print quote, submit, cancel, history.
  - `data/PushRepository.kt` (line 38): FCM token registration, push preferences, sign-out step (`PushSignOutStep`, line 24).
- Depends on: `network/ApiClient.api`, `network/ApiClient.floorPlanApi`, `session/SessionStore`, `data/models/LibraryModels.kt`, `network/dto/*`, `push/*`.
- Used by: every screen through `rememberLibraryRepository()`.

**Pure logic:**
- Purpose: logic that unit tests exercise directly, with no Android or network dependency.
- Location: `app/src/main/java/data/` - `LoginFlow.kt` (`interpretLoginData`), `Paging.kt` (`PageCursor`, `fetchPages`, `newItems`), `CartSync.kt`, `CartLimit.kt`, `CopyDetails.kt`, `MyBooks.kt`, `DashboardSummary.kt`, `ClearanceSchedule.kt`, `LibrarySchedule.kt`, `FloorPlanData.kt`, `RepositoryHelpers.kt` (`reloadAfterWrite`).
- Push policy and routing: `app/src/main/java/push/PushPolicy.kt`, `push/PushNavigation.kt` (one-shot "open Notifications" request consumed by the dashboard).

**Network:**
- Purpose: turn HTTP into typed results and map failures to app exceptions.
- Location: `app/src/main/java/network/`.
- Contains: `ApiClient.kt` (singleton, Retrofit + OkHttp + Gson), `LibraryApi.kt`, `FloorPlanApi.kt`, `RefreshInterceptor.kt`, `ApiConfig.kt`, `ApiException.kt`, `SessionErrors.kt`, DTOs in `network/dto/`.
- Used by: repositories only.

**Session storage:**
- Purpose: keep the bearer token and identity across launches.
- Location: `app/src/main/java/session/SessionStore.kt` (encrypted prefs), `session/SessionActivityTracker.kt` (idle timeout), `session/InMemorySessionStorage.kt`.
- Used by: `STIOrmocLibraryApp`, `ApiClient`, the repositories.

## Data Flow

### Cold start and session restore

1. `MainActivity` shows the splash and asks the repository to restore (`LibraryRepository.restoreSession()`, `LibraryRepository.kt` line 146), which reads `SessionStore` through `AuthSessionRepository`.
2. If a session exists, the start route is `dashboard/{userType}`; otherwise `login`.
3. `AppNavGraph` (`navigation/NavGraph.kt`) builds the `NavHost` with that start destination.

### Typical screen read

1. A screen calls a repository method inside `rememberCoroutineScope()` (for example `repository.loadBorrowingHistory()`).
2. The feature repository calls `ApiClient.api` (`network/LibraryApi.kt`). The auth interceptor adds the bearer token; `RefreshInterceptor` retries once after a refresh.
3. The response envelope `ApiEnvelope<T>` is unwrapped by `ApiClient.unwrap(...)`, which throws `ApiException` on failure.
4. The repository writes a `mutableStateOf` property; Compose recomposes the screen. Failures set a `*Error` field.

### Write with reload

1. A write (cart checkout, print submit, reservation, profile save) goes to the API.
2. The follow-up reload runs through `reloadAfterWrite` (`data/RepositoryHelpers.kt`) so a failed reload after an accepted write does not report the write as failed. This prevents retries that duplicate print jobs.

### Session end

1. The server ends the session (expired token, idle limit, account deactivated) and `ApiClient.onSessionEnded` fires.
2. `AuthSessionRepository` clears stored state and `session.isAuthenticated` becomes false.
3. `AppNavGraph` returns to `login` with the reason shown on the sign-in screen.

### Push open

1. `push/LibraryMessagingService` receives an FCM message. `PushNotifier` posts the tray notification.
2. Tapping it sets `PushNavigation.pendingOpen`; `dashboard/PushOpenEffect.kt` consumes it and calls `openStackedRoute(DashboardRoute.Notifications.route)`.

**State Management:**
- Global, process-wide state: `LibraryRepository` and its feature repositories.
- Per-screen state: local `remember` / `rememberSaveable` (form fields, dialog visibility). Secrets are never saved.
- Persistence beyond the process: `SessionStore` only.

## User screens vs web portal pages

Web counterparts are in the `JohnBazty/StiOrmocLibrary` repository, read-only, `apps/web/src/App.tsx` (student and faculty routes, lines 104-123 and 193-212) and `apps/web/src/features/**`. Admin, librarian and staff pages are excluded.

Web route prefixes: `/student/*` for students and `/faculty/*` for faculty. Both use the same page components.

### App screen to web page

| App route / screen | App file | Web route (student) | Web page component | Match |
|---|---|---|---|---|
| `Dashboard` (overview) | `dashboard/overview/DashboardOverviewScreen.kt` | `/student/dashboard` | `features/dashboard/UserDashboardPage.tsx` | Same role; app is a mobile summary |
| `BookCatalog` | `dashboard/catalog/BookCatalogScreen.kt` | `/student/library` | `features/catalog/BookCatalog.tsx` | Match |
| `BookDetail` | `dashboard/catalog/BookDetailScreen.kt` | drawer on `/student/library` | `features/catalog/BookDetailDrawer.tsx` | Match (drawer on web, screen in app) |
| `BookCart` | `dashboard/catalog/BookCartScreen.kt` | `/student/cart` | `features/catalog/BookCart.tsx` | Match |
| `ResearchCatalog` | `dashboard/research/ResearchCatalogScreen.kt` | `/student/research` | `features/catalog/ResearchCatalog.tsx` | Match |
| `ResearchDetail` | `dashboard/research/ResearchDetailScreen.kt` | research detail (within `ResearchCatalog`) | `features/catalog/ResearchOverview.tsx` | Match |
| `BorrowingHistory` | `dashboard/history/BorrowingHistoryScreen.kt`, `InLibraryUseSection.kt`, `RenewLoanDialog.kt` | `/student/borrowing` | `features/circulation/BorrowingHistory.tsx`, `InLibraryHistory.tsx`, `RenewLoanDialog.tsx` | Match |
| `BorrowProcess` | `dashboard/borrow/BorrowProcessScreen.kt` | none (checkout is part of `/student/cart`) | `features/circulation/CheckoutPreflightDialog.tsx` (dialog, not a page) | App-only screen; web equivalent is a dialog |
| `ReserveBook` | `dashboard/reserve/ReserveBookScreen.kt` | `/student/reservations` | `features/reservations/StudentReservations.tsx` | Match (route name differs: app "Reservations") |
| `MyBooks` | `dashboard/mybooks/MyBooksScreen.kt` | `/student/my-books` | `features/catalog/MyBooksPage.tsx` | Match |
| `FloorPlan` | `dashboard/floorplan/FloorPlanScreen.kt` | `/student/floor-plan` | `features/floor-plan/FloorPlanImagePage.tsx` | Match |
| `BookLocation/{titleId}` | `dashboard/floorplan/FloorPlanScreen.kt` (with titleId) | `/student/floor-plan` with title focus | `features/floor-plan/ViewLocationButton.tsx`, `FloorMap.tsx` | Match (deep link) |
| `PrintingService` | `dashboard/printing/PrintingServiceScreen.kt` | `/student/printing` | `features/printing/StudentPrintingPage.tsx`, `PrintRequestForm.tsx` | Match |
| `PrintingHistory` | `dashboard/printing/PrintingHistoryScreen.kt` | `/student/printing` (history section) | `features/printing/PrintingReceiptModal.tsx`, `PrintingInvoice.tsx` | Match (web shows history on the same page; confirm during UI review) |
| `Attendance` | `dashboard/qr/AttendanceScreen.kt` | `/student/attendance` | `features/attendance/UserAttendancePage.tsx`, `DashboardQrPass.tsx` | Match |
| `Notifications` | `dashboard/notifications/NotificationsScreen.kt`, `NotificationRoute.kt` | `/student/notifications` | `features/notifications/NotificationCenterPage.tsx` | Match |
| `Fines` | `dashboard/account/FinesScreen.kt` | `/student/fines` | `features/fines/StudentFinesPage.tsx` | Match |
| `Clearance` | `dashboard/account/ClearanceScreen.kt` | `/student/clearance` | `features/clearance/StudentClearancePage.tsx` | Match |
| `Profile` | `dashboard/account/ProfileScreen.kt`, `PhoneNotificationsRow.kt` | `/student/profile` | `features/users/ProfileAvatarPage.tsx` | Match |
| `Search` | `dashboard/search/GlobalSearchScreen.kt`, `SearchPredictions.kt` | none (no user search page in `App.tsx`) | none | App-only screen |
| `ActivateAccount` (`activate_account`) | `auth/ActivateAccountScreen.kt` | `/register` | `features/auth/RegistrationPage.tsx`, `RosterRegistrationForm.tsx` | Match (roster sign-up) |
| `Login` | `auth/LoginScreen.kt`, `auth/LoginCodeStep.kt` | `/login` | `features/auth/LoginPage.tsx`, `OtpCodeInput.tsx` | Match |
| `ForgotPassword` | `auth/ForgotPasswordScreen.kt` | `/forgot-password` | `features/auth/PasswordRecoveryPage.tsx` | Match |

Non-route components used inside screens: `dashboard/schedule/LibraryScheduleViews.kt` (`LibraryScheduleSection`) is embedded in `DashboardOverviewScreen.kt` and `NotificationsScreen.kt`. It has no route. Web counterpart: `features/notifications/LibrarySchedulePage.tsx` at `/student/library-schedule`.

### Web user pages with no app screen

- `/student/transactions` and `/faculty/transactions` (`features/payments/UserPaymentsPage.tsx`): no app screen for payment or transaction history. The app has no payments feature.
- `/student/payments/wallet` and `/payments/result` (`features/payments/PaymentWalletPage.tsx`, `PaymentResultPage.tsx`, `DemoWalletCheckout.tsx`): no app screen. No wallet or payment-result flow exists in the app.
- `/student/library-schedule` and `/faculty/library-schedule` (`features/notifications/LibrarySchedulePage.tsx`): no dedicated app route. Only the embedded `LibraryScheduleSection` exists.
- `/change-password` (`features/auth/ChangePasswordPage.tsx`): no app screen. Confirm whether the app's profile flow covers password change before treating it as a gap.
- `/reset-password` (`features/auth/ResetPasswordPage.tsx`): no app screen. The app's `ForgotPasswordScreen` may cover only the request step; confirm.

### App screens with no web page

- `BorrowProcess` (`dashboard/borrow/BorrowProcessScreen.kt`): web uses a dialog in the cart flow, not a page.
- `Search` (`dashboard/search/GlobalSearchScreen.kt`): no web user search page in `App.tsx`.

### Open items

- The web `/student/printing` page appears to contain history as well as the request form. Confirm whether `PrintingHistoryScreen.kt` maps to a page or a section before closing this row.
- The app `DashboardRoute` names differ from web labels (for example "Reservations" versus `/student/reservations`). This is cosmetic and does not block parity.

## Key Abstractions

**LibraryRepository (facade):**
- Purpose: single UI-facing entry point and state holder.
- Examples: `app/src/main/java/data/LibraryRepository.kt`
- Pattern: facade over feature repositories, observable `mutableStateOf` state, no ViewModel.

**Feature repositories:**
- Purpose: own one slice of server calls and state.
- Examples: `data/AuthSessionRepository.kt`, `data/CatalogRepository.kt`, `data/PrintingRepository.kt`, `data/PushRepository.kt`
- Pattern: class with `internal` access from the facade. Each takes `AuthSessionRepository` to get the token and to participate in sign-out.

**ApiClient and envelope:**
- Purpose: Remote access, envelope unwrapping, error mapping.
- Examples: `app/src/main/java/network/ApiClient.kt`, `network/LibraryApi.kt`
- Pattern: singleton with lazy services plus `ApiEnvelope<T>`.

**Paging:**
- Purpose: load-more pagination for catalogue, research and history lists.
- Examples: `app/src/main/java/data/Paging.kt`
- Pattern: `PageCursor` value object plus pure `fetchPages` helper.

**Shared UI components:**
- Examples: `components/PortalScreen.kt`, `components/ElmsPullRefresh.kt`
- Pattern: composable building blocks used across dashboard screens. Use the existing `Elms*` and `Portal*` components before adding new ones.

**UserType:**
- Examples: `app/src/main/java/data/models/UserType.kt`
- Pattern: enum with `fromServerRole(...)`, stored by name in the dashboard route. Only `STUDENT` and `FACULTY` are in scope.

## Entry Points

**MainActivity:**
- Location: `app/src/main/java/com/example/stismartlib/MainActivity.kt`
- Triggers: launcher intent; push tap intent extras (`PushNavigation.EXTRA_OPEN_NOTIFICATIONS`).
- Responsibilities: splash gating, session restore, start-route selection, top-level composition.

**Application:**
- Location: `app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt`
- Triggers: process start.
- Responsibilities: build `SessionStore`, `ApiClient`, `LibraryRepository`; register the session-ended callback.

**Push service:**
- Location: `app/src/main/java/push/LibraryMessagingService.kt`
- Triggers: FCM message delivery and token refresh.
- Responsibilities: forward tokens to `PushRepository` and post notifications through `PushNotifier`.

**Top-level NavGraph:**
- Location: `app/src/main/java/navigation/NavGraph.kt`
- Responsibilities: `login`, `activate_account`, `forgot_password`, `dashboard/{userType}`.

**Dashboard:**
- Location: `app/src/main/java/dashboard/DashboardScreen.kt`
- Responsibilities: inner `NavHost` (start `Overview`), bottom bar, drawer, logout confirmation, data refresh.

## Architectural Constraints

- **Threading:** Coroutines throughout. Retrofit calls are `suspend`. Repository state is written from coroutine contexts and read on the main thread through Compose snapshot state. The push service runs on the FCM thread and hands off to repositories.
- **Global state:** `STIOrmocLibraryApp.instance` (companion `lateinit`); `ApiClient` singleton with mutable `onSessionEnded` callback; the `LibraryRepository` instance; `PushNavigation` object (`push/PushNavigation.kt`).
- **Facade surface:** Screens depend on the `LibraryRepository` surface. Adding a feature repository must keep that surface stable unless every caller changes in the same change.
- **Single-module build:** all features compile into `:app`.
- **Package names differ from folders:** `auth/LoginScreen.kt` declares `com.example.stismartlib.ui.auth`. Find files by name, not by package path.
- **Preview-only wiring:** `ui/preview/PreviewScaffold.kt` provides a seeded in-memory repository so screens render in `@Preview` without the network.

## Anti-Patterns

### Growing LibraryRepository again

**What happens:** new feature methods added directly to `data/LibraryRepository.kt`.
**Why it's wrong:** the facade was split so each feature has its own file. Adding to the facade reintroduces the god object.
**Do this instead:** add the method to the matching feature repository (`data/*Repository.kt`) and expose it on the facade only if screens need it.

### Showing raw server text in UI

**What happens:** screens display `ApiException.message` directly.
**Why it's wrong:** server messages can leak internals; `sanitizeUserMessage` exists for this.
**Do this instead:** call `userFacingMessage(error, fallback)` from `app/src/main/java/ui/feedback/UserFacingErrors.kt`.

### Swallowing cancellation

**What happens:** `runCatching` around a suspend call catches `CancellationException`.
**Why it's wrong:** cancelled coroutines leave stale errors on screen (review finding WR-04).
**Do this instead:** rethrow `CancellationException` in `runCatching` blocks, as the tests in `app/src/test/java/com/example/stismartlib/ReviewFixesTest.kt` enforce.

## Error Handling

**Strategy:** typed exceptions at the network boundary, user-safe copy at the UI boundary, and state fields for background loads.

**Patterns:**
- `ApiClient.unwrap(...)` for required results and `unwrapOrNull(...)` for optional ones.
- Session-ending codes (`SESSION_EXPIRED`, `ACCOUNT_DEACTIVATED`, `JWT_INVALID`) go through `ApiClient.onSessionEnded` and `network/SessionErrors.kt`.
- Background loads set a `*Error` field on the facade or feature repository.
- Forms catch `ApiException`, show an `ElmsBanner`, and map `fieldErrors` onto fields.

## Cross-Cutting Concerns

**Logging:** `HttpLoggingInterceptor` at BASIC level in `network/ApiClient.kt`. No structured logger.
**Validation:** pure `String?`-returning validators in `auth/LoginRules.kt`; server remains authoritative.
**Authentication:** bearer token from `SessionStore`, refresh through `network/RefreshInterceptor.kt`, idle timeout through `session/SessionActivityTracker.kt`.

---

*Architecture analysis: 2026-12-09*
