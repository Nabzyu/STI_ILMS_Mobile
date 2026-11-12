---
last_mapped_commit: 652dd7853d4572014f4b658d4b2f685cfb317a54
last_mapped_at: 2026-11-12
---
# External Integrations

**Analysis Date:** 2026-11-12

## APIs & External Services

**Backend REST API (the only remote service):**
- STI Ormoc Smart Library web backend, hosted on Vercel - `https://sti-ormoc-smart-library.vercel.app/`
  - Configured as `BuildConfig.API_BASE_URL` in `app/build.gradle.kts` (all build types); read in `app/src/main/java/network/ApiConfig.kt`
  - Client: Retrofit 2.11.0 + OkHttp 4.12.0 + Gson, built in `app/src/main/java/network/ApiClient.kt`
  - Endpoint interfaces: `app/src/main/java/network/LibraryApi.kt` (about 55 endpoints) and `app/src/main/java/network/FloorPlanApi.kt`
  - Repository layer that calls the API: `app/src/main/java/data/LibraryRepository.kt`
  - Auth: `Authorization: Bearer <token>` header added by `authInterceptor` in `network/ApiClient.kt`; not sent to sign-in paths (`network/SessionErrors.kt`, `isAuthHandshakePath`)
  - Response envelope: `ApiEnvelope` in `app/src/main/java/network/dto/AuthDtos.kt` (`success`, `message`, `code`, `data`, `details`, `meta`); pagination via `PaginationDto`
  - Error mapping: `network/ApiException.kt`, `ApiClient.parseError()` and `sanitizeUserMessage()`

**Endpoint groups (paths under `api/v1/`, from `LibraryApi.kt` and `FloorPlanApi.kt`):**
- Auth: `auth/login`, `auth/login/verify`, `auth/login/resend`, `auth/activity`, `auth/me`, `auth/password-recovery/{request,verify,reset}`, `auth/roster-registration/{begin,verify,complete}` (GET and POST)
- Profile: `profile/me` (GET, PATCH), `profile/avatar/me` (GET, POST multipart)
- Catalog: `catalog/books`, `catalog/books/{titleId}`, `catalog/copies/{barcode}`, `catalog/categories`, `catalog/research`, `catalog/research/{id}`
- Borrowing and circulation: `borrow/cart-state`, `borrow/submit-request`, `borrowing/my-books`, `borrowing/history`, `borrowing/in-library`, `circulation/requests/{transactionId}/cancel`
- Reservations: `reservations` (GET), `reservations/request` (POST), `reservations/{reservationId}/cancel` (PUT)
- Fines and clearance: `fines/me`, `fines/receipts`, `fines/receipts/{receiptId}.pdf`, `clearance/me`, `clearance/lost-books/{transactionId}/report`
- Printing: `printing/service-status`, `printing/quote`, `printing/requests` (GET, POST), `printing/requests/{requestId}/cancel`, `printing/requests/{requestId}/invoice/pdf`, `printing/receipts`, `printing/receipts/{receiptId}`, `printing/receipts/{receiptId}/pdf`
- Notifications: `notifications` (GET, DELETE), `notifications/schedule`, `notifications/{id}/read`, `notifications/read-all`, `notifications/{id}` (DELETE)
- Dashboard and attendance: `dashboard`, `attendance/pass`, `attendance/pass.png`
- Floor plan: `floor-plan/location`, `floor-plan/image`

**Image and document handling:**
- Coil (`coil-compose`, `coil-svg`) loads remote images (for example the avatar and floor-plan image) over the same backend
- PDFs (fines receipts, printing receipts and invoices) are fetched through the API and shared with `Intent.ACTION_SEND` via `FileProvider` (`app/src/main/java/ui/files/PdfShare.kt`)
- Profile photo upload uses `okhttp3.MultipartBody` in `app/src/main/java/data/LibraryRepository.kt`, with images chosen through the Android Photo Picker

**Not integrated (declared but unused):**
- CameraX (`androidx.camera:*` 1.4.0) and ML Kit barcode scanning (`com.google.mlkit:barcode-scanning` 17.2.0) are declared in `app/build.gradle.kts` and the version catalog, and the `android.permission.CAMERA` permission plus `android.hardware.camera` feature are declared in `app/src/main/AndroidManifest.xml`. No source file under `app/src/main/java/` imports them. Barcode values are only displayed (`dashboard/catalog/CopyDetailsSection.kt`, `BookDetailScreen.kt`). Treat the camera stack as inactive until a scanner screen is added

