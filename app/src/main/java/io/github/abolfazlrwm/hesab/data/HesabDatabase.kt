package io.github.abolfazlrwm.hesab.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [TransactionEntity::class, CategoryRule::class], version = 2, exportSchema = true)
abstract class HesabDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryRuleDao(): CategoryRuleDao

    companion object {
        private val migration1To2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN noteEdited INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE transactions ADD COLUMN categoryEdited INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun create(context: Context, name: String = "hesab.db"): HesabDatabase =
            Room.databaseBuilder(context, HesabDatabase::class.java, name)
                .addMigrations(migration1To2)
                .build()

        fun inMemory(context: Context): HesabDatabase =
            Room.inMemoryDatabaseBuilder(context, HesabDatabase::class.java).build()
    }
}
