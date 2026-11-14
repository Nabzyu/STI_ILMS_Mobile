# Phase 3: Security Hardening - Research

**Researched:** 2026-11-14
**Domain:** Android app hardening (encrypted session storage, backup exclusion, network security config, build-time config, HTTP logging)
**Confidence:** HIGH (versions, XML syntax and Gradle pattern were checked this session; device-level behaviour on API 26 / API 37 is flagged where it could not be run)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
Ethan asked for recommendations and locked all of them in one step (2026-11-14).

**Backup policy (SEC-02)**
- **D-01:** Turn backup off entirely. Set `android:allowBackup="false"` in `app/src/main/AndroidManifest.xml`.
- **D-02:** Rewrite `data_extraction_rules.xml` (API 31+) so both `<cloud-backup>` and `<device-transfer>` exclude every domain. On Android 12+, `allowBackup="false"` alone does not stop device-to-device transfer. Rewrite `backup_rules.xml` (API 23-30) to exclude everything too, so the rules still hold if backup is ever switched back on. The only other prefs file, `smartlib_catalog_view` (grid/list choice), is lost on reinstall; that is accepted.

**Encrypted storage failure (SEC-01)**
- **D-03:** Never write the token to unencrypted storage. Remove the plain `smartlib_session_fallback` path from `SessionStore.createPrefs`.
- **D-04:** If `EncryptedSharedPreferences.create` throws, delete the encrypted prefs file and retry once (this covers a corrupt or stale Keystore entry, for example after a restore). If the retry also fails, keep the session in memory for this process only. The app works for this run, nothing is persisted, and the student signs in again on the next launch. No new UI copy is needed.
- **D-05:** At every launch, delete `smartlib_session_fallback` if it exists, without reading or migrating its contents. A user on the old fallback signs in once.
- **D-06:** Log the storage failure with `Log.w` and the exception class only. Never log the token or the session values.

**security-crypto (SEC-04)**
- **D-07:** Move `securityCrypto` in `gradle/libs.versions.toml` to the newest stable release. The researcher confirms which version is stable and whether its APIs are deprecated. If they are, record that in research; replacing the library is out of scope for this phase unless no stable release exists. Re-test session restore on API 26 and on a current API.

**Debug API URL (SEC-06)**
- **D-08:** Debug builds read an optional `api.baseUrl` key from `local.properties` (git-ignored). Add a trailing `/` if it is missing, as Retrofit requires one. If the key is absent or blank, debug uses production.
- **D-09:** Release always uses the hardcoded production URL and never reads `local.properties`.

**HTTP logging (SEC-03)**
- **D-10:** Add `HttpLoggingInterceptor` only when `BuildConfig.DEBUG` is true, at `Level.BASIC` (method, URL, status). Never use `HEADERS` or `BODY`, because they would print the `Authorization` token. Release builds add no logging interceptor.

**Cleartext (SEC-05)**
- **D-11:** The main `network_security_config.xml` keeps only `<base-config cleartextTrafficPermitted="false" />`. The `10.0.2.2` / `localhost` / `127.0.0.1` cleartext rules move to `app/src/debug/res/xml/network_security_config.xml`, which overrides it in debug builds only.

### Claude's Discretion
- How memory-only fallback is shaped in code (for example an in-memory `SessionStorage` or a flag inside `SessionStore`), as long as the `SessionStorage` interface and its callers stay unchanged.
- How to test this: JVM tests for pure logic (URL normalisation, the fallback decision), plus checking the merged manifest and resources of the release build.

### Deferred Ideas (OUT OF SCOPE)
- Replacing `security-crypto` with direct Android Keystore AES-GCM, if the stable library turns out to be deprecated. That would be its own change.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| SEC-01 | Token never written to unencrypted storage; sign in again if encrypted storage unavailable; old plain fallback file deleted | Pattern 1 (retry + memory-only), Pitfalls 1-3, `Context.deleteSharedPreferences` |
| SEC-02 | Session and login-hint prefs excluded from cloud backup and D2D transfer (or backup disabled) | Pattern 2 (exact XML for both files + manifest) |
| SEC-03 | Release builds write no HTTP logging to logcat | Pattern 4 (gate on `BuildConfig.DEBUG`, extract testable function) |
| SEC-04 | `security-crypto` on a stable release; restore still works on API 26+ | Standard Stack (1.1.0, deprecated, same Tink and signatures as alpha06) |
| SEC-05 | Release rejects all cleartext; localhost rules only in debug | Pattern 3 (debug source-set override), Pitfall 5 (API 37 implicit localhost) |
| SEC-06 | Debug build can target another API via `local.properties`; release always production | Pattern 5 (config-cache-safe Gradle pattern, tested) |
</phase_requirements>

## Summary

The newest stable `androidx.security:security-crypto` is **1.1.0** (released 2025-07-30, Google Maven `<release>` = `1.1.0`). It is **deprecated in full**: every public class, method and enum (`EncryptedSharedPreferences`, `MasterKey`, `MasterKeys`, `EncryptedFile`) carries `@Deprecated`, and the docs say "Use SharedPreferences instead" / "direct use of Android Keystore". There is no non-deprecated stable release, but a stable release does exist, so per D-07 the phase bumps to 1.1.0 and does **not** replace the library. The bump is low risk: 1.1.0 depends on the same `tink-android:1.8.0` as alpha06, `minSdkVersion` is 21, and `MasterKey.Builder(Context).setKeyScheme(AES256_GCM).build()` and `EncryptedSharedPreferences.create(Context, String, MasterKey, PrefKeyEncryptionScheme, PrefValueEncryptionScheme)` have the same signatures the app uses today. The only effect on the app is Kotlin deprecation warnings (no `allWarningsAsErrors` anywhere in the build files), which `@Suppress("DEPRECATION")` on `createPrefs` handles.

The other five requirements are plain configuration plus one small state machine in `SessionStore`. Backup: set `allowBackup="false"` **and** write exclude-everything rules in both XML files, because the Android 12 docs state that `allowBackup="false"` does not disable D2D transfer on some OEMs and that the old `fullBackupContent` rules do not affect D2D at all. Cleartext: a `src/debug/res/xml/network_security_config.xml` replaces the main file of the same name in debug builds (build-type source set outranks `main`). Debug URL: read `local.properties` through `providers.fileContents(...)`, which I ran against Gradle 9.1.0 with `--configuration-cache` and confirmed handles a missing file, a blank value, and changes to the file. Logging: gate on `BuildConfig.DEBUG`.

