package com.example.stismartlib.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.stismartlib.data.models.MoneyOutRecord
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentMethod
import com.example.stismartlib.data.models.PaymentOptions
import com.example.stismartlib.data.models.PaymentOptionsState
import com.example.stismartlib.data.models.PaymentRecord
import com.example.stismartlib.data.models.PaymentTargetKey
import com.example.stismartlib.data.models.PaymentTransaction
import com.example.stismartlib.data.models.RefundOptions
import com.example.stismartlib.data.models.RefundQuote
import com.example.stismartlib.data.models.RefundRequest
import com.example.stismartlib.data.models.TransactionFilter
import com.example.stismartlib.data.models.TransactionMeta
import com.example.stismartlib.data.models.TransactionSummary
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import com.example.stismartlib.network.SessionEndingCodes
import com.example.stismartlib.network.dto.PaymentCheckoutRequest
import com.example.stismartlib.network.dto.PaymentDto
import com.example.stismartlib.network.dto.PaymentMethodDto
import com.example.stismartlib.network.dto.PaymentOptionsDto
import com.example.stismartlib.network.dto.MoneyOutRecordDto
import com.example.stismartlib.network.dto.PaymentQuoteRequest
import com.example.stismartlib.network.dto.RefundRequestBody
import com.example.stismartlib.network.dto.WithdrawRefundBody
import com.example.stismartlib.network.dto.RefundRequestDto
import com.example.stismartlib.network.dto.RefundRequestOptionsDto
import com.example.stismartlib.network.dto.TransactionDto
import com.example.stismartlib.network.dto.TransactionSummaryDto
import com.example.stismartlib.ui.feedback.sanitizeApiMessage
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The signed-in account's online payment options cache, active payment result, and checkout/check/
 * resume/cancel/sync operations. All session-scoped Compose state uses [MutableState] (never
 * `SnapshotStateMap`) so `LogoutClearsStateTest` reflects over and verifies every field on sign-out.
 */
