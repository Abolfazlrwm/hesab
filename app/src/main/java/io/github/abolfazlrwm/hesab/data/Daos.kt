package io.github.abolfazlrwm.hesab.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

private const val IS_MANUAL = "channel IN ('$CASH_CHANNEL', '$CARD_CHANNEL')"

@Dao
interface TransactionDao {
    /** Returns the new row ids; -1 for duplicates (same SMS ingested twice). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(rows: List<TransactionEntity>): List<Long>

    @Query("SELECT * FROM transactions WHERE smsHash IN (:hashes) OR alternateSmsHash IN (:hashes)")
    suspend fun findByHashes(hashes: List<String>): List<TransactionEntity>

    @Update
    suspend fun updateAll(rows: List<TransactionEntity>): Int

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE jalaliYear = :year AND jalaliMonth = :month ORDER BY timestamp DESC")
    fun observeMonth(year: Int, month: Int): Flow<List<TransactionEntity>>

    @Query(
        """SELECT DISTINCT jalaliMonth FROM transactions
           WHERE jalaliYear = :year AND kind = 'transaction' AND amount IS NOT NULL
           ORDER BY jalaliMonth""",
    )
    fun observeTransactionMonths(year: Int): Flow<List<Int>>

    /** Both ends are a JalaliMonth.number. */
    @Query("SELECT * FROM transactions WHERE jalaliYear * 12 + jalaliMonth - 1 BETWEEN :first AND :last")
    fun observeMonths(first: Int, last: Int): Flow<List<TransactionEntity>>

    @Query("SELECT MIN(timestamp) FROM transactions WHERE kind = 'transaction'")
    fun observeFirstTimestamp(): Flow<Long?>

    @Query(
        """SELECT id, bankName, timestamp, jalaliDay, fee FROM transactions
           WHERE jalaliYear = :year AND jalaliMonth = :month
             AND kind = 'transaction' AND amount IS NOT NULL AND fee IS NOT NULL
           ORDER BY timestamp DESC, id DESC""",
    )
    fun observeReportedFees(year: Int, month: Int): Flow<List<ReportedFee>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    fun observeById(id: Long): Flow<TransactionEntity?>

    @Query("SELECT * FROM transactions WHERE balance IS NOT NULL AND accountKey IS NOT NULL ORDER BY timestamp DESC")
    fun observeWithBalance(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id > :afterId AND balance > 0 ORDER BY id LIMIT 200")
    suspend fun positiveBalancesAfter(afterId: Long): List<TransactionEntity>

    @Query("UPDATE transactions SET balance = :signed WHERE id = :id AND balance > 0 AND balance = -(:signed)")
    suspend fun correctOverdraft(id: Long, signed: Long)

    @Query("SELECT * FROM transactions ORDER BY timestamp ASC")
    suspend fun getAll(): List<TransactionEntity>

    @Query("SELECT MAX(id) FROM transactions")
    suspend fun lastEntryId(): Long?

    @Query(
        """SELECT id, sender, body, timestamp, kind, direction, amount, fee, balance, accountKey FROM transactions
           WHERE id > :afterId AND id <= :throughId AND channel != 'cash' AND body != ''
           ORDER BY id LIMIT 100""",
    )
    suspend fun storedSmsForPreview(afterId: Long, throughId: Long): List<StoredSmsForPreview>

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun count(): Int

    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE NOT $IS_MANUAL)")
    fun observeHasMessages(): Flow<Boolean>

    @Query("UPDATE transactions SET category = :category, categoryEdited = 1 WHERE id = :id")
    suspend fun updateCategory(id: Long, category: String)

    @Query("SELECT * FROM transactions WHERE counterpartyLast4 = :last4 AND direction = :direction")
    suspend fun findByCounterparty(last4: String, direction: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE bankId = :bankId")
    suspend fun findByBank(bankId: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE category = :category ORDER BY timestamp DESC")
    fun observeCategory(category: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE $IS_MANUAL ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecentManual(limit: Int): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE paidFrom IN (:hashes) ORDER BY timestamp DESC")
    suspend fun findPaidFrom(hashes: List<String>): List<TransactionEntity>

    @Query("SELECT paidFrom, SUM(amount) AS amount FROM transactions WHERE paidFrom IS NOT NULL GROUP BY paidFrom")
    fun observeRecordedCash(): Flow<List<RecordedCash>>

    @Query("SELECT DISTINCT amount FROM transactions WHERE amount IS NOT NULL")
    suspend fun amounts(): List<Long>

    @Query("SELECT * FROM transactions WHERE amount IN (:amounts) ORDER BY timestamp")
    suspend fun findByAmounts(amounts: List<Long>): List<TransactionEntity>

    @Query("UPDATE transactions SET note = :note, noteEdited = 1 WHERE id = :id")
    suspend fun updateNote(id: Long, note: String)

    @Query("DELETE FROM transactions WHERE id = :id AND $IS_MANUAL")
    suspend fun deleteManual(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}

@Dao
interface CategoryRuleDao {
    @Upsert
    suspend fun upsert(rule: CategoryRule)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(rules: List<CategoryRule>)

    @Query("SELECT * FROM category_rules")
    suspend fun getAll(): List<CategoryRule>

    @Query("SELECT * FROM category_rules")
    fun observeAll(): Flow<List<CategoryRule>>

    @Query("DELETE FROM category_rules WHERE `key` IN (:keys)")
    suspend fun delete(keys: List<String>)

    @Query("DELETE FROM category_rules")
    suspend fun deleteAll()
}

@Dao
interface BudgetDao {
    @Upsert
    suspend fun upsert(budget: Budget)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(budgets: List<Budget>)

    @Query("SELECT * FROM budgets")
    fun observeAll(): Flow<List<Budget>>

    @Query("SELECT * FROM budgets")
    suspend fun getAll(): List<Budget>

    @Query("DELETE FROM budgets WHERE category = :category")
    suspend fun delete(category: String)

    @Query("DELETE FROM budgets")
    suspend fun deleteAll()
}
