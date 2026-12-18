# Phase 17: Floor Plan Map - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md. This log keeps the alternatives that were considered.

**Date:** 2026-12-10
**Phase:** 17-floor-plan-map
**Areas discussed:** Scope, Copy shelf, Zoom, Dark theme, Checks, John note, No shelf

---

## Scope

| Option | Description | Selected |
|--------|-------------|----------|
| Parity close-out | Confirm, polish, and close MAP-02 on its fallback; defer the highlight and note it for John | ✓ |
| Ask John for coordinates | Phase blocked until the server restores a read-only layout endpoint | |
| Hard-code shelf regions | App-side label-to-box map; breaks when the image changes | |

**User's choice:** Parity close-out

## Copy shelf

| Option | Description | Selected |
|--------|-------------|----------|
| Title only | Keep the titleId lookup | ✓ |
| Pass copyId too | Copy-specific shelf where the app knows the copy | |

## Zoom

| Option | Description | Selected |
|--------|-------------|----------|
| Add buttons | +, − and Reset view, keeping pinch and double-tap | ✓ |
| Keep as is | Pinch and double-tap only | |

## Dark theme

| Option | Description | Selected |
|--------|-------------|----------|
| Light backing | Image on a light surface, no recolouring | ✓ |
| Invert in dark | Colour filter | |
| You decide | Decide after looking on the emulator | |

## Checks

| Option | Description | Selected |
|--------|-------------|----------|
| Code + DB + device | Server source, read-only SQL, emulator smoke | ✓ |
| Code + device only | No database queries | |

## John note

| Option | Description | Selected |
|--------|-------------|----------|
| Draft note, I send | FOR-JOHN file; Ethan sends it | ✓ |
| Backlog only | Deferred idea only | |

## No shelf

| Option | Description | Selected |
|--------|-------------|----------|
| Keep today's card | "Location not recorded", word for word as on the web | ✓ |
| Add a hint | Also tell the student to ask the librarian | |

## Claude's Discretion

- Zoom button layout, the light backing token, and whether the zoom-step helper gets a unit test.

## Deferred Ideas

- Shelf highlight, which waits on server coordinates.
- Per-copy location.
