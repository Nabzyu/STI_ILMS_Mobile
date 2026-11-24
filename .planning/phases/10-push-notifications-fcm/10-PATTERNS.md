# Phase 10: Push Notifications (FCM) - Pattern Map

**Mapped:** 2026-11-24
**Files analyzed:** 27 (13 app new, 8 app modified, 6 server new/modified)
**Analogs found:** 24 / 27

All app paths are relative to `app/src/main/java/` unless marked `test:` (= `app/src/test/java/com/example/stismartlib/`). Paths marked **[SERVER]** are relative to the StiOrmocLibrary repo root and were read with `git show origin/main:<path>`. Every app analog below is git-tracked source (none under a gitignored mirror).

Rules for the planner: per D-28, `dashboard/DashboardScreen.kt` and `dashboard/overview/DashboardOverviewScreen.kt` get one call-site line each, nothing else. All new UI is in new files.

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match |
|---|---|---|---|---|
| `network/LibraryApi.kt` (+3 methods) | api interface | request-response | same file, `deviceLogout` (L99-104) and notifications block (L209-222) | exact |
| `network/dto/PushPhoneDtos.kt` (new) | model | request-response | `network/dto/AuthDtos.kt` (nullable-default DTOs) | role |
| `data/PushRepository.kt` (new) | service | request-response + event | `data/ProfileRepository.kt` + `data/AuthSessionRepository.kt` `tracked` | role |
| `data/AuthSessionRepository.kt` `logout()` (modify) | service | request-response (best effort) | itself, L447-470 | exact |
| `data/LibraryRepository.kt` (facade line) | facade | n/a | L37-41 sub-repository wiring | exact |
| `push/PushMessage.kt` (new) | utility (pure) | transform | `data/LoginFlow.kt`, `auth/LoginRules.kt` (pure top-level fns) | role |
| `push/PushPolicy.kt` (new) | utility (pure) | transform | `data/ClearanceSchedule.kt` / `auth/LoginRules.kt` | role |
| `push/PushPreferences.kt` (new) | store | CRUD (local prefs) | `dashboard/components/CatalogViewPrefs.kt` | exact |
| `push/PlayServices.kt` (new) | utility | request-response | none in app (interface + fake pattern from `SessionStorage`) | partial |
| `push/PushNotifier.kt` (new) | service | event-driven | none (use RESEARCH Pattern 7) | none |
| `push/LibraryMessagingService.kt` (new) | service | event-driven | none (use RESEARCH Pattern 6/9) | none |
| `push/PushNavigation.kt` (new) | state holder | event-driven | none (small object, not on repository) | none |
| `components/PushOptInCard.kt` (new) | component | request-response | `components/PortalUi.kt` `ElmsSectionCard` + `PortalButton` | role |
| `dashboard/account/ProfileScreen.kt` (switch row) | component | CRUD | itself; prefer a new `PhoneNotificationsRow` composable in a new file | role |
| `STIOrmocLibraryApp.kt` (modify) | config | event-driven | itself (27 lines) | exact |
| `MainActivity.kt` (modify) | controller | event-driven | itself (`onCreate` L40-69) | exact |
| `AndroidManifest.xml` (modify) | config | n/a | itself | exact |
| `gradle/libs.versions.toml`, root + `app/build.gradle.kts` | config | n/a | existing catalog entries | exact |
| `res/drawable/ic_stat_library.xml` (new) | resource | n/a | none | none |
| `ui/preview/ScreenPreviews.kt` (modify) | preview | n/a | itself | exact |
| tests: `Push*Test.kt` (new) | test | n/a | `test: SignOutRevokeTest.kt`, `LogoutClearsStateTest.kt`, `LateReplyAccountGuardTest.kt` | exact |
| [SERVER] `database/supabase/087_phone_push.sql` | migration | CRUD | `database/supabase/058_push_and_document_retention.sql` | exact |
| [SERVER] `apps/api/src/modules/notifications/phone-push.ts` | service | CRUD + batch | `web-push.ts` `createWebPush` | exact |
| [SERVER] `.../phone-push.rules.ts` | utility | transform | none (pure fns, e.g. `validPushEndpoint` in web-push.ts L7) | partial |
| [SERVER] `.../fcm-sender.ts` | service | request-response | `web-push.ts` `vapidHeaders` + `sendPush` (L13-25) | exact |
| [SERVER] `.../notifications.routes.ts` (+3 routes) | route | request-response | same file L7-10 | exact |
| [SERVER] `.../job-runner.jobs.ts` (+`phone-push`) | job | batch | `announcement-push` L40, L79 | exact |

