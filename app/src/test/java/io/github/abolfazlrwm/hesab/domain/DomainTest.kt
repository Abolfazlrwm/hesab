package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.banksms.BankSms
import io.github.abolfazlrwm.hesab.data.Budget
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.sms.DemoData
import io.github.abolfazlrwm.hesab.sms.RawSms
import io.github.abolfazlrwm.hesab.sms.SmsIngestor
import io.github.abolfazlrwm.hesab.ui.budgetWarningFa
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime

class MoneyTest {
    @Test
    fun persianDigitsAndGrouping() {
        assertEquals("۱٬۲۳۴٬۵۶۷", 1_234_567L.groupedPersian())
        assertEquals("۰", 0L.groupedPersian())
        assertEquals("\u200E−۱٬۰۰۰", (-1_000L).groupedPersian())
    }

    @Test
    fun groupingHandlesBothLongLimitsWithOneSign() {
        assertEquals("\u200E−۹٬۲۲۳٬۳۷۲٬۰۳۶٬۸۵۴٬۷۷۵٬۸۰۸", Long.MIN_VALUE.groupedPersian())
        assertEquals("۹٬۲۲۳٬۳۷۲٬۰۳۶٬۸۵۴٬۷۷۵٬۸۰۷", Long.MAX_VALUE.groupedPersian())
    }

    @Test
    fun compactAndFullAmountsAgreeAroundZero() {
        for (rial in -10L..10L) {
            assertEquals(formatToman(rial), formatTomanShort(rial))
        }
        assertEquals("\u200E−۰٫۹ تومان", formatTomanShort(-9L))
        assertEquals("\u200E−۱ تومان", formatTomanShort(-10L))
    }

    @Test
    fun rialIsShownAsToman() {
        assertEquals("۱۲٬۵۰۰٬۰۰۰ تومان", formatToman(125_000_000L))
    }

    @Test
    fun finalRialIsNeverLostOnTheFullAmount() {
        assertEquals("۰٫۱ تومان", formatToman(1L))
        assertEquals("\u200E−۱٫۱ تومان", formatToman(-11L))
        assertEquals("۹۰٬۵۳۳٬۰۲۱٫۴ تومان", formatToman(905_330_214L))
        assertEquals("۹۲۲٬۳۳۷٬۲۰۳٬۶۸۵٬۴۷۷٬۵۸۰٫۷ تومان", formatToman(Long.MAX_VALUE))
        assertEquals("\u200E−۹۲۲٬۳۳۷٬۲۰۳٬۶۸۵٬۴۷۷٬۵۸۰٫۸ تومان", formatToman(Long.MIN_VALUE))
    }

    @Test
    fun transactionAmountsShowTheirDirection() {
        assertEquals("\u200E+۴۵٬۰۰۰٬۰۰۰ تومان", formatSignedToman(450_000_000L, income = true))
        assertEquals("\u200E−۳۴۰٬۰۰۰ تومان", formatSignedToman(3_400_000L, income = false))
    }

    @Test
    fun compactAmountsPromoteOnlyAtTheRoundingBoundary() {
        assertEquals("۹۹۹٫۹ تومان", formatTomanShort(9_999L))
        assertEquals("۱ هزار تومان", formatTomanShort(10_000L))
        assertEquals("\u200E−۱٫۵ هزار تومان", formatTomanShort(-15_000L))
        assertEquals("۹۹۹٫۹ هزار تومان", formatTomanShort(9_999_499L))
        assertEquals("۱ میلیون تومان", formatTomanShort(9_999_500L))
        assertEquals("۱ میلیارد تومان", formatTomanShort(9_999_500_000L))
    }

    @Test
    fun amountsInWords() {
        val words = mapOf(
            7L to "هفت",
            1_000L to "هزار",
            180_000L to "صد و هشتاد هزار",
            1_001_015L to "یک میلیون و هزار و پانزده",
            2_340_500L to "دو میلیون و سیصد و چهل هزار و پانصد",
            99_000_000_021L to "نود و نه میلیارد و بیست و یک",
        )
        for ((amount, text) in words) assertEquals(text, amount.toPersianWords())
    }

    @Test
    fun aTypedOrPastedAmountIsReducedToItsDigits() {
        assertEquals("180000", tomanDigits("۱۸۰٬۰۰۰ تومان"))
        assertEquals("", tomanDigits("۰۰"))
        assertEquals("9".repeat(MAX_TOMAN_DIGITS), tomanDigits("9".repeat(20)))
    }

