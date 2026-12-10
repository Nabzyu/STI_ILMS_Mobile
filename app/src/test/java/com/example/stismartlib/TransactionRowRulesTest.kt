package com.example.stismartlib

import com.example.stismartlib.data.ReceiptPdfTarget
import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.PaymentRecord
import com.example.stismartlib.data.models.PaymentTransaction
import com.example.stismartlib.data.models.TransactionFilter
import com.example.stismartlib.data.models.TransactionMeta
import com.example.stismartlib.data.normalizedTransactionFilter
import com.example.stismartlib.data.receiptPdfTarget
import com.example.stismartlib.data.transactionFeeNote
import com.example.stismartlib.data.transactionPageCount
import com.example.stismartlib.data.transactionReceiptTarget
import com.example.stismartlib.data.transactionStatusIsSuccess
import com.example.stismartlib.data.transactionStatusLabel
import com.example.stismartlib.data.transactionTitle
import com.example.stismartlib.data.transactionsCountLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** PAY-04: pure Transactions rules (paging arithmetic, filter normalization, row labels, receipt routing). */
class TransactionRowRulesTest {
    @Test
    fun pageCountRoundsUpAndNeverDropsBelowOne() {
        assertEquals(1, transactionPageCount(0, 12))
        assertEquals(1, transactionPageCount(12, 12))
        assertEquals(2, transactionPageCount(13, 12))
        assertEquals(2, transactionPageCount(24, 12))
        assertEquals(3, transactionPageCount(25, 12))
    }

    @Test
    fun pageCountFallsBackToLimit12AndDoesNotOverflow() {
        assertEquals(2, transactionPageCount(13, null))
        assertEquals(2, transactionPageCount(13, 0))
        assertEquals(2, transactionPageCount(13, -5))
        assertEquals(1, transactionPageCount(null, 12))
        assertEquals((Int.MAX_VALUE.toLong() + 11L).div(12L).toInt(), transactionPageCount(Int.MAX_VALUE, 12))
    }

    @Test
    fun filterKeepsKnownChannelsAndStatusesAndFallsBackToAll() {
        listOf("all", "Online", "Onsite").forEach {
            assertEquals(it, normalizedTransactionFilter(TransactionFilter(it, "")).channel)
        }
        assertEquals("all", normalizedTransactionFilter(TransactionFilter("online", "")).channel)
        assertEquals("all", normalizedTransactionFilter(TransactionFilter("", "")).channel)
        listOf("all", "paid", "pending", "other").forEach {
            assertEquals(it, normalizedTransactionFilter(TransactionFilter(status = it)).status)
        }
        assertEquals("all", normalizedTransactionFilter(TransactionFilter(status = "Paid")).status)
        assertEquals("all", normalizedTransactionFilter(TransactionFilter(status = "bogus")).status)
    }

    @Test
    fun searchIsCutToTheWebsLimitOf120AndNotTrimmed() {
        assertEquals("a".repeat(120), normalizedTransactionFilter(TransactionFilter("all", "a".repeat(121))).search)
        assertEquals("a".repeat(120), normalizedTransactionFilter(TransactionFilter("all", "a".repeat(120))).search)
        assertEquals(" OR-1 ", normalizedTransactionFilter(TransactionFilter("all", " OR-1 ")).search)
    }

    private val uuid = "11111111-2222-3333-4444-555555555555"

    private fun payment(state: String = "Succeeded", localPreview: Boolean = false, id: String = uuid) =
        PaymentRecord(paymentId = id, kind = PaymentKind.Printing, state = state, localPreview = localPreview)

    private fun row(
        kind: PaymentKind? = PaymentKind.Printing,
        status: String = "Succeeded",
        fee: Long = 0L,
        receiptId: Long? = null,
        payment: PaymentRecord? = null,
        description: String = "Print job",
    ) = PaymentTransaction(
        id = "t-1", channel = "Online", kind = kind, description = description, reference = "R", method = "GCash",
        status = status, date = null, amountCentavos = 0L, principalCentavos = 0L, feeCentavos = fee,
        receiptId = receiptId, payment = payment,
    )

    @Test
    fun titleUsesTheServiceNameOnlyForLocalPreviews() {
        val preview = payment(localPreview = true)
        assertEquals("Printing payment", transactionTitle(row(PaymentKind.Printing, payment = preview)))
        assertEquals("Replacement charge", transactionTitle(row(PaymentKind.LostBook, payment = preview)))
        assertEquals("Library service payment", transactionTitle(row(PaymentKind.Other, payment = preview)))
        assertEquals("Library fine payment", transactionTitle(row(PaymentKind.Fine, payment = preview)))
        assertEquals("Print job", transactionTitle(row(payment = payment())))
        assertEquals("Print job", transactionTitle(row(payment = null)))
    }

