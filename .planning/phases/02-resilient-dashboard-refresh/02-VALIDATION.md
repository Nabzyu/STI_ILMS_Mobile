---
phase: "2"
slug: "resilient-dashboard-refresh"
# status lifecycle: draft (seeded by plan-phase) → validated (set by validate-phase §6)
status: validated
nyquist_compliant: true
wave_0_complete: true
created: "2026-11-13"
---

# Phase 2 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4.13.2, JVM only (no Robolectric, MockK, MockWebServer, coroutines-test) |
| **Config file** | none (`testImplementation(libs.junit)` in `app/build.gradle.kts`) |
| **Quick run command** | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.RefreshStudentDataTest"` |
| **Full suite command** | `./gradlew :app:testDebugUnitTest` (133 tests at start of Phase 2; 147 after validation) |
| **Estimated runtime** | ~60–120 seconds (Gradle startup dominates) |

---

## Sampling Rate

- **After every task commit:** Run the class-scoped quick command for the touched test class; the full suite when a production file changed
- **After every plan wave:** Run `./gradlew :app:testDebugUnitTest`
- **Before `/gsd-verify-work`:** Full suite must be green
- **Max feedback latency:** 120 seconds. Gradle startup exceeds the 30 s target; accepted again as in Phase 1 (01-VALIDATION.md)

---

## Per-Task Verification Map

Filled in by the planner (2026-11-13). Task IDs are `{plan}-T{n}`. "Same class" means `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.RefreshStudentDataTest"`.

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 02-01-T1 | 02-01 | 1 | TEST-02 / REL-01 | T-02-02, T-02-03 | Tracer: reservations 404 → reservations empty, `reservationsError` set, every other list and the pass loaded, no throw, still signed in (`oneFailingEndpointLeavesEveryOtherListLoaded`) | unit (routed stub) | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.RefreshStudentDataTest"` | ✅ | ✅ green |
| 02-01-T1 | 02-01 | 1 | REL-02 | T-02-05 | Startup loads overlap, `maxInFlight >= 3` (`startupLoadsRunInParallel`) | unit (in-flight counter) | same class | ✅ | ✅ green |
| 02-01-T2 | 02-01 | 1 | REL-01 | T-02-01 | Late books/reservations replies after `logout()` write no list, cursor, viewer, pass or error (`lateRepliesAfterLogoutWriteNothing`) | unit (latch) | same class | ✅ | ✅ green |
| 02-01-T2 | 02-01 | 1 | REL-01 | T-02-01, T-02-15 | A session-ending reply on one branch signs out exactly once (token-less follow-ups answered 401 JWT_REQUIRED do not re-fire) and leaves nothing behind (`sessionEndingReplyMidRefreshLeavesNothingBehind`) | unit (stub) | same class | ✅ | ✅ green |
| 02-01-T2 | 02-01 | 1 | REL-01 | T-02-15 | Logout mid-refresh is never reported as a session end: queued loads go out token-less, get 401 JWT_REQUIRED, fire nothing; `sessionEndReason` stays null (`logoutMidRefreshIsNeverReportedAsASessionEnd`) | unit (stub + latch) | same class | ✅ | ✅ green |
| 02-01-T2 | 02-01 | 1 | TEST-03 (regression, Phase 1 behaviour changed) | T-02-15 | A reply to a token-less request is a plain REQUEST_FAILED; JWT_REQUIRED for the stored token still ends the session | unit (stub client) | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.SessionEndMappingTest"` | ✅ | ✅ green |
| 02-01-T1/T2 | 02-01 | 1 | regression | T-02-03 | `reservationsError` reset on sign-out | unit (existing reflection guard) | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.LogoutClearsStateTest"` | ✅ | ✅ green |
| 02-02-T1 | 02-02 | 2 | REL-01 / TEST-02 | T-02-06 | Fines or history failing alone shows only its own error; two failures keep two errors; empty fines list is not an error; retry clears `finesError` | unit (routed stub) | same class | ✅ | ✅ green |
| 02-02-T2 | 02-02 | 2 | TEST-02 / REL-01 | T-02-06, T-02-08 | Each of the five error lists failing alone; clean refresh loads every list once, books in server order, exact-path routing | unit (routed stub) | same class | ✅ | ✅ green |
| 02-02-T3 | 02-02 | 2 | REL-01 / REL-02 | T-02-07, T-02-09 | Every load failing → throws after all loads ran, every error set; cancelling the refresh writes no error and resets `isLoading` | unit (stub + latch) | same class | ✅ | ✅ green |
| 02-02-T1..T3 | 02-02 | 2 | regression | T-02-06 | Four new error fields reset on sign-out | unit (existing reflection guard) | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.LogoutClearsStateTest"` | ✅ | ✅ green |
| 02-03-T1 | 02-03 | 3 | REL-02 | T-02-13 | Baseline APK built from cbd643a in a removed temporary worktree; both APKs present; app installed | build + adb | `test -s build/timing/app-debug-baseline.apk && test -s build/timing/app-debug-phase.apk` | n/a | ✅ green |
| 02-03-T2 | 02-03 | 3 | REL-02 | T-02-14 | Human signs in once (emailed code); session restores on cold start | checkpoint:human-action + adb check | cold start, `uiautomator dump`, grep for the Overview "Dashboard" tab (02-03 Task 2 `<automated>`) | n/a | ✅ green |
| 02-03-T3 | 02-03 | 3 | REL-02 / REL-01 | T-02-10, T-02-11, T-02-12 | Phase median refresh span lower than baseline; dispatcher rule applied only on measurement; drill edit reverted; only Reserve shows a banner on device | manual timing + human-check | `git diff --exit-code -- app/src/main/java/network/LibraryApi.kt` and `./gradlew :app:testDebugUnitTest` | n/a | ✅ green |
| 02-04-T1..T3 | 02-04 | 4 | REL-01 (gap G-02-2) | T-02-16 | A failed list shows only its banner, never its empty-state copy, on Reserve, Fines, Borrowing history, Notifications and both Print history lists | compile + grep gates; manual-only render (no Compose harness) | `./gradlew :app:compileDebugKotlin` plus the 02-04 awk branch-order gate | n/a | ✅ green |
| validate-02 | Nyquist | — | REL-01 | T-02-01 | A reply held for account 1 writes nothing once account 2 is signed in (`lateRepliesAfterAccountSwitchWriteNothing`); red when `isStillSignedInAs` ignores accountId | unit (routed stub + latch) | same class | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `app/src/test/java/com/example/stismartlib/RefreshStudentDataTest.kt` — TEST-02, REL-01, REL-02
- [x] `routedLibraryApi` helper in `app/src/test/java/com/example/stismartlib/support/TestDoubles.kt`
- [x] Production seam `ApiClient.apiOverride` (lands in the tracer task so the test compiles)

