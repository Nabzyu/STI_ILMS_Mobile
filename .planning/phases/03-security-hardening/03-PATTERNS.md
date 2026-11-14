# Phase 3: Security Hardening - Pattern Map

**Mapped:** 2026-11-14
**Files analyzed:** 13 (all verified git-tracked via `git ls-files` where they exist)
**Analogs found:** 11 / 13 (the rest are config-only; self-analog is the current file)

This phase is mostly in-place edits, so the "analog" is usually the file's current content plus a closest test double. Excerpts below are the exact current text to change or copy.

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match |
|---|---|---|---|---|
| `app/src/main/java/session/SessionStore.kt` (modify) | service (storage) | CRUD / file-I/O | itself (lines 28-102) + `SessionStorage` interface 19-26 | exact |
| `app/src/main/java/session/InMemorySessionStorage.kt` (new, or nested in SessionStore.kt) | service | CRUD | `FakeSessionStore` in `app/src/test/java/com/example/stismartlib/support/TestDoubles.kt:19` | role-match |
| `app/src/main/java/network/ApiClient.kt` (modify) | utility (HTTP client) | request-response | itself, lines 40-77 | exact |
| `app/src/main/java/network/ApiConfig.kt` (modify) | config | transform | itself (7 lines) | exact |
| `app/build.gradle.kts` (modify) | config | build-time | itself, lines 10-33 | exact |
| `gradle/libs.versions.toml` (modify line ~21) | config | n/a | itself | exact |
| `app/src/main/AndroidManifest.xml` (modify `allowBackup`) | config | n/a | itself | exact |
| `app/src/main/res/xml/data_extraction_rules.xml` (rewrite) | config | n/a | itself (sample stub) | exact |
| `app/src/main/res/xml/backup_rules.xml` (rewrite) | config | n/a | itself (sample stub) | exact |
| `app/src/main/res/xml/network_security_config.xml` (modify) | config | n/a | itself | exact |
| `app/src/debug/res/xml/network_security_config.xml` (new) | config | n/a | current main file, copied verbatim | exact |
| `app/src/test/.../SessionStoreFallbackTest.kt` (new) | test | JVM unit | `support/TestDoubles.kt` + `SessionEndMappingTest.kt` style | role-match |
| `app/src/test/.../ApiClientInterceptorsTest.kt` (new) | test | JVM unit | `ApiConfigTest.kt` | role-match |
| `app/src/test/.../ApiConfigTest.kt` (extend) | test | JVM unit | itself | exact |

## Pattern Assignments

### `session/SessionStore.kt` (service, CRUD)

Keep class signature `SessionStore(context: Context) : SessionStorage`, the `commit()` writes (lines 51-58, 64, 68) and key constants (74-81). Change only prefs creation (lines 84-100).

**Current code to replace** (SessionStore.kt:84-100):
```kotlin
fun createPrefs(context: Context): SharedPreferences {
    return try {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context, PREFS_ENCRYPTED, masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    } catch (error: Exception) {
        Log.w(TAG, "Encrypted session storage unavailable; using fallback prefs.", error)   // D-03: remove plain fallback
        context.getSharedPreferences(PREFS_FALLBACK, Context.MODE_PRIVATE)
    }
}
```
Reuse the `MasterKey`/`EncryptedSharedPreferences.create` body inside the `create` lambda, add `@Suppress("DEPRECATION")`. Keep `PREFS_FALLBACK` only as the argument to `deleteSharedPreferences` (D-05, first thing at construction). The `prefs` field is `SharedPreferences`, so memory-only needs either an in-memory `SharedPreferences`-free `SessionStorage` delegate (`SessionStorage by openStorage(...)`, per RESEARCH Pattern 1) or a nullable prefs with an in-memory holder. Existing log style is `Log.w(TAG, msg, error)`; D-06 requires class name only: `Log.w(TAG, "...: ${error.javaClass.simpleName}")` (do not pass the throwable, its message may carry data).