class PaymentRepository(
    private val auth: AuthSessionRepository,
    private val onPaymentSucceeded: suspend () -> Unit,
) {
    var optionsByTarget by mutableStateOf<Map<PaymentTargetKey, PaymentOptionsState>>(emptyMap())
        private set
    var activeResult by mutableStateOf<PaymentRecord?>(null)
        private set
    private var succeededReloadedIds by mutableStateOf<Set<String>>(emptySet())

    val transactions = mutableStateListOf<PaymentTransaction>()
    var transactionsCursor by mutableStateOf(PageCursor())
        private set
    var transactionsTotal by mutableStateOf(0)
        private set
    var transactionsSummary by mutableStateOf<TransactionSummary?>(null)
        private set
    var transactionsFilter by mutableStateOf(TransactionFilter())
        @JvmName("assignTransactionsFilter")
        private set
    var transactionsError by mutableStateOf<String?>(null)
        private set

    /** Bumped by every list-replacing load and by [clear], so a slower older reply cannot overwrite a newer one. */
    @Volatile
    private var transactionsGeneration = 0

    suspend fun loadPaymentOptions(kind: PaymentKind, targetId: Int) = withContext(Dispatchers.IO) {
        if (!auth.session.isAuthenticated || targetId <= 0) return@withContext
        val key = PaymentTargetKey(kind, targetId)
        val accountId = auth.session.accountId
        synchronized(auth.sessionWriteLock) {
            if (!auth.session.isStillSignedInAs(accountId)) return@withContext
            val existing = optionsByTarget[key]
            optionsByTarget = optionsByTarget + (
                key to PaymentOptionsState(
                    options = existing?.options,
                    loading = true,
                    error = null,
                )
            )
        }
        try {
            auth.tracked(
                fetch = {
                    ApiClient.unwrap(ApiClient.api.paymentOptions(kind.apiValue, targetId))
                        .toPaymentOptions()
                },
                setError = { err ->
                    if (err != null) {
                        val existing = optionsByTarget[key]
                        optionsByTarget = optionsByTarget + (
                            key to PaymentOptionsState(
                                options = existing?.options,
                                loading = false,
                                error = err,
                            )
                        )
                    }
                },
                fallback = "Payment options could not be loaded.",
            ) { opts ->
                optionsByTarget = optionsByTarget + (
                    key to PaymentOptionsState(
                        options = opts,
                        loading = false,
                        error = null,
                    )
                )
            }
        } catch (cancelled: CancellationException) {
            synchronized(auth.sessionWriteLock) {
                if (auth.session.isStillSignedInAs(accountId)) {
                    val existing = optionsByTarget[key]
                    if (existing?.loading == true) {
                        optionsByTarget = optionsByTarget + (key to existing.copy(loading = false))
                    }
                }
            }
            throw cancelled
        }
    }

    /**
     * Best-effort reconciliation of pending payments on Fines load/refresh (D-14).
     * Short-circuits immediately when unauthenticated (PAY-07, D-00b, T-15-10) and ignores non-cancellation
     * failures so rate limits or network blips never block loading fines.
     */
    suspend fun syncPayments() = withContext(Dispatchers.IO) {
        if (!auth.session.isAuthenticated) return@withContext
        try {
            ApiClient.unwrap(ApiClient.api.syncPayments())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Swallowed on purpose: best-effort sync must never block FinesScreen.
        }
    }

    /**
     * Loads Transactions pages 1..[pages] for [filter] (replaces the list). The web syncs pending payments first
     * on open and pull-to-refresh only, so [syncFirst] is false for filter changes and live refresh (Pitfall 5).
     */
    suspend fun loadTransactions(
        filter: TransactionFilter = transactionsFilter,
        pages: Int = 1,
        syncFirst: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        if (!auth.session.isAuthenticated) return@withContext
        val accountId = auth.session.accountId
        val wanted = normalizedTransactionFilter(filter)
        val generation = synchronized(auth.sessionWriteLock) {
            if (!auth.session.isStillSignedInAs(accountId)) return@withContext
            transactionsFilter = wanted
            ++transactionsGeneration
        }
        if (syncFirst) syncPayments()
        auth.tracked(
            fetch = {
                var total = 0
                var summary: TransactionSummary? = null
                val paged = fetchPages(upTo = pages.coerceAtLeast(1), key = { row: PaymentTransaction -> row.id }) { page ->
                    val statusParam = wanted.status.takeIf { it != "all" }
                    val data = ApiClient.unwrap(
                        ApiClient.api.paymentTransactions(wanted.channel, wanted.search, page, statusParam),
                    )
                    total = data.pagination?.total ?: 0
                    if (page == 1) summary = data.summary?.toTransactionSummary()
                    val rows = data.items.orEmpty().mapNotNull { it.toPaymentTransaction() }
                    rows to transactionPageCount(total, data.pagination?.limit)
                }
                Triple(paged, total, summary)
            },
            setError = { if (generation == transactionsGeneration) transactionsError = it },
            fallback = "Transactions could not load. Try again.",
        ) { (paged, total, summary) ->
            if (generation != transactionsGeneration) return@tracked
            val (rows, cursor) = paged
            transactions.replaceAllAtomically(rows)
            transactionsCursor = cursor.copy(query = wanted.key)
            transactionsTotal = total
            transactionsSummary = summary
        }
    }

    /** Stores the normalized filter; it does not load by itself (the screen decides when). */
    fun setTransactionsFilter(filter: TransactionFilter) {
        val accountId = auth.session.accountId
        synchronized(auth.sessionWriteLock) {
            if (!auth.session.isStillSignedInAs(accountId)) return
            transactionsFilter = normalizedTransactionFilter(filter)
        }
    }

    /** Appends the next Transactions page for the current filter; no-op on the last page. Never syncs. */
    suspend fun loadMoreTransactions() = withContext(Dispatchers.IO) {
        if (!auth.session.isAuthenticated) return@withContext
        val from = transactionsCursor
        val filter = transactionsFilter
        if (!from.hasMore || from.query != filter.key) return@withContext
        val next = from.next()
        val generation = transactionsGeneration
        auth.tracked(
            fetch = {
                val statusParam = filter.status.takeIf { it != "all" }
                ApiClient.unwrap(
                    ApiClient.api.paymentTransactions(filter.channel, filter.search, next.page, statusParam),
                )
            },
            setError = { if (generation == transactionsGeneration) transactionsError = it },
            fallback = "Transactions could not load. Try again.",
        ) { data ->
            if (generation != transactionsGeneration || transactionsCursor != from) return@tracked
            val rows = data.items.orEmpty().mapNotNull { it.toPaymentTransaction() }
            transactions.addAll(newItems(transactions, rows) { it.id })
            val total = data.pagination?.total ?: transactionsTotal
            transactionsTotal = total
            transactionsCursor = next.copy(totalPages = transactionPageCount(total, data.pagination?.limit))
        }
    }

    suspend fun quotePayment(
        kind: PaymentKind,
        targetId: Int,
        amount: String? = null,
    ): PaymentRecord = withContext(Dispatchers.IO) {
        requireAuthenticated()
        if (targetId <= 0) {
            throw ApiException("This bill or fine is unavailable.", "PAYMENT_TARGET_NOT_FOUND")
        }
        val normalizedAmount = amount?.trim()?.takeIf { it.isNotEmpty() }
        ApiClient.unwrap(
            ApiClient.api.quotePayment(
                PaymentQuoteRequest(
                    kind = kind.apiValue,
                    targetId = targetId,
                    channelCode = "GCASH",
                    amount = normalizedAmount,
                ),
            ),
        ).toPaymentRecord()
    }

    /** Stateless like [quotePayment]: nothing is stored, so a late reply cannot leak into another account. */
    suspend fun loadRefundOptions(paymentId: String, amount: String? = null): RefundOptions = withContext(Dispatchers.IO) {
        requireAuthenticated()
        requireConfirmedPaymentId(paymentId)
        val normalizedAmount = amount?.trim()?.takeIf { it.isNotEmpty() }
        ApiClient.unwrap(ApiClient.api.refundOptions(paymentId, normalizedAmount)).toRefundOptions()
    }

    /**
     * Sends one refund request. The caller owns [requestKey] and reuses it across retries for the dialog's life,
     * so the server returns the saved request instead of a duplicate (D-09); this method never generates one.
     * [expectedTotalCentavos] is the total from the latest server quote; the device never computes it.
     */
    suspend fun createRefundRequest(
        paymentId: String,
        amount: String,
        reasonCode: String,
        reason: String,
        requestKey: String,
        expectedTotalCentavos: Long,
    ): RefundRequest? = withContext(Dispatchers.IO) {
        requireAuthenticated()
        requireConfirmedPaymentId(paymentId)
        if (!isValidPaymentUuid(requestKey)) throw ApiException("Choose a confirmed online payment.")
        if (refundReasonLabel(reasonCode) == null) throw ApiException("Choose a refund reason.")
        if (!refundExplanationValid(reason)) {
            throw ApiException("Enter a refund explanation with at least 10 characters.")
        }
        if (amount.isBlank()) throw ApiException("Enter an amount to refund.")
        val body = RefundRequestBody(amount.trim(), reasonCode, sanitizeRefundExplanation(reason), requestKey, expectedTotalCentavos)
        val saved = ApiClient.unwrap(ApiClient.api.createRefundRequest(paymentId, body)).toRefundRequest()
        reloadAfterWrite { reloadLoadedTransactions() }
        saved
    }

    /** Withdraws a pending request; Transactions reload after success and after a version conflict (D-12). */
    suspend fun withdrawRefundRequest(requestId: String, version: Int): RefundRequest? = withContext(Dispatchers.IO) {
        requireAuthenticated()
        if (!isValidPaymentUuid(requestId)) throw ApiException("Choose a confirmed online payment.")
        try {
            ApiClient.unwrap(ApiClient.api.withdrawRefundRequest(requestId, WithdrawRefundBody(version))).toRefundRequest()
        } finally {
            reloadAfterWrite { reloadLoadedTransactions() }
        }
    }

    private suspend fun reloadLoadedTransactions() =
        loadTransactions(transactionsFilter, pages = transactionsCursor.page.coerceAtLeast(1))

    suspend fun checkoutPayment(
        quoteId: String,
        requestKey: String,
    ): PaymentRecord = withContext(Dispatchers.IO) {
        requireAuthenticated()
        val accountId = auth.session.accountId
        val record = ApiClient.unwrap(
            ApiClient.api.checkoutPayment(
                PaymentCheckoutRequest(
                    quoteId = quoteId,
                    requestKey = requestKey,
                ),
            ),
        ).toPaymentRecord()
        applyPaymentRecord(accountId, record)
        triggerReloadOnceForSucceeded(accountId, record)
        record
    }

    suspend fun checkOrReadPayment(
        paymentId: String,
        allowFallbackRead: Boolean = true,
    ): PaymentRecord = withContext(Dispatchers.IO) {
        requireAuthenticated()
        if (!isValidPaymentUuid(paymentId)) {
            throw ApiException("Choose a payment from your printing or fines page.")
        }
        val accountId = auth.session.accountId
        val dto = try {
            ApiClient.unwrap(ApiClient.api.checkPayment(paymentId))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val apiError = error as? ApiException
            val sessionEndedByError =
                apiError != null && (apiError.code in SessionEndingCodes || apiError.httpStatus == 401)
            if (allowFallbackRead && !sessionEndedByError && auth.session.isStillSignedInAs(accountId)) {
                ApiClient.unwrap(ApiClient.api.readPayment(paymentId))
            } else {
                throw error
            }
        }
        val record = dto.toPaymentRecord()
        applyPaymentRecord(accountId, record)
        triggerReloadOnceForSucceeded(accountId, record)
        record
    }

    suspend fun resumePayment(paymentId: String): PaymentRecord = withContext(Dispatchers.IO) {
        requireAuthenticated()
        if (paymentId.isBlank()) {
            throw ApiException("This payment record is unavailable.", "PAYMENT_NOT_FOUND")
        }
        val accountId = auth.session.accountId
        val record = ApiClient.unwrap(ApiClient.api.resumePayment(paymentId)).toPaymentRecord()
        applyPaymentRecord(accountId, record)
        triggerReloadOnceForSucceeded(accountId, record)
        record
    }

    suspend fun cancelPayment(paymentId: String): PaymentRecord = withContext(Dispatchers.IO) {
        requireAuthenticated()
        if (paymentId.isBlank()) {
            throw ApiException("This payment record is unavailable.", "PAYMENT_NOT_FOUND")
        }
        val accountId = auth.session.accountId
        val record = ApiClient.unwrap(ApiClient.api.cancelPayment(paymentId)).toPaymentRecord()
        applyPaymentRecord(accountId, record)
        triggerReloadOnceForSucceeded(accountId, record)
        record
    }

    /** Phase 15 payment record download: receipt-id routes only, so it never reaches record/pdf (plan 16-04 gate). */
    suspend fun loadPaymentRecordPdf(payment: PaymentRecord): ByteArray {
        val target = receiptPdfTarget(payment.kind, payment.receiptId, payment = null)
            ?: run {
                requireAuthenticated()
                throw ApiException("This payment record could not be downloaded.")
            }
        return loadReceiptPdf(target)
    }

    suspend fun loadReceiptPdf(target: ReceiptPdfTarget): ByteArray = withContext(Dispatchers.IO) {
        requireAuthenticated()
        when (target) {
            is ReceiptPdfTarget.PrintReceipt -> downloadPdf { ApiClient.api.printReceiptPdf(target.receiptId) }
            is ReceiptPdfTarget.FineReceipt -> downloadPdf { ApiClient.api.fineReceiptPdf(target.receiptId) }
            is ReceiptPdfTarget.ServiceChargeReceipt -> downloadPdf { ApiClient.api.serviceChargeReceiptPdf(target.receiptId) }
            is ReceiptPdfTarget.PaymentRecordPdf -> downloadPdf { ApiClient.api.paymentRecordPdf(target.paymentId) }
        }
    }

    /** Preview / demo seed; not used by production API flows. */
    internal fun applyPreviewOptions(entries: Map<PaymentTargetKey, PaymentOptionsState>) {
        optionsByTarget = entries
    }

    /** Preview / demo seed for the Transactions screen; not used by production API flows. */
    internal fun applyPreviewTransactions(
        rows: List<PaymentTransaction>,
        total: Int = rows.size,
        filter: TransactionFilter = TransactionFilter(),
        cursor: PageCursor = PageCursor(1, 1, filter.key),
    ) {
        transactions.clear()
        transactions.addAll(rows)
        transactionsTotal = total
        transactionsFilter = filter
        transactionsCursor = cursor
    }

    /** Moved out of the facade's sign-out reset; the facade calls this from clearFeatureData(). */
    internal fun clear() {
        optionsByTarget = emptyMap()
        activeResult = null
        succeededReloadedIds = emptySet()
        transactionsGeneration++
        transactions.clear()
        transactionsCursor = PageCursor()
        transactionsTotal = 0
        transactionsSummary = null
        transactionsFilter = TransactionFilter()
        transactionsError = null
    }

    private fun requireConfirmedPaymentId(paymentId: String) {
        if (!isValidPaymentUuid(paymentId)) throw ApiException("Choose a confirmed online payment.")
    }

    private fun requireAuthenticated() {
        if (!auth.session.isAuthenticated) {
            throw ApiException("Sign-in is required.", httpStatus = 401)
        }
    }

    private fun applyPaymentRecord(accountId: Int, record: PaymentRecord) {
        synchronized(auth.sessionWriteLock) {
            if (!auth.session.isStillSignedInAs(accountId)) return
            activeResult = record
            val key = record.kind?.takeIf { record.targetId > 0 }?.let { PaymentTargetKey(it, record.targetId) }
            if (key != null) {
                val existing = optionsByTarget[key]
                if (existing?.options != null) {
                    optionsByTarget = optionsByTarget + (
                        key to existing.copy(
                            options = updatedOptionsWithRecord(existing.options, record),
                            error = null,
                        )
                    )
                }
            } else if (record.paymentId.isNotBlank()) {
                val match = optionsByTarget.entries.firstOrNull {
                    it.value.options?.active?.paymentId == record.paymentId
                }
                if (match != null) {
                    val existing = match.value
                    val options = existing.options ?: return
                    optionsByTarget = optionsByTarget + (
                        match.key to existing.copy(
                            options = updatedOptionsWithRecord(options, record),
                            error = null,
                        )
                    )
                }
            }
        }
    }

    private fun updatedOptionsWithRecord(options: PaymentOptions, record: PaymentRecord): PaymentOptions =
        options.copy(
            active = record,
            balanceCentavos = if (record.state == "Succeeded") {
                record.remainingCentavos.coerceAtLeast(0L)
            } else {
                options.balanceCentavos
            },
        )

    private suspend fun triggerReloadOnceForSucceeded(accountId: Int, record: PaymentRecord) {
        if (record.state != "Succeeded" || record.paymentId.isBlank()) return
        val shouldReload = synchronized(auth.sessionWriteLock) {
            if (!auth.session.isStillSignedInAs(accountId) || record.paymentId in succeededReloadedIds) {
                false
            } else {
                succeededReloadedIds = succeededReloadedIds + record.paymentId
                true
            }
        }
        if (shouldReload) {
            try {
                onPaymentSucceeded()
            } catch (cancelled: CancellationException) {
                synchronized(auth.sessionWriteLock) {
                    succeededReloadedIds = succeededReloadedIds - record.paymentId
                }
                throw cancelled
            }
        }
    }
}