## Pattern Assignments

### `network/LibraryApi.kt` (api interface, request-response)

**Analog:** same file. Add the three calls next to the notifications block (L209-222). The unregister call must take an explicit bearer because it runs after local clear (copy `deviceLogout`).

**Explicit-bearer, never-unwrapped pattern** (L98-108):
```kotlin
@Headers("x-library-device: 1")
@POST("api/v1/auth/device/logout")
suspend fun deviceLogout(
    @Header("Authorization") bearer: String,
    @Body body: Map<String, String> = emptyMap(),
): Response<Unit>
```
**Normal envelope pattern** (L209-210): `suspend fun notifications(...): Response<ApiEnvelope<NotificationListDto>>`.
Planned shape: `GET/PUT api/v1/notifications/push/phone` as `Response<ApiEnvelope<...>>`, `DELETE` with `@Header("Authorization") bearer: String` returning `Response<Unit>`. Availability mapping: 200 -> available, 404/503/IOException -> hidden, never ends the session (D-25).

---

### `data/PushRepository.kt` (service, request-response)

**Analog:** `data/AuthSessionRepository.kt` (`tracked`, L497) for late-reply safety, `data/DashboardListsRepository.kt` L243 for call style.

**Call style** (`DashboardListsRepository.kt` L243-247):
```kotlin
suspend fun loadNotifications() = withContext(Dispatchers.IO) {
    auth.tracked(
        fetch = { (ApiClient.unwrap(ApiClient.api.notifications()).items ?: emptyList()).map { ... } },
```
Wire into the facade the same way as the other sub-repositories (`LibraryRepository.kt` L37-41):
```kotlin
internal val auth = AuthSessionRepository(sessionStore, clock) { clearFeatureData() }
internal val printing = PrintingRepository(auth)
internal val lists = DashboardListsRepository(auth)
```
Add `internal val push = PushRepository(auth, ...)` plus thin delegating methods on `LibraryRepository` (as `loadNotifications()` at L212 does). Take `PushClient`, `PlayServicesCheck` and `PushPreferences` as constructor interfaces so tests pass fakes. Rethrow `CancellationException`; errors via `userFacingMessage`; no new `!!`.

---

### `data/AuthSessionRepository.kt` `logout()` (modify, D-15)

**Analog:** itself, L447-470. Extend inside the same `synchronized(sessionWriteLock)`: capture `pushRegistered` and the bearer before `endLocalSession()`, then run the push DELETE first inside the same background job, then the existing revoke.
```kotlin
fun logout(): Job? = synchronized(sessionWriteLock) {
    val token = sessionStore.getToken()?.takeIf { it.isNotBlank() }
    val refresh = sessionStore.refreshToken()?.takeIf { it.isNotBlank() }
    endLocalSession()
    sessionEndReason = null
    when {
        refresh != null -> revokeServerSession { it.revokeRefresh(RefreshRequest(refresh)) }
        token != null -> revokeServerSession { it.deviceLogout("Bearer $token") }
        else -> null
    }
}
private fun revokeServerSession(call: suspend (LibraryApi) -> Unit): Job {
    val api = ApiClient.api
    return backgroundScope.launch {
        try { call(api) } catch (_: IOException) { /* offline: local state already cleared */ }
    }
}
```
Keep the best-effort `catch IOException` and the "reply never unwrapped" rule so a failed push DELETE cannot trigger `onSessionEnded`. Do not touch `onServerSessionEnded` (L265); the server already considers that session dead.

---

### `push/PushPreferences.kt` (store, local CRUD)

**Analog:** `dashboard/components/CatalogViewPrefs.kt` (whole file, 23 lines). Plain prefs, `Context.MODE_PRIVATE`, `.apply()`, companion `PREFS_NAME`.
```kotlin
class CatalogViewPrefs(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    fun set(catalogKey: String, mode: CatalogViewMode) {
        prefs.edit().putString(storageKey(catalogKey), mode.toStorage()).apply()
    }
    companion object { const val PREFS_NAME = "smartlib_catalog_view"; private fun storageKey(k: String) = "catalog_view_$k" }
}
```
Use `PREFS_NAME = "smartlib_push"`, key `choice_<accountId>` = `yes|no`, absent = Unset. Hide behind an interface (`PushChoiceStore`) so JVM tests use a map-backed fake, as `SessionStorage` has `FakeSessionStore`/`InMemorySessionStorage`. Must NOT live in `SessionStore` or in a Compose `mutableStateOf` (D-14, `LogoutClearsStateTest` reflection scan).

