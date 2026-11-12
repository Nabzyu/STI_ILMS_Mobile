---
last_mapped_commit: 652dd7853d4572014f4b658d4b2f685cfb317a54
last_mapped_at: 2026-11-12
---
# Codebase Concerns

**Analysis Date:** 2026-11-12

## Tech Debt

**Monolithic repository class:**
- Issue: `LibraryRepository` holds auth, session, cart, catalogue, reservations, fines, printing, clearance, notifications and profile in one class: 1392 lines, 57 `suspend fun`s, about 42 `mutableStateOf`/`mutableStateListOf` fields.
- Files: `app/src/main/java/data/LibraryRepository.kt`
- Impact: Every feature change touches the same file. Shared mutable state (`session`, `cart`, `lastError`, `isLoading`) is reachable from every screen, so regressions are easy to introduce and hard to isolate.
- Fix approach: Split by feature into focused repositories (auth/session, catalogue, dashboard lists, printing, profile) behind the same `LibraryRepository` facade, moving state with each feature. Start with the auth/session block, which already has its own helpers in `data/LoginFlow.kt` and `session/SessionStore.kt`.

**Duplicated and empty package layout:**
- Issue: Feature code lives in top-level packages (`data/`, `auth/`, `dashboard/`, `components/`, `network/`, `session/`, `ui/`, `navigation/`), while `app/src/main/java/com/example/stismartlib/` only holds `MainActivity`, `STIOrmocLibraryApp` and `ui/theme/`. The `repository/`, `model/`, `profile/`, `books/` and `utils/` directories exist but contain no `.kt` files. Two model locations also exist: `data/models/LibraryModels.kt` and `network/dto/`.
- Files: `app/src/main/java/com/example/stismartlib/`, `app/src/main/java/data/models/LibraryModels.kt`, `app/src/main/java/network/dto/LibraryDtos.kt`
- Impact: Package names do not match the directory tree, which confuses new contributors and generated imports. Empty directories suggest abandoned refactors. This is already noted in `docs/wiki/known-gaps.md`.
- Fix approach: Pick one root package. Move `data`, `auth`, `dashboard`, etc. under it, or accept the current layout and delete the empty directories. Keep one model home per layer.

**Large screen and component files:**
- Issue: Several Compose files are 500 to 770 lines: `dashboard/DashboardScreen.kt` (769), `ui/preview/ScreenPreviews.kt` (703), `components/PortalUi.kt` (641), `dashboard/overview/DashboardOverviewScreen.kt` (533), `dashboard/components/DashboardComponents.kt` (513), `dashboard/catalog/BookCatalogScreen.kt` (495).
- Files: as listed above, under `app/src/main/java/`
- Impact: Above the 800-line ceiling is not yet reached, but these files mix layout, state and dialogs. Review cost is high.
- Fix approach: Extract sub-composables and per-section state holders when touching these files. Do not split them only for line count.