One finding the context did not anticipate: on **Android 17 (API 37)** the platform adds an implicit "localhost allows cleartext" config when the app defines none for localhost. A release APK with only `<base-config cleartextTrafficPermitted="false" />` therefore may still allow cleartext to `localhost`/`127.0.0.1` on API 37+. `10.0.2.2` is unaffected. SEC-05's success criterion names `localhost`, so this needs a decision (Open Question 1).

**Primary recommendation:** Bump to `securityCrypto = "1.1.0"`; keep the existing `MasterKey`/`EncryptedSharedPreferences` code under `@Suppress("DEPRECATION")`; implement the D-04 flow as a pure `openWithRetry(create, wipe)` function (JVM-testable) that falls back to an in-memory `SessionStorage` delegate; do everything else as config.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Session token at-rest protection | Device storage (SessionStore + Android Keystore) | — | Token lives only on the device; no server contract change |
| Fallback when Keystore fails (memory-only) | App process (in-memory `SessionStorage`) | — | Nothing persisted by design (D-04) |
| Backup / D2D exclusion | Manifest + XML resources (OS backup framework) | — | Enforced by Android, not app code |
| Cleartext policy | Network Security Config (OS-enforced) | Build variants (debug source set) | OS rejects cleartext before OkHttp sees it |
| HTTP logging | OkHttp client setup in `ApiClient` | Build type (`BuildConfig.DEBUG`) | Logging is an interceptor chosen at client build |
| Debug API base URL | Gradle build script (reads `local.properties`) | `ApiConfig` (normalisation, trailing `/`) | Value must be fixed at build time and absent from release |
| API (server) | Production Vercel API, unchanged | — | Constraint: no server contract changes |

## Standard Stack

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `androidx.security:security-crypto` | **1.1.0** (stable, 2025-07-30) | `EncryptedSharedPreferences` + `MasterKey` for the session token | Already in use; D-07 requires newest stable. Deprecated (see below) but the only stable release line |

`[VERIFIED: https://dl.google.com/dl/android/maven2/androidx/security/security-crypto/maven-metadata.xml]` quote: `<latest>1.1.0</latest>`, `<release>1.1.0</release>`, versions list ends `1.1.0-alpha07, 1.1.0-beta01, 1.1.0`.
`[CITED: https://developer.android.com/jetpack/androidx/releases/security]` quote: "security-crypto | 1.1.0 | - | - | -" (stable column only; no rc/beta/alpha in the table) and "Version 1.1.0 July 30, 2025 ... `androidx.security:security-crypto:1.1.0` and `androidx.security:security-crypto-ktx:1.1.0` are released".

Deprecation facts:
- `[CITED: release notes]` quote: "Version 1.1.0-beta01 ... API Changes - Deprecated all APIs in favour of existing platform APIs and direct use of Android Keystore." (same note on 1.1.0-alpha07).
- `[CITED: https://developer.android.com/reference/androidx/security/crypto/EncryptedSharedPreferences]` quote: "This class is deprecated. Use SharedPreferences instead." and "Deprecated in 1.1.0". The same page warns: "The preference file should not be backed up with Auto Backup. When restoring the file it is likely the key used to encrypt it will no longer be present."
- `[VERIFIED: javap of security-crypto-1.1.0.aar classes.jar, this session]` `MasterKey` and `EncryptedSharedPreferences` carry `Deprecated: true`.