internal fun PaymentMethodDto.toPaymentMethod(): PaymentMethod? {
    val code = channelCode?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return PaymentMethod(
        channelCode = code,
        displayName = displayName?.takeIf { it.isNotBlank() } ?: formatPaymentChannelLabel(code),
        minTotalCentavos = minTotalCentavos ?: 0L,
        maxTotalCentavos = maxTotalCentavos ?: 0L,
    )
}

internal fun PaymentDto.toPaymentRecord(): PaymentRecord = PaymentRecord(
    paymentId = paymentId.orEmpty(),
    kind = PaymentKind.fromApi(kind),
    targetId = targetId ?: 0,
    principalCentavos = principalCentavos ?: 0L,
    feeCentavos = feeCentavos ?: 0L,
    totalCentavos = totalCentavos ?: 0L,
    remainingCentavos = remainingCentavos ?: 0L,
    channelCode = channelCode?.takeIf { it.isNotBlank() } ?: "GCASH",
    state = state.orEmpty(),
    isSample = isSample == true,
    localPreview = localPreview == true,
    practiceCheckout = practiceCheckout == true,
    demoWallet = demoWallet == true,
    checkoutUrl = checkoutUrl?.takeIf { it.isNotBlank() },
    cancellationPending = cancellationPending == true,
    refundReview = refundReview == true,
    receiptId = receiptId,
    description = description?.takeIf { it.isNotBlank() },
    payerName = payerName?.takeIf { it.isNotBlank() },
    schoolId = schoolId?.takeIf { it.isNotBlank() },
    createdAt = createdAt?.takeIf { it.isNotBlank() },
    expiresAt = expiresAt?.takeIf { it.isNotBlank() },
    reviewCode = reviewCode?.takeIf { it.isNotBlank() },
    refundStatus = refundStatus?.takeIf { it.isNotBlank() },
    refundedCentavos = refundedCentavos ?: 0L,
    refundableCentavos = refundableCentavos,
    refundEligible = refundEligible != false,
    refundRequestAllowed = refundRequestAllowed == true,
    refundRequestReason = sanitizeApiMessage(refundRequestReason),
    refundRequests = refundRequests.orEmpty().mapNotNull { it.toRefundRequest() },
    refunds = refunds.orEmpty().mapNotNull { it.toMoneyOutRecord() },
)

