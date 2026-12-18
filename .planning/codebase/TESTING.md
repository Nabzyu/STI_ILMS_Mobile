---
last_mapped_commit: 3bf96e22ddd56b4d036ddb42c10a1bc5d3353356
last_mapped_at: 2026-12-09
---
# Testing Patterns

**Analysis Date:** 2026-12-09

## Test Framework

**Runner:**
- JUnit 4.13.2 (`libs.junit`, `app/build.gradle.kts` `testImplementation`)
- No Robolectric, MockK, Turbine or Mockito declared. Doubles are hand-written.
- Coroutines: `kotlinx-coroutines-android` 1.9.0 is the only coroutine test helper in use. `runBlocking` is the dominant pattern (about 200 call sites across `app/src/test`). `runTest` is not used.
- Instrumented: AndroidX Test JUnit 1.3.0, Espresso Core 3.7.0, Compose UI test (`ui-test-junit4`, BOM-managed), and `okhttp3.mockwebserver` (`libs.mockwebserver`). Declared in `app/build.gradle.kts` under `androidTestImplementation`.
- Config: none beyond Gradle defaults. There is no `jest.config`-style file. The runner is `androidx.test.runner.AndroidJUnitRunner` (`defaultConfig.testInstrumentationRunner`).

**Current counts (counted 2026-12-09 with `grep -rho '@Test'`):**
- Unit tests (`app/src/test/java/`): 420 `@Test` annotations across 65 files (67 `.kt` files total including `support/`).
- Instrumented tests (`app/src/androidTest/java/`): 7 `@Test` annotations across 2 test classes, plus `FakeLibraryServer.kt` (a JUnit `ExternalResource`, not a test).
- Total: 427 `@Test` annotations. Older docs quoting 104 or 264 tests are stale. Re-count before quoting a number.

**Run Commands:**
```bash
./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain   # Run all unit tests (debug and release variants)
./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.LoginRulesTest"   # Run one class
./gradlew :app:connectedDebugAndroidTest                                    # Instrumented tests (needs emulator or device)
./gradlew :app:testDebugUnitTest :app:jacocoTestReport                      # Coverage (only if jacoco is configured; not detected)
```
Windows: use `gradlew.bat` in place of `./gradlew` when running from cmd or PowerShell. Git Bash works with `./gradlew`.

Emulator note from project memory: camera-less AVD `Pixel_5 -camera-back none -camera-front none -no-snapshot`.

## Test File Organization

**Location:**
- Unit tests live in one flat package, not mirrored per feature: `app/src/test/java/com/example/stismartlib/`. Test files are named `<Subject>Test.kt` (for example `LoginRulesTest.kt`, `PagingTest.kt`, `CartSyncTest.kt`, `PushRepositoryTest.kt`).
- Shared test doubles live in `app/src/test/java/com/example/stismartlib/support/` (`TestDoubles.kt`, `PushDoubles.kt`).
- Instrumented tests live in `app/src/androidTest/java/com/example/stismartlib/`: `SignInAndSessionEndTest.kt`, `ThemePrefsTest.kt`, and the fake server `FakeLibraryServer.kt`.
- No test code exists under `app/src/main`.

**Naming:**
- Class: `<Feature>Test` (PascalCase, singular subject). Some names describe a behaviour rather than a unit: `RefreshRevokeTest`, `LogoutClearsStateTest`, `LateReplyAccountGuardTest`, `DeferredFixesTest`, `ReviewFixesTest`.
- Test functions use descriptive camelCase sentences, not underscores or backticks: `acceptsServerSchoolIdFormats()`, `rejectsInvalidSchoolIds()`, `normalizesLikeTheServer()`, `loginCodeMustBeSixDigits()`, `releaseAddsNoLoggingInterceptor()`, `cancellationStillPropagates`.

**Structure:**
```
app/src/test/java/com/example/stismartlib/
├── support/TestDoubles.kt        # FakeSessionStore and other fakes
├── support/PushDoubles.kt        # FakePushClient
├── LoginRulesTest.kt             # pure validation rules
├── PagingTest.kt                 # pure paging helpers
├── RefreshConcurrencyTest.kt     # repository + fakes
└── ...

app/src/androidTest/java/com/example/stismartlib/
├── FakeLibraryServer.kt          # MockWebServer rule, ApiClient.apiOverride seam
├── SignInAndSessionEndTest.kt
└── ThemePrefsTest.kt
```

## Test Structure

**Suite Organization (typical unit test, from `LoginRulesTest.kt`):**
```kotlin
package com.example.stismartlib

import com.example.stismartlib.ui.auth.loginSchoolIdError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoginRulesTest {
    @Test
    fun acceptsServerSchoolIdFormats() {
        assertNull(loginSchoolIdError("02000123456"))
        assertNull(loginSchoolIdError("ADMIN-PORTAL-001"))
    }

    @Test
    fun rejectsInvalidSchoolIds() {
        assertEquals("Student ID or Employee ID is required.", loginSchoolIdError("   "))
    }
}
```

**Patterns:**
- Setup: `@Before` method on the class (about 5 files, for example `CartFlowTest.kt`, `KnownDeviceSignInTest.kt`, `LegacyIdleGateTest.kt`). Build the repository or fakes there. No `@After` convention is established.
- Async: wrap in `runBlocking { ... }` and call the `suspend` repository method directly.
- Assertions: JUnit `org.junit.Assert` static imports only (`assertEquals`, `assertNull`, `assertNotNull`, `assertTrue`, `assertFalse`). No Hamcrest or Truth.
- Server-rule parity: tests cite the server rule in an inline comment (`// 36 two-byte characters = 72 bytes is fine; 37 is 74 bytes.`). Keep that when adding cases.
- Arrange-Act-Assert blank lines are used in newer files; match the file you are editing.

