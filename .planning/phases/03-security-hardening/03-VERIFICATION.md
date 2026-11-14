---
phase: 03-security-hardening
verified: 2026-11-15T00:00:00Z
status: human_needed
score: 5/7 must-haves verified
covered_files:
  - ".planning/phases/03-security-hardening/03-01-PLAN.md"
  - ".planning/phases/03-security-hardening/03-01-SUMMARY.md"
  - ".planning/phases/03-security-hardening/03-02-PLAN.md"
  - ".planning/phases/03-security-hardening/03-02-SUMMARY.md"
  - ".planning/phases/03-security-hardening/03-03-PLAN.md"
  - ".planning/phases/03-security-hardening/03-03-SUMMARY.md"
  - ".planning/phases/03-security-hardening/03-04-PLAN.md"
  - ".planning/phases/03-security-hardening/03-04-SUMMARY.md"
  - ".planning/phases/03-security-hardening/03-05-PLAN.md"
  - ".planning/phases/03-security-hardening/03-05-SUMMARY.md"
  - ".planning/phases/03-security-hardening/03-06-PLAN.md"
  - ".planning/phases/03-security-hardening/03-06-SUMMARY.md"
  - "app/build.gradle.kts"
  - "app/src/debug/res/xml/network_security_config.xml"
  - "app/src/main/AndroidManifest.xml"
  - "app/src/main/java/network/ApiClient.kt"
  - "app/src/main/java/network/ApiConfig.kt"
  - "app/src/main/java/session/InMemorySessionStorage.kt"
  - "app/src/main/java/session/SessionStore.kt"
  - "app/src/main/res/xml/backup_rules.xml"
  - "app/src/main/res/xml/data_extraction_rules.xml"
  - "app/src/main/res/xml/network_security_config.xml"
  - "app/src/test/java/com/example/stismartlib/ApiClientInterceptorsTest.kt"
  - "app/src/test/java/com/example/stismartlib/ApiConfigTest.kt"
  - "app/src/test/java/com/example/stismartlib/SessionStoreFallbackTest.kt"
  - "gradle/libs.versions.toml"
covered_digest: "v4:sha256:658d5d9574e32acba5780ffa023c17255fdae47136fca677b08fd458de3a586d"
behavior_unverified: 0
overrides_applied: 0
human_verification:
  - test: "Backstop truth (03-01): InMemorySessionStorage parallel read/write. Review that the @Volatile single immutable StoredSession snapshot is acceptable, or add a concurrent save/read test"
    expected: "A reader on an OkHttp thread sees either the old or the new session, never fields mixed from two sign-ins"
    why_human: "Tagged verification: backstop in the plan. The design (one @Volatile field, one snapshot per read) is present in code, but no passing concurrency or property-based test exercises it. Presence and wiring never qualify for a backstop truth, so the verifier abstains (insufficient_spec)."
  - test: "Backstop truth (03-03): API 37+ localhost cleartext. Run the release build on an API 37 (Android 17) device or accept the research A6 assumption in writing"
    expected: "Cleartext to localhost and 127.0.0.1 is refused in release; the explicit cleartext-off domain-config suppresses the platform's implicit localhost allowance"
    why_human: "Tagged verification: backstop. No API 37 image exists to run it, and 03-03 records it as unverified. The config is present in the release APK (static proof), but the platform behaviour is not observed. insufficient_spec."
  - test: "Judgment-tier prohibitions: unverified-prohibition, human review recommended. SEC-03 (03-04 and 03-05) and SEC-06 (03-05): no logcat lines, UI dumps, URLs, school IDs, names, emails or codes copied into SUMMARY, docs, .planning or the vault. SEC-06 (03-05): no real or test student account signed in on a debug build pointed at a non-production api.baseUrl. SEC-04 (03-06): no device serial, account ID, email, name or sign-in code recorded"
    expected: "No such data in any file the phase wrote"
    why_human: "Judgment tier is never a silent pass. Non-authoritative LLM-judge verdict: NO VIOLATION FOUND. The six SUMMARY files and the four wiki pages record only pass/fail, counts and exception class names (grep for bearer values, JWT prefixes and email patterns found only prose mentions of 'Bearer' in older wiki text and the SUMMARY sentence 'no Authorization or Bearer text'). The SEC-06 'synthetic account only' prohibition rests on the executor's own SUMMARY statement (synthetic TEST0001 and a made-up password), which cannot be re-observed from the repo. Needs human confirmation."
---

# Phase 3: Security Hardening Verification Report

**Phase Goal:** The session token is protected at rest and never leaves the device in a backup. Release builds expose no HTTP logs and no cleartext path, and debug builds can target another API without touching release.
**Verified:** 2026-11-15
**Status:** human_needed
**Re-verification:** No, initial verification

