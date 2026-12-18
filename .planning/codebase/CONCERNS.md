---
last_mapped_commit: 3bf96e22ddd56b4d036ddb42c10a1bc5d3353356
last_mapped_at: 2026-12-09
---
<!-- refreshed: 2026-12-09 -->
# Codebase Concerns

**Analysis Date:** 2026-12-09

Scope: the Android app (`app/src/main/java/`) for students and faculty only. Staff and admin use is out of scope (`.planning/PROJECT.md`, Out of Scope). Web comparison source: `JohnBazty/StiOrmocLibrary` (read-only), user pages under `apps/web/src/features/` and `apps/web/src/App.tsx`, API under `apps/api/src/modules/`.

Earlier findings already recorded in `.planning/ROADMAP.md` (Phases 1-5 complete: sign-in contract, session end, resilient refresh, token hardening, repository split, theme and UI tests) are not repeated here unless they remain open.

## Tech Debt

**Repository facade still holds most state wiring:**
- Issue: `LibraryRepository` is now a forwarding facade over `AuthSessionRepository`, `ProfileRepository`, `PrintingRepository`, `DashboardListsRepository` and `CatalogRepository`, but it still owns `refreshStudentData()`, `clearFeatureData()` and a large set of forwarders.
- Files: `app/src/main/java/data/LibraryRepository.kt` (about 420 lines), `app/src/main/java/data/AuthSessionRepository.kt`, `app/src/main/java/data/DashboardListsRepository.kt` (about 610 lines)
- Impact: a new feature list must be added in three places (feature repo, facade forwarder, clear/refresh path). Missing one reintroduces the cross-account leak the Phase 1 test guards against.
- Fix approach: keep the facade for screens, but move `refreshStudentData` into `AuthSessionRepository` or a small coordinator that depends on feature repos. Extend `LogoutClearsStateTest` to cover every new list.

**Large files over the 800-line soft ceiling:**
- `app/src/main/java/ui/preview/ScreenPreviews.kt` (about 850 lines). Preview-only, so low risk; acceptable as a deliberate exception.
- `app/src/main/java/components/PortalUi.kt` (about 640 lines), `app/src/main/java/dashboard/DashboardScreen.kt` (about 780 lines), `app/src/main/java/dashboard/overview/DashboardOverviewScreen.kt` (about 530 lines), `app/src/main/java/data/models/LibraryModels.kt` (about 510 lines), `app/src/main/java/dashboard/printing/PrintingServiceScreen.kt` (about 500 lines).
- Impact: review cost and merge conflicts; `DashboardScreen.kt` holds the drawer, bottom bar and inner nav host together.
- Fix approach: split `PortalUi.kt` by component family (buttons and fields, banners and cards) and move the drawer out of `DashboardScreen.kt`.

**Duplicate "Elms*" and "Portal*" component families:**
- Issue: two naming systems for shared components (`app/src/main/java/components/PortalUi.kt` and `ElmsBanner`, `ElmsSectionCard` and others in the same area). CONVENTIONS in `.claude/CLAUDE.md` tell new code to reuse the existing one.
- Impact: visual drift between screens; new screens pick the wrong family.
- Fix approach: pick one family per role and document it in `sti-design-system`. Do not add a third.

**Preview wiring in production sources:**
- Issue: `ui/preview/PreviewScaffold.kt` and `ui/preview/ScreenPreviews.kt` ship in the main source set and use `LocalLibraryRepository` with seeded data.
- Impact: sample data (not personal data) compiles into the release APK; no runtime cost today.
- Fix approach: leave as is, but keep preview-only fixtures free of real student data.

**Minification off in release:**
- Issue: `app/build.gradle.kts` sets `isMinifyEnabled = false` for release. ROADMAP Phase 6 (signed release APK, R8) is still open.
- Impact: larger APK and readable class names in release. No secrets are compiled in (API base URL is public).
- Fix approach: Phase 6, run R8 after the final code (`app/proguard-rules.pro`).

## Known Bugs and Behaviour Risks

**Duplicate `runCatching` swallowing cancellation:**
- Symptoms: a cancelled coroutine can surface a stale error or write state after sign-out.
- Files: 29 `runCatching` sites in `app/src/main`; the WR-04 fix (rethrow `CancellationException`) was applied to `PrintingRepository` and the quote effect, but the rule is not enforced everywhere.
- Trigger: leave a screen during a load, or sign out during a refresh.
- Workaround: `ReviewFixesTest.cancellationStillPropagates` covers only the cases it names.
- Fix approach: add a lint-style unit test that scans repository sources for `runCatching` without a `CancellationException` rethrow, or replace with a `safeCall` helper in `data/RepositoryHelpers.kt`.

