package io.github.abolfazlrwm.hesab.data

import android.app.Application
import android.database.MatrixCursor
import android.provider.Telephony
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.abolfazlrwm.hesab.AppContainer
import io.github.abolfazlrwm.hesab.DemoStatus
import io.github.abolfazlrwm.hesab.DemoViewModel
import io.github.abolfazlrwm.hesab.HesabApp
import io.github.abolfazlrwm.hesab.backup.BackupCrypto
import io.github.abolfazlrwm.hesab.backup.BackupFile
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.summarize
import io.github.abolfazlrwm.hesab.sms.DemoData
import io.github.abolfazlrwm.hesab.sms.RawSms
import io.github.abolfazlrwm.hesab.sms.SmsIngestor
import io.github.abolfazlrwm.hesab.sms.SmsReader
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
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
class DatabaseTest {
    private lateinit var database: HesabDatabase
    private lateinit var repository: TransactionRepository

    @Before
    fun setUp() {
        database = HesabDatabase.inMemory(ApplicationProvider.getApplicationContext())
        repository = TransactionRepository(database, "test")
    }

    @After
    fun tearDown() = database.close()

    private suspend fun ViewModelProvider.openDemo(): TransactionRepository {
        val model = this[DemoViewModel::class.java]
        assertEquals(DemoStatus.READY, model.status.first { it != DemoStatus.LOADING })
        return model.repository
    }

    private fun legacyOverdraft(printed: String, timestamp: Long): TransactionEntity {
        val sms = RawSms("98700719", "کارت:7731\nخرید شتابي:3,400,000\nمانده:$printed", timestamp)
        return requireNotNull(SmsIngestor.toEntity(sms)).copy(balance = 1_750_000L, category = "FOOD", note = "خرید")
    }

    private fun legacyBackup(row: TransactionEntity, password: CharArray): ByteArray {
        val file = BackupFile(appVersion = "0.2.0", exportedAt = 1L, transactions = listOf(row), rules = emptyList())
        // The default JSON encoder omits the new fields, as in a 0.2.0 backup.
        val bytes = Json.encodeToString(file).encodeToByteArray()
        return BackupCrypto.encrypt(bytes, password)
    }

    @Test
    fun mixedInboxKeepsOnlyTheRecognizedBankMessage() = runTest {
        val bank = DemoData.messages().first()
        val personal = RawSms("Sample", "فردا می‌بینمت", bank.timestamp)
        val unverified = bank.copy(sender = personal.sender)
        val unrelated = bank.copy(body = "روز خوبی داشته باشید")

        repository.ingest(listOf(personal, unverified, bank, unrelated))

        val saved = repository.observeAll().first().single()
        assertEquals(bank.sender, saved.sender)
        assertEquals(bank.body, saved.body)
        assertEquals(bank.timestamp, saved.timestamp)
    }

    @Test
    fun malformedDepositIsNotSavedAsASmallerAmountOrBalance() = runTest {
        val sms = RawSms("0999 992 0000", "واریز مبلغ ۲۵۰٬۰۰ تومان\nمانده 3,000,000 تومان", 1_000L)
        assertEquals(0, repository.ingest(listOf(sms)))
        assertEquals(0, repository.count())

        val valid = sms.copy(body = sms.body.replace("۲۵۰٬۰۰", "۲۵۰٬۰۰۰"))
        assertEquals(1, repository.ingest(listOf(valid)))
        assertEquals(2_500_000L, repository.observeAll().first().single().amount)
    }

    @Test
    fun repeatedFeeOnlyDebitCountsOnceWithoutASeparateFee() = runTest {
        val sms = RawSms("0999 992 0000", "کارمزد:۲٬۰۰۰ ریال\nکارمزد:200 تومان\nمانده:900,000 ریال", 1_000L)
        assertEquals(1, repository.ingest(listOf(sms)))
        val rows = repository.observeAll().first()
        val debit = rows.single()
        assertEquals("out", debit.direction)
        assertEquals(2_000L, debit.amount)
        assertNull(debit.fee)

        val month = summarize(rows)
        assertEquals(1, month.transactionCount)
        assertEquals(2_000L, month.expense)
        assertNull(month.reportedFees)
    }

