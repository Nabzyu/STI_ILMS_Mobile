package com.example.stismartlib

import com.example.stismartlib.data.PRINT_CASH_NOTICE
import com.example.stismartlib.data.PRINT_REVIEW_NOTE
import com.example.stismartlib.data.models.PrintBill
import com.example.stismartlib.data.printBillRows
import com.example.stismartlib.data.acceptPriceAmountParam
import com.example.stismartlib.data.models.PageFinding
import com.example.stismartlib.data.models.PrintRequest
import com.example.stismartlib.data.models.PrintStatus
import com.example.stismartlib.data.pageListText
import com.example.stismartlib.data.normalizePreferredPaymentMethod
import com.example.stismartlib.data.printCanRequestRefund
import com.example.stismartlib.data.printCostCentavos
import com.example.stismartlib.data.validatePrintingRefundInput
import com.example.stismartlib.data.printDueAmount
import com.example.stismartlib.data.printPayEligible
import com.example.stismartlib.data.printPayTarget
import com.example.stismartlib.data.printPayTargetId
import com.example.stismartlib.data.printReviewHeading
import com.example.stismartlib.data.printShowsCashNotice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** PRT-01 and PRT-02 row rules, copied from the web `StudentPrintingPage`. */
class PrintingPaymentRulesTest {
    private fun row(
        review: String? = null,
        payment: String = "Unpaid",
        job: PrintStatus = PrintStatus.PENDING,
        cost: Double = 9.5,
        balance: Double? = null,
        method: String = "Online",
        id: String = "42",
    ) = PrintRequest(
        id = id, fileName = "a.pdf", copies = 1, printType = "Monochrome", isColored = false, note = "A4",
        totalCost = cost, amountPaid = 0.0, status = job, dateSubmitted = "2026-12-01", paymentStatus = payment,
        pricingReviewState = review, balance = balance, preferredPaymentMethod = method,
    )

    @Test
    fun payEligibleMatrix() {
        assertTrue(printPayEligible(row(review = null, payment = "Unpaid", job = PrintStatus.PENDING)))
        assertTrue(printPayEligible(row(review = "Ready", payment = "Partially Paid", job = PrintStatus.PRINTING)))
        assertFalse(printPayEligible(row(review = "Pending")))
        assertFalse(printPayEligible(row(review = "Awaiting confirmation")))
        assertFalse(printPayEligible(row(payment = "Paid")))
        assertFalse(printPayEligible(row(payment = "Refunded")))
        assertFalse(printPayEligible(row(job = PrintStatus.CANCELLED)))
    }

    @Test
    fun dueAmountOnlyForPartiallyPaid() {
        assertEquals(4.0, printDueAmount(row(payment = "Partially Paid", balance = 4.0))!!, 0.0)
        assertEquals(9.5, printDueAmount(row(payment = "Partially Paid", balance = null, cost = 9.5))!!, 0.0)
        assertNull(printDueAmount(row(payment = "Unpaid")))
        assertNull(printDueAmount(row(payment = "Paid")))
    }

    @Test
    fun reviewHeading() {
        assertEquals("Waiting for staff page review", printReviewHeading(row(review = "Pending")))
        assertEquals("Final price ready for your confirmation", printReviewHeading(row(review = "Awaiting confirmation")))
        assertNull(printReviewHeading(row(review = "Ready")))
        assertNull(printReviewHeading(row(review = null)))
        assertNull(printReviewHeading(row(review = "Pending", job = PrintStatus.CANCELLED)))
    }

    @Test
    fun cashNotice() {
        assertTrue(printShowsCashNotice(row(method = "Cash")))
        assertFalse(printShowsCashNotice(row(method = "Online")))
        assertFalse(printShowsCashNotice(row(method = "Cash", payment = "Paid")))
        assertFalse(printShowsCashNotice(row(method = "Cash", review = "Pending")))
        assertEquals(
            "Selected payment: Pay cash at library counter. Present this request to library staff to settle in cash.",
            PRINT_CASH_NOTICE,
        )
    }

    @Test
    fun payTargetId() {
        assertEquals(42, printPayTargetId(row(id = "42")))
        assertNull(printPayTargetId(row(id = "0")))
        assertNull(printPayTargetId(row(id = "preview-print-1")))
    }

