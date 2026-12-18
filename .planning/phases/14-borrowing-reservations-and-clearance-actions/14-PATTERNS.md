# Phase 14: Borrowing, Reservations and Clearance Actions - Pattern Map

**Mapped:** 2026-12-09
**Files analyzed:** 30 (7 new, 23 modified)
**Analogs found:** 30 / 30

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `app/src/main/java/dashboard/catalog/ScheduleBorrowingSection.kt` *(new)* | component + state reducer | request-response | `app/src/main/java/dashboard/catalog/CopyDetailsSection.kt` & `app/src/main/java/dashboard/history/RenewLoanDialog.kt` | exact |
| `app/src/main/java/dashboard/reserve/BorrowingSchedulesSection.kt` *(new)* | component + dialog | CRUD | `app/src/main/java/dashboard/history/InLibraryUseSection.kt` & `app/src/main/java/dashboard/history/RenewLoanDialog.kt` | exact |
| `app/src/main/java/dashboard/history/ReportLostDialog.kt` *(new)* | component + state reducer | request-response | `app/src/main/java/dashboard/history/RenewLoanDialog.kt` | exact |
| `app/src/main/java/dashboard/account/ClearanceCalendarCard.kt` *(new)* | component | transform | `app/src/main/java/dashboard/account/ClearanceScreen.kt` | role-match |
| `app/src/test/java/com/example/stismartlib/BorrowingScheduleContractTest.kt` *(new)* | test | request-response | `app/src/test/java/com/example/stismartlib/RenewalContractTest.kt` | exact |
| `app/src/test/java/com/example/stismartlib/ReservationsParityTest.kt` *(new)* | test | CRUD | `app/src/test/java/com/example/stismartlib/RenewalContractTest.kt` | exact |
| `app/src/test/java/com/example/stismartlib/LostBookReportContractTest.kt` *(new)* | test | request-response | `app/src/test/java/com/example/stismartlib/RenewalContractTest.kt` | exact |
| `app/src/main/java/network/LibraryApi.kt` *(mod)* | service (API) | CRUD | `app/src/main/java/network/LibraryApi.kt` (lines 183-199, 326-333) | exact |
| `app/src/main/java/network/dto/LibraryDtos.kt` *(mod)* | model (DTO) | transform | `app/src/main/java/network/dto/LibraryDtos.kt` (lines 82-128, 163-180, 231-255) | exact |
| `app/src/main/java/network/dto/ClearanceDtos.kt` *(mod)* | model (DTO) | transform | `app/src/main/java/network/dto/ClearanceDtos.kt` (lines 36-115) | exact |
| `app/src/main/java/data/models/LibraryModels.kt` *(mod)* | model | transform | `app/src/main/java/data/models/LibraryModels.kt` (lines 152-213, 274-314, 460-474) | exact |
| `app/src/main/java/data/ClearanceSchedule.kt` *(mod)* | utility | transform | `app/src/main/java/data/ClearanceSchedule.kt` (lines 1-30) | exact |
| `app/src/main/java/data/LibrarySchedule.kt` *(mod)* | utility | transform | `app/src/main/java/data/LibrarySchedule.kt` (lines 1-41) | exact |
| `app/src/main/java/ui/format/LibraryDates.kt` *(mod)* | utility | transform | `app/src/main/java/ui/format/LibraryDates.kt` & `app/src/main/java/data/ClearanceSchedule.kt` | exact |
| `app/src/main/java/components/PortalUi.kt` *(mod)* | component | UI primitive | `app/src/main/java/components/PortalUi.kt` (lines 382-415) | exact |
| `app/src/main/java/data/CatalogRepository.kt` *(mod)* | service (repository) | CRUD | `app/src/main/java/data/CatalogRepository.kt` (lines 45-48, 203-308) | exact |
| `app/src/main/java/data/DashboardListsRepository.kt` *(mod)* | service (repository) | CRUD | `app/src/main/java/data/DashboardListsRepository.kt` (lines 381-438, 531-614) | exact |
| `app/src/main/java/data/LibraryRepository.kt` *(mod)* | service (facade) | CRUD | `app/src/main/java/data/LibraryRepository.kt` (lines 298-375) | exact |
| `app/src/main/java/dashboard/DashboardRoute.kt` *(mod)* | route | navigation | `app/src/main/java/dashboard/DashboardRoute.kt` (lines 6-8, 27-29) | exact |
| `app/src/main/java/dashboard/DashboardScreen.kt` *(mod)* | route (NavHost) | navigation | `app/src/main/java/dashboard/DashboardScreen.kt` (lines 610-661, 720-741) | exact |
| `app/src/main/java/dashboard/catalog/BookCatalogScreen.kt` *(mod)* | component (screen) | CRUD | `app/src/main/java/dashboard/catalog/BookCatalogScreen.kt` (lines 74-118, 221-226, 301-323) | exact |
| `app/src/main/java/dashboard/components/CatalogViewToggle.kt` *(mod)* | component | UI card | `app/src/main/java/dashboard/components/CatalogViewToggle.kt` (lines 65-126) | exact |
| `app/src/main/java/dashboard/catalog/BookDetailScreen.kt` *(mod)* | component (screen) | request-response | `app/src/main/java/dashboard/catalog/BookDetailScreen.kt` (lines 53-180) | exact |
| `app/src/main/java/dashboard/reserve/ReserveBookScreen.kt` *(mod)* | component (screen) | CRUD | `app/src/main/java/dashboard/reserve/ReserveBookScreen.kt` & `app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt` | exact |
| `app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt` *(mod)* | component (screen) | CRUD | `app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt` (lines 84-86, 210-224, 364-388) | exact |
| `app/src/main/java/dashboard/account/ClearanceScreen.kt` *(mod)* | component (screen) | request-response | `app/src/main/java/dashboard/account/ClearanceScreen.kt` (lines 50-322) | exact |
| `app/src/main/java/ui/preview/PreviewScaffold.kt` *(mod)* | fixture (preview) | transform | `app/src/main/java/ui/preview/PreviewScaffold.kt` (lines 153-252) | exact |
| `app/src/main/java/ui/preview/ScreenPreviews.kt` *(mod)* | fixture (preview) | UI preview | `app/src/main/java/ui/preview/ScreenPreviews.kt` (lines 788-849) | exact |
| `app/src/test/java/com/example/stismartlib/ClearanceDtoParsingTest.kt` *(mod)* | test | transform | `app/src/test/java/com/example/stismartlib/ClearanceDtoParsingTest.kt` (lines 12-83) | exact |
| `app/src/test/java/com/example/stismartlib/ClearanceScheduleTest.kt` & `WebParityTop5Test.kt` *(mod)* | test | transform | `app/src/test/java/com/example/stismartlib/ClearanceScheduleTest.kt` & `WebParityTop5Test.kt` (lines 183-233) | exact |

