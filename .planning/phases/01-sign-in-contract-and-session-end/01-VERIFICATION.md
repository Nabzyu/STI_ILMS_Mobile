---
phase: 01-sign-in-contract-and-session-end
verified: 2026-11-12T15:00:00Z
status: human_needed
score: 3/5 must-haves verified
covered_files:
  - ".planning/phases/01-sign-in-contract-and-session-end/01-01-PLAN.md"
  - ".planning/phases/01-sign-in-contract-and-session-end/01-01-SUMMARY.md"
  - ".planning/phases/01-sign-in-contract-and-session-end/01-02-PLAN.md"
  - ".planning/phases/01-sign-in-contract-and-session-end/01-02-SUMMARY.md"
  - ".planning/phases/01-sign-in-contract-and-session-end/01-03-PLAN.md"
  - ".planning/phases/01-sign-in-contract-and-session-end/01-03-SUMMARY.md"
  - "app/src/main/java/data/LibraryRepository.kt"
  - "app/src/main/java/data/LoginFlow.kt"
  - "app/src/main/java/navigation/NavGraph.kt"
  - "app/src/main/java/network/ApiClient.kt"
  - "app/src/main/java/session/SessionStore.kt"
  - "app/src/test/java/com/example/stismartlib/LoginRequestBodyTest.kt"
  - "app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt"
  - "app/src/test/java/com/example/stismartlib/SessionEndMappingTest.kt"
  - "app/src/test/java/com/example/stismartlib/SessionRoutingTest.kt"
  - "app/src/test/java/com/example/stismartlib/support/TestDoubles.kt"
  - "docs/bugs/2026-10-12-sign-in-login-as.md"
  - "docs/wiki/authentication-and-session.md"
covered_digest: "v4:sha256:00adbbba9c596e7ad1e62b6c3fc75a59d3d5c5537b96dbc64f0fb26673e4f11a"
behavior_unverified: 1
overrides_applied: 0
behavior_unverified_items:
  - truth: "SC2: when the server ends the session while a screen is open, the student lands on sign-in without another tap"
    test: "On an emulator, sign in with a test account, open a screen, then make the server answer JWT_INVALID (for example by revoking or expiring the token) and trigger any request. Time how long the redirect takes."
    expected: "Sign-in screen shows with the session-ended message within about a second, no tap needed; back does not return to the dashboard."
    why_human: "The decision (shouldReturnToSignIn) and the repository sign-out are unit-tested, but the LaunchedEffect in AppNavGraph reacting to a Compose state write made from an IO thread (research assumption A4) is not exercised by any test."
human_verification:
  - test: "Real-student sign-in on the live server"
    expected: "Password step plus emailed code signs in using body {school_id, password, portal:user}; one wrong password shows 'Invalid Student ID / Employee ID or password.' Record pass/fail only, no ID, name, email or code."
    why_human: "Needs real credentials and the emailed code. The 2026-11-12 probe used a fake ID and proves request validation only, not a successful sign-in (closes ROADMAP SC1 and research assumption A5)."
  - test: "Server session end redirects to sign-in on the emulator"
    expected: "See behavior_unverified_items above."
    why_human: "Compose recomposition and navigation timing cannot be seen by a JVM test."
  - test: "Next account sees no previous data"
    expected: "Sign in as A, load lists, cart and viewer, sign out (and separately, force a server session end), sign in as B: no lists, cart, pass or viewer data from A appear."
    why_human: "Unit tests prove the repository fields are reset; an end-to-end check on a device covers UI-held state and the late-reply race noted in WR-01."
---

# Phase 1: Sign-in Contract and Session End Verification Report

**Phase Goal:** A student's sign-in request is accepted by the live server. When the server ends a session, the app returns to sign-in at once, and no account data is left in memory for the next student.
**Verified:** 2026-11-12
**Status:** human_needed
**Re-verification:** No, initial verification

## Goal Achievement

All code and test artifacts exist, are substantive and wired. Nothing is FAILED. The goal still cannot be called achieved without three device-level checks the codebase cannot prove (live sign-in, redirect timing, next-account check).