    @Test
    fun pageListKeepsServerOrder() {
        val pages = listOf(
            PageFinding(3, hasImage = true, hasGraphics = false, hasColor = false),
            PageFinding(2, hasImage = false, hasGraphics = false, hasColor = true),
            PageFinding(1, hasImage = true, hasGraphics = false, hasColor = false),
        )
        assertEquals("3, 1", pageListText(pages, PageFinding::hasImage))
        assertEquals("None", pageListText(pages, PageFinding::hasGraphics))
        assertEquals("None", pageListText(emptyList(), PageFinding::hasImage))
    }

    @Test
    fun centavosAvoidDoubleMultiplication() {
        assertEquals(10L, printCostCentavos(0.1))
        assertEquals(20L, printCostCentavos(0.2))
        assertEquals(123450L, printCostCentavos(1234.5))
        assertEquals("0.01", acceptPriceAmountParam(row(cost = 0.01)))
        assertEquals("12.50", acceptPriceAmountParam(row(cost = 12.5)))
        assertEquals("100.00", acceptPriceAmountParam(row(cost = 100.0)))
        assertTrue(Regex("^\\d+(\\.\\d{1,2})?$").matches(acceptPriceAmountParam(row(cost = 1234.5))))
    }

    @Test
    fun payTargetNeedsEligibleNumericOnlineRow() {
        assertEquals(42, printPayTarget(row()))
        assertNull(printPayTarget(row(method = "Cash")))
        assertNull(printPayTarget(row(review = "Pending")))
        assertNull(printPayTarget(row(id = "preview-1")))
        assertNull(printPayTarget(row(payment = "Paid")))
    }

    @Test
    fun billRowsMatchWebSummary() {
        val bill = PrintBill(
            monoPages = 3, colorPages = 2, pageCount = 5, baseCentavos = 2200, imageCentavos = 300,
            totalCentavos = 2500, monoRateCentavos = 200, colorRateCentavos = 500, copies = 2,
        )
        val expected = listOf(
            "Monochrome pages" to "3 \u00d7 \u20b12.00 \u00d7 2",
            "Colored pages" to "2 \u00d7 \u20b15.00 \u00d7 2",
            "Page subtotal" to "\u20b122.00",
            "Image-page additions" to "\u20b13.00",
            "Total" to "\u20b125.00",
        )
        assertEquals(expected, printBillRows(bill, review = false))
        assertEquals("Estimated total", printBillRows(bill, review = true).last().first)
        assertEquals("\u20b11,234.50", printBillRows(bill.copy(totalCentavos = 123450), false).last().second)
    }

    @Test
    fun reviewNoteUsesCurlyApostrophe() {
        assertEquals("Staff will verify the pages. You\u2019ll review and accept the final price before paying.", PRINT_REVIEW_NOTE)
    }

    @Test
    fun printRefundEligibilityAndValidationMatchWeb() {
        assertEquals("Cash", normalizePreferredPaymentMethod("cash"))
        assertEquals("Online", normalizePreferredPaymentMethod("GCash"))

        assertTrue(printCanRequestRefund(row(payment = "Paid", job = PrintStatus.PENDING).copy(amountPaid = 10.0)))
        assertFalse(printCanRequestRefund(row(payment = "Unpaid", job = PrintStatus.PENDING)))
        assertFalse(printCanRequestRefund(row(payment = "Paid", job = PrintStatus.PRINTING).copy(amountPaid = 10.0)))
        assertFalse(printCanRequestRefund(row(payment = "Paid", job = PrintStatus.PENDING).copy(amountPaid = 10.0, openRefundId = "ref-1")))
        assertFalse(printCanRequestRefund(row(payment = "Refunded", job = PrintStatus.PENDING).copy(amountPaid = 10.0)))

        assertNull(validatePrintingRefundInput("Cash", "Uploaded the wrong document version"))
        assertTrue(validatePrintingRefundInput("Cash", "too short") != null)
        assertTrue(validatePrintingRefundInput("GCash", "Uploaded the wrong document version", "", "09171234567") != null)
        assertTrue(validatePrintingRefundInput("GCash", "Uploaded the wrong document version", "Juan", "12345") != null)
        assertNull(validatePrintingRefundInput("GCash", "Uploaded the wrong document version", "Juan", "+63 917 123 4567"))
    }
}
