---
phase: 03-security-hardening
plan: 03
subsystem: security
tags: [network-security-config, backup, data-extraction-rules, cleartext, aapt2]
requires:
  - phase: 03-security-hardening
    provides: plan 03-02 (serial Gradle use; assembleRelease compiles its changes)
provides:
  - Release network policy with cleartext off everywhere and an explicit localhost/127.0.0.1 off rule
  - src/debug network config override allowing cleartext to 10.0.2.2, localhost, 127.0.0.1
  - allowBackup=false with exclude-all rules (nine domains) for cloud-backup, device-transfer and full-backup-content
affects: [03-05]
status: complete
commits: 2
plan_head_before: 5dc4d8a9583f74963cb86d9d0dd2c9f3f1a65b06
plan_head_after: 46b8153f13d4b326e34ac6e738810d346a79fb62
actuals:
  tokens: 3500
  tasks: 2
  commits: 2
tech-stack:
  added: []
  patterns: ["Same-named resource in src/debug replaces the main file wholesale", "aapt2 dump on the built APK as the static proof"]
key-files:
  created:
    - app/src/debug/res/xml/network_security_config.xml
  modified:
    - app/src/main/res/xml/network_security_config.xml
    - app/src/main/AndroidManifest.xml
    - app/src/main/res/xml/data_extraction_rules.xml
    - app/src/main/res/xml/backup_rules.xml
    - docs/wiki/networking-and-api.md
    - docs/wiki/known-gaps.md
key-decisions:
  - "D-01/D-02: allowBackup=false and all nine domains excluded in both rule formats, no include"
  - "D-11/D-12: release config has no cleartext-permitting element and no 10.0.2.2; local hosts only in src/debug"
requirements-completed: [SEC-02]
---

# Phase 3 Plan 03: Cleartext and backup lockdown Summary

Release builds now reject all cleartext (explicit localhost/127.0.0.1 off for Android 17) and nothing leaves the device through backup or device transfer; local cleartext lives only in a debug source-set override.

## Commits

- 73a8b6c fix(03-03): block cleartext in release and keep local hosts in a debug override
- 46b8153 fix(03-03): turn off backup and exclude every domain from backup and transfer

## Evidence

SC3 release cleartext evidence: aapt2 dump of the release APK network_security_config (saved to build/sec/nsc-release.txt) shows base-config off, an explicit localhost/127.0.0.1 off rule, and no element that permits cleartext. The debug APK dump shows a cleartext-permitting domain-config with 10.0.2.2, localhost, 127.0.0.1.

SC2: merged release manifest has `allowBackup(0x01010280)=false` and still references dataExtractionRules, fullBackupContent and networkSecurityConfig (one each). data_extraction_rules cloud-backup and device-transfer sections and backup_rules each exclude all nine domains with `path="."`, zero include elements. Manifest diff against the phase base is 1 line removed, 1 added.

Unit tests: 176 run, 0 failures (no Kotlin changed in this plan).

## Deviations from Plan

**1. [Rule 3 - Blocking] aapt2 `--file res/xml/...` fails on the release APK**
- **Found during:** Task 1 verify
- **Issue:** Release resource optimisation shortens packaged resource paths (network_security_config is `res/8G.xml`), so the plan's literal `dump xmltree --file res/xml/<name>.xml` returns "failed to find file". The debug APK keeps full paths.
- **Fix:** Resolved each packaged path through `aapt2 dump resources` (name -> path) and ran the same assertions on it. The assertions themselves are unchanged. Helper kept in the session scratchpad, not committed. Any later check of the release APK (03-05) needs the same resolution.
- **Files modified:** none
- **Commit:** n/a

## Requirement status

- SEC-02: complete. Its proof is static by design (aapt2); device-to-device transfer itself cannot run on an emulator.
- SEC-05: NOT marked complete here. The release half is proven; the debug runtime half (a debug build reaching a local server over cleartext) is exercised in plan 03-05 Task 2.
- Unverified: on API 37+ the explicit localhost off rule is expected to suppress the platform's implicit localhost allowance (research A6); no API 37 image available (backstop).
- Accepted (T-03-11): ip6-localhost and [::1] are not named in the release config.

## Known Stubs

None.

## Threat Flags

None.

## Self-Check: PASSED

Created/modified files exist; commits 73a8b6c and 46b8153 are ancestors of HEAD.
