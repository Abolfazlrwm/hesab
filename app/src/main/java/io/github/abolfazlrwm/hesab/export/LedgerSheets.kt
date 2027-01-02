package io.github.abolfazlrwm.hesab.export

import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.summarize
import io.github.abolfazlrwm.hesab.domain.withoutRecorded
import java.math.BigDecimal
import java.time.Instant
import java.util.Locale

/** Every transaction and the totals of every month, newest first. Balance notices are left out. */
fun ledgerSheets(rows: List<TransactionEntity>, recorded: Map<String, Long>): List<Sheet> {
    val transactions = rows.filter { it.isTransaction && it.amount != null }.sortedByDescending { it.timestamp }
    return listOf(transactionSheet(transactions, recorded), monthSheet(transactions, recorded))
}

private fun transactionSheet(rows: List<TransactionEntity>, recorded: Map<String, Long>) = Sheet(
    name = "تراکنش‌ها",
    columns = listOf(
        Column("تاریخ", 12),
        Column("ساعت", 8),
        Column("نوع", 10),
        Column("دسته", 22),
        Column("مبلغ (تومان)", 18),
        // Differs for own transfers and for cash that was recorded elsewhere, so that the column adds up.
        Column("در گزارش (تومان)", 18),
        Column("یادداشت", 32),
        Column("بانک یا روش پرداخت", 22),
        Column("حساب", 10),
        Column("مانده (تومان)", 18),
    ),
    rows = rows.map { row ->
        val reported = if (row.categoryEnum.isOwnTransfer) 0L else row.withoutRecorded(recorded)
        listOf(
            "%04d/%02d/%02d".format(Locale.ROOT, row.jalaliYear, row.jalaliMonth, row.jalaliDay),
            if (row.isManual) null else timeOf(row.timestamp),
            if (row.isIncome) "واریز" else "برداشت",
            row.categoryEnum.fa,
            toman(row.signed(row.amount ?: 0)),
            toman(row.signed(reported)),
            row.note.ifEmpty { null },
            row.sourceFa,
            row.accountLast4,
            row.balance?.let(::toman),
        )
    },
)

private fun monthSheet(rows: List<TransactionEntity>, recorded: Map<String, Long>): Sheet {
    val months = rows.groupBy { it.date.toMonth() }.mapValues { (_, month) -> summarize(month, recorded) }
    val spending = months.mapValues { (_, summary) -> summary.expenseByCategory.associate { it.category to it.total } }
    val categories = Category.entries.filter { category -> spending.values.any { category in it } }
    return Sheet(
        name = "جمع ماه‌ها",
        columns = listOf(
            Column("ماه", 18),
            Column("واریزی (تومان)", 18),
            Column("هزینه (تومان)", 18),
            Column("خالص (تومان)", 18),
        ) + categories.map { Column(it.fa, 20) },
        rows = months.map { (month, summary) ->
            listOf(
                "%04d/%02d %s".format(Locale.ROOT, month.year, month.month, month.name),
                toman(summary.income),
                toman(summary.expense),
                toman(summary.net),
            ) + categories.map { category -> spending.getValue(month)[category]?.let(::toman) }
        },
    )
}

private fun TransactionEntity.signed(rial: Long): Long = if (isIncome) rial else -rial

private fun toman(rial: Long): BigDecimal = rial.toBigDecimal().movePointLeft(1)

private fun timeOf(timestamp: Long): String {
    val time = Instant.ofEpochMilli(timestamp).atZone(JalaliCalendar.TEHRAN)
    return "%02d:%02d".format(Locale.ROOT, time.hour, time.minute)
}
