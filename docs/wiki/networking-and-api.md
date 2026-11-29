---
title: Networking and API
tags: [network, api]
---

# Networking and API

Back to [index](README.md). Related: [Data layer](data-layer.md), [Error handling](error-handling.md).

## Base URL

`BuildConfig.API_BASE_URL`, set in `app/build.gradle.kts`. Release always uses the hardcoded production URL `https://sti-ormoc-smart-library.vercel.app/` (the hosted web app); nothing in `local.properties` can change it. Debug reads an optional `api.baseUrl` from the git-ignored `local.properties`; absent or blank means production. A value that does not start with `http://` or `https://`, or contains a quote or backslash, fails the Gradle configuration with a message naming `api.baseUrl`. `network/ApiConfig.kt` exposes the value through `normalizeBaseUrl`, which trims it and adds the trailing slash Retrofit needs. `ApiConfigTest` asserts the normalisation and, in release and in a debug build without an override, the production value.

To point a debug build at another server, add `api.baseUrl=http://10.0.2.2:3000` to `local.properties` and sync Gradle; remove the line to return to production. A debug override must be `https://` or one of the emulator/loopback hosts below, and a real student account must never be used against a non-production server. Release builds block all cleartext, with an explicit `localhost` and `127.0.0.1` rule for Android 17 (`res/xml/network_security_config.xml`). Debug builds use `app/src/debug/res/xml/network_security_config.xml`, which allows cleartext to the emulator host (`10.0.2.2`) and loopback (`localhost`, `127.0.0.1`) only.

## Client — `network/ApiClient.kt`

