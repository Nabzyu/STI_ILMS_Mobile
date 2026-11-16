# Phase 7: Mobile Session Refresh Token - Research

**Researched:** 2026-11-16
**Domain:** Mobile session lifetime (rotating refresh token), OkHttp single-flight refresh, StiOrmocLibrary auth server (Express + Postgres)
**Confidence:** MEDIUM-HIGH (app side HIGH; server design MEDIUM because the local server clone is offline and may trail production, and D-14 needs John's review)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

Already decided on 2026-11-16 (`.planning/PROJECT.md` Key Decisions): 15-min access token, 30-day refresh token in encrypted storage, emailed code only on a new device, Gmail SMTP for codes, S3 and S4 in this phase, S2 optional, draft PR for JohnBazty. Ethan asked for recommendations on the open areas below and locked all of them on 2026-11-16.

**Idle sign-out on the phone**
- **D-01:** Remove the 10-minute idle sign-out for phone sessions: `SessionActivityTracker` expiry, `checkIdleTimeout`, `endIdleSession` and the "signed out after 10 minutes of inactivity" message. Putting the phone down does not sign the student out.
- **D-02:** Stop the `POST api/v1/auth/activity` pings, including the ping after restore. The access token is renewed through the refresh token instead (D-05). The server must not end a refresh-token session for being idle 10 minutes.
- **D-03:** Server session-end codes still end the session at once, as Phase 1 built it (`SessionEndingCodes`, the stale-token guard, `shouldReturnToSignIn`). A rejected refresh is one more way the session ends.

**Refresh token rules**
- **D-04:** The 30 days run from sign-in and do not slide. Using the app does not extend the deadline; after 30 days the student signs in again. — **Reversibility:** one-way — the expiry is stored per token family in the new server table; changing it later needs a migration and a server contract change.
- **D-05:** The token rotates on every use: each refresh returns a new access token and a new refresh token, and the old refresh token stops working. The server stores only a hash of the refresh token, never the token itself. — **Reversibility:** one-way — the table schema and the refresh endpoint contract are shared with the deployed server.
- **D-06:** Reuse detection: if a refresh token that was already rotated is presented again, the server revokes the whole token family (everything from that sign-in). The phone goes back to sign-in.
- **D-07:** A password reset or change, deactivation or access revoke kills every refresh token for the account (follows the existing `auth_version` bump).
- **D-08:** When the app refreshes: shortly before the access token expires, and once on a 401 from a protected route (retry the request once with the new token). Only one refresh runs at a time; requests that arrive meanwhile wait for it. A sign-in or sign-out during a refresh must not let the late reply write a token for the wrong account (same idea as the Phase 1 stale-token guard).
- **D-09:** Offline: a refresh that fails because there is no internet (`IOException`) keeps the student signed in and shows the usual offline copy. Only a server rejection of the refresh signs out.
- **D-10:** Sign-out revokes the refresh token on the server as a best-effort background call that never blocks sign-out (extends the Phase 1 `revokeServerSession` pattern). Local data is cleared first.

**What counts as a new device**
- **D-11:** "Same device" means the device ID the server already gives the app (the device cookie saved by `saveDeviceCookie`), kept in the encrypted session store and not removed by sign-out. If the phone presents that ID, signing in again (for example after the 30 days) needs only the password, with no emailed code.
- **D-12:** A reinstall or cleared app data loses the ID, so the phone counts as new and gets the emailed code.
- **D-13:** A password reset clears the device trust, so the next sign-in needs a code.

**Phone vs web sessions**
- **D-14:** Phone and web sessions coexist: one phone session per account, alongside the account's web sessions. A web sign-in no longer ends the phone session. — **Reversibility:** costly — it changes the server's current one-session rule under `LOGIN_DEVICES_ENABLED`, so web session code and its tests in StiOrmocLibrary change too.
- **D-15:** A sign-in on a second phone replaces the first phone's session after the emailed code. The first phone's next refresh is rejected and it returns to sign-in.

### Claude's Discretion
- Refresh endpoint path, request and response field names, and the table design, as long as D-04 to D-07 hold and they follow StiOrmocLibrary conventions.
- How far before expiry the app refreshes, and the exact shape of the single-flight lock (an OkHttp `Authenticator`, an interceptor, or a repository lock).
- Where the refresh token and device ID live in `SessionStore` / `SessionStorage`, as long as they are only ever written to encrypted storage (Phase 3 D-03) and covered by `LogoutClearsStateTest` (the refresh token is cleared on sign-out; the device ID is not).
- Exact S4 limit numbers, unless the researcher finds existing server values to reuse.
- How the app tells an old server (no refresh endpoint yet) from a new one, so the app keeps working against production before John's PR is deployed.

### Deferred Ideas (OUT OF SCOPE)
- App lock (PIN or fingerprint) for a lost or shared phone, now that sessions last 30 days. Its own phase.
- S2 OpenAPI spec of the StiOrmocLibrary API (optional, not planned here).
- Finishing the device-switch flow in the app (`DEVICE_SWITCH_REQUIRED` still can't be completed on the phone); D-14/D-15 may make it rare. Revisit after the server change.
</user_constraints>

<phase_requirements>
## Phase Requirements

ROADMAP lists `Requirements: TBD`. The IDs below are **proposed** from D-01..D-15 so the planner can map plans; the orchestrator should confirm them and add them to REQUIREMENTS.md.

| ID (proposed) | Description | Research Support |
|----|-------------|------------------|
| SES-01 | Sign-in stores a refresh token (encrypted only) and a persisted access-token expiry; the refresh token is cleared on sign-out and session end, the device cookie is not (D-04, D-05, D-11, Phase 3 D-03) | App storage section, `SessionStorage` additions |
| SES-02 | The app refreshes before expiry and once on a 401 (`JWT_INVALID`), one refresh at a time, late replies never write for another account (D-08) | Interceptor design, CAS write |
| SES-03 | A rejected refresh ends the session through the Phase 1 path; offline or transient failure keeps the student signed in (D-03, D-09) | Failure matrix |
| SES-04 | Sign-out revokes the refresh token in the background, even when the access token already expired (D-10) | Revoke endpoint finding |
| SES-05 | No idle sign-out and no `/auth/activity` pings once a session has a refresh token (D-01, D-02) | Old-server gating |
| SES-06 | A known device signs in with the password only; a new device, reinstall or password reset needs the emailed code (D-11, D-12, D-13) | Trusted-device lookup |
| SES-07 | Phone and web sessions coexist; a second phone replaces the first (D-14, D-15) | Server session model |
| SRV-01 | Server: migration, `POST /api/v1/auth/refresh`, rotation, family revoke on reuse, `auth_version` kill, fixed 30-day expiry (D-04..D-07) | Server design |
| SRV-02 | Server S3: every Student/Faculty `/api/v1` route works with only a Bearer token | S3 test design |
| SRV-03 | Server S4: refresh-endpoint limit and sign-in limits per account and per IP | Existing limits table |
</phase_requirements>

## Summary

The app side is a contained change: add a refresh token and a wall-clock access expiry to the encrypted `SessionStorage`, add one application-level OkHttp interceptor that refreshes (proactively and on a 401 `JWT_INVALID`) under a single lock, route a definitive refresh rejection through the existing Phase 1 session-end path, and remove the idle tracker and activity pings. Use an **interceptor, not an `Authenticator`**: the existing unit-test seam (`routedLibraryApi`) short-circuits as an application interceptor, so an `Authenticator` never runs in those tests, and an `Authenticator` cannot refresh before expiry or turn a transient failure into an `IOException`.

The server side is **not additive**, and that is the main planning risk. On `origin/main` every successful sign-in bumps `accounts.auth_version` and revokes every `library_login_sessions` row of the account. Phone and web therefore cannot coexist (D-14) without changing `complete()` in `login-security.service.ts`, the active-account guard (which also enforces a 10-minute idle check on every request, conflicting with D-02), and the web tests. Also, "emailed code only on a new device" (D-11) does not exist on the server today: Student and Faculty are **always** sent a code. Both need John's review before any migration. The existing 7-day "remember this device" web path (`/auth/device/resume`) is not a refresh token (no rotation, no family, needs `LOGIN_DEVICES_ENABLED` and same-origin), so build the new endpoint and table.

Some S4 premises in PROJECT.md do not match `origin/main`: the 8-wrong-attempts rule is **per account** (already), the per-IP limits are 60 sign-ins and 30 code checks per 10 minutes, and all limiters use the default in-memory store (per serverless instance). The real S4 gaps are the new refresh limiter, failure-only counting on the shared-IP limiters, and the shared store that already exists on an unmerged branch.

**Primary recommendation:** Plan server first behind a `MOBILE_REFRESH_ENABLED` flag (dark deploy: migration + code merged, flag off, refresh token only issued to `client:"mobile"` sign-ins when on). Plan the app so a session without a refresh token behaves exactly as today (old server = legacy session with idle tracker intact) and delete the idle code in the last app plan, after the server is deployed.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Issue refresh token at sign-in, rotate, detect reuse, revoke family | API / Backend | Database / Storage | Only the server can invalidate; hash and family live in Postgres |
| Store refresh token + device cookie | Mobile client (`SessionStorage`, encrypted prefs) | — | Never plaintext; backup already excluded |
| Decide when to refresh (leeway, 401) and single-flight | Mobile client (network layer) | — | One lock per process; server cannot know the phone clock |
| Session end on rejected refresh | Mobile client (`ApiClient` + `AuthSessionRepository`) | API (codes) | Reuses Phase 1 `SessionEndingCodes` machinery |
| Trusted-device decision (skip emailed code) | API / Backend | Mobile client (presents cookie) | Server must decide; client only sends the stored cookie |
| Per-account / per-IP / refresh limits | API / Backend | Database (shared store) | Memory store is per serverless instance |
| Phone vs web session coexistence | API / Backend (`library_login_sessions.client`) | — | One-session rule lives in `complete()` and the guard |
| Bearer-only guarantee (S3) | API / Backend tests | — | Web uses cookies and same-origin checks; phone uses none |

## Standard Stack

### Core
No new packages on either side. Everything needed is already in the repos.

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| OkHttp | 4.12.0 | Application `Interceptor` for refresh | Already the app's only HTTP client `[VERIFIED: gradle/libs.versions.toml okhttp = "4.12.0"]` |
| Retrofit + Gson | 2.11.0 | New `refresh` / `revoke` endpoints on `LibraryApi` | Existing pattern `[VERIFIED: libs.versions.toml retrofit = "2.11.0"]` |
| androidx.security:security-crypto | 1.1.0 | Existing encrypted prefs for the refresh token | SEC-04 done; no storage swap this phase `[VERIFIED: libs.versions.toml securityCrypto = "1.1.0"]` |
| express-rate-limit (server) | ^8.6.2 | Refresh limiter | Already used for every auth limiter `[VERIFIED: apps/api/package.json]` |
| jsonwebtoken, node:crypto (server) | ^9.0.3 | Access token via `signSessionToken`; token + hash via `makeDeviceToken` / HMAC | Existing helpers; do not write new crypto |
| node:test + supertest + @electric-sql/pglite (server) | node built-in / ^7.2.2 / ^0.3.14 | Unit, route and SQL tests | Existing pattern `[VERIFIED: apps/api/package.json scripts.test]` |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Interceptor refresh | OkHttp `Authenticator` | Not run by the existing test seam, 401-only (no proactive refresh), returns the 401 to the caller on failure which `unwrap` turns into a session end (breaks D-09) |
| New `/auth/refresh` + table | Extend `/auth/device/resume` (7-day remember-device) | Resume has no rotation or family, requires `x-library-device` + same-origin + `LOGIN_DEVICES_ENABLED`; extending it risks the web flow |
| Own refresh table | Reuse `library_login_sessions.device_token_hash` as the refresh hash | Needs previous-hash storage for reuse detection; mixes two meanings of one column |

**Installation:** none.

**Version verification:** OkHttp 4.12.0 and Retrofit 2.11.0 read from `gradle/libs.versions.toml` this session. No registry lookups were needed because no package is added.

## Package Legitimacy Audit

No external packages are added by this phase, so the legitimacy gate (`gsd-tools query package-legitimacy check`) was not run.

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| (none) | — | — | — | — | — | — |

**Packages removed due to [SLOP] verdict:** none
**Packages flagged as suspicious [SUS]:** none

Note: the research-plan / research-store seam and the package gate were not used because the Bash tool's safety classifier was unavailable during the second half of the session; docs were read through WebFetch.

## Architecture Patterns

### System Architecture Diagram

```
 PHONE (STI ILMS)                                         StiOrmocLibrary API (Express, Vercel) + Postgres
 -----------------------------------------------         ----------------------------------------------------
 Screen -> LibraryRepository facade -> Retrofit call
            |
            v
   OkHttp application chain (in order):
   [1] RefreshInterceptor ----------------------------+
        a) handshake path or explicit Authorization? --> pass through
        b) access token expiring (< leeway)?  --yes--> single-flight refresh (lock, re-check)
        c) proceed; if 401 JWT_INVALID/bare --> single-flight refresh, retry ONCE
   [2] authInterceptor (adds Bearer from store)
   [3] (debug) logging BASIC
   [network] ----------------------------------------> POST /api/v1/auth/refresh {refresh_token}   (no Bearer)
        ^                                                  lock family row FOR UPDATE
        | new access + new refresh                         unknown/expired -> 401 REFRESH_TOKEN_INVALID
        |                                                  already rotated -> revoke session, 401 REFRESH_TOKEN_REUSED
   compare-and-set write to SessionStorage                 account Active + auth_version equal + semester ok
   (only if stored refresh token == the one used)          insert new hash, mark old rotated, sign 15-min access
        |
   outcomes:  OK -> retry original request
              401/403 coded rejection -> return ORIGINAL 401 -> unwrap -> endSessionIfNeeded -> onSessionEnded (Phase 1 path)
              IOException / 5xx / 429 -> throw IOException, session untouched (D-09)

 SIGN-IN (known device):  POST /auth/login {school_id,password,portal:"user",client:"mobile",device_session_id}
                          + Cookie: <stored device cookie>  --> server: trusted device? -> token+refresh (no code)
                                                                      new device     -> otpRequired (emailed code, Gmail SMTP)
 SIGN-OUT:  local clear first -> background POST /auth/refresh/revoke {refresh_token} (works with an expired access token)
 PROTECTED ROUTES: Bearer only -> authenticateJwt -> ensureActiveJwtAccount (account + auth_version + session row)
```

### Recommended Project Structure

App (`app/src/main/java/...`, packages keep the `ui.*` mapping noted in CLAUDE.md):
```
network/RefreshInterceptor.kt     # new: lock, leeway, 401 handling, CAS write; pure helpers testable
network/SessionErrors.kt          # + /auth/refresh in isAuthHandshakePath, + refresh rejection codes
network/dto/AuthDtos.kt           # + refreshToken fields on LoginData, RefreshRequest, RefreshData
network/LibraryApi.kt             # + refresh(), revoke(); login() gains Cookie header
session/SessionStore.kt           # + KEY_REFRESH_TOKEN, KEY_ACCESS_EXPIRES_AT, rotate() CAS, clear() drops refresh
session/InMemorySessionStorage.kt # same members
data/AuthSessionRepository.kt     # completeSignIn saves refresh token; logout revokes it; legacy-only idle code
```
Server (`C:/Users/Ethan/Documents/github/StiOrmocLibrary`, paths on `origin/main`):
```
database/supabase/0NN_mobile_refresh_tokens.sql
apps/api/src/modules/auth/mobile-refresh.service.ts            # new
apps/api/src/modules/auth/mobile-refresh.service.test.ts       # new (PGlite + fakes)
apps/api/src/modules/auth/jwt-auth.routes.ts                   # + /refresh, /refresh/revoke, limiters
apps/api/src/modules/auth/login-security.service.ts            # complete(): client column, no bump, trusted device
apps/api/src/modules/auth/jwt-auth.middleware.ts               # guard: idle check skipped for client='mobile'
apps/api/src/modules/auth/login-device-policy.ts               # + 'refresh' hash kind, MOBILE_* constants
apps/api/src/core/schema-readiness.ts                          # + new columns/table
apps/api/src/core/api-v1-bearer-only.test.ts                   # S3
```

### Pattern 1: Application interceptor with single-flight refresh
**What:** One `Interceptor` placed first in the chain. A `ReentrantLock` (or `synchronized`) guards refresh. Inside the lock, re-read the stored token: if it differs from the token this request sent, another thread already refreshed, so just retry with the stored token and make no server call.
**When to use:** every request except handshake paths (`isAuthHandshakePath`, which must now include `/auth/refresh` and `/auth/refresh/revoke`) and requests that carry their own `Authorization` header (the legacy sign-out revoke).
**Example:**
```kotlin
// Sketch, not final code. Source pattern: OkHttp interceptor chain (application interceptors run before
// RetryAndFollowUpInterceptor) [CITED: github.com/square/okhttp RealCall.getResponseWithInterceptorChain, 4.12.0]
internal class RefreshInterceptor(
    private val store: () -> SessionStorage?,
    private val wallClock: () -> Long = System::currentTimeMillis,   // NOT SystemClock.elapsedRealtime: expiry is persisted
    private val lock: Any = Any(),
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val s = store() ?: return chain.proceed(request)
        if (isAuthHandshakePath(request.url.encodedPath) || request.header("Authorization") != null) return chain.proceed(request)
        val usedRefresh = s.refreshToken() ?: return chain.proceed(request)      // legacy session: do nothing
        if (s.accessExpiresAt()?.let { it - wallClock() < LEEWAY_MS } == true) refreshOnce(chain, s, s.getToken())
        val sentToken = s.getToken()
        val response = chain.proceed(request)
        if (response.code != 401 || !isRefreshable(response) || request.body?.isOneShot() == true) return response
        response.close()
        return when (refreshOnce(chain, s, sentToken)) {
            Refreshed -> chain.proceed(request.newBuilder().removeHeader("Authorization").build())
            Rejected  -> chain.proceed(request)   // replay: caller gets the coded 401, Phase 1 ends the session
            // transient failures throw IOException from refreshOnce
        }
    }
}
```
`refreshOnce` takes the lock, returns early if `store.getToken() != sentToken`, calls `/auth/refresh` through `chain.proceed(...)` with a hand-built request, and writes with `store.rotate(expectedRefresh = usedRefresh, ...)`, which only writes if the stored refresh token is still `usedRefresh` (D-08).

### Pattern 2: Rejected refresh reuses the Phase 1 end path
On a definitive rejection, return the **original** 401 response to the caller. `ApiClient.unwrap` then runs `endSessionIfNeeded`, which clears the store and calls `onSessionEnded` because `JWT_INVALID` is already in `SessionEndingCodes` and the request's token still equals the stored token. No second end path is added (D-03). For a proactive refresh that is rejected, clear nothing in the interceptor; the next real call (or a 401 replay) ends the session the same way. Add new rejection codes (`REFRESH_TOKEN_INVALID`, `REFRESH_TOKEN_REUSED`, `REFRESH_TOKEN_EXPIRED`) to `SessionEndingCodes` and to `sessionEndedMessage`/`userFacingMessage` so a direct unwrap of the refresh reply also ends the session.

### Pattern 3: Server rotation inside one transaction, commit even on rejection
`login-security.service.ts` returns `{ error }` from inside `tx()` so the commit still happens (the failed-attempt counter must persist). Reuse detection must do the same: set `library_login_sessions.revoked_at` and **commit**, then throw. Throwing inside `tx` rolls the revoke back and defeats D-06.
```ts
// Source: pattern from login-security.service.ts (tx + { error } return) [VERIFIED: origin/main]
const result = await tx(async c => {
  const [rows] = await c.execute('SELECT * FROM mobile_refresh_tokens WHERE token_hash=? FOR UPDATE', [hash])
  if (!rows[0]) return { error: invalid() }
  if (rows[0].rotated_at) {                       // reuse: kill the whole family, keep the write
    await c.execute('UPDATE library_login_sessions SET revoked_at=NOW() WHERE session_id=? AND revoked_at IS NULL', [rows[0].session_id])
    return { error: reused() }
  }
  /* expiry, account Active, auth_version equal, semesterAccessEnded, session not revoked ... */
  /* insert next token (same expires_at), mark old rotated_at=NOW(), sign access token */
})
if (result.error) throw result.error
```

### Anti-Patterns to Avoid
- **Authenticator for refresh:** not exercised by `routedLibraryApi`, no proactive refresh, wrong failure shape (see Alternatives).
- **Using `SystemClock.elapsedRealtime()` for the stored access expiry:** the repository's `clock` is monotonic since boot `[VERIFIED: LibraryRepository.kt:31]`; a persisted expiry must use `System.currentTimeMillis()`.
- **Throwing the 401 back after a transient refresh failure:** `unwrap` would end the session on `JWT_INVALID`. Throw `IOException` instead (D-09).
- **Reading the refresh reply body with `unwrap`:** handshake-path 401s map to "Invalid student ID or password." Parse refresh replies in the interceptor / a dedicated helper.
- **Refreshing inside `restoreSession` by hand:** let the interceptor do it; `me()` goes through the chain.
- **Adding the refresh token to `LogoutClearsStateTest`'s reflection scan:** that test scans Compose state fields only. Test storage separately (see Validation).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Refresh token generation and hashing (server) | New random/hash code | `makeDeviceToken()` (32 random bytes, base64url) and `deviceTokenHash(kind, token)` (HMAC-SHA256 keyed by the JWT secret), add kind `'refresh'`; validate input with `isDeviceToken` (43-char regex) | Same primitives already protect device cookies |
| Access token signing | New JWT code | `signSessionToken(user, expiresIn)` from `login-security.service.ts` | Same claims, issuer, audience |
| Transactions and row locks | Ad-hoc queries | `tx(work)` pattern with `FOR UPDATE` as in `complete()` | Prevents double rotation under concurrent refresh |
| Rate limiting | Counters in memory | `express-rate-limit` (`skipSuccessfulRequests`, `keyGenerator`) plus the shared Postgres store from branch `fix/shared-rate-limit` if John merges it | Vercel runs several instances; memory store is per instance |
| Token expiry parsing (app) | Decode the JWT `exp` | Use `expiresIn` from the server reply, stored as `now + expiresIn*1000` | No JWT parsing; clock skew is covered by the 401 fallback |
| Single-flight | Custom queue | One lock + "stored token changed? just retry" re-check | Standard and enough |
| Refresh-token rotation semantics | Invented rules | RFC 9700 section 4.14.2 | Matches the locked D-05/D-06 |

**Key insight:** the server already has every primitive (token, hash, session row, deadline SQL, locking pattern). The risk is in changing the one-session rule and the guard, not in writing refresh code.

## Server Reconnaissance (read-only `origin/main` b0dc644, committed 2026-11-15)

`[VERIFIED: git show origin/main:<path>]` for everything in this section unless tagged. The local remote refs are offline and may trail production (see A1).

### Routes and files
| Concern | File (repo-relative) |
|---------|----------------------|
| Sign-in, code verify/resend, device, activity, `/me` | `apps/api/src/modules/auth/jwt-auth.routes.ts` (router `jwtAuthRouter`) |
| Sign-in logic, OTP, device switch, `complete()`, `signSessionToken`, `deviceAccessLifetime` | `apps/api/src/modules/auth/login-security.service.ts` |
| Password check (`login(body, verifyOnly)`), legacy `issueToken` | `apps/api/src/modules/auth/jwt-auth.service.ts` |
| `authenticateJwt`, `ensureActiveJwtAccount` guard, `verifyAccessToken`, `bearerToken` | `apps/api/src/modules/auth/jwt-auth.middleware.ts` |
| Device constants and hashing | `apps/api/src/modules/auth/login-device-policy.ts` |
| Cookie-session `requireAuth`, CSRF, `requireLogoutAuth` | `apps/api/src/modules/auth/auth.middleware.js`, `auth.routes.js`, `authController.js` |
| Password reset (bumps `auth_version`) | `apps/api/src/modules/auth/password-recovery.service.ts` (`auth_version=auth_version+1` on `accounts` and `users`) |
| Mounts | `apps/api/src/app.js` |
| Schema readiness (health returns 503 if a column is missing) | `apps/api/src/core/schema-readiness.ts` |
| Web client of the same endpoints | `apps/web/src/features/auth/auth-api.ts` |

Mount order that matters for the new endpoint `[VERIFIED: app.js]`:
```
app.use('/api/auth', authRouter)
app.use('/api/v1/auth', jwtAuthRouter)
app.use('/api/public/catalog', publicCatalogRouter)
app.use('/api/v1', authenticateJwt, ensureActiveJwtAccount)
```
The refresh and revoke routes carry no Bearer, so they must live in `jwtAuthRouter` (before the global guard). On an old server `POST /api/v1/auth/refresh` falls through to that guard and answers 401 `JWT_REQUIRED`, not 404.

### Tokens and sessions today
- Access lifetime is already 15 minutes: `expiresInSeconds: Number(process.env.JWT_EXPIRES_IN_SECONDS ?? 900)` `[VERIFIED: apps/api/src/config/env.js:97]`.
- Device mode (`LOGIN_DEVICES_ENABLED === 'true'`, on in production since 2026-11-14 per the app wiki): `deviceAccessLifetime` returns `Math.min(env.jwt.expiresInSeconds, Math.floor((Math.min(lastActivity + LOGIN_IDLE_MS, deadline ?? Infinity) - timestamp) / 1000))`.
- Constants: `LOGIN_IDLE_MS = 10 * 60_000`, `REMEMBER_DEVICE_MS = 7 * 24 * 60 * 60_000`, `SWITCH_DEVICE_MS = 2 * 60_000`, `DEVICE_IDLE_SQL = "last_activity_at>NOW()-INTERVAL '10 minutes'"`, `DEVICE_DEADLINE_SQL = '(remembered_until IS NULL OR remembered_until>NOW())'`.
- **One-session rule lives in `complete()`**: `const version = Number(account.auth_version) + 1, sessionId = randomUUID()`, then `UPDATE accounts SET auth_version=?,updated_at=NOW() WHERE account_id=?` and `UPDATE library_login_sessions SET revoked_at=NOW() WHERE account_id=? AND revoked_at IS NULL`. With devices on and another live session, `complete()` returns `{ deviceSwitchRequired: true, switchToken }` unless the presented browser cookie matches that session.
- **The guard enforces idle on every request**: `` SELECT 1 FROM library_login_sessions WHERE session_id=? AND account_id=? AND auth_version=? AND revoked_at IS NULL AND ${DEVICE_IDLE_SQL}${deadline} `` and also compares `accounts.auth_version` to the token's claim. Only `/auth/activity` and `resumeDevice` update `last_activity_at`. This directly conflicts with D-02.
- Student/Faculty **always** get an emailed code: in `login()`, `if (!['Student', 'Faculty'].includes(verified.role)) return { data: await complete(...) }`, every other role path issues a `login_otp_challenges` row. The device cookie only changes the device-switch check. So D-11 is a **new server behaviour**.
- The device cookie is per session, not per install: `sendLogin` sets `${deviceCookieName}-${sessionId}` (`__Host-library-device` in production, `library-device` otherwise), and `login_device_switches`/`library_login_sessions.device_token_hash` (unique index in `032_login_devices.sql`) store only its hash. Session rows are never deleted by the login code (only revoked), so a revoked session's cookie hash still identifies "this phone signed in as this account before".
- Sign-out today (`POST /auth/device/logout`): needs `LOGIN_DEVICES_ENABLED`, header `x-library-device: 1` and same-origin. `revokeDevice` returns `false` when `!isDeviceToken(token) && !identity?.sessionId`, and the route comment says "An expired bearer can identify its own cookie, but cannot revoke a grant by itself." The app sends no device cookie on sign-out, so **with an expired access token the current server silently does not revoke**. With 30-day sessions that is the common case after a week closed. Hence the recommended `/auth/refresh/revoke` authenticated by the refresh token itself (RFC 7009 style, always 200).
- Native-app compatibility `[VERIFIED]`: `sameOrigin(request)` is `(!site || site === 'same-origin') && (!origin || origin === env.webOrigin || ...)`, so a request with no `Origin` and no `Sec-Fetch-Site` passes. `validateRoleLogin` reads only `school_id`, `login_as`, `portal`, `password`, so extra body fields such as `client` and `device_session_id` are ignored by old servers `[VERIFIED: account-auth.validation.ts:91-109]`.
- Events that already bump `auth_version` (D-07 hooks) `[VERIFIED: git grep]`: password reset (`password-recovery.service.ts`: `UPDATE accounts SET password_hash=?,auth_version=auth_version+1`), semester-end deactivation (`enrollment.service.ts`), admin status change (`users.repository.ts`), role consolidation (`account-consolidation.service.ts`), and **every sign-in** (`complete()`).

### Current rate limits (all default `MemoryStore`, no `store:` option anywhere) `[VERIFIED]`
| Where | Limit | Scope |
|-------|-------|-------|
| `jwtAuthRouter.post('/login')` | 60 per 10 min | per IP (per instance) |
| `/login/verify`, `/login/resend` (`otpLimiter`) | 30 per 10 min | per IP |
| `/device/resume\|switch\|logout` | 60 per 1 min | per IP |
| password recovery request / other steps | 5 / 20 per 15 min | per IP |
| roster begin / other steps | 12 / 35 per 15 min | per IP |
| legacy `POST /api/auth/login` (`auth.routes.js`) | 8 per 15 min, then always 409 `LOGIN_FLOW_UPDATED` | per IP, legacy cookie route only |
| `login_attempt_windows` in `loginSecurityService.login` | 8 wrong passwords, then 10-minute lock (`LOGIN_PAUSED`); one budget across school-ID and email aliases | **per account** (hashed id; unknown ids hashed by identifier) |
| `login_otp_challenges` | 3 wrong codes, `LOGIN_CODE_PAUSED`; 60 s between codes (`LOGIN_CODE_WAIT`); 3 resends | per account / challenge |

So "8 wrong tries / 10 min per IP" in PROJECT.md is actually per account. Per-account password limiting already exists. What does not exist: a refresh limiter, failure-only IP counting, and a store shared across instances. Branch `fix/shared-rate-limit` (unmerged, 2026-11-12) adds `apps/api/src/core/pg-rate-limit-store.ts`, its test, and `database/supabase/037_shared_rate_limits.sql` (table `rate_limit_hits(bucket_key, hits, reset_at)`); note that file's number collides with the applied `037_book_register.sql`, so it will be renumbered.

### Migration conventions and number
- Directory `database/supabase/`, pattern `NNN_short_snake_description.sql`, hand-written Postgres, `IF NOT EXISTS`, `ENABLE ROW LEVEL SECURITY`, `REVOKE ALL ... FROM PUBLIC, anon, authenticated`, safe to run twice; applied one file at a time with `npm run db:supabase -w @sti-library/api -- <file>.sql` (runner rejects anything not matching `^\d{3}_[a-z0-9_]+\.sql$`). Never renumber or edit applied files `[VERIFIED: .cursor/agent-protocol.md, run-supabase-schema.js]`.
- The tracker says latest applied `037_book_register.sql` and **next available `038`**. But `feat/research-maintenance` already holds `038_research_optional_details.sql`, `origin/codex/admin-row-action-dropdowns` holds `040`-`045`, and no branch uses `039`. The vault note "next is 037" is stale. Recommend `039` tentatively; re-check `git ls-tree` across remote branches and confirm with John when the PR opens (Open Question 4).
- A new column or table must also be added to `apps/api/src/core/schema-readiness.ts`; `/api/health` then returns 503 `DATABASE_MIGRATION_REQUIRED` until the migration is applied. **Deploy order is therefore: migration first, code second, or gate the readiness addition behind the same flag** (as `loginDevicesEnabled()` already gates the device columns).
- Project rules `[VERIFIED: CLAUDE.md]`: one branch per change from `main`, never push/merge/deploy/migrate live without Ethan's go-ahead, tests first, `security-reviewer` before each PR plus `database-reviewer` when a migration is added, every work doc has Title/Why/Dates/Status/How/Tracking/Change log under `docs/`.

### Test framework and style
- `npm test` runs `node --test "src/**/*.test.ts" "src/**/*.test.js"` (apps/api). Tests set `NODE_TEST_CONTEXT`, which points `DATABASE_URL` at a dead port, so every DB touch must be faked `[VERIFIED: env.js:36-42]`.
- Auth tests inject fakes: `createJwtAuthService(database, hasher, signer, sessions)`, `createLoginSecurityService(database, verifyCredentials, sendCode, now, newCode, devicesEnabled)` (factory with injectable clock and code generator, but **no unit test exists for it on main**; it is only exercised by `scripts/verify-october16-revisions.ts` and `verify-semester-enrollment.ts` against a real schema).
- Real-SQL pattern: PGlite behind the `?`-placeholder `Pool` shape (`apps/api/src/modules/job-runner/pglite-pool.test.helper.ts`, `job-runner.migration.test.ts` runs a migration twice and asserts RLS and grants). Reuse for the new migration and the rotation SQL.
- Route/guard pattern: `supertest` plus `createApp()` and a stubbed `db.execute`; unmerged branch `chore/api-v1-guard-matrix` has `apps/api/src/core/api-v1-route-guards.test.ts` that enumerates every `/api/v1` route from the Express stack with a signed JWT and a stubbed guard query (`/FROM library_login_sessions/` and `/FROM accounts a LEFT JOIN users u/`). Build S3 on it (Open Question 5).

### Bearer vs cookie resolution (for S3)
On `origin/main` `/api/v1/*` (after `jwtAuthRouter`) is guarded by `authenticateJwt`, which reads **only** `bearerToken(request)` (`/^Bearer\s+([^\s]+)$/i`). No `/api/v1` route uses `verifyCsrfToken` or `sameOrigin`; those live on `/api/auth/*` and the device/login routes. `requireCsrfForStateChanges` is mounted at `/api` after the v1 mounts and skips `authenticationType === 'jwt'`. A few handlers fall back to `request.session?.user` (`dashboard.controller.ts`, `inventory-actor.ts`, `catalog.rbac.ts`) but prefer the JWT identity. So S3 is mostly a **regression guard**, not a bug hunt, on main. Risk: branch `feat/sign-in-hardening` (parked "untested") adds a cookie JWT (`__Host-library-token`) in the same files; production may already differ (A1).

## Common Pitfalls

### Pitfall 1: The one-session rule kills the phone (D-14)
**What goes wrong:** A web sign-in bumps `accounts.auth_version` and revokes every session row, so the phone's next call gets `ACCOUNT_ACCESS_REVOKED` and the refresh family is dead.
**Why:** `complete()` bumps on every sign-in; the guard and any refresh check compare against that single number.
**How to avoid (recommended):** In one migration add `library_login_sessions.client text NOT NULL DEFAULT 'web'` (`'web'|'mobile'`). In `complete()`: for Student/Faculty stop bumping `auth_version` at sign-in; the web revoke and the device-switch lookup filter `client='web'`; a mobile sign-in revokes only prior `client='mobile'` rows and skips the switch gate (D-15). Keep bumps for the security events listed above. Staff roles keep today's behaviour. If John will not drop the sign-in bump, the fallback is a new `accounts.security_epoch` bumped only at the ~8 `UPDATE ... auth_version+1` sites (password-recovery 149-150, enrollment.service 54-63, users.repository 226-227, account-consolidation 45-46 and 100-103) and used by the mobile checks instead. Either way John reviews before any migration.
**Warning signs:** a web test or QA step where signing in on the web signs the phone out.

### Pitfall 2: The guard's idle check ends the session at 10 minutes (D-02)
**What goes wrong:** With pings removed, `last_activity_at` stops moving and the guard answers `SESSION_EXPIRED` after 10 minutes although the JWT is valid.
**How to avoid:** change the guard query to `AND (client='mobile' OR ${DEVICE_IDLE_SQL})` and always apply the deadline predicate for mobile rows; mobile access lifetime is `Math.min(env.jwt.expiresInSeconds, Math.floor((deadline - now)/1000))` (no idle term). Add a guard unit test for a mobile row idle for an hour.

### Pitfall 3: Lost refresh reply locks the student out
**What goes wrong:** The server rotates, the response is lost (`IOException` on a weak connection), the app retries with the old token, the server sees reuse and revokes the family (D-06 literal). The student must sign in again.
**How to avoid:** this is the classic rotation trade-off. Offer John a configurable `REFRESH_REUSE_GRACE_MS` constant defaulting to `0` (D-06 literal). If greater than 0, re-presenting the immediately previous token inside the window while its successor has never been used re-issues a fresh pair instead of revoking. Needs Ethan's decision (Open Question 2). The client mitigation either way: write the new pair with one `commit()` immediately (`PrefsSessionStorage.write` already uses `commit()`).

### Pitfall 4: Old server, new app (idle regression)
**What goes wrong:** If D-01/D-02 ship in the app before the server issues refresh tokens, production still ends sessions after 10 idle minutes and nothing pings.
**How to avoid:** the capability signal is the `refreshToken` field in the sign-in reply. A session without one is a legacy session: keep `SessionActivityTracker`, the pings and the idle copy for it. Delete that code only in the last app plan, after John deploys. State this in the plans; D-01 is satisfied for every session that has a refresh token, and fully when the legacy code is removed.

### Pitfall 5: Offline launch crashes instead of staying signed in (D-09)
**What goes wrong:** `restoreSession()` only catches `ApiException` `[VERIFIED: AuthSessionRepository.kt:358-396]`; an `IOException` from `me()` escapes `lifecycleScope.launch` in `MainActivity.onCreate`. With 30-day sessions, opening the app offline becomes common.
**How to avoid:** in `restoreSession`, on `IOException` keep the stored identity: set `session` from `sessionStore.getSession()` and return true (screens already show offline copy through `userFacingMessage` for `IOException`). Add a test next to `StaffAccountTest.aSavedStudentSessionStillRestores` using a reply lambda that throws `IOException`.

### Pitfall 6: Persisted expiry on the wrong clock
`LibraryRepository` passes `SystemClock.elapsedRealtime()` as `clock` `[VERIFIED: LibraryRepository.kt:31]`; it resets at reboot. Use `System.currentTimeMillis()` for `accessExpiresAt` and tolerate skew through the 401 fallback.

### Pitfall 7: Raw 401 body consumed, one-shot request bodies
Peek the error body with `response.peekBody(...)`; do not consume it, or `unwrap` cannot parse the code. Retry only when `request.body?.isOneShot() != true` (multipart uploads go through Retrofit and OkHttp builds the body again only if re-readable). All app traffic uses the single `ApiClient` OkHttp client `[VERIFIED: grep OkHttpClient]`, so one interceptor covers everything; Coil image loading has its own client and is unaffected.

### Pitfall 8: Deploy order and health check
Adding columns to `schema-readiness.ts` before the migration is applied makes `/api/health` return 503 `DATABASE_MIGRATION_REQUIRED`. Apply the migration first or gate the readiness entry behind `MOBILE_REFRESH_ENABLED`.

### Pitfall 9: The sign-in body is pinned by tests
`LoginRequestBodyTest.signInBodyIsSchoolIdPasswordAndUserPortal` asserts the key set is exactly `school_id, password, portal`. Adding `client` and `device_session_id` (and a `Cookie` header on `/auth/login`, today only sent on `/login/verify`) requires updating that test deliberately. The wiki note "do not add `login_as`" still holds.

## Code Examples

### Encrypted storage additions (app)
```kotlin
// Source: extends session/SessionStore.kt (PrefsSessionStorage). clear() already keeps KEY_DEVICE_COOKIE.
private const val KEY_REFRESH_TOKEN = "refresh_token"
private const val KEY_ACCESS_EXPIRES_AT = "access_expires_at"

// SessionStorage gains (defaults keep other implementers compiling):
fun refreshToken(): String? = null
fun accessExpiresAt(): Long? = null
fun saveRefresh(refreshToken: String, accessExpiresAt: Long) {}
/** Atomic: writes only if the stored refresh token is still [expectedRefresh] (D-08). */
fun rotate(expectedRefresh: String, accessToken: String, refreshToken: String, accessExpiresAt: Long): Boolean = false
```
`PrefsSessionStorage.rotate` runs under the same `@Synchronized` write path as `clear()`, compares, then commits all three keys in one `edit().commit()`. `InMemorySessionStorage.rotate` is `@Synchronized` too. `clear()` removes the two new keys and keeps the device cookie. `SessionStore` delegates with `by`, so it forwards the new members.

### Proposed wire contract (Claude's discretion; follows existing snake_case requests, camelCase replies)
```
POST /api/v1/auth/login        {school_id, password, portal:"user", client:"mobile", device_session_id?}   + Cookie: <device cookie>
POST /api/v1/auth/login/verify {challenge_id, code, device_session_id?, client:"mobile"}                    + Cookie
  -> data: { token, tokenType:"Bearer", expiresIn, redirect, user, refreshToken?, refreshExpiresAt? }
POST /api/v1/auth/refresh      {refresh_token}                       (no Authorization header)
  -> 200 data: { token, tokenType:"Bearer", expiresIn, refreshToken, refreshExpiresAt }
  -> 401 REFRESH_TOKEN_INVALID | REFRESH_TOKEN_EXPIRED | REFRESH_TOKEN_REUSED | ACCOUNT_ACCESS_REVOKED
  -> 429 REFRESH_RATE_LIMITED           -> 5xx transient
POST /api/v1/auth/refresh/revoke {refresh_token}   -> 200 {signedOut:true} always (unknown token included)
```
`refreshToken` is present only when `MOBILE_REFRESH_ENABLED` is on and the body has `client:"mobile"`. Every token row copies the family's original `expires_at` (D-04 does not slide).

### Proposed migration shape (naming follows 029/032; number to confirm)
```sql
ALTER TABLE library_login_sessions
  ADD COLUMN IF NOT EXISTS client text NOT NULL DEFAULT 'web' CHECK (client IN ('web', 'mobile'));

CREATE TABLE IF NOT EXISTS mobile_refresh_tokens (
  token_hash   text PRIMARY KEY,
  session_id   uuid NOT NULL REFERENCES library_login_sessions (session_id) ON DELETE CASCADE,
  account_id   bigint NOT NULL REFERENCES accounts (account_id) ON DELETE CASCADE,
  auth_version integer NOT NULL,
  issued_at    timestamptz NOT NULL DEFAULT now(),
  expires_at   timestamptz NOT NULL,            -- family deadline, copied to every rotated token (D-04)
  rotated_at   timestamptz,                     -- set when this token is exchanged; presenting it again = reuse (D-06)
  replaced_by  text
);
CREATE INDEX IF NOT EXISTS mobile_refresh_tokens_session_idx ON mobile_refresh_tokens (session_id);
ALTER TABLE mobile_refresh_tokens ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON mobile_refresh_tokens FROM PUBLIC, anon, authenticated;
```
Family = `library_login_sessions.session_id`. Trusted device (D-11/D-13): a `client='mobile'` session row for this account whose `device_token_hash` equals the hash of the presented cookie and whose `auth_version` equals the account's current `auth_version`; a password reset bumps it, so trust ends with no extra code. D-16 (added 2026-11-16): every phone sign-in clears `trusted_since` on the account's earlier phone rows, so only the account's most recent phone stays trusted, also after it signs out or its 30 days end; a replaced phone needs the code even with no live phone session (07-07 clears it, 07-09 tests it).

### Failure matrix for the interceptor (D-03, D-09)
| Refresh outcome | App does | Why |
|-----------------|----------|-----|
| 200 | CAS-write pair, retry once | normal |
| 401/403 with a rejection code, or 401 `JWT_REQUIRED` (server rolled back) | return the original 401; Phase 1 ends the session | D-03 |
| `IOException` | throw `IOException`; store untouched | D-09 |
| 5xx, 429, unparsable body | throw `IOException("refresh unavailable")`; store untouched | must not sign out on a transient fault |
| 404 (`REFRESH_DISABLED` with the flag off, or not mounted) | throw `IOException`; store untouched; also when a proactive refresh 404s and the request then gets 401 `JWT_INVALID` | a flag rollback must not sign every phone out (D-09; planning revision 2026-11-16) |
| stored refresh token changed during the call | drop the reply, retry with the stored token or fail the old request | D-08 stale-reply guard |

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Long-lived refresh token, no rotation | Rotation on every use plus replay detection for public clients | RFC 9700 (OAuth 2.0 Security BCP) | Matches D-05/D-06; section 4.14.2: "the previous refresh token is invalidated, but information about the relationship is retained", and on replay the server "will revoke the active refresh token" `[CITED: datatracker.ietf.org/doc/html/rfc9700 section 4.14.2]` |
| `androidx.security:security-crypto` as the recommended store | Library deprecated at stable 1.1.0, no further releases | Android docs | Still works and is already on 1.1.0 (SEC-04). Do not migrate storage in this phase; note for the release phase `[CITED: developer.android.com/privacy-and-security/cryptography]` |

**Deprecated/outdated:** the web "remember this device for 7 days" path is a different mechanism (no rotation); leave it alone.

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Production runs the code at `origin/main` b0dc644 (plus migrations through 037). The offline clone may trail production; the app wiki says production already sends the JWT as an httpOnly `Set-Cookie`, which matches parked branch `feat/sign-in-hardening`, not `main` | Server Reconnaissance | Server plans may target stale code; re-read `main` after `git fetch` when online and ask John what is deployed |
| A2 | Server tests run on Node 22+ with built-in TypeScript stripping (`node --test "src/**/*.test.ts"`); not probed here | Validation Architecture | Wave 0 install step differs |
| A3 | Removing the sign-in `auth_version` bump is safe for Student/Faculty because the session row and guard already reject old tokens | Pitfall 1 | A hidden consumer of the bump (OTP `LOGIN_CHANGED`, legacy cookie sessions) misbehaves; needs John's review and the existing `verify-*` scripts rerun |
| A4 | A grace window for reuse is acceptable to Ethan and John | Pitfall 3 | If rejected, accept occasional forced sign-ins after lost replies |
| A5 | Proposed paths and field names (`/auth/refresh`, `/auth/refresh/revoke`, `client`, `refresh_token`, `refreshToken`) and numbers (leeway 60 s, refresh IP limits) are design choices, not facts | Code Examples | Rename freely inside D-04..D-07 |
| A6 | Migration `039` is free | Migration conventions | Collision; recheck before opening the PR |
| A7 | Trust never expires except by `auth_version` bump; a 180-day cap may be wanted | Trusted-device | Lost or sold phones stay trusted; Ethan to decide |

## Open Questions (dispositioned — Q2, Q3 pending checkpoints)

Each question below carries its disposition from planning (2026-11-16): resolved by a plan, or pending the named blocking checkpoint, which the plan cannot pass without an answer.

1. **Old server vs D-01/D-02 (Pitfall 4).**
   - Known: until John deploys, production enforces the 10-minute idle rule and only pings keep a session alive.
   - Unclear: whether the app APK is distributed before the server deploy.
   - Recommendation: gate the idle code on "no refresh token" and delete it in the last plan. Ask Ethan only if he wants the idle code deleted before the server ships.
   - **Disposition: RESOLVED.** 07-08 gates the idle tracker and pings on "no refresh token"; 07-11 deletes the idle path only after its Task 1 "deployed" checkpoint, backed by a production route probe.
2. **Reuse grace window (Pitfall 3).** Strict D-06 versus a small grace for lost replies. Recommend a constant defaulting to 0 and ask Ethan/John.
   - **Disposition: pending the 07-03 Task 1 checkpoint** (Ethan picks the grace value; the constant defaults to 0, strict D-06). The value goes into the PR body for John (07-10).
3. **D-14 mechanism (Pitfall 1).** Drop the sign-in bump for Student/Faculty (recommended) versus a new `security_epoch`. John decides; both are in the PR description.
   - **Disposition: pending the 07-01 Task 1 design checkpoint** (option-a or option-b, or option-c with changes); 07-07 implements the chosen one and 07-10 lists it with its alternative in the PR body.
4. **Migration number.** `038` is the tracker's next but is already on `feat/research-maintenance`; `039` is free in every branch checked.
   - **Disposition: RESOLVED.** 07-01 Task 1 re-runs the number scan over every local and remote branch before the checkpoint and records the free number in 07-01-SUMMARY.md; 07-10 reserves it in the server tracker.
5. **S3 base.** `chore/api-v1-guard-matrix` is unmerged. Either wait for it, stack the S3 branch on it, or copy its route-enumeration helper.
   - **Disposition: RESOLVED.** 07-10 Task 1 copies the route-enumeration helper and ALLOWED table (read with git show) with a comment naming the source branch; noted in the PR body.
6. **Shared rate-limit store.** Wait for `fix/shared-rate-limit`, or ship the refresh limiter on the memory store with a DB-backed per-family guard (reuse detection already limits a stolen token).
   - **Disposition: RESOLVED.** 07-05 ships the limiters on express-rate-limit's default memory store, like every limiter on origin/main; listed as a question for John in the PR body (07-10).
7. **Where does staleness of the clone matter most?** Confirm with John that `feat/sign-in-hardening` (cookie JWT) is not live, since it touches the same files.
   - **Disposition: RESOLVED for planning.** The server work branches from origin/main, not the clone's branch (07-01 Task 2); the question is asked of John in the PR body (07-10 Task 2 step 5).

## Environment Availability

Not probed this session: the Bash tool's safety classifier was unavailable for most of the run, so no `command -v` checks were made. Known from the repo files: the app builds with the Gradle wrapper (`./gradlew :app:testDebugUnitTest --console=plain`); the server needs `npm install` in `C:/Users/Ethan/Documents/github/StiOrmocLibrary` and a Node version with TypeScript stripping (A2). No live database is needed: server tests use fakes and PGlite. A live Postgres is needed only for John's `--isolated-schema` verify scripts and the final migration, which wait for his approval.

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK + Gradle wrapper | App tests | not probed | Gradle 9.1.0 (wrapper) | — |
| Node + npm | Server tests | not probed | needs TS stripping | — |
| Android emulator API 26 and 36 | Restore re-test (Phase 3 D-14) | not probed | — | Ask Ethan before downloading the API 26 image |
| Production API | Live smoke | online per app wiki | — | Offline: unit tests only |

## Validation Architecture

### Test Framework
| Property | App | Server |
|----------|-----|--------|
| Framework | JUnit 4.13.2, hand-written fakes (no MockK, no MockWebServer, no Robolectric) | `node:test` + supertest + PGlite |
| Config file | `app/build.gradle.kts` | `apps/api/package.json` (`scripts.test`) |
| Quick run | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.RefreshInterceptorTest" --console=plain` | `node --test src/modules/auth/mobile-refresh.service.test.ts` (from `apps/api`) |
| Full suite | `./gradlew :app:testDebugUnitTest --console=plain` (104 existing tests stay green) | `npm test -w @sti-library/api` |

How the app stubs the server today: `routedLibraryApi(requestToken, onRequest, reply)` in `app/src/test/java/com/example/stismartlib/support/TestDoubles.kt` builds a Retrofit client with `ApiClient.authInterceptor` then a stub `Interceptor` that returns a canned `Response`; tests pick replies by `request.url.encodedPath` and run `ApiClient.apiOverride = ...` (see `SignOutRevokeTest`, `SessionEndMappingTest`). The stub is an application interceptor, so **`RefreshInterceptor` must be added to that builder first in the chain** (and `ApiClient.networkInterceptors` / `ApiClientInterceptorsTest` updated), and the refresh call must go through the same stub (`chain.proceed`) so tests can answer `/api/v1/auth/refresh`. `FakeSessionStore` gains the four new members.

### Phase Requirements -> Test Map
| Decision | Behavior | Type | Automated command | File Exists? |
|----------|----------|------|-------------------|-------------|
| D-01 | No idle sign-out for sessions with a refresh token; legacy session keeps tracker | unit | `--tests *LegacyIdleGateTest` | ❌ Wave 0 (`SessionActivityTrackerTest` stays until last plan) |
| D-02 | No `/auth/activity` call after restore or on interaction when refresh token present | unit | `--tests *RestoreRefreshTest` | ❌ Wave 0 |
| D-03 | Rejected refresh -> `sessionEndReason` set, store cleared, `onSessionEnded` once | unit | `--tests *RefreshInterceptorTest` | ❌ Wave 0 |
| D-04 | `refreshExpiresAt` stored, never extended by a rotation (server: every token row keeps family `expires_at`) | unit + PGlite | app `*RotateStorageTest`; server `mobile-refresh.service.test.ts` | ❌ Wave 0 |
| D-05 | Rotation: new pair returned, old token rejected; server stores hash only (column holds HMAC, not the token) | PGlite | `node --test .../mobile-refresh.service.test.ts` | ❌ Wave 0 |
| D-06 | Reuse of a rotated token revokes the family and commits the revoke; second family member unusable | PGlite | same | ❌ Wave 0 |
| D-07 | Password reset / deactivation / `auth_version` bump -> refresh 401 `ACCOUNT_ACCESS_REVOKED` | PGlite | same | ❌ Wave 0 |
| D-08 | One refresh for N parallel 401s; late reply after sign-out or other-account sign-in writes nothing; retry exactly once | unit (threads + gate latch like `aLateRevokeReplyLeavesTheNextSignInAlone`) | `--tests *RefreshInterceptorTest` | ❌ Wave 0 |
| D-08 | Proactive refresh when `accessExpiresAt - now < leeway`; not when unknown | unit with injected wall clock | same | ❌ Wave 0 |
| D-09 | `IOException`, 5xx, 429 on refresh keep the session and throw `IOException`; offline launch stays signed in | unit | `--tests *RefreshInterceptorTest`, `*RestoreOfflineTest` | ❌ Wave 0 |
| D-10 | Sign-out sends `/auth/refresh/revoke` with the refresh token, after local clear, reply ignored (404, 401, 500, offline) | unit (clone of `SignOutRevokeTest`) | `--tests *RefreshRevokeTest` | ❌ Wave 0 |
| D-10 | Revoke works with an expired access token on the server | PGlite/route | `node --test .../refresh-routes.test.ts` | ❌ Wave 0 |
| D-11 | `/auth/login` sends stored cookie + `device_session_id`; token payload without code step yields `SignedIn` | unit | extend `LoginFlowTest`, `LoginRequestBodyTest` | ✅ extend |
| D-11 | Server: trusted cookie hash -> no OTP; unknown or revoked-other-account cookie -> OTP | PGlite | `node --test .../trusted-device.test.ts` | ❌ Wave 0 |
| D-12, D-13 | No cookie -> OTP; password reset bumps `auth_version` -> OTP | PGlite | same | ❌ Wave 0 |
| D-11 | `clear()` keeps the device cookie and drops the refresh token | unit | `--tests *RefreshStorageClearTest` (plain asserts on `FakeSessionStore`, `InMemorySessionStorage`, `PrefsSessionStorage` with the Proxy prefs helper from `PrefsSessionStorageTest`) | ❌ Wave 0 |
| D-14 | Web sign-in leaves a live mobile session valid; mobile sign-in leaves web valid | PGlite | `node --test .../session-coexistence.test.ts` | ❌ Wave 0 |
| D-15 | Second phone after OTP revokes the first phone's session; first phone's refresh -> 401 | PGlite | same | ❌ Wave 0 |
| D-16 | Replaced phone loses trust: its cookie plus the right password gets the emailed code again | PGlite | `trusted-device.test.ts` (row state in `session-coexistence.test.ts`) | ❌ Wave 0 |
| D-02 server | Mobile session idle for an hour still passes the guard; web session still ends at 10 minutes | unit (guard with fake db) | `node --test .../jwt-auth.test.ts` (extend) | ✅ extend |
| S3 | Every Student/Faculty `/api/v1` route with Bearer only (no Cookie, Origin, `Sec-Fetch-Site`, CSRF) never answers an auth/CSRF/origin code (`JWT_REQUIRED`, `JWT_INVALID`, `INVALID_CSRF_TOKEN`, `AUTHENTICATION_REQUIRED`, `DEVICE_ORIGIN`, `SESSION_UPGRADE_REQUIRED`); source scan fails if a v1 mount adds `verifyCsrfToken`/`sameOrigin` | supertest + createApp | `node --test src/core/api-v1-bearer-only.test.ts` | ❌ Wave 0 |
| S4 | Refresh limiter: failures-only per IP, generous overall ceiling; `429 REFRESH_RATE_LIMITED`; existing 8-per-account lock unchanged | supertest | `node --test .../refresh-limits.test.ts` | ❌ Wave 0 |
| Migration | Applies twice, RLS on, anon/authenticated hold no privileges | PGlite (clone of `job-runner.migration.test.ts`) | `node --test .../mobile-refresh.migration.test.ts` | ❌ Wave 0 |
| Cancellation | `CancellationException` propagates out of the interceptor path and refresh helpers | unit (extend `ReviewFixesTest` pattern) | `--tests *ReviewFixesTest` | ✅ extend |

### Sampling Rate
- **Per task commit:** app quick command for the touched test class, or the server single test file.
- **Per wave merge:** `./gradlew :app:testDebugUnitTest --console=plain`, and `npm test -w @sti-library/api` for server waves.
- **Phase gate:** both full suites green, then API 26 and API 36 emulator restore check (Phase 3 D-14, ask Ethan before downloading the API 26 image), then John's `--isolated-schema` verify scripts on his side, before `/gsd-verify-work`.

### Wave 0 Gaps
- [ ] `RefreshInterceptorTest.kt`, `RefreshRevokeTest.kt`, `RefreshStorageClearTest.kt`, `RestoreOfflineTest.kt`, `LegacyIdleGateTest.kt`
- [ ] `TestDoubles.kt`: `FakeSessionStore` new members; `routedLibraryApi` installs `RefreshInterceptor` before `authInterceptor`
- [ ] Update `ApiClientInterceptorsTest` (first interceptor changes), `SessionErrorsTest` (`/auth/refresh` is a handshake path, new codes end a session), `LoginRequestBodyTest` (new body keys), `LogoutClearsStateTest` stays as is (Compose fields only)
- [ ] Server: PGlite helper that loads `029` + `032` + the new migration plus a minimal `accounts`/`users` table; the existing helper hard-codes `019`
- [ ] Server: new test files listed above; no framework install needed

## Security Domain

`security_enforcement` is enabled (absent = enabled); `security_asvs_level: 1`.

### Applicable ASVS Categories
| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | yes | Password + emailed code on a new device; password-only only on a trusted device; per-account lock stays (8 per 10 min) |
| V3 Session Management | yes | 15-min access, 30-day fixed refresh, rotation, family revoke on reuse, revoke on sign-out, kill on `auth_version` bump |
| V4 Access Control | yes | Bearer-only on `/api/v1`; refresh issues a token only for the same account and role; semester-end and status checks repeated at refresh |
| V5 Input Validation | yes | `isDeviceToken` regex before any query; body `client` allow-list; parameterized SQL only |
| V6 Cryptography | yes | `randomBytes(32)`, HMAC-SHA256 hash with the JWT secret, never a custom scheme; app stores in `EncryptedSharedPreferences` AES-256 |
| V7 Error handling / logging | yes | Never log tokens (debug logging stays BASIC); server messages stay generic; app warns with the exception class only |
| V8 Data protection | yes | Backup and device transfer already excluded (`allowBackup="false"`, `data_extraction_rules.xml`, `backup_rules.xml`) `[VERIFIED: AndroidManifest.xml:9-11, res/xml]` |

### Known Threat Patterns
| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Stolen refresh token replayed | Spoofing | Rotation + family revoke on reuse (RFC 9700 4.14.2); failure-only IP limiter |
| Late refresh reply writes tokens for the wrong account | Tampering | Compare-and-set on the stored refresh token (D-08), same idea as the Phase 1 stale-token guard |
| Refresh token left behind after sign-out | Information disclosure | `clear()` removes it; revoke by refresh token works when the access token is expired |
| Token in logs, backups or screenshots | Information disclosure | BASIC-only logging, backup excluded, never `Log` a token |
| Password-only sign-in on a known device bypasses the code | Elevation | Trust bound to the session row + `auth_version`; password reset ends trust; account lock stays |
| Account lock-out DoS by wrong attempts | Denial of service | Existing 8-per-account lock (10 min); do not lower it; IP limiter counts failures only |
| Cross-instance limit evasion | Denial of service | Shared store (`fix/shared-rate-limit`) |
| Downgrade / rollback leaves app holding a refresh token the server no longer knows | Denial of service | Treated as a rejection; student signs in again |
| Sign-out race with refresh | Tampering | CAS write plus session lock in `AuthSessionRepository` |

## Project Constraints (from CLAUDE.md)

- Keep the 104 existing unit tests green; new logic gets a test in the same change.
- minSdk 26 stays; session restore must be re-tested on API 26+.
- No secrets in git; no student personal data in logs, docs or the vault. Test fixtures use synthetic ids such as `TEST0001`.
- `CancellationException` must be rethrown; no raw `ApiException.message` in UI (`userFacingMessage`); no new `!!`; screens do not call the network directly; versions only in `gradle/libs.versions.toml`.
- Keep the `ui.*` package mapping; Kotlin Compose, no ViewModels; new shared state lives on the repository classes.
- Run `graphify update .` after code changes; commit style `feat:`/`fix(auth):`; start work through a GSD command.
- Server repo (JohnBazty's): branch per change from `main`, never push, merge, deploy or migrate live without Ethan's go-ahead; tests first; security-reviewer before the PR, database-reviewer for the migration; plan doc shape under `docs/`; do not touch the working tree of the clone (it sits on `feat/stocktake-sessions`).

## Sources

### Primary (HIGH confidence)
- App repo files read this session: `network/ApiClient.kt`, `network/SessionErrors.kt`, `session/SessionStore.kt`, `session/InMemorySessionStorage.kt`, `session/SessionActivityTracker.kt`, `data/AuthSessionRepository.kt`, `data/LoginFlow.kt`, `network/LibraryApi.kt`, `MainActivity.kt`, `STIOrmocLibraryApp.kt`, `ui/feedback/UserFacingErrors.kt`, tests `SignOutRevokeTest`, `SessionEndMappingTest`, `LogoutClearsStateTest`, `LoginRequestBodyTest`, `StaffAccountTest`, `PrefsSessionStorageTest`, `support/TestDoubles.kt`, `docs/wiki/authentication-and-session.md`, Phase 1 and 3 contexts.
- StiOrmocLibrary `origin/main` b0dc644 via read-only `git show` / `git grep`: files listed in Server Reconnaissance; `database/supabase/029_october16_revisions.sql`, `032_login_devices.sql`, `README.md`; `.cursor/agent-protocol.md`; `CLAUDE.md`.
- RFC 9700 section 4.14.2 `[CITED: https://datatracker.ietf.org/doc/html/rfc9700]`.
- OkHttp 4.12.0 source: `Authenticator.kt` (401 only, null if the challenge cannot be satisfied, caller should check prior attempts), `RetryAndFollowUpInterceptor.kt` (`HTTP_UNAUTHORIZED -> client.authenticator.authenticate`; null means the 401 is returned unchanged), `RealCall.getResponseWithInterceptorChain` (application interceptors first, then RetryAndFollowUp) `[CITED: raw.githubusercontent.com/square/okhttp/parent-4.12.0/...]`.

### Secondary (MEDIUM confidence)
- express-rate-limit configuration reference (`skipSuccessfulRequests`, `skipFailedRequests`, `keyGenerator`, `ipKeyGenerator` for IPv6, `store`) `[CITED: express-rate-limit.mintlify.app/reference/configuration]`.
- Android cryptography page: security-crypto deprecated at 1.1.0 `[CITED: developer.android.com/privacy-and-security/cryptography]`.

### Tertiary (LOW confidence)
- Unmerged server branches `fix/shared-rate-limit`, `chore/api-v1-guard-matrix`, `feat/sign-in-hardening`, `feat/research-maintenance` and remote `codex/*` were inspected by file list and a few quoted lines only; their final content may change.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH, no new packages, versions read from the catalog.
- Architecture (app): HIGH, every touched file read; interceptor-vs-Authenticator rests on read OkHttp source and the read test seam.
- Architecture (server): MEDIUM, `origin/main` read in full for the auth path, but D-14 and D-11 change behaviour the web depends on, and the clone may trail production.
- Pitfalls: HIGH for items 2, 5, 6, 9 (read in code); MEDIUM for 1, 3, 4, 8.

**Research date:** 2026-11-16
**Valid until:** 7 days for the server findings (John's branches move fast), 30 days for the app and OkHttp findings.
