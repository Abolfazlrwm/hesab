package io.github.abolfazlrwm.hesab.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.abolfazlrwm.hesab.domain.JalaliDate
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.MonthTotal
import io.github.abolfazlrwm.hesab.sms.DemoData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [34])
class MonthTotalsTest {
    private val database = HesabDatabase.inMemory(ApplicationProvider.getApplicationContext())
    private val repository = TransactionRepository(database, "test")

    private val now = ZonedDateTime.parse("2026-12-08T09:00:00+03:30").toInstant().toEpochMilli()
    private val today = JalaliDate(1405, 9, 17)
    private val azar = JalaliMonth(1405, 9)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun theyStartWithTheLedgerAndAgreeWithTheReport() = runTest {
        assertEquals(emptyList<MonthTotal>(), repository.observeTotals(azar, today).first())

        val sinceMehr = now - Duration.ofDays(75).toMillis()
        repository.ingest(DemoData.messages(now).filter { it.timestamp > sinceMehr })
        val totals = repository.observeTotals(azar, today).first()
        assertEquals(listOf(7, 8, 9), totals.map { it.month.month })
        for (total in totals) assertEquals(repository.observeSummary(total.month).first().expense, total.total)
    }

    @Test
    fun theRestOfTheMonthIsLearnedFromTheMonthsBefore() = runTest {
        assertEquals(emptyMap<Category, Long>(), repository.observeRestOfMonth(today).first())

        repository.ingest(DemoData.messages(now))
        val month = repository.observeTotals(azar, today).first().last()
        val rest = repository.observeRestOfMonth(today).first()
        assertEquals(22_200_000L, requireNotNull(month.expected) - month.total)
        assertEquals(9_200_000L, rest[Category.PURCHASE])
        assertEquals(0L, rest[Category.BILLS])
    }
}
