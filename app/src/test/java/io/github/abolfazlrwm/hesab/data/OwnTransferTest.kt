package io.github.abolfazlrwm.hesab.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.abolfazlrwm.hesab.AppContainer
import io.github.abolfazlrwm.hesab.data.Category.HEALTH
import io.github.abolfazlrwm.hesab.data.Category.OWN_TRANSFER_IN
import io.github.abolfazlrwm.hesab.data.Category.OWN_TRANSFER_OUT
import io.github.abolfazlrwm.hesab.data.Category.TRANSFER_IN
import io.github.abolfazlrwm.hesab.data.Category.TRANSFER_OUT
import io.github.abolfazlrwm.hesab.domain.MonthSummary
import io.github.abolfazlrwm.hesab.domain.summarize
import io.github.abolfazlrwm.hesab.sms.RawSms
import io.github.abolfazlrwm.hesab.sms.SmsIngestor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [34])
class OwnTransferTest {
    private lateinit var database: HesabDatabase
    private lateinit var repository: TransactionRepository

    @Before
    fun setUp() {
        database = HesabDatabase.inMemory(ApplicationProvider.getApplicationContext())
        repository = TransactionRepository(database, "test")
    }

    @After
    fun tearDown() = database.close()

    private fun saman(body: String, minute: Int = 0) = sms("0999 992 0000", "بانك سامان\n$body", minute)

    private fun saderat(body: String, minute: Int = 1) = sms("98700719", body, minute)

    private fun blu(body: String, minute: Int = 0) = sms("0999 998 7641", "بلو\n$body", minute)

    private fun toCard(last4: String, minute: Int = 0, via: String = "اینترنت بانک") =
        sms("+9820004861", "بانک خاورمیانه\nانتقال از $via به\nکارت $last4\n-95,000,000", minute)

    private fun sms(sender: String, body: String, minute: Int) =
        RawSms(sender, body, 1_765_000_000_000L + minute * 60_000L)

    private val intoBox = blu("مبلغ 95,000,000 ریال از حساب در باکس «سفر» نشست.")
    private val withdrawal = saman("برداشت مبلغ 95,000,000 انتقال وجه\nاز  841-800-2203117-1")
    private val deposit = saderat("انتقال: 95,000,000+\nحساب:93315")

    private fun RawSms.after(minutes: Int) = copy(timestamp = timestamp + minutes * 60_000L)

    private suspend fun rows() = repository.observeAll().first()

    /** Newest first. */
    private suspend fun categories() = rows().map { it.categoryEnum }

    private suspend fun matchOf(row: TransactionEntity) = repository.observeDetail(row.id).first()?.matchedWith?.id

    @Test
    fun bothSidesStayOutOfTheTotalsInWhateverOrderTheyArrive() = runTest {
        val arrivals = listOf(
            listOf(listOf(withdrawal, deposit)),
            listOf(listOf(withdrawal), listOf(deposit)),
            listOf(listOf(deposit), listOf(withdrawal)),
        )
        for (batches in arrivals) {
            batches.forEach { repository.ingest(it) }
            val (incoming, outgoing) = rows()
            assertEquals(listOf(OWN_TRANSFER_IN, OWN_TRANSFER_OUT), categories())
            assertEquals(MonthSummary.EMPTY.copy(transactionCount = 2, ownTransferCount = 2), summarize(rows()))
            assertEquals(incoming.id, matchOf(outgoing))
            assertEquals(outgoing.id, matchOf(incoming))
            repository.deleteAll()
        }
    }