    @Test
    fun onlyAmountsAreHidden() {
        assertEquals("•••• تومان", hideAmounts(formatSignedToman(3_400_000L, income = false)))
        assertEquals("•••• تومان", hideAmounts(formatTomanShort(-15_000L)))
        assertEquals("•••• تومان کمتر از همین موقع در ۱۷ آبان", hideAmounts("${formatTomanShort(75_000_000L)} کمتر از همین موقع در ۱۷ آبان"))
        assertEquals("•••• تومان از سقف •••• تومان مانده", hideAmounts("۱٫۲ میلیون تومان از سقف ۵ میلیون تومان مانده"))
    }

    @Test
    fun aMessageLosesAllItsNumbers() {
        assertEquals("کارت:••••\nخرید شتابي:••••\nمانده:-••••", hideNumbers("کارت:7731\nخرید شتابي:3,400,000\nمانده:-1,750,000"))
        assertEquals("مبلغ •••• تومان در ••••", hideNumbers("مبلغ ۳۴۰٬۰۰۰٫۵ تومان در ١٤٠٥/٠٩/١٧"))
    }

    @Test
    fun shortForms() {
        assertEquals("۴۵ میلیون تومان", formatTomanShort(450_000_000L))
        assertEquals("۱٫۲ میلیون تومان", formatTomanShort(12_000_000L))
        assertEquals("۳۵۰ هزار تومان", formatTomanShort(3_500_000L))
        assertEquals("۲ میلیارد تومان", formatTomanShort(20_000_000_000L))
    }
}

class JalaliCalendarTest {
    @Test
    fun knownDays() {
        assertEquals(JalaliDate(1405, 9, 17), JalaliCalendar.fromLocalDate(LocalDate.of(2026, 12, 8)))
        assertEquals(JalaliDate(1405, 1, 1), JalaliCalendar.fromLocalDate(LocalDate.of(2026, 3, 21)))
    }

    @Test
    fun tehranMidnightDecidesTheDay() {
        // 21:00 UTC on 7 Dec is already 00:30 on 8 Dec in Tehran (UTC+3:30).
        val millis = ZonedDateTime.parse("2026-12-07T21:00:00Z").toInstant().toEpochMilli()
        assertEquals(JalaliDate(1405, 9, 17), JalaliCalendar.fromEpochMillis(millis))
    }

    @Test
    fun monthNavigation() {
        assertEquals(JalaliMonth(1404, 12), JalaliMonth(1405, 1).previous())
        assertEquals(JalaliMonth(1406, 1), JalaliMonth(1405, 12).next())
        assertEquals(JalaliMonth(1404, 7), JalaliMonth(1405, 1) + -6)
        assertEquals("آذر ۱۴۰۵", JalaliMonth(1405, 9).format())
    }

    @Test
    fun daysOfAMonth() {
        assertEquals(LocalDate.of(2026, 3, 21), JalaliMonth(1405, 1).days().first())
        assertEquals(LocalDate.of(2027, 1, 20), JalaliMonth(1405, 10).days().last())
        // 1403 was a leap year.
        assertEquals(listOf(30, 29, 29), listOf(1403, 1404, 1405).map { JalaliMonth(it, 12).days().size })
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun todayChangesEveryMidnightInTehran() = runTest {
        val start = Instant.parse("2026-12-21T20:28:00Z")
        val days = mutableListOf<JalaliDate>()
        backgroundScope.launch { JalaliCalendar.observeToday { start.plusMillis(currentTime) }.toList(days) }
        advanceTimeBy(Duration.ofDays(2).toMillis())
        assertEquals(listOf(JalaliDate(1405, 9, 30), JalaliDate(1405, 10, 1), JalaliDate(1405, 10, 2)), days)
    }

}

class CategorizerTest {
    private fun guess(body: String, sender: String, rules: Map<String, Category> = emptyMap()): Category =
        Categorizer.guess(BankSms.parse(body, sender)!!, body, rules)

    @Test
    fun channelsMapToCategories() {
        assertEquals(Category.PURCHASE, guess("کارت:7731\nخرید شتابي:3,400,000\nمانده:40,718,902", "98700719"))
        assertEquals(Category.CASH, guess("بانک خاورمیانه\nبرداشت وجه از خودپرداز\n-2,010,000\nمانده 215,700,410", "+9820004861"))
        assertEquals(Category.INTEREST, guess("ملت\nواریز سود کوتاه مدت\nحساب6620318\nمبلغ3,215,870", "6104"))
        assertEquals(Category.FEES, guess("بانک خاورمیانه\n-660,000\nکارمزد اطلاع رسانی پیامکی", "+9820004861"))
        assertEquals(Category.BILLS, guess("بانك سامان\nپرداخت قبض برق\nمبلغ 4,120,000 ریال", "0999 992 0000"))
    }

