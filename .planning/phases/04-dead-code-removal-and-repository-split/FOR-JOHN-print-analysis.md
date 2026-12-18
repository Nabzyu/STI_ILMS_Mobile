# Printing is broken in production: please deploy PR #49

Hi John. Short version of PR #49 (`fix/print-analysis-errors`), opened ready for review: https://github.com/JohnBazty/StiOrmocLibrary/pull/49

## The problem

Every print quote on production fails. The server answers:

> 422 `PRINT_ANALYSIS_UNAVAILABLE`: "The document could not be fully analyzed. Try a smaller PDF or contact the library."

- It happens for a normal 31 KB one-page PDF, not just big or unusual files.
- It fails in about 0.7 s, so it is not the 25-second timeout.
- Because the quote fails, nobody can submit a print request, from the app or most likely the website too.
- Found on 2026-11-29 while re-testing printing from the app with the test account. No print request was created.

## What I checked

- The printing code is fine. The same PDF is analyzed correctly on my PC, both from the TypeScript source and from the compiled `dist` build that Vercel runs (`apps/api/dist/modules/printing/printing-page.worker.js`).
- So the cause is something in the Vercel runtime. My best guess: something the page-analysis worker loads at run time (pdf.js files, the `@napi-rs/canvas` native binary, or a file excluded by `excludeFiles` in `vercel.json`) is missing from the function bundle or fails to load there. The worker is started by file path, so Vercel's bundler cannot trace what it imports; only what `includeFiles` lists ships with it.
- It could not be diagnosed from the logs because the worker caught every error and posted only `{error:true}`, and the server turned every failure into the same silent 422.

## What PR #49 changes

3 files, no migration, no new dependency, no config change. Students see the same 422 message as before.

- `printing-page.worker.ts`: the failure message now carries the error name and message (max 300 characters, never document content).
- `printing-page-analysis.ts`: every failure path logs one line: `[Printing] Page analysis failed: <reason>`. That covers the worker's error, a worker crash, an early exit (with its exit code) and the timeout.
- `printing-page-analysis.test.ts` (new): a valid one-page PDF is analyzed; an unreadable PDF answers 422 and logs a short reason.

Tests: the new file passes 2/2 (the logging test failed before the change). Full `apps/api` suite 1235/1235, typecheck clean.

## What I need from you

1. Review and merge PR #49, then deploy.
2. Try one print quote with any normal PDF (app or website).
3. Open the Vercel function logs for that request and send me the line starting with `[Printing] Page analysis failed:`.

With that line I can write the real fix, most likely one line in `vercel.json` (`includeFiles` / `excludeFiles`) or a dependency, as a follow-up PR.

## Not related, but good to know

The server now accepts `payment_method` = Cash or Online on print requests (default Online). The mobile app does not send it yet and tells students "Cash payment at the library counter". I will add the choice to the app later; nothing is needed from you for that.

Thanks!
Ethan
