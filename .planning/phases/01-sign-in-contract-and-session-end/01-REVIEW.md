---
phase: 01-sign-in-contract-and-session-end
reviewed: 2026-11-12T00:00:00Z
depth: standard
files_reviewed: 10
files_reviewed_list:
  - app/src/main/java/session/SessionStore.kt
  - app/src/main/java/network/ApiClient.kt
  - app/src/main/java/data/LibraryRepository.kt
  - app/src/main/java/data/LoginFlow.kt
  - app/src/main/java/navigation/NavGraph.kt
  - app/src/test/java/com/example/stismartlib/support/TestDoubles.kt
  - app/src/test/java/com/example/stismartlib/SessionEndMappingTest.kt
  - app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt
  - app/src/test/java/com/example/stismartlib/SessionRoutingTest.kt
  - app/src/test/java/com/example/stismartlib/LoginRequestBodyTest.kt
findings:
  critical: 0
  warning: 3
  info: 4
  total: 7
  necessity: 0
status: issues_found
---

# Phase 1: Code Review Report

**Reviewed:** 2026-11-12
**Depth:** standard
**Files Reviewed:** 10
**Status:** issues_found

## Summary

Reviewed the diff against `488a242` for the ten files, plus the code the changed hunks call (`SessionErrors.kt`, `ApiException.kt`, `restoreSession`, `sendActivity`, `onServerSessionEnded`, `endLocalSession`, `clearLocalData`, `MainActivity` restore path). I did not build or run the suite.

The core of the change holds up. The stale-token guard compares the token actually sent with the one stored and handles the null/null case. It also works in production, because `response.raw().request` carries the header added by `authInterceptor`. The error body is parsed once. `onServerSessionEnded` is a no-op when already signed out, so double invocation is safe. No critical issues were found.

The remaining concerns:
- The stale-write guard added to `loadAttendancePass` is weaker than the guard `sendActivity` already uses.
- `restoreSession` still erases a valid token on any non-session `ApiException`, and this change adds one more way to reach that path.
- The new repository-level glue has no test.

## Warnings

### WR-01: Attendance-pass write-back guard checks "signed in", not "same account"

**File:** `app/src/main/java/data/LibraryRepository.kt:1060-1070`
**Issue:** The new guard is `if (!session.isAuthenticated) return`. It protects only against the signed-out case. A reply that finishes after sign-out and a subsequent sign-in passes the guard, and the previous account's `visitsThisMonth` and `qrBitmap` are then written into the new account's state. `AttendancePass.schoolId` and `fullName` fall back to the *current* session (`?: session.schoolId`), so the result is a mixed-identity pass. This is the cross-account leak the project's core value forbids. `sendActivity` (line 389-392) already does this correctly by capturing `accountId` before the request and re-checking it afterwards.

The other loaders (`loadBooks`, `loadFines`, `loadNotifications`, `loadReservations`, `loadPrintHistory`, `loadProfile`, ...) have no post-await guard at all. A successful late reply repopulates the state `clearLocalData()` just emptied, and nothing in the stale-token logic covers successful replies. Sign-in needs an emailed code, so the window is narrow, but it is real on a shared library device.

**Fix:** Capture the account before the request and compare it after:
```kotlin
suspend fun loadAttendancePass() = withContext(Dispatchers.IO) {
    val accountId = session.accountId
    val pass = ApiClient.unwrap(ApiClient.api.attendancePass())
    ...
    if (!session.isAuthenticated || session.accountId != accountId) return@withContext
    attendancePass = AttendancePass(...)
}
```
Consider a small `private inline fun <T> ifSameAccount(accountId: Int, write: () -> T)` helper and apply it to the other loaders in a follow-up.

### WR-02: `restoreSession` signs the user out on any `ApiException`, including non-session failures

**File:** `app/src/main/java/data/LibraryRepository.kt:490-494`
**Issue:** The catch block calls `endLocalSession()` for every `ApiException` from `me()`. That deletes the stored token on a 5xx, a 429, or the new `REQUEST_FAILED` that `endSessionIfNeeded` throws for a stale-token reply. Only `SessionEndingCodes` should end the session. The reason is only recorded for those codes, so the user is signed out with no explanation. This is existing behavior, but this change adds another path into it, and it contradicts the session-end contract the phase pins (`resolveErrorCode` / `endsSession`).

