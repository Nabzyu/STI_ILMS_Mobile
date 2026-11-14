---
phase: 02-resilient-dashboard-refresh
verified: 2026-11-14T12:00:00Z
status: human_needed
score: 2/3 must-haves verified
covered_files:
  - ".planning/phases/02-resilient-dashboard-refresh/02-01-PLAN.md"
  - ".planning/phases/02-resilient-dashboard-refresh/02-01-SUMMARY.md"
  - ".planning/phases/02-resilient-dashboard-refresh/02-02-PLAN.md"
  - ".planning/phases/02-resilient-dashboard-refresh/02-02-SUMMARY.md"
  - ".planning/phases/02-resilient-dashboard-refresh/02-03-PLAN.md"
  - ".planning/phases/02-resilient-dashboard-refresh/02-03-SUMMARY.md"
  - "app/src/main/java/dashboard/account/FinesScreen.kt"
  - "app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt"
  - "app/src/main/java/dashboard/notifications/NotificationsScreen.kt"
  - "app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt"
  - "app/src/main/java/dashboard/printing/PrintingHistoryScreen.kt"
  - "app/src/main/java/dashboard/reserve/ReserveBookScreen.kt"
  - "app/src/main/java/data/LibraryRepository.kt"
  - "app/src/main/java/network/ApiClient.kt"
  - "app/src/test/java/com/example/stismartlib/RefreshStudentDataTest.kt"
  - "app/src/test/java/com/example/stismartlib/SessionEndMappingTest.kt"
  - "app/src/test/java/com/example/stismartlib/support/TestDoubles.kt"
covered_digest: "v4:sha256:2b78476d47c20bad6ab899fe93ee68c3ffeb612b7e68b9960aa6c1a2c74b0a43"
behavior_unverified: 0
overrides_applied: 0
human_verification:
  - test: "Accept or reject the REL-02 'faster' reading and the emulator timing"
    expected: "Phase median startup span (707 ms) below the cbd643a baseline median (2505 ms), same sitting, no 429 replies. REQUIREMENTS.md has no numeric threshold, so a human must confirm that 'phase median < baseline median' (here about 3.5x faster) satisfies REL-02"
    why_human: "The timing numbers exist only in 02-03-SUMMARY.md. The raw logs were deleted and the emulator run needs a signed-in real account, so the verifier cannot reproduce them. The threshold is also a judgement call"
  - test: "Review build/uishots/drill-*.png (plan 02-03 end-of-phase human-check)"
    expected: "With the reservations route failing: Overview, Fines, History and Notifications show data and no banner; Reservations shows one banner in light, dark and 1.3x font. Record pass or fail only"
    why_human: "Visual on-device check that the plan deferred to the end-of-phase checkpoint. The verifier viewed drill-reserve.png (one banner, 'This feature is not available right now.') and drill-fines.png (data, no banner) and they match. The other screens and the dark and large-font variants were not re-viewed"
---

# Phase 2: Resilient Dashboard Refresh Verification Report

**Phase Goal:** After sign-in, every list that can load does load, and quickly, even when one endpoint fails
**Verified:** 2026-11-14
**Status:** human_needed
**Re-verification:** No, initial verification

## Goal Achievement

### Observable Truths (ROADMAP success criteria)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | When one startup endpoint fails, the student still sees books, history, reservations, fines, notifications, print history and the pass; only the failed list shows its own error | VERIFIED | `refreshStudentData` (LibraryRepository.kt:529-551) fans out 11 loads with `async { failureOf(load) }`. `failureOf` catches every non-cancellation Exception, so a failure never cancels siblings. Each failing list writes its own field through `tracked(setError = ...)`: `reservationsError`, `finesError`, `historyError`, `notificationsError`, `printHistoryError`. The five screens each read exactly their own field (`ReserveBookScreen.kt:62`, `FinesScreen.kt:53`, `BorrowingHistoryScreen.kt:67`, `NotificationsScreen.kt:63`, `PrintingHistoryScreen.kt:55`), shown only when the list is empty and no pull banner shows. `eachFailingListShowsOnlyItsOwnError` loops all five and asserts the owner is the only non-null error and all others load. Screenshots agree (reserve banner present, fines clean) |
| 2 | Independent startup loads run in parallel and the dashboard fills faster on the emulator than with the sequential refresh (timed before and after) | PARTIAL (parallel: VERIFIED; emulator timing: UNCERTAIN, routed to human) | Parallelism is proven: the pre-phase code at cbd643a called the loads one after another; HEAD uses `coroutineScope { loads.map { async } }` and `startupLoadsRunInParallel` asserts at least 3 requests in flight. The timing (baseline median 2505 ms vs phase 707 ms, 0 replies of 429) is only in 02-03-SUMMARY.md. I could not reproduce it. `ApiClient.kt` and `LibraryApi.kt` match HEAD, so the drill edit did not leak into the committed code |
| 3 | Unit tests with a fake API prove a partial failure keeps every other list loaded, and a clean refresh loads every list | VERIFIED | `oneFailingEndpointLeavesEveryOtherListLoaded`, `eachFailingListShowsOnlyItsOwnError`, `twoFailuresEachKeepTheirOwnError` and `cleanRefreshLoadsEveryList` (all 7 lists, the pass, no errors, all 13 paths requested once). Fake API is `routedLibraryApi` through `ApiClient.apiOverride`. I reran `./gradlew :app:testDebugUnitTest --rerun`: 146 tests, 0 failures, 0 errors, 0 skipped |

**Score:** 2/3 truths verified (truth 2 is half verified, half routed to human)

