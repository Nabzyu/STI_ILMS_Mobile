---
title: Authentication and session
tags: [auth, security, session]
---

# Authentication and session

Back to [index](README.md). Related: [Networking and API](networking-and-api.md), [Error handling](error-handling.md).

## Roles

`data/models/UserType.kt` maps the server's role string:

| Server role | `UserType` | Label |
|---|---|---|
| `Faculty` | `FACULTY` | Faculty |
| anything else / null | `STUDENT` | Student |

**Only Student and Faculty accounts can use the app.** Every other account (Librarian, Admin, desk Staff or any role the server adds later) uses the library website. The app always signs in through the server's `user` portal, which refuses every other role before opening a session. As a backstop, `UserType.fromAllowedRole` accepts only `Student` and `Faculty` (trimmed, case-insensitive) and returns null for anything else. Sign-in then refuses the account with `ACCOUNT_ROLE_NOT_SUPPORTED` (`UNSUPPORTED_ACCOUNT_CODE`), revokes the session the server opened and shows "This app is for students and faculty only. Please use the library website." (one constant, `UNSUPPORTED_ACCOUNT_MESSAGE`). A saved session with any other role is dropped at launch, its server session revoked, and the sign-in screen shows the same message. The app has no staff screens or staff role. Covered by `UnsupportedAccountTest` and `UserTypeTest`.

## Sign in — students and faculty only

The server has a **user** portal (Student, Faculty) and a **staff** portal (Admin, Librarian, Staff). A role/portal mismatch is answered with the same `INVALID_CREDENTIALS` as a wrong password and counts against the account's budget of **8 wrong attempts per 10 minutes** (then `429 LOGIN_PAUSED`). The app only uses the user portal, so each press costs at most one attempt. A librarian who tries the app anyway sees "Invalid school ID or password" (the server can't say it's the wrong portal) and uses one attempt.

