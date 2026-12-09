# Phase 12: Account and Sign-in Parity - Research

**Researched:** 2026-12-09
**Domain:** Android (Kotlin, Compose, Retrofit) client work against the production Express/Supabase API; web parity for password and device-switch flows
**Confidence:** HIGH (server and app source read this session; one item, that production runs `main` HEAD, is assumed)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
- **D-01:** Forgot password switches to the web's link flow. It calls `POST auth/password-recovery/link` with `{identifier}`, shows the server's message, and then disables the button for 60 seconds with the web's "Wait one minute before requesting again" label. The student opens the emailed link and saves the new password on the web's "Create new password" page in the phone's browser, then signs in on the app. (reversible)
- **D-02:** Remove the in-app code reset: the verify-code and new-password steps of `ForgotPasswordScreen`, the `passwordRecoveryRequest`, `passwordRecoveryVerify` and `passwordReset` calls in `LibraryApi`, their DTOs in `AuthDtos.kt`, the repository methods (`requestPasswordReset`, `verifyPasswordResetCode`, `resetPassword` in `AuthSessionRepository` and the `LibraryRepository` facade), and the matching previews. Keep anything shared with sign-in or account activation (for example `LoginCodeStep`, `newPasswordError` if other screens use them).
- **D-03:** The forgot-password field accepts a School ID or a registered school email ("School ID or registered school email", max 254 characters, trimmed). It no longer runs School-ID-only validation.
- **D-04:** ACC-03 and Phase 12 success criterion 2 are reworded to match D-01: the student finishes the reset through the emailed link on the web page, then signs in on the phone. Phase 7's D-13 still applies (a reset clears device trust, so the next sign-in needs the emailed code).
- **D-05:** A "Change password" row in the Profile screen opens a full Change password screen with three fields: Current password, New password, Confirm new password. Not in the drawer.
- **D-06:** Calls `POST auth/change-password` with `current_password`, `new_password` and `confirm_password`. Checks first locally, like the web: at least 8 characters and the two new fields match; the reset page also caps the password at 72 bytes, so reuse the existing byte-limit rule if `newPasswordError` already has it.
- **D-07:** On success the app ends the session locally and returns to sign-in, showing the server's success message there. Uses the existing sign-out clearing path (lists, cart, refresh token, push registration as already handled at sign-out).
- **D-08:** A wrong current password, or any other server error, shows the server's message through the existing user-facing error mapping; the form stays filled except the password fields are not saved across process death.
- **D-09:** When the server says the account must change its password (temporary password), the app opens the Change password screen before the dashboard, with the web's wording: field label "Temporary password" and the text "The library set a temporary password for you. Choose your own password to continue." The student cannot reach the dashboard until the change succeeds.
- **D-10:** Leaving that forced screen (back or close) signs the student out.
- **D-11:** Researcher must find how the server tells a Bearer-token (phone) sign-in that a change is required; if none, report it.
- **D-12:** Copy the web's text word for word: headings, labels, buttons, helper text and local error messages on Forgot password, Change password and the device-switch prompt. Change only words that make no sense in the app (browser-only words) and drop links to the staff portal.
- **D-13:** The device-switch prompt stays an `AppDialog`, with the web's words: title "This account is signed in on another device.", text "Switching will sign out the other device. Cancel to leave it signed in.", buttons "Switch to this device" (busy: "Switching…") and "Cancel". Behaviour does not change: confirm calls `auth/device/switch`, cancel goes back to the first sign-in step.

