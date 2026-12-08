package io.github.abolfazlrwm.hesab.data

import io.github.abolfazlrwm.hesab.backup.BackupCodec
import io.github.abolfazlrwm.hesab.backup.BackupCrypto
import io.github.abolfazlrwm.hesab.backup.BackupFile
import io.github.abolfazlrwm.hesab.domain.Categorizer
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.latestBalances
import io.github.abolfazlrwm.hesab.sms.RawSms
import io.github.abolfazlrwm.hesab.sms.SmsIngestor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class TransactionRepository(private val database: HesabDatabase, private val appVersion: String) {
    private val transactions = database.transactionDao()
    private val rules = database.categoryRuleDao()
    private val ingestor = SmsIngestor(transactions, rules)

    fun observeRecent(limit: Int = 8): Flow<List<TransactionEntity>> = transactions.observeRecent(limit)

    fun observeAll(): Flow<List<TransactionEntity>> = transactions.observeAll()

    fun observeMonth(month: JalaliMonth): Flow<List<TransactionEntity>> = transactions.observeMonth(month.year, month.month)

    fun observe(id: Long): Flow<TransactionEntity?> = transactions.observeById(id)

    fun observeBalances(): Flow<List<AccountBalance>> = transactions.observeWithBalance().map(::latestBalances)

    suspend fun ingest(messages: List<RawSms>): Int = withContext(Dispatchers.IO) { ingestor.ingest(messages) }

    suspend fun count(): Int = transactions.count()

    /**
     * Changes the category of one row. With [rememberForCounterparty] the choice is applied to every
     * row with the same counterparty and to future messages from it.
     */
    suspend fun setCategory(row: TransactionEntity, category: Category, rememberForCounterparty: Boolean) {
        transactions.updateCategory(row.id, category.name)
        val counterparty = row.counterpartyLast4
        val direction = row.direction
        if (rememberForCounterparty && counterparty != null && direction != null) {
            rules.upsert(CategoryRule(Categorizer.ruleKey(direction, counterparty), category.name))
            transactions.recategorizeCounterparty(counterparty, direction, category.name)
        }
    }

    suspend fun setNote(id: Long, note: String) = transactions.updateNote(id, note.trim())

    suspend fun deleteAll() {
        transactions.deleteAll()
        rules.deleteAll()
    }

    suspend fun exportBackup(password: CharArray): ByteArray = withContext(Dispatchers.Default) {
        val file = BackupFile(
            appVersion = appVersion,
            exportedAt = System.currentTimeMillis(),
            transactions = transactions.getAll(),
            rules = rules.getAll(),
        )
        BackupCrypto.encrypt(BackupCodec.encode(file), password)
    }

    /** Restores a backup; existing rows are kept and duplicates skipped. Returns rows added. */
    suspend fun importBackup(bytes: ByteArray, password: CharArray): Int = withContext(Dispatchers.Default) {
        val file = BackupCodec.decode(BackupCrypto.decrypt(bytes, password))
        rules.upsertAll(file.rules)
        transactions.insertAll(file.transactions.map { it.copy(id = 0) }).count { it != -1L }
    }
}
