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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class TransactionRepository(private val database: HesabDatabase, private val appVersion: String) {
    private val transactions = database.transactionDao()
    private val rules = database.categoryRuleDao()
    private val budgets = database.budgetDao()

    fun observeRecent(limit: Int = 8): Flow<List<TransactionEntity>> = transactions.observeRecent(limit)

    fun observeAll(): Flow<List<TransactionEntity>> = transactions.observeAll()

    fun observeMonth(month: JalaliMonth): Flow<List<TransactionEntity>> = transactions.observeMonth(month.year, month.month)

    fun observe(id: Long): Flow<TransactionEntity?> = transactions.observeById(id)

    fun observeDetail(id: Long): Flow<TransactionDetail?> =
        combine(observe(id), rules.observeAll()) { row, saved ->
            row?.let { TransactionDetail(it, counterpartyOf(it, saved)) }
        }.flowOn(Dispatchers.Default)

    fun observeBalances(): Flow<List<AccountBalance>> = transactions.observeWithBalance().map(::latestBalances)

    fun observeBudgets(): Flow<List<Budget>> = budgets.observeAll()

    /** Without an [amount] the category has no limit. */
    suspend fun setBudget(category: Category, amount: Long?) {
        if (amount == null) budgets.delete(category.name) else budgets.upsert(Budget(category.name, amount))
    }

    suspend fun ingest(messages: List<RawSms>): Int = withContext(Dispatchers.IO) {
        if (messages.isEmpty()) return@withContext 0
        val ruleMap = rules.getAll().associate { it.key to Category.fromName(it.category) }
        val rows = messages.mapNotNull { SmsIngestor.toEntity(it, ruleMap) }
        if (rows.isEmpty()) return@withContext 0
        database.withTransaction { mergeRows(rows) }
    }

    suspend fun count(): Int = transactions.count()

    internal suspend fun recheckStoredBalances() = withContext(Dispatchers.Default) {
        // Corrected rows drop out of the query, so page by id rather than offset.
        var lastId = 0L
        while (true) {
            val rows = transactions.positiveBalancesAfter(lastId)
            if (rows.isEmpty()) break
            val corrections = rows.mapNotNull { row ->
                SmsIngestor.correctedOverdraft(row)?.let { row.id to it }
            }
            if (corrections.isNotEmpty()) {
                database.withTransaction {
                    for ((id, balance) in corrections) transactions.correctOverdraft(id, balance)
                }
            }
            lastId = rows.last().id
        }
    }

    suspend fun setCategory(row: TransactionEntity, category: Category, rememberForCounterparty: Boolean) {
        val keys = if (rememberForCounterparty) row.ruleKeys() else emptyList()
        if (keys.isEmpty()) {
            transactions.updateCategory(row.id, category.name)
            return
        }
        database.withTransaction {
            rules.delete(keys)
            rules.upsert(CategoryRule(keys.first(), category.name))
            sameCounterparty(row).forEach { transactions.updateCategory(it.id, category.name) }
        }
    }

    /** New transfers get the usual guess again. Entries that already have the category keep it. */
    suspend fun forgetCategory(row: TransactionEntity) = rules.delete(row.ruleKeys())

    private suspend fun counterpartyOf(row: TransactionEntity, saved: List<CategoryRule>): Counterparty? {
        val account = SmsIngestor.counterpartyAccount(row) ?: return null
        val rule = row.ruleKeys().firstNotNullOfOrNull { key -> saved.find { it.key == key } }
        return Counterparty(
            account = account,
            otherRows = sameCounterparty(row).size - 1,
            remembered = rule?.let { Category.fromName(it.category) },
        )
    }

    private suspend fun sameCounterparty(row: TransactionEntity): List<TransactionEntity> {
        val last4 = row.counterpartyLast4 ?: return emptyList()
        val direction = row.direction ?: return emptyList()
        val account = SmsIngestor.counterpartyAccount(row)
        return transactions.findByCounterparty(last4, direction).filter { SmsIngestor.counterpartyAccount(it) == account }
    }

    suspend fun setNote(id: Long, note: String) = transactions.updateNote(id, note.trim())

    suspend fun deleteAll() = database.withTransaction {
        transactions.deleteAll()
        rules.deleteAll()
        budgets.deleteAll()
    }

    suspend fun exportBackup(password: CharArray): ByteArray = withContext(Dispatchers.Default) {
        val file = database.withTransaction {
            BackupFile(
                appVersion = appVersion,
                exportedAt = System.currentTimeMillis(),
                transactions = transactions.getAll(),
                rules = rules.getAll(),
                budgets = budgets.getAll(),
            )
        }
        BackupCrypto.encrypt(BackupCodec.encode(file), password)
    }

    /** Counts new entries and existing entries whose annotations were restored, once per entry. */
    suspend fun importBackup(bytes: ByteArray, password: CharArray): Int = withContext(Dispatchers.Default) {
        val file = BackupCodec.decode(BackupCrypto.decrypt(bytes, password))
        require(file.format == BackupFile.FORMAT) { "این نسخه از پشتیبان پشتیبانی نمی‌شود." }
        val rows = file.transactions.map { it.recheckOverdraft() }
        database.withTransaction {
            val localRules = rules.getAll().mapTo(mutableSetOf()) { it.key }
            rules.insertMissing(file.rules)
            budgets.insertMissing(file.budgets)
            mergeRows(rows) { local, saved -> local.restoreEdits(saved, localRules) }
        }
    }

    // Run the lookup and writes in the same Room transaction, even when the receiver and a scan race.
    private suspend fun mergeRows(
        rows: List<TransactionEntity>,
        restore: ((TransactionEntity, TransactionEntity) -> TransactionEntity?)? = null,
    ): Int {
        val affected = mutableSetOf<Long>()
        // Store both timestamps before resolving any single-key messages in the same import.
        val (paired, single) = rows.partition { it.alternateSmsHash != null }
        // Two hashes per row, each bound twice. Older SQLite versions allow 999 parameters.
        for (batch in paired.chunked(200) + single.chunked(200)) {
            val incoming = batch.associateBy { it.smsHash }
            val hashes = incoming.keys + incoming.values.mapNotNull { it.alternateSmsHash }
            val stored = transactions.findByHashes(hashes.toList())
            val byHash = stored.associateByTo(mutableMapOf()) { it.smsHash }
            val byAlternate = stored.groupBy { it.alternateSmsHash }
            val additions = mutableListOf<TransactionEntity>()
            val updates = mutableMapOf<Long, TransactionEntity>()
            for (row in incoming.values) {
                val other = row.alternateSmsHash
                val local = byHash[row.smsHash] ?: if (other != null) {
                    // A second receipt with the same sent time is still a separate entry.
                    byHash[other]?.takeIf {
                        it.alternateSmsHash == row.smsHash || (it.alternateSmsHash == null && other !in incoming)
                    }
                } else {
                    val matches = byAlternate[row.smsHash].orEmpty()
                    // Do not assign an old note to an arbitrary receipt.
                    if (matches.size > 1) continue
                    matches.singleOrNull()?.let { byHash[it.smsHash] }
                }
                if (local == null) {
                    additions += row.copy(id = 0)
                    continue
                }
                val current = if (row.balance != null && row.balance < 0) local.recheckOverdraft() else local
                val linked = current.linkTimestamp(row)
                val edited = restore?.invoke(linked, row)
                if (edited != null) affected += local.id
                val updated = edited ?: linked
                if (updated != local) {
                    updates[local.id] = updated
                    byHash[local.smsHash] = updated
                }
            }
            if (additions.isNotEmpty()) transactions.insertAll(additions).filterTo(affected) { it != -1L }
            if (updates.isNotEmpty()) transactions.updateAll(updates.values.toList())
        }
        return affected.size
    }
}

private fun TransactionEntity.ruleKeys(): List<String> =
    Categorizer.ruleKeys(direction, SmsIngestor.counterpartyAccount(this))

private fun TransactionEntity.recheckOverdraft(): TransactionEntity {
    val corrected = SmsIngestor.correctedOverdraft(this) ?: return this
    return copy(balance = corrected)
}

private fun TransactionEntity.linkTimestamp(incoming: TransactionEntity): TransactionEntity {
    val other = incoming.alternateSmsHash ?: return this
    if (alternateSmsHash != null) return this
    return copy(alternateSmsHash = if (smsHash == incoming.smsHash) other else incoming.smsHash)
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
    if (ruleKeys().any { it in localRules }) return false
    if (Category.entries.none { it.name == saved.category && it.isIncome == isIncome }) return false
    // Version 1 did not mark edits. Keep any category we cannot reproduce from the SMS alone.
    return SmsIngestor.toEntity(RawSms(sender, body, timestamp))?.category == category
}
