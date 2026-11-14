---
phase: 03-security-hardening
plan: 04
subsystem: security
tags: [encrypted-shared-preferences, keystore, emulator, logcat, device-verification]
requires:
  - phase: 03-security-hardening
    provides: plans 03-01 to 03-03 (hardened SessionStore, debug-only BASIC logging, cleartext and backup lockdown)
provides:
  - Device evidence on API 36 for SEC-01 (legacy file deleted, corrupt store recovers)
  - Device evidence for SEC-04 restore on API 36 (security-crypto 1.1.0)
  - Debug logging positive control for the release check in 03-05
  - D-14 approval for the API 26 image download, consumed by 03-06
affects: [03-05, 03-06]
status: complete
commits: 0
plan_head_before: 9f15e3323afbe8229b4c5f250083b254eb80a72d
plan_head_after: 9f15e3323afbe8229b4c5f250083b254eb80a72d
actuals:
  tokens: 6000
  tasks: 3
  commits: 0
tech-stack:
  added: []
  patterns: ["run-as plant-and-cold-start checks on a debuggable build", "grep counts only, no log text kept"]
key-files:
  created: []
  modified: []
key-decisions:
  - "D-14 approval: approved (download and license)"
requirements-completed: [SEC-01]
---

# Phase 3 Plan 04: API 36 device checks and D-14 approval Summary

On a real API 36 Keystore the hardened debug build deletes the old plain session file, recovers from a corrupt encrypted store to the sign-in screen without a crash, and restores a human-created session after a force-stop; the debug logger shows request lines with no Authorization or Bearer text. This plan changed no tracked source, so it has no code commits (`commits: 0` is correct; the only commit is this SUMMARY with STATE and ROADMAP).

D-14 approval: approved (download and license)

Ethan approved the roughly 1 GB API 26 image download and its Android SDK license acceptance in chat. No sdkmanager command ran in this plan and `system-images/android-26` did not exist before the approval (verify passed). The download runs in plan 03-06.

## Check results (pass/fail, counts and class names only)

| Check | Result | Detail |
|-------|--------|--------|
| Legacy file deleted at launch (SC1, D-05) | PASS | Planted synthetic `smartlib_session_fallback.xml` listed before the cold start, absent after |
| Corrupt store recovers (D-04, D-06, D-13) | PASS | App alive, 0 crash-buffer lines, 1 SessionStore warning (0 non-conforming), exception class `InvalidProtocolBufferException`, 0 fallback files, sign-in screen shown |
| Session restore after force-stop (SC4, API 36) | PASS | Cold start after human sign-in: Dashboard tab present (1), no sign-in node (0) |
| Debug logger positive control (SEC-03) | PASS | 14 request lines (`--> GET`) for the app process, 0 lines matching authorization or bearer |
| D-14 pre-approval check | PASS | `test ! -d .../system-images/android-26` exited 0 before approval |

Task 2 was a human sign-in (checkpoint, no automation against production). Dumps and pushed files were deleted from the device. No logcat text, URL, school ID, name, email or code is recorded here.

## Requirements

- SEC-01: complete (legacy file deleted and corrupt store recovered on a real Keystore).
- SEC-03: left open; the release-build logcat check is in 03-05.
- SEC-04: not re-marked. The API 36 restore passed here, but the roadmap criterion also needs the API 26 restore check, which is pending in 03-06.

## Deviations from Plan

None - plan executed exactly as written.

## Known Stubs

None.

## Threat Flags

None.

## Self-Check: PASSED

- Scratch inputs build/sec/legacy.xml and build/sec/corrupt.xml exist and are git-ignored.
- `git status --porcelain --untracked-files=no -- app gradle docs` printed nothing.
