---
phase: 01-sign-in-contract-and-session-end
verified: 2026-11-14T13:00:00Z
status: passed
score: 6/6 must-haves verified
covered_files:
  - ".planning/phases/01-sign-in-contract-and-session-end/01-01-PLAN.md"
  - ".planning/phases/01-sign-in-contract-and-session-end/01-01-SUMMARY.md"
  - ".planning/phases/01-sign-in-contract-and-session-end/01-02-PLAN.md"
  - ".planning/phases/01-sign-in-contract-and-session-end/01-02-SUMMARY.md"
  - ".planning/phases/01-sign-in-contract-and-session-end/01-03-PLAN.md"
  - ".planning/phases/01-sign-in-contract-and-session-end/01-03-SUMMARY.md"
  - ".planning/phases/01-sign-in-contract-and-session-end/01-04-PLAN.md"
  - ".planning/phases/01-sign-in-contract-and-session-end/01-04-SUMMARY.md"
  - "app/src/main/java/data/LibraryRepository.kt"
  - "app/src/main/java/data/LoginFlow.kt"
  - "app/src/main/java/navigation/NavGraph.kt"
  - "app/src/main/java/network/ApiClient.kt"
  - "app/src/main/java/network/LibraryApi.kt"
  - "app/src/main/java/session/SessionStore.kt"
  - "app/src/test/java/com/example/stismartlib/LoginRequestBodyTest.kt"
  - "app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt"
  - "app/src/test/java/com/example/stismartlib/SessionEndMappingTest.kt"
  - "app/src/test/java/com/example/stismartlib/SessionRoutingTest.kt"
  - "app/src/test/java/com/example/stismartlib/SignOutRevokeTest.kt"
  - "app/src/test/java/com/example/stismartlib/support/TestDoubles.kt"
  - "docs/bugs/2026-10-12-sign-in-login-as.md"
  - "docs/wiki/authentication-and-session.md"
covered_digest: "v4:sha256:1b10331401c98f044fd353aa092fda2dc2549f52e8c55cf504f29b8d174c9536"
behavior_unverified: 0
overrides_applied: 0
re_verification:
  previous_status: human_needed
  previous_score: 3/5
  gaps_closed:
    - "G-01-1: sign-out then immediate re-sign-in showed 'signed in on another device' (closed by 01-04; UAT re-test passed 2026-11-14)"
    - "SC1, SC2, SC4 human checks (UAT tests 1-3 all pass on emulator against live server)"
  gaps_remaining: []
  regressions: []
---

# Phase 1: Sign-in Contract and Session End Verification Report

**Phase Goal:** A student's sign-in request is accepted by the live server. When the server ends a session, the app returns to sign-in at once, and no account data is left in memory for the next student.
**Verified:** 2026-11-14
**Status:** passed
**Re-verification:** Yes. The earlier report predated gap-closure plan 01-04 (changes to `LibraryRepository.kt`, `ApiClient.kt`, `LibraryApi.kt`, new `SignOutRevokeTest.kt`).

## Goal Achievement

