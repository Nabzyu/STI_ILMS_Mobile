---
phase: quick-261117-r8w
plan: 01
subsystem: ui
tags: [coil, covers, catalog, borrowing]
requires: []
provides:
  - "coverImageUrl(path, baseUrl) https/site-relative allowlist"
  - "Book.coverImageUrl and BorrowingItemDto.coverImagePath"
  - "BookCoverPlaceholder imageUrl parameter (Coil AsyncImage over the initials)"
key-files:
  created:
    - app/src/test/java/com/example/stismartlib/CoverImageUrlTest.kt
  modified:
    - app/src/main/java/network/ApiConfig.kt
    - app/src/main/java/network/dto/LibraryDtos.kt
    - app/src/main/java/data/models/LibraryModels.kt
    - app/src/main/java/data/CatalogRepository.kt
    - app/src/main/java/data/DashboardListsRepository.kt
    - app/src/main/java/dashboard/components/DashboardComponents.kt
    - app/src/main/java/dashboard/components/CatalogViewToggle.kt
    - app/src/main/java/dashboard/catalog/BookCatalogScreen.kt
    - app/src/main/java/dashboard/catalog/BookDetailScreen.kt
    - app/src/main/java/dashboard/catalog/BookCartScreen.kt
    - app/src/main/java/dashboard/borrow/BorrowProcessScreen.kt
    - app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt
    - app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt
decisions:
  - "Default Coil loader, no app OkHttp client, so the bearer token never reaches image hosts"
metrics:
  tasks: 3
  tests: "304 per variant (298 baseline + 6 new), debug and release, 0 failures"
status: complete
actuals:
  tokens: 6000
  tasks: 3
  commits: 3
plan_head_before: 709a72af5e8f35a7a5ede0d58bbb0e75c4786d8c
plan_head_after: 5520f68bdea210c87601cab62a59f207b3e9a645
completed: 2026-11-17
---

# Quick 261117-r8w: Real book cover images Summary

Book covers now load from the server's `coverImagePath` in the catalog list and grid, book detail, cart, borrow process, borrowing history and the overview (active loans and recommended), with the coloured initials kept underneath while loading, on error and when a title has no cover.

## Commits

- c6e0f47: URL helper, `Book.coverImageUrl`, catalog mapping, `BookCoverPlaceholder(imageUrl)`, catalog screen
- ad037b0: grid tile, book detail, cart, borrow process
- 5520f68: history DTO field and mapping, history screen, overview

## Behavior

- `coverImageUrl` keeps `https://` URLs as is and resolves a single-slash site-relative path against `ApiConfig.baseUrl`. `http://`, `//host`, `javascript:`, `data:`, `ftp:`, bare relative paths and blanks give no URL.
- `AsyncImage` uses Coil's default loader (no custom `ImageLoader`), so no Authorization header is sent.
- `ResearchDetailScreen` is unchanged (research has no cover).

## Tests

`CoverImageUrlTest` adds 6 cases: blank, https passthrough, relative resolution, rejected values, catalog mapping and history mapping. Full `:app:testDebugUnitTest :app:testReleaseUnitTest`: 304 tests per variant, 0 failures.

## Deviations from Plan

None. The history mapping test was added in Task 3 rather than Task 1 so each commit stays green.

## Not verified

Emulator visual check is left to the orchestrator. `graphify update .` was run.

## Self-Check: PASSED

## Orchestrator checks

- Production (2026-11-17): 16 of 64 titles have covers (12 `/api/assets/covers/`, 4 Supabase https); both serve 200 image/jpeg without auth.
- Emulator Pixel_5, signed in with the test account: real covers render in the catalog list and book detail in light and dark; a title without a cover keeps the initials. Signed out and app data cleared after.
