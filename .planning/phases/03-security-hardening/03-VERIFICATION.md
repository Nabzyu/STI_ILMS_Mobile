---
phase: 03-security-hardening
verified: 2026-11-15T01:40:00Z
status: human_needed
score: 7/7 must-haves verified
covered_files:
  - ".claude/skills/android-visual-verification/SKILL.md"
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
  - ".planning/phases/03-security-hardening/03-07-PLAN.md"
  - ".planning/phases/03-security-hardening/03-07-SUMMARY.md"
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
  - "docs/wiki/build-and-testing.md"
  - "gradle/libs.versions.toml"
covered_digest: "v4:sha256:fddfc221cfa139137129bd8d5703a971cd0fe083dac34e46f9b4943651e4159d"
behavior_unverified: 0
overrides_applied: 1
overrides:
  - must_have: "(03-03, backstop) On API 37+ the explicit localhost cleartext-off rule suppresses the platform's implicit localhost allowance"
    reason: "No API 37 image exists to observe it. The rule is present in the release config (static proof). The project owner accepted research assumption A6 in writing (03-UAT.md test 2)."
    accepted_by: "project owner (03-UAT.md test 2)"
    accepted_at: "2026-11-15T00:00:00Z"
re_verification:
  previous_status: human_needed
  previous_score: 6/7
  gaps_closed:
    - "G-03-3 (03-UAT.md test 3): repo-side closure verified (03-07 safeguard docs present, privacy scan clean); emulator-state claims need human confirmation"
  gaps_remaining: []
  regressions: []
advisory:
  - finding: "A failed clear() signs out for this run only; the encrypted session stays on disk and is restored on the next cold start. If a second account signs in during that run, the first account's session comes back after restart."
    category: security
    reason: "Raised by reading the WR-02 write path. Token stays encrypted, so SEC-01 holds. Needs a persistent write failure to happen. Resolve by also trying context.deleteSharedPreferences(smartlib_session) or flagging a wipe-on-next-open when clear() falls back."
    evidence_status: "none provided"
  - finding: "PrefsSessionStorage.updateToken checks getToken() outside the synchronized write, so a renewal racing a successful clear() can write a token-only entry; getToken() then returns it while getSession() is null."
    category: other
    reason: "Pre-existing before WR-02 (the check was outside before too); WR-01 fixed the same race only for InMemorySessionStorage. Token stays encrypted. Resolve by moving the signed-out check inside write()."
    evidence_status: "none provided"
human_verification:
  - test: "G-03-3 closure (03-UAT.md test 3, gap closure plan 03-07): confirm that both emulators (Sti_Api26, Pixel_5) hold no app session, and decide whether the real account's server-side device session must be revoked or its password changed"
    expected: "No shared_prefs session on either emulator; the server-side session is handled or explicitly accepted"
    why_human: "The emulator re-check is recorded only in 03-07-SUMMARY.md and the verifier may not touch emulators. 03-07 left the server-side session untouched (T-03-24, accepted). The repo-side half is verified: the skill and wiki safeguard text is present and a privacy scan of the phase folder, docs/wiki and the skill found no tokens, emails, bearer strings or serials."
  - test: "Judgment-tier prohibitions (unverified-prohibition, human review recommended): SEC-03, SEC-04, SEC-06 privacy rules for files the phase wrote, including 03-07 and the WR-02 test file"
    expected: "No logcat lines, UI dumps, URLs, school IDs, names, emails, codes or device serials in any phase file"
    why_human: "Judgment tier is never a silent pass. Non-authoritative verdict: no violation in repo files. The numeric hits in the scan are Android attribute IDs, a git hash, a Maven timestamp and pre-existing format examples. PrefsSessionStorageTest uses only the synthetic TEST0001 and 'Test Student'. The operational rule (test account only) was broken earlier, which is G-03-3 above."
---

# Phase 3: Security Hardening Verification Report

**Phase Goal:** The session token is protected at rest and never leaves the device in a backup. Release builds expose no HTTP logs and no cleartext path, and debug builds can target another API without touching release.
**Verified:** 2026-11-15
**Status:** human_needed
**Re-verification:** Yes. The prior report went stale when c031727 (WR-02 writes) changed `SessionStore.kt` and `PrefsSessionStorageTest.kt`. Plan 03-07 (gap G-03-3) also landed since then; it changed docs and process only (`git status` on `app` and `gradle` is clean, and 03-07 touched no source).

