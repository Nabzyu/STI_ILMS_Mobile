---
phase: 10-push-notifications-fcm
reviewed: 2026-11-29T00:00:00Z
depth: standard
files_reviewed: 38
files_reviewed_list:
  - app/.gitignore
  - app/build.gradle.kts
  - app/src/main/AndroidManifest.xml
  - app/src/main/java/com/example/stismartlib/MainActivity.kt
  - app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt
  - app/src/main/java/dashboard/DashboardScreen.kt
  - app/src/main/java/dashboard/PushOpenEffect.kt
  - app/src/main/java/dashboard/account/PhoneNotificationsRow.kt
  - app/src/main/java/dashboard/account/ProfileScreen.kt
  - app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt
  - app/src/main/java/dashboard/overview/PushOptInCard.kt
  - app/src/main/java/data/AuthSessionRepository.kt
  - app/src/main/java/data/LibraryRepository.kt
  - app/src/main/java/data/PushRepository.kt
  - app/src/main/java/network/LibraryApi.kt
  - app/src/main/java/network/dto/PushPhoneDtos.kt
  - app/src/main/java/push/LibraryMessagingService.kt
  - app/src/main/java/push/PushClient.kt
  - app/src/main/java/push/PushMessage.kt
  - app/src/main/java/push/PushNavigation.kt
  - app/src/main/java/push/PushNotifier.kt
  - app/src/main/java/push/PushPolicy.kt
  - app/src/main/java/push/PushPreferences.kt
  - app/src/main/java/ui/preview/ScreenPreviews.kt
  - app/src/main/res/drawable/ic_stat_library.xml
  - app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt
  - app/src/test/java/com/example/stismartlib/PushAvailabilityTest.kt
  - app/src/test/java/com/example/stismartlib/PushBackgroundRefreshTest.kt
  - app/src/test/java/com/example/stismartlib/PushChoiceSurvivesLogoutTest.kt
  - app/src/test/java/com/example/stismartlib/PushMessageTest.kt
  - app/src/test/java/com/example/stismartlib/PushNavigationTest.kt
  - app/src/test/java/com/example/stismartlib/PushPolicyTest.kt
  - app/src/test/java/com/example/stismartlib/PushRegistrationGuardTest.kt
  - app/src/test/java/com/example/stismartlib/PushRepositoryTest.kt
  - app/src/test/java/com/example/stismartlib/PushSignOutTest.kt
  - app/src/test/java/com/example/stismartlib/support/PushDoubles.kt
  - build.gradle.kts
  - gradle/libs.versions.toml
findings:
  critical: 0
  warning: 7
  info: 4
  total: 11
  necessity: 1
status: issues_found
---

# Phase 10: Code Review Report

**Reviewed:** 2026-11-29
**Depth:** standard
**Files Reviewed:** 38
**Status:** issues_found

## Summary

I reviewed the Phase 10 diff (`6d4f355..HEAD`) for the phone push client: Firebase wiring, the per-account choice, the opt-in card and Profile switch, the sign-out hook, the data-only message handling, the tap routing and the tests. For `DashboardScreen.kt` and `DashboardOverviewScreen.kt` I reviewed only the committed call-site hunks (`PushOpenEffect`, `PushOptInCard`) and ignored Ethan's uncommitted edits.

What holds up:
- **Notification privacy.** Titles are fixed local strings. The channel and the notification are both `VISIBILITY_PRIVATE`, with the public version "STI Library: new update" (D-18, D-19, D-31).
- **Signed-out and cross-account pushes.** A push is dropped when no session is stored or when the stored account did not choose Yes, and that check runs before the foreground check (D-17, D-30).
- **Tap routing.** The `PendingIntent` is explicit and `FLAG_IMMUTABLE`.
- **Debug flag.** `PUSH_DEBUG_AVAILABLE` can only be true in a debug variant built with `-Ppush.debugAvailable=true`.
- **Firebase plugin.** The google-services plugin is applied only when `app/google-services.json` exists.
- **Code hygiene.** No push file logs a phone ID, token or personal data. No `!!` was added to main code.

