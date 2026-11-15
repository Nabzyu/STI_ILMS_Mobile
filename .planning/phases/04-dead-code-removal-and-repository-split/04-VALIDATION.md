---
phase: "04"
slug: "dead-code-removal-and-repository-split"
# status lifecycle: draft (seeded by plan-phase) → validated (set by validate-phase §6)
# audit-milestone §5.5 distinguishes NOT-VALIDATED (draft) from PARTIAL (validated + nyquist_compliant: false) (#2117)
status: draft
nyquist_compliant: false
wave_0_complete: false
created: "2026-11-15"
---

# Phase 04 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution. Source: `04-RESEARCH.md` § Validation Architecture.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4.13.2, plain `runBlocking` (no MockK, Robolectric or MockWebServer) |
| **Config file** | none; release unit tests enabled in `app/build.gradle.kts` `beforeVariants` |
| **Quick run command** | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.<Class>"` |
| **Full suite command** | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest` |
| **Baseline** | 36 suites, 185 tests, 0 failures (measured 2026-11-15) |
| **Estimated runtime** | ~90 seconds (full debug suite, warm daemon) |

---

## Sampling Rate

- **After every task commit:** quick command for the touched class plus `*LogoutClearsStateTest`
- **After every plan wave:** `./gradlew :app:testDebugUnitTest` (at least 185 tests plus new ones; the count may fall only by deliberately removed staff assertions)
- **Before `/gsd-verify-work`:** `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleRelease`, manifest greps, empty-dir check, emulator smoke, then `graphify update .`
- **Max feedback latency:** 120 seconds

---

## Per-Task Verification Map

Task IDs are filled in by the planner. Requirement-level map:

| Requirement | Behavior | Test Type | Automated Command | File Exists | Status |
|-------------|----------|-----------|-------------------|-------------|--------|
| CLN-01 | Reset reaches every feature's state | unit (reflection) | `--tests "*LogoutClearsStateTest"` | ✅ (edit helper, W0) | ⬜ pending |
| CLN-01 | Startup refresh, partial failure, epoch and late-reply guards | unit | `--tests "*RefreshStudentDataTest"` | ✅ | ⬜ pending |
| CLN-01 | Sign-out revoke; session-end mapping | unit | `--tests "*SignOutRevokeTest" --tests "*SessionEndMappingTest"` | ✅ | ⬜ pending |
| CLN-01 | Facade forwards snapshot state; `session` setter works | unit | `--tests "*LibraryRepositoryFacadeTest"` | ❌ W0 | ⬜ pending |
| CLN-01 | Cart rules and `submitBorrowCart` | unit (routed stub) | `--tests "*CartFlowTest"` | ❌ W0 | ⬜ pending |
| CLN-01 | `saveProfile` writes `session` and `SessionStorage` | unit (routed stub) | `--tests "*ProfileSaveTest"` | ❌ W0 | ⬜ pending |
| CLN-01 | Print guards (size, copies, service off, submitting flag reset) | unit | `--tests "*PrintingGuardsTest"` | ❌ W0 | ⬜ pending |
| CLN-03 | Staff sign-in refused with `STAFF_ACCOUNT_NOT_SUPPORTED`; saved staff session dropped with reason and staff message | unit (routed stub) | `--tests "*StaffAccountTest"` | ❌ W0 | ⬜ pending |
| CLN-03 | `isStaffAccountRole` matches staff names; `fromServerRole` yields STUDENT/FACULTY only | unit | `--tests "*UserTypeTest"` | ✅ (rewrite) | ⬜ pending |
| CLN-03 | No staff route remains | static | `git grep -nE "StaffHome\|staff_home\|isStaff\|UserType\.ADMIN" -- app/src` prints nothing | n/a | ⬜ pending |
| CLN-02 | No camera or ML Kit in merged release manifest, APK or classpath | static build | grep `camera\|mlkit\|barcode\|vision\|play-services` on `app/build/intermediates/merged_manifests/release/processReleaseManifest/AndroidManifest.xml` prints nothing | n/a | ⬜ pending |
| CLN-02 | Route renamed, no `QrLogin` left | static + compile | `git grep -nE "QrLogin\|qr_login\|onNavigateToQrLogin" -- app/src` empty; `./gradlew :app:compileDebugKotlin` | n/a | ⬜ pending |
| CLN-04 | No empty directories under `app/src/main` | static | `find app/src/main -type d -empty` prints nothing | n/a | ⬜ pending |
| CLN-04 | Domain types live in `data/models/` | static | `git grep` for the moved `data class` names shows only `data/models/` | n/a | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] Re-point `LogoutClearsStateTest` field discovery at an owner list (green against the monolith first)
- [ ] `StaffAccountTest` written before staff removal (RED on the reason message, then GREEN)
- [ ] `LibraryRepositoryFacadeTest`, `CartFlowTest`, `ProfileSaveTest`, `PrintingGuardsTest` as characterization tests on the monolith
- No framework install needed

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| App installs and runs with no camera | CLN-02 | needs an emulator started with `-camera-back none -camera-front none` | install release/debug APK, launch, confirm no crash |
| Sign in, catalog, cart, history, print request, sign out unchanged | SC-4 / CLN-01 | sign-in needs the emailed code | follow `android-visual-verification` skill with a test account only; clear app data afterwards |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
