---
title: Known gaps
tags: [gaps, todo]
---

# Known gaps

Back to [index](README.md). Things found while reading the code that a new contributor should know. Each one is a fact about the current code, not a decided fix. For mismatches with the server, see [Web system vs mobile app](web-vs-mobile-comparison.md); it lists the features the app still lacks compared with the web.

Updated 2026-11-12 for branch `feat/october-features`: print submit, mark-as-read, the faculty overview, drawer search and catalogue/history paging are now real, and the local-only return-request screen was removed. Branch `feat/web-parity-gaps` then closed the detail-by-id, category filter and hard-coded cart limit items.

## Features that look done but are local only

- **Staff home** — all three counter tools are "Soon" placeholders.

## Behaviour to be aware of

- **Refresh stops at the first failure** — `refreshStudentData()` is sequential. Receipts, schedule and dashboard summary are wrapped in `runCatching`, but if books, research, history, reservations, fines, notifications, print history or the attendance pass fail, every later list stays empty and the error banner shows.
- **401 without a code** is mapped to `INVALID_CREDENTIALS` ("Invalid student ID or password.") on any endpoint and does not clear the session. Correct behaviour depends on the server sending `JWT_INVALID`/`JWT_REQUIRED` codes.
- **Session cleared but UI stays** — when `unwrap` clears the stored session on a JWT/deactivation code, the in-memory session and current screen remain until navigation or restart.
- **Launch splash and window background follow the phone's system theme**, not the saved choice. The app's own screens show the saved theme from their first frame (accepted limit, D-04 amendment 2026-12-08).

- **Phone push waits for John's deploy.** Production has no `push/phone` routes yet, so the opt-in card and the Profile switch stay hidden in release builds. After he deploys: run E1 (a real send against production) and the server half of E7. D-24 stays a known limit until PR #39 deploys: today's server ends the phone session when the same student signs in on the web, which also stops phone push until the next phone sign-in re-registers it (D-14).

## Security notes

- Backup is off (`android:allowBackup="false"`), and `res/xml/data_extraction_rules.xml` and `backup_rules.xml` exclude every domain for cloud backup and device transfer. The session never leaves the device; the catalog grid/list choice and the theme choice are therefore not restored on a new device (accepted).
- `security-crypto` 1.1.0 is stable but deprecated upstream; replacing it with direct Keystore use is deferred.

## Build / dependency notes

- Instrumented tests cover sign-in and a server session end against a fake API (MockWebServer). The new-device code step, staff refusal and the 30-day refresh path are not covered yet.
- Source directories don't match package names (see [Architecture](architecture.md#source-layout)).