internal fun RefundRequestDto.toRefundRequest(): RefundRequest? {
    val requestId = id?.takeIf { it.isNotBlank() } ?: return null
    return RefundRequest(
        id = requestId,
        reference = reference.orEmpty(),
        version = version ?: 0,
        state = state.orEmpty(),
        status = status.orEmpty(),
        createdAt = createdAt?.takeIf { it.isNotBlank() },
        requestedTotalCentavos = (requestedPrincipalCentavos ?: 0L) + (requestedFeeCentavos ?: 0L),
        approvedTotalCentavos = approvedTotalCentavos,
        reasonCode = reasonCode.orEmpty(),
        reason = reason.orEmpty(),
        reviewNote = sanitizeApiMessage(reviewNote),
    )
}

internal fun MoneyOutRecordDto.toMoneyOutRecord(): MoneyOutRecord? {
    val recordId = id?.takeIf { it.isNotBlank() } ?: return null
    return MoneyOutRecord(
        id = recordId,
        state = state.orEmpty(),
        principalCentavos = principalCentavos ?: 0L,
        feeCentavos = feeCentavos ?: 0L,
        totalCentavos = totalCentavos ?: 0L,
        decision = decision?.takeIf { it.isNotBlank() },
        reference = reference.orEmpty(),
        createdAt = createdAt?.takeIf { it.isNotBlank() },
    )
}

