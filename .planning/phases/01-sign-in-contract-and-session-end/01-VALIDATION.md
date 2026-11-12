---
phase: "1"
slug: "sign-in-contract-and-session-end"
# status lifecycle: draft (seeded by plan-phase) → validated (set by validate-phase §6)
# audit-milestone §5.5 distinguishes NOT-VALIDATED (draft) from PARTIAL (validated + nyquist_compliant: false) (#2117)
status: validated
nyquist_compliant: true
wave_0_complete: true
created: "2026-11-12"
---

# Phase 1 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4.13.2 (JVM unit tests only; no Robolectric, MockK or MockWebServer) |
| **Config file** | none — `app/build.gradle.kts` has `testImplementation(libs.junit)` |
| **Quick run command** | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.<TouchedTestClass>"` |
| **Full suite command** | `./gradlew :app:testDebugUnitTest` (baseline 104 tests, 26 suites, 0 failures) |
| **Estimated runtime** | ~90 seconds (warm daemon) |

---

## Sampling Rate

- **After every task commit:** Run the quick command for the touched test class; the full suite when a production file changed
- **After every plan wave:** Run `./gradlew :app:testDebugUnitTest`
- **Before `/gsd-verify-work`:** Full suite must be green (104 existing plus new tests), plus the emulator checks below
- **Max feedback latency:** 120 seconds
- **Accepted latency exceedance (Check 8b, 30 s budget), recorded 2026-11-12:** every `<automated>` command in plans 01-01 and 01-02 runs Gradle, and Gradle startup plus Kotlin compilation cannot be removed. Expected warm-daemon times: class-scoped `--tests` runs ~30-60 s, the full suite ~90 s. This exceedance is accepted for Phase 1. Plans keep class-scoped runs as the per-task check and the full suite at task and wave end. **Accepted:** yes.

---

## Per-Task Verification Map

Filled in by the planner (2026-11-12). Task IDs are `{plan}-T{n}`.

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 01-01-T1 | 01-01 | 1 | TEST-03 / REL-03 | T-01-02 | Tracer: coded `JWT_INVALID` through `ApiClient.unwrap` clears the store, fires `onSessionEnded` once and signs `LibraryRepository` out | unit (stub client) | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.SessionEndMappingTest"` | ✅ | ✅ green |
| 01-01-T2 | 01-01 | 1 | TEST-03 / REL-03 | T-01-02 | `JWT_REQUIRED`, `ACCOUNT_DEACTIVATED`, `ACCOUNT_ACCESS_REVOKED` end the session; `JWT_ROLE_FORBIDDEN` does not | unit (stub client) | same class | ✅ after T1 | ✅ green |
| 01-01-T2 | 01-01 | 1 | TEST-03 / REL-04 | T-01-03 | Bare 401 on protected route → `SESSION_EXPIRED`, sign-out, session wording; bare 401 on `/auth/login` → `INVALID_CREDENTIALS`, no sign-out | unit (stub client) | same class | ✅ after T1 | ✅ green |
| 01-01-T2 | 01-01 | 1 | TEST-03 | T-01-02 | Stale-token reply (JSON or raw download) cannot clear a newer account's token and surfaces as REQUEST_FAILED, never as session-ended copy | unit (stub client) | same class | ✅ after T1 | ✅ green |
| 01-01-T2 | 01-01 | 1 | TEST-03 | T-01-01 | Raw `Response<ResponseBody>` 401/403 (PDF/PNG) ends the session via `endSessionIfNeeded` | unit | same class | ✅ after T1 | ✅ green |
| 01-01-T2 | 01-01 | 1 | REL-03 | T-01-10 | `loadAttendancePass` writes no pass once the session has ended (guard before the assignment) | unit + scoped awk gate | same class (raw-bare test asserts the repository is signed out) plus the awk ordering gate in 01-01 Task 2 | ✅ after T1 | ✅ green |
| 01-02-T1 | 01-02 | 2 | TEST-01 | T-01-04, T-01-05 | After `logout()` and `onServerSessionEnded`, every repository list and state field is reset, pending secrets null; guard is non-vacuous | unit (reflection) | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.LogoutClearsStateTest"` | ✅ | ✅ green |
| 01-02-T2 | 01-02 | 2 | REL-03 | T-01-06 | `shouldReturnToSignIn` true only when signed out off login/activate/forgot | unit | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.SessionRoutingTest"` | ✅ | ✅ green |
| 01-03-T1 | 01-03 | 3 | TEST-04 / REL-05 | T-01-07, T-01-09 | Sign-in body is `school_id`, `password`, `portal:"user"`, no `login_as`; POST `/api/v1/auth/login`; no stale bearer | unit (Gson + wire) | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.LoginRequestBodyTest"` | ✅ | ✅ green |
| 01-03-T2 | 01-03 | 3 | REL-05 | T-01-08 | Bug report, wiki and CONCERNS.md match the probe and the code | doc grep | grep gates in 01-03-PLAN.md Task 2 | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `app/src/test/java/com/example/stismartlib/SessionEndMappingTest.kt` — TEST-03
- [x] `app/src/test/java/com/example/stismartlib/LoginRequestBodyTest.kt` — TEST-04
- [x] `app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt` — TEST-01
- [x] `app/src/test/java/com/example/stismartlib/support/TestDoubles.kt` (`FakeSessionStore`, `signedInSession`, `stubLibraryApi`), created by 01-01-T1
- [x] Production seam: `interface SessionStorage` in `session/SessionStore.kt`; `ApiClient.initialize(SessionStorage)`; `LibraryRepository(SessionStorage, ...)`, created by 01-01-T1
- [x] Framework install: none

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Real student sign-in with the shipped body | REL-05 | Needs a real account and emailed code | Install debug build, sign in with password + code, dashboard loads |
| Open screen returns to sign-in without a tap | REL-03 | Navigation timing on device | While signed in on the app, sign in to the same account on the website, pull to refresh in the app; expect sign-in screen with the revoke banner |
| Next account sees no previous data | TEST-01 / REL-03 | End-to-end on device | Sign in as a second account; Books, History, Fines, Notifications, cart empty until refresh completes |
| Wrong password message unchanged | REL-04 | Live server | Wrong password on sign-in shows "Invalid Student ID / Employee ID or password." |
| Sign-in contract still matches the research probe | REL-05 | Live server; research is valid until 2026-11-19 | At phase close, repeat the research section (d) probe with the fake ID 00000000000 only, never real credentials. Expect the same statuses as the probe table. Record pass or fail only |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 120s (the 30 s Check 8b budget is exceeded by Gradle startup, and that exceedance is accepted above)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-12 (all 10 task rows green; full suite 130 tests, 0 failures)

## Validation Audit 2026-11-12

| Metric | Count |
|---|---|
| Gaps found | 0 |
| Resolved | 0 |
| Escalated | 0 |