    @Test
    fun rememberedCounterpartyWins() {
        val body = "بانک خاورمیانه\nانتقال از اینترنت بانک به\nکارت 8820\n-4,200,000"
        val rules = mapOf("cp:out:card:8820" to Category.HOUSING)
        assertEquals(Category.HOUSING, guess(body, "+9820004861", rules))
        assertEquals(Category.TRANSFER_OUT, guess(body, "+9820004861"))
    }
}

class SmsIngestorTest {
    private val now = ZonedDateTime.parse("2026-12-08T09:00:00+03:30").toInstant().toEpochMilli()

    @Test
    fun verifiedBankSmsBecomesARow() {
        val row = SmsIngestor.toEntity(RawSms("Bank Mellat", "حساب3184402917\nبرداشت250,000,000\nمانده86,410,552", now))
        assertNotNull(row)
        row!!
        assertEquals("MELLAT", row.bankId)
        assertEquals("out", row.direction)
        assertEquals(250_000_000L, row.amount)
        assertEquals(86_410_552L, row.balance)
        assertEquals("MELLAT:2917", row.accountKey)
        assertEquals(Triple(1405, 9, 17), Triple(row.jalaliYear, row.jalaliMonth, row.jalaliDay))
    }

    @Test
    fun aBalanceCorrectionRequiresTheSameVerifiedAccountAndExactMagnitude() {
        val sms = RawSms("98700719", "کارت:7731\nخرید شتابي:3,400,000\nمانده:-1,750,000", now)
        val signed = requireNotNull(SmsIngestor.toEntity(sms))
        val old = signed.copy(balance = 1_750_000L)
        assertEquals(-1_750_000L, SmsIngestor.correctedOverdraft(old))
        assertNull(SmsIngestor.correctedOverdraft(signed))
        assertNull(SmsIngestor.correctedOverdraft(old.copy(balance = null)))
        assertNull(SmsIngestor.correctedOverdraft(old.copy(balance = 1_750_001L)))
        assertNull(SmsIngestor.correctedOverdraft(old.copy(sender = "Sample")))
        assertNull(SmsIngestor.correctedOverdraft(old.copy(bankId = "MELLAT")))
        assertNull(SmsIngestor.correctedOverdraft(old.copy(accountLast4 = "0000")))
        assertNull(SmsIngestor.correctedOverdraft(old.copy(amount = 3_400_001L)))
    }

    @Test
    fun aMinusOnTheDebitDoesNotNegateTheRemainingBalance() {
        val sms = RawSms("+9820004861", "بانک خاورمیانه\nبرداشت وجه از خودپرداز\n-2,000,000\nمانده 215,700,410", now)
        val row = requireNotNull(SmsIngestor.toEntity(sms))
        assertEquals(215_700_410L, row.balance)
        assertNull(SmsIngestor.correctedOverdraft(row))
    }

    @Test
    fun moneyInABluBoxNeitherComesInNorGoesOut() {
        fun blu(line: String) = SmsIngestor.toEntity(RawSms("0999 998 7641", "بلو\n$line\nموجودی: 95,000,000 ریال", now))
        val put = requireNotNull(blu("مبلغ 5,000,000 ریال از حساب در باکس «خرید ماشین» نشست."))
        assertEquals("out" to Category.OWN_TRANSFER_OUT, put.direction to put.categoryEnum)
        assertEquals(5_000_000L to 95_000_000L, put.amount to put.balance)
        val taken = requireNotNull(blu("مبلغ 2,000,000 ریال از باکس «خرید ماشین» به حساب شما نشست."))
        assertEquals("in" to Category.OWN_TRANSFER_IN, taken.direction to taken.categoryEnum)

        val spent = requireNotNull(blu("کاربر عزیز، 1,250,000 ریال از حساب شما پرید."))
        assertEquals("out" to Category.OTHER_OUT, spent.direction to spent.categoryEnum)
        val received = requireNotNull(blu("کاربر عزیز، 750,000,000 ریال به حساب شما نشست."))
        assertEquals("in" to Category.OTHER_IN, received.direction to received.categoryEnum)
    }

