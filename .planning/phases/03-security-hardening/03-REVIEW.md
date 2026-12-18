---
phase: 03-security-hardening
reviewed: 2026-11-15T00:00:00Z
depth: standard
files_reviewed: 14
files_reviewed_list:
  - app/build.gradle.kts
  - app/src/debug/res/xml/network_security_config.xml
  - app/src/main/AndroidManifest.xml
  - app/src/main/java/network/ApiClient.kt
  - app/src/main/java/network/ApiConfig.kt
  - app/src/main/java/session/InMemorySessionStorage.kt
  - app/src/main/java/session/SessionStore.kt
  - app/src/main/res/xml/backup_rules.xml
  - app/src/main/res/xml/data_extraction_rules.xml
  - app/src/main/res/xml/network_security_config.xml
  - app/src/test/java/com/example/stismartlib/ApiClientInterceptorsTest.kt
  - app/src/test/java/com/example/stismartlib/ApiConfigTest.kt
  - app/src/test/java/com/example/stismartlib/SessionStoreFallbackTest.kt
  - gradle/libs.versions.toml
findings:
  critical: 0
  warning: 4
  info: 4
  total: 8
  necessity: 0
status: issues_found
---

# Phase 3: Code Review Report

**Reviewed:** 2026-11-15
**Depth:** standard
**Files Reviewed:** 14
**Status:** issues_found

## Summary

Reviewed the Phase 3 diff (5bb4ded..HEAD) against locked decisions D-01..D-14. The core hardening is implemented as decided: backup off with every domain excluded (D-01/D-02), the plain-text fallback removed and legacy file deleted at launch (D-03/D-05), wipe-and-retry then in-memory fallback (D-04/D-13), logging gated on `BuildConfig.DEBUG` at BASIC (D-10), release cleartext off with localhost spelled out (D-11/D-12), and `securityCrypto` at 1.1.0 (D-07). No security vulnerability or data-loss defect was found in the changed code. The findings are robustness gaps: a thread race in the new in-memory store, an unguarded read/write path on the encrypted store, a build-script validation that can break release builds, and test gaps around the DEBUG wiring.

Necessity assessment: `necessity-review.md` was not loaded; no necessity findings are reported (`necessity: 0`).

## Warnings

### WR-01: InMemorySessionStorage.updateToken can resurrect a session cleared concurrently

**File:** `app/src/main/java/session/InMemorySessionStorage.kt:22-26`
**Issue:** `updateToken` reads `saved` into a local, then writes `session.copy(token = token)`. `@Volatile` only makes single reads/writes visible; the read-modify-write is not atomic. `LibraryRepository.kt:423` calls `updateToken` from a coroutine while `ApiClient.endSessionIfNeeded` calls `clear()` on the OkHttp request thread. Interleaving `val session = saved` -> `clear()` -> `saved = session.copy(...)` leaves a signed-out user holding a live session and token. The class comment claims thread safety, but only single reads are covered. The same read-modify-write shape exists in `PrefsSessionStorage.updateToken` (SessionStore.kt:117-120, pre-existing), but the new in-memory class is the one that now claims the guarantee.
**Fix:**
```kotlin
@Synchronized override fun updateToken(token: String) { ... }
@Synchronized override fun save(...) { ... }
@Synchronized override fun clear() { saved = null }
```
(or use an `AtomicReference` with `updateAndGet { it?.copy(token = token) }`).

### WR-02: Reads and writes on the encrypted store are unguarded; only `create` has the recovery path

**File:** `app/src/main/java/session/SessionStore.kt:88-127`
**Issue:** `openWithRetry` recovers only when `EncryptedSharedPreferences.create` throws. After a successful open, `getString`/`getInt`/`commit` can still throw (Tink/`SecurityException` "Could not decrypt value" after a Keystore key change that leaves the keyset readable). `getToken()` is called from `authInterceptor` (ApiClient.kt:50) on the OkHttp thread and from restore at launch, so one such exception escapes as a non-IOException from the interceptor and fails every request, with no path to the in-memory fallback until the next process start. This hole existed before the phase, but the phase's purpose is making store failure survivable.
**Fix:** Wrap `PrefsSessionStorage` reads in a `try/catch (e: Exception)` that treats a failure as signed out and calls `warn(e.javaClass.simpleName)` (class name only, per D-06), or on read failure clear the prefs and return null.

