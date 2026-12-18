---
phase: 10-push-notifications-fcm
plan: 09
subsystem: android-push
tags: [fcm, push, sign-out, account-switch, shared-phone, e7]

requires:
  - phase: 10-push-notifications-fcm
    provides: 10-05 PushRepository, PushClient, per-account choice store; 10-07 server availability and switch
provides:
  - Sign-out removes the phone's push registration (DELETE with the old bearer, then revoke, then FCM unregister) and empties the notification tray
  - Remembered Yes re-registers on the next refresh; onRegistered is guarded by account, stored Yes and availability
  - pushDisplayFor drops a push when no session is stored or the stored account has not chosen Yes
  - Device check E7 (client half) passed with a positive control
affects: [10-10, 10-11]

actuals:
  tokens: 9500   # chars/4 approximated from the app diff 6eb5b8f..HEAD (about 700 changed lines); not a harness count
  tasks: 3       # Tasks 1 and 2 committed; Task 3 is the device check (no code)
  commits: 3     # MEASURED: git rev-list --count 6eb5b8f..HEAD; two are this plan's (3bf6a73, 75cbccb), one is another agent's 10-08 docs commit (2f793a9)
plan_head_before: 6eb5b8f71ae566cedcf88a56c47562e1c76a8149
plan_head_after: 2f793a9

tech-stack:
  added: []
  patterns:
    - "Sign-out push step injected as a constructor hook on AuthSessionRepository, run first inside the existing revoke job"
    - "Display decision reads the stored session (SessionStore), not the in-memory one, so a push that wakes a killed app still finds its account"

key-files:
  created:
    - app/src/test/java/com/example/stismartlib/PushSignOutTest.kt
    - app/src/test/java/com/example/stismartlib/PushChoiceSurvivesLogoutTest.kt
    - app/src/test/java/com/example/stismartlib/PushRegistrationGuardTest.kt
  modified:
    - app/src/main/java/data/AuthSessionRepository.kt
    - app/src/main/java/data/PushRepository.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/network/LibraryApi.kt
    - app/src/main/java/push/PushMessage.kt
    - app/src/main/java/push/LibraryMessagingService.kt
    - app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt
    - app/src/test/java/com/example/stismartlib/PushMessageTest.kt
    - app/src/test/java/com/example/stismartlib/PushRepositoryTest.kt

key-decisions:
  - "Sign-out order follows the plan's action text (clear locally, DELETE push/phone, FCM unregister, then revoke), not the truth text's wording"
  - "The choice store is untouched by sign-out: the account's Yes survives, every Compose state field is cleared"
  - "onServerSessionEnded is unchanged, so a tray notice from a server-ended session still taps through sign-in"

requirements-completed: [PSH-07, PSH-08, PSH-09]

status: complete
completed: 2026-11-29
---

# Phase 10 Plan 09: Sign-out and account-switch safety for push Summary

**Sign-out now removes the phone's push registration with the old session's bearer (never blocking, never unwrapped), empties the tray, and keeps the account's Yes in the choice store; the same student gets push back on the next refresh, another student starts at the card, and a push for no-session or a not-Yes account is dropped. Device check E7 passed with a positive control.**

## Accomplishments

