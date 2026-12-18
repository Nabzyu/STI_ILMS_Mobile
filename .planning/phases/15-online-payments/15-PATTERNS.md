# Phase 15: Online Payments - Pattern Map

**Mapped:** 2026-12-10
**Files analyzed:** 27 (12 new, 15 modified)
**Analogs found:** 26 / 27 (1 partial/new platform construct: Custom Tabs `<queries>` / `CustomTabsIntent`)

> **Important Source-Layout Rule (`sti-design-system/SKILL.md:12`):** Directories under `app/src/main/java/` do **not** mirror package names. Every new file MUST declare the `com.example.stismartlib.*` package matching its sibling files (`network`, `network.dto`, `data`, `data.models`, `ui.payments`, `ui.dashboard.payments`).

## File Classification

| New/Modified File | Status | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|--------|------|-----------|----------------|---------------|
| `gradle/libs.versions.toml` | modified | config | dependency declaration | `gradle/libs.versions.toml` (self) | exact |
| `app/build.gradle.kts` | modified | config | build dependency | `app/build.gradle.kts` (self) | exact |
| `app/src/main/AndroidManifest.xml` | modified | config | intent query declaration | `app/src/main/AndroidManifest.xml` (self) | partial (no existing `<queries>`) |
| `app/src/main/java/network/dto/PaymentDtos.kt` | new | model (DTO) | request-response | `app/src/main/java/network/dto/PrintingDtos.kt` | exact |
| `app/src/main/java/network/dto/LibraryDtos.kt` | modified | model (DTO) | request-response | `app/src/main/java/network/dto/LibraryDtos.kt` (self) | exact |
| `app/src/main/java/network/LibraryApi.kt` | modified | service (API) | request-response | `app/src/main/java/network/LibraryApi.kt` (self) | exact |
| `app/src/main/java/data/models/PaymentModels.kt` | new | model | transform | `app/src/main/java/data/models/LibraryModels.kt` | exact |
| `app/src/main/java/data/models/LibraryModels.kt` | modified | model | transform | `app/src/main/java/data/models/LibraryModels.kt` (self) | exact |
| `app/src/main/java/data/PaymentRules.kt` | new | utility (rules) | transform / polling | `app/src/main/java/data/StatusTone.kt` & `app/src/main/java/data/LiveRefresh.kt` | exact |
| `app/src/main/java/data/PaymentRepository.kt` | new | service (repository) | CRUD / request-response | `app/src/main/java/data/PrintingRepository.kt` | exact |
| `app/src/main/java/data/DashboardListsRepository.kt` | modified | service (repository) | CRUD | `app/src/main/java/data/DashboardListsRepository.kt` (self) | exact |
| `app/src/main/java/data/LibraryRepository.kt` | modified | service (facade) | CRUD / orchestration | `app/src/main/java/data/LibraryRepository.kt` (self) | exact |
| `app/src/main/java/ui/feedback/UserFacingErrors.kt` | modified | utility | transform | `app/src/main/java/ui/feedback/UserFacingErrors.kt` (self) | exact |
| `app/src/main/java/ui/payments/CheckoutTabLauncher.kt` | new | utility (platform) | event-driven (Intent) | `app/src/main/java/ui/files/PdfShare.kt` | role-match |
| `app/src/main/java/dashboard/DashboardRoute.kt` | modified | route | navigation | `app/src/main/java/dashboard/DashboardRoute.kt` (self) | exact |
| `app/src/main/java/dashboard/DashboardScreen.kt` | modified | screen (router) | navigation | `app/src/main/java/dashboard/DashboardScreen.kt` (self) | exact |
| `app/src/main/java/dashboard/account/FinesScreen.kt` | modified | screen | CRUD / request-response | `app/src/main/java/dashboard/account/FinesScreen.kt` (self) | exact |
| `app/src/main/java/dashboard/payments/PaymentAction.kt` | new | component | CRUD / request-response | `app/src/main/java/dashboard/account/FinesScreen.kt` & `app/src/main/java/components/AppDialog.kt` | role-match |
| `app/src/main/java/dashboard/payments/PaymentReviewDialog.kt` | new | component (dialog) | request-response | `app/src/main/java/dashboard/history/RenewLoanDialog.kt` | exact |
| `app/src/main/java/dashboard/payments/PaymentResultScreen.kt` | new | screen | polling / request-response | `app/src/main/java/dashboard/research/ResearchDetailScreen.kt` & `app/src/main/java/data/LiveRefresh.kt` | role-match |
| `app/src/main/java/ui/preview/PreviewScaffold.kt` | modified | preview fixture | test/preview seed | `app/src/main/java/ui/preview/PreviewScaffold.kt` (self) | exact |
| `app/src/main/java/ui/preview/ScreenPreviews.kt` | modified | component (preview) | preview rendering | `app/src/main/java/ui/preview/ScreenPreviews.kt` (self) | exact |
| `app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt` | modified | test | state reflection | `app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt` (self) | exact |
| `app/src/test/java/com/example/stismartlib/PaymentEligibilityAndDtoTest.kt` | new | test | transform / parsing | `app/src/test/java/com/example/stismartlib/FinesParityTest.kt` | exact |
| `app/src/test/java/com/example/stismartlib/PaymentCheckoutRulesTest.kt` | new | test | transform (pure rules) | `app/src/test/java/com/example/stismartlib/RenewalContractTest.kt` | role-match |
| `app/src/test/java/com/example/stismartlib/PaymentRepositoryContractTest.kt` | new | test | request-response | `app/src/test/java/com/example/stismartlib/RenewalContractTest.kt` | exact |
| `app/src/test/java/com/example/stismartlib/PaymentResultContractTest.kt` | new | test | polling / request-response | `app/src/test/java/com/example/stismartlib/LiveRefreshTest.kt` & `app/src/test/java/com/example/stismartlib/RenewalContractTest.kt` | exact |

