---
phase: 05-theme-top-bar-and-ui-tests
verified: 2026-12-09T00:00:00Z
status: human_needed
score: 3/3 must-haves verified (1 with a pending end-to-end human check)
covered_files:
  - ".planning/phases/05-theme-top-bar-and-ui-tests/05-01-PLAN.md"
  - ".planning/phases/05-theme-top-bar-and-ui-tests/05-01-SUMMARY.md"
  - ".planning/phases/05-theme-top-bar-and-ui-tests/05-02-PLAN.md"
  - ".planning/phases/05-theme-top-bar-and-ui-tests/05-02-SUMMARY.md"
  - "app/build.gradle.kts"
  - "app/src/androidTest/java/com/example/stismartlib/FakeLibraryServer.kt"
  - "app/src/androidTest/java/com/example/stismartlib/SignInAndSessionEndTest.kt"
  - "app/src/androidTest/java/com/example/stismartlib/ThemePrefsTest.kt"
  - "app/src/main/java/auth/LoginScreen.kt"
  - "app/src/main/java/com/example/stismartlib/ui/theme/ThemeMode.kt"
  - "app/src/test/java/com/example/stismartlib/ThemeModeTest.kt"
  - "gradle/libs.versions.toml"
covered_digest: "v4:sha256:9f79cb440c117166b0939fa85bafa78bb722eabffd24b3bf23e32bc1fa295b29"
behavior_unverified: 0
overrides_applied: 0
human_verification:
  - test: "Sign in as Ethan's dedicated test account, open the drawer, toggle the theme to Dark (and again to Light), force-stop the app, reopen it."
    expected: "The sign-in/dashboard screens show the last chosen theme from the first frame. A saved Dark on a light phone (or Light on a dark phone) wins; only the launch splash may follow the system setting (D-04 amendment)."
    why_human: "Needs a real signed-in session and a real process restart through the actual drawer toggle. Automated tests cover the save path, the read-back, and the dark rendering after session end, but not drawer tap -> process death -> relaunch end to end. Planned end-of-phase UAT item from 05-01."
---

# Phase 5: Theme, Top Bar and UI Tests Verification Report

