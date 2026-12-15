package io.github.abolfazlrwm.hesab.domain

import kotlin.math.abs

private const val PERSIAN_DIGITS = "۰۱۲۳۴۵۶۷۸۹"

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
    return (if (this < 0) "−" else "") + grouped.toPersianDigits()
}

/** Amounts are stored in Rial (what banks print); people think in Toman. */
fun Long.rialToToman(): Long = this / 10

/** "۱٬۲۵۰٬۰۰۰ تومان" from an amount in Rial. */
fun formatToman(rial: Long): String = "${rial.rialToToman().groupedPersian()} تومان"

/** Compact form for charts and cards: "۱٫۲ میلیون", "۳۵۰ هزار". */
fun formatTomanShort(rial: Long): String {
    val wholeToman = rial.rialToToman()
    val toman = abs(wholeToman)
    val sign = if (wholeToman < 0) "−" else ""
    fun oneDecimal(value: Double): String {
        val rounded = Math.round(value * 10) / 10.0
        val text = if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString().replace('.', '٫')
        return text.toPersianDigits()
    }
    return sign + when {
        toman >= 1_000_000_000 -> "${oneDecimal(toman / 1_000_000_000.0)} میلیارد"
        toman >= 1_000_000 -> "${oneDecimal(toman / 1_000_000.0)} میلیون"
        toman >= 1_000 -> "${(toman / 1_000).groupedPersian()} هزار"
        else -> toman.groupedPersian()
    } + " تومان"
}