---

## Pattern Assignments

### 1. `gradle/libs.versions.toml` & `app/build.gradle.kts` (config, dependency declaration)

**Analog:** `gradle/libs.versions.toml` (lines 1-59) & `app/build.gradle.kts` (lines 96-125)

**Version catalog pattern** (`gradle/libs.versions.toml` lines 19-20, 53-54):
```toml
[versions]
securityCrypto = "1.1.0"
browser = "1.9.0"

[libraries]
androidx-security-crypto = { group = "androidx.security", name = "security-crypto", version.ref = "securityCrypto" }
androidx-browser = { group = "androidx.browser", name = "browser", version.ref = "browser" }
```

**Gradle dependency block** (`app/build.gradle.kts` lines 117-120):
```kotlin
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.browser)
```

---

### 2. `app/src/main/java/network/dto/PaymentDtos.kt` (model/DTO, request-response)

**Analog:** `app/src/main/java/network/dto/PrintingDtos.kt` (lines 1-97) & `app/src/main/java/network/dto/LibraryDtos.kt` (lines 300-340)

**Package & nullable DTO pattern** (`app/src/main/java/network/dto/LibraryDtos.kt` lines 300-329):
```kotlin
package com.example.stismartlib.network.dto

/** `GET user/service-charges` row. */
data class ServiceChargeDto(
    val chargeId: Long? = null,
    val description: String? = null,
    val assessed: Double? = null,
    val paid: Double? = null,
    val balance: Double? = null,
    val status: String? = null,
)
```
**Key conventions to copy:**
- Package is `com.example.stismartlib.network.dto`.
- Every response DTO property is nullable with `= null` default so missing/optional fields from the server never break Gson decoding.
- Request DTOs (`PaymentQuoteRequest`, `PaymentCheckoutRequest`) use exact camelCase field names matching backend `payments.validation.ts`; keep `amount: String? = null` so default Gson omits the `"amount"` key when `null` (critical — server rejects `"amount": null`).

---

### 3. `app/src/main/java/network/dto/LibraryDtos.kt` (modified, model/DTO)

**Analog:** `app/src/main/java/network/dto/LibraryDtos.kt` (lines 299-330)

**Existing definitions to extend** (lines 300-329):
```kotlin
data class ServiceChargeDto(
    val chargeId: Long? = null,
    val description: String? = null,
    val assessed: Double? = null,
    val paid: Double? = null,
    val balance: Double? = null,
    val status: String? = null,
    // Add: val receipts: List<ServiceChargeReceiptDto>? = null
)

data class FineObligationDto(
    val id: String? = null,
    val fineId: Int? = null,
    val type: String? = null,
    val typeLabel: String? = null,
    val title: String? = null,
    val reason: String? = null,
    val assessed: Double? = null,
    val paid: Double? = null,
    val adjusted: Double? = null,
    val balance: Double? = null,
    val status: String? = null,
    val occurredAt: String? = null,
    // Add: val lostBookReportId: Int? = null,
    // Add: val paymentAllowed: Boolean? = null,
    // Add: val localPaymentId: String? = null,
)
```

---

### 4. `app/src/main/java/network/LibraryApi.kt` (modified, service/API)

**Analog:** `app/src/main/java/network/LibraryApi.kt` (lines 191-235, 310-325)

**Retrofit endpoint patterns** (lines 191-200, 233-235, 313-319):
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

    @GET("api/v1/user/service-charges")
    suspend fun serviceCharges(@Query("page") page: Int = 1): Response<ApiEnvelope<List<ServiceChargeDto>>>

    @GET("api/v1/fines/receipts/{receiptId}.pdf")
    suspend fun fineReceiptPdf(@Path("receiptId") receiptId: Long): Response<ResponseBody>

    @GET("api/v1/printing/receipts/{receiptId}/pdf")
    suspend fun printReceiptPdf(
        @Path("receiptId") receiptId: Int,
    ): Response<ResponseBody>
