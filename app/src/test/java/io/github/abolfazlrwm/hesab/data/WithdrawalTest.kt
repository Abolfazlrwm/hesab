package io.github.abolfazlrwm.hesab.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.Withdrawal
import io.github.abolfazlrwm.hesab.domain.lastBefore
import io.github.abolfazlrwm.hesab.sms.RawSms
import kotlinx.coroutines.flow.first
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
class WithdrawalTest {
    private lateinit var database: HesabDatabase
    private lateinit var repository: TransactionRepository

    // 29 Azar and 10 Dey 1405.
    private val withdrawn = LocalDate.of(2026, 12, 20)
    private val spent = LocalDate.of(2026, 12, 31)

    @Before
    fun setUp() {
        database = HesabDatabase.inMemory(ApplicationProvider.getApplicationContext())
        repository = TransactionRepository(database, "test")
    }

    @After
    fun tearDown() = database.close()

    private fun atm(day: LocalDate = withdrawn) = RawSms(
        sender = "+9820004861",
        body = "بانک خاورمیانه\nبرداشت وجه از خودپرداز\n-5,000,000\nمانده 215,700,410",
        timestamp = day.atTime(12, 0).atZone(JalaliCalendar.TEHRAN).toInstant().toEpochMilli(),
    )

    private suspend fun withdraw(sms: RawSms = atm()): TransactionEntity {
        repository.ingest(listOf(sms))
        return repository.observeAll().first().first { !it.isManual }
    }

    private fun bread(withdrawal: TransactionEntity?, amount: Long = 1_800_000, day: LocalDate = spent) =
        ManualEntry(amount, isIncome = false, Category.FOOD, day, "نان", withdrawal)

    private suspend fun spending(month: Int): Map<Category, Long> =
        repository.observeSummary(JalaliMonth(1405, month)).first().expenseByCategory.associate { it.category to it.total }

    @Test
    fun cashCountsWhereItWasSpentAndNotAgainInTheWithdrawal() = runTest {
        val withdrawal = withdraw()
        repository.saveManual(bread(withdrawal, day = withdrawn))
        assertEquals(mapOf(Category.CASH to 3_200_000L, Category.FOOD to 1_800_000L), spending(month = 9))
        assertEquals(5_000_000L, repository.observeSummary(JalaliMonth(1405, 9)).first().expense)

        repository.saveManual(bread(withdrawal))
        assertEquals(mapOf(Category.CASH to 1_400_000L, Category.FOOD to 1_800_000L), spending(month = 9))
        assertEquals(mapOf(Category.FOOD to 1_800_000L), spending(month = 10))
    }

    @Test
    fun spendingMoreThanTheWithdrawalNeverGoesBelowZero() = runTest {
        repository.saveManual(bread(withdraw(), amount = 6_000_000, day = withdrawn))
        assertEquals(mapOf(Category.FOOD to 6_000_000L), spending(month = 9))
    }

    @Test
    fun aDeletedEntryLeavesItsMoneyToTheWithdrawalAgain() = runTest {
        repository.saveManual(bread(withdraw()))
        repository.deleteManual(repository.observeAll().first().single { it.isManual }.id)
        assertEquals(mapOf(Category.CASH to 5_000_000L), spending(month = 9))
        assertEquals(emptyMap<Category, Long>(), spending(month = 10))
    }

    @Test
    fun theMoneyOfAnEntryIsFreeWhileItIsEdited() = runTest {
        val withdrawal = withdraw()
        repository.saveManual(bread(withdrawal))
        val entry = repository.observeAll().first().single { it.isManual }
        assertEquals(listOf(Withdrawal(withdrawal, 3_200_000)), repository.observeWithdrawals(edited = null).first())
        assertEquals(listOf(Withdrawal(withdrawal, 5_000_000)), repository.observeWithdrawals(edited = entry).first())
    }

    @Test
    fun detailsConnectBothSides() = runTest {
        val withdrawal = withdraw()
        repository.saveManual(bread(withdrawal))
        val entry = repository.observeAll().first().single { it.isManual }
        assertEquals(listOf(entry), repository.observeDetail(withdrawal.id).first()?.paidWithIt)
        assertEquals(withdrawal, repository.observeDetail(entry.id).first()?.withdrawal)
    }

    @Test
    fun aBackupKeepsTheConnectionWhenTheInboxHasAnotherTime() = runTest {
        val password = "withdrawal fixture".toCharArray()
        val live = atm()
        repository.saveManual(bread(withdraw(live)))
        val backup = repository.exportBackup(password)

        repository.deleteAll()
        withdraw(live.copy(timestamp = live.timestamp + 5_000, sentAt = live.timestamp))
        repository.importBackup(backup, password)
        assertEquals(mapOf(Category.CASH to 3_200_000L), spending(month = 9))
        assertEquals(mapOf(Category.FOOD to 1_800_000L), spending(month = 10))
    }

    @Test
    fun cashIsTakenFromTheLastWithdrawalOfTheMonthBeforeIt() = runTest {
        for (daysBefore in listOf(40L, 20L, 3L)) repository.ingest(listOf(atm(spent.minusDays(daysBefore))))
        val withdrawals = repository.observeWithdrawals(edited = null).first()
        fun daysBetween(day: LocalDate) = withdrawals.lastBefore(day)?.let { it.row.date.toLocalDate().until(spent).days }
        assertEquals(3, daysBetween(spent))
        assertEquals(3, daysBetween(spent.minusDays(3)))
        assertEquals(20, daysBetween(spent.minusDays(4)))
        assertNull(withdrawals.lastBefore(spent.minusDays(41)))
    }
}
