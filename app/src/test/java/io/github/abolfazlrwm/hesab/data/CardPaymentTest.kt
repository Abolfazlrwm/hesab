package io.github.abolfazlrwm.hesab.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.matchCardPayments
import io.github.abolfazlrwm.hesab.sms.RawSms
import io.github.abolfazlrwm.hesab.sms.SmsIngestor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [34])
class CardPaymentTest {
    private lateinit var database: HesabDatabase
    private lateinit var repository: TransactionRepository

    private val day = LocalDate.of(2026, 12, 31)
    private val lunch = ManualEntry(
        amount = 3_400_000,
        isIncome = false,
        category = Category.FOOD,
        day = day,
        note = "ناهار",
        paymentMethod = PaymentMethod.CARD,
    )
    private val password = "card fixture".toCharArray()

    @Before
    fun setUp() {
        database = HesabDatabase.inMemory(ApplicationProvider.getApplicationContext())
        repository = TransactionRepository(database, "test")
    }

    @After
    fun tearDown() = database.close()

    private fun at(hour: Int) = day.atTime(hour, 0).atZone(JalaliCalendar.TEHRAN).toInstant().toEpochMilli()

    private fun purchase(hour: Int = 14) = RawSms("98700719", "کارت:7731\nخرید شتابي:3,400,000\nمانده:40,718,902", at(hour))

    private suspend fun rows() = repository.observeAll().first()

    @Test
    fun theMessageTakesThePlaceOfAPaymentTypedIn() = runTest {
        repository.saveManual(lunch)
        assertEquals(1, repository.ingest(listOf(purchase())))
        val row = rows().single()
        assertEquals(purchase().body, row.body)
        assertEquals(Category.FOOD to "ناهار", row.categoryEnum to row.note)
    }

    @Test
    fun theMessageKeepsItsOwnCategoryIfNoneWasChosen() = runTest {
        repository.saveManual(lunch.copy(category = Category.OTHER_OUT))
        repository.ingest(listOf(purchase()))
        assertEquals(Category.PURCHASE to "ناهار", rows().single().let { it.categoryEnum to it.note })
    }

    @Test
    fun entriesThatDifferAreLeftAlone() = runTest {
        val others = listOf(
            lunch.copy(amount = 3_500_000),
            lunch.copy(day = day.minusDays(1)),
            lunch.copy(isIncome = true, category = Category.OTHER_IN),
            lunch.copy(paymentMethod = PaymentMethod.CASH),
        )
        for (entry in others) repository.saveManual(entry)
        repository.ingest(listOf(purchase()))
        assertEquals(others.size, rows().count { it.isManual })
    }

    @Test
    fun cashFromAnAtmIsNotAPayment() = runTest {
        val withdrawal = "بانک خاورمیانه\nبرداشت وجه از خودپرداز\n-3,400,000\nمانده 215,700,410"
        repository.saveManual(lunch)
        repository.ingest(listOf(RawSms("+9820004861", withdrawal, at(hour = 14))))
        assertEquals(setOf(Category.FOOD, Category.CASH), rows().map { it.categoryEnum }.toSet())
    }

    @Test
    fun aMessageSentHoursLaterIsAboutAnotherPayment() {
        val typedAtNoon = lunch.toRow().copy(timestamp = at(hour = 12))
        fun matches(hour: Int) =
            matchCardPayments(listOf(typedAtNoon), listOfNotNull(SmsIngestor.toEntity(purchase(hour)))).isNotEmpty()
        assertTrue(matches(hour = 9))
        assertTrue(matches(hour = 13))
        assertFalse(matches(hour = 14))
    }

    @Test
    fun everyMessageBelongsToOnePayment() = runTest {
        repeat(2) { repository.saveManual(lunch) }
        repository.ingest(listOf(purchase(hour = 13)))
        assertEquals(1, rows().count { it.isManual })
        repository.ingest(listOf(purchase(hour = 20)))
        assertEquals(2, rows().size)
        assertFalse(rows().any { it.isManual })
    }

    @Test
    fun aPaymentAddedNextToItsMessageStays() = runTest {
        repository.ingest(listOf(purchase()))
        repository.saveManual(lunch)
        repository.ingest(listOf(purchase()))
        assertEquals(2, rows().size)

        val backup = repository.exportBackup(password)
        repository.deleteAll()
        repository.importBackup(backup, password)
        assertEquals(2, rows().size)

        repository.deleteAll()
        repository.ingest(listOf(purchase()))
        repository.importBackup(backup, password)
        assertEquals(2, rows().size)
    }

    @Test
    fun aRestoredPaymentGivesWayToTheMessageInTheInbox() = runTest {
        repository.saveManual(lunch)
        val backup = repository.exportBackup(password)
        repository.deleteAll()
        repository.ingest(listOf(purchase()))
        assertEquals(1, repository.importBackup(backup, password))
        assertEquals(purchase().body to "ناهار", rows().single().let { it.body to it.note })
    }
}