```

**Empty-body POST pattern** (lines 99-100):
```kotlin
    @POST("api/v1/auth/activity")
    suspend fun sessionActivity(@Body body: Map<String, String> = emptyMap()): Response<ApiEnvelope<SessionActivityData>>
```
Copy this `@Body body: Map<String, String> = emptyMap()` signature for `syncPayments`, `checkPayment`, `resumePayment`, and `cancelPayment`. Add `serviceChargeReceiptPdf` at `api/v1/user/service-charges/receipts/{receiptId}/pdf` returning `Response<ResponseBody>`.

---

### 5. `app/src/main/java/data/models/PaymentModels.kt` & `LibraryModels.kt` (model, transform)

**Analog:** `app/src/main/java/data/models/LibraryModels.kt` (lines 181-231)

**Model & enum pattern** (`app/src/main/java/data/models/LibraryModels.kt` lines 187-218):
```kotlin
package com.example.stismartlib.data.models

data class FineRecord(
    val id: String,
    val bookTitle: String,
    val amount: Double,
    val reason: String,
    val dateIssued: String,
    val paymentStatus: FineStatus,
    val paymentDate: String?,
    val type: String = "",
    val assessed: Double = amount,
    /** Paid plus adjusted, as the web Paid column. */
    val paid: Double = 0.0,
    val adjusted: Double = 0.0,
    val balance: Double = 0.0,
    val typeLabel: String = "",
    val statusLabel: String = "",
    /** The server's raw timestamp, formatted by the screen in library time. */
    val occurredAt: String? = null,
    // Add with defaults so existing PreviewScaffold/test constructors keep compiling:
    // val fineId: Int? = null,
    // val lostBookReportId: Int? = null,
    // val paymentAllowed: Boolean = false,
    // val localPaymentId: String? = null,
)

data class ServiceCharge(
    val id: String,
    val description: String,
    val assessed: Double,
    val paid: Double,
    val balance: Double,
    val status: String,
    // Add with default: val receipts: List<ServiceChargeReceipt> = emptyList(),
)
```

---

### 6. `app/src/main/java/data/PaymentRules.kt` (utility/rules, transform & polling)

**Analogs:** `app/src/main/java/data/StatusTone.kt` (lines 1-37) & `app/src/main/java/data/LiveRefresh.kt` (lines 18-41)

**Pure Kotlin mapping rules pattern** (`app/src/main/java/data/StatusTone.kt` lines 22-37):
```kotlin
package com.example.stismartlib.data

private val SeparatorRuns = Regex("[\\s-]+")

