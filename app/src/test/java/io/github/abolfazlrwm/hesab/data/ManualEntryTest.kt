package io.github.abolfazlrwm.hesab.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.JalaliDate
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.summarize
import io.github.abolfazlrwm.hesab.sms.DemoData
import io.github.abolfazlrwm.hesab.sms.RawSms
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [34])
class ManualEntryTest {
    private lateinit var database: HesabDatabase
    private lateinit var repository: TransactionRepository

    private val day = LocalDate.of(2026, 12, 31)
    private val bread = ManualEntry(1_800_000, isIncome = false, Category.FOOD, day, "نان")

    @Before
    fun setUp() {
        database = HesabDatabase.inMemory(ApplicationProvider.getApplicationContext())
        repository = TransactionRepository(database, "test")
    }

    @After
    fun tearDown() = database.close()

    private suspend fun rows() = repository.observeAll().first()

    @Test
    fun anEntryCountsInTheMonthOfItsDay() = runTest {
        repository.saveManual(bread)
        repository.saveManual(bread.copy(day = LocalDate.of(2026, 12, 21)))
        val month = repository.observeMonth(JalaliMonth(1405, 10)).first()
        assertEquals(1_800_000L, summarize(month).expense)
        assertEquals(JalaliDate(1405, 10, 10), month.single().date)
        assertEquals(JalaliDate(1405, 10, 10), JalaliCalendar.fromEpochMillis(month.single().timestamp))
        assertEquals(JalaliDate(1405, 10, 11), JalaliCalendar.fromEpochMillis(month.single().timestamp + 1))
    }

    @Test
    fun anEditedEntryKeepsItsPlaceUntilItsDayChanges() = runTest {
        repository.saveManual(bread)
        val old = rows().single()
        repository.saveManual(bread.copy(amount = 2_000_000, note = "نان و پنیر"), old)
        assertEquals(old.copy(amount = 2_000_000, note = "نان و پنیر"), rows().single())

        repository.saveManual(bread.copy(day = day.minusDays(1)), old)
        val moved = rows().single()
        assertEquals(old.id to JalaliDate(1405, 10, 9), moved.id to moved.date)
        assertEquals(moved.date, JalaliCalendar.fromEpochMillis(moved.timestamp))
    }

    @Test
    fun entriesFromMessagesCannotBeDeleted() = runTest {
        repository.ingest(DemoData.messages().take(1))
        repository.saveManual(bread)
        for (row in rows()) repository.deleteManual(row.id)
        assertFalse(rows().single().isManual)
    }

    @Test
    fun aCardPaymentIsNotMistakenForAMessage() = runTest {
        repository.saveManual(bread.copy(paymentMethod = PaymentMethod.CARD))
        val payment = rows().single()
        assertEquals(PaymentMethod.CARD, payment.paymentMethod)
        assertFalse(repository.observeHasMessages().first())
        repository.deleteManual(payment.id)
        assertEquals(emptyList<TransactionEntity>(), rows())
    }

    @Test
    fun theFormStartsWithWhatMessagesLeaveOut() = runTest {
        assertEquals(PaymentMethod.CARD, repository.observeUsualMethod().first())
        repository.saveManual(bread)
        assertEquals(PaymentMethod.CASH, repository.observeUsualMethod().first())
        repository.saveManual(bread.copy(day = day.plusDays(1), paymentMethod = PaymentMethod.CARD))
        assertEquals(PaymentMethod.CARD, repository.observeUsualMethod().first())
        repository.ingest(DemoData.messages().take(1))
        assertEquals(PaymentMethod.CASH, repository.observeUsualMethod().first())
    }

    @Test
    fun aBackupBringsADeletedEntryBackOnce() = runTest {
        val password = "cash fixture".toCharArray()
        repository.saveManual(bread)
        val saved = rows().single()
        val backup = repository.exportBackup(password)
        assertEquals(0, repository.importBackup(backup, password))
        repository.deleteManual(saved.id)
        assertEquals(1, repository.importBackup(backup, password))
        assertEquals(saved, rows().single().copy(id = saved.id))
    }

    @Test
    fun whatIsBoughtMostOftenIsOfferedFirst() = runTest {
        val taxi = ManualEntry(300_000, isIncome = false, Category.TRANSPORT, day, "تاکسی")
        for (daysAgo in 5L..6L) repository.saveManual(taxi.copy(day = day.minusDays(daysAgo)))
        for (amount in 1L..3L) repository.saveManual(bread.copy(amount = amount * 1_000_000, day = day.minusDays(amount)))
        val usual = repository.observeUsualEntries().first()
        assertEquals(listOf(300_000L, 1_000_000L, 2_000_000L), usual.map { it.amount })
        assertEquals(day.minusDays(5), usual.first().date.toLocalDate())
    }

    @Test
    fun cashIsNeverTheOtherHalfOfATransfer() = runTest {
        repository.saveManual(ManualEntry(95_000_000, isIncome = true, Category.OTHER_IN, LocalDate.now(JalaliCalendar.TEHRAN)))
        val body = "بانك سامان\nبرداشت مبلغ 95,000,000 انتقال وجه\nاز  841-800-2203117-1\nمانده 505,330,214"
        repository.ingest(listOf(RawSms("0999 992 0000", body, System.currentTimeMillis())))
        assertEquals(setOf(Category.OTHER_IN, Category.TRANSFER_OUT), rows().map { it.categoryEnum }.toSet())
    }
}
