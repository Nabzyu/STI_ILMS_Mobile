package com.example.stismartlib

import androidx.compose.runtime.saveable.SaverScope
import com.example.stismartlib.data.CheckoutNavigationAction
import com.example.stismartlib.data.UNVERIFIED_CHECKOUT_URL_MESSAGE
import com.example.stismartlib.data.balanceAfterPaymentCentavos
import com.example.stismartlib.data.formatCentavos
import com.example.stismartlib.data.formatPaymentChannelLabel
import com.example.stismartlib.data.formatPaymentResultHeading
import com.example.stismartlib.data.formatPaymentServiceLabel
import com.example.stismartlib.data.formatPaymentStatus
import com.example.stismartlib.data.formatQuoteAmountParam
import com.example.stismartlib.data.isValidPaymentUuid
import com.example.stismartlib.data.parsePartialAmountCentavos
import com.example.stismartlib.data.resolveCheckoutAction
import com.example.stismartlib.data.runPaymentAutoChecks
import com.example.stismartlib.data.shouldShowBalanceAfterPayment
import com.example.stismartlib.data.validateProviderCheckoutUrl
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentRecord
import com.example.stismartlib.network.dto.PaymentQuoteRequest
import com.example.stismartlib.ui.dashboard.payments.PaymentRecordSaver
import com.example.stismartlib.ui.dashboard.payments.buildPaymentQuoteSignature
import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** PAY-02 / PAY-07: Pure Kotlin checkout URL allowlist, checkout branching, centavo parsing, and quote JSON contract. */
class PaymentCheckoutRulesTest {

    @Test
    fun validateProviderCheckoutUrlAcceptsOnlyAllowlistedHttpsHosts() {
        assertEquals(
            "https://dev.xen.to/pay/abc",
            validateProviderCheckoutUrl("https://dev.xen.to/pay/abc"),
        )
        assertEquals(
            "https://checkout-staging.xendit.co/v2/abc?x=1",
            validateProviderCheckoutUrl("https://checkout-staging.xendit.co/v2/abc?x=1"),
        )
        assertEquals(
            "https://dev.xen.to/pay/trimmed",
            validateProviderCheckoutUrl("  https://dev.xen.to/pay/trimmed  "),
        )
    }

    @Test
    fun validateProviderCheckoutUrlRejectsHttpLookalikeUserinfoPortFragmentEmptyAndOversized() {
        val rejected = listOf(
            null,
            "",
            "   ",
            "http://dev.xen.to/pay",
            "https://dev.xen.to.evil.com/pay",
            "https://evil-dev.xen.to/pay",
            "https://checkout.xendit.co/pay",
            "https://user@dev.xen.to/pay",
            "https://user:secret@dev.xen.to/pay",
            "https://@dev.xen.to/pay",
            "https://dev.xen.to:443/pay",
            "https://dev.xen.to:/pay",
            "https://dev.xen.to/pay#frag",
            "https://dev.xen.to/pay#",
            "https://dev.xen.to/path with space",
            "javascript:alert(1)",
            "https://dev.xen.to/" + "a".repeat(2040),
        )
        for (candidate in rejected) {
            assertNull("Expected rejection for: $candidate", validateProviderCheckoutUrl(candidate))
        }
    }