**Cash-only fine and print payment copy:**
- Symptoms: `FinesScreen.kt` says "Online payment is not available" and `PrintingServiceScreen.kt` says "pay cash at the library counter". Web shows online and wallet payment options for the same charges.
- Files: `app/src/main/java/dashboard/account/FinesScreen.kt` (line 83), `app/src/main/java/dashboard/printing/PrintingServiceScreen.kt` (line 179).
- Trigger: any student with an unpaid fine or print job.
- Workaround: counter payment only.
- Fix approach: see the web parity section (Payments). Do not show counter-only copy once the online flow exists.

## Security Considerations

**Session token at rest:**
- Risk: token theft on a rooted device or from a backup.
- Files: `app/src/main/java/session/SessionStore.kt`, `app/src/main/java/session/InMemorySessionStorage.kt`
- Current mitigation: `EncryptedSharedPreferences` with AES256_GCM (`androidx.security:security-crypto` 1.1.0); plaintext fallback removed (Phase 3, SEC-01); backup excluded (SEC-02); the token is held only in memory when encrypted storage fails, and the student is asked to sign in again.
- Recommendations: Phase 7 (refresh token) reduces the lifetime of the access token. Keep the in-memory fallback, and verify on API 26 after any crypto upgrade (`.claude/CLAUDE.md` constraint).

**Staff-only code path check:**
- Risk: staff accounts reaching a student shell if the server role mapping changes.
- Files: `app/src/main/java/data/models/UserType.kt`, `app/src/main/java/data/AuthSessionRepository.kt`
- Current mitigation: role check at restore and sign-in, staff gets the "use the website" copy (CLN-03).
- Recommendations: keep the server-side portal rule as the primary guard. The app check is a backstop only.

**Push token and device registration:**
- Risk: a push token that outlives sign-out would deliver another student's notifications to the device.
- Files: `app/src/main/java/data/PushRepository.kt`, `app/src/main/java/push/PushClient.kt`, `app/src/main/java/network/dto/PushPhoneDtos.kt`
- Current mitigation: unregistration on sign-out is part of the push flow (Phase 10, completed 2026-11-29).
- Recommendations: add a test that a sign-out calls unregister before clearing the session. Confirm the order in `AuthSessionRepository`.

**Debug-only override of the API base URL:**
- Risk: a debug build pointed at a non-production server.
- Files: `app/build.gradle.kts` (`api.baseUrl` from `local.properties`, debug only), `app/src/main/java/network/ApiConfig.kt`
- Current mitigation: release is pinned to production and covered by `ApiConfigTest` (SEC-06).
- Recommendations: none beyond keeping the test.

## Performance Bottlenecks

**Startup refresh fan-out:**
- Problem: `refreshStudentData` runs about ten parallel requests after sign-in and on resume.
- Files: `app/src/main/java/data/LibraryRepository.kt`, `app/src/main/java/network/ApiClient.kt`
- Cause: no shared cache; every screen reloads its list.
- Improvement path: rely on the per-host request limit already measured in Phase 2 (02-03). Add a freshness timestamp per list so a tab switch does not refetch.

**Catalog paging:**
- Problem: list screens load pages of the full catalog and hold them in `mutableStateListOf`.
- Files: `app/src/main/java/data/Paging.kt`, `app/src/main/java/dashboard/catalog/BookCatalogScreen.kt`, `app/src/main/java/dashboard/research/ResearchCatalogScreen.kt`
- Cause: lists are kept until logout; no eviction.
- Improvement path: acceptable at current catalogue size. Revisit if the catalogue grows beyond a few thousand titles.

## Fragile Areas

**Session end and state clearing:**
- Files: `app/src/main/java/data/LibraryRepository.kt` (`logout()`, `onServerSessionEnded()`), `app/src/main/java/data/AuthSessionRepository.kt`, `app/src/main/java/network/ApiClient.kt`
- Why fragile: a new list or cache that is not cleared on logout leaks the previous account's data (Core Value in `.claude/CLAUDE.md`).
- Safe modification: add the field, add it to the reset path, extend `LogoutClearsStateTest`. Run `:app:testDebugUnitTest`.
- Test coverage: reflection guard exists; it covers repository fields and does not cover screen-local `remember` state (acceptable, screens hold no account data).

**Sign-in body and `portal` / `login_as` contract:**
- Files: `app/src/main/java/data/LoginFlow.kt`, `app/src/main/java/auth/LoginRules.kt`, `app/src/main/java/network/dto/AuthDtos.kt`
- Why fragile: the server contract changed in Phase 1; `LoginRequestBodyTest` pins it.
- Safe modification: change only with a live probe against production and a matching test update.