All five ROADMAP success criteria hold. The WR-02 write fallback keeps the fail-closed rule: the only `SharedPreferences` that `PrefsSessionStorage` ever gets is the `EncryptedSharedPreferences` from `openWithRetry`, the fallback is `InMemorySessionStorage` (no persistence), and once a write fails every later read and write goes to memory. Backstop B2 now passes by override (A6 accepted in writing). Status is `human_needed` only for the G-03-3 emulator and server-session confirmation and the judgment-tier privacy prohibitions. No gaps and no blockers.

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| SC1 | If encrypted storage cannot be created, the student signs in again instead of the token going to plain prefs; an old `smartlib_session_fallback` is deleted (SEC-01) | VERIFIED | The create, retry and wipe path in `openWithRetry` is unchanged. WR-02 write path (`SessionStore.kt` L101-L116): `write()` runs the edit on the encrypted `prefs`; on a throw or `commit()==false` it warns with the class name only, seeds a new `InMemorySessionStorage` from the readable session, sets `@Volatile memory`, and applies the write there. `getToken`/`getSession` check `memory` first (L129, L134), so reads defer to the fallback after a failed write. There is no plain `getSharedPreferences` in `session/`, and no other `SessionStorage` implementation exists (`InMemorySessionStorage`, `PrefsSessionStorage`, delegate `SessionStore`). `onceInMemoryLaterWritesStayInMemory` asserts one warning after save, updateToken and clear, which proves the encrypted store is not written again once in memory. `PrefsSessionStorageTest` 8 tests, `SessionStoreFallbackTest` 16 tests, 0 failures (fresh run, `--rerun-tasks`). Logged text: `Encrypted session storage unavailable: <class>` and `Session kept in memory for this run`, with no secret (tests assert `secret-abc` absent). Device evidence from 03-04 stands; WR-02 changes only failure paths. |
| SC2 | Session and login-hint prefs are excluded from cloud backup and device transfer, or backup is off (SEC-02) | VERIFIED | Manifest, `data_extraction_rules.xml` and `backup_rules.xml` unchanged since the prior report: `allowBackup="false"`, all domains excluded for cloud backup and device transfer. Static proof (03-03, aapt2 merged manifest) stands. |
| SC3 | Release makes API calls with no OkHttp lines and rejects cleartext to localhost / 10.0.2.2; debug still allows local cleartext (SEC-03, SEC-05) | VERIFIED | `ApiClient.kt` (`networkInterceptors(BuildConfig.DEBUG)`) and both network-security-config files unchanged. `ApiClientInterceptorsTest` in the green debug suite. 03-05 release logcat (0 okhttp lines) with the 03-04 debug positive control stands. |
| SC4 | security-crypto is stable, and a saved session restores after restart on API 26 and a current API (SEC-04) | VERIFIED | `libs.versions.toml` holds `securityCrypto = "1.1.0"`. WR-02 leaves the successful write and read paths as before (same keys, `commit()`, `storedSessionOrNull`); only a failed commit changes behaviour. Device restores (03-04, 03-05 API 36; 03-06 API 26) remain applicable. Not re-run on devices, as instructed. |
| SC5 | A base URL in `local.properties` points a debug build at that server; release ignores it (SEC-06) | VERIFIED | `app/build.gradle.kts` unchanged since the prior report, which exercised accept, reject and release-unaffected cases with restored `local.properties`. `ApiConfigTest` green. |
| B1 | (03-01, backstop) `InMemorySessionStorage` is safe under parallel read and write | VERIFIED | File unchanged. Race test `updateTokenRacingClearNeverRevivesTheSession` passes; the prior mutation check (fails without `@Synchronized`) stands. WR-02 reuses this class as the write fallback, and `PrefsSessionStorage.write` is itself `@Synchronized`. |
| B2 | (03-03, backstop) On API 37+ the explicit localhost cleartext-off rule suppresses the implicit localhost allowance | PASSED (override) | Override: no API 37 image; rule present in release config; A6 accepted in writing by the project owner on 2026-11-15 (03-UAT.md test 2). |

**Score:** 7/7 truths verified (1 by override, 0 behavior-unverified, 0 failed).

### Fail-closed check of the WR-02 write fallback

