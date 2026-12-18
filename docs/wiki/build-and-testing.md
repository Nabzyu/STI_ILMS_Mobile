---
title: Build and testing
tags: [build, testing]
---

# Build and testing

Back to [index](README.md).

## Build

- Gradle Kotlin DSL with a version catalog (`gradle/libs.versions.toml`). Single module `:app`.
- AGP 9.0.1, Kotlin 2.0.21 with the Compose compiler plugin, Compose BOM 2024.09.00.
- `compileSdk`/`targetSdk` 36, `minSdk` 26, Java 11.
- `buildConfig = true` for `API_BASE_URL` (see [Networking and API](networking-and-api.md#base-url)). Debug builds can read an optional `api.baseUrl` from the git-ignored `local.properties`; release is always production.
- Release host unit tests are enabled in `app/build.gradle.kts`; run `./gradlew :app:testReleaseUnitTest --tests "com.example.stismartlib.ApiConfigTest"` to check that release targets production.
- Release: `isMinifyEnabled = false`; no signing config in the repo.

```bash
./gradlew :app:assembleDebug
```

```bash
./gradlew :app:testDebugUnitTest
```

## Main dependencies

| Area | Library |
|---|---|
| UI | Compose UI / Material 3, material-icons-extended, Lucide icons |
| Navigation | navigation-compose 2.8.9 |
| Startup | core-splashscreen |
| Network | Retrofit 2.11 + Gson converter, OkHttp 4.12 + logging interceptor |
| Async | kotlinx-coroutines-android 1.9 |
| Storage | androidx.security:security-crypto 1.1.0 (stable; deprecated upstream, replacement deferred) |

## Permissions

`INTERNET` only. The manifest declares no camera permission or hardware feature, so the app installs on devices without a camera.

## Tests

Unit tests (`app/src/test/java/com/example/stismartlib/`, run on the JVM):
- `ApiConfigTest` — base URL ends with `/` and equals the hosted web API.
- `UserTypeTest` — server-role mapping, including admin and staff aliases and null.
- `LoginRulesTest` — school ID rule, 6-digit code check and new-password rule.
- `LoginFlowTest` — parsing `/auth/login` responses: emailed-code challenge vs token, broken payloads.
- `SessionErrorsTest` — which codes end a session, 401 handling, sign-in error copy.
- `LoginChallengeSaverTest` — the code step survives rotation; nothing else is saved.
- `SessionActivityTrackerTest` — 10-minute idle limit and 30-second ping throttle.
- `ThemeModeTest` — theme storage words, System fallback for missing or unknown values, and that the controller saves each change.

The repositories are covered by `LogoutClearsStateTest`, `RefreshStudentDataTest`, `SignOutRevokeTest`, `SessionEndMappingTest`, `UnsupportedAccountTest`, `CartFlowTest`, `ProfileSaveTest`, `PrintingGuardsTest` and `LibraryRepositoryFacadeTest`, all on the `routedLibraryApi` stub; the instrumented tests below use MockWebServer instead. There is no Robolectric in the project.

### Instrumented tests

Location: `app/src/androidTest/java/com/example/stismartlib/`. They run on an emulator or device, not on the JVM.

- `ThemePrefsTest` — the real-device save path for the theme: prefs round trip, a controller change reaching disk, and the saved mode as the controller's starting mode.
- `SignInAndSessionEndTest` — drives the real app against a fake API:
  - `signInReachesDashboard`: signing in as the made-up account lands on the dashboard; the stored token and the repository session match.
  - `sessionEndReturnsToSignIn`: with Dark saved, a 401 `SESSION_EXPIRED` reply returns the app to the sign-in screen with its "session has ended" message, stored token and session cleared, identity reset, the screen still dark and the saved theme kept. It also proves the auth interceptor ran, because a session only ends when the failing request carried the stored token.
  - `topBarHasOneNotificationsAndNoMessages`: the dashboard top bar has exactly one Notifications button and no Messages button (guards CLN-06).
- `FakeLibraryServer` — a JUnit rule holding a MockWebServer (4.12.0, same version as the app's OkHttp, `androidTestImplementation` only). It is wired through the internal `ApiClient.apiOverride` seam with the app's own interceptors, so requests travel through the real Retrofit/OkHttp stack while release code and the release base URL stay untouched.

Run them with the camera-less AVD:

```bash
# start the emulator in the background, then wait for sys.boot_completed = 1
$LOCALAPPDATA/Android/Sdk/emulator/emulator.exe -avd Pixel_5 -camera-back none -camera-front none -no-snapshot
MSYS_NO_PATHCONV=1 $LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe shell getprop sys.boot_completed

./gradlew :app:connectedDebugAndroidTest --console=plain
# one test
./gradlew :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.stismartlib.SignInAndSessionEndTest#signInReachesDashboard" --console=plain
```

Results are written to `app/build/outputs/androidTest-results/connected/debug/`. The connected task uninstalls the app afterwards.

Rules for these tests:
- Made-up data only (`TEST0001`, `Test Student`, `test-token`, `test-password`). Never the production API, a real account or student data.
- Teardown signs out while the fake server is still wired, then clears the override, then shuts the server down. Clearing the override first would send the sign-out revoke to production.
- The floor plan and cover images still use the production host, so a new flow must not open them without extending the seam.
- Not covered yet: the new-device code step, staff refusal and the 30-day refresh path.

## Device checks against production

- Device checks that sign in run against the production API, so they use a dedicated test account only, never a real student or staff account. A person signs in, not a script.
- After the check, clear the session: sign out through the app (this revokes the server session), then run `adb shell pm clear com.example.stismartlib` on every emulator used (see the end-of-run step in `.claude/skills/android-visual-verification/SKILL.md`).
- Notes and docs record pass or fail and counts only: no logcat lines, UI dumps, URLs, IDs, names, emails, codes, tokens or device serials.

## Visual verification

UI changes are checked by rendering previews on an emulator through `PreviewActivity`; see `.claude/skills/android-visual-verification/SKILL.md` and [UI and design system](ui-design-system.md#previews).

## Firebase (phone push)

Phone push needs the Firebase client file `app/google-services.json`. Download it from the Firebase console (Project settings, Your apps, package `com.example.stismartlib`) and save it in `app/`. It is git-ignored (`app/.gitignore`) and never committed, because this repo is public. Without the file the app still builds and runs; the `google-services` plugin is applied only when the file exists, and push stays hidden. The Firebase service-account key (used by the server to send) never goes in this repo.

### Push demo mode (before the server is deployed)

Until the server's phone push (StiOrmocLibrary PR #48) is live, `scripts/push-demo.mjs` sends a real push straight through Firebase to the app on a connected emulator or phone, with the same data-only `{type, count}` message the server will send.

1. Install the debug build that shows the push UI: `./gradlew :app:installDebug "-Ppush.debugAvailable=true"` (keep the quotes: PowerShell otherwise splits the flag at the dot)
2. Sign in, then turn push on once (dashboard card or Profile > Phone notifications). The "not available" banner is expected: production has no push routes yet.
3. Send, with the service-account key kept outside every repo:
   `node scripts/push-demo.mjs --key <path-to-key.json> --type reservation_ready`
   Types: `announcement`, `reservation_ready`, `due_soon`, `overdue`, `fine`, `clearance`, `print_ready`, `updates` (with `--count 2..999` for a combined push).

It prints only the FCM status. The app drops a push while signed out, and each channel (Reminders, Announcements) shows one current notification, so a newer reminder replaces the older one.
