package io.github.abolfazlrwm.hesab.data

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.abolfazlrwm.hesab.sms.DemoData
import io.github.abolfazlrwm.hesab.sms.SmsIngestor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [34])
class MigrationTest {
    @Test
    fun upgradeKeepsVersionOneRowsRulesAndLocalCorrections() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val name = "upgrade-from-v1.db"
        val message = DemoData.messages(1_765_000_000_000L).first()
        val hash = SmsIngestor.hash(message)
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            db.execSQL(
                """CREATE TABLE transactions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, smsHash TEXT NOT NULL,
                    sender TEXT NOT NULL, body TEXT NOT NULL, timestamp INTEGER NOT NULL,
                    kind TEXT NOT NULL, bankId TEXT, bankName TEXT, direction TEXT,
                    amount INTEGER, balance INTEGER, fee INTEGER, channel TEXT NOT NULL,
                    accountKey TEXT, accountLast4 TEXT, counterpartyLast4 TEXT,
                    category TEXT NOT NULL, note TEXT NOT NULL, jalaliYear INTEGER NOT NULL,
                    jalaliMonth INTEGER NOT NULL, jalaliDay INTEGER NOT NULL)""",
            )
            db.execSQL("CREATE UNIQUE INDEX index_transactions_smsHash ON transactions(smsHash)")
            db.execSQL("CREATE INDEX index_transactions_timestamp ON transactions(timestamp)")
            db.execSQL("CREATE INDEX index_transactions_jalaliYear_jalaliMonth ON transactions(jalaliYear, jalaliMonth)")
            db.execSQL("CREATE TABLE category_rules (`key` TEXT NOT NULL PRIMARY KEY, category TEXT NOT NULL)")
            db.execSQL("INSERT INTO category_rules VALUES ('cp:out:8820', 'FOOD')")
            db.execSQL(
                """INSERT INTO transactions (id, smsHash, sender, body, timestamp, kind, bankId, direction,
                    amount, channel, category, note, jalaliYear, jalaliMonth, jalaliDay)
                    VALUES (42, ?, ?, ?, ?, 'transaction', 'BLU', 'in', 450000000, 'transfer',
                    'SALARY', 'قدیمی', 1404, 9, 14)""",
                arrayOf(hash, message.sender, message.body, message.timestamp),
            )
            db.version = 1
        }
        val upgraded = HesabDatabase.create(context, name)
        val fresh = HesabDatabase.inMemory(context)
        try {
            val local = TransactionRepository(upgraded, "test")
            val other = TransactionRepository(fresh, "test")
            other.ingest(listOf(message))
            val row = other.observeAll().first().single()
            other.setCategory(row, Category.REFUND, rememberForCounterparty = false)
            other.setNote(row.id, "پشتیبان")
            val password = "migration fixture".toCharArray()
            val inbox = message.copy(timestamp = message.timestamp + 5_000, sentAt = message.timestamp)
            assertEquals(0, local.ingest(listOf(inbox)))
            assertEquals(0, local.importBackup(other.exportBackup(password), password))
            val kept = local.observeAll().first().single()
            assertEquals(42L, kept.id)
            assertEquals("قدیمی", kept.note)
            assertEquals(Category.SALARY, kept.categoryEnum)
            assertEquals(hash, kept.smsHash)
            assertEquals(SmsIngestor.hash(inbox), kept.alternateSmsHash)
            assertEquals(listOf(CategoryRule("cp:out:8820", "FOOD")), upgraded.categoryRuleDao().getAll())
            local.setBudget(Category.FOOD, 50_000_000)
            assertEquals(listOf(Budget("FOOD", 50_000_000)), upgraded.budgetDao().getAll())
        } finally {
            fresh.close()
            upgraded.close()
            context.deleteDatabase(name)
        }
    }
}
