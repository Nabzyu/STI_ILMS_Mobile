# Phase 5: Theme, Top Bar and UI Tests - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-12-08
**Phase:** 05-theme-top-bar-and-ui-tests
**Areas discussed:** Theme choice, Top bar (CLN-06), Fake API for UI tests, Which flows the tests cover

Ethan asked for recommendations on all four areas ("What do you suggest"), then accepted all four.

---

## Theme choice

| Option | Description | Selected |
|--------|-------------|----------|
| Keep Light/Dark/System, saved on device, survives sign-out, drawer toggle unchanged | Smallest change; follows CatalogViewPrefs | ✓ |
| Light/Dark only | Drops System | |

**User's choice:** Recommended option.

## Top bar (CLN-06)

| Option | Description | Selected |
|--------|-------------|----------|
| Treat as fixed; guard with an instrumented test | Code already shows one bell and no Messages icon | ✓ |
| Further top-bar changes | | |

**User's choice:** Recommended option.

## Fake API for UI tests

| Option | Description | Selected |
|--------|-------------|----------|
| OkHttp MockWebServer | Real network stack and session-end handling; one test-only library | ✓ |
| In-app fake LibraryApi | No new library, but skips HTTP and the session-end mapping | |

**User's choice:** Recommended option.

## Which flows the tests cover

| Option | Description | Selected |
|--------|-------------|----------|
| The two roadmap flows plus the top-bar check | Sign-in to dashboard (no code step), session end to sign-in | ✓ |
| Also new-device code step and staff refusal | | |

**User's choice:** Recommended option.

---

## Claude's Discretion

- Base URL swap mechanism for instrumented runs (release URL must not change).
- Keeping Firebase/FCM out of the way in instrumented runs.
- Preference names and where the save happens; test file layout.

## Deferred Ideas

- Instrumented tests for the code step, staff refusal and refresh path.
- Instrumented tests in CI.