| Question | Answer | Evidence |
|----------|--------|----------|
| Can a write reach a plain prefs file? | No | `PrefsSessionStorage` is built only at L208 from the `openWithRetry` result, which is `EncryptedSharedPreferences.create(...)` or null. |
| Is the token written anywhere unencrypted? | No | The fallback `InMemorySessionStorage` holds one `@Volatile StoredSession` in memory and has no file or prefs access. |
| Do reads defer to the fallback after a failed write? | Yes | `memory?.let { return it.getToken() }` and the same in `getSession`; `failedClearStillSignsOut` and `failedTokenRenewalKeepsTheSessionWithTheNewToken` pass. |
| Does a failed write stop later encrypted writes? | Yes | `write()` returns early to memory when `memory` is set; `onceInMemoryLaterWritesStayInMemory` sees one warning across three writes. |
| Does the warning leak secrets? | No | Class name only; `failedSaveKeepsTheSessionInMemoryForThisRun` asserts `["SecurityException"]` while the thrown message holds a fake token. |
| Is the in-memory switch observable? | Yes | `keptInMemory` callback logs one fixed line; tests count it once. |

### Locked-decision regression check (03-CONTEXT.md)

| Decision | Result |
|----------|--------|
| D-01, D-02 (backup off, all domains excluded) | Files untouched. Holds. |
| D-03 to D-06 (no plain path, retry once then in-memory, delete legacy file, class-name-only warning) | WR-02 extends D-04 to writes: a failed write moves the run to memory, never to a plain file. Warnings class name only. Holds. |
| D-07 (stable security-crypto, `@Suppress("DEPRECATION")`) | Catalog untouched; suppress still on `openSessionStorage`. Holds. |
| D-08, D-09 (debug override, release hardcoded) | `app/build.gradle.kts` untouched since prior report. Holds. |
| D-10 to D-13 (debug-only logger, network config split, localhost rule, master-key wipe) | Source untouched. Holds. |
| D-14 (API 26 check) | Unchanged; 03-07 kept Sti_Api26. Holds. |

### Deferred Items

None.

### Advisory (New Scope, Unevidenced)

| # | Finding | Category | Why Advisory |
|---|---------|----------|--------------|
| 1 | A failed `clear()` signs out only for this run; the encrypted session is still on disk and comes back on the next cold start, including after another account signed in during that run | security | Token stays encrypted (SEC-01 holds); needs a persistent write failure; no test run red. Suggested fix: delete the `smartlib_session` file, or mark it for wipe on next open, when `clear()` falls back. |
| 2 | `PrefsSessionStorage.updateToken` does its signed-out check outside `write()`, so it can race a successful `clear()` and leave a token-only entry that `getToken()` returns | other | Pre-existing (same shape before WR-02); WR-01 fixed this race only in memory. Suggested fix: move the check inside `write()`. |

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `gradle/libs.versions.toml` | `securityCrypto = "1.1.0"` | VERIFIED | Unchanged |
| `app/src/main/java/session/SessionStore.kt` | retry open, encrypted-only storage, guarded reads, write fallback to memory | VERIFIED | Substantive; wired through `SessionStore(context) : SessionStorage by openSessionStorage(...)` |
| `app/src/main/java/session/InMemorySessionStorage.kt` | process-only storage, synchronized writers | VERIFIED | Used on double open failure and as the WR-02 write fallback |
| `SessionStoreFallbackTest.kt` | recovery and race tests | VERIFIED | 16 tests, 0 failures |
| `PrefsSessionStorageTest.kt` | read-guard and write-fallback tests | VERIFIED | 8 tests (3 read, 5 write), 0 failures |
| `app/build.gradle.kts`, `ApiConfig.kt`, `ApiClient.kt`, network configs, manifest, backup rules | as in prior report | VERIFIED | Unchanged |
| `.claude/skills/android-visual-verification/SKILL.md`, `docs/wiki/build-and-testing.md` (03-07) | end-of-run app-data clear step, test-account-only rule | VERIFIED | Diff in 4636405 adds checklist item 6, the "Clear app data on every emulator used" step and the "Device checks against production" section; no lines removed |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| `STIOrmocLibraryApp` and `PreviewScaffold` `SessionStore(...)` | `openSessionStorage` | class delegation | WIRED | Two call sites, unchanged |
| `openSessionStorage` | `PrefsSessionStorage` / `InMemorySessionStorage` | `prefs?.let { PrefsSessionStorage(it, ::warnStorageUnavailable, keptInMemory) } ?: InMemorySessionStorage()` | WIRED | Never plain prefs |
| `PrefsSessionStorage.save/updateToken/clear` | `InMemorySessionStorage` | `write(inMemory, edit)` on failed commit | WIRED | Tested by 5 write-failure tests |
| `PrefsSessionStorage.getToken/getSession` | fallback memory | `memory?.let { ... }` | WIRED | Tested |
| `ApiClient` auth interceptor | `SessionStorage.getToken()` | `ApiClient.initialize(store)` | WIRED | Unchanged |
| `local.properties` to debug `API_BASE_URL`; `okHttp` to `BuildConfig.DEBUG`; manifest to per-variant network config | as in prior report | | WIRED | Unchanged |