---

## Pattern Assignments

### 1. `app/src/main/java/dashboard/catalog/ScheduleBorrowingSection.kt` (component + state reducer, request-response)

**Analogs:**
- Inline section lifecycle inside `BookDetailScreen`: `app/src/main/java/dashboard/catalog/CopyDetailsSection.kt`
- Pure state reducer + `rememberSaveable` idempotency key + non-dismissible confirm dialog: `app/src/main/java/dashboard/history/RenewLoanDialog.kt`

**Note on package naming** (`sti-design-system/SKILL.md` lines 12-17): Folder `dashboard/catalog/` declares `package com.example.stismartlib.ui.dashboard.catalog`.

**Imports & inline section loading pattern** (`CopyDetailsSection.kt`, lines 49-67):
```kotlin
@Composable
fun CopyDetailsSection(barcode: String) {
    val repository = rememberLibraryRepository()
    var copy by remember(barcode) { mutableStateOf<CatalogCopyDto?>(null) }
    var loading by remember(barcode) { mutableStateOf(true) }
    var failed by remember(barcode) { mutableStateOf(false) }
    LaunchedEffect(barcode) {
        try {
            copy = repository.copyDetails(barcode)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        } finally {
            loading = false
        }
    }
    CopyDetailsContent(copy = copy, loading = loading, failed = failed)
}
```
Split into stateful wrapper `ScheduleBorrowingSection(...)` + stateless `internal fun ScheduleBorrowingContent(...)` so `ScreenPreviews.kt` can preview expanded, warning, and success states directly without hitting the network (matching `CopyDetailsContent` lines 70-88).

**Pure state reducer & `clientRequestId` UUID reuse pattern** (`RenewLoanDialog.kt`, lines 33-94, 148-172):
```kotlin
internal data class RenewDialogState(
    val loading: Boolean = true,
    val error: String? = null,
    val busy: Boolean = false,
) {
    val canConfirm: Boolean get() = ...
}

internal suspend fun confirmRenewal(
    state: RenewDialogState,
    submit: suspend () -> RenewalDecision,
): RenewDialogState = try {
    val decision = submit()
    ...
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    state.copy(
        busy = false,
        error = userFacingMessage(error, "The renewal request could not be sent. Please try again."),
    )
}
```
And for the UUID reuse per `(titleId, selectedDate)` (`D-03`, mirroring `RenewLoanDialog.kt` line 148):
- Store `keyDate` and `keyValue` in `rememberSaveable(titleId)` (never in a repository or `SessionStore`). Generate `UUID.randomUUID().toString()` only when `selectedDate` changes; reuse it on every retry.
- In `ConfirmScheduledPickupDialog`, mirror `RenewLoanDialogContent` (`RenewLoanDialog.kt` lines 182-227): `onDismissRequest = { if (!busy) onCancel() }`, inline `ElmsBanner(tone = ElmsBannerTone.Error)` on failure, disable both confirm (`"Save schedule"` / `"Saving…"`) and dismiss (`"Cancel"`) buttons while `busy`.

---

### 2. `app/src/main/java/dashboard/reserve/BorrowingSchedulesSection.kt` (component + dialog, CRUD)