**Retry function** (new, pure, internal top-level in same file; from RESEARCH Pattern 1):
```kotlin
internal fun <T : Any> openWithRetry(create: () -> T, wipe: () -> Unit, onFailure: (Exception) -> Unit): T? {
    try { return create() } catch (e: Exception) { onFailure(e) }
    wipe()
    return try { create() } catch (e: Exception) { onFailure(e); null }
}
```
`wipe` = `context.deleteSharedPreferences(PREFS_ENCRYPTED)` + `runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS) }` (D-13). Catch `Exception`, never `Throwable`.

### `session/InMemorySessionStorage` (service, CRUD)

**Analog:** `app/src/test/java/com/example/stismartlib/support/TestDoubles.kt:19` (`FakeSessionStore`, "same rules as the encrypted store"). Not yet read in full; planner must open it and copy `getSession` validation rules (blank school id, accountId < 0, role blank, `fullName.ifBlank { schoolId }`) which are at SessionStore.kt:34-42. Implement all six `SessionStorage` members (interface at SessionStore.kt:19-26). Production class must not live under `src/test`.

### `network/ApiClient.kt` (utility, request-response)

**Current** (ApiClient.kt:66-77):
```kotlin
private val okHttp: OkHttpClient by lazy {
    val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
    OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(authInterceptor)
        .addInterceptor(logging)
        .build()
}
```
Target: extract `internal fun networkInterceptors(debug: Boolean): List<Interceptor>` (RESEARCH Pattern 4) inside `object ApiClient`, after `authInterceptor` (line 40, already `internal val`, reachable by same-module tests), and call `networkInterceptors(BuildConfig.DEBUG).forEach(::addInterceptor)`. Needs `import com.example.stismartlib.BuildConfig` (as in ApiConfig.kt:3). Imports `Interceptor` and `HttpLoggingInterceptor` already present (lines 9, 11). Keep `Level.BASIC` only.

### `network/ApiConfig.kt` (config, transform)

**Current** (whole file): `val baseUrl: String = BuildConfig.API_BASE_URL` inside `object ApiConfig`.
Target: add a top-level `internal fun normalizeBaseUrl(raw: String): String = raw.trim().let { if (it.endsWith("/")) it else "$it/" }` and `val baseUrl = normalizeBaseUrl(BuildConfig.API_BASE_URL)`. Follows project convention of pure top-level functions (e.g. `loginSchoolIdError`).

### `app/build.gradle.kts` (config)

**Current** (lines 18, 22-24, 31): three identical `buildConfigField("String", "API_BASE_URL", "\"https://sti-ormoc-smart-library.vercel.app/\"")` lines (defaultConfig, debug, release). Edit pattern: add the `Properties`/`providers.fileContents` block from RESEARCH Pattern 5 above `android {}` (after the `plugins {}` block at line 4); debug uses `$debugApiBaseUrl`, release keeps the hardcoded constant and must not reference `localProps` (D-09). Remove the defaultConfig duplicate or keep it as production default. Do not touch `buildFeatures { buildConfig = true }` (line 40). `implementation(libs.okhttp.logging)` (line 69) stays.

### `gradle/libs.versions.toml`
Change only the `securityCrypto` version (RESEARCH says line 21) to `"1.1.0"`. Alias `libs.androidx.security.crypto` is used at build.gradle.kts:71, unchanged.

### XML resources

**AndroidManifest.xml:** only `android:allowBackup="true"` -> `"false"`; keep `dataExtractionRules`, `fullBackupContent`, `networkSecurityConfig` attributes (D-01, D-02).

**data_extraction_rules.xml** (current is a sample stub with commented `<device-transfer>`, lines 6-19). Replace with the full exclude-all for both `<cloud-backup>` and `<device-transfer>`; nine excludes each (`root,file,database,sharedpref,external,device_root,device_file,device_database,device_sharedpref`, `path="."`) per RESEARCH Pattern 2. If lint rejects `.`, use `path="./"` (A1).

