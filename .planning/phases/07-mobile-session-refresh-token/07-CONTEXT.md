# Phase 7: Mobile Session Refresh Token - Context

**Gathered:** 2026-11-16
**Status:** Ready for planning

<domain>
## Phase Boundary

A Student or Faculty member stays signed in on the phone for up to 30 days. Sign-in returns a 15-minute access token and a 30-day refresh token, both kept in encrypted storage. The app refreshes the access token before it expires, and sign-out revokes the refresh token. The emailed sign-in code (Gmail SMTP) is asked for only on a new device.

The work has two parts:
- **Server (StiOrmocLibrary):** a refresh endpoint and migration, S3 tests that every Student/Faculty endpoint works with only a Bearer token (no cookies), and S4 rate limits: sign-in per account as well as per IP, plus a limit on the refresh endpoint. All of it goes in a draft PR for JohnBazty. No merge and no live migration until he approves.
- **App (this repo):** store, use, rotate and revoke the refresh token, and remove the idle sign-out.

For this phase only, the project constraint "the app can't change server contracts" is lifted. S2 (OpenAPI spec) is optional and not planned here.

</domain>

<decisions>
## Implementation Decisions

Already decided on 2026-11-16 (`.planning/PROJECT.md` Key Decisions): 15-min access token, 30-day refresh token in encrypted storage, emailed code only on a new device, Gmail SMTP for codes, S3 and S4 in this phase, S2 optional, draft PR for JohnBazty. Ethan asked for recommendations on the open areas below and locked all of them on 2026-11-16.

### Idle sign-out on the phone
- **D-01:** Remove the 10-minute idle sign-out for phone sessions: `SessionActivityTracker` expiry, `checkIdleTimeout`, `endIdleSession` and the "signed out after 10 minutes of inactivity" message. Putting the phone down does not sign the student out.
- **D-02:** Stop the `POST api/v1/auth/activity` pings, including the ping after restore. The access token is renewed through the refresh token instead (D-05). The server must not end a refresh-token session for being idle 10 minutes.
- **D-03:** Server session-end codes still end the session at once, as Phase 1 built it (`SessionEndingCodes`, the stale-token guard, `shouldReturnToSignIn`). A rejected refresh is one more way the session ends.

### Refresh token rules
- **D-04:** The 30 days run from sign-in and do not slide. Using the app does not extend the deadline; after 30 days the student signs in again. — **Reversibility:** one-way — the expiry is stored per token family in the new server table; changing it later needs a migration and a server contract change.
- **D-05:** The token rotates on every use: each refresh returns a new access token and a new refresh token, and the old refresh token stops working. The server stores only a hash of the refresh token, never the token itself. — **Reversibility:** one-way — the table schema and the refresh endpoint contract are shared with the deployed server.
- **D-06:** Reuse detection: if a refresh token that was already rotated is presented again, the server revokes the whole token family (everything from that sign-in). The phone goes back to sign-in.
- **D-07:** A password reset or change, deactivation or access revoke kills every refresh token for the account (follows the existing `auth_version` bump).
- **D-08:** When the app refreshes: shortly before the access token expires, and once on a 401 from a protected route (retry the request once with the new token). Only one refresh runs at a time; requests that arrive meanwhile wait for it. A sign-in or sign-out during a refresh must not let the late reply write a token for the wrong account (same idea as the Phase 1 stale-token guard).
- **D-09:** Offline: a refresh that fails because there is no internet (`IOException`) keeps the student signed in and shows the usual offline copy. Only a server rejection of the refresh signs out.
- **D-10:** Sign-out revokes the refresh token on the server as a best-effort background call that never blocks sign-out (extends the Phase 1 `revokeServerSession` pattern). Local data is cleared first.

### What counts as a new device
- **D-11:** "Same device" means the device ID the server already gives the app (the device cookie saved by `saveDeviceCookie`), kept in the encrypted session store and not removed by sign-out. If the phone presents that ID, signing in again (for example after the 30 days) needs only the password, with no emailed code.
- **D-12:** A reinstall or cleared app data loses the ID, so the phone counts as new and gets the emailed code.
- **D-13:** A password reset clears the device trust, so the next sign-in needs a code.

### Phone vs web sessions
- **D-14:** Phone and web sessions coexist: one phone session per account, alongside the account's web sessions. A web sign-in no longer ends the phone session. — **Reversibility:** costly — it changes the server's current one-session rule under `LOGIN_DEVICES_ENABLED`, so web session code and its tests in StiOrmocLibrary change too.
- **D-15:** A sign-in on a second phone replaces the first phone's session after the emailed code. The first phone's next refresh is rejected and it returns to sign-in.
- **D-16 (2026-11-16, Ethan):** A replaced phone loses its device trust. When phone B replaces phone A, A's trusted-device row is revoked along with its session, so A needs the emailed code to sign in again. The code is skipped (D-11) only for the account's most recent phone: the one whose trust was not cleared by a later phone sign-in. This still holds after that phone signs out or its 30 days run out. A replaced phone keeps needing the code even when no phone session is live. Reason: a lost or sold old phone plus a known password must not take over the account silently.