All five ROADMAP success criteria are met in the codebase and by the recorded device evidence. Status is `human_needed` rather than `passed` only because two plan truths are tagged `verification: backstop` and have no wired test or observation, and three judgment-tier prohibitions need human sign-off. There are no gaps and no blockers.

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| SC1 | If encrypted storage cannot be created, the student signs in again instead of the token going to plain prefs; an old `smartlib_session_fallback` is deleted (SEC-01) | VERIFIED | `SessionStore.kt`: no `getSharedPreferences`, no plain branch. `openWithRetry` deletes `smartlib_session_fallback` first (never read), tries create, on failure deletes `smartlib_session` and the `MasterKey.DEFAULT_MASTER_KEY_ALIAS` Keystore entry, retries once, returns null; `openSessionStorage` then uses `InMemorySessionStorage()`. Tests `legacyFallbackFileIsDeletedBeforeTheFirstOpen`, `failedOpenWipesFileAndMasterKeyThenRetriesOnce`, `bothOpensFailingReturnsNullAfterExactlyTwoAttempts`, `warningsCarryOnlyTheExceptionClassName`, `aThrowingDeleteNeverStopsTheOpen` exist and the suite is green (176/0/0). Device (03-04, API 36, real Keystore): planted legacy file gone after cold start (PASS); corrupt keyset store gave no crash, 1 conforming warning, 0 fallback files, sign-in screen (PASS). Method proves the requirement. |
| SC2 | Session and login-hint prefs are excluded from cloud backup and device transfer, or backup is off; merged manifest and rules show it (SEC-02) | VERIFIED | Source manifest `android:allowBackup="false"`; the release merged manifest in `app/build` shows `allowBackup="false"` and still points at `data_extraction_rules`, `backup_rules` and `network_security_config`. `data_extraction_rules.xml` excludes all nine domains in both `<cloud-backup>` and `<device-transfer>`, no include; `backup_rules.xml` excludes the same nine. The only other prefs file (`CatalogViewPrefs`) is covered by the exclude-all. Actual device-to-device transfer cannot run on an emulator; static proof is the correct method (03-03). |
| SC3 | Release makes API calls with no OkHttp lines in logcat and rejects cleartext to localhost / 10.0.2.2; debug still allows local cleartext (SEC-03, SEC-05) | VERIFIED | `ApiClient.networkInterceptors(debug)`: release returns only the auth interceptor, debug adds one `HttpLoggingInterceptor` at `Level.BASIC`; `ApiClient.kt` is the only file creating an `OkHttpClient` or logger. `ApiClientInterceptorsTest` (`releaseAddsNoLoggingInterceptor`, `debugAddsOneBasicLogger`) passes, re-run by me under `testReleaseUnitTest`. Device (03-05, release build, API 36): 0 okhttp lines, 0 `--> ` lines over more than 32 app-process lines while restoring and calling production; the method is sound because 03-04 gave a debug positive control (14 `--> GET` lines, 0 authorization/bearer lines), so the grep can see logging if it were there. Release network config (`app/src/main/res/xml/network_security_config.xml`, and the `aapt2` dump of the release APK in `build/sec/nsc-release.txt`): base-config cleartext false, explicit localhost and 127.0.0.1 domain-config false, no permitting element, no 10.0.2.2. Debug override `app/src/debug/res/xml/network_security_config.xml` permits only 10.0.2.2, localhost, 127.0.0.1. Debug cleartext proven on device (03-05: local server received the sign-in POST). Release rejection is a configuration proof, not a device-observed refusal; acceptable for a base-config rule. No `usesCleartextTraffic` and no `http://` URL anywhere in `app/src/main` code or resources. |
| SC4 | security-crypto is stable, and a saved session restores after restart on API 26 and on a current API (SEC-04) | VERIFIED | `gradle/libs.versions.toml`: `securityCrypto = "1.1.0"` (stable, was 1.1.0-alpha06); deprecated usage covered by function-level `@Suppress("DEPRECATION")` on `openSessionStorage`. Device: API 36 debug restore after force-stop (03-04, Dashboard tab present, no sign-in node); API 36 release restore after install-over and a second force-stop (03-05); API 26 emulator (`Sti_Api26`, sdk 26, qemu 1) fresh install cold-starts to sign-in with no crash, then restore after force-stop shows Dashboard (03-06). Each check created its session through a human sign-in and asserts the Dashboard tab, which proves persistence plus decryption across a process death. Note: 03-01 marked SEC-04 complete before these ran; the later runs retroactively satisfy it, so the marker is now correct. Caveat in Gaps Summary (upgrade from alpha06). |
| SC5 | A base URL in `local.properties` points a debug build at that server; release ignores it and uses production (SEC-06) | VERIFIED | `app/build.gradle.kts`: reads `local.properties` via `providers.fileContents`, validates scheme and rejects quotes and backslashes, feeds only `buildTypes.debug`; release is the literal `prodApiBaseUrl`. Generated release `BuildConfig` in `app/build` reports `DEBUG = false` and the production URL. `normalizeBaseUrl` trims and adds one slash (3 tests). I re-ran `:app:testReleaseUnitTest` for `ApiConfigTest` and `ApiClientInterceptorsTest`: BUILD SUCCESSFUL, task executed (not up to date). `local.properties` currently has 0 `api.baseUrl` lines. Device (03-05): debug build with the override sent its sign-in POST to the local server over cleartext; release APK built with the override present carried the production literal; cleanup restored local.properties byte-identically. |
| B1 | (03-01, backstop) `InMemorySessionStorage` is safe under parallel read and write | UNCERTAIN (insufficient_spec) | Design is present (single `@Volatile` immutable `StoredSession`, snapshot per read), but nothing tests it concurrently. Routed to human verification. |
| B2 | (03-03, backstop) On API 37+ the explicit localhost cleartext-off rule suppresses the platform's implicit localhost allowance | UNCERTAIN (insufficient_spec) | Rule is in the release config; no API 37 image to observe it, and 03-03 says so. Routed to human verification. |

