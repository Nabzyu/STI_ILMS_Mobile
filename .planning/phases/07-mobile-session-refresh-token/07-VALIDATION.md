---
phase: "7"
slug: "mobile-session-refresh-token"
# status lifecycle: draft (seeded by plan-phase) → validated (set by validate-phase §6)
status: draft
nyquist_compliant: false
wave_0_complete: false
created: "2026-11-16"
---

# Phase 7 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution. Test map source: `07-RESEARCH.md` → Validation Architecture.

---

## Test Infrastructure

| Property | App | Server (StiOrmocLibrary) |
|----------|-----|--------------------------|
| **Framework** | JUnit 4.13.2, hand-written fakes (`support/TestDoubles.kt`) | `node:test` + supertest + PGlite |
| **Config file** | `app/build.gradle.kts` | `apps/api/package.json` |
| **Quick run command** | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.<TestClass>" --console=plain` | `node --test <test file>` (from `apps/api`) |
| **Full suite command** | `./gradlew :app:testDebugUnitTest --console=plain` | `npm test -w @sti-library/api` |
| **Estimated runtime** | ~120 seconds | ~90 seconds |

---

## Sampling Rate

- **After every task commit:** quick command for the touched test class or server test file
- **After every plan wave:** full suite of the repo the wave touched
- **Before `/gsd-verify-work`:** both full suites green, then API 26 and API 36 emulator restore check (ask Ethan before downloading the API 26 image)
- **Max feedback latency:** 180 seconds

---

## Per-Task Verification Map

Filled by the planner per task; the decision-level map below is the contract each task maps onto.

| Decision | Behavior | Test Type | Automated Command | File Exists | Status |
|----------|----------|-----------|-------------------|-------------|--------|
| D-01 | No idle sign-out for sessions with a refresh token; legacy session keeps tracker | unit | `--tests *LegacyIdleGateTest` | ❌ W0 | ⬜ pending |
| D-02 | No `/auth/activity` call after restore or interaction when refresh token present | unit | `--tests *RestoreRefreshTest` | ❌ W0 | ⬜ pending |
| D-03 | Rejected refresh ends the session once via the Phase 1 path | unit | `--tests *RefreshInterceptorTest` | ❌ W0 | ⬜ pending |
| D-04 | Fixed 30-day expiry, never extended by rotation | unit + PGlite | `*RotateStorageTest`; `mobile-refresh.service.test.ts` | ❌ W0 | ⬜ pending |
| D-05 | Rotation returns a new pair; old token rejected; hash only stored | PGlite | `node --test .../mobile-refresh.service.test.ts` | ❌ W0 | ⬜ pending |
| D-06 | Reuse of a rotated token revokes the family | PGlite | same | ❌ W0 | ⬜ pending |
| D-07 | Password reset / deactivation / `auth_version` bump kills refresh | PGlite | same | ❌ W0 | ⬜ pending |
| D-08 | Single-flight refresh, proactive refresh, late reply never writes for another account | unit | `--tests *RefreshInterceptorTest` | ❌ W0 | ⬜ pending |
| D-09 | Offline / 5xx / 429 keep the session; offline launch stays signed in | unit | `*RefreshInterceptorTest`, `*RestoreOfflineTest` | ❌ W0 | ⬜ pending |
| D-10 | Sign-out revokes refresh token in background, even with expired access token | unit + route | `*RefreshRevokeTest`; `refresh-routes.test.ts` | ❌ W0 | ⬜ pending |
| D-11..D-13 | Known device skips code; new device / reinstall / password reset needs code | unit + PGlite | `LoginFlowTest`, `LoginRequestBodyTest` (extend); `trusted-device.test.ts` | ⚠️ partial | ⬜ pending |
| D-14, D-15 | Phone and web sessions coexist; second phone replaces first | PGlite | `session-coexistence.test.ts` | ❌ W0 | ⬜ pending |
| S3 | Every Student/Faculty `/api/v1` route works with Bearer only | supertest | `node --test src/core/api-v1-bearer-only.test.ts` | ❌ W0 | ⬜ pending |
| S4 | Refresh limiter and sign-in limits | supertest | `refresh-limits.test.ts` | ❌ W0 | ⬜ pending |
| Migration | Applies twice, RLS on, no anon/authenticated privileges | PGlite | `mobile-refresh.migration.test.ts` | ❌ W0 | ⬜ pending |
| Cancellation | `CancellationException` propagates out of refresh paths | unit | `--tests *ReviewFixesTest` | ✅ extend | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] App: `RefreshInterceptorTest.kt`, `RefreshRevokeTest.kt`, `RefreshStorageClearTest.kt`, `RestoreOfflineTest.kt`, `LegacyIdleGateTest.kt`
- [ ] App: `TestDoubles.kt` — `FakeSessionStore` new members; `routedLibraryApi` installs `RefreshInterceptor` before `authInterceptor`
- [ ] App: update `ApiClientInterceptorsTest`, `SessionErrorsTest`, `LoginRequestBodyTest`
- [ ] Server: PGlite helper that loads `029` + `032` + the new migration plus minimal `accounts`/`users`
- [ ] Server: new test files listed above (no framework install)

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Session restore after app restart on API 26 and API 36 | SES-01 | Real Keystore / EncryptedSharedPreferences behaviour | Sign in, force-stop, relaunch on each emulator; still signed in |
| Production behaviour after John deploys | SRV-01 | Draft PR; deploy and migration only after John's approval | Sign in on phone, wait past 15 min, use app; sign in on web, phone stays signed in |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 180s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