/** Port of the web's resolveStatusTone (components/ui.tsx); unknown statuses are neutral. */
fun resolveStatusTone(raw: String?): StatusTone {
    val key = raw.orEmpty().trim().lowercase().replace(SeparatorRuns, "_")
    return when (key) {
        in ErrorStatuses -> StatusTone.Error
        in WarningStatuses -> StatusTone.Warning
        in SuccessStatuses -> StatusTone.Success
        in InfoStatuses -> StatusTone.Info
        else -> StatusTone.Neutral
    }
}
```

**Testable polling loop with injectable `pause` & `CancellationException` rethrow** (`app/src/main/java/data/LiveRefresh.kt` lines 25-41):
```kotlin
internal suspend fun pollForever(
    everyMs: Long,
    load: suspend () -> Unit,
    pause: suspend (Long) -> Unit = { delay(it) },
) {
    var failures = 0
    while (true) {
        failures = try {
            load()
            0
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            failures + 1
        }
        pause(nextPollDelayMs(failures, everyMs))
    }
}
```
Copy this exact injectable `pause: suspend (Long) -> Unit = { delay(it) }` design for `runPaymentAutoChecks(maxChecks = 4, delayMs = 15_000L, ...)` so `PaymentResultContractTest` verifies the 4×15 s auto-check cap deterministically without sleeping! Keep `PaymentRules.kt` 100% pure Kotlin (`java.net.URI`, `BigDecimal`/integer centavo parsing, `Regex`) with zero `android.*` imports.

---

### 7. `app/src/main/java/data/PaymentRepository.kt` (service/repository, CRUD / request-response)

**Analog:** `app/src/main/java/data/PrintingRepository.kt` (lines 74-247) & `app/src/main/java/data/DashboardListsRepository.kt` (lines 280-285, 396-421)

**Imports & class header pattern** (`app/src/main/java/data/PrintingRepository.kt` lines 1-22, 74-90):
```kotlin
package com.example.stismartlib.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.ui.feedback.userFacingMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PrintingRepository(private val auth: AuthSessionRepository) {
    // IMPORTANT: PaymentRepository MUST use mutableStateOf<Map<...>>(emptyMap()) (not SnapshotStateMap)
    // so LogoutClearsStateTest reflection discovers and verifies every state field.
```

**Tracked load + late-reply guard pattern** (`app/src/main/java/data/PrintingRepository.kt` lines 99-108):
```kotlin
    suspend fun loadPrintHistory() = withContext(Dispatchers.IO) {
        auth.tracked(
            fetch = { ApiClient.unwrap(ApiClient.api.printRequests()).map { it.toPrintRequest() } },
            setError = { printHistoryError = it },
            fallback = "Your print requests could not be loaded.",
        ) { rows ->
            printHistory.clear()
            printHistory.addAll(rows)
        }
    }
```

**PDF download & error handling pattern** (`app/src/main/java/data/DashboardListsRepository.kt` lines 280-284):
```kotlin
    suspend fun loadFineReceiptPdf(receiptId: String): ByteArray = withContext(Dispatchers.IO) {
        val id = receiptId.toLongOrNull()
            ?: throw ApiException("This receipt could not be downloaded.")
        downloadPdf { ApiClient.api.fineReceiptPdf(id) }
    }
```

**Write with `CancellationException` rethrow & `reloadAfterWrite` pattern** (`app/src/main/java/data/PrintingRepository.kt` lines 190-221):
```kotlin
    suspend fun submitPrint(...) = withContext(Dispatchers.IO) {
        isPrintSubmitting = true
        printActionError = null
        try {
            ...
            ApiClient.unwrap(ApiClient.api.submitPrintRequest(...))
            reloadAfterWrite { loadPrintHistory() }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            printActionError = userFacingMessage(error, "Unable to submit the print request.")
            throw error
        } finally {
            isPrintSubmitting = false
        }
    }
```

**Sign-out reset pattern** (`app/src/main/java/data/PrintingRepository.kt` lines 236-247):
```kotlin
    /** Moved out of the facade's sign-out reset; the facade calls this from clearFeatureData(). */
    internal fun clear() {
        optionsByTarget = emptyMap()
        activeResult = null
        // reset every MutableState field declared in PaymentRepository
    }
```

---

### 8. `app/src/main/java/data/DashboardListsRepository.kt` (modified, service/repository)

**Analog:** `app/src/main/java/data/DashboardListsRepository.kt` (lines 280-285, 547-582)

**DTO-to-model mapper pattern** (lines 547-581):
```kotlin
internal fun FineObligationDto.toFineRecord(): FineRecord {
    ...
    return FineRecord(
        ...
        occurredAt = occurredAt,
        fineId = fineId,
        lostBookReportId = lostBookReportId,
        paymentAllowed = paymentAllowed == true,
        localPaymentId = localPaymentId?.takeIf { it.isNotBlank() },
    )
}

internal fun ServiceChargeDto.toServiceCharge(): ServiceCharge? {
    val id = chargeId ?: return null
    return ServiceCharge(
        id = id.toString(),
        description = description.orEmpty(),
        assessed = assessed ?: 0.0,
        paid = paid ?: 0.0,
        balance = balance ?: 0.0,
        status = status.orEmpty(),
        receipts = receipts.orEmpty().mapNotNull { it.toServiceChargeReceipt() },
    )
}
```
Also add `loadServiceChargeReceiptPdf(receiptId: String): ByteArray` right beside `loadFineReceiptPdf` (lines 280-284) using `downloadPdf { ApiClient.api.serviceChargeReceiptPdf(id) }`.

---

### 9. `app/src/main/java/data/LibraryRepository.kt` (modified, service/facade)

**Analog:** `app/src/main/java/data/LibraryRepository.kt` (lines 53-60, 175-216, 414-450)

**Feature-repo instantiation & logout hook pattern** (lines 53-59, 444-450):
```kotlin
    internal val auth: AuthSessionRepository = AuthSessionRepository(sessionStore, clock, pushSignOutStep = { push.signOutStep(it) }) { clearFeatureData() }
    internal val profileRepository = ProfileRepository(auth, sessionStore)
    internal val printing = PrintingRepository(auth)
    internal val lists = DashboardListsRepository(auth)
    internal val catalog = CatalogRepository(auth, lists)
    internal val push: PushRepository = PushRepository(auth, pushClient, pushChoices, pushDebugAvailable, pushTray)
    internal val payments = PaymentRepository(auth) { reloadAfterPaymentSucceeded() }
...
    private fun clearFeatureData() {
        catalog.clear()
        lists.clear()
        printing.clear()
        profileRepository.clear()
        push.clear()
        payments.clear()
    }
```

**Parallel multi-list reload pattern** (`app/src/main/java/data/LibraryRepository.kt` lines 414-436 + `reloadAfterWrite`):
```kotlin
    suspend fun reloadAfterPaymentSucceeded() = withContext(Dispatchers.IO) {
        if (!session.isAuthenticated) return@withContext
        coroutineScope {
            listOf<suspend () -> Unit>(
                { reloadAfterWrite { lists.loadFines() } },
                { reloadAfterWrite { lists.loadServiceCharges() } },
                { reloadAfterWrite { lists.loadClearance() } },
                { reloadAfterWrite { printing.loadPrintHistory() } },
                { reloadAfterWrite { catalog.loadCartState() } },
            ).map { task -> async { task() } }.awaitAll()
        }
    }
```

---

### 10. `app/src/main/java/ui/feedback/UserFacingErrors.kt` (modified, utility)

**Analog:** `app/src/main/java/ui/feedback/UserFacingErrors.kt` (lines 23-80)

**Error code mapping pattern** (lines 27-75):
```kotlin
    return when (error) {
        is ApiException -> when (error.code) {
            ...
            "RENEWAL_REQUEST_KEY_CONFLICT" ->
                "This renewal could not be completed. Close this window and try again."
            // Add all 18 payment server codes from 15-RESEARCH.md Section 4 here:
            // "PAYMENT_RATE_LIMIT" -> "Wait a moment before reviewing another payment."
            // "PAYMENT_ALREADY_ACTIVE" -> "A payment is already being prepared for this bill. Open its existing payment review."
            // ...
            in SessionEndingCodes, SESSION_IDLE_CODE ->
                sessionEndedMessage(error.code)
            else -> otherApiMessage(error, fallback)
        }
        is IOException ->
            "Unable to reach the library service. Check your internet connection and try again."
        else -> fallback
    }
```

---

### 11. `app/src/main/java/ui/payments/CheckoutTabLauncher.kt` (utility/platform, event-driven)

**Analog:** `app/src/main/java/ui/files/PdfShare.kt` (lines 1-19)

**Platform Intent helper pattern** (`app/src/main/java/ui/files/PdfShare.kt` lines 1-19):
```kotlin
package com.example.stismartlib.ui.files

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** Saves [bytes] to the app cache and opens the share sheet (open, save, or send the PDF). */
fun sharePdf(context: Context, bytes: ByteArray, fileName: String, chooserTitle: String) {
    val file = File(context.cacheDir, fileName)
    file.writeBytes(bytes)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val share = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(share, chooserTitle))
}
```
Follow this top-level function-with-`Context` convention in `package com.example.stismartlib.ui.payments`: `fun launchCheckoutTab(context: Context, verifiedUrl: String): String?` using `CustomTabsClient.getPackageName` + `CustomTabsIntent` (`StiBrandBlue.toArgb()`, `setShowTitle(true)`), falling back to `Intent(Intent.ACTION_VIEW, uri)` and returning a user-facing error message on `ActivityNotFoundException` (never a `WebView`). Pair with `<queries>` for `android.support.customtabs.action.CustomTabsService` in `AndroidManifest.xml`.

---

### 12. `app/src/main/java/dashboard/DashboardRoute.kt` & `DashboardScreen.kt` (route & navigation)

**Analog:** `app/src/main/java/dashboard/DashboardRoute.kt` (lines 12-14, 29-31) & `app/src/main/java/dashboard/DashboardScreen.kt` (lines 715-739)

**Parameterized route pattern** (`DashboardRoute.kt` lines 12-14):
```kotlin
    object ResearchDetail : DashboardRoute("research_detail/{researchId}") {
        fun create(researchId: String) = "research_detail/$researchId"
    }
    // Copy for PaymentResult:
    // object PaymentResult : DashboardRoute("payment_result/{paymentId}") {
    //     fun create(paymentId: String) = "payment_result/$paymentId"
    // }