### Claude's Discretion
- Show/hide toggles on password fields (follow the app's existing password fields).
- Exact placement of the Profile row and the screen's Compose layout, using `PortalScreen`/`PortalField`/`PortalButton`/`ElmsBanner`.
- How the forced change is wired into navigation (a route guard after sign-in, or a flag on the session), as long as D-09 and D-10 hold.

### Deferred Ideas (OUT OF SCOPE)
- An Android App Link so the emailed reset link opens the app instead of the browser (needs John to host `assetlinks.json`). Not chosen (D-01).
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| ACC-01 | A signed-in student can change their password (web's rules and messages); app handles the server's session behaviour after the change | Section "Server contract: change-password"; "Forced change signal"; navigation and sign-out wiring; wording table |
| ACC-02 | Forgot password sends the web's reset link (`password-recovery/link`), accepts School ID or school email, web wording and one-minute wait | "Server contract: password-recovery/link"; wording table; delete/keep inventory |
| ACC-03 | Reset finishes through the emailed link on the web page, then sign in on the phone; in-app code reset removed | Delete/keep inventory (D-02); the link opens `/reset-password` on the web origin |
| VER-01 | New-device sign-in shows the web's `DeviceSwitchPrompt` wording and choices | "Device-switch prompt (VER-01)"; `AppDialog` `confirmBusy` addition |
</phase_requirements>

## Summary

All three server routes the phase needs are mounted on production and work with only a Bearer token (change-password) or no token at all (link). The answer to D-11 is positive and simple: the production sign-in reply carries a top-level boolean **`mustChangePassword`** in `data` on `/auth/login`, `/auth/login/verify`, `/auth/device/switch` and `/auth/device/resume`, and `GET /auth/me` carries the same field. Every other protected route answers **403 `PASSWORD_CHANGE_REQUIRED`** ("Change your temporary password to continue.") while the flag is set. The app's `LoginData` and `MeUser` DTOs do **not** carry the field today, so the app silently ignores it; adding it is a small additive change.

The phase is mostly app-side: one new screen (Change password, voluntary and forced), a shrink of `ForgotPasswordScreen` to one step plus deletion of the code-reset plumbing, a session flag (`LibrarySession.mustChangePassword`) with a nav gate, a one-shot "Password changed" notice on the sign-in screen, and rewording the device-switch `AppDialog`. No new libraries. The existing fake-API unit-test seam (`routedLibraryApi`) covers every new call; the `LogoutClearsStateTest` guard stays green if the new flag lives inside `LibrarySession` (a value replaced on sign-out) rather than in a new `mutableStateOf` field.

**Primary recommendation:** Add `mustChangePassword` to `LoginData`, `MeUser`, `LoginStep.Authenticated` and `LibrarySession`; gate navigation on `session.mustChangePassword`; build one `ChangePasswordScreen` whose forced mode is derived from the session flag (never a nav argument); implement D-07/D-10 through `AuthSessionRepository.logout()` plus a client-side `PASSWORD_CHANGED` session-end reason for the sign-in notice.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Decide whether a password change is required | API / Backend (`accounts.must_change_password`) | App reads it at sign-in and `/auth/me` | Server owns the flag; app only reflects it |
| Enforce the forced change | API / Backend (403 `PASSWORD_CHANGE_REQUIRED` on all other routes) | App nav gate (UX) | Server is the real gate; app gate avoids a dashboard full of 403 banners |
| Change-password validation and session revocation | API / Backend | App does web-matching local pre-checks | Server bumps `auth_version`, revokes all sessions |
| Reset link email and reset page | API / Backend + Web (`/reset-password`) | App only sends the request | D-01: reset is finished in the browser |
| Sign-out clearing after change | App (`AuthSessionRepository.logout`) | Server already revoked | Existing path clears lists, cart, tokens, push |
| Device-switch decision | API / Backend (`deviceSwitchRequired` + `switchToken`) | App dialog | Unchanged behaviour; wording only |

## Standard Stack

No new dependencies. Everything is existing project stack. [VERIFIED: CLAUDE.md "Technology Stack" and `app/src/main/java/` reads this session]

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Retrofit + Gson | 2.11.0 | New `@POST` endpoints in `LibraryApi` | Existing client; DTOs are `data class` with nullable defaults |
| OkHttp | 4.12.0 | Auth interceptor attaches Bearer to `change-password` | `change-password` is NOT an auth-handshake path, so the bearer is attached automatically |
| Jetpack Compose + Material 3 | BOM 2024.09.00 | New screen | `PortalScreen`/`PortalField`/`PortalButton`/`ElmsBanner`/`AppDialog` |
| Navigation Compose | 2.8.9 | New top-level `change_password` route | Existing `AppNavGraph` |
| JUnit 4.13.2 | - | Unit tests with `routedLibraryApi` | Existing seam |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Session flag + nav gate | Nav argument `forced=true` | A nav arg is lost on process death and can be skipped; the flag is re-derived from `/auth/me` on restore |
| `sessionEndReason` code `PASSWORD_CHANGED` for the notice | A new `mutableStateOf` notice field | A new state field must be cleared by `logout()` or `LogoutClearsStateTest` fails by name; the reason code already survives sign-out by design |

**Installation:** none.

## Package Legitimacy Audit

No external packages are installed in this phase. Not applicable.

**Packages removed due to [SLOP] verdict:** none
**Packages flagged as suspicious [SUS]:** none

## Server contract (read from the server repo this session)

Source: `JohnBazty/StiOrmocLibrary` `main`, read via `gh api ... contents/<path>` (raw). Production is assumed to run `main` (the project's `api-route-deploy-gap` skill says the deployed branch is `main`) `[ASSUMED]`; consistent probes made this session: `POST /api/v1/auth/change-password` with `{}` and no token returned HTTP 401, and `GET /api/v1/auth/device` returned `{"success":true,"data":{"enabled":true}}`. No email was sent and no password changed.

### D-11: the forced-change signal (answer: yes, phone-visible, three places)

1. **Sign-in replies.** `apps/api/src/modules/auth/login-security.service.ts:54`:
   `return { token, tokenType: 'Bearer', expiresIn, redirect: dashboardForJwtRole(verified.role), user, mustChangePassword: verified.mustChangePassword === true }`
   This `loginResult` builds every token-bearing reply (`/auth/login` for a known device, `/auth/login/verify`, `/auth/device/switch`, `/auth/device/resume`). `sendLogin` in `jwt-auth.routes.ts` spreads it into `data` (`{ ...rest, ...sessionBody(token) }`), so the field is **`data.mustChangePassword`**, a boolean, always present (true or false). [VERIFIED: server source read this session]
2. **`GET /api/v1/auth/me`.** `jwt-auth.routes.ts:208`: `... mustChangePassword: response.locals.mustChangePassword === true,` inside `data`. This is what `restoreSession()` already calls. [VERIFIED]
3. **Error code on every other protected route.** `jwt-auth.middleware.ts:111`:
   `response.status(403).json({ success: false, code: 'PASSWORD_CHANGE_REQUIRED', message: 'Change your temporary password to continue.' })`
   and the allow-list (`jwt-auth.middleware.ts:55`): `'GET /api/v1/auth/me', 'POST /api/v1/auth/activity', 'POST /api/v1/auth/change-password', 'POST /api/auth/logout', 'POST /auth/logout'`. [VERIFIED]

It is **not** a JWT claim (the token carries `accountId, userId, schoolId, role, authVersion, sessionId` only). The web's `auth-storage.ts` `passwordChangeRequired()` reads `mustChangePassword` from the stored sign-in reply, not from claims. [VERIFIED: `auth-storage.ts`, `jwt-auth.service.ts` `issueToken`]

**App today:** `LoginData` (`network/dto/AuthDtos.kt` lines 47-63) has `token, tokenType, expiresIn, redirect, user, otpRequired, challengeId, emailHint, resendAfter, deviceSwitchRequired, switchToken, refreshToken`, and `MeUser` (lines 152-159) has `id, accountId, schoolId, fullName, email, role`. **Neither has `mustChangePassword`.** Gson ignores the unknown field, so the app currently lets a temporary-password account reach the dashboard where every load then gets 403 `PASSWORD_CHANGE_REQUIRED`. `PASSWORD_CHANGE_REQUIRED` is not in `SessionEndingCodes` (`network/SessionErrors.kt`), so the session is not ended. [VERIFIED: files read this session]

### `POST /api/v1/auth/change-password` (ACC-01)

- **Route:** `jwtAuthRouter.post('/change-password', authenticateJwt, ensureActiveJwtAccount, requireJwtCsrf, passwordChangeLimiter, ...)`. [VERIFIED: `jwt-auth.routes.ts:197`]
- **Auth:** Bearer works. `authenticateJwt` accepts `Authorization: Bearer` first; `requireJwtCsrf` returns `next()` unless `authenticationSource === 'cookie'`, so **no CSRF token and no cookie are needed for a Bearer phone**. No `x-library-device` header and no origin check on this route. [VERIFIED: `jwt-auth.middleware.ts` `requireJwtCsrf`, `requestAccessToken`]
- **Body (snake_case):** `{ "current_password": "...", "new_password": "...", "confirm_password": "..." }` [VERIFIED: `password-change.service.ts`, `auth-api.ts changePassword`]
- **Success:** HTTP 200 `{ "success": true, "data": { "signedOut": true, "message": "Password changed. Sign in with your new password." } }`. [VERIFIED: `password-change.service.ts:57`] The reply also clears the access cookie (irrelevant for a Bearer phone).
- **Session effect:** one transaction does `UPDATE accounts SET password_hash=?,must_change_password=FALSE,auth_version=auth_version+1`, bumps `users.auth_version`, and `UPDATE library_login_sessions SET revoked_at=NOW() WHERE account_id=? AND revoked_at IS NULL`. Every session is dead, including the caller's. There is no "stay signed in" answer: the app must sign out locally (D-07). Success criterion 3's "stays signed in or returns to sign-in" resolves to **always returns to sign-in**. [VERIFIED]
- **Refresh tokens:** the `main` server code has no refresh-token handling (grep of `login-security.service.ts` for `refresh`/`mobile` found nothing); Phase 7's server half is not on `main`. When it lands, Phase 7 D-07 says a password change kills refresh tokens via the same `auth_version` bump. The app code must call `logout()` either way, which already revokes a refresh token or the legacy bearer, best effort. [VERIFIED for `main`; Phase 7 D-07 from CONTEXT]
- **Errors** (all JSON `{success:false, code, message}`):

| HTTP | `code` | `message` (server text) |
|------|--------|-------------------------|
| 422 | `AUTH_VALIDATION_FAILED` | `Enter your current password.` (blank current) |
| 422 | `AUTH_VALIDATION_FAILED` | `Use a password of at least 8 characters (at most 72 bytes), and enter the same confirmation.` |
| 422 | `PASSWORD_UNCHANGED` | `Choose a password different from your current password.` |
| 422 | `CURRENT_PASSWORD_INCORRECT` | `Your current password is incorrect.` |
| 429 | `PASSWORD_CHANGE_PAUSED` | `Too many wrong passwords. Try again in ${ACCOUNT_LOCK_MS / 60_000} minutes.` |
| 429 | `PASSWORD_CHANGE_RATE_LIMITED` | `Too many password change attempts. Please wait 15 minutes.` (10 per 15 min per account) |
| 409 | `PASSWORD_CHANGED_ELSEWHERE` | `Your password changed in another window. Sign in again.` |
| 404 | `USER_NOT_FOUND` | `Account not found.` |
| 401 | `JWT_REQUIRED` / `JWT_INVALID` / `SESSION_EXPIRED` / `ACCOUNT_ACCESS_REVOKED` | session-ending codes; existing `ApiClient` path ends the session |

  [VERIFIED: `password-change.service.ts`, `jwt-auth.routes.ts`, `jwt-auth.middleware.ts`]
- **Wrong-password attempts do not end the session:** `change-password` is not in `isAuthHandshakePath` and 422/429 codes are not in `SessionEndingCodes`. [VERIFIED: `network/SessionErrors.kt`]

### `POST /api/v1/auth/password-recovery/link` (ACC-02)

- **Route:** `jwtAuthRouter.post('/password-recovery/link', recoveryRequestLimiter, ...)`, mounted under `/api/v1/auth` **before** the `/api/v1` JWT gate (`app.use('/api/v1/auth', jwtAuthRouter, ...)` precedes `app.use('/api/v1', authenticateJwt, ...)`), so it needs no token and no special header. [VERIFIED: `jwt-auth.routes.ts:143`, `app.js` lines 117 and 119]
- **Body:** `{ "identifier": "<School ID or school email>" }`; server trims, rejects empty or longer than 254 characters with 422 `AUTH_VALIDATION_FAILED` `Enter your School ID or registered school email.` Do **not** upper-case or School-ID-validate on the client (D-03). The app must NOT send `portal`. [VERIFIED: `password-reset-links.service.ts:15-17`]
- **Success:** HTTP 200 `{ "success": true, "data": { "message": "If an active account matches, a password-reset link will be sent to its saved school email. Check your inbox and junk folder. The link expires in 15 minutes. If it does not arrive, wait one minute and try again or contact the library." } }`. Same answer whether or not an account matches. [VERIFIED: `password-reset-links.service.ts:10`]
- **Rate limit:** 5 requests per 15 minutes per IP (`recoveryRequestLimiter`), 429 `RECOVERY_RATE_LIMITED` `Too many code requests. Please wait 15 minutes.` A server-side 60-second per-account cooldown also silently skips resends (still returns the same message). [VERIFIED: `jwt-auth.routes.ts:139-142`, `password-reset-links.service.ts` `code_sent_at+60_000`] The limiter is per IP; students sharing one campus NAT share the 5-per-15-minutes budget `[ASSUMED]` (default `express-rate-limit` key).
- **The link:** the email opens `<webOrigin>/reset-password#challenge=<id>&token=<hex>` in the browser; the 15-minute single-use link is finished on the web page. [VERIFIED: `password-reset-links.policy.ts` `passwordResetUrl`] Nothing in the app is needed to receive it (D-01).
- **App handling:** `/auth/password-recovery/` is already in `isAuthHandshakePath`, so `/link` is sent with no Authorization header and its errors never end a session. [VERIFIED: `network/SessionErrors.kt`]

### Device switch (VER-01): server behaviour unchanged

`complete()` in `login-security.service.ts` returns `{ deviceSwitchRequired: true as const, switchToken }` (line 85) when another live device session exists; `POST /api/v1/auth/device/switch` needs header `x-library-device: 1` and `loginDevicesEnabled()` (production: enabled, probed above). The app already sends the header and handles the payload (`LibraryApi.deviceSwitch`, `LoginFlow.interpretLoginData`). A phone sends no `Origin`/`Sec-Fetch-Site`, so `sameOrigin()` passes. No server or contract work; wording and a busy label only. [VERIFIED]

## Architecture Patterns

### System Architecture Diagram

```
 Sign-in (login / verify / switch)               App launch (MainActivity)
        |                                                |
        v                                                v
  LoginData.mustChangePassword  ----+      restoreSession -> GET /auth/me -> MeUser.mustChangePassword
        |                           |                     |
        v                           v                     v
  LoginStep.Authenticated(mustChange)       LibrarySession(mustChangePassword)   <-- single flag, replaced on sign-out
        |                                                |
        +----------------------> completeSignIn / restore +
                                                 |
              +----------------------------------+--------------------------+
              | mustChangePassword = true                       false          |
              v                                                                v
   Screen.ChangePassword (forced copy)                          Dashboard (Profile -> "Change password" row
        |  back / close -> logout() -> Login (D-10)                      -> Screen.ChangePassword, voluntary copy)
        |  submit -> POST /auth/change-password (Bearer)
        v
   200 {signedOut:true,message}  -> logout() + sessionEndReason = PASSWORD_CHANGED -> Login shows notice (D-07)
   422/429 -> banner with server message, session stays
   403 PASSWORD_CHANGE_REQUIRED on any other call -> ApiClient hook sets flag -> nav gate opens forced screen

 Forgot password:  ForgotPasswordScreen -> POST /auth/password-recovery/link {identifier}
        -> show server message, button disabled 60 s ("Wait one minute before requesting again")
        -> student opens emailed link in the phone browser -> web /reset-password -> back to app, signs in
```

### Recommended Project Structure
```
app/src/main/java/
├── auth/ChangePasswordScreen.kt      # new: one screen, forced = session.mustChangePassword
├── auth/ChangePasswordRules.kt       # new: pure local validation + web copy constants (testable)
├── auth/ForgotPasswordScreen.kt      # shrinks to the single link-request step
├── data/AuthSessionRepository.kt     # + changePassword(), requestPasswordResetLink(); - 3 recovery methods
├── network/LibraryApi.kt             # + passwordRecoveryLink, changePassword; - 3 recovery calls
├── network/dto/AuthDtos.kt           # + mustChangePassword on LoginData/MeUser; + ChangePassword*/Link* DTOs; - 6 recovery DTOs
└── navigation/                       # Screen.ChangePassword route + gate
```
(Package declarations are `com.example.stismartlib.ui.auth` etc., not the folder; match the existing mapping.)

### Pattern 1: Session flag inside `LibrarySession`
**What:** add `val mustChangePassword: Boolean = false` to `LibrarySession` (`data/models/LibraryModels.kt` lines 332-338: `userType, userName, schoolId, accountId, isAuthenticated`). `endLocalSession()` ends with `session = LibrarySession()`, so the flag resets on every sign-out and server-ended session with no extra code. `LogoutClearsStateTest` scans `MutableState`/`SnapshotStateList` fields only; `session$delegate` is one existing field, so no new field means no test change. [VERIFIED: `LogoutClearsStateTest.kt` `stateFields()`]
**Where it is set:** `completeSignIn(step)` (sign-in, code verify, device switch all funnel through `interpretLoginData` -> `finishSignIn` -> `completeSignIn`) and `restoreSession()` (from `me.mustChangePassword`). Offline restore (the `IOException` branch) cannot know; the 403 hook below covers it.

### Pattern 2: 403 hook, mirroring `onSessionEnded`
`ApiClient.onSessionEnded` is wired in `STIOrmocLibraryApp.onCreate` (`ApiClient.onSessionEnded = { code -> libraryRepository.onServerSessionEnded(code) }`). Add `ApiClient.onPasswordChangeRequired` the same way: in `ApiClient.unwrap`'s failure path, when the resolved code is `PASSWORD_CHANGE_REQUIRED` and the request carried the current token (reuse `requestCarriesCurrentToken`), invoke it; the repository sets `session = session.copy(mustChangePassword = true)` under `sessionWriteLock`. This covers offline restore and an admin setting a temporary password mid-session. Optional but cheap; without it those two cases show the 403 message ("Change your temporary password to continue.", passed through by `sanitizeUserMessage`) on whichever screen loaded first.

### Pattern 3: Navigation gate
- `Screen.ChangePassword : Screen("change_password")` (top-level, reachable from both the forced path and Profile).
- `MainActivity` (`startDestination = when { restored -> Dashboard...; else -> Login }`): add `restored && repository.session.mustChangePassword -> Screen.ChangePassword.route`.
- `LoginScreen.goToWorkspace()`: if `repository.session.mustChangePassword` navigate to `Screen.ChangePassword.route` (still `popUpTo(Login) { inclusive = true }`), else Dashboard.
- `AppNavGraph`: a `LaunchedEffect(session.mustChangePassword)` that navigates to the forced route when the flag turns true while on a Dashboard route (403 hook case). Keep `shouldReturnToSignIn` unchanged: `ChangePassword` is NOT in its exclusion list, so a session that ends while on the change screen (idle, server) already bounces to Login (`NavGraph.kt` lines 18-21).
- Extract the start/redirect choice into a pure function (for example `startRouteFor(restored, mustChangePassword, userType)`) so `SessionRoutingTest` can cover it without Compose.
- Profile row: `ProfileScreen()` takes no parameters and `DashboardScreen(userType, onLogout)` owns the inner `NavHost`. Add `onChangePassword: () -> Unit = {}` to both (defaults keep `ScreenPreviews.kt` lines 194, 202, 632, 642 compiling), and have `AppNavGraph`'s Dashboard `composable` pass `{ navController.navigate(Screen.ChangePassword.route) }` (the same place it passes `onLogout`). Place the row as a new `item { SectionCard { ... PortalButton(... Ghost) } }` after `PhoneNotificationsRow` and before "Account (read-only)" in `ProfileScreen.kt` (lines ~320-325).

### Pattern 4: Forced screen = the same screen, driven by the flag
`ChangePasswordScreen` reads `val forced = repository.session.mustChangePassword`. Copy by mode (web `ChangePasswordPage.tsx`, verbatim):

| Element | forced (`required`) | voluntary |
|---------|---------------------|-----------|
| Heading | `Change your password` | `Change your password` |
| Intro text | `The library set a temporary password for you. Choose your own password to continue.` | `Choose a new password. You will sign in again afterwards.` |
| First field label | `Temporary password` | `Current password` |
| Second label | `New password` | `New password` |
| Third label | `Confirm new password` | `Confirm new password` |
| Button | `Change password` (busy: `Please wait…`) | same |
| Local error | `Use at least 8 characters and matching passwords.` | same |
| Fallback server error | `Your password could not be changed. Try again.` | same |

[VERIFIED: `apps/web/src/features/auth/ChangePasswordPage.tsx` read this session]

D-10: `BackHandler(enabled = forced)` and a close/back affordance both call `repository.logout()` then `navigate(Login) { popUpTo(0) { inclusive = true } }` (identical to the Dashboard's `onLogout` lambda in `NavGraph.kt`). Voluntary mode: back pops to Profile; no sign-out.

### Pattern 5: Success path and the sign-in notice (D-07)
`AuthSessionRepository.changePassword(current, new, confirm)`: `withContext(Dispatchers.IO)`, `ApiClient.unwrap(ApiClient.api.changePassword(ChangePasswordRequest(...)))`, then on success call `logout()` and set `sessionEndReason = PASSWORD_CHANGED_CODE` (new constant). `logout()` sets `sessionEndReason = null` inside its lock, so the assignment must come **after** `logout()` returns (the `sessionEndReason` setter is `private`, so do it inside `AuthSessionRepository`). Add `PASSWORD_CHANGED_CODE -> "Password changed. Sign in with your new password."` to `sessionEndedMessage()` (`ui/feedback/UserFacingErrors.kt`). That string is byte-identical to the server's `data.message` (quoted above), which satisfies "the server's success message" without a new state field; if the planner wants the live server text instead, carry it in a plain (non-Compose) field set after `logout()` and read once by the login screen. The login screen already does `repository.consumeSessionEndReason()?.let { notice = sessionEndedMessage(it) }` (`LoginScreen.kt` line 91) and renders it with `ElmsBannerTone.Info`.

Order matters: the server has already revoked the session when the 200 arrives, so `logout()`'s push `DELETE` and revoke calls use a dead token and fail silently (`bestEffort`, replies never unwrapped). The phone's FCM token is still removed locally in `afterRevoke`. Accept this; a stale server-side push row is pruned by FCM `UNREGISTERED` `[ASSUMED]`.

### Device-switch prompt (VER-01)
Replace the `AppDialog` args in `LoginScreen.kt` lines 124-153:

| Field | Now | Change to (web `DeviceSwitchPrompt.tsx`, verbatim) |
|-------|-----|----------------------------------------------------|
| `title` | `Signed in somewhere else` | `This account is signed in on another device.` |
| `message` | `Your account is still signed in on another device or browser. Continue here to sign it out there.` | `Switching will sign out the other device. Cancel to leave it signed in.` |
| `confirmText` | `Continue here` | `Switch to this device` (busy: `Switching…`) |
| `dismissText` | `Cancel` | `Cancel` (unchanged) |

Web behaviour to match: confirm calls `confirmDeviceSwitch(switchToken)`; cancel does `setSwitchToken(''); setMessage('')` and returns to the first sign-in form; a `DEVICE_SWITCH_EXPIRED` clears the prompt. The app's existing handlers already do the same (`onDismiss` -> `leaveCodeStep()`; failure -> `leaveCodeStep()` plus banner). [VERIFIED: `LoginPage.tsx` lines 81-91, 121-126, 165]

**Busy label gap:** `AppDialog` (`components/AppDialog.kt`, signature lines 97-108) has no busy state and the current `onConfirm` sets `pendingSwitchToken = null`, closing the dialog before the request starts, so "Switching…" would never show. Add `confirmBusy: Boolean = false` to `AppDialog` (disable both buttons, show `confirmText` as given) and keep the dialog visible until the call finishes: set `visible = pendingSwitchToken != null`, only null the token in `finally`, and pass `confirmText = if (isSubmitting) "Switching…" else "Switch to this device"`. Block `onDismiss` while `isSubmitting`. The dialog has 6 call sites; a defaulted param is non-breaking. Extract the four strings as constants (for example in `auth/LoginRules.kt` or a `DeviceSwitchCopy` object) so a unit test can pin them to the web's text.

### Anti-Patterns to Avoid
- **Nav argument for forced mode:** lost on process death and spoofable by route; derive from the session flag.
- **A new `mutableStateOf` notice or flag on a repository class:** `LogoutClearsStateTest` seeds every Compose state field with a sentinel and expects `logout()` to clear it, so a notice meant to survive sign-out fails the guard by name.
- **Persisting `mustChangePassword` in `SessionStore`:** re-derived from `/auth/me` on restore; persisting it risks a stale forced screen.
- **Saving password fields with `rememberSaveable`:** D-08; use `remember` (see `LoginScreen`'s `password`).
- **Sending `portal` or uppercasing the identifier on `/link`:** the field takes an email; `normalizeSchoolId` upper-cases and `loginSchoolIdError` rejects emails.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Password length/byte rule | A second byte counter | `newPasswordError(password, confirmation)` for the 72-byte rule | Already enforces `toByteArray(Charsets.UTF_8).size > 72` |
| Sign-out clearing | A new clearing routine | `AuthSessionRepository.logout()` / `endLocalSession()` | Clears lists, cart, tokens, push; guarded by `LogoutClearsStateTest` |
| Error text | Raw `error.message` in UI | `userFacingMessage(error, fallback)` | Project rule; add/adjust code mappings there |
| Fake server in tests | A new HTTP stub | `routedLibraryApi` in `test/.../support/TestDoubles.kt` | Real interceptors run, no network |
| Countdown | A timer class | `LaunchedEffect` + `delay(1_000)` (as `LoginScreen`'s resend countdown) | Existing pattern; keep the arithmetic in a pure function for tests |

## Delete / keep inventory for D-02 (grep of `app/src/main`, `app/src/test`, `app/src/androidTest`)

**Delete (only used by the old in-app reset):**
- `ForgotPasswordScreen.kt`: `PasswordResetStage` enum, the `previewStage` parameter, the Verify and Reset stages, `startAgain`, the resend countdown, the `BackHandler`, the `pendingResetToken` read. File shrinks to the single request step.
- `LibraryApi.kt` lines 117-123: `passwordRecoveryRequest`, `passwordRecoveryVerify`, `passwordReset`, plus the six imports at lines 30-35. Replace with `passwordRecoveryLink` and add `changePassword`.
- `AuthDtos.kt` lines 161-192: `PasswordRecoveryRequest`, `PasswordRecoveryChallengeData`, `PasswordRecoveryVerifyRequest`, `PasswordRecoveryTokenData`, `PasswordResetRequest`, `PasswordResetData`.
- `AuthSessionRepository.kt`: `requestPasswordReset` (183), `verifyPasswordResetCode` (210), `resetPassword` (219), `pendingResetToken` (199-200), the `PasswordResetChallenge` import and three DTO imports (lines 10, 21-23).
- `LibraryRepository.kt`: facade `requestPasswordReset` (117), `verifyPasswordResetCode` (122), `resetPassword` (125), `val pendingResetToken` (line 67), the `PasswordResetChallenge` import (line 15).
- `LibraryModels.kt` lines 505-509: `PasswordResetChallenge`.
- `ScreenPreviews.kt` lines 137-157: `ForgotPasswordCodeDarkPreview`, `ForgotPasswordResetPreview`, and the `PasswordResetStage` import (line 12). Keep `ForgotPasswordScreenPreview` and add a Change password preview (forced and voluntary).
- `LogoutClearsStateTest.sessionEndClearsPendingRecoverySecrets` (lines 123-140): remove the four `pendingResetToken` lines; the `pendingActivationGrant` assertions stay.

**Keep (shared; verified callers):**
- `LoginCodeStep` — used by `LoginScreen.kt:205` and `ActivateAccountScreen.kt:305`. Its `verifyLabel/backLabel/codeLabel` params can stay (harmless).
- `newPasswordError` and `isValidLoginCode` — `ActivateAccountScreen.kt:396`; `LoginRulesTest` asserts the exact strings `"Use at least 8 characters."` and `"The passwords do not match."`, so do not reword it.
- `clearPendingRecovery()` and `pendingActivationGrant` — called by `ActivateAccountScreen.kt:111,125` and `endLocalSession()`. Keep the name.
- `isAuthHandshakePath` branch `encodedPath.contains("/auth/password-recovery/")` — still needed for `/link`. `SessionErrorsTest` lines 26-28 assert `/request`, `/verify`, `/reset` paths; they still pass (substring match). Add a `/link` assertion.
- `Screen.ForgotPassword`, its `NavGraph` composable and the "Forgot password?" link in `LoginScreen.kt:379`.
- `UserFacingErrors.kt` codes: `RECOVERY_CODE_INVALID`, `RECOVERY_LOCKED`, `RECOVERY_TOKEN_INVALID` become unreachable. `SessionErrorsTest.signInCodesHaveFixedCopy` (lines 79-91) lists them plus `PASSWORD_UNCHANGED` and `RECOVERY_RATE_LIMITED`, so remove from both the mapping and that list together, or leave both. Recommend: delete the three dead ones; keep `PASSWORD_UNCHANGED` and `RECOVERY_RATE_LIMITED` but see the wording note below.
- Docs: `docs/wiki/authentication-and-session.md` "Password reset" section (lines ~39-47), the rotation paragraph at line 35 (`pendingResetToken`), and the stale "app still cannot complete the switch" sentence under the sign-in steps; `docs/wiki/web-vs-mobile-comparison.md` line 86 and line 101 mention the same gaps. Update in the same change.

No `androidTest` file references recovery or device-switch text (grep). `FakeLibraryServer` answers only `/api/v1/auth/login` plus a 404 fallback.

## Wording (D-12): verbatim web strings

**Forgot password** (`PasswordRecoveryPage.tsx`):
- Eyebrow: `STI COLLEGE ORMOC · SMART LIBRARY`; heading: `Forgot password`
- Intro: `For Students, Faculty, Staff and the library administrator. We send a secure link to the school email already saved on your account.` (Staff/administrator mention is true and harmless; Ethan may trim it since the app is Student/Faculty only. Planner: keep verbatim unless Ethan says otherwise.)
- Field label: `School ID or registered school email`; `maxLength=254`; value trimmed before sending
- Button: `Send reset link`; busy `Sending request…`; waiting `Wait one minute before requesting again`
- Success: the server's `data.message` shown as a success banner
- Helper under the form: `Open the email link to choose your new password. Your password stays unchanged until you save it there.`
- Link: `Return to Log In` (the app's existing label is "Back to sign in"; use the web's)
- Error fallback: `Password recovery is unavailable. Please try again.`
- Wait starts only after a **successful** response (`setRetryAt(Date.now()+60_000)`); an error does not start it.
- Do not render the web's staff-portal return link (`/staff`) (D-12).

**Server-message pass-through caveat:** `userFacingMessage` rewrites several codes the web shows raw. For word-for-word parity on these two screens:
- `AUTH_VALIDATION_FAILED` -> app says `Please check the highlighted fields.`; the web shows the server message. On the Change password screen show `error.message` for this code (it carries `Enter your current password.` or the 8/72/confirmation text).
- `PASSWORD_UNCHANGED` -> app says `Choose a password different from your current one.`; server says `...current password.` Align the mapping to the server text.
- `RECOVERY_RATE_LIMITED` -> app says `Too many password reset attempts. Please wait 15 minutes and try again.`; server says `Too many code requests. Please wait 15 minutes.` Drop the mapping so `otherApiMessage` passes the server text through, or align it.
- `CURRENT_PASSWORD_INCORRECT`, `PASSWORD_CHANGE_PAUSED`, `PASSWORD_CHANGE_RATE_LIMITED`, `PASSWORD_CHANGED_ELSEWHERE` are unmapped, so `otherApiMessage` -> `sanitizeApiMessage` passes the server text through (it filters only strings containing words like "exception", "bearer", "unauthorized", `{`). "Too many wrong passwords. Try again in 15 minutes." passes. [VERIFIED: `UserFacingErrors.kt` read this session]
- Add `PASSWORD_CHANGE_REQUIRED` -> `Change your temporary password to continue.` for the pre-gate case.

**Local validation for Change password** (web `submit`): `if (password.length < 8 || password !== confirmation) { setError('Use at least 8 characters and matching passwords.') }`. Do NOT call `newPasswordError` first (its messages differ and are test-pinned for Activate). Recommended pure function in `ChangePasswordRules.kt`: blank current -> `Enter your current password.` (server text); else `length < 8 || mismatch` -> the web string; else `newPasswordError(...)` only for its 72-byte branch (D-06). Kotlin `String.length` counts UTF-16 units like JS `.length`.

## Common Pitfalls

### Pitfall 1: `sessionEndReason` wiped by `logout()`
**What goes wrong:** setting `PASSWORD_CHANGED` before `logout()`, then the login screen shows no notice. **Why:** `logout()` assigns `sessionEndReason = null` after `endLocalSession()`. **Avoid:** set it after `logout()` returns, inside `AuthSessionRepository`. **Detect:** unit test asserting `repo.sessionEndReason == "PASSWORD_CHANGED"` after `changePassword`.

### Pitfall 2: A late 401 re-ends the session with a different reason
**What goes wrong:** after the server revokes everything, an in-flight call (activity ping, a load) gets 401 and `onServerSessionEnded` overwrites the reason. **Why not in practice:** `endSessionIfNeeded` ignores replies whose request token is not the stored token (`requestCarriesCurrentToken`), and `onServerSessionEnded` returns early when `!session.isAuthenticated`. **Avoid:** call `logout()` immediately on the 200 and do not await anything else first.

### Pitfall 3: Forced screen skipped on offline restore
`restoreSession()`'s `IOException` branch restores from stored identity and cannot read the flag. **Avoid:** the 403 hook (Pattern 2); test it.

### Pitfall 4: Editing Ethan's dirty files
`git status` shows `LoginScreen.kt`, `DashboardScreen.kt`, `AppDialog.kt`, `PortalUi.kt`, `LibraryModels.kt` and others as modified but uncommitted. This phase edits `LoginScreen.kt`, `DashboardScreen.kt`, `AppDialog.kt` and `LibraryModels.kt`. CLAUDE.md says stage by explicit path and never stage Ethan's dirty files; a whole-file `git add` would commit his uncommitted work. **Avoid:** have the planner add a task note: inspect `git diff` on each touched file first and stage with `git add -p`, or ask Ethan to commit or stash his theme work before execution.

### Pitfall 5: Rate limit on `/link` is per IP
5 requests per 15 minutes. Repeated manual testing or a shared network can hit `RECOVERY_RATE_LIMITED` (429). Verification on production must never send a link to a real student (CONTEXT specifics); use the fake API.

### Pitfall 6: `PasswordResetStage` removal breaks previews and the `LoginCodeStep` KDoc
Compile errors in `ScreenPreviews.kt` if previews are not removed in the same change.

### Pitfall 7: Wrong current password locks the account's change-password budget
`PASSWORD_CHANGE_PAUSED` after repeated wrong current passwords (separate from sign-in lock). Do not auto-retry on error.

## Code Examples

### DTOs and endpoints (additive)
```kotlin
// AuthDtos.kt  (field names match the verified server contract above)
data class ChangePasswordRequest(
    @SerializedName("current_password") val currentPassword: String,
    @SerializedName("new_password") val newPassword: String,
    @SerializedName("confirm_password") val confirmPassword: String,
)
data class ChangePasswordData(val signedOut: Boolean? = null, val message: String? = null)
data class PasswordResetLinkRequest(val identifier: String)
data class PasswordResetLinkData(val message: String? = null)
// plus: val mustChangePassword: Boolean? = null  on LoginData and MeUser

// LibraryApi.kt
@POST("api/v1/auth/change-password")
suspend fun changePassword(@Body body: ChangePasswordRequest): Response<ApiEnvelope<ChangePasswordData>>

@POST("api/v1/auth/password-recovery/link")
suspend fun passwordRecoveryLink(@Body body: PasswordResetLinkRequest): Response<ApiEnvelope<PasswordResetLinkData>>
```
Gson serializes `ChangePasswordRequest` with the `@SerializedName` keys; the success path must `unwrap` (needs `success == true` and `data != null`, both true for the 200 reply).

### Sign-in flag plumbing
```kotlin
// LoginFlow.kt interpretLoginData: add to LoginStep.Authenticated(...)
mustChangePassword = data.mustChangePassword == true,
// AuthSessionRepository.completeSignIn: session = LibrarySession(..., mustChangePassword = step.mustChangePassword)
// AuthSessionRepository.restoreSession (online branch): ... mustChangePassword = me.mustChangePassword == true
```

### Repository call (sketch)
```kotlin
suspend fun changePassword(current: String, new: String, confirm: String) = withContext(Dispatchers.IO) {
    ApiClient.unwrap(ApiClient.api.changePassword(ChangePasswordRequest(current, new, confirm)))
    logout()                                   // clears lists, cart, refresh token, push (best effort)
    sessionEndReason = PASSWORD_CHANGED_CODE   // after logout(): logout() nulls it
}
```

### Test with the existing seam
```kotlin
ApiClient.apiOverride = routedLibraryApi(onRequest = { requests += it }) { request ->
    when (request.url.encodedPath) {
        "/api/v1/auth/change-password" ->
            200 to """{"success":true,"data":{"signedOut":true,"message":"Password changed. Sign in with your new password."}}"""
        else -> 404 to """{"success":false,"code":"NOT_FOUND","message":"Not found"}"""
    }
}
```
(Pattern from `KnownDeviceSignInTest`: `FakeSessionStore(signedInSession())`, `ApiClient.initialize(store)`, `LibraryRepository(store, clock = { 0L })`, reset `ApiClient.apiOverride = null` in `@After`.)

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| In-app 3-step code reset (`request`, `verify`, `reset`) | Emailed link to the web page (`/link`) | Web switched; routes `request/verify/reset` are still mounted (422 on empty body, probed 2026-12-09) | D-01/D-02: delete the in-app steps; the old routes may disappear later |
| App ignores `mustChangePassword` | App reads it at sign-in and `/auth/me` | This phase | Temporary-password accounts stop landing on a 403-ridden dashboard |

**Deprecated/outdated:** `docs/wiki/authentication-and-session.md` says the app "cannot complete the switch"; the code (`switchDevice`, `LoginScreen` dialog) already does.

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Production runs `main` HEAD of the server repo (deployed branch is `main` per the project skill; probes consistent) | Server contract | If production lags `main`, `mustChangePassword` or `/link` behaviour could differ; re-probe `/link` (empty body -> 422) and re-read before execution. Change-password and `/link` route existence is directly confirmed by probe |
| A2 | `/link` rate limit is keyed by IP (express-rate-limit default) so shared NAT shares the budget | `/link` section | A student could see 429 sooner than expected; message text is passed through anyway |
| A3 | A stale server-side push row after a change-password sign-out is pruned by FCM `UNREGISTERED` | Pattern 5 | Phone could receive pushes for the old account until next sign-in; low impact |
| A4 | Ethan may want the staff/administrator sentence dropped from the forgot-password intro | Wording | Cosmetic |

## Open Questions (RESOLVED)

1. **Server message vs fixed string for the post-change notice (D-07).**
   - Known: the server text is exactly `Password changed. Sign in with your new password.`
   - Unclear: whether D-07 wants the live `data.message` (survives a server wording change) or a constant.
   - Recommendation: use the constant via `sessionEndedMessage(PASSWORD_CHANGED_CODE)`; mention in the plan that it equals the server literal. Switch to a plain-field carry only if Ethan objects.
   - RESOLVED: fixed string, 12-02 Flagged assumptions.
2. **How to verify the forced flow on production.** It needs an account with `must_change_password = TRUE`, which only an admin (John) can set; Ethan's test account will not have it. Recommendation: cover the forced flow entirely on the fake API (unit and `FakeLibraryServer` UI test) and list a production check as optional/human, dependent on John. Success criterion 5 permits this (fake API for everything except Ethan-driven changes).
   - RESOLVED: fake API in 12-03; production check optional at the 12-04 checkpoint, only if John sets a temporary password.
3. **Does a real production change-password need Ethan's go-ahead?** Yes, it changes the test account's password (CONTEXT specifics). Make it a `checkpoint:human-verify` at end of phase.
   - RESOLVED: 12-04 Task 3 checkpoint, after Ethan's go-ahead.
4. **Phase 7 server half pending:** when refresh tokens land, confirm the server revokes them on change-password (D-07 says yes). No app change needed.
   - RESOLVED: no app change; follow-up for John's server work.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK | Gradle unit tests | yes | OpenJDK 25.0.4.1 (project targets Java 11 source/target via AGP) | - |
| Gradle wrapper | tests | yes | `./gradlew` present, Gradle 9.1.0 per CLAUDE.md | - |
| adb | device smoke | yes | `$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe` present | - |
| `gh` CLI | server source reads | yes | authenticated (used this session) | - |
| Emulator (Pixel_5 camera-less) | `androidTest` UI test | not probed | - | Skip UI test; unit tests cover logic; Ethan runs device smoke |

**Missing dependencies with no fallback:** none found.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4.13.2 (JVM unit tests), AndroidX Test + Compose UI test (instrumented) |
| Config file | `app/build.gradle.kts` (no separate config) |
| Quick run command | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.ChangePasswordTest" --console=plain` |
| Full suite command | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` (project baseline) |
| Instrumented (optional, needs emulator) | `./gradlew :app:connectedDebugAndroidTest --console=plain` |

### Phase Requirements -> Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| ACC-01 | `change-password` sends `current_password/new_password/confirm_password` with Bearer, no cookie; 200 -> session cleared, `sessionEndReason == PASSWORD_CHANGED`; 422 `CURRENT_PASSWORD_INCORRECT` keeps session and surfaces server text | unit | `./gradlew :app:testDebugUnitTest --tests "*ChangePasswordTest"` | Wave 0 (new) |
| ACC-01 | Local rule: `<8` or mismatch -> `Use at least 8 characters and matching passwords.`; blank current -> `Enter your current password.`; `>72` bytes rejected | unit | `... --tests "*ChangePasswordRulesTest"` | Wave 0 (new) |
| ACC-01 (D-09) | `mustChangePassword:true` in login/verify/switch data sets `session.mustChangePassword`; `/auth/me` true sets it on restore; 403 `PASSWORD_CHANGE_REQUIRED` sets it via hook; sign-out clears it | unit | `... --tests "*MustChangePasswordTest"` | Wave 0 (new) |
| ACC-01 (D-09/D-10) | Pure start/redirect function: restored + flag -> `change_password`; flag false -> dashboard; signed out on `change_password` -> back to sign-in | unit | `... --tests "*SessionRoutingTest"` | exists, extend |
| ACC-01 (D-07) | Sign-out clearing unchanged and still complete after adding the flag | unit | `... --tests "*LogoutClearsStateTest"` | exists, edit (drop `pendingResetToken`) |
| ACC-02 | `/link` body is `{"identifier":"..."}` trimmed, no Authorization header, no upper-casing, email accepted; success message returned; 429 `RECOVERY_RATE_LIMITED` text | unit | `... --tests "*PasswordResetLinkTest"` | Wave 0 (new) |
| ACC-02 | 60-second wait arithmetic (pure function) and label selection | unit | same class | Wave 0 (new) |
| ACC-02 | `/link` is an auth-handshake path; `/change-password` is not | unit | `... --tests "*SessionErrorsTest"` | exists, extend |
| ACC-03 | No reset-code API remains: reflection or compile check that `LibraryApi` has no `passwordRecoveryVerify`/`passwordReset` (compile of deleted symbols) | build | `./gradlew :app:compileDebugKotlin :app:compileDebugUnitTestKotlin --console=plain` | n/a (compile) |
| VER-01 | Device-switch copy constants equal the web strings (`This account is signed in on another device.`, `Switching will sign out the other device. Cancel to leave it signed in.`, `Switch to this device`, `Switching…`, `Cancel`) | unit | `... --tests "*DeviceSwitchCopyTest"` | Wave 0 (new) |
| VER-01 | Switch flow behaviour unchanged (`interpretLoginData` keeps `switchToken`; `switchDevice` posts `{switch_token}` with `x-library-device: 1`) | unit | `... --tests "*LoginFlowTest"` | exists |
| ACC-01/VER-01 | Forced screen shows the temporary-password copy; back signs out | instrumented | `./gradlew :app:connectedDebugAndroidTest` | Wave 0 (optional; extend `FakeLibraryServer` with a `mustChangePassword:true` sign-in body and `/api/v1/auth/change-password`) |

### Sampling Rate
- **Per task commit:** the single new/edited test class via `--tests`
- **Per wave merge:** `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain`
- **Phase gate:** full suite green (baseline count only increases), then `graphify update .`
- **Human check (end of phase):** Ethan signs in on the emulator with his test account; light and dark screenshots of Change password and the device dialog via the `android-visual-verification` skill; a real production change-password only with Ethan's go-ahead

### Wave 0 Gaps
- [ ] `ChangePasswordTest.kt`, `ChangePasswordRulesTest.kt`, `MustChangePasswordTest.kt`, `PasswordResetLinkTest.kt`, `DeviceSwitchCopyTest.kt` in `app/src/test/java/com/example/stismartlib/`
- [ ] Extend `SessionRoutingTest`, `SessionErrorsTest`, `LoginFlowTest`; edit `LogoutClearsStateTest`
- [ ] No framework install needed

## Security Domain

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | yes | Server-side bcrypt and lockout (`PASSWORD_CHANGE_PAUSED`); app never stores or logs passwords; send only over HTTPS |
| V3 Session Management | yes | Change-password revokes all sessions server-side; app signs out locally via `logout()` (no stale token) |
| V4 Access Control | yes | Server returns 403 `PASSWORD_CHANGE_REQUIRED` on every other route; the app gate is UX only |
| V5 Input Validation | yes | Local pre-check mirrors the server; server remains authoritative (422) |
| V6 Cryptography | no | No client crypto added; token storage unchanged (`SessionStore`) |
| V8 Data Protection | yes | Password fields in `remember`, never `rememberSaveable`, never logged (`HttpLoggingInterceptor` is BASIC only) |

### Known Threat Patterns

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Password left in saved instance state or log | Information disclosure | `remember` not `rememberSaveable`; clear fields on success/leave; BASIC logging only (existing D-10 rule) |
| Student bypasses forced change by killing the app | Elevation / bypass | Flag re-read from `/auth/me` on restore; server 403 gate regardless |
| Account enumeration through reset | Information disclosure | Server returns the same message either way; show the server message verbatim, no "account not found" branch |
| Reset-link abuse / email bombing | Denial of service | Server limits (5/15 min per IP, 60 s per account); app disables the button for 60 s |
| Stale account data after change | Information disclosure | Reuse `logout()` clearing path; `LogoutClearsStateTest` guard |
| Secrets in docs or vault | Information disclosure | Tests use synthetic values only (`TEST0001`, `token-a`); no real student data |

## Sources

### Primary (HIGH confidence)
- `JohnBazty/StiOrmocLibrary` `main`, read via `gh api` this session: `apps/api/src/modules/auth/jwt-auth.routes.ts`, `jwt-auth.middleware.ts`, `jwt-auth.service.ts`, `login-security.service.ts`, `password-change.service.ts`, `password-reset-links.service.ts`, `password-reset-links.policy.ts`, `password-recovery.service.ts`, `login-device-policy.ts`; `apps/api/src/app.js` (mount order); `apps/web/src/features/auth/ChangePasswordPage.tsx`, `PasswordRecoveryPage.tsx`, `DeviceSwitchPrompt.tsx`, `LoginPage.tsx`, `auth-api.ts`, `auth-storage.ts`, `ProtectedRoute.tsx`
- In-repo files read this session: `AuthSessionRepository.kt`, `AuthDtos.kt`, `LoginFlow.kt`, `LoginRules.kt`, `LoginScreen.kt`, `ForgotPasswordScreen.kt`, `NavGraph.kt`, `Screen.kt`, `MainActivity.kt`, `ApiClient.kt`, `SessionErrors.kt`, `UserFacingErrors.kt`, `AppDialog.kt`, `LibraryRepository.kt` (lines 95-135), `ProfileScreen.kt`, `STIOrmocLibraryApp.kt`, `LogoutClearsStateTest.kt`, `SessionRoutingTest.kt`, `SessionErrorsTest.kt`, `TestDoubles.kt`, `FakeLibraryServer.kt`
- Production probes (no email, no password change): `POST /api/v1/auth/change-password` `{}` -> 401; `GET /api/v1/auth/device` -> `enabled: true`

### Secondary (MEDIUM confidence)
- `.claude/skills/api-route-deploy-gap/SKILL.md` (deployed branch is `main`)

### Tertiary (LOW confidence)
- None

## Project Constraints (from CLAUDE.md)
- Production API only, no staging; the app cannot change server contracts. All work here is client-side.
- Keep the `LibraryRepository` facade; screens go through it. Auth calls live in `AuthSessionRepository`, endpoints in `LibraryApi`, bodies in `network/dto/AuthDtos.kt`.
- minSdk 26 stays; no new secrets in git; no student personal data in logs, docs or the vault.
- Every change keeps existing unit tests green; new logic gets a test in the same change. Baseline: `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain`.
- Use `userFacingMessage(error, fallback)`; never show raw `ApiException.message` (see the pass-through list above for the codes where the server text is shown on purpose, through the mapping).
- Rethrow `CancellationException` in coroutine code (`ReviewFixesTest.cancellationStillPropagates` enforces it).
- No `!!`; use `?.`, `?:`, `takeIf`. Use `Elms*`/`Portal*` components; theme tokens, not raw colours (`sti-design-system` skill). Every screen gets a `@Preview` in `ui/preview/ScreenPreviews.kt`.
- Package names differ from folders (`auth/` declares `com.example.stismartlib.ui.auth`).
- Never stage Ethan's dirty files; stage by explicit path. Run `graphify update .` after code changes.
- Device smoke: never type credentials; Ethan signs in; no borrow submits on production.
- Edit through a GSD workflow (`/gsd-execute-phase`), not directly.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH, nothing new is added
- Server contract: HIGH, handlers read directly; only "production == `main`" is assumed (A1)
- Architecture and delete/keep inventory: HIGH, every caller grepped across `main`, `test`, `androidTest`
- Pitfalls: HIGH for the `sessionEndReason` and `LogoutClearsStateTest` interactions (read the code); MEDIUM for push-row cleanup (A3)

**Research date:** 2026-12-09
**Valid until:** 2026-12-23 (the server repo is active; re-check the three handler files and the production probes before execution)