No blockers. The real defects are in sign-out ordering and cancellation, concurrency between one account's sign-out and the next account's sign-in, load-spinner coupling, stale error state, intent replay, and tests that cannot fail.

Not fully read: `PushMessageTest`, `PushNavigationTest`, `PushPolicyTest`, `PushChoiceSurvivesLogoutTest`, most of `PushRepositoryTest` and `PushAvailabilityTest` (test names only), and `ic_stat_library.xml`. The test suite was not run.

## Narrative Findings (AI reviewer)

## Warnings

### WR-01: The sign-out revoke waits on the FCM unregister and is skipped if the Firebase task is cancelled

**File:** `app/src/main/java/data/AuthSessionRepository.kt:460-473`, `app/src/main/java/data/PushRepository.kt:121-124`, `app/src/main/java/push/PushClient.kt:55-63`, `app/src/test/java/com/example/stismartlib/PushSignOutTest.kt:147-163`

**Issue:** Inside the background revoke job, `removePhone(it)` runs before `revokeRefresh` / `deviceLogout`, and `removePhone` includes `client.unregister()`. That call is `Tasks.await(..., 20 s)`, which by the code's own comment cannot be cancelled. So the session revoke, the part that stops an orphaned server session from blocking website sign-in (the WR-03 decision), now waits up to 20 s on Firebase. If the app is killed in that window, the revoke never lands and the refresh token stays live for 30 days.

Separately, `Tasks.await` throws `java.util.concurrent.CancellationException` when the Firebase task is cancelled, and that is the same type as `kotlinx.coroutines.CancellationException`. `blocking()` rethrows it, `failureOf` rethrows it, and `removePhone` rethrows it. The background job then ends as "cancelled" and the revoke is never sent, even though nothing cancelled the coroutine. `aCancelledPushStepPropagatesInsteadOfBeingSwallowed` pins this behaviour (`assertEquals(listOf("DELETE $PHONE_PATH"), sent())`, so no revoke). The same false cancellation in `enable()` makes the card's coroutine end silently, with no error shown.

**Fix:** Send the push DELETE, then the revoke, then the FCM unregister. Also only treat a cancellation as real when the coroutine itself is cancelled:
```kotlin
// AuthSessionRepository.logout
refresh != null -> revokeServerSession { removePhone(it); it.revokeRefresh(RefreshRequest(refresh)); pushStep?.let { _ -> unregisterLocally() } }
// or: split signOutStep into (api DELETE) and (client.unregister) and run the latter after the revoke.

// PushClient.blocking
} catch (cancelled: CancellationException) {
    currentCoroutineContext().ensureActive() // real cancellation rethrows here
    throw ApiException("Phone notifications could not be set up. ...", PUSH_UNAVAILABLE)
}
```
Change the test so it asserts that the revoke is still sent when `unregister()` throws a non-coroutine cancellation.

### WR-02: Account A's background FCM unregister can land after account B's register on a shared phone

**File:** `app/src/main/java/data/PushRepository.kt:118-124` (vs `105-111`)

**Issue:** A's sign-out step runs `client.unregister()` in the background after the DELETE, and the DELETE can take as long as OkHttp's timeouts. If B signs in and the dashboard refresh (or Turn on) calls `client.register()` first, A's late `FirebaseMessaging.unregister()` then turns off FCM delivery for the phone. B's choice is Yes and the server holds B's row, but B receives nothing. Once FCM reports the FID as unregistered, the server may drop B's row. This only heals on B's next `refreshStudentData`. This is the shared-phone case D-14 and D-17 are meant to cover.

**Fix:** The simplest fix is to remove `client.unregister()` from the sign-out step. The server DELETE plus the session revoke (D-16) stop delivery, and D-30 drops anything that still arrives while signed out. If the local unregister must stay, guard it with a sign-in generation counter that `registerAndSend` bumps, and skip the unregister when the generation has changed.

### WR-03: `refreshStudentData` (and the loading spinner) now waits for push registration

**File:** `app/src/main/java/data/LibraryRepository.kt:392-399`, `app/src/main/java/data/PushRepository.kt:76-78`