**Score:** 5/7 truths verified (2 backstop truths abstained, 0 failed, 0 behavior-unverified).

Plan-level must-haves not listed above were also checked and hold: SessionStorage, StoredSession and both `SessionStore(context)` call sites unchanged (class delegation preserves the constructor); recovery deletes only `smartlib_session`, `smartlib_session_fallback` and the master key alias (test-tier prohibition, enforced by `recoveryDeletesOnlyTheSessionFiles`, and the real lambdas in `openSessionStorage` call `deleteSharedPreferences(it)` and `deleteEntry(DEFAULT_MASTER_KEY_ALIAS)` only); D-14 approval line is in 03-04-SUMMARY and the API 26 image ran only after it.

### Deferred Items

None. Replacing security-crypto (deprecated APIs) was already deferred inside CONTEXT.md and is not a gap of this phase.

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `gradle/libs.versions.toml` | `securityCrypto = "1.1.0"` | VERIFIED | Line 21; referenced by the `androidx-security-crypto` alias and `implementation(libs.androidx.security.crypto)` |
| `app/src/main/java/session/SessionStore.kt` | `openWithRetry`, shared read rule, encrypted-only storage | VERIFIED | Substantive, wired via `SessionStorage by openSessionStorage(...)` |
| `app/src/main/java/session/InMemorySessionStorage.kt` | process-only storage | VERIFIED | Used by `openSessionStorage` on double failure |
| `app/src/test/.../SessionStoreFallbackTest.kt` | min 120 lines of recovery tests | VERIFIED | 15 tests incl. all plan-named ones |
| `app/build.gradle.kts` | debug-only override, release hardcoded, release host tests enabled | VERIFIED | Also enables `testReleaseUnitTest` under AGP 9 via `androidComponents.beforeVariants(...hostTests...)`; I confirmed the task exists and runs |
| `app/src/main/java/network/ApiConfig.kt` | `normalizeBaseUrl` | VERIFIED | Wired to `ApiClient` Retrofit builder |
| `app/src/main/java/network/ApiClient.kt` | `networkInterceptors(debug)` | VERIFIED | Registered through `networkInterceptors(BuildConfig.DEBUG)` |
| `app/src/main/res/xml/network_security_config.xml` | release policy | VERIFIED | Base off, localhost off |
| `app/src/debug/res/xml/network_security_config.xml` | debug-only override | VERIFIED | Same-name resource replaces main in debug |
| `app/src/main/AndroidManifest.xml` | `allowBackup="false"`, three config refs | VERIFIED | Confirmed in release merged manifest |
| `data_extraction_rules.xml`, `backup_rules.xml` | exclude all nine domains | VERIFIED | |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| `STIOrmocLibraryApp` `SessionStore(this)` | `openSessionStorage` | class delegation | WIRED | Constructor unchanged |
| `openSessionStorage` | `InMemorySessionStorage` | `?: InMemorySessionStorage()` | WIRED | Never to plain prefs |
| wipe lambda | Keystore alias | `deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)` | WIRED | |
| `local.properties` | debug `buildConfigField` | `providers.fileContents` + `getProperty("api.baseUrl")` | WIRED | |
| `ApiConfig.baseUrl` | Retrofit | `baseUrl(ApiConfig.baseUrl)` | WIRED | |
| `okHttp` builder | `BuildConfig.DEBUG` | `networkInterceptors(BuildConfig.DEBUG)` | WIRED | |
| manifest `networkSecurityConfig` | per-variant file | resource name resolution | WIRED | Debug source set outranks main |

