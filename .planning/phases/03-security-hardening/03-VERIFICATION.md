---
phase: 03-security-hardening
verified: 2026-11-15T00:00:00Z
status: human_needed
score: 6/7 must-haves verified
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
  - "app/src/test/java/com/example/stismartlib/PrefsSessionStorageTest.kt"
  - "app/src/test/java/com/example/stismartlib/SessionStoreFallbackTest.kt"
  - "gradle/libs.versions.toml"
covered_digest: "v4:sha256:d9895f59ba5fab547f9ca243002a578a1ee5873d1ceea4b83c152ce59b18b568"
behavior_unverified: 0
overrides_applied: 0
re_verification:
  previous_status: human_needed
  previous_score: 5/7
  gaps_closed: []
  gaps_remaining: []
  regressions: []
human_verification:
  - test: "Backstop truth (03-03): API 37+ localhost cleartext. Run the release build on an API 37 (Android 17) device or accept the research A6 assumption in writing"
    expected: "Cleartext to localhost and 127.0.0.1 is refused in release; the explicit cleartext-off domain-config suppresses the platform's implicit localhost allowance"
    why_human: "Tagged verification: backstop. No API 37 image exists to run it, and 03-03 records it as unverified. The config is present in the release APK (static proof), but the platform behaviour is not observed. insufficient_spec."
  - test: "Judgment-tier prohibitions: unverified-prohibition, human review recommended. SEC-03 (03-04 and 03-05) and SEC-06 (03-05): no logcat lines, UI dumps, URLs, school IDs, names, emails or codes copied into SUMMARY, docs, .planning or the vault. SEC-06 (03-05): no real or test student account signed in on a debug build pointed at a non-production api.baseUrl. SEC-04 (03-06): no device serial, account ID, email, name or sign-in code recorded"
    expected: "No such data in any file the phase wrote"
    why_human: "Judgment tier is never a silent pass. Non-authoritative LLM-judge verdict: NO VIOLATION FOUND. The six SUMMARY files and the four wiki pages record only pass/fail, counts and exception class names. The SEC-06 'synthetic account only' prohibition rests on the executor's own SUMMARY statement (synthetic TEST0001 and a made-up password), which cannot be re-observed from the repo. The review-fix report (03-REVIEW-FIX.md) adds no student data; its local.properties edits used only a placeholder LAN address and were restored byte-identically. Needs human confirmation."
---

# Phase 3: Security Hardening Verification Report

**Phase Goal:** The session token is protected at rest and never leaves the device in a backup. Release builds expose no HTTP logs and no cleartext path, and debug builds can target another API without touching release.
**Verified:** 2026-11-15
**Status:** human_needed
**Re-verification:** Yes. The prior report was stale after three code-review fix commits (94cde25 WR-01, 24bee5f WR-02, f582952 WR-03/WR-04). No prior gaps existed; this run regression-checks every success criterion and locked decision against the changed source, and re-assesses the WR-01 backstop item.