**Issue:** `launch { push.refresh() }` is a child of the `coroutineScope { }`, and the scope does not return until every child finishes. `push.refresh()` makes a status GET. For an account that chose Yes, it then calls `registerAndSend`: FCM `register()` plus the FID fetch (each up to 20 s, not cancellable) and the PUT. Only after all of that does `finally { auth.endLoad(epoch) }` clear `isLoading`. On slow or flaky Play services, the dashboard and pull-to-refresh spinner hang for up to 40 s or more after every list has loaded. The full register runs on every refresh. The comment ("it never fails") covers failure counting, not waiting.

**Fix:** Run it outside the awaited scope, for example on the existing `PushRepository.callbackScope`:
```kotlin
// PushRepository
fun refreshInBackground(): Job = callbackScope.launch { refresh() }
// LibraryRepository.refreshStudentData
push.refreshInBackground()
val failures = coroutineScope { loads.map { load -> async { auth.failureOf(load) } }.awaitAll() }.filterNotNull()
```

### WR-04: A failed "Turn on" leaves an error that a later successful registration never clears

**File:** `app/src/main/java/data/PushRepository.kt:76-78`, `150-156`

**Issue:** `enable()` stores Yes before the server call. On failure it sets `pushError` ("could not be turned on") and keeps Yes. The next `refresh()` registers successfully through `auth.tracked(fetch = { registerAndSend(accountId) }, apply = {})`, but with the default `setError = {}`, so `pushError` is never cleared. Profile then shows the switch ON next to an error banner saying push could not be turned on, until sign-out. That contradicts the actual state.

**Fix:** Pass `setError = { pushError = it }` (and the same fallback) to the `tracked` call in `refresh()`. `tracked` already clears the error at the start and on success for the same account.

### WR-05: Reopening the app from Recents replays the tap and opens the Notifications list again

**File:** `app/src/main/java/com/example/stismartlib/MainActivity.kt:49`, `82-84`

**Issue:** A tap from a killed state starts a new task, and the push intent becomes the task's base intent. If the user later leaves with Back (the activity finishes) and reopens from Recents, Android relaunches with that same intent and its `open_notifications` extra, and `savedInstanceState == null`. `requestOpenIfTapped` then sets `pendingOpen` again, and the dashboard jumps to Notifications with no push. The E5 rotation check does not cover this path.

**Fix:**
```kotlin
private fun requestOpenIfTapped(intent: Intent?) {
    if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
    PushNavigation.onLaunch(intent.getBooleanExtra(PushNavigation.EXTRA_OPEN_NOTIFICATIONS, false))
    intent.removeExtra(PushNavigation.EXTRA_OPEN_NOTIFICATIONS)
}
```

### WR-06: Some "throws nothing" and late-reply tests cannot fail

**File:** `app/src/test/java/com/example/stismartlib/PushBackgroundRefreshTest.kt:57-73`, `app/src/test/java/com/example/stismartlib/PushRegistrationGuardTest.kt:114-135`

**Issue:**
- **Background refresh tests.** `Job.join()` returns normally even when the job failed. `pushRefreshScope` has no exception handler, so an escaping exception goes to the thread's default handler, which does not fail JUnit. `aServerErrorThrowsNothingAndEndsNoSession` and `aNetworkFailureThrowsNothingAndEndsNoSession` would still pass if the `try/catch` in `refreshNotificationsInBackground` were deleted.
- **Late-reply test.** In `aReplyThatLandsAfterAnAccountSwitchWritesNothingForTheNewAccount`, `assertNull(repository.phonePushError)` and `assertFalse(isPhonePushSaving)` are vacuous. `onRegistered` passes no `setError` and never touches `isSaving`, so both hold with or without the account guard.

**Fix:** After `join`, assert `assertFalse(job.isCancelled)`; a failed job reports `isCancelled == true`. For the late-reply test, assert something the guard actually controls. For example, gate the PUT and switch accounts before it is sent, then assert that no PUT went out for account 2 (`puts().isEmpty()`), or that a second PUT never carried account 2's bearer.

### WR-07: Already defended elsewhere: `loadPhonePushChoice()` effect in the Profile row

