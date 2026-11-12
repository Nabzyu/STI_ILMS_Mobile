---
phase: "1"
slug: "sign-in-contract-and-session-end"
# status lifecycle: draft (seeded by plan-phase) → validated (set by validate-phase §6)
# audit-milestone §5.5 distinguishes NOT-VALIDATED (draft) from PARTIAL (validated + nyquist_compliant: false) (#2117)
status: draft
nyquist_compliant: false
wave_0_complete: false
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

---

## Per-Task Verification Map

Filled in by the planner once task IDs exist. Requirement → test mapping from research:

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| TBD | TBD | TBD | TEST-03 / REL-03 | — | Coded session-end 401s (`JWT_INVALID`, `JWT_REQUIRED`, `ACCOUNT_DEACTIVATED`, `ACCOUNT_ACCESS_REVOKED`) clear the store and fire `onSessionEnded` once | unit (stub client) | `./gradlew :app:testDebugUnitTest --tests "*SessionEndMappingTest"` | ❌ W0 | ⬜ pending |
| TBD | TBD | TBD | TEST-03 / REL-04 | — | Bare 401 on protected route → `SESSION_EXPIRED` and sign-out; bare 401 on `/auth/login` → `INVALID_CREDENTIALS`, no sign-out | unit (stub client) | same class | ❌ W0 | ⬜ pending |
| TBD | TBD | TBD | TEST-03 | — | Stale-token reply cannot clear a newer account's token | unit (stub client) | same class | ❌ W0 | ⬜ pending |
| TBD | TBD | TBD | TEST-03 | — | Raw `Response<ResponseBody>` 401 (PDF/PNG) ends the session | unit | same class | ❌ W0 | ⬜ pending |
| TBD | TBD | TBD | TEST-04 / REL-05 | — | Sign-in body is `school_id`, `password`, `portal:"user"`, no `login_as` | unit | `./gradlew :app:testDebugUnitTest --tests "*LoginRequestBodyTest"` | ❌ W0 | ⬜ pending |
| TBD | TBD | TBD | TEST-01 / REL-05 | — | After `logout()` and `onServerSessionEnded`, every repository list and state field is reset, pending secrets null | unit (reflection) | `./gradlew :app:testDebugUnitTest --tests "*LogoutClearsStateTest"` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `app/src/test/java/com/example/stismartlib/SessionEndMappingTest.kt` — TEST-03
- [ ] `app/src/test/java/com/example/stismartlib/LoginRequestBodyTest.kt` — TEST-04
- [ ] `app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt` — TEST-01
- [ ] `app/src/test/java/com/example/stismartlib/support/FakeSessionStore.kt` and a stub-interceptor `LibraryApi` helper
- [ ] Production seam: `session/SessionStorage.kt` interface; `ApiClient.initialize(SessionStorage)`; `LibraryRepository(SessionStorage, ...)`
- [ ] Framework install: none

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Real student sign-in with the shipped body | REL-05 | Needs a real account and emailed code | Install debug build, sign in with password + code, dashboard loads |
| Open screen returns to sign-in without a tap | REL-03 | Navigation timing on device | While signed in on the app, sign in to the same account on the website, pull to refresh in the app; expect sign-in screen with the revoke banner |
| Next account sees no previous data | REL-05 | End-to-end on device | Sign in as a second account; Books, History, Fines, Notifications, cart empty until refresh completes |
| Wrong password message unchanged | REL-04 | Live server | Wrong password on sign-in shows "Invalid Student ID / Employee ID or password." |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