### Observable Truths (ROADMAP success criteria plus 01-04 must-haves)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | Live probe settles `portal` vs `login_as`; a student signs in on the emulator with that body; bug report and wiki describe the body the code sends | VERIFIED | `loginRequestFor` (`data/LoginFlow.kt:91-92`) builds `{school_id, password, portal:"user"}`. Bug report (probe table, "No app change. Do not add `login_as`") and wiki line 28 say the same. `LoginRequestBodyTest` (3 tests, 0 failures in result XML). Real sign-in on the live server: UAT Test 1 (re-run after 01-04) passed on 2026-11-14. |
| 2 | On `JWT_INVALID`, `JWT_REQUIRED`, `ACCOUNT_DEACTIVATED`, `ACCOUNT_ACCESS_REVOKED` the student lands on sign-in with no further tap | VERIFIED | `ApiClient.endSessionIfNeeded` (`ApiClient.kt:~102`) clears the store and fires `onSessionEnded` -> `LibraryRepository.onServerSessionEnded` (`:381`) -> `endLocalSession`; `AppNavGraph` `LaunchedEffect(isAuthenticated)` calls `shouldReturnToSignIn` (`NavGraph.kt:19,32-38`). `SessionEndMappingTest` (14) and `SessionRoutingTest` (4) pass. The previously unexercised IO-thread-to-Compose redirect is covered by UAT Test 2 (pass on emulator, live server, no tap). |
| 3 | A bare 401 on a protected route ends the session; a wrong password on sign-in still shows the wrong-password message | VERIFIED | `resolveErrorCode` (`SessionErrors.kt:26-31`): bare 401 gives `SESSION_EXPIRED` off handshake paths, `INVALID_CREDENTIALS` on them; `unwrap` message split (`ApiClient.kt:~84-88`); `endsSession` ignores handshake paths. Pinned in `SessionEndMappingTest`. |
| 4 | After logout or server session end the next account sees no earlier lists, cart or viewer data; a unit test fails if any list is left uncleared | VERIFIED | `clearLocalData` (`LibraryRepository.kt:1385+`) resets cart, lists, `catalogViewer`, attendance pass, profile and flags; `endLocalSession` (`:438`) calls it and `clearPendingRecovery`. `LogoutClearsStateTest` (6) seeds every `MutableState`/`SnapshotStateList` field by reflection and names any uncleared field. Account-guarded late writes (`isStillSignedInAs`, WR-01 fixed per `01-REVIEW-DISPOSITION.md`). UAT Test 3 (A then B, sign-out and forced server end) passed. |
| 5 | Unit tests pin the sign-in body and the ApiClient mapping (coded 401, bare 401, deactivation, revoke) and pass with the existing 104 tests | VERIFIED | `LoginRequestBodyTest`, `SessionEndMappingTest` present and substantive. Result XML (newer than the sources) shows 0 failures and 0 errors for all five phase test classes: 3, 14, 6, 4, 5 tests. Full-suite count is for the orchestrator's separate run; I did not run Gradle. |
| 6 | (01-04, G-01-1) Sign-out sends one `POST api/v1/auth/device/logout` with the signed-out token as Bearer and `x-library-device: 1`, clears all local state at once, and the reply never ends a session | VERIFIED | `LibraryApi.deviceLogout` (`LibraryApi.kt:83-89`, `@Headers("x-library-device: 1")`, `@POST`, `@Header("Authorization")`). `logout()` (`LibraryRepository.kt:~535`) reads the token under `sessionWriteLock`, runs `endLocalSession()`, then `revokeServerSession(token)` on `backgroundScope` (exception handler installed, `IOException` caught, reply never unwrapped so it cannot fire `onSessionEnded`). `authInterceptor` (`ApiClient.kt:36-43`) keeps a caller-set Authorization header only off handshake paths. `SignOutRevokeTest` (5): wire shape, no-token sends nothing, renewed token sent, 404/401/500/offline all clear everything with `ended` empty and `sessionEndReason` null, a late reply leaves the next sign-in alone. UAT Test 1 re-test (sign in, sign out, sign in again on the same device): pass. |
| 7 | (01-04) No test can reach the production API through `logout()` | VERIFIED | `SignOutRevokeTest.signIn()` installs a recording `routedLibraryApi` before any `logout()`; other tests that call `logout()` either have no stored token (`LogoutClearsStateTest`, empty `FakeSessionStore`, so nothing is sent) or install `apiOverride` first (`RefreshStudentDataTest`). Sign-in requests still go out without Authorization (`LoginRequestBodyTest` green). |

**Score:** 6/6 roadmap and gap-closure truths verified (items 1-5 are the ROADMAP criteria; 6-7 are the 01-04 additions); 0 behavior-unverified.

### Required Artifacts

| Artifact | Status | Details |
|----------|--------|---------|
| `network/LibraryApi.kt` `deviceLogout` | VERIFIED | Route `api/v1/auth/device/logout`, header, suspend, `Response<Unit>`; called from `revokeServerSession`. |
| `network/ApiClient.kt` auth interceptor, `endSessionIfNeeded`, `requestCarriesCurrentToken` | VERIFIED | Substantive and wired; stale-token and no-token replies cannot end a session. |
| `data/LibraryRepository.kt` `logout`, `revokeServerSession`, `clearLocalData`, `onServerSessionEnded` | VERIFIED | Wired from `NavGraph.kt` (two `repository.logout()` call sites) and `STIOrmocLibraryApp`. |
| `data/LoginFlow.kt` `loginRequestFor` | VERIFIED | Pure builder, used by `login`, tested. |
| `navigation/NavGraph.kt` `shouldReturnToSignIn` | VERIFIED | Used by `LaunchedEffect`. |
| `session/SessionStore.kt` `SessionStorage` | VERIFIED | Interface used by `ApiClient`, repository and `FakeSessionStore`. |
| `test/.../SignOutRevokeTest.kt` (152 lines), `support/TestDoubles.kt`, other four test classes | VERIFIED | Substantive; synthetic data only (`TEST0001`, `token-a`). |
| `docs/wiki/authentication-and-session.md`, bug report | VERIFIED | Match code (body, logout revoke note at lines 82-87, `SignOutRevokeTest` named). |

