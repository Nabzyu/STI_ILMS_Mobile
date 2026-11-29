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

Unit tests only (`app/src/test/java/com/example/stismartlib/`):
- `ApiConfigTest` — base URL ends with `/` and equals the hosted web API.
- `UserTypeTest` — server-role mapping, including admin and staff aliases and null.
- `LoginRulesTest` — school ID rule, 6-digit code check and new-password rule.
- `LoginFlowTest` — parsing `/auth/login` responses: emailed-code challenge vs token, broken payloads.
- `SessionErrorsTest` — which codes end a session, 401 handling, sign-in error copy.
- `LoginChallengeSaverTest` — the code step survives rotation; nothing else is saved.
- `SessionActivityTrackerTest` — 10-minute idle limit and 30-second ping throttle.

The repositories are covered by `LogoutClearsStateTest`, `RefreshStudentDataTest`, `SignOutRevokeTest`, `SessionEndMappingTest`, `UnsupportedAccountTest`, `CartFlowTest`, `ProfileSaveTest`, `PrintingGuardsTest` and `LibraryRepositoryFacadeTest`, all on the `routedLibraryApi` stub; there is still no MockWebServer or Robolectric in the project.

No instrumented tests exist, though the Espresso / Compose UI test dependencies are declared.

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
