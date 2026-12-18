package com.example.stismartlib

import com.example.stismartlib.data.models.PaymentKind
import com.example.stismartlib.data.models.TransactionFilter
import com.example.stismartlib.data.models.UserType
import com.example.stismartlib.ui.dashboard.DashboardRoute
import com.example.stismartlib.ui.dashboard.drawerItems
import com.example.stismartlib.ui.dashboard.payments.paymentResultBackLabel
import com.example.stismartlib.ui.dashboard.payments.transactionPdfFileName
import com.example.stismartlib.ui.dashboard.payments.transactionsFiltered
import com.example.stismartlib.ui.dashboard.paymentResultParentRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionsNavigationTest {
    @Test
    fun transactionsSitsBetweenFinesAndClearance() {
        for (type in listOf(UserType.STUDENT, UserType.FACULTY)) {
            val routes = drawerItems(type).map { it.route }
            val at = routes.indexOf(DashboardRoute.Transactions.route)
            assertEquals(routes.indexOf(DashboardRoute.Fines.route) + 1, at)
            assertEquals(routes.indexOf(DashboardRoute.Clearance.route) - 1, at)
        }
    }

    @Test
    fun paymentResultParentFollowsWhereTheStudentCameFrom() {
        val printing = DashboardRoute.PrintingService.route
        assertEquals(printing, paymentResultParentRoute("printing_history"))
        assertEquals(printing, paymentResultParentRoute("printing_service"))
        assertEquals(DashboardRoute.Transactions.route, paymentResultParentRoute("transactions"))
        for (other in listOf("fines", null, "overview")) {
            assertEquals(DashboardRoute.Fines.route, paymentResultParentRoute(other))
        }
    }

    @Test
    fun pdfFileNameKeepsOnlyLettersDigitsAndHyphens() {
        assertEquals("OR-2026-0001.pdf", transactionPdfFileName("OR-2026/../0001"))
        assertEquals("PAY-1A2B3C4D.pdf", transactionPdfFileName("PAY-1A2B3C4D"))
        assertEquals("payment-record.pdf", transactionPdfFileName(""))
        assertEquals("payment-record.pdf", transactionPdfFileName("../.."))
    }

    @Test
    fun printingPaymentsGoBackToPrinting() {
        assertEquals("Back to printing", paymentResultBackLabel(PaymentKind.Printing))
        for (kind in listOf(PaymentKind.Fine, PaymentKind.LostBook, PaymentKind.Other, null)) {
            assertEquals("Back to library fines", paymentResultBackLabel(kind))
        }
    }

    @Test
    fun chipOrSearchMakesTheFilterActive() {
        assertFalse(transactionsFiltered(TransactionFilter()))
        assertTrue(transactionsFiltered(TransactionFilter("Online", "")))
        assertTrue(transactionsFiltered(TransactionFilter("all", "OR")))
        assertTrue(transactionsFiltered(TransactionFilter("all", "", "paid")))
    }
}
