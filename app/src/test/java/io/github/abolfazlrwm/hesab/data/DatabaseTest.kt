package io.github.abolfazlrwm.hesab.data

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.abolfazlrwm.hesab.DemoStatus
import io.github.abolfazlrwm.hesab.DemoViewModel
import io.github.abolfazlrwm.hesab.HesabApp
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.sms.DemoData
import io.github.abolfazlrwm.hesab.sms.RawSms
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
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
    fun ingestIsIdempotent() = runTest {
        val messages = DemoData.messages()
        val first = repository.ingest(messages)
        val second = repository.ingest(messages)
        assertEquals(messages.size, first)
        assertEquals(0, second)
        assertEquals(messages.size, repository.count())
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
    fun monthQueryAndBalances() = runTest {
        repository.ingest(DemoData.messages())
        val current = JalaliCalendar.currentMonth()
        val month = repository.observeMonth(JalaliMonth(current.year, current.month)).first()
        assertTrue(month.all { it.jalaliYear == current.year && it.jalaliMonth == current.month })
        val balances = repository.observeBalances().first()
        assertEquals(balances.size, balances.map { it.accountKey }.toSet().size)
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
    fun encryptedBackupRestoresIntoEmptyDatabase() = runTest {
        repository.ingest(DemoData.messages())
        val backup = repository.exportBackup("a strong password".toCharArray())
        repository.deleteAll()
        assertEquals(0, repository.count())
        val restored = repository.importBackup(backup, "a strong password".toCharArray())
        assertEquals(DemoData.messages().size, restored)
    }
}
