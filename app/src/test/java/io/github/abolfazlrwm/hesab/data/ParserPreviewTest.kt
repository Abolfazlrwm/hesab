package io.github.abolfazlrwm.hesab.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.abolfazlrwm.hesab.sms.RawSms
import io.github.abolfazlrwm.hesab.sms.SmsIngestor
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [34])
class ParserPreviewTest {
    private lateinit var database: HesabDatabase
    private lateinit var repository: TransactionRepository

    @Before
    fun setUp() {
        database = HesabDatabase.inMemory(ApplicationProvider.getApplicationContext())
        repository = TransactionRepository(database, "test")
    }

    @After
    fun tearDown() = database.close()

    private fun debit(timestamp: Long): TransactionEntity = requireNotNull(
        SmsIngestor.toEntity(RawSms("0999 992 0000", "برداشت مبلغ:120,000 ریال\nمانده:900,000 ریال", timestamp)),
    )

    @Test
    fun anEmptyLedgerAndCashOnlyLedgerHaveNoMessagesToCompare() = runTest {
        assertEquals(ParserPreview(), repository.previewParserChanges())
        repository.saveManual(ManualEntry(30_000, false, Category.FOOD, LocalDate.of(2026, 12, 20)))
        val before = database.transactionDao().getAll()
        assertEquals(1, before.size)
        assertEquals(ParserPreview(), repository.previewParserChanges())
        assertEquals(before, database.transactionDao().getAll())
    }

    @Test
    fun countsOverlappingDifferencesOnceWithoutChangingStoredRows() = runTest {
        val edited = debit(1_000).copy(
            category = Category.FOOD.name, categoryEdited = true, note = "یادداشت قبلی", noteEdited = true,
        )
        val legacy = debit(2_000).copy(kind = "balance", direction = null, amount = null, accountKey = "SAMAN:6789")
        val malformed = RawSms(edited.sender, "واریز مبلغ ۲۵۰٬۰۰ تومان\nمانده 3,000,000 تومان", 3_000)
        val rejected = debit(malformed.timestamp).copy(
            smsHash = SmsIngestor.hash(malformed), body = malformed.body, amount = 250,
        )
        val directionOnly = debit(4_000).copy(direction = "in")
        val dao = database.transactionDao()
        dao.insertAll(listOf(edited, legacy, rejected, directionOnly))
        val before = dao.getAll()
        val expected = ParserPreview(
            examined = 4, different = 3, rejected = 1, kindOrDirectionChanges = 2, amountChanges = 1, accountChanges = 1,
        )

        assertEquals(expected, repository.previewParserChanges())
        assertEquals(expected, repository.previewParserChanges())
        assertEquals(before, dao.getAll())
    }

    @Test
    fun aFeeOnlyDebitWithTheSameAmountCanLoseItsSeparateFee() = runTest {
        val sms = RawSms("0999 992 0000", "کارمزد:۲٬۰۰۰ ریال\nکارمزد:200 تومان\nمانده:900,000 ریال", 5_000)
        val fresh = requireNotNull(SmsIngestor.toEntity(sms))
        assertEquals(2_000L, fresh.amount)
        assertNull(fresh.fee)
        val dao = database.transactionDao()
        dao.insertAll(listOf(fresh.copy(fee = 2_000, note = "یادداشت نمونه", noteEdited = true)))
        val before = dao.getAll()

        assertEquals(ParserPreview(examined = 1, different = 1, feeChanges = 1), repository.previewParserChanges())
        assertEquals(before, dao.getAll())
    }

    @Test
    fun comparesAbsentValuesWithZeroAndKeepsTheBalanceSign() = runTest {
        fun parse(body: String, time: Long) = requireNotNull(SmsIngestor.toEntity(RawSms("0999 992 0000", body, time)))
        val missing = parse("برداشت مبلغ:120,000 ریال", 1_000)
        val zero = parse("برداشت مبلغ:120,000 ریال\nکارمزد:0 ریال\nمانده:0 ریال", 2_000)
        val overdrawn = parse("برداشت مبلغ:120,000 ریال\nمانده:-900,000 ریال", 3_000)
        assertEquals(null to null, missing.fee to missing.balance)
        assertEquals(0L to 0L, zero.fee to zero.balance)
        assertEquals(-900_000L, overdrawn.balance)

        val dao = database.transactionDao()
        dao.insertAll(listOf(
            missing.copy(fee = 0L, balance = 0L),
            zero.copy(fee = null, balance = null),
            overdrawn.copy(balance = 900_000L),
            debit(4_000),
            missing.copy(smsHash = "manual", sender = "", body = "", channel = "card"),
        ))
        val before = dao.getAll()
        assertEquals(
            ParserPreview(examined = 4, different = 3, feeChanges = 2, balanceChanges = 3),
            repository.previewParserChanges(),
        )
        assertEquals(before, dao.getAll())
    }

    @Test
    fun checksLaterPagesAndBoundsEachQueryToItsStartingId() = runTest {
        val dao = database.transactionDao()
        val ids = dao.insertAll((1L..101L).map(::debit))
        val through = requireNotNull(dao.lastEntryId())
        dao.insertAll(listOf(debit(102).copy(amount = 1)))

        assertEquals(listOf(ids.last()), dao.storedSmsForPreview(ids[99], through).map { it.id })
        assertEquals(ParserPreview(examined = 102, different = 1, amountChanges = 1), repository.previewParserChanges())
        assertEquals(102, repository.count())
    }
}
