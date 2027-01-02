package io.github.abolfazlrwm.hesab.upgrade

import io.github.abolfazlrwm.hesab.data.CashEntry
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

internal const val PHASE = "seed"

internal suspend fun checkLedger(repo: TransactionRepository, snapshot: File) {
    check(!snapshot.exists() && repo.count() == 0) { "the previous APK needs an empty ledger" }
    check(repo.ingest(messages) == messages.size)
    val rows = repo.observeAll().first()
    val withdrawal = rows.single { it.body == atm.body }
    check(withdrawal.categoryEnum == Category.CASH && withdrawal.amount == 1_000_000L)
    check(rows.single { it.body == tejarat.body }.kind == "balance")
    check(rows.single { it.body == malformed.body }.amount == 250L)
    val paid = rows.single { it.body == repeatedFee.body }
    check(paid.isTransaction && paid.direction == "out" && paid.amount == 2_000L && paid.fee == 2_000L) {
        "the baseline did not reproduce the separate 2,000-rial fee"
    }
    repo.setNote(paid.id, FEE_NOTE)
    val debit = rows.single { it.body == zeroFee.body }
    repo.setNote(debit.id, NOTE)
    repo.setCategory(debit, Category.FOOD, rememberForCounterparty = false)
    repo.saveCash(CashEntry(80_000, false, Category.FOOD, withdrawal.date.toLocalDate(), "خرج نمونه", withdrawal))

    val saved = repo.observeAll().first().sortedBy { it.id }
    check(saved.size == messages.size + 1 && saved.map { it.id }.distinct().size == saved.size && saved.all { it.id > 0 })
    val edited = saved.single { it.id == debit.id }
    check(edited.note == NOTE && edited.noteEdited && edited.categoryEnum == Category.FOOD && edited.categoryEdited)
    check(saved.single { it.id == paid.id }.let { it.note == FEE_NOTE && it.noteEdited })
    check(saved.single { it.isCash }.paidFrom == withdrawal.smsHash) { "cash was not linked before upgrade" }
    snapshot.writeText(Json.encodeToString(saved))
}
