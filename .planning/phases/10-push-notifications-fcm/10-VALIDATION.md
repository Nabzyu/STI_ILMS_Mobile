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

Server commands run in WT = `C:/Users/Ethan/Documents/github/StiOrmocLibrary-push` (`cd "$WT/apps/api"` for `node --test`); app commands run from the repo root. Full commands with their `<fails_when>` are in each plan's `<verify>`.

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 10-01-01 | 01 | 1 | SRV-04 | T-10-06 | 087 free on every branch before any file is written | git scan | `for r in $(git -C "$S" for-each-ref ...); do git -C "$S" ls-tree ...; done \| grep -c '/087_' \| grep -qx 0` | n/a | ⬜ pending |
| 10-01-02 | 01 | 1 | SRV-12 | T-10-06 | Worktree off origin/main by Ethan; clone untouched; no .env copied | git check | branch + merge-base + node_modules + clone-branch check | n/a | ⬜ pending |
| 10-01-03 | 01 | 1 | SRV-04, SRV-05, SRV-11 | T-10-01..05 | Data-only `{type,count}` body, RS256 assertion verifies, RLS on and no anon grants, 087 applies twice, flag off = no SQL, a row created before registration and released after it never pushes (D-06, `notification_timestamp`) | PGlite + supertest | `node --test src/modules/notifications/phone-push.test.ts src/modules/job-runner/job-runner.jobs.test.ts` | ❌ W0 (created in task) | ⬜ pending |
| 10-02-01 | 02 | 2 | PSH-01 | T-10-09 | google-services.json present, right package, untracked | file check | `test -f app/google-services.json && ... git ls-files ...` | n/a | ⬜ pending |
| 10-02-02 | 02 | 2 | PSH-01, PSH-10, PSH-11 | T-10-07, T-10-08, T-10-10 | Fixed safe titles, private lock screen, FID flag on, auto-init off | JVM + build | `./gradlew :app:testDebugUnitTest --tests "*PushMessageTest*" :app:assembleDebug` + merged-manifest grep | ❌ W0 (created in task) | ⬜ pending |
| 10-02-03 | 02 | 2 | PSH-01 | T-10-09 | App builds without the Firebase file | build | move file away, `assembleDebug`, move back, full suite | n/a | ⬜ pending |
| 10-03-01 | 03 | 2 | SRV-10 | T-10-12 | Retire only on FCM UNREGISTERED | PGlite | `node --test src/modules/notifications/phone-push.test.ts` | ✅ (10-01) | ⬜ pending |
| 10-03-02 | 03 | 2 | SRV-10 | T-10-11, T-10-13, T-10-14 | Token cache, one 401 retry, no id/token/key in errors or results | unit (fake transport) | `node --test src/modules/notifications/fcm-sender.test.ts src/modules/notifications/phone-push.test.ts` | ❌ W0 (created in task) | ⬜ pending |
| 10-03-03 | 03 | 2 | SRV-10 | T-10-15 | Spike sender prints status only, exits 1 without inputs | script + suite | `node apps/api/scripts/send-test-phone-push.ts` (exit 1, usage) `&& npm --prefix apps/api test` | ❌ W0 (created in task) | ⬜ pending |
| 10-04-01 | 04 | 3 | SRV-06 | T-10-17 | Revoked session stops sends; device swept | PGlite | `node --test src/modules/notifications/phone-push.lifecycle.test.ts src/modules/notifications/phone-push.test.ts` | ❌ W0 (created in task) | ⬜ pending |
| 10-04-02 | 04 | 3 | SRV-06 | T-10-16, T-10-19 | Every D-16 end path stops; idle still sends; rebind drops old account's rows | PGlite | `node --test src/modules/notifications/phone-push.lifecycle.test.ts` | ✅ (10-04-01) | ⬜ pending |
| 10-04-03 | 04 | 3 | SRV-05 | T-10-18 | GET/PUT/DELETE codes; DELETE own phone only; web routes unchanged | supertest | `node --test src/modules/notifications/phone-push.routes.test.ts ... && npm test` | ❌ W0 (created in task) | ⬜ pending |
| 10-05-01 | 05 | 3 | PSH-06 | T-10-21, T-10-22, T-10-25 | Switch on/off; PUT failure keeps choice, never ends session; late reply guarded; row previewed in `ScreenPreviews.kt` | JVM | `./gradlew :app:testDebugUnitTest --tests "*PushRepositoryTest*" --tests "*LogoutClearsStateTest*" --tests "*PushMessageTest*" :app:assembleDebug` | ❌ W0 (created in task) | ⬜ pending |
| 10-05-02 | 05 | 3 | PSH-06 | T-10-24 | Key never opened by an agent; FID stays in scratch | device | `adb shell run-as ... ls files` + `smartlib_push.xml` holds yes | n/a | ⬜ pending |
| 10-05-03 | 05 | 3 | PSH-10, PSH-11 | T-10-24 | Real FCM to an FID (Open Question 1); locked phone shows only the public text (E3) | device | one raw dump saved first to confirm the API 36 tokens, then `adb shell dumpsys notification --noredact` greps title, channel, `vis=PRIVATE` (tokens adapted and recorded) | n/a | ⬜ pending |
| 10-06-01 | 06 | 4 | SRV-08, SRV-09 | T-10-28 | Quiet hours hold, 07:00 combined send, deleted row Dropped | PGlite | `node --test src/modules/notifications/phone-push.eligibility.test.ts ...phone-push.test.ts ...lifecycle.test.ts` | ❌ W0 (created in task) | ⬜ pending |
| 10-06-02 | 06 | 4 | SRV-07 | T-10-26, T-10-29 | Exactly the D-01 set; clearance granted (Cleared or Not Cleared) and revoked each push once, the staff:clearance-override copy never; D-27 fine rule; D-06 on `notification_timestamp` (creation) under Asia/Manila, incl. a queued overdue row created before registration and released after it that must not push | PGlite | `node --test src/modules/notifications/phone-push.eligibility.test.ts` | ✅ (10-06-01) | ⬜ pending |
| 10-06-03 | 06 | 4 | SRV-08, SRV-09 | T-10-27 | Quiet-hour edges, two-group batching (reminders combined, announcements separate, at most two sends per phone per run, D-29), device cap, concurrency, 30 s budget | unit + PGlite | `node --test src/modules/notifications/phone-push.rules.test.ts ...eligibility.test.ts && npm test` | ❌ W0 (created in task) | ⬜ pending |
| 10-07-01 | 07 | 4 | PSH-03, PSH-04 | T-10-30, T-10-33 | Non-200/offline hides UI without ending the session; commit holds only the two call-site lines | JVM + build + git gate | `./gradlew ... --tests "*PushAvailabilityTest*" ... :app:assembleDebug && D=$(git show HEAD -U0 --format= -- ...DashboardOverviewScreen.kt) && ...` | ❌ W0 (created in task) | ⬜ pending |
| 10-07-02 | 07 | 4 | PSH-02, PSH-05 | T-10-31, T-10-32 | Never re-ask; switch opens settings; release cannot fake availability | JVM | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest` | ❌ W0 (created in task) | ⬜ pending |
| 10-07-03 | 07 | 4 | PSH-03, PSH-04, PSH-05 | T-10-31 | E1 allow, deny and never re-ask; E8 hidden on today's production | device | `adb` prefs `>no<` + `uiautomator dump` has no card text | n/a | ⬜ pending |
| 10-08-01 | 08 | 5 | SRV-04, SRV-11 | T-10-34 | Flag off on a DB without 087 behaves like main | PGlite | `node --test src/modules/notifications/phone-push.darkdeploy.test.ts src/core/schema-readiness.test.ts src/modules/job-runner/job-runner.jobs.test.ts` | ❌ W0 (created in task) | ⬜ pending |
| 10-08-02 | 08 | 5 | SRV-12, SRV-04 | T-10-35..37 | [BLOCKING] 087 twice on PGlite, both suites and typecheck green; reviews; PR body without secrets | PGlite + suites | `node --test .../phone-push.test.ts && npm --prefix "$WT" test && npm --prefix "$WT" run typecheck && grep ...` | ✅ | ⬜ pending |
| 10-08-03 | 08 | 5 | SRV-12 | T-10-35 | Branch pushed by Ethan; nothing merged or applied | git | upstream equals `origin/feat/phone-push` | n/a | ⬜ pending |
| 10-09-01 | 09 | 5 | PSH-08 | T-10-38, T-10-40, T-10-41 | Local clear first; DELETE with old bearer before revoke; never blocks; never ends a session; sign-out empties the tray, server session end does not (D-30) | JVM | `./gradlew :app:testDebugUnitTest --tests "*PushSignOutTest*" --tests "*SignOutRevokeTest*" --tests "*RefreshRevokeTest*" --tests "*LogoutClearsStateTest*"` | ❌ W0 (created in task) | ⬜ pending |
| 10-09-02 | 09 | 5 | PSH-07, PSH-09 | T-10-39, T-10-42 | Choice survives sign-out; re-register for Yes only; no cross-account PUT or display; push dropped with no stored session (D-30); display reads the stored session so a killed app still shows | JVM | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest` | ❌ W0 (created in task) | ⬜ pending |
| 10-09-03 | 09 | 5 | PSH-08 | T-10-38, T-10-42 | E7 client half: positive control (send while signed in shows, status 200), tray empty after sign-out, second send (200 or 404) shows nothing | device | `SCRATCH/e7.txt` records send1 200, positive >= 1, tray 0, send2 200/404; then the same dumpsys window counts 0 | n/a | ⬜ pending |
| 10-10-01 | 10 | 6 | PSH-13 | T-10-44, T-10-45 | Tap routes to Notifications; commit holds only the one call-site line | JVM + build + git gate | `./gradlew ... --tests "*PushNavigationTest*" ... :app:assembleDebug && D=$(git show HEAD -U0 --format= -- ...DashboardScreen.kt) && ...` | ❌ W0 (created in task) | ⬜ pending |
| 10-10-02 | 10 | 6 | PSH-13 | T-10-43, T-10-44 | E5 signed out, background and killed; marker unique to the Notifications list (absent on the overview) | device | `uiautomator dump` holds the app package and `$NOTIF_MARK` | n/a | ⬜ pending |
| 10-11-01 | 11 | 7 | PSH-12 | T-10-46, T-10-47 | Foreground + stored session with Yes = no banner, list refresh launched; signed out = Drop (D-30) | JVM + build | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug` | ✅ (PushMessageTest) | ⬜ pending |
| 10-11-02 | 11 | 7 | PSH-04, PSH-11, PSH-12 | T-10-46 | E2, E4, E6 (announcement muted; reservation_ready and updates still show, D-29); wiki updated | device + suite | wiki greps `&& ./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] Server worktree off `origin/main` on `feat/phone-push` (10-01 Task 2); migration `087_phone_push.sql`, number re-checked free (10-01 Task 1), with `phone-push.test.helper.ts` and `phone-push.test.ts` (10-01 Task 3); later test files are created by the task that first runs them
- [ ] Firebase project created by Ethan (10-02 Task 1); FID send spike proves one real data message reaches an FID (10-05 Tasks 2-3, RESEARCH Open Question 1)
- [ ] App build proves google-services 4.6.0 + AGP 9.0.1, with and without `google-services.json` (10-02 Tasks 2-3, RESEARCH A4)
- [ ] `PushClient` (Play services and Firebase check folded into `isSupported`) and `PushChoiceStore` interfaces with `FakePushClient` and `InMemoryPushChoices` (10-05 Task 1, `app/src/test/.../support/PushDoubles.kt`)

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Permission dialog on Android 13+, no dialog on API 26 | PSH-04, PSH-05 | System UI | RESEARCH E1, E2 |
| Background/killed delivery, safe title, private lock screen | PSH-10, PSH-11 | Real FCM delivery | RESEARCH E3 |
| No banner with app open | PSH-12 | Foreground UI | RESEARCH E4 |
| Tap opens the Notifications list (background, killed, signed out) | PSH-13 | Navigation from a real notification | RESEARCH E5 |
| Muted Announcements channel, reminders (including an `updates` push) still show; announcements never ride in a reminders push (D-29) | PSH-11 | Android settings | RESEARCH E6 |
| A push shows while signed in, the tray empties on sign-out and nothing shows after it (D-30) | PSH-08, SRV-06 | Real FCM + server | RESEARCH E7, with a positive control |
| Production APK against unchanged server hides the card | PSH-02, PSH-03 | Live production | RESEARCH E8 |
| Draft PR body and note for John; no migration applied | SRV-12 | Human review | PR checklist |
| After John deploys: E1 against production (card appears only on a 200), server half of E7 (DELETE leaves the row inactive) | PSH-03, SRV-06 | Needs the deployed server and flag | FOR-JOHN-phone-push.md "after-deploy checks"; `docs/wiki/known-gaps.md` |

Plan mapping: E1 and E8 run in 10-07 Task 3; E3 in 10-05 Task 3; E7 client half in 10-09 Task 3; E5 in 10-10 Task 2; E2, E4 and E6 in 10-11 Task 2. Debug builds for these checks use `-Ppush.debugAvailable=true` because today's production has no push route.

Device rules: never type credentials (Ethan signs in with the dedicated test account), no borrow submits on production.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies (planner, 2026-11-24: every task in 10-01..10-11 has an `<automated>` command with `<fails_when>`; revised at plan check for D-06, D-29, D-30 and the 10-10/10-11 split)
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (each new test file is created by the task that first runs it)
- [x] No watch-mode flags
- [ ] Feedback latency < 180s (device tasks wait on Ethan's sign-in; measured at execution)
- [ ] `nyquist_compliant: true` set in frontmatter (left to validate-phase)

**Approval:** pending