    @Test
    fun theSameAmountAloneIsNotEnough() = runTest {
        val unrelated = mapOf(
            "another amount" to listOf(withdrawal, saderat("انتقال: 94,990,000+\nحساب:93315")),
            "ten minutes passed" to listOf(withdrawal, deposit.after(10)),
            "the deposit was there before" to listOf(withdrawal.after(4), deposit),
            "the same account" to listOf(withdrawal, saman("واريز مبلغ  95,000,000ريال\nبه  841-800-2203117-1", 1)),
            "one bank that prints no account" to listOf(
                blu("برداشت پول\nکاربر عزیز، 95,000,000 ریال از حساب شما پرید."),
                blu("واریز پول\nکاربر عزیز، 95,000,000 ریال به حساب شما نشست.", 1),
            ),
            "one bank, a card and an account" to listOf(
                saderat("انتقال: 95,000,000-\nحساب:61204"),
                saderat("کارت:7731\nبازپرداخت/واریز:95,000,000", 2),
            ),
            "another card" to listOf(toCard("8820"), saderat("کارت:7731\nبازپرداخت/واریز:95,000,000")),
            "a purchase" to listOf(saderat("کارت:7731\nخرید شتابي:95,000,000", 0), saman("واريز مبلغ  95,000,000ريال", 1)),
            "a refund" to listOf(withdrawal, sms("Refah Bank", "بانک رفاه\nعودت وجه\nواریز مبلغ 95,000,000 ریال", 1)),
        )
        for ((reason, messages) in unrelated) {
            assertEquals(reason, 2, repository.ingest(messages))
            val summary = summarize(rows())
            assertEquals(reason, 0, summary.ownTransferCount)
            assertTrue(reason, summary.income > 0 && summary.expense > 0)
            repository.deleteAll()
        }
    }

    @Test
    fun aTransferCanStayInsideOneBankOrGoToACard() = runTest {
        val cardDeposit = saderat("کارت:7731\nبازپرداخت/واریز:95,000,000")
        val related = mapOf(
            "two accounts at one bank" to listOf(saderat("انتقال: 95,000,000-\nحساب:61204", 0), deposit),
            "the user's own card" to listOf(toCard("7731"), cardDeposit),
            "the same card, from an ATM" to listOf(toCard("7731", via = "خودپرداز"), cardDeposit),
        )
        for ((reason, messages) in related) {
            repository.ingest(messages)
            assertEquals(reason, listOf(OWN_TRANSFER_IN, OWN_TRANSFER_OUT), categories())
            repository.deleteAll()
        }
    }

    @Test
    fun aLateMessageIsMatchedByTheTimeItPrints() = runTest {
        val onTime = withdrawal.copy(body = withdrawal.body + "\n1404/9/15\n09:16:40")
        val late = deposit.after(180)
        repository.ingest(listOf(onTime, late.copy(body = late.body + "\n0915 - 09:17")))
        assertEquals(listOf(OWN_TRANSFER_IN, OWN_TRANSFER_OUT), categories())

        repository.deleteAll()
        repository.ingest(listOf(onTime, late.copy(body = late.body + "\n0915 - 11:50")))
        assertEquals(listOf(TRANSFER_IN, TRANSFER_OUT), categories())
    }

    @Test
    fun aBoxMoveDoesNotHideADepositSomewhereElse() = runTest {
        repository.ingest(listOf(intoBox, deposit))
        assertEquals(listOf(TRANSFER_IN, OWN_TRANSFER_OUT), categories())
    }

    @Test
    fun aDepositBelongsToTheClosestWithdrawal() = runTest {
        repository.ingest(listOf(withdrawal, deposit.after(5)))
        assertEquals(listOf(OWN_TRANSFER_IN, OWN_TRANSFER_OUT), categories())

        repository.ingest(listOf(toCard("8820", minute = 4)))
        assertEquals(listOf(OWN_TRANSFER_IN, OWN_TRANSFER_OUT, TRANSFER_OUT), categories())
    }

    @Test
    fun aCorrectionLastsAndReleasesTheOtherSide() = runTest {
        repository.ingest(listOf(withdrawal, deposit))
        val (_, outgoing) = rows()
        repository.setCategory(outgoing, HEALTH, rememberForCounterparty = false)
        assertEquals(listOf(TRANSFER_IN, HEALTH), categories())
        assertNull(matchOf(outgoing))

        repository.ingest(listOf(withdrawal, deposit, deposit.after(60)))
        repository.matchStoredTransfers()
        assertEquals(listOf(TRANSFER_IN, TRANSFER_IN, HEALTH), categories())

        repository.setCategory(outgoing, OWN_TRANSFER_OUT, rememberForCounterparty = false)
        assertEquals(listOf(TRANSFER_IN, OWN_TRANSFER_IN, OWN_TRANSFER_OUT), categories())
    }

