---
last_mapped_commit: 652dd7853d4572014f4b658d4b2f685cfb317a54
last_mapped_at: 2026-11-12
---
<!-- refreshed: 2026-11-12 -->
# Technology Stack

**Analysis Date:** 2026-11-12

## Languages

**Primary:**
- Kotlin 2.0.21 (`gradle/libs.versions.toml`, `[versions] kotlin`) - all app code under `app/src/main/java/` (packages `auth`, `dashboard`, `data`, `network`, `session`, `navigation`, `ui`, `components`, `com/example/stismartlib`)

**Secondary:**
- XML - Android manifest, resources and themes under `app/src/main/AndroidManifest.xml` and `app/src/main/res/`, including `app/src/main/res/xml/network_security_config.xml`, `file_paths.xml`, `data_extraction_rules.xml`, `backup_rules.xml`
- Kotlin DSL - Gradle build scripts `build.gradle.kts`, `settings.gradle.kts`, `app/build.gradle.kts`
- Markdown - project documentation in `docs/` (`docs/wiki/*.md`, `docs/plans/`, `docs/bugs/`, `docs/qa/`)

## Runtime

**Environment:**
- Android application, single module `:app` (`settings.gradle.kts`, `include(":app")`)
- `minSdk` 26, `targetSdk` 36, `compileSdk` 36 (`app/build.gradle.kts`, `defaultConfig`)
- `applicationId` / `namespace`: `com.example.stismartlib`
- Bytecode/source level: Java 11 (`compileOptions` in `app/build.gradle.kts`); Kotlin JVM target follows AGP defaults
- `versionCode` 1, `versionName` "1.0"

**Package Manager:**
- Gradle 9.1.0 via wrapper (`gradle/wrapper/gradle-wrapper.properties`, `distributionUrl` for gradle-9.1.0-bin.zip, `validateDistributionUrl=true`)
- Android Gradle Plugin 9.0.1 (`libs.versions.toml`, `[versions] agp`)
- Version catalog: `gradle/libs.versions.toml` (all dependency versions pinned here)
- Repositories: `google()` and `mavenCentral()` in `settings.gradle.kts` (`dependencyResolutionManagement`, `FAIL_ON_PROJECT_REPOS`); `gradlePluginPortal()` for plugins
- Lockfile: Not detected (no `gradle.lockfile` or dependency-locking config)
- Gradle properties (`gradle.properties`): `-Xmx4g -XX:MaxMetaspaceSize=512m`, `org.gradle.parallel=true`, `org.gradle.daemon=true`, `org.gradle.configureondemand=true`
- `local.properties` is present locally (SDK location, git-ignored); its contents are not recorded here

## Frameworks

**Core:**
- Jetpack Compose (UI toolkit) - via Compose BOM `androidx.compose:compose-bom` 2024.09.00; modules `ui`, `ui-graphics`, `runtime`, `runtime-saveable`, `ui-tooling-preview`. Compose compiler applied through the Kotlin plugin `org.jetbrains.kotlin.plugin.compose` 2.0.21 (`buildFeatures { compose = true }`)
- Material 3 - `androidx.compose.material3:material3` (BOM-managed) plus `androidx.compose.material:material-icons-extended` (declared directly in `app/build.gradle.kts`)
- Navigation Compose 2.8.9 - `androidx.navigation:navigation-compose`; routes in `app/src/main/java/navigation/Screen.kt`
- Activity Compose 1.13.0 and Activity KTX 1.9.3 - `setContent`, `ActivityResultContracts` (used for the profile photo picker)
- Lifecycle runtime KTX and LiveData KTX 2.6.1 - lifecycle integration
- Core SplashScreen 1.0.1 - `androidx.core:core-splashscreen`; splash in `app/src/main/java/ui/splash/`
- AndroidX Core KTX 1.17.0

**Testing:**
- JUnit 4.13.2 - unit tests in `app/src/test/java/` (for example `UserTypeTest`, `ApiConfigTest` referenced in `docs/wiki/`)
- AndroidX Test JUnit 1.3.0 and Espresso Core 3.7.0 - instrumentation tests in `app/src/androidTest/java/`
- Compose UI test: `androidx.compose.ui:ui-test-junit4` and `ui-test-manifest` (BOM-managed)
- Test runner: `androidx.test.runner.AndroidJUnitRunner` (`defaultConfig.testInstrumentationRunner`)
- No Robolectric, MockK or Turbine declared

**Build/Dev:**
- Android Gradle Plugin 9.0.1 (`com.android.application`)
- Kotlin Compose compiler plugin 2.0.21 (`org.jetbrains.kotlin.plugin.compose`)
- ProGuard/R8 config: `app/proguard-rules.pro`; release build has `isMinifyEnabled = false` and uses `proguard-android-optimize.txt` (`app/build.gradle.kts`)
- `buildConfig = true` generates `BuildConfig` used for `API_BASE_URL`

