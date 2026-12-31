package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.banksms.AccountKind
import io.github.abolfazlrwm.banksms.AccountRef
import io.github.abolfazlrwm.banksms.BankSms
import io.github.abolfazlrwm.banksms.Jalali
import io.github.abolfazlrwm.banksms.ParsedSms
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.abs

private const val MINUTE = 60_000L
private const val DAY = 24 * 60 * MINUTE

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

private class Candidate(val withdrawal: TransactionEntity, val deposit: TransactionEntity, val delay: Long)

/**
 * Finds money that left one of the user's accounts and reached another, and maps the id of either entry to the
 * other one. If several entries fit, the closest in time belong together. A category that [rules] remember for
 * the card or account on the other side wins.
 */
fun ownTransfers(rows: List<TransactionEntity>, rules: Map<String, Category>): Map<Long, TransactionEntity> {
    val (deposits, withdrawals) = rows.filter { it.canBeOwnTransfer() }.partition { it.isIncome }
    val depositsByAmount = deposits.groupBy { it.amount }
    val candidates = withdrawals.flatMap { withdrawal ->
        depositsByAmount[withdrawal.amount].orEmpty().mapNotNull { candidate(withdrawal, it, rules) }
    }
    val matches = mutableMapOf<Long, TransactionEntity>()
    for (transfer in candidates.sortedBy { abs(it.delay) }) {
        if (transfer.withdrawal.id in matches || transfer.deposit.id in matches) continue
        matches[transfer.withdrawal.id] = transfer.deposit
        matches[transfer.deposit.id] = transfer.withdrawal
    }
    return matches
}

private fun TransactionEntity.canBeOwnTransfer(): Boolean {
    // The other side of a box move is the box, never another account.
    if (boxMove(bankId, body) != null) return false
    return categoryEnum.isOwnTransfer || (!categoryEdited && categoryEnum in UNEXPLAINED)
}

private fun candidate(withdrawal: TransactionEntity, deposit: TransactionEntity, rules: Map<String, Category>): Candidate? {
    val arrival = deposit.timestamp - withdrawal.timestamp
    if (abs(arrival) > DAY) return null
    val from = BankSms.parse(withdrawal.body, withdrawal.sender) ?: return null
    val to = BankSms.parse(deposit.body, deposit.sender) ?: return null
    if (!areTwoAccounts(from, to)) return null
    val remembered = listOf(from, to)
        .flatMap { Categorizer.ruleKeys(it.direction?.wire, it.counterparty) }
        .mapNotNull { rules[it] }
    if (remembered.any { !it.isOwnTransfer }) return null

    // One of the messages can be hours late. The times the banks printed in them are still close.
    val left = from.printedTime(withdrawal.jalaliYear)
    val reached = to.printedTime(deposit.jalaliYear)
    val printed = if (left != null && reached != null) Duration.between(left, reached).toMillis() else null
    val delay = listOfNotNull(arrival, printed).filter { it in DEPOSIT_DELAY }.minByOrNull { abs(it) } ?: return null
    return Candidate(withdrawal, deposit, delay)
}

private fun areTwoAccounts(from: ParsedSms, to: ParsedSms): Boolean {
    val sameBank = from.bank == to.bank

    // Each bank writes account numbers its own way. Only card numbers look the same everywhere.
    fun differ(a: AccountRef?, b: AccountRef?) =
        a != null && b != null && a.kind == b.kind && (sameBank || a.kind == AccountKind.CARD) && a.last4 != b.last4

    if (sameBank && !differ(from.account, to.account)) return false
    // A message can also name the other side. That has to be the account in the other message.
    return !differ(from.counterparty, to.account) && !differ(to.counterparty, from.account)
}

private fun ParsedSms.printedTime(arrivalYear: Int): LocalDateTime? {
    val printed = date ?: return null
    val (year, month, day) =
        Jalali.toGregorian(printed.year ?: arrivalYear, printed.month ?: return null, printed.day ?: return null)
    return LocalDateTime.of(year, month, day, printed.hour ?: return null, printed.minute ?: return null)
}
