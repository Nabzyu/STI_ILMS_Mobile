---
phase: 04-dead-code-removal-and-repository-split
plan: 06
subsystem: data
tags: [model-home, refactor, kotlin, repository-split, wiki]
status: complete

requires:
  - phase: 04-dead-code-removal-and-repository-split
    provides: 04-04 and 04-05 model home parts 1 and 2 (LibraryModels.kt, UserType.kt)
provides:
  - LoginChallenge, LoginStep, LoginOutcome, PasswordResetChallenge and ActivationAvailability are each declared once, in data/models/LibraryModels.kt
  - all thirteen domain types of the D-08 model home live under data/models/ (twelve in LibraryModels.kt, UserType in UserType.kt)
  - no empty package directory remains under app/src/main
affects: [04-07, 04-08, 04-09, 04-10]

requirements-completed: [CLN-04]

actuals:
  tokens: 9000
  tasks: 2
  commits: 2
plan_head_before: 09d84aec61d5f08bc700c49bd38a15529ef06c11
plan_head_after: 91f0f2ac160c5abe609ff747f2db5d06c6996bf6

tech-stack:
  added: []
  patterns:
    - "Sign-in result types sit in the model home; pure builders (interpretLoginData, activationAvailability, loginRequestFor) stay in data/LoginFlow.kt and import them"

key-files:
  created: []
  modified:
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/data/LoginFlow.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/auth/LoginScreen.kt
    - app/src/main/java/auth/ActivateAccountScreen.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt
    - app/src/test/java/com/example/stismartlib/LoginChallengeSaverTest.kt
    - app/src/test/java/com/example/stismartlib/LoginFlowTest.kt
    - docs/wiki/architecture.md
    - docs/wiki/authentication-and-session.md

key-decisions:
  - "Sign-in types moved by verbatim cut and paste (KDoc, nested variants, order unchanged), so LoginStep and LoginOutcome keep their shape including DeviceSwitchRequired (T-04-25)"
  - "Research A4 now covers only PageCursor (data/Paging.kt) and StoredSession (session/) as helper types left in place"

duration: 8 min
completed: 2026-11-15
---

# Phase 4 Plan 06: Model home part 3 (sign-in types) Summary

The five sign-in types now live in data/models/LibraryModels.kt, which finishes the one model home: thirteen domain types, each declared once under data/models/, closing CLN-04 and ROADMAP SC5.

## Accomplishments

- Cut LoginChallenge, LoginStep, LoginOutcome, PasswordResetChallenge and ActivationAvailability (with KDoc and nested variants) from data/LoginFlow.kt and appended them unchanged to LibraryModels.kt (now 393 lines, under the 800 ceiling). LoginFlow.kt keeps interpretLoginData, activationAvailability, loginRequestFor, PORTAL_USER and DEVICE_SWITCH_REQUIRED and imports the models it uses (LoginOutcome is not used there, so it is not imported).
- Swapped the imports in every importer; LibraryRepository.kt (same package, no imports before) gained four model imports plus PasswordResetChallenge and ActivationAvailability.
- Wiki: authentication-and-session.md names data/models/UserType.kt; architecture.md dropped UserType from the auth/ row and lists it with the sign-in types in the data/ and data/models/ row.
- Deleted the five empty untracked directories (books, model, profile, repository, utils) under app/src/main/java; app/src/androidTest/java/com/example/stismartlib stays on purpose (RESEARCH A5).

## Files changed outside data/ (import lines only)

Confirmed by the HEAD diff gate (every changed line outside data/ is an import line). SC3 was acknowledged by Ethan on 2026-11-15 (CONTEXT.md, under D-03): SC3 is met at the facade level; D-08 may change import lines only in screens, previews and tests. 04-10's SUMMARY records SC3 as met at the facade level.

- app/src/main/java/auth/LoginScreen.kt (LoginChallenge, LoginOutcome)
- app/src/main/java/auth/ActivateAccountScreen.kt (ActivationAvailability)
- app/src/main/java/ui/preview/ScreenPreviews.kt (LoginChallenge)
- app/src/test/java/com/example/stismartlib/LoginChallengeSaverTest.kt (LoginChallenge)
- app/src/test/java/com/example/stismartlib/LoginFlowTest.kt (ActivationAvailability, LoginStep)

Importers beyond the plan's Facts list: none. The git grep found exactly these five files plus LibraryRepository.kt and LoginFlow.kt, both inside data/.

## Verification

- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest` exits 0; 207 @Test methods.
- Five sign-in declarations: exactly 5 lines in LibraryModels.kt, none elsewhere; no `stismartlib.data.<SignInType>` import remains under app/src.
- Thirteen-declaration gate: 13 lines, all under data/models/; no ui.auth.UserType import; auth/UserType.kt absent; wiki names no old path.
- `find app/src/main -type d -empty` prints nothing.
- D-03: the six safety-net tests are unchanged against HEAD, and RefreshStudentDataTest, SignOutRevokeTest, SessionEndMappingTest and LateReplyAccountGuardTest are byte-identical to 14fbf32.
- `git status --porcelain -- app/src docs/wiki` prints nothing after the task commits.
- `graphify update .` run.

## Deviations from Plan

None - plan executed exactly as written.

## Known Stubs

None.

## Threat Flags

None. No new network, auth or file surface (T-04-25 mitigated by verbatim move and green LoginFlowTest, LoginChallengeSaverTest and StaffAccountTest).

## Commits

- 4f1ef00 refactor(04-06): move the five sign-in types to the model home
- 91f0f2a docs(04-06): point the wiki at the model home

## Self-Check: PASSED

LibraryModels.kt, LoginFlow.kt and both wiki files exist; commits 4f1ef00 and 91f0f2a are ancestors of HEAD.
