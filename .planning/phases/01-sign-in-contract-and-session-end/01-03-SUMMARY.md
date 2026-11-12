---
phase: 01-sign-in-contract-and-session-end
plan: 03
subsystem: auth
tags: [sign-in, contract, gson, retrofit, junit, docs]
requires: [01-01, 01-02]
provides:
  - loginRequestFor pure sign-in body builder (data/LoginFlow.kt)
  - LoginRequestBodyTest pinning the body (Gson) and the wire request (POST, endpoint, no bearer)
  - Bug report, wiki and CONCERNS.md corrected to the 2026-11-12 live probe
affects: []
tech-stack:
  added: []
  patterns: [pure request builder pinned by a Gson test and an interceptor-stubbed wire test]
key-files:
  created:
    - app/src/test/java/com/example/stismartlib/LoginRequestBodyTest.kt
  modified:
    - app/src/main/java/data/LoginFlow.kt
    - app/src/main/java/data/LibraryRepository.kt
    - docs/bugs/2026-10-12-sign-in-login-as.md
    - docs/wiki/authentication-and-session.md
    - .planning/codebase/CONCERNS.md
key-decisions:
  - "Body stays {school_id, password, portal: user}; no login_as, because a role guess can cost a sign-in attempt"
requirements-completed: [REL-05, TEST-04]
status: complete
commits: 2
plan_head_before: 988a79e3a806be04c8f219f0ded30708caf646d3
plan_head_after: b2cbbbfe873e8ecd8d914393ab01d903cc9eb636
actuals:
  tokens: 5000
  tasks: 2
  commits: 2
completed: 2026-11-12
---

# Phase 1 Plan 03: Sign-in body pinned to the live contract Summary

The sign-in body now comes from one pure `loginRequestFor()`, pinned by a test at the Gson level and on the wire, and the stale October bug report, wiki and concerns list say what the code does.

## Accomplishments

- `loginRequestFor(schoolId, password)` in `data/LoginFlow.kt` builds `school_id` (trimmed, upper-cased), `password` and `portal: "user"`, with no `login_as`. `LibraryRepository.login` uses it; the `PORTAL_USER` constant and the `LoginRequest` import moved out of the repository. `endLocalSession()` still runs before the request.
- `LoginRequestBodyTest` (3 tests): exact key set and values via Gson, trim and upper-case, and a wire case through the real `ApiClient.authInterceptor` asserting POST to `/api/v1/auth/login`, a null Authorization header while an old token is stored, and the same JSON body.
- Bug report: status rewritten to "Resolved by server change", resolution section with the six-row 2026-11-12 probe table (fake ID only), headings marked "no longer reproduces", stale `authenticatePortal` references replaced, "Possible Fix" replaced by "Fix".
- Wiki: sign-in step cites `loginRequestFor`, `LoginRequestBodyTest` and the probe; session-end bullet covers `endSessionIfNeeded`, the stale-token rule, bare-401 copy, `SessionEndMappingTest`, `shouldReturnToSignIn`; logout bullet cites `LogoutClearsStateTest`.
- CONCERNS.md: exactly three "Resolved 2026-11-12 (Phase 1)" bullets and a new open entry "Offline cold start can escape restoreSession" (documented only, no code change).
- Full suite: 130 tests, 0 failures (127 before, plus 3).

## Task Commits

1. Task 1 (loginRequestFor, repository call site, LoginRequestBodyTest): `c61480c`
2. Task 2 (bug report, wiki, CONCERNS.md): `b2cbbbf`

## Deviations from Plan

None - plan executed exactly as written. The RED step was the test file failing to compile without `loginRequestFor`; it was written first but its failing compile was not run as a separate Gradle invocation.

## Pending human check (end of phase, for /gsd-verify-work)

Task 1's emulator check was not run here: a real student signs in with the password and emailed code (closes ROADMAP success criterion 1 and research assumption A5), then at most one wrong password shows "Invalid Student ID / Employee ID or password." Record pass or fail only; no ID, name, email or code. The 01-02 emulator redirect check (assumption A4) is also still pending.

## Known Stubs

None.

## Threat Flags

None. T-01-07, T-01-08 and T-01-09 are mitigated as planned; docs contain only the fake ID `00000000000`.

## Self-Check: PASSED

`LoginRequestBodyTest.kt` exists; commits `c61480c` and `b2cbbbf` are on the branch; acceptance greps pass (`loginRequestFor` declared and used, `PORTAL_USER` gone from the repository, three resolved bullets, doc gates); full unit suite green.
