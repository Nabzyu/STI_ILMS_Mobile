# Phase 4: Dead Code Removal and Repository Split - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-11-15
**Phase:** 4-Dead Code Removal and Repository Split
**Areas discussed:** Repository split shape, Staff removal depth, Package and model homes, QR attendance naming

Ethan asked for an explanation of the four areas plus recommendations, then chose "Lock all four".

---

## Repository split shape

| Option | Description | Selected |
|--------|-------------|----------|
| Feature repos own state, facade forwards | Big class actually shrinks | ✓ |
| Facade keeps state, only code moves | Smaller diff, class stays large | |

**User's choice:** Recommendation locked. Five groups from the roadmap, no finer split, one reset call for sign-out.

## Staff removal depth

| Option | Description | Selected |
|--------|-------------|----------|
| Remove staff home, route, preview and `UserType.ADMIN`; keep role-name block | Staff still get the website message | ✓ |
| Keep `ADMIN` enum, remove screen only | Leaves a dead branch | |

**User's choice:** Recommendation locked. A restored staff session is cleared and sent to sign-in with the website message.

## Package and model homes

| Option | Description | Selected |
|--------|-------------|----------|
| Keep layout, delete the 5 empty dirs, two model homes (dto + models) | Small, safe | ✓ |
| Move everything under `com.example.stismartlib` | Touches nearly every file | |

**User's choice:** Recommendation locked.

## QR attendance naming

| Option | Description | Selected |
|--------|-------------|----------|
| Keep AttendanceScreen, delete QrLoginScreen, rename route to Attendance | Clear naming, no behaviour change | ✓ |
| Leave route named QrLogin | No rename | |

**User's choice:** Recommendation locked.

## Claude's Discretion

- Work and commit order, feature repository names, verification approach.

## Deferred Ideas

- Package move under the root package; staff support on mobile; ViewModels.