    @Test
    fun resolveCheckoutActionBranchesLikeWebPaymentNavigation() {
        val id = "11111111-2222-3333-4444-555555555555"

        val validTab = resolveCheckoutAction(
            PaymentRecord(paymentId = id, state = "Active", checkoutUrl = "https://dev.xen.to/pay/123"),
        )
        assertEquals(
            CheckoutNavigationAction.OpenCustomTab(id, "https://dev.xen.to/pay/123"),
            validTab,
        )

        val unverifiedUrl = resolveCheckoutAction(
            PaymentRecord(paymentId = id, state = "Active", checkoutUrl = "https://checkout.xendit.co/pay/123"),
        )
        assertEquals(
            CheckoutNavigationAction.StayWithError(UNVERIFIED_CHECKOUT_URL_MESSAGE),
            unverifiedUrl,
        )

        val blankSpaceUrl = resolveCheckoutAction(
            PaymentRecord(paymentId = id, state = "Active", checkoutUrl = "   "),
        )
        assertEquals(
            CheckoutNavigationAction.StayWithError(UNVERIFIED_CHECKOUT_URL_MESSAGE),
            blankSpaceUrl,
        )

        val practiceActive = resolveCheckoutAction(
            PaymentRecord(paymentId = id, state = "Active", checkoutUrl = null, practiceCheckout = true),
        )
        assertEquals(CheckoutNavigationAction.OpenResultOnly(id), practiceActive)

        val practiceSucceeded = resolveCheckoutAction(
            PaymentRecord(paymentId = id, state = "Succeeded", checkoutUrl = null, practiceCheckout = true),
        )
        assertEquals(CheckoutNavigationAction.OpenResultOnly(id), practiceSucceeded)

        val reviewNullUrl = resolveCheckoutAction(
            PaymentRecord(paymentId = id, state = "Review", checkoutUrl = null, practiceCheckout = true),
        )
        assertEquals(CheckoutNavigationAction.StayUpdated, reviewNullUrl)

        val nonPracticeNullUrl = resolveCheckoutAction(
            PaymentRecord(paymentId = id, state = "Active", checkoutUrl = null, practiceCheckout = false),
        )
        assertEquals(CheckoutNavigationAction.StayUpdated, nonPracticeNullUrl)
    }

    @Test
    fun parsePartialAmountCentavosUsesExactIntegerMathAndBounds() {
        assertEquals(1999L, parsePartialAmountCentavos("19.99", balanceCentavos = 10_000L))
        assertEquals(1L, parsePartialAmountCentavos("0.01", balanceCentavos = 10_000L))
        assertEquals(10L, parsePartialAmountCentavos("0.1", balanceCentavos = 10_000L))
        assertEquals(10_000L, parsePartialAmountCentavos("100", balanceCentavos = 10_000L))
        assertEquals(10_000L, parsePartialAmountCentavos("100.00", balanceCentavos = 10_000L))

        val invalid = listOf("", " ", "0", "0.0", "0.00", "-5", "100.01", "10.999", "abc", "19.99 ", ".50", "12.")
        for (input in invalid) {
            assertNull("Expected null for '$input'", parsePartialAmountCentavos(input, balanceCentavos = 10_000L))
        }
        assertNull(parsePartialAmountCentavos("1", balanceCentavos = 0L))
    }

    @Test
    fun quoteRequestOmitsAmountWhenNullAndEmitsStringForPartial() {
        val gson = Gson()

        val fullJson = JsonParser.parseString(
            gson.toJson(PaymentQuoteRequest(kind = "Fine", targetId = 7, amount = null)),
        ).asJsonObject
        assertEquals("Fine", fullJson.get("kind").asString)
        assertEquals(7, fullJson.get("targetId").asInt)
        assertEquals("GCASH", fullJson.get("channelCode").asString)
        assertFalse("Full-balance quote must omit amount key", fullJson.has("amount"))

        val partialJson = JsonParser.parseString(
            gson.toJson(PaymentQuoteRequest(kind = "Fine", targetId = 7, amount = "40.50")),
        ).asJsonObject
        assertTrue(partialJson.has("amount"))
        assertEquals("40.50", partialJson.get("amount").asString)
    }

