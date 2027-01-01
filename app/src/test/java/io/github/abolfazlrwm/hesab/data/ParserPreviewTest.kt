package io.github.abolfazlrwm.hesab.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.abolfazlrwm.hesab.sms.RawSms
import io.github.abolfazlrwm.hesab.sms.SmsIngestor
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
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
        repository.saveCash(CashEntry(30_000, false, Category.FOOD, LocalDate.of(2026, 12, 20)))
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
