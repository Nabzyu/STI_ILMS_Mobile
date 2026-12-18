# Phase 3: Security Hardening - Context

**Gathered:** 2026-11-14
**Status:** Ready for planning

<domain>
## Phase Boundary

The session token is protected at rest and never leaves the device in a backup. Release builds write no HTTP logs and allow no cleartext traffic. Debug builds can target another API base URL without touching release. Covers SEC-01 to SEC-06 in `.planning/REQUIREMENTS.md`. No server contract changes, no new features.

</domain>

<decisions>
## Implementation Decisions

Ethan asked for recommendations and locked all of them in one step (2026-11-14).

### Backup policy (SEC-02)
- **D-01:** Turn backup off entirely. Set `android:allowBackup="false"` in `app/src/main/AndroidManifest.xml`.
- **D-02:** Rewrite `data_extraction_rules.xml` (API 31+) so both `<cloud-backup>` and `<device-transfer>` exclude every domain. On Android 12+, `allowBackup="false"` alone does not stop device-to-device transfer. Rewrite `backup_rules.xml` (API 23-30) to exclude everything too, so the rules still hold if backup is ever switched back on. The only other prefs file, `smartlib_catalog_view` (grid/list choice), is lost on reinstall; that is accepted.

### Encrypted storage failure (SEC-01)
- **D-03:** Never write the token to unencrypted storage. Remove the plain `smartlib_session_fallback` path from `SessionStore.createPrefs`.
- **D-04:** If `EncryptedSharedPreferences.create` throws, delete the encrypted prefs file and retry once (this covers a corrupt or stale Keystore entry, for example after a restore). If the retry also fails, keep the session in memory for this process only. The app works for this run, nothing is persisted, and the student signs in again on the next launch. No new UI copy is needed.
- **D-05:** At every launch, delete `smartlib_session_fallback` if it exists, without reading or migrating its contents. A user on the old fallback signs in once.
- **D-06:** Log the storage failure with `Log.w` and the exception class only. Never log the token or the session values.

### security-crypto (SEC-04)
- **D-07:** Move `securityCrypto` in `gradle/libs.versions.toml` to the newest stable release. The researcher confirms which version is stable and whether its APIs are deprecated. If they are, record that in research; replacing the library is out of scope for this phase unless no stable release exists. Re-test session restore on API 26 and on a current API.

### Debug API URL (SEC-06)
- **D-08:** Debug builds read an optional `api.baseUrl` key from `local.properties` (git-ignored). Add a trailing `/` if it is missing, as Retrofit requires one. If the key is absent or blank, debug uses production.
- **D-09:** Release always uses the hardcoded production URL and never reads `local.properties`.

### HTTP logging (SEC-03)
- **D-10:** Add `HttpLoggingInterceptor` only when `BuildConfig.DEBUG` is true, at `Level.BASIC` (method, URL, status). Never use `HEADERS` or `BODY`, because they would print the `Authorization` token. Release builds add no logging interceptor.

### Cleartext (SEC-05)
- **D-11:** The main `network_security_config.xml` keeps only `<base-config cleartextTrafficPermitted="false" />`. The `10.0.2.2` / `localhost` / `127.0.0.1` cleartext rules move to `app/src/debug/res/xml/network_security_config.xml`, which overrides it in debug builds only.

### Added after research (Ethan, 2026-11-14)
- **D-12:** Extends D-11. Android 17 (API 37) implicitly allows localhost cleartext when the app sets no rule, so the main `network_security_config.xml` also gets a `<domain-config cleartextTrafficPermitted="false">` for `localhost` and `127.0.0.1`. The debug override still allows them.
- **D-13:** Extends D-04. The wipe before the single retry deletes the encrypted prefs file and the Keystore alias `_androidx_security_master_key_`. Nothing else in the app uses that key.
- **D-14:** The SEC-04 restore check runs on an API 26 emulator. During execution, ask Ethan before running `sdkmanager` to download `system-images;android-26;google_apis;x86_64` (about 1 GB), then test restore on API 26 and on API 36.
- **D-07 resolved:** `securityCrypto = "1.1.0"` (stable, 2025-07-30). All of its APIs are deprecated, so add `@Suppress("DEPRECATION")` at the use sites. Replacing the library stays deferred.

### Claude's Discretion
- How memory-only fallback is shaped in code (for example an in-memory `SessionStorage` or a flag inside `SessionStore`), as long as the `SessionStorage` interface and its callers stay unchanged.
- How to test this: JVM tests for pure logic (URL normalisation, the fallback decision), plus checking the merged manifest and resources of the release build.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Requirements and scope
- `.planning/REQUIREMENTS.md` (Security section) — SEC-01 to SEC-06
- `.planning/ROADMAP.md` (Phase 3) — goal and success criteria
- `.planning/PROJECT.md` (Constraints) — minSdk 26, no secrets in git, existing unit tests stay green

### Known risks
- `.planning/codebase/CONCERNS.md` (security section: JWT fallback, backup, HTTP logging, cleartext, single base URL, security-crypto alpha) — the original findings this phase closes
- `.planning/codebase/STACK.md` — dependency versions and build config

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `SessionStorage` interface (`app/src/main/java/session/SessionStore.kt`): fake-able seam already used by JVM tests; the memory-only fallback can implement it.
- `BuildConfig` is enabled (`buildConfig = true`); `API_BASE_URL` is already a field for `defaultConfig`, `debug` and `release` in `app/build.gradle.kts`, read through `network/ApiConfig.kt` (covered by `ApiConfigTest`).

### Established Patterns
- Token writes use `commit()` so the token can be read before the next call; keep that.
- The version catalog holds all versions; change `securityCrypto` there only.

### Integration Points
- `SessionStore.createPrefs` (the encrypted/fallback switch) and its constructor, called from `STIOrmocLibraryApp.onCreate()`.
- `ApiClient` logging interceptor setup (around line 67 of `app/src/main/java/network/ApiClient.kt`).
- `app/src/main/AndroidManifest.xml` (`allowBackup`, `dataExtractionRules`, `fullBackupContent`, `networkSecurityConfig`).
- `app/src/main/res/xml/backup_rules.xml`, `data_extraction_rules.xml`, `network_security_config.xml`; new `app/src/debug/res/xml/network_security_config.xml`.
- `app/build.gradle.kts` debug `buildConfigField` for `API_BASE_URL`.

</code_context>

<specifics>
## Specific Ideas

- No user-visible warning when the session is memory-only; the next launch simply asks the student to sign in again.

</specifics>

<deferred>
## Deferred Ideas

- Replacing `security-crypto` with direct Android Keystore AES-GCM, if the stable library turns out to be deprecated. That would be its own change.

</deferred>

---

*Phase: 03-security-hardening*
*Context gathered: 2026-11-14*
