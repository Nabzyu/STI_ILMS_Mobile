package com.example.stismartlib

import com.example.stismartlib.data.models.TransactionFilter
import com.example.stismartlib.data.normalizedTransactionFilter
import com.example.stismartlib.data.transactionPageCount
import org.junit.Assert.assertEquals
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
    fun filterKeepsKnownChannelsAndFallsBackToAll() {
        listOf("all", "Online", "Onsite").forEach {
            assertEquals(it, normalizedTransactionFilter(TransactionFilter(it, "")).channel)
        }
        assertEquals("all", normalizedTransactionFilter(TransactionFilter("online", "")).channel)
        assertEquals("all", normalizedTransactionFilter(TransactionFilter("", "")).channel)
    }

    @Test
    fun searchIsCutToTheWebsLimitOf120AndNotTrimmed() {
        assertEquals("a".repeat(120), normalizedTransactionFilter(TransactionFilter("all", "a".repeat(121))).search)
        assertEquals("a".repeat(120), normalizedTransactionFilter(TransactionFilter("all", "a".repeat(120))).search)
        assertEquals(" OR-1 ", normalizedTransactionFilter(TransactionFilter("all", " OR-1 ")).search)
    }
}
