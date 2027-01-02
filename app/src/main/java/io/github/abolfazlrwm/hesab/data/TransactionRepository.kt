package io.github.abolfazlrwm.hesab.data

import androidx.room.withTransaction
import io.github.abolfazlrwm.hesab.backup.BackupCodec
import io.github.abolfazlrwm.hesab.backup.BackupCrypto
import io.github.abolfazlrwm.hesab.backup.BackupFile
import io.github.abolfazlrwm.hesab.domain.Categorizer
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.MonthSummary
import io.github.abolfazlrwm.hesab.domain.MonthTotal
import io.github.abolfazlrwm.hesab.domain.Withdrawal
import io.github.abolfazlrwm.hesab.domain.boxMove
import io.github.abolfazlrwm.hesab.domain.latestBalances
import io.github.abolfazlrwm.hesab.domain.matchCardPayments
import io.github.abolfazlrwm.hesab.domain.monthTotals
import io.github.abolfazlrwm.hesab.domain.ownTransfers
import io.github.abolfazlrwm.hesab.domain.summarize
import io.github.abolfazlrwm.hesab.domain.withoutRecorded
import io.github.abolfazlrwm.hesab.sms.RawSms
import io.github.abolfazlrwm.hesab.sms.SmsIngestor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class TransactionRepository(private val database: HesabDatabase, private val appVersion: String) {
    private val transactions = database.transactionDao()
    private val rules = database.categoryRuleDao()
    private val budgets = database.budgetDao()
    private val recordedCash = transactions.observeRecordedCash().map { sums -> sums.associate { it.paidFrom to it.amount } }

    fun observeRecent(limit: Int = 8): Flow<List<TransactionEntity>> = transactions.observeRecent(limit)

    fun observeAll(): Flow<List<TransactionEntity>> = transactions.observeAll()

    fun observeMonth(month: JalaliMonth): Flow<List<TransactionEntity>> = transactions.observeMonth(month.year, month.month)

    fun observeReportedFees(month: JalaliMonth): Flow<List<ReportedFee>> = transactions.observeReportedFees(month.year, month.month)

    fun observeTransactionMonths(year: Int): Flow<List<Int>> = transactions.observeTransactionMonths(year)

    fun observeSummary(month: JalaliMonth): Flow<MonthSummary> = combine(observeMonth(month), recordedCash, ::summarize)

    /**
     * What was spent in each of these successive [months], from the one the ledger began in. With a [category] it is
     * what went through that one.
     */
    fun observeTotals(months: List<JalaliMonth>, category: Category? = null): Flow<List<MonthTotal>> = combine(
        transactions.observeMonths(months.first().number, months.last().number),
        transactions.observeFirstTimestamp(),
        recordedCash,
    ) { rows, first, recorded ->
        val began = first?.let { JalaliCalendar.fromEpochMillis(it).toMonth() }
        if (began == null) emptyList<MonthTotal>() else monthTotals(rows, months, began, recorded, category)
    }.flowOn(Dispatchers.Default)

    fun observe(id: Long): Flow<TransactionEntity?> = transactions.observeById(id)

    fun observeDetail(id: Long): Flow<TransactionDetail?> =
        combine(observe(id), rules.observeAll().map { it.byKey() }) { row, saved ->
            row?.let {
                TransactionDetail(
                    row = it,
                    counterparty = counterpartyOf(it, saved),
                    matchedWith = matchFor(it, saved),
                    paidWithIt = transactions.findPaidFrom(listOfNotNull(it.smsHash, it.alternateSmsHash)),
                    withdrawal = it.paidFrom?.let { hash -> transactions.findByHashes(listOf(hash)).firstOrNull() },
                )
            }
        }.flowOn(Dispatchers.Default)

    fun observeBalances(): Flow<List<AccountBalance>> = transactions.observeWithBalance().map(::latestBalances)

    fun observeBudgets(): Flow<List<Budget>> = budgets.observeAll()

    /** Without an [amount] the category has no limit. */
    suspend fun setBudget(category: Category, amount: Long?) {
        if (amount == null) budgets.delete(category.name) else budgets.upsert(Budget(category.name, amount))
    }

    suspend fun ingest(messages: List<RawSms>): Int = withContext(Dispatchers.IO) {
        if (messages.isEmpty()) return@withContext 0
        val ruleMap = rules.getAll().byKey()
        val rows = messages.mapNotNull { SmsIngestor.toEntity(it, ruleMap) }
        if (rows.isEmpty()) return@withContext 0
        database.withTransaction { mergeRows(rows) }
    }

    suspend fun count(): Int = transactions.count()

    /** Whether any entry came from a bank message. Without one, nobody waits for the next. */
    fun observeHasMessages(): Flow<Boolean> = transactions.observeHasMessages()

    suspend fun previewParserChanges(): ParserPreview = withContext(Dispatchers.Default) {
        // Stop at the initial high-water mark without holding up incoming SMS for the whole scan.
        val throughId = transactions.lastEntryId() ?: return@withContext ParserPreview()
        var afterId = 0L
        var examined = 0
        var different = 0
        var rejected = 0
        var kindOrDirection = 0
        var amount = 0
        var fee = 0
        var balance = 0
        var account = 0
        while (afterId < throughId) {
            val page = transactions.storedSmsForPreview(afterId, throughId)
            if (page.isEmpty()) break
            for (stored in page) {
                ensureActive()
                examined++
                val fresh = SmsIngestor.toEntity(RawSms(stored.sender, stored.body, stored.timestamp))
                if (fresh == null) {
                    rejected++
                    different++
                    continue
                }
                val typeChanged = stored.kind != fresh.kind || stored.direction != fresh.direction
                val amountChanged = stored.amount != fresh.amount
                val feeChanged = stored.fee != fresh.fee
                val balanceChanged = stored.balance != fresh.balance
                val accountChanged = stored.accountKey != fresh.accountKey
                if (typeChanged) kindOrDirection++
                if (amountChanged) amount++
                if (feeChanged) fee++
                if (balanceChanged) balance++
                if (accountChanged) account++
                if (typeChanged || amountChanged || feeChanged || balanceChanged || accountChanged) different++
            }
            afterId = page.last().id
        }
        ParserPreview(
            examined = examined,
            different = different,
            rejected = rejected,
            kindOrDirectionChanges = kindOrDirection,
            amountChanges = amount,
            feeChanges = fee,
            balanceChanges = balance,
            accountChanges = account,
        )
    }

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

    /** Goes through the entries that were saved before Hesab could recognize own transfers. */
    internal suspend fun matchStoredTransfers() = withContext(Dispatchers.Default) {
        database.withTransaction {
            val boxMoves = transactions.findByBank("BLU").filter { boxMove(it.bankId, it.body) != null }
            transactions.updateAll(boxMoves.map(SmsIngestor::readBoxMove))
            matchOwnTransfers(transactions.amounts())
        }
    }

    suspend fun setCategory(row: TransactionEntity, category: Category, rememberForCounterparty: Boolean) =
        database.withTransaction {
            val keys = if (rememberForCounterparty) row.ruleKeys() else emptyList()
            val changed = if (keys.isEmpty()) listOf(row) else sameCounterparty(row)
            if (keys.isNotEmpty()) {
                rules.delete(keys)
                rules.upsert(CategoryRule(keys.first(), category.name))
            }
            changed.forEach { transactions.updateCategory(it.id, category.name) }
            matchOwnTransfers(changed.mapNotNull { it.amount })
        }

    /** New transfers get the usual guess again. Entries that already have the category keep it. */
    suspend fun forgetCategory(row: TransactionEntity) = database.withTransaction {
        // An own transfer without a matching entry needs the rule, so keep it as the user's choice.
        sameCounterparty(row).filter { it.categoryEnum.isOwnTransfer }
            .forEach { transactions.updateCategory(it.id, it.category) }
        rules.delete(row.ruleKeys())
    }

    private suspend fun counterpartyOf(row: TransactionEntity, saved: Map<String, Category>): Counterparty? {
        val account = SmsIngestor.counterpartyAccount(row) ?: return null
        return Counterparty(
            account = account,
            otherRows = sameCounterparty(row).size - 1,
            remembered = row.ruleKeys().firstNotNullOfOrNull { saved[it] },
        )
    }

    private suspend fun matchFor(row: TransactionEntity, saved: Map<String, Category>): TransactionEntity? {
        val amount = row.amount ?: return null
        return ownTransfers(transactions.findByAmounts(listOf(amount)), saved)[row.id]
    }

    /**
     * Files transfers between the user's accounts. It takes both messages to recognize one, so entries with
     * these amounts are compared again. When a match no longer holds, the usual guess comes back.
     */
    private suspend fun matchOwnTransfers(amounts: List<Long>) {
        val ruleMap = rules.getAll().byKey()
        for (batch in amounts.distinct().chunked(500)) {
            val rows = transactions.findByAmounts(batch)
            val matches = ownTransfers(rows, ruleMap)
            val updates = rows.filterNot { it.categoryEdited }.mapNotNull { row ->
                val category = when {
                    row.id in matches && row.isIncome -> Category.OWN_TRANSFER_IN.name
                    row.id in matches -> Category.OWN_TRANSFER_OUT.name
                    row.categoryEnum.isOwnTransfer -> row.guessCategory(ruleMap)
                    else -> null
                }
                category?.takeIf { it != row.category }?.let { row.copy(category = it) }
            }
            transactions.updateAll(updates)
        }
    }

    private suspend fun sameCounterparty(row: TransactionEntity): List<TransactionEntity> {
        val last4 = row.counterpartyLast4 ?: return emptyList()
        val direction = row.direction ?: return emptyList()
        val account = SmsIngestor.counterpartyAccount(row)
        return transactions.findByCounterparty(last4, direction).filter { SmsIngestor.counterpartyAccount(it) == account }
    }

    suspend fun setNote(id: Long, note: String) = transactions.updateNote(id, note.trim())

    /** Adds an entry, or changes [old] into it. */
    suspend fun saveManual(entry: ManualEntry, old: TransactionEntity? = null) {
        val rows = listOf(entry.toRow(old))
        if (old == null) transactions.insertAll(rows) else transactions.updateAll(rows)
    }

    /** Entries worth repeating: the most frequent ones of late, such as the same taxi every day. */
    fun observeUsualEntries(): Flow<List<TransactionEntity>> = transactions.observeRecentManual(limit = 50).map { rows ->
        rows.groupBy { listOf(it.direction, it.category, it.amount, it.note) }.values
            .sortedByDescending { it.size }
            .take(3)
            .map { it.first() }
    }

    /** Messages cover most card payments, which leaves cash. Without messages it is what the user chose last. */
    fun observeUsualMethod(): Flow<PaymentMethod> =
        combine(observeHasMessages(), transactions.observeRecentManual(limit = 1)) { hasMessages, last ->
            if (hasMessages) PaymentMethod.CASH else last.firstOrNull()?.paymentMethod ?: PaymentMethod.CARD
        }

    /** Withdrawals with cash that isn't recorded yet, newest first. While [edited] is open, its money is free again. */
    fun observeWithdrawals(edited: TransactionEntity?): Flow<List<Withdrawal>> =
        combine(transactions.observeCategory(Category.CASH.name), recordedCash) { rows, recorded ->
            val others = recorded.mapValues { (hash, amount) ->
                if (hash == edited?.paidFrom) amount - (edited.amount ?: 0) else amount
            }
            rows.map { Withdrawal(it, it.withoutRecorded(others)) }.filter { it.left > 0 }
        }

    /** Rows from bank messages stay, because the next import would bring them back. */
    suspend fun deleteManual(id: Long) = transactions.deleteManual(id)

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
        val rows = file.transactions.map { SmsIngestor.readBoxMove(it.recheckOverdraft()) }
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
        val added = mutableSetOf<Long>()
        val known = mutableSetOf<Long>()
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
                known += local.id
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
            if (additions.isNotEmpty()) transactions.insertAll(additions).filterTo(added) { it != -1L }
            if (updates.isNotEmpty()) transactions.updateAll(updates.values.toList())
        }
        val amounts = rows.mapNotNull { it.amount }
        replaceWrittenPayments(amounts, added, known)
        matchOwnTransfers(amounts)
        return (affected + added).size
    }

    /**
     * The message of a card payment that was typed in can still arrive, for example once SMS access is turned on.
     * It takes the place of that entry. When a backup has both, they are two payments, so nothing is compared with
     * other rows of the same import, [added] or already [known].
     */
    private suspend fun replaceWrittenPayments(amounts: List<Long>, added: Set<Long>, known: Set<Long>) {
        for (batch in amounts.distinct().chunked(500)) {
            val rows = transactions.findByAmounts(batch)
            val new = rows.filter { it.id in added }
            val old = rows.filter { it.id !in added && it.id !in known }
            for ((payment, message) in matchCardPayments(old, new) + matchCardPayments(new, old)) {
                transactions.updateAll(listOf(message.describedBy(payment)))
                transactions.deleteManual(payment.id)
            }
        }
    }
}

