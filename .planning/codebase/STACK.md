---
last_mapped_commit: 3bf96e22ddd56b4d036ddb42c10a1bc5d3353356
last_mapped_at: 2026-12-09
---
# Technology Stack

**Analysis Date:** 2026-12-09

## Languages

**Primary:**
- Kotlin 2.0.21 - all app code under `app/src/main/java/` (packages `auth`, `dashboard`, `data`, `network`, `session`, `push`, `navigation`, `ui`, `components`, `com/example/stismartlib`). Version pinned in `gradle/libs.versions.toml` (`kotlin`).

**Secondary:**
- XML - manifest and resources: `app/src/main/AndroidManifest.xml`, `app/src/main/res/`, `app/src/main/res/xml/network_security_config.xml`, `file_paths.xml`, `data_extraction_rules.xml`, `backup_rules.xml`.
- Kotlin DSL - Gradle scripts: `build.gradle.kts`, `settings.gradle.kts`, `app/build.gradle.kts`.
- Markdown - project docs in `docs/` (`docs/wiki/*.md`, `docs/plans/`, `docs/bugs/`, `docs/qa/`).

## Runtime

**Environment:**
- Android application, single module `:app` (`settings.gradle.kts`, `include(":app")`).
- `minSdk` 26, `targetSdk` 36, `compileSdk` 36 (`app/build.gradle.kts`, `defaultConfig`).
- `applicationId` and `namespace`: `com.example.stismartlib`.
- Source and target compatibility: Java 11 (`compileOptions` in `app/build.gradle.kts`).
- `versionCode` 1, `versionName` "1.0".

**Package Manager:**
- Gradle 9.9.0 via wrapper (`gradle/wrapper/gradle-wrapper.properties`, `distributionUrl` gradle-9.9.0-bin.zip).
- Android Gradle Plugin 9.0.1 (`gradle/libs.versions.toml`, `agp`).
- Version catalog: `gradle/libs.versions.toml` - all dependency versions pinned here.
- Repositories: `google()` and `mavenCentral()` in `settings.gradle.kts`.
- Lockfile: Not detected (no dependency locking configured).

## Frameworks

**Core:**
- Jetpack Compose - UI toolkit via Compose BOM `androidx.compose:compose-bom` 2024.09.00. Modules: `ui`, `ui-graphics`, `runtime`, `runtime-saveable`, `ui-tooling-preview`. Compose compiler via Kotlin plugin `org.jetbrains.kotlin.plugin.compose`.
- Material 3 - `androidx.compose.material3:material3` (BOM-managed) plus `androidx.compose.material:material-icons-extended` (declared directly in `app/build.gradle.kts`, no version ref).
- Navigation Compose 2.8.9 - `androidx.navigation:navigation-compose`; routes in `app/src/main/java/navigation/Screen.kt`.
- Activity Compose 1.13.0 and Activity KTX 1.9.3 - `setContent`, `ActivityResultContracts` (profile photo picker).
- Lifecycle runtime KTX and LiveData KTX 2.6.1.
- Core SplashScreen 1.0.1 - `androidx.core:core-splashscreen`; splash in `app/src/main/java/ui/splash/`.
- AndroidX Core KTX 1.17.0.
- Firebase Cloud Messaging - `com.google.firebase:firebase-messaging` via `firebase-bom` 35.2.0 (`gradle/libs.versions.toml`). Push service in `app/src/main/java/push/LibraryMessagingService.kt`, client in `app/src/main/java/push/PushClient.kt`.
- `com.google.android.gms:play-services-base` 18.9.0 - declared directly because `GoogleApiAvailability` is needed at compile time.

**Testing:**
- JUnit 4.13.2 - unit tests in `app/src/test/java/`.
- AndroidX Test JUnit 1.3.0 and Espresso Core 3.7.0 - instrumentation tests in `app/src/androidTest/java/`.
- Compose UI test: `androidx.compose.ui:ui-test-junit4` and `ui-test-manifest` (BOM-managed).
- OkHttp `mockwebserver` 4.12.0 - instrumentation test HTTP mocks (`androidTestImplementation`).
- Test runner: `androidx.test.runner.AndroidJUnitRunner`.
- No Robolectric, MockK or Turbine declared.

**Build/Dev:**
- Android Gradle Plugin 9.0.1 (`com.android.application`).
- Kotlin Compose compiler plugin 2.0.21.
- Google services plugin 4.6.0 (`com.google.gms.google-services`), applied only when `google-services.json` exists at the project root (`app/build.gradle.kts`). The file is git-ignored and absent in the working tree, so the Firebase code path is off in this checkout.
- ProGuard/R8 config: `app/proguard-rules.pro`. Release build has `isMinifyEnabled = false` and uses `proguard-android-optimize.txt`.
- `buildConfig = true` generates `BuildConfig` fields (`API_BASE_URL`, `PUSH_DEBUG_AVAILABLE`).

## Key Dependencies

