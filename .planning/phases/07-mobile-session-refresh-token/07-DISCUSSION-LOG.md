# Phase 7: Mobile Session Refresh Token - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-11-16
**Phase:** 07-mobile-session-refresh-token
**Areas discussed:** Idle sign-out on phone, Refresh rules, What is a new device, Phone vs web sessions

Ethan asked for recommendations instead of picking areas. Claude recommended an answer for all four, and explained what removing the idle sign-out and the `/auth/activity` pings means (the refresh token renews the access token instead). Ethan locked all four.

---

## Idle sign-out on phone

| Option | Description | Selected |
|--------|-------------|----------|
| Drop idle sign-out and activity pings | Refresh token renews the access token; server session-end codes still sign out | ✓ |
| Keep 10-minute idle sign-out | Cancels out the 30-day session | |

## Refresh rules

| Option | Description | Selected |
|--------|-------------|----------|
| Fixed 30 days, rotate every use, reuse revokes family, hash only | Predictable; limits a stolen token | ✓ |
| Sliding 30 days | Session could be kept alive forever | |

## What is a new device

| Option | Description | Selected |
|--------|-------------|----------|
| Existing server device ID in encrypted storage; reinstall or password reset = new | Reuses `saveDeviceCookie` | ✓ |

## Phone vs web sessions

| Option | Description | Selected |
|--------|-------------|----------|
| One phone session alongside web sessions; a second phone replaces the first | Web sign-in no longer kills the phone | ✓ |
| Strict one session per account | A web sign-in would end the 30-day phone session | |

## Claude's Discretion

Endpoint and table shape, refresh timing and lock shape, storage layout, S4 numbers, old-server detection.

## Deferred Ideas

App lock (PIN or fingerprint), S2 OpenAPI spec, finishing the device-switch flow in the app.