    @Test
    fun aRememberedCategoryDecidesForItsCard() = runTest {
        repository.ingest(listOf(toCard("8820")))
        repository.setCategory(rows().single(), TRANSFER_OUT, rememberForCounterparty = true)
        repository.ingest(listOf(toCard("8820", minute = 100), deposit.after(100)))
        assertEquals(listOf(TRANSFER_IN, TRANSFER_OUT, TRANSFER_OUT), categories())

        repository.setCategory(rows().last(), OWN_TRANSFER_OUT, rememberForCounterparty = true)
        assertEquals(listOf(OWN_TRANSFER_IN, OWN_TRANSFER_OUT, OWN_TRANSFER_OUT), categories())

        val slow = toCard("8820", minute = 200)
        repository.ingest(listOf(slow))
        repository.forgetCategory(rows().first())
        repository.ingest(listOf(slow.after(100)))
        assertEquals(listOf(TRANSFER_OUT, OWN_TRANSFER_OUT), categories().take(2))
    }

    @Test
    fun entriesFromAnOlderVersionAreMatchedOnFirstOpen() = runTest {
        val container = AppContainer(ApplicationProvider.getApplicationContext(), database)
        insertUnmatched()
        assertEquals(listOf(TRANSFER_IN, TRANSFER_OUT), categories())

        container.matchOwnTransfersOnce()

        assertEquals(listOf(OWN_TRANSFER_IN, OWN_TRANSFER_OUT), categories())
        assertTrue(container.settings.matchedOwnTransfers)
    }

    @Test
    fun boxMovesFromAnOlderVersionTurnAroundOnFirstOpenAndInBackups() = runTest {
        val password = "blu box".toCharArray()
        val container = AppContainer(ApplicationProvider.getApplicationContext(), database)
        val asDeposit = requireNotNull(SmsIngestor.toEntity(intoBox)).copy(direction = "in", channel = "unknown", category = "OTHER_IN")
        val edited = asDeposit.copy(smsHash = "edited", category = "SALARY", categoryEdited = true)
        database.transactionDao().insertAll(listOf(asDeposit, edited))
        val backup = repository.exportBackup(password)

        container.matchOwnTransfersOnce()
        assertEquals(listOf("out", "out"), rows().map { it.direction })
        assertEquals(listOf(OWN_TRANSFER_OUT, OWN_TRANSFER_OUT), categories())

        repository.deleteAll()
        repository.importBackup(backup, password)
        assertEquals(listOf("out", "out"), rows().map { it.direction })
        assertEquals(listOf(OWN_TRANSFER_OUT, OWN_TRANSFER_OUT), categories())
    }

    @Test
    fun onlyAChoiceInABackupReplacesAMatch() = runTest {
        val password = "own transfers".toCharArray()
        insertUnmatched()
        val fromAnOlderVersion = repository.exportBackup(password)
        repository.setCategory(rows().last(), HEALTH, rememberForCounterparty = false)
        val corrected = repository.exportBackup(password)

        repository.deleteAll()
        assertEquals(2, repository.importBackup(fromAnOlderVersion, password))
        assertEquals(listOf(OWN_TRANSFER_IN, OWN_TRANSFER_OUT), categories())
        assertEquals(0, repository.importBackup(fromAnOlderVersion, password))
        assertEquals(listOf(OWN_TRANSFER_IN, OWN_TRANSFER_OUT), categories())

        assertEquals(1, repository.importBackup(corrected, password))
        assertEquals(listOf(TRANSFER_IN, HEALTH), categories())
        assertEquals(0, repository.importBackup(corrected, password))
    }

    private suspend fun insertUnmatched() {
        val rows = listOf(withdrawal, deposit).map { requireNotNull(SmsIngestor.toEntity(it)) }
        database.transactionDao().insertAll(rows)
    }
}
