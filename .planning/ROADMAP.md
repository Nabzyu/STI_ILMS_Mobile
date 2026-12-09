# Roadmap: STI ILMS Mobile

## Overview

Feature parity with the web portal is done. This milestone turns the app into a signed, minified release APK on a codebase that is safe to keep building on. It starts with the core value: sign-in matches the live server, and a session that the server ends signs the student out with no data left behind. Unit tests pin that behaviour. Next, startup refresh stops failing as a whole when one endpoint fails, and the session token is hardened. With that safety net green, dead camera and staff code goes and `LibraryRepository` is split behind its facade. The theme and top bar fixes come next, with instrumented UI tests over the final screens. R8 and the production smoke test come last, because R8 must run over the final code.

## Phases

**Phase Numbering:**
- Integer phases (1, 2, 3): Planned milestone work
- Decimal phases (2.1, 2.2): Urgent insertions (marked with INSERTED)

Decimal phases appear between their surrounding integers in numeric order.

- [x] **Phase 1: Sign-in Contract and Session End** - Sign-in matches the live server, and a server-ended session returns the student to sign-in with all data cleared (completed 2026-11-14)
- [x] **Phase 2: Resilient Dashboard Refresh** - Every list that can load does load, in parallel, when one endpoint fails (completed 2026-11-14)
- [x] **Phase 3: Security Hardening** - The token is never stored in plain text and never backed up, and release builds log no traffic and allow no cleartext (completed 2026-11-15)
- [x] **Phase 4: Dead Code Removal and Repository Split** - Camera and staff code removed, and `LibraryRepository` split by feature behind its facade with no visible change (completed 2026-12-08)
- [x] **Phase 5: Theme, Top Bar and UI Tests** - The theme choice persists, the duplicate top-bar icon is gone, and Compose tests guard sign-in and session-end routing (completed 2026-12-09)
- [ ] **Phase 6: Signed Release APK** - A minified, signed release APK builds from documented steps and passes a production smoke test
- [ ] **Phase 7: Mobile Session Refresh Token**
- [ ] **Phase 8: App Update Check**
- [ ] **Phase 9: Offline Attendance QR**
- [x] **Phase 10: Push Notifications (FCM)** (completed 2026-11-29)
- [ ] **Phase 11: Loan Renewals**

## Phase Details

### Phase 1: Sign-in Contract and Session End
**Goal**: A student's sign-in request is accepted by the live server. When the server ends a session, the app returns to sign-in at once, and no account data is left in memory for the next student
**Depends on**: Nothing (first phase)
**Requirements**: REL-03, REL-04, REL-05, TEST-01, TEST-03, TEST-04
**Success Criteria** (what must be TRUE):
  1. A live probe against production settles whether sign-in needs `portal`, `login_as` or both. A student signs in on the emulator with that body, and `docs/bugs/2026-10-12-sign-in-login-as.md` and `docs/wiki/authentication-and-session.md` describe the body the code sends
  2. When the server answers `JWT_INVALID`, `JWT_REQUIRED`, `ACCOUNT_DEACTIVATED` or `ACCOUNT_ACCESS_REVOKED` while a screen is open, the student lands on the sign-in screen without another tap
  3. A 401 without an error code on a protected route signs the student out instead of showing "Invalid student ID or password". A wrong password on the sign-in screen still shows that message
  4. After logout or a server session end, the next account to sign in sees none of the previous account's lists, cart or viewer data. A unit test fails if any list is left uncleared
  5. Unit tests pin the sign-in request body and the `ApiClient` mapping of a coded 401, a bare 401, deactivation and revoke. They pass with the existing 104 tests
**Plans**: 4/4 plans complete

Plans:
**Wave 1**
- [x] 01-01-PLAN.md — Tracer plus ApiClient session-end mapping: SessionStorage seam, endSessionIfNeeded with stale-token guard, raw download paths, SessionEndMappingTest (REL-03, REL-04, TEST-03)

**Wave 2** *(blocked on Wave 1 completion)*
- [x] 01-02-PLAN.md — Nothing left behind: reflection guard LogoutClearsStateTest, the missing resets, shouldReturnToSignIn (TEST-01, REL-03)

**Wave 3** *(blocked on Wave 2 completion)*
- [x] 01-03-PLAN.md — Sign-in body pinned by loginRequestFor and LoginRequestBodyTest; bug report, wiki and CONCERNS.md corrected (REL-05, TEST-04)