    @Test
    fun rescanningATejaratTransferKeepsTheStoredBalanceNotice() = runTest {
        val sms = RawSms(
            "TejaratBank",
            """
                بانک تجارت
                کارت: 1305****135083
                نوع تراکنش: انتقال از شتابي
                مبلغ: 765,582,828 ريال
                مانده: 1,784,710,715 ريال
                1402/07/11 - 15:26
            """.trimIndent(),
            1_696_334_160_000L,
        )
        assertEquals(1, repository.ingest(listOf(sms)))
        val fresh = repository.observeAll().first().single()
        assertEquals("transaction", fresh.kind)
        assertEquals("out", fresh.direction)
        assertEquals(765_582_828L, fresh.amount)
        assertEquals(1_784_710_715L, fresh.balance)

        // 0.3.2 stored this message as a balance notice. Keep its original SMS key independent of today's mapper.
        val legacy = fresh.copy(
            smsHash = "41086ce9079eabff2f3a2e9fe2373dbd0d46ee5d19c7df0b8088513d998d4ccc",
            kind = "balance",
            direction = null,
            amount = null,
            channel = "unknown",
            category = Category.OTHER_OUT.name,
            note = "یادداشت قبلی",
            noteEdited = true,
        )
        assertEquals(1, database.transactionDao().updateAll(listOf(legacy)))
        assertEquals(0, repository.ingest(listOf(sms)))
        assertEquals(legacy, repository.observeAll().first().single())
    }

    @Test
    fun feeRowsMatchTheSummaryForTheRequestedMonth() = runTest {
        val sms = RawSms("0999 992 0000", "برداشت مبلغ:120,000 ریال", 1_800_000_000_000L)
        val row = requireNotNull(SmsIngestor.toEntity(sms))
        val month = JalaliMonth(row.jalaliYear, row.jalaliMonth)
        val previous = month.previous()
        val ids = database.transactionDao().insertAll(listOf(
            row.copy(smsHash = "absent", fee = null),
            row.copy(smsHash = "free", fee = 0L),
            row.copy(smsHash = "one-rial", fee = 1L),
            row.copy(smsHash = "own-transfer", category = Category.OWN_TRANSFER_OUT.name, fee = 5_001L),
            row.copy(smsHash = "balance", kind = "balance", amount = null, fee = 90L),
            row.copy(smsHash = "missing-amount", amount = null, fee = 80L),
            row.copy(smsHash = "last-month", jalaliYear = previous.year, jalaliMonth = previous.month, fee = 70L),
        ))

        val charges = repository.observeReportedFees(month).first()
        assertEquals(listOf(ids[3], ids[2], ids[1]), charges.map { it.id })
        assertEquals(listOf(5_001L, 1L, 0L), charges.map { it.fee })
        assertEquals(charges.sumOf { it.fee }, repository.observeSummary(month).first().reportedFees)
        assertEquals(listOf(70L), repository.observeReportedFees(previous).first().map { it.fee })
    }

    @Test
    fun ingestIsIdempotent() = runTest {
        val messages = DemoData.messages()
        val first = repository.ingest(messages)
        val second = repository.ingest(messages)
        assertEquals(messages.size, first)
        assertEquals(0, second)
        assertEquals(messages.size, repository.count())
    }

