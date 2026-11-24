---
phase: "10"
slug: "push-notifications-fcm"
# status lifecycle: draft (seeded by plan-phase) → validated (set by validate-phase §6)
status: draft
nyquist_compliant: false
wave_0_complete: false
created: "2026-11-24"
---

# Phase 10 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution. Requirement-to-test map and emulator checks E1-E8: `10-RESEARCH.md` § Validation Architecture.

---

## Test Infrastructure

| Property | Server (StiOrmocLibrary worktree) | App (this repo) |
|----------|-----------------------------------|-----------------|
| **Framework** | `node:test` + PGlite | JUnit 4.13.2 |
| **Config file** | `apps/api/package.json` | `app/build.gradle.kts` |
| **Quick run command** | `cd apps/api && node --test src/modules/notifications/phone-push*.test.ts src/modules/notifications/fcm-sender.test.ts` | `./gradlew :app:testDebugUnitTest --tests "*Push*" --console=plain` |
| **Full suite command** | `npm test` and `npm run typecheck` at the worktree root | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` (264 baseline) |
| **Estimated runtime** | ~120 seconds | ~180 seconds |

---

## Sampling Rate

- **After every task commit:** the quick command for the side the task touched
- **After every plan wave:** both full suites for the sides touched in that wave
- **Before `/gsd-verify-work`:** both full suites green, emulator checks E1-E8 recorded, `graphify update .` run
- **Max feedback latency:** 180 seconds

---

## Per-Task Verification Map

Filled in by the planner from the plans' `<verify>` blocks. Requirement IDs: SRV-04..SRV-12 (server), PSH-01..PSH-13 (app), as proposed in `10-RESEARCH.md`.

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 10-XX-XX | XX | X | SRV-/PSH- | T-10-XX | per plan | unit / PGlite / build | per plan | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] Server worktree off `origin/main` on a new branch; migration `087_phone_push.sql` (number re-checked free) and the server test files named in RESEARCH
- [ ] Firebase project created by Ethan; FID send spike proves one real data message reaches an FID (RESEARCH Open Question 1)
- [ ] App build proves google-services 4.6.0 + AGP 9.0.1, with and without `google-services.json` (RESEARCH A4)
- [ ] `PushClient`, `PlayServicesCheck`, `PushPreferences` interfaces with fakes under `app/src/test/`

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Permission dialog on Android 13+, no dialog on API 26 | PSH-04, PSH-05 | System UI | RESEARCH E1, E2 |
| Background/killed delivery, safe title, private lock screen | PSH-10, PSH-11 | Real FCM delivery | RESEARCH E3 |
| No banner with app open | PSH-12 | Foreground UI | RESEARCH E4 |
| Tap opens the Notifications list (signed in, killed, signed out) | PSH-13 | Navigation from a real notification | RESEARCH E5 |
| Muted Announcements channel, reminders still show | PSH-11 | Android settings | RESEARCH E6 |
| Nothing arrives after sign-out | PSH-08, SRV-06 | Real FCM + server | RESEARCH E7 |
| Production APK against unchanged server hides the card | PSH-02, PSH-03 | Live production | RESEARCH E8 |
| Draft PR body and note for John; no migration applied | SRV-12 | Human review | PR checklist |

Device rules: never type credentials (Ethan signs in with the dedicated test account), no borrow submits on production.

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 180s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