    @Test
    fun strangersOtpsAndAdvertsAreIgnored() {
        assertNull(SmsIngestor.toEntity(RawSms("+989121234567", "بانک سامان\nواریز مبلغ 300,000,000 ریال", now)))
        assertNull(SmsIngestor.toEntity(RawSms("0999 992 0000", "رمز یکبار مصرف شما: 48213", now)))
        assertNull(SmsIngestor.toEntity(RawSms("6037", "رمز پویا: 739214\nمبلغ: 1,200,000 ریال", now)))
    }

    @Test
    fun hashIsStableAndDistinguishesMessages() {
        val a = RawSms("6104", "body", 1L)
        assertEquals(SmsIngestor.hash(a), SmsIngestor.hash(a.copy()))
        assertNotEquals(SmsIngestor.hash(a), SmsIngestor.hash(a.copy(timestamp = 2L)))
    }

    @Test
    fun everyDemoMessageIsAccepted() {
        val messages = DemoData.messages(now)
        val rows = messages.mapNotNull { SmsIngestor.toEntity(it) }
        assertEquals(messages.size, rows.size)
        assertTrue(rows.all { it.bankId != null })
    }
}

class SummaryTest {
    private val now = ZonedDateTime.parse("2026-12-08T09:00:00+03:30").toInstant().toEpochMilli()
    private val rows = DemoData.messages(now).mapNotNull { SmsIngestor.toEntity(it) }.sortedByDescending { it.timestamp }

    @Test
    fun totalsAddUp() {
        val summary = summarize(rows)
        assertEquals(summary.income - summary.expense, summary.net)
        assertEquals(summary.expense, summary.expenseByCategory.sumOf { it.total })
        assertEquals(summary.income, summary.incomeByCategory.sumOf { it.total })
        assertTrue(summary.expenseByCategory.zipWithNext().all { (a, b) -> a.total >= b.total })
    }

    @Test
    fun anOwnTransferOnlyAddsItsFee() {
        val transfer = rows.first { !it.isIncome }.copy(category = "OWN_TRANSFER_OUT", fee = 9_000)
        val expected = MonthSummary.EMPTY.copy(fees = 9_000, transactionCount = 1, ownTransferCount = 1)
        assertEquals(expected, summarize(listOf(transfer)))
    }

    @Test
    fun budgetsCompareSpendingWithTheirLimit() {
        val summary = summarize(rows)
        val purchases = summary.expenseByCategory.first { it.category == Category.PURCHASE }.total
        val budgets = listOf(
            Budget("FOOD", 50_000_000L),
            Budget("PURCHASE", purchases * 2),
            Budget("BILLS", 1_000L),
            Budget("FROM_A_NEWER_VERSION", 1L),
        )
        val (bills, purchase, food) = budgetProgress(summary, budgets).also { assertEquals(3, it.size) }
        assertEquals(Category.BILLS, bills.category)
        assertTrue(bills.isOver)
        assertEquals(BudgetProgress(Category.PURCHASE, purchases, purchases * 2), purchase)
        assertEquals(0.5f, purchase.share, 0.001f)
        assertEquals(BudgetProgress(Category.FOOD, 0, 50_000_000L), food)
    }

    @Test
    fun aBudgetThatWillRunOutComesBeforeOneThatIsNearlyUsedUp() {
        val summary = MonthSummary.EMPTY.copy(
            expenseByCategory = listOf(
                CategoryTotal(Category.BILLS, 9_000_000, 1),
                CategoryTotal(Category.FOOD, 6_000_000, 12),
                CategoryTotal(Category.TRANSPORT, 11_000_000, 20),
            ),
        )
        val budgets = listOf(Budget("BILLS", 10_000_000), Budget("FOOD", 10_000_000), Budget("TRANSPORT", 10_000_000))
        val rest = mapOf(Category.FOOD to 6_500_000L, Category.HEALTH to 1_000_000L)
        val (transport, food, bills) = budgetProgress(summary, budgets, rest)
        assertTrue(transport.isOver && !transport.willBeOver)
        assertTrue(food.willBeOver && !food.isOver)
        assertEquals("تا آخر ماه احتمالاً ۲۵۰ هزار تومان از سقف رد می‌شود", budgetWarningFa(food))
        assertEquals(BudgetProgress(Category.BILLS, 9_000_000, 10_000_000), bills)
    }

    @Test
    fun latestBalancePerAccount() {
        val balances = latestBalances(rows)
        assertEquals(balances.size, balances.map { it.accountKey }.toSet().size)
        val blu = balances.first { it.accountKey.startsWith("BLU") }
        assertEquals(593_900_000L, blu.balance)
    }
}