### Data-Flow Trace (Level 4)

Not applicable: no rendered dynamic data was added. Token flow is `save` then `getToken` via the auth interceptor; WR-02 keeps it on the encrypted store when commits succeed and in memory when they fail.

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Full debug unit suite | `./gradlew :app:testDebugUnitTest --rerun-tasks` (run by me) | BUILD SUCCESSFUL, exit 0; 185 tests, 0 failures, 0 errors, 0 skipped across 36 suites | PASS |
| WR-02 write fallback | same run, `PrefsSessionStorageTest` | 8 tests, 0 failures | PASS |
| Recovery and race | same run, `SessionStoreFallbackTest` | 16 tests, 0 failures | PASS |
| No app or gradle drift from 03-07 | `git status --porcelain -- app gradle` | empty | PASS |
| Privacy scan of phase folder, `docs/wiki`, skill | grep for JWT prefix, emails, bearer strings, emulator serials, school-ID-like numbers | 0 JWT, email, bearer, serial hits; numeric hits are Android attr IDs, a git hash, a Maven timestamp and pre-existing format examples | PASS (non-authoritative) |

Count rose from 180 to 185: c031727 added 5 write-failure tests to `PrefsSessionStorageTest`. Device checks were not run (emulators not touched, as instructed).

### Probe Execution

SKIPPED: the phase declares no `probe-*.sh` scripts.

### Requirements Coverage

| Requirement | Source Plans | Description | Status | Evidence |
|-------------|--------------|-------------|--------|----------|
| SEC-01 | 03-01, 03-04 | Token never in unencrypted storage; re-sign-in if unavailable; old fallback deleted | SATISFIED | SC1 and the fail-closed table |
| SEC-02 | 03-03 | Prefs excluded from backup and transfer, or backup off | SATISFIED | SC2 |
| SEC-03 | 03-02, 03-04, 03-05, 03-07 | Release writes no HTTP logging | SATISFIED | SC3 (privacy prohibition in human items) |
| SEC-04 | 03-01, 03-04, 03-05, 03-06, 03-07 | security-crypto stable; restore works on API 26+ | SATISFIED | SC4 |
| SEC-05 | 03-03, 03-05 | Release rejects all cleartext; localhost rules debug-only | SATISFIED | SC3, B2 by override |
| SEC-06 | 03-02, 03-05, 03-07 | Debug base URL override via `local.properties`; release always production | SATISFIED | SC5 (privacy prohibition in human items) |

No orphaned requirements.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| `app/src/main/java/session/SessionStore.kt` | 173-175 | failed `clear()` leaves encrypted data on disk | Advisory | See Advisory 1 |
| `app/src/main/java/session/SessionStore.kt` | 168-171 | check-then-write outside the lock | Advisory | See Advisory 2 |

No TBD, FIXME, XXX, TODO, HACK or `!!` in `SessionStore.kt` or `PrefsSessionStorageTest.kt`.

### Human Verification Required

1. **G-03-3 closure.** Test: confirm both emulators hold no app session (03-07 Task 1 says `pm clear` ran and a re-check passed), and decide on the real account's server-side device session, which 03-07 did not touch. Expected: no session on either emulator; server session revoked or explicitly accepted. Why human: the verifier may not touch emulators and the evidence is a SUMMARY claim.
2. **Judgment-tier privacy prohibitions (unverified-prohibition, human review recommended).** SEC-03, SEC-04, SEC-06 rules for phase files. Non-authoritative verdict: no violation in repo files; the earlier operational breach is item 1.

When item 1 is confirmed, the orchestrator should mark the G-03-3 gap in `03-UAT.md` as closed (it still reads `status: failed`).

### Gaps Summary

No gaps and no blockers. The WR-02 write fallback keeps the token on the encrypted store or in memory, never in a plain file, and the full suite passes (185/185). Two advisory items in the new write path are worth a small follow-up but do not break SEC-01, because the token stays encrypted in both cases.

---

_Verified: 2026-11-15_
_Verifier: Claude (gsd-verifier)_