**Fix:**
```kotlin
} catch (error: ApiException) {
    lastError = error.message
    if (error.code in SessionEndingCodes) {
        endLocalSession()
        sessionEndReason = error.code
    }
    false
}
```
If the session is kept, `false` makes `MainActivity` show Login while the token remains stored. Decide whether to retry or treat it as a failed start, and record the decision in CONCERNS.md next to the "offline cold start" entry.

### WR-03: New repository glue has no test (project rule: new logic gets a test in the same change)

**File:** `app/src/main/java/data/LibraryRepository.kt:1044-1061, 1363-1376`
**Issue:** No test references `loadAttendancePass` or `downloadPdf`. The tests exercise `ApiClient.endSessionIfNeeded` directly, but nothing covers:
- the PNG-reply session end followed by no write-back,
- the `CancellationException` rethrow in the broadened `catch (error: Exception)`,
- `downloadPdf` propagating `code` so callers see `SESSION_EXPIRED` instead of `REQUEST_FAILED`.

These are the behaviors this phase added to the repository. A regression, such as someone re-narrowing the catch, would pass all 130 tests.

**Fix:** Add a test through the stubbed `LibraryApi` that drives the PNG 401 path and asserts `attendancePass` stays null and `session.isAuthenticated` is false. Add a second test for the cancellation rethrow. `downloadPdf` is private, so either make it `internal` or cover it through `fineReceiptPdf`.

## Info

### IN-01: `endSessionIfNeeded` check-then-clear is not atomic

**File:** `app/src/main/java/network/ApiClient.kt:107-111`
**Issue:** `requestCarriesCurrentToken` reads the stored token and `sessionStore.clear()` runs afterwards, with no lock. If a sign-in's `save()` lands between the two on another IO thread, the freshly saved token is wiped. The window is microseconds wide, but the guard exists precisely to prevent "a late reply signs out the current account". Reading the token then clearing it conditionally would close it.
**Fix:** Make the check and clear a single synchronized step, for example `synchronized(this) { if (!carries) throw ...; sessionStore.clear() }`. Alternatively add `clearIf(token)` to `SessionStorage`.

### IN-02: Public `endSessionIfNeeded` default argument consumes the error body

**File:** `app/src/main/java/network/ApiClient.kt:103`
**Issue:** The default `serverCode = parseError(response)?.code` reads and closes `errorBody()`. A caller that later reads `response.errorBody()` gets an empty or closed body. `downloadPdf` and the PNG path do not read it afterwards, so nothing breaks today. The function is public and the side effect is only implied by the `unwrap` comment.
**Fix:** Say so in the KDoc ("consumes the error body"), or make it `internal`. The only non-test callers are `LibraryRepository` and `ApiClient`, which are in the same module.

### IN-03: `loginRequestFor` re-normalizes input the caller already normalized

**File:** `app/src/main/java/data/LoginFlow.kt:88-92`, `app/src/main/java/data/LibraryRepository.kt:246-250`
**Issue:** `login()` calls `normalizeSchoolId` and passes the result to `loginRequestFor`, which normalizes again. It is idempotent, so it is harmless, but the pure builder now pulls a `ui.auth` import into `data/`. That is a layering inversion, although the repository already does the same.
**Fix:** Pass the raw `schoolId` to `loginRequestFor` and use `normalizedSchoolId` only for `interpretLoginData`. Alternatively drop the normalization from the builder and keep the test on the repository side.

### IN-04: Test hygiene — global `ApiClient` state leaks between tests, and the state guard overclaims

**File:** `app/src/test/java/com/example/stismartlib/LoginRequestBodyTest.kt:21-24`, `app/src/test/java/com/example/stismartlib/SessionEndMappingTest.kt:41-44`, `app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt:12-14, 85`
**Issue:**
- `@After` resets `onSessionEnded` but not the `ApiClient` session store set by `ApiClient.initialize(...)`. Later tests in the same JVM inherit a store that still holds `token-a`, which is order-dependent state on a singleton.
- The KDoc of `LogoutClearsStateTest` says "a newly added field that is not cleared fails by name". The scan only sees `MutableState` and `SnapshotStateList` fields. A new plain `var` or a `mutableStateMapOf` holding account data is invisible to it. `activityJob` and the `pending*` fields already need separate tests.
- `names.size >= 30` is a magic floor that will start failing when fields are removed legitimately.

**Fix:** Reset with `ApiClient.initialize(FakeSessionStore())` in `@After`. Narrow the KDoc to what is scanned, and add `SnapshotStateMap` to the filter. Replace the count with the named-field assertions that are already there.

---

_Reviewed: 2026-11-12_
_Reviewer: Claude (gsd-code-reviewer)_
_Depth: standard_