### WR-03: A bad `api.baseUrl` in local.properties fails the release build

**File:** `app/build.gradle.kts:11-22`
**Issue:** D-09 says release never reads `local.properties`. The script reads and `require()`s the value at configuration time, for every variant. A typo (missing scheme, stray quote) in the debug-only key aborts `assembleRelease` with an unrelated-looking error. The check also does not reject control characters: `Properties.load` turns `\n` in a value into a real newline, and the embedded newline would end the generated Java string literal early. The comment says the guard prevents injection, but newlines get through.
**Fix:** Run the validation only when building debug (for example inside `buildTypes.debug`, or make the `require` lazy), and reject control characters: `require(debugApiBaseUrl.none { it.isISOControl() || it == '"' || it == '\\' })`.

### WR-04: Debug override accepts URLs the debug network config will then block

**File:** `app/build.gradle.kts:16-18`, `app/src/debug/res/xml/network_security_config.xml:4-8`
**Issue:** The build accepts any `http://` value, but debug cleartext is permitted only for `10.0.2.2`, `localhost`, `127.0.0.1`. A common value such as `http://192.168.1.20:3000` builds fine and then fails every request at runtime with "Cleartext HTTP traffic not permitted". The failure is non-obvious and looks like a server outage.
**Fix:** Either `require` that an `http://` URL has one of the three allowed hosts (or is `https://`), or add the LAN hosts to the debug-only config and document it. Smallest change is the `require` with a clear message.

## Info

### IN-01: Nothing verifies that `okHttp` passes `BuildConfig.DEBUG` into `networkInterceptors`

**File:** `app/src/test/java/com/example/stismartlib/ApiClientInterceptorsTest.kt:11-27`
**Issue:** The tests call `networkInterceptors(debug = false/true)` directly. The real wiring (`ApiClient.kt:83`, `networkInterceptors(BuildConfig.DEBUG)`) is not tested, so a change to a hardcoded `true` would pass every test and ship logging in release. The release host test is enabled in `build.gradle.kts` for `ApiConfigTest`, so a release-side assertion is cheap.
**Fix:** Add a test that runs in the release variant, for example `assumeFalse(BuildConfig.DEBUG)` plus a check that the built client has no `HttpLoggingInterceptor` (expose the client's interceptor list as `internal`).

### IN-02: Fallback tests assert weakly, and the Prefs path has no test

**File:** `app/src/test/java/com/example/stismartlib/SessionStoreFallbackTest.kt:130-131`, `SessionStore.kt:88-127`
**Issue:** Line 130 (`toSet().all { it in set }`) is subsumed by line 131 (`containsAll`) and does not prove the exact warning count. `storedSessionOrNull` is shared, but `PrefsSessionStorage.save`'s fullName fallback, `updateToken`, and `clear` duplicate `InMemorySessionStorage` logic and are covered only through the in-memory class, so drift between the two (the thing the shared helper is meant to prevent) is untested.
**Fix:** Assert the exact expected list of warnings. Optionally extract the save/updateToken rules into a shared pure function that both stores call, and test that.

### IN-03: Duplicated save/userType logic between the two stores

**File:** `app/src/main/java/session/SessionStore.kt:99-126`, `app/src/main/java/session/InMemorySessionStorage.kt:18-32`
**Issue:** The `fullName?.takeIf { it.isNotBlank() } ?: schoolId` rule and `userType()` are written twice. Only the read rule was shared.
**Fix:** Add a `storedSessionForSave(...)` helper next to `storedSessionOrNull` and use it in both `save` methods.

### IN-04: `SessionStore(context)` in `PreviewApp` runs the wipe-and-retry path

**File:** `app/src/main/java/ui/preview/PreviewScaffold.kt:54`
**Issue:** Previews build a real `SessionStore`. In layoutlib the Keystore is absent, so every preview now hits the delete-and-retry path and the `Log.w` calls. This is harmless (failures are caught) but wasteful. On-device interactive previews would run the same wipe against the real encrypted store if the first open ever fails.
**Fix:** Give `PreviewApp` an `InMemorySessionStorage()` instead of `SessionStore(context)`; `LibraryRepository` takes a `SessionStorage`.

---

_Reviewed: 2026-11-15_
_Reviewer: Claude (gsd-code-reviewer)_
_Depth: standard_