## Data Storage

**Databases:**
- No local database. No Room, SQLite or Realm dependency
- Server-side data store is owned by the backend web app; the app has no direct database connection and no connection strings
  - Connection: Not applicable (accessed only through REST)
  - Client: Retrofit `LibraryApi` / `FloorPlanApi`

**Local persistence:**
- Encrypted SharedPreferences `smartlib_session` (AES256-SIV keys, AES256-GCM values; `androidx.security:security-crypto`) in `app/src/main/java/session/SessionStore.kt`. Stores bearer token, account id, school id, full name and role
- Fallback plain SharedPreferences `smartlib_session_fallback` if encrypted storage cannot be created (logged as a warning)
- Plain SharedPreferences for UI preferences, for example catalog view mode in `app/src/main/java/dashboard/components/CatalogViewPrefs.kt`
- Rotation/process-death state uses `rememberSaveable` (login challenge, reset and activation steps); the password is never persisted (`docs/wiki/authentication-and-session.md`)
- Repository memory only: `pendingResetToken`, `pendingActivationGrant` in `data/LibraryRepository.kt`

**File Storage:**
- Local filesystem only for temporary PDF share files, exposed through `androidx.core.content.FileProvider` with paths from `app/src/main/res/xml/file_paths.xml`
- No cloud file storage SDK

**Caching:**
- HTTP caching: Not configured (no `Cache` on the OkHttpClient in `network/ApiClient.kt`)
- Image caching: Coil default memory and disk cache

## Authentication & Identity

**Auth Provider:**
- Custom, server-side. No Firebase, Auth0, Okta or Google Sign-In SDK
  - Implementation: School ID plus password sign-in to `POST api/v1/auth/login` (portal `user`), followed by a 6-digit email code verified at `api/v1/auth/login/verify` with resend cooldown; bearer token returned and stored in encrypted prefs. Password reset and roster-based account activation use `auth/password-recovery/*` and `auth/roster-registration/*`
  - Session renewal: `POST api/v1/auth/activity` updates the stored token (`SessionStore.updateToken`); idle tracking is started after sign-in
  - Session end: session-ending error codes clear stored credentials and fire `ApiClient.onSessionEnded`, set in `STIOrmocLibraryApp.onCreate` (`app/src/main/java/com/example/stismartlib/STIOrmocLibraryApp.kt`)
  - Role mapping: `app/src/main/java/auth/UserType.kt` maps server roles (Student, Faculty; staff roles are blocked from the app)

## Monitoring & Observability

**Error Tracking:**
- None (no Crashlytics, Sentry or similar SDK)

**Logs:**
- `android.util.Log` for session storage fallback warnings (`SessionStore`)
- OkHttp `HttpLoggingInterceptor` at `Level.BASIC` (method, URL, status, timing; no bodies or headers) in `network/ApiClient.kt`. It is active in release builds too

## CI/CD & Deployment

**Hosting:**
- Backend: Vercel (hostname in `API_BASE_URL`)
- Mobile app: no store or distribution configuration detected in the repo

**CI Pipeline:**
- None detected (no `.github/` workflows directory in the repository root)

## Environment Configuration

**Required env vars:**
- None. The app reads no environment variables at runtime. Build configuration is in Gradle properties and `BuildConfig`
- `local.properties` (git-ignored) supplies the local Android SDK path

**Secrets location:**
- No API keys, client secrets or signing configuration are committed in the build files
- Per-user session token is stored only on the device in encrypted SharedPreferences
- Release signing config: Not detected in `app/build.gradle.kts`

## Webhooks & Callbacks

**Incoming:**
- None. The app exposes no server endpoints. The manifest declares one `FileProvider` (`exported="false"`) and one exported launcher `MainActivity`

**Outgoing:**
- None. The app makes no webhook calls; all outgoing traffic is request/response to the `api/v1/*` endpoints above
- Share sheet (`Intent.ACTION_SEND`) for PDFs is user-initiated, not a webhook

## Network Security

- Cleartext traffic denied by default (`app/src/main/res/xml/network_security_config.xml`); allowed only for emulator/localhost hosts
- `INTERNET` permission declared in `app/src/main/AndroidManifest.xml`
- Logging interceptor does not log request or response bodies, so tokens and passwords are not written to logcat

---

*Integration audit: 2026-11-12*
