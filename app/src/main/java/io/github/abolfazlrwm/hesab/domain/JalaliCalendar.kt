package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.banksms.Jalali
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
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
data class JalaliMonth(val year: Int, val month: Int) {
    fun previous(): JalaliMonth = if (month == 1) JalaliMonth(year - 1, 12) else JalaliMonth(year, month - 1)
    fun next(): JalaliMonth = if (month == 12) JalaliMonth(year + 1, 1) else JalaliMonth(year, month + 1)

    private val firstDay: LocalDate get() = JalaliDate(year, month, 1).toLocalDate()

    fun days(): List<LocalDate> {
        val end = next().firstDay
        return generateSequence(firstDay) { it.plusDays(1) }.takeWhile { it < end }.toList()
    }

    /** "آذر ۱۴۰۵" */
    fun format(): String = "${JalaliCalendar.MONTHS[month - 1]} ${year.toString().toPersianDigits()}"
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

    /** Emits again when a new month starts in Tehran, so a screen left open doesn't stay on the old one. */
    fun observeCurrentMonth(clock: () -> Instant = Instant::now): Flow<JalaliMonth> = flow {
        while (true) {
            val now = clock()
            emit(currentMonth(now))
            val midnight = now.atZone(TEHRAN).toLocalDate().plusDays(1).atStartOfDay(TEHRAN).toInstant()
            delay(Duration.between(now, midnight).toMillis() + 1)
        }
    }.distinctUntilChanged()
}
