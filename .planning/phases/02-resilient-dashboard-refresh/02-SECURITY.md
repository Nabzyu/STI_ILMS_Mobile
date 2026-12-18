---
phase: "2"
slug: "resilient-dashboard-refresh"
status: verified
# threats_open = count of OPEN threats at or above workflow.security_block_on severity (the blocking gate)
threats_open: 0
asvs_level: 1
created: "2026-11-14"
---

# Phase 2 — Security

> Per-phase security contract: threat register, accepted risks, and audit trail.

---

## Trust Boundaries

| Boundary | Description | Data Crossing |
|----------|-------------|---------------|
| App ↔ production API | About 13 parallel authenticated GETs per startup refresh and Overview pull, through `ApiClient` | Bearer JWT, session-ending error codes, student library lists |
| Network reply ↔ repository state | Late parallel replies written into `LibraryRepository` after sign-out, server session end or account switch | Account-scoped lists, cursors, pass, per-list error text |
| Repository state ↔ screens | Per-list `*Error` fields and the all-failed throw shown as banners | Sanitized user-facing copy only |
| Test seam ↔ production code | `ApiClient.apiOverride`, used only by unit tests | Fake `LibraryApi` |
| Emulator run ↔ repo and docs | Timing logs, screenshots, drill edit, baseline worktree | Must hold only numbers and pass/fail; screenshots stay git-ignored |

---

## Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation | Status |
|-----------|----------|-----------|----------|-------------|------------|--------|
| T-02-01 | Information Disclosure | Startup loaders under the parallel refresh (late reply after logout, session end or account switch) | high | mitigate | `tracked()` writes only if `session.isStillSignedInAs(accountId)` under `sessionWriteLock` (LibraryRepository.kt:577-578); 13 `tracked(` call sites; `endLocalSession`, `onServerSessionEnded` and `logout` take the same lock (L370, L427, L519). Pinned by the late-reply tests in RefreshStudentDataTest | closed |
| T-02-02 | Tampering | `ApiClient.apiOverride` test seam | medium | mitigate | `@Volatile internal var apiOverride: LibraryApi? = null` (ApiClient.kt:24-25); no assignment under app/src/main; RefreshStudentDataTest resets it to null | closed |
| T-02-03 | Information Disclosure | `reservationsError` surviving sign-out | medium | mitigate | Reset in `clearLocalData()`; LogoutClearsStateTest passes | closed |
| T-02-04 | Information Disclosure | Per-list error text | low | mitigate | Written only through `userFacingMessage(error, fallback)` inside `tracked()` (LibraryRepository.kt:578) | closed |
| T-02-05 | Denial of Service | Parallel burst of about 13 authenticated GETs | low | accept | See Accepted Risks Log AR-02-01 | closed |
| T-02-06 | Information Disclosure | `finesError`, `historyError`, `notificationsError`, `printHistoryError` surviving sign-out | medium | mitigate | All four reset in `clearLocalData()`; writes go through `tracked()` (T-02-01) | closed |
| T-02-07 | Tampering | Cancellation treated as a failure | low | mitigate | `failureOf` rethrows `CancellationException` (LibraryRepository.kt:556); `tracked` rethrows it (L576); pinned by `cancellingTheRefreshWritesNoError` | closed |
| T-02-08 | Denial of Service | Overview pull sends the full startup set | low | accept | See Accepted Risks Log AR-02-02 | closed |
| T-02-09 | Information Disclosure | All-failed throw shown on the Overview banner | low | mitigate | `ElmsPullRefresh` maps it through `userFacingMessage(error, "Unable to refresh. Please try again.")` (ElmsPullRefresh.kt:40) | closed |
| T-02-10 | Denial of Service | Emulator timing burst against production | medium | mitigate | 0 replies of 429 in every run; dispatcher trial not triggered, `ApiClient.kt` keeps the default 5 per host (02-03-SUMMARY.md) | closed |
| T-02-11 | Information Disclosure | Logcat dumps, screenshots, SUMMARY | medium | mitigate | Dumps deleted; `build/uishots` is git-ignored and no build file is tracked; 02-03-SUMMARY.md has no "http" substring and no student data | closed |
| T-02-12 | Tampering | Temporary `LibraryApi.kt` drill edit reaching a commit | medium | mitigate | `git diff --exit-code HEAD -- app/src/main/java/network/LibraryApi.kt` is clean | closed |
| T-02-13 | Tampering | Baseline built from the wrong code, or worktree left behind | low | mitigate | Built from a detached worktree at cbd643a; no baseline worktree remains in `git worktree list` | closed |
| T-02-14 | Spoofing | Account lockout from repeated sign-ins | low | mitigate | One human sign-in; no task signed in or out (02-03-SUMMARY.md) | closed |
| T-02-15 | Spoofing | Token-less reply re-firing a session end, or sign-out recorded as a server session end | medium | mitigate | `requestCarriesCurrentToken` returns `sent != null && sent == current` (ApiClient.kt:123-127); session-end paths run under `sessionWriteLock`; pinned by SessionEndMappingTest JWT_REQUIRED cases and `logoutMidRefreshIsNeverReportedAsASessionEnd` | closed |
| T-02-16 | Tampering | Empty-state copy shown for a failed load (displayed data integrity) | medium | mitigate | `loadFailed` guard ahead of each empty state on Reserve, Fines, Borrowing history, Notifications and both Print history lists (6 branches); closes UAT gap G-02-2 | closed |
| T-02-17 | Information Disclosure | Banner text stands alone on a failed screen | low | accept | See Accepted Risks Log AR-02-03 | closed |
| T-02-18 | Denial of Service | Failed list loses its empty-state action button | low | accept | See Accepted Risks Log AR-02-04 | closed |
| T-02-SC | Tampering | Gradle / npm / pip / cargo installs | low | accept | See Accepted Risks Log AR-02-05 | closed |

