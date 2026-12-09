package com.example.stismartlib

import com.example.stismartlib.data.occupancyPercent
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardSummaryTest {
    @Test
    fun percentIsClamped() {
        assertEquals(15, occupancyPercent(12, 80))
        assertEquals(100, occupancyPercent(120, 80))
        assertEquals(0, occupancyPercent(-3, 80))
        assertEquals(0, occupancyPercent(5, 0))
    }
}