**Analogs:**
- `LazyListScope` stacked section inside a list screen: `app/src/main/java/dashboard/history/InLibraryUseSection.kt`
- Non-dismissible busy/retryable confirmation dialog: `app/src/main/java/dashboard/history/RenewLoanDialog.kt`

**`LazyListScope` extension pattern** (`InLibraryUseSection.kt`, lines 20-58):
```kotlin
fun LazyListScope.inLibraryUseItems(uses: List<InLibraryUse>, error: String?) {
    item {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "My in-library use",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    when {
        error != null && uses.isEmpty() -> item { ElmsBanner(message = error, tone = ElmsBannerTone.Error) }
        uses.isEmpty() -> item { ... }
        else -> items(uses, key = { "in-library-${it.id}" }) { use ->
            ElmsSectionCard(contentPadding = 12.dp) {
                ...
            }
        }
    }
}
```
Adapt for `BorrowingSchedulesSection` (`D-09`, `D-10`, `D-12`):
- Filter `visible = schedules.filter { !it.isPrepared }` (`status != "prepared"`).
- Hide entire section when `visible.isEmpty() && error == null` (unlike `InLibraryUseSection`, which shows an empty state).
- Use prefixed LazyColumn keys (`"schedule-${it.id}"`) so keys never collide with reservation IDs in the same `LazyColumn`.
- Keep the cancel confirmation dialog open and non-dismissible while `busy` (`RenewLoanDialog.kt` lines 182-227), displaying `ElmsBanner(tone = ElmsBannerTone.Error)` via `userFacingMessage` on failure.

---

### 3. `app/src/main/java/dashboard/history/ReportLostDialog.kt` (component + state reducer, request-response)

**Analog:** `app/src/main/java/dashboard/history/RenewLoanDialog.kt` (same package `com.example.stismartlib.ui.dashboard.history`)

**Imports & structure pattern** (`RenewLoanDialog.kt`, lines 1-31, 75-94, 175-228):
```kotlin
package com.example.stismartlib.ui.dashboard.history

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
...
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.feedback.userFacingMessage
import kotlinx.coroutines.CancellationException
```
Copy `RenewDialogState` / `confirmRenewal` / `RenewLoanDialogContent` directly:
- `internal data class ReportLostState(val busy: Boolean = false, val error: String? = null, val submitted: Boolean = false)`
- `internal suspend fun submitLostReport(state: ReportLostState, submit: suspend () -> Unit): ReportLostState` — catches `CancellationException` and rethrows; catches `Exception` and sets `error = userFacingMessage(error, "Unable to report the lost book.")`, `busy = false`.
- `internal fun ReportLostDialogContent(title: String, state: ReportLostState, onConfirm: () -> Unit, onDismiss: () -> Unit)` — `AlertDialog` with `onDismissRequest = { if (!state.busy) onDismiss() }`, warning `ElmsBanner(tone = ElmsBannerTone.Warning)` with `"Report $title as lost? Library staff will review the report before confirming any replacement charge."`, optional inline `ElmsBanner(tone = ElmsBannerTone.Error)` on retryable failure, dismiss `"Keep book record"` (`enabled = !state.busy`), confirm `if (state.busy) "Submitting…" else "Submit lost report"` (`enabled = !state.busy`, `color = MaterialTheme.colorScheme.error`).

---

### 4. `app/src/main/java/dashboard/account/ClearanceCalendarCard.kt` (component, transform)

**Analog:** `app/src/main/java/dashboard/account/ClearanceScreen.kt` (same package `com.example.stismartlib.ui.dashboard.account`)

**Card & status badge pattern** (`ClearanceScreen.kt`, lines 186-219, and `PortalUi.kt` `ElmsSectionCard` / `StatusBadge`):
```kotlin
ElmsSectionCard {
    Text(
        "Your clearance schedule",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
    )
    // Header subline: "${schedule.group ?: "All groups"} · Philippine time"
    // Window rows: Opens / Closes in Philippine time + StatusBadge(status.label, warning = status == ClearanceWindowStatus.Upcoming)
}
```
Expose `internal fun ClearanceCalendarCard(schedule: ClearanceSchedule?, scheduleLine: String?, now: Instant = Instant.now())` so both `ClearanceScreen` and previews/unit tests can pass deterministic `now`. Use `MaterialTheme.colorScheme.*` tokens only (no raw hex).

---

### 5. `app/src/main/java/network/LibraryApi.kt` (service / API, CRUD)

**Analog:** `app/src/main/java/network/LibraryApi.kt` (lines 183-199, 326-333)

