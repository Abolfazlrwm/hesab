package io.github.abolfazlrwm.hesab.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [TransactionEntity::class, CategoryRule::class, Budget::class], version = 5, exportSchema = true)
abstract class HesabDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryRuleDao(): CategoryRuleDao
    abstract fun budgetDao(): BudgetDao

    companion object {
        private val migration1To2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN noteEdited INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE transactions ADD COLUMN categoryEdited INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val migration2To3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN alternateSmsHash TEXT")
                db.execSQL("CREATE INDEX index_transactions_alternateSmsHash ON transactions(alternateSmsHash)")
            }
        }

        private val migration3To4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE budgets (category TEXT NOT NULL, amount INTEGER NOT NULL, PRIMARY KEY(category))")
            }
        }

        private val migration4To5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN paidFrom TEXT")
            }
        }

        fun create(context: Context, name: String = "hesab.db"): HesabDatabase =
            Room.databaseBuilder(context, HesabDatabase::class.java, name)
                .addMigrations(migration1To2, migration2To3, migration3To4, migration4To5)
                .build()

        fun inMemory(context: Context): HesabDatabase =
            Room.inMemoryDatabaseBuilder(context, HesabDatabase::class.java).build()
    }
}
