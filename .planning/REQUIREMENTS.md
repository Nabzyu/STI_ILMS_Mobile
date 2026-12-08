# Requirements: STI ILMS Mobile

**Defined:** 2026-11-12
**Core Value:** A student can sign in, see their own library data and borrow books reliably, with one account's data never leaking to another and the session token never left unprotected.

Source: `.planning/codebase/CONCERNS.md` (mapped 2026-11-12), scoped with Ethan.

## v1 Requirements

### Reliability

- [x] **REL-01**: After sign-in, a student still sees every other list (books, history, reservations, fines, notifications, print history, pass) when one endpoint fails, and the failed list shows its own error
- [x] **REL-02**: Independent startup loads run in parallel, so the dashboard fills faster than the current sequential refresh
- [x] **REL-03**: When the server ends the session (`JWT_INVALID`, `JWT_REQUIRED`, `ACCOUNT_DEACTIVATED`, `ACCOUNT_ACCESS_REVOKED`), the student is returned to the sign-in screen at once, without needing another tap
- [x] **REL-04**: A 401 without an error code on a protected route ends the session instead of showing "Invalid student ID or password"
- [x] **REL-05**: The sign-in request body matches the live server contract (`portal` vs `login_as` settled by a live probe), and the bug report and wiki say the same thing

### Security

- [x] **SEC-01**: The session token is never written to unencrypted storage; if encrypted storage is unavailable the student must sign in again, and any old plain fallback file is deleted
- [x] **SEC-02**: Session and login-hint preferences are excluded from cloud backup and device-to-device transfer (or backup is disabled)
- [x] **SEC-03**: Release builds write no HTTP logging to logcat
- [x] **SEC-04**: `androidx.security:security-crypto` is on a stable release, and session restore still works on API 26+
- [x] **SEC-05**: Release builds reject all cleartext traffic; the localhost cleartext rules exist only in debug builds
- [x] **SEC-06**: A developer can point a debug build at another API base URL through `local.properties`; release builds always use production

### Testing

- [x] **TEST-01**: A unit test proves logout and server session end clear every in-memory list, the cart and the cached viewer data
- [x] **TEST-02**: Unit tests cover the repository refresh behaviour (partial failure, all lists loaded) using a fake API
- [x] **TEST-03**: Unit tests cover the network error and session mapping in `ApiClient` (coded and bare 401, deactivation, revoke)
- [x] **TEST-04**: A unit test pins the sign-in request body to the agreed server contract
- [ ] **TEST-05**: Instrumented Compose tests cover sign-in to the dashboard, and session end routing back to sign-in, against a fake API

### Cleanup

- [x] **CLN-01**: `LibraryRepository` is split into feature repositories (auth/session, catalog, dashboard lists, printing, profile) behind the existing facade, with no screen behaviour change
- [x] **CLN-02**: CameraX, ML Kit, `QrLoginScreen`, the `CAMERA` permission and the required-camera feature are removed, so the app installs on devices without a camera
- [x] **CLN-03**: The stub staff home and the staff-only code paths are removed; staff accounts still get the "use the website" message at sign-in
- [x] **CLN-04**: Empty packages are deleted and each layer has one model home
- [ ] **CLN-05**: The student's light/dark theme choice persists across app restarts
- [ ] **CLN-06**: Messages and Notifications no longer show as two top-bar icons opening the same screen with the same count

### Release

- [ ] **REL-06**: A minified (R8) signed release APK builds from documented steps; the keystore and passwords stay out of git
- [ ] **REL-07**: The release APK passes a smoke test on the emulator against production: sign-in, catalog, cart, history, print request and sign-out all work with R8 on

### Session (added 2026-11-16, Phase 7)

- [ ] **SES-01**: Sign-in stores a refresh token (encrypted only) and a persisted access-token expiry; the refresh token is cleared on sign-out and session end, the device cookie is not
- [ ] **SES-02**: The app refreshes before expiry and once on a 401 (`JWT_INVALID`), one refresh at a time; late replies never write for another account
- [ ] **SES-03**: A rejected refresh ends the session through the Phase 1 path; offline or a transient failure keeps the student signed in
- [ ] **SES-04**: Sign-out revokes the refresh token in the background, even when the access token already expired
- [ ] **SES-05**: No idle sign-out and no `/auth/activity` pings once a session has a refresh token
- [ ] **SES-06**: A known device signs in with the password only; a new device, a reinstall or a password reset needs the emailed code
- [ ] **SES-07**: Phone and web sessions coexist; a second phone replaces the first

### Server (StiOrmocLibrary, draft PR for JohnBazty, added 2026-11-16, Phase 7)