    @Test
    fun statusHeadingServiceChannelUuidAndBalanceHelpersMatchWebCopy() {
        assertEquals("₱19.99", formatCentavos(1999L))
        assertEquals("Ready to review", formatPaymentStatus(PaymentRecord(paymentId = "a", state = "Quoted")))
        assertEquals("Ready to continue", formatPaymentStatus(PaymentRecord(paymentId = "a", state = "Prepared")))
        assertEquals("Waiting for confirmation", formatPaymentStatus(PaymentRecord(paymentId = "a", state = "Creating")))
        assertEquals("Payment in progress", formatPaymentStatus(PaymentRecord(paymentId = "a", state = "Active")))
        assertEquals("Paid", formatPaymentStatus(PaymentRecord(paymentId = "a", state = "Succeeded", remainingCentavos = 0L)))
        assertEquals("Partially paid", formatPaymentStatus(PaymentRecord(paymentId = "a", state = "Succeeded", remainingCentavos = 500L)))
        assertEquals("Payment successful", formatPaymentStatus(PaymentRecord(paymentId = "a", state = "Succeeded", localPreview = true)))
        assertEquals("Waiting for cancellation", formatPaymentStatus(PaymentRecord(paymentId = "a", state = "Active", cancellationPending = true)))
        assertEquals("Expired", formatPaymentStatus(PaymentRecord(paymentId = "a", state = "Expired")))
        assertEquals("Cancelled", formatPaymentStatus(PaymentRecord(paymentId = "a", state = "Cancelled")))
        assertEquals("Needs review", formatPaymentStatus(PaymentRecord(paymentId = "a", state = "Review")))
        assertEquals("Refunded", formatPaymentStatus(PaymentRecord(paymentId = "a", state = "Succeeded", refundStatus = "Refunded")))

        assertEquals("Checking your payment", formatPaymentResultHeading(null, null))
        assertEquals("Payment unavailable", formatPaymentResultHeading(null, "Failed"))
        assertEquals("Payment complete", formatPaymentResultHeading(PaymentRecord(paymentId = "a", state = "Succeeded"), null))
        assertEquals("Checkout expired", formatPaymentResultHeading(PaymentRecord(paymentId = "a", state = "Expired"), null))
        assertEquals("Payment cancelled", formatPaymentResultHeading(PaymentRecord(paymentId = "a", state = "Cancelled"), null))
        assertEquals("Payment needs review", formatPaymentResultHeading(PaymentRecord(paymentId = "a", state = "Review"), null))
        assertEquals("Payment in progress", formatPaymentResultHeading(PaymentRecord(paymentId = "a", state = "Active"), null))
        assertEquals("Payment refunded", formatPaymentResultHeading(PaymentRecord(paymentId = "a", state = "Succeeded", refundStatus = "Refunded"), null))
        assertEquals(
            "Payment partially refunded",
            formatPaymentResultHeading(PaymentRecord(paymentId = "a", state = "Succeeded", refundStatus = "Partially refunded"), null),
        )

        assertEquals("Printing", formatPaymentServiceLabel(PaymentKind.Printing, forSubtitle = false))
        assertEquals("Printing bill", formatPaymentServiceLabel(PaymentKind.Printing, forSubtitle = true))
        assertEquals("Replacement charge", formatPaymentServiceLabel(PaymentKind.LostBook))
        assertEquals("Library service", formatPaymentServiceLabel(PaymentKind.Other))
        assertEquals("Library fine", formatPaymentServiceLabel(PaymentKind.Fine))
        assertEquals("GCash", formatPaymentChannelLabel("GCASH"))
        assertEquals("QRPh", formatPaymentChannelLabel("QRPH"))
        assertEquals("OTHER", formatPaymentChannelLabel("OTHER"))

        assertTrue(isValidPaymentUuid("11111111-2222-3333-4444-555555555555"))
        assertTrue(isValidPaymentUuid("A1B2C3D4-E5F6-4789-ABCD-EF0123456789"))
        assertFalse(isValidPaymentUuid(""))
        assertFalse(isValidPaymentUuid("not-a-uuid"))
        assertFalse(isValidPaymentUuid("11111111-2222-3333-4444-55555555555g"))

        val fineQuotedPreview = PaymentRecord(
            paymentId = "a",
            kind = PaymentKind.Fine,
            state = "Quoted",
            localPreview = true,
            principalCentavos = 4000L,
            remainingCentavos = 10_000L,
        )
        assertTrue(shouldShowBalanceAfterPayment(fineQuotedPreview))
        assertEquals(6000L, balanceAfterPaymentCentavos(fineQuotedPreview))

        val fineActivePreview = fineQuotedPreview.copy(state = "Active")
        assertFalse(shouldShowBalanceAfterPayment(fineActivePreview))
        assertFalse(shouldShowBalanceAfterPayment(fineQuotedPreview.copy(kind = PaymentKind.LostBook, localPreview = false)))
    }