    @Test
    fun inboxOnlyUsesAPositiveSentTimeWhenAvailable() {
        val columns = arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE)
        val sms = DemoData.messages().first()
        MatrixCursor(columns).use { cursor ->
            cursor.addRow(arrayOf(sms.sender, sms.body, sms.timestamp))
            assertEquals(listOf(sms), SmsReader.readMessages(cursor))
        }
        MatrixCursor(columns + Telephony.Sms.DATE_SENT).use { cursor ->
            val sent = sms.timestamp - 15_000
            for (value in listOf(null, 0L, sent)) {
                cursor.addRow(arrayOf(sms.sender, sms.body, sms.timestamp, value))
            }
            assertEquals(listOf(sms, sms, sms.copy(sentAt = sent)), SmsReader.readMessages(cursor))
        }
    }

    @Test
    fun broadcastAndInboxKeepTheFirstRowAndItsEditsInEitherOrder() = runTest {
        val live = DemoData.messages().first()
        val inbox = live.copy(timestamp = live.timestamp + 90_000, sentAt = live.timestamp)
        for ((first, second) in listOf(live to inbox, inbox to live)) {
            assertEquals(1, repository.ingest(listOf(first)))
            val row = repository.observeAll().first().single()
            repository.setNote(row.id, "واریز")
            repository.setCategory(row, Category.SALARY, rememberForCounterparty = false)
            val edited = repository.observeAll().first().single()
            assertEquals(0, repository.ingest(listOf(second)))
            assertEquals(0, repository.ingest(listOf(live, inbox)))
            assertEquals(edited.copy(alternateSmsHash = SmsIngestor.hash(second)), repository.observeAll().first().single())
            repository.deleteAll()
        }
    }

    @Test
    fun concurrentBroadcastAndScanOnlyInsertOnce() = runTest {
        val live = DemoData.messages().first()
        val inbox = live.copy(timestamp = live.timestamp + 4_000, sentAt = live.timestamp)
        val broadcast = async { repository.ingest(listOf(live)) }
        val scan = async { repository.ingest(listOf(inbox)) }
        assertEquals(1, broadcast.await() + scan.await())
        assertEquals(1, repository.count())
    }

    @Test
    fun identicalReceiptsAreNotCollapsedByProximityOrSharedSentTime() = runTest {
        val live = DemoData.messages().first()
        val receipt = live.copy(timestamp = live.timestamp + 1_000, sentAt = live.timestamp)
        val second = receipt.copy(timestamp = receipt.timestamp + 1)
        val noSentTime = live.copy(timestamp = receipt.timestamp + 2)
        assertEquals(1, repository.ingest(listOf(live)))
        assertEquals(2, repository.ingest(listOf(receipt, second, noSentTime)))
        assertEquals(0, repository.ingest(listOf(second, live, receipt, noSentTime)))
        assertEquals(3, repository.count())
    }

    @Test
    fun aSharedSentTimeCannotIdentifyWhichReceiptAnOldNoteBelongsTo() = runTest {
        val live = DemoData.messages().first()
        val password = "shared timestamp".toCharArray()
        repository.ingest(listOf(live))
        repository.setNote(repository.observeAll().first().single().id, "یادداشت قبلی")
        val backup = repository.exportBackup(password)
        repository.deleteAll()

        val first = live.copy(timestamp = live.timestamp + 2_000, sentAt = live.timestamp)
        val second = first.copy(timestamp = first.timestamp + 1)
        assertEquals(2, repository.ingest(listOf(first, second)))
        assertEquals(0, repository.ingest(listOf(live)))
        assertEquals(0, repository.importBackup(backup, password))
        assertEquals(2, repository.count())
        assertTrue(repository.observeAll().first().all { it.note.isEmpty() })
    }

    @Test
    fun aMixedBatchResolvesBothTimesAcrossTheSqlParameterLimit() = runTest {
        val live = DemoData.messages().first()
        val inbox = (1L..250L).map { offset ->
            live.copy(timestamp = live.timestamp + 5_000 + offset, sentAt = live.timestamp + offset)
        }
        val broadcasts = inbox.map { live.copy(timestamp = requireNotNull(it.sentAt)) }
        assertEquals(inbox.size, repository.ingest(broadcasts + inbox))
        assertEquals(0, repository.ingest(inbox + broadcasts))
        assertEquals(inbox.size, repository.count())
    }

    @Test
    @Config(application = HesabApp::class)
    fun demoEditsStayOutOfIncomingMessagesAndBackups() = runTest {
        val app = ApplicationProvider.getApplicationContext<HesabApp>()
        val live = app.container.repository
        val factory = ViewModelProvider.AndroidViewModelFactory(app)
        val store = ViewModelStore()
        val (first, incoming) = DemoData.messages(1_765_000_000_000L)
        live.ingest(listOf(first))
        val original = live.observeAll().first().single()
        live.setNote(original.id, "یادداشت شخصی")
        try {
            val demo = ViewModelProvider(store, factory).openDemo()
            val rows = demo.observeAll().first()
            assertEquals(DemoData.messages().size, rows.size)
            assertTrue(rows.none { it.smsHash == original.smsHash })
            demo.setNote(original.id, "یادداشت نمونه")
            assertEquals("یادداشت نمونه", demo.observe(original.id).first()?.note)
            live.ingest(listOf(incoming))
            assertEquals(rows.size, demo.count())
            assertEquals(2, live.count())

            val passphrase = "sample passphrase".toCharArray()
            val backup = live.exportBackup(passphrase)
            assertEquals(2, repository.importBackup(backup, passphrase))
            val restored = repository.observeAll().first()
            assertEquals(incoming.timestamp, restored.first().timestamp)
            assertEquals("یادداشت شخصی", restored.single { it.smsHash == original.smsHash }.note)
            assertTrue(restored.none { it.note == "یادداشت نمونه" })
        } finally {
            store.clear()
        }
    }

    @Test
    fun closingAndReopeningTheDemoStartsWithFreshRows() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val factory = ViewModelProvider.AndroidViewModelFactory(app)
        val store = ViewModelStore()
        val provider = ViewModelProvider(store, factory)
        try {
            val demo = provider.openDemo()
            val row = demo.observeAll().first().first()
            demo.setNote(row.id, "موقت")
            val retained = provider.openDemo()
            assertEquals("موقت", retained.observe(row.id).first()?.note)
            store.clear()

            val reopened = provider.openDemo()
            assertEquals(DemoData.messages().size, reopened.count())
            assertTrue(reopened.observeAll().first().all { it.note.isEmpty() })
        } finally {
            store.clear()
        }
    }

    @Test
    fun monthMarkersFollowTransactionsInTheObservedYear() = runBlocking<Unit> {
        val row = requireNotNull(SmsIngestor.toEntity(RawSms("0999 992 0000", "برداشت مبلغ:120,000 ریال", 1_000L)))
        val cash = row.copy(smsHash = "cash", sender = "", body = "", channel = "cash", jalaliYear = 1403, jalaliMonth = 5)
        val dao = database.transactionDao()
        val months = repository.observeTransactionMonths(1403).produceIn(this)
        suspend fun nextMonths() = withTimeout(10_000) { months.receive() }
        try {
            assertEquals(emptyList<Int>(), nextMonths())
            val ids = dao.insertAll(listOf(
                cash,
                row.copy(smsHash = "zero", jalaliYear = 1403, jalaliMonth = 12, amount = 0L),
                row.copy(smsHash = "repeat", jalaliYear = 1403, jalaliMonth = 12),
                row.copy(smsHash = "notice", kind = "balance", amount = null, jalaliYear = 1403, jalaliMonth = 2),
                row.copy(smsHash = "missing-amount", amount = null, jalaliYear = 1403, jalaliMonth = 8),
                row.copy(smsHash = "new-year", jalaliYear = 1404, jalaliMonth = 1),
            ))
            assertEquals(listOf(5, 12), nextMonths())
            dao.updateAll(listOf(cash.copy(id = ids.first(), jalaliYear = 1404, jalaliMonth = 2)))
            assertEquals(listOf(12), nextMonths())
            assertEquals(listOf(1, 2), repository.observeTransactionMonths(1404).first())
            assertTrue(repository.observeTransactionMonths(1405).first().isEmpty())
        } finally {
            months.cancel()
        }
    }

    @Test
    fun monthQueryAndBalances() = runTest {
        repository.ingest(DemoData.messages())
        val current = JalaliCalendar.currentMonth()
        val month = repository.observeMonth(JalaliMonth(current.year, current.month)).first()
        assertTrue(month.all { it.jalaliYear == current.year && it.jalaliMonth == current.month })
        val balances = repository.observeBalances().first()
        assertEquals(balances.size, balances.map { it.accountKey }.toSet().size)
    }

    @Test
    fun firstOpenRepairsBothMinusPositionsAcrossPagesWithoutChangingOtherFields() = runTest {
        val container = AppContainer(ApplicationProvider.getApplicationContext(), database)
        val start = 1_765_000_000_000L
        val first = legacyOverdraft("-1,750,000", start).copy(noteEdited = true, categoryEdited = true)
        val last = legacyOverdraft("1,750,000-", start + 200)
        val deposit = DemoData.messages(start).first()
        val middle = (1L..199L).map { requireNotNull(SmsIngestor.toEntity(deposit.copy(timestamp = start + it))) }
        val dao = database.transactionDao()
        dao.insertAll(listOf(first) + middle + last)
        val before = dao.getAll()
        assertEquals(201, before.size)

        container.recheckOverdraftsOnce()

        val expected = before.map { row ->
            if (row.timestamp == first.timestamp || row.timestamp == last.timestamp) row.copy(balance = -1_750_000L) else row
        }
        assertEquals(expected, dao.getAll())
        assertTrue(container.settings.checkedOverdrafts)
        val account = repository.observeBalances().first().single { it.accountKey == last.accountKey }
        assertEquals(-1_750_000L, account.balance)
        repository.recheckStoredBalances()
        assertEquals(expected, dao.getAll())
    }

    @Test
    fun aStaleCorrectionCannotReplaceADifferentBalance() = runTest {
        val dao = database.transactionDao()
        val old = legacyOverdraft("-1,750,000", 1_765_000_000_000L)
        val id = dao.insertAll(listOf(old)).single()
        dao.correctOverdraft(id, -1_750_001L)
        assertEquals(old.copy(id = id), dao.getAll().single())
    }

    @Test
    fun rescanningAnOverdraftFixesItsSignWithoutCountingANewTransaction() = runTest {
        val old = legacyOverdraft("-1,750,000", 1_765_000_000_000L)
        val id = database.transactionDao().insertAll(listOf(old)).single()
        val sms = RawSms(old.sender, old.body, old.timestamp)
        assertEquals(0, repository.ingest(listOf(sms)))
        assertEquals(old.copy(id = id, balance = -1_750_000L), repository.observeAll().first().single())
    }

    @Test
    fun restoringAnOldBackupAfterTheStartupCheckStillCorrectsTheBalance() = runTest {
        val container = AppContainer(ApplicationProvider.getApplicationContext(), database)
        container.recheckOverdraftsOnce()
        val old = legacyOverdraft("1,750,000-", 1_765_000_000_000L)
        val password = "old balance".toCharArray()
        val backup = legacyBackup(old, password)
        assertEquals(1, repository.importBackup(backup, password))
        assertEquals(0, repository.importBackup(backup, password))
        val restored = repository.observeAll().first().single()
        assertEquals(old.copy(id = restored.id, balance = -1_750_000L), restored)
    }

    @Test
    fun rememberedCategoryAppliesToPastAndFuture() = runTest {
        val now = System.currentTimeMillis()
        val body = "بانک خاورمیانه\nانتقال از اینترنت بانک به\nکارت 8820\n-4,200,000"
        repository.ingest(listOf(RawSms("+9820004861", body, now - 1_000)))
        val row = repository.observeAll().first().single()
        repository.setCategory(row, Category.HOUSING, rememberForCounterparty = true)
        repository.ingest(listOf(RawSms("+9820004861", body, now)))
        val rows = repository.observeAll().first()
        assertEquals(2, rows.size)
        assertTrue(rows.all { it.categoryEnum == Category.HOUSING })
    }

    @Test
    fun restoringAfterInboxImportRecoversEditsWithoutReplacingTheRow() = runTest {
        val (deposit, expense) = DemoData.messages()
        val password = "restore fixture".toCharArray()
        repository.ingest(listOf(deposit, expense))
        val original = repository.observeAll().first().single { it.isIncome }
        repository.setNote(original.id, "حقوق آذر")
        repository.setCategory(original, Category.SALARY, rememberForCounterparty = false)
        val backup = repository.exportBackup(password)

        repository.deleteAll()
        repository.ingest(listOf(deposit))
        val imported = repository.observeAll().first().single()
        assertEquals(2, repository.importBackup(backup, password))
        val restored = repository.observe(imported.id).first()
        assertEquals(
            imported.copy(note = "حقوق آذر", category = "SALARY", noteEdited = true, categoryEdited = true),
            restored,
        )
        assertEquals(0, repository.importBackup(backup, password))
        assertEquals(2, repository.count())
    }

    @Test
    fun backupEditsFollowTheMessageAcrossBothTimestamps() = runTest {
        val live = DemoData.messages().first()
        val inbox = live.copy(timestamp = live.timestamp + 3_000, sentAt = live.timestamp)
        val password = "two timestamps".toCharArray()
        repository.ingest(listOf(live))
        repository.setNote(repository.observeAll().first().single().id, "پاداش")
        val broadcastBackup = repository.exportBackup(password)

        repository.deleteAll()
        repository.ingest(listOf(inbox))
        assertEquals(1, repository.importBackup(broadcastBackup, password))
        assertEquals("پاداش", repository.observeAll().first().single().note)
        val inboxBackup = repository.exportBackup(password)

        repository.deleteAll()
        repository.ingest(listOf(live))
        assertEquals(1, repository.importBackup(inboxBackup, password))
        assertEquals(0, repository.importBackup(inboxBackup, password))
        assertEquals(0, repository.ingest(listOf(inbox)))
        val restored = repository.observeAll().first().single()
        assertEquals(live.timestamp, restored.timestamp)
        assertEquals("پاداش", restored.note)
    }

    @Test
    fun restoreAcceptsBackupRowsFromBeforeEditFlags() = runTest {
        val sms = DemoData.messages().first()
        val row = requireNotNull(SmsIngestor.toEntity(sms)).copy(category = "SALARY", note = "حقوق")
        val password = "legacy fixture".toCharArray()
        repository.ingest(listOf(sms))
        assertEquals(1, repository.importBackup(legacyBackup(row, password), password))
        val restored = repository.observeAll().first().single()
        assertEquals(row.note, restored.note)
        assertEquals(row.category, restored.category)
    }

    @Test
    fun restoreKeepsLocalNotesClearedFieldsAndRememberedCategories() = runTest {
        val transfer = RawSms("+9820004861", "بانک خاورمیانه\nانتقال از اینترنت بانک به\nکارت 8820\n-4,200,000", 1_765_000_000_000L)
        val payment = DemoData.messages().first()
        val password = "older backup".toCharArray()
        repository.ingest(listOf(transfer, payment))
        val old = repository.observeAll().first()
        old.forEach { repository.setNote(it.id, "قدیمی") }
        repository.setCategory(old.single { !it.isIncome }, Category.HOUSING, rememberForCounterparty = true)
        repository.setCategory(old.single { it.isIncome }, Category.SALARY, rememberForCounterparty = false)
        val backup = repository.exportBackup(password)

        repository.deleteAll()
        repository.ingest(listOf(transfer, payment))
        val local = repository.observeAll().first()
        val debit = local.single { !it.isIncome }
        val credit = local.single { it.isIncome }
        repository.setNote(debit.id, "جدید")
        repository.setCategory(debit, Category.FOOD, rememberForCounterparty = true)
        repository.setNote(credit.id, "")
        repository.setCategory(credit, credit.categoryEnum, rememberForCounterparty = false)

        assertEquals(0, repository.importBackup(backup, password))
        assertEquals("جدید", repository.observe(debit.id).first()?.note)
        assertEquals("", repository.observe(credit.id).first()?.note)
        assertEquals(credit.category, repository.observe(credit.id).first()?.category)
        repository.ingest(listOf(transfer.copy(timestamp = transfer.timestamp + 86_400_000L)))
        val debits = repository.observeAll().first().filterNot { it.isIncome }
        assertEquals(2, debits.size)
        assertTrue(debits.all { it.categoryEnum == Category.FOOD })
    }

    @Test
    fun encryptedBackupRestoresIntoEmptyDatabase() = runTest {
        repository.ingest(DemoData.messages())
        val backup = repository.exportBackup("a strong password".toCharArray())
        repository.deleteAll()
        assertEquals(0, repository.count())
        val restored = repository.importBackup(backup, "a strong password".toCharArray())
        assertEquals(DemoData.messages().size, restored)
    }
}
