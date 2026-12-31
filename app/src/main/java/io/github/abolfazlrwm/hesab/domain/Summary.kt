package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.hesab.data.AccountBalance
import io.github.abolfazlrwm.hesab.data.Budget
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionEntity

data class CategoryTotal(val category: Category, val total: Long, val count: Int)

data class MonthSummary(
    val income: Long,
    val expense: Long,
    val fees: Long,
    val expenseByCategory: List<CategoryTotal>,
    val incomeByCategory: List<CategoryTotal>,
    val transactionCount: Int,
    val ownTransferCount: Int,
) {
    val net: Long get() = income - expense

    companion object {
        val EMPTY = MonthSummary(0, 0, 0, emptyList(), emptyList(), 0, 0)
    }
}

/**
 * Totals for a set of rows, without balance notices. A transfer between the user's own accounts is
 * neither income nor spending, but its fee still counts.
 */
fun summarize(rows: List<TransactionEntity>): MonthSummary {
    val transactions = rows.filter { it.isTransaction && it.amount != null }
    fun byCategory(items: List<TransactionEntity>) = items
        .groupBy { it.categoryEnum }
        .map { (category, list) -> CategoryTotal(category, list.sumOf { it.amount ?: 0 }, list.size) }
        .sortedByDescending { it.total }
    val (ownTransfers, others) = transactions.partition { it.categoryEnum.isOwnTransfer }
    val (income, expense) = others.partition { it.isIncome }
    return MonthSummary(
        income = income.sumOf { it.amount ?: 0 },
        expense = expense.sumOf { it.amount ?: 0 },
        fees = transactions.sumOf { it.fee ?: 0 },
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
