---
title: Web system vs mobile app
tags: [comparison, api, gaps]
---

# Web system vs mobile app

Back to [index](README.md). Related: [Networking and API](networking-and-api.md), [Authentication and session](authentication-and-session.md), [Known gaps](known-gaps.md).

Compares this app with the web system it talks to, **JohnBazty/StiOrmocLibrary** (Express + TypeScript API in `apps/api`, React web app in `apps/web`, Supabase Postgres), at commit `75b4032` (2026-11-12). The comparison comes from reading the server code.

**Update 2026-11-12:** sections 4 and 5 were re-checked against web commit `2dacbde` (only a cron timezone fix since `75b4032`, no route changes) and app branch `feat/october-features` @ `82e18b5`, which holds PR #1 plus the October feature work and is not merged to `main` yet. On the live server, all 12 auth routes the app calls answer (none 404), and activation is open. The sign-in steps that need a real account were not tested.

Server references are paths in the web repo; mobile references are in this repo.

## Verdict

The mobile app was written against an older version of the server's `/api/v1` contract. Most data endpoints still match field for field, but the **sign-in and registration flows have moved on**, and those breaks block the app before any data screen loads.

## 1. Blockers — the app cannot get past sign-in

> **Status (branch `claude/fix-sign-in-flow`):** items marked ✅ (B1, B2, B4, M1, M2, M4) are fixed in the app. B5 (⏸) is deliberately not shipped: librarian and desk-staff accounts use the website for now, and the full support is kept on branch `archive/desk-staff-support`. The rows below still describe the original problem; [Authentication and session](authentication-and-session.md) describes the new behaviour. None of it has been tested against the live server yet. B3 and M5 are fixed on branch `feat/activate-account` (roster "Activate account" flow). M3 is now handled as a normal sign-out; M6–M8 are unchanged.

| # | Server now | Mobile does | Effect |
|---|---|---|---|
| B1 ✅ | **Students and faculty always get an emailed 6-digit login code.** `POST /api/v1/auth/login` returns `{ otpRequired, challengeId, emailHint, expiresIn: 600, resendAfter: 60 }` with **no token**. The token comes from `POST /api/v1/auth/login/verify` with `{ challenge_id, code }` (`apps/api/src/modules/auth/login-security.service.ts` lines 152–178, `jwt-auth.routes.ts` line 132). | Expects `data.token` straight from `/login`; throws "The server returned an invalid access token." (`data/LibraryRepository.kt` `authenticatePortal`). | **No student or faculty can sign in.** Their code email is still sent each attempt. |
| B2 ✅ | **Sessions expire after 10 minutes without activity.** Every `/api/v1` request checks `library_login_sessions.last_activity_at` (`jwt-auth.middleware.ts` lines 57–65). Only `POST /api/v1/auth/activity` refreshes it, and it returns a renewed token. The web app calls it from `apps/web/src/features/auth/SessionActivity.tsx`. | Never calls `/auth/activity`. | Even with B1 fixed, every request fails with `401 SESSION_EXPIRED` 10 minutes after login. The app doesn't clear its session for that code, so it keeps failing until the user restarts. |
| B3 ✅ | **The old registration endpoint is retired.** `POST /api/v1/auth/register` always returns `410 REGISTRATION_FLOW_REPLACED` (`jwt-auth.routes.ts` line 119). Signup now goes through roster registration: `GET /auth/roster-registration`, then `POST /auth/roster-registration/{begin,verify,complete}`. | `RegisterScreen` posts to `/auth/register`. | Registration always fails. |
| B4 ✅ | **School IDs are 3–50 letters, digits, `.`, `_` or `-`** (`account-auth.validation.ts` line 7). The combined Librarian/Admin login is `ADMIN-PORTAL-001` (web `README.MD`). | Login and register screens require **exactly 11 digits**. | **The librarian cannot sign in from the app.** The form rejects the ID before sending it. |
| B5 ⏸ | Staff-portal roles are `Admin`, `Librarian` and **`Staff`** (`jwt-auth.service.ts` line 15). | The app signs in only through the `user` portal, which refuses `Staff`; the app also refuses any role other than Student or Faculty (`UserType.fromAllowedRole`). | Desk staff accounts cannot sign in. |

## 2. Contract mismatches that cause wrong behaviour

