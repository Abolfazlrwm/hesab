package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.banksms.Channel
import io.github.abolfazlrwm.hesab.data.PaymentMethod
import io.github.abolfazlrwm.hesab.data.TransactionEntity

// A message that was sent much later than the payment was typed in is about another one.
private const val LONGEST_DELAY = 60 * 60 * 1000L

/**
 * Pairs the card payments in [written] that the user typed in with their bank messages in [messages]. Nothing else
 * connects the two, so the amount and the day have to be the same. A message belongs to one payment at most.
 */
fun matchCardPayments(
    written: List<TransactionEntity>,
    messages: List<TransactionEntity>,
): List<Pair<TransactionEntity, TransactionEntity>> {
    val unused = messages.filterTo(mutableListOf()) { it.isTransaction && !it.isManual && it.channel != Channel.ATM.wire }
    return written.filter { it.paymentMethod == PaymentMethod.CARD }.mapNotNull { payment ->
        val message = unused.find {
            it.amount == payment.amount && it.direction == payment.direction && it.date == payment.date &&
                it.timestamp <= payment.timestamp + LONGEST_DELAY
        }
        message?.let {
            unused -= it
            payment to it
        }
    }
}