private fun List<CategoryRule>.byKey(): Map<String, Category> = associate { it.key to Category.fromName(it.category) }

private fun TransactionEntity.ruleKeys(): List<String> =
    Categorizer.ruleKeys(direction, SmsIngestor.counterpartyAccount(this))

private fun TransactionEntity.guessCategory(rules: Map<String, Category> = emptyMap()): String? =
    SmsIngestor.toEntity(RawSms(sender, body, timestamp), rules)?.category

private fun TransactionEntity.recheckOverdraft(): TransactionEntity {
    val corrected = SmsIngestor.correctedOverdraft(this) ?: return this
    return copy(balance = corrected)
}

private fun TransactionEntity.linkTimestamp(incoming: TransactionEntity): TransactionEntity {
    val other = incoming.alternateSmsHash ?: return this
    if (alternateSmsHash != null) return this
    return copy(alternateSmsHash = if (smsHash == incoming.smsHash) other else incoming.smsHash)
}

private fun TransactionEntity.describedBy(payment: TransactionEntity): TransactionEntity {
    // The form starts with «سایر», so the guess for the message says more.
    val hasCategory = payment.categoryEnum != Category.OTHER_OUT && payment.categoryEnum != Category.OTHER_IN
    val takeCategory = hasCategory && !categoryEdited
    val takeNote = payment.note.isNotEmpty() && !noteEdited
    return copy(
        note = if (takeNote) payment.note else note,
        noteEdited = noteEdited || takeNote,
        category = if (takeCategory) payment.category else category,
        categoryEdited = categoryEdited || takeCategory,
    )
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
    val guess = guessCategory()
    // A match is a guess too, so only a choice by the user replaces it.
    if (categoryEnum.isOwnTransfer) return saved.categoryEdited || saved.category != guess
    // Version 1 did not mark edits. Keep any category we cannot reproduce from the SMS alone.
    return category == guess
}
