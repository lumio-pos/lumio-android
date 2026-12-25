package com.app.lumio.model

import kotlin.math.abs

// Digits are written by hand, because the formatters of the platform follow the phone's language.

private const val MINUS = "\u2212"

// Keeps "Rp", a unit or a month on the same line as its number.
private const val NO_BREAK_SPACE = "\u00A0"

/** Keeps a text such as `19 Des` on one line. */
fun String.unbroken(): String = replace(" ", NO_BREAK_SPACE)

/** A whole number with a dot between thousands: `1.250`. */
fun formatNumber(value: Long): String = formatDecimal(value.toString())

/** Whole rupiah: `Rp 4.865.000`, `−Rp 28.000`. The space does not break. */
fun formatRupiah(amount: Long): String {
    val number = formatNumber(amount)
    val sign = if (amount < 0) MINUS else ""
    return "${sign}Rp$NO_BREAK_SPACE${number.removePrefix(MINUS)}"
}

/** [amount] per [count] in whole rupiah, a half rounded away from zero. Null when [count] is 0. */
fun averageAmount(amount: Long, count: Int): Long? =
    if (count == 0) null else divideHalfUp(amount, count.toLong())

/**
 * The share of [amount] in [total] as a whole percent, a half rounded away from zero. Null when
 * [total] is 0. Exact when both are at most 9.2 × 10^16 rupiah.
 */
fun sharePercent(amount: Long, total: Long): Long? =
    if (total == 0L) null else divideHalfUp(amount * 100, total)

/** A whole percent: `23%`. */
fun formatPercent(percent: Long): String = "${formatNumber(percent)}%"

/**
 * A [quantity] as the API sends it, a decimal text such as `-1200` or `3.5`, with its [unit]:
 * `−1.200 ml`, `3,5 kg`. It keeps every decimal. The space does not break.
 */
fun formatQuantity(quantity: String, unit: String): String =
    "${formatDecimal(quantity)}$NO_BREAK_SPACE$unit"

private fun formatDecimal(decimal: String): String {
    val sign = if (decimal.startsWith('-')) MINUS else ""
    val parts = decimal.removePrefix("-").split('.')
    return sign + (listOf(groupThousands(parts.first())) + parts.drop(1)).joinToString(",")
}

private fun groupThousands(digits: String): String =
    digits.reversed().chunked(3).joinToString(".").reversed()

private fun divideHalfUp(dividend: Long, divisor: Long): Long {
    val quotient = dividend / divisor
    val remainder = abs(dividend % divisor)
    if (remainder * 2 < abs(divisor)) return quotient
    return if ((dividend < 0) == (divisor < 0)) quotient + 1 else quotient - 1
}
