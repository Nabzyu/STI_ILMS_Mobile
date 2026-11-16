# Phase 7: Mobile Session Refresh Token - Pattern Map

**Mapped:** 2026-11-16
**Files analyzed:** 18 (10 app, 8 server)
**Analogs found:** 17 / 18
App paths are relative to `app/src/main/java/` (main) or `app/src/test/java/com/example/stismartlib/` (test). All are git-tracked in this repo.
Server paths are **StiOrmocLibrary** paths, read from `origin/main` (b0dc644) only; the clone's working tree was not touched.

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match |
|---|---|---|---|---|
| `network/RefreshInterceptor.kt` (new) | middleware | request-response | `network/ApiClient.kt` `authInterceptor` (L42-66) | role-match |
| `network/ApiClient.kt` (mod: chain order, `networkInterceptors`) | utility/singleton | request-response | itself L69-86 | exact |
| `network/SessionErrors.kt` (mod) | utility | transform | itself L4-21 | exact |
| `network/dto/AuthDtos.kt` (mod) | model | transform | itself (`LoginData`) | exact |
| `network/LibraryApi.kt` (mod: `refresh`, `revoke`, login Cookie) | service | request-response | `deviceLogout` / `verifyLogin` (L74-94) | exact |
| `session/SessionStore.kt` (mod) | store | CRUD | itself `save/updateToken/clear` (L153-185) | exact |
| `session/InMemorySessionStorage.kt` (mod) | store | CRUD | itself | exact |
| `data/AuthSessionRepository.kt` (mod) | service | request-response | itself `completeSignIn`, `logout`, `revokeServerSession` | exact |
| `RefreshInterceptorTest.kt` etc. (new tests) | test | request-response | `SignOutRevokeTest.kt` | exact |
| `support/TestDoubles.kt` (mod) | test helper | request-response | itself L19-82 | exact |
| Server `database/supabase/0NN_mobile_refresh_tokens.sql` (new) | migration | CRUD | `database/supabase/034_job_runner_hardening.sql` plus 029/032 | role-match |
| Server `mobile-refresh.service.ts` (new) | service | CRUD (transactional) | `login-security.service.ts` `complete()` | role-match |
| Server `jwt-auth.routes.ts` (mod) | route | request-response | itself L60-61, L124-131 | exact |
| Server `login-device-policy.ts` (mod) | utility | transform | itself L8-17 | exact |
| Server `login-security.service.ts`, `jwt-auth.middleware.ts` (mod) | service/middleware | CRUD | themselves | exact |
| Server `schema-readiness.ts` (mod) | config | batch | itself | exact |
| Server `mobile-refresh.migration.test.ts` (new) | test | CRUD | `apps/api/src/modules/job-runner/job-runner.migration.test.ts` | exact |
| Server `api-v1-bearer-only.test.ts` (new) | test | request-response | `chore/api-v1-guard-matrix` branch (unmerged, not on main) | no analog on main |

## Pattern Assignments

### `network/RefreshInterceptor.kt` (middleware, request-response)

**Analog:** `network/ApiClient.kt` `authInterceptor` (L42-66). Same `Interceptor` lambda shape, same handshake skip, same "explicit Authorization header wins" rule.

```kotlin
internal val authInterceptor = Interceptor { chain ->
    val original = chain.request()
    val isAuthHandshake = isAuthHandshakePath(original.url.encodedPath)
    val token = when {
        isAuthHandshake -> null
        original.header("Authorization") != null -> original.header("Authorization")?.removePrefix("Bearer ")
        ::sessionStore.isInitialized -> sessionStore.getToken()
        else -> null
    }
    ...
    chain.proceed(request)
}
```
Copy the skip conditions (handshake path, explicit Authorization) from here. Design (single lock, re-check stored token, CAS write, return the original 401 on rejection, throw `IOException` on transient failure) is in RESEARCH Pattern 1, Pattern 2 and the failure matrix. Rule: do not call `unwrap` on the refresh reply; read the code with `response.peekBody`.

**Chain order** (`ApiClient.kt` L69-77): put `RefreshInterceptor` FIRST, before `authInterceptor`, in `networkInterceptors`, and in `routedLibraryApi` (TestDoubles L79-82). Update `ApiClientInterceptorsTest` L15 and L23 (`first()` is currently `authInterceptor`).

---

### `session/SessionStore.kt` and `session/InMemorySessionStorage.kt` (store, CRUD)