- [ ] **SRV-01**: Migration, `POST /api/v1/auth/refresh`, rotation, family revoke on reuse, `auth_version` kill and a fixed 30-day expiry
- [ ] **SRV-02**: Every Student/Faculty `/api/v1` route works with only a Bearer token (S3)
- [ ] **SRV-03**: A refresh-endpoint limit, and sign-in limits per account and per IP (S4)

### Push notifications (added 2026-11-24, Phase 10)

Server (StiOrmocLibrary, draft PR for JohnBazty):

- [x] **SRV-04**: Additive migration for phone push devices and deliveries (RLS on, no grants), idempotent, not required by health checks while the flag is off
- [x] **SRV-05**: `MOBILE_PUSH_ENABLED` flag (off by default) and FCM config; phone push availability, register and unregister endpoints; registration needs a session
- [x] **SRV-06**: One active phone per account; a registration that moves accounts is rebound and its pending deliveries dropped; sends stop when the phone's session ends
- [x] **SRV-07**: Only the time-sensitive set pushes (D-01; fines only when the violation carries a fine, D-27), Student and Faculty, only notifications created after registration
- [x] **SRV-08**: Quiet hours 21:00-07:00 Asia/Manila; held pushes re-checked at send time
- [x] **SRV-09**: At most two pushes per phone per run, each with a count: reminders combined, announcements on their own (D-29)
- [x] **SRV-10**: FCM HTTP v1 sender with no new dependency; data-only `{type, count}` payload; dead registrations retired; no ids or personal data in logs
- [x] **SRV-11**: `phone-push` job in the job runner; email jobs and browser push unchanged
- [x] **SRV-12**: Draft PR off `main` for JohnBazty, independent of #39, with tests and a note; no migration applied, nothing deployed

App:

- [x] **PSH-01**: Firebase messaging through the version catalog, Firebase Installation ID (FID) registration mode, auto-init off; `google-services.json` kept out of git; the app builds without it
- [x] **PSH-02**: Card and switch hidden on phones without Google Play services
- [x] **PSH-03**: Card and switch hidden unless the server reports phone push available; that check never ends the session
- [x] **PSH-04**: One-time opt-in card after sign-in, the same on Android 8-12 and 13+; Turn on asks permission on 13+ then registers
- [x] **PSH-05**: Never re-ask; the switch re-enables, and opens notification settings if Android blocks them
- [x] **PSH-06**: "Phone notifications" switch in Profile; off removes the server and FCM registration
- [x] **PSH-07**: Per-account yes/no choice kept across sign-out; everything else is still cleared
- [x] **PSH-08**: Sign-out clears local state first, then removes the registration as a best-effort call that never blocks
- [x] **PSH-09**: Sign-in or restore with a remembered yes re-registers; a late reply never writes for the wrong account
- [x] **PSH-10**: Data-only message shows a safe title, private on the lock screen; combined text for several updates
- [x] **PSH-11**: Two channels: Reminders and Announcements
- [x] **PSH-12**: No banner while the app is open and signed in; the list refreshes in place
- [x] **PSH-13**: Tap opens the Notifications list, after sign-in if signed out

### Loan Renewals (Phase 11)

- [ ] **RNW-01**: History rows decode `renewalCount`, `maxRenewals`, `canRequestRenewal`; a row missing them offers no Renew
- [ ] **RNW-02**: A loan row shows "Renewed X of Y" when both counts are present, and a Renew button only when status is Borrowed and the server's `canRequestRenewal` is true
- [ ] **RNW-03**: Renew opens a dialog that runs preflight and shows current due, proposed due, renewals used and the blocker messages; Confirm is enabled only when `canRequestRenewal` is true
- [ ] **RNW-04**: Confirm sends `POST borrowing/{id}/renewals` with a `requestKey` made once per dialog and reused on every retry, so a retry never renews twice
- [ ] **RNW-05**: An `Approved` decision closes the dialog, shows "renewed until {newDueAt}", and reloads history and My Books through `reloadAfterWrite`; a failed reload never reports the renewal as failed
- [ ] **RNW-06**: A `Rejected` decision (HTTP 200) shows the server's `decisionSummary` and blockers, disables Confirm, and shows no success and no reload
- [ ] **RNW-07**: `RENEWAL_RATE_LIMITED`, `LIBRARY_CLOSED_VIEW_ONLY`, `RENEWAL_REQUEST_KEY_CONFLICT`, offline and other failures show user-facing copy and leave the dialog usable
- [ ] **RNW-08**: Unit tests pin request paths and bodies, DTO parsing, key reuse, reload behaviour and error copy; existing tests, including `LogoutClearsStateTest`, stay green

## v2 Requirements

Deferred to a later milestone. Tracked, not in this roadmap.

### Distribution

- **DIST-01**: Play Store listing with the data-safety form, store assets and an internal testing track
- **DIST-02**: A versioning and release-notes routine for each APK

### Staff