### Data-Flow Trace (Level 4)

Not applicable: no rendered dynamic data was added. The token flow (`save` then `getToken` via the auth interceptor) is covered by the device restore checks.

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Full debug unit suite | `./gradlew :app:testDebugUnitTest` (run by the orchestrator) | 176 tests, 0 failures, 0 errors | PASS |
| Release variant uses production URL and has no logger | `./gradlew :app:testReleaseUnitTest --tests ApiConfigTest --tests ApiClientInterceptorsTest` | BUILD SUCCESSFUL, task executed | PASS |
| Generated release BuildConfig | read `BuildConfig.java` under `app/build` | `DEBUG = false`, production URL | PASS |
| Release merged manifest | read merged release `AndroidManifest.xml` | `allowBackup="false"`, three refs present | PASS |
| Local override absent now | `grep -c api.baseUrl local.properties` | 0 | PASS |

Device checks (API 36 and API 26 emulators, human sign-ins, release logcat, debug override) were not rerun, as instructed; the SUMMARY pass/fail counts are used as device evidence, and each plan's method was judged above.

### Probe Execution

SKIPPED: the phase declares no `probe-*.sh` scripts.

### Requirements Coverage

| Requirement | Source Plans | Description | Status | Evidence |
|-------------|--------------|-------------|--------|----------|
| SEC-01 | 03-01, 03-04 | Token never in unencrypted storage; re-sign-in if unavailable; old fallback deleted | SATISFIED | SC1 |
| SEC-02 | 03-03 | Prefs excluded from backup and transfer (or backup off) | SATISFIED | SC2 |
| SEC-03 | 03-02, 03-04, 03-05 | Release writes no HTTP logging | SATISFIED | SC3 |
| SEC-04 | 03-01, 03-04, 03-05, 03-06 | security-crypto stable; restore works on API 26+ | SATISFIED | SC4 |
| SEC-05 | 03-03, 03-05 | Release rejects all cleartext; localhost rules debug-only | SATISFIED (API 37 platform behaviour is backstop, see B2) | SC3 |
| SEC-06 | 03-02, 03-05 | Debug base URL override via `local.properties`; release always production | SATISFIED | SC5 |

All six IDs appear in at least one PLAN's `requirements:` frontmatter and in REQUIREMENTS.md (marked complete, mapped to Phase 3). REQUIREMENTS.md maps no other ID to Phase 3, so there are no orphans.

### Anti-Patterns Found

None. No TBD, FIXME, XXX, TODO or HACK in any file the phase changed. No new `!!`. The only `getSharedPreferences` left is the unrelated `CatalogViewPrefs` (grid or list choice), which the backup rules exclude.

### Human Verification Required

1. **Backstop B1, InMemorySessionStorage parallel access.** Test: accept the single-`@Volatile`-snapshot design after a read, or add a concurrent save/read test. Expected: no reader ever sees fields from two sign-ins. Why human: tagged `backstop`; presence plus wiring is not evidence.
2. **Backstop B2, API 37+ localhost.** Test: run the release build on an API 37 device, or record acceptance of research A6. Expected: cleartext to localhost refused. Why human: no API 37 image; platform behaviour not observed.
3. **Judgment-tier prohibitions (unverified-prohibition, human review recommended).** SEC-03 privacy (03-04, 03-05), SEC-06 privacy (03-05, synthetic account only), SEC-04 privacy (03-06). My non-authoritative verdict is no violation found in the repo files. The synthetic-account and device-serial claims rely on executor statements.

### Gaps Summary

No gaps and no blockers; the phase goal is achieved. Remarks, none of which change the verdict:

- **Known item, SEC-04 marked early:** 03-01 set SEC-04 complete before any restore check ran. The API 36 (03-04, 03-05) and API 26 (03-06) restores later passed, so the requirement is now substantiated. The early marker was a process fault, not a false claim of outcome.
- **Known item, `testReleaseUnitTest`:** the `androidComponents` change in `app/build.gradle.kts` is legitimate. AGP 9 disables release host tests by default and D-09 needs a release-variant test; I confirmed the task runs.
- **Known item, API 37:** carried as backstop B2 above; it is a platform behaviour that cannot be emulated here.
- **Upgrade path (warning, not a requirement miss):** every restore check began with a fresh sign-in on 1.1.0. 03-01 noted that an older build's session was not restored on the first cold start after the library bump (the sign-in screen showed). A user upgrading from the alpha06 build therefore signs in once. This matches D-04 and D-05, but no check proves alpha06 data is unreadable by design rather than by accident.
- **Process dependence:** SC3 release cleartext rejection and SC2 transfer exclusion are static (aapt2 and merged manifest) proofs, correct for config rules but not observed on a device.

---

_Verified: 2026-11-15_
_Verifier: Claude (gsd-verifier)_
