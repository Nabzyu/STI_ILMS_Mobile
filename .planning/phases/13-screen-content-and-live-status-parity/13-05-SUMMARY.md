---
phase: 13-screen-content-and-live-status-parity
plan: 05
subsystem: citations-research-cart-policy
tags: [android, compose, citation, research, cart, web-parity]

requires:
  - phase: 13-02
    provides: rememberLibraryOpenStatus
  - phase: 13-04
    provides: Book.copies, fetchBookOverview, Borrow book / In borrow cart words
  - phase: 14
    provides: cartOutstandingBalance, loadCartState, cart-state sync
provides:
  - data/Citation.kt buildApaResearchReference and buildApaBookReference (ports of research-citation.ts and book-citation.ts)
  - data/CartPolicyMessages.kt cartAddMessage, titleAlreadyActiveMessage, titlesAlreadyActiveMessage, cartOutstandingBalanceMessage, CART_UNAVAILABLE_MESSAGE
  - Research.department (raw server department)
  - syncCartWithServer() returns the dropped titles
  - Cart "You already have this book" dialog and the closed, balance and unavailable banners
affects: [13-06, 13-07, 13-08]

requirements-completed: [UIX-05, UIX-06]

actuals:
  tokens: 14000
  tasks: 3
  commits: 3
plan_head_before: 4d85fa7d593eb6c59ef82efd2a7f21766c255e8b
plan_head_after: 2852f4792de566b7aa3c8df1766cefee007cdcad

tech-stack:
  added: []
  patterns:
    - "Web message builders are pure top-level functions in data/ with one test class quoting the web's strings"
    - "DetailFallback takes optional loading and failure words so a detail screen can use the web's states without a new component"

key-files:
  created:
    - app/src/main/java/data/Citation.kt
    - app/src/main/java/data/CartPolicyMessages.kt
    - app/src/test/java/com/example/stismartlib/CitationTest.kt
    - app/src/test/java/com/example/stismartlib/CartPolicyMessagesTest.kt
  modified:
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/data/CatalogRepository.kt
    - app/src/main/java/data/LibraryRepository.kt
    - app/src/main/java/components/DetailLoad.kt
    - app/src/main/java/dashboard/catalog/BookCartScreen.kt
    - app/src/main/java/dashboard/catalog/BookDetailScreen.kt
    - app/src/main/java/dashboard/research/ResearchDetailScreen.kt
    - app/src/main/java/dashboard/research/ResearchCatalogScreen.kt
    - app/src/main/java/dashboard/DashboardScreen.kt
    - app/src/main/java/ui/preview/ParityPreviews.kt
    - app/src/main/java/ui/preview/ScreenPreviews.kt
    - app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt

key-decisions:
  - "The research reference keeps the web's asterisks around the title, as the web's plain-text copy does"
  - "RESEARCH_VIEW_ONLY is not ported: the app has no way to add research to the cart, so it could never show"
  - "The cart's sync call already reads cart-state and refreshes the balance, so the screen does not call loadCartState() a second time on open"
  - "The 'Reserve unavailable books' button stays (secondary) beside a disabled Borrow books when a book is unavailable, so the existing reserve guidance is not lost"

duration: about 40min
completed: 2026-12-10
status: complete

coverage:
  - deliverable: "Research and book citations match the web's builders (UIX-05)"
    human_judgment: false
    verification:
      - {kind: test, ref: "CitationTest#researchVectorMatchesTheWeb, bookVectorMatchesTheWeb, blankAuthorIsUnknown, missingYearIsNd, noDoubledPeriod, blankPublisherIsDropped, authorWithoutEndMarkGetsAPeriod", status: pass}
  - deliverable: "Cart-add messages, already-active text, balance and unavailable messages in the web's words (UIX-06)"
    human_judgment: false
    verification:
      - {kind: test, ref: "CartPolicyMessagesTest#alreadyInCart, limitReached, successHasNoMessage, oneActiveTitle, severalActiveTitles, noActiveTitlesHasNoMessage, balanceMessage, unavailableWarningIsTheWebsText", status: pass}
  - deliverable: "Sync returns the dropped titles and the cart keeps the rest"
    human_judgment: false
    verification:
      - {kind: test, ref: "CartPolicyMessagesTest#syncReturnsTheDroppedTitles; BorrowingScheduleContractTest#syncCartWithServerUpdatesOutstandingBalanceAndDropsActiveTitles", status: pass}
  - deliverable: "Research catalog and detail wording; cart dialog, banners and checkout gating on screen (UIX-05, UIX-06)"
    human_judgment: true
    rationale: "Compose wiring with no unit test; checked by source grep and a clean assembleDebug, not by an emulator or device run in this plan"
---

# Phase 13 Plan 05: Citations, research words and cart policy Summary

Citations now use the web's `buildApaResearchReference` and `buildApaBookReference` output, research screens read as the web's pages, and the cart shows the web's already-active dialog, closed, balance and unavailable banners and blocks checkout while any applies.

## Tasks and commits

| Task | Commit | What |
|------|--------|------|
| 1 (tracer) | 0a2a3e6 | `Citation.kt` with the web's vectors; `Research.department`; both dialogs titled "APA 7th Edition reference", "Copy to clipboard", toast "Copied"; `apaCitation()` deleted |
| 2 | aedde55 | Research catalog header, "APA reference guide" card, loading, empty and error words; detail labels, "Not recorded" year, "View only" chip, load and failure states; research detail previews |
| 3 | 2852f47 | `CartPolicyMessages.kt`; `syncCartWithServer(): List<String>`; "You already have this book" dialog; closed, balance ("View fines") and unavailable banners; Borrow books disabled; book detail toasts; Dashboard wiring; cart dialog previews |

