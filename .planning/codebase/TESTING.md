---
last_mapped_commit: 652dd7853d4572014f4b658d4b2f685cfb317a54
last_mapped_at: 2026-11-12
---
# Testing Patterns

**Analysis Date:** 2026-11-12

## Test Framework

**Runner:**
- JUnit 4 (`junit:junit` 4.13.2 via `libs.junit`). Configured in `app/build.gradle.kts` as `testImplementation(libs.junit)`.
- No Robolectric, MockK, Mockito, or Turbine is declared.
- Instrumented tests use `androidx.test.ext:junit`, `compose-ui-test-junit4`, `ui-test-manifest` and `com.squareup.okhttp3:mockwebserver` (same version as OkHttp, `androidTestImplementation` only), all in `app/build.gradle.kts`.
- Config: no separate test config file. Test runner defaults plus `testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"` in `app/build.gradle.kts`.

**Assertion Library:**
- JUnit's `org.junit.Assert` (`assertEquals`, `assertNull`, `assertNotNull`, `assertTrue`, `assertFalse`). No Truth or Kotest.

**Coroutines in tests:**
- `runBlocking { ... }` from `kotlinx-coroutines-android` (used in `app/src/test/java/com/example/stismartlib/DeferredFixesTest.kt` and `ReviewFixesTest.kt`). `runTest` is not used.

**Run Commands:**
```bash
./gradlew :app:testDebugUnitTest                                  # Run all unit tests
./gradlew :app:testDebugUnitTest --tests "*LoginRulesTest*"       # Run one class
./gradlew :app:testDebugUnitTest --tests "*CartSyncTest.keepsCartWhenCheckUnavailable"  # One test
./gradlew :app:connectedDebugAndroidTest                          # Instrumented (ThemePrefsTest, SignInAndSessionEndTest; needs an emulator)
```
- Watch mode: not configured.
- Coverage: no JaCoCo task is configured. Run from Android Studio's coverage runner if needed.

## Test File Organization

**Location:**
- All unit tests are in one flat package: `app/src/test/java/com/example/stismartlib/`. They are not co-located with source.
- `app/src/androidTest/java/com/example/stismartlib/` holds `ThemePrefsTest`, `FakeLibraryServer` (a MockWebServer JUnit rule) and `SignInAndSessionEndTest`.

**Naming:**
- `<Subject>Test.kt` for a unit under test: `LoginRulesTest.kt`, `CartSyncTest.kt`, `PagingTest.kt`, `SessionActivityTrackerTest.kt`.
- Batch or regression files use descriptive suffixes: `DeferredFixesTest.kt`, `ReviewFixesTest.kt`, `WebParityGapsTest.kt`. Prefer naming a new file for its subject instead of adding another batch file.

**Package:**
- Test classes declare `package com.example.stismartlib` and import the production symbols from their real packages (`com.example.stismartlib.ui.auth.*`, `com.example.stismartlib.data.*`, `com.example.stismartlib.network.dto.*`).

**Structure:**
```
app/src/test/java/com/example/stismartlib/
├── <Subject>Test.kt          # one class per subject, JUnit 4
├── LoginRulesTest.kt
├── CartSyncTest.kt
└── ...                        # 26 test files total
```

## Test Structure

**Suite Organization:**
```kotlin
package com.example.stismartlib

import com.example.stismartlib.data.cartAfterSync
import org.junit.Assert.assertEquals
import org.junit.Test

class CartSyncTest {
    @Test
    fun removesTitlesAlreadyActive() = assertEquals(setOf("7"), cartAfterSync(listOf("7", "9"), listOf(7L, 12L)))

    @Test
    fun keepsCartWhenCheckUnavailable() = assertEquals(emptySet<String>(), cartAfterSync(listOf("7"), null))
}
```
Source: `app/src/test/java/com/example/stismartlib/CartSyncTest.kt`.

