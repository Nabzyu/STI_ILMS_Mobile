package com.example.stismartlib

import com.example.stismartlib.data.canOpenReviewDialog
import com.example.stismartlib.data.canResumePayment
import com.example.stismartlib.data.canStartNewPayment
import com.example.stismartlib.data.hasGcashMethod
import com.example.stismartlib.data.isAutoCheckableState
import com.example.stismartlib.data.isClosedPaymentState
import com.example.stismartlib.data.isOpenPaymentState
import com.example.stismartlib.data.models.FineRecord
import com.example.stismartlib.data.models.FineStatus
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentMethod
import com.example.stismartlib.data.models.PaymentOptions
import com.example.stismartlib.data.models.PaymentRecord
import com.example.stismartlib.data.models.ServiceCharge
import com.example.stismartlib.data.models.ServiceChargeReceipt
import com.example.stismartlib.network.dto.FineObligationDto
import com.example.stismartlib.network.dto.PaymentOptionsDto
import com.example.stismartlib.network.dto.ServiceChargeDto
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** PAY-01 / PAY-07: Offline DTO decoding and PaymentAction eligibility boundary contracts. */
class PaymentEligibilityAndDtoTest {
    private val gson = Gson()

    private fun gcashMethod() = PaymentMethod(
        channelCode = "GCASH",
        displayName = "GCash",
        minTotalCentavos = 100L,
        maxTotalCentavos = 1_000_000L,
    )

    private fun sampleOptions(
        enabled: Boolean = true,
        paymentAllowed: Boolean = true,
        balanceCentavos: Long = 10_000L,
        methods: List<PaymentMethod> = listOf(gcashMethod()),
        active: PaymentRecord? = null,
    ) = PaymentOptions(
        enabled = enabled,
        isSample = true,
        localPreview = false,
        demoWalletEnabled = false,
        paymentAllowed = paymentAllowed,
        balanceCentavos = balanceCentavos,
        methods = methods,
        active = active,
    )

    @Test
    fun fineObligationDtoDecodesPaymentFieldsAndKeepsDefaults() {
        val fineJson = """
            {
              "id": "FINE-7",
              "fineId": 7,
              "lostBookReportId": null,
              "type": "Overdue",
              "title": "Clean Code",
              "assessed": 100.0,
              "paid": 0.0,
              "balance": 100.0,
              "status": "Unpaid",
              "paymentAllowed": true,
              "localPaymentId": "11111111-2222-3333-4444-555555555555"
            }
        """.trimIndent()
        val fineDto = gson.fromJson(fineJson, FineObligationDto::class.java)
        assertEquals(7, fineDto.fineId)
        assertNull(fineDto.lostBookReportId)
        assertEquals(true, fineDto.paymentAllowed)
        assertEquals("11111111-2222-3333-4444-555555555555", fineDto.localPaymentId)

        val lostJson = """
            {
              "id": "LOST-14",
              "fineId": null,
              "lostBookReportId": 14,
              "type": "LostBook",
              "title": "Operating Systems",
              "balance": 850.0,
              "status": "Unpaid",
              "paymentAllowed": true
            }
        """.trimIndent()
        val lostDto = gson.fromJson(lostJson, FineObligationDto::class.java)
        assertNull(lostDto.fineId)
        assertEquals(14, lostDto.lostBookReportId)
        assertEquals(true, lostDto.paymentAllowed)
        assertNull(lostDto.localPaymentId)

        // Backwards-compatible defaults on domain models
        val defaultFine = FineRecord(
            id = "f-1",
            bookTitle = "Algorithms",
            amount = 50.0,
            reason = "Late",
            dateIssued = "2026-12-01",
            paymentStatus = FineStatus.UNPAID,
            paymentDate = null,
        )
        assertNull(defaultFine.fineId)
        assertNull(defaultFine.lostBookReportId)
        assertFalse(defaultFine.paymentAllowed)
        assertNull(defaultFine.localPaymentId)
    }

    @Test
    fun serviceChargeDtoDecodesNestedReceiptsAndKeepsDefaults() {
        val chargeJson = """
            {
              "chargeId": 19,
              "description": "ID lace replacement",
              "assessed": 80.0,
              "paid": 80.0,
              "balance": 0.0,
              "status": "Paid",
              "receipts": [
                {
                  "servicePaymentId": 42,
                  "receiptNumber": "SC-2026-0042",
                  "amountPaid": 80.0,
                  "status": "Issued",
                  "receivedAt": "2026-12-09T06:00:00.000Z"
                }
              ]
            }
        """.trimIndent()
        val dto = gson.fromJson(chargeJson, ServiceChargeDto::class.java)
        assertEquals(19L, dto.chargeId)
        val receipt = dto.receipts.orEmpty().single()
        assertEquals(42L, receipt.servicePaymentId)
        assertEquals("SC-2026-0042", receipt.receiptNumber)
        assertEquals(80.0, receipt.amountPaid ?: 0.0, 0.001)
        assertEquals("Issued", receipt.status)
        assertEquals("2026-12-09T06:00:00.000Z", receipt.receivedAt)

        val defaultCharge = ServiceCharge("19", "ID lace", 80.0, 0.0, 80.0, "Unpaid")
        assertTrue(defaultCharge.receipts.isEmpty())

        val withReceipt = defaultCharge.copy(
            receipts = listOf(ServiceChargeReceipt(42L, "SC-2026-0042", 80.0, "Issued", "2026-12-09T06:00:00.000Z")),
        )
        assertEquals(1, withReceipt.receipts.size)
    }

