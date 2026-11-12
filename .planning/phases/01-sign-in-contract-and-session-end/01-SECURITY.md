---
phase: "1"
slug: "sign-in-contract-and-session-end"
status: verified
# threats_open = count of OPEN threats at or above workflow.security_block_on severity (the blocking gate)
threats_open: 0
asvs_level: 1
created: "2026-11-12"
---

# Phase 1 — Security

> Per-phase security contract: threat register, accepted risks, and audit trail.

---

## Trust Boundaries

| Boundary | Description | Data Crossing |
|----------|-------------|---------------|
| App ↔ production API | HTTPS calls from `ApiClient` (JSON envelopes and raw PDF/PNG downloads) | Bearer JWT, session-ending error codes, student library data |
| Session store ↔ memory | `SessionStorage` (encrypted prefs) and `LibraryRepository` state | JWT, account identity, account-scoped lists, reset token and activation grant |
| Repo docs ↔ readers | Bug report, wiki, CONCERNS.md, phase summaries | Must hold only synthetic IDs and pass/fail results |

---

## Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation | Status |
|-----------|----------|-----------|----------|-------------|------------|--------|
| T-01-01 | Elevation of Privilege | `downloadPdf`, `loadAttendancePass` raw responses | high | mitigate | `ApiClient.endSessionIfNeeded` called at `LibraryRepository.kt:1053` and `:1366`; raw-response tests in `SessionEndMappingTest` | closed |
| T-01-02 | Tampering | `unwrap` / `endSessionIfNeeded` late reply for older token | high | mitigate | `requestCarriesCurrentToken` guard (`ApiClient.kt:107`, `:116`); stale-token tests | closed |
| T-01-03 | Information Disclosure | `unwrap` 401 fallback message | low | mitigate | Wrong-password text only on handshake paths; bare-401 tests | closed |
| T-01-04 | Information Disclosure | `clearLocalData` cross-account data | high | mitigate | Four missing resets added; `LogoutClearsStateTest` reflection guard on logout and server-end paths | closed |
| T-01-05 | Information Disclosure | `pendingResetToken` / `pendingActivationGrant` | medium | mitigate | `endLocalSession` calls `clearPendingRecovery()` (`LibraryRepository.kt:414`); pinned by test | closed |
| T-01-06 | Elevation of Privilege | `AppNavGraph` session-end redirect | medium | mitigate | `shouldReturnToSignIn` (`NavGraph.kt:19`, used at `:33`); `SessionRoutingTest`. Redirect timing on device still to confirm in UAT | closed |
| T-01-07 | Denial of Service | `login` body attempt budget | medium | mitigate | `loginRequestFor` (`LoginFlow.kt:91`) sends one fixed body, no `login_as`; `LoginRequestBodyTest` | closed |
| T-01-08 | Information Disclosure | Docs and summaries | medium | mitigate | Only synthetic IDs (`00000000000`, the pre-existing `02000123456` example) found; no tokens or emails | closed |
| T-01-09 | Information Disclosure | Authorization header on sign-in | medium | mitigate | `authInterceptor` strips it on handshake paths; wire test asserts null header with an old token stored | closed |
| T-01-10 | Information Disclosure | `loadAttendancePass` assignment after PNG call | medium | mitigate | `if (!session.isStillSignedInAs(accountId)) return@withContext` before assignment (also blocks a different account signed in since; fixed WR-01 in fb8dbfa, `LateReplyAccountGuardTest`) | closed |
| T-01-SC | Tampering | Dependency installs | low | accept | No dependency added: `gradle/libs.versions.toml` and `app/build.gradle.kts` unchanged since `488a242` | closed |

*Status: open · closed · open — below high threshold (non-blocking)*
*Severity: critical > high > medium > low — only open threats at or above workflow.security_block_on count toward threats_open*
*Disposition: mitigate (implementation required) · accept (documented risk) · transfer (third-party)*

---

## Accepted Risks Log

| Risk ID | Threat Ref | Rationale | Accepted By | Date |
|---------|------------|-----------|-------------|------|
| AR-01-01 | T-01-SC | Phase adds no new packages; build files unchanged | plan-time threat model | 2026-11-12 |

*Accepted risks do not resurface in future audit runs.*

---

## Security Audit Trail

| Audit Date | Threats Total | Closed | Open | Run By |
|------------|---------------|--------|------|--------|
| 2026-11-12 | 11 | 11 | 0 | execute-phase orchestrator (ASVS L1 grep verification) |

---

## Sign-Off

- [x] All threats have a disposition (mitigate / accept / transfer)
- [x] Accepted risks documented in Accepted Risks Log
- [x] `threats_open: 0` confirmed
- [x] `status: verified` set in frontmatter

**Approval:** verified 2026-11-12