**Endpoint declaration pattern** (lines 183-199):
```kotlin
    @GET("api/v1/borrowing/{transactionId}/renewals/preflight")
    suspend fun renewalPreflight(
        @Path("transactionId") transactionId: Int,
    ): Response<ApiEnvelope<RenewalPreflightDto>>

    @POST("api/v1/borrowing/{transactionId}/renewals")
    suspend fun requestRenewal(
        @Path("transactionId") transactionId: Int,
        @Body body: RenewalRequestDto,
    ): Response<ApiEnvelope<RenewalDecisionDto>>

    @GET("api/v1/reservations")
    suspend fun reservations(): Response<ApiEnvelope<List<ReservationItemDto>>>

    @PUT("api/v1/reservations/{reservationId}/cancel")
    suspend fun cancelReservation(@Path("reservationId") reservationId: Int): Response<ApiEnvelope<Any>>
```
Add the 4 borrowing-schedule routes directly beside `reservations()` / `cancelReservation(...)` using the exact same `Response<ApiEnvelope<...>>` convention:
- `@GET("api/v1/borrowing-schedules/dates") suspend fun borrowingScheduleDates(): Response<ApiEnvelope<BorrowingScheduleDatesDto>>`
- `@GET("api/v1/borrowing-schedules") suspend fun borrowingSchedules(): Response<ApiEnvelope<List<BorrowingScheduleDto>>>`
- `@POST("api/v1/borrowing-schedules") suspend fun createBorrowingSchedule(@Body body: CreateBorrowingScheduleRequest): Response<ApiEnvelope<BorrowingScheduleDto>>`
- `@PUT("api/v1/borrowing-schedules/{scheduleId}/cancel") suspend fun cancelBorrowingSchedule(@Path("scheduleId") scheduleId: Int): Response<ApiEnvelope<BorrowingScheduleDto>>`

(`POST api/v1/clearance/lost-books/{transactionId}/report` is already declared at lines 329-332.)

---

### 6. `app/src/main/java/network/dto/LibraryDtos.kt` & `ClearanceDtos.kt` (model / DTO, transform)

**Analogs:** Self-modification following existing DTO conventions in both files.

**Nullable-default & dual-casing pattern** (`ClearanceDtos.kt`, lines 36-47, 79-94, 109-115):
```kotlin
data class ClearanceSummaryDto(
    @SerializedName(value = "active_loans", alternate = ["activeLoans"])
    val activeLoans: Int? = null,
    @SerializedName(value = "unpaid_overdue_fines", alternate = ["unpaidOverdueFines"])
    val unpaidOverdueFines: Double? = null, // was Int? — fix fractional peso crash
    @SerializedName(value = "unpaid_replacement_charges", alternate = ["unpaidReplacementCharges"])
    val unpaidReplacementCharges: Double? = null,
    @SerializedName(value = "total_outstanding", alternate = ["totalOutstanding"])
    val totalOutstanding: Double? = null,
    @SerializedName(value = "block_count", alternate = ["blockCount"])
    val blockCount: Int? = null,
)
```
Every response DTO field MUST be nullable with `= null` default so partial or legacy server responses never throw NPE or Gson errors. Request bodies (`CreateBorrowingScheduleRequest`, matching `RenewalRequestDto` line 232) use non-null fields. Use `@SerializedName(value = ..., alternate = [...])` on `ClearanceWindowDto`, `ClearanceFineDto` (`overdue_units`/`overdueUnits`), and `ClearanceLostBookDto` (`verified_at`/`verifiedAt`) to stay consistent with `ClearanceDtos.kt`.

---

### 7. `app/src/main/java/data/ClearanceSchedule.kt`, `data/LibrarySchedule.kt`, & `ui/format/LibraryDates.kt` (utility, transform)

**Analogs:** Self-modification of each file; `ClearanceSchedule.kt` lines 10-18 is the canonical timestamp-parsing pattern.

**Offset-safe ISO instant parsing pattern** (`ClearanceSchedule.kt`, lines 10-25):
```kotlin
private val DeadlineFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMMM d, yyyy 'at' h:mm a", Locale.US).withZone(CampusZone)

// OffsetDateTime accepts both "…Z" and "…+08:00"; Instant.parse rejects offsets on older Android.
private fun ClearanceScheduleDto.deadline(): Instant? = try {
    deadlineAt?.let { OffsetDateTime.parse(it).toInstant() }
} catch (_: DateTimeParseException) {
    null
}
```
Copy `OffsetDateTime.parse(it).toInstant()` (with `Instant.parse` fallback) into a shared `parseServerInstant(raw: String?): Instant?` in `ui/format/LibraryDates.kt` (replacing raw `Instant.parse` at line 40) and reuse it in `ClearanceSchedule.kt` (`clearanceWindowStatus`) and `formatDateTimeOrDate(raw)` (handling full ISO instants in `Asia/Manila` and falling back to `formatDateMedium` for 10-char `yyyy-MM-dd` dates). Keep `CampusZone = ZoneId.of("Asia/Manila")` from `LibrarySchedule.kt` line 13 as the single source of campus timezone for `computeLibraryClosedNow(schedule, now)`.

---

### 8. `app/src/main/java/components/PortalUi.kt` (component, UI primitive)

**Analog:** `app/src/main/java/components/PortalUi.kt` (lines 382-415)