All five ROADMAP success criteria still hold after the fixes, no locked decision (D-01 to D-14) is regressed, and the WR-01 backstop truth (B1) is now behaviorally verified, so it leaves the human list. Status stays `human_needed` for two reasons only: backstop B2 (API 37 platform behaviour, not observable here) and the judgment-tier prohibitions. There are no gaps and no blockers.

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| SC1 | If encrypted storage cannot be created, the student signs in again instead of the token going to plain prefs; an old `smartlib_session_fallback` is deleted (SEC-01) | VERIFIED | Unchanged by WR-02 in the create/retry path. `SessionStore.kt`: no plain-prefs branch; `openWithRetry` deletes `smartlib_session_fallback` first, tries create, wipes `smartlib_session` and `MasterKey.DEFAULT_MASTER_KEY_ALIAS` on failure, retries once, returns null; `openSessionStorage` then uses `InMemorySessionStorage()`. WR-02 strengthens the sign-in-again behaviour: `PrefsSessionStorage` (now `internal`) reads through `readOrNull`, so an undecryptable stored value reads as signed out instead of throwing. New `PrefsSessionStorageTest` (3 tests: signed-out reads, `updateToken` no-op, class-name-only warning) passes. `SessionStoreFallbackTest` 16 tests, 0 failures (re-run by me with `--rerun-tasks`). Device (03-04, API 36, real Keystore): planted legacy file gone after cold start; corrupt keyset gave no crash, 1 conforming warning, 0 fallback files, sign-in screen. Device evidence stands as recorded; D-04, D-05, D-06 intact (warning carries the exception class name only, now through one shared `warnStorageUnavailable`). |
| SC2 | Session and login-hint prefs are excluded from cloud backup and device transfer, or backup is off; merged manifest and rules show it (SEC-02) | VERIFIED | Files unchanged since the prior report: manifest `allowBackup="false"`, `data_extraction_rules.xml` excludes all domains in `<cloud-backup>` and `<device-transfer>`, `backup_rules.xml` excludes the same. Static proof (03-03) stands. |
| SC3 | Release makes API calls with no OkHttp lines in logcat and rejects cleartext to localhost / 10.0.2.2; debug still allows local cleartext (SEC-03, SEC-05) | VERIFIED | `ApiClient.kt` and both network-security-config files are unchanged. I re-ran `:app:testReleaseUnitTest --tests *ApiConfigTest --tests *ApiClientInterceptorsTest` after the fixes: exit 0. Device release logcat (03-05, 0 okhttp lines, with a 03-04 debug positive control) stands as recorded. The new debug URL rule uses the same three hosts as `app/src/debug/res/xml/network_security_config.xml` (10.0.2.2, localhost, 127.0.0.1), so debug-allowed cleartext and the override validator agree. |
| SC4 | security-crypto is stable, and a saved session restores after restart on API 26 and on a current API (SEC-04) | VERIFIED | `libs.versions.toml` unchanged (`securityCrypto = "1.1.0"`). `PrefsSessionStorage` change only wraps reads in try/catch; a decryptable session reads exactly as before (same keys, same `storedSessionOrNull`). Device restores (03-04 API 36 debug, 03-05 API 36 release, 03-06 API 26) were run on the pre-fix code; the fix changes no successful-read path, so I judge the evidence still applicable, and did not re-run devices as instructed. |
| SC5 | A base URL in `local.properties` points a debug build at that server; release ignores it and uses production (SEC-06) | VERIFIED | `app/build.gradle.kts` changed (WR-03/WR-04). It now reads and validates `api.baseUrl` lazily inside `debugApiBaseUrl()`, wired only through `androidComponents.onVariants(selector().withBuildType("debug"))`; release is still the literal `prodApiBaseUrl` through `buildTypes.release`. I exercised it with temporary `local.properties` edits (md5 before equal to after; 0 `api.baseUrl` lines now): `http://10.0.2.2:3000` produced debug `API_BASE_URL = "http://10.0.2.2:3000"` (D-08, `ApiConfig` adds the slash); `http://192.168.1.20:3000` made `generateDebugBuildConfig` fail with the allowed-hosts message; the same bad value left `generateReleaseBuildConfig` succeeding (D-09, and the WR-03 fix). With no key set, debug and release BuildConfig both hold the production URL; release `DEBUG = false`. |
| B1 | (03-01, backstop) `InMemorySessionStorage` is safe under parallel read and write | VERIFIED | Previously abstained (no concurrency test). Now: `save`, `updateToken` and `clear` are `@Synchronized`; reads stay lock-free on one `@Volatile` reference to an immutable `StoredSession` data class (all `val`), and `getToken`/`getSession` read it once into a local, so a reader sees one sign-in or the other, never a mix. New `updateTokenRacingClearNeverRevivesTheSession` races `updateToken` against `clear` 2000 times and asserts the session stays cleared; it passes with the fix. Mutation check by me: removing the `@Synchronized` annotations, the test failed in 1 of 3 runs, so it is sensitive to the defect it guards (then restored; `git diff` on the file is empty). This meets the backstop bar of a passing wired concurrency test plus observed failing behaviour without the fix; presence alone was not accepted. Caveat, not a gap: the race window is narrow, so the test detects removal of the fix only some of the time (about 1 in 3 runs here); it can never fail with the fix in place. The reader-snapshot half is structural (single immutable volatile read) rather than separately stress-tested; I judge that sufficient. |
| B2 | (03-03, backstop) On API 37+ the explicit localhost cleartext-off rule suppresses the platform's implicit localhost allowance | UNCERTAIN (insufficient_spec) | Rule is in the release config (file unchanged); no API 37 image to observe it, and 03-03 says so. Routed to human verification. |

**Score:** 6/7 truths verified (1 backstop truth still abstained, 0 failed, 0 behavior-unverified).

Plan-level must-haves hold as before: `SessionStorage`, `StoredSession` and both `SessionStore(context)` call sites unchanged (`StoredSession` signature intact, class delegation preserved); recovery still deletes only `smartlib_session`, `smartlib_session_fallback` and the master key alias (test-tier prohibition, enforced by `recoveryDeletesOnlyTheSessionFiles`); D-14 approval line unchanged in 03-04-SUMMARY.

