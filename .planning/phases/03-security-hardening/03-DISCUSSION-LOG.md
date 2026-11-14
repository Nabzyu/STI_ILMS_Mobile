# Phase 3: Security Hardening - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-11-14
**Phase:** 03-security-hardening
**Areas discussed:** Backup policy, Keystore failure, Debug API URL, Debug HTTP logs

---

Ethan was offered the four areas and replied "i want your recommendations". Claude gave one recommendation per area, and Ethan locked all of them together ("Lock all").

## Backup policy

| Option | Description | Selected |
|--------|-------------|----------|
| Backup fully off | `allowBackup="false"` plus rules excluding everything for cloud and device transfer | ✓ |
| Exclude session prefs only | Keep backup, exclude `smartlib_session*` | |

## Keystore failure

| Option | Description | Selected |
|--------|-------------|----------|
| Memory-only session for this run | Delete and retry once, then keep the session in memory; old fallback file deleted at launch | ✓ |
| Block sign-in with a message | Refuse to sign in when secure storage is unavailable | |

## Debug API URL

| Option | Description | Selected |
|--------|-------------|----------|
| `api.baseUrl` key, falls back to production | Debug only, trailing slash added | ✓ |
| Fall back to 10.0.2.2 local server | | |

## Debug HTTP logs

| Option | Description | Selected |
|--------|-------------|----------|
| BASIC in debug only | URLs and status codes, no headers | ✓ |
| HEADERS/BODY with Authorization redacted | | |

## Claude's Discretion

- How the memory-only fallback is shaped in code; how the phase is tested.

## Deferred Ideas

- Replacing security-crypto with direct Keystore code if the stable release is deprecated.