- **Tracer (Task 1, `3bf6a73`).** `LibraryApi.signOutPushPhone(bearer)` is an explicit-header `DELETE api/v1/notifications/push/phone` returning `Response<Unit>`, so the refresh interceptor never touches it and its reply cannot reach `ApiClient.onSessionEnded`. `AuthSessionRepository` got one constructor parameter, `pushSignOutStep`, evaluated under `sessionWriteLock` before `endLocalSession()`; the step runs first inside the existing `revokeServerSession` job and swallows everything except `CancellationException`, so the revoke always follows. `PushRepository.signOutStep` calls `clearTray()` for every stored choice (D-30), then returns a DELETE plus FCM unregister block only when the stored choice is Yes. `STIOrmocLibraryApp` feeds `NotificationManagerCompat.cancelAll()` through `LibraryRepository(pushTray = ...)`. `PushSignOutTest` has 8 cases (order, 500/401/IOException, choice No/Unset, refresh-token variant, cancellation propagation, tray once for Yes/No/Unset and never for `onServerSessionEnded`).
- **Remembered Yes and guards (Task 2, `75cbccb`).** `refresh()` ends with `sync(accountId)` for Available and a stored Yes (register, then the guarded PUT). `onRegistered(id)` runs on a private IO scope and re-checks signed-in account, stored Yes and availability right before the PUT, through `auth.tracked`. `pushChoiceForSignedIn()` reads the stored session. `PushDisplay` / `pushDisplayFor` drop on no session or a non-Yes choice. `LibraryMessagingService` overrides `onRegistered` and posts only for `Show`. New tests: `PushChoiceSurvivesLogoutTest` (5), `PushRegistrationGuardTest` (7), `PushMessageTest` (+2).
- **Verification before the device check.** `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest`: 366 tests per variant, 0 failures. A mutation check on `onRegistered` (first agent's check) made `PushRegistrationGuardTest` fail, then passed again after restoring. `graphify update .` run. Ethan's dirty file list unchanged against `dirty-before-1009.txt`; no dirty file was staged.

## E7 client: pass

Device: Pixel_5 emulator (API 36), debug build with `-Ppush.debugAvailable=true`, POST_NOTIFICATIONS granted, dedicated test account signed in by Ethan. Counting method as in the plan: `dumpsys notification --noredact`, `grep -A 40 "pkg=com.example.stismartlib"`, `grep -c "Reservation ready"`, after testing the dump is not empty. Server sender run only from the worktree `StiOrmocLibrary-push` (branch `feat/phone-push`, not edited); the service-account key was passed by path and never opened; no output line contained `private_key`.

| Step | Result |
| ---- | ------ |
| Shade before send 1 | baseline N = 0 (no earlier app notification) |
| Send 1 (app in background) | `FCM status 200 ok` |
| Positive control | N = 1 within 8 s |
| Sign out (menu, Log out, Sign out) | tray-after-signout N = 0 immediately |
| Send 2 (old FID) | `FCM status 200 ok` (accepted by FCM, then dropped by the app: no session stored, D-30) |
| After 60 s | final N = 0 |

The plan's automated verify (reads the recorded lines, then re-dumps) printed pass. Results file: scratchpad `e7.txt`. The FID scratch file was deleted.

## Deviations from Plan

### Auto-fixed Issues

**1. [Shortcut] Sign-out order.** Followed the action text (DELETE, FCM unregister, then revoke) over the truth text's order (DELETE, revoke, unregister). Both keep the DELETE before the revoke, which is what matters for the old bearer.

**2. [Rule 3 - Blocking] `logout()` reads the account id from `sessionStore.getSession()`.** `LogoutClearsStateTest` has a sentinel that scans in-memory session fields; reading the stored session keeps that test meaningful and is also what the display check uses.

**3. [Shortcut] Explicit types on `auth` and `push` in `LibraryRepository`.** Recorded by the first executor as a small shortcut; the types are written out instead of inferred.

**4. [Rule 1] `PushRepositoryTest` reply adjusted.** One existing reply stub needed the new DELETE path answered (2 lines).

**5. [Shortcut] `refresh()` registers inline and a failed background re-register is silent.** `register()` runs inline with its existing 20 s cap; if the background re-register fails nothing is shown (the next refresh retries). Chosen over a visible error because the student did not ask for anything at that moment.

### Observation, not a deviation

During E7 the Profile switch showed "This feature is not available right now." after being turned on. The production server does not mount `/api/v1/notifications/push/phone` yet (the server work is a dark-deploy draft, 10-08). The choice stayed Yes in the store and the switch showed on. The E7 positive control does not depend on the server (the sender targets the FID directly through FCM), and the sign-out DELETE failing is exactly the best-effort case the plan covers. 10-10 should not expect a server-side registration on production until John deploys the server.

## Rebase surface (PR #39, Phase 7 refresh-token work)

One new constructor parameter on `AuthSessionRepository` (`pushSignOutStep`, default null step) and a few lines at the top of `logout()` / the start of the `revokeServerSession` job. A later rebase must keep the order: push DELETE, then revoke.

## Known Stubs

None.

## Threat Flags

None. T-10-38 to T-10-42 are covered by the tests above and by E7; no new network surface beyond the planned DELETE.

## Device state left behind

App is signed out. Stored choice for the test account is still Yes (D-14). Ethan signs in again before 10-10; the next refresh will try to register, and against production the PUT answers "not available" until the server is deployed.

## Self-Check: PASSED

- `3bf6a73` and `75cbccb` are ancestors of HEAD.
- The three new test files exist; `LibraryMessagingService.kt` contains `onRegistered` and `pushDisplayFor`; `STIOrmocLibraryApp.kt` contains `cancelAll`; `LibraryApi.kt` contains `signOutPushPhone`.
