---
last_mapped_commit: 3bf96e22ddd56b4d036ddb42c10a1bc5d3353356
last_mapped_at: 2026-12-09
---
# External Integrations

**Analysis Date:** 2026-12-09

Scope: student and faculty only. Staff and admin server routes are out of scope and are not listed. The server reference is the read-only repo `JohnBazty/StiOrmocLibrary`, files under `apps/api/src/`. Route status below was checked against the route files fetched from that repo on 2026-12-09. "Confirmed" means the path is declared in a fetched route file. "Not confirmed" means the app calls it but no matching declaration was found in the fetched files. Verify these against the deployed API before relying on them.

## APIs & External Services

**Hosted STI Ormoc Smart Library API (the only backend):**
- Base URL: `https://sti-ormoc-smart-library.vercel.app/` (`prodApiBaseUrl` in `app/build.gradle.kts`; read via `app/src/main/java/network/ApiConfig.kt`). Debug builds may override with `api.baseUrl` in `local.properties`.
- Client: Retrofit 2.11.0 with Gson, OkHttp 4.12.0. Interfaces `app/src/main/java/network/LibraryApi.kt` and `app/src/main/java/network/FloorPlanApi.kt`. Built in `app/src/main/java/network/ApiClient.kt`.
- Auth: `Authorization: Bearer <access token>` added by `authInterceptor`. `app/src/main/java/network/RefreshInterceptor.kt` refreshes an access token that is about to expire by calling `api/v1/auth/refresh`.
- Envelope: responses are `ApiEnvelope<T>`, unwrapped by `ApiClient.unwrap(...)`.

**Firebase Cloud Messaging (push):**
- SDK: `com.google.firebase:firebase-messaging` via `firebase-bom` 35.2.0. Service: `app/src/main/java/push/LibraryMessagingService.kt`. Registration client: `app/src/main/java/push/PushClient.kt`.
- Enabled only when `google-services.json` exists at the project root. The file is git-ignored and absent in this checkout, so push is hidden at runtime here.
- Auth: none in the repo. The device token is registered with the API (see Notifications below).
- `POST_NOTIFICATIONS` permission declared in `app/src/main/AndroidManifest.xml`.

**Not integrated (verified absent):**
- No payment gateway SDK in the app. Payments run on the web side (Xendit webhook exists on the server only: `apps/api/src/app.js`, `/api/payments/xendit/webhook`).
- No CameraX or ML Kit barcode scanning in the build. The attendance pass is shown as a server image or data (see Attendance below).
- No analytics, crash reporting or ads SDK declared.

## Data Storage

**Databases:**
- None on device. The app has no local database and no Room.
- Server-side database is owned by the web API repo and is not accessed directly by the app.

**File Storage:**
- Local filesystem only, for PDFs shared through `FileProvider` (`file_paths.xml`, `app/src/main/java/ui/files/PdfShare.kt`). Server-hosted PDFs are downloaded through the API, not from a bucket.

**Caching:**
- None. Lists are replaced on load. Cover images are loaded by Coil 2.7.0 (`coverImageUrl` in `ApiConfig.kt` only allows `https://` or site-relative paths).

## Authentication & Identity

**Auth Provider:**
- Custom, server-side. The app talks only to the API's `jwt-auth` routes (`apps/api/src/modules/auth/jwt-auth.routes.ts`).
- Storage: access token and identity in encrypted SharedPreferences `smartlib_session` via `androidx.security:security-crypto` (`app/src/main/java/session/SessionStore.kt`). If encryption cannot open, the session is kept in memory only.
- Session ends are signalled by the server through error codes in `app/src/main/java/network/SessionErrors.kt`. `ApiClient.onSessionEnded` clears the session.

## Monitoring & Observability

**Error Tracking:**
- None.

**Logs:**
- `HttpLoggingInterceptor` at BASIC level, debug builds only (`app/src/main/java/network/ApiClient.kt`). Higher levels would print the Authorization header and are not used.

## CI/CD & Deployment

**Hosting:**
- Backend: Vercel (`sti-ormoc-smart-library.vercel.app`), per the production base URL.
- App: Android APK or AAB built locally with Gradle. No CI pipeline config found in the repo.

