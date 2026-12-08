# Phase 5: Theme, Top Bar and UI Tests - Context

**Gathered:** 2026-12-08
**Status:** Ready for planning

<domain>
## Phase Boundary

Three things, and nothing new beyond them (CLN-05, CLN-06, TEST-05):
1. The student's theme choice survives closing and reopening the app.
2. The top bar never shows Messages and Notifications as two icons that open the same screen with the same count.
3. Instrumented Compose tests run on the emulator against a fake API: sign in reaches the dashboard, and a server session end routes back to sign-in. They pass.

</domain>

<decisions>
## Implementation Decisions

### Theme choice (CLN-05)
- **D-01:** Keep all three modes, Light, Dark and System. A fresh install starts on System, as today.
- **D-02:** Persist the chosen mode on the device in plain SharedPreferences, following the existing `CatalogViewPrefs` pattern (`app/src/main/java/dashboard/components/CatalogViewPrefs.kt`). It is a device setting, not account data, so it is not encrypted and is NOT cleared on sign-out or session end (it must stay out of the logout clearing that `LogoutClearsStateTest` guards).
- **D-03:** The drawer toggle keeps its current behaviour (Light ↔ Dark, `DashboardScreen.kt` around line 332). No new settings screen and no new way to pick System.
- **D-04:** The saved mode is applied before the first frame, so a student who chose Dark does not see a Light flash on launch (the theme is read in `MainActivity` via `rememberThemeController()`).
  - **D-04 amendment (Ethan, 2026-12-08, at plan review):** the launch splash and window background may follow the phone's system setting; that is an accepted, recorded limit. D-04 covers the app's own Compose content: from its first composed frame it shows the saved mode, with no Light frame before the dashboard or sign-in screen.

### Top bar (CLN-06)
- **D-05:** CLN-06 is treated as already fixed in code: today's dashboard top bar (`DashboardScreen.kt` ~440-500) shows Search, one Notifications bell with the unread badge, and the profile button, with no Messages icon. No UI change in this phase.
- **D-06:** Close CLN-06 with a guard: an instrumented test asserts the dashboard top bar has exactly one Notifications button and no Messages button, so the duplicate cannot come back.

### Fake API for UI tests (TEST-05)
- **D-07:** Use OkHttp MockWebServer (test-only, `androidTestImplementation`, version matched to OkHttp 4.12.0 via the version catalog). The tests go through the app's real Retrofit/OkHttp stack, auth interceptor and `ApiClient` session-end handling, which is what the session-end test must prove.
- **D-08:** The app must be pointed at the MockWebServer URL for instrumented runs only. Production and release builds keep the production base URL; no test hook may change the release base URL. Cleartext to `127.0.0.1`/`localhost` is already allowed by `network_security_config.xml`.
- **D-09:** Tests use made-up test data only: no production calls, no real accounts or credentials, no student personal data.

### Flows covered (TEST-05)
- **D-10:** Exactly the roadmap flows plus the top-bar guard:
  - Sign in: the fake server accepts the password with no new-device code step, and the app reaches the dashboard.
  - Session end: a request answered with a session-ending code (for example `SESSION_EXPIRED`) returns the app to sign-in with account data cleared.
  - Top bar: the D-06 assertion.
- **D-11:** Tests run locally on the camera-less Pixel_5 AVD (`-camera-back none -camera-front none -no-snapshot`) with `./gradlew :app:connectedDebugAndroidTest`. No CI in this phase.

### Sign-in dispatcher (TEST-05)
- **D-12 (Ethan, 2026-12-08, at plan review):** the sign-in coroutine in `LoginScreen.kt` runs on `Dispatchers.Main.immediate`. Production behaviour is unchanged; Compose UI tests need it because they resume on an IO thread (05-RESEARCH Pitfall 1). Commit only this hunk; Ethan's uncommitted edits in the file stay unstaged.

### Claude's Discretion
- How the base URL is swapped for instrumented runs (test runner argument, debug-only override, or a test application), as long as D-08 holds.
- How Firebase/FCM (Phase 10) is kept from interfering with instrumented runs.
- Exact preference file and key names, and whether the save happens in `ThemeController` or at its call site.
- Test file names and structure under `app/src/androidTest/java/com/example/stismartlib/`.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Scope and requirements
- `.planning/ROADMAP.md` (Phase 5 section) — goal and the three success criteria
- `.planning/REQUIREMENTS.md` — CLN-05, CLN-06, TEST-05

### Project conventions
- `.claude/CLAUDE.md` — stack, conventions, constraints (minSdk 26, no secrets, tests stay green)
- `.planning/codebase/TESTING.md` — current test setup
- `docs/wiki/build-and-testing.md` — build and test commands
- `docs/wiki/authentication-and-session.md` — sign-in and session-end flow the tests drive
- `docs/wiki/networking-and-api.md` — base URL and ApiClient behaviour
- `docs/wiki/ui-design-system.md` — theme tokens

### Prior phase decisions that apply
- `.planning/phases/04-dead-code-removal-and-repository-split/04-CONTEXT.md` — repository split and the facade the tests sit behind

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `ThemeMode` / `ThemeController` / `rememberThemeController()` in `app/src/main/java/com/example/stismartlib/ui/theme/ThemeMode.kt`: the mode is held only in `rememberSaveable`, which is why it is lost on restart.
- `CatalogViewPrefs`: the existing SharedPreferences pattern for device-level UI preferences.
- `ElmsCountBadge`, `HeaderIconButton` (contentDescription "Notifications"): stable test hooks for D-06.
- Unit-test fakes such as `routedLibraryApi` (used in `app/src/test/.../CartFlowTest.kt`) show the canned server payloads; useful when writing MockWebServer responses.

### Established Patterns
- `ApiConfig.baseUrl` comes from `BuildConfig.API_BASE_URL`, and `ApiClient` builds Retrofit with it (`network/ApiClient.kt` ~line 93).
- Session end: `ApiClient` clears the token and fires `onSessionEnded` (~lines 124-137), and the repository routes back to sign-in.
- Compose UI test dependencies (`ui-test-junit4`, `ui-test-manifest`) are already declared; `app/src/androidTest/` holds no tests yet.

### Integration Points
- `MainActivity` (theme provider, start-route selection), `DashboardScreen` (top bar, drawer theme toggle), `STIOrmocLibraryApp` (ApiClient and repository setup the tests must reach).

</code_context>

<specifics>
## Specific Ideas

None beyond the decisions: Ethan accepted the recommended smallest version for all four areas.

</specifics>

<deferred>
## Deferred Ideas

- Instrumented tests for the new-device code step, staff refusal and the 30-day refresh path. A later test phase.
- Running instrumented tests in CI.

</deferred>

---

*Phase: 05-theme-top-bar-and-ui-tests*
*Context gathered: 2026-12-08*