**Wave 4** *(gap closure G-01-1; blocked on Wave 3)*
- [x] 01-04-PLAN.md — Sign-out revokes its own server session (best-effort POST /auth/device/logout with the signed-out token) so re-sign-in on the same phone is not refused as "another device"; SignOutRevokeTest, wiki corrected (REL-05, TEST-01)

### Phase 2: Resilient Dashboard Refresh
**Goal**: After sign-in, every list that can load does load, and quickly, even when one endpoint fails
**Depends on**: Phase 1 (reuses its fake-API test seam for repository tests)
**Requirements**: REL-01, REL-02, TEST-02
**Success Criteria** (what must be TRUE):
  1. When one endpoint fails during the startup refresh (for example a route not yet deployed), the student still sees books, history, reservations, fines, notifications, print history and the pass. Only the failed list shows its own error
  2. Independent startup loads run in parallel, and the dashboard fills faster on the emulator than with the sequential refresh (timed before and after)
  3. Unit tests with a fake API prove two cases: a partial failure keeps every other list loaded, and a clean refresh loads every list
**Plans**: 4/4 plans complete

Plans:
**Wave 1**
- [x] 02-01-PLAN.md — Tracer plus guarded parallel refresh: ApiClient.apiOverride seam, routedLibraryApi, coroutineScope fan-out, tracked() account guard under sessionWriteLock, reservationsError on the Reserve screen, token-less replies never end a session, late-reply, session-end and logout-mid-refresh tests (REL-01, REL-02, TEST-02)

**Wave 2** *(blocked on Wave 1 completion)*
- [x] 02-02-PLAN.md — Own error per list: fines, history, notifications and print history fields and screens, clean-refresh test, all-failed throw, Overview pull through refreshStudentData, cancellation test (REL-01, REL-02, TEST-02)

**Wave 3** *(blocked on Wave 2 completion; needs a human to sign in)*
- [x] 02-03-PLAN.md — Emulator timing against a cbd643a baseline, measured maxRequestsPerHost rule, on-device failure drill (REL-02, REL-01)

**Wave 4** *(gap closure G-02-2; blocked on Wave 2)*
- [x] 02-04-PLAN.md — Hide each list's empty-state copy while its load error shows, on all five per-list screens (REL-01)
**UI hint**: yes

### Phase 3: Security Hardening
**Goal**: The session token is protected at rest and never leaves the device in a backup. Release builds expose no HTTP logs and no cleartext path, and debug builds can target another API without touching release
**Depends on**: Nothing (independent of Phases 1-2; ordered here so the Phase 4 split moves already-hardened code)
**Requirements**: SEC-01, SEC-02, SEC-03, SEC-04, SEC-05, SEC-06
**Success Criteria** (what must be TRUE):
  1. If encrypted storage cannot be created, the student is asked to sign in again instead of the token being saved in plain preferences. An old `smartlib_session_fallback` file is deleted
  2. Session and login-hint preferences are excluded from cloud backup and device-to-device transfer, or backup is off. The merged manifest and the backup rules show this
  3. A release build makes API calls with no OkHttp lines in logcat and rejects cleartext to `localhost` or `10.0.2.2`. A debug build still allows local cleartext
  4. `androidx.security:security-crypto` is on a stable release, and a saved session restores after an app restart on an API 26 emulator and on a current-API emulator
  5. A base URL set in `local.properties` points a debug build at that server. A release build ignores it and always uses production
**Plans**: 7/7 plans complete

Plans:
**Wave 1**
- [x] 03-01-PLAN.md — Fail-closed session storage: security-crypto 1.1.0, openWithRetry (legacy delete, wipe file and master key, retry once), InMemorySessionStorage fallback, SessionStore delegation, emulator cold start (SEC-01, SEC-04)

**Wave 2** *(blocked on Wave 1: one Gradle module and build dir)*
- [x] 03-02-PLAN.md — Debug-only api.baseUrl from local.properties, normalizeBaseUrl, release pinned to production, networkInterceptors gate (BASIC in debug, none in release) (SEC-03, SEC-06)

**Wave 3** *(blocked on Wave 2)*
- [x] 03-03-PLAN.md — Release cleartext off with explicit localhost rule, debug-only cleartext override, allowBackup off with exclude-all backup and device-transfer rules, aapt2 APK checks (SEC-02, SEC-05)

