# STI ILMS Mobile (STI Ormoc Library app)

## What This Is

The Android app that students and faculty of STI Ormoc use to work with the school library. It talks to the `sti-ormoc-smart-library` web API: sign-in, the catalog, the cart and borrowing, reservations, fines, print requests, clearance and profile. This milestone turns the app into a stable, hardened, signed release APK with a codebase that is safe to keep building on. Phases 12 and up then bring the student and faculty side to full parity with the web portal: same features, behaviour, content and wording, in a mobile layout (added 2026-12-09; the 2026-12-09 codebase map found the earlier "parity is done" claim no longer holds).

## Core Value

A student can sign in, see their own library data and borrow books reliably, with one account's data never leaking to another and the session token never left unprotected.

## Requirements

### Validated

<!-- Shipped and confirmed (inferred from .planning/codebase/, mapped 2026-11-12). -->

- ✓ Sign-in with a login-code challenge, account activation and password reset — existing
- ✓ Encrypted session storage, restore on launch, 10-minute idle sign-out and single-session revoke handling — existing
- ✓ Book and research catalog with server paging, server categories and detail fetch by id — existing
- ✓ Book cart with a server-driven borrow limit and cart sync — existing
- ✓ Borrowing history, reservations, fines and in-library use — existing
- ✓ Print requests with receipt and invoice PDF sharing — existing
- ✓ Notifications, dashboard summary, schedule and attendance pass — existing
- ✓ Profile, floor plan, clearance and My Books — existing
- ✓ eLMS theme with light and dark modes — existing
- ✓ 104 JVM unit tests on pure logic (login flow, paging, cart sync, error mapping) — existing

### Active

**Reliability**
- [ ] Startup refresh keeps loading every other list when one endpoint fails, and runs independent loads in parallel
- [ ] When the server ends a session (`JWT_INVALID`, `ACCOUNT_DEACTIVATED`, revoke), the app returns to sign-in right away
- [ ] A bare 401 on a protected route ends the session instead of showing "Invalid student ID or password"
- [ ] The sign-in request body matches the live server contract (`portal` vs `login_as` settled), and the bug report and wiki agree with it

**Security**
- [ ] The JWT is never stored unencrypted; the plain fallback is removed and any old fallback file is deleted
- [ ] Session preferences are excluded from cloud backup and device transfer (or backup is off)
- [ ] Release builds log no HTTP traffic
- [ ] `security-crypto` is on a stable release
- [ ] Cleartext localhost rules exist only in debug builds
- [ ] The API base URL can be overridden for debug builds (local.properties); production stays the default

**Tests**
- [ ] A test proves logout and server session end clear every in-memory list and the cart
- [ ] Repository and network mapping have unit tests (refresh behaviour, error and session mapping)
- [ ] A test pins the sign-in request body to the server contract
- [ ] Instrumented or Compose UI tests cover sign-in, navigation to the dashboard and session-end routing

**Cleanup**
- [ ] `LibraryRepository` is split by feature (auth/session, catalog, dashboard lists, printing, profile) behind the existing facade
- [ ] CameraX, ML Kit, `QrLoginScreen`, the camera permission and the required-camera feature are removed
- [ ] The stub staff home and the staff-only code paths are removed
- [ ] Empty packages are deleted and each layer has one model home
- [ ] The theme choice persists across restarts
- [ ] Messages and Notifications no longer duplicate each other in the top bar

**Release**
- [ ] A minified (R8), signed release APK builds from documented steps, with the signing secrets kept out of git
- [ ] The release APK passes a smoke test on the emulator against production: sign-in, catalog, cart, history, print and sign-out

**Web parity, student and faculty (Phases 12+, added 2026-12-09)**
- [ ] Full online payments: pay eligible fines and printing charges through the web's gateway, payment result, transactions list, refund requests
- [ ] Printing payment choice and pay-later, matching the web (no more "cash at counter only")
- [ ] Change password, and finish a password reset, in the app
- [ ] Scheduled borrowing (pick a pickup date)
- [ ] Report a lost book from clearance
- [ ] Floor plan image map with the book's location highlighted
- [ ] Dashboard, book detail, fines, notifications and research screens match the web's content and wording
- [ ] Gap-list verify items fixed where the app differs: device-switch prompt, faculty items, reservations queue and cancel, cart policy copy

### Out of Scope

- Profile and fines-policy backend routes — server deploy work in StiOrmocLibrary; the app already soft-fails
- Staff, librarian and admin use of the app — parked on the `archive/librarian-sign-in` and `archive/desk-staff-support` branches; staff use the website
- Play Store listing, data-safety form and store assets — done is a signed APK; the store comes later
- QR or camera features — removed this milestone; revisit only with a real flow
- A staging server — none exists; debug builds get a URL override instead
- An offline cache or local database — not needed for release; the app is online-only by design

## Context

- Brownfield single-module Kotlin/Compose app (`:app`, package `com.example.stismartlib`), compileSdk/targetSdk 36, minSdk 26. Codebase map: `.planning/codebase/` (ARCHITECTURE, STACK, CONCERNS, CONVENTIONS, TESTING, STRUCTURE, INTEGRATIONS).
- Architecture: no ViewModels. One Application-scoped `LibraryRepository` holds Compose `mutableStateOf` state and makes the Retrofit calls. `SessionStore` uses EncryptedSharedPreferences.
- Backend: `https://sti-ormoc-smart-library.vercel.app/api/v1` (the StiOrmocLibrary repo, run by John). Session behaviour depends on server error-code strings.
- The release build has `isMinifyEnabled = false` and no signing config yet; the version is 1 / "1.0".
- Work started from branch `feat/web-parity-gaps` (web parity PR). The knowledge graph is in `graphify-out/`; the wiki is in `docs/wiki/`.
- Live testing uses real student accounts on production: 8 wrong sign-in attempts per 10 minutes lock out.

