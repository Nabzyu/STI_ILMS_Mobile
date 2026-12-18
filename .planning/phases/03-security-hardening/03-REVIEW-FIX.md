---
phase: 03-security-hardening
fixed_at: 2026-11-15T00:00:00Z
review_path: .planning/phases/03-security-hardening/03-REVIEW.md
iteration: 1
findings_in_scope: 4
fixed: 4
skipped: 0
status: all_fixed
---

# Phase 3: Code Review Fix Report

**Fixed at:** 2026-11-15
**Source review:** .planning/phases/03-security-hardening/03-REVIEW.md
**Iteration:** 1

**Summary:**
- Findings in scope: 4 (WR-01 to WR-04; IN-01 to IN-04 are out of scope for `critical_warning`)
- Fixed: 4
- Skipped: 0

Verification ran in the main checkout (no worktree), by `./gradlew :app:testDebugUnitTest` before each commit and `:app:testReleaseUnitTest --tests ApiConfigTest` after the build script change. Final counts: 180 debug unit tests, 0 failures (176 before, plus 4 new); 5 release ApiConfigTest tests, 0 failures.

## Fixed Issues

### WR-01: InMemorySessionStorage.updateToken can resurrect a session cleared concurrently

**Files modified:** `app/src/main/java/session/InMemorySessionStorage.kt`, `app/src/test/java/com/example/stismartlib/SessionStoreFallbackTest.kt`
**Commit:** 94cde25
**Status:** fixed: requires human verification (concurrency logic)
**Applied fix:** `save`, `updateToken` and `clear` are `@Synchronized`, so the read-modify-write in `updateToken` cannot interleave with `clear()`. Reads stay lock-free through the `@Volatile` snapshot. New test `updateTokenRacingClearNeverRevivesTheSession` races the two 2000 times; it can only fail without the fix, never with it.

### WR-02: Reads and writes on the encrypted store are unguarded; only `create` has the recovery path

**Files modified:** `app/src/main/java/session/SessionStore.kt`, `app/src/test/java/com/example/stismartlib/PrefsSessionStorageTest.kt` (new)
**Commit:** 24bee5f (reads), c031727 (writes)
**Status:** fixed: requires human verification (error-handling logic)
**Applied fix:** `PrefsSessionStorage` is now `internal` and takes a `warn` callback. `getToken()` and `getSession()` run through `readOrNull`, which catches `Exception`, warns with the exception class name only (tag `SessionStore`, two-argument `Log.w`) and returns null (signed out). `userType()` and `updateToken()` go through those reads, so they no longer throw either. No `!!`; no coroutines involved, so no `CancellationException` handling was needed. Writes were added in c031727 at the user's request: when `save`, the `updateToken` commit or `clear` throws or `commit()` returns false, the store warns with the class name only, switches to an `InMemorySessionStorage` seeded with the still-readable session, logs "Session kept in memory for this run", and applies the write there; later calls stay in memory. Sign-in keeps working for the run, sign-out still signs out, and nothing goes to a plain file (D-04, D-06). Five write-failure tests cover save (throw and false), clear, token renewal, and staying in memory. The read-path tests use a `SharedPreferences` proxy that throws on every call and check signed-out reads, no throw from `updateToken`, and a class-name-only warning.

### WR-03: A bad `api.baseUrl` in local.properties fails the release build

**Files modified:** `app/build.gradle.kts`
**Commit:** f582952
**Status:** fixed: requires human verification (build script logic)
**Applied fix:** The `local.properties` read and all validation moved into `debugApiBaseUrl()`, which is evaluated only through a provider handed to `androidComponents.onVariants` for the debug variant (`buildConfigFields.put`). The eager read and the `buildTypes.debug` `buildConfigField` are gone, so release (and anything that does not generate the debug BuildConfig) never touches the key. The check now rejects any ISO control character plus quote and backslash.

### WR-04: Debug override accepts URLs the debug network config will then block

**Files modified:** `app/build.gradle.kts`
**Commit:** f582952 (same commit as WR-03, as requested)
**Status:** fixed: requires human verification (build script logic)
**Applied fix:** The value must parse as a `URI` and be `https://` with any host, or `http://` only for `10.0.2.2`, `localhost`, `127.0.0.1`. The error names the allowed hosts. A comment ties the host set to `app/src/debug/res/xml/network_security_config.xml`.

**Manual check of WR-03/WR-04** (temporary `local.properties` edits, restored byte-for-byte; md5 identical before and after; no override value committed):

| `api.baseUrl` | `generateDebugBuildConfig` |
|---|---|
| `http://192.168.1.20:3000` | fails with the host message |
| `notaurl` | fails with the host message |
| value with an embedded `\n` | fails with the control-character message |
| `http://10.0.2.2:3000` | succeeds; BuildConfig holds `http://10.0.2.2:3000` (ApiConfig adds the slash) |
| `http://192.168.1.20:3000` | `:app:assembleRelease` still succeeds |

No unit test was added for WR-03/WR-04: the logic lives in the Gradle script, which has no test harness here; the table above is the check.

---

_Fixed: 2026-11-15_
_Fixer: Claude (gsd-code-fixer)_
_Iteration: 1_