```

**NavHost registration & callback wiring** (`DashboardScreen.kt` lines 715-739):
```kotlin
                    composable(
                        route = DashboardRoute.ResearchDetail.route,
                        arguments = listOf(navArgument("researchId") { type = NavType.StringType })
                    ) { entry ->
                        ResearchDetailScreen(
                            researchId = entry.arguments?.getString("researchId").orEmpty(),
                            onBack = { dashboardNavController.popBackStack() }
                        )
                    }
                    ...
                    composable(DashboardRoute.Fines.route) {
                        FinesScreen(
                            // Add: onOpenPaymentResult = { paymentId ->
                            //     dashboardNavController.navigate(DashboardRoute.PaymentResult.create(paymentId))
                            // }
                        )
                    }
```
For `PaymentResultScreen`'s `onBackToFines`, pop cleanly back to `Fines` (`if (!dashboardNavController.popBackStack(DashboardRoute.Fines.route, inclusive = false)) dashboardNavController.openStackedRoute(DashboardRoute.Fines.route)`).

---

### 13. `app/src/main/java/dashboard/account/FinesScreen.kt` (modified, screen)

**Analog:** `app/src/main/java/dashboard/account/FinesScreen.kt` (lines 54-277)

**Existing screen structure & PDF share pattern** (lines 67-82, 134-156):
```kotlin
    var chargesLoaded by remember { mutableStateOf(false) }
    val reload: suspend () -> Unit = {
        // Add best-effort orNullOnFailure { repository.syncPayments() } before loading lists (D-14)
        orNullOnFailure { repository.loadServiceCharges() }
        chargesLoaded = true
        repository.loadFines()
    }

    // The web refreshes payments on a 30 s timer while the page is visible.
    LiveRefresh(accountId = repository.session.accountId, everyMs = 30_000L, load = reload)

    ElmsPullRefresh(
        onRefresh = reload,
        onRefreshError = { refreshError = it },
    ) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { ... }
    }
