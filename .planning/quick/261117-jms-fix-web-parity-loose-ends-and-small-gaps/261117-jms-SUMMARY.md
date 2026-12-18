---
phase: quick-261117-jms
plan: 01
subsystem: android-app
tags: [web-parity, borrow, reserve, fines, printing, clearance, notifications]
requires: []
provides:
  - requestId reuse for borrow and reserve retries
  - borrow receipt with books and request id, cart row ISBN/shelf/View details
  - fine Assessed/Paid/Balance breakdown, research adviser
  - printing 1-100 copies with web notes, clearance help wording, library notification link
affects: [CatalogRepository, DashboardListsRepository, PrintingRepository, cart, fines, printing screens]
tech-stack:
  added: []
  patterns: [selection-keyed request id kept across failed attempts, reset on success/selection change/sign-out]
key-files:
  created:
    - app/src/test/java/com/example/stismartlib/WebParitySmallGapsTest.kt
  modified:
    - app/src/main/java/network/dto/LibraryDtos.kt
    - app/src/main/java/data/CatalogRepository.kt
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/data/DashboardListsRepository.kt
    - app/src/main/java/data/PrintingRepository.kt
    - app/src/main/java/dashboard/catalog/BookCartScreen.kt
    - app/src/main/java/dashboard/DashboardScreen.kt
    - app/src/main/java/dashboard/account/FinesScreen.kt
    - app/src/main/java/dashboard/research/ResearchDetailScreen.kt
    - app/src/main/java/dashboard/printing/PrintingServiceScreen.kt
    - app/src/main/java/dashboard/account/ClearanceScreen.kt
    - app/src/main/java/dashboard/notifications/NotificationRoute.kt
    - app/src/test/java/com/example/stismartlib/PrintingGuardsTest.kt
decisions:
  - "Request id is chosen on the calling thread before withContext(IO) so two quick taps share one id"
  - "docxConversionNote shows only when the server's printable name differs from the picked file (stricter than web)"
metrics:
  duration: ~25 min
  completed: 2026-11-17
status: complete
commits: 3
plan_head_before: ad40800a0154f76526f4fa06993bd3f3757ad75a
plan_head_after: ad924e4a82478f4993fb8ab39c842867a537b875
actuals:
  tokens: 10300
  tasks: 3
  commits: 3
---

# Phase quick-261117-jms Plan 01: Web parity loose ends Summary

Borrow and reserve retries now reuse one `requestId` per selection (server replays instead of duplicating), and the cart, receipt, fines, research, printing, clearance help and library-notification screens match the web portal.

## Tasks

| Task | Commit | What |
|------|--------|------|
| 1 (tracer) | d693e9d | requestId on BorrowSubmitRequest / ReserveRequestDto; `cartSubmitKey` / `reserveSubmitKey` in CatalogRepository (reset on success, selection change, `clear()`); `borrowReceiptMessage`; cart row ISBN, shelf (`cartShelfLabel`), View details wired to Book detail |
| 2 | e986010 | `FineObligationDto.toFineRecord()` with type, assessed, paid+adjusted; fine row Assessed/Paid/Balance; Total assessed sums assessed; research Adviser |
| 3 | ad924e4 | `MAX_PRINT_COPIES = 100`, `printCopiesError`, `largePrintJobNote`, `docxConversionNote`, Retry page count; clearance help wording verbatim; `"library"` notification route to BookCatalog |

## Verification

- `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest`: 293 tests in each variant, 0 failures, 0 skipped (281 baseline + 12 new: 10 in WebParitySmallGapsTest, 2 more counted by the renamed/extended suites).
- Planner flag confirmed: a 500 reply surfaces as `ApiException` with exactly one POST (no auto-retry); the retry then carries the same `requestId`. Covered in `failedCartCheckoutRetriesWithTheSameRequestId`.
- Grep gates: old "1-50" copy text 0 occurrences; "Retry page count", "Return books and settle", `"library"` once each; `!!` count 4 (unchanged).
- `graphify update .` run.

## Deviations from Plan

None - plan executed as written. Small notes: `DashboardListsRepository.kt` needed an import for `FineObligationDto` (compile fix, same task); `CatalogRepository.kt` and new test file are LF in the working tree (git warns about CRLF normalization only).

## Not verified

- No device or emulator run: the new cart row (ISBN, shelf, View details), fine breakdown row, Adviser line, copies hint, Retry page count button and DOCX note are compile-checked only, not seen on screen in light/dark or at large font.
- Not run against production: the server replay behaviour for a repeated `requestId` (and 409 `REQUEST_KEY_REUSED`) is taken from the audited origin/main source, not exercised live.
- Preview scaffold (`ScreenPreviews`) was not re-rendered.
- The DOCX conversion note and large-job note have unit tests for the text rules only; the screen placement is untested.

## Known Stubs

None.

## Threat Flags

None. No new endpoints or trust boundaries; the notification allowlist gained one fixed entry (T-261117-07).

## Self-Check: PASSED

- WebParitySmallGapsTest.kt exists; commits d693e9d, e986010, ad924e4 are ancestors of HEAD.
