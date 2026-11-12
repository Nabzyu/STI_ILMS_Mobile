# Phase 1: Sign-in Contract and Session End - Research

**Researched:** 2026-11-12
**Domain:** Android (Kotlin, Compose, Retrofit/OkHttp) auth contract, session-end handling, JVM unit testing without Robolectric/MockK
**Confidence:** HIGH (code read this session, live probe run this session); MEDIUM on a few behaviours that need an emulator or a real account (see Assumptions Log)

## User Constraints

No CONTEXT.md exists (user chose to continue without discuss-phase). Constraints come from `.claude/CLAUDE.md` and `.planning/PROJECT.md`:

- Production API only; the app cannot change server contracts.
- Keep the `LibraryRepository` facade (no repository split in this phase; that is CLN-01, Phase 4).
- minSdk 26 stays.
- No secrets in git; no student personal data in logs, docs or the vault. Probes use obviously fake IDs only.
- Each change keeps the existing 104 unit tests green; new logic gets a test in the same change.
- Do not add new `!!`. Coroutine code must rethrow `CancellationException`. Screens use `userFacingMessage(...)`, never raw `ApiException.message`.
- New library versions go in `gradle/libs.versions.toml` (this phase should need none).

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| REL-03 | Server session-ending codes return the student to sign-in at once | Routing already exists (`AppNavGraph` effect). Real gaps found: raw-response paths bypass `unwrap`, and a stale-token race (Pitfalls 1 and 2). Needs tests plus an emulator check. |
| REL-04 | Bare 401 on a protected route ends the session, not "Invalid student ID or password" | Already mapped to `SESSION_EXPIRED` by `resolveErrorCode`. Remaining defect: the exception message text for that case is still "Invalid student ID or password." (see (c)). Pin with a test. |
| REL-05 | Sign-in body matches the live contract; bug report and wiki agree | Live probe done this session: `portal` alone, `login_as` alone, both, or neither all pass validation today. See (d). Bug report is stale. |
| TEST-01 | Test proves logout and server session end clear every in-memory list, the cart and cached viewer data | `clearLocalData` misses 4 state fields. A reflection guard test is JUnit-only (see (a), (e)). |
| TEST-03 | Tests cover `ApiClient` mapping: coded 401, bare 401, deactivation, revoke | Doable with a stub `OkHttpClient` interceptor, no new dependency (see (e)). Needs a small `SessionStorage` seam. |
| TEST-04 | Test pins the sign-in request body | Extract a pure `loginRequestFor(...)` and assert Gson output plus wire body via the stub client (see (d), (e)). |
</phase_requirements>

## Summary

Phase 1 is smaller than `CONCERNS.md` suggests, because the main behaviour is already in the code. `CONCERNS.md` (written the same day) says a bare 401 maps to `INVALID_CREDENTIALS` and that the screen stays open after a session end. Neither is true at HEAD: `resolveErrorCode` returns `SESSION_EXPIRED` for a bare 401 off the sign-in endpoints, `ApiClient.unwrap` clears the store and fires `onSessionEnded`, and `AppNavGraph` has a `LaunchedEffect(isAuthenticated)` that pops to `login`. `docs/wiki/authentication-and-session.md` already describes this correctly. What is missing is proof (tests), plus a handful of real defects around the edges: raw-response endpoints that never end the session, a stale-token race that can sign out the wrong account, four state fields that `clearLocalData` does not reset, and a misleading default message on the bare-401 exception.

