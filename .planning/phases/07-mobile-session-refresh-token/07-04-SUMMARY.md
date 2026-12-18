---
phase: 07-mobile-session-refresh-token
plan: 04
subsystem: auth
tags: [refresh-token, okhttp-interceptor, single-flight, offline]
requires: ["07-02"]
provides:
  - "Proactive refresh with a 60 s leeway on the stored wall-clock expiry"
  - "Rejected-refresh-token memory: a dead token is sent at most once"
  - "Pinned failure matrix and concurrency tests for RefreshInterceptor"
affects: [07-06, 07-11]
actuals:
  tokens: 11000
  tasks: 3
  commits: 3
plan_head_before: 76006beeeab3873134e9150d2f8ec90f41aae8e9
plan_head_after: 6275d7a8ec56067366460af2941843b6d266faa1
key-files:
  created:
    - app/src/test/java/com/example/stismartlib/RefreshConcurrencyTest.kt
  modified:
    - app/src/main/java/network/RefreshInterceptor.kt
    - app/src/test/java/com/example/stismartlib/RefreshInterceptorTest.kt
key-decisions:
  - "At most one refresh attempt per intercepted request: an up-front attempt is not repeated on the 401"
  - "A transient up-front failure turns the old token's 401 into IOException, never a sign-out (D-09)"
  - "A reply landing after the caller was cancelled is still stored whole, because the server already spent the old refresh token"
requirements-completed: [SES-02, SES-03]
completed: 2026-11-16
status: complete
---

# Phase 07 Plan 04: Refresh interceptor, complete Summary

**The refresh is invisible to the student: up front when the access token is within 60 s of expiry, once for any number of concurrent requests, never written for another session, no sign-out for being offline, and a single clean sign-out when the server rejects the refresh token.**

## Accomplishments

- `RefreshInterceptor.intercept` refreshes before sending when `accessExpiresAt` is under `REFRESH_LEEWAY_MS` (60 000 ms) away or past. Unknown expiry never refreshes up front; the 401 path still covers it.
- Up-front outcomes: Refreshed sends with the new token; Rejected or Stale sends as is (the 401 and the Phase 1 guard decide); Transient sends as is, and a 401 JWT_INVALID or code-less 401 in reply becomes `IOException("Session renewal unavailable")` so `ApiClient.unwrap` cannot end the session over a refresh the server never judged.
- `rejectedRefresh` remembers the last refresh token the server rejected (any 4xx except 404, 408, 429); `refreshOnce` returns Rejected for it without a network call.
- The interceptor still never clears the store or calls `onSessionEnded`: a rejection returns the original 401 JWT_INVALID and `ApiClient.endSessionIfNeeded` ends the session once. `SessionEndingCodes` and `UserFacingErrors.kt` are untouched.
- No changes were needed to the lock, compare-and-set rotate or Stale handling from 07-02: the concurrency tests passed against it as written.

## Verification

- `./gradlew :app:testDebugUnitTest --console=plain`: 238 tests, 0 failures, 0 errors, 0 skipped (223 baseline + 15: RefreshInterceptorTest 4 to 15, RefreshConcurrencyTest 4 new). `@Test` count 238, above the 223 floor.
- RefreshConcurrencyTest and RefreshInterceptorTest ran three times in a row, green each time. Every `CountDownLatch.await` carries a 5 s timeout (3 `await(` lines, 3 `TimeUnit.SECONDS)` lines).
- Mutation check: disabling the "token already changed, reuse it" branch makes `fiveSimultaneous401sShareOneRefreshAndAreAllRetried` fail (restored afterwards).
- Failure matrix covered: IOException, 500, 503, 408, 429, 404 REFRESH_DISABLED, 404 "Route not found" (all keep the session, retried later, not remembered as rejected); 401 REFRESH_TOKEN_INVALID, REFRESH_TOKEN_REUSED, JWT_REQUIRED, ACCOUNT_ACCESS_REVOKED (store cleared, `onSessionEnded` once with JWT_INVALID, `sessionEndReason` set); 200 without a refresh token (unavailable); ACCOUNT_ACCESS_REVOKED and SESSION_EXPIRED on a protected route (no refresh call).
- All 200 stubs for `/auth/refresh` go through the `ok(data)` envelope helper. Test identities are synthetic (TEST0001, TEST0002, token-a, refresh-a).
- `graphify update .` run after the code changes.

## Commits

| Hash | Subject |
| --- | --- |
| 67c54e8 | feat(07-04): refresh up front when the access token is about to expire |
| 4f08f7f | test(07-04): pin single-flight refresh, stale replies and cancellation |
| 6275d7a | test(07-04): pin the refresh failure matrix, offline keeps the session and a rejection ends it once |

`git rev-list --count 76006be..HEAD` reads 4 because the parallel 07-05 docs commit (18fa3fc) landed between mine; `commits: 3` counts this plan's own.

## Deviations from Plan

**1. [Rule 3 - Blocking] Test seam `forgetRejectedRefresh()` added to RefreshInterceptor.** The interceptor is a process-wide singleton (`ApiClient.refreshInterceptor`), so a test that gets `refresh-a` rejected made every later test see it as dead. A one-line `internal` reset is called from `setUp` and the multi-case helper. No production caller.

**2. [Process] Task 1 and Task 3 implementation landed in one commit.** The rejected-token memory the plan lists under Task 3 is in the Task 1 commit (67c54e8), as the Task 1 action already requires it. Task 3 added tests only (plus the seam above).

**3. [Process] RED observed for the tracer only.** The two up-front refresh tests failed before the code. The Task 2 and Task 3 tests passed against the 07-02 and Task 1 code (the plan expected this); the single-flight test was shown to fail by mutation instead.

**4. [Interpretation] "Store unchanged afterwards" for the cancelled caller.** The store is asserted unchanged while the refresh is still in flight, right after `cancelAndJoin`. Once the blocked reply is released it is still stored whole (token-b / refresh-b): dropping it would burn the refresh token the server already spent and sign the student out on the next request.

**5. [Process] STATE.md, ROADMAP.md and REQUIREMENTS.md not updated.** Ethan has uncommitted edits in STATE.md and ROADMAP.md, so the `roadmap.update-plan-progress`, `state.*` and `requirements.mark-complete` steps were skipped as instructed. This SUMMARY is committed on its own.

## Known Stubs

None.

## Threat Flags

None. Mitigations in place: T-07-13 (one lock, waiting requests reuse the new token, rejected token never resent), T-07-14 (compare-and-set plus same-account check, latch tests for sign-out and account switch), T-07-15 (transient failures keep the session on both the 401 and the up-front path), T-07-16 (generic exception text, no token in messages or logs).

## Needs Ethan

- Nothing blocking. One edge to know: an up-front refresh that comes back Stale (account switch mid-refresh) still sends the original request with whatever token the store holds at send time, as every request in flight across a switch already did; the account guard rejects its reply. The plan asked for exactly this.

## Self-Check: PASSED

- RefreshInterceptor.kt, RefreshInterceptorTest.kt and RefreshConcurrencyTest.kt exist; commits 67c54e8, 4f08f7f and 6275d7a are on feat/web-parity-gaps.
- Full unit suite green at 238 tests.