**Unused dependencies:**
- Issue: CameraX (`camerax-core`, `camerax-camera2`, `camerax-lifecycle`, `camerax-view`) and ML Kit barcode scanning are declared, but the scanning path is unused. `QrLoginScreen` exists only for previews. The `CAMERA` permission and a required camera hardware feature are declared in the manifest.
- Files: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/auth/QrLoginScreen.kt`
- Impact: Larger APK, longer builds, and a required-camera declaration that filters the app from devices without a camera, with no current user-facing benefit.
- Fix approach: Remove the CameraX and ML Kit dependencies and the camera permission/feature, or wire the scanner to a real flow and document it. Decide before the next release, since removing `uses-feature required="true"` changes Play store eligibility.

**Stub staff home:**
- Issue: Staff home counter tools are "Soon" placeholders. Librarian, Admin and desk Staff accounts are blocked at sign-in (`STAFF_ACCOUNT_NOT_SUPPORTED`), but the staff home screen and `UserType.ADMIN` remain in code.
- Files: `app/src/main/java/auth/UserType.kt`, `app/src/main/java/dashboard/`, `docs/wiki/known-gaps.md`
- Impact: Dead code paths that still compile and need maintenance. Parked work lives on archive branches, so the code here can drift.
- Fix approach: Gate or remove the staff home when the parked branches are revived, or record the decision in one place.

**Local-only features that look finished:**
- Issue: The staff home counter tools are placeholders. The theme choice is not persisted across restarts. Messages and Notifications top-bar icons open the same screen with the same count.
- Files: `app/src/main/java/dashboard/`, `app/src/main/java/ui/theme/ThemeMode.kt` (under `com/example/stismartlib/ui/theme/`)
- Impact: Users may expect behaviour that does not exist.
- Fix approach: Persist the theme choice with the existing preferences pattern. Give Messages its own destination or remove the duplicate icon.

## Known Bugs

**Refresh stops at the first failure:**
- Symptoms: After sign-in, `refreshStudentData()` runs its loads in sequence. Receipts, schedule and dashboard summary are wrapped in `runCatching`, but a failure in books, research, history, reservations, fines, notifications, print history or the attendance pass leaves every later list empty and shows only the error banner.
- Files: `app/src/main/java/data/LibraryRepository.kt` (`refreshStudentData`, around line 506)
- Trigger: Any single endpoint returning an error or 404 during refresh, for example a route not yet deployed on the server.
- Workaround: Pull to refresh or relaunch. Wrap each load in its own `runCatching` and keep the rest going.

**Session cleared but UI stays:**
- Symptoms: When `ApiClient.unwrap` clears the stored session on a JWT or deactivation code, the in-memory `session` and the current screen remain until navigation or restart. `AppNavGraph` returns to login only after `session.isAuthenticated` changes.
- Files: `app/src/main/java/network/ApiClient.kt`, `app/src/main/java/data/LibraryRepository.kt` (`onServerSessionEnded`), `app/src/main/java/navigation/`
- Trigger: A server-side session end (`JWT_INVALID`, `ACCOUNT_DEACTIVATED`) while a screen is open.
- Workaround: Next touch or restart. The idle tracker signs out on the next interaction.
- Resolved 2026-11-12 (Phase 1): `AppNavGraph` returns to sign-in through `shouldReturnToSignIn` when `session.isAuthenticated` turns false, and every session end clears all account state (`LogoutClearsStateTest`).

**401 without a code maps to invalid credentials:**
- Symptoms: A bare 401 from any endpoint is mapped to `INVALID_CREDENTIALS` ("Invalid student ID or password.") and does not clear the session.
- Files: `app/src/main/java/network/SessionErrors.kt`, `app/src/main/java/network/ApiClient.kt`
- Trigger: A server response without an error `code` on a protected route. Correct behaviour depends on the server always sending `JWT_INVALID` or `JWT_REQUIRED`.
- Workaround: None in the app. Confirm the server contract.
- Resolved 2026-11-12 (Phase 1): a bare 401 on a protected route maps to `SESSION_EXPIRED` with route-aware message and ends the session; on sign-in paths it stays invalid credentials (`SessionEndMappingTest`).

**Sign-in request format is inconsistent with its bug report:**
- Symptoms: `docs/bugs/2026-10-12-sign-in-login-as.md` is marked "Fixed in app (sends `login_as`...)". The code in `app/src/main/java/data/LibraryRepository.kt` (around line 252) sends `portal = "user"`, and `LoginRequest` in `app/src/main/java/network/dto/AuthDtos.kt` has an unused `loginAs` field that is always null. `docs/wiki/authentication-and-session.md` documents `portal: "user"`.
- Files: `app/src/main/java/network/dto/AuthDtos.kt`, `app/src/main/java/data/LibraryRepository.kt`, `docs/bugs/2026-10-12-sign-in-login-as.md`
- Trigger: Any sign-in attempt. If the live API still requires `login_as`, every sign-in fails validation before credentials are checked.
- Workaround: Verify with a live probe. Either send `login_as` alongside `portal` or correct the bug report and wiki.
- Resolved 2026-11-12 (Phase 1): live probe showed `portal: "user"` alone is accepted; bug report and wiki corrected, and `LoginRequestBodyTest` pins the body.

**Offline cold start can escape restoreSession:**
- Symptoms: `restoreSession` catches only `ApiException`, so an `IOException` on a cold start with no network may escape into `MainActivity`'s `lifecycleScope`.
- Files: `app/src/main/java/data/LibraryRepository.kt` (`restoreSession`, around line 493), `app/src/main/java/com/example/stismartlib/MainActivity.kt`
- Trigger: Launch the app with a stored session and no network.
- Workaround: None yet. Found in Phase 1 research; not fixed (candidate for Phase 2).

**Profile and fines routes depend on backend deploy:**
- Symptoms: My Profile (`GET/PATCH /api/v1/profile/me`, avatar routes) returns "Route not found" on production `main`. `GET /api/v1/fines/policy` is also missing, so the Fines screen shows an info banner.
- Files: `app/src/main/java/data/LibraryRepository.kt`, `app/src/main/java/network/LibraryApi.kt`, `docs/bugs/2026-10-13-profile-reservation-route-not-found.md`, `docs/bugs/2026-10-14-profile-deploy-checklist.md`, `docs/bugs/2026-10-15-fines-policy-route.md`
- Trigger: Open Profile or Fines while the backend branch with the mounts is not deployed.
- Workaround: The app soft-fails with friendly copy. Deploy the backend routes, then smoke-test. Do not rewrite the Compose screens to work around the 404.

## Security Considerations

**JWT fallback to unencrypted storage:**
- Risk: If `EncryptedSharedPreferences` cannot be created, the bearer token is stored in plain shared preferences (`smartlib_session_fallback`). Any process with root access or a device backup can read it.
- Files: `app/src/main/java/session/SessionStore.kt` (`PREFS_FALLBACK`, fallback in the catch around `EncryptedSharedPreferences.create`)
- Current mitigation: Logged as a warning (`Log.w`). The encrypted store is the default path.
- Recommendations: Do not silently fall back. Either refuse to persist the token and require re-login, or surface a user-visible warning. Remove the fallback file on the next successful encrypted write.

**Backup enabled with template rules:**
- Risk: `android:allowBackup="true"` in `app/src/main/AndroidManifest.xml`, and `app/src/main/res/xml/backup_rules.xml` and `data_extraction_rules.xml` are still the Android Studio templates, so all shared preferences are eligible for backup. This includes the plain fallback session file and the login-hint file. Restored on another device, a plain token file would be usable.
- Files: `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/data_extraction_rules.xml`
- Current mitigation: The encrypted file is tied to the device Keystore key, so it does not restore usefully.
- Recommendations: Set `allowBackup="false"`, or exclude `smartlib_session*` from both backup and device-transfer rules in `data_extraction_rules.xml`.

**HTTP logging enabled in release builds:**
- Risk: `HttpLoggingInterceptor` at `Level.BASIC` is added unconditionally in `ApiClient`. Request URLs and status codes are written to logcat in release builds.
- Files: `app/src/main/java/network/ApiClient.kt` (`okHttp` lazy block, around line 54)
- Current mitigation: `BASIC` logs no headers or bodies, so the bearer token and passwords are not logged.
- Recommendations: Gate the interceptor on `BuildConfig.DEBUG`. Log nothing in release.

**Alpha security library:**
- Risk: `androidx.security:security-crypto` is pinned to an alpha version (`securityCrypto` in `gradle/libs.versions.toml`). Alpha APIs can change or have unfixed bugs in the code that protects the session token.
- Files: `gradle/libs.versions.toml`, `app/build.gradle.kts`
- Current mitigation: None beyond the fallback above.
- Recommendations: Move to the newest stable `security-crypto` release, or document the risk and re-test session restore on the target devices.

**Cleartext allowed for local hosts only:**
- Risk: `app/src/main/res/xml/network_security_config.xml` permits cleartext for `10.0.2.2`, `localhost` and `127.0.0.1`. This is limited to local development and is not a production exposure, but the config is compiled into release builds.
- Files: `app/src/main/res/xml/network_security_config.xml`
- Current mitigation: Production base URL is HTTPS (`API_BASE_URL` in `app/build.gradle.kts`).
- Recommendations: Keep the cleartext domains in a debug-only resource set (`src/debug/res/xml/`) so release builds reject cleartext entirely.

**Single hardcoded API base URL for all build types:**
- Risk: `API_BASE_URL` is `https://sti-ormoc-smart-library.vercel.app/` in both debug and release. There is no staging or override, so debug builds can hit production data and sign-in attempts count against real accounts (8 wrong attempts per 10 minutes, per `docs/wiki/authentication-and-session.md`).
- Files: `app/build.gradle.kts`, `app/src/test/java/com/example/stismartlib/ApiConfigTest.kt`
- Current mitigation: None.
- Recommendations: Add a `debug` base URL (staging) and keep release on production.