### Plan must-have spot checks

| Must-have | Status | Evidence |
|-----------|--------|----------|
| Late reply after logout writes nothing (privacy) | VERIFIED | `tracked()` checks `session.isStillSignedInAs(accountId)` under `sessionWriteLock` before apply and before the error write. `endLocalSession`, `logout` and `onServerSessionEnded` take the same lock. Pinned by `lateRepliesAfterLogoutWriteNothing` and `assertNothingLeftBehind` (passing) |
| Token-less reply never ends a session | VERIFIED | `requestCarriesCurrentToken` returns `sent != null && sent == current` (ApiClient.kt:123-127). `SessionEndMappingTest` covers both cases. `logoutMidRefreshIsNeverReportedAsASessionEnd` passes |
| `apiOverride` is never set in `app/src/main` | VERIFIED | Grep shows the only main-source mention is the declaration and getter in ApiClient.kt. Every assignment is in tests, reset in `@After` |
| All-failed throws after all loads finish; cancel writes no error | VERIFIED | `if (failures.size == loads.size) throw failures.first()` after `awaitAll`. `everyLoadFailingThrowsAfterAllFinish` and `cancellingTheRefreshWritesNoError` pass. `DashboardOverviewScreen.kt:107` calls `refreshStudentData()` |
| New error fields cleared on sign-out | VERIFIED | Lines 1344-1366 reset all five; `LogoutClearsStateTest` passes |
| No automatic retry, no endpoint requested twice | VERIFIED | `cleanRefreshLoadsEveryList` asserts each of 13 paths exactly once |
| No student data in fixtures or this report | VERIFIED | Fixtures use synthetic values. This report holds no names, IDs or tokens |

### Requirements Coverage

| Requirement | Source Plans | Description | Status | Evidence |
|-------------|--------------|-------------|--------|----------|
| REL-01 | 02-01, 02-02, 02-03 | Other lists still load and the failed list shows its own error | SATISFIED | Truth 1 above |
| REL-02 | 02-01, 02-02, 02-03 | Independent loads run in parallel, so the dashboard fills faster | NEEDS HUMAN | Parallel structure and test verified. "Faster" rests on SUMMARY-only emulator timing, and no numeric threshold exists in REQUIREMENTS.md |
| TEST-02 | 02-01, 02-02 | Unit tests cover refresh behaviour (partial failure, all lists loaded) with a fake API | SATISFIED | Truth 3 above. 12 refresh tests plus the SessionEndMappingTest changes |

All three IDs appear in the PLAN frontmatter and in REQUIREMENTS.md (marked Complete, traceability rows for Phase 2). No orphaned requirement IDs mapped to Phase 2.

### Anti-Patterns Found

| File | Pattern | Severity | Impact |
|------|---------|----------|--------|
| app/src/main/java and app/src/test | TBD, FIXME, XXX markers in files changed by the phase | None found | Debt-marker gate clear |

Code review (02-REVIEW.md, 0 critical, 4 warnings, all `open` in the disposition ledger) was weighed against the must-haves. None undermines a ROADMAP criterion, but they are real follow-ups:

- **WR-01** (Overview pull hides partial failure; books, research, schedule, summary, receipts and pass have no error field): consistent with SC1's "only the failed list shows its own error" and with the plan's decision. It is a UX trade-off, not a gap.
- **WR-02** (`isLoading` shared flag, overlapping refreshes can clear it early): pre-existing race made more likely. Cosmetic loading-state flicker, no data leak.
- **WR-03** (a list's old error stays visible while a retry runs): the banner clears when the retry succeeds. Does not break SC1.
- **WR-04** (no test for "different account signed in" branch of the guard): the logout half of the guard is tested; the account-id comparison is not pinned by a test. A coverage gap on a privacy guard worth closing, but the code is correct on reading (`isStillSignedInAs(accountId)`).

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Full unit suite | `./gradlew :app:testDebugUnitTest --rerun` | 146 tests, 0 failures, 0 errors, 0 skipped | PASS |
| Drill edit reverted | `git diff --exit-code app/src/main/java/network/LibraryApi.kt` | exit 0 | PASS |

Probe execution: none declared by the phase.

### Human Verification Required

#### 1. REL-02 "faster" and the emulator timing

**Test:** Confirm that a phase median span of 707 ms against a cbd643a baseline median of 2505 ms (6 measured runs, same sitting, 0 replies of 429) satisfies REL-02, which has no numeric threshold. Optionally re-run the timing on the emulator.
**Expected:** Phase median below baseline median.
**Why human:** Numbers are SUMMARY-only (raw logs deleted, real account needed), and the threshold is a judgement.

#### 2. On-device failure drill screenshots

**Test:** Review `build/uishots/drill-*.png` (git-ignored; they contain a real student's first name, so do not copy them anywhere).
**Expected:** Reservations shows one banner (light, dark, 1.3x font); Overview, Fines, History and Notifications show data and no banner.
**Why human:** Visual check deferred by the plan to end-of-phase. Two screenshots were viewed by the verifier and match.

### Gaps Summary

No gaps. Every must-have that can be checked in code and tests is verified, and the suite passes on a forced rerun. The status is `human_needed` only because the REL-02 timing evidence is not reproducible by the verifier and the drill's visual check is the plan's own end-of-phase human item. The four open review warnings (WR-01 to WR-04) are recorded as follow-ups, not blockers; WR-04 is worth a test before Phase 3 relies on the guard.

---

_Verified: 2026-11-14_
_Verifier: Claude (gsd-verifier)_