**Banner tone pattern** (lines 382-414):
```kotlin
enum class ElmsBannerTone { Error, Success, Info }

@Composable
fun ElmsBanner(
    message: String,
    tone: ElmsBannerTone = ElmsBannerTone.Error,
    modifier: Modifier = Modifier
) {
    val bg = when (tone) {
        ElmsBannerTone.Error -> MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
        ElmsBannerTone.Success -> SuccessGreenSoft
        ElmsBannerTone.Info -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when (tone) {
        ElmsBannerTone.Error -> MaterialTheme.colorScheme.error
        ElmsBannerTone.Success -> SuccessGreen
        ElmsBannerTone.Info -> MaterialTheme.colorScheme.onSurface
    }
```
Add `Warning` to `ElmsBannerTone` using `WarningOrange.copy(alpha = 0.12f)` background and `WarningOrange` (or `MaterialTheme.colorScheme.onSurface` with `WarningOrange` border in light/dark if needed for AA contrast) foreground — per `sti-design-system/SKILL.md` line 48: *"Yellow is brand chrome, not a status colour. Use `WarningOrange` for warnings."*

---

### 9. `app/src/main/java/data/CatalogRepository.kt`, `DashboardListsRepository.kt`, & `LibraryRepository.kt` (service / repository, CRUD)

**Analogs:** Existing loaders, mutations, and `clear()` inside each file.

**Tracked loader + error state + logout clear pattern** (`CatalogRepository.kt`, lines 45-48, 210-251, 289-308):
```kotlin
    val reservations = mutableStateListOf<Reservation>()
    var reservationsError by mutableStateOf<String?>(null)
        private set

    suspend fun loadReservations() = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = { ApiClient.unwrap(ApiClient.api.reservations()).map { ... } },
            setError = { reservationsError = it },
            fallback = "Your reservations could not be loaded.",
        ) { rows ->
            reservations.clear()
            reservations.addAll(rows)
        }
    }

    suspend fun cancelReservation(reservationId: String) = withContext(Dispatchers.IO) {
        val id = reservationId.toIntOrNull()
            ?: throw ApiException("This reservation could not be updated.")
        ApiClient.unwrap(ApiClient.api.cancelReservation(id))
        reloadAfterWrite { loadReservations() }
    }

    internal fun clear() {
        ...
        reservations.clear()
        reservationsError = null
    }
```
Apply to `CatalogRepository`:
- Add `val borrowingSchedules = mutableStateListOf<BorrowingSchedule>()`, `var borrowingSchedulesError by mutableStateOf<String?>(null) private set`, and `var cartOutstandingBalance by mutableStateOf<Double?>(null) private set`.
- Reset ALL three in `CatalogRepository.clear()` so `LogoutClearsStateTest` stays green.
- Populate `cartOutstandingBalance` inside `syncCartWithServer()` (guarded with `synchronized(auth.sessionWriteLock)` + `auth.session.isStillSignedInAs(accountId)`).
- Add `loadBorrowingScheduleDates()` (stateless read, like `DashboardListsRepository.preflightRenewal`), `loadBorrowingSchedules()` (`auth.tracked`), `createBorrowingSchedule(titleId, pickupDate, clientRequestId)` (validates `titleId.toIntOrNull()?.takeIf { it > 0 }`, calls `reloadAfterWrite { loadBorrowingSchedules() }`), and `cancelBorrowingSchedule(scheduleId)` (validates `scheduleId.toIntOrNull()?.takeIf { it > 0 }`, applies account-guarded optimistic update, calls `reloadAfterWrite { loadBorrowingSchedules() }`).
- In `loadReservations()`, preserve full ISO strings on `dateReserved`, `pickupDeadline`, `waitingExpiresAt`, and `ReservationEvent.at`, and populate `book.coverImageUrl = coverImageUrl(item.coverImagePath, ApiConfig.baseUrl)` (matching `toBook()` line 159).

**Multi-list post-write reload + account-guarded optimistic update pattern** (`DashboardListsRepository.kt`, lines 382-388, 414-425):
```kotlin
    suspend fun reloadAfterRenewal() {
        reloadAfterWrite { loadBorrowingHistory(pages = historyCursor.page) }
        reloadAfterWrite { loadMyBooks() }
        reloadAfterWrite { loadNotifications() }
    }
```
Update `reportLostBook(transactionId)` (lines 414-425):
- Capture `val accountId = auth.session.accountId` before `ApiClient.unwrap(ApiClient.api.reportLostBook(id))`.
- Validate `val id = transactionId.toIntOrNull()?.takeIf { it > 0 } ?: throw ApiException(...)`.
- After the POST succeeds, under `synchronized(auth.sessionWriteLock)` check `if (auth.session.isStillSignedInAs(accountId))` before setting `borrowingHistory[idx] = borrowingHistory[idx].copy(lostReportStatus = "Pending")`.
- Then run `reloadAfterWrite` for all three lists (`D-07`): `loadBorrowingHistory(pages = historyCursor.page)`, `loadClearance()`, and `loadMyBooks()`.
- Do NOT swallow `CancellationException`.