The tracer gate re-ran the Task 1 verify (CitationTest 7 tests, assembleDebug) before Tasks 2 and 3 and passed.

## Web words quoted (research, from ResearchCatalog.tsx and ResearchOverview.tsx)

- Header: "Research and thesis catalog"; description "Search undergraduate theses and capstone papers for in-library reference and APA citation."
- Guide: "APA reference guide" with "APA 7: Author. (Year). Title [Unpublished undergraduate thesis, Department]. STI College Ormoc." and "In-library reference only. Select any paper to read its abstract and generate an APA citation."
- Loading "Loading institutional research…"; empty "No research records found" with "Clear search" only when a search is active; error fallback "The repository could not be loaded."
- Detail: labels Department, Year ("Not recorded" when missing), Shelf location, Adviser, Abstract; chip "View only"; "Loading research details…"; failure title "Research details unavailable".

## Tests

Baseline after 13-04 was 544 per variant. Now 560 per variant (debug and release), 0 failures: CitationTest adds 7 and CartPolicyMessagesTest adds 9.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] The sync test lives in BorrowingScheduleContractTest, not CartFlowTest**
- **Found during:** Task 3
- **Issue:** The plan says to update CartFlowTest's sync assertions, but the only caller of `syncCartWithServer()` in tests is `BorrowingScheduleContractTest` (it asserted `1`, a count)
- **Fix:** Updated that assertion to `listOf("Active Loan Book")`; CartFlowTest needed no change
- **Files modified:** BorrowingScheduleContractTest.kt
- **Commit:** 2852f47

**2. [Rule 3 - Blocking] DetailLoad.kt edited though not in the plan's file list**
- **Found during:** Task 2
- **Issue:** `DetailFallback` showed a bare spinner and the generic error, so the web's "Loading research details…" and "Research details unavailable" had nowhere to go
- **Fix:** Two optional parameters (`loadingLabel`, `failedTitle`), defaulting to the old behaviour; book detail is unchanged
- **Files modified:** components/DetailLoad.kt
- **Commit:** aedde55

**3. [Plan wording] No second `loadCartState()` call on cart open**
- **Issue:** The plan asks the cart to refresh `loadCartState()` and also sync. `syncCartWithServer()` already reads cart-state and sets `cartOutstandingBalance`, so a second GET would return the same reply.
- **Fix:** Sync only; per-book `fetchBookOverview` runs after it
- **Commit:** 2852f47

**4. [Plan wording] The cart keeps a preview hook instead of dropping it**
- **Issue:** The plan removes `initialSyncNotice`. The dialog preview needs a way to open without a server, so `initialHeldTitles: List<String>` replaces it (same idea, new type). The two old BookCartSyncNotice previews were deleted from ScreenPreviews.kt and replaced by light and dark `BookCartActiveDialogParityPreview` in ParityPreviews.kt.
- **Commit:** 2852f47

**5. [Process] Tracer RED run not captured**
- The implementation file was written in the same step as the test file, so no separate failing run was recorded. One of the seven tests then failed on my own wrong expectation (not the builder) and was corrected; the vectors from the web's tests passed first time.

**Total deviations:** 2 Rule 3, 3 plan-wording notes. **Impact:** none on scope.

## Notes and caveats

- Not verified on an emulator or device: the cart dialog, banners and research screens compile and their previews exist, but no screenshot pass was run in this plan.
- DashboardScreen.kt is exactly 800 lines (the soft ceiling the acceptance check allows). Any further wiring there should move to a helper file.
- The cart refreshes each book's overview once on open (one GET per cart book, at most two for students). A failed read leaves the book as the cart had it.
- `Research.department` is the raw server value; an empty one gives an empty department in the thesis reference, as the web's builder does.
- Commit trailer uses the plan's "Claude Opus 5.5" line, matching earlier plans in this phase.
- `allCartItemsAvailable()` on the repository is now unused by the cart screen; left in place (out of scope).
- Pre-existing `LocalClipboardManager` deprecation warning left alone.

## Known Stubs

None.

## Threat Flags

None beyond the plan's register: T-13-11 (citation text is public catalog metadata, copied on tap) and T-13-12 (client cart checks are advisory, the server enforces) are accepted as planned.

## Next plan readiness

13-06 and later can use `cartAddMessage`, `titlesAlreadyActiveMessage`, `CART_UNAVAILABLE_MESSAGE` and `DetailFallback(loadingLabel, failedTitle)`. `syncCartWithServer()` now returns `List<String>`; any new caller must use the list.

## Self-Check: PASSED

- Created files exist: Citation.kt, CartPolicyMessages.kt, CitationTest.kt, CartPolicyMessagesTest.kt
- Commits 0a2a3e6, aedde55, 2852f47 are ancestors of HEAD
- Acceptance greps: `apaCitation` 0, 'APA Citation' 0, 'APA reference guide' present, 'You already have this book' present, 'Removed books already requested' 0, 'Book is already in cart' 0, `fun syncCartWithServer(): List<String>` 1, DashboardScreen.kt 800 lines