Compatibility 1.1.0 vs alpha06 (the version in the repo):
- `[VERIFIED: security-crypto-1.1.0.pom + AndroidManifest.xml from the AAR]` dependencies: `collection:1.4.2`, `jspecify:1.0.0`, `tink-android:1.8.0`, `annotation:1.8.1`; AAR manifest `<uses-sdk android:minSdkVersion="21" />`. minSdk 26 is fine. alpha06 notes: "Updated Tink dependency to 1.8.0" `[CITED: release notes]`, so the Tink wire format is unchanged and sessions saved by alpha06 stay readable.
- `[VERIFIED: javap of 1.1.0]` signatures used by the app exist unchanged: `public static SharedPreferences create(Context, String, MasterKey, PrefKeyEncryptionScheme, PrefValueEncryptionScheme) throws GeneralSecurityException, IOException`; `MasterKey$Builder(Context)`, `setKeyScheme(MasterKey$KeyScheme)`, `build()`; enum `KeyScheme.AES256_GCM`. The app uses `PrefKeyEncryptionScheme.AES256_SIV` / `PrefValueEncryptionScheme.AES256_GCM` (SessionStore.kt:93-94), unchanged.
- Compile with AGP 9.0.1 / compileSdk 36: no API removed, only deprecated, and no `allWarningsAsErrors`/`warningsAsErrors` found by grep in `*.kts`, `*.properties`, `*.toml`. `[ASSUMED]` that the compile itself will be clean (not built this session; the planner's verify step runs `:app:assembleDebug`).
- Only `security-crypto` (not `-ktx`) is declared (libs.versions.toml:56). No change needed.

### Supporting (already present, no change)
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `com.squareup.okhttp3:logging-interceptor` | 4.12.0 | `HttpLoggingInterceptor` | Debug only, `Level.BASIC` (D-10). Keep as `implementation` so release still compiles; it is simply never instantiated in release |
| JUnit | 4.13.2 | JVM unit tests | All new logic tests (no Robolectric/MockK) |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| security-crypto 1.1.0 (deprecated) | Direct Keystore AES-GCM wrapper | Correct long-term, but deferred by CONTEXT (own change) |
| security-crypto 1.1.0 | Stay on 1.1.0-alpha06 | Violates SEC-04 (must be stable) |

**Installation:** edit `gradle/libs.versions.toml` line 21 only:
```toml
securityCrypto = "1.1.0"
```

**Version verification:** performed against Google Maven metadata (above). Last metadata update `20250730170037`. No newer security-crypto release exists as of 2026-11-14 (the AndroidX page last updated 2026-09-09 lists 1.1.0 as stable and nothing newer).

## Package Legitimacy Audit

No new packages are added. The only change is the version of an existing first-party AndroidX dependency, confirmed on Google Maven and the official AndroidX release notes (not discovered via WebSearch). The `package-legitimacy` seam was not run because no new package name is introduced.

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| androidx.security:security-crypto | Google Maven | since 2019 (1.0.0-alpha01) | n/a (AndroidX) | android.googlesource.com/platform/frameworks/support | Existing dep, version bump only | Approved |

**Packages removed due to [SLOP] verdict:** none
**Packages flagged as suspicious [SUS]:** none

## Architecture Patterns

### System Architecture Diagram

```
 Build time                                   Run time (device)
 ----------                                   -----------------
 local.properties --(debug only)--> build.gradle.kts
   api.baseUrl                          |  buildConfigField API_BASE_URL
                                        v
                                   BuildConfig ---> ApiConfig.baseUrl (adds trailing "/")
                                        |                    |
 src/main/res/xml/network_security_config.xml (cleartext=false)        v
 src/debug/res/xml/network_security_config.xml (localhost ok) --> ApiClient.okHttp
        (debug source set wins in debug builds only)               |  authInterceptor
                                                                   |  + logging(BASIC) iff BuildConfig.DEBUG
                                                                   v
                                                         Production API (HTTPS)

 App launch (STIOrmocLibraryApp.onCreate)
   SessionStore(context)
     |-- deleteSharedPreferences("smartlib_session_fallback")   (D-05, every launch)
     |-- try EncryptedSharedPreferences.create("smartlib_session")
     |      ok -----------------------------> prefs-backed SessionStorage
     |      throws -> log class only (D-06) -> deleteSharedPreferences("smartlib_session")
     |                                        -> (optionally delete Keystore alias) -> retry once
     |                                             ok -> prefs-backed SessionStorage
     |                                             throws -> in-memory SessionStorage (this process only)
     v
   LibraryRepository / ApiClient authInterceptor read token via SessionStorage

 OS backup framework: allowBackup=false + data_extraction_rules (cloud-backup + device-transfer)
   + backup_rules (API 23-30) all exclude every domain -> nothing leaves the device
```

### Recommended Project Structure
```
app/
├── build.gradle.kts                          # debug API_BASE_URL from local.properties
├── src/main/AndroidManifest.xml              # allowBackup=false
├── src/main/res/xml/
│   ├── backup_rules.xml                      # exclude everything (API 23-30)
│   ├── data_extraction_rules.xml             # cloud-backup + device-transfer exclude everything
│   └── network_security_config.xml           # base-config cleartext=false only
├── src/debug/res/xml/network_security_config.xml   # NEW: localhost/10.0.2.2/127.0.0.1 cleartext
└── src/main/java/
    ├── session/SessionStore.kt               # retry + memory-only fallback, delete old fallback file
    └── network/{ApiClient.kt,ApiConfig.kt}   # logging gate, URL normalisation
```

### Pattern 1: Encrypted storage with delete-and-retry, then memory-only (SEC-01)
**What:** Keep `SessionStore(context)` and `SessionStorage` unchanged for callers (`STIOrmocLibraryApp.kt:17` `sessionStore = SessionStore(this)`, `PreviewScaffold.kt:54` `SessionStore(context.applicationContext)`, `LibraryRepository(sessionStorage)`). Split the decision from Android so JVM tests can cover it.
**When to use:** Always; this replaces `createPrefs`' plain fallback (SessionStore.kt:96-99).
**Design (recommended, planner may adjust within discretion):**
```kotlin
// Pure, JVM-testable. Returns null when both attempts fail.
internal fun <T : Any> openWithRetry(create: () -> T, wipe: () -> Unit, onFailure: (Exception) -> Unit): T? {
    try { return create() } catch (e: Exception) { onFailure(e) }   // log class name only (D-06)
    wipe()
    return try { create() } catch (e: Exception) { onFailure(e); null }
}
```
- Rethrow nothing: `GeneralSecurityException`, `IOException`, and runtime exceptions from Tink/Keystore (`KeyStoreException`, `AEADBadTagException` wrapped in `GeneralSecurityException`/`InvalidProtocolBufferException`) all need catching; `catch (e: Exception)` already does that in the current code. Do not catch `Throwable`.
- Delegation keeps the constructor: `class SessionStore(context: Context) : SessionStorage by openStorage(context.applicationContext)` where `openStorage` returns a prefs-backed storage or an `InMemorySessionStorage`. (`FakeSessionStore` in `app/src/test/.../support/TestDoubles.kt:19` is already "In-memory SessionStorage with the same rules as the encrypted store"; the main-source in-memory class can be tested without Android.)
- `wipe` = `context.deleteSharedPreferences(PREFS_ENCRYPTED)`; `Context.deleteSharedPreferences` is API 24+, minSdk is 26 `[ASSUMED: platform API knowledge, not re-fetched this session]`. Also consider deleting the Keystore alias (see Pitfall 2).
- D-05: at construction, before anything else, `context.deleteSharedPreferences("smartlib_session_fallback")`. Existing constant, quoted from the file: `const val PREFS_FALLBACK = "smartlib_session_fallback"` (SessionStore.kt:81) and `const val PREFS_ENCRYPTED = "smartlib_session"` (SessionStore.kt:80). Never open the old file for reading.
- Keep `.commit()` on writes (SessionStore.kt:58,64,68) per CONTEXT.

### Pattern 2: Backup exclusion (SEC-02)
Manifest, current values quoted from AndroidManifest.xml:12-17:
```
android:allowBackup="true"
android:dataExtractionRules="@xml/data_extraction_rules"
android:fullBackupContent="@xml/backup_rules"
```
Change only `allowBackup` to `"false"`; keep both XML attributes (D-02).

`data_extraction_rules.xml` (API 31+). Syntax `[CITED: https://developer.android.com/identity/data/autobackup]`: both `<cloud-backup>` and `<device-transfer>` take `<exclude domain=[file|database|sharedpref|external|root|device_file|device_database|device_sharedpref|device_root] path="string"/>`; "If your configuration file specifies both elements, then the backup contains everything captured by the `<include>` elements minus the resources named in the `<exclude>` elements. In other words, `<exclude>` takes precedence." With no `<include>`, the default is "almost all app files", so excluding every domain leaves nothing:
```xml
<?xml version="1.0" encoding="utf-8"?>
<data-extraction-rules>
    <cloud-backup>
        <exclude domain="root" path="." />
        <exclude domain="file" path="." />
        <exclude domain="database" path="." />
        <exclude domain="sharedpref" path="." />
        <exclude domain="external" path="." />
        <exclude domain="device_root" path="." />
        <exclude domain="device_file" path="." />
        <exclude domain="device_database" path="." />
        <exclude domain="device_sharedpref" path="." />
    </cloud-backup>
    <device-transfer>
        <!-- same nine excludes -->
    </device-transfer>
</data-extraction-rules>
```
`path` rules `[CITED: same page]`: no wildcards; "You can reference the current directory using `./`, but you can't reference the parent directory"; "If you specify a directory, then the rule applies to all files in the directory and recursive subdirectories." Using `path="."` per domain is the conventional exclude-all form `[ASSUMED: convention; the docs do not show an explicit exclude-all example]`, so verify the lint/`aapt2` step passes and, if lint flags `.`, use `path="./"`.

`backup_rules.xml` (API 23-30): same excludes inside `<full-backup-content>` (`[CITED: same page]` syntax lists the same domains for "Android 11 or lower"). The Android 12 page (`https://developer.android.com/about/versions/12/backup-restore`) lists only `file|database|sharedpref|external|root` for the old format, so the five classic domains are the safe minimum there; adding the four `device_*` ones is documented on the newer page. Recommend all nine for symmetry and let the lint step confirm.

How `allowBackup=false` interacts with D2D on Android 12+ `[CITED: https://developer.android.com/about/versions/12/backup-restore]`: "Specifying include and exclude rules with the XML configuration mechanism doesn't affect D2D transfers" (old format) and "On devices from some device manufacturers, specifying `android:allowBackup="false"` does disable backups to Google Drive, but doesn't disable D2D transfers for the app." Also: "When you point to the new XML configuration, the `android:fullBackupContent` attribute that points to the old config is ignored on devices running Android 12 or higher." A Tink issue reports `EncryptedSharedPreferences.create` throwing `AEADBadTagException` after a D2D migration despite `allowBackup="false"` `[CITED: https://github.com/tink-crypto/tink-java/issues/23, via web search, not opened in full]`. So all three pieces are required: `allowBackup=false` + `data_extraction_rules` (covers D2D) + `backup_rules` (covers API 23-30 if backup is ever re-enabled).

Cross-platform transfer (Android 16 QPR2): the `<cross-platform-transfer platform="ios">` section needs `platform-specific-params` with `bundleId`/`teamId`/`contentVersion`; the app has no iOS counterpart and defines none, so no cross-platform export is configured `[ASSUMED: absence of the element means no iOS export; the docs describe it as opt-in configuration but do not state the default outright]`.

### Pattern 3: Debug-only cleartext via source-set override (SEC-05)
Main `app/src/main/res/xml/network_security_config.xml` becomes:
```xml
<?xml version="1.0" encoding="utf-8"?>
<network-security-config>
    <base-config cleartextTrafficPermitted="false" />
</network-security-config>
```
New `app/src/debug/res/xml/network_security_config.xml` is today's file content verbatim (quoted from the current file): `<base-config cleartextTrafficPermitted="false" />` plus `<domain-config cleartextTrafficPermitted="true">` with `<domain includeSubdomains="true">10.0.2.2</domain>`, `localhost`, `127.0.0.1`.
Resource merging `[CITED: https://developer.android.com/build/build-variants]`: priority is `src/demoDebug/` > `src/debug/` > `src/demo/` > `src/main/`, and "if `demoDebug/` includes a file that is also defined in `debug/`, Gradle uses the file in the `demoDebug/` source set. Similarly, Gradle gives files in the build type and product flavor source sets a higher priority than the same files in `main/`." This project has no flavors, so `src/debug/` replaces the same-named file wholesale (the whole file, not an element merge). The manifest needs no change: `android:networkSecurityConfig="@xml/network_security_config"` resolves per variant.
Platform defaults for reference `[CITED: https://developer.android.com/privacy-and-security/security-config]`: "Starting with Android 9 (API level 28), cleartext support is disabled by default" and `base-config` default for targetSdk 28+ is `cleartextTrafficPermitted="false"`. The explicit base-config in main is still wanted so the intent is visible and the merged-resource check has something to assert.
Note `debug-overrides` cannot do this job: it only accepts `trust-anchors`, not cleartext `[CITED: same page: "can contain: 0 or 1 trust-anchors"]`.

### Pattern 4: HTTP logging gate (SEC-03)
Current code, quoted from ApiClient.kt:66-77: `val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }` then `.addInterceptor(authInterceptor)` and `.addInterceptor(logging)`. Replace the unconditional `.addInterceptor(logging)` with a conditional. To make it JVM-testable (OkHttp is pure JVM), extract:
```kotlin
internal fun networkInterceptors(debug: Boolean): List<Interceptor> = buildList {
    add(authInterceptor)
    if (debug) add(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
}
// okHttp: networkInterceptors(BuildConfig.DEBUG).forEach(::addInterceptor)
```
`BuildConfig.DEBUG` is generated because `buildFeatures { buildConfig = true }` (app/build.gradle.kts:40). `Level.BASIC` logs request line and response status only; `HEADERS`/`BODY` would print `Authorization` (D-10).
Also confirm nothing else logs HTTP: grep found no other `HttpLoggingInterceptor` use `[ASSUMED: only ApiClient.kt:11,67 matched in the files read; planner should grep `HttpLoggingInterceptor` and `Log.` in `LibraryRepository` multipart uploads before closing]`.

### Pattern 5: Debug-only API URL from local.properties (SEC-06)
Use `providers.fileContents` (configuration-cache safe; the file becomes a tracked build input). **Tested this session** with Gradle 9.1.0, `--configuration-cache`, in a scratch project: missing file prints `RAW=[]`; `api.baseUrl=http://10.0.2.2:3000` prints `RAW=[http://10.0.2.2:3000]` (a `:` in the value parses fine); a blank `api.baseUrl=` prints `RAW=[]`; the cached config was invalidated correctly when the file changed.
```kotlin
// app/build.gradle.kts (top level, before android {})
import java.util.Properties

private const val PROD_API = "https://sti-ormoc-smart-library.vercel.app/"
val localProps = Properties().apply {
    providers.fileContents(rootProject.layout.projectDirectory.file("local.properties"))
        .asText.orNull?.let { load(it.reader()) }
}
val debugApiBaseUrl: String = localProps.getProperty("api.baseUrl")?.trim().orEmpty()
    .ifBlank { PROD_API }
    .also { require(it.startsWith("http://") || it.startsWith("https://")) { "api.baseUrl must start with http:// or https://" } }
    .also { require('"' !in it && '\\' !in it) { "api.baseUrl must not contain quotes or backslashes" } }

android {
    buildTypes {
        debug   { buildConfigField("String", "API_BASE_URL", "\"$debugApiBaseUrl\"") }
        release { buildConfigField("String", "API_BASE_URL", "\"$PROD_API\"") }   // never reads local.properties (D-09)
    }
}
```
- Remove the redundant `buildConfigField` in `defaultConfig` (app/build.gradle.kts:18) or leave it as the production default; both build types override it (current file already declares it in all three places).
- Trailing slash (D-08): either append in Gradle (`if (!endsWith("/")) "$it/"`) or, preferably for testability, in `ApiConfig`: `val baseUrl = normalizeBaseUrl(BuildConfig.API_BASE_URL)` with `internal fun normalizeBaseUrl(raw: String): String = raw.trim().let { if (it.endsWith("/")) it else "$it/" }`. A pure Kotlin function can be unit-tested; logic inside `build.gradle.kts` cannot be tested by the existing JUnit setup.
- `local.properties` is git-ignored: `.gitignore` contains `/local.properties` and `local.properties`.
- After editing `local.properties`, Android Studio needs a Gradle sync (BuildConfig regenerates because the tracked input changed).

### Anti-Patterns to Avoid
- **Silent plain-prefs fallback:** the exact thing SEC-01 removes. Never `getSharedPreferences(...)` for the token.
- **Reading the old fallback to migrate:** D-05 forbids it; just delete.
- **`Level.HEADERS`/`BODY` "for debugging":** prints the bearer token.
- **Putting logic in `build.gradle.kts` you want to test:** keep Gradle thin, test in Kotlin.
- **`debug-overrides` for cleartext:** not supported there.
- **Catching `Throwable`/swallowing `CancellationException`:** not relevant here (no coroutines in `SessionStore`), but do not widen the catch.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Encrypting prefs | Custom AES wrapper over Keystore | Existing `EncryptedSharedPreferences` (1.1.0) | Replacing it is explicitly deferred; hand-rolling here is out of scope |
| Reading `local.properties` | `File(...).readText()` in the script | `providers.fileContents(...)` | Config-cache safe, tracks the file as an input (tested) |
| Per-variant cleartext policy | Runtime `if (BuildConfig.DEBUG)` host allow-list | `src/debug/res/xml` override | OS-enforced and absent from the release artifact |
| Backup exclusion | Custom `BackupAgent` | `allowBackup=false` + the two XML files | Declarative, covers D2D |
| HTTP logging suppression | Custom no-op logger | Don't add the interceptor in release | Nothing to leak |

**Key insight:** every item here is a platform or Gradle feature; the only code the phase writes is the 10-line retry function, an in-memory `SessionStorage`, a URL normaliser, and an interceptor list.

## Common Pitfalls

### Pitfall 1: `EncryptedSharedPreferences.create` throws at startup after restore / D2D / key loss
**What goes wrong:** `GeneralSecurityException` (wrapping `AEADBadTagException`, or `InvalidProtocolBufferException`) or `KeyStoreException` ("Signature/MAC verification failed", "master key exists but is unusable") thrown from `create` crashes `Application.onCreate` today if not caught; the current code catches it and silently drops to plain prefs.
**Why it happens:** Keystore keys are not backed up; a restored/transferred prefs file refers to a master key that is gone `[CITED: Tink issue discussion via web search: "The keys stored in keystore are not backed up. So if you restore the backup, you don't have the key anymore, and therefore you can't decrypt anymore"]`.
**How to avoid:** D-01/D-02 stop the cause; Pattern 1 handles the residue.
**Warning signs:** `Log.w` from `SessionStore` with an exception class name at launch.
Confidence: MEDIUM. Exception class names are from community reports, not from AndroidX docs; the behaviour (create throws) is documented in the 1.1.0 KDoc ("Throws GeneralSecurityException when a bad master key or keyset has been attempted; IOException when fileName can not be used" `[CITED: reference page]`).

### Pitfall 2: Deleting the prefs file is not enough if the master key itself is unusable
**What goes wrong:** retry throws again because the Keystore master key (`_androidx_security_master_key_`) is stale/invalid, not the file.
**Why it happens:** the Tink keysets live **inside the same prefs file** (`__androidx_security_crypto_encrypted_prefs_key_keyset__` and `..._value_keyset__`, passed to `AndroidKeysetManager.Builder.withSharedPref(context, alias, fileName)` `[VERIFIED: javap -c -p of 1.1.0 EncryptedSharedPreferences, constant strings and withSharedPref calls]`), wrapped by the Keystore master key. Deleting the file removes the keysets, and `MasterKey.Builder.build()` reuses an existing alias.
**How to avoid (recommendation, small extension of D-04):** in the `wipe` step also delete the alias: `KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)`; guard with `runCatching`. `[VERIFIED: javap -constants]` `public static final java.lang.String DEFAULT_MASTER_KEY_ALIAS = "_androidx_security_master_key_";`. This app has no other encrypted-prefs/EncryptedFile user (the only other prefs file is plain `smartlib_catalog_view`, `CatalogViewPrefs.kt:17`), so deleting the alias affects nothing else. This stays inside "delete the encrypted prefs file and retry once"; flag to the user as a minor extension (A3).
**Warning signs:** both attempts fail on one device; student is asked to sign in every launch.

### Pitfall 3: Old fallback file never deleted, or deleted too late
**What goes wrong:** token remains in plain `smartlib_session_fallback.xml` on devices that already fell back.
**How to avoid:** call `deleteSharedPreferences("smartlib_session_fallback")` unconditionally at the top of `SessionStore` init (D-05), before encrypted open. Test: on a device, create the file with `adb shell`/a debug build, launch, confirm gone (manual) - JVM test can verify the call via a seam (`wipeFile: (String) -> Unit`).

### Pitfall 4: `ApiConfigTest.baseUrlTargetsHostedWebApi` breaks in debug when a developer sets `api.baseUrl`
**What goes wrong:** the existing test (`assertEquals("https://sti-ormoc-smart-library.vercel.app/", ApiConfig.baseUrl)`, ApiConfigTest.kt) runs under `:app:testDebugUnitTest` (the project's documented command), where `BuildConfig.API_BASE_URL` is the override. It then fails on that developer's machine.
**How to avoid:** guard that one assertion (`Assume.assumeFalse(BuildConfig.DEBUG && ApiConfig.baseUrl != PROD)`, or assert production only in `:app:testReleaseUnitTest`), and add a release-variant test run to verification so SC5 "release ignores it" has an automated check. Keep `baseUrlEndsWithSlash` for all variants.

### Pitfall 5: Android 17 (API 37) implicit localhost cleartext allowance
**What goes wrong:** SC3 says release "rejects cleartext to `localhost` or `10.0.2.2`". `[CITED: https://developer.android.com/privacy-and-security/security-config]` quote: "From Android 17 (API level 37) and higher, if no configuration has been defined for localhost, an implicit configuration is included. By default, this configuration ... Allows cleartext traffic." Localhost means `localhost`, `ip6-localhost`, or a loopback IP such as `127.0.0.1`/`[::1]`. `10.0.2.2` is not loopback, so it stays blocked.
**How to avoid:** either accept it (a release app on a real device cannot reach a server on its own loopback anyway; risk is near zero) or add an explicit `<domain-config cleartextTrafficPermitted="false">` for `localhost` and `127.0.0.1` to the **main** file. The latter deviates from the literal D-11 ("keeps only base-config"), so it needs Ethan's OK (Open Question 1). Run the cleartext check on an API 34/36 emulator (images installed) so the criterion is testable as written.

### Pitfall 6: Debug URL pointing at a LAN/other HTTP host is blocked
**What goes wrong:** `api.baseUrl=http://192.168.1.20:3000` fails with `CLEARTEXT communication not permitted` because the debug config only permits `10.0.2.2`, `localhost`, `127.0.0.1` (per D-11).
**How to avoid:** document that debug override URLs must be `https://`, or one of those three hosts (emulator: `http://10.0.2.2:3000`). Do not widen the debug config unless asked.

### Pitfall 7: Invalid `api.baseUrl` crashes at first request, not at build
**What goes wrong:** `Retrofit.Builder().baseUrl("not a url")` throws `IllegalArgumentException` inside the `by lazy` (ApiClient.kt:79-85), surfacing as a crash on first API call.
**How to avoid:** the `require(startsWith http/https)` in Pattern 5 fails the build with a clear message.

### Pitfall 8: Unit tests and Kotlin deprecation noise
`@Suppress("DEPRECATION")` on `createPrefs`/the new `openEncrypted`; otherwise 5+ warnings appear on build.

## Code Examples

### Merged-resource / manifest checks for the release build (no device needed)
```bash
./gradlew :app:assembleRelease          # unsigned APK is fine for aapt2 inspection (signing is Phase 4)
AAPT2=$LOCALAPPDATA/Android/Sdk/build-tools/<ver>/aapt2.exe
$AAPT2 dump xmltree --file AndroidManifest.xml app/build/outputs/apk/release/app-release-unsigned.apk
#   expect: A: android:allowBackup(...)=(type 0x12)0x0   (false)
$AAPT2 dump xmltree --file res/xml/network_security_config.xml app/build/outputs/apk/release/app-release-unsigned.apk
#   expect: only <base-config cleartextTrafficPermitted=false>, no <domain-config>
```
`[ASSUMED]` output filename and that resource paths inside the APK are not obfuscated (no resource shrinking is enabled: `isMinifyEnabled = false`). `aapt2 dump xmltree` is a standard SDK tool; build-tools directory exists under the SDK (`build-tools` listed). Do the same on the debug APK to prove the override (expect the three `domain` entries). The merged manifest is also viewable in Android Studio's "Merged Manifest" tab and the merge log is written to `build/outputs/logs/manifest-merger-<variant>-report.txt` `[CITED: https://developer.android.com/build/manage-manifests]`.

### Logging gate unit test (JVM)
```kotlin
@Test fun releaseHasNoLoggingInterceptor() {
    assertTrue(ApiClient.networkInterceptors(debug = false).none { it is HttpLoggingInterceptor })
}
@Test fun debugUsesBasicOnly() {
    val l = ApiClient.networkInterceptors(debug = true).filterIsInstance<HttpLoggingInterceptor>().single()
    assertEquals(HttpLoggingInterceptor.Level.BASIC, l.level)
}
```
(`authInterceptor` is `internal val` on the `object`, so the function can live in `ApiClient` and tests in the same module can call it.)

### Retry decision tests (JVM)
Cases: first `create` succeeds (wipe not called); first fails then second succeeds (wipe called once, result non-null); both fail (returns null, wipe called once, `onFailure` called twice with class names only); `onFailure` never receives the token.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| security-crypto alpha with plain-prefs fallback | security-crypto 1.1.0 (stable, deprecated) + fail-closed | 2025-07-30 stable | Library works but has no future; migration is a separate change |
| `fullBackupContent` only | `dataExtractionRules` (API 31+) plus `fullBackupContent` (API 23-30) | Android 12 | D2D needs the new file |
| `allowBackup=false` as the only switch | Also explicit D2D rules | Android 12 | OEM-dependent behaviour |
| Cleartext default allowed | Disabled by default API 28+ | Android 9 | Explicit base-config is for clarity/audit |
| No implicit localhost rule | Implicit localhost cleartext allowance when none defined | Android 17 (API 37) | Pitfall 5 |

**Deprecated/outdated:** all of `androidx.security.crypto.*` (see above). Docs recommend plain `SharedPreferences`/direct Keystore, and the autobackup page tips "To back up user credentials and authentication tokens, don't store them in shared preferences or a file. Instead use Block Store APIs" `[CITED: autobackup page]`; not applicable here because backup is off by decision.

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | `<exclude domain=... path=".">` is accepted by lint/aapt2 as the exclude-all form (docs show no explicit exclude-all sample) | Pattern 2 | Build/lint warning; fall back to `path="./"` or per-domain `path="."`-less variant |
| A2 | Absence of `<cross-platform-transfer>` means no iOS export | Pattern 2 | Token could be exported to iOS on Android 16 QPR2+ only if such a section existed; low (no iOS app counterpart) |
| A3 | Deleting the Keystore alias as part of the retry is acceptable (small extension of D-04) | Pitfall 2 | None if declined; fewer devices recover automatically |
| A4 | `Context.deleteSharedPreferences` is API 24+ and removes the file plus its in-process cache | Pattern 1 | If wrong, use `File(dataDir, "shared_prefs/<name>.xml").delete()` plus `.bak` |
| A5 | 1.1.0 compiles cleanly with AGP 9.0.1/compileSdk 36 apart from deprecation warnings | Standard Stack | A compile error would be found by `:app:assembleDebug` in the first task |
| A6 | On API 37, an explicit `domain-config` for localhost in the release file disables the implicit allowance | Pitfall 5 | The extra rule would be ineffective; accept risk instead |
| A7 | Output path `app/build/outputs/apk/release/app-release-unsigned.apk` and aapt2 version folder | Code Examples | Planner adjusts path |
| A8 | No other code in the repo adds HTTP logging | Pattern 4 | Release could still log; planner greps |

## Open Questions (RESOLVED)

All three were answered by Ethan on 2026-11-14 and recorded in 03-CONTEXT.md.

1. RESOLVED by D-12: add the explicit localhost/127.0.0.1 cleartext=false rule to the main config.
2. RESOLVED by D-13: the wipe also deletes the Keystore alias `_androidx_security_master_key_`.
3. RESOLVED by D-14: install the API 26 emulator image (download only after Ethan approves at execution time).

Original questions:

1. **Add explicit localhost/127.0.0.1 cleartext=false to the release network config?**
   - What we know: API 37+ adds an implicit "allow cleartext to localhost" rule when none is defined; D-11 says main keeps only `base-config`.
   - What's unclear: whether Ethan wants SC3 enforced literally on API 37+, and whether `domain-config` for localhost suppresses the implicit rule (A6).
   - Recommendation: follow D-11 literally; verify on API 34/36 emulators; record the API 37 caveat in the plan and mention it to Ethan. Offer the 2-line `domain-config` as an optional follow-up.
2. **Delete the Keystore alias on retry (A3)?** Recommendation: yes, inside the existing "delete and retry once" step; confirm with Ethan since D-04 mentions only the prefs file.
3. **API 26 emulator availability:** only `android-34` and `android-36` system images are installed (see Environment Availability). SEC-04's "restore on API 26" check needs an API 26 image or a physical API 26-28 device. This is a human/environment step the plan must schedule (`checkpoint:human-verify` or an install task).

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK | Gradle | yes | Eclipse Adoptium 25.0.4 on PATH (project builds via the Gradle wrapper) | Android Studio JBR |
| Gradle 9.1.0 | build | yes | wrapper dist present in `~/.gradle/wrapper/dists/gradle-9.1.0-bin` | — |
| Android SDK | build, aapt2 | yes | `build-tools`, `platform-tools`, `emulator`, `platforms` (33-36) under `%LOCALAPPDATA%\Android\Sdk` | — |
| `adb` / `emulator` on PATH | logcat and emulator checks | no (not on PATH; binaries exist in the SDK folders) | — | Use full SDK paths |
| System image API 34 (google_apis) | restore check on a mid API | yes | — | — |
| System image API 36 (google_apis) | "current API" restore, cleartext check | yes | — | — |
| System image **API 26** | SEC-04 restore on minSdk | **no** | — | Install via `sdkmanager "system-images;android-26;google_apis;x86_64"` (or physical device); schedule as a human/setup step |
| AVD | emulator | `Pixel_5` exists (API level not checked) | — | Create AVDs |
| Network access to Google Maven | resolving 1.1.0 | yes (metadata fetched 200) | — | — |

**Missing dependencies with no fallback:** none blocking planning; the API 26 image is needed before the SEC-04 manual check.
**Missing dependencies with fallback:** `adb`/`emulator` not on PATH (use `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`).

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4.13.2, JVM unit tests only (no Robolectric/MockK/MockWebServer) `[CITED: .planning/phases/01.../01-VALIDATION.md and docs/wiki/build-and-testing.md]` |
| Config file | none; `app/build.gradle.kts` has `testImplementation(libs.junit)` |
| Quick run command | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.<Class>"` |
| Full suite command | `./gradlew :app:testDebugUnitTest` (baseline 104 tests, must stay green) plus `./gradlew :app:testReleaseUnitTest` for SC5/SC3 release assertions |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| SEC-01 | First create ok: no wipe; first fails, second ok: wipe once; both fail: null, wipe once; failure callback gets no secrets; in-memory storage keeps session within process and `clear()` works | unit (JVM) | `./gradlew :app:testDebugUnitTest --tests "*SessionStoreFallbackTest"` | Wave 0 (new) |
| SEC-01 | `smartlib_session_fallback` deleted at launch (via injected deleter) | unit (JVM) | same class | Wave 0 (new) |
| SEC-01 | No plain-prefs fallback remains | static check | `grep -n "PREFS_FALLBACK\|MODE_PRIVATE" app/src/main/java/session/SessionStore.kt` expects only the deletion call | manual/grep step |
| SEC-01 | Real device: corrupt/stale encrypted file → sign-in prompt, no crash | manual (emulator) | e.g. push garbage to `shared_prefs/smartlib_session.xml` via `adb shell run-as` (debug build) then relaunch | manual |
| SEC-02 | Merged manifest `allowBackup=false`; both XML files exclude all domains in cloud-backup and device-transfer | static | `aapt2 dump xmltree` on release APK, or `grep`; manifest-merger report | manual/scripted |
| SEC-02 | Optional runtime proof: `adb shell bmgr backupnow com.example.stismartlib` reports backup not allowed | manual `[ASSUMED output wording]` | — | manual |
| SEC-03 | Release has no `HttpLoggingInterceptor`; debug uses BASIC | unit (JVM) | `./gradlew :app:testDebugUnitTest --tests "*ApiClientInterceptorsTest"` | Wave 0 (new) |
| SEC-03 | Release run: logcat has no `okhttp.OkHttpClient` lines while exercising an API call | manual (emulator, signed release or debug-signed release) | `adb logcat -d | findstr /i okhttp` expects empty | manual |
| SEC-04 | Version is stable 1.1.0 | static | `grep securityCrypto gradle/libs.versions.toml` → `"1.1.0"`; `:app:assembleDebug` compiles | existing build |
| SEC-04 | Session persists across app restart on API 26 and on API 36; and in-place upgrade from an alpha06 build keeps the session | manual (emulators) | install, sign in with a test account, `adb shell am force-stop`, relaunch, expect no sign-in screen | manual (API 26 image must be installed) |
| SEC-05 | Release merged `network_security_config` has no domain-config; debug has the three domains | static | `aapt2 dump xmltree` on both APKs | manual/scripted |
| SEC-05 | Release rejects cleartext to `localhost`/`10.0.2.2`; debug allows | manual (emulator API 34/36; not API 37, see Pitfall 5) | request to `http://10.0.2.2:...` expects `CLEARTEXT communication ... not permitted` in release | manual |
| SEC-06 | `normalizeBaseUrl` adds one trailing `/`, trims, leaves existing `/` | unit (JVM) | `--tests "*ApiConfigTest"` | extend existing file |
| SEC-06 | Release `BuildConfig.API_BASE_URL` equals production even when `local.properties` has `api.baseUrl` | unit (JVM, release variant) | `./gradlew :app:testReleaseUnitTest --tests "*ApiConfigTest"` | extend existing file |
| SEC-06 | Debug with `api.baseUrl` set points at it; blank/absent → production | build check | `./gradlew :app:assembleDebug` then inspect `app/build/generated/**/BuildConfig.java` | manual/scripted |

### Sampling Rate
- **Per task commit:** quick command for the touched test class
- **Per wave merge:** `./gradlew :app:testDebugUnitTest` (full, 104 baseline + new)
- **Phase gate:** full debug + release unit suites green, static APK checks done, emulator checks (SEC-01 corrupt-file, SEC-03 logcat, SEC-04 restore on API 26 and current, SEC-05 cleartext) recorded before `/gsd-verify-work`

### Wave 0 Gaps
- [ ] `app/src/test/java/com/example/stismartlib/SessionStoreFallbackTest.kt` — covers SEC-01 (retry function, in-memory storage, old-file deletion seam)
- [ ] `app/src/test/java/com/example/stismartlib/ApiClientInterceptorsTest.kt` — covers SEC-03
- [ ] Extend `ApiConfigTest.kt` — SEC-06 normalisation, and guard `baseUrlTargetsHostedWebApi` for debug overrides (Pitfall 4)
- [ ] API 26 emulator image (or device) — SEC-04 manual check
- Framework install: none needed

## Security Domain

`security_enforcement` is not disabled in `.planning/config.json` (key absent from the part read), so this section applies. This is a mobile app; OWASP MASVS maps closest (STORAGE, NETWORK), with ASVS categories as below.

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no (no auth logic changes) | — |
| V3 Session Management | yes | Token only in encrypted prefs or process memory; revocation/expiry flow untouched |
| V4 Access Control | no | — |
| V5 Input Validation | yes (small) | Validate `api.baseUrl` at build time (scheme, no quotes/backslashes) |
| V6 Cryptography | yes | Use `EncryptedSharedPreferences` (AES256_GCM master key, AES256_SIV keys, AES256_GCM values); never hand-roll; library is deprecated but still the only stable AndroidX option |
| V9 Communications | yes | `cleartextTrafficPermitted="false"` in release; no HTTP logging in release |
| V14 Config / MASVS-STORAGE | yes | `allowBackup=false`, `data_extraction_rules`, `backup_rules` exclude all |

### Known Threat Patterns for Android local storage / network

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Token extracted from cloud backup or D2D transfer | Information disclosure | Backup off + exclude rules for all domains (SEC-02) |
| Token in plaintext fallback file | Information disclosure | Remove fallback; memory-only; delete legacy file (SEC-01) |
| Token in logcat via HTTP logging | Information disclosure | No logger in release; `BASIC` only in debug (SEC-03) |
| Downgrade to cleartext / on-path attacker | Tampering, Information disclosure | Release cleartext off (SEC-05) |
| Debug override leaks into release | Tampering | Release hardcodes URL; build script never reads the file for release (SEC-06) |
| Token or session values in logs on storage failure | Information disclosure | Log exception class only (D-06) |

## Project Constraints (from CLAUDE.md)
- Backend: production API only; no server contract changes.
- Architecture: keep the `LibraryRepository` facade; `SessionStorage` interface and its callers stay unchanged.
- Compatibility: minSdk 26; re-test session restore on API 26+ after the crypto upgrade.
- Security: no secrets in git (keystore, passwords); no student personal data in logs, docs or the vault. Use a test account for manual sign-in checks and write nothing personal into plans or the vault.
- Testing: keep the 104 existing unit tests green; new logic gets a test in the same change.
- Conventions: versions only in `gradle/libs.versions.toml`; no new `!!`; pure logic in top-level functions; comments explain why; `Log.w` without secrets; conventional commit prefixes; wiki/docs: `docs/wiki/*` may need a note in `build-and-testing.md` for `api.baseUrl` and `testReleaseUnitTest`.
- GSD workflow: edits must go through a GSD command; run `graphify update .` after code changes.
- Graph: this research read source directly because the target files were named in the brief; no graph query was run (the planner should follow the project rule for any exploration).

## Sources

### Primary (HIGH confidence)
- `https://dl.google.com/dl/android/maven2/androidx/security/security-crypto/maven-metadata.xml` and `.../group-index.xml` - version list, latest/release = 1.1.0
- `security-crypto-1.1.0.pom` and `security-crypto-1.1.0.aar` (downloaded to a temp dir, inspected with `javap`, then deleted) - dependencies, minSdk 21, signatures, `@Deprecated`, keyset alias strings, `DEFAULT_MASTER_KEY_ALIAS`
- `https://developer.android.com/jetpack/androidx/releases/security` - stable 1.1.0, release notes incl. deprecation
- `https://developer.android.com/reference/androidx/security/crypto/EncryptedSharedPreferences` - deprecation text and backup warning
- `https://developer.android.com/identity/data/autobackup` - XML syntax, domains, exclude precedence, path rules
- `https://developer.android.com/about/versions/12/backup-restore` - D2D behaviour, allowBackup caveat, fullBackupContent ignored on 12+
- `https://developer.android.com/privacy-and-security/security-config` - cleartext defaults, `debug-overrides`, API 37 localhost rule
- `https://developer.android.com/build/build-variants` - source-set priority
- `https://developer.android.com/build/manage-manifests` - merged manifest inspection
- Gradle 9.1.0 scratch run with `--configuration-cache` (scratchpad project, discarded) - `providers.fileContents` behaviour
- Repo files read: `app/src/main/java/session/SessionStore.kt`, `app/src/main/java/network/ApiClient.kt` (1-110), `app/src/main/java/network/ApiConfig.kt`, `ApiConfigTest.kt`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, the three `res/xml` files, `gradle/libs.versions.toml` (17-58), `.planning/config.json` (head)

### Secondary (MEDIUM confidence)
- WebSearch result summarising Tink issues (`github.com/tink-crypto/tink-java/issues/23`, `github.com/google/tink/issues/504`): D2D with `allowBackup=false` followed by `AEADBadTagException` from `create`; exception variants. Not opened in full.

### Tertiary (LOW confidence)
- Community-reported exception class names and `bmgr` output wording (marked `[ASSUMED]` above).

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH - version, deprecation, POM and signatures verified from primary artifacts.
- Architecture: HIGH for XML, Gradle and logging patterns (docs plus one tested Gradle run); MEDIUM for the in-memory fallback shape (design choice) and Keystore-alias deletion (A3).
- Pitfalls: MEDIUM - API 37 implicit localhost is documented but untested here; failure-mode exception names come from community reports.

**Research date:** 2026-11-14
**Valid until:** 2026-12-14 (stable; re-check only if AndroidX ships a new security-crypto or Android 17 behaviour changes)