### Observable Truths (ROADMAP success criteria)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | A live probe settles `portal` vs `login_as`; a student signs in on the emulator with that body; bug report and wiki describe the body the code sends | PRESENT, HUMAN NEEDED (not counted) | Probe table is in `docs/bugs/2026-10-12-sign-in-login-as.md` (6 rows, fake ID only): `portal:user` alone gives `INVALID_CREDENTIALS`, bad portal gives 422. `loginRequestFor` (`data/LoginFlow.kt:91`) builds `{school_id, password, portal:"user"}`, used at `LibraryRepository.kt:250`. Wiki line 28 matches. Real-student sign-in not run (needs credentials). I made no network call. |
| 2 | On JWT_INVALID, JWT_REQUIRED, ACCOUNT_DEACTIVATED or ACCOUNT_ACCESS_REVOKED the student lands on sign-in without another tap | PRESENT_BEHAVIOR_UNVERIFIED | `ApiClient.endSessionIfNeeded` clears store and fires `onSessionEnded` -> `onServerSessionEnded` -> `endLocalSession`; `AppNavGraph` `LaunchedEffect(isAuthenticated)` calls `shouldReturnToSignIn`. Four codes pinned by `SessionEndMappingTest`; routing decision pinned by `SessionRoutingTest`. No test exercises the real redirect (IO-thread state write, A4). |
| 3 | A bare 401 on a protected route signs out; a wrong password on sign-in still shows the wrong-password message | VERIFIED | `resolveErrorCode`: bare 401 gives `SESSION_EXPIRED` off handshake paths, `INVALID_CREDENTIALS` on them. `unwrap` message split at `ApiClient.kt:82-85`. Tests `aBare401OnAProtectedRouteEndsTheSessionWithSessionWording`, `aBare401OnSignInIsAWrongPasswordAndKeepsTheToken`. |
| 4 | After logout or server session end the next account sees no previous lists, cart or viewer data; a unit test fails if any list is left uncleared | VERIFIED (with advisory, see WR-01) | `clearLocalData` resets every state field incl. cart, `catalogViewer`, the four previously missed; `endLocalSession` also clears recovery secrets. `LogoutClearsStateTest` seeds every `MutableState`/`SnapshotStateList` by reflection and fails by field name; a vacuity test requires 30+ fields. Covers `logout()` and `onServerSessionEnded()`. |
| 5 | Unit tests pin the sign-in body and the ApiClient mapping of coded 401, bare 401, deactivation and revoke; pass with the existing 104 tests | VERIFIED | `LoginRequestBodyTest` (exact key set, no `login_as`, wire test through real interceptor: POST, path, no bearer). `SessionEndMappingTest` has 13 cases. Suite result files: 130 tests, 0 failures (104 old + 26 new). `./gradlew :app:testDebugUnitTest` exits 0 (Gradle reported UP-TO-DATE, so it reused the passing run of identical inputs). |

**Score:** 3/5 truths verified (1 present, behavior-unverified; 1 present, human check pending)

### Plan-level must-haves (spot-checked)

| Truth | Status | Evidence |
|-------|--------|----------|
| Stale session-ending reply (older token) does not sign out the current account and throws plain REQUEST_FAILED | VERIFIED | `requestCarriesCurrentToken` at `ApiClient.kt:116`; tests `aLateReplyForAnOlderTokenDoesNotSignOutTheCurrentAccount`, `aRawLateReplyForAnOlderTokenThrowsAPlainFailure`. |
| Raw endpoints (PDF, attendance PNG) end the session | VERIFIED (code + helper test) | `downloadPdf` (`LibraryRepository.kt:1366`) and `loadAttendancePass` (`:1053`) call `ApiClient.endSessionIfNeeded`; tests drive the helper on raw `Response<ResponseBody>`. The repository methods themselves are not driven by a test (WR-03). |
| `loadAttendancePass` writes no pass once signed out | PRESENT, repository path untested | Guard at `:1060`; no test (WR-03). |

### Required Artifacts

| Artifact | Status | Details |
|----------|--------|---------|
| `session/SessionStore.kt` `interface SessionStorage` | VERIFIED | Declared; `SessionStore` implements it; `ApiClient` and repository take it. |
| `network/ApiClient.kt` `endSessionIfNeeded` | VERIFIED | Substantive; used by `unwrap`, `downloadPdf`, PNG path. |
| `data/LibraryRepository.kt` | VERIFIED | Takes `SessionStorage`; resets in `clearLocalData`; `loginRequestFor` call site. |
| `data/LoginFlow.kt` `loginRequestFor` | VERIFIED | Pure builder, used and tested. |
| `navigation/NavGraph.kt` `shouldReturnToSignIn` | VERIFIED | Used by `LaunchedEffect`. |
| `support/TestDoubles.kt`, 4 test classes | VERIFIED | 77, 200, 135, 31, 68 lines; synthetic values only (`TEST0001`, `token-a`); prohibition on real student data satisfied (judgment tier, no real data found). |

