# Phase 1: Sign-in Contract and Session End - Pattern Map

**Mapped:** 2026-11-12
**Files analyzed:** 12 (4 new production/support, 5 modified production, 3 new tests; plus docs)
**Analogs found:** 11 / 12

All paths below are under `app/src/` and git-tracked (verified with `git ls-files`). Production sources are in `main/java/`; tests in `test/java/com/example/stismartlib/`.

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match |
|---|---|---|---|---|
| `main/java/session/SessionStorage.kt` (new) | interface | CRUD | `main/java/session/SessionStore.kt` public methods | exact (extract) |
| `main/java/session/SessionStore.kt` (mod: `: SessionStorage`, `override`) | store | CRUD | itself | exact |
| `main/java/network/ApiClient.kt` (mod: interface type, stale-token guard, `endSessionIfNeeded`, 401 default) | service | request-response | itself, lines 30-96 | exact |
| `main/java/data/LibraryRepository.kt` (mod: ctor type, `clearLocalData`, `endLocalSession`, `downloadPdf`, PNG path, login) | repository | CRUD | itself | exact |
| `main/java/data/LoginFlow.kt` (mod: add `loginRequestFor`) | utility | transform | same file (top-level pure fns) | exact |
| `main/java/navigation/NavGraph.kt` (optional `shouldReturnToSignIn`) | utility | transform | `data/LoginFlow.kt` pure-fn style | role-match |
| `test/.../support/FakeSessionStore.kt` (new) | test helper | CRUD | none (no fakes exist) | no analog |
| `test/.../support/StubApi.kt` (new) | test helper | request-response | RESEARCH.md snippet (no codebase analog) | no analog |
| `test/.../SessionEndMappingTest.kt` (new) | test | request-response | `SessionErrorsTest.kt` | role-match |
| `test/.../LoginRequestBodyTest.kt` (new) | test | transform | `SessionErrorsTest.kt` / `LoginFlowTest.kt` | role-match |
| `test/.../LogoutClearsStateTest.kt` (new) | test | CRUD | `ReviewFixesTest.kt` (runBlocking style) | partial |
| `docs/bugs/2026-10-12-sign-in-login-as.md`, `docs/wiki/authentication-and-session.md` | docs | n/a | existing files | n/a |

## Pattern Assignments

### `session/SessionStorage.kt` (interface)

**Analog:** `main/java/session/SessionStore.kt` (lines 18-62). The interface is exactly these signatures; `StoredSession` (lines 10-16) is already Android-free and stays in `SessionStore.kt` or moves with the interface.

```kotlin
package com.example.stismartlib.session
// signatures to extract (SessionStore.kt:22,24,34-40,48,53,57,61)
fun getToken(): String?
fun getSession(): StoredSession?
fun save(token: String, accountId: Int, schoolId: String, fullName: String?, role: String)
fun updateToken(token: String)
fun clear()
fun userType(): UserType   // import com.example.stismartlib.ui.auth.UserType
```
In `SessionStore`: `class SessionStore(context: Context) : SessionStorage` and add `override` to the six methods. No other change; do not touch encryption (Phase 3).

### `network/ApiClient.kt` (service, request-response)

**Analog:** itself. Keep these shapes.

Seam (lines 5, 18, 30-32): change `SessionStore` import/type to `SessionStorage`:
```kotlin
private lateinit var sessionStore: SessionStore
fun initialize(store: SessionStore) { sessionStore = store }
```
Session-end block to refactor into a shared helper used by `unwrap` and the two raw-response sites (lines 88-95):
```kotlin
val isAuthHandshake = isAuthHandshakePath(response.raw().request.url.encodedPath)
val code = resolveErrorCode(errorEnvelope?.code ?: body?.code, response.code(), isAuthHandshake)
...
if (endsSession(code, isAuthHandshake)) {
    if (::sessionStore.isInitialized) sessionStore.clear()
    onSessionEnded?.invoke(code)
}
throw ApiException(message, code, fieldErrors, response.code())
```
Stale-token guard: compare `response.raw().request.header("Authorization")` (format `"Bearer $token"` set at line 41) with `"Bearer ${sessionStore.getToken()}"`; nullable equality so absent==absent counts as a match (Pitfall 5). Only then clear and invoke.

Misleading default (lines 81-87): compute `isAuthHandshake` before `message` and make `401 ->` branch return session wording when `!isAuthHandshake`; keep "Invalid student ID or password." for handshake.

Keep the `if (::sessionStore.isInitialized)` guard idiom. Test-only reset: `onSessionEnded` is a public `var`; `initialize` re-callable.

### `data/LibraryRepository.kt` (repository)

**Analog:** itself.

Ctor seam (lines 85-88): `private val sessionStore: SessionStore` -> `SessionStorage`; `clock` param already injectable (tests pass `{ 0L }`).

`clearLocalData` (lines ~1221-1255) ends with `clearanceError = null` / `lastError = null`. Add the four missing resets in the same one-assignment-per-line style:
```kotlin
isLoading = false
printDocxAutoCountAvailable = true   // match the field's initial value (line ~159)
isPrintSubmitting = false
isClearanceLoading = false
```
`endLocalSession` (lines 411-418): add `clearPendingRecovery()` after `clearLocalData()`.

`downloadPdf` (lines ~1353-1366) non-success branch: call `ApiClient.endSessionIfNeeded(response)` before the `throw ApiException(message = when (response.code()) {... 401 -> "Sign-in is required." ...})`. Keep the 404/403 copy. Attendance PNG path (~line 1050, wrapped in `catch (_: Exception)`): call the helper on non-2xx before the swallow; do not swallow `CancellationException`.

