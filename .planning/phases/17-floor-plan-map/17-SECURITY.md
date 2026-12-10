---
phase: "17"
slug: "floor-plan-map"
status: verified
# threats_open = count of OPEN threats at or above workflow.security_block_on severity (the blocking gate)
threats_open: 0
asvs_level: 1
block_on: high
created: "2026-12-10"
---

# Phase 17 — Security

> Per-phase security contract: threat register, accepted risks, and audit trail.
> Path keys: `A/` = `app/src/main/java/`, `AT/` = `app/src/test/java/com/example/stismartlib/`, `P/` = `.planning/phases/17-floor-plan-map/`, `UI/` = git-ignored `build/uishots/phase17/`. Code diff audited: `53e46b8..HEAD -- app/` (3 files). Line numbers as of HEAD `a44a78a`.

---

## Trust Boundaries

| Boundary | Description | Data Crossing |
|----------|-------------|---------------|
| Production API -> app | `GET /floor-plan/image` and `/location` replies are rendered | image URL, upload date and uploader, shelf label |
| Public storage URL -> Coil | The app downloads and decodes the file the URL points at | image bytes |
| Agent -> production database | SQL against the live database that serves students | aggregate counts, schema metadata |
| Production data -> repo docs | Query results and server facts written into planning docs in git | counts, yes/no, route and table names |
| Agent -> server team | A drafted note could be sent, or a server PR opened, without Ethan | FOR-JOHN note |
| Signed-in emulator -> production API | Real student-role session during the smoke test | bearer session, reads |
| Emulator screen -> files | Screenshots and UI dumps of a signed-in session | rendered screens |
| Emulator state -> later runs | Settings, app data and server session left behind | font_scale, uimode, shared_prefs, session |

---

## Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation / Evidence | Status |
|-----------|----------|-------------|----------|-------------|------------|--------|
| T-17-01 | DoS | `ZoomableFloorPlan` decode | low | mitigate | `A/dashboard/floorplan/FloorPlanScreen.kt:78` `MAX_DECODE_PX = 2048`; `:262` `ImageRequest...size(MAX_DECODE_PX)`; `:326` `AsyncImage(model = request)`. This is the only AsyncImage that renders the floor plan URL (both entry points, drawer and "View location", go through `FloorPlanImageArea` -> `ZoomableFloorPlan`). No `Size.ORIGINAL` anywhere in `A/` | closed |
| T-17-02 | Info disclosure | Error banner on load failure | low | mitigate | `FloorPlanScreen.kt:116` `error = userFacingMessage(failure, ...)` in the `LaunchedEffect`, which the diff does not touch; `CancellationException` rethrown at `:113-114`; the banner shows only `error` (`:164-166`) | closed |
| T-17-03 | Spoofing / Tampering | Image URL from the API reply | low | accept | AR-17-01. Premises checked: `app/src/main/res/xml/network_security_config.xml:6` `base-config cleartextTrafficPermitted="false"` (wired in `AndroidManifest.xml:21`); release API base is https (`app/build.gradle.kts:14,63`); `A/network/` and the DTOs are unchanged in the range. No custom Coil `ImageLoader` exists, so Coil's own client fetches the URL and the bearer interceptor never sends the token to the storage host | closed |
| T-17-SC | Tampering | Gradle / package installs (plans 01, 02, 03) | low | accept | AR-17-02. `git diff 53e46b8..HEAD` over `gradle/`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `build.gradle.kts`, `settings.gradle.kts` is empty; all three SUMMARYs list `tech-stack.added: []` | closed |
| T-17-04 | Tampering | Production SQL; server repo | high | mitigate | `P/17-CHECKS.md:19-51`: every recorded statement is a SELECT over counts or `information_schema`; no migration, `.sql` or supabase file in the range. Server clone `C:/Users/Ethan/Documents/github/StiOrmocLibrary`: clean worktree, reflog has no entry after 2026-12-07 (before this phase), `origin/main` = `34dac1a` as recorded, so it was only fetched and read. Deviation: the plan said one statement per call; `17-CHECKS.md:19` says the orchestrator combined them into two SELECT calls and the combined text is not kept. Evidence for the production side is the run record, which is the only artifact a process control leaves | closed |
| T-17-05 | Info disclosure | 17-CHECKS.md and the John note | medium | mitigate | Grep for `://`, `supabase.co`, `storage/v1`, `vercel.app`, UUIDs, emails, image file names, `password`, `token`, `school_id` over `P/17-CHECKS.md` and `P/FOR-JOHN-floor-plan-coordinates.md`: no match. Results are counts, yes/no, one date and schema names only (no paths, file names, uploader ids or labels) | closed |
| T-17-06 | Repudiation / EoP | FOR-JOHN note | medium | mitigate | `git ls-files` for the note is empty, `git log --all` for it is empty, nothing is staged; `git status` shows it as `??`. Server repo PR list (newest 2026-11-29) and issue list (newest 2026-11-10) show nothing opened in this phase. The note has no URL, host, data id or personal name: only route paths, table and column names, the public server commit `34dac1a`, a server source path and the addressee line the plan requires | closed |
| T-17-07 | Info disclosure / Spoofing | Credentials and signed-in screens | high | mitigate | Prod screenshots (`UI/prod-*.png`) and dumps exist only under `UI/`; `/build` is ignored at HEAD (`.gitignore:11`); no `.png` or uishots file is tracked or in the range; no phase-17 image outside `build/`; none referenced in the vault. `UI/signin.xml` password field has empty text (masked). `P/17-CHECKS.md` (c) is pass/fail only and writes `Shelf: <label>`; the "Circulation · Shelf A-3" in `P/17-03-SUMMARY.md:54` is preview sample data (`A/ui/preview/ScreenPreviews.kt:667`). Credential entry by Ethan is attested in `P/17-03-SUMMARY.md:56,82` (process control) | closed |
| T-17-08 | Tampering | Production data during the smoke test | high | mitigate | `P/17-CHECKS.md:68` "navigation and reads only, no write action ran"; `P/17-03-SUMMARY.md:90` only non-GET call was sign-out. Corroborated: none of the 28 UI dumps in `UI/` (20 from the production run: `signin`, `p0`-`p9`, `c1`-`c3`, `r0`-`r2`, `l0`-`l2`) contains add-to-cart, submitted, success, request-sent, reserved or cancelled confirmation text; screenshot names cover drawer, floor plan, zoom, pan, dark, view-location and reservations (read) only | closed |
| T-17-09 | DoS | Orphaned server session and emulator state | low | mitigate | `UI/l0.xml`-`l1.xml` show the logout control and `UI/l2.xml` ends on the sign-in screen; drawer logout goes through `A/data/AuthSessionRepository.kt:450-464`, which revokes the server session. `adb devices` now lists no device, so the emulators are stopped. font_scale 1.0, uimode night auto and `pm clear` Success are attested in `P/17-CHECKS.md:78` (cannot be re-read with the emulators off) | closed |