---

### `push/PushMessage.kt`, `push/PushPolicy.kt` (pure utilities, transform)

**Analog:** pure top-level functions in domain-named files (`data/ClearanceSchedule.kt`, `auth/LoginRules.kt`: validation returns `String?`/nullable, no Android types). Use RESEARCH "Code Examples" (`parsePush`, `PushMessage.title()`, `PushMessage.channel()`, `showOptInCard`, `showSwitch`) verbatim as the starting point. No Android imports so tests run on the JVM (no Robolectric in this project).

---

### `components/PushOptInCard.kt` (component)

**Analog:** `components/PortalUi.kt`.
```kotlin
fun ElmsSectionCard(modifier: Modifier = Modifier, contentPadding: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit)   // L171
fun PortalButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    variant: PortalButtonVariant = PortalButtonVariant.Primary, enabled: Boolean = true, loading: Boolean = false, leadingIcon: ImageVector? = null)  // L472; variants Primary/Secondary/Ghost/Yellow
```
Card: `ElmsSectionCard` with copy "Get alerts for due dates and reservations", `PortalButton("Turn on")` (Primary) and `PortalButton("Not now", variant = Ghost)`. Use `ElmsBanner` (L385) for an error. `modifier` first optional parameter; colours from `MaterialTheme.colorScheme`; Lucide icons; permission via `rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission())` (RESEARCH Pattern 7). Add a preview to `ui/preview/ScreenPreviews.kt`. Entry-point composable reads state from `rememberLibraryRepository()`. Call site in `DashboardOverviewScreen.kt` is one line (D-28), staged by hunk.

---

### `push/LibraryMessagingService.kt`, `PushNotifier.kt`, `PushNavigation.kt` (event-driven)

**No analog** in the app (no existing service, notification or channel code). Use RESEARCH Patterns 6, 7 and 9. Wiring points that do exist:
- `STIOrmocLibraryApp.onCreate()` (L14-21) for channel creation and `registerActivityLifecycleCallbacks` counter; the repository is reached as `STIOrmocLibraryApp.instance.libraryRepository` (companion `instance`, L23-26).
- In-place refresh (D-22): `libraryRepository.loadNotifications()` (`LibraryRepository.kt` L212) launched off the callback thread, never awaited inside `onMessageReceived`.
- Tap: `MainActivity` sets the flag in `onCreate` (L40) and a new `onNewIntent`; `launchMode="singleTop"` on the `<activity>` at `AndroidManifest.xml` L19. `DashboardScreen` consumes it and calls the existing `openStackedRoute(DashboardRoute.Notifications.route)` (`dashboard/DashboardRoute.kt` L17 `Notifications`), one line only (D-28).

---

### `MainActivity.kt` / `STIOrmocLibraryApp.kt` (modify)

Minimal additions. `MainActivity` current shape (L40-53) restores the session in `lifecycleScope.launch` and picks `startDestination`; read the push intent extra before that and write `PushNavigation.pendingOpen`. Signed-out taps keep the flag until the next dashboard composition (D-20).

---

### Tests (app)

**Analogs:** `test: SignOutRevokeTest.kt` (PSH-08), `test: LogoutClearsStateTest.kt` (PSH-07), `test: LateReplyAccountGuardTest.kt` (PSH-09), `test: support/` doubles.

**Recording stub server pattern** (`SignOutRevokeTest.kt` L37-64):
```kotlin
store = FakeSessionStore(signedInSession())
ApiClient.initialize(store)
repository = LibraryRepository(store, clock = { 0L })
repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
ApiClient.apiOverride = routedLibraryApi(onRequest = { requests.add(it) }, reply = reply)
// tearDown: ApiClient.apiOverride = null; ApiClient.onSessionEnded = null
private fun join(job: Job?) { assertNotNull(job); runBlocking { withTimeout(5000) { job!!.join() } } }
```
`replyWith` must be called before `logout()` because it captures the API in force at that moment. Pure-logic tests (`PushMessageTest`, `PushPolicyTest`) follow `LoginRulesTest`. `PushChoiceSurvivesLogoutTest` asserts: all Compose state cleared, `choice_<id>` still `yes`, other account reads Unset. Baseline is 264 tests, run `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain`.

---

### Gradle / manifest