Login (line 252): replace `LoginRequest(schoolId = normalizedSchoolId, password = password, portal = PORTAL_USER)` with `loginRequestFor(schoolId, password)`; `PORTAL_USER` const (line 421) can move to LoginFlow.kt or stay referenced.

### `data/LoginFlow.kt` (utility, transform)

**Analog:** same file: package `com.example.stismartlib.data`, top-level pure functions/types, KDoc only on non-obvious, imports `com.example.stismartlib.network.*`. Add per RESEARCH:
```kotlin
fun loginRequestFor(schoolId: String, password: String): LoginRequest =
    LoginRequest(schoolId = normalizeSchoolId(schoolId), password = password, portal = PORTAL_USER)
```
Imports needed: `com.example.stismartlib.network.dto.LoginRequest` (see `AuthDtos.kt:31-37`); `normalizeSchoolId` lives in `auth/LoginRules.kt` (package `com.example.stismartlib.ui.auth`). Pick one place to normalise and test it.

### `navigation/NavGraph.kt` (optional)

**Analog:** lines 23-37 effect. Extract the condition only:
```kotlin
fun shouldReturnToSignIn(isAuthenticated: Boolean, route: String?): Boolean =
    !isAuthenticated && route != null && route != Screen.Login.route &&
        route != Screen.ActivateAccount.route && route != Screen.ForgotPassword.route
```
and use it inside `LaunchedEffect(isAuthenticated)`; navigate block (`navigate(Screen.Login.route) { popUpTo(0) { inclusive = true } }`) unchanged.

### Tests (all JUnit 4, JVM only)

**Convention analog:** `SessionErrorsTest.kt` lines 1-15: `package com.example.stismartlib`, class per topic, imports `org.junit.Assert.assertEquals/assertFalse/assertTrue` and `org.junit.Test`, method names are camelCase behaviour sentences (`bare401MeansWrongPasswordOnlyOnSignIn`), inline comments for the why (line 48).

**Coroutines:** `ReviewFixesTest.kt` lines 33-41: `= runBlocking { ... }` for suspend calls; `@Test(expected = CancellationException::class)` for expected throws. No `kotlinx-coroutines-test`.

**`SessionEndMappingTest.kt`** (TEST-03): copy case values from `SessionErrorsTest` lines 33-37 and 41-50 (the codes and handshake paths), but drive through `ApiClient.unwrap` with the stub-interceptor `LibraryApi` (RESEARCH.md lines 303-314). `@Before`: `ApiClient.initialize(FakeSessionStore(...))`, `ApiClient.onSessionEnded = { ended += it }`; `@After`: null the callback. Do not touch `ApiClient.api`. Assert `ApiException` via `try/catch` or `assertThrows`-style (JUnit 4.13 has `Assert.assertThrows`).

**`LoginRequestBodyTest.kt`** (TEST-04): parse with `Gson().fromJson(json, JsonObject::class.java)`; assert keys `school_id`, `password`, `portal="user"`, no `login_as`. Wire-level case reuses `StubApi` with an interceptor recording `chain.request().body` into `okio.Buffer`.

**`LogoutClearsStateTest.kt`** (TEST-01): construct `LibraryRepository(FakeSessionStore(), clock = { 0L })`; reflection loop per RESEARCH.md lines 367-373; Pitfall 3 vacuity assertion (>= 30 fields, names `cart`, `books`, `notifications`). Allow-list `sessionEndReason` with a reason comment. `LibraryRepository` fields with `by mutableStateOf` are `<name>$delegate`.

**`support/FakeSessionStore.kt`**: no codebase analog; implement `SessionStorage` over a `var StoredSession?`. Keep `userType()` = `UserType.fromServerRole(getSession()?.role)` as in `SessionStore.kt:61`.

## Shared Patterns

### Error construction
**Source:** `network/ApiException.kt` (message, code default `REQUEST_FAILED`, fieldErrors, httpStatus) and `ApiClient.kt:95`. Throw `ApiException` for local failures; no new `!!`; rethrow `CancellationException`.

### Session-end decision
**Source:** `network/SessionErrors.kt` (`resolveErrorCode`, `endsSession`, `isAuthHandshakePath`). Reuse, never re-implement; the new helper must call these.

### UI message
**Source:** `ui/feedback/UserFacingErrors.kt` (`userFacingMessage`, `sessionEndedMessage`). Never show `ApiException.message` in UI.

### Package mapping
`session/` -> `com.example.stismartlib.session`; `network/`, `data/`, `navigation/` -> `com.example.stismartlib.<dir>`; `auth/` -> `com.example.stismartlib.ui.auth`. Tests live in package `com.example.stismartlib`.

## No Analog Found

| File | Reason |
|---|---|
| `test/.../support/FakeSessionStore.kt` | No fakes or `support/` dir exist; write from the interface |
| `test/.../support/StubApi.kt` | No stubbed-HTTP test exists; use RESEARCH.md snippet (OkHttp interceptor returning a built `Response`, Retrofit + `GsonConverterFactory`) |
| Reflection-guard test | No reflection tests exist; use RESEARCH.md code example |

## Metadata

**Analog search scope:** `app/src/main/java/{network,session,data,navigation}`, `app/src/test/java/com/example/stismartlib/` (26 test classes listed).
**Pattern extraction date:** 2026-11-12