**Critical:**
- `com.squareup.retrofit2:retrofit` 2.11.0 and `converter-gson` 2.11.0 - HTTP API client. Interfaces in `app/src/main/java/network/LibraryApi.kt` and `network/FloorPlanApi.kt`; built in `network/ApiClient.kt`.
- `com.squareup.okhttp3:okhttp` 4.12.0 and `logging-interceptor` 4.12.0 - transport. Auth header in `authInterceptor`, token refresh in `network/RefreshInterceptor.kt`, BASIC logging only in debug (`network/ApiClient.kt`). Connect and read timeouts 30 s.
- Gson (transitive via `converter-gson`) - JSON (de)serialization. DTOs in `app/src/main/java/network/dto/` (`AuthDtos.kt`, `ClearanceDtos.kt`, `FloorPlanDtos.kt`, `LibraryDtos.kt`, `PrintingDtos.kt`, `ProfileDtos.kt`, `PushPhoneDtos.kt`).
- `org.jetbrains.kotlinx:kotlinx-coroutines-android` 1.9.0 - async work and repository suspend functions.
- `androidx.security:security-crypto` 1.1.0 - `EncryptedSharedPreferences` and `MasterKey` for the session in `app/src/main/java/session/SessionStore.kt`.
- `io.coil-kt:coil-compose` 2.7.0 and `coil-svg` 2.7.0 - image loading and SVG decoding.
- `com.composables:icons-lucide-cmp` 2.2.1 - Lucide icons used across `auth/` and `dashboard/` screens.

**Infrastructure:**
- `androidx.core:core-ktx` and `androidx.activity:activity-ktx` - platform helpers, including `FileProvider` (declared in the manifest with `res/xml/file_paths.xml`) used for sharing PDFs (`app/src/main/java/ui/files/PdfShare.kt`).
- Android Photo Picker (`ActivityResultContracts.PickVisualMedia`) for avatar selection in `app/src/main/java/dashboard/account/ProfileScreen.kt`. No runtime camera permission needed.
- Camera and barcode libraries are no longer declared: `androidx.camera` and `com.google.mlkit:barcode-scanning` do not appear in `gradle/libs.versions.toml` or `app/build.gradle.kts`. The `CAMERA` permission is also absent from `app/src/main/AndroidManifest.xml`.

## Configuration

**Environment:**
- No `.env` files or runtime environment-variable loader. Configuration is compile-time through Gradle.
- Production base URL: `prodApiBaseUrl` = `https://sti-ormoc-smart-library.vercel.app/` in `app/build.gradle.kts`, used for `release` and `debug` `API_BASE_URL`.
- Debug builds may override the base URL with `api.baseUrl` in the git-ignored `local.properties`. The value must be `https://`, or `http://` only for `10.0.2.2`, `localhost` or `127.0.0.1`. Validated in `app/build.gradle.kts` (`debugApiBaseUrl()`).
- Runtime base URL is read through `app/src/main/java/network/ApiConfig.kt` (`normalizeBaseUrl`, trailing slash enforced).
- Push debug flag: `-Ppush.debugAvailable=true` sets `PUSH_DEBUG_AVAILABLE` on debug builds only.
- Session secrets (bearer token, refresh state, account id, school id, role) live in encrypted SharedPreferences `smartlib_session` (`session/SessionStore.kt`). If the encrypted store cannot be opened, the session is kept in memory only (`InMemorySessionStorage`), not in plain preferences.
- Cleartext HTTP is blocked by default. Allowed for `10.0.2.2`, `localhost` and `127.0.0.1` (`app/src/main/res/xml/network_security_config.xml`).
- Backup: `allowBackup="true"`; rules in `app/src/main/res/xml/backup_rules.xml` and `data_extraction_rules.xml`.
- Git ignores `/local.properties`, `/build`, `.gradle`, `.idea/caches`, `graphify-out/` and `google-services.json` (`.gitignore`).

**Build:**
- `build.gradle.kts` (root): plugins `android.application` and `kotlin.compose` with `apply false`.
- `settings.gradle.kts`: project name and repository configuration.
- `app/build.gradle.kts`: SDK levels, build types, BuildConfig fields, `androidComponents` variant hooks, dependencies.
- `gradle/libs.versions.toml`: version catalog.
- `gradle.properties`: JVM and daemon settings (`-Xmx4g`, parallel, daemon, configure-on-demand).
- `gradle/wrapper/gradle-wrapper.properties`: Gradle 9.9.0 distribution.
- `app/proguard-rules.pro`: R8 rules (minify disabled in release).

## Platform Requirements

**Development:**
- Android Studio with AGP 9.0.1 support. JDK capable of Java 11 source and target.
- Gradle wrapper (`gradlew`, `gradlew.bat`) provides Gradle 9.9.0.
- Android SDK with platform 36 installed; `local.properties` with `sdk.dir` (git-ignored).
- Build and test steps: `docs/wiki/build-and-testing.md`.

**Production:**
- Distributed as an Android APK or AAB, `applicationId` `com.example.stismartlib`, `versionCode` 1.
- Runs on Android 8.0 (API 26) and later.
- Talks to the hosted backend over HTTPS at `https://sti-ormoc-smart-library.vercel.app/` (see `.planning/codebase/INTEGRATIONS.md`).
- Scope: student and faculty only. Staff screens were removed from the app.

---

*Stack analysis: 2026-12-09*
