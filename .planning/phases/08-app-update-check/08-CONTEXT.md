# Phase 8: App Update Check - Context

**Gathered:** 2026-11-17
**Status:** Ready for planning

<domain>
## Phase Boundary

On cold start the app asks the server for the minimum supported app version. If the installed `versionCode` is lower, the student sees a full-screen "Please update" page instead of an app that fails against a changed API. The APK is sideloaded and never auto-updates, so this must ship before the first breaking API change. Server side: one small public route in StiOrmocLibrary, delivered as a draft PR for John.

Not in this phase: a "new version available" nudge, in-app APK download or install, and server-side rejection of old apps.

</domain>

<decisions>
## Implementation Decisions

Ethan asked for recommendations on all four areas and locked them unchanged on 2026-11-17.

### Where the minimum lives
- **D-01:** A new public, unauthenticated route `GET /api/public/mobile-app` in StiOrmocLibrary, mounted next to `/api/public/catalog` and before the `app.use('/api/v1', authenticateJwt, ...)` line in `apps/api/src/app.js` (line 103 on `origin/main` b0dc644), so a signed-out phone can call it. It returns the standard envelope (`success`, `data`). — **Reversibility:** one-way — once a released APK calls this path and reads these fields, the route and field names must stay; renaming needs a new APK on every phone.
- **D-02:** The values come from Vercel env vars, not the database: `MOBILE_MIN_VERSION_CODE` (integer) and `MOBILE_APK_URL` (https link). No migration and no admin screen. Raising the minimum means changing the env var and redeploying. If `MOBILE_MIN_VERSION_CODE` is unset, the route reports no minimum (every version passes).
- **D-03:** The app compares integers: `BuildConfig.VERSION_CODE` against the server minimum. `versionName` is display only. Each release that needs the block must bump `versionCode` (currently 1 in `app/build.gradle.kts`).

### Block behaviour
- **D-04:** Below the minimum, the app shows a full-screen "Please update" page that cannot be dismissed. Back leaves the app; it does not get past the page. It replaces the start destination for both signed-in and signed-out students.
- **D-05:** The block does not sign the student out or clear the session. After installing the new APK (same signing key, so data survives), they are still signed in.
- **D-06:** No "new version available" nudge in this phase (deferred).

### Getting the APK
- **D-07:** An **Update** button opens `MOBILE_APK_URL` in the browser (`Intent.ACTION_VIEW`). The app accepts only `https://` URLs. Any other value is treated as missing.
- **D-08:** With no valid link, the page shows "Get the new version from the library." with no button. Where the APK is hosted is up to John and the library; the app does not depend on that choice.

### Failure and timing
- **D-09:** Fail open. A missing internet connection, a timeout, a 404 (today's production has no route yet), a server error or a malformed reply all let the student in as if no minimum were set. The app must work against production before John's PR is deployed.
- **D-10:** The check runs once per cold start, alongside `repository.restoreSession()` while the splash is held in `MainActivity.onCreate`, with a short timeout (about 3 s) so launch does not slow down noticeably. No check on resume.
- **D-11:** The server part goes to John as a draft PR (the PROJECT.md 2026-11-16 decision): no merge or deploy before his approval.

### Claude's Discretion
- Exact response field names (for example `min_version_code`, `apk_url`), as long as they follow StiOrmocLibrary JSON conventions and D-01 holds.
- Whether the route also returns caching headers, and its server-side tests.
- Where the app's call lives: a Retrofit method on the existing client or a small separate call. It must not attach the bearer token or trigger session-end handling. The pure compare (`isUpdateRequired(installed, minimum)`) and the https check need unit tests.
- How the update page gets into navigation (a new top-level route in `NavGraph.kt` or a branch in `MainActivity` before `AppNavGraph`), and its look, using `PortalScreen`, `PortalButton` and the theme tokens.
- The exact timeout value.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Scope and prior decisions
- `.planning/ROADMAP.md` §Phase 8 — goal (S5)
- `.planning/PROJECT.md` Key Decisions — S5 "please update" check; draft PR for JohnBazty gate; online-only app
- `.planning/phases/07-mobile-session-refresh-token/07-CONTEXT.md` — same pattern of working against production before the server PR deploys (Claude's Discretion, last bullet)

### Server (read-only, `C:/Users/Ethan/Documents/github/StiOrmocLibrary`, `git show origin/main:<path>`)
- `apps/api/src/app.js` — route mounting order; `/api/health` (line 89) and `/api/public/catalog` (line 102) are the existing public routes; JWT gate at line 103
- `apps/api/src/config/env.js` — where env vars are read and validated

### App
- `app/build.gradle.kts` — `versionCode` / `versionName`, `buildConfig = true`
- `app/src/main/java/com/example/stismartlib/MainActivity.kt` — splash hold and start-destination choice
- `app/src/main/java/navigation/NavGraph.kt`, `app/src/main/java/navigation/Screen.kt` — top-level routes
- `app/src/main/java/network/ApiClient.kt` — Retrofit/OkHttp setup, auth interceptor, `unwrap`
- `docs/wiki/startup-and-navigation.md` — cold start flow (update after the change)

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `PortalScreen`, `PortalButton`, `ElmsBanner` (`app/src/main/java/components/`): build the update page from these.
- `ApiClient` / `ApiEnvelope` / `unwrapOrNull`: the existing envelope parsing; `unwrapOrNull` fits a fail-open optional result.
- `BuildConfig.VERSION_CODE`: already generated because `buildConfig = true`.

### Established Patterns
- Pure logic in top-level functions with JVM unit tests (`data/*.kt`), so the version compare goes there.
- Coroutine code rethrows `CancellationException` (enforced by `ReviewFixesTest`).
- Server session-end codes route through `ApiClient.onSessionEnded`; the update check must not go through that path.

### Integration Points
- `MainActivity.onCreate`: the `lifecycleScope.launch` that awaits `restoreSession()` and sets `startDestination`; the update check runs in parallel there and wins over both start routes.
- StiOrmocLibrary `app.js`: the new public router is mounted before the `/api/v1` JWT gate.

</code_context>

<specifics>
## Specific Ideas

- The page copy says plainly that this version no longer works with the library system and the student needs the new one.
- Today's production has no route, so a 404 must quietly pass (D-09). This doubles as the "old server" case.

</specifics>

<deferred>
## Deferred Ideas

- "New version available" dismissible nudge, using a `MOBILE_LATEST_VERSION_CODE` field — later, if the library wants it.
- Server-side enforcement: the app sends an `X-App-Version` header and the server rejects too-old apps mid-session with a coded error — needs StiOrmocLibrary work on every route.
- Re-checking on resume for phones that keep the app in memory for days.
- A database setting the library can change without a redeploy, instead of env vars.

</deferred>

---

*Phase: 08-app-update-check*
*Context gathered: 2026-11-17*
