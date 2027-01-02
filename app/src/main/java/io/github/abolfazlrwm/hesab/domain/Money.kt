package io.github.abolfazlrwm.hesab.domain

import kotlin.math.abs

private const val PERSIAN_DIGITS = "۰۱۲۳۴۵۶۷۸۹"

// As in the Unicode locale data for Persian. Without the left-to-right mark a sign ends up right of its number.
private const val PLUS = "\u200E+"
private const val MINUS = "\u200E−"

// Enough for 99 billion toman, and far from overflowing in rials.
const val MAX_TOMAN_DIGITS = 11

private val BELOW_TWENTY = listOf(
    "", "یک", "دو", "سه", "چهار", "پنج", "شش", "هفت", "هشت", "نه",
    "ده", "یازده", "دوازده", "سیزده", "چهارده", "پانزده", "شانزده", "هفده", "هجده", "نوزده",
)
private val TENS = listOf("", "", "بیست", "سی", "چهل", "پنجاه", "شصت", "هفتاد", "هشتاد", "نود")
private val HUNDREDS =
    listOf("", "صد", "دویست", "سیصد", "چهارصد", "پانصد", "ششصد", "هفتصد", "هشتصد", "نهصد")
private val SCALES = listOf("", "هزار", "میلیون", "میلیارد")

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

/** What someone typed or pasted as an amount in toman, reduced to its digits: «۱۸۰٬۰۰۰» → "180000" */
fun tomanDigits(typed: String): String =
    typed.mapNotNull { it.digitToIntOrNull() }.joinToString("").trimStart('0').take(MAX_TOMAN_DIGITS)

/** 1180000 → "یک میلیون و صد و هشتاد هزار". For amounts up to [MAX_TOMAN_DIGITS] digits. */
fun Long.toPersianWords(): String {
    val groups = mutableListOf<String>()
    var rest = this
    for (scale in SCALES) {
        val group = (rest % 1_000).toInt()
        // People say «هزار», but «یک میلیون».
        val words = if (group == 1 && scale == "هزار") "" else hundredsInWords(group)
        if (group > 0) groups += "$words $scale".trim()
        rest /= 1_000
    }
    return groups.reversed().joinToString(" و ")
}

private fun hundredsInWords(number: Int): String {
    val rest = number % 100
    val words = if (rest < 20) listOf(BELOW_TWENTY[rest]) else listOf(TENS[rest / 10], BELOW_TWENTY[rest % 10])
    return (listOf(HUNDREDS[number / 100]) + words).filter { it.isNotEmpty() }.joinToString(" و ")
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

/** Stands for an amount that the user doesn't want others to see. */
const val HIDDEN_AMOUNT = "••••"

private val AMOUNT = Regex("\u200E?[+−]?[۰-۹][۰-۹٬٫]*( هزار| میلیون| میلیارد)? تومان")
private val NUMBER = Regex("\\p{Nd}[\\p{Nd},٬٫./]*")

/** «۱٫۴ میلیون تومان کمتر از مهر» → «•••• تومان کمتر از مهر» */
fun hideAmounts(text: String): String = AMOUNT.replace(text, "$HIDDEN_AMOUNT تومان")

/** For the text of a message. It has amounts in every form, so all of its numbers go. */
fun hideNumbers(text: String): String = NUMBER.replace(text, HIDDEN_AMOUNT)

/** One unit for all amounts in a chart, so that each of them only needs a number. */
enum class ChartUnit(private val rial: Long, val fa: String) {
    THOUSAND(10_000, "هزار تومان"),
    MILLION(10_000_000, "میلیون تومان"),
    ;

    fun format(amount: Long): String = formatTenths((amount + rial / 20) / (rial / 10))

    companion object {
        fun of(highest: Long): ChartUnit = if (highest < MILLION.rial) THOUSAND else MILLION
    }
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
