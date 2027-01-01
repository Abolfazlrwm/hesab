package io.github.abolfazlrwm.hesab.upgrade

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import io.github.abolfazlrwm.hesab.HesabApp
import io.github.abolfazlrwm.hesab.data.CashEntry
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.sms.RawSms
import io.github.abolfazlrwm.hesab.sms.SmsIngestor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.time.temporal.ChronoUnit

private val day = Instant.parse("2026-12-08T10:00:00Z")
private val atm = RawSms("+9820004861", "بانک خاورمیانه\nبرداشت وجه از خودپرداز\n-1,000,000\nمانده 12,700,410", day.toEpochMilli())
private val tejarat = RawSms(
    "TejaratBank",
    "بانک تجارت\nکارت: 1305****135083\nنوع تراکنش: انتقال از شتابي\nمبلغ: 765,582,828 ريال\nمانده: 1,784,710,715 ريال\n1402/07/11 - 15:26",
    day.plusSeconds(1).toEpochMilli(),
)
private val malformed = RawSms("0999 992 0000", "واریز مبلغ ۲۵۰٬۰۰ تومان\nمانده 3,000,000 تومان", day.plusSeconds(2).toEpochMilli())
private val zeroFee = RawSms(
    "0999 992 0000", "برداشت مبلغ:120,000 ریال\nکارمزد:0 ریال\nمانده:900,000 ریال",
    day.plus(40, ChronoUnit.DAYS).toEpochMilli(),
)
private val messages = listOf(atm, tejarat, malformed, zeroFee)
private const val NOTE = "یادداشت نمونهٔ ارتقا"

/** Runs only in the disposable debug package. The test APK survives replacement of its target APK. */
class InstalledLedgerProbe : Instrumentation() {
    private var phase: String? = null

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        phase = arguments?.getString("phase")
        start()
    }

    override fun onStart() {
        val result = Bundle()
        val code = try {
            waitForIdleSync()
            check(targetContext.packageName == "io.github.abolfazlrwm.hesab.debug")
            val repository = (targetContext.applicationContext as HesabApp).container.repository
            val snapshot = targetContext.getFileStreamPath("installed-upgrade-fixture.json")
            runBlocking {
                when (phase) {
                    "seed" -> seed(repository, snapshot)
                    "verify" -> CandidateCheck.verify(repository, snapshot)
                    else -> error("expected seed or verify")
                }
            }
            result.putString("ledgerCheck", "$phase passed")
            Activity.RESULT_OK
        } catch (error: Exception) {
            result.putString("failure", "${error.javaClass.simpleName}: ${error.message}")
            Activity.RESULT_CANCELED
        }
        finish(code, result)
    }

    private suspend fun seed(repo: TransactionRepository, snapshot: File) {
        check(!snapshot.exists() && repo.count() == 0) { "the previous APK needs an empty ledger" }
        check(repo.ingest(messages) == messages.size)
        val rows = repo.observeAll().first()
        val withdrawal = rows.single { it.body == atm.body }
        check(withdrawal.categoryEnum == Category.CASH && withdrawal.amount == 1_000_000L)
        check(rows.single { it.body == tejarat.body }.kind == "balance") { "expected the previous Tejarat interpretation" }
        check(rows.single { it.body == malformed.body }.amount == 250L) { "expected the previous amount interpretation" }
        val debit = rows.single { it.body == zeroFee.body }
        repo.setNote(debit.id, NOTE)
        repo.setCategory(debit, Category.FOOD, rememberForCounterparty = false)
        repo.saveCash(CashEntry(80_000, false, Category.FOOD, withdrawal.date.toLocalDate(), "خرج نمونه", withdrawal))

        val saved = repo.observeAll().first().sortedBy { it.id }
        check(saved.size == 5 && saved.map { it.id }.distinct().size == 5 && saved.all { it.id > 0 })
        val edited = saved.single { it.id == debit.id }
        check(edited.note == NOTE && edited.noteEdited && edited.categoryEnum == Category.FOOD && edited.categoryEdited)
        check(saved.single { it.isCash }.paidFrom == withdrawal.smsHash) { "cash was not linked before upgrade" }
        snapshot.writeText(Json.encodeToString(saved))
    }
}

// These APIs do not exist in 0.6.0; the seed phase must never load this class.
private object CandidateCheck {
    suspend fun verify(repo: TransactionRepository, snapshot: File) {
        check(snapshot.isFile) { "the old installation's fixture is missing" }
        val previous = Json.decodeFromString<List<TransactionEntity>>(snapshot.readText())
        check(previous.size == 5)
        suspend fun rows() = repo.observeAll().first().sortedBy { it.id }
        check(rows() == previous) { "package replacement changed a stored row or ID" }

        val withdrawal = previous.single { it.body == atm.body }
        val debit = previous.single { it.body == zeroFee.body }
        val cash = previous.single { it.isCash }
        check(repo.observeDetail(cash.id).first()?.withdrawal?.id == withdrawal.id) { "cash lost its withdrawal" }
        check(repo.observeDetail(withdrawal.id).first()?.paidWithIt?.single()?.id == cash.id) { "withdrawal lost its cash entry" }
        check(debit.note == NOTE && debit.categoryEnum == Category.FOOD && debit.categoryEdited && debit.noteEdited)

        val fresh = requireNotNull(SmsIngestor.toEntity(tejarat))
        check(fresh.isTransaction && fresh.direction == "out" && fresh.amount == 765_582_828L)
        check(SmsIngestor.toEntity(malformed) == null)
        check(repo.observeSummary(JalaliMonth(withdrawal.jalaliYear, withdrawal.jalaliMonth)).first().reportedFees == null)
        check(repo.observeSummary(JalaliMonth(debit.jalaliYear, debit.jalaliMonth)).first().reportedFees == 0L)
        val preview = repo.previewParserChanges()
        check(preview.examined == 4 && preview.different == 2 && preview.rejected == 1)
        check(preview.kindOrDirectionChanges == 1 && preview.amountChanges == 1 && preview.accountChanges == 0)
        check(rows() == previous) { "preview modified the ledger" }
        check(repo.ingest(messages) == 0) { "rescan inserted a duplicate" }
        check(rows() == previous) { "rescan changed history, annotations or the cash link" }
    }
}