internal fun PaymentOptionsDto.toPaymentOptions(): PaymentOptions = PaymentOptions(
    enabled = enabled == true,
    isSample = isSample == true,
    localPreview = localPreview == true,
    demoWalletEnabled = demoWalletEnabled == true,
    paymentAllowed = paymentAllowed != false,
    balanceCentavos = balanceCentavos ?: 0L,
    methods = methods.orEmpty().mapNotNull { it.toPaymentMethod() },
    active = active?.takeIf { !it.paymentId.isNullOrBlank() || !it.state.isNullOrBlank() }?.toPaymentRecord(),
)

private val transactionPaymentGson = Gson()

private fun JsonObject.stringOrNull(key: String): String? {
    val el = get(key) ?: return null
    if (el.isJsonNull || !el.isJsonPrimitive) return null
    return runCatching { el.asString }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }
}

private fun JsonObject.intOrNull(key: String): Int? {
    val el = get(key) ?: return null
    if (el.isJsonNull || !el.isJsonPrimitive) return null
    return runCatching { el.asInt }.getOrNull()
}

private fun JsonObject.boolOrFalse(key: String): Boolean {
    val el = get(key) ?: return false
    if (el.isJsonNull || !el.isJsonPrimitive) return false
    return runCatching { el.asBoolean }.getOrDefault(false)
}