## Key Dependencies

**Critical:**
- `com.squareup.retrofit2:retrofit` 2.11.0 and `converter-gson` 2.11.0 - HTTP API client, interfaces in `app/src/main/java/network/LibraryApi.kt` and `network/FloorPlanApi.kt`; built in `app/src/main/java/network/ApiClient.kt`
- `com.squareup.okhttp3:okhttp` 4.12.0 and `logging-interceptor` 4.12.0 - HTTP transport, auth header interceptor and BASIC logging in `network/ApiClient.kt`; also used for multipart uploads in `app/src/main/java/data/LibraryRepository.kt`
- Gson (transitive via `converter-gson`) - JSON (de)serialization; DTOs in `app/src/main/java/network/dto/`
- `org.jetbrains.kotlinx:kotlinx-coroutines-android` 1.9.0 - async work and repository suspend functions
- `androidx.security:security-crypto` 1.1.0-alpha06 - `EncryptedSharedPreferences` and `MasterKey` (AES256_GCM) for the session token in `app/src/main/java/session/SessionStore.kt`
- `io.coil-kt:coil-compose` 2.7.0 and `coil-svg` 2.7.0 - image loading (`AsyncImage`) and SVG decoding (`SvgDecoder` in `app/src/main/java/dashboard/catalog/CopyDetailsSection.kt`)
- `com.composables:icons-lucide-cmp` 2.2.1 - Lucide icon set (`com.composables.icons.lucide.*`) used across `auth/` and `dashboard/` screens

**Infrastructure:**
- `androidx.camera` 1.4.0 (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`) and `com.google.mlkit:barcode-scanning` 17.2.0 - declared in `app/build.gradle.kts` and `gradle/libs.versions.toml`, but no source usage was found under `app/src/main/java/`. The `CAMERA` permission is also declared in `app/src/main/AndroidManifest.xml`. See INTEGRATIONS.md, "Not integrated".
- `androidx.core:core-ktx`, `androidx.activity:activity-ktx` - platform helpers, including `FileProvider` (`androidx.core.content.FileProvider`) declared in the manifest with `res/xml/file_paths.xml`, used for sharing PDFs (`app/src/main/java/ui/files/PdfShare.kt`)
- Android Photo Picker (`ActivityResultContracts.PickVisualMedia`) used by `app/src/main/java/dashboard/account/ProfileScreen.kt` for avatar selection (no runtime camera permission needed)

## Configuration

**Environment:**
- No `.env` files or runtime environment-variable loader in the project. Configuration is compile-time through Gradle
- Backend base URL is a `BuildConfig` field `API_BASE_URL` declared in `app/build.gradle.kts` for `defaultConfig`, `debug` and `release`. It currently points at the hosted web app (value recorded in `docs/wiki/networking-and-api.md`). Read through `app/src/main/java/network/ApiConfig.kt`
- Session secrets (bearer token, account id, school id, role) are stored at runtime in encrypted SharedPreferences `smartlib_session` (`session/SessionStore.kt`), falling back to plain prefs `smartlib_session_fallback` if encryption fails
- Cleartext HTTP is blocked by default; allowed only for `10.0.2.2`, `localhost` and `127.0.0.1` (`app/src/main/res/xml/network_security_config.xml`)
- Backup rules: `app/src/main/res/xml/backup_rules.xml` and `data_extraction_rules.xml` (`allowBackup="true"` in the manifest)
- Git ignores `/local.properties`, `/build`, `.gradle`, `.idea/caches`, `graphify-out/` (`.gitignore`)

**Build:**
- `build.gradle.kts` (root): declares plugins `android.application` and `kotlin.compose` with `apply false`
- `settings.gradle.kts`: project name "STI College Ormoc Integrated Library Management System", repository configuration
- `app/build.gradle.kts`: SDK levels, build types, dependencies, BuildConfig fields
- `gradle/libs.versions.toml`: version catalog
- `gradle.properties`: JVM and daemon settings
- `gradle/wrapper/gradle-wrapper.properties`: Gradle distribution
- `app/proguard-rules.pro`: R8 rules (minify disabled in release)

## Platform Requirements

**Development:**
- Android Studio with AGP 9.0.1 support, JDK capable of Java 11 source/target
- Gradle wrapper (`gradlew`, `gradlew.bat`) provides Gradle 9.1.0
- Android SDK with platform 36 installed
- Build and test steps: `docs/wiki/build-and-testing.md`

**Production:**
- Distributed as an Android APK/AAB; `applicationId` `com.example.stismartlib`, `versionCode` 1
- Runs on Android 8.0 (API 26) and later
- Talks to the hosted backend over HTTPS (see INTEGRATIONS.md)

---

*Stack analysis: 2026-11-12*
