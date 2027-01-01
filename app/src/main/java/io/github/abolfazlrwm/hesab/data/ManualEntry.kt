package io.github.abolfazlrwm.hesab.data

import io.github.abolfazlrwm.banksms.Direction
import io.github.abolfazlrwm.banksms.Kind
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import java.time.LocalDate
import java.util.UUID

/** How the user paid or received the money of an entry without a bank message. */
enum class PaymentMethod(val channel: String, val fa: String) {
    CASH(CASH_CHANNEL, "نقدی"),
    CARD(CARD_CHANNEL, "کارت"),
}

/** An entry the user types in. The amount is in rials. */
data class ManualEntry(
    val amount: Long,
    val isIncome: Boolean,
    val category: Category,
    val day: LocalDate,
    val note: String = "",
    /** The withdrawal the money came from. */
    val withdrawal: TransactionEntity? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
) {
    /** The ledger row for this entry. It takes the place of [old] when that one is being edited. */
    fun toRow(old: TransactionEntity? = null): TransactionEntity {
        val date = JalaliCalendar.fromLocalDate(day)
        val sameDay = old?.takeIf { it.date == date }
        return TransactionEntity(
            id = old?.id ?: 0,
            // Other rows have the hash of their message here.
            smsHash = old?.smsHash ?: UUID.randomUUID().toString(),
            sender = "",
            body = "",
            timestamp = sameDay?.timestamp ?: latestTime(),
            kind = Kind.TRANSACTION.wire,
            bankId = null,
            bankName = null,
            direction = (if (isIncome) Direction.IN else Direction.OUT).wire,
            amount = amount,
            balance = null,
            fee = null,
            channel = paymentMethod.channel,
            accountKey = null,
            accountLast4 = null,
            counterpartyLast4 = null,
            category = category.name,
            note = note,
            jalaliYear = date.year,
            jalaliMonth = date.month,
            jalaliDay = date.day,
            noteEdited = true,
            categoryEdited = true,
            paidFrom = withdrawal?.smsHash,
        )
    }

    /** People type in what they have already paid: before now, or before the end of an earlier day. */
    private fun latestTime(): Long {
        val nextDay = day.plusDays(1).atStartOfDay(JalaliCalendar.TEHRAN).toInstant().toEpochMilli()
        return minOf(System.currentTimeMillis(), nextDay - 1)
    }
}
