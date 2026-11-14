---
phase: "03"
slug: "security-hardening"
status: verified
# threats_open = count of OPEN threats at or above workflow.security_block_on severity (the blocking gate)
threats_open: 0
asvs_level: 1
created: "2026-11-15"
---

# Phase 03 — Security

> Per-phase security contract: threat register, accepted risks, and audit trail.

---

## Trust Boundaries

| Boundary | Description | Data Crossing |
|----------|-------------|---------------|
| App process -> device storage | Session persisted by SessionStore | JWT and identity (high) |
| Device -> cloud backup / device transfer | Android backup and D2D transfer | App data incl. session prefs (high) |
| App -> production API | HTTPS through OkHttp | Bearer token, student data (high) |
| Build config -> generated BuildConfig | Debug `api.baseUrl` override from git-ignored local.properties | Base URL (medium) |
| Emulator app data and UI -> agent shell -> repo or vault | Device checks during verification | Possible session or personal data (medium) |

---

## Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation | Status |
|-----------|----------|-----------|----------|-------------|------------|--------|
| T-03-01 | Information Disclosure | SessionStore plain-prefs fallback | high | mitigate | 0 `getSharedPreferences` in session/; memory-only fallback; legacy file deleted (`legacyFallbackFileIsDeletedBeforeTheFirstOpen`); WR-02 write guard stays memory-only | closed |
| T-03-02 | Information Disclosure | Log.w on storage failure | medium | mitigate | Warnings carry `javaClass.simpleName` only (`warningsCarryOnlyTheExceptionClassName`) | closed |
| T-03-03 | Tampering | Recovery wipe deleting unrelated data | low | mitigate | `recoveryDeletesOnlyTheSessionFiles` | closed |
| T-03-04 | Denial of Service | Keystore permanently broken on one device | low | accept | D-04: in-memory session for the run | closed |
| T-03-05 | Information Disclosure | HttpLoggingInterceptor in release | high | mitigate | `releaseAddsNoLoggingInterceptor`, `debugAddsOneBasicLogger`; single logger in ApiClient.kt; release logcat check (03-05) | closed |
| T-03-06 | Tampering | Debug override leaking into release | high | mitigate | Release `API_BASE_URL` is the production literal; release ApiConfigTest (03-02, 03-05) | closed |
| T-03-07 | Tampering | `api.baseUrl` injection or non-HTTP scheme | low | mitigate | Two `require` checks in app/build.gradle.kts | closed |
| T-03-08 | Information Disclosure | Real credentials sent to a debug server | medium | mitigate | Docs warning; synthetic credentials in the 03-05 override check | closed |
| T-03-09 | Information Disclosure | Session prefs in backup or device transfer | high | mitigate | `allowBackup="false"`; exclude-all rules (9 + 18 excludes); aapt2 check on release APK | closed |
| T-03-10 | Information Disclosure / Tampering | Cleartext HTTP in release | high | mitigate | Main network config has no cleartext element or 10.0.2.2; local hosts only in src/debug | closed |
| T-03-11 | Information Disclosure | Android 17 implicit localhost cleartext | low | accept | Loopback only; release never targets loopback (D-09); A6 accepted in UAT test 2 | closed |
| T-03-12 | Information Disclosure | logcat and UI dumps during checks | medium | mitigate | Output kept in shell variables; SUMMARYs hold counts and pass/fail; privacy scan clean (03-07) | closed |
| T-03-13 | Denial of Service | Test account lockout on production | low | mitigate | One human sign-in, no automated sign-in | closed |
| T-03-14 | Tampering | Planting files via run-as | low | accept | Debuggable test build and synthetic inputs only | closed |
| T-03-15 | Information Disclosure | Token or credentials reaching the local server | medium | mitigate | Sign out first; synthetic credentials; server bound to 127.0.0.1 (03-05) | closed |
| T-03-16 | Tampering | local.properties left with the override | medium | mitigate | Restore gate; `api.baseUrl` absent from local.properties now (0 matches) | closed |
| T-03-17 | Spoofing | Debug-key-signed release APK escaping | low | accept | Lives in git-ignored build/sec; Phase 6 adds real signing | closed |
| T-03-18 | Tampering | System image download and license acceptance | low | mitigate | Only after recorded D-14 approval; sdkmanager over HTTPS with checksum | closed |
| T-03-19 | Denial of Service | Test account lockout or device sign-in gate | low | mitigate | One human sign-in; retry-once rule | closed |
| T-03-20 | Information Disclosure | Device re-check reading emulator data | medium | mitigate | Read-only, no sign-in; counts and PASS only (03-07 Task 1) | closed |
| T-03-21 | Information Disclosure | Real session left on an emulator after a future check | medium | mitigate | End-of-run clear step in the visual-verification skill; test-account rule in build-and-testing wiki | closed |
| T-03-22 | Information Disclosure | Token, email or serial in phase folder or wiki | medium | mitigate | Scan with 4 positive controls, clean after the SUMMARY was written | closed |
| T-03-23 | Tampering | Command landing on the wrong or two emulators | low | mitigate | Idle check, one-device and API-level asserts (03-07 Task 1) | closed |
| T-03-24 | Information Disclosure | Real account's server-side session after local wipe | low | accept | Token gone from all controlled devices; server session outside the app's scope | closed |
| T-03-SC | Tampering | Dependency and package installs | low | accept | Only the first-party security-crypto bump (Google Maven); no other installs | closed |

*Status: open · closed · open — below high threshold (non-blocking)*
*Severity: critical > high > medium > low — only open threats at or above workflow.security_block_on count toward threats_open*
*Disposition: mitigate (implementation required) · accept (documented risk) · transfer (third-party)*

---

## Accepted Risks Log

| Risk ID | Threat Ref | Rationale | Accepted By | Date |
|---------|------------|-----------|-------------|------|
| AR-03-01 | T-03-04 | Broken Keystore degrades to an in-memory session for the run (D-04) | Ethan (CONTEXT D-04) | 2026-11-15 |
| AR-03-02 | T-03-11 | Implicit loopback cleartext reaches only the device itself | Ethan (UAT test 2, A6) | 2026-11-15 |
| AR-03-03 | T-03-14 | run-as planting needs the debuggable build | Plan 03-04 disposition | 2026-11-15 |
| AR-03-04 | T-03-17 | Debug-signed release APK stays in git-ignored build/sec until Phase 6 | Plan 03-05 disposition | 2026-11-15 |
| AR-03-05 | T-03-24 | Server-side session of the real account not revoked by the app; revoking it (sign-out on all devices or password change) is the account owner's call | Plan 03-07 disposition | 2026-11-15 |
| AR-03-06 | T-03-SC | Only a first-party version bump; no new packages | Plan dispositions | 2026-11-15 |

*Accepted risks do not resurface in future audit runs.*

---

## Security Audit Trail

| Audit Date | Threats Total | Closed | Open | Run By |
|------------|---------------|--------|------|--------|
| 2026-11-15 | 25 | 25 | 0 | gsd-secure-phase (orchestrator, L1 grep + 185 unit tests) |

---

## Sign-Off

- [x] All threats have a disposition (mitigate / accept / transfer)
- [x] Accepted risks documented in Accepted Risks Log
- [x] `threats_open: 0` confirmed
- [x] `status: verified` set in frontmatter

**Approval:** verified 2026-11-15