**CI Pipeline:**
- None detected.

## Environment Configuration

**Required build inputs:**
- `local.properties` with `sdk.dir` (git-ignored). Optional `api.baseUrl` for debug builds.
- `google-services.json` (git-ignored) to enable push. Not required for a build.
- Release signing keystore: not in the repo. Keep it out of git.

**Secrets location:**
- No secrets in the repo. Runtime tokens live in encrypted SharedPreferences on the device. Do not record credentials, keystore passwords or token values in docs or the vault.

## API endpoints called by the app

All paths are under the base URL. `LibraryApi` and `FloorPlanApi` call them. Route status is against the fetched server route files.

**Auth (`/api/v1/auth`):**
| App call | Method | Server status |
|---|---|---|
| `login` | POST | Confirmed (`/login`) |
| `login/verify` | POST | Not confirmed |
| `login/resend` | POST | Not confirmed |
| `activity` | POST | Confirmed |
| `device/switch` | POST | Confirmed (`/device`) |
| `device/logout` | POST | Not confirmed |
| `refresh/revoke` | POST | Not confirmed |
| `refresh` (from `RefreshInterceptor`) | POST | Not confirmed |
| `password-recovery/request` | POST | Mismatch: server exposes `/password-recovery/link` |
| `password-recovery/verify` | POST | Confirmed |
| `password-recovery/reset` | POST | Confirmed |
| `roster-registration` | GET | Confirmed |
| `roster-registration/begin`, `/verify`, `/complete` | POST | Confirmed |
| `me` | GET | Confirmed |

**Catalog (`/api/v1/catalog`, `/api/v1/borrowing`, `/api/v1/reservations`, `/api/v1/borrow`, `/api/v1/circulation`):**
| App call | Method | Server status |
|---|---|---|
| `catalog/books` | GET | Confirmed |
| `catalog/categories` | GET | Confirmed |
| `catalog/books/{titleId}` | GET | Confirmed |
| `catalog/research` | GET | Confirmed |
| `catalog/research/{id}` | GET | Confirmed |
| `catalog/copies/{barcode}` | GET | Confirmed |
| `borrowing/in-library` | GET | Not confirmed |
| `borrowing/history` | GET | Confirmed |
| `borrowing/my-books` | GET | Confirmed |
| `borrowing/{transactionId}/renewals/preflight` | GET | Confirmed |
| `borrowing/{transactionId}/renewals` | POST | Confirmed |
| `borrow/cart-state` | GET | Confirmed |
| `borrow/submit-request` | POST | Confirmed |
| `circulation/requests/{transactionId}/cancel` | PUT | Confirmed |
| `reservations` | GET | Confirmed |
| `reservations/request` | POST | Confirmed |
| `reservations/{reservationId}/cancel` | PUT | Confirmed |

**Fines, profile, notifications, dashboard, clearance, attendance:**
| App call | Method | Server status |
|---|---|---|
| `fines/me` | GET | Confirmed |
| `fines/receipts` | GET | Confirmed |
| `fines/receipts/{receiptId}.pdf` | GET | Confirmed |
| `profile/me` | GET, PATCH | Confirmed |
| `profile/avatar/me` | GET, POST (multipart) | Confirmed |
| `notifications` | GET | Confirmed |
| `notifications/{id}/read` | PATCH | Confirmed |
| `notifications/read-all` | PATCH | Confirmed |
| `notifications/{id}` | DELETE | Confirmed |
| `notifications` (clear all) | DELETE | Confirmed |
| `notifications/schedule` | GET | Confirmed |
| `notifications/push/phone` | GET, PUT, DELETE | Mismatch: server exposes `/api/v1/notifications/push` (GET, POST, DELETE) and `/push/status` (POST) |
| `dashboard` | GET | Confirmed |
| `clearance/me` | GET | Confirmed |
| `clearance/lost-books/{transactionId}/report` | POST | Confirmed |
| `attendance/pass` | GET | Confirmed |
| `attendance/pass.png` | GET | Confirmed |
| `floor-plan/image` | GET | Confirmed (`FloorPlanApi`) |
| `floor-plan/location` | GET | Confirmed (`FloorPlanApi`) |

