---
phase: 04-dead-code-removal-and-repository-split
plan: 01
subsystem: testing
tags: [junit4, compose-snapshot, reflection-guard, characterization-tests, android]

requires:
  - phase: 03-security-hardening
    provides: SessionStorage seam, routedLibraryApi stub server, LogoutClearsStateTest reflection guard
provides:
  - CartFlowTest, ProfileSaveTest, PrintingGuardsTest, LibraryRepositoryFacadeTest (15 characterization tests on the unchanged monolith)
  - LogoutClearsStateTest discovery rewritten to an owner list (owners(repo)) with no @Test body changed
affects: [04-02, 04-03, 04-04, 04-05, 04-06, 04-07, 04-08, 04-09, 04-10]

actuals:
  tokens: 5000
  tasks: 3
  commits: 3
plan_head_before: ab04e207999e28797d92a18afcc475c147123e5b
plan_head_after: 1937ffce47d2b3e982a371ac239afb86df6b7dcd

tech-stack:
  added: []
  patterns:
    - "Characterization tests drive the public LibraryRepository API against routedLibraryApi, answering by request.url.encodedPath, unknown paths 404"
    - "Reflection guard scans owners(repo): later plans append each new feature repository to that one list"

key-files:
  created:
    - app/src/test/java/com/example/stismartlib/CartFlowTest.kt
    - app/src/test/java/com/example/stismartlib/ProfileSaveTest.kt
    - app/src/test/java/com/example/stismartlib/PrintingGuardsTest.kt
    - app/src/test/java/com/example/stismartlib/LibraryRepositoryFacadeTest.kt
  modified:
    - app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt

key-decisions:
  - "StateField exposes the reflected java.lang.reflect.Field as `reflected`, not `field`: inside a Kotlin property getter `field` is the backing-field keyword and fails to compile"
  - "D-03 amendment (a) used exactly: only helpers above the first @Test changed; the @Test region is byte-identical to 14fbf32 (gated)"

patterns-established:
  - "Owner-list reflection guard: StateField.get(repo) resolves the owner by declaringClass with single, so a missing or duplicated owner fails loudly"

requirements-completed: [CLN-01]

coverage:
  - id: D1
    description: "Cart rules and submitBorrowCart (submit then history reload) pinned through the facade"
    requirement: CLN-01
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/CartFlowTest.kt (5 tests)"
        status: pass
    human_judgment: false
  - id: D2
    description: "saveProfile identity write-back and failed-save behaviour pinned"
    requirement: CLN-01
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/ProfileSaveTest.kt (2 tests)"
        status: pass
    human_judgment: false
  - id: D3
    description: "Print size, copies, service-off and submitting-flag guards pinned"
    requirement: CLN-01
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/PrintingGuardsTest.kt (4 tests)"
        status: pass
    human_judgment: false
  - id: D4
    description: "Facade reads are live and observed by Compose snapshot read observers"
    requirement: CLN-01
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/LibraryRepositoryFacadeTest.kt (4 tests)"
        status: pass
    human_judgment: false
  - id: D5
    description: "Session-end reflection guard follows state across owner classes with no assertion loosened"
    requirement: CLN-01
    verification:
      - kind: unit
        ref: "app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt (6 tests, @Test region byte-identical to 14fbf32)"
        status: pass
    human_judgment: false

duration: 25min
completed: 2026-11-15
status: complete
---

# Phase 04 Plan 01: Characterization safety net and owner-list reflection guard Summary

**15 new characterization tests pin cart/borrow, profile save, print guards and live facade reads on the unchanged monolith, and the session-end reflection guard now scans a list of state owners so the repository split cannot make it pass by scanning nothing.**

## Performance

- **Duration:** ~25 min
- **Tasks:** 3 of 3
- **Files:** 4 created, 1 modified (all under app/src/test); no file under app/src/main changed

## Accomplishments

