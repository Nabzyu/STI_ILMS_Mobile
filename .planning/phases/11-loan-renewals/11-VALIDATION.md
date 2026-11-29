---
phase: "11"
slug: "loan-renewals"
# status lifecycle: draft (seeded by plan-phase) → validated (set by validate-phase §6)
# audit-milestone §5.5 distinguishes NOT-VALIDATED (draft) from PARTIAL (validated + nyquist_compliant: false) (#2117)
status: draft
nyquist_compliant: false
wave_0_complete: false
created: "2026-11-29"
---

# Phase 11 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4.13.2; HTTP faked with `routedLibraryApi` + `FakeSessionStore` (`app/src/test/java/com/example/stismartlib/support/TestDoubles.kt`) |
| **Config file** | none (Gradle defaults) |
| **Quick run command** | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.RenewalContractTest" --tests "com.example.stismartlib.UserFacingErrorsTest" --tests "com.example.stismartlib.LogoutClearsStateTest" --console=plain` |
| **Full suite command** | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` |
| **Estimated runtime** | ~120 seconds (full suite) |

---

## Sampling Rate

- **After every task commit:** Run the quick run command
- **After every plan wave:** Run the full suite command
- **Before `/gsd-verify-work`:** Full suite must be green and `graphify update .` run
- **Max feedback latency:** 120 seconds

---

## Per-Task Verification Map

Filled in by the planner per task. Behaviour-to-test map from research:

| Requirement | Behavior | Test Type | Automated Command | File Exists | Status |
|-------------|----------|-----------|-------------------|-------------|--------|
| RNW-01 | History row parses `renewalCount`, `maxRenewals`, `canRequestRenewal`; missing fields → not renewable | unit | `--tests "*RenewalContractTest.historyRow*"` | ❌ W0 | ⬜ pending |
| RNW-02 | Renew shown only for Borrowed + `canRequestRenewal`; "Renewed X of Y" label rules | unit | `--tests "*RenewalContractTest.rowRules*"` | ❌ W0 | ⬜ pending |
| RNW-03 | Preflight GET path and DTO mapping (nullable max/proposed, blockers) | unit | `--tests "*RenewalContractTest.preflight*"` | ❌ W0 | ⬜ pending |
| RNW-04 | POST path and body exactly `{"requestKey":...}`; same key reused on retry | unit | `--tests "*RenewalContractTest.requestKey*"` | ❌ W0 | ⬜ pending |
| RNW-05 | Approved reloads history and My Books; failed reload does not report failure | unit | `--tests "*RenewalContractTest.approved*"` | ❌ W0 | ⬜ pending |
| RNW-06 | Rejected returns decision with no reload; unknown status not approved | unit | `--tests "*RenewalContractTest.rejected*"` | ❌ W0 | ⬜ pending |
| RNW-07 | 429 / 403 `LIBRARY_CLOSED_VIEW_ONLY` / 409 key conflict / offline copy | unit | `--tests "*RenewalContractTest.errors*" --tests "*UserFacingErrorsTest"` | ❌ W0 | ⬜ pending |
| RNW-08 | Logout still clears all account state | unit | `--tests "*LogoutClearsStateTest"` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

Per-task assignment (planner, 2026-11-29):

| Task | Requirements | Tests added | Verify |
|------|--------------|-------------|--------|
| 11-01 T1 (tracer) | RNW-01..05, RNW-08 | historyRowParsesRenewalFieldsAndOffersRenew, approvedRenewalPostsKeyAndReloadsInOrder, approvedNoticeAndUsageCopy, preflightConfirmOnlyWhenEligibleAndIdle | RenewalContractTest + LogoutClearsStateTest + LibraryRepositoryFacadeTest + assembleDebug |
| 11-01 T2 | RNW-01, RNW-02, RNW-04, RNW-05, RNW-08 | historyRowWithoutRenewalFields…, rowRulesRenewOnly…, requestKey* (4), approvedFailedReload…, approvedLateReloadAfterSignOut…, errorsCancellationIsRethrown | RenewalContractTest + LogoutClearsStateTest, then full suite |
| 11-02 T1 | RNW-03, RNW-06 | rejected* (3), preflightBlockersKeepServerOrder, preflightNotEligibleWithoutBlockersShowsFallback | RenewalContractTest + LogoutClearsStateTest + assembleDebug |
| 11-02 T2 | RNW-07, RNW-08 | errors* (7) in RenewalContractTest, including final codes stopping Confirm; 3 in UserFacingErrorsTest | quick run command, then full suite |
| 11-03 T1 | RNW-02, RNW-03, RNW-08 | rowRulesRenewedLabelNeedsBothCounts; PreviewActivity captures in build/uishots/ | RenewalContractTest + assembleDebug, full suite, capture listing |
| 11-03 T2 | RNW-05 (live) | none (Ethan's approved production renewal) | resume signal |

---

## Wave 0 Requirements

- [ ] `app/src/test/java/com/example/stismartlib/RenewalContractTest.kt` — covers RNW-01..RNW-07
- [ ] Extend `UserFacingErrorsTest.kt` — `RENEWAL_REQUEST_KEY_CONFLICT` branch, 429/403 pass-through
- [ ] Renewable-row preview in `app/src/main/java/ui/preview/ScreenPreviews.kt`

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Renew button, label, dialog states in light/dark and large font | RNW-02 | No Compose UI test harness for screens | `@Preview` + `android-visual-verification` on the camera-less Pixel_5 AVD |
| One real approved renewal | RNW-05 | Writes to production; needs a librarian checkout and library hours | Librarian checks a book out to the test account; Ethan signs in; renew once; confirm new due date shows |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
