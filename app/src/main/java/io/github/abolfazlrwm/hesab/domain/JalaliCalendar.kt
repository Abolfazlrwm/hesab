package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.banksms.Jalali
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A Jalali calendar day. */
data class JalaliDate(val year: Int, val month: Int, val day: Int) : Comparable<JalaliDate> {
    override fun compareTo(other: JalaliDate): Int =
        compareValuesBy(this, other, JalaliDate::year, JalaliDate::month, JalaliDate::day)

    val monthName: String get() = JalaliCalendar.MONTHS[month - 1]

    /** "۱۷ آذر ۱۴۰۵" */
    fun format(withYear: Boolean = true): String =
        "${day.toString().toPersianDigits()} $monthName" + if (withYear) " ${year.toString().toPersianDigits()}" else ""
}

/** A Jalali month, used for monthly summaries and reports. */
data class JalaliMonth(val year: Int, val month: Int) {
    fun previous(): JalaliMonth = if (month == 1) JalaliMonth(year - 1, 12) else JalaliMonth(year, month - 1)
    fun next(): JalaliMonth = if (month == 12) JalaliMonth(year + 1, 1) else JalaliMonth(year, month + 1)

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

    fun today(zone: ZoneId = TEHRAN): JalaliDate = fromLocalDate(LocalDate.now(zone))

    fun currentMonth(zone: ZoneId = TEHRAN): JalaliMonth = today(zone).let { JalaliMonth(it.year, it.month) }
}
