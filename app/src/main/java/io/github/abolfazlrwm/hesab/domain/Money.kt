package io.github.abolfazlrwm.hesab.domain

import kotlin.math.abs

private const val PERSIAN_DIGITS = "۰۱۲۳۴۵۶۷۸۹"

// As in the Unicode locale data for Persian. Without the left-to-right mark a sign ends up right of its number.
private const val PLUS = "\u200E+"
private const val MINUS = "\u200E−"

/** Replace ASCII digits with Persian digits. */
fun String.toPersianDigits(): String = buildString(length) {
    for (ch in this@toPersianDigits) append(if (ch in '0'..'9') PERSIAN_DIGITS[ch - '0'] else ch)
}

/** 1234567 → "۱٬۲۳۴٬۵۶۷" */
fun Long.groupedPersian(): String {
    // abs(Long.MIN_VALUE) is still negative. Strip the sign before grouping.
    val digits = toString().removePrefix("-")
    val grouped = buildString {
        digits.forEachIndexed { index, ch ->
            if (index > 0 && (digits.length - index) % 3 == 0) append('٬')
            append(ch)
        }
    }
    return (if (this < 0) MINUS else "") + grouped.toPersianDigits()
}

/** Whole toman only, truncated toward zero. Use formatToman for ledger values. */
fun Long.rialToToman(): Long = this / 10

/** Toman with the final rial retained as a tenth. Works even for Long.MIN_VALUE. */
fun formatToman(rial: Long): String = "${formatTenths(rial)} تومان"

/** A transaction amount with its direction: plus for a deposit, minus for a payment. */
fun formatSignedToman(rial: Long, income: Boolean): String = (if (income) PLUS else MINUS) + formatToman(rial)

private fun formatTenths(value: Long): String {
    val sign = if (value < 0) MINUS else ""
    val whole = abs(value / 10).groupedPersian()
    val digit = abs(value % 10).toInt()
    val fraction = if (digit == 0) "" else "٫${PERSIAN_DIGITS[digit]}"
    return "$sign$whole$fraction"
}

/** Compact values round to a tenth of the displayed unit, including thousands. */
fun formatTomanShort(rial: Long): String {
    val toman = abs(rial.rialToToman())
    if (toman < 1_000) return formatToman(rial)
    // Promote at the rounding boundary rather than printing “1000 thousand”.
    val (unit, label) = when {
        toman >= 999_950_000L -> 1_000_000_000L to "میلیارد"
        toman >= 999_950L -> 1_000_000L to "میلیون"
        else -> 1_000L to "هزار"
    }
    val step = unit / 10
    val tenths = (toman + step / 2) / step
    val signed = if (rial < 0) -tenths else tenths
    return "${formatTenths(signed)} $label تومان"
}