    @Test
    fun paymentOptionsDtoDecodesAllFieldsAndSafelyIgnoresDemoAccounts() {
        val optionsJson = """
            {
              "enabled": true,
              "isSample": true,
              "localPreview": true,
              "demoWalletEnabled": true,
              "demoAccounts": [
                {"number": "09170000001", "pin": "1234"}
              ],
              "paymentAllowed": true,
              "balanceCentavos": 5000,
              "methods": [
                {"channelCode": "GCASH", "displayName": "GCash", "minTotalCentavos": 100, "maxTotalCentavos": 1000000}
              ],
              "active": {
                "paymentId": "11111111-2222-3333-4444-555555555555",
                "kind": "Fine",
                "targetId": 7,
                "principalCentavos": 5000,
                "feeCentavos": 125,
                "totalCentavos": 5125,
                "remainingCentavos": 0,
                "channelCode": "GCASH",
                "state": "Active",
                "checkoutUrl": "https://dev.xen.to/pay/abc"
              }
            }
        """.trimIndent()

        val dto = gson.fromJson(optionsJson, PaymentOptionsDto::class.java)
        assertEquals(true, dto.enabled)
        assertEquals(true, dto.isSample)
        assertEquals(true, dto.localPreview)
        assertEquals(true, dto.demoWalletEnabled)
        assertEquals(true, dto.paymentAllowed)
        assertEquals(5000L, dto.balanceCentavos)
        assertEquals("GCASH", dto.methods.orEmpty().single().channelCode)
        assertNotNull(dto.active)
        assertEquals("11111111-2222-3333-4444-555555555555", dto.active?.paymentId)
        assertEquals(5125L, dto.active?.totalCentavos)

        // D-01 / T-15-02: PaymentOptionsDto must never expose demoAccounts
        assertFalse(PaymentOptionsDto::class.java.declaredFields.any { it.name == "demoAccounts" })
    }

    @Test
    fun canStartNewPaymentMatchesWebPaymentActionEligibilityBoundaries() {
        // Loading state (options == null) keeps Pay visible (UI disables button while options == null)
        assertTrue(canStartNewPayment(allowNew = true, options = null, payment = null))
        assertTrue(canStartNewPayment(allowNew = true, options = sampleOptions(balanceCentavos = 1L), payment = null))

        // Partial succeeded payment still leaves remaining balance > 0 -> can start another payment
        val partialSucceeded = PaymentRecord(paymentId = "p1", state = "Succeeded", remainingCentavos = 2500L)
        assertTrue(canStartNewPayment(allowNew = true, options = sampleOptions(balanceCentavos = 2500L), payment = partialSucceeded))

        // Negative boundaries
        assertFalse(canStartNewPayment(allowNew = false, options = sampleOptions(), payment = null))
        assertFalse(canStartNewPayment(allowNew = true, options = sampleOptions(paymentAllowed = false), payment = null))
        assertFalse(canStartNewPayment(allowNew = true, options = sampleOptions(balanceCentavos = 0L), payment = null))

        val fullyPaid = PaymentRecord(paymentId = "p2", state = "Succeeded", remainingCentavos = 0L)
        assertFalse(canStartNewPayment(allowNew = true, options = sampleOptions(balanceCentavos = 10_000L), payment = fullyPaid))
    }

    @Test
    fun canOpenReviewDialogRoutesUnavailableOrNoGcashToOnsiteInfo() {
        assertTrue(canOpenReviewDialog(sampleOptions()))
        assertTrue(hasGcashMethod(sampleOptions()))

        assertFalse(canOpenReviewDialog(null))
        assertFalse(canOpenReviewDialog(sampleOptions(enabled = false)))
        assertFalse(canOpenReviewDialog(sampleOptions(paymentAllowed = false)))
        assertFalse(canOpenReviewDialog(sampleOptions(methods = emptyList())))
        assertFalse(
            canOpenReviewDialog(
                sampleOptions(methods = listOf(PaymentMethod("QRPH", "QRPh", 100L, 1_000_000L))),
            ),
        )
    }

    @Test
    fun paymentStatePredicatesAndKindParsingCoverAllStates() {
        listOf("Succeeded", "Expired", "Cancelled").forEach {
            assertTrue(isClosedPaymentState(it))
            assertFalse(isOpenPaymentState(it))
            assertFalse(isAutoCheckableState(it))
        }
        listOf("Active", "Prepared", "Creating").forEach {
            assertTrue(isOpenPaymentState(it))
            assertTrue(isAutoCheckableState(it))
            assertFalse(isClosedPaymentState(it))
        }
        assertTrue(isOpenPaymentState("Review"))
        assertFalse(isAutoCheckableState("Review"))
        assertFalse(isClosedPaymentState("Review"))

        assertTrue(canResumePayment(PaymentRecord(paymentId = "a", state = "Active", cancellationPending = false)))
        assertTrue(canResumePayment(PaymentRecord(paymentId = "a", state = "Prepared", cancellationPending = false)))
        assertFalse(canResumePayment(PaymentRecord(paymentId = "a", state = "Active", cancellationPending = true)))
        assertFalse(canResumePayment(PaymentRecord(paymentId = "a", state = "Creating", cancellationPending = false)))
        assertFalse(canResumePayment(PaymentRecord(paymentId = "a", state = "Review", cancellationPending = false)))

        assertEquals(PaymentKind.Fine, PaymentKind.fromApi("Fine"))
        assertEquals(PaymentKind.LostBook, PaymentKind.fromApi("LostBook"))
        assertEquals(PaymentKind.Other, PaymentKind.fromApi("Other"))
        assertEquals(PaymentKind.Printing, PaymentKind.fromApi("Printing"))
        assertNull(PaymentKind.fromApi(null))
        assertNull(PaymentKind.fromApi(""))
        assertNull(PaymentKind.fromApi("Unknown"))
    }
}
