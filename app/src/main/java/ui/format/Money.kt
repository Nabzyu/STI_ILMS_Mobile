package com.example.stismartlib.ui.format

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private const val PesoSign = "₱"

/** Same output as the web's fineMoney (Intl en-PH PHP): ₱1,234.50, and -₱5.00 for a negative amount. */
fun formatPeso(amount: Double): String {
    // Built by hand so older Android currency data (which may print "PHP") cannot change the sign.
    val digits = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US)).format(kotlin.math.abs(amount))
    val sign = if (amount < 0 && digits.any { it in '1'..'9' }) "-" else ""
    return "$sign$PesoSign$digits"
}