**Theme persistence and top bar:**
- Files: `app/src/main/java/com/example/stismartlib/ui/theme/Theme.kt`, `app/src/main/java/com/example/stismartlib/ui/theme/ThemeMode.kt`, `app/src/main/java/dashboard/DashboardScreen.kt`
- Why fragile: fixed in Phase 5; instrumented tests cover sign-in and session-end routing only.
- Safe modification: run `android-visual-verification` after any change in light and dark modes.

## Scaling Limits

**Single-process repository:**
- Current capacity: one `LibraryRepository` per process, all lists in memory.
- Limit: fine for one student's session. Not a concern for server load; the server is the limit.
- Scaling path: none needed.

## Dependencies at Risk

**Preview and debug dependencies in `app/build.gradle.kts`:**
- Risk: the `material-icons-extended` coordinate has no version ref (documented exception in `.claude/CLAUDE.md`).
- Impact: build reproducibility only.
- Migration plan: move it into `gradle/libs.versions.toml` in Phase 6.

**Camera stack removed:**
- Phase 4 removed CameraX and ML Kit. Attendance now uses the server pass only (`app/src/main/java/dashboard/qr/AttendanceScreen.kt`). Confirm no orphan dependency lines remain in `gradle/libs.versions.toml`.

## Missing Critical Features

These are the student and faculty gaps that matter most. The full comparison is in the next section.

**Online payments and wallet:**
- Problem: the app has no online payment, wallet, payment-result or refund-request flow. Web has `/student/transactions`, `/payments/wallet`, `/payments/result`, refund requests.
- Blocks: paying a fine or a print job without going to the counter; viewing transaction history with receipts.

**Test coverage gaps:**
- Not tested: real network paths in `app/src/main/java/network/LibraryApi.kt` (no MockWebServer tests for the student endpoints beyond the Phase 1 mapping tests).
- Files: `app/src/test/java/com/example/stismartlib/`, `app/src/androidTest/java/`
- Risk: DTO drift against the web API (decision S3 in `.planning/PROJECT.md` is still pending).
- Priority: High for printing and clearance DTOs.

---

## Web parity gaps (student/faculty)

Method: compared each user feature in the web portal (`apps/web/src/features/**`, routes in `apps/web/src/App.tsx` lines 99-123 for students and 193-212 for faculty) with the Android app. Sizes: S = one screen or copy change; M = new screen or flow using existing endpoints; L = new endpoints on the app side, new state, or payments. Items already marked done in `.claude/skills/student-portal-p0` and `student-portal-p1` are noted as such. Behaviour items marked "verify" were not checked against a live device in this pass.