### Locked-decision regression check (03-CONTEXT.md)

| Decision | Result |
|----------|--------|
| D-01, D-02 (backup off, all domains excluded) | Files untouched. Holds. |
| D-03 to D-06 (no plain path, retry once then in-memory, delete legacy file, class-name-only warning) | Create/retry/wipe code untouched; WR-02 adds read guarding only. Warning path unified in `warnStorageUnavailable`, still class name only (test asserts the secret text is absent). Holds. |
| D-07 (stable security-crypto, `@Suppress("DEPRECATION")`) | Catalog untouched; suppress still on `openSessionStorage`. Holds. |
| D-08 (debug `local.properties` override, trailing slash, blank means production) | Verified above; the validator is stricter (https any host, http only to the three debug hosts, no control characters), which narrows accepted inputs but stays inside D-08, since the debug network config blocks other cleartext anyway. Holds. |
| D-09 (release hardcoded, never reads `local.properties`) | Stronger than before: release no longer evaluates the read at all. Holds. |
| D-10 to D-13 (debug-only BASIC logger, network config split, localhost rule, master-key wipe) | Source untouched; release tests re-run green. Holds. |
| D-14 (API 26 check, ask before download) | Historical, unchanged. Holds. |

### Deferred Items

None. Replacing security-crypto (deprecated APIs) was already deferred inside CONTEXT.md and is not a gap of this phase.

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `gradle/libs.versions.toml` | `securityCrypto = "1.1.0"` | VERIFIED | Unchanged |
| `app/src/main/java/session/SessionStore.kt` | `openWithRetry`, shared read rule, encrypted-only storage, guarded reads | VERIFIED | Substantive and wired via `SessionStorage by openSessionStorage(...)`; `PrefsSessionStorage(it, ::warnStorageUnavailable)` wired |
| `app/src/main/java/session/InMemorySessionStorage.kt` | process-only storage, synchronized writers | VERIFIED | Used by `openSessionStorage` on double failure |
| `SessionStoreFallbackTest.kt` | recovery tests plus race test | VERIFIED | 16 tests, 0 failures |
| `PrefsSessionStorageTest.kt` | guarded-read tests | VERIFIED | New, 3 tests, 0 failures |
| `app/build.gradle.kts` | debug-only lazy override, release hardcoded, release host tests enabled | VERIFIED | `onVariants` debug override plus `beforeVariants` release host tests both present; `testReleaseUnitTest` runs |
| `app/src/main/java/network/ApiConfig.kt` | `normalizeBaseUrl` | VERIFIED | Unchanged, wired to Retrofit |
| `app/src/main/java/network/ApiClient.kt` | `networkInterceptors(debug)` | VERIFIED | Unchanged |
| `app/src/main/res/xml/network_security_config.xml` and debug override | release policy, debug-only localhost | VERIFIED | Unchanged |
| `AndroidManifest.xml`, `data_extraction_rules.xml`, `backup_rules.xml` | backup off and excluded | VERIFIED | Unchanged |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| `STIOrmocLibraryApp` `SessionStore(this)` | `openSessionStorage` | class delegation | WIRED | Constructor unchanged |
| `openSessionStorage` | `PrefsSessionStorage` / `InMemorySessionStorage` | `prefs?.let { ... } ?: InMemorySessionStorage()` | WIRED | Never to plain prefs |
| wipe lambda | Keystore alias | `deleteEntry(DEFAULT_MASTER_KEY_ALIAS)` | WIRED | Unchanged |
| `local.properties` | debug `API_BASE_URL` | `debugApiBaseUrl()` inside `onVariants(debug)` provider | WIRED | Observed by temporary edit; release not wired to it |
| `ApiConfig.baseUrl` | Retrofit | `baseUrl(ApiConfig.baseUrl)` | WIRED | Unchanged |
| `okHttp` builder | `BuildConfig.DEBUG` | `networkInterceptors(BuildConfig.DEBUG)` | WIRED | Unchanged |
| manifest `networkSecurityConfig` | per-variant file | resource name resolution | WIRED | Unchanged |

### Data-Flow Trace (Level 4)

