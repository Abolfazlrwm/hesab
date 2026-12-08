package io.github.abolfazlrwm.hesab.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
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