```
```kotlin
                        if (downloadingId != null) return@FineReceiptsSection
                        downloadingId = receipt.id
                        receiptError = null
                        scope.launch {
                            try {
                                val bytes = repository.loadFineReceiptPdf(receipt.id)
                                sharePdf(context, bytes, "${receipt.number}.pdf", "Share receipt PDF")
                            } catch (error: Exception) {
                                receiptError = userFacingMessage(error, "Unable to download the receipt.")
                            } finally {
                                downloadingId = null
                            }
                        }
```
Reuse this exact `downloadingId` single-flight guard + `sharePdf()` pattern for service-charge `"Payment records (N)"` and `PaymentStatusPanel`'s `"Download payment record"`.

---

### 14. `app/src/main/java/dashboard/payments/PaymentReviewDialog.kt` (component/dialog, request-response)

**Analog:** `app/src/main/java/dashboard/history/RenewLoanDialog.kt` (lines 33-95, 136-228) & `app/src/main/java/components/AppDialog.kt` (lines 114-127)

**Idempotent `requestKey` + stateless state/content split** (`RenewLoanDialog.kt` lines 136-185):
```kotlin
@Composable
fun RenewLoanDialog(
    transactionId: String,
    title: String,
    onClose: (reload: Boolean) -> Unit,
    onRenewed: (RenewalDecision) -> Unit,
) {
    val repository = rememberLibraryRepository()
    val scope = rememberCoroutineScope()
    val requestKey = rememberSaveable(transactionId) { UUID.randomUUID().toString() }
    var state by remember { mutableStateOf(RenewDialogState(...)) }
    ...
    RenewLoanDialogContent(
        title = title,
        state = state,
        onConfirm = { ... },
        onClose = { ... },
    )
}
```
**Full-width non-dismissible Dialog container** (`AppDialog.kt` lines 114-127):
```kotlin
    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !busy,
            dismissOnClickOutside = !busy,
        ),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) { ... }
    }
```
**Key conventions to copy:**
- Split stateful `PaymentReviewDialog(...)` from stateless `internal fun PaymentReviewContent(...)` so `ScreenPreviews.kt` can render light/dark/1.3x previews directly without live API calls (matching `RenewLoanDialogContent` & `ReportLostDialogContent`).
- Persist `savedRequestQuoteId` and `savedRequestKey` via `rememberSaveable` so retrying checkout for the same `quote.paymentId` (or rotating) sends the exact same UUID `requestKey`, and changing `quote.paymentId` regenerates it (D-08).
- Always rethrow `CancellationException` in quote/checkout coroutine blocks.

---

### 15. `app/src/main/java/dashboard/payments/PaymentAction.kt` (component, CRUD / request-response)

**Analogs:** `app/src/main/java/dashboard/account/FinesScreen.kt` (lines 162-276) & `app/src/main/java/components/AppDialog.kt` (lines 97-208)

**Shared component & Lucide icon conventions** (`FinesScreen.kt` lines 3, 31-51, 259-275):
```kotlin
package com.example.stismartlib.ui.dashboard.payments

import com.composables.icons.lucide.*
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsBannerTone
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.SectionCard
import com.example.stismartlib.ui.components.StatusBadge
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.theme.semanticColors
```
- Use `MaterialTheme.semanticColors` (`success`, `warning`, `info`, `neutral`, `error`) for `PaymentStateIcon` and `PaymentStatusPanel` accents — zero raw `Color(0xFF...)`.
- Expose stateless `OnsitePaymentInfoDialogContent` (or `OnsitePaymentInfoDialog` previewable in `ScreenPreviews.kt`) using `Dialog` + `SectionCard`/`Card` and `PortalButton` (never legacy `PrimaryBlue` from `AppDialog.kt`).

---

### 16. `app/src/main/java/dashboard/payments/PaymentResultScreen.kt` (screen, polling / request-response)

**Analogs:** `app/src/main/java/dashboard/research/ResearchDetailScreen.kt` (lines 42-104) & `app/src/main/java/data/LiveRefresh.kt` (lines 48-57)

**Stacked detail screen layout** (`ResearchDetailScreen.kt` lines 68-103):
```kotlin
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        item {
            // Top back action + hero icon/heading/subtitle
        }
        item {
            Spacer(modifier = Modifier.height(16.dp))
            SectionCard {
                Text("Service", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(serviceLabel, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                ...
            }
        }
    }
```

**Foreground lifecycle-scoped polling** (`LiveRefresh.kt` lines 49-56):
```kotlin
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(paymentId, shouldPoll) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            runPaymentAutoChecks(maxChecks = 4, delayMs = 15_000L, ...)
        }
    }
