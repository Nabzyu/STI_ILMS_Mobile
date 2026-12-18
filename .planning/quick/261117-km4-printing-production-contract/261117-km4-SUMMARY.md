---
quick_id: 261117-km4
status: complete
date: 2026-11-17
commit: ed40eb1
---

# 261117-km4 summary: printing on the production contract

## Done

- Quote (`POST api/v1/printing/quote`) sends `service_kind=Print`, `page_count=1` and either the document or the
  cached `analysis_id` for the same file and paper size. Reply fields `analysis_id`, `settings_version`,
  `paper_brand_stock_id`, `pricing.monoRate/colorRate` and `needs_review` are kept as server strings.
- Each quote mints one `request_key` (UUID); a retried submit of that quote reuses it.
- Submit (`POST api/v1/printing/requests`) sends the web form's 14 fields and no file. `quoted_cost` uses the
  JavaScript number form ("12", not "12.0").
- Paper sizes and rates come from `GET api/v1/printing/pricing`; a size is offered only with both rates.
- Screen: Output chips add Automatic, the rate line shows under paper size, needs-review copy and button text,
  `PRINT_REVIEW_REQUIRED` drops the cached analysis and re-quotes. Success copy matches the web form.
- Tests: `PrintingContractTest` (7) covers the quote and submit bodies, request-key reuse and paper options.
  298 tests pass in debug and release.

## Found on device

- `FlowRow` compiled but crashed with `NoSuchMethodError` (resolved Compose foundation lacks the overload).
  Option chips now use a horizontally scrolling `Row`.

## Live check (2026-11-17, Pixel_5, test account, production)

- `GET printing/pricing` 200: server paper sizes listed (7123, A2, A3, A3+, A4, B3, ...), A4 selected, ₱2.00 / ₱5.00.
- Quote of a 1-page PDF, Monochrome A4: 1 page, ₱2.00 (1,788-byte request, 2.4 s).
- Switch to Colored: re-quote sent the cached `analysis_id` without the file (1,244-byte request, 290 ms), ₱5.00.
- Nothing submitted. Signed out (device logout 200), app data cleared, emulator stopped.

## Not verified

- Submit against production (needs Ethan's go-ahead; it creates a real request).
- Photocopy mode, document preview and the per-page bill breakdown are not built.
- Production lists a paper size named "7123", which looks like a stray admin entry on the server.
