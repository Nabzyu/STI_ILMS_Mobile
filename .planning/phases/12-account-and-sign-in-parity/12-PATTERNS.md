# Phase 12: Account and Sign-in Parity - Pattern Map

**Mapped:** 2026-12-09
**Files analyzed:** 16 (3 new, 13 modified)
**Analogs found:** 16 / 16 (all analogs are git-tracked; line numbers are from the working tree, where LoginScreen.kt, DashboardScreen.kt, AppDialog.kt and LibraryModels.kt carry Ethan's uncommitted edits)

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match |
|---|---|---|---|---|
| `app/src/main/java/auth/ChangePasswordScreen.kt` (new) | component (screen) | request-response | `auth/ForgotPasswordScreen.kt` (Reset stage) + `auth/ActivateAccountScreen.kt` password step | exact |
| `app/src/main/java/auth/ChangePasswordRules.kt` (new) | utility | transform | `auth/LoginRules.kt` | exact |
| `app/src/test/.../ChangePasswordTest.kt`, `MustChangePasswordTest.kt`, `PasswordResetLinkTest.kt` (new) | test | request-response | `KnownDeviceSignInTest.kt` | exact |
| `app/src/test/.../ChangePasswordRulesTest.kt`, `DeviceSwitchCopyTest.kt` (new) | test | transform | `LoginRulesTest.kt` | exact |
| `auth/ForgotPasswordScreen.kt` (shrink) | component | request-response | itself, Request stage (lines 207-240) | self |
| `auth/LoginScreen.kt` (device dialog, goToWorkspace) | component | request-response | itself lines 105-153 | self |
| `components/AppDialog.kt` (+`confirmBusy`) | component | n/a | itself, signature lines 97-108 | self |
| `data/AuthSessionRepository.kt` | service | request-response | `requestPasswordReset` / `resendLoginCode` (lines 174-193) | exact |
| `data/LibraryRepository.kt` (facade) | service | request-response | existing facade one-liners (lines ~117-125) | self |
| `network/LibraryApi.kt` | route/client | request-response | `passwordRecoveryRequest` (lines 116-117), `deviceSwitch` (99-102) | exact |
| `network/dto/AuthDtos.kt` | model | transform | `LoginData`, `PasswordRecoveryRequest` (lines 44-63, 161-170) | exact |
| `data/models/LibraryModels.kt` (`LibrarySession`) | model | n/a | itself, lines 332-338 | self |
| `data/LoginFlow.kt` | utility | transform | `interpretLoginData` (self) | self |
| `navigation/Screen.kt`, `navigation/NavGraph.kt`, `MainActivity.kt` | route | request-response | `Screen.ForgotPassword` + `composable(...)` blocks | exact |
| `dashboard/account/ProfileScreen.kt`, `dashboard/DashboardScreen.kt` | component | request-response | `SectionCard` item at ProfileScreen line 316-325 | role-match |
| `ui/preview/ScreenPreviews.kt`, `ui/feedback/UserFacingErrors.kt`, `LogoutClearsStateTest.kt`, `SessionErrorsTest.kt`, `SessionRoutingTest.kt` | mixed | n/a | themselves | self |

## Pattern Assignments

### `auth/ChangePasswordScreen.kt` (new, screen, request-response)

**Analog:** `app/src/main/java/auth/ForgotPasswordScreen.kt` (same scaffold, fields, banner handling). Reuse its imports (lines 3-47) minus `rememberSaveable` for password fields.

**Scaffold and header** (lines 151-192): `PortalScreen { Column(fillMaxSize, verticalScroll, padding 16.dp, Arrangement.Center) { StiMark(); Text(eyebrow, style = EyebrowStyle); Text(heading, headlineLarge); Text(intro, onSurface 0.65 alpha, 14.sp) ... } }`. Banner pattern (193-196): `ElmsBanner(message = banner.orEmpty(), tone = ElmsBannerTone.Error)`.

**Password state: `remember`, never `rememberSaveable`** (lines 73-76):
```kotlin
var password by remember { mutableStateOf("") }
var confirmation by remember { mutableStateOf("") }
var showPassword by remember { mutableStateOf(false) }
var passwordError by remember { mutableStateOf<String?>(null) }
```
Copy the `PasswordVisualTransformation`/show-hide `PortalField` usage from the Reset stage of ForgotPasswordScreen (after line 280, not excerpted; read lines 280-398 when implementing, then delete that stage from this file).

**Busy + coroutine + error pattern** (lines 128-149, adapt):
```kotlin
scope.launch {
    try { repository.changePassword(current, new, confirm) /* signs out + navigate Login */ }
    catch (error: ApiException) { banner = userFacingMessage(error, "Your password could not be changed. Try again.") }
    catch (error: Exception) { if (error is CancellationException) throw error; banner = userFacingMessage(error) }
    finally { isBusy = false }
}
```
**Forced mode / D-10:** `val forced = repository.session.mustChangePassword`; `BackHandler(enabled = forced) { repository.logout(); navController.navigate(Screen.Login.route) { popUpTo(0) { inclusive = true } } }`. The logout+navigate lambda is the same one in `NavGraph.kt` lines 70-75. Copy table of web strings from RESEARCH Pattern 4.
**Sign-in-ended guard:** do not add `ChangePassword` to `shouldReturnToSignIn` exclusions (NavGraph lines 18-21).

### `auth/ChangePasswordRules.kt` (new, utility, transform)

**Analog:** `app/src/main/java/auth/LoginRules.kt` (pure top-level functions returning `String?`, null = valid).
```kotlin
fun newPasswordError(password: String, confirmation: String): String? = when {   // lines 22-27, do NOT reword (test-pinned)
    password.length < 8 -> "Use at least 8 characters."
    password.toByteArray(Charsets.UTF_8).size > 72 -> "Use a shorter password (at most 72 characters)."
    password != confirmation -> "The passwords do not match."
    else -> null
}
```
New function: blank current -> `"Enter your current password."`; `length < 8 || mismatch` -> web string `"Use at least 8 characters and matching passwords."`; else delegate to `newPasswordError` only for the 72-byte branch. Put the device-switch copy constants (four strings) in `LoginRules.kt` or a `DeviceSwitchCopy` object next to it. Add a 60-second wait pure function here or beside it.

### `auth/ForgotPasswordScreen.kt` (shrink to one step)

**Analog:** itself. Keep Request stage (lines 207-240) and its field/button shape; change the field to `label = "School ID or registered school email"`, keep `identifier = it.take(254)` (line 212), remove School-ID validation (D-03; current blank check at 225-228 stays but with the web message). Delete: `PasswordResetStage` (line 50), `previewStage`, Verify/Reset stages, `startAgain`, resend countdown, `BackHandler` (123-126), `pendingResetToken` read (72). Countdown pattern to reuse for the 60 s wait (lines 85-90):
```kotlin
LaunchedEffect(stage, resendSecondsLeft) {
    if (/*waiting*/ resendSecondsLeft > 0) { delay(1_000); resendSecondsLeft -= 1 }
}
```
Wait starts only after a successful response (RESEARCH wording section). Button text: `"Send reset link"`, busy `"Sending request…"`, waiting `"Wait one minute before requesting again"`.

### `components/AppDialog.kt` + `auth/LoginScreen.kt` device dialog (VER-01)

**Analog:** `LoginScreen.kt` lines 124-153 (current dialog, quoted above in RESEARCH) and `AppDialog` signature (lines 97-108):
```kotlin
fun AppDialog(visible: Boolean, onDismiss: () -> Unit, type: AppDialogType, title: String, message: String,
    confirmText: String = "OK", dismissText: String? = null, onConfirm: () -> Unit = onDismiss,
    useAccentConfirm: Boolean = ..., isDestructiveConfirm: Boolean = ...)
```
Add `confirmBusy: Boolean = false` at the end (6 call sites, default keeps them compiling). In LoginScreen keep `pendingSwitchToken` set until the `finally` (currently nulled at line 138 before the call), pass `confirmText = if (isSubmitting) DeviceSwitchCopy.Busy else DeviceSwitchCopy.Confirm`. Existing handlers (`leaveCodeStep()` on cancel/failure, `if (error is CancellationException) throw error`) stay. `goToWorkspace()` (lines 105-110) gains the forced branch:
```kotlin
val route = if (repository.session.mustChangePassword) Screen.ChangePassword.route
            else Screen.Dashboard.create(repository.session.userType)
navController.navigate(route) { popUpTo(Screen.Login.route) { inclusive = true } }
```
Notice rendering already exists: `repository.consumeSessionEndReason()?.let { notice = sessionEndedMessage(it) }` (line 91).

### `data/AuthSessionRepository.kt` (service, request-response)

**Analog:** `requestPasswordReset` (lines 183-193) and `resendLoginCode` (174-176):
```kotlin
suspend fun resendLoginCode(challengeId: String): Int = withContext(Dispatchers.IO) {
    ApiClient.unwrap(ApiClient.api.loginResend(LoginResendRequest(challengeId))).resendAfter ?: 60
}
```
Add `requestPasswordResetLink(identifier)` -> `ApiClient.unwrap(ApiClient.api.passwordRecoveryLink(PasswordResetLinkRequest(identifier.trim()))).message` (no uppercase, no `portal`). Add `changePassword(...)` per RESEARCH "Repository call (sketch)": `unwrap`, then `logout()`, then `sessionEndReason = PASSWORD_CHANGED_CODE` (after logout, which nulls it). Delete lines 183-193 and 209-226 (`verifyPasswordResetCode`, `resetPassword`) and `pendingResetToken` (199-200); keep `pendingActivationGrant` and `clearPendingRecovery()` (reduce to the grant only). `completeSignIn(step)` (line 228) and `restoreSession()` gain `mustChangePassword`.

### `network/LibraryApi.kt` (client)

**Analog:** lines 116-123 (replace) and `deviceSwitch` 99-102:
```kotlin
@POST("api/v1/auth/password-recovery/request")
suspend fun passwordRecoveryRequest(@Body body: PasswordRecoveryRequest): Response<ApiEnvelope<PasswordRecoveryChallengeData>>
```
Replace three recovery methods (116-123) and six imports (30-35) with `passwordRecoveryLink` and `changePassword` (signatures in RESEARCH "DTOs and endpoints"). No `@Headers` needed; `/change-password` gets the bearer from the interceptor, `/password-recovery/` is already a handshake path.

### `network/dto/AuthDtos.kt` (model)

**Analog:** `LoginData` (lines 47-63, nullable-with-default fields, KDoc on the non-obvious ones) and `PasswordRecoveryRequest` (161-165). Add `val mustChangePassword: Boolean? = null` to `LoginData` and `MeUser` (lines 152-159, with a one-line KDoc like the neighbours); add the four DTOs from RESEARCH; delete lines 161-192 (six recovery DTOs).

### `data/models/LibraryModels.kt` (`LibrarySession`, lines 332-338)

Add `val mustChangePassword: Boolean = false` as the last constructor param. Keep it inside the session value so `endLocalSession()` (`session = LibrarySession()`) resets it and `LogoutClearsStateTest` needs no new field. Delete `PasswordResetChallenge` (505-509).

### `navigation/Screen.kt`, `NavGraph.kt`, `MainActivity.kt` (routes)

**Analog:** `Screen.kt` line ~15 `object ForgotPassword : Screen("forgot_password")` and `NavGraph.kt` lines 52-54:
```kotlin
composable(Screen.ForgotPassword.route) { ForgotPasswordScreen(navController = navController) }
```
Add `object ChangePassword : Screen("change_password")` and a matching `composable`. Gate effect mirrors lines 31-37 (`LaunchedEffect(isAuthenticated) { ... navController.navigate(...) { popUpTo(0) { inclusive = true } } }`), keyed on `session.mustChangePassword`. Extract a pure `startRouteFor(restored, mustChangePassword, userType)` next to `shouldReturnToSignIn` (line 18) so `SessionRoutingTest` can cover it. Pass `onChangePassword = { navController.navigate(Screen.ChangePassword.route) }` to `DashboardScreen` beside `onLogout` (lines 68-76).

### `dashboard/account/ProfileScreen.kt` (Change password row)

**Analog:** same file, lines 316-325 (item after the phone row, before "Account (read-only)"):
```kotlin
if (repository.showPhoneSwitch) item { PhoneNotificationsRow() }
item {
    SectionCard {
        Text("Account (read-only)", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
```
Insert `item { SectionCard { PortalButton(text = "Change password", ..., variant = PortalButtonVariant.Ghost, onClick = onChangePassword) } }` between them. `ProfileScreen()` and `DashboardScreen` gain `onChangePassword: () -> Unit = {}`.

### Tests (new)

**Analog:** `app/src/test/java/com/example/stismartlib/KnownDeviceSignInTest.kt` for `ChangePasswordTest`, `MustChangePasswordTest`, `PasswordResetLinkTest`:
```kotlin
@Before fun setUp() { store = FakeSessionStore(...); ApiClient.initialize(store); repository = LibraryRepository(store, clock = { 0L }); requests.clear() }
@After  fun tearDown() { ApiClient.apiOverride = null; ApiClient.onSessionEnded = null }
ApiClient.apiOverride = routedLibraryApi(onRequest = { requests.add(it) }) { request ->
    if (request.url.encodedPath == "/api/v1/auth/login") ok(loginReply) else 404 to ""
}
private fun bodyOf(request: Request) = Buffer().also { requireNotNull(request.body).writeTo(it) }.readUtf8().let { JsonParser.parseString(it).asJsonObject }
```
Helpers: `FakeSessionStore`, `signedInSession()`, `routedLibraryApi(...)` in `app/src/test/.../support/TestDoubles.kt` (lines 19, 74, 94). For a signed-in repo use `FakeSessionStore(signedInSession())`. Reset `ApiClient.onPasswordChangeRequired = null` in `@After` if the 403 hook is added. `ChangePasswordRulesTest` / `DeviceSwitchCopyTest` copy `LoginRulesTest.kt` (pure assertEquals on strings). Edit existing: `LogoutClearsStateTest.sessionEndClearsPendingRecoverySecrets` (drop `pendingResetToken` lines), `SessionErrorsTest` (add `/link` handshake and `/change-password` non-handshake assertions; trim `signInCodesHaveFixedCopy` together with `UserFacingErrors.kt` mapping), `SessionRoutingTest` (extend).

## Shared Patterns

### Error handling
**Source:** `ForgotPasswordScreen.kt` lines 139-147 (catch `ApiException` -> `userFacingMessage(error, fallback)`, map `fieldErrors`, generic `Exception` -> `userFacingMessage(error)`, `finally { isBusy = false }`). Add `if (error is CancellationException) throw error` (enforced by `ReviewFixesTest`). Apply to every new suspend call in screens. Server-text pass-through exceptions are listed in RESEARCH "Server-message pass-through caveat" and are edited in `ui/feedback/UserFacingErrors.kt` (add `PASSWORD_CHANGED_CODE` to `sessionEndedMessage`, `PASSWORD_CHANGE_REQUIRED` mapping).

### Repository call shape
**Source:** `AuthSessionRepository.kt` lines 174-176. `withContext(Dispatchers.IO) { ApiClient.unwrap(ApiClient.api.<call>(...)) }`; expose through the `LibraryRepository` facade (keep the facade, per project constraint).

### Sign-out clearing
**Source:** `AuthSessionRepository.logout()` / `endLocalSession()`; guarded by `LogoutClearsStateTest`. New state must live in `LibrarySession` or be cleared by `logout()`.

### Secrets in UI state
**Source:** `ForgotPasswordScreen.kt` lines 64-76 comment and code: ids saved with `rememberSaveable`, passwords with `remember`.

## No Analog Found

| File | Role | Data Flow | Reason |
|---|---|---|---|
| `ApiClient.onPasswordChangeRequired` hook (optional, Pattern 2) | callback | event-driven | Mirror `ApiClient.onSessionEnded` wiring in `STIOrmocLibraryApp.onCreate` and `ApiClient.unwrap` (not excerpted; read `network/ApiClient.kt` near `requestCarriesCurrentToken` when implementing) |
| Instrumented UI test for forced screen (optional) | test | request-response | `FakeLibraryServer` answers only `/api/v1/auth/login`; extend it, no analog for a second route |

## Metadata

**Analog search scope:** `app/src/main/java/{auth,data,network,navigation,dashboard/account,components}`, `app/src/test/java/com/example/stismartlib/`
**Files read:** ForgotPasswordScreen (1-280), LoginRules, NavGraph, LibraryApi (78-127), LoginScreen (85-160), AuthSessionRepository (170-230), AuthDtos excerpts, ProfileScreen (312-329), KnownDeviceSignInTest (1-80), Screen/LibraryModels excerpts
**Not re-read:** details already covered in 12-RESEARCH.md (server contract, wording table, delete/keep inventory); planner should treat that file as authoritative for those.
**Pattern extraction date:** 2026-12-09