internal fun parseTransactionPaymentObject(element: JsonElement?): Pair<PaymentRecord?, TransactionMeta?> {
    val obj = element?.takeIf { it.isJsonObject }?.asJsonObject ?: return null to null
    return when {
        obj.boolOrFalse("gcashSubmission") -> {
            val id = obj.stringOrNull("submissionId") ?: return null to null
            null to TransactionMeta.GcashSubmission(
                submissionId = id,
                reviewStatus = obj.stringOrNull("reviewStatus").orEmpty(),
                reviewNote = sanitizeApiMessage(obj.stringOrNull("reviewNote")),
                gcashReference = obj.stringOrNull("gcashReference"),
            )
        }
        obj.boolOrFalse("mockGcashCheckout") -> {
            val id = obj.stringOrNull("checkoutId") ?: return null to null
            null to TransactionMeta.MockGcashCheckout(
                checkoutId = id,
                kind = PaymentKind.fromApi(obj.stringOrNull("kind")),
                targetId = obj.intOrNull("targetId"),
                status = obj.stringOrNull("status").orEmpty(),
                gcashReference = obj.stringOrNull("gcashReference"),
            )
        }
        obj.boolOrFalse("printingRefund") -> {
            val id = obj.stringOrNull("refundId") ?: return null to null
            null to TransactionMeta.PrintingRefund(
                refundId = id,
                requestId = obj.intOrNull("requestId"),
                refundStatus = obj.stringOrNull("refundStatus").orEmpty(),
            )
        }
        obj.boolOrFalse("printRequest") -> {
            null to TransactionMeta.PrintRequest(
                requestId = obj.intOrNull("requestId"),
                jobStatus = obj.stringOrNull("jobStatus"),
                paymentStatus = obj.stringOrNull("paymentStatus"),
                preferredMethod = obj.stringOrNull("preferredMethod"),
            )
        }
        obj.boolOrFalse("openCharge") -> {
            null to TransactionMeta.OpenCharge(
                chargeKind = PaymentKind.fromApi(obj.stringOrNull("chargeKind")),
                targetId = obj.intOrNull("targetId"),
                paymentStatus = obj.stringOrNull("paymentStatus"),
            )
        }
        !obj.stringOrNull("paymentId").isNullOrBlank() -> {
            val parsed = runCatching {
                transactionPaymentGson.fromJson(obj, PaymentDto::class.java)?.toPaymentRecord()
            }.getOrNull()
            parsed to null
        }
        else -> null to null
    }
}