**Session activity tokens and idle timing:**
- Risk: The idle sign-out depends on the device clock and on `onUserInteraction`. Idle expiry runs on the next touch or foreground event, not on a timer, so an expired session can persist on screen while the app is backgrounded.
- Files: `app/src/main/java/session/SessionActivityTracker.kt`, `app/src/main/java/com/example/stismartlib/MainActivity.kt`
- Current mitigation: `checkIdleTimeout` runs on `onStart`. Server still enforces the 10-minute window.
- Recommendations: Treat the server as the authority. Keep the local check as a UX guard only, and confirm the server rejects stale tokens.

## Performance Bottlenecks

**Sequential startup refresh:**
- Problem: `refreshStudentData()` issues 10+ network calls one after another on `Dispatchers.IO`.
- Files: `app/src/main/java/data/LibraryRepository.kt` (around line 506)
- Cause: Sequential `suspend` calls with no parallelism.
- Improvement path: Run independent loads with `coroutineScope { async { } }` and keep per-load `runCatching`. This also fixes the stop-at-first-failure bug.

**Large in-memory lists without paging on some paths:**
- Problem: Lists such as the book catalogue, history and notifications keep all loaded items in `mutableStateListOf`. Paging exists for catalogue and history (`LoadMoreStateTest`, `PagingTest`), but other lists may not page.
- Files: `app/src/main/java/data/LibraryRepository.kt`, `app/src/main/java/dashboard/notifications/NotificationsScreen.kt`
- Cause: Lists are loaded in full when the screen opens.
- Improvement path: Apply the existing `LoadMoreFooter` and paging state to every list endpoint that the server pages.

