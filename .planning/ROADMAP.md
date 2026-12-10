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
- [ ] **Phase 12: Account and Sign-in Parity** - Change password, the forgot-password route production really mounts, finishing a reset in the app, and the web's new-device prompt
- [x] **Phase 13: Screen Content and Live Status Parity** - Dashboard, book detail, fines, notifications, research, status chips and faculty items match the web's content and wording; pass and open status update live (completed 2026-12-10)
- [ ] **Phase 14: Borrowing, Reservations and Clearance Actions** - Scheduled pickup from the cart, reservation queue and cancel, report a lost book, clearance days
- [ ] **Phase 15: Online Payments** - Pay an eligible fine or charge through the web's checkout in a Custom Tab, result read from the server, test mode only
- [ ] **Phase 16: Printing Payment, Transactions and Refunds** - Final-price confirmation and staff-approved pay later for prints, Pay on unpaid print requests, a Transactions screen and refund requests
- [ ] **Phase 17: Floor Plan Map** - The web's floor image, with the book's shelf highlighted from "View location"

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
| 12. Account and Sign-in Parity | 3/4 | In Progress | - |
| 13. Screen Content and Live Status Parity | 9/9 | Complete    | 2026-12-10 |
| 14. Borrowing, Reservations and Clearance Actions | 6/6 | In Progress | - |
| 15. Online Payments | 5/5 | In Progress | - |
| 16. Printing Payment, Transactions and Refunds | 8/8 | In Progress | - |
| 17. Floor Plan Map | 3/3 | In Progress | - |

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