| # | Topic | Server | Mobile | Effect |
|---|---|---|---|---|
| M1 ✅ | Lockout code | Wrong passwords → `401 INVALID_CREDENTIALS` ("Wrong credentials." plus remaining-attempt count). After 8 in 10 minutes → `429 LOGIN_PAUSED`. Also `LOGIN_CODE_WAIT`, `LOGIN_EMAIL_MISSING`, `LOGIN_CHANGED` (`login-security.service.ts`). | Knows `TOO_MANY_LOGIN_ATTEMPTS` only. | Lockout messages are only shown when the server's own text passes the app's filter. The portal fallback doesn't treat `LOGIN_PAUSED` as final. |
| M2 ✅ | Attempt budget | Each failed portal check counts as a wrong attempt (role/portal mismatch also throws `INVALID_CREDENTIALS`, `jwt-auth.service.ts` line 94). | Tries the `user` portal, then the `staff` portal, on each sign-in. | One wrong password from the app uses **2 of the 8 attempts**. A librarian's first sign-in on a device also burns one. |
| M3 | Single session | Every successful login revokes the account's other sessions (`library_login_sessions … revoked_at=NOW()`, `login-security.service.ts` ~line 84). | Assumes its token stays valid. | Signing in on the web logs the phone out, and the reverse. The app sees `ACCOUNT_ACCESS_REVOKED` or `SESSION_EXPIRED`. |
| M4 ✅ | Session error codes | Also sends `SESSION_EXPIRED`, `SESSION_UPGRADE_REQUIRED`, `JWT_ROLE_FORBIDDEN`. | Clears the session only for `ACCOUNT_DEACTIVATED`, `ACCOUNT_ACCESS_REVOKED`, `JWT_REQUIRED`, `JWT_INVALID`. | Expired sessions aren't cleared. The user is stuck on error banners until relaunch. |
| M5 ✅ | School email domain | `@ormoc.sti.edu.ph` (`account-auth.validation.ts` line 8). | Register form requires `@stu.sti.edu.ph`. | Would block registration even after B3 is fixed. |
| M6 ✅ | Borrow limit | Set by the librarian's borrowing policy (`student_max_active_books`, `faculty_max_active_books`), counting active loans and requests. Sent as `meta.viewer { activeBookCount, bookLimit }` on `GET /api/v1/catalog/books` (not `cart-state`, which only lists active title ids). The server enforces it on submit with `422 STUDENT_BORROW_LIMIT_REACHED`. | Fixed on `feat/web-parity-gaps`: the cart limit comes from `meta.viewer` (`cartLimitFor`), falling back to students 2 / faculty unlimited before the catalog loads. Like the web, it caps the cart size; the cart header shows active books + requests against the limit. | — |
| M7 | Device origin check | With `LOGIN_DEVICES_ENABLED=true`, `/auth/login` rejects requests whose `Origin` / `Sec-Fetch-Site` isn't the website (`403 DEVICE_ORIGIN`). | Native app; sends neither header. | Probably fine today: a missing header passes. Worth confirming the deployed flag and keeping in mind if the check gets stricter. |
| M8 | Page size | Catalogue `limit` is capped at **100**, default 24 (`book-catalog.validation.ts` line 53). | Sends 50. | Fine now. No paging in the app (already in [Known gaps](known-gaps.md)). |

## 3. Data endpoints — these still line up

The app's other calls exist on the server with matching paths, methods and role guards (`apps/api/src/app.js` lines 101–155). The response field names the app reads are present in the server code (e.g. print requests use `request_id`, `file_name`, `job_status`, `calculated_cost`):

`GET /auth/me` · `GET /catalog/books` · `GET /catalog/books/{id}` · `POST /catalog/books/{id}/reservations` · `GET /catalog/research` · `GET /borrowing/history` · `POST /borrow/submit-request` · `GET /reservations` · `PUT /reservations/{id}/cancel` · `GET /fines/me` · `GET /notifications` · `GET /printing/requests` · `GET /attendance/pass` · `GET /attendance/pass.png`

The field match was checked by name only, not against a recorded live response.

## 4. Features the server supports but the app lacks

State on `feat/october-features` @ `82e18b5`. The October work closed most of the earlier list: printing submit (quote, multipart upload, cancel, receipts with PDF), server read-state and delete for notifications, server clearance (`/clearance/me`, lost-book report), `/dashboard` summary (occupancy, announcements), My Books, `cart-state`, `reservations/request`, fines receipts with PDF, profile and avatar, floor plan and book location, and password recovery. The return-request screen was removed.

Closed on branch `feat/web-parity-gaps` (2026-11-12): the borrowing-policy cart limit (M6), server categories (`GET /catalog/categories` with `category_id` filtering on the server), book and research detail by id (`GET /catalog/books/{id}`, `GET /catalog/research/{id}` when the item is not loaded), print invoice PDF (`GET /printing/requests/{id}/invoice/pdf`), and in-library use history (`GET /borrowing/in-library`, shown under borrowing history). All four new endpoints answer `401` without a token on the live server, so they are deployed.

