package io.github.abolfazlrwm.hesab.data

import androidx.room.withTransaction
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

    suspend fun setCategory(row: TransactionEntity, category: Category, rememberForCounterparty: Boolean) {
        val counterparty = row.counterpartyLast4
        val direction = row.direction
        if (!rememberForCounterparty || counterparty == null || direction == null) {
            transactions.updateCategory(row.id, category.name)
            return
        }
        database.withTransaction {
            rules.upsert(CategoryRule(Categorizer.ruleKey(direction, counterparty), category.name))
            transactions.recategorizeCounterparty(counterparty, direction, category.name)
        }
    }

    suspend fun setNote(id: Long, note: String) = transactions.updateNote(id, note.trim())

    suspend fun deleteAll() = database.withTransaction {
        transactions.deleteAll()
        rules.deleteAll()
    }

    suspend fun exportBackup(password: CharArray): ByteArray = withContext(Dispatchers.Default) {
        val file = database.withTransaction {
            BackupFile(
                appVersion = appVersion,
                exportedAt = System.currentTimeMillis(),
                transactions = transactions.getAll(),
                rules = rules.getAll(),
            )
        }
        BackupCrypto.encrypt(BackupCodec.encode(file), password)
    }

    /** Counts new entries and existing entries whose annotations were restored, once per entry. */
    suspend fun importBackup(bytes: ByteArray, password: CharArray): Int = withContext(Dispatchers.Default) {
        val file = BackupCodec.decode(BackupCrypto.decrypt(bytes, password))
        require(file.format == BackupFile.FORMAT) { "این نسخه از پشتیبان پشتیبانی نمی‌شود." }
        database.withTransaction {
            val localRules = rules.getAll().mapTo(mutableSetOf()) { it.key }
            rules.insertMissing(file.rules)
            var restored = 0
            for (batch in file.transactions.chunked(400)) {
                val saved = batch.associateBy { it.smsHash }
                val current = transactions.findByHashes(saved.keys.toList()).associateBy { it.smsHash }
                val additions = saved.values.filterNot { it.smsHash in current }.map { it.copy(id = 0) }
                val edits = current.values.mapNotNull { local ->
                    local.restoreEdits(saved.getValue(local.smsHash), localRules)
                }
                restored += transactions.insertAll(additions).count { it != -1L }
                restored += transactions.updateAll(edits)
            }
            restored
        }
    }
}

private fun TransactionEntity.restoreEdits(saved: TransactionEntity, localRules: Set<String>): TransactionEntity? {
    val takeNote = !noteEdited && note.isEmpty() && (saved.note.isNotEmpty() || saved.noteEdited)
    val takeCategory = canRestoreCategory(saved, localRules)
    if (!takeNote && !takeCategory) return null
    return copy(
        note = if (takeNote) saved.note else note,
        noteEdited = noteEdited || takeNote,
        category = if (takeCategory) saved.category else category,
        categoryEdited = categoryEdited || takeCategory,
    )
}

private fun TransactionEntity.canRestoreCategory(saved: TransactionEntity, localRules: Set<String>): Boolean {
    if (categoryEdited || !isTransaction || !saved.isTransaction || direction != saved.direction) return false
    if (category == saved.category && !saved.categoryEdited) return false
    if (direction != null && counterpartyLast4 != null && Categorizer.ruleKey(direction, counterpartyLast4) in localRules) {
        return false
    }
    if (Category.entries.none { it.name == saved.category && it.isIncome == isIncome }) return false
    // Version 1 did not mark edits. Keep any category we cannot reproduce from the SMS alone.
    return SmsIngestor.toEntity(RawSms(sender, body, timestamp))?.category == category
}
