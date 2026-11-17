# Phase 8: App Update Check - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-11-17
**Phase:** 08-app-update-check
**Areas discussed:** Where the minimum lives, Block or nudge, Where students get the APK, Offline and old server

Ethan answered the area picker with "give me your recommendations?". Claude gave one recommendation per area, then asked to lock them.

---

## Lock recommendations

| Option | Description | Selected |
|--------|-------------|----------|
| Lock all | Public `/api/public/mobile-app` reading Vercel env vars, versionCode compare, hard block with no nudge, https Update link with a library fallback, fail open, check at cold start | ✓ |
| Add the nudge | Same, plus a dismissible "new version available" banner | |
| Change something | Ethan names the part to change | |

**User's choice:** Lock all

### Alternatives considered in the recommendations
- Minimum source: env var (chosen) vs a database setting (deferred) vs a field on `/api/health`
- Compare: integer `versionCode` (chosen) vs `versionName` strings
- APK source: server link (chosen) vs a fixed website page vs text only (kept as the fallback)
- Failure: fail open (chosen) vs block when the check fails
- Timing: cold start (chosen) vs resume vs server header enforcement (deferred)

## Claude's Discretion

Field names, the app call's location, navigation wiring, page layout and the timeout value.

## Deferred Ideas

New-version nudge, `X-App-Version` server enforcement, re-check on resume, a database-backed setting.