| # | Feature | Type | Web file | App file | Size | Notes |
|---|---------|------|----------|----------|------|-------|
| 1 | Sign-in | Behaviour | `features/auth/LoginPage.tsx`, `features/auth/LoginOtp.test.tsx` | `app/src/main/java/auth/LoginScreen.kt`, `data/LoginFlow.kt` | S | Sign-in and OTP code step exist. Verify new-device OTP matches web (`DeviceSwitchPrompt.tsx`). The device-switch prompt is built (Phase 12). |
| 2 | Account activation | Missing feature check | `features/auth/RegistrationPage.tsx`, `RosterRegistrationForm.tsx` | `app/src/main/java/auth/ActivateAccountScreen.kt` | S | Activation exists. Verify roster-based registration fields match. |
| 3 | Forgot password | Behaviour | `features/auth/PasswordRecoveryPage.tsx`, `ResetPasswordPage.tsx` | `app/src/main/java/auth/ForgotPasswordScreen.kt` | S | Forgot password now sends the web's reset link and the in-app code reset is removed (Phase 12). |
| 4 | Change password | Missing feature | `features/auth/ChangePasswordPage.tsx` | `app/src/main/java/auth/ChangePasswordScreen.kt` | M | Change password is built (Phase 12). |
| 5 | Session activity and idle logout | Behaviour | `features/auth/SessionActivity.tsx` | `app/src/main/java/session/SessionActivityTracker.kt` | S | Tracker exists; verify timeout values match web. |
| 6 | Dashboard | UI-UX difference | `features/dashboard/UserDashboardPage.tsx` (about 40 KB) | `dashboard/overview/DashboardOverviewScreen.kt`, `dashboard/overview/LibraryPulseCards.kt` | M | Web shows task cards and analytics; app shows summary cards and pulse. Layout and card set differ. Done in Phase 13 (13-06, 13-07). |
| 7 | Catalog (books) | Behaviour | `features/catalog/BookCatalog.tsx`, `PublicCatalogPage.tsx` | `dashboard/catalog/BookCatalogScreen.kt` | S | Search, filters and paging exist. Verify category filter bar and sort options match. |
| 8 | Book detail | UI-UX difference | `features/catalog/BookDetailDrawer.tsx`, `CatalogDetailsPanel.tsx`, `BookAvailabilityInfo.tsx` | `dashboard/catalog/BookDetailScreen.kt`, `dashboard/catalog/CopyDetailsSection.kt` | S | Web uses a drawer; app uses a full screen. Availability wording to verify. Done in Phase 13 (13-04). |
| 9 | Research catalog | Behaviour | `features/catalog/ResearchCatalog.tsx`, `ResearchOverview.tsx` | `dashboard/research/ResearchCatalogScreen.kt`, `dashboard/research/ResearchDetailScreen.kt` | S | Present. Citation export (`research-citation.ts`) is not in the app. Size M if added. Done in Phase 13 (13-05). |
| 10 | Cart | Behaviour | `features/catalog/BookCart.tsx`, `book-cart-store.ts`, `catalog-cart-policy.ts` | `dashboard/catalog/BookCartScreen.kt`, `data/CartSync.kt`, `data/CartLimit.kt` | S | Cart sync and limit exist (`CartFlowTest`). Verify the cart-policy messages match `catalog-cart-policy.ts`. Done in Phase 13 (13-05). |
| 11 | Borrow submit | Behaviour | `features/catalog/BookCart.tsx`, `features/reservations/ScheduleBorrowingForm.tsx` | `dashboard/borrow/BorrowProcessScreen.kt`, `data/LibraryRepository.kt` (`submitBorrowCart`) | M | Web has scheduled borrowing (`ScheduleBorrowingForm.tsx`, `borrowing-schedule-api.ts`); app has no schedule-borrow form. |
| 12 | Reservations | Behaviour | `features/reservations/StudentReservations.tsx`, `reservation-api.ts` | `dashboard/reserve/ReserveBookScreen.kt` | M | App reserves; cancel and queue position display to verify. Web uses `reservation-api.ts`; app uses `LibraryApi`. |
| 13 | Borrowing history | Behaviour | `features/catalog/MyBooksPage.tsx`, `App.tsx` `/student/borrowing` | `dashboard/history/BorrowingHistoryScreen.kt`, `dashboard/mybooks/MyBooksScreen.kt` | S | Both present. Renewal: app has `RenewLoanDialog.kt` (Phase 11 plan pending on the roadmap); verify web renewal rules. |
| 14 | In-library use | Behaviour | `features/catalog/OperationalReports.tsx` (staff side) | `dashboard/history/InLibraryUseSection.kt` | S | Student view only. Verify it matches the web history table. |
| 15 | Fines | Missing feature | `features/fines/StudentFinesPage.tsx`, `ViolationProgress.tsx`, `fines-api.ts` | `dashboard/account/FinesScreen.kt` | M | Web shows "Pay beside an eligible charge" and `PaymentAction`. App is read-only and says online payment is not available. Done in Phase 13 (13-03). |
| 16 | Payments and transactions | Missing feature | `features/payments/UserPaymentsPage.tsx`, `PaymentAction.tsx`, `PaymentResultPage.tsx`, `PaymentWalletPage.tsx`, `DemoWalletCheckout.tsx`, `payments-api.ts` | none | L | No payments code in the app. Web uses GCash and the online gateway (`apps/api/src/modules/payments/`). Needs server contract review; counts as a new feature. |
| 17 | Refund requests | Missing feature | `features/payments/RefundRequestDialog.tsx`, `RefundRequestsNotice.tsx`, `refund-requests-api.ts` | none | M | Student side of refunds. Depends on row 16. |
| 18 | Printing (request) | Behaviour | `features/printing/StudentPrintingPage.tsx`, `PrintRequestForm.tsx`, `PrintPriceReview.tsx`, `PayLaterNotice.tsx` | `dashboard/printing/PrintingServiceScreen.kt`, `data/PrintingRepository.kt` | M | P0 covered quote, submit and cancel. Web shows pay-later and payment-choice notices; app says cash at counter only (see Known Bugs). |
| 19 | Printing (history and receipts) | Behaviour | `features/printing/PrintingReceiptModal.tsx`, `PrintingInvoice.tsx`, `DocumentPreview.tsx` | `dashboard/printing/PrintingHistoryScreen.kt` | S | P1 receipt and PDF work. Verify invoice layout. Web has document preview; app does not. Size S if preview is skipped. |
| 20 | Clearance | Behaviour | `features/clearance/StudentClearancePage.tsx`, `clearance-api.ts`, `ClearanceCalendar.tsx` | `dashboard/account/ClearanceScreen.kt`, `data/ClearanceSchedule.kt` | S | Status from `GET /clearance/me` is done (P0). Web has a calendar of clearance days; verify the app shows the same schedule. |
| 21 | Report lost book | Missing feature | `features/clearance/ConfirmLossDialog.tsx`, `StudentClearancePage.tsx` | none confirmed | M | P1 item 4 in `student-portal-p1`. Not found in app code in this pass; verify. |
| 22 | Attendance and QR pass | Behaviour | `features/attendance/UserAttendancePage.tsx`, `DashboardQrPass.tsx`, `attendance-api.ts`, `attendance-updates.ts` | `dashboard/qr/AttendanceScreen.kt`, `data/LibraryRepository.kt` (`loadAttendancePass`) | S | Server pass shown online. Offline same-day QR is a later milestone (Phase 9, PROJECT.md decision). Web live updates (`attendance-updates.ts`) to verify in app. Done in Phase 13 (13-02). |
| 23 | Library schedule | Behaviour | `features/notifications/LibrarySchedulePage.tsx`, `useLibraryOpenStatus.ts` | `dashboard/schedule/LibraryScheduleViews.kt`, `data/LibrarySchedule.kt` | S | Present. Open-status live update to verify. Done in Phase 13 (13-02). |
| 24 | Notifications | Behaviour | `features/notifications/NotificationCenterPage.tsx`, `notification-display.ts`, `DeviceNotifications.tsx` | `dashboard/notifications/NotificationsScreen.kt`, `push/*` | S | Mark read and delete-all done (P1). Push opt-in exists (`PushOptInCard.kt`). Verify grouping and display rules in `notification-display.ts`. Done in Phase 13 (13-03). |
| 25 | Profile and avatar | Missing feature check | `features/users` (user profile page, `ProfileAvatarPage`) | `dashboard/account/ProfileScreen.kt`, `data/ProfileRepository.kt` | M | Profile and avatar upload exist. P0 gated Profile on deploy; verify `api-route-deploy-gap` is closed. Web password and contact edits to confirm. |
| 26 | Floor plan | UI-UX difference | `features/floor-plan/FloorPlanImagePage.tsx`, `FloorMap.tsx`, `ViewLocationButton.tsx` | `dashboard/floorplan/FloorPlanScreen.kt`, `data/FloorPlanData.kt` | M | P1 scope is text only. Web shows an image map with location highlight. App does not render the map image. |
| 27 | Global search | Behaviour | web global search in app shell (`features/catalog/CategoryFilterSearchBar.tsx`, `PredictionSearch` in `usePredictions.tsx`) | `dashboard/search/GlobalSearchScreen.kt`, `dashboard/search/SearchPredictions.kt` | S | Present with predictions. Verify ranking and empty-state copy. |
| 28 | Dashboard shell and navigation | UI-UX difference | `apps/web` `PortalLayout` (student routes) | `dashboard/DashboardScreen.kt`, `dashboard/DashboardRoute.kt` | M | Web has sidebar navigation on wide screens; app uses drawer and bottom bar. Keep the mobile pattern; only close labels if web wording is required. Navigation pattern kept by design (Phase 13 criterion 5); missing items added in 13-02 and 13-08. |
| 29 | Faculty parity | Behaviour | `App.tsx` faculty routes (lines 193-212) | same screens as student | S | Faculty routes map to the same components on web. App uses the same dashboard; verify faculty copy and that faculty-only items show. Done in Phase 13 (13-08). |

### Gaps to act on first

1. Payments and wallet (rows 15-17): L. Largest user-visible gap. Decide whether the app should show online payment or keep counter-only with clear copy.
2. Printing payment-choice and pay-later notice (row 18): M. Removes the "cash only" copy mismatch.
3. Schedule borrowing (row 11): M. Needed for parity on borrowing.
4. Change password (row 4) and report lost book (row 21): M each. Both are user actions on web with no app equivalent found.
5. Floor plan image (row 26): M. Text-only was an explicit P1 choice; confirm with the user before building.

### Verify list (not confirmed in this pass)

- Device-switch OTP prompt (row 1), reset-with-token step (row 3), renewal rules (row 13), report lost book (row 21), profile edits (row 25), faculty copy (row 29).
- Web endpoint contracts for rows 15-17 are in `apps/api/src/modules/payments/` and `fines/`; not read in detail. Read them before planning.

---

*Concerns audit: 2026-12-09*