`LibraryRepository.login(schoolId, password)`:
1. Normalises the school ID (trim, upper-case) and clears any previous session, so no stale `Authorization` header is sent.
2. `POST api/v1/auth/login` with `{school_id, password, portal: "user"}`, built by `loginRequestFor` (`data/LoginFlow.kt`) and pinned by `LoginRequestBodyTest`. Live probe 2026-11-12 (fake ID): the server accepts `portal`, `login_as`, both or neither, and rejects an invalid `portal` with 422 `AUTH_VALIDATION_FAILED`. The app sends only `portal: "user"`; do not add `login_as`.
3. `interpretLoginData` (`data/LoginFlow.kt`) decides what came back:
   - **Student / Faculty:** `{otpRequired, challengeId, emailHint, expiresIn: 600, resendAfter: 60}` → `LoginOutcome.CodeRequired`. The login screen switches to the code step (`auth/LoginCodeStep.kt`).
   - A token payload (a known phone, or the code step's reply) → `completeSignIn` saves token + identity and the refresh token, and sets `session`; it starts idle tracking only for a session with no refresh token (see "Idle limit and session renewal"). A staff role is refused.
   - **Known phone:** sign-in sends `client: "mobile"` and `device_session_id` from the stored device cookie (`KnownDeviceSignInTest`). On the new server a phone it already knows skips the emailed code and gets the token payload straight away; a new phone still gets the code step. Only the account's most recent phone is trusted this way; a replaced phone gets the code again. An older server ignores both fields.
   - `deviceSwitchRequired` (only when the server's device sign-in feature is on) → `LoginOutcome.DeviceSwitchRequired(switchToken)`. After the code step, or straight after the password on a known phone, the app shows the web's DeviceSwitchPrompt (`DeviceSwitchCopy`, `DeviceSwitchCopyTest`): "This account is signed in on another device." / "Switching will sign out the other device. Cancel to leave it signed in." with "Switch to this device" and "Cancel". Switch sends `POST api/v1/auth/device/switch` `{switch_token}` and signs in here, showing "Switching…" while it runs; a second tap, Cancel or back is ignored meanwhile. Cancel returns to the first step and leaves the other device signed in. The switch token lives in screen state only and is dropped when the prompt closes. A failed switch closes the prompt and shows the sign-in error banner. Production has the device feature on (2026-11-14, `GET /api/v1/auth/device` answered `enabled: true`). The app's own sign-out no longer triggers it; a genuine sign-in on another device within 10 minutes still does.
4. Code step: `verifyLoginCode` → `POST api/v1/auth/login/verify` `{challenge_id, code}` (6 digits) returns the normal token payload. "Resend code" → `POST api/v1/auth/login/resend` `{challenge_id}`, disabled for the 60-second cooldown (countdown on the button). "Back to sign in" or the system back button returns to the password form. A wrong code (`LOGIN_CODE_INVALID`) shows under the field; `LOGIN_CODE_PAUSED` (3 wrong codes) and `LOGIN_CHANGED` send the user back to the password form.

**Rotation and process death:** the school ID, code step (`LoginChallengeSaver`), code and resend countdown survive rotation and the app being closed in the background (`rememberSaveable`). The password is never saved. Activation keeps its step, ID, challenge and code the same way; the short-lived activation grant lives only in repository memory (`pendingActivationGrant`), so it survives rotation but not process death, in which case the screen starts again with a message.

Client-side validation in `LoginScreen` (`auth/LoginRules.kt`): school ID must match the server rule `^[A-Z0-9][A-Z0-9._-]{2,49}$` after upper-casing (e.g. `02000123456`); password required. Server field errors (`school_id`, `password`) are shown under the fields. On success the user goes to `dashboard/{type}` and the login screen is removed from the back stack.

## Forgot password

"Forgot password?" under the Sign in button opens `ForgotPasswordScreen` (`forgot_password`). It mirrors the web's link reset in one step: School ID or school email (trimmed, no token) → `POST api/v1/auth/password-recovery/link` `{identifier}`. The screen shows the server's neutral message as sent and keeps the button disabled for one minute after a success. The student saves the new password on the web's "Create new password" page from the emailed link, then signs in on the phone with the emailed code (a reset clears device trust, Phase 7 D-13). The server decides who can reset, and the app shows the same message either way. The path is an auth handshake (`isAuthHandshakePath`): no bearer token, and its errors never end a session. The old in-app code reset is removed (Phase 12).

## Change password

Profile has a Change password button that opens `ChangePasswordScreen` (`change_password`). It sends `POST api/v1/auth/change-password` `{current_password, new_password, confirm_password}` with the bearer token. The web's local rules apply (`PasswordRules.kt`) and server messages are shown as sent. Success signs out through `logout()`, and the sign-in screen shows "Password changed. Sign in with your new password."

A temporary password (`mustChangePassword` on sign-in replies and `/auth/me`, or a 403 `PASSWORD_CHANGE_REQUIRED`) opens the same screen in forced mode first. There, back or Log out signs out, and the flag lives only in the in-memory `LibrarySession` (`MustChangePasswordTest`).

## Activate account (students only)

The server retired `POST /auth/register` (it always returns `410 REGISTRATION_FLOW_REPLACED`). New students now **activate** an account that is already on the semester enrollment roster, like the website's roster sign-up. "New student? Activate your account" on the sign-in screen opens `ActivateAccountScreen` (`activate_account`):

1. `GET api/v1/auth/roster-registration` → `{enabled, open}`. Not enabled → "temporarily unavailable" with Try again; enabled but no open semester → "opens when the library starts the semester" (`activationAvailability` in `data/LoginFlow.kt`).
2. **Student ID** → `POST …/roster-registration/begin` `{school_id}`. The server emails a code to the **school email on the roster** (so no email field, and the old `@stu.sti.edu.ph` rule is gone). It answers the same whether or not the ID is eligible or already has an account.
3. **Code** (reuses `LoginCodeStep`) → `…/verify` `{challenge_id, code}` → a short-lived `grant`, kept in memory only. Resend is a new `begin`, enabled after 60 seconds.
4. **Password** (twice; `newPasswordError`) → `…/complete` `{challenge_id, grant, password, confirm_password}`. The account is created **active**; the app returns to sign-in with the Student ID filled in and "Your account is active…".

Errors: `STUDENT_ID_INVALID`, `ROSTER_CODE_INVALID` (back to step 2 if it happens at the password step), `ROSTER_PASSWORD_INVALID`, `ROSTER_REGISTRATION_CLOSED`. Faculty and staff accounts are set up by the library. These endpoints are treated as sign-in requests (no bearer token).

## Session storage — `session/SessionStore.kt`

- Stores `token`, `account_id`, `school_id`, `full_name`, `role` in `EncryptedSharedPreferences` (`smartlib_session`, AES-256 GCM/SIV via `MasterKey`).
- **Fail closed:** the token is only ever written to the encrypted store. If it cannot be opened, the app deletes the store and its Keystore master key and retries once. If the second open also fails, the session lives in `InMemorySessionStorage` for this run only, nothing is written to disk, and the student signs in again next launch. The legacy `smartlib_session_fallback` file is deleted at every launch without being read. The warning logged on failure names only the exception class.
- **Refresh token and access expiry** (`refresh_token`, `access_expires_at`) live only in the same encrypted store (in memory if it cannot be opened), never in plain preferences. `rotate` swaps in the new pair only if the old refresh token is still the stored one, so a stale reply cannot overwrite a newer sign-in (`RefreshStorageClearTest`).
- **Sign-out** (`clear()`) removes the token, identity and refresh token but keeps the device cookie, so the same phone can sign in without a code next time.
- Writes use `commit()` so the token is readable before the very next request.
- `getSession()` returns null unless token, account id ≥ 0, school ID and role are all present.

## Refresh token and the 30-day phone session

On the new server (flag `MOBILE_REFRESH_ENABLED`) a mobile sign-in returns a short-lived access token (about 15 minutes, `expiresIn`) and a **refresh token** that lasts 30 days. The phone stays signed in for those 30 days without any idle sign-out or `/auth/activity` pings (D-01, D-02).

- **Renewal:** `RefreshInterceptor` (`network/RefreshInterceptor.kt`, first in the OkHttp chain) calls `POST api/v1/auth/refresh` `{refresh_token}` when the access token is within 60 seconds of expiring, and once more when a request is answered 401 `JWT_INVALID`, then retries that request once. Each refresh rotates the pair. Only one refresh runs at a time; requests that arrive meanwhile wait and reuse the new token, and a reply for an account that has since signed out is dropped (`RefreshConcurrencyTest`, `RefreshInterceptorTest`).
- **Offline or server trouble keeps the student signed in:** no signal, a timeout, 429, 5xx or 404 (`REFRESH_DISABLED`, the flag rolled back) mean the server never judged the token, so the old pair stays and the request fails as an ordinary offline or error message. Only a rejection (`REFRESH_TOKEN_INVALID`, an expired or reused token, other 4xx) ends the session, through the normal session-ended path (`ApiClient.unwrap` clears the store and returns to sign-in). A rejected refresh token is remembered and never sent twice.
- **Restore at launch:** with a refresh token, `restoreSession()` calls `/auth/me` (the interceptor refreshes first if the access token lapsed) and sends no `/auth/activity`. If the phone is offline (`IOException`), it stays signed in on the stored name, school ID and role, nothing is written or cleared, and screens show their offline copy. A staff role in the stored identity still ends the session. A rejected refresh returns false, clears the store and sets `sessionEndReason`. A cancelled restore never signs in. Pinned by `RestoreOfflineTest`.
- **Sign-out:** local data is cleared first, then a background `POST api/v1/auth/refresh/revoke` `{refresh_token}` ends the session on the server (it works with an expired access token); a legacy session uses `/auth/device/logout` as before (`RefreshRevokeTest`, `SignOutRevokeTest`).
- **Unlocked phone:** anyone holding an unlocked phone is in for up to 30 days; the screen lock is the protection. An app PIN or fingerprint lock is a later phase.

## Idle limit and session renewal (legacy sessions only)

A session with **no refresh token** (today's production server, until it issues them) keeps the old rule. `AuthSessionRepository.completeSignIn` and `restoreSession` start the idle tracker only when `sessionStore.refreshToken() == null`, so everything below applies to those sessions and not to refresh sessions. `LegacyIdleGateTest` pins both sides: a refresh session sends no pings and is still signed in 11 idle minutes later; a legacy session still pings and idles out. Plan 07-11 deletes this path once the server issues refresh tokens in production.

The server ends a session after **10 minutes without activity**; only `POST api/v1/auth/activity` (Bearer) refreshes it, returning `{token, idleSeconds}`. The app follows the web client's `SessionActivity.tsx`:

- **What counts as activity:** any touch or key press (`MainActivity.onUserInteraction` → `LibraryRepository.onUserInteraction`). Normal API calls do not count, on the server or in the app.
- **When it pings:** at most once every 30 seconds, always following the latest interaction (a throttled touch schedules one ping for when the 30 seconds are up). The renewed token replaces the stored one (`SessionStore.updateToken`). Offline or failed pings are retried on the next touch.
- **Local expiry:** if 10 minutes pass with no interaction, the next touch, or the app returning to the foreground (`MainActivity.onStart` → `checkIdleTimeout`), signs the user out with "You were signed out after 10 minutes of inactivity." The logic is in `session/SessionActivityTracker.kt` (unit-tested).
- **After a restore** the app pings once, because `/auth/me` does not refresh the server's idle window.
- Unlike the web app, there is no 60-second countdown warning.

## Restore, expiry and logout

- **Restore:** at launch, `restoreSession()` calls `/auth/me`, then `/auth/activity` for a legacy session only (a refresh session sends no ping). On success it refreshes stored identity. On any `ApiException` it clears everything and returns false; a session-ending code is shown on the login screen. With no connection (`IOException`) it keeps the saved session signed in, see "Refresh token and the 30-day phone session".
- **Server-side invalidation:** `SESSION_EXPIRED`, `SESSION_UPGRADE_REQUIRED`, `JWT_REQUIRED`, `JWT_INVALID`, `ACCOUNT_ACCESS_REVOKED` and `ACCOUNT_DEACTIVATED` (`network/SessionErrors.kt`), or a bare 401 from any non-sign-in endpoint, end the session. `ApiClient.unwrap` clears the stored session and calls `ApiClient.onSessionEnded` (wired in `STIOrmocLibraryApp`) → `LibraryRepository.onServerSessionEnded` clears in-memory data and `session`. `AppNavGraph` watches `session.isAuthenticated` and returns to `login`, which shows the reason (`sessionEndedMessage`). Errors from the sign-in endpoints never end a session. `JWT_ROLE_FORBIDDEN` (a 403 for one resource) does not sign out. PDF receipt and invoice downloads and the attendance pass PNG end the session the same way through `ApiClient.endSessionIfNeeded`. A session-ending reply ends the session only when the request carried the token that is still stored, so a late reply for an earlier sign-in or an already-renewed token cannot sign out the current account; such a reply surfaces as an ordinary failed request ("The request could not be completed."), never as session-ended copy. A request sent with no token (for example one OkHttp had queued when a sign-out or a session end cleared the store) never ends a session either; its JWT_REQUIRED reply is an ordinary failed request. Sign-out and a server session end run under one lock, so a sign-out is never reported as a session end. A bare 401 off the sign-in endpoints carries the message "Your session has ended. Please sign in again." `SessionEndMappingTest` pins the mapping, and `shouldReturnToSignIn` (`navigation/NavGraph.kt`, `SessionRoutingTest`) is the return-to-sign-in rule.
- **One session per account:** a sign-in on the web (or another phone) revokes this one; the app sees `ACCOUNT_ACCESS_REVOKED` or `SESSION_EXPIRED` and returns to login.
- **Logout:** clears stored session, all in-memory lists and the cart; navigation pops to `login`. It also resets loading flags and the activation grant, and `LogoutClearsStateTest` fails if a new repository state field is not cleared.
  - Sign-out also asks the server to end this session. A refresh session sends `POST api/v1/auth/refresh/revoke` with its refresh token (see above). A legacy session sends a best-effort `POST api/v1/auth/device/logout` with the signed-out token as Bearer and the header `x-library-device: 1`.
  - The request goes out in the background after local data is cleared, so sign-out never waits for the network.
  - Its reply is ignored: 404 `DEVICE_DISABLED` when the server's device feature is off, any error, or offline. It never ends a session or shows session-ended copy, and it carries its own token, so it cannot end a newer sign-in.
  - Why: with `LOGIN_DEVICES_ENABLED` on, an un-revoked session active in the last 10 minutes made the next sign-in return `deviceSwitchRequired` (UAT gap G-01-1, 2026-11-14).
  - Sign-out also removes this phone's push registration (`DELETE api/v1/notifications/push/phone` with the signed-out bearer) and clears the app's notifications from the tray, since the app posts no other notifications (D-30). A push that arrives while nobody is signed in is dropped, not shown. The per-account yes/no push choice stays on the phone across sign-out (D-14), so the next sign-in of the same account keeps its answer.
  - `SignOutRevokeTest` pins it.
