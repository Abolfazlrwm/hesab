package io.github.abolfazlrwm.hesab.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [TransactionEntity::class, CategoryRule::class], version = 1, exportSchema = true)
abstract class HesabDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryRuleDao(): CategoryRuleDao

    companion object {
        fun create(context: Context): HesabDatabase =
            Room.databaseBuilder(context, HesabDatabase::class.java, "hesab.db").build()

        fun inMemory(context: Context): HesabDatabase =
            Room.inMemoryDatabaseBuilder(context, HesabDatabase::class.java).allowMainThreadQueries().build()
    }
}