*Status: open · closed · open — below high threshold (non-blocking)*
*Severity: critical > high > medium > low — only open threats at or above workflow.security_block_on count toward threats_open*
*Disposition: mitigate (implementation required) · accept (documented risk) · transfer (third-party)*

---

## Accepted Risks Log

| Risk ID | Threat Ref | Rationale | Accepted By | Date |
|---------|------------|-----------|-------------|------|
| AR-17-01 | T-17-03 | The image URL comes from the bearer-authenticated API over HTTPS; cleartext is blocked app-wide; the phase changes no network code. A compromised server could point the URL elsewhere, but the decode is bounded (T-17-01) and no token goes with the image fetch | Plan 17-01 threat model | 2026-12-10 |
| AR-17-02 | T-17-SC | No package or dependency added in plans 01, 02 or 03 | Plans 17-01/02/03 threat models | 2026-12-10 |

---

## Unregistered Flags

None. All three SUMMARY `## Threat Flags` sections say None.

Auditor notes (informational, not threats):
- `UI/` keeps production screenshots and UI dumps of a signed-in test-account session on local disk. Git-ignored, so not published; delete them once sign-off is final if they are not needed.
- `P/17-UI-REVIEW.md` (new, untracked) points only to preview screenshots by path; no production image or URL.
- 17-03 open item (MAP-01): a current image row whose file fails to download shows an empty frame. A UX gap, not a security one.

---

## Security Audit 2026-12-10

| Metric | Count |
|--------|-------|
| Threats found | 10 |
| Closed | 10 |
| Open | 0 |

Auditor: gsd-security-auditor (independent agent), ASVS L1, block_on high. Register built from the threat models of plans 17-01, 17-02 and 17-03 (T-17-01..T-17-09 plus T-17-SC, which all three plans declare). Verdict: SECURED.
