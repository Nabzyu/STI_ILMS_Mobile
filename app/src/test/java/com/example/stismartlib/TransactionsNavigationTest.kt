package com.example.stismartlib

import com.example.stismartlib.data.models.UserType
import com.example.stismartlib.ui.dashboard.DashboardRoute
import com.example.stismartlib.ui.dashboard.drawerItems
import com.example.stismartlib.ui.dashboard.paymentResultParentRoute
import org.junit.Assert.assertEquals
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
}
