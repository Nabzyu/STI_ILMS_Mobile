---
status: diagnosed
trigger: "resign-in-after-signout-another-device: After signing out in the app, signing in again (password plus emailed code) on the same device shows 'account is signed in on another device'"
created: 2026-11-14T00:00:00Z
updated: 2026-11-14T00:00:00Z
---

## Current Focus

bug_class: Bohrbug (deterministic: re-sign-in within 10 min of the last /auth/activity ping always hits it while the server flag is on)
hypothesis: CONFIRMED - production LOGIN_DEVICES_ENABLED=true makes /auth/login/verify return deviceSwitchRequired whenever an un-revoked session active in the last 10 min exists and the request lacks its device cookie; the app's sign-out never revokes its own server session and the app never sends the device cookie, so its own previous session blocks re-sign-in.
test: done (server code read at main 2dacbde; GET /auth/device -> enabled:true; POST /auth/device/logout reachable from a native client)
expecting: n/a
next_action: Return ROOT CAUSE FOUND to orchestrator (goal: find_root_cause_only). Fix is planned via plan-phase --gaps.

reasoning_checkpoint:
  hypothesis: "Re-sign-in on the same phone shows 'signed in on another device' because the server's device gate (LOGIN_DEVICES_ENABLED=true) sees the app's own previous library_login_sessions row as live (last_activity_at < 10 min, revoked_at NULL), and the app neither revoked it at sign-out (logout() is local-only) nor sent the matching __Host-library-device cookie (no CookieJar, no device_session_id)."
  confirming_evidence:
    - "Server complete() L62-77 returns deviceSwitchRequired only when devicesEnabled() and a live un-revoked session exists without a matching browser token"
    - "GET /api/v1/auth/device on production returns enabled:true"
    - "LibraryRepository.logout() L530-535 -> endLocalSession() clears only local state; LibraryApi has no logout route"
    - "OkHttpClient built without a CookieJar; LoginVerifyRequest has only challenge_id + code"
    - "UAT Test 1 order: sign in -> sign out -> sign in again immediately (well inside 10 min)"
  falsification_test: "Sign out, wait more than 10 minutes with the app idle (no /auth/activity), then sign in again: if the hypothesis holds, the code step succeeds. Or: call POST /auth/device/logout with the Bearer token before clearing, then re-sign-in immediately: it should succeed. If the message still appears in either case, the hypothesis is wrong."
  fix_rationale: "Revoking the app's own session on sign-out (POST /api/v1/auth/device/logout, Bearer + x-library-device: 1, before sessionStore.clear()) removes the live row that triggers the gate, which is the root cause on the app side; handling deviceSwitchRequired via /auth/device/switch covers a genuine other device. Turning the flag off server-side removes the gate entirely."
  blind_spots: "Did not run the real sign-in (no credentials allowed). Did not confirm the Vercel deployment equals main 2dacbde (behaviour matches it). Did not test that revokeDevice accepts the app's device-mode JWT identity (code says it does: lockBrowser by identity requires device_token_hash IS NOT NULL, which device-mode sessions have)."
  candidate_causes:
    - "config/environment: LOGIN_DEVICES_ENABLED turned on in production after the 2026-11-12 'stays off' decision"
    - "code: LibraryRepository.logout() never revokes the server session"
    - "code: app has no device cookie / device_session_id and drops switchToken, so it cannot prove same device or complete a switch"
    - "data/timing: the previous session's last_activity_at is within 10 minutes (activity pings keep it fresh until sign-out)"
  and_gate: "yes - all are required together: flag on AND previous session not revoked AND no device cookie AND re-sign-in within 10 min of last activity. Removing any one clears the symptom (flag off; revoke at sign-out; send cookie; or wait 10 min)."

## Symptoms

expected: Password plus emailed code signs in and the dashboard loads. Signing out and then signing in again on the same device should work.
actual: User reported that after signing in then signing out, the code-entry page said the account is signed in on another device ("sign out there, or switch devices from the library website"); the user was not signed in on any other device.
errors: On the code-entry step of sign-in, a message that the account is signed in on another device, telling the user to sign out there or switch devices from the library website.
reproduction: UAT Test 1. Debug build against the live production API: sign in (password + emailed code) -> dashboard -> sign out in the app -> sign in again -> code-entry page shows the "signed in on another device" message.
started: Discovered during UAT 2026-11-14. Test 2 (server-ended session redirect) and Test 3 (account switch data isolation) passed.

## Eliminated

- hypothesis: The app maps a different server error code (e.g. ACCOUNT_ACCESS_REVOKED / single-session M3) onto the "another device" copy
  evidence: The copy exists only in LoginFlow.kt L51-56 behind data.deviceSwitchRequired == true; UserFacingErrors' "signed in on another device" text (L81) is the session-ended banner, not the code-step message. The server's M3 revoke happens on success and never blocks a sign-in.
  timestamp: 2026-11-14

- hypothesis: A device id is regenerated or wiped by SessionStore.clear() at sign-out, so the server sees a new device
  evidence: The app never sends any device id (no device_session_id in LoginRequest/LoginVerifyRequest, no CookieJar). There is nothing to regenerate; the first sign-in also lacked it but passed only because no live session existed yet.
  timestamp: 2026-11-14

## Evidence

- timestamp: 2026-11-14
  checked: knowledge base (.planning/debug/knowledge-base.md)
  found: does not exist; no prior resolved sessions
  implication: no known-pattern candidate