**Wave 4** *(blocked on Waves 1-3; needs a human to sign in and to approve the D-14 download)*
- [x] 03-04-PLAN.md — API 36 device checks: legacy file deleted, corrupt store recovers, restore after restart, debug logging control, D-14 approval of the API 26 image download and its license (SEC-01, SEC-03, SEC-04)

**Wave 5** *(blocked on Wave 4)*
- [x] 03-05-PLAN.md — Release over the signed-in session: restore, no HTTP log, override ignored; debug override reaches a local server over cleartext (SEC-03, SEC-04, SEC-05, SEC-06)

**Wave 6** *(blocked on Wave 5; needs a human to sign in)*
- [x] 03-06-PLAN.md — API 26 emulator (image installed after the D-14 approval): cold start, then restore after restart (SEC-04)

### Phase 4: Dead Code Removal and Repository Split
**Goal**: The codebase is smaller and split by feature, so a change to one feature touches only that feature's repository. Students see no change in behaviour
**Depends on**: Phases 1-3 (the Phase 1-2 safety-net tests must be green before the split)
**Requirements**: CLN-01, CLN-02, CLN-03, CLN-04
**Success Criteria** (what must be TRUE):
  1. The app installs and runs on an emulator with no camera. The merged manifest declares no `CAMERA` permission and no required camera, and CameraX, ML Kit and `QrLoginScreen` are gone
  2. A staff account still gets the "use the website" message at sign-in, and no staff home or staff-only code path remains
  3. `LibraryRepository` is a facade over feature repositories (auth/session, catalog, dashboard lists, printing, profile). Screens compile against it unchanged, and every unit test passes, including the Phase 1-2 safety net
  4. On the emulator a student can sign in, browse the catalog, use the cart, view history, request a print and sign out, exactly as before the split
  5. No empty package directories remain, and each layer has one model home
**Plans**: 10/10 plans complete

Plans:
**Wave 1**
- [x] 04-01-PLAN.md — Safety net on the monolith: CartFlowTest, ProfileSaveTest, PrintingGuardsTest, LibraryRepositoryFacadeTest; LogoutClearsStateTest scans an owner list (CLN-01)

**Wave 2** *(blocked on Wave 1: one Gradle module and build dir)*
- [x] 04-02-PLAN.md — Staff removal: direct role-name check, D-06 reason and message at restore, one copy constant, staff notice rendered at 200%, staff home and librarian type deleted (CLN-03)

**Wave 3** *(blocked on Wave 2: shares ScreenPreviews.kt and wiki pages)*
- [x] 04-03-PLAN.md — Camera and QR removal: manifest, Gradle and catalog lines, release APK and classpath proven camera-free, camera-less emulator run, QR login screen deleted, route renamed to attendance (CLN-02)

**Wave 4** *(blocked on Wave 3)*
- [x] 04-04-PLAN.md — One model home, part 1: AddToCartResult and the six helper-file domain types moved to data/models, import and qualifier-only screen edits (CLN-04)

**Wave 5** *(blocked on Wave 4; shares LibraryModels.kt, LibraryRepository.kt and the preview files)*
- [x] 04-05-PLAN.md — One model home, part 2: UserType moved to data/models by git mv (package line only), its 17 importers swapped in one change (CLN-04)

**Wave 6** *(blocked on Wave 5; shares LibraryModels.kt, LibraryRepository.kt and ScreenPreviews.kt)*
- [x] 04-06-PLAN.md — One model home, part 3: the five sign-in types moved to data/models, wiki lines, empty package directories deleted, thirteen-declaration gate (CLN-04)

**Wave 7** *(blocked on Wave 6; every split plan rewrites LibraryRepository.kt)*
- [x] 04-07-PLAN.md — AuthSessionRepository (session, one lock, tracked, load epoch, sign-out reset through one facade call) and ProfileRepository (CLN-01)

**Wave 8** *(blocked on Wave 7)*
- [x] 04-08-PLAN.md — PrintingRepository with shared RepositoryHelpers.kt, then DashboardListsRepository (CLN-01)

**Wave 9** *(blocked on Wave 8)*
- [x] 04-09-PLAN.md — CatalogRepository; facade left with forwarders, refreshStudentData and clearFeatureData; facade invariant tests; wiki (CLN-01)

**Wave 10** *(blocked on Wave 9; needs a human to sign in)*
- [x] 04-10-PLAN.md — Phase gate: every build and static gate, camera-less emulator, student smoke (catalog, cart, history, print quote, sign out) (CLN-01, CLN-02, CLN-03, CLN-04)