**Lazy-initialised networking objects:**
- Problem: `ApiClient` builds its OkHttp and Retrofit instances lazily on first use, so the first request after launch pays the setup cost on the coroutine that made it.
- Files: `app/src/main/java/network/ApiClient.kt`
- Cause: `by lazy` with no warm-up.
- Improvement path: Acceptable at current scale. Warm up off the main thread in `STIOrmocLibraryApp` only if cold-start latency is measured as a problem.

## Fragile Areas

**Session and login state machine:**
- Files: `app/src/main/java/auth/LoginScreen.kt`, `app/src/main/java/auth/LoginCodeStep.kt`, `app/src/main/java/auth/ForgotPasswordScreen.kt`, `app/src/main/java/auth/ActivateAccountScreen.kt`, `app/src/main/java/data/LoginFlow.kt`, `app/src/main/java/session/SessionStore.kt`
- Why fragile: Three flows (sign-in, password reset, activation) each have a multi-step challenge with `rememberSaveable` state and in-memory tokens (`pendingResetToken`, `pendingActivationGrant`). Each depends on server error codes such as `LOGIN_CHANGED`, `RECOVERY_TOKEN_INVALID` and `ROSTER_CODE_INVALID`. Server renames break the mapping silently.
- Safe modification: Change one flow at a time. Update `auth/UserFacingErrors.kt` and `network/SessionErrors.kt` together with the matching `LoginFlowTest`, `LoginChallengeSaverTest` and `UserFacingErrorsTest`.
- Test coverage: Pure logic is covered by unit tests. The Compose screens and the process-death restore path have no instrumented tests.

**Error-code contract with the server:**
- Files: `app/src/main/java/network/SessionErrors.kt`, `app/src/main/java/ui/feedback/UserFacingErrors.kt`, `app/src/main/java/network/ApiClient.kt`
- Why fragile: Session behaviour depends on string codes (`JWT_INVALID`, `ACCOUNT_ACCESS_REVOKED`, `SESSION_UPGRADE_REQUIRED`). A missing or renamed code changes whether the user is signed out.
- Safe modification: Add the new code to `SessionErrors.kt` and a case to `SessionErrorsTest` in the same change.
- Test coverage: Mapping is unit tested. The live server contract is not tested.

**Monolithic repository state:**
- Files: `app/src/main/java/data/LibraryRepository.kt`
- Why fragile: Global `session`, `cart`, `lastError` and `isLoading` are shared by every screen. Logout clears in-memory lists and the cart by hand, so any new list added without a clear step leaks data across accounts.
- Safe modification: When adding a list, add its clear to the logout and `onServerSessionEnded` paths in the same change.
- Test coverage: Gap. No test verifies that logout clears every list.

**Cart limit logic:**
- Files: `app/src/main/java/data/LibraryRepository.kt` (`cartLimit`, `canAddToCart`, `isInCart`), `app/src/main/java/data/models/LibraryModels.kt`
- Why fragile: The cart is an in-memory `mutableStateListOf`. The limit comes from `cartLimitFor(session.userType, catalogViewer)`, so a change in role or viewer changes the limit without re-validating items already in the cart.
- Safe modification: Re-check the cart size after any session change. Keep `CartSyncTest` in step.
- Test coverage: `CartSyncTest` covers sync. Limits across role changes are not covered.

