---
phase: 03-security-hardening
plan: 05
subsystem: security
tags: [release-build, logcat, cleartext, api-baseurl, device-verification, emulator]
requires:
  - phase: 03-security-hardening
    provides: plans 03-02 to 03-04 (debug-only logging, cleartext lockdown, signed-in API 36 session)
provides:
  - Device evidence on API 36 that a release build ignores a debug api.baseUrl override, restores the session, and logs no HTTP traffic
  - Device evidence that a debug build follows the override over local cleartext
affects: [03-06]
status: complete
commits: 0
plan_head_before: 008523c10160701577d95e876927eccff130590b
plan_head_after: 008523c10160701577d95e876927eccff130590b
actuals:
  tokens: 9000
  tasks: 2
  commits: 0
tech-stack:
  added: []
  patterns: ["Release APK zipaligned and signed with the SDK debug key for on-device testing only", "Local python http.server as a synthetic backend, bound to 127.0.0.1"]
key-files:
  created: []
  modified: []
key-decisions:
  - "Signing used the apksigner jar directly (the plan's documented fallback) instead of apksigner.bat"
requirements-completed: [SEC-03, SEC-05, SEC-06]
---

# Phase 3 Plan 05: Release and debug override device checks Summary

On API 36 a release build, with a debug `api.baseUrl` override sitting in local.properties, still carries the production URL, restores the signed-in session across an update and two force-stops, and writes no HTTP-library or request lines to logcat; a debug build with the override sends its sign-in request over cleartext to a local server. This plan changed no tracked source, so `commits: 0` is correct (the only commit is this SUMMARY with STATE and ROADMAP).

## Check results (pass/fail and counts only)

| Check | Result | Detail |
|-------|--------|--------|
| Release build and release ApiConfigTest with override present (D-09) | PASS | assembleRelease and testReleaseUnitTest (ApiConfigTest) succeeded |
| Release BuildConfig is production with override present | PASS | production literal found in generated release BuildConfig |
| Release APK aligned, debug-key signed, signature verified | PASS | build/sec/app-release-debugsigned.apk (git-ignored, test only) |
| Install over signed-in debug build keeps data | PASS | `install -r` succeeded, no signature mismatch |
| Installed package is non-debuggable | PASS | 0 DEBUGGABLE matches |
| Release logcat has no HTTP log (SEC-03, D-10) | PASS | 0 okhttp lines, 0 request ("--> ") lines, over 32 lines for the app process |
| Session restored on cold start, release, API 36 (SEC-03 SC3, SEC-04 on API 36) | PASS | Dashboard tab present (1) |
| Session restored after a second force-stop (SEC-04 on API 36) | PASS | Dashboard tab present (1) |
| Sign out through the app before the override build | PASS | Drawer "Log out", confirm "Sign out", sign-in screen shown (1), Dashboard gone (0) |
| Debug build follows override, cleartext reaches local server (SEC-05 debug, SEC-06 debug) | PASS | server received 1 sign-in POST (synthetic TEST0001 and a made-up password only) |
| No token-bearing restore request reached the server | PASS | 0 `auth/me` requests |
| Debug BuildConfig holds the override, then production again | PASS | override literal present while overridden, production literal after restore |
| Cleanup | PASS | local.properties byte-identical to start (sha256 match), 0 `api.baseUrl` lines, nothing answers on 127.0.0.1:8765, app at sign-in screen on the production debug build |
| Tracked tree clean | PASS | `git status --porcelain --untracked-files=no -- app gradle docs` printed nothing |

The session was signed out through the app before the override build was installed, so no token was left on the device and none reached the local server. The server log holds 3 lines, all synthetic (the sign-in POST plus the reachability probes of this plan); no line is recorded here. Dumps were deleted from the device. No logcat text, URL, school ID, name, email or code is recorded.

## Requirements

- SEC-03: complete (release logs no HTTP traffic on a real device while restoring and calling production; debug positive control was in 03-04).
- SEC-05: complete (release half static in 03-03; debug runtime cleartext proven here).
- SEC-06: complete (release ignores the override, debug follows it).
- SEC-04: NOT marked here. The API 36 restore passed, but the API 26 restore is in 03-06.

## Deviations from Plan

**1. [Rule 3 - Blocking, planned fallback] apksigner invoked through its jar**
- **Issue:** The plan's context lists the jar form as the tooling fallback; used it directly for signing and verifying rather than `apksigner.bat`.
- **Fix:** `java -jar $BT/lib/apksigner.jar` with the same arguments. Output carried only JVM native-access warnings.
- **Files modified:** none
- **Commit:** n/a

Otherwise none - plan executed as written.

## Known Stubs

None.

## Threat Flags

None.

## Self-Check: PASSED

- build/sec/app-release-debugsigned.apk, build/sec/server.log and build/local.properties.bak exist and are git-ignored.
- plan_head_before equals the current HEAD; no tracked source changed.
