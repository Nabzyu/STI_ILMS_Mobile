---
phase: 03-security-hardening
plan: 02
subsystem: network
tags: [buildconfig, local-properties, okhttp, logging, api-base-url]
requires:
  - phase: 03-security-hardening
    provides: plan 03-01 (serial Gradle use of the single module)
provides:
  - Debug-only API base URL override from local.properties; release pinned to production
  - normalizeBaseUrl (trim plus one trailing slash)
  - ApiClient.networkInterceptors(debug) gate: release has no HTTP logger, debug logs at BASIC
  - Release host unit tests enabled (testReleaseUnitTest)
affects: [03-05]
status: complete
commits: 2
plan_head_before: 948c0955c0c53285810e169ca0d6101530daaa12
plan_head_after: 4041ae41e8413c92d5b4793f0e0e259fcc864152
actuals:
  tokens: 4500
  tasks: 2
  commits: 2
tech-stack:
  added: []
  patterns: ["providers.fileContents for a git-ignored optional input", "Pure interceptor-list function so JVM tests prove build-variant behaviour"]
key-files:
  created:
    - app/src/test/java/com/example/stismartlib/ApiClientInterceptorsTest.kt
  modified:
    - app/build.gradle.kts
    - app/src/main/java/network/ApiConfig.kt
    - app/src/main/java/network/ApiClient.kt
    - app/src/test/java/com/example/stismartlib/ApiConfigTest.kt
    - docs/wiki/networking-and-api.md
    - docs/wiki/build-and-testing.md
    - docs/wiki/known-gaps.md
key-decisions:
  - "D-08/D-09: debug API_BASE_URL comes from optional api.baseUrl in local.properties; release field is the production literal and never references the override"
  - "D-10: only debug registers HttpLoggingInterceptor, pinned at BASIC"
  - "AGP 9 disables release host unit tests by default; enabled via androidComponents hostTests so D-09 has a release-variant test"
requirements-completed: [SEC-06]
---

# Phase 3 Plan 02: Debug-only API URL and debug-only HTTP logging Summary

A debug build now follows an optional `api.baseUrl` in git-ignored `local.properties` (absent or blank means production) while release is always the hardcoded production URL, and only debug builds log HTTP, at BASIC.

## Accomplishments

- `app/build.gradle.kts` reads `local.properties` through `providers.fileContents`, validates the value (must start with http:// or https://, no quotes or backslashes) and feeds it to the debug `buildConfigField` only. The release field uses `prodApiBaseUrl`; the defaultConfig copy is gone.
- `normalizeBaseUrl` trims and adds one trailing slash only if missing; `ApiConfig.baseUrl` uses it.
- `ApiClient.networkInterceptors(debug)` returns just the auth interceptor in release, and auth plus one BASIC logger in debug; the okHttp builder registers that list. `ApiClient.kt` is still the only file that builds an `OkHttpClient` or `HttpLoggingInterceptor`.
- Wiki pages updated: override steps and safety note, logging bullet, release test command; the release-logging known-gap removed.

## Verification

- `./gradlew :app:testDebugUnitTest`: 176 tests, 0 failures (171 from 03-01 + 3 normalizeBaseUrl + 2 interceptor tests; the Assume-guarded production test ran and passed).
- `:app:testReleaseUnitTest --tests ApiConfigTest` passes, also with `api.baseUrl=http://10.0.2.2:8765` present in local.properties.
- With that override: generated debug BuildConfig has the override, generated release BuildConfig has the production URL. After removing it, the next debug build is production again. `api.baseUrl=ftp://bad.example` fails `:app:help` with "api.baseUrl must start with http:// or https://". local.properties was restored after each check and holds no api.baseUrl.
- All acceptance greps pass.

## Deviations from Plan

**1. [Rule 3 - Blocking] Release unit test task did not exist**
- **Found during:** Task 1 verify
- **Issue:** AGP 9.0.1 creates no `testReleaseUnitTest` task by default, so the plan's release ApiConfigTest commands could not run.
- **Fix:** `androidComponents { beforeVariants(selector().withBuildType("release")) { variant -> variant.hostTests[HostTestBuilder.UNIT_TEST_TYPE]?.enable = true } }` in `app/build.gradle.kts`. (`enableUnitTest` no longer exists in AGP 9.)
- **Files modified:** app/build.gradle.kts
- **Commit:** 1affa8e

Note: the project does not use the Gradle configuration cache, so the "interleaved edit" check was exercised as ordinary rebuilds; `providers.fileContents` keeps it correct if the cache is enabled later.

## Deferred to later plans

- SEC-03 is not marked complete: its proof also needs the release logcat check on a real build with a debug positive control (03-04 / 03-05). This plan covers only the code half and the two interceptor tests.

## Known Stubs

None.

## Threat Flags

None.

## Self-Check: PASSED

- FOUND: app/src/test/java/com/example/stismartlib/ApiClientInterceptorsTest.kt
- FOUND commits: 1affa8e, 4041ae4
