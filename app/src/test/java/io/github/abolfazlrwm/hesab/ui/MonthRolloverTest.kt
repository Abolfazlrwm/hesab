package io.github.abolfazlrwm.hesab.ui

import android.app.Application
import android.os.Bundle
import android.os.Parcel
import androidx.activity.ComponentActivity
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.HesabDatabase
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.sms.RawSms
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant

// Room answers on its own threads, so these tests wait in real time and only move the calendar virtually.
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [34])
class MonthRolloverTest {
    private val scheduler = TestCoroutineScheduler()
    private val lastMinuteOfAzar = Instant.parse("2026-12-21T20:29:00Z")
    private val azar = JalaliMonth(1405, 9)
    private val dey = JalaliMonth(1405, 10)
    private lateinit var database: HesabDatabase
    private lateinit var repository: TransactionRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher(scheduler))
        database = HesabDatabase.inMemory(ApplicationProvider.getApplicationContext())
        repository = TransactionRepository(database, "test")
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private fun clock(): Instant = lastMinuteOfAzar.plusMillis(scheduler.currentTime)

    // Room may still be answering when a test ends. Dispatchers.Main can't be reset before that is over.
    private suspend fun ViewModel.stop() = viewModelScope.coroutineContext.job.cancelAndJoin()

    @Test
    fun homeStartsTheNewMonthWithoutBeingReopened() = runBlocking<Unit> {
        val purchase = RawSms("98700719", "کارت:7731\nخرید شتابي:3,400,000\nمانده:40,718,902", lastMinuteOfAzar.toEpochMilli())
        val nextDay = lastMinuteOfAzar.plus(Duration.ofDays(1)).toEpochMilli()
        val later = RawSms("98700719", "کارت:7731\nخرید شتابي:12,750,000\nمانده:27,968,902", nextDay)
        repository.ingest(listOf(purchase, later))
        repository.setBudget(Category.PURCHASE, 10_000_000)

        val home = HomeViewModel(repository, ::clock)
        val open = home.state.launchIn(this)
        val before = withTimeout(10_000) { home.state.first { it.loaded } }
        assertEquals(azar, before.month)
        assertEquals(3_400_000L, before.summary.expense)
        assertEquals(3_400_000L, before.budgets.single().spent)

        scheduler.advanceTimeBy(60_002)
        val after = withTimeout(10_000) { home.state.first { it.month == dey } }
        assertEquals(12_750_000L, after.summary.expense)
        assertEquals(12_750_000L, after.budgets.single().spent)
        open.cancel()
        home.stop()
    }

    @Test
    fun homeComparesOneMoreDayAfterEveryMidnight() = runBlocking<Unit> {
        // One in Aban, and one each on 1 and 2 Azar.
        for (daysAgo in listOf(45L, 29L, 28L)) {
            val sent = lastMinuteOfAzar.minus(Duration.ofDays(daysAgo)).toEpochMilli()
            repository.ingest(listOf(RawSms("98700719", "کارت:7731\nخرید شتابي:3,400,000\nمانده:40,718,902", sent)))
        }
        val home = HomeViewModel(repository, ::clock)
        val open = home.state.launchIn(this)
        suspend fun spentInAzarUntil(day: Int) = withTimeout(10_000) {
            home.state.first { it.month == dey && it.comparison?.until == day }.comparison?.totalBefore
        }
        withTimeout(10_000) { home.state.first { it.loaded } }
        scheduler.advanceTimeBy(60_002)
        assertEquals(3_400_000L, spentInAzarUntil(1))
        scheduler.advanceTimeBy(Duration.ofDays(1).toMillis())
        assertEquals(6_800_000L, spentInAzarUntil(2))
        open.cancel()
        home.stop()
    }

    @Test
    fun restoredTaskKeepsItsHistoricalMonthButThisMonthUsesTheNewDate() {
        var time = lastMinuteOfAzar
        val factory = viewModelFactory {
            initializer { ReportsViewModel(repository, createSavedStateHandle()) { time } }
        }
        fun visit(saved: Bundle?, check: (ReportsViewModel) -> Unit): Bundle {
            val activity = Robolectric.buildActivity(ComponentActivity::class.java).create(saved).start().resume()
            val next = Bundle()
            try {
                check(ViewModelProvider(activity.get(), factory)[ReportsViewModel::class.java])
            } finally {
                activity.pause().saveInstanceState(next).stop().destroy()
            }
            // A restored task gets a new owner and a marshalled Bundle, not a retained ViewModelStore.
            val parcel = Parcel.obtain()
            return try {
                parcel.writeBundle(next)
                parcel.setDataPosition(0)
                requireNotNull(parcel.readBundle(ComponentActivity::class.java.classLoader))
            } finally {
                parcel.recycle()
            }
        }

        val esfand = JalaliMonth(1399, 12)
        val saved = visit(null) { reports ->
            assertEquals(azar, reports.state.value.month)
            reports.show(esfand)
        }
        time = time.plus(Duration.ofDays(1))
        val automatic = visit(saved) { reports ->
            assertEquals(esfand, reports.state.value.month)
            assertEquals(dey, reports.state.value.currentMonth)
            reports.show(dey)
        }
        time = time.plus(Duration.ofDays(30))
        val bahman = JalaliMonth(1405, 11)
        visit(automatic) { assertEquals(bahman, it.state.value.month) }
        visit(null) { assertEquals(bahman, it.state.value.month) }
    }

    @Test
    fun choosingThisMonthResumesFollowingTheTehranCalendar() = runBlocking<Unit> {
        val reports = ReportsViewModel(repository, SavedStateHandle(), ::clock)
        val open = reports.state.launchIn(this)
        suspend fun await(month: JalaliMonth) = withTimeout(10_000) {
            reports.state.first { it.loaded && it.month == month }
        }
        try {
            await(azar)
            val historical = JalaliMonth(1399, 12)
            reports.show(historical)
            assertEquals(azar, await(historical).currentMonth)
            reports.show(azar)
            await(azar)
            scheduler.advanceTimeBy(60_002)
            assertEquals(dey, await(dey).currentMonth)
        } finally {
            open.cancel()
            reports.stop()
        }
    }

    @Test
    fun reportsFollowTheCalendarUntilAnotherMonthIsPicked() = runBlocking<Unit> {
        val reports = ReportsViewModel(repository, SavedStateHandle(), ::clock)
        val open = reports.state.launchIn(this)
        suspend fun awaitMonth(month: JalaliMonth) = withTimeout(10_000) {
            reports.state.first { it.loaded && it.month == month }
        }
        awaitMonth(azar)
        scheduler.advanceTimeBy(60_002)
        awaitMonth(dey)

        reports.nextMonth()
        reports.previousMonth()
        awaitMonth(azar)
        scheduler.advanceTimeBy(Duration.ofDays(30).toMillis())
        assertEquals(azar, reports.state.value.month)

        reports.nextMonth()
        awaitMonth(dey)
        reports.nextMonth()
        awaitMonth(JalaliMonth(1405, 11))
        open.cancel()
        reports.stop()
    }
}