**backup_rules.xml** (current stub, lines 8-13): same excludes inside `<full-backup-content>`. Keep the explanatory header comment style (why-comments); drop the "Sample" wording.

**main network_security_config.xml** (current lines 2-9 contain base-config + domain-config for 10.0.2.2/localhost/127.0.0.1): reduce to `<base-config cleartextTrafficPermitted="false" />` plus, per D-12, a `<domain-config cleartextTrafficPermitted="false">` with `localhost` and `127.0.0.1` (not 10.0.2.2).

**New `app/src/debug/res/xml/network_security_config.xml`:** copy the current main file verbatim (lines 1-9 above: base-config false, domain-config true for the three hosts). Same filename wins in debug via source-set priority.

### Tests

**`ApiConfigTest.kt`** (current 18 lines, JUnit4, `assertEquals`/`assertTrue`, class in package `com.example.stismartlib`):
```kotlin
@Test fun baseUrlTargetsHostedWebApi() {
    assertEquals("https://sti-ormoc-smart-library.vercel.app/", ApiConfig.baseUrl)
}
```
Guard this with `Assume.assumeFalse` for debug overrides (Pitfall 4) and add `normalizeBaseUrl` cases (adds one slash, trims, keeps existing slash).

**New tests:** same package `com.example.stismartlib`, JUnit 4 only (no MockK/Robolectric). `ApiClientInterceptorsTest` uses the two snippets in RESEARCH "Logging gate unit test". `SessionStoreFallbackTest` covers `openWithRetry` (4 cases listed in RESEARCH), the `InMemorySessionStorage`, and an injected-deleter seam if D-05 deletion is made testable. Use `cancellationStillPropagates`-style naming? Not needed; use descriptive camelCase method names as in existing tests. Look at `SessionEndMappingTest.kt` / `LogoutClearsStateTest.kt` for the existing `FakeSessionStore` usage before writing.

## Shared Patterns

### Logging without secrets
**Source:** `SessionStore.kt:5,74,97` (`Log.w(TAG, ...)`). **Apply to:** SessionStore changes. Log `error.javaClass.simpleName` only (D-06).

### Pure logic + thin Android shell
**Source:** `ApiConfig.kt`, `data/Paging.kt`, `auth/LoginRules.kt` (project convention). **Apply to:** `openWithRetry`, `normalizeBaseUrl`, `networkInterceptors`: extract as `internal` top-level or object-level functions so JVM tests reach them.

### Exceptions
**Source:** project CLAUDE.md. Catch `Exception` in storage code, never `Throwable`; no new `!!`.

### Verification commands
`./gradlew :app:testDebugUnitTest` (104 baseline green), `:app:testReleaseUnitTest`, `:app:assembleRelease` then `aapt2 dump xmltree` (RESEARCH Code Examples). Run `graphify update .` after code edits.

## No Analog Found

| File | Role | Reason |
|---|---|---|
| `app/src/debug/` source set | config | No `src/debug` directory exists yet; content is the moved main file |
| `local.properties` reading in Gradle | config | No existing `Properties`/`providers.fileContents` use; follow RESEARCH Pattern 5 (tested on Gradle 9.1.0) |
| In-memory `SessionStorage` in main source | service | Only analog is the test double in `src/test` |

## Metadata

**Analog search scope:** `app/src/main/java/session`, `network`, `app/src/main/res/xml`, `app/src/test/java/com/example/stismartlib`, `app/build.gradle.kts`
**Files read:** 8 (SessionStore, ApiClient 1-100, ApiConfig, ApiConfigTest, build.gradle.kts, 3 XML files). `TestDoubles.kt` and `libs.versions.toml` were not opened; line refs for them come from RESEARCH.
**Graph:** no `graphify query` was run; target files were named explicitly in CONTEXT/RESEARCH.
**Pattern extraction date:** 2026-11-14