```
Combine with a `DisposableEffect(paymentId, lifecycleOwner)` listening for `Lifecycle.Event.ON_STOP` → `wasStopped = true` and `Lifecycle.Event.ON_RESUME` → if `wasStopped` re-run `checkOrRead(paymentId)` so returning from Chrome Custom Tab always triggers an authoritative server check without double-firing on initial open (D-10). Split stateful `PaymentResultScreen` from stateless `internal fun PaymentResultContent(...)` for deterministic light/dark/1.3x previews.

---

### 17. `app/src/main/java/ui/preview/PreviewScaffold.kt` & `ScreenPreviews.kt` (previews)

**Analog:** `app/src/main/java/ui/preview/PreviewScaffold.kt` (lines 250-266) & `app/src/main/java/ui/preview/ScreenPreviews.kt` (lines 922-1010)

**Seeded repository preview pattern** (`PreviewScaffold.kt` lines 250-265):
```kotlin
    if (repository.fines.isEmpty()) {
        repository.fines.add(
            FineRecord(
                id = "preview-fine-1",
                bookTitle = sampleBook.title,
                amount = 25.0,
                reason = "Overdue",
                dateIssued = "2026-09-20",
                paymentStatus = FineStatus.UNPAID,
                paymentDate = null,
                type = "Overdue",
                assessed = 40.0,
                paid = 15.0,
                // Extend with balance, fineId, paymentAllowed, plus LostBook + ServiceCharge + seeded payment options
            ),
        )
    }
```

**Light & Dark stateless dialog/screen preview pattern** (`ScreenPreviews.kt` lines 922-956):
```kotlin
@Preview(name = "Report lost dialog", showBackground = true, showSystemUi = true)
@Composable
private fun ReportLostDialogPreview() {
    PreviewApp(seedSampleData = false) {
        NestedPreview {
            ReportLostDialogContent(...)
        }
    }
}

@Preview(name = "Report lost dialog · Dark", showBackground = true, showSystemUi = true)
@Composable
private fun ReportLostDialogDarkPreview() {
    PreviewApp(seedSampleData = false, darkTheme = true) {
        NestedPreview {
            ReportLostDialogContent(...)
        }
    }
}
```
Notice `PreviewApp(seedSampleData = false, darkTheme = true)` + `NestedPreview { ... }` for stateless dialog/result previews, and `PreviewApp(darkTheme = true)` for repository-seeded `FinesScreen` previews — zero network calls and zero production writes (D-16, PAY-07).

---

### 18. Tests (`LogoutClearsStateTest.kt` & 4 new `Payment*Test.kt` files)

**Analogs:**
- `app/src/test/java/com/example/stismartlib/LogoutClearsStateTest.kt` (lines 30-50)
- `app/src/test/java/com/example/stismartlib/RenewalContractTest.kt` (lines 41-153, 226-332)
- `app/src/test/java/com/example/stismartlib/FinesParityTest.kt` (lines 27-222)
- `app/src/test/java/com/example/stismartlib/LiveRefreshTest.kt` (lines 44-97)

**`LogoutClearsStateTest` owner registration** (`LogoutClearsStateTest.kt` line 31):
```kotlin
    /** Every object that declares session-scoped Compose state; add each new feature repository here. */
    private fun owners(repo: LibraryRepository): List<Any> =
        listOf(repo, repo.auth, repo.profileRepository, repo.printing, repo.lists, repo.catalog, repo.push, repo.payments)
```

**Fake-API contract test harness** (`RenewalContractTest.kt` lines 41-84):
```kotlin
class PaymentRepositoryContractTest {
    private lateinit var store: FakeSessionStore
    private lateinit var repository: LibraryRepository
    private val requests = ConcurrentLinkedQueue<String>()
    private val postBodies = ConcurrentLinkedQueue<String>()

    @Volatile
    private var override: (Request) -> Pair<Int, String>? = { null }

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
}
```

**Deterministic polling test double** (`LiveRefreshTest.kt` lines 45-51):
```kotlin
    private class StopAfter(private val limit: Int) {
        val delays = mutableListOf<Long>()
        suspend fun pause(ms: Long) {
            if (delays.size >= limit) throw CancellationException("stop")
            delays += ms
        }
    }
```

**Late-reply after sign-out test pattern** (`FinesParityTest.kt` lines 117-140):
```kotlin
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        ApiClient.apiOverride = routedLibraryApi { request ->
            if (request.url.encodedPath == "/api/v1/user/payments/options") {
                started.countDown()
                release.await(10, TimeUnit.SECONDS)
                200 to optionsJson
            } else {
                404 to """{"success":false}"""
            }
        }
        runBlocking {
            val load = launch(Dispatchers.Default) { runCatching { repository.loadPaymentOptions(...) } }
            assertTrue(started.await(10, TimeUnit.SECONDS))
            repository.logout()
            release.countDown()
            load.join()
        }
        assertTrue(repository.paymentOptionsByTarget.isEmpty())