**Phase Goal:** The theme and top bar behave the way students expect, and automated UI tests guard sign-in and session-end routing on the final screens.
**Verified:** 2026-12-09
**Status:** human_needed
**Re-verification:** No, initial verification
**Judged tree:** committed HEAD f7e8c0d. Ethan's uncommitted edits (LoginScreen.kt, DashboardScreen.kt, Theme.kt and others) are noted, not judged. Source was read with `git show HEAD:`; unit tests ran against the working tree (the build was UP-TO-DATE) and the connected result XML is from the earlier executor run, not re-run here.

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | SC1 / CLN-05: light or dark choice survives closing and reopening the app | VERIFIED (end-to-end restart pending human) | `ThemeMode.kt` at HEAD: `ThemePrefs` writes `smartlib_theme`/`theme_mode` via `apply()`; `ThemeController.themeMode` setter calls `onChange` only on real change; `rememberThemeController()` builds the controller from `ThemePrefs(context).get()` inside `remember`, so the saved mode is the starting mode, read before the first Compose frame in `MainActivity` (line 61 uses `rememberThemeController()`, line 65 `isAppDarkTheme()`). `fromStorage` maps null/blank/unknown to SYSTEM (D-01). Drawer toggle unchanged, Light <-> Dark (D-03, `DashboardScreen.kt` line 333). Instrumented `ThemePrefsTest` (4/4 on Pixel_5) proves fresh-instance read, missing file -> System, saved mode is the controller's start mode, and a controller change reaches `shared_prefs/smartlib_theme.xml` on disk. `ThemeModeTest` runs in the 420-test unit suite. |
| 2 | SC2 / CLN-06: top bar no longer shows Messages and Notifications as two icons opening the same screen | VERIFIED | `DashboardScreen.kt` at HEAD top bar has Search, one Notifications `HeaderIconButton` (line 470) and "My profile"; `git grep "Messages"` over `app/src/main` finds no Messages top-bar item (only unrelated `Lucide.Mail` icons in the login code step and profile fields). Guard test `topBarHasOneNotificationsAndNoMessages` passed (connected XML): exactly 1 node with click label "Notifications", 0 with click label, content description or text "Messages". |
| 3 | SC3 / TEST-05: instrumented Compose tests run on the emulator against a fake API, sign in to the dashboard, route a server session end back to sign-in, and pass | VERIFIED | `FakeLibraryServer.kt` (MockWebServer, `androidTestImplementation(libs.mockwebserver)`, version tied to the `okhttp` ref in `libs.versions.toml`) answers sign-in 200 and, when `expireSession` is set, 401 `SESSION_EXPIRED`; it installs the app's own interceptors via the existing internal `ApiClient.apiOverride` seam. `signInReachesDashboard` asserts the stored token, authenticated session and school id. `sessionEndReturnsToSignIn` asserts the "Your session has ended. Please sign in again." banner, null token/session, default `LibrarySession()`, the sign-in screen still dark (luminance < 0.5) and the saved theme still DARK afterwards (D-02). Result XML `app/build/outputs/androidTest-results/connected/TEST-Pixel_5(AVD) - 16-_app-.xml`: tests=7 failures=0 errors=0 skipped=0, exit code 0 (ThemePrefsTest 4, SignInAndSessionEndTest 3). Relied on the existing result file; no emulator was started and nothing was re-run. |
| 4 | D-04 (as amended): saved mode applies from the app's first composed frame; splash may follow the system | VERIFIED | Prefs read synchronously in `remember` at first composition; `known-gaps.md` line 21 records the accepted splash/window limit. `sessionEndReturnsToSignIn` pre-seeds DARK and checks the dashboard toggle reads "Switch to light mode" and the sign-in screen is dark. Executors' screenshot luminance dark 0.088 / light 0.937 was reported but not re-checked here. |
| 5 | D-02: theme is a device setting, not cleared on sign-out or session end; nothing account-related in the file | VERIFIED | `git grep smartlib_theme HEAD -- app/src/main` hits only `ThemeMode.kt:51`; the file stores only the mode word. Session-end test asserts the mode survives. |
| 6 | D-08: no test hook changes the release base URL | VERIFIED | `ApiClient.apiOverride` is a pre-existing internal test seam ("production code never sets it"); `app/build.gradle.kts` still sets release `API_BASE_URL` to the production URL constant, and the optional `local.properties` override feeds debug builds only. |
| 7 | D-12: sign-in coroutine runs on `Dispatchers.Main.immediate`, only that hunk committed | VERIFIED | Commit e312bfa diff of `LoginScreen.kt` is exactly the import plus `rememberCoroutineScope { Dispatchers.Main.immediate }` with a one-line why comment. Ethan's other uncommitted LoginScreen edits are not in the commit. |
| 8 | Unit suites stay green with at least 420 tests | VERIFIED | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest` BUILD SUCCESSFUL (tasks UP-TO-DATE, so executed earlier against the working tree). Result XML sums: debug 420 tests, 0 failures, 0 errors, 0 skipped; release 420 tests, 0 failures, 0 errors, 0 skipped. |

**Score:** 3/3 roadmap success criteria verified; 0 failed; the end-to-end drawer-toggle-then-restart path is a human item.

### Requirements Coverage

| Requirement | Source Plan | Status | Evidence |
|-------------|-------------|--------|----------|
| CLN-05 | 05-01 | SATISFIED (human UAT pending for full restart flow) | Truths 1, 4, 5 |
| CLN-06 | 05-02 | SATISFIED | Truth 2 (already fixed in code per D-05; guard test added per D-06) |
| TEST-05 | 05-02 | SATISFIED | Truth 3, 6, 7 |

All three IDs appear in REQUIREMENTS.md (lines 33, 41, 42; traceability table lines 155, 160, 161 map them to Phase 5). No orphaned Phase 5 requirements.

### Prohibitions (CLN-05, judgment tier)

| Prohibition | Verdict |
|-------------|---------|
| No account data in the theme prefs file | Judge verdict (non-authoritative): holds. Only the mode word is written. Flagged for human review per the soft-gate, no contrary evidence found. |
| No clearing of saved theme on sign-out / session end | Judge verdict (non-authoritative): holds; single writer file, and the session-end test asserts DARK survives. Flagged for human review. |

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| (none) | | TBD/FIXME/XXX scan over the phase's theme and androidTest files and ThemeModeTest | | Clean |

### Warnings (non-blocking)

- Known deviation: the CLN-06 Notifications count matches on click label only, because the drawer row's icon also carries content description "Notifications". The test still passes and still catches a second Notifications click target or any Messages node; it would not catch a second top-bar icon that is merely labelled differently. Accepted.
- The theme toggle's drawer-tap path is exercised only by the human check below; automated coverage sets the preference directly.
- Several phase-covered paths (`LoginScreen.kt`, Theme files, `DashboardScreen.kt`) have Ethan's unrelated uncommitted edits in the working tree; the fingerprint was computed from the working tree and so may include them. HEAD content was what was judged.

### Human Verification Required

1. **Drawer toggle then app restart**
   **Test:** Signed in as Ethan's dedicated test account, toggle the theme in the drawer, force-stop the app, reopen.
   **Expected:** The app shows the chosen theme from its first frame (splash may follow system).
   **Why human:** Needs a real session and real process death; no credentials may be typed by tooling.

### Gaps Summary

No gaps. All three roadmap success criteria and the CONTEXT decisions (D-01 to D-12, including the D-04 amendment) are met in committed code, and the connected result file shows 7/7 passing. The status is human_needed only because the planned end-of-phase UAT item (drawer toggle, then restart, signed in) is still open.

---

_Verified: 2026-12-09_
_Verifier: Claude (gsd-verifier)_
