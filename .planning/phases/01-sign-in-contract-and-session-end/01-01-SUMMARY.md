---
phase: 01-sign-in-contract-and-session-end
plan: 01
subsystem: auth
tags: [session, jwt, okhttp, retrofit, junit]
requires: []
provides:
  - SessionStorage seam (JVM-testable) implemented by SessionStore
  - ApiClient.endSessionIfNeeded with stale-token guard, used by unwrap, downloadPdf and the attendance PNG path
  - Shared test doubles (FakeSessionStore, signedInSession, stubLibraryApi)
  - SessionEndMappingTest (TEST-03)
affects: [01-02, 01-03]
tech-stack:
  added: []
  patterns: [interceptor-stubbed Retrofit for JVM tests, stale-token guard on session-ending replies]
key-files:
  created:
    - app/src/test/java/com/example/stismartlib/support/TestDoubles.kt
    - app/src/test/java/com/example/stismartlib/SessionEndMappingTest.kt
  modified:
    - app/src/main/java/session/SessionStore.kt
    - app/src/main/java/network/ApiClient.kt
    - app/src/main/java/data/LibraryRepository.kt
key-decisions:
  - "SessionStorage interface lives in SessionStore.kt; all test doubles in one TestDoubles.kt (plan-recorded layout deviation)"
  - "Stale session-ending reply throws a plain REQUEST_FAILED ApiException rather than returning a code"
requirements-completed: [REL-03, REL-04, TEST-03]
status: complete
commits: 2
plan_head_before: 488a2428a8747144119546b784a7dceabcc329fc
plan_head_after: 2603c47d760a9bc8e35a3b532a83b3b6acc02cf8
actuals:
  tokens: 9000
  tasks: 2
  commits: 2
completed: 2026-11-12
---

# Phase 1 Plan 01: Session-end contract Summary

A session-ending reply on any response path (JSON envelope, PDF download, attendance PNG) now ends the session through one helper, `ApiClient.endSessionIfNeeded`, and only when the reply belongs to the token still stored.

## Accomplishments

- Tracer: a stubbed JWT_INVALID reply goes through the real auth interceptor, `ApiClient.unwrap` and the production callback wiring, and leaves `LibraryRepository` signed out with `sessionEndReason` set. `LibraryRepository` constructs fine on the plain JVM (assumption A1 held; no Robolectric or MockK added).
- `ApiClient.endSessionIfNeeded` reuses `isAuthHandshakePath`, `resolveErrorCode` and `endsSession`. A stale reply (older token) throws `ApiException` with `REQUEST_FAILED`, so no screen shows session-ended copy to the account still signed in.
- A bare 401 on a protected route now reads "Your session has ended. Please sign in again."; on sign-in paths it stays "Invalid student ID or password."
- `downloadPdf` and `loadAttendancePass` end the session on a session-ending reply; `loadAttendancePass` writes no pass once `session.isAuthenticated` is false, and now rethrows `CancellationException`.
- `SessionEndMappingTest`: 13 tests (coded 401/403, bare 401 protected vs sign-in, role denial, stale token on JSON and raw paths, raw coded and bare replies). Full suite: 117 tests, 0 failures (104 existing, plus the new 13).

## Task Commits

1. Task 1 (tracer, seam): `fd8d2f7`
2. Task 2 (helper, stale-token guard, raw paths): `2603c47`

## Deviations from Plan

None - plan executed exactly as written. The two layout deviations from PATTERNS.md (interface inside SessionStore.kt, one TestDoubles.kt) were already recorded in the plan.

TDD note: the production change in Task 2 was written before the new test cases were run, so the RED step was not observed as a separate failing run for those cases; each case passes against the final code.

## Known Stubs

None.

## Threat Flags

None. No new endpoints or trust boundaries; T-01-01, T-01-02, T-01-03 and T-01-10 are mitigated as planned.

## Notes

- `loadAttendancePass` is not driven by a unit test (it uses the lazily built production `ApiClient.api`). The ordering guard is pinned by the scoped awk gate and the raw-bare test, which asserts the repository is signed out when the helper returns.
- `graphify update .` run; graphify-out is gitignored.

## Self-Check: PASSED

Created files exist; commits `fd8d2f7` and `2603c47` are on branch; all acceptance gates and the full unit suite pass.
