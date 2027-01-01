package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.hesab.data.AccountBalance
import io.github.abolfazlrwm.hesab.data.Budget
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionEntity

data class CategoryTotal(val category: Category, val total: Long, val count: Int)

data class MonthSummary(
    val income: Long,
    val expense: Long,
    val reportedFees: Long?,
    val expenseByCategory: List<CategoryTotal>,
    val incomeByCategory: List<CategoryTotal>,
    val transactionCount: Int,
    val ownTransferCount: Int,
) {
    val net: Long get() = income - expense

    companion object {
        val EMPTY = MonthSummary(0, 0, null, emptyList(), emptyList(), 0, 0)
    }
}

/**
 * Totals for a set of rows, without balance notices. A transfer between the user's own accounts is
 * neither income nor spending, but its fee still counts. A withdrawal only counts for the cash that
 * isn't in [recorded].
 */
fun summarize(rows: List<TransactionEntity>, recorded: Map<String, Long> = emptyMap()): MonthSummary {
    fun counted(row: TransactionEntity) = row.withoutRecorded(recorded)
    val transactions = rows.filter { it.isTransaction && it.amount != null }
    fun byCategory(items: List<TransactionEntity>) = items
        .groupBy { it.categoryEnum }
        .map { (category, list) -> CategoryTotal(category, list.sumOf { counted(it) }, list.size) }
        .sortedByDescending { it.total }
    val (ownTransfers, others) = transactions.partition { it.categoryEnum.isOwnTransfer }
    val (income, expense) = others.filter { counted(it) > 0 }.partition { it.isIncome }
    return MonthSummary(
        income = income.sumOf { counted(it) },
        expense = expense.sumOf { counted(it) },
        reportedFees = transactions.asSequence().mapNotNull { it.fee }.reduceOrNull(Long::plus),
        expenseByCategory = byCategory(expense),
        incomeByCategory = byCategory(income),
        transactionCount = transactions.size,
        ownTransferCount = ownTransfers.size,
    )
}

data class BudgetProgress(val category: Category, val spent: Long, val limit: Long) {
    val share: Float get() = spent.toFloat() / limit
    val isOver: Boolean get() = spent > limit
}

/** Budgets of one month, the one closest to its limit first. */
fun budgetProgress(summary: MonthSummary, budgets: List<Budget>): List<BudgetProgress> {
    val spent = summary.expenseByCategory.associate { it.category to it.total }
    return budgets
        .mapNotNull { budget ->
            // A backup from a newer version can have a category that isn't known here.
            val category = Category.entries.find { it.name == budget.category } ?: return@mapNotNull null
            BudgetProgress(category, spent[category] ?: 0, budget.amount)
        }
        .sortedByDescending { it.share }
}

/** Latest balance per account, newest first. Rows must be ordered newest first. */
fun latestBalances(rowsNewestFirst: List<TransactionEntity>): List<AccountBalance> =
    rowsNewestFirst
        .filter { it.balance != null && it.accountKey != null }
        .distinctBy { it.accountKey }
        .map {
            AccountBalance(
                accountKey = it.accountKey!!,
                bankName = it.bankName ?: "بانک",
                last4 = it.accountLast4,
                balance = it.balance!!,
                updatedAt = it.timestamp,
            )
        }
