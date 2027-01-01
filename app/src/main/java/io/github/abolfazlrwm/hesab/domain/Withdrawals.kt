package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.hesab.data.TransactionEntity
import java.time.LocalDate

// After a month the rest has most likely gone on things that nobody wrote down.
private const val DAYS_CASH_LASTS = 30L

/** A cash withdrawal and how much of it the user hasn't recorded yet. */
data class Withdrawal(val row: TransactionEntity, val left: Long)

/**
 * What a row still counts for. Cash that was entered by hand counts there, so it is taken off the withdrawal it
 * came from. [recorded] has the sum of those entries for each withdrawal.
 */
fun TransactionEntity.withoutRecorded(recorded: Map<String, Long>): Long {
    // An import can swap the two hashes of a row, so the entries may know it by either.
    val elsewhere = listOfNotNull(smsHash, alternateSmsHash).sumOf { recorded[it] ?: 0 }
    return ((amount ?: 0) - elsewhere).coerceAtLeast(0)
}

/** The withdrawal that cash spent on [day] most likely came from. The receiver has the newest one first. */
fun List<Withdrawal>.lastBefore(day: LocalDate): Withdrawal? = firstOrNull {
    it.row.date.toLocalDate() in day.minusDays(DAYS_CASH_LASTS)..day
}