### Phase 5: Theme, Top Bar and UI Tests
**Goal**: The theme and top bar behave the way students expect, and automated UI tests guard sign-in and session-end routing on the final screens
**Depends on**: Phase 4
**Requirements**: CLN-05, CLN-06, TEST-05
**Success Criteria** (what must be TRUE):
  1. A student who picks light or dark theme sees the same theme after closing and reopening the app
  2. The top bar no longer shows Messages and Notifications as two icons that open the same screen with the same count
  3. Instrumented Compose tests run on the emulator against a fake API. They sign in and reach the dashboard, route a server session end back to sign-in, and pass
**Plans**: 2/2 plans complete
**UI hint**: yes

Plans:
**Wave 1**
- [x] 05-01-PLAN.md — Theme choice persists: ThemePrefs and save-on-change ThemeController, ThemeModeTest, on-device launch check, wiki (CLN-05)

**Wave 2** *(blocked on Wave 1 completion)*
- [x] 05-02-PLAN.md — Instrumented Compose tests against MockWebServer: sign-in to dashboard, session end to sign-in, top-bar guard; LoginScreen main-thread scope; docs (TEST-05, CLN-06)

### Phase 6: Signed Release APK
**Goal**: A minified, signed release APK, built from documented steps, works against production
**Depends on**: Phase 5 (R8 must run over the final code)
**Requirements**: REL-06, REL-07
**Success Criteria** (what must be TRUE):
  1. Following the documented steps produces a minified (R8) signed release APK. No keystore, password or signing secret appears in git status or git history
  2. The release APK, installed on the emulator with R8 on, lets a student sign in, browse the catalog, add to the cart, view history, submit a print request and sign out against production
  3. A fresh clone plus a local signing setup rebuilds the same working APK, because every keep rule the release needs is committed
**Plans**: TBD

## Progress

**Execution Order:**
Phases execute in numeric order: 1 → 2 → 3 → 4 → 5 → 6

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 1. Sign-in Contract and Session End | 4/4 | Complete    | 2026-11-14 |
| 2. Resilient Dashboard Refresh | 4/4 | Complete    | 2026-11-14 |
| 3. Security Hardening | 7/7 | Complete    | 2026-11-15 |
| 4. Dead Code Removal and Repository Split | 10/10 | Complete    | 2026-12-08 |
| 5. Theme, Top Bar and UI Tests | 2/2 | Complete    | 2026-12-09 |
| 6. Signed Release APK | 0/TBD | Not started | - |
| 7. Mobile Session Refresh Token | 10/11 | In Progress | - |
| 8. App Update Check | 0/TBD | Not started | - |
| 9. Offline Attendance QR | 0/TBD | Not started | - |
| 10. Push Notifications (FCM) | 11/11 | Complete    | 2026-11-29 |

### Phase 7: Mobile Session Refresh Token

**Goal:** A student stays signed in on the phone for up to 30 days: 15-min access token plus a 30-day refresh token kept in encrypted storage, refreshed before expiry, revoked on sign-out; emailed code (Gmail SMTP) only on a new device. Server side (StiOrmocLibrary, draft PR for JohnBazty, migration only after his approval): refresh endpoint + migration, S3 tests that every Student/Faculty endpoint works with only a Bearer token, S4 per-account sign-in limits plus a refresh-endpoint limit. S2 (OpenAPI spec) optional. Lifts the "app can't change server contracts" constraint for this phase only. Decisions: PROJECT.md Key Decisions, 2026-11-16.
**Requirements**: SES-01, SES-02, SES-03, SES-04, SES-05, SES-06, SES-07, SRV-01, SRV-02, SRV-03
**Depends on:** Phase 6
**Plans:** 10/11 plans executed

Plans:
**Wave 1** *(server; needs Ethan at the design checkpoint and to create the worktree)*
- [x] 07-01-PLAN.md — Server: approve contract, table and D-14 mechanism; worktree; tracer POST /auth/refresh rotates one token on PGlite (SRV-01)

**Wave 2** *(blocked on Wave 1; app and server run in parallel)*
- [x] 07-02-PLAN.md — App tracer: sign-in stores the refresh token, a 401 refreshes once and retries; encrypted storage rotate/clear (SES-01, SES-02)
- [x] 07-03-PLAN.md — Server: grace and trust-cap checkpoint; reuse revokes the family; fixed 30-day deadline; account checks (SRV-01)

