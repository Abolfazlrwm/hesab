package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionEntity

private const val MONTHS_IN_CHART = 6

// A single month says too little about what is usual.
private const val MONTHS_TO_LEARN_FROM = 2

/** What was spent in a month or went through one category, by day. */
data class MonthTotal(
    val month: JalaliMonth,
    val byDay: Map<Int, Long>,
    /** The ledger began in this month, so the days before that are missing. */
    val isFirst: Boolean = false,
    /** What the current month will probably cost. Null without enough months to learn from. */
    val expected: Long? = null,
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
    today: JalaliDate,
    began: JalaliMonth,
    recorded: Map<String, Long> = emptyMap(),
    category: Category? = null,
): List<MonthTotal> {
    val counted = rows.filter { if (category == null) it.isSpending else it.isTransaction && it.categoryEnum == category }
    val byMonth = counted.groupBy { it.date.toMonth() }
    return months.filter { it >= began }.map { month ->
        val days = byMonth[month].orEmpty().groupBy { it.jalaliDay }
            .mapValues { (_, day) -> day.sumOf { it.withoutRecorded(recorded) } }
        val isOpen = month == today.toMonth() && category?.isIncome != true
        val rest = if (isOpen) restOfMonth(counted, today, began, recorded) else 0L
        MonthTotal(month, days, isFirst = month == began, expected = if (rest > 0) days.values.sum() + rest else null)
    }
}

/** What the rest of the month will probably cost in each category. */
fun restOfMonthByCategory(
    rows: List<TransactionEntity>,
    today: JalaliDate,
    began: JalaliMonth,
    recorded: Map<String, Long> = emptyMap(),
): Map<Category, Long> = rows.filter { it.isSpending }.groupBy { it.categoryEnum }
    .mapValues { (_, spent) -> restOfMonth(spent, today, began, recorded) }

/**
 * The median of what was [spent] after this day in the last five months, so that a single expensive one doesn't
 * count for much. The month the ledger [began] in isn't complete and is left out.
 */
private fun restOfMonth(
    spent: List<TransactionEntity>,
    today: JalaliDate,
    began: JalaliMonth,
    recorded: Map<String, Long>,
): Long {
    val month = today.toMonth()
    val byMonth = spent.groupBy { it.date.toMonth() }
    val paid = byMonth[month].orEmpty().mapTo(mutableSetOf()) { it.amount }
    val rests = chartMonths(month, month).filter { it > began && it < month }.map { earlier ->
        val rows = byMonth[earlier].orEmpty()
        val times = rows.groupingBy { it.amount }.eachCount()
        // Rent or an instalment that was paid earlier this time won't be paid again.
        rows.filter { it.jalaliDay > today.day && !(it.amount in paid && times[it.amount] == 1) }
            .sumOf { it.withoutRecorded(recorded) }
    }.sorted()
    if (rests.size < MONTHS_TO_LEARN_FROM) return 0
    return (rests[(rests.size - 1) / 2] + rests[rests.size / 2]) / 2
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