### Key Link Verification

| From | To | Status |
|------|----|--------|
| `NavGraph` sign-out handlers -> `LibraryRepository.logout()` -> `deviceLogout` | WIRED |
| `logout()` token read -> `revokeServerSession(token)` -> `Authorization: Bearer <token>` kept by `authInterceptor` | WIRED |
| `ApiClient.endSessionIfNeeded` -> `onSessionEnded` -> `onServerSessionEnded` -> `endLocalSession` | WIRED |
| `AppNavGraph` -> `shouldReturnToSignIn` -> navigate to Login | WIRED (runtime confirmed by UAT Test 2) |
| `LoginScreen`/`login` -> `loginRequestFor` | WIRED |

### Data-Flow Trace (Level 4)

Not applicable: no rendered dynamic data was introduced; state-clearing logic is verified through `LogoutClearsStateTest` and UAT Test 3.

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Phase test classes pass | Read `app/build/test-results/testDebugUnitTest/TEST-*` for the five classes (no Gradle run) | 3 / 14 / 6 / 4 / 5 tests, 0 failures, 0 errors; result files newer than the edited sources | PASS |

### Probe Execution

SKIPPED: the phase declares no probe scripts. The live-server probe of 2026-11-12 is recorded in the bug report; no production calls were made by this verification.

### Requirements Coverage

| Requirement | Source Plan | Status | Evidence |
|-------------|-------------|--------|----------|
| REL-03 | 01-01, 01-02 | SATISFIED | Truth 2; `SessionEndMappingTest`, `SessionRoutingTest`; UAT Test 2 |
| REL-04 | 01-01 | SATISFIED | Truth 3 |
| REL-05 | 01-03, 01-04 | SATISFIED | Truths 1 and 6; UAT Test 1 and its re-test |
| TEST-01 | 01-02, 01-04 | SATISFIED | Truth 4; `LogoutClearsStateTest`, `SignOutRevokeTest` |
| TEST-03 | 01-01 | SATISFIED | Truth 5; `SessionEndMappingTest` (14 cases) |
| TEST-04 | 01-03 | SATISFIED | Truth 5; `LoginRequestBodyTest` |

All six IDs in the plans' `requirements:` fields (01-01: REL-03, REL-04, TEST-03; 01-02: TEST-01, REL-03; 01-03: REL-05, TEST-04; 01-04: REL-05, TEST-01) match the six that REQUIREMENTS.md maps to Phase 1. No orphaned requirements. REQUIREMENTS.md checkboxes (lines 14-16, 29, 31-32) and the traceability table (lines 85-97) still read Pending; the orchestrator should tick them.

### Anti-Patterns Found

No `TBD`/`FIXME`/`XXX` in any covered source, test or wiki file. No stubs.

| File | Item | Severity | Impact |
|------|------|----------|--------|
| `LibraryRepository.kt` `revokeServerSession` | Best-effort revoke, carries a documented `shortcut:` comment | Info | If the revoke never lands (offline, app killed) a re-sign-in within 10 minutes can still show the other-device message. Accepted in 01-04; upgrade path to `/auth/device/switch` is noted. |
| WR-02 (`restoreSession` ends the session on any `ApiException`), WR-03 (repository glue partly untested), IN-01..IN-04 | Still `open` in `01-REVIEW-DISPOSITION.md` | Warning/Info | Not goal blockers; WR-02 is pre-existing and outside the Phase 1 criteria. Triage before release. |

### Human Verification Required

None. Human checks were completed in `01-UAT.md`: Test 1 (re-tested after 01-04), Test 2 and Test 3 all pass on the emulator against the live server; gap G-01-1 is resolved.

### Gaps Summary

No gaps. Every success criterion and every 01-04 must-have has code, test and (where behavior-dependent) UAT evidence. The only residual risks are the non-blocking open review items above and the best-effort nature of the sign-out revoke.

---

_Verified: 2026-11-14_
_Verifier: Claude (gsd-verifier)_