The sign-in contract question is settled by a live probe run today (2026-11-12) against production with a fake ID: the server now accepts `portal: "user"` alone (the app's current body), `login_as: "Student"` alone, both together, and neither. It rejects an invalid `portal` value with a 422 naming `portal`. The October bug report (`login_as` required) describes a server state that no longer exists, so the fix is to correct the bug report and keep the code body `portal: "user"`, which the wiki already documents. The probe used wrong credentials on a fake ID, so it proves validation only; a real student signing in on the emulator (with the emailed code) is the remaining human check.

Testing is feasible with JUnit only. `LibraryRepository` can be built in a plain JVM test if `SessionStore` (which needs a `Context`) is hidden behind a small interface. The "fails if any list is left uncleared" guard can be written by reflection over the repository's Compose state delegates, so a newly added list that nobody clears makes the test fail by name. `ApiClient.unwrap` can be driven with real Retrofit calls against a stub `OkHttpClient` interceptor, so no MockWebServer dependency is needed.

**Primary recommendation:** Add a `SessionStorage` interface, a pure `loginRequestFor()`, a reflection-based clear-everything guard, and an interceptor-stubbed `ApiClient` mapping test; fix the four uncleared fields, the stale-token race and the raw-download 401 path; correct the bug report to match the probe; keep `portal: "user"`.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Sign-in request body | Network layer (`LibraryApi`/DTO, built in repository) | Backend (validates) | Client builds it; server contract owns the rules. |
| Error code mapping (coded/bare 401) | Network layer (`ApiClient`, `SessionErrors.kt`) | — | One place maps HTTP + envelope to `ApiException`. |
| Ending the session (clear token, callback) | Network layer (`ApiClient.unwrap`) | Session storage (`SessionStore`) | Detected where the response is parsed. |
| Clearing in-memory account data | Repository (`LibraryRepository.clearLocalData`) | — | The repository owns all account-scoped state. |
| Returning to sign-in screen | Navigation (`AppNavGraph` effect) | `LoginScreen` (shows reason) | Observes `session.isAuthenticated`. |

## Standard Stack

### Core (already in the project, no additions needed)
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| JUnit | 4.13.2 | Unit tests | Already declared as `testImplementation(libs.junit)` [VERIFIED: gradle/libs.versions.toml:5, 27] |
| Retrofit + converter-gson | 2.11.0 | Real `LibraryApi` calls in tests via a stub client | Same stack as production |
| OkHttp | 4.12.0 | Stub `Interceptor` returning canned responses | Already a main dependency, so on the test classpath |
| kotlinx-coroutines | 1.9.0 | `runBlocking` in tests (as `ReviewFixesTest` does) | No `kotlinx-coroutines-test` needed |
| Compose runtime | BOM 2024.09.00 | `mutableStateOf`/`mutableStateListOf` work in plain JVM tests | [ASSUMED] standard behaviour; first test run confirms |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Interceptor-stubbed Retrofit | OkHttp `MockWebServer` 4.12.0 | Adds a dependency; the app's Retrofit base URL is fixed in `ApiConfig`, so the test would build its own Retrofit anyway. Not needed. Maven artifacts cannot be checked with the npm/pypi/crates legitimacy seam. |
| Reflection guard for "all state cleared" | A hand-written list of fields in the test | A hand-written list does not fail when someone adds a new list, which is the exact failure `CONCERNS.md` warns about. |
| Robolectric / MockK | — | Out of scope; project rule is JUnit only. |

**Installation:** none. No new packages in this phase.

## Package Legitimacy Audit

No external packages are added in this phase, so no legitimacy check was run.

**Packages removed due to [SLOP] verdict:** none
**Packages flagged as suspicious [SUS]:** none

*If the planner later decides to add `okhttp3:mockwebserver`, it is `[ASSUMED]` (Maven is not covered by the `package-legitimacy` seam) and needs a `checkpoint:human-verify` task. This research recommends against it.*

## Architecture Patterns

### Current session-end flow (verified by reading the code)

```
 any screen -> repository.loadX() -> ApiClient.api.X()  (suspend, IO thread)
                                          |
                          authInterceptor adds "Authorization: Bearer <token>"
                                          |
                        server answers 401/403 {code: JWT_INVALID|...}  or bare 401
                                          |
                          ApiClient.unwrap(response)
                           - code = resolveErrorCode(serverCode, http, isAuthHandshake)
                           - endsSession(code, isAuthHandshake)?
                                 yes -> sessionStore.clear(); onSessionEnded(code)
                                          |   (still on the IO thread)
                                          v
                   LibraryRepository.onServerSessionEnded(code)
                     if !session.isAuthenticated return
                     endLocalSession(): cancel ping job, tracker.stop, store.clear,
                                        clearLocalData(), session = LibrarySession()
                     sessionEndReason = code
                                          |
                      Compose snapshot: session.isAuthenticated -> false
                                          v
              AppNavGraph LaunchedEffect(isAuthenticated): navigate(Login){popUpTo(0)}
                                          v
              LoginScreen LaunchedEffect(Unit): consumeSessionEndReason() -> banner copy
```

Code is thrown as `ApiException(message, code, fieldErrors, httpStatus)` after the callback runs, so the calling screen also receives a failure and `userFacingMessage` maps session-ending codes to session copy.

### Recommended changes (smallest set that fully solves the phase)

1. **`SessionStorage` interface** in `session/` (`getToken`, `getSession`, `save`, `updateToken`, `clear`, `userType`). `SessionStore` implements it. `ApiClient.initialize(...)` and the `LibraryRepository` constructor take the interface. `STIOrmocLibraryApp` and `PreviewScaffold` keep passing `SessionStore`, so they do not change. This is the only seam needed for TEST-01 and TEST-03.
2. **`loginRequestFor(schoolId, password)`** pure function in `data/LoginFlow.kt` returning `LoginRequest(schoolId, password, portal = "user")`. `LibraryRepository.login` calls it. This is what TEST-04 pins.
3. **Stale-token guard in `ApiClient.unwrap`:** only end the session if the token the failing request carried equals the store's current token (see Pitfall 2).
4. **`clearLocalData` completeness:** reset `isLoading`, `printDocxAutoCountAvailable`, `isPrintSubmitting`, `isClearanceLoading`; also call `clearPendingRecovery()` from `endLocalSession` (see (a)).
5. **Raw-response 401s:** make `downloadPdf` and the attendance PNG path end the session on 401 (see Pitfall 1). Smallest fix: a single `ApiClient.endSessionIfNeeded(response)` used by `unwrap` and by those two sites.
6. **Default message:** for a non-handshake 401 with no server message, use session wording instead of "Invalid student ID or password."
7. **Docs:** rewrite `docs/bugs/2026-10-12-sign-in-login-as.md` status and body table to the 2026-11-12 probe; keep `docs/wiki/authentication-and-session.md` (it already says `portal: "user"`), add the probe date.
8. **Optional (cheap, makes REL-03 routing unit-testable):** extract the `LaunchedEffect` condition into `fun shouldReturnToSignIn(isAuthenticated: Boolean, route: String?): Boolean`.

### Anti-Patterns to Avoid
- **Asserting the clear list by hand:** a test that names fields by hand cannot fail for a field added later. Use the reflection guard.
- **Reading `ApiException.message` in UI:** it can hold server text or the misleading default. Use `userFacingMessage`.
- **Testing `ApiClient` through its lazy `api`:** it binds to the production base URL. Build a test Retrofit with a stub client and call `ApiClient.unwrap` on its responses.
- **Leaving `ApiClient` global state set between tests:** `ApiClient` is an `object`; reset `onSessionEnded` and the store in `@After`.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Fake HTTP server for tests | A socket server | A stub `okhttp3.Interceptor` that returns a built `Response` | In-process, no dependency, exercises the real Retrofit/Gson path |
| JSON body assertion | String comparison of hand-built JSON | `Gson().fromJson(body, JsonObject)` then compare keys/values | Key order does not matter; null fields are omitted |
| Detecting "new field not cleared" | A maintained field list | Reflection over `*$delegate` fields | Self-updating |

**Key insight:** the behaviour exists; the phase is mostly about locking it with tests and closing three small holes. Resist rewriting `ApiClient` or navigation.

## (a) Repository state fields and whether they are reset

Source read: `app/src/main/java/data/LibraryRepository.kt` lines 90-171 (fields) and 1220-1255 (`clearLocalData`), plus 411-418 (`endLocalSession`) and 501-504 (`logout`). `logout()` calls `endLocalSession()`; `onServerSessionEnded` and the idle path also call `endLocalSession()`, so all three paths share one clear. [VERIFIED: LibraryRepository.kt:356-360, 406-418, 501-504]

`endLocalSession()` body, verbatim [VERIFIED: LibraryRepository.kt:411-418]:
```
activityJob?.cancel()
activityJob = null
activityTracker.stop()
sessionStore.clear()
clearLocalData()
session = LibrarySession()
```

| Field (line) | Reset today | Note |
|---|---|---|
| `session` (90) | Yes | `session = LibrarySession()` in `endLocalSession` |
| `sessionEndReason` (93) | Intentionally kept | Set after the clear so the login screen can show it; `logout()` nulls it |
| `isLoading` (102) | **NO** | Gap. Private set. Normally reset by `refreshStudentData`'s `finally`, but not guaranteed on every path. |
| `lastError` (105) | Yes | |
| `cart` (108), `books` (109), `research` (110), `borrowingHistory` (111), `fines` (112), `fineReceipts` (113), `myBooks` (114) | Yes | `.clear()` |
| `myBooksError` (115), `fineReceiptsError` (123), `inLibraryError` (130) | Yes | |
| `booksCursor` (117), `researchCursor` (119), `historyCursor` (121) | Yes | `PageCursor()` |
| `catalogViewer` (126), `bookCategories` (128), `inLibraryUses` (129) | Yes | |
| `librarySchedule` (132), `dashboardSummary` (134) | Yes | |
| `notifications` (136), `printHistory` (137), `printReceipts` (138), `reservations` (139) | Yes | |
| `attendancePass` (141) | Yes | |
| `profile` (144), `profileAvatar` (146), `isProfileSaving` (148), `isAvatarUploading` (150), `profileActionError` (152) | Yes | |
| `printServiceAccepting` (155), `printUnavailableReason` (157) | Yes | reset to `true` / `null` |
| `printDocxAutoCountAvailable` (159) | **NO** | Gap. Account-independent flag from the print service status, but a stale `false` carries to the next student. |
| `isPrintSubmitting` (161) | **NO** | Gap. A submit in flight when the session ends leaves it `true`. |
| `printActionError` (163) | Yes | |
| `clearance` (166), `clearanceError` (170) | Yes | |
| `isClearanceLoading` (168) | **NO** | Gap. Same stuck-spinner risk as `isLoading`. |
| `pendingResetToken` (301), `pendingActivationGrant` (303) | **NO** | Plain `var`, not Compose state. Short-lived recovery secrets are only cleared by `clearPendingRecovery()` or on success. Clear them in `endLocalSession` too. |

So the four gaps are `isLoading`, `printDocxAutoCountAvailable`, `isPrintSubmitting`, `isClearanceLoading`; plus the two pending secrets. The lists the success criterion cares about (books, history, fines, notifications, reservations, print lists, cart, viewer data) are all cleared today. The value of TEST-01 is the guard, not a fix to those.

Outside the repository: `CatalogViewPrefs` stores a view-mode preference in SharedPreferences (not account data). `rememberSaveable` in `LoginScreen` keeps the school ID within one activity instance; the nav stack is popped with `popUpTo(0)`, so no account data survives. A Coil memory/disk cache of an avatar URL is not cleared on logout (low risk, URL-keyed). [VERIFIED: grep of `getSharedPreferences` found only `CatalogViewPrefs.kt:7` and `SessionStore`]

Cancellation note: `DashboardScreen` starts `refreshStudentData` in `LaunchedEffect(repository.session.accountId)`. When navigation leaves the dashboard that coroutine is cancelled, which cancels the Retrofit call. So late responses repopulating lists after logout are unlikely; the tiny window between `clearLocalData()` on the IO thread and the main-thread navigation exists but is narrow. [ASSUMED] Not reproduced.

## (b) How the session-ended callback reaches navigation, and why a screen might not leave at once

Wiring [VERIFIED: STIOrmocLibraryApp.kt:20]: `ApiClient.onSessionEnded = { code -> libraryRepository.onServerSessionEnded(code) }`.

`onServerSessionEnded` [VERIFIED: LibraryRepository.kt:356-360]:
```
fun onServerSessionEnded(code: String) {
    if (!session.isAuthenticated) return
    endLocalSession()
    sessionEndReason = code
}
```

Navigation [VERIFIED: NavGraph.kt:23-37]:
```
val isAuthenticated = sessionRepository.session.isAuthenticated
LaunchedEffect(isAuthenticated) {
    if (isAuthenticated) return@LaunchedEffect
    val route = navController.currentDestination?.route
    if (route != null && route != Screen.Login.route && route != Screen.ActivateAccount.route &&
        route != Screen.ForgotPassword.route
    ) {
        navController.navigate(Screen.Login.route) {
            popUpTo(0) { inclusive = true }
        }
    }
}
```

So the design is sound: no tap is needed for the effect to fire once `isAuthenticated` flips. Reasons a screen could still stay, ranked:

1. **The request that sees the code never reaches `unwrap`.** `downloadPdf` (LibraryRepository.kt:1353-1366) and the attendance PNG call (line 1050, swallowed by `catch (_: Exception)`) read the raw `Response<ResponseBody>`. A 401 there throws `ApiException(httpStatus = 401)` with the default code `REQUEST_FAILED` and never calls `onSessionEnded`. The session survives until some other call hits `unwrap`. These are the only `Response<ResponseBody>` endpoints. [VERIFIED: grep of `ResponseBody` in network/ and data/]
2. **Writes from the IO thread.** The callback runs on OkHttp's calling thread (Dispatchers.IO) and writes Compose snapshot state. Compose's global-write observer schedules the apply, so this normally works; if it does not on a given device, the symptom is a delayed redirect. [ASSUMED] Verify on the emulator; if a delay is seen, wrap the state writes in `withContext(Dispatchers.Main)` or post to the main looper.
3. **`onServerSessionEnded` early return when `!session.isAuthenticated`.** Intentional (during `restoreSession` the catch block handles the code itself, lines 493-497). It is not a bug, but it is why a session-ending code during restore sets `sessionEndReason` only inside `restoreSession`.
4. **Stale response signs out the wrong account** (Pitfall 2), the opposite failure: the screen leaves when it should not.

`CONCERNS.md` lines 55-59 ("UI stays") appears to have been written from `ApiClient`/`onServerSessionEnded` without reading `NavGraph.kt`. The effect was added in commit `2ed9713` (found by `git log -S"LaunchedEffect(isAuthenticated)"`). [VERIFIED: git log]

## (c) How a bare 401 is mapped

`resolveErrorCode` [VERIFIED: SessionErrors.kt:26-31]:
```
fun resolveErrorCode(serverCode: String?, httpStatus: Int, isAuthHandshake: Boolean): String =
    serverCode?.takeIf { it.isNotBlank() } ?: when (httpStatus) {
        429 -> "TOO_MANY_LOGIN_ATTEMPTS"
        401 -> if (isAuthHandshake) "INVALID_CREDENTIALS" else "SESSION_EXPIRED"
        else -> "REQUEST_FAILED"
    }
```
`SessionEndingCodes` [VERIFIED: SessionErrors.kt:4-11]: `"SESSION_EXPIRED"`, `"SESSION_UPGRADE_REQUIRED"`, `"JWT_REQUIRED"`, `"JWT_INVALID"`, `"ACCOUNT_ACCESS_REVOKED"`, `"ACCOUNT_DEACTIVATED"`. The four codes named in the success criteria are all in the set.

`isAuthHandshakePath` [VERIFIED: SessionErrors.kt:14-20]: paths ending `/auth/login`, `/auth/login/verify`, `/auth/login/resend`, `/auth/register`, or containing `/auth/roster-registration` or `/auth/password-recovery/`.

`endsSession(code, isAuthHandshake) = !isAuthHandshake && code in SessionEndingCodes`.

On sign-in (handshake) a bare 401 becomes `INVALID_CREDENTIALS`, which `userFacingMessage` shows as "Invalid Student ID / Employee ID or password." On a protected route a bare 401 becomes `SESSION_EXPIRED`, ends the session, and `userFacingMessage` shows "Your session has ended. Please sign in again." (`sessionEndedMessage`). So REL-04 is already met by behaviour, with one defect: in `unwrap` the fallback message for HTTP 401 is a fixed string regardless of route [VERIFIED: ApiClient.kt:82-87]:
```
401 -> "Invalid student ID or password."
```
That text rides on the `SESSION_EXPIRED` exception and reaches `lastError` in `restoreSession` (`lastError = error.message`, LibraryRepository.kt:495). Fix: pick the 401 default by `isAuthHandshake` (compute it before building `message`).

Live behaviour, probed 2026-11-12 (fake token / no token against production): `GET /api/v1/auth/me` with no token returned HTTP 401 `{"success":false,"code":"JWT_REQUIRED","message":"A valid Bearer token is required."}`; with `Bearer not.a.token` returned HTTP 401 `{"success":false,"code":"JWT_INVALID","message":"The access token is invalid or expired."}`. [VERIFIED: live probe, curl, this session] So the server does send codes on `/auth/me`; a truly bare 401 (the `/auth/activity` case mentioned in the `resolveErrorCode` KDoc) is a fallback.

Existing coverage: `SessionErrorsTest` already pins `resolveErrorCode`, `endsSession` and `isAuthHandshakePath` as pure functions [VERIFIED: SessionErrorsTest.kt:31-50]. It does not cover `ApiClient.unwrap` itself (the clear + callback + exception), which is what TEST-03 adds.

## (d) What the sign-in body sends, and what the server accepts

Code today [VERIFIED: LibraryRepository.kt:250-254 and :421]:
```
LoginRequest(schoolId = normalizedSchoolId, password = password, portal = PORTAL_USER),
...
const val PORTAL_USER = "user"
```
`LoginRequest` [VERIFIED: AuthDtos.kt:31-37]:
```
data class LoginRequest(
    @SerializedName("school_id") val schoolId: String,
    val password: String,
    /** "user" for Student/Faculty, "staff" for Librarian/Admin. */
    val portal: String? = null,
    @SerializedName("login_as") val loginAs: String? = null,
)
```
So the wire body is `{"school_id":"<UPPERCASED>","password":"...","portal":"user"}` (Gson omits `login_as` when null). `loginAs` is unused anywhere in `app/src` (grep).

Live probe, production `POST /api/v1/auth/login`, fake school ID `00000000000`, password `wrong`, 2026-11-12. Results are verbatim [VERIFIED: live probe, curl, this session]:

| Body fields sent (plus `school_id`, `password`) | HTTP | Result |
|---|---|---|
| `portal: "user"` (the app's body) | 401 | `{"success":false,"code":"INVALID_CREDENTIALS","message":"Wrong credentials."}` |
| `login_as: "Student"` only | 401 | same `INVALID_CREDENTIALS` |
| `portal: "user"` and `login_as: "Student"` | 401 | same `INVALID_CREDENTIALS` |
| neither | 401 | same `INVALID_CREDENTIALS` |
| `login_as: "user"` only | 401 | `INVALID_CREDENTIALS`, "Wrong credentials. 3 attempts remaining." |
| `portal: "bogus"` | 422 | `{"success":false,"code":"AUTH_VALIDATION_FAILED","message":"Please correct the highlighted fields.","details":{"errors":{"portal":"Choose a valid sign-in page."}}}` |

Conclusions:
- **Neither field is required today.** The October bug report's claim (`portal` only fails with 422 `login_as: "Select a valid login role."`) no longer reproduces. The server changed since 2026-10-12; `login_as: "user"` is now accepted too, which October rejected.
- `portal` is a validated field (a bad value gets a 422 naming it), so keeping `portal: "user"` is the safe, documented choice: it matches `docs/wiki/authentication-and-session.md` line 26-28 and the staff/user portal split described there.
- Do not add `login_as`: it is not needed, and a role guess could be counted as a failed attempt against the account (8 wrong attempts per 10 minutes, per the wiki).
- Limits of the probe: wrong password on a fake ID proves request validation, not a successful sign-in. A real student must sign in on the emulator (password step, then the emailed 6-digit code) to close success criterion 1. The probe consumed attempts on the fake ID only; do not repeat it on real IDs. The server contract can drift again, which is why the pin test names the agreed body and the bug report records the probe date.

Documents to change for REL-05:
- `docs/bugs/2026-10-12-sign-in-login-as.md`: header says "Fixed in app (sends `login_as` Student/Faculty/Admin with role fallback ...)" which is false for the code. Replace with: "Resolved by server change. As of 2026-11-12 the live server accepts `portal: "user"`; `login_as` is optional. App sends `portal: "user"`." and replace the evidence table with the table above.
- `docs/wiki/authentication-and-session.md`: already correct; add the probe date and the "neither field required" note to the Sign in section.
- `CONCERNS.md` item at lines 66-71 can be marked resolved after this phase.

## (e) Testability with JUnit only

What exists: JUnit 4.13.2 only; no Robolectric, MockK, Turbine, or MockWebServer; 26 test classes, 104 tests, all passing at the start of this research (ran `./gradlew :app:testDebugUnitTest`, exit 0, 104 tests in 26 suites, 0 failures). `app/src/androidTest/java/com/example/stismartlib/` is empty. [VERIFIED: gradle run and result XML this session]

What blocks tests today:
- `LibraryRepository(sessionStore: SessionStore, clock = ...)` needs `SessionStore`, whose constructor takes a `Context` and calls `EncryptedSharedPreferences`. Not constructible in a JVM test. The default `clock` (`SystemClock.elapsedRealtime()`) is only evaluated when the argument is omitted, so tests pass their own clock. [VERIFIED: LibraryRepository.kt:86-89]
- `ApiClient` is an `object` with `private lateinit var sessionStore: SessionStore` and `api` bound to `ApiConfig.baseUrl`.
- `StoredSession` (a plain data class) is already Android-free.

Seam: `interface SessionStorage` with the six `SessionStore` methods (`getToken`, `getSession`, `save`, `updateToken`, `clear`, `userType`). `FakeSessionStore` in tests is an in-memory implementation. This single seam unlocks TEST-01 and TEST-03.

**TEST-03 (ApiClient mapping), no new dependency.** Build a test Retrofit whose `OkHttpClient` has one interceptor that never calls `chain.proceed` and returns a canned response:
```kotlin
// Source: OkHttp/Retrofit public API; pattern, not copied from docs
private fun apiReturning(code: Int, body: String, path: String = "/api/v1/auth/me"): LibraryApi {
    val client = OkHttpClient.Builder().addInterceptor { chain ->
        Response.Builder()
            .request(chain.request()).protocol(Protocol.HTTP_1_1)
            .code(code).message("stub")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
    }.build()
    return Retrofit.Builder().baseUrl("https://example.test/")
        .client(client).addConverterFactory(GsonConverterFactory.create())
        .build().create(LibraryApi::class.java)
}
```
Call `runBlocking { api.me() }` (or the login endpoint for handshake paths) and pass the result to `ApiClient.unwrap(...)`. Set `ApiClient.initialize(FakeSessionStore())` and `ApiClient.onSessionEnded = { ended += it }` in `@Before`; reset in `@After`. Cases to pin: coded 401 `JWT_INVALID`, `JWT_REQUIRED`, `ACCOUNT_DEACTIVATED` (403), `ACCOUNT_ACCESS_REVOKED` -> exception code preserved, store cleared, callback called once with that code; bare 401 on `/api/v1/auth/me` -> `SESSION_EXPIRED`, store cleared, callback fired; bare 401 on `/api/v1/auth/login` -> `INVALID_CREDENTIALS`, store NOT cleared, callback NOT fired; coded `ACCOUNT_DEACTIVATED` on the login path -> no session end; a stale-token response (request carried token A, store holds B) -> store untouched. Okio (needed only if the test reads the request body) is a transitive of OkHttp. [ASSUMED] It is on the test compile classpath; the first compile confirms it.

**TEST-04 (sign-in body).** Two tests, both pure JVM:
1. `Gson().toJson(loginRequestFor("02000123456", "pw"))` equals `{"school_id":"02000123456","password":"pw","portal":"user"}` parsed as `JsonObject` (so key order is irrelevant), and has no `login_as` key.
2. Wire level: same stub client, but the interceptor records `chain.request().body` into an `okio.Buffer` and the test calls `api.login(loginRequestFor(...))`, asserting path `/api/v1/auth/login`, method POST and the same JSON. This pins `@SerializedName` and the endpoint together.
Also assert `loginRequestFor` upper-cases/trims via `normalizeSchoolId` (the repository normalises first today; either place is fine, but pick one and test it).

**TEST-01 (clear everything), reflection guard.** Compose `by mutableStateOf` properties compile to a field named `<prop>$delegate` of type `MutableState`; `mutableStateListOf` properties are `SnapshotStateList` fields. [ASSUMED] standard Kotlin/Compose compilation; the first run confirms. Guard algorithm:
1. Build `LibraryRepository(FakeSessionStore(), clock = { 0L })`.
2. By reflection, for every `SnapshotStateList` field add a sentinel `Any()` (generics are erased, so this compiles via an unchecked cast and works at runtime); for every `MutableState` field set `.value = Any()` (sentinel).
3. Call `repository.logout()` (and in a second test, `session = LibrarySession(isAuthenticated = true)` then `onServerSessionEnded("JWT_INVALID")`).
4. Assert every list is empty and no `MutableState` still holds the sentinel, except an explicit allow-list with a reason: `sessionEndReason` (set after the clear).
Today this test fails and names `isLoading`, `printDocxAutoCountAvailable`, `isPrintSubmitting` and `isClearanceLoading`, which is the RED step; after fixing `clearLocalData` it passes. Note `session` is overwritten by `LibrarySession()` and `lastError` by `null`, so they pass unlisted. A second plain test seeds real values (cart item, a book, a fine, a notification, `applyPreviewProfile`, `applyPreviewDashboardSummary`, `applyPreviewClearance`) and asserts they are gone, as a readable regression example. Add an assertion that `pendingResetToken`/`pendingActivationGrant` are null after the clear (they are plain vars, so the reflection loop does not cover them).

**Not unit-testable here:** the actual `NavController.navigate` and LoginScreen banner. Cover the decision with the optional `shouldReturnToSignIn(...)` pure function and the rest on the emulator. Compose instrumented tests are TEST-05 in Phase 5.

## Common Pitfalls

### Pitfall 1: Session-ending 401 on a raw-response endpoint is ignored
**What goes wrong:** Receipt/invoice PDF downloads and the attendance pass PNG return `Response<ResponseBody>`. `downloadPdf` throws `ApiException(httpStatus = 401)` with code `REQUEST_FAILED`; the PNG call swallows everything. The session is not ended, the student sees "Sign-in is required." or a blank pass, and stays on the screen.
**Why it happens:** only `unwrap` calls `onSessionEnded`.
**How to avoid:** route non-2xx raw responses through one shared helper (e.g. `ApiClient.endSessionIfNeeded(response)`), also used inside `unwrap`. Keep the existing 404/403 copy.
**Warning signs:** a 401 on a PDF/PNG endpoint leaves `session.isAuthenticated == true`.

### Pitfall 2: A late response from the previous account signs out the next account
**What goes wrong:** Student A's request is in flight (token A). A signs out, B signs in (token B stored). A's response arrives with `JWT_INVALID`/bare 401. `unwrap` calls `sessionStore.clear()` (wipes B's token) and `onServerSessionEnded` ends B's session (`session.isAuthenticated` is true again). Also happens if `/auth/activity` renews the token while an old-token request is in flight.
**Why it happens:** `unwrap` does not know which token the failing request carried.
**How to avoid:** compare `response.raw().request.header("Authorization")` with the store's current token and only end the session when they match (or both are absent). Test with the stub client.
**Warning signs:** a freshly signed-in student is thrown back to sign-in a moment after logging in.

### Pitfall 3: Reflection guard passes vacuously
**What goes wrong:** if the field filter misses `$delegate` fields (name or type assumption wrong), the guard asserts nothing and stays green.
**How to avoid:** assert the guard found a sane minimum (for example at least 30 state fields and the lists `cart`, `books`, `notifications` by name) before the clear.

### Pitfall 4: Global `ApiClient` state leaks between tests
**What goes wrong:** `ApiClient.onSessionEnded` and the store persist across tests in the same JVM; a later test sees an earlier test's callback.
**How to avoid:** set both in `@Before`, null them in `@After`. Do not touch `ApiClient.api` in tests (it builds the real Retrofit).

### Pitfall 5: Stale-token guard breaks the "no token" session-end case
**What goes wrong:** a `JWT_REQUIRED` reply to a request sent without a token must still end the session. After `sessionStore.clear()` the store token is null and the request header is absent, so the "both absent" equality must count as a match.
**How to avoid:** compare nullable tokens with `==`; add a test for `JWT_REQUIRED` with no header.

### Pitfall 6: Corrupting the 104 existing tests with constructor changes
**What goes wrong:** changing `ApiClient.initialize` or the repository constructor to the interface type breaks callers.
**How to avoid:** the only callers are `STIOrmocLibraryApp` and `PreviewScaffold`, both passing `SessionStore`, which will implement the interface, so no call-site change is needed. Run the full suite after the seam commit.

## Code Examples

### Reflection guard (shape, Kotlin, test source set)
```kotlin
// Source: java.lang.reflect; pattern for TEST-01
private fun stateFields(repo: LibraryRepository): List<java.lang.reflect.Field> =
    LibraryRepository::class.java.declaredFields
        .filter { MutableState::class.java.isAssignableFrom(it.type) ||
                  SnapshotStateList::class.java.isAssignableFrom(it.type) }
        .onEach { it.isAccessible = true }
```
For each field: a `SnapshotStateList` gets `(field.get(repo) as MutableList<Any?>).add(Any())`; a `MutableState` gets `(field.get(repo) as MutableState<Any?>).value = Any()`. After `logout()`, assert lists empty and `state.value` is not the sentinel.

### Pure sign-in body builder (production)
```kotlin
// data/LoginFlow.kt
fun loginRequestFor(schoolId: String, password: String): LoginRequest =
    LoginRequest(schoolId = normalizeSchoolId(schoolId), password = password, portal = "user")
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Server required `login_as` (role names) | Server accepts `portal`, `login_as` or neither | Between 2026-10-12 and 2026-11-12 (per bug report vs probe) | Bug report is stale; code was right |
| Bare 401 = wrong password everywhere | Bare 401 off sign-in endpoints = `SESSION_EXPIRED` | Commit `2ed9713` | `CONCERNS.md` describes the old behaviour |

**Deprecated/outdated:** `CONCERNS.md` entries "Session cleared but UI stays" (lines 55-59), "401 without a code maps to invalid credentials" (61-64) and "login_as/portal mismatch" (66-71) no longer match the code or the server. Update them when the phase closes.

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Compose `mutableStateOf`/`mutableStateListOf` work in a plain JVM unit test without Robolectric | Standard Stack, (e) | TEST-01 needs a different approach (e.g. a state-holder interface); found on the first test run |
| A2 | Kotlin compiles `by mutableStateOf` to a `<name>$delegate` field of type `MutableState` | (e) | Reflection guard filter must change; the vacuity assertion (Pitfall 3) catches it |
| A3 | Okio is on the unit-test compile classpath through OkHttp | (e) | Body-capture test needs an explicit `testImplementation` of okio (already a version OkHttp pulls) |
| A4 | Snapshot writes from the IO thread update Compose promptly | (b) | Redirect could be delayed; fix by writing on Main. Check on emulator |
| A5 | A real student with correct credentials needs no body fields beyond `school_id`, `password`, `portal` | (d) | Sign-in would still fail after the probe passed; the emulator sign-in in the phase success criterion catches it |
| A6 | The tiny repopulation window between `clearLocalData()` and nav-driven cancellation is not reachable in practice | (a) | Late data could appear for the next student; a generation counter would be needed |
| A7 | `restoreSession` does not catch `IOException`, so a cold start with no network may crash (out of scope for this phase) | Open Questions | Observed from code only (`catch (error: ApiException)` at LibraryRepository.kt:493); not run |

## Open Questions (RESOLVED)

Resolved during planning on 2026-11-12. Each item records how plans 01-01 to 01-03 settle it.

1. **Does the session end promptly when the callback fires off the main thread?**
   - What we know: the code path is sound and Compose normally observes global writes from any thread.
   - What's unclear: not exercised on a device.
   - Recommendation: emulator check in the verification step; add a main-thread hop only if a delay is observed.
   - **RESOLVED (deferred to the end-of-phase emulator check):** no code change up front. Plan 01-02 Task 2 carries the `<human-check>` that watches the redirect timing. If the redirect is visibly delayed, it is recorded as a gap and the main-thread hop is added then (assumption A4). This does not block planning, because the routing decision itself is unit-tested (`shouldReturnToSignIn`, `SessionRoutingTest`).
2. **Should the stale-token guard also cover `restoreSession`?**
   - What we know: at launch there is one account and no concurrency.
   - Recommendation: no; keep the guard in `unwrap` only.
   - **RESOLVED: no separate guard.** Plan 01-01 puts the guard in `ApiClient.endSessionIfNeeded`, which `unwrap` and the raw download paths call. `restoreSession` gets no guard of its own. Its `/auth/me` call goes through `unwrap`, and at launch the request always carries the stored token, so the guard matches.
3. **Out of scope but found:** `restoreSession` catches only `ApiException` (line 493), so an `IOException` on cold start (offline) would escape into `lifecycleScope.launch` in `MainActivity` (line 46). Flag to Ethan for Phase 2 or a quick fix; not part of REL-03 to REL-05.
   - **RESOLVED (out of scope, recorded):** no Phase 1 code change. Plan 01-03 Task 2 adds the open entry "Offline cold start can escape restoreSession" to `.planning/codebase/CONCERNS.md` as a Phase 2 candidate.
4. **Emulator sign-in needs a real student account and inbox access for the emailed code.** The planner should schedule it as an end-of-phase human check (`human_verify_mode` is `end-of-phase`).
   - **RESOLVED (scheduled):** plan 01-03 Task 1 carries the end-of-phase `<human-check>` for the real sign-in and one wrong-password attempt. Plan 01-02 Task 2 carries the session-end and second-account check. Both record pass or fail only.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK | Gradle/unit tests | yes | OpenJDK 25.0.4.1 (Gradle ran fine) | — |
| Gradle wrapper | test commands | yes | 9.1.0 (per project docs); `testDebugUnitTest` ran | — |
| Android SDK + adb | emulator check | yes | `adb.exe` at `%LOCALAPPDATA%\Android\Sdk\platform-tools`, emulator folder present; not on PATH | call by full path |
| Production API (curl) | live probe | yes | reachable, responses above | — |
| A real student account + school inbox | success criterion 1 | unknown | — | none; human step |
| Two sign-in surfaces for one account (web + app) | triggering `ACCOUNT_ACCESS_REVOKED` on the emulator | unknown | — | wait 10+ minutes idle for the local idle path, or edit the stored token (not feasible, it is encrypted) |

**Missing dependencies with no fallback:** a real student account for the emulator sign-in and session-end checks.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4.13.2 (JVM unit tests only) |
| Config file | none; `app/build.gradle.kts` has `testImplementation(libs.junit)` |
| Quick run command | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.SessionEndMappingTest"` (PowerShell: `.\gradlew.bat ...`) |
| Full suite command | `./gradlew :app:testDebugUnitTest` (baseline: 104 tests, 26 suites, 0 failures) |

### Phase Requirements -> Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| TEST-03 / REL-03 | Each of `JWT_INVALID`, `JWT_REQUIRED`, `ACCOUNT_DEACTIVATED`, `ACCOUNT_ACCESS_REVOKED` through `ApiClient.unwrap` clears the store, fires the callback once, throws `ApiException` with that code | unit (stub client) | `./gradlew :app:testDebugUnitTest --tests "*SessionEndMappingTest"` | Wave 0 |
| TEST-03 / REL-04 | Bare 401 on `/auth/me` -> `SESSION_EXPIRED`, session ended; bare 401 on `/auth/login` -> `INVALID_CREDENTIALS`, session NOT ended; exception message is not "Invalid student ID or password." for the protected case | unit (stub client) | same class | Wave 0 |
| TEST-03 | Stale-token response does not clear a newer token or end the new session | unit (stub client) | same class | Wave 0 |
| TEST-03 | Raw `Response<ResponseBody>` 401 (PDF/PNG) ends the session through the shared helper | unit | same class | Wave 0 |
| TEST-04 / REL-05 | `loginRequestFor` serialises to `school_id`, `password`, `portal:"user"`, no `login_as`; wire body and path pinned | unit | `./gradlew :app:testDebugUnitTest --tests "*LoginRequestBodyTest"` | Wave 0 |
| TEST-01 | After `logout()` and after `onServerSessionEnded(...)`, every list empty, every state field reset, pending secrets null; guard finds expected fields | unit (reflection) | `./gradlew :app:testDebugUnitTest --tests "*LogoutClearsStateTest"` | Wave 0 |
| REL-03 | `shouldReturnToSignIn(isAuthenticated, route)` (if extracted) true for dashboard route when signed out, false on login/activate/forgot | unit | `--tests "*SessionRoutingTest"` | Wave 0 (optional) |
| REL-03 (screen leaves with no tap) | Student on a dashboard screen is returned to sign-in with the reason banner | manual (emulator) | `.\gradlew.bat :app:installDebug`, then see steps below | n/a |
| REL-05 (live sign-in) | Real student signs in with password + emailed code | manual (emulator) | n/a | n/a |
| Existing 104 tests | stay green | unit | full suite | yes |

Manual steps for the emulator (end of phase): (1) sign in as a real student with password and emailed code; confirm dashboard loads. (2) Without touching the app, sign in to the same account on the library website; then trigger any request in the app (pull to refresh); expect `ACCOUNT_ACCESS_REVOKED`, landing on sign-in with "Your account access changed or you signed in on another device. Please sign in again." (3) Sign in as a different account (or the same) and confirm Books, History, Fines, Notifications, cart are empty until the new refresh completes. (4) Wrong password on sign-in still shows "Invalid Student ID / Employee ID or password."

### Sampling Rate
- **Per task commit:** quick run for the touched test class, then `./gradlew :app:testDebugUnitTest` when a production file changed.
- **Per wave merge:** full suite.
- **Phase gate:** full suite green (104 existing plus the new tests) before `/gsd-verify-work`, plus the emulator checks above.

### Wave 0 Gaps
- [ ] `app/src/test/java/com/example/stismartlib/SessionEndMappingTest.kt` - TEST-03 (needs `SessionStorage` seam and `FakeSessionStore`)
- [ ] `app/src/test/java/com/example/stismartlib/LoginRequestBodyTest.kt` - TEST-04
- [ ] `app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt` - TEST-01
- [ ] `app/src/test/java/com/example/stismartlib/support/FakeSessionStore.kt` and a `StubApi` helper (the interceptor-backed `LibraryApi` factory) shared by the first two
- [ ] Production seam: `session/SessionStorage.kt` plus `SessionStore : SessionStorage`; `ApiClient.initialize(SessionStorage)`; `LibraryRepository(SessionStorage, ...)`
- [ ] Framework install: none

## Security Domain

`security_enforcement` is on (ASVS level 1, block on high) in `.planning/config.json`.

### Applicable ASVS Categories
| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | yes | Server-side credential check and emailed one-time code; client sends `portal: "user"`; never logs credentials |
| V3 Session Management | yes | Token cleared on every end path (`endLocalSession`, `unwrap`); stale-token guard so one account's late reply cannot end another's session; server-side idle limit and single-session rule |
| V4 Access Control | yes | One account's data never visible to the next sign-in: reflection-guarded `clearLocalData`; `JWT_ROLE_FORBIDDEN` does not sign out |
| V5 Input Validation | yes | `normalizeSchoolId` plus `LoginRules` before the request; server field errors mapped to fields |
| V6 Cryptography | no (this phase) | Token storage hardening is SEC-01/SEC-04 in Phase 3; do not touch `SessionStore` encryption now |

### Known Threat Patterns for this stack
| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Cross-account data exposure after sign-out | Information Disclosure | Clear all account-scoped state on every end path; reflection guard test |
| Stale async response mutating the new session | Tampering / Elevation | Compare request token with current token before ending a session |
| Session survives after server revoked it (raw endpoints) | Spoofing / Elevation | Shared session-end helper on all response paths |
| Verbose messages revealing server internals | Information Disclosure | `sanitizeUserMessage` plus `userFacingMessage`; no raw `ApiException.message` in UI |
| Student data in logs, docs, probes | Information Disclosure | Probes use fake IDs; tests use synthetic IDs; no tokens in fixtures |
| Brute force against sign-in | DoS / Spoofing | Server rate limit (8 per 10 min); app sends one request per tap; do not probe with real IDs |

## Project Constraints (from CLAUDE.md)

- Kotlin 2.0.21, AGP 9.0.1, Gradle 9.1.0, minSdk 26, JUnit-only tests; versions via `gradle/libs.versions.toml`.
- Package names under `ui.*` for UI folders; non-UI packages (`data`, `network`, `session`, `navigation`) sit under the root. A new `session/SessionStorage.kt` declares `package com.example.stismartlib.session`.
- Validation helpers return `String?`; DTOs are `data class` with nullable defaults.
- Throw `ApiException` for local failures; screens show `userFacingMessage`; no new `!!`; rethrow `CancellationException`.
- Comment only the why. Commit style: conventional commits (`fix(auth): ...`, `test: ...`).
- After code changes run `graphify update .` (project rule). Do not write secrets or student data anywhere.
- GSD workflow: file edits happen through a GSD command (`/gsd-execute-phase`).
- Each change keeps the 104 tests green; new logic gets a test in the same change.

## Sources

### Primary (HIGH confidence)
- Source files read this session: `network/ApiClient.kt`, `network/SessionErrors.kt`, `network/ApiException.kt`, `network/dto/AuthDtos.kt`, `data/LibraryRepository.kt` (1-560, 1040-1066, 1195-1255, 1335-1392), `data/LoginFlow.kt` (1-40), `navigation/NavGraph.kt`, `MainActivity.kt`, `STIOrmocLibraryApp.kt`, `session/SessionStore.kt`, `ui/feedback/UserFacingErrors.kt`, `auth/LoginScreen.kt` (60-190), `dashboard/DashboardScreen.kt` (125-200), `ui/preview/PreviewScaffold.kt`, `app/build.gradle.kts`, `SessionErrorsTest.kt`, `ReviewFixesTest.kt`, `docs/wiki/authentication-and-session.md`, `docs/wiki/build-and-testing.md`, `docs/bugs/2026-10-12-sign-in-login-as.md`, `.planning/REQUIREMENTS.md`, `.planning/codebase/CONCERNS.md` (grepped).
- Live probe of `https://sti-ormoc-smart-library.vercel.app/api/v1/auth/login` and `/auth/me` with fake credentials, 2026-11-12.
- `./gradlew :app:testDebugUnitTest` run: 104 tests, 0 failures.
- `git log -S` on `resolveErrorCode` and `LaunchedEffect(isAuthenticated)`: both in commit `2ed9713`.
- graphify query "session end onServerSessionEnded clearLocalData logout" (confirmed node locations).

### Secondary (MEDIUM confidence)
- None used. No library documentation lookups were needed; the OkHttp/Retrofit/Compose behaviours relied on are listed in the Assumptions Log.

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH - nothing new; existing declared dependencies
- Architecture / current behaviour: HIGH - read from source and confirmed by git history and probe
- Pitfalls: MEDIUM - Pitfalls 1 and 2 are derived from code reading, not reproduced; 3-6 are test-craft
- Live contract: HIGH for validation, MEDIUM for full sign-in (no real credentials used by design)

**Research date:** 2026-11-12
**Valid until:** 2026-11-19 (server contract has already drifted once in a month; re-probe before closing the phase)
