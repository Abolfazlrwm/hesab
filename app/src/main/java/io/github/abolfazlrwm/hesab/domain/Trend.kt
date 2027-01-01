package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionEntity

private const val MONTHS_IN_CHART = 6

/** What was spent in a month or went through one category, by day. */
data class MonthTotal(
    val month: JalaliMonth,
    val byDay: Map<Int, Long>,
    /** The ledger began in this month, so the days before that are missing. */
    val isFirst: Boolean = false,
) {
    val total: Long get() = byDay.values.sum()
}

/**
 * The total of a month next to the month [before] it. While the month isn't over, the other one only counts up to
 * the same day, which is [until].
 */
data class Comparison(val before: JalaliMonth, val until: Int?, val total: Long, val totalBefore: Long)

/** The months of a chart that shows [month] and the one before it. It ends with the current month if it can. */
fun chartMonths(month: JalaliMonth, current: JalaliMonth): List<JalaliMonth> {
    val last = minOf(current, month + (MONTHS_IN_CHART - 2))
    return List(MONTHS_IN_CHART) { last + (it - MONTHS_IN_CHART + 1) }
}

/**
 * All spending, or everything in one [category], for the [months] since the ledger [began]. Cash in [recorded]
 * isn't counted twice.
 */
fun monthTotals(
    rows: List<TransactionEntity>,
    months: List<JalaliMonth>,
    began: JalaliMonth,
    recorded: Map<String, Long> = emptyMap(),
    category: Category? = null,
): List<MonthTotal> {
    val counted = rows.filter { if (category == null) it.isSpending else it.isTransaction && it.categoryEnum == category }
        .groupBy { it.date.toMonth() }
    return months.filter { it >= began }.map { month ->
        val days = counted[month].orEmpty().groupBy { it.jalaliDay }
        MonthTotal(month, days.mapValues { (_, day) -> day.sumOf { it.withoutRecorded(recorded) } }, isFirst = month == began)
    }
}

/** Returns null if [totals] have nothing to compare [month] with. */
fun compare(totals: List<MonthTotal>, month: JalaliMonth, today: JalaliDate): Comparison? {
    val shown = totals.find { it.month == month } ?: return null
    val before = totals.find { it.month == month.previous() && !it.isFirst } ?: return null
    // Esfand can be shorter than the day Farvardin has reached.
    val until = if (month == today.toMonth()) minOf(today.day, before.month.days().size) else null
    val totalBefore = before.byDay.filterKeys { until == null || it <= until }.values.sum()
    if (shown.total == 0L && totalBefore == 0L) return null
    return Comparison(before.month, until, shown.total, totalBefore)
}