## Scaling Limits

**Single-session model:**
- Current capacity: One active session per account (server rule, `ACCOUNT_ACCESS_REVOKED`).
- Limit: A web sign-in or a second phone signs out the app.
- Scaling path: Server-side decision. The app already handles the revoke by returning to login.

**Idle window:**
- Current capacity: 10 minutes without interaction (server and app).
- Limit: Long reads or form entry without touches end the session.
- Scaling path: None in the app. Pings are throttled to every 30 seconds. Changing the window requires a server change.

## Dependencies at Risk

**`androidx.security:security-crypto` (alpha):**
- Risk: Alpha release protecting the session token. See Security Considerations.
- Impact: Session storage could break on OS updates or have unpatched bugs.
- Migration plan: Upgrade to the latest stable version and re-test sign-in restore on API 26 and newer.

**Unused CameraX and ML Kit:**
- Risk: Dependencies with no active use. They add build time and surface.
- Impact: APK size, build time, and a camera hardware requirement.
- Migration plan: Remove unless the scanning feature is scheduled. See Tech Debt.

**Gradle and library versions:**
- Risk: `retrofit` 2.11.0, `okhttp` 4.12.0 and `coil` 2.7.0 are pinned in `gradle/libs.versions.toml`. Verify against current releases before the next build.
- Impact: Missed security fixes in the HTTP stack.
- Migration plan: Run `./gradlew dependencyUpdates` or an equivalent check and upgrade in a separate change.

## Missing Critical Features

**Staff and librarian use of the app:**
- Problem: Librarian, Admin and desk Staff accounts are blocked from the app and must use the website.
- Blocks: Staff workflows on mobile. Parked on `archive/librarian-sign-in` and `archive/desk-staff-support`.

**Profile and fines on production:**
- Problem: Profile and fines policy endpoints are not deployed on the backend `main` branch.
- Blocks: Profile edit, avatar upload and the fines explanation on mobile.

**Theme persistence:**
- Problem: The theme choice resets on app restart.
- Blocks: Consistent appearance across launches.

## Test Coverage Gaps

**Repository and network layer:**
- What's not tested: `LibraryRepository` (1392 lines), `LibraryApi` and the Retrofit mapping have no tests beyond DTO parsing. `docs/wiki/build-and-testing.md` and `docs/wiki/known-gaps.md` state that the repository and mapping logic are untested.
- Files: `app/src/main/java/data/LibraryRepository.kt`, `app/src/main/java/network/LibraryApi.kt`, `app/src/main/java/network/ApiClient.kt`
- Risk: Refresh ordering, logout clearing and error mapping can regress unnoticed.
- Priority: High

**Instrumented and UI tests:**
- What's not tested: There are no instrumented tests. The `androidTest` dependencies are declared but unused. Compose screens are verified only through previews and the QA evidence in `docs/qa/2026-10-20/`.
- Files: `app/src/androidTest/` (directory only), `docs/qa/2026-10-20/`
- Risk: Navigation, process-death restore (`rememberSaveable` challenge state) and session-end routing are not exercised automatically.
- Priority: High

**Session restore and idle tracking end-to-end:**
- What's not tested: `SessionActivityTrackerTest` covers the pure logic. Restore on launch (`restoreSession()` with `/auth/me` and `/auth/activity`) and the foreground idle check are not covered together.
- Files: `app/src/main/java/session/SessionActivityTracker.kt`, `app/src/main/java/data/LibraryRepository.kt`
- Risk: A regression could silently keep an expired session or sign out a valid one.
- Priority: Medium

**Logout and data clearing:**
- What's not tested: No test verifies that logout and `onServerSessionEnded` clear every in-memory list and the cart.
- Files: `app/src/main/java/data/LibraryRepository.kt`
- Risk: Data from one account visible to another after sign-out.
- Priority: High

**Sign-in request contract:**
- What's not tested: The request body sent by `LibraryRepository.login` against the live API (see the `portal` versus `login_as` mismatch above).
- Files: `app/src/main/java/data/LibraryRepository.kt`, `app/src/main/java/network/dto/AuthDtos.kt`
- Risk: Sign-in breaks silently if the server contract changes.
- Priority: High

---

*Concerns audit: 2026-11-12*