Still missing:

| Server has | Web uses it in | App today | Note |
|---|---|---|---|
| Full librarian/staff API under `/api/v1/admin/*` | ~35 librarian, staff and admin routes | Staff home placeholders | Out of the first release (web team decision below). |

## 5. Screen coverage side by side

Web routes come from `apps/web/src/App.tsx` (student and faculty portals are almost identical; printing is available to students and faculty in both). Mobile column is `feat/web-parity-gaps` after Phase 13 (2026-12).

| Web (student / faculty) | Mobile |
|---|---|
| dashboard | the web's full `/dashboard` payload for students and faculty alike: header and subtitle, KPI strip, recommendations with the borrow guards, current loan, book request, print service, recent borrowing, latest update, QR pass, live campus status (occupancy, hours, next closure), clearance status and announcement. Refreshes every 5 s while the app is in the foreground. |
| catalog, library | book catalogue with list/grid and Load more; detail in the web's order and words (availability chip, metadata cells, stock message, individual copies, catalog information and digital books), re-read every 30 s; Borrow and Reserve disabled while the library is closed |
| research | research catalogue with list/grid and Load more; detail with the web's words and APA citation from the web's builders |
| cart | book cart, limit from the borrowing policy (students 2, faculty none), the web's already-active dialog and closed, balance and unavailable banners, checkout blocked while any applies |
| borrowing | borrowing history with Load more |
| my-books | My Books |
| reservations | reservations (request, cancel) |
| attendance | QR attendance (drawer item for students and faculty): the web's words, closed-library notice, pass refreshed every 30 s while the screen is open |
| printing (students and faculty) | printing: quote, upload, cancel, history, invoices and receipts with PDF; the drawer item shows for faculty too |
| fines | fines with the server's summary, the web's row fields and words, How to pay notice, other service charges, receipts with PDF; refreshed every 30 s |
| clearance | clearance from `/clearance/me`, deadline, lost-book report |
| notifications | notifications with the web's header, Inbox, icons, priority chip, unread dot and dialogs; mark read, mark all read, delete, 12-hour library hours and closures; refreshed every 30 s |
| profile | My profile with avatar |
| floor-plan | floor plan and book location |
| library-schedule | Library schedule screen (drawer item): weekly hours and closures in 12-hour time, refreshed every 30 s, with a view-only banner on every dashboard screen while the library is closed |
| in-library history (part of borrowing) | "My in-library use" under borrowing history |
| forgot-password, register | forgot password by email link, change password, Activate account (roster) |
| librarian / staff / admin portals (~35 routes) | staff home placeholder |

## Suggested order (for discussion)

1. ✅ **Sign-in:** add the emailed-code step (B1), keep the session alive or re-login on `SESSION_EXPIRED` (B2, M4), relax the ID rule (B4), map `Staff` (B5), and handle `LOGIN_PAUSED` without double-counting attempts (M1, M2). Nothing else is testable until this works.
2. ✅ **Registration:** move to roster registration with the `@ormoc.sti.edu.ph` domain (B3, M5), or hand users to the website.
3. ✅ **Portal parity** (October work): printing, notifications, clearance, dashboard, My Books, profile, floor plan. Merge `feat/october-features` to `main`.
4. ✅ **Remaining gaps:** borrowing-policy cart limit (M6), server categories, detail by id, print invoices, in-library history (branch `feat/web-parity-gaps`).
5. **Live test** with a real student and faculty account: sign-in code, idle expiry, single session (M3), and the October screens.

## Web team decisions (2026-11-12)

- **Native use of `/auth/login/verify` and `/auth/activity`:** allowed. The server routes get a comment saying the Android app depends on them.
- **`LOGIN_DEVICES_ENABLED`:** production has it on (`GET /api/v1/auth/device` answered `enabled: true`, 2026-11-14). The app revokes its own session on sign-out through `/auth/device/logout`.
  - The app completes the device switch with the web's prompt (Phase 12); the browser device cookie is still a web-only detail.
- **Bare 401s from `/auth/activity`:** will carry `SESSION_EXPIRED` (and `SESSION_UPGRADE_REQUIRED` for the no-session-id case). The app works with or without the codes.
- **Separate code for wrong-portal sign-in:** no, leave as is. The server answers `INVALID_CREDENTIALS` and counts the attempt; the app relies on the remembered portal and the librarian switch.
- **Librarians and library staff:** not in the first app release (the staff side of the app is placeholders). Librarian sign-in is parked on `archive/librarian-sign-in`, desk staff on `archive/desk-staff-support`.
- **Stay signed in on the phone:** to be a server refresh token for students and faculty only (design pending).