**Analog:** existing `gradle/libs.versions.toml` (all versions via `libs.*`, no hard-coded versions). Add the entries from RESEARCH "Standard Stack" (`firebase-bom`, `firebase-messaging`, `play-services-base`, `google-services` plugin). Conditional plugin apply when `app/google-services.json` exists; keep that file untracked via `app/.gitignore` (do not stage the root `.gitignore`, which is Ethan's dirty file). Manifest: `allowBackup="false"` already set (L9); add `POST_NOTIFICATIONS`, the two `firebase_messaging_*` meta-data flags, the service, and `singleTop`.

---

### [SERVER] `database/supabase/087_phone_push.sql` (migration)

**Analog:** `database/supabase/058_push_and_document_retention.sql` (`web_push_devices` / `web_push_deliveries`, RLS on, `REVOKE ALL ... FROM PUBLIC, anon, authenticated`). Mirror it for `phone_push_devices` (partial unique index `ON (account_id) WHERE active`, unique id column, `session_id`, `auth_version`, `created_at`) and `phone_push_deliveries` (`UNIQUE(device_id, notification_id)`, `state`, `attempts`, `next_attempt_at`). Idempotent. Add a Change log row reserving 087 in `database/supabase/README.md`. Read 058 before writing; I did not extract its full text.

---

### [SERVER] `apps/api/src/modules/notifications/phone-push.ts` (service, CRUD + batch)

**Analog:** `apps/api/src/modules/notifications/web-push.ts` `createWebPush` (L26 onward).

**Factory with injectable db and sender, owner check, 503 when unconfigured, upsert that rebinds on account change** (L26-40):
```ts
export function createWebPush(database:Pool=db,send=sendPush){
 const owner=async(accountId:number)=>{const [rows]=await database.execute<RowDataPacket[]>('SELECT user_id FROM accounts WHERE account_id=? AND account_status=\'Active\' AND user_id IS NOT NULL',[accountId]);if(!rows[0])throw new HttpError(403,'PUSH_ACCOUNT_UNAVAILABLE','Sign in with an active library account.');return rows[0]}
 ...
   if(!pushConfiguration().publicKey||!pushConfiguration().privateKey)throw new HttpError(503,'PUSH_UNAVAILABLE','Device notifications are not configured yet.')
   await database.execute(`INSERT INTO web_push_devices(account_id,endpoint) VALUES (?,?) ON CONFLICT(endpoint) DO UPDATE SET account_id=EXCLUDED.account_id,active=TRUE,created_at=CASE WHEN web_push_devices.account_id<>EXCLUDED.account_id OR NOT web_push_devices.active THEN NOW() ELSE web_push_devices.created_at END,updated_at=NOW()`,[accountId,input.endpoint])
```
**Claim, backoff, retire** (L55-65): `ORDER BY d.next_attempt_at,d.delivery_id LIMIT 5 FOR UPDATE OF d,s SKIP LOCKED`, then inside the claim `UPDATE ... SET next_attempt_at=?::timestamptz+INTERVAL '2 minutes'`; after send:
```ts
const state=code>=200&&code<300?'Accepted':[404,410].includes(code)?'Retired':'Pending'
... state=CASE WHEN ?='Pending' AND attempts>=4 THEN 'Failed' ELSE ? END, ... next_attempt_at=?::timestamptz+INTERVAL '5 minutes'*power(2,LEAST(attempts,5))
```
Differences to apply (from RESEARCH): liveness join on `library_login_sessions.revoked_at IS NULL` + `accounts.auth_version` and no 10-minute idle clause; `notification_timestamp >= registered_at` (D-06; creation time, since `delivered_at` is the release time); quiet-hours return before claim; group per device into one `{type,count}` send; cap 60 devices per run, ~35 s budget; ownership join `n.user_id`; return counts only. Register must read `response.locals.authenticatedUser.sessionId` (409 when absent). Use the category table in RESEARCH Pattern 2 with D-27 tightening for `fine` (violation with a fine only).

---

### [SERVER] `fcm-sender.ts` (service, request-response)

**Analog:** `web-push.ts` L13-25 (`vapidHeaders` signs with `node:crypto`; `sendPush` uses `node:https`).
```ts
export async function sendPush(endpoint:string):Promise<number>{
 ...
 return new Promise((resolve,reject)=>{const req=request(endpoint,{method:'POST',headers:...},res=>{res.resume();resolve(res.statusCode??503)});req.setTimeout(4000,()=>req.destroy(new Error('Push service timed out')));req.on('error',()=>reject(new Error('Push service unavailable')));req.end()})
}
```
Same shape: fixed hostnames, 4 s timeout, resolve a status code only, generic error text with no id, token or provider body. Config reader modeled on `pushConfiguration()` (L19, env vars). Use RESEARCH Pattern 3 for the JWT/OAuth and message body. Keep the sender injectable like `createWebPush(database, send)` so tests pass a fake.

---

### [SERVER] `notifications.routes.ts` (route)

**Analog:** same file L7-10 (copy the handler shape; register before `GET /` and `/:id`):
```ts
userNotificationsV1Router.post('/push/status', (request,response,next)=>{void createWebPush().status(Number(response.locals.authenticatedUser.accountId),request.body??{}).then(data=>response.json({success:true,data})).catch(next)})
```
Add `GET|PUT|DELETE /push/phone`. When `MOBILE_PUSH_ENABLED !== 'true'` answer 404 `PHONE_PUSH_DISABLED`.

### [SERVER] `job-runner.jobs.ts`

**Analog:** `announcement-push` at L40 (`JOB_NAMES`) and L79:
```ts
'announcement-push':async()=>({result:counts(await createWebPush(database).deliver(clock()))}),
```
Add `'phone-push'` after it, with `createPhonePush(database).deliver(clock())`. `counts()` (L51) keeps only numbers/booleans; keep the result free of ids. PR #39 also edits this file: append lines only.

**Feature flag analog:** `apps/api/src/modules/auth/login-device-policy.ts` L7: `export const loginDevicesEnabled = () => process.env.LOGIN_DEVICES_ENABLED === 'true'`. Mirror as `mobilePushEnabled`.

**Server test analog:** `apps/api/src/modules/job-runner/pglite-pool.test.helper.ts` (PGlite pool; imports `PGlite`, `Pool` type).

## Shared Patterns

### Cross-account safety (Core Value)
**Source:** `data/AuthSessionRepository.kt` `tracked` (L497) and `logout()` (L447). **Apply to:** `PushRepository`, the `onRegistered` re-register path. Re-check the signed-in account against the stored choice before any `PUT`; a late reply writes nothing for another account.

### Best-effort background call that never blocks sign-out
**Source:** `AuthSessionRepository.revokeServerSession` (L459-470). **Apply to:** push DELETE on sign-out; `IOException` swallowed, reply never unwrapped.

### Error handling in the app
`ApiClient.unwrap` for envelope calls, `userFacingMessage(error, fallback)` for UI text, rethrow `CancellationException` (enforced by `test: ReviewFixesTest.kt`), no new `!!`.

### Server no-personal-data rule
**Source:** `job-runner.jobs.ts` `counts()` (L51), `web-push.ts` `sendPush` generic errors. **Apply to:** `phone-push.ts`, `fcm-sender.ts`: no FID, token, key or message text in logs, errors or job results.

### Pure logic in separate files with JVM tests
**Source:** `data/Paging.kt`, `auth/LoginRules.kt`. **Apply to:** `push/PushMessage.kt`, `push/PushPolicy.kt`, `phone-push.rules.ts`.

## No Analog Found

| File | Role | Data Flow | Reason |
|---|---|---|---|
| `push/LibraryMessagingService.kt` | service | event-driven | No Android Service, receiver or FCM code exists; use RESEARCH Patterns 6 and 9 |
| `push/PushNotifier.kt` | service | event-driven | No channel or `NotificationCompat` code exists; use RESEARCH Pattern 7 |
| `push/PushNavigation.kt` | state holder | event-driven | No intent-driven navigation exists; plain object holding a Compose state flag |
| `push/PlayServices.kt` | utility | request-response | No Play services use; define a `fun interface` with a fake for tests |
| `res/drawable/ic_stat_library.xml` | resource | n/a | No monochrome icon exists; add a bell vector |
| [SERVER] `phone-push.rules.ts` | utility | transform | Only loose precedent (`validPushEndpoint`); use RESEARCH quiet-hours code |

## Metadata

**Analog search scope:** `app/src/main/java/{data,network,components,dashboard,session,com/example/stismartlib}`, `app/src/test`, server `apps/api/src/modules/{notifications,job-runner,auth}` at `origin/main`.
**Files read:** about 14, plus graph hints. `058_push_and_document_retention.sql` and `ProfileScreen.kt` switch placement were not read; the planner should read them before editing.
**Pattern extraction date:** 2026-11-24
