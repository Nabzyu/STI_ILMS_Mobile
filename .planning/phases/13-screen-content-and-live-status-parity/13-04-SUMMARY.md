---
phase: 13-screen-content-and-live-status-parity
plan: 04
subsystem: book-detail-and-catalog
tags: [android, compose, catalog, book-detail, availability, web-parity]

requires:
  - phase: 13-01
    provides: StatusTone chips, ElmsBannerTone.Warning, ElmsLoadingBlock
  - phase: 13-02
    provides: LiveRefresh, rememberLibraryOpenStatus
provides:
  - data/BookAvailability.kt bookAvailabilityMessage and bookAvailabilityTone (ports of the web's BookAvailabilityInfo and BookOverview tone)
  - Book overview mapping of currentConditionStatus, borrowed and reserved counts and individual copies
  - Public catalog record GET api/public/catalog/titles/{id} (publicTitle) and CatalogDetails model with catalogCopyLocation, catalogEditionLine, catalogFileUrl
  - BookOverviewSections.kt (BookOverviewHeader, BookMetadataGrid, BookAvailabilitySummary, IndividualCopiesSection)
  - CatalogDetailsPanel.kt (Catalog information & digital books)
  - Book detail in the web's order and words, re-read every 30 s in the foreground
  - Catalog closed-library message and Borrow/Reserve disabled while closed
affects: [13-05, 13-06, 13-07, 13-08]

requirements-completed: [UIX-02, UIX-06]

actuals:
  tokens: 9700
  tasks: 3
  commits: 3
plan_head_before: 6cbd0f95c62ef388fadc11ce68b4e0db5fa995d4
plan_head_after: d53a3c22c1d6092e28061b2c9c3c1519c2c9746b

tech-stack:
  added: []
  patterns:
    - "Detail screens that must show the server's fresh record keep it in screen state and poll with LiveRefresh; the list copy is only the first paint"
    - "Preview hooks (previewBook, previewDetails) skip the network read so an emulator preview never talks to production"

key-files:
  created:
    - app/src/main/java/data/BookAvailability.kt
    - app/src/main/java/dashboard/catalog/BookOverviewSections.kt
    - app/src/main/java/dashboard/catalog/CatalogDetailsPanel.kt
    - app/src/test/java/com/example/stismartlib/BookAvailabilityTest.kt
  modified:
    - app/src/main/java/network/dto/LibraryDtos.kt
    - app/src/main/java/network/LibraryApi.kt
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/data/CatalogRepository.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/dashboard/catalog/BookDetailScreen.kt
    - app/src/main/java/dashboard/catalog/BookCatalogScreen.kt
    - app/src/main/java/ui/preview/ParityPreviews.kt

key-decisions:
  - "Book detail always reads GET api/v1/catalog/books/{id} (fetchBookOverview); the cached list copy paints first but its stock message is hidden until the overview arrives, because a list copy has no borrowed or reserved counts"
  - "The public title reply is an ApiEnvelope (the web's enhancedRequest reads success and data), so publicTitle returns Response<ApiEnvelope<PublicTitleDto>>"
  - "Digital file links are built by catalogFileUrl from the configured base and a positive id only (T-13-09)"
  - "The server's dash placeholder for blank publisher and shelf shows as Not recorded, and the shelf falls back to the call number as the web does"

duration: about 45min
completed: 2026-12-10
status: complete

coverage:
  - deliverable: "Book detail availability chip, metadata cells, stock line and message in the web's words (UIX-02)"
    human_judgment: false
    verification:
      - {kind: test, ref: "BookAvailabilityTest#messagesFollowTheWeb, tonesFollowTheWeb, overviewMapsTheExtraFields, overviewAlwaysAsksTheServer, badIdsSendNothing", status: pass}
  - deliverable: "Catalog details panel, individual copies and digital file links (UIX-02)"
    human_judgment: false
    verification:
      - {kind: test, ref: "BookAvailabilityTest#publicRecordMaps, copyLocationLine, editionLine, fileLinksUseOnlyTheConfiguredBaseAndAPositiveId, badDetailIdsSendNothing", status: pass}
  - deliverable: "Closed-library message on the catalog and disabled Borrow/Reserve on book detail (UIX-06)"
    human_judgment: true
    rationale: "Compose wiring with no unit test; checked by source grep and the emulator preview (Schedule borrowing and Borrow book rendered disabled with the seeded closed schedule), not by a closed-to-open run against the real app"
---

# Phase 13 Plan 04: Book detail and catalog parity Summary

Book detail now reads the server's full record every 30 s in the foreground and shows the web's availability chip, metadata cells, stock message, individual copies and "Catalog information & digital books" panel, and the catalog and book detail follow the web's closed-library rules.

## Tasks and commits

| Task | Commit | What |
|------|--------|------|
| 1 (tracer) | fd02d10 | Overview DTO/model gain condition, borrowed, reserved and copies; `fetchBookOverview`; `bookAvailabilityMessage`/`bookAvailabilityTone`; header and metadata grid; 30 s `LiveRefresh` |
| 2 | 4add1c9 | Public title GET and `CatalogDetails`; `CatalogDetailsPanel`; `IndividualCopiesSection`; availability summary card; "View location", "Borrow book", "In borrow cart", "Reserve book" words |
| 3 | d53a3c2 | Catalog closed banner; Borrow/Reserve disabled while closed; light and dark book detail previews; panel heading sizes fixed after the emulator pass |

The tracer gate ran the same automated verify again after Task 1 (BookAvailabilityTest 5, CartFlowTest 5, BorrowingScheduleContractTest 20, assembleDebug) and passed before expansion.

## Tests

Baseline after 13-03 was 534 per variant. Now 544 per variant (debug and release), 0 failures. BookAvailabilityTest adds 10: five for Task 1 and five for Task 2.

## Emulator pass (no sign-in, build/uishots/13-04/)

| File | Showed |
|------|--------|
| BookDetailParityPreview.png | Light: "Book overview / Complete catalog record", Computing and Available chips, title and author, View location, availability card "1 / 2 copies", seven metadata cells with "1 of 2 copies", start of the catalog panel |
| BookDetailParityPreview-panel.png | Light: Digital files link, Schedule borrowing disabled with "Library is currently closed", Individual copies with Available and Borrowed chips |
| BookDetailParityDarkPreview.png | Dark: same top section; chips, cells and borders legible |
| BookDetailParityDarkPreview-panel.png | Dark: Edition and pages "1st · 464 pages", programs, synopsis, Physical copies with "A-1, Column 2, Row 3 · Available", Digital files, Individual copies |
| BookDetailParityDarkPreview-lower.png | Dark: both copy blocks, Generate APA reference, shelf line, Borrow book disabled (seeded schedule is closed), View book cart |

Device reset: `pm clear com.example.stismartlib` printed Success and the emulator was killed. `graphify update .` ran after the last code change.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Panel and copies headings rendered at the theme's large default size**
- **Found during:** Task 3 emulator pass
- **Issue:** "Physical copies", "Digital files" and "Individual copies" had no font size and drew far larger than the card title; the download link was dark blue on dark navy in dark mode
- **Fix:** Explicit 14 sp and 16 sp sizes; the link uses the surface text colour with an underline, as the web's link is underlined
- **Files modified:** CatalogDetailsPanel.kt, BookOverviewSections.kt (committed with Task 3, so Task 3 touches five paths, not the three the plan lists)
- **Commit:** d53a3c2

**2. [Rule 1 - Bug] Reserve click swallowed coroutine cancellation**
- **Found during:** Task 2
- **Issue:** The reserve handler caught `Exception` after `ApiException`, which also catches `CancellationException`, against the project rule
- **Fix:** One catch that rethrows `CancellationException`, plus a `reserving` flag that drives the web's "Please wait…" label
- **Files modified:** BookDetailScreen.kt
- **Commit:** 4add1c9

**Total deviations:** 2 auto-fixed (2 Rule 1). **Impact:** none on scope.

## Notes and caveats

- Tests were written before the implementation in the same working session, but the failing run was not captured separately: the data layer went in as one step, so no red run was recorded. The tests do exercise real mapping and routing through routedLibraryApi.
- The production catalog and public title endpoints were not called by any step; the public reply wrapper was taken from the web's `enhancedRequest` (envelope with success and data). If production returns a bare object, `ApiClient.unwrap` will fail and the panel will show "Catalog information could not be loaded." instead of crashing.
- Book detail's Schedule borrowing logic is unchanged but now sits in its own list item after the catalog panel, as the plan's order asks.
- The citation dialog still uses the app's APA dialog; its words move in 13-05.
- BookDetailScreen gained `previewBook` and `previewDetails` parameters; with `previewBook` set it makes no network read.
- Pre-existing `LocalClipboardManager` deprecation warning in BookDetailScreen was left alone (out of scope).

## Known Stubs

None. Preview-only seeds in ParityPreviews.kt are synthetic by design.

## Threat Flags

None beyond the plan's register: T-13-08 (Bearer header on the public GET) is accepted as planned, T-13-09 is mitigated by `catalogFileUrl`, T-13-10 by account-keyed `LiveRefresh` and details `LaunchedEffect` with ids validated before any request.

## Next plan readiness

13-05 can rely on `Book.copies`, `fetchBookOverview` and the new button words ("Borrow book", "In borrow cart", "Reserve book"); the Toast words on those buttons are still the old ones and move to the web's cart-policy messages there.

## Self-Check: PASSED

- Created files exist: BookAvailability.kt, BookOverviewSections.kt, CatalogDetailsPanel.kt, BookAvailabilityTest.kt
- Commits fd02d10, 4add1c9, d53a3c2 are ancestors of HEAD
- Acceptance greps: 'All copies are currently borrowed.' 1, 'Complete catalog record' 1, 'LiveRefresh(' 1 in BookDetailScreen, 'ScheduleBorrowingSection(' 2 (unchanged), 'api/public/catalog/titles' 1, 'Each copy keeps its own shelf assignment.' 1, old action words 0, closed message present, dark preview present