*Status: open · closed · open — below high threshold (non-blocking)*
*Severity: critical > high > medium > low — only open threats at or above workflow.security_block_on count toward threats_open*
*Disposition: mitigate (implementation required) · accept (documented risk) · transfer (third-party)*

---

## Accepted Risks Log

| Risk ID | Threat Ref | Rationale | Accepted By | Date |
|---------|------------|-----------|-------------|------|
| AR-02-01 | T-02-05 | Same requests as the sequential refresh, each once, no retries; OkHttp's default 5-per-host cap bounds concurrency; 0 replies of 429 measured | Phase 2 plan 02-01 threat model | 2026-11-13 |
| AR-02-02 | T-02-08 | Same endpoints as startup, once each, no retries (`cleanRefreshLoadsEveryList` asserts exactly once) | Phase 2 plan 02-02 threat model | 2026-11-13 |
| AR-02-03 | T-02-17 | No copy added or changed; banner text still comes from `userFacingMessage` and per-list fallbacks | Phase 2 plan 02-04 threat model | 2026-11-14 |
| AR-02-04 | T-02-18 | The Reserve page header keeps its own "Find a book" action; other empty states carry no action button | Phase 2 plan 02-04 threat model | 2026-11-14 |
| AR-02-05 | T-02-SC | No dependency added in any Phase 2 plan; coroutines and OkHttp Dispatcher already declared | Phase 2 plan threat models | 2026-11-14 |

*Accepted risks do not resurface in future audit runs.*

---

## Security Audit Trail

| Audit Date | Threats Total | Closed | Open | Run By |
|------------|---------------|--------|------|--------|
| 2026-11-14 | 19 | 19 | 0 | secure-phase orchestrator (L1 grep depth; auditor skipped per short-circuit: register authored at plan time, ASVS 1, threats_open 0) |

---

## Sign-Off

- [x] All threats have a disposition (mitigate / accept / transfer)
- [x] Accepted risks documented in Accepted Risks Log
- [x] `threats_open: 0` confirmed