### Phase 12: Account and Sign-in Parity
**Goal**: A student can change their password, request a reset on the route production really mounts and finish the reset in the app, and a sign-in from a new device shows the same prompt and choices as the web
**Depends on**: Phase 4 (independent of Phases 13-17; VER-01 is checked against the device rules production runs at the time, since Phase 7's server half may not be deployed yet)
**Requirements**: ACC-01, ACC-02, ACC-03, VER-01
**Success Criteria** (what must be TRUE):
  1. Forgot password calls `password-recovery/link` (production mounts both `request` and `link`, probed 2026-12-09 with no email sent), accepts a School ID or school email, and shows the web's confirmation wording and one-minute wait
  2. A student with the reset email opens the link, saves a new password on the web's "Create new password" page, then signs in on the phone (with the emailed code, since a reset clears device trust); the app's old in-app code reset is gone
  3. A signed-in student changes their password from the app with the current and new password, under the rules and messages of the web's `ChangePasswordPage`; a wrong current password shows the web's message. After the change the app follows the server's session answer: it stays signed in, or returns to sign-in through the Phase 1 session-end path, never left on a stale token
  4. When production treats a sign-in as a new or switched device, the app shows the prompt, wording and choices of the web's `DeviceSwitchPrompt`, and each choice leads where the web's does
  5. Password changes and device-switch checks on production use only Ethan's test account, signed in by Ethan; every other check runs against the fake API
**Plans:** 3/4 plans executed

Plans:
**Wave 1**
- [x] 12-01-PLAN.md — Tracer: Forgot password sends the web's reset link (`password-recovery/link`) with the one-minute wait; delete the in-app code reset; align recovery copy to the server

**Wave 2** *(blocked on Wave 1 completion)*
- [x] 12-02-PLAN.md — Tracer: Change password from Profile with the web's body, rules and messages; success signs out and shows the notice on sign-in

**Wave 3** *(blocked on Wave 2 completion)*
- [x] 12-03-PLAN.md — Forced Change password for a temporary password: flag from sign-in, `/auth/me` and 403 `PASSWORD_CHANGE_REQUIRED`; back or Log out signs out

**Wave 4** *(blocked on Wave 3 completion)*
- [ ] 12-04-PLAN.md — The web's device-switch prompt (also for a known phone), docs, then Ethan's device check on his test account (checkpoint)
**UI hint**: yes

### Phase 13: Screen Content and Live Status Parity
**Goal**: Every existing student and faculty screen shows the web's content, wording, states and live status, laid out for a phone with the drawer and bottom bar unchanged
**Depends on**: Phase 4 (independent of Phases 12, 14 and 17; Phase 15 waits for its Fines changes)
**Requirements**: UIX-01, UIX-02, UIX-03, UIX-04, UIX-05, UIX-06, VER-02, VER-03
**Success Criteria** (what must be TRUE):
  1. For the same account, the dashboard shows the cards, tasks and counts of the web's `UserDashboardPage`, stacked for a phone. The attendance pass and the library open status change on screen when they change on the server, without restarting the app, as `attendance-updates.ts` and `useLibraryOpenStatus.ts` do
  2. Book detail shows the web's availability information and wording (`BookAvailabilityInfo`, `CatalogDetailsPanel`), and Fines shows what the web's `StudentFinesPage` shows (amended 2026-12-10: violation progress and fine terms are staff-only on the web)
  3. Notifications use the labels, grouping and wording of `notification-display.ts`, and a research item lets the student copy the citation that the web's `research-citation.ts` builds
  4. Status chips, colours and empty, loading and error states use the web's tokens and wording, and cart-policy messages read the same as `catalog-cart-policy.ts`. Checked on the emulator in light and dark theme, not only in previews
  5. A faculty account sees every faculty-only item and the faculty wording the web shows on its faculty routes, and the drawer and bottom bar stay as they are
**Plans**: 9/9 plans complete (sequential, waves 1 to 8; run after Phase 14; 13-09 closes the verification gaps)

Plans:
**Wave 1**
- [x] 13-01-PLAN.md — Web status tones, palette re-map and shared state components (UIX-06)
- [x] 13-09-PLAN.md — Gap closure: fine row shows raw payments; LiveRefresh enabled guard on all six call sites (UIX-03, VER-03)

**Wave 2** *(blocked on Wave 1 completion)*
- [x] 13-02-PLAN.md — Live library open status, view-only banner, schedule screen and live attendance pass (VER-03, UIX-06)

**Wave 3** *(blocked on Wave 2 completion)*
- [x] 13-03-PLAN.md — Fines summary and service charges, notification display (UIX-03, UIX-04, UIX-06)

**Wave 4** *(blocked on Wave 3 completion)*
- [x] 13-04-PLAN.md — Book detail availability, copies and catalog details panel (UIX-02, UIX-06)

**Wave 5** *(blocked on Wave 4 completion)*
- [x] 13-05-PLAN.md — Research citation and cart-policy messages (UIX-05, UIX-06)

**Wave 6** *(blocked on Wave 5 completion)*
- [x] 13-06-PLAN.md — Dashboard payload, header, KPI strip and task cards with a 5 s refresh (UIX-01, VER-03)

**Wave 7** *(blocked on Wave 6 completion)*
- [x] 13-07-PLAN.md — Dashboard status cards, recommendations, old summary path removed (UIX-01, VER-03)

**Wave 8** *(blocked on Wave 7 completion)*
- [x] 13-08-PLAN.md — Faculty navigation and parity tests, docs, emulator pass, Ethan's live-update check (VER-02, VER-03)

**UI hint**: yes

### Phase 14: Borrowing, Reservations and Clearance Actions
**Goal**: A student can schedule a pickup for their cart, see and cancel scheduled borrows and reservations, report a lost book from clearance and read the clearance days, the way the web allows
**Depends on**: Phase 4 (independent of Phases 12, 13 and 17)
**Requirements**: BRW-01, BRW-02, BRW-03, CLR-01, CLR-02
**Success Criteria** (what must be TRUE):
  1. Before building, read-only checks confirm production mounts the schedule-borrowing, reservation and lost-book routes the web calls (`borrowing-schedule-api.ts`, `reservation-api.ts`, `clearance-api.ts`). A route that is not mounted is reported, and its item is not built until the route is live
  2. From Book Detail or the Catalog calendar shortcut, a student or faculty member picks an open library pickup date from those the server offers and schedules the borrow (no time slots, not from Cart; per Phase 14 D-01). The scheduled date then shows wherever the web shows it, with Cancel where the web allows it
  3. Reservations show each one's queue position, and Cancel where `StudentReservations` offers it
  4. From Borrowing History, a student reports a borrowed or overdue book as lost through a confirm step matching `ReportLostDialog`, and Clearance links "View active loans" and displays staff-confirmed unpaid replacement charges (`ConfirmLossDialog` is staff-only on the web; per Phase 14 D-05). Clearance shows the clearance days the way `ClearanceCalendar` does
  5. Scheduled borrows, cancels and lost-book reports are verified against the fake API only; none is sent to production during verification
**Plans**: 6/6 plans executed

Plans:
**Wave 1**
- [x] 14-01-PLAN.md — Scheduled borrowing foundation & BookDetail tracer (DTOs, Retrofit, models, LibraryDates, loadCartState, ScheduleBorrowingSection, UUID retry safety) + REQUIREMENTS/ROADMAP alignment (BRW-01, BRW-02, CLR-01)

**Wave 2** *(blocked on Wave 1 completion)*
- [x] 14-02-PLAN.md — Scheduled borrowing guards (Warning banner tone, computeLibraryClosedNow, active loadCartState + clearance fallback, duplicate/2-pending limits) & Catalog list/grid calendar shortcut (BRW-01, BRW-02)

**Wave 3** *(blocked on Wave 2 completion)*
- [x] 14-03-PLAN.md — Requests & reservations parity: stacked Scheduled borrowing section, Active/History tabs, full card parity, View location, parallel loading, non-dismissible cancel dialogs (BRW-02, BRW-03)

**Wave 4** *(blocked on Wave 3 completion: single Gradle module/build dir without worktrees)*
- [x] 14-04-PLAN.md — Student lost-book reporting on BorrowingHistoryScreen (ReportLostDialog + optimistic Pending + 3-list reloadAfterWrite + concurrency/retry tests) (CLR-01)

**Wave 5** *(blocked on Wave 4 completion)*
- [x] 14-05-PLAN.md — Clearance calendar & standing parity (unpaidOverdueFines Double + LibraryRepositoryFacadeTest/PreviewScaffold alignment, Quoted+Book Price filter, multi-window ClearanceCalendarCard, ClearanceScreen + links) (CLR-01, CLR-02)

**Wave 6** *(blocked on Wave 5 completion)*
- [x] 14-06-PLAN.md — Seeded Light/Dark previews, full debug & release suite, and Pixel_5 emulator visual verification (all light, dark incl. BookCatalogScreenDarkPreview, warning, and 1.3x font scale) via PreviewActivity (BRW-01, BRW-02, BRW-03, CLR-01, CLR-02)
**UI hint**: yes

### Phase 15: Online Payments
**Goal**: A student can pay an eligible fine or charge through the web's own checkout in a browser tab, and the app shows the result the server records, with no real money moved during the work
**Depends on**: Phase 13 (Pay goes on the reworked Fines screen); otherwise only Phase 4
**Requirements**: PAY-01, PAY-02, PAY-03, PAY-05, PAY-07
**Success Criteria** (what must be TRUE):
  1. Before any app code, the web's payment contract (`apps/api/src/modules/payments/` and `payments-api.ts` on origin/main) is read, and read-only checks confirm production mounts the checkout and status routes the app needs. If one is missing, the phase stops and reports it; the app does not change server contracts
  2. A Pay action shows beside exactly the fines and charges that the web's `PaymentAction` treats as payable online, and nowhere else
  3. Pay opens the web's checkout (GCash or the online gateway) in a Custom Tab, never in a WebView, and the app never asks for card or wallet details
  4. Back in the app, the student sees paid, pending, failed or expired as read from the server, never from the redirect alone. A completed payment updates fines and printing without a manual refresh, and tapping Pay again or retrying never creates a second payment for the same charge
  5. Every payment check runs against the fake server and the gateway's test mode only. The app work never opens a real payment against production; any real payment on production is Ethan's own call on a device
**Plans**: 4/5 plans executed

Plans:
**Wave 1**
- [x] 15-01-PLAN.md — Payment foundation: `androidx.browser:browser:1.9.0`, payment DTOs/API/models, Fine & ServiceCharge extensions, pure `PaymentRules` (URL allowlist, centavo math, checkout branching, eligibility), Wave 0 unit tests (PAY-01, PAY-02, PAY-07)

**Wave 2** *(blocked on Wave 1 completion)*
- [x] 15-02-PLAN.md — `PaymentRepository` behind `LibraryRepository`, 5-list parallel `reloadAfterWrite`, 18 payment error codes, `DashboardListsRepository` mappers & receipt PDFs, `LogoutClearsStateTest` + `LibraryRepositoryFacadeTest` + `PaymentRepositoryContractTest` (PAY-01, PAY-02, PAY-03, PAY-05, PAY-07)

**Wave 3** *(blocked on Wave 2 completion)*
- [x] 15-03-PLAN.md — Custom Tabs `<queries>` & `CheckoutTabLauncher`, `PaymentActionSection`, `PaymentStatusPanel`, `OnsitePaymentInfoDialog`, full-screen modal `PaymentReviewDialog` (`rememberSaveable` `requestKey` idempotency), and `FinesScreen` wiring across `Fine`, `LostBook`, and `Other` charges (PAY-01, PAY-02, PAY-05)

**Wave 4** *(blocked on Wave 3 completion)*
- [x] 15-04-PLAN.md — `DashboardRoute.PaymentResult`, `PaymentResultScreen` (UUID guard, `ON_STOP`→`ON_RESUME` verification, 4×15 s foreground auto-checks, clean return to `Fines`), `DashboardScreen` wiring, and `PaymentResultContractTest` (PAY-03, PAY-05)

**Wave 5** *(blocked on Wave 4 completion)*
- [x] 15-05-PLAN.md — Seeded offline Light & Dark previews (`PreviewScaffold` + `ScreenPreviews`), full debug + release unit test suite, `Pixel_5` `PreviewActivity` visual verification in Light, Dark, and `1.3x` font scale with zero production writes, clean teardown, and `graphify update .` (PAY-01, PAY-02, PAY-03, PAY-05, PAY-07)
**UI hint**: yes

### Phase 16: Printing Payment, Transactions and Refunds
**Goal**: A student confirms final print prices and acknowledges staff-approved pay later as on the web, pays an unpaid print request, and sees every payment and refund request in one place
**Depends on**: Phase 15 (uses its Pay flow and payment status)
**Requirements**: PRT-01, PRT-02, PAY-04, PAY-06
**Success Criteria** (what must be TRUE):
  1. A print request shows the web's final-price review ("Confirm final price") and the staff-approved pay-later notice the student acknowledges (`StudentPrintingPage`, `PayLaterNotice`); the "cash at counter only" copy is gone
  2. Printing history shows each request's payment state, and an unpaid request offers Pay through the Phase 15 flow
  3. A Transactions screen lists the student's payments with amount, status, date and receipt, like the web's `UserPaymentsPage`
  4. A student can request a refund for an eligible payment and see each refund request's status on Transactions, like the web's `RefundRequestDialog` and refund request history
  5. Read-only checks confirm production mounts the transactions and refund-request routes before they are wired. Print submits, payments and refund requests are verified against the fake server and the gateway's test mode only, never on production
**Plans**: 8/8 plans executed

Plans:
**Wave 1**
- [x] 16-01-PLAN.md — Printing payment data: accept-price and pay-later acknowledge routes, widened print request fields, `PrintingRules.kt`, sync-before-load history, COVERAGE.md from a read-only server-source check (PRT-01, PRT-02)

**Wave 2**
- [x] 16-02-PLAN.md — Transactions data: paged and filtered list with stale-reply guard, row rules, one receipt-PDF routing that fixes the Phase 15 Printing record route (PAY-04)

**Wave 3**
- [x] 16-03-PLAN.md — Refund data: refund options, request and withdraw with exact bodies and reused request key, refund fields and status precedence, `RefundRules.kt`, error copy (PAY-06)

**Wave 4** *(blocking checkpoint, needs Ethan)*
- [x] 16-04-PLAN.md — Pre-UI gate: Ethan's signed-in read-only production route check recorded in COVERAGE.md (stops on a missing route), and his uncommitted UI work in the six shared files committed or stashed by him (PRT-01, PRT-02, PAY-04, PAY-06)

**Wave 5**
- [x] 16-05-PLAN.md — Transactions screen, drawer item after Fines, PaymentResult back links, Fines link, previews and Pixel_5 captures (PAY-04)

**Wave 6**
- [x] 16-06-PLAN.md — Refund dialog (not dismissible while busy, one single-flight lock), refund request list with withdraw, refund history, previews and Pixel_5 captures (PAY-06)

**Wave 7**
- [x] 16-07-PLAN.md — Printing history Pay, View payment and View transaction, final-price confirmation, pay-later notice, web print form wording, previews and Pixel_5 captures (PRT-01, PRT-02)

**Wave 8**
- [x] 16-08-PLAN.md — Close-out: full suite and scans, Ethan's device sign-in with the sync choice, write-free device smoke, wording correction committed by explicit path, validation sign-off (PRT-01, PRT-02, PAY-04, PAY-06)
**UI hint**: yes

### Phase 17: Floor Plan Map
**Goal**: The floor plan shows the library floor image the web shows, and "View location" on a book highlights its shelf on that image
**Depends on**: Phase 4 (independent of Phases 12-16; last because the text location already works)
**Requirements**: MAP-01, MAP-02
**Success Criteria** (what must be TRUE):
  1. Read-only checks confirm production serves the floor image and the shelf coordinates that the web's `FloorPlanImagePage` and `FloorMap` use, before the map is built
  2. The floor plan screen shows the same floor image as the web, readable on a phone in light and dark theme
  3. "View location" on a book opens the floor plan with that book's shelf highlighted, as the web's `ViewLocationButton` does. **Deferred (D-01, accepted by Ethan 2026-12-10):** production serves no shelf coordinates to students or faculty (17-CHECKS.md, D-03 stop rule fired); "View location" opens the floor plan with the text shelf card, and the highlight waits for the read-only server route asked for in `FOR-JOHN-floor-plan-coordinates.md`
  4. A book with no coordinates falls back to today's text location, with no empty or broken map
**Plans**: 3/3 plans executed

Plans:
**Wave 1**
- [x] 17-01-PLAN.md — Tracer zoom toolbar (Zoom in, Zoom out, Reset view) on shared clamped zoom state, dark-only `LightSurface` backing, 2048 px decode cap, tested `shelfText` fallback (MAP-01, MAP-02)
- [x] 17-02-PLAN.md — Read-only checks D-03 (a) server source and (b) SELECT-only SQL in `17-CHECKS.md` with the stop rule, and the untracked FOR-JOHN coordinates note (MAP-01, MAP-02)

**Wave 2** *(blocked on Wave 1 completion)*
- [x] 17-03-PLAN.md — PreviewActivity renders in light, dark, 1.3x and API 26, Ethan signs in, production smoke test D-03 (c), teardown, validation sign-off (MAP-01, MAP-02)
**UI hint**: yes