### Claude's Discretion
- Refresh endpoint path, request and response field names, and the table design, as long as D-04 to D-07 hold and they follow StiOrmocLibrary conventions.
- How far before expiry the app refreshes, and the exact shape of the single-flight lock (an OkHttp `Authenticator`, an interceptor, or a repository lock).
- Where the refresh token and device ID live in `SessionStore` / `SessionStorage`, as long as they are only ever written to encrypted storage (Phase 3 D-03) and covered by `LogoutClearsStateTest` (the refresh token is cleared on sign-out; the device ID is not).
- Exact S4 limit numbers, unless the researcher finds existing server values to reuse.
- How the app tells an old server (no refresh endpoint yet) from a new one, so the app keeps working against production before John's PR is deployed.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Decisions and scope
- `.planning/PROJECT.md` § Key Decisions — the 2026-11-16 rows (30-day session, code on new device only, SMTP split, draft PR gate, S1 to S5)
- `.planning/ROADMAP.md` § Phase 7 — phase goal and server/app split

### Current auth behaviour (what changes)
- `docs/wiki/authentication-and-session.md` — sign-in, code step, device switch, idle limit and renewal, restore, logout and the revoke-on-sign-out call
- `docs/bugs/2026-10-12-sign-in-login-as.md` — sign-in body probe history
- `.planning/phases/01-sign-in-contract-and-session-end/` — session-end mapping, stale-token guard, sign-out revoke (G-01-1)
- `.planning/phases/03-security-hardening/03-CONTEXT.md` — encrypted-only token storage (D-03 to D-06), backup off, logging limits

### Server
- StiOrmocLibrary repository (JohnBazty), `main` — auth routes, `LOGIN_DEVICES_ENABLED`, `auth_version`, current rate limits (8 wrong tries / 10 min per IP), migration numbering (live DB next is `037`, per the vault). Researcher reads the server code there; no local path is recorded in this repo.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `session/SessionStore.kt` (`SessionStorage`, `PrefsSessionStorage`, `InMemorySessionStorage`, `updateToken`, `deviceCookie`/`saveDeviceCookie`): add the refresh token here; the memory-only fallback already exists.
- `network/ApiClient.kt`: auth header interceptor, `unwrap`/`unwrapSignIn`, `accessTokenFromSetCookie`, `deviceCookieFromSetCookie`, `endSessionIfNeeded`, `onSessionEnded`. The refresh hook belongs here.
- `network/SessionErrors.kt`: `SessionEndingCodes`, `isAuthHandshakePath` (the refresh endpoint must count as a handshake path, so its own errors are handled by the refresh logic, not the generic session-end path).
- `data/AuthSessionRepository.kt`: `login`, `verifyLoginCode`, `completeSignIn`, `restoreSession`, `logout`, `revokeServerSession`, `checkIdleTimeout`/`endIdleSession`/`sendActivity` (the last three are removed by D-01/D-02).
- `data/LoginFlow.kt` `interpretLoginData`: today Student/Faculty always get `CodeRequired`. With D-11 a known device can get a token payload straight away; that branch already exists.

### Established Patterns
- Fake-API test seam and `SessionStorage` fakes from Phase 1/2; tests `SessionEndMappingTest`, `SignOutRevokeTest`, `LogoutClearsStateTest`, `SessionActivityTracker` tests (the last will be removed or rewritten).
- `CancellationException` must propagate (`ReviewFixesTest`).
- No raw `ApiException.message` in UI; use `userFacingMessage`.

### Integration Points
- `MainActivity.onUserInteraction` / `onStart` call the idle tracker; these calls go away.
- `STIOrmocLibraryApp` wires `ApiClient.onSessionEnded`.
- `LibraryApi.kt` gains the refresh endpoint and possibly a logout/revoke change.

</code_context>

<specifics>
## Specific Ideas

- Ethan's reading of D-01/D-02: the student should not notice tokens at all. A phone left closed for a week opens straight to the dashboard (refresh on open), until the 30 days end.
- The accepted trade-off: anyone holding an unlocked phone gets into the app. The phone's own screen lock covers this for now.

</specifics>

<deferred>
## Deferred Ideas

- App lock (PIN or fingerprint) for a lost or shared phone, now that sessions last 30 days. Its own phase.
- S2 OpenAPI spec of the StiOrmocLibrary API (optional, not planned here).
- Finishing the device-switch flow in the app (`DEVICE_SWITCH_REQUIRED` still can't be completed on the phone); D-14/D-15 may make it rare. Revisit after the server change.

</deferred>

---

*Phase: 07-mobile-session-refresh-token*
*Context gathered: 2026-11-16*