- CartFlowTest (5): submitBorrowCart sends POST `/api/v1/borrow/submit-request` then GET `/api/v1/borrowing/history`, empties the cart and reloads history; empty cart throws "Your cart is empty." with no request; student limit of 2 (Success, AlreadyInCart, Success, LimitReached); faculty unlimited; remove and clear.
- ProfileSaveTest (2): reloaded name lands in `profile`, `session.userName` and the stored session, token `token-a` kept, `isProfileSaving` false; a 500 on PATCH sets `profileActionError` and leaves `session` unchanged.
- PrintingGuardsTest (4): over 4 MB and copies 0 / 51 rejected with no request; submit refused while the service is not accepting (only the service-status request recorded); submitting flag cleared after a failure.
- LibraryRepositoryFacadeTest (4): session round-trip, list identity, seeded preview state read back live, and 10+ distinct state objects reported to a `Snapshot.takeSnapshot` read observer.
- LogoutClearsStateTest: added `owners(repo)`, `private inner class StateField`, and owner-aware `stateFields`, `isList`, `setPlain`, `getPlain`. `seed` and `uncleared` bodies unchanged.

## Verification

- `./gradlew :app:testDebugUnitTest`: 204 tests, 0 failures, 0 skipped; 204 `@Test` annotations under app/src/test/java (189 at 14fbf32 + 15).
- LogoutClearsStateTest: 6 tests pass. The `@Test` region (first `    @Test` to end of file) is byte-identical to 14fbf32. RefreshStudentDataTest, SignOutRevokeTest, LateReplyAccountGuardTest, SessionRoutingTest and SessionEndMappingTest are byte-identical to 14fbf32.
- `git status --porcelain -- app/src docs/wiki` is empty after the last task commit; `git status --porcelain -- app/src/main` is empty throughout.
- State-field count the guard scans: expected 46 (`grep -v '^import' LibraryRepository.kt | grep -cE "mutableStateOf|mutableStateListOf"` prints 46). The guard asserts `>= 30` and the six named fields; I did not add a separate runtime print of the exact count.

## Task Commits

1. Task 1 (tracer): `733c89a` test(04-01): pin cart rules and borrow submit through the repository facade
2. Task 2: `d51296e` test(04-01): pin profile save, print guards and live facade reads
3. Task 3: `1937ffc` test(04-01): scan an owner list in the session-end reflection guard

Tracer gate: the `CartFlowTest` run passed end to end before expansion.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] StateField property name `field` does not compile**
- **Found during:** Task 3
- **Issue:** The planned `StateField(val field: Field)` with a custom getter `get() = field.name` resolves `field` to the property backing-field keyword ("Property must be initialized", "Unresolved reference 'name'").
- **Fix:** Renamed the constructor property to `reflected`. Behaviour and the plan's `private inner class StateField(` signature intent are unchanged.
- **Files modified:** LogoutClearsStateTest.kt
- **Commit:** 1937ffc

**Total deviations:** 1 auto-fixed (1 blocking). **Impact:** none on behaviour or gates.

## Authentication Gates

None.

## Known Stubs

None. No production code was touched.

## Threat Flags

None. Fixtures use synthetic identities only (TEST0001, TEST0005, Test Student, token-a); T-04-01 and T-04-02 mitigations applied.

## Next Phase Readiness

Plans 04-02 onward can extract feature repositories with the safety net in place. Each plan that creates a new owner of session-scoped state must append it to `owners(repo)` in LogoutClearsStateTest in the same task. Plan 04-04 changes `LibraryRepository.AddToCartResult` references in CartFlowTest when the enum moves.

## Self-Check: PASSED

- FOUND: CartFlowTest.kt, ProfileSaveTest.kt, PrintingGuardsTest.kt, LibraryRepositoryFacadeTest.kt, LogoutClearsStateTest.kt
- FOUND commits: 733c89a, d51296e, 1937ffc (3 commits since plan_head_before)