internal fun TransactionSummaryDto.toTransactionSummary(): TransactionSummary = TransactionSummary(
    totalRecords = totalRecords ?: 0,
    paidCount = paidCount ?: 0,
    paidCentavos = paidCentavos ?: 0L,
    pendingCount = pendingCount ?: 0,
    pendingCentavos = pendingCentavos ?: 0L,
    returnedCount = returnedCount ?: 0,
)

internal fun TransactionDto.toPaymentTransaction(): PaymentTransaction? {
    val rowId = id?.takeIf { it.isNotBlank() } ?: return null
    val (paymentRecord, meta) = parseTransactionPaymentObject(payment)
    return PaymentTransaction(
        id = rowId,
        channel = channel.orEmpty(),
        kind = PaymentKind.fromApi(kind),
        description = description.orEmpty(),
        reference = reference.orEmpty(),
        method = method.orEmpty(),
        status = status.orEmpty(),
        date = date?.takeIf { it.isNotBlank() },
        amountCentavos = amountCentavos ?: 0L,
        principalCentavos = principalCentavos ?: 0L,
        feeCentavos = feeCentavos ?: 0L,
        receiptId = receiptId,
        payment = paymentRecord,
        receiptDeliveryId = receiptDeliveryId?.takeIf { it.isNotBlank() },
        receiptSentAt = receiptSentAt?.takeIf { it.isNotBlank() },
        hasStaffProofImage = hasStaffProofImage == true,
        meta = meta,
    )
}

internal fun RefundRequestOptionsDto.toRefundOptions(): RefundOptions = RefundOptions(
    allowed = refundRequestAllowed == true,
    reason = sanitizeApiMessage(refundRequestReason),
    refundableCentavos = refundableCentavos ?: 0L,
    quote = quote?.takeIf { it.totalCentavos != null }?.let {
        RefundQuote(it.principalCentavos ?: 0L, it.feeCentavos ?: 0L, it.totalCentavos ?: 0L)
    },
)