**File:** `app/src/main/java/dashboard/account/PhoneNotificationsRow.kt:47`

**Category:** necessity

**Issue:** The row only composes when `showPhoneSwitch` is true, which requires `availability == Available` (`LibraryRepository.showPhoneSwitch`). The only write of `availability` is `PushRepository.kt:73`, inside `refresh()`, which calls `loadChoice()` for the same account at line 66 first. `clear()` resets both on session end, and `decline`, `enable` and `disable` keep `currentChoice` up to date directly. So by the time the row is visible, the choice is already loaded for the signed-in account. The `LaunchedEffect(repository.session.accountId) { repository.loadPhonePushChoice() }` re-does that work, and so do the public `loadPhonePushChoice()` and `PushRepository.loadChoice()` entry points used only from here.

**Fix:** Drop the `LaunchedEffect`. Then fold `loadChoice()` into `refresh()` and remove `LibraryRepository.loadPhonePushChoice`. Tests that call `loadPhonePushChoice()` can call `push.refresh()` instead.

## Info

### IN-01: The foreground counter is read off the main thread without `@Volatile`

**File:** `app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt:20-30`

**Issue:** `startedActivities` is written on the main thread and read by `onMessageReceived` on Firebase's worker thread. This is a plain-field data race. The counter also drops to 0 briefly during a rotation (old `onStop` runs before new `onStart`), so a push in that gap posts a banner while the app is open.

**Fix:** Mark it `@Volatile`. The rotation gap is acceptable as is.

### IN-02: `pushRefreshScope` has no `CoroutineExceptionHandler`, unlike the other background scopes

**File:** `app/src/main/java/data/LibraryRepository.kt:266`

**Issue:** `AuthSessionRepository.backgroundScope` and `PushRepository.callbackScope` both install a no-op handler. This scope relies only on `catch (Exception)`, so a non-`Exception` throwable from the FCM-triggered reload crashes the process.

**Fix:** Add `+ CoroutineExceptionHandler { _, _ -> }`, or reuse `push`'s callback scope.

### IN-03: The opt-in card's error toast can be lost

**File:** `app/src/main/java/dashboard/overview/PushOptInCard.kt:51-56`

**Issue:** The card stays only while `isSaving && choice == Yes`. As soon as `endChange` flips `isSaving` to false, the card leaves composition on both success and failure, which cancels its `rememberCoroutineScope`. If that recomposition wins the race with the coroutine resuming on the main thread, `withContext` throws `CancellationException` and the `Toast` line never runs. The only remaining feedback is the Profile banner (see WR-04).

**Fix:** Show the error from a stable parent, for example a `LaunchedEffect(repository.phonePushError)` in the overview, or keep the card visible while `phonePushError != null`.

### IN-04: The Profile switch reflects only the stored choice, not whether Android can post

**File:** `app/src/main/java/dashboard/account/PhoneNotificationsRow.kt:55`

**Issue:** `checked = phonePushChoice == Yes`. If the student later blocks notifications in Android settings, or `smartlib_push` is restored from backup (`allowBackup="true"`) onto an Android 13+ phone where the permission was not restored, the switch shows ON and the phone is registered, but `PushNotifier.canPost` drops every push silently.

**Fix:** Show the switch as ON only when `NotificationManagerCompat.areNotificationsEnabled()` is also true, or add a hint such as "Blocked in Android settings" in that case.

---

_Reviewed: 2026-11-29_
_Reviewer: Claude (gsd-code-reviewer)_
_Depth: standard_

---

## Fixes applied

**Fixed:** 2026-11-29 by gsd-code-fixer (scope: all, approved by Ethan 2026-11-29). All 11 findings fixed, none skipped.
**Where verification ran:** the main checkout (`workflow.use_worktrees=false`). `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest` passed with 381 tests per variant (baseline 375; 6 new). The debug suite was rerun 5 times with `--rerun`. `:app:assembleDebug` passed and `graphify update .` ran.