**Wave 3** *(blocked on Wave 2)*
- [x] 07-04-PLAN.md — App: proactive refresh, single flight, stale-reply guard, failure matrix (SES-02, SES-03)
- [x] 07-05-PLAN.md — Server: /auth/refresh/revoke, migration safety test, flag-gated readiness, S4 failure-only limits (SRV-01, SRV-03, SES-04)

**Wave 4** *(blocked on Wave 3)*
- [x] 07-06-PLAN.md — App: sign-in sends client and device cookie (known phone, no code); sign-out revokes the refresh token (SES-04, SES-06)
- [x] 07-07-PLAN.md — Server: phone sign-in issues refresh tokens, phone and web coexist, second phone replaces first, no idle end for phones, dark deploy (SES-07, SES-05, SRV-01)

**Wave 5** *(blocked on Wave 4)*
- [x] 07-08-PLAN.md — App: no idle sign-out or pings for refresh sessions, offline launch stays signed in, wiki (SES-05, SES-03)
- [x] 07-09-PLAN.md — Server: trusted phone signs in with the password only; new phone, reinstall and password reset need the code (SES-06)

**Wave 6** *(blocked on Wave 5; Ethan pushes and opens the draft PR)*
- [x] 07-10-PLAN.md — Server: S3 Bearer-only test, reviews, docs, draft PR for JohnBazty (SRV-02)

**Wave 7** *(blocked on Waves 5-6 and on John deploying the server)*
- [ ] 07-11-PLAN.md — App: delete the legacy idle path, then emulator checks on API 36 and API 26 (SES-05)

### Phase 8: App Update Check

**Goal:** (S5) On launch the app compares its version with a server minimum and shows a clear "please update" screen instead of failing, because the sideloaded APK never auto-updates. Must ship before the first breaking API change reaches students; needs a small server field or endpoint in StiOrmocLibrary.
**Requirements**: TBD
**Depends on:** Phase 6 (can run before Phase 7)
**Plans:** 0 plans

Plans:
- [ ] TBD (run /gsd-plan-phase 8 to break down)

### Phase 9: Offline Attendance QR

**Goal:** The attendance QR shows without internet for the same day only, and check-ins made offline sync when the phone is back online. Reverses this milestone's Out of Scope (QR, offline cache), so PROJECT.md must be updated when planned; the library decides whether late-synced check-ins count. Needs server support in StiOrmocLibrary.
**Requirements**: TBD
**Depends on:** Phase 7 (needs the long-lived session)
**Plans:** 0 plans

Plans:
- [ ] TBD (run /gsd-plan-phase 9 to break down)

### Phase 10: Push Notifications (FCM)