- **STAFF-01**: Librarian, admin and desk-staff use of the app (revive the `archive/librarian-sign-in` and `archive/desk-staff-support` branches)

### Performance

- **PERF-01**: Notifications and other unpaged lists use the existing load-more paging
- **PERF-02**: The idle sign-out runs on a timer while the app is backgrounded, not only on the next interaction

## Out of Scope

| Feature | Reason |
|---------|--------|
| Profile and fines-policy backend routes | Server deploy in StiOrmocLibrary; the app already soft-fails |
| QR / camera features | Removed this milestone; revisit only with a real flow |
| A staging server | None exists; SEC-06 gives a debug URL override instead |
| Offline cache or local database | The app is online-only by design |
| Rewriting screens onto ViewModels | CLN-01 keeps the facade; a full architecture change is not needed for release |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| REL-01 | Phase 2 | Complete |
| REL-02 | Phase 2 | Complete |
| REL-03 | Phase 1 | Complete |
| REL-04 | Phase 1 | Complete |
| REL-05 | Phase 1 | Complete |
| SEC-01 | Phase 3 | Complete |
| SEC-02 | Phase 3 | Complete |
| SEC-03 | Phase 3 | Complete |
| SEC-04 | Phase 3 | Complete |
| SEC-05 | Phase 3 | Complete |
| SEC-06 | Phase 3 | Complete |
| TEST-01 | Phase 1 | Complete |
| TEST-02 | Phase 2 | Complete |
| TEST-03 | Phase 1 | Complete |
| TEST-04 | Phase 1 | Complete |
| TEST-05 | Phase 5 | Pending |
| CLN-01 | Phase 4 | Complete |
| CLN-02 | Phase 4 | Complete |
| CLN-03 | Phase 4 | Complete |
| CLN-04 | Phase 4 | Complete |
| CLN-05 | Phase 5 | Pending |
| CLN-06 | Phase 5 | Pending |
| REL-06 | Phase 6 | Pending |
| REL-07 | Phase 6 | Pending |
| SES-01 | Phase 7 | Built, awaiting server deploy |
| SES-02 | Phase 7 | Built, awaiting server deploy |
| SES-03 | Phase 7 | Built, awaiting server deploy |
| SES-04 | Phase 7 | Built, awaiting server deploy |
| SES-05 | Phase 7 | Built; legacy path removed in 07-11 after deploy |
| SES-06 | Phase 7 | Built, awaiting server deploy |
| SES-07 | Phase 7 | Built, awaiting server deploy |
| SRV-01 | Phase 7 | In draft PR JohnBazty/StiOrmocLibrary#39 |
| SRV-02 | Phase 7 | In draft PR JohnBazty/StiOrmocLibrary#39 |
| SRV-03 | Phase 7 | In draft PR JohnBazty/StiOrmocLibrary#39 |
| SRV-04 | Phase 10 | Complete |
| SRV-05 | Phase 10 | Complete |
| SRV-06 | Phase 10 | Complete |
| SRV-07 | Phase 10 | Complete |
| SRV-08 | Phase 10 | Complete |
| SRV-09 | Phase 10 | Complete |
| SRV-10 | Phase 10 | Complete |
| SRV-11 | Phase 10 | Complete |
| SRV-12 | Phase 10 | In PR JohnBazty/StiOrmocLibrary#48 |
| PSH-01 | Phase 10 | Complete |
| PSH-02 | Phase 10 | Complete |
| PSH-03 | Phase 10 | Complete |
| PSH-04 | Phase 10 | Complete |
| PSH-05 | Phase 10 | Complete |
| PSH-06 | Phase 10 | Complete |
| PSH-07 | Phase 10 | Complete |
| PSH-08 | Phase 10 | Complete |
| PSH-09 | Phase 10 | Complete |
| PSH-10 | Phase 10 | Complete |
| PSH-11 | Phase 10 | Complete |
| PSH-12 | Phase 10 | Complete |
| PSH-13 | Phase 10 | Complete |
| RNW-01 | Phase 11 | Gaps Found |
| RNW-02 | Phase 11 | Gaps Found |
| RNW-03 | Phase 11 | Gaps Found |
| RNW-04 | Phase 11 | Gaps Found |
| RNW-05 | Phase 11 | Pending |
| RNW-06 | Phase 11 | Gaps Found |
| RNW-07 | Phase 11 | Gaps Found |
| RNW-08 | Phase 11 | Gaps Found |

**Coverage:**
- v1 requirements: 64 total (10 added 2026-11-16 for Phase 7, 22 added 2026-11-24 for Phase 10, 8 added 2026-11-29 for Phase 11)
- Mapped to phases: 64
- Unmapped: 0 ✓

---
*Requirements defined: 2026-11-12*
*Last updated: 2026-11-12 after roadmap creation*
