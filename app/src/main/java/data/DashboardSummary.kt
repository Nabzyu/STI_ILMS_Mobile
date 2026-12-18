package com.example.stismartlib.data

import kotlin.math.roundToInt

/** Share of seats in use, 0..100; safe for bad data such as more people than seats. */
fun occupancyPercent(current: Int, capacity: Int): Int {
    if (capacity <= 0) return 0
    return (current * 100f / capacity).roundToInt().coerceIn(0, 100)
}