Singleton `object`, built lazily:
- **OkHttp** with 30 s connect/read/write timeouts.
- **Refresh interceptor** (`RefreshInterceptor`, an application interceptor). Chain order: `RefreshInterceptor`, then the auth interceptor, then the BASIC logger (debug only). It renews the access token through `POST /api/v1/auth/refresh` 60 seconds before it expires and once on a 401 `JWT_INVALID`, one refresh at a time. Sessions without a refresh token pass through untouched. See [Authentication and session](authentication-and-session.md#refresh-token-and-the-30-day-phone-session).
- **Auth interceptor:** adds `Accept: application/json` to every request and `Authorization: Bearer <token>` when a token exists — except for sign-in paths (`isAuthHandshakePath`: login, code verify/resend, device switch, refresh and refresh/revoke, password recovery, roster registration), where any `Authorization` header is removed.
- **Logging interceptor** at `BASIC` in debug builds only (method, URL, status, timing — no bodies or headers). Debug builds only; release registers no logging interceptor (`ApiClient.networkInterceptors`).
- **Retrofit** with the Gson converter. Gson uses default field naming, so response DTOs expect **camelCase** keys unless a field has `@SerializedName`; request bodies use explicit `snake_case` names.

## Response envelope

Every JSON endpoint returns

```json
{ "success": true, "message": "...", "code": "...", "data": { }, "details": { "errors": { "field": "msg" } }, "meta": { } }
```

(`network/dto/AuthDtos.kt` → `ApiEnvelope<T>`, `ApiErrorDetails`).

`ApiClient.unwrap(response)` returns `data` only when HTTP is 2xx, `success == true` and `data != null`. Otherwise it parses the error body and throws `ApiException(message, code, fieldErrors, httpStatus)` — see [Error handling](error-handling.md). Because `data` must be non-null, an endpoint that succeeds with `data: null` is treated as a failure.

## Endpoints (`network/LibraryApi.kt`)

All paths are relative to the base URL.

| Method | Path | Used by | Returns (`data`) |
|---|---|---|---|
| POST | `api/v1/auth/login` | login (`client: "mobile"`, `device_session_id` when the phone has a device cookie) | `LoginData` (token, user; `refreshToken` and `expiresIn` on the new server) |
| POST | `api/v1/auth/refresh` | `RefreshInterceptor`; body `{refresh_token}` | `RefreshData` (`token`, `expiresIn`, rotated `refreshToken`). 401 `REFRESH_TOKEN_INVALID` ends the session; 404 `REFRESH_DISABLED`, 408, 429 and 5xx keep it. Handshake path: no bearer, its errors never end a session |
| POST | `api/v1/auth/refresh/revoke` | sign-out of a refresh session; body `{refresh_token}` | reply ignored. Handshake path |
| GET | `api/v1/auth/roster-registration` | activation open? | `RosterStatusData` |
| POST | `api/v1/auth/roster-registration/{begin,verify,complete}` | account activation | `RosterChallengeData` / `RosterGrantData` / `RosterCompleteData` |
| GET | `api/v1/auth/me` | session restore | `MeUser` |
| GET | `api/v1/catalog/books?q&page=1&limit=50` | book catalogue | `List<BookCatalogItemDto>` |
| GET | `api/v1/catalog/books/{titleId}` | *declared, not called* | `BookCatalogItemDto` |
| POST | `api/v1/catalog/books/{titleId}/reservations` | reserve from book detail | `ReserveResultDto` |
| GET | `api/v1/catalog/research?q&page=1&limit=50` | research catalogue | `List<ResearchCatalogItemDto>` |
| GET | `api/v1/borrowing/history?page=1&limit=50` | history, overview, clearance | `BorrowingHistoryDataDto` |
| POST | `api/v1/borrow/submit-request` | cart checkout (`{title_ids}`) | `BorrowRequestReceiptDto` |
| GET | `api/v1/reservations` | reservations | `List<ReservationItemDto>` |
| PUT | `api/v1/reservations/{reservationId}/cancel` | cancel reservation | any |
| GET | `api/v1/fines/me?status=all&period=all&page=1&limit=50` | fines, clearance | `FineListDto` |
| GET | `api/v1/notifications?limit=100` | notifications, badges | `NotificationListDto` |
| GET | `api/v1/printing/requests` | print history | `List<PrintRequestDto>` |
| GET | `api/v1/attendance/pass` | attendance pass | `AttendancePassDto` |
| GET | `api/v1/attendance/pass.png` | QR image (raw bytes, no envelope) | PNG |

| GET | `api/v1/notifications/push/phone` | opt-in card and Profile switch availability | `{available}`. Anything but a 200 with `available: true` (404, 5xx, offline, any other answer) hides the card and the switch; the session is untouched |
| PUT | `api/v1/notifications/push/phone` | Turn on; body carries this phone's Firebase installation id | registration; the server keeps one phone per account. Students and faculty only (403 otherwise) |
| DELETE | `api/v1/notifications/push/phone` | Turn off; sign-out sends the same DELETE with the signed-out session's own bearer, reply ignored | registration removed |

### Phone push (Phase 10)

- **Data-only messages.** The server sends `{type, count}` through FCM and nothing else; every word on screen is fixed local text (`push/PushMessage.kt`). Codes: `announcement`, `reservation_ready`, `due_soon`, `overdue`, `fine`, `clearance`, `print_ready` and `updates` (a mixed batch of reminders). Unknown codes show a generic "STI Library: new update".
- **At most two pushes per phone per run:** reminders combined into one push, announcements in a separate one. An announcement is never merged into a reminders push (D-29), so the Announcements channel can be muted without hiding reminders. `announcement` goes to the Announcements channel, every other code to Reminders.
- **App open:** no banner; the notification list reloads in place (`LibraryRepository.refreshNotificationsInBackground`, D-22). **App closed or in the background:** a notification posts. **Signed out, or the signed-in account did not choose Yes:** the push is dropped (D-30, D-17).
- Debug builds take `-Ppush.debugAvailable=true` to skip the server availability check, because production has no push routes until John deploys.

Paging: every list call asks for page 1 with a fixed limit (50 or 100). There is no "load more", so accounts with more items than the limit see only the first page.

DTOs are in `network/dto/LibraryDtos.kt` and `AuthDtos.kt`; every field is nullable and defaulted, and the repository fills in fallbacks when mapping. See [Data layer](data-layer.md#mapping).
