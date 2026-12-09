---
phase: "12"
slug: "account-and-sign-in-parity"
# status lifecycle: draft (seeded by plan-phase) → validated (set by validate-phase §6)
status: draft
nyquist_compliant: false
wave_0_complete: false
created: "2026-12-09"
---

# Phase 12 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution. Derived from `12-RESEARCH.md` "## Validation Architecture".

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4.13.2 (JVM unit tests); AndroidX Test + Compose UI test (instrumented, optional) |
| **Config file** | `app/build.gradle.kts` (no separate config) |
| **Quick run command** | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.<TestClass>" --console=plain` |
| **Full suite command** | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` |
| **Estimated runtime** | ~120 seconds (full suite) |

---

## Sampling Rate

- **After every task commit:** run the task's new or edited test class with `--tests`
- **After every plan wave:** run the full suite command
- **Before `/gsd-verify-work`:** full suite green; the test count only goes up from the pre-phase baseline, except the deleted reset-code tests
- **Max feedback latency:** ~120 seconds

---

## Per-Task Verification Map

Requirement-level seed from research; the planner's task IDs fill the Task ID column.

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| TBD | TBD | TBD | ACC-01 | — | change-password sends Bearer only, no cookie; 200 clears the whole session; 422 keeps it and shows server text | unit | `./gradlew :app:testDebugUnitTest --tests "*ChangePasswordTest" --console=plain` | ❌ W0 | ⬜ pending |
| TBD | TBD | TBD | ACC-01 | — | local rule: <8 chars or mismatch, blank current, >72 bytes | unit | `./gradlew :app:testDebugUnitTest --tests "*ChangePasswordRulesTest" --console=plain` | ❌ W0 | ⬜ pending |
| TBD | TBD | TBD | ACC-01 (D-09) | — | `mustChangePassword` from sign-in, restore and 403 `PASSWORD_CHANGE_REQUIRED`; cleared by sign-out | unit | `./gradlew :app:testDebugUnitTest --tests "*MustChangePasswordTest" --console=plain` | ❌ W0 | ⬜ pending |
| TBD | TBD | TBD | ACC-01 (D-09/D-10) | — | forced route before dashboard; leaving it signs out | unit | `./gradlew :app:testDebugUnitTest --tests "*SessionRoutingTest" --console=plain` | ✅ extend | ⬜ pending |
| TBD | TBD | TBD | ACC-01 (D-07) | — | sign-out clearing still complete with the new flag | unit | `./gradlew :app:testDebugUnitTest --tests "*LogoutClearsStateTest" --console=plain` | ✅ edit | ⬜ pending |
| TBD | TBD | TBD | ACC-02 | — | `/link` body `{identifier}` trimmed, no Authorization header, email accepted; 60 s wait; 429 text | unit | `./gradlew :app:testDebugUnitTest --tests "*PasswordResetLinkTest" --console=plain` | ❌ W0 | ⬜ pending |
| TBD | TBD | TBD | ACC-02 | — | `/link` is an auth-handshake path, `/change-password` is not | unit | `./gradlew :app:testDebugUnitTest --tests "*SessionErrorsTest" --console=plain` | ✅ extend | ⬜ pending |
| TBD | TBD | TBD | ACC-03 | — | no reset-code API or screen steps remain | build | `./gradlew :app:compileDebugKotlin :app:compileDebugUnitTestKotlin --console=plain` | n/a | ⬜ pending |
| TBD | TBD | TBD | VER-01 | — | device-switch copy equals the web strings | unit | `./gradlew :app:testDebugUnitTest --tests "*DeviceSwitchCopyTest" --console=plain` | ❌ W0 | ⬜ pending |
| TBD | TBD | TBD | VER-01 | — | switch flow unchanged (`switchToken`, `x-library-device: 1`) | unit | `./gradlew :app:testDebugUnitTest --tests "*LoginFlowTest" --console=plain` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `app/src/test/java/com/example/stismartlib/ChangePasswordTest.kt` — ACC-01
- [ ] `app/src/test/java/com/example/stismartlib/ChangePasswordRulesTest.kt` — ACC-01
- [ ] `app/src/test/java/com/example/stismartlib/MustChangePasswordTest.kt` — ACC-01 (D-09)
- [ ] `app/src/test/java/com/example/stismartlib/PasswordResetLinkTest.kt` — ACC-02
- [ ] `app/src/test/java/com/example/stismartlib/DeviceSwitchCopyTest.kt` — VER-01
- [ ] Extend `SessionRoutingTest`, `SessionErrorsTest`, `LoginFlowTest`; edit `LogoutClearsStateTest` (drop `pendingResetToken`)
- No framework install needed

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Change password against production | ACC-01 | Changes a real account's password | Only Ethan's test account, signed in by Ethan, with his go-ahead; then sign in with the new password |
| Forced temporary-password flow on production | ACC-01 (D-09) | Needs an account with `must_change_password = TRUE`, which only the admin side can set | Covered on the fake API; production only if John sets a temporary password on the test account |
| Reset by emailed link end to end | ACC-03 | Sends a real email | Ethan's test account only: request the link in the app, open it, save on the web page, sign in on the phone with the emailed code |
| Screens look right (light, dark, large font) | ACC-01, ACC-02, VER-01 | Visual | `android-visual-verification` skill on the emulator |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