**Analog:** same files. Add interface members with defaults, like the device cookie (L28-30):
```kotlin
fun deviceCookie(): String? = null
fun saveDeviceCookie(cookie: String) {}
```
**Write pattern** (L172-176, L178-185): every write goes through `write({ inMemory }) { prefs.edit()...commit() }`, so a failed commit falls back to memory:
```kotlin
override fun updateToken(token: String) {
    if (getToken() == null) return
    write({ it.updateToken(token) }) { prefs.edit().putString(KEY_TOKEN, token).commit() }
}
override fun clear() {
    // Keeps KEY_DEVICE_COOKIE: it names this device, not the signed-in session.
    write({ it.clear() }) { prefs.edit().apply { listOf(KEY_TOKEN, ...).forEach(::remove) }.commit() }
}
```
Apply: add `KEY_REFRESH_TOKEN`, `KEY_ACCESS_EXPIRES_AT` to the `clear()` remove list only (never `KEY_DEVICE_COOKIE`). `rotate(expectedRefresh, ...)` compares inside the `@Synchronized` `write` edit lambda, then commits all three keys in one `edit().commit()`. The fallback copy in `write` (L116-118) must also copy the refresh token. `InMemorySessionStorage` (`@Synchronized` writers, one immutable snapshot, L12-31): extend the snapshot, make `rotate` `@Synchronized`. Reads use `readOrNull` (L124). `SessionStore` delegates with `by`, so it forwards new members for free.

**Tests:** `PrefsSessionStorageTest` (Proxy prefs helper) and `SessionStoreFallbackTest` for storage; `FakeSessionStore` (TestDoubles L19-37) gets the same members.

---

### `network/SessionErrors.kt` (utility, transform)

**Analog:** itself. Add codes to the set (L4-11) and the path to `isAuthHandshakePath` (L14-21):
```kotlin
val SessionEndingCodes: Set<String> = setOf("SESSION_EXPIRED", ..., "ACCOUNT_DEACTIVATED")
fun isAuthHandshakePath(encodedPath: String): Boolean =
    encodedPath.endsWith("/auth/login") || ... || encodedPath.endsWith("/auth/device/switch") || ...
```
Add `endsWith("/auth/refresh")` and `endsWith("/auth/refresh/revoke")`, and `REFRESH_TOKEN_INVALID/EXPIRED/REUSED`. Update `SessionErrorsTest`. `SESSION_IDLE_CODE` (L38) is deleted only in the last app plan (RESEARCH Pitfall 4).

---

### `network/LibraryApi.kt` (service, request-response)

**Analog:** `LibraryApi.kt` L74-94 (login verify with Cookie header; device logout with header).
```kotlin
@POST("api/v1/auth/login/verify")
suspend fun verifyLogin(..., @Header("Cookie") deviceCookie: String? = null): Response<ApiEnvelope<LoginData>>
@Headers("x-library-device: 1")
@POST("api/v1/auth/device/logout")
```
Add `refresh(@Body RefreshRequest)` and `revokeRefresh(@Body)`, and a `@Header("Cookie")` on `login` (L72). `ApiClient.unwrapSignIn` (L153-157) already saves the device cookie from sign-in replies. Update `LoginRequestBodyTest` (pinned key set, Pitfall 9).

---

### `data/AuthSessionRepository.kt` (service, request-response)

**Analog:** itself.
- **Save at sign-in:** `completeSignIn` (L214-237) calls `sessionStore.save(...)`. Add the refresh token and `now + expiresIn*1000` from `System.currentTimeMillis()` (not `clock()`, which is `elapsedRealtime`). `LoginFlow.interpretLoginData` already has a token branch for a known device.
- **Sign-out revoke (D-10):** extend `logout()` / `revokeServerSession` (L403-421): read the refresh token with the access token before `endLocalSession()`, then launch in `backgroundScope`:
```kotlin
fun logout(): Job? = synchronized(sessionWriteLock) {
    val token = sessionStore.getToken()?.takeIf { it.isNotBlank() }
    endLocalSession(); sessionEndReason = null
    token?.let(::revokeServerSession)
}
private fun revokeServerSession(token: String): Job {
    val api = ApiClient.api
    return backgroundScope.launch {
        try { api.deviceLogout("Bearer $token") } catch (_: IOException) { }   // reply never unwrapped
    }
}
```
- **Idle removal (D-01/D-02):** gate `onUserInteraction` (L255), `checkIdleTimeout` (L272), `sendActivity` (L276, called at L388), `endIdleSession` (L294) and `activityTracker.start` (L236, L386) on "no refresh token"; delete in the last plan.
- **Offline restore (Pitfall 5):** `restoreSession` (L358-396) catches only `ApiException`. Add a `catch (_: IOException)` that keeps `stored` as `session` and returns true. Rethrow `CancellationException` (ReviewFixesTest).

---

### New app tests (test, request-response)

**Analog:** `SignOutRevokeTest.kt`. Reuse: `FakeSessionStore(signedInSession())` + `ApiClient.initialize(store)` (L41-45), `replyWith { code to body }` via `routedLibraryApi` (L56-58), `ApiClient.onSessionEnded` capture (L49-52), `tearDown` resetting `apiOverride`/`onSessionEnded` (L60-64), the "case map" loop over 404/401/500/offline replies (L107-127), and the `CountDownLatch` gate for late replies (L129-151). Copy the latch pattern for D-08 (single-flight and stale-reply tests). Synthetic ids only (`TEST0001`).

