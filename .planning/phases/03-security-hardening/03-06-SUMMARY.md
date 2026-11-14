---
phase: 03-security-hardening
plan: 06
subsystem: security
tags: [api-26, emulator, security-crypto, session-restore, minsdk, device-verification]
requires:
  - phase: 03-security-hardening
    provides: plans 03-01 to 03-05 (hardened SessionStore, security-crypto 1.1.0, D-14 approval)
provides:
  - API 26 (minSdk) device evidence that the hardened build creates its encrypted store and cold-starts to sign-in
  - API 26 device evidence that a human-created session restores after force-stop and cold start
  - Sti_Api26 AVD kept for later minSdk checks
affects: []
status: complete
commits: 0
plan_head_before: 5cd8cc996868d15e9f69a524e811a4de8c103237
plan_head_after: 5cd8cc996868d15e9f69a524e811a4de8c103237
actuals:
  tokens: 5000
  tasks: 2
  commits: 0
tech-stack:
  added: []
  patterns: ["sdkmanager image download in the background, boot polled on sys.boot_completed", "uiautomator dump grep for a tab label, dump deleted after"]
key-files:
  created: []
  modified: []
key-decisions:
  - "Sti_Api26 AVD is kept (not deleted) for later minSdk re-tests"
requirements-completed: [SEC-04]
---

# Phase 3 Plan 06: API 26 restore check Summary

On an API 26 (Android 8.0, google_apis x86_64) emulator the hardened debug build on security-crypto 1.1.0 installs, creates a fresh encrypted store, cold-starts to the sign-in screen with no crash, and after one human sign-in restores the session to the Dashboard following a force-stop and cold start. This plan changed no tracked source, so `commits: 0` is correct (the only commit is this SUMMARY with STATE and ROADMAP).

## Check results (pass/fail and counts only)

| Check | Result | Detail |
|-------|--------|--------|
| D-14 precondition (approval line recorded, no `api.baseUrl` override) | PASS | approval line present in 03-04-SUMMARY, override count 0 |
| API 36 emulator stopped, no device attached | PASS | `adb devices` empty before the download |
| `system-images;android-26;google_apis;x86_64` installed | PASS | sdkmanager exit 0, image folder present |
| AVD Sti_Api26 created | PASS | listed by `emulator -list-avds` |
| Boot and `ro.build.version.sdk` is 26, `ro.kernel.qemu` is 1 | PASS | one device attached |
| `installDebug` on the API 26 emulator | PASS | installed on 1 device |
| Cold start to sign-in on API 26 (D-07) | PASS | app alive after 10 s, 0 crash-buffer lines for the app, sign-in node present |
| Session restore after force-stop and cold start (SC4, SEC-04 on API 26, D-14) | PASS | Dashboard tab present after a human sign-in |
| Crash buffer after the restore | PASS | 0 lines for the app |
| Emulator stopped, AVD kept | PASS | no emulator process or adb device afterwards |
| Tracked tree clean | PASS | `git status --porcelain --untracked-files=no -- app gradle docs` printed nothing |

The sign-in (Task 2) was a human checkpoint; nothing was automated against production. The session was left signed in on the AVD. Dumps were deleted from the device. No logcat text, URL, school ID, name, email, code or device serial is recorded here.

## License note (D-14)

sdkmanager showed no license prompt during the image install. The command was run with `yes y` piped in as a safeguard, so any prompt would have been answered y, but none appeared in the log; the image's license was therefore already accepted on this machine from an earlier install. The license files currently present under the Android SDK `licenses` folder (names only):

- android-googletv-license
- android-googlexr-license
- android-sdk-arm-dbt-license
- android-sdk-license
- android-sdk-preview-license
- google-gdk-license
- intel-android-extra-license
- mips-android-sysimage-license

I did not compare this list against its state before the download, so I cannot say whether the download added any of these files.

## Requirements

- SEC-04: complete. The API 36 restore passed in 03-04 and 03-05, and the API 26 restore passed here. REQUIREMENTS.md already showed SEC-04 as complete, so the mark-complete verb made no change.

## Deviations from Plan

None - plan executed as written. One first verify run failed only because `adb logcat -c` returned a transient "failed to clear the 'main' log" right after boot; a retry succeeded and the rerun passed.

## Known Stubs

None.

## Threat Flags

None.

## Self-Check: PASSED

- Image folder `system-images/android-26/google_apis/x86_64` exists and AVD Sti_Api26 is listed.
- plan_head_before equals the current HEAD; no tracked source changed.
