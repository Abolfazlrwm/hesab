package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.banksms.Jalali
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A Jalali calendar day. */
data class JalaliDate(val year: Int, val month: Int, val day: Int) : Comparable<JalaliDate> {
    override fun compareTo(other: JalaliDate): Int =
        compareValuesBy(this, other, JalaliDate::year, JalaliDate::month, JalaliDate::day)

    val monthName: String get() = JalaliCalendar.MONTHS[month - 1]

    fun toMonth(): JalaliMonth = JalaliMonth(year, month)

    fun toLocalDate(): LocalDate {
        val (y, m, d) = Jalali.toGregorian(year, month, day)
        return LocalDate.of(y, m, d)
    }

    /** "۱۷ آذر ۱۴۰۵" */
    fun format(withYear: Boolean = true): String =
        "${day.toString().toPersianDigits()} $monthName" + if (withYear) " ${year.toString().toPersianDigits()}" else ""
}

/** A Jalali month, used for monthly summaries and reports. */
data class JalaliMonth(val year: Int, val month: Int) : Comparable<JalaliMonth> {
    val name: String get() = JalaliCalendar.MONTHS[month - 1]

    /** Goes up by one from month to month, also at the end of a year. */
    val number: Int get() = year * 12 + month - 1

    override fun compareTo(other: JalaliMonth): Int = number - other.number

    operator fun plus(months: Int): JalaliMonth = ofNumber(number + months)
    fun previous(): JalaliMonth = this + -1
    fun next(): JalaliMonth = this + 1

    private val firstDay: LocalDate get() = JalaliDate(year, month, 1).toLocalDate()

    fun days(): List<LocalDate> {
        val end = next().firstDay
        return generateSequence(firstDay) { it.plusDays(1) }.takeWhile { it < end }.toList()
    }

    /** "آذر ۱۴۰۵" */
    fun format(): String = "$name ${year.toString().toPersianDigits()}"

    companion object {
        fun ofNumber(number: Int): JalaliMonth = JalaliMonth(number / 12, number % 12 + 1)
    }
}

object JalaliCalendar {
    val MONTHS = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند",
    )

    /** Iranian bank SMS timestamps are interpreted in Tehran time regardless of the phone's zone. */
    val TEHRAN: ZoneId = ZoneId.of("Asia/Tehran")

    fun fromLocalDate(date: LocalDate): JalaliDate {
        val (y, m, d) = Jalali.fromGregorian(date.year, date.monthValue, date.dayOfMonth)
        return JalaliDate(y, m, d)
    }

    fun fromEpochMillis(millis: Long, zone: ZoneId = TEHRAN): JalaliDate =
        fromLocalDate(Instant.ofEpochMilli(millis).atZone(zone).toLocalDate())

    fun today(now: Instant = Instant.now()): JalaliDate = fromLocalDate(now.atZone(TEHRAN).toLocalDate())

    fun currentMonth(now: Instant = Instant.now()): JalaliMonth = today(now).toMonth()

    /** Emits again at midnight in Tehran, so a screen left open doesn't stay on the old day. */
    fun observeToday(clock: () -> Instant = Instant::now): Flow<JalaliDate> = flow {
        while (true) {
            val today = today(clock())
            emit(today)
            val midnight = today.toLocalDate().plusDays(1).atStartOfDay(TEHRAN).toInstant()
            delay(Duration.between(clock(), midnight).toMillis() + 1)
        }
    }

    fun observeCurrentMonth(clock: () -> Instant = Instant::now): Flow<JalaliMonth> =
        observeToday(clock).map { it.toMonth() }.distinctUntilChanged()
}
