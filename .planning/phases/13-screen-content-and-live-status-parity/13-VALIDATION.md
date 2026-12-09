---
phase: "13"
slug: "screen-content-and-live-status-parity"
# status lifecycle: draft (seeded by plan-phase) → validated (set by validate-phase §6)
status: draft
nyquist_compliant: false
wave_0_complete: false
created: "2026-12-10"
---

# Phase 13 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution. Derived from `13-RESEARCH.md` "## Validation Architecture".

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4.13.2 (JVM unit tests, fake API doubles in `support/TestDoubles.kt`); emulator checks per `.claude/skills/android-visual-verification` |
| **Config file** | `app/build.gradle.kts` (no separate config) |
| **Quick run command** | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.<TestClass>" --console=plain` |
| **Full suite command** | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` (458 per variant baseline) |
| **Estimated runtime** | ~120 seconds (full suite) |

---

## Sampling Rate

- **After every task commit:** quick command for the touched test class
- **After every plan:** full suite, both variants
- **Before `/gsd-verify-work`:** full suite green plus emulator light/dark pass
- **Max feedback latency:** 120 seconds

---

## Per-Task Verification Map

Filled by the planner per task. Requirement-to-test map:

| Requirement | Behavior | Test Type | Automated Command | File Exists | Status |
|-------------|----------|-----------|-------------------|-------------|--------|
| UIX-01 | `/dashboard` payload maps to every web card; empty/loaded/failed; faculty payload | unit (fake API) | `--tests "*DashboardParityTest"` | ❌ W0 | ⬜ pending |
| UIX-02 | `bookAvailabilityMessage` outputs; title payload maps | unit | `--tests "*BookAvailabilityTest"` | ❌ W0 | ⬜ pending |
| UIX-03 | Fines match `StudentFinesPage` summary, labels, empty text | unit (fake API) | `--tests "*FinesParityTest"` | ❌ W0 | ⬜ pending |
| UIX-04 | Notification icon by type, date format, priority labels, wording | unit | `--tests "*NotificationDisplayTest"` | ❌ W0 | ⬜ pending |
| UIX-05 | Research and book citation exact strings | unit | `--tests "*CitationTest"` | ❌ W0 | ⬜ pending |
| UIX-06 | Status tone map; cart-policy strings; `AddToCartResult` mapping | unit | `--tests "*StatusToneTest"`, `"*CartPolicyMessagesTest"`, `CartFlowTest` | ❌ W0 / ✅ | ⬜ pending |
| VER-02 | Faculty drawer includes printing; shared dashboard | unit | `--tests "*FacultyParityTest"` | ❌ W0 | ⬜ pending |
| VER-03 | `computeLibraryClosedNow`; poll cadence, backoff, stop on cancel; late reply after sign-out dropped | unit | `--tests "*LibraryOpenStatusTest"`, `"*LiveRefreshTest"`, `LateReplyAccountGuardTest` | ❌ W0 / ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `LibraryOpenStatusTest`, `LiveRefreshTest`, `CitationTest`, `BookAvailabilityTest`, `StatusToneTest`, `CartPolicyMessagesTest`, `NotificationDisplayTest`, `DashboardParityTest`, `FinesParityTest`, `FacultyParityTest`, each written in the plan that adds its code
- [ ] A faculty signed-in session helper in `support/TestDoubles.kt` (add a role parameter if absent)

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Dashboard card order, no app-only cards, light and dark | UIX-01 | Visual | PreviewActivity capture per android-visual-verification (wait ≥6 s after force-stop) |
| Chips, banners, empty/loading/error states, light and dark | UIX-06 | Visual | Same, for each touched screen |
| Faculty previews render with faculty items and wording | VER-02 | Visual | PreviewActivity with faculty previews |
| Pass and open status change on screen without restart | VER-03 | Needs a credentialed server change | Ethan, dedicated test account, no production writes by Claude |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
