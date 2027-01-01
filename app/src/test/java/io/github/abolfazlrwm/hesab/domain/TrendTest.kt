package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.ManualEntry
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import io.github.abolfazlrwm.hesab.ui.comparedWithFa
import io.github.abolfazlrwm.hesab.ui.comparisonFa
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrendTest {
    private val mehr = JalaliMonth(1405, 7)
    private val aban = JalaliMonth(1405, 8)
    private val azar = JalaliMonth(1405, 9)
    private val today = JalaliDate(1405, 9, 17)

    private fun spent(month: JalaliMonth, day: Int, toman: Long, category: Category = Category.FOOD): TransactionEntity {
        val date = JalaliDate(month.year, month.month, day).toLocalDate()
        return ManualEntry(toman * 10, category.isIncome, category, date).toRow()
    }

    private val rows = listOf(
        spent(mehr, day = 2, toman = 4_000_000),
        spent(aban, day = 5, toman = 1_000_000),
        spent(aban, day = 17, toman = 2_000_000),
        spent(aban, day = 18, toman = 5_000_000),
        spent(azar, day = 10, toman = 1_600_000),
        spent(azar, day = 10, toman = 45_000_000, Category.SALARY),
        spent(azar, day = 11, toman = 9_000_000, Category.OWN_TRANSFER_OUT),
    )
    private val totals = monthTotals(rows, chartMonths(azar, azar), began = mehr)

    @Test
    fun onlySpendingCountsFromTheMonthTheLedgerBegan() {
        assertEquals(listOf(mehr, aban, azar), totals.map { it.month })
        assertEquals(listOf(40_000_000L, 80_000_000L, 16_000_000L), totals.map { it.total })
        assertEquals(listOf(true, false, false), totals.map { it.isFirst })
    }

    @Test
    fun recordedCashIsTakenOffItsWithdrawal() {
        val withdrawal = spent(azar, day = 3, toman = 500_000)
        val recorded = mapOf(withdrawal.smsHash to 2_000_000L)
        assertEquals(3_000_000L, monthTotals(listOf(withdrawal), listOf(azar), began = azar, recorded).single().total)
    }

    @Test
    fun aMonthThatIsNotOverIsComparedWithTheSameDays() {
        val comparison = requireNotNull(compare(totals, azar, today))
        assertEquals(Comparison(aban, until = 17, total = 16_000_000, totalBefore = 30_000_000), comparison)
        assertEquals("۱٫۴ میلیون تومان کمتر از همین موقع در آبان", comparisonFa(comparison))
        assertEquals("تا ۱۷ آبان ۳ میلیون تومان خرج شده بود.", comparedWithFa(comparison))
    }

    @Test
    fun aCategoryOnlyCountsItsOwnEntries() {
        val salary = monthTotals(rows, chartMonths(azar, azar), began = mehr, category = Category.SALARY)
        assertEquals(listOf(0L, 0L, 450_000_000L), salary.map { it.total })
        val comparison = requireNotNull(compare(salary, azar, today))
        assertEquals("تا ۱۷ آبان واریزی ثبت نشده بود.", comparedWithFa(comparison, isIncome = true))
    }

    @Test
    fun aFinishedMonthIsComparedAsAWhole() {
        val sinceShahrivar = monthTotals(rows, chartMonths(azar, azar), began = mehr.previous())
        val comparison = requireNotNull(compare(sinceShahrivar, aban, today))
        assertEquals(Comparison(mehr, until = null, total = 80_000_000, totalBefore = 40_000_000), comparison)
        assertEquals("۴ میلیون تومان بیشتر از مهر", comparisonFa(comparison))
        assertEquals("در مهر ۴ میلیون تومان خرج شده بود.", comparedWithFa(comparison))
    }

    @Test
    fun theMonthTheLedgerBeganIsNotComparedWith() {
        assertNull(compare(totals, aban, today))
        assertNull(compare(totals, mehr, today))
        assertNull(compare(emptyList(), azar, today))
    }

    @Test
    fun farvardinCanGoOnLongerThanEsfand() {
        val esfand = JalaliMonth(1405, 12)
        val farvardin = esfand.next()
        val rows = listOf(spent(esfand, day = 29, toman = 700_000), spent(farvardin, day = 30, toman = 700_000))
        val totals = monthTotals(rows, listOf(esfand, farvardin), began = azar)
        val comparison = requireNotNull(compare(totals, farvardin, JalaliDate(1406, 1, 30)))
        assertEquals(29, comparison.until)
        assertEquals("به اندازهٔ همین موقع در اسفند", comparisonFa(comparison))
    }

    @Test
    fun theChartOnlyMovesForMonthsThatAreTooOld() {
        fun ends(month: JalaliMonth) = chartMonths(month, azar).let { it.first().month to it.last().month }
        assertEquals(4 to 9, ends(azar))
        assertEquals(4 to 9, ends(JalaliMonth(1405, 5)))
        assertEquals(3 to 8, ends(JalaliMonth(1405, 4)))
        assertEquals(JalaliMonth(1404, 12) to JalaliMonth(1405, 5), chartMonths(JalaliMonth(1405, 1), azar).let { it.first() to it.last() })
    }

    @Test
    fun aChartUsesOneUnit() {
        assertEquals(listOf("۶٫۶", "۰٫۱", "۰"), listOf(65_830_000L, 660_000L, 0L).map(ChartUnit.of(65_830_000)::format))
        assertEquals(listOf("۹۹۹٫۹", "۶۶"), listOf(9_999_000L, 660_000L).map(ChartUnit.of(9_999_000)::format))
    }
}