**Patterns:**
- One class per subject, no `@Before`/`@After` in the sampled files. Test state is created inside each test.
- Test function names are camelCase sentences that describe behavior, not `test_` prefixes: `acceptsServerSchoolIdFormats`, `rejectsInvalidSchoolIds`, `loginCodeMustBeSixDigits`, `refreshStopsAtTheLastServerPage`.
- Single-expression tests use expression bodies: `fun removesTitlesAlreadyActive() = assertEquals(...)`.
- Group related assertions in one test per rule (`newPasswordFollowsServerRule` covers the whole server password rule).
- Comment server-parity edge cases inline (`// 36 two-byte characters = 72 bytes is fine; 37 is 74 bytes.`).
- The repo's AAA guidance (`~/.claude/rules/ecc/common/testing.md`) is followed loosely. Explicit Arrange/Act/Assert comments are not used in the existing tests.

**Assertion patterns:**
- Compare expected values first: `assertEquals("Student ID or Employee ID is required.", loginSchoolIdError("   "))`.
- Use `assertNull` for valid-input checks and `assertNotNull` for rejected inputs when the exact message does not matter.
- Compare whole collections, not sizes: `assertEquals(listOf(1, 2, 3), asked)`.

**Setup/teardown:** None. Tests use pure functions and do not need fixtures.

## Mocking

**Framework:** None. No mocking library is declared.

**Patterns (observed):**
- Use inline lambdas as fakes for suspending dependencies. `DeferredFixesTest` passes `{ page -> asked += page; listOf(page) to 2 }` to `fetchPages`, then asserts on the recorded `asked` list:
```kotlin
@Test
fun refreshReloadsEveryPageTheUserHadOpen() = runBlocking {
    val asked = mutableListOf<Int>()
    val (rows, cursor) = fetchPages(upTo = 3, key = { it }) { page ->
        asked += page
        listOf(page * 10, page * 10 + 1) to 5
    }
    assertEquals(listOf(1, 2, 3), asked)
    assertEquals(listOf(10, 11, 20, 21, 30, 31), rows)
}
```
- Write production logic as pure top-level functions that take plain values (`loginSchoolIdError`, `cartAfterSync`, `newItems`, `clearanceScheduleLine`). This is how code stays testable without a mock framework.
- Parse-level tests use real JSON fixtures or DTO constructors: `ClearanceScheduleDto(deadlineAt = "2026-10-30T17:00:00+08:00")` in `DeferredFixesTest`.

**What to Mock:**
- Suspending fetch functions and their results, via lambdas as above.
- Anything that requires a `Context`, such as `SessionStore` or `LibraryRepository` construction, should be avoided in unit tests. Push the logic into a pure function instead.

**What NOT to Mock:**
- Pure rule functions (validation, normalization, paging, error-copy mapping). Test them directly.
- Compose UI. No Compose UI tests exist yet.

**Coverage gap:** `LibraryRepository` (`app/src/main/java/data/LibraryRepository.kt`) and `ApiClient` (`app/src/main/java/network/ApiClient.kt`) have no unit tests and no MockWebServer. Their logic must be extracted into pure functions to be tested.

## Fixtures and Factories

**Test Data:**
- Inline literals in each test. Server-shaped strings for parse tests (`"2026-10-30T17:00:00+08:00"`), and `listOf("7", "9")` style inputs for sets.
- DTOs are built with named arguments. Nullable fields default to `null`.

**Sample data for previews:**
- `PreviewApp(seedSampleData = true)` in `app/src/main/java/ui/preview/PreviewScaffold.kt` builds an in-memory `LibraryRepository` with sample books, loans, and fines. Use it for UI checks, not for unit tests.

**Location:**
- No shared fixture directory. Keep fixtures next to the test that uses them.

## Coverage

**Requirements:** None enforced. The project-wide rule (80% minimum) is not configured in Gradle.

**View Coverage:**
```bash
./gradlew :app:testDebugUnitTest
# then open app/build/reports/tests/testDebugUnitTest/index.html for pass/fail
```
Coverage numbers are not produced by a configured task.

## Test Types