| Finding | Commit(s) | What changed |
|---------|-----------|--------------|
| WR-01 | `6acdb38` | Sign-out order is now: local clear, push DELETE with the old bearer, session revoke, FCM unregister last (`PushSignOutStep.removeFromServer` / `afterRevoke`). In `logout()` each push step is best effort and stops only when the job itself is cancelled (`coroutineContext.ensureActive()`). `FirebasePushClient.blocking` turns a cancelled Firebase task into `PUSH_UNAVAILABLE` unless the caller is really cancelled. The old `aCancelledPushStepPropagatesInsteadOfBeingSwallowed` is replaced by three tests: a cancelled Firebase task still sends the revoke, the slow unregister starts only after the revoke, and a really cancelled job stops before the revoke. |
| WR-02 | `30ac06b` | The client unregister is kept but guarded. FCM `register()` and the sign-out unregister share one `Mutex`, and the unregister is skipped when any session is signed in by the time it runs. Two new tests cover a sign-in before the late unregister (no unregister) and a sign-in during the unregister (the register waits for it). Each test was confirmed by a mutation. Accepted limit: if the next account chose No or Unset, the phone stays FCM-registered but has no server row, so nothing is sent (D-30 also drops a stray push). |
| WR-03 | `edc97ab`, `d7762c9` | `refreshStudentData` starts `push.refreshInBackground()` on the push callback scope instead of awaiting it, so the spinner no longer waits on Firebase. New test, confirmed by a mutation: a gated register no longer holds up the refresh, and the remembered Yes is still registered. Follow-up: an internal `pushCheck` Job handle lets tests join the background check. Without it, `PushChoiceSurvivesLogoutTest` and `PushAvailabilityTest` raced it, and its late requests leaked into `RefreshConcurrencyTest`, which failed intermittently. |
| WR-04 | `465e27c` | The remembered-Yes registration in `refresh()` passes `setError = { pushError = it }` with the Turn on fallback, so a later success clears the old banner. New test, confirmed by a mutation. Side effect: a failed background registration for a remembered Yes now shows that banner in Profile. |
| WR-05 | `4c91aac` | `requestOpenIfTapped` ignores `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY` and removes `open_notifications` once read. Needs a device check (no JVM test is possible). |
| WR-06 | `9cad533` | Background-refresh tests assert `!job.isCancelled`; deleting the try/catch fails 2 tests. The late-reply test now answers with a 401 `JWT_INVALID` for account 1's old bearer and asserts that account 2's session survives and that the single PUT carried `token-a`. Disabling the old-token check in `ApiClient` fails it. |
| WR-07 | `64a10da` | The row's `LaunchedEffect` and `LibraryRepository.loadPhonePushChoice` were removed, and `PushRepository.loadChoice` is now private to `refresh()`. This is safe because the row composes only when availability is `Available`, which `refresh()` sets only after loading the same account's choice, and `clear()` resets both. Tests call `push.refresh()` instead. |
| IN-01 | `a40edf0` | `startedActivities` is `@Volatile`. The gap during rotation is accepted. |
| IN-02 | `79b0b6f` | `pushRefreshScope` has a no-op `CoroutineExceptionHandler`. |
| IN-03 | `38ff5a5` | Turn on runs on the dashboard destination's `LocalLifecycleOwner.current.lifecycleScope` instead of the card's `rememberCoroutineScope`, so the card leaving composition no longer cancels the coroutine before the toast. Uses `androidx.lifecycle.compose` from navigation-compose (no new catalog entry). Only `PushOptInCard.kt` changed (D-28). Needs a device check. |
| IN-04 | `13f1129` | The Profile switch is on only when the choice is Yes and `areNotificationsEnabled()`, re-read on every resume (`LifecycleResumeEffect`). A blocked Yes shows off, and turning it on goes to the existing `OpenSettings` path. Needs a device check. |

`DashboardScreen.kt` and `DashboardOverviewScreen.kt` were not touched (D-28). In `AuthSessionRepository` only `logout()`, `revokeServerSession()` (new defaulted `afterRevoke` parameter), the new `bestEffort()` helper and the hook type changed, which keeps the overlap with PR #39 small.

_Fixer: Claude (gsd-code-fixer), iteration 1_
