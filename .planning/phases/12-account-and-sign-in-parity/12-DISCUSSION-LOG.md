# Phase 12: Account and Sign-in Parity - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-12-09
**Phase:** 12-account-and-sign-in-parity
**Areas discussed:** Reset method, Change password placement, Temporary password, Wording

Before the questions: a production probe with empty bodies (no email sent) showed `password-recovery/request`, `/link`, `/verify`, `/reset` and `auth/change-password` are all mounted, and the app already has an in-app code reset and a device-switch dialog.

---

## Reset method

| Option | Description | Selected |
|--------|-------------|----------|
| Switch to the link | Same as web: send link, 60 s wait, finish on the web page, then sign in on the phone; deletes the app's code steps | ✓ |
| Keep the in-app code | Never leaves the app; already built; differs from web and depends on the code routes | |
| Link that opens the app | Android App Link; needs an assetlinks file on the Vercel domain (server PR) | |

**User's choice:** Switch to the link (recommended)

---

## Change password placement

| Option | Description | Selected |
|--------|-------------|----------|
| Row in Profile | Profile row opens a full screen with current, new and confirm fields | ✓ |
| Drawer item | Its own drawer entry | |
| Both | Profile row and drawer item | |

**User's choice:** Row in Profile (recommended)

---

## Temporary password

| Option | Description | Selected |
|--------|-------------|----------|
| Force it after sign-in | Change password opens before the dashboard when the server flags it | ✓ |
| Banner only | Let them in with a banner | |
| Ignore | No special handling | |

**User's choice:** Force it after sign-in (recommended)

---

## Wording

| Option | Description | Selected |
|--------|-------------|----------|
| Word for word | Web's exact text; adapt browser-only words, drop staff links; device prompt stays a dialog | ✓ |
| Same meaning, app tone | Keep the app's phrasing where it exists | |

**User's choice:** Word for word (recommended)

---

## Claude's Discretion

- Password show/hide toggles, Profile row placement and screen layout, how the forced-change gate is wired into navigation.
- Follow-ups stated to the user and not objected to: forgot password accepts School ID or email; a successful change signs out and returns to sign-in (Phase 7 D-07); leaving the forced change signs out; ACC-03 is reworded for the link flow.

## Deferred Ideas

- Android App Link for the reset link (needs a server-hosted assetlinks file).