**Goal:** Students get phone notifications (reservation ready, due soon, overdue) through Firebase Cloud Messaging, even with the app closed. Reverses the 2026-11-16 "no FCM, SMTP email only" decision (2026-11-24). Server side (StiOrmocLibrary, draft PR for JohnBazty off `main`, independent of PR #39; migration only after his approval): device-token table, register/unregister endpoints, FCM sends from the existing cron jobs. App side: Firebase messaging, Android 13+ notification permission, token unregistered on sign-out so a shared phone never gets the previous account's notifications, generic lock-screen text with details loaded in the app. Ethan or John creates the Firebase project; the service-account key lives only as a Vercel secret.
**Requirements**: SRV-04, SRV-05, SRV-06, SRV-07, SRV-08, SRV-09, SRV-10, SRV-11, SRV-12, PSH-01, PSH-02, PSH-03, PSH-04, PSH-05, PSH-06, PSH-07, PSH-08, PSH-09, PSH-10, PSH-11, PSH-12, PSH-13
**Depends on:** Phase 6 (independent of Phase 7; sign-out edit may need a small rebase after PR #39 merges)
**Plans:** 11/11 plans complete

Plans:
**Wave 1**
- [x] 10-01-PLAN.md — Server: approve the payload and registration contract (D-19), Ethan's worktree, tracer: migration 087 + PUT /push/phone + one data-only FCM request through the new phone-push job on PGlite (SRV-04, SRV-05, SRV-11)

**Wave 2** *(blocked on Wave 1 completion)*
- [x] 10-02-PLAN.md — App: Firebase project (Ethan), FID mode with auto-init off, builds with and without google-services.json, data message -> safe private notification on Reminders/Announcements (PSH-01, PSH-10, PSH-11)
- [x] 10-03-PLAN.md — Server: FCM sender token cache, 401 retry, retire only on UNREGISTERED, no secrets in errors, manual spike sender (SRV-10)

**Wave 3** *(blocked on Wave 2 completion)*
- [x] 10-04-PLAN.md — Server: registration lives and dies with the session (D-16), one phone per account and safe rebind (D-17), GET/DELETE routes (SRV-05, SRV-06)
- [x] 10-05-PLAN.md — App: Profile "Phone notifications" switch through PushRepository and FCM to PUT/DELETE, then the real-device FID send spike (PSH-06, PSH-10, PSH-11)

**Wave 4** *(blocked on Wave 3 completion)*
- [x] 10-06-PLAN.md — Server: D-01 category set with the D-27 fine rule, Manila quiet hours, one combined push, run caps (SRV-07, SRV-08, SRV-09)
- [x] 10-07-PLAN.md — App: availability check and hiding, one-time opt-in card (two call-site lines staged by hunk, D-28), never re-ask, emulator E1/E8 (PSH-02, PSH-03, PSH-04, PSH-05)

**Wave 5** *(blocked on Wave 4 completion)*
- [x] 10-08-PLAN.md — Server: dark-deploy proof, [BLOCKING] PGlite schema gate, reviews, PR body and FOR-JOHN note; Ethan opens the draft PR (SRV-12, SRV-04, SRV-11)
- [x] 10-09-PLAN.md — App: sign-out removes the registration without blocking, remembered choice per account, guarded re-registration, E7 client half (PSH-07, PSH-08, PSH-09)

**Wave 6** *(blocked on Wave 5 completion)*
- [x] 10-10-PLAN.md — App: tap opens Notifications (one call-site line staged by hunk), emulator E5 from background, killed and signed-out states (PSH-13)

**Wave 7** *(blocked on Wave 6 completion)*
- [x] 10-11-PLAN.md — App: foreground refresh instead of a banner, nothing shown while signed out (D-30), emulator E2/E4/E6, wiki (PSH-12, PSH-04, PSH-11)

### Phase 11: Loan Renewals

**Goal:** Students and faculty can renew an active loan from Borrowing history, matching the web portal (found missing in the 2026-11-29 web-vs-app comparison). Uses the live server endpoints only, no server change: `GET api/v1/borrowing/{id}/renewals/preflight` (current and proposed due date, renewals used, blocker list, `canRequestRenewal`) and `POST api/v1/borrowing/{id}/renewals` with a `requestKey` reused on retry so a retry never renews twice. A `Rejected` decision (HTTP 200) shows the server's reason; `RENEWAL_RATE_LIMITED` (10 per 15 min) and `LIBRARY_CLOSED_VIEW_ONLY` (submit while the library is closed) show their messages. History rows read `renewalCount`, `maxRenewals`, `canRequestRenewal`, show "Renewed X of Y", and show Renew only when the server allows it. After an approved renewal, history and dashboard reload through `reloadAfterWrite`.
**Requirements**: RNW-01, RNW-02, RNW-03, RNW-04, RNW-05, RNW-06, RNW-07, RNW-08
**Depends on:** Phase 4 (repository split; independent of Phases 7 to 10)
**Plans:** 4/4 plans executed

Plans:
**Wave 1**
- [x] 11-01-PLAN.md — Tracer: renew an eligible loan from Borrowing history end to end, then pin the request-contract edges (key reuse, bad ids, replay, failed and late reloads)

**Wave 2** *(blocked on Wave 1 completion)*
- [x] 11-02-PLAN.md — Blockers and Rejected decisions shown with Confirm disabled and no reload; rate limit, library closed, key conflict and offline copy

**Wave 3** *(blocked on Wave 2 completion)*
- [x] 11-03-PLAN.md — "Renewed X of Y" on rows, previews and emulator check, full suite, then Ethan's one approved production renewal (checkpoint)

**Wave 4** *(gap closure WR-01, WR-02 from 11-VERIFICATION.md; blocked on Wave 3)*
- [x] 11-04-PLAN.md — Renewal dialog hosted from saved id and title (not the history list); the request-sent marker is set first in Confirm; a lost renewal reply shows a notice and closing reloads the lists; review dispositions (WR-03 deferred per research); Ethan's live renewal rerun with a rotation after Confirm (checkpoint)