### Key Link Verification

| From | To | Status |
|------|----|--------|
| `ApiClient.endSessionIfNeeded` -> `SessionErrors` (`resolveErrorCode`, `endsSession`, `isAuthHandshakePath`) | WIRED (reused, not re-implemented) |
| `ApiClient` -> `SessionStorage` stale-token guard | WIRED |
| `LibraryRepository` raw sites -> `endSessionIfNeeded` | WIRED |
| `STIOrmocLibraryApp` -> `onServerSessionEnded` | WIRED (existing callback, mirrored by tracer test) |
| `AppNavGraph` -> `shouldReturnToSignIn` -> navigate to Login | WIRED in code; runtime redirect unverified |

### Requirements Coverage

| Requirement | Source Plan | Status | Evidence |
|-------------|-------------|--------|----------|
| REL-03 | 01-01, 01-02 | SATISFIED in code and unit tests; redirect timing needs device check | See SC2 |
| REL-04 | 01-01 | SATISFIED | SC3 |
| REL-05 | 01-03 | SATISFIED in code and docs; real sign-in needs human check | SC1 |
| TEST-01 | 01-02 | SATISFIED | `LogoutClearsStateTest` |
| TEST-03 | 01-01 | SATISFIED | `SessionEndMappingTest` |
| TEST-04 | 01-03 | SATISFIED | `LoginRequestBodyTest` |

No orphaned requirements: REQUIREMENTS.md maps exactly these six IDs to Phase 1, and the plans claim all six. (REQUIREMENTS.md checkboxes and traceability table still read Pending; the orchestrator should tick them after human checks.)

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Full unit suite | `./gradlew :app:testDebugUnitTest` | BUILD SUCCESSFUL; result XML: 130 tests, 0 failures | PASS |

### Probe Execution

SKIPPED: no probe scripts declared by this phase. The live server probe was done by the executor and recorded in the bug report; I did not repeat it (no production network calls).

### Anti-Patterns Found

No TBD/FIXME/XXX in files changed by this phase. No stubs.

| File | Pattern | Severity | Impact |
|------|---------|----------|--------|
| `LibraryRepository.kt:1060` (WR-01) | Late-reply write guard checks `isAuthenticated`, not account id; other loaders have no post-await guard | Warning | A reply that lands after sign-out and a new sign-in can repopulate cleared state. Narrow window (sign-in needs an emailed code, 30 s timeout), but it is the one path that can put account A's data in front of account B. Not a blocker for the success criteria as written (SC4 is about logout/session-end clearing, which is proven); recommend fixing before release or tracking explicitly. |
| `LibraryRepository.kt:490` (WR-02) | `restoreSession` ends the session on any `ApiException` | Warning | Pre-existing; out of Phase 1 criteria. Can sign a student out on a 5xx at cold start. Does not block the goal. |
| `LibraryRepository.kt:1044,1363` (WR-03) | `loadAttendancePass`/`downloadPdf` untested | Warning | Plan-level truth about no pass write-back after session end is code-only. Helper behavior is tested. |
| IN-01..IN-04 | Non-atomic check-then-clear, error-body consumption, double normalize, test hygiene | Info | No effect on goal. |

None of the three warnings is a BLOCKER; all seven review items remain `open` in `01-REVIEW-DISPOSITION.md` and should be triaged.

### Human Verification Required

1. **Real-student sign-in on the live server.** Expected: signs in with `{school_id, password, portal:user}` + emailed code; one wrong password shows the wrong-password message. Why human: needs real credentials; probe used a fake ID.
2. **Server session end redirects to sign-in.** Expected: sign-in screen with the session-ended message within about a second, no tap. Why human: Compose state write from the IO thread (A4) is unexercised.
3. **Next account sees no previous data.** Expected: after logout and after a forced server end, a second account sees none of A's lists, cart, pass or viewer data. Why human: end-to-end UI check and the WR-01 race.

### Gaps Summary

No gaps. Every must-have either holds with test evidence or is a runtime or live-server behavior that only a device and real credentials can confirm. Status is `human_needed`. Optional hardening before closing the phase: WR-01 (capture `accountId` and compare after the await, as `sendActivity` does) and WR-03 (one repository test for the PNG session-end path).

---

_Verified: 2026-11-12_
_Verifier: Claude (gsd-verifier)_