Not applicable: no rendered dynamic data was added. The token flow (`save` then `getToken` via the auth interceptor) is covered by the device restore checks, and WR-02 does not change the successful-read path.

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Full debug unit suite | `./gradlew :app:testDebugUnitTest` (run by the orchestrator) | 180 tests, 0 failures, 0 errors | PASS |
| WR-01 and WR-02 tests | `:app:testDebugUnitTest --tests *SessionStoreFallbackTest --tests *PrefsSessionStorageTest --rerun-tasks` | 16 + 3 tests, 0 failures, 0 errors | PASS |
| Race test is sensitive to the fix | remove `@Synchronized` from `InMemorySessionStorage.kt`, run the race test 3 times, restore | failed in 1 of 3 runs; file restored (no git diff) | PASS (detector works, probabilistic) |
| Release host tests | `:app:testReleaseUnitTest --tests *ApiConfigTest --tests *ApiClientInterceptorsTest` | exit 0 | PASS |
| Release BuildConfig | `generateReleaseBuildConfig`, read `BuildConfig.java` | `DEBUG = false`, production URL | PASS |
| Debug override accepted | temp `api.baseUrl=http://10.0.2.2:3000`, `generateDebugBuildConfig` | BuildConfig holds that value | PASS |
| Debug override rejected | temp `api.baseUrl=http://192.168.1.20:3000`, `generateDebugBuildConfig` | fails with the allowed-hosts message | PASS |
| Bad value does not break release | same bad value, `generateReleaseBuildConfig` | succeeds | PASS |
| `local.properties` restored | md5 before equals after; `grep -c api.baseUrl` | identical; 0 | PASS |

Device checks (API 36 and API 26 emulators, human sign-ins, release logcat, debug override) were not rerun, as instructed; the SUMMARY pass/fail counts remain the device evidence.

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

All six IDs appear in at least one PLAN's `requirements:` frontmatter and in REQUIREMENTS.md. No orphaned requirements.

### Anti-Patterns Found

None. No TBD, FIXME, XXX, TODO or HACK, and no `!!`, in `app/src/main/java/session/*.kt`, `app/build.gradle.kts` or `PrefsSessionStorageTest.kt`. The only other `getSharedPreferences` is the unrelated `CatalogViewPrefs`, covered by the backup exclusions.

### Human Verification Required

1. **Backstop B2, API 37+ localhost.** Test: run the release build on an API 37 device, or record acceptance of research A6 in writing. Expected: cleartext to localhost and 127.0.0.1 refused. Why human: no API 37 image; platform behaviour not observed.
2. **Judgment-tier prohibitions (unverified-prohibition, human review recommended).** SEC-03 privacy (03-04, 03-05), SEC-06 privacy (03-05, synthetic account only), SEC-04 privacy (03-06). My non-authoritative verdict is no violation found in the repo files. The synthetic-account and device-serial claims rely on executor statements.

Removed since the prior report: the B1 InMemorySessionStorage concurrency item, now VERIFIED. `03-UAT.md` still lists it as item 1 and should be marked resolved by the orchestrator.

### Gaps Summary

No gaps and no blockers; the phase goal is achieved. Remarks, none of which change the verdict:

- **B1 detector strength (advisory):** the race test only catches removal of `@Synchronized` roughly one run in three, because the race window is small. It is a valid guard but not a deterministic one; raising the iteration count or adding a start barrier would harden it. Optional.
- **Fix-report items "requires human verification":** 03-REVIEW-FIX.md tags WR-01 to WR-04 as needing human verification. I independently exercised WR-01 (race test plus mutation), WR-02 (tests re-run) and WR-03/WR-04 (temporary `local.properties` edits, restored), so I treat them as verified. WR-03/WR-04 has no unit test, only the manual table, which I reproduced for the accept, reject and release-unaffected cases.
- **Known item, SEC-04 marked early:** 03-01 set SEC-04 complete before any restore check ran; the later device restores satisfy it.
- **Known item, `testReleaseUnitTest`:** the `androidComponents` hook is legitimate; AGP 9 disables release host tests by default and D-09 needs one.
- **Known item, API 37:** carried as backstop B2.
- **Upgrade path (warning, not a requirement miss):** a user upgrading from the alpha06 build signs in once. This matches D-04 and D-05, but no check proves alpha06 data is unreadable by design rather than by accident.
- **Process dependence:** SC3 release cleartext rejection and SC2 transfer exclusion are static proofs (aapt2 and merged manifest), correct for config rules but not observed on a device.
- **Device evidence predates fixes:** the on-device restore and logcat checks ran before the WR-01 to WR-04 commits. The only on-device-relevant change (WR-02) alters failure behaviour of reads, not successful reads; a one-off device restore re-run after the fixes would close this entirely if wanted. Optional.

---

_Verified: 2026-11-15_
_Verifier: Claude (gsd-verifier)_