**Facade delegation pattern** (`LibraryRepository.kt`, lines 320-322, 368-375):
```kotlin
    val reservations get() = catalog.reservations
    val reservationsError: String? get() = catalog.reservationsError
    ...
    suspend fun loadReservations() = catalog.loadReservations()
    suspend fun cancelReservation(reservationId: String) = catalog.cancelReservation(reservationId)
```
Mirror this one-line delegation for `borrowingSchedules`, `borrowingSchedulesError`, `cartOutstandingBalance`, `loadBorrowingScheduleDates`, `loadBorrowingSchedules`, `createBorrowingSchedule`, and `cancelBorrowingSchedule`. Leave `refreshStudentData()`'s startup load list unchanged so `RefreshStudentDataTest` is not broken (load borrowing schedules on `ReserveBookScreen` & `ScheduleBorrowingSection` open, matching the web).

---

### 10. `app/src/main/java/dashboard/DashboardRoute.kt` & `DashboardScreen.kt` (route, navigation)

**Analogs:** Existing parameterized route definitions in both files.

**Route + `navArgument` pattern** (`DashboardRoute.kt` lines 6-8, 27-29; `DashboardScreen.kt` lines 620-634):
```kotlin
// DashboardRoute.kt:
object BookDetail : DashboardRoute("book_detail/{bookId}?schedule={schedule}") {
    fun create(bookId: String, scheduleOnOpen: Boolean = false) =
        if (scheduleOnOpen) "book_detail/$bookId?schedule=true" else "book_detail/$bookId"
}

// DashboardScreen.kt:
composable(
    route = DashboardRoute.BookDetail.route,
    arguments = listOf(
        navArgument("bookId") { type = NavType.StringType },
        navArgument("schedule") { type = NavType.BoolType; defaultValue = false },
    )
) { entry ->
    BookDetailScreen(
        bookId = entry.arguments?.getString("bookId").orEmpty(),
        scheduleOnOpen = entry.arguments?.getBoolean("schedule") ?: false,
        onBack = { dashboardNavController.popBackStack() },
        onCartClick = { dashboardNavController.navigate(DashboardRoute.BookCart.route) },
        onViewLocation = { titleId -> dashboardNavController.navigate(DashboardRoute.BookLocation.create(titleId)) },
        onViewReservations = { dashboardNavController.navigate(DashboardRoute.ReserveBook.route) },
    )
}
```
Also wire in `DashboardScreen.kt`:
- `BookCatalogScreen`: `onScheduleClick = { dashboardNavController.navigate(DashboardRoute.BookDetail.create(it, scheduleOnOpen = true)) }`
- `ReserveBookScreen`: `onViewLocation = { titleId -> dashboardNavController.navigate(DashboardRoute.BookLocation.create(titleId)) }`
- `ClearanceScreen`: `onViewActiveLoans = { dashboardNavController.navigate(DashboardRoute.BorrowingHistory.route) }`, `onViewFines = { dashboardNavController.navigate(DashboardRoute.Fines.route) }`

---

### 11. `BookCatalogScreen.kt`, `CatalogViewToggle.kt`, & `BookDetailScreen.kt` (component / screen, CRUD & request-response)

**Analogs:** Self-modification of each file.

**48dp icon button touch-target pattern** (`CatalogViewToggle.kt`, lines 65-90):
```kotlin
    Box(
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(ShapeXl)
            .semantics { this.contentDescription = contentDescription }
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ...,
            modifier = Modifier.size(22.dp)
        )
    }
```
Use this exact `48.dp` touch target for the `Lucide.CalendarDays` schedule shortcut button on both `BookCatalogScreen`'s `ElmsListRow` `trailing` slot (lines 315-320) and `BookCatalogGridTile`'s bottom row (`CatalogViewToggle.kt` lines 121-125). Show when `book.totalCopies > 0`; disable when `libraryClosed || hasUnpaidFines` with reduced alpha (`0.38f`) and descriptive `contentDescription = "Schedule borrowing for ${book.title}"`.

**Inline section placement in `BookDetailScreen.kt`** (lines 109-114):
```kotlin
        book.previewBarcode?.let { barcode ->
            item {
                Spacer(modifier = Modifier.height(12.dp))
                CopyDetailsSection(barcode)
            }
        }
```
Place `ScheduleBorrowingSection` directly after the header when `scheduleOnOpen && scheduling` (matching `BookOverview.tsx`, `D-01`), or inline in the actions block when toggled via the `"Schedule borrowing"` button. Also remove the unused deprecated `PrimaryBlue` import (`BookDetailScreen.kt` line 50) while editing.

---

### 12. `ReserveBookScreen.kt`, `BorrowingHistoryScreen.kt`, & `ClearanceScreen.kt` (component / screen, CRUD)

**Analogs:**
- `ReserveBookScreen.kt` copies filter pills & cover thumbnail rows from `BorrowingHistoryScreen.kt` (lines 254-260, 332-353) and parallel refresh from `LibraryRepository.kt` (lines 400-402).
- `BorrowingHistoryScreen.kt` copies its own `RenewLoanDialog` wiring (lines 84-86, 210-224, 364-377) to replace the old inline `lostTarget` `AlertDialog` (lines 170-208).
- `ClearanceScreen.kt` upgrades its own hero/stat/section cards (lines 102-320) to match `StudentClearancePage.tsx`.

