package io.github.abolfazlrwm.hesab.upgrade

import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.ParserPreview
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.sms.SmsIngestor
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import java.io.File

internal const val PHASE = "verify"

internal suspend fun checkLedger(repo: TransactionRepository, snapshot: File) {
    check(snapshot.isFile) { "the previous installation's snapshot is missing" }
    val previous = Json.decodeFromString<List<TransactionEntity>>(snapshot.readText())
    check(previous.size == messages.size + 1)
    suspend fun rows() = repo.observeAll().first().sortedBy { it.id }
    check(rows() == previous) { "package replacement changed an original row or ID" }

    val withdrawal = previous.single { it.body == atm.body }
    val debit = previous.single { it.body == zeroFee.body }
    val paid = previous.single { it.body == repeatedFee.body }
    val cash = previous.single { it.channel == "cash" }
    check(repo.observeDetail(cash.id).first()?.withdrawal?.id == withdrawal.id)
    check(repo.observeDetail(withdrawal.id).first()?.paidWithIt?.single()?.id == cash.id)
    check(debit.note == NOTE && debit.categoryEnum == Category.FOOD && debit.noteEdited && debit.categoryEdited)
    check(paid.note == FEE_NOTE && paid.noteEdited && paid.fee == 2_000L)

    val fresh = requireNotNull(SmsIngestor.toEntity(repeatedFee))
    check(fresh.fee == null && fresh.amount == 2_000L && paid.amount == fresh.amount)
    check(paid.kind == fresh.kind && paid.direction == fresh.direction && paid.balance == fresh.balance && paid.accountKey == fresh.accountKey)
    val transfer = requireNotNull(SmsIngestor.toEntity(tejarat))
    check(transfer.isTransaction && transfer.direction == "out" && transfer.amount == 765_582_828L)
    check(SmsIngestor.toEntity(malformed) == null)
    suspend fun reported(row: TransactionEntity) = repo.observeSummary(JalaliMonth(row.jalaliYear, row.jalaliMonth)).first().reportedFees
    check(reported(withdrawal) == null && reported(debit) == 0L && reported(paid) == 2_000L)
    for ((year, entries) in previous.groupBy { it.jalaliYear }) {
        val months = entries.filter { it.isTransaction && it.amount != null }.map { it.jalaliMonth }.distinct().sorted()
        check(repo.observeTransactionMonths(year).first() == months) { "marked months do not match the saved ledger" }
    }

    val expected = ParserPreview(examined = 5, different = 3, rejected = 1, kindOrDirectionChanges = 1, amountChanges = 1, feeChanges = 1)
    check(repo.previewParserChanges() == expected) { "expected one fee-only difference alongside the rejected and reclassified messages" }
    check(rows() == previous) { "preview modified stored data" }
    check(repo.ingest(messages) == 0) { "rescan inserted a duplicate" }
    check(rows() == previous) { "rescan changed an ID, financial field, note, category or cash link" }
}