- timestamp: 2026-11-14
  checked: source of the message (grep app/src/main/java)
  found: Only data/LoginFlow.kt L51-56 interpretLoginData throws ApiException("This account is signed in on another device...", "DEVICE_SWITCH_REQUIRED") when LoginData.deviceSwitchRequired == true. It is client copy for a server flag; the server sent deviceSwitchRequired=true in the /auth/login/verify reply (the code step calls interpretLoginData on the verify payload, LibraryRepository L290-298). otpRequired is checked first, so /auth/login returned the challenge normally and the flag came on verify.
  implication: The server decided a device switch was required. The app text is a canned interpretation, not a server message.

- timestamp: 2026-11-14
  checked: LibraryRepository.logout() L530-535, endLocalSession() L438-448, LibraryApi.kt
  found: logout() only calls endLocalSession() (cancel activity job, sessionStore.clear(), clear in-memory data). LibraryApi declares no /auth/logout route. The server session row is never revoked/released on app sign-out.
  implication: After app sign-out the server still holds the previous session (and any device binding) as active/unexpired.

- timestamp: 2026-11-14
  checked: docs/wiki/web-vs-mobile-comparison.md L38, L42, L100; docs/wiki/authentication-and-session.md L32
  found: Server has LOGIN_DEVICES_ENABLED device sign-in feature; web team decision 2026-11-12 said it "stays off" because the app cannot complete the device-switch step or send the browser device cookie. Server single-session (M3): every successful login revokes other sessions.
  implication: deviceSwitchRequired appearing on 2026-11-14 means either the production flag was turned on, or the server sends it under another condition. Need server code.

- timestamp: 2026-11-14
  checked: server code JohnBazty/StiOrmocLibrary main (HEAD 2dacbde, 2026-11-12), apps/api/src/modules/auth/login-security.service.ts complete() L49-97, verify() L180-201, revokeDevice() L234-249; jwt-auth.routes.ts L24-88, L124-138; login-device-policy.ts
  found: deviceSwitchRequired is returned ONLY inside `if (devicesEnabled())` (LOGIN_DEVICES_ENABLED=true). complete() (run by /auth/login/verify for Student/Faculty) selects the newest library_login_sessions row with revoked_at IS NULL AND LIVE_DEVICE_SQL (last_activity_at within 10 min, or remembered_until in future). If such a row exists and the request has no browser token whose HMAC matches that row's device_token_hash, it inserts a login_device_switches row and returns {deviceSwitchRequired:true, switchToken}. The browser token is read ONLY from a cookie named `__Host-library-device-<sessionId>` matched against body.device_session_id (browserToken(), routes L27-32). The previous session is released only by revocation: POST /api/v1/auth/device/logout (requires header x-library-device: 1, same-origin check passes when Origin/Sec-Fetch-Site are absent; accepts Bearer token identity) -> revokeDevice sets revoked_at, or by a later successful login, or by 10 min idle. There is no other JWT logout route. /auth/activity bumps last_activity_at, keeping the app's own session "live".
  implication: With the flag on, the app's own previous (un-revoked, recently active) session is treated as "another device" on re-sign-in, because the app (a) never revokes it at sign-out and (b) never presents the device cookie / device_session_id. Server single-session policy is not the cause; the device-switch gate is.

- timestamp: 2026-11-14
  checked: public GET https://sti-ormoc-smart-library.vercel.app/api/v1/auth/device (no credentials)
  found: {"success":true,"data":{"enabled":true}}
  implication: LOGIN_DEVICES_ENABLED is ON in production, contradicting the 2026-11-12 web-team decision recorded in docs/wiki/web-vs-mobile-comparison.md L100 ("stays off"). The app was built for flag-off.

- timestamp: 2026-11-14
  checked: POST /api/v1/auth/device/logout with header x-library-device: 1, empty body, no Authorization (no-op probe)
  found: {"success":true,"data":{"signedOut":true}} (no 403 DEVICE_ORIGIN, no 404 DEVICE_DISABLED)
  implication: The revoke route is deployed and a native request without Origin/Sec-Fetch-Site passes the same-origin check, so the app can call it with its Bearer token.

- timestamp: 2026-11-14
  checked: network/ApiClient.kt L40-70, network/SessionErrors.kt isAuthHandshakePath L14-20
  found: OkHttpClient has no CookieJar (default NO_COOKIES), so the Set-Cookie `__Host-library-device-<sessionId>` from the first verify is dropped; LoginRequest/LoginVerifyRequest send no device_session_id; LoginData has no switchToken field, so the switch token is discarded. /auth/device/* is not an auth-handshake path, so the interceptor would attach the Bearer token to it.
  implication: The app can never prove "same device" to the server; the only app-side ways out are revoking at sign-out or completing the switch.

## Resolution

root_cause: "AND-gate of: (1) production now runs LOGIN_DEVICES_ENABLED=true (GET /api/v1/auth/device -> enabled:true), against the 2026-11-12 'stays off' decision the app was built for; (2) LibraryRepository.logout() only clears local state and never revokes the server session (no /auth/device/logout call), so the app's own session stays revoked_at NULL with last_activity_at < 10 min; (3) the app never presents the __Host-library-device-<sessionId> cookie or device_session_id (no OkHttp CookieJar) and discards switchToken, so on /auth/login/verify the server's complete() treats the app's own previous session as another device and returns deviceSwitchRequired, which LoginFlow.kt L51-56 shows as the 'signed in on another device' message."
fix: (diagnose only - not applied)
verification:
files_changed: []