**Printing (`/api/v1/printing`):**
| App call | Method | Server status |
|---|---|---|
| `printing/service-status` | GET | Confirmed |
| `printing/requests` | GET, POST | Confirmed |
| `printing/receipts` | GET | Confirmed |
| `printing/receipts/{receiptId}` | GET | Confirmed |
| `printing/receipts/{receiptId}/pdf` | GET | Confirmed |
| `printing/requests/{requestId}/invoice/pdf` | GET | Confirmed |
| `printing/pricing` | GET | Confirmed |
| `printing/quote` | POST (multipart) | Confirmed |
| `printing/requests` | POST (multipart) | Confirmed |
| `printing/requests/{requestId}/cancel` | PUT | Confirmed |

**Profile PATCH and avatar multipart, file uploads, and PDFs** use the same bearer token. Multipart calls are built in `app/src/main/java/data/LibraryRepository.kt`.

## Server user routes the app does NOT call

These are user-facing (student or faculty) routes in the server repo that have no call from `LibraryApi` or `FloorPlanApi`. Staff and admin routes are excluded.

- Catalog: `POST /api/v1/catalog/books/:titleId/reservations` (`book-catalog.routes.ts`).
- Printing price and preview flow: `GET /api/v1/printing/requests/:id/preview`, `GET /api/v1/printing/analyses/:id/preview`, `POST /api/v1/printing/requests/:id/accept-price`, `POST /api/v1/printing/requests/:id/pay-later/acknowledge`, `GET /api/v1/printing/requests/:id/invoice` (JSON), `GET /api/v1/printing/printers/availability`, `GET /api/v1/printing/document-retention`, `GET /api/v1/printing/requests/:id/document` (`printing.routes.ts`). These matter for parity with the web print flow (price acceptance, pay-later).
- Fines: `GET /api/v1/fines/violations`, `GET /api/v1/fines/violations/standing`, `GET /api/v1/fines/terms`, `GET /api/v1/fines/receipts/:receiptId` (JSON) (`fines.routes.ts`).
- Attendance confirmations: `GET /api/v1/attendance/confirmations/pending`, `GET /api/v1/attendance/confirmations/:id`, `POST /api/v1/attendance/confirmations`, `POST /api/v1/attendance/confirmations/:id/confirm`, `POST /api/v1/attendance/confirmations/:id/cancel` (`attendance-confirmation.routes.ts`). Verify whether these are user-facing before adding them.
- Attendance state: `GET /api/v1/attendance/state`, `GET /api/v1/attendance/capacity` (`attendance.routes.ts`). Verify scope.
- Clearance schedule: `GET /api/v1/clearance/schedule`, `GET /api/v1/clearance/schedule/terms` (`clearance.routes.ts`). Verify scope.
- Payments and service charges: `/api/v1/user/payments` and `/api/v1/user/service-charges` family, including `GET /api/v1/user/service-charges/receipts/:id` and `/receipts/:id/pdf` (`payments.routes.ts`, `service-charges.routes.ts`).
- Invoices: `GET /api/v1/invoices/:invoiceId` and `/pdf` (`invoice.routes.ts`). Verify scope.
- Auth: `POST /api/v1/auth/change-password`, `GET /api/v1/auth/student/dashboard` (`jwt-auth.routes.ts`). The app has no change-password call.
- Notifications: `POST /api/v1/notifications/push/status`, `GET /api/v1/circulation/notifications` (`notifications.routes.ts`, `circulation.routes.ts`).
- Borrowing schedules: `GET /api/v1/borrowing-schedules/dates`, `GET /api/v1/borrowing-schedules/` (`borrowing-schedule.routes.ts`). Verify scope.
- Dashboard: `GET /api/dashboard/student` (`dashboard.routes.ts`). The app uses `/api/v1/dashboard` only.

## Webhooks & Callbacks

**Incoming (to the app):**
- Push messages via FCM only (see above). The app exposes no HTTP endpoint.

**Outgoing (from the app):**
- None. All calls are request and response from the app to the hosted API. The server's Xendit webhook is server-to-server and does not involve the app.

---

*Integration audit: 2026-12-09*