**Filter tab & cover thumbnail pattern** (`BorrowingHistoryScreen.kt`, lines 254-260, 340-346):
```kotlin
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    ElmsPillTab("Active requests", tab == "active", { tab = "active" }, count = activeCount)
    ElmsPillTab("Request history", tab == "history", { tab = "history" }, count = historyCount)
}
```
```kotlin
BookCoverPlaceholder(
    title = reservation.book.title,
    color = Color(reservation.book.coverColor),
    modifier = Modifier.size(52.dp),
    imageUrl = reservation.book.coverImageUrl
)
```

**Parallel load with independent errors on `ReserveBookScreen` (`D-12`)** (combining `LibraryRepository.kt` lines 400-402 + `AuthSessionRepository.kt` lines 504-511):
```kotlin
suspend fun refreshAll() = coroutineScope {
    val schedulesJob = async {
        try { repository.loadBorrowingSchedules(); null }
        catch (c: CancellationException) { throw c }
        catch (e: Exception) { e }
    }
    val reservationsJob = async {
        try { repository.loadReservations(); null }
        catch (c: CancellationException) { throw c }
        catch (e: Exception) { e }
    }
    val errors = listOfNotNull(schedulesJob.await(), reservationsJob.await())
    if (errors.size == 2) throw errors.first()
}
```
Each loader writes its own error field (`borrowingSchedulesError` vs `reservationsError`) via `auth.tracked`, so a failure in one never hides or blocks the other.

**Decoupled dialog state pattern in `BorrowingHistoryScreen.kt`** (lines 84-86, 210-224):
```kotlin
    var renewTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    var renewTitle by rememberSaveable { mutableStateOf("") }
    var renewNotice by remember { mutableStateOf<String?>(null) }
    ...
    renewTargetId?.let { id ->
        RenewLoanDialog(
            transactionId = id,
            title = renewTitle,
            onClose = { ... },
            onRenewed = { ... },
        )
    }
```
Mirror with `lostTargetId` / `lostTargetTitle` in `rememberSaveable` + `lostNotice` (`ElmsBannerTone.Success`) so a list reload or configuration change never orphans the open `ReportLostDialog`.

---

### 13. `PreviewScaffold.kt` & `ScreenPreviews.kt` (fixture, UI preview)

**Analogs:** Self-modification of `PreviewScaffold.kt` (lines 153-252) and `ScreenPreviews.kt` (lines 788-849).

**Light + dark stateless content preview pattern** (`ScreenPreviews.kt`, lines 788-802):
```kotlin
@Preview(name = "Copy details", showBackground = true, showSystemUi = true)
@Composable
private fun CopyDetailsPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview { CopyDetailsContent(PreviewCopy, loading = false, failed = false) }
    }
}

@Preview(name = "Copy details · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun CopyDetailsDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        NestedPreview { CopyDetailsContent(PreviewCopy, loading = false, failed = false) }
    }
}
```
Seed sample `borrowingSchedules`, `ClearanceSchedule` windows, `ClearanceLoanItem` (`accessionNumber`, `overdueHours`), `ClearanceFineItem`, `ClearanceLostBookItem`, and `unpaidOverdueFines: Double` in `PreviewScaffold.kt`, and add Light + Dark `@Preview` functions in `ScreenPreviews.kt` for every Phase 14 screen/dialog so `PreviewActivity` can render them on the emulator with zero production calls (`D-00b`, `D-16`).

---

### 14. New & Updated Unit Tests (`BorrowingScheduleContractTest.kt`, `ReservationsParityTest.kt`, `LostBookReportContractTest.kt`, `ClearanceDtoParsingTest.kt`, `ClearanceScheduleTest.kt`, `WebParityTop5Test.kt`)

**Analog:** `app/src/test/java/com/example/stismartlib/RenewalContractTest.kt` (lines 40-153, 281-333)

**Fake API harness & teardown pattern** (`RenewalContractTest.kt`, lines 41-84):
```kotlin
class RenewalContractTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository

    private val requests = ConcurrentLinkedQueue<String>()
    private val postBodies = ConcurrentLinkedQueue<String>()
    @Volatile private var override: (Request) -> Pair<Int, String>? = { null }

    @Before
    fun setUp() {
        store = FakeSessionStore(signedInSession())
        ApiClient.initialize(store)
        repository = LibraryRepository(store, clock = { 0L })
        repository.session = LibrarySession(isAuthenticated = true, accountId = 1, schoolId = "TEST0001")
        requests.clear()
        postBodies.clear()
        override = { null }
        ApiClient.apiOverride = routedLibraryApi(onRequest = ::record, reply = ::reply)
    }

    @After
    fun tearDown() {
        ApiClient.apiOverride = null
        ApiClient.onSessionEnded = null
    }

    private fun record(request: Request) {
        requests.add("${request.method} ${request.url.encodedPath}")
        if (request.method == "POST") {
            postBodies.add(Buffer().also { request.body?.writeTo(it) }.readUtf8())
        }
    }

    private fun ok(data: String) = 200 to """{"success":true,"data":$data}"""
}
```
Copy this exact harness into `BorrowingScheduleContractTest.kt`, `ReservationsParityTest.kt`, and `LostBookReportContractTest.kt`. Include in every contract test:
1. Request path + JSON body assertion (`postBodies`, `requests`).
2. `reloadAfterWrite` failure-swallow test (like `approvedFailedReloadStillReturnsTheDecision`, lines 281-292).
3. Late-reply sign-out guard test (like `approvedLateReloadAfterSignOutWritesNothing`, lines 294-314).
4. `CancellationException` rethrow test (like `errorsCancellationIsRethrown`, lines 316-332).

