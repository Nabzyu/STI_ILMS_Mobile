---
phase: 02-resilient-dashboard-refresh
plan: 03
subsystem: testing
tags: [emulator-timing, failure-drill, android]
requires:
  - phase: 02-01
    provides: "parallel refreshStudentData fan-out"
  - phase: 02-02
    provides: "per-list error state; overview pull uses the same parallel refresh"
provides:
  - "Measured startup-refresh span: 2505 ms (cbd643a baseline) vs 707 ms (phase build), same sitting"
  - "network client maxRequestsPerHost left at the default 5: the measured rule did not call for a change"
  - "On-device failure drill: only the Reservations screen shows an error banner"
affects: [phase-2-verification, phase-4-repository-split]
tech-stack:
  added: []
  patterns: ["span = earliest request line to latest response line over the 13 startup paths, from the debug request log"]
key-files:
  created: []
  modified: []
key-decisions:
  - "Dispatcher left at the client default (5 per host): phase median 707 ms is under half of the 2505 ms baseline, so the rule did not trigger"
requirements-completed: [REL-02, REL-01]
status: complete
commits: 0
plan_head_before: 28af3897018bbd1a16e9370fec7088be3a216619
plan_head_after: 28af3897018bbd1a16e9370fec7088be3a216619
actuals:
  tokens: 0
  tasks: 3
  commits: 0
duration: 90min
completed: 2026-11-14
---

# Phase 2 Plan 03: Emulator timing and on-device failure drill Summary

On the emulator against production, the parallel refresh fills the dashboard in a 707 ms median span against 2505 ms for the pre-phase commit cbd643a (about 3.5 times faster), and with the reservations route failing only the Reservations screen shows an error banner.

No source file changed in this plan. The only commits are the metadata commit for this SUMMARY, STATE, ROADMAP and REQUIREMENTS, which is why `commits: 0` (no code commits, docs only).

## Timing

Setup: Pixel_5 emulator, one signed-in account, one network, one sitting. Baseline APK built from cbd643a in a detached temporary worktree (removed afterwards). Phase APK built from 28af389. Before each series I pulled the installed APK from the device and confirmed its SHA-256 matches the intended APK. Each run: clear log, force-stop, cold start, wait 20 s on the device, dump the log. The span is the time from the earliest request line to the latest response line among the 13 startup paths.

| Build | Warm-up (discarded) | Run 1 | Run 2 | Run 3 | Median |
|-------|---------------------|-------|-------|-------|--------|
| Baseline (cbd643a) | 2350 ms | 2571 ms | 2505 ms | 2364 ms | B = 2505 ms |
| Phase (28af389) | 1100 ms | 707 ms | 734 ms | 707 ms | P = 707 ms |

- Six measured spans in ms: 2571, 2505, 2364 (baseline); 707, 734, 707 (phase).
- Each run logged all 13 startup requests and all 13 replies.
- 429 replies: 0 in every run, both builds.
- REL-02 reading used here (see plan assumptions): phase median lower than baseline median in the same sitting. P is lower than B. The gap is far above the plan's 10 percent noise band. The phase run-to-run spread is 27 ms, the baseline spread is 207 ms.
- No run landed on the sign-in screen; the session held throughout.

### Dispatcher decision

The rule applies only if P is more than B / 2 (1252.5 ms) with no 429. P = 707 ms is well under that, so the dispatcher change was **not tried and not applied**. `ApiClient.kt` is identical to HEAD, and `maxRequestsPerHost` stays at the client default of 5. This settles research open question 3: no change needed.

### Measurement note

Four earlier runs (spans 718 to 935 ms) were taken before I verified which APK was installed. After the emulator restart, the device held a build whose hash matched neither of my two APKs, so I discarded those four runs, re-installed the baseline, confirmed its hash, and re-measured. The numbers above are from verified installs only.

## Failure drill (REL-01, on device)

A temporary local edit appended "-drill" to the reservations path so production answers an unknown route. The debug build was installed, then cold-started and given 20 s. Screens checked in turn, with screenshots in the git-ignored `build/uishots/drill-*.png`:

| Screen | Result |
|--------|--------|
| Overview | Data shows, no error banner |
| Reservations (Reserve a Book flow) | One error banner ("This feature is not available right now."), light, dark and 1.3x font scale all legible, nothing clipped |
| Fines | Data shows, no error banner |
| Borrowing history | Data shows, no error banner |
| Notifications | Data shows, no error banner |

**Drill result: pass.** The session did not end, which confirms research assumption A6 (an unknown route answers a plain failure, not a session-ending code).

Afterwards: `git checkout -- app/src/main/java/network/LibraryApi.kt`; `git diff --exit-code` on that file exits 0; the committed phase APK is reinstalled (hash verified); font scale and night mode are reset to defaults. Raw log dumps in `build/timing/` were deleted once the spans were computed.

Human-check for `/gsd-verify-work` (end-of-phase mode): review `build/uishots/drill-*.png`. Overview, Fines, History and Notifications show data and no banner; Reservations shows one banner in light, dark and large font. Record pass or fail only.

## Verification

- `git diff --exit-code -- app/src/main/java/network/LibraryApi.kt`: exit 0.
- `git diff --exit-code HEAD -- app/src/main/java/network/ApiClient.kt`: exit 0.
- Full unit suite (`:app:testDebugUnitTest` after a clean): BUILD SUCCESSFUL, 146 tests, 0 failures.
- Baseline worktree directory no longer exists; `git worktree list` shows only the main tree and the four pre-existing `.claude/worktrees` entries.

## Deviations from Plan

None to code. Two procedural notes:

1. **Installed-build check added.** The plan assumed the baseline stays installed from Task 1. The emulator was restarted at the checkpoint and the installed build no longer matched the baseline. I added a hash comparison before each series and re-measured. Not a Rule 1 to 4 deviation; it protects the comparison.
2. **Sign-in step at the checkpoint.** On first launch the app was already on the emailed-code step before I had typed anything. The cause was not established: either stored login state or a request submitted at the same moment I dismissed the "System UI isn't responding" dialog with a tap on its Wait button. I never typed credentials and never signed in or out. Reported to the orchestrator at the checkpoint.

## Known Stubs

None.

## Threat Flags

None. No new endpoints, auth paths or schema changes. The drill edit never reached a commit (T-02-12). The SUMMARY holds numbers and pass or fail only (T-02-11).

## Self-Check

- build/timing/app-debug-baseline.apk and app-debug-phase.apk exist (git-ignored).
- build/uishots/timing-signed-in.png and drill-*.png exist (git-ignored).
- No raw dumps remain in build/timing.
- This SUMMARY contains no URL and no student data.

## Self-Check: PASSED