No framework install needed.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Dashboard fills faster than the sequential refresh | REL-02 | Wall-clock on a device against the production API; needs a real account and emailed sign-in code | Plan 02-03 Tasks 1-3. The baseline APK is built from the pre-phase commit cbd643a in a temporary worktree, so it is pre-change code even though it is measured after the change. One discarded warm-up plus 3 cold starts per build, same sitting. `adb logcat -d -v time` searched for `--> GET` / `<--` lines (no tag filter, A4). Median span over the 13 startup paths; numbers only in the SUMMARY. If gain < ~2x and no 429, try `maxRequestsPerHost = 12` and keep it only if it measures faster |
| Only the failed list shows its own error on screen | REL-01 | Needs a real failing route on device | Plan 02-03 Task 3 `<human-check>`: local uncommitted edit appending `-drill` to the reservations `@GET`; install; open Overview, Reserve, Fines, History, Notifications; only Reserve shows a banner (also dark mode and large font); revert with `git checkout`, gated by `git diff --exit-code`. Screenshots via the `android-visual-verification` skill |
| A failed list never shows its empty-state copy (02-04, G-02-2) | REL-01 | No Compose or Robolectric harness; rendering is conditional UI. Instrumented Compose tests are Phase 5 (TEST-05) | UAT test 2 (02-UAT.md) and the 02-03 drill: make one list fail, open its screen, confirm only the banner shows and no "No ..." empty state |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 120s (exceedance of 30 s accepted)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-14 (validate-phase)

## Validation Audit 2026-11-14

| Metric | Count |
|---|---|
| Gaps found | 2 |
| Resolved | 1 |
| Escalated | 1 |
