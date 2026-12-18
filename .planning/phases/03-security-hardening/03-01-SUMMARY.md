---
phase: 03-security-hardening
plan: 01
subsystem: auth
tags: [security-crypto, EncryptedSharedPreferences, session-storage, android-keystore]
requires:
  - phase: 02-repository-split
    provides: SessionStorage interface and SessionStore call sites kept unchanged
provides:
  - Fail-closed session storage: encrypted prefs only, memory-only last resort, no plain fallback
  - openWithRetry pure recovery function and shared storedSessionOrNull read rule
  - security-crypto 1.1.0 stable
affects: [03-04, 03-06]
status: complete
commits: 2
plan_head_before: 5bb4dedde7b88488670d9e32d462611d01706e97
plan_head_after: 29c06dbfc2859b083487c2ceef3c7b2418f843b5
actuals:
  tokens: 4784
  tasks: 2
  commits: 2
tech-stack:
  added: []
  patterns: ["Pure retry function with injected side effects so JVM tests cover Android recovery logic", "Class delegation (SessionStorage by openSessionStorage) keeps constructor and callers unchanged"]
key-files:
  created:
    - app/src/main/java/session/InMemorySessionStorage.kt
    - app/src/test/java/com/example/stismartlib/SessionStoreFallbackTest.kt
  modified:
    - app/src/main/java/session/SessionStore.kt
    - gradle/libs.versions.toml
    - docs/wiki/authentication-and-session.md
    - docs/wiki/build-and-testing.md
    - docs/wiki/known-gaps.md
key-decisions:
  - "D-03/D-04: a failed encrypted open ends in InMemorySessionStorage, never plain prefs"
  - "D-05: smartlib_session_fallback is deleted at every launch before the first open, never read"
  - "D-06: warnings carry only the exception simple class name"
  - "D-07/D-13: security-crypto 1.1.0; recovery wipes smartlib_session and the _androidx_security_master_key_ alias, retries once"
requirements-completed: [SEC-01, SEC-04]
---

# Phase 3 Plan 01: Fail-closed session storage Summary

The session token is now written only to EncryptedSharedPreferences; if that store cannot be opened it is wiped with its master key and retried once, otherwise the session lives in process memory only. security-crypto moved from 1.1.0-alpha06 to the stable 1.1.0.

## Accomplishments

- `openWithRetry` (pure, internal): deletes the legacy plain file first, tries the open, on failure wipes the store file and Keystore alias and retries exactly once, returns null after two failures. Each delete is guarded so a failing cleanup warns (class name only) and never blocks launch.
- `SessionStore(context)` now delegates to `openSessionStorage`; the plain-prefs branch and `getSharedPreferences` are gone. Constructor, `SessionStorage` interface and both call sites are unchanged.
- `InMemorySessionStorage` holds one immutable `StoredSession` in a `@Volatile` field; both stores share `storedSessionOrNull` so read rules cannot drift.
- 15 tests in `SessionStoreFallbackTest`; full debug unit suite is 171 tests, 0 failures (156 existing + 15 new).
- Wiki pages corrected: no plain fallback, stable library, deprecation noted as deferred.

## Verification

- `./gradlew :app:testDebugUnitTest`: 171 tests, 0 failures, 0 errors.
- Emulator (Pixel_5, API 36): `installDebug` succeeded on 1.1.0, cold start did not crash (process alive after 8 s, crash buffer empty). The cold start showed the sign-in screen with the "Please sign in again to continue." banner, not the Dashboard, so an older build's session was not restored in this check; restore after restart is covered in 03-04 (API 36) and 03-06 (API 26).
- All acceptance greps pass, including interface hash, unchanged callers and zero new `!!`.

## Deviations from Plan

None - plan executed as written. Notes:
- The `?: InMemorySessionStorage()` gate forced a small restructure of the fallback line (`prefs?.let { PrefsSessionStorage(it) } ?: InMemorySessionStorage()`); behaviour is as planned.
- The two deprecated imports (EncryptedSharedPreferences, MasterKey) still raise import-level deprecation warnings; the plan required function-level `@Suppress` only, which covers the usages.
- Also trimmed the backup bullet in known-gaps.md so it no longer mentions the removed plain fallback file.

## Known Stubs

None.

## Threat Flags

None.

## Self-Check: PASSED

- FOUND: app/src/main/java/session/InMemorySessionStorage.kt, app/src/test/java/com/example/stismartlib/SessionStoreFallbackTest.kt
- FOUND commits: 16b6061, 29c06db
