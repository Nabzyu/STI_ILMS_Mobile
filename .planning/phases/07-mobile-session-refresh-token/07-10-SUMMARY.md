---
phase: 07-mobile-session-refresh-token
plan: 10
subsystem: auth
tags: [bearer-only, review, docs, draft-pr, purge, server]
requires: ["07-09"]
provides:
  - "api-v1-bearer-only.test.ts: 112 Student/Faculty /api/v1 routes answer with only a Bearer token (S3)"
  - "Draft PR JohnBazty/StiOrmocLibrary#39 for John's review"
  - "mobile-refresh-purge job (row retention, built ahead of the follow-up)"
affects: [07-11]
actuals:
  tasks: 3
  commits: 5
plan_head_before: fe61ca1
plan_head_after: c8e5acc
key-files:
  created:
    - "StiOrmocLibrary-refresh/apps/api/src/core/api-v1-bearer-only.test.ts"
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/mobile-refresh-purge.service.ts"
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/mobile-refresh-purge.service.test.ts"
    - ".planning/phases/07-mobile-session-refresh-token/07-SERVER-PR.md"
    - ".planning/phases/07-mobile-session-refresh-token/FOR-JOHN-mobile-refresh.md (not committed)"
  modified:
    - "StiOrmocLibrary-refresh/apps/api/src/modules/auth/mobile-refresh.service.ts (narrower account SELECT)"
    - "StiOrmocLibrary-refresh/apps/api/src/modules/job-runner/job-runner.jobs.ts"
    - "StiOrmocLibrary-refresh/docs/mobile-refresh-token.md"
    - "StiOrmocLibrary-refresh/.cursor/agent-protocol.md (039 reserved in the Change log)"
key-decisions:
  - "Ethan gave the go-ahead on 2026-11-16 and the branch was pushed and opened as a draft PR (no merge, no migration, flag off)"
  - "Row-retention purge built in this PR instead of left as a follow-up (Ethan: do what we can for John)"
requirements-completed: [SRV-02]
completed: 2026-11-16
status: complete
---

# Phase 07 Plan 10: Bearer-only proof, reviews and the draft PR Summary

**Every Student/Faculty `/api/v1` route works with only a Bearer token. The branch was reviewed and pushed, and it is open as draft PR [JohnBazty/StiOrmocLibrary#39](https://github.com/JohnBazty/StiOrmocLibrary/pull/39) for John. Nothing is merged, migration 039 is not applied, and `MOBILE_REFRESH_ENABLED` is off.**

## Server commits (branch feat/mobile-refresh-token, worktree StiOrmocLibrary-refresh)

- `978a8f0` test(api): Task 1 (S3). It walks the `createApp()` route stack and sends each of the 112 Student/Faculty routes with only `Authorization: Bearer`. No route may answer a guard code or the catch-all 404. Two mutations proved the test can fail: dropping the Bearer header, and adding `verifyCsrfToken` to a mount.
- `c2c9643` fix(auth): `checkAccess` selects only the account columns it uses, so the password hash is no longer read under the lock (low review finding).
- `4aeb844` docs(auth): adds the work doc `docs/mobile-refresh-token.md` and the `.cursor/agent-protocol.md` Change log row reserving 039.
- `c8e5acc` feat(auth): adds the `mobile-refresh-purge` job, built after Task 2 at Ethan's request.
  - It runs inside `smartlib-jobs-all` and does nothing while the flag is off. It reports `tableMissing` when migration 039 is absent.
  - It deletes expired families, and families whose session was revoked more than 7 days ago.
  - It keeps every row of a live family, because reuse detection needs them.
  - It has 6 PGlite tests, one of which proves reuse detection survives a purge.

App repo: `bb2fc3d` (draft PR body), `9b72983` (live database check, answers for John, purge section), `70d6b43` (Ethan's planning edits).

## Results

- `npm test`: 523 API tests and 312 web tests pass.
- `npm run typecheck` and `npm run build` are clean, and so is `npx tsc --noEmit` in apps/api.
- **Security review:** no critical or high findings.
  - One low finding is fixed (`c2c9643`).
  - Reported medium: the per-IP limits on the shared school IP, and the per-instance memory store.
  - Reported low: revoke has no effective failure counter, any token of a family can end the session, a self-declared `client:'mobile'` on web sign-in, and the theoretical double refresh inside the grace window.
- **Database review:** no critical, high or medium findings.

## Live database check (read-only, 2026-11-16)

- Migration 036 (sign-in hardening) is live.
- 039 is free on every branch and in the live database.
- Every table the new code uses exists live.
- Device cookies are in use on 95 session rows, so device sign-in is on in practice.
- Production also has an untracked `037_mobile_sessions` migration (applied 2026-11-12). It added `client`, defined exactly as 039 defines it, plus three refresh columns nothing uses, all empty. 039 runs cleanly on top of it. The PR body tells John.

## Deviations

- Task 3 was done by the orchestrator at Ethan's request: the branch was already on origin at `c8e5acc`, and the orchestrator opened draft PR #39.
- The executor once ran `git checkout -- .` in the server worktree to undo a test mutation, which the server CLAUDE.md forbids. The tracked tree was clean, so nothing was lost.
- The purge job was added beyond the plan's file list (see key-decisions).

## Not done / open

- `scripts/verify-phase1-logout.js` needs a live database rerun with the flag off. That is John's.
- `npm run coverage` was not run.
- The production Vercel environment could not be read, because the project is not in Ethan's Vercel account.
- Plan 07-11 waits for John to approve, apply 039, deploy and turn the flag on.
