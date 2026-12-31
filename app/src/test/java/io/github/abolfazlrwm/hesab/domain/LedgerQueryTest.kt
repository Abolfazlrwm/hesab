package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.hesab.data.CASH_CHANNEL
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import io.github.abolfazlrwm.hesab.ui.DirectionFilter
import io.github.abolfazlrwm.hesab.ui.TransactionsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerQueryTest {
    private val purchase = TransactionEntity(
        id = 1, smsHash = "fixture", sender = "sample", body = "رسید ۴۲", timestamp = 0,
        kind = "transaction", bankId = null, bankName = "بانک ملی", direction = "out",
        amount = 125_004L, balance = 995L, fee = null, channel = "pos", accountKey = null,
        accountLast4 = null, counterpartyLast4 = null, category = "FOOD", note = "کیف ۲",
        jalaliYear = 1405, jalaliMonth = 1, jalaliDay = 1,
    )

    @Test
    fun acceptsCopiedAmountsAndThreeDigitSets() {
        for (query in listOf("12,500.4", "۱۲٬۵۰۰٫۴ تومان", "١٢٬٥٠٠٫٤", "۱۲۵٬۰۰۴ ریال", "12500")) {
            assertTrue(query, LedgerQuery(query).matches(purchase))
        }
        assertFalse(LedgerQuery("۱۲۵٬۰۰۴ تومان").matches(purchase))
        assertFalse(LedgerQuery("۱۲٬۵۰۰ تومان").matches(purchase))
        assertFalse(LedgerQuery("۱۲٬۵۰۰٫۵").matches(purchase))
    }

    @Test
    fun textKeepsItsWordsAndNormalizesLetterForms() {
        for (query in listOf("بانك ملي", "كيف 2", "رسید ٤٢", "خوراک", "  ")) {
            assertTrue(query, LedgerQuery(query).matches(purchase))
        }
        assertFalse(LedgerQuery("قسط ۱۲۵").matches(purchase))
        assertFalse(LedgerQuery("125/00").matches(purchase))
    }

    @Test
    fun cashIsFoundByTheNameItHasInTheList() {
        assertTrue(LedgerQuery("نقدي").matches(purchase.copy(bankName = null, channel = CASH_CHANNEL)))
        assertFalse(LedgerQuery("نقدی").matches(purchase))
    }

    @Test
    fun explicitAmountsReferToTheDisplayedValueNotAnotherNumberInTheMessage() {
        val row = purchase.copy(body = "مانده 99.5 تومان")
        assertFalse(LedgerQuery("99.5 تومان").matches(row))
        val notice = row.copy(kind = "balance", amount = null, direction = null, body = "مانده")
        assertTrue(LedgerQuery("۹۹٫۵ تومان").matches(notice))
        assertFalse(LedgerQuery("۹۹٫۵ تومان").matches(notice.copy(balance = null)))
        assertTrue(LedgerQuery(formatToman(Long.MIN_VALUE)).matches(notice.copy(balance = Long.MIN_VALUE)))
    }

    @Test
    fun directionChipsAndSignedAmountsAgree() {
        val deposit = purchase.copy(id = 2, direction = "in")
        val rows = listOf(purchase, deposit)
        assertEquals(listOf(purchase), TransactionsViewModel.applyFilter(rows, "−۱۲٬۵۰۰٫۴", DirectionFilter.ALL))
        assertEquals(listOf(deposit), TransactionsViewModel.applyFilter(rows, "+ 12500.4", DirectionFilter.ALL))
        assertEquals(listOf(deposit), TransactionsViewModel.applyFilter(rows, "12500", DirectionFilter.INCOME))
        assertEquals(rows, TransactionsViewModel.applyFilter(rows, "", DirectionFilter.ALL))
    }
}