**Unit Tests (`app/src/test/`):**
- 26 files. Scope: pure rules and parsing. Covered areas include login rules (`LoginRulesTest`), login response parsing (`LoginFlowTest`), user-type mapping (`UserTypeTest`), session idle timing (`SessionActivityTrackerTest`), session error codes (`SessionErrorsTest`), error copy (`UserFacingErrorsTest`), paging (`PagingTest`), cart sync (`CartSyncTest`), clearance and library schedule (`ClearanceScheduleTest`, `LibraryScheduleTest`), DTO parsing (`ClearanceDtoParsingTest`, `PrintingDtoParsingTest`, `PrintingReceiptDtoParsingTest`), floor plan (`FloorPlanTest`), My Books (`MyBooksTest`), search predictions (`SearchPredictionsTest`), and the login challenge saver (`LoginChallengeSaverTest`).
- Run in JVM; no emulator required.

**Integration Tests:**
- Not present. `LibraryRepository` and `ApiClient` network paths are untested.

**Instrumented Tests (`app/src/androidTest/`):**
- `ThemePrefsTest`: the theme save path on a real device.
- `SignInAndSessionEndTest`: three Compose UI tests against `FakeLibraryServer` (MockWebServer wired through `ApiClient.apiOverride`): sign-in reaches the dashboard, a 401 `SESSION_EXPIRED` returns to sign-in with identity cleared and the theme kept, and the top bar has one Notifications button and no Messages button.

**E2E Tests:**
- Not used.

**Visual verification:**
- UI changes are checked by rendering `@Preview` functions on an emulator (see `app/src/main/java/ui/preview/ScreenPreviews.kt`) and by the `android-visual-verification` workflow described in `docs/wiki/build-and-testing.md`. A visual check is not a substitute for unit tests of new logic.

## Common Patterns

**Pure-function rule test:**
```kotlin
@Test
fun loginCodeMustBeSixDigits() {
    assertTrue(isValidLoginCode("012345"))
    assertFalse(isValidLoginCode("12345"))
    assertFalse(isValidLoginCode("12a456"))
}
```
Source: `app/src/test/java/com/example/stismartlib/LoginRulesTest.kt`.

**Validation-message test (null means valid):**
```kotlin
assertNull(loginSchoolIdError("02000123456"))
assertEquals("Student ID or Employee ID is required.", loginSchoolIdError("   "))
```

**Async paging test:**
```kotlin
@Test
fun refreshStopsAtTheLastServerPage() = runBlocking {
    val asked = mutableListOf<Int>()
    val (_, cursor) = fetchPages(upTo = 4, key = { it }) { page -> asked += page; listOf(page) to 2 }
    assertEquals(listOf(1, 2), asked)
    assertEquals(PageCursor(page = 2, totalPages = 2), cursor)
}
```

**Cancellation test:**
- `ReviewFixesTest.cancellationStillPropagates` asserts that coroutine cancellation is not swallowed. Keep this for any new `runCatching` around a suspend call.

**Error testing:**
- Assert the exact user-facing string for rules that map to copy (`"Use at least 8 characters."`, `"The passwords do not match."`). For parse failures, assert that the parser returns null or the fallback, not that it throws.

**Adding a test:**
1. Put the logic in a pure top-level function in the matching `data/`, `auth/`, or `network/` file.
2. Add `app/src/test/java/com/example/stismartlib/<Subject>Test.kt` using JUnit 4 and `org.junit.Assert`.
3. Run `./gradlew :app:testDebugUnitTest --tests "*<Subject>Test*"`.
4. For UI changes, also check the `@Preview` in `ScreenPreviews.kt`.

## Known Testing Gaps

- No tests for `LibraryRepository`, `ApiClient`, `SessionStore`, or any Composable.
- No coverage reporting configured.
- Instrumented tests cover only sign-in, server session end, the top bar and the theme save path. The new-device code step, staff refusal and the 30-day refresh path have no instrumented test.
- `app/build.gradle.kts` does not set `testOptions` for Robolectric or resources, so Android framework classes cannot be used in unit tests without refactoring.

---

*Testing analysis: 2026-11-12*