---

## Shared Patterns

### Post-Write Reload Safety (`reloadAfterWrite`)
**Source:** `app/src/main/java/data/RepositoryHelpers.kt` (lines 27-39)
**Apply to:** `CatalogRepository.createBorrowingSchedule`, `CatalogRepository.cancelBorrowingSchedule`, `CatalogRepository.cancelReservation`, `DashboardListsRepository.reportLostBook`
```kotlin
internal suspend fun reloadAfterWrite(load: suspend () -> Unit) {
    try {
        load()
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // Swallowed on purpose: see the KDoc.
    }
}
```

### Account-Scoped Loader Guard (`auth.tracked`)
**Source:** `app/src/main/java/data/AuthSessionRepository.kt` (lines 517-540)
**Apply to:** `CatalogRepository.loadBorrowingSchedules`, `CatalogRepository.loadReservations`, `DashboardListsRepository.loadClearance`
```kotlin
internal suspend fun <T> tracked(
    fetch: suspend () -> T,
    setError: (String?) -> Unit = {},
    fallback: String = "",
    apply: (T) -> Unit,
) {
    val accountId = session.accountId
    synchronized(sessionWriteLock) { if (session.isStillSignedInAs(accountId)) setError(null) }
    val value = try {
        fetch()
    } catch (error: Exception) {
        if (error is kotlinx.coroutines.CancellationException) throw error
        synchronized(sessionWriteLock) {
            if (session.isStillSignedInAs(accountId)) setError(userFacingMessage(error, fallback))
        }
        throw error
    }
    synchronized(sessionWriteLock) {
        if (!session.isStillSignedInAs(accountId)) return
        apply(value)
        setError(null)
    }
}
```

### Error Sanitization (`userFacingMessage`)
**Source:** `app/src/main/java/ui/feedback/UserFacingErrors.kt` (lines 23-80, 127-144)
**Apply to:** All Phase 14 screens, dialogs, and repositories (`ScheduleBorrowingSection`, `BorrowingSchedulesSection`, `ReserveBookScreen`, `ReportLostDialog`, `ClearanceScreen`)
```kotlin
fun userFacingMessage(
    error: Throwable,
    fallback: String = "Something went wrong. Please try again.",
): String
```
Never render raw `error.message` or HTTP bodies directly in any `ElmsBanner`.

### Logout State Clearing Gate (`LogoutClearsStateTest`)
**Source:** `app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt` (lines 31, 42-50, 93-122)
**Apply to:** `CatalogRepository.clear()` and `DashboardListsRepository.clear()`
```kotlin
private fun owners(repo: LibraryRepository): List<Any> =
    listOf(repo, repo.auth, repo.profileRepository, repo.printing, repo.lists, repo.catalog, repo.push)
```
Every newly added `mutableStateOf` / `mutableStateListOf` field on `CatalogRepository` (`borrowingSchedules`, `borrowingSchedulesError`, `cartOutstandingBalance`) is automatically discovered by reflection and MUST be reset in `clear()`.

### Design Tokens & Component Reuse
**Source:** `.claude/skills/sti-design-system/SKILL.md` (lines 42-48, 88-136)
**Apply to:** All new and modified Compose files
- Use `MaterialTheme.colorScheme.*` or named tokens from `Color.kt` (`StiBrandBlue`, `AccentYellow`, `WarningOrange`, `ErrorRed`, `SuccessGreen`); zero raw `Color(0xFF…)` literals and zero deprecated `PrimaryBlue*`/`Brand*` aliases.
- Prefer `ui.components` (`PortalUi.kt`: `ElmsSectionCard`, `ElmsPillTab`, `ElmsBanner`, `ElmsEmptyState`, `ElmsLoadingBlock`, `StatusBadge`, `PortalButton`, `StatCard`) and Lucide icons (`com.composables.icons.lucide.*`).
- Minimum `48.dp` touch target for all icon buttons and interactive controls; `4.dp` spacing grid (`8.dp`, `12.dp`, `16.dp`, `20.dp`, `24.dp`).

---

## No Analog Found

None — all 30 files to be created or modified in Phase 14 have direct git-tracked codebase analogs (29 exact, 1 role-match).

---

## Metadata

**Analog search scope:** `app/src/main/java/{components,dashboard,data,network,ui}`, `app/src/test/java/com/example/stismartlib`, `.claude/skills/sti-design-system`
**Files scanned:** 32 tracked source/test files verified via `git ls-files`
**Pattern extraction date:** 2026-12-09
