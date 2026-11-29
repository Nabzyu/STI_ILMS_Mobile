---
status: complete
phase: 04-dead-code-removal-and-repository-split
source: [04-VERIFICATION.md]
started: 2026-11-29T15:30:00+08:00
updated: 2026-11-29T07:40:59.083Z
---

## Current Test

[testing complete]

## Tests

### 1. Review the 18 smoke screenshots (build/uishots/04-smoke-*.png)
expected: Dashboard, catalog, book detail, cart, activity, printing quote and sign-out screens look the same as before the split, with no unexpected error banner.
result: pass — Ethan reviewed all 18 04-smoke-*.png screenshots on 2026-11-29: they look the same as before the split, no unexpected error banners.

### 2. Submit one print request and cancel it
expected: The request is created, appears in print history, and cancel works.
result: skipped
reason: Production server fault, not the app (checked 2026-11-29 on Pixel_5 with the dedicated test account, Ethan approved one submit). The quote step itself now fails: POST /api/v1/printing/quote answers 422 PRINT_ANALYSIS_UNAVAILABLE ("The document could not be fully analyzed") for a normal 31 KB one-page PDF printed by Edge, in about 0.7 s. That is raised in apps/api/src/modules/printing/printing-page-analysis.ts when the page-analysis worker thread errors or exits (not the 25 s timeout), so the worker most likely fails to load or crashes on Vercel (missing printing-page.worker bundle or its PDF library). No print request was created. The 2026-11-17 "request reference is invalid" error predates the 2026-11-20 server snapshot; the current submit contract (request_key UUID v4, analysis_id UUID, payment_method defaulting to Online) matches what the app sends, but cannot be proven until the quote works. Raised with John: PR JohnBazty/StiOrmocLibrary#49 (logs the real analysis failure; real fix after his deploy), note FOR-JOHN-print-analysis.md.

## Summary

total: 2
passed: 1
issues: 0
pending: 0
skipped: 1
blocked: 0

## Gaps

For John (server): printing quote broken in production (PRINT_ANALYSIS_UNAVAILABLE from the analysis worker). For the app backlog: the server now accepts payment_method Cash or Online (default Online); the app offers no choice and shows "Cash payment at the library counter".