---

## Server (StiOrmocLibrary, `origin/main`)

### `database/supabase/0NN_mobile_refresh_tokens.sql` (migration)
**Analog:** `database/supabase/034_job_runner_hardening.sql` and `032_login_devices.sql` (idempotent `IF NOT EXISTS`, `ENABLE ROW LEVEL SECURITY`, `REVOKE ALL ... FROM PUBLIC, anon, authenticated`). Schema shape is in RESEARCH "Proposed migration shape". Latest files on main are `033`, `034`, `037`; use `039` tentatively (re-check branches). Runner only accepts `^\d{3}_[a-z0-9_]+\.sql$`.

### `mobile-refresh.service.ts` (service, transactional CRUD)
**Analog:** `apps/api/src/modules/auth/login-security.service.ts` `complete()` (L49-95): `tx(...)`, `SELECT ... FOR UPDATE`, return `{ error }` from inside the tx so the revoke commits (RESEARCH Pattern 3). Tokens: `makeDeviceToken()` and `deviceTokenHash(kind, token)` in `login-device-policy.ts` L11-17; add kind `'refresh'` to the union (L16) and validate input with `isDeviceToken` (L15). Sign with `signSessionToken` (`login-security.service.ts` L278).

### `jwt-auth.routes.ts` (route)
**Analog:** same file. Limiters are inline `rateLimit({ windowMs, limit, standardHeaders: 'draft-8', legacyHeaders: false })` (L60, L124, L131). Route skeleton, L124-130:
```ts
jwtAuthRouter.post('/login', rateLimit({ windowMs: 10 * 60_000, limit: 60, standardHeaders: 'draft-8', legacyHeaders: false }), async (request, response, next) => {
  response.set('Cache-Control', 'no-store')
  try { ... } catch (error) { next(error) }
})
```
Mount `/refresh` and `/refresh/revoke` here (before the global `authenticateJwt`, no Bearer). Refresh limiter: failure-only via `skipSuccessfulRequests`, `429 REFRESH_RATE_LIMITED`.

### `login-security.service.ts` and `jwt-auth.middleware.ts`
Edit in place: `complete()` L79-87 (the `auth_version + 1` bump and `UPDATE library_login_sessions SET revoked_at` for all of the account's sessions) is the D-14 change point; add the `client` column filter. The guard's idle query (RESEARCH Pitfall 2) gets `AND (client='mobile' OR ${DEVICE_IDLE_SQL})`. Student/Faculty always get an emailed code today (D-11 is new behaviour; see RESEARCH).

### Server tests
**Migration test analog:** `apps/api/src/modules/job-runner/job-runner.migration.test.ts`: `new PGlite()`, `CREATE ROLE anon; CREATE ROLE authenticated;`, apply the migration twice, assert `relrowsecurity` and `has_table_privilege(...)=false`. Needs `029`, `032` plus a minimal `accounts` table loaded first. Run: `node --test src/modules/auth/<file>.test.ts` from `apps/api`.
**S3:** no analog on main. Base it on `chore/api-v1-guard-matrix` `apps/api/src/core/api-v1-route-guards.test.ts` (unmerged; Open Question 5).

## Shared Patterns

### Session-end path (Phase 1)
**Source:** `network/ApiClient.kt` `endSessionIfNeeded` L126-143 plus `requestCarriesCurrentToken`. **Apply to:** `RefreshInterceptor` (return the original 401 on rejection, no second end path) and any refresh-reply handling. The sent-token == stored-token rule is the stale-reply guard to mirror in the CAS `rotate`.

### Encrypted-only storage, never log tokens
**Source:** `session/SessionStore.kt` L98-121 and `warn(error.javaClass.simpleName)` (class name only). **Apply to:** every new storage member and any new `catch`.

### Best-effort background call
**Source:** `AuthSessionRepository.revokeServerSession` L410-421. **Apply to:** refresh revoke on sign-out.

### Error/UI rules
`CancellationException` propagates (`ReviewFixesTest`); no `!!`; no raw `ApiException.message` in UI (`userFacingMessage` in `ui/feedback/UserFacingErrors.kt`).

## No Analog Found

| File | Role | Reason |
|---|---|---|
| Server `api-v1-bearer-only.test.ts` | test | Route-enumeration helper exists only on unmerged branch `chore/api-v1-guard-matrix` |

## Metadata
**Analog search scope:** `app/src/main/java/{session,network,data}`, `app/src/test/.../{SignOutRevokeTest,TestDoubles,ApiClientInterceptorsTest}`; server `apps/api/src/modules/auth/*`, `job-runner` test, `database/supabase` listing.
**Not read in full:** `LoginFlow.kt`, `UserFacingErrors.kt`, `jwt-auth.middleware.ts` (excerpts taken from RESEARCH). Line numbers for server files are `origin/main` b0dc644.
**Pattern extraction date:** 2026-11-16