    @Test
    fun runPaymentAutoChecksCapsAtFourStopsEarlyAndRethrowsCancellation() = runBlocking {
        val delays = mutableListOf<Long>()
        var checks = 0
        runPaymentAutoChecks(
            maxChecks = 4,
            delayMs = 15_000L,
            isPending = { true },
            check = { checks++ },
            pause = { delays += it },
        )
        assertEquals(4, checks)
        assertEquals(listOf(15_000L, 15_000L, 15_000L, 15_000L), delays)

        var pending = true
        var earlyChecks = 0
        val earlyDelays = mutableListOf<Long>()
        runPaymentAutoChecks(
            maxChecks = 4,
            delayMs = 15_000L,
            isPending = { pending },
            check = {
                earlyChecks++
                if (earlyChecks == 2) pending = false
            },
            pause = { earlyDelays += it },
        )
        assertEquals(2, earlyChecks)
        assertEquals(listOf(15_000L, 15_000L), earlyDelays)

        var cancelled = false
        try {
            runPaymentAutoChecks(
                maxChecks = 4,
                delayMs = 15_000L,
                isPending = { true },
                check = { throw CancellationException("stop") },
                pause = { },
            )
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue("CancellationException must not be swallowed", cancelled)
    }

    @Test
    fun paymentRecordSaverAndQuoteSignaturePreserveQuoteAcrossRotation() {
        val scope = SaverScope { value ->
            value is String || value is Int || value is Long || value is Boolean || value is List<*>
        }
        val quote = PaymentRecord(
            paymentId = "11111111-2222-3333-4444-555555555555",
            kind = PaymentKind.Fine,
            targetId = 12,
            principalCentavos = 4050L,
            feeCentavos = 150L,
            totalCentavos = 4200L,
            remainingCentavos = 10_000L,
            channelCode = "GCASH",
            state = "Quoted",
            isSample = true,
            localPreview = false,
            practiceCheckout = true,
            demoWallet = false,
            checkoutUrl = null,
            cancellationPending = false,
            refundReview = false,
            receiptId = null,
            description = "Clean Code",
            payerName = "Ana Santos",
            schoolId = "02000123456",
            createdAt = "2026-12-10T02:00:00.000Z",
            expiresAt = "2026-12-10T02:15:00.000Z",
            reviewCode = null,
            refundStatus = null,
            refundedCentavos = 0L,
            refundableCentavos = 4050L,
            refundEligible = true,
        )

        val saved = with(PaymentRecordSaver) { scope.save(quote) }!!
        assertEquals(quote, PaymentRecordSaver.restore(saved))
        assertNull(with(PaymentRecordSaver) { scope.save(null) })
        assertNull(PaymentRecordSaver.restore(listOf("partial")))

        val sigA = buildPaymentQuoteSignature(PaymentKind.Fine, 12, false, 4050L, 10_000L, 0)
        val sigB = buildPaymentQuoteSignature(PaymentKind.Fine, 12, false, 4050L, 10_000L, 0)
        val sigDiffBalance = buildPaymentQuoteSignature(PaymentKind.Fine, 12, false, 4050L, 6_000L, 0)
        val sigRetry = buildPaymentQuoteSignature(PaymentKind.Fine, 12, false, 4050L, 10_000L, 1)
        assertEquals(sigA, sigB)
        assertFalse(sigA == sigDiffBalance)
        assertFalse(sigA == sigRetry)
    }

    @Test
    fun leadingZeroPartialAmountsAreRejectedAndQuoteParamFormatsCanonically() {
        val backendRegex = Regex("^(0|[1-9]\\d{0,7})(\\.\\d{1,2})?$")
        val leadingZeroInputs = listOf("05", "00", "00.50", "010.00", "001.2", "000.01")
        for (input in leadingZeroInputs) {
            assertNull("Expected leading-zero input '$input' to be rejected", parsePartialAmountCentavos(input, 10_000L))
        }
        assertEquals(50L, parsePartialAmountCentavos("0.50", 10_000L))
        assertEquals(50L, parsePartialAmountCentavos("0.5", 10_000L))
        assertEquals(500L, parsePartialAmountCentavos("5", 10_000L))

        val formatted = listOf(
            1L to "0.01",
            10L to "0.10",
            50L to "0.50",
            4050L to "40.50",
            10_000L to "100.00",
        )
        for ((centavos, expected) in formatted) {
            val actual = formatQuoteAmountParam(centavos)
            assertEquals(expected, actual)
            assertTrue("Formatted amount '$actual' must satisfy backend validation", backendRegex.matches(actual))
        }
    }
}