    @Test
    fun statusLabelAndSuccessFlag() {
        assertEquals("Paid", transactionStatusLabel(row(payment = payment())))
        assertEquals("Payment received", transactionStatusLabel(row(status = "Issued")))
        assertEquals("Verified & recorded", transactionStatusLabel(row(status = "Verified")))
        assertEquals("Voided", transactionStatusLabel(row(status = "Voided")))
        assertEquals(
            "GCash awaiting review",
            transactionStatusLabel(
                row(status = "Pending").copy(
                    meta = TransactionMeta.GcashSubmission("s1", "Pending", null, "9001234567890"),
                ),
            ),
        )
        assertEquals(
            "Refund completed",
            transactionStatusLabel(
                row(kind = PaymentKind.PrintingRefund, status = "Completed").copy(
                    meta = TransactionMeta.PrintingRefund("r1", 9, "Completed"),
                ),
            ),
        )
        assertTrue(transactionStatusIsSuccess(row(status = "Issued")))
        assertTrue(transactionStatusIsSuccess(row(status = "Succeeded")))
        assertTrue(transactionStatusIsSuccess(row(status = "Verified")))
        assertTrue(transactionStatusIsSuccess(row(status = "Completed")))
        assertFalse(transactionStatusIsSuccess(row(status = "Active")))
        assertFalse(transactionStatusIsSuccess(row(status = "Pending")))
    }

    @Test
    fun feeNoteAndCountLabelUseTheWebCopy() {
        assertEquals("Includes \u20B115.00 transaction fee", transactionFeeNote(row(fee = 1500L)))
        assertEquals("No online transaction fee", transactionFeeNote(row(fee = 0L)))
        assertEquals("0 matching transactions", transactionsCountLabel(0))
        assertEquals("1 matching transaction", transactionsCountLabel(1))
        assertEquals("2 matching transactions", transactionsCountLabel(2))
    }

    @Test
    fun receiptRoutingFollowsKindAndReceiptId() {
        assertEquals(ReceiptPdfTarget.PrintReceipt(88), receiptPdfTarget(PaymentKind.Printing, 88L, payment()))
        assertNull(receiptPdfTarget(PaymentKind.Printing, 3_000_000_000L, payment()))
        assertEquals(ReceiptPdfTarget.ServiceChargeReceipt(42L), receiptPdfTarget(PaymentKind.Other, 42L, null))
        assertEquals(ReceiptPdfTarget.FineReceipt(77L), receiptPdfTarget(PaymentKind.Fine, 77L, null))
        assertEquals(ReceiptPdfTarget.FineReceipt(77L), receiptPdfTarget(PaymentKind.LostBook, 77L, null))
        assertNull(receiptPdfTarget(null, 5L, null))
    }

    @Test
    fun paymentRecordPdfOnlyForSucceededPrintingWithAValidUuid() {
        assertEquals(ReceiptPdfTarget.PaymentRecordPdf(uuid), receiptPdfTarget(PaymentKind.Printing, null, payment()))
        assertNull(receiptPdfTarget(PaymentKind.Printing, null, payment(state = "Active")))
        assertNull(receiptPdfTarget(PaymentKind.Printing, null, payment(id = "not-a-uuid")))
        assertNull(receiptPdfTarget(PaymentKind.Fine, null, payment()))
        assertNull(receiptPdfTarget(PaymentKind.Printing, null, null))
    }

    @Test
    fun receiptIdZeroOrNegativeIsTreatedAsAbsent() {
        assertNull(receiptPdfTarget(PaymentKind.Fine, 0L, null))
        assertNull(receiptPdfTarget(PaymentKind.Other, -3L, null))
        assertEquals(ReceiptPdfTarget.PaymentRecordPdf(uuid), receiptPdfTarget(PaymentKind.Printing, 0L, payment()))
    }

    @Test
    fun rowReceiptTargetUsesTheRowsKindReceiptIdAndPayment() {
        assertEquals(ReceiptPdfTarget.PrintReceipt(88), transactionReceiptTarget(row(receiptId = 88L, payment = payment())))
        assertNull(transactionReceiptTarget(row(kind = PaymentKind.Other, payment = null)))
    }
}
