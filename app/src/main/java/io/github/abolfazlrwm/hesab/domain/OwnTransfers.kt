package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.banksms.AccountKind
import io.github.abolfazlrwm.banksms.AccountRef
import io.github.abolfazlrwm.banksms.BankSms
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import kotlin.math.abs

private const val MINUTE = 60_000L

// The deposit usually follows within seconds. Its message can overtake the other one, but not by much.
private val DEPOSIT_DELAY = -2 * MINUTE..10 * MINUTE

// The bank didn't say what these were for. ATMs also send money to cards, so cash withdrawals stay in.
private val UNEXPLAINED = setOf(
    Category.TRANSFER_OUT,
    Category.CASH,
    Category.OTHER_OUT,
    Category.TRANSFER_IN,
    Category.OTHER_IN,
)

/**
 * Finds money that left one of the user's accounts and reached another, and maps the id of either entry to the
 * other one. If several entries fit, the closest in time belong together. A category that [rules] remember for
 * the card or account on the other side wins.
 */
fun ownTransfers(rows: List<TransactionEntity>, rules: Map<String, Category>): Map<Long, TransactionEntity> {
    val (deposits, withdrawals) = rows.filter { it.canBeOwnTransfer() }.partition { it.isIncome }
    val depositsByAmount = deposits.groupBy { it.amount }
    val pairs = withdrawals.flatMap { withdrawal ->
        depositsByAmount[withdrawal.amount].orEmpty()
            .filter { areOneTransfer(withdrawal, it, rules) }
            .map { withdrawal to it }
    }
    val matches = mutableMapOf<Long, TransactionEntity>()
    for ((withdrawal, deposit) in pairs.sortedBy { (from, to) -> abs(to.timestamp - from.timestamp) }) {
        if (withdrawal.id in matches || deposit.id in matches) continue
        matches[withdrawal.id] = deposit
        matches[deposit.id] = withdrawal
    }
    return matches
}

private fun TransactionEntity.canBeOwnTransfer(): Boolean =
    categoryEnum.isOwnTransfer || (!categoryEdited && categoryEnum in UNEXPLAINED)

private fun areOneTransfer(withdrawal: TransactionEntity, deposit: TransactionEntity, rules: Map<String, Category>): Boolean {
    if (deposit.timestamp - withdrawal.timestamp !in DEPOSIT_DELAY) return false
    val from = BankSms.parse(withdrawal.body, withdrawal.sender) ?: return false
    val to = BankSms.parse(deposit.body, deposit.sender) ?: return false
    val sameBank = from.bank == to.bank

    // Each bank writes account numbers its own way. Only card numbers look the same everywhere.
    fun differ(a: AccountRef?, b: AccountRef?) =
        a != null && b != null && a.kind == b.kind && (sameBank || a.kind == AccountKind.CARD) && a.last4 != b.last4

    if (sameBank && !differ(from.account, to.account)) return false
    if (differ(from.counterparty, to.account) || differ(to.counterparty, from.account)) return false
    val keys = Categorizer.ruleKeys(withdrawal.direction, from.counterparty) +
        Categorizer.ruleKeys(deposit.direction, to.counterparty)
    return keys.none { rules[it]?.isOwnTransfer == false }
}