## Mocking

**Framework:** None. Use hand-written fakes that implement the same interface as production code.

**Existing fakes:**
- `FakeSessionStore` in `app/src/test/java/com/example/stismartlib/support/TestDoubles.kt` implements `SessionStorage`. It keeps state in memory and mirrors the real store, including the device cookie surviving `clear()`.
- `FakePushClient` in `app/src/test/java/com/example/stismartlib/support/PushDoubles.kt`.
- Local fakes are defined inside test files when only one test needs them (for example `CoverImageUrlTest.kt`, `AttendanceHistoryTest.kt`).

**Pattern:**
```kotlin
val store = FakeSessionStore(StoredSession(token = "t", accountId = 1, schoolId = "S1", fullName = null, role = "Student"))
// pass store into the repository under test
```

**What to Mock:**
- Session storage (`SessionStorage`), push client, and other external seams through their interfaces.
- The API boundary, when needed, through `ApiClient.apiOverride` (internal seam used by `FakeLibraryServer`).

**What NOT to Mock:**
- Pure functions in `app/src/main/java/data/` and `auth/LoginRules.kt`. Call them directly.
- Gson DTO parsing. Tests such as `PrintingDtoParsingTest.kt` and `ClearanceDtoParsingTest.kt` parse real JSON strings.

**Instrumented (MockWebServer):**
- `FakeLibraryServer` is a JUnit `ExternalResource` wrapping `MockWebServer`. A dispatcher answers `/api/v1/auth/login` with a fixed success body. `expireSession` (AtomicBoolean) makes every other path return 401 `SESSION_EXPIRED`. Other paths return 404 `NOT_FOUND`.
- Real Retrofit and OkHttp run with the app's interceptors, so no production request is sent.

## Fixtures and Factories

**Test Data:**
- Inline literals in the test file. JSON bodies are raw triple-quoted strings (`FakeLibraryServer.kt` constants `SIGN_IN_BODY`, `SESSION_EXPIRED_BODY`).
- Sample domain data for UI previews lives in `app/src/main/java/ui/preview/PreviewScaffold.kt`, not in tests.

**Location:**
- Shared fakes: `app/src/test/java/com/example/stismartlib/support/`.
- Shared server constants: top of `app/src/androidTest/java/com/example/stismartlib/FakeLibraryServer.kt`.

## Coverage

**Requirements:** Project rule (`~/.claude/rules/ecc/common/testing.md`) asks for 80%. No coverage tool, threshold or JaCoCo task is configured in the repo (`app/build.gradle.kts` has none). Treat the 80% as a review target, not a gate.

**View Coverage:**
```bash
./gradlew :app:testDebugUnitTest   # no coverage report is generated by default
```

## Test Types

**Unit Tests (main coverage, 420 annotations):**
- Pure logic: validation (`LoginRulesTest`), paging (`PagingTest`), cart sync (`CartSyncTest`), schedules (`LibraryScheduleTest`, `ClearanceScheduleTest`), copy details, floor plan, cover image URL.
- DTO parsing: `PrintingDtoParsingTest`, `ClearanceDtoParsingTest`, `PrintingReceiptDtoParsingTest`.
- Repository behaviour with fakes: `RefreshStudentDataTest`, `LogoutClearsStateTest`, `ProfileSaveTest`, `RefreshConcurrencyTest`, `LibraryRepositoryFacadeTest`.
- Push and session: `PushPolicyTest`, `PushRepositoryTest`, `RefreshInterceptorTest`, `RefreshRevokeTest`, `PrefsSessionStorageTest`.
- Build-variant checks: `ApiClientInterceptorsTest` asserts release has no logging interceptor and debug has one basic logger.
- Guard and regression tests: `ReviewFixesTest` (includes `cancellationStillPropagates`), `LateReplyAccountGuardTest`, `DeferredFixesTest`.

**Integration Tests (instrumented, 7 annotations):**
- `app/src/androidTest/java/com/example/stismartlib/SignInAndSessionEndTest.kt`: sign-in against `FakeLibraryServer`, then session-expiry handling.
- `app/src/androidTest/java/com/example/stismartlib/ThemePrefsTest.kt`: theme preference persistence.
- Run only on a device or emulator (`connectedDebugAndroidTest`).

**Compose UI tests:** The dependency is present (`ui-test-junit4`, `ui-test-manifest`), but no `createComposeRule` usage was found. Screen behaviour is verified by `@Preview` and manual or agent-driven emulator checks (see the `android-visual-verification` skill), not by automated UI tests.

**E2E Tests:** Not used.

## Common Patterns

**Async Testing:**
```kotlin
@Test
fun cancellationStillPropagates() = runBlocking {
    // call the suspend function, then assert CancellationException is rethrown, not swallowed
}
```
Use `runBlocking` (not `runTest`) to match the existing suite.

**Error Testing:**
```kotlin
@Test
fun rejectsInvalidSchoolIds() {
    assertNotNull(loginSchoolIdError("ADMIN PORTAL"))
}
```
Error text is asserted against the exact user-facing string where it is shown to users.

**Regression tests:** Every review finding or fixed bug gets a test in the same change (project constraint). Name the test after the behaviour that was broken.

## Known Testing Gaps

- No automated Compose UI tests for the student and faculty screens (`app/src/main/java/dashboard/`, `app/src/main/java/auth/`).
- No coverage tooling, so the 80% target is unmeasured.
- Instrumented coverage is 7 tests, covering sign-in, session expiry and theme prefs only. Catalog, cart, borrowing, printing and clearance have no instrumented test.
- No test fixture for the `app/src/main/java/components/` Elms*/Portal* components.

---

*Testing analysis: 2026-12-09*