```

---

## Shared Patterns

### Authentication & Late-Reply Guard (WR-02 / D-00a)
**Source:** `app/src/main/java/data/AuthSessionRepository.kt` (lines 517-540)
**Apply to:** `PaymentRepository` (`loadPaymentOptions`, `checkOrReadPayment`, `syncPayments`, etc.) and `LibraryRepository.reloadAfterPaymentSucceeded`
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

### Reload After Write & PDF Download (WR-01 / WR-04)
**Source:** `app/src/main/java/data/RepositoryHelpers.kt` (lines 8-39)
**Apply to:** `PaymentRepository`, `DashboardListsRepository`, `LibraryRepository`
```kotlin
internal suspend fun downloadPdf(call: suspend () -> Response<ResponseBody>): ByteArray {
    val response = call()
    if (!response.isSuccessful) {
        val code = ApiClient.endSessionIfNeeded(response)
        throw ApiException(
            message = when (response.code()) {
                404 -> "This feature is not available right now."
                401 -> "Sign-in is required."
                403 -> "You do not have access to this action."
                else -> "Unable to download the receipt."
            },
            code = code,
            httpStatus = response.code(),
        )
    }
    return response.body()?.bytes()
        ?: throw ApiException("The receipt PDF was empty.")
}

internal suspend fun reloadAfterWrite(load: suspend () -> Unit) {
    try {
        load()
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // Swallowed on purpose: a failed reload must not report an accepted write as failed.
    }
}
```

### Currency & Timestamp Formatting
**Source:** `app/src/main/java/ui/format/Money.kt` (lines 10-15) & `app/src/main/java/ui/format/LibraryDates.kt` (`formatManilaDateTime`, `formatDateMedium`)
**Apply to:** `PaymentRules.kt`, `PaymentAction.kt`, `PaymentReviewDialog.kt`, `PaymentResultScreen.kt`, `FinesScreen.kt`
```kotlin
fun formatPeso(amount: Double): String {
    val digits = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US)).format(kotlin.math.abs(amount))
    val sign = if (amount < 0 && digits.any { it in '1'..'9' }) "-" else ""
    return "$sign$PesoSign$digits"
}
```

### Dark-Mode Legible Links & Semantic Tones
**Source:** `app/src/main/java/components/PortalUi.kt` (lines 785-789) & `.claude/skills/sti-design-system/SKILL.md` (lines 46-52)
**Apply to:** All new payment composables (`PaymentAction.kt`, `PaymentReviewDialog.kt`, `PaymentResultScreen.kt`, `FinesScreen.kt`)
```kotlin
@Composable
fun linkInk(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) MaterialTheme.colorScheme.onSurface
    else MaterialTheme.colorScheme.primary
```
- Never write raw `Color(0xFF...)` in screens/composables; use `MaterialTheme.colorScheme.*`, `MaterialTheme.semanticColors.*`, `linkInk()`, `ElmsBanner`, `PortalButton`, `SectionCard`, `StatusBadge`, and `com.composables.icons.lucide.*`.

### Fake-API Test Doubles (PAY-07)
**Source:** `app/src/test/java/com/example/stismartlib/support/TestDoubles.kt` (lines 19-128)
**Apply to:** All 4 new `Payment*Test.kt` suites — use `FakeSessionStore`, `signedInSession()`, and `routedLibraryApi(...)` exclusively so zero real network traffic or production writes ever happen.

---

## No Analog Found

Files or constructs with no exact match in the codebase (planner should use `15-RESEARCH.md` patterns directly):

| File | Role | Data Flow | Reason |
|------|------|-----------|--------|
| `app/src/main/AndroidManifest.xml` (`<queries>` block) | config | package visibility | Manifest currently has no `<queries>` element; use `15-RESEARCH.md` Pattern 3 (`android.support.customtabs.action.CustomTabsService` intent query for Android 11+ / `targetSdk 36`). |
| `app/src/main/java/ui/payments/CheckoutTabLauncher.kt` (`CustomTabsIntent` branch) | utility (platform) | event-driven | `PdfShare.kt` provides the `Context` + `Intent` helper pattern, but `androidx.browser:browser` (`CustomTabsClient` / `CustomTabsIntent`) is newly added in Phase 15; follow `15-RESEARCH.md` Pattern 3 verbatim. |

---

## Metadata

**Analog search scope:** `app/src/main/java/`, `app/src/test/java/com/example/stismartlib/`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml` (all verified git-tracked via `git ls-files`)
**Files scanned:** 20 codebase files read directly + 220 tracked files enumerated via `git ls-files`
**Pattern extraction date:** 2026-12-10
