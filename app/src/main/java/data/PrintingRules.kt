package com.example.stismartlib.data

import com.example.stismartlib.data.models.PrintRequest
import java.math.BigDecimal
import java.math.RoundingMode

/** Peso cost to centavos through the decimal string, never Double multiplication (0.1 * 100 is not 10). */
fun printCostCentavos(cost: Double): Long =
    BigDecimal(cost.toString()).movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()

/** The `amount` the server compares with its own calculated_cost on accept-price (D-03). */
fun acceptPriceAmountParam(request: PrintRequest): String =
    formatQuoteAmountParam(printCostCentavos(request.totalCost))