## Constraints

- **Backend**: Production API only, no staging. Changes must work against the deployed server — the app can't change server contracts
- **Architecture**: The repository split keeps the `LibraryRepository` facade so screens don't all change at once — limits regression risk
- **Compatibility**: minSdk 26 stays; session restore must be re-tested on API 26+ after the crypto upgrade
- **Security**: No secrets in git (signing keystore, passwords); no student personal data in logs, docs or the vault
- **Testing**: Each change keeps the 104 existing unit tests green; new logic gets a test in the same change

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| Milestone = release-ready signed APK + codebase health | Parity is done; next is stable and safe to build on | — Pending |
| Remove CameraX/ML Kit and the camera requirement | Unused; the required camera filters out devices | — Pending |
| Remove the stub staff home | Staff blocked at sign-in; parked work lives on archive branches | — Pending |
| Split LibraryRepository by feature behind the facade | 1,392 lines of shared state; regressions are hard to isolate | — Pending |
| Debug URL override via local.properties, production default | No staging server exists | — Pending |
| Done = signed APK, not the Play Store | Store listing deferred | — Pending |
| Mobile sign-in lasts 30 days: 15-min access token + 30-day refresh token in encrypted storage (decided 2026-11-16) | Today the server ends sessions after 15 min / 10 idle min; phone users would be signed out constantly. Needs a refresh endpoint + migration in StiOrmocLibrary (server contract change, so a next-milestone item) | — Pending |
| Emailed sign-in code on a new device only (decided 2026-11-16) | The refresh token covers later launches | — Pending |
| ~~No phone push (FCM); notifications go out by the server's SMTP email via the library's Outlook account (decided 2026-11-16)~~ Reversed 2026-11-24: phone push through FCM (Phase 10) | Students ignore school email; push reaches them when the app is closed. Server work is written here as a PR for John (ready for review); Gmail SMTP still sends sign-in codes (OTPs) | ✓ Built and verified in Phase 10 (2026-11-29); server half in PR JohnBazty/StiOrmocLibrary#48, live after John deploys |
| Offline attendance QR valid for the same day only; offline check-ins sync when back online (decided 2026-11-16) | Conflicts with this milestone's Out of Scope (no QR/camera, online-only), so it belongs to a later milestone; library decides whether late-synced check-ins count | — Pending |
| Mobile work and the API changes it needs go through a PR for JohnBazty, opened ready for review (not a draft; changed 2026-11-29), and wait for his approval before merge (decided 2026-11-16) | Same gate as other roadmap features; no merge or live migration before approval | — Pending |
| S1 dropped: no shared types with the web (2026-11-16) | Kotlin cannot import TypeScript types; DTO drift is caught by S2/S3 instead | — Dropped |
| S2 optional: OpenAPI spec of the StiOrmocLibrary API as the reference for hand-written DTOs (2026-11-16) | Nullable DTO fields turn a renamed server field into a silent `null`; a spec makes DTO checks exact. StiOrmocLibrary work | — Optional |
| S3: StiOrmocLibrary tests that every Student/Faculty endpoint works with only a Bearer token, no cookies (2026-11-16) | Web uses cookies and same-origin checks (`DEVICE_ORIGIN`); a server change could break the phone while the web still works. Do with the refresh-token work | — Pending |
| S4: rate-limit sign-in per account as well as per IP, plus a limit on the refresh endpoint (2026-11-16) | Students share carrier/school IPs, so 8 wrong tries in 10 min can lock others out; stops reuse of a stolen refresh token. Do with the refresh-token work | — Pending |
| Web parity (2026-12-09): append as Phases 12+ to the current roadmap instead of a new milestone | Phases 6-11 are still open (Phase 7 waits on John); a new milestone would archive them | — Pending |
| Parity UI = same content, mobile layout (2026-12-09) | Match the web's cards, wording, colours, states and actions; keep the drawer and bottom bar instead of the web sidebar | — Pending |
| Parity includes full online payments (2026-12-09) | Ethan chose the web's full pay flow over view-only. Tests use the fake server and gateway test mode only; any real payment on production is Ethan's call on a device | — Pending |
| S5: "please update" check at startup (app version vs a server minimum) (2026-11-16) | APK is sideloaded, no auto-update; old installs would break silently after a breaking API change. Ship before the first breaking change | — Pending |

## Evolution

This document evolves at phase transitions and milestone boundaries.

**After each phase transition** (via `/gsd-transition`):
1. Requirements invalidated? → Move to Out of Scope with reason
2. Requirements validated? → Move to Validated with phase reference
3. New requirements emerged? → Add to Active
4. Decisions to log? → Add to Key Decisions
5. "What This Is" still accurate? → Update if drifted

**After each milestone** (via `/gsd-complete-milestone`):
1. Full review of all sections
2. Core Value check — still the right priority?
3. Audit Out of Scope — reasons still valid?
4. Update Context with current state

---
*Last updated: 2026-12-09 after adding the web parity scope (Phases 12+)*
