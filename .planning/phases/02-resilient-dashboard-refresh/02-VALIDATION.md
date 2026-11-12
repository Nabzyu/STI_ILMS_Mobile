---
phase: "2"
slug: "resilient-dashboard-refresh"
# status lifecycle: draft (seeded by plan-phase) → validated (set by validate-phase §6)
status: draft
nyquist_compliant: false
wave_0_complete: false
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
| **Full suite command** | `./gradlew :app:testDebugUnitTest` (133 tests at start of Phase 2) |
| **Estimated runtime** | ~60–120 seconds (Gradle startup dominates) |

---

## Sampling Rate

- **After every task commit:** Run the class-scoped quick command for the touched test class; the full suite when a production file changed
- **After every plan wave:** Run `./gradlew :app:testDebugUnitTest`
- **Before `/gsd-verify-work`:** Full suite must be green
- **Max feedback latency:** 120 seconds. Gradle startup exceeds the 30 s target; accepted again as in Phase 1 (01-VALIDATION.md)

---

## Per-Task Verification Map

Filled from the PLAN.md files once planning is done. Requirement-level map from research:

| Requirement | Behavior | Test Type | Automated Command | File Exists | Status |
|-------------|----------|-----------|-------------------|-------------|--------|
| TEST-02 / REL-01 | Clean refresh loads every list, no list error | unit (routed stub) | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.RefreshStudentDataTest"` | ❌ W0 | ⬜ pending |
| TEST-02 / REL-01 | One 404 route: that list empty with its own error, every other list loaded, no throw, still signed in | unit | same class | ❌ W0 | ⬜ pending |
| REL-01 | A failed list's error clears when a later load of it succeeds | unit | same class | ❌ W0 | ⬜ pending |
| REL-02 | Loads overlap (`maxInFlight >= 3`) | unit | same class | ❌ W0 | ⬜ pending |
| REL-01 / T (privacy) | Late reply after `logout()` writes no list and no error | unit (latch) | same class | ❌ W0 | ⬜ pending |
| regression | Cancellation still propagates out of `refreshStudentData` | unit | same class or `ReviewFixesTest` | ❌ W0 | ⬜ pending |
| regression | New `*Error` fields reset on sign-out | unit (existing) | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.LogoutClearsStateTest"` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `app/src/test/java/com/example/stismartlib/RefreshStudentDataTest.kt` — TEST-02, REL-01, REL-02
- [ ] `routedLibraryApi` helper in `app/src/test/java/com/example/stismartlib/support/TestDoubles.kt`
- [ ] Production seam `ApiClient.apiOverride` (lands in the tracer task so the test compiles)

No framework install needed.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Dashboard fills faster than the sequential refresh | REL-02 | Wall-clock on a device against the production API; needs a real account and emailed sign-in code | 3 cold starts per build (baseline from current HEAD first, then Phase 2 build); `adb logcat -v time -s okhttp.OkHttpClient`; median span from first to last refresh request; record numbers only in the SUMMARY. If gain < ~2x, try `maxRequestsPerHost = 12` and re-measure |
| Only the failed list shows its own error on screen | REL-01 | Needs a real failing route on device | Local uncommitted edit pointing one `@GET` at a non-existent route; install; open Overview, Reserve, Fines; only the failed list shows a banner; revert with `git checkout`. Screenshots via the `android-visual-verification` skill |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s (exceedance of 30 s accepted)
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
