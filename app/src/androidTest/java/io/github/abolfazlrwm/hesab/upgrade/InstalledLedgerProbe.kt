package io.github.abolfazlrwm.hesab.upgrade

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import io.github.abolfazlrwm.hesab.HesabApp
import io.github.abolfazlrwm.hesab.sms.RawSms
import kotlinx.coroutines.runBlocking
import java.time.Instant
import java.time.temporal.ChronoUnit

private val day = Instant.parse("2026-12-08T10:00:00Z")
internal val atm = RawSms("+9820004861", "بانک خاورمیانه\nبرداشت وجه از خودپرداز\n-1,000,000\nمانده 12,700,410", day.toEpochMilli())
internal val tejarat = RawSms(
    "TejaratBank",
    "بانک تجارت\nکارت: 1305****135083\nنوع تراکنش: انتقال از شتابي\nمبلغ: 765,582,828 ريال\nمانده: 1,784,710,715 ريال\n1402/07/11 - 15:26",
    day.plusSeconds(1).toEpochMilli(),
)
internal val malformed = RawSms("0999 992 0000", "واریز مبلغ ۲۵۰٬۰۰ تومان\nمانده 3,000,000 تومان", day.plusSeconds(2).toEpochMilli())
internal val zeroFee = RawSms(
    "0999 992 0000", "برداشت مبلغ:120,000 ریال\nکارمزد:0 ریال\nمانده:900,000 ریال",
    day.plus(40, ChronoUnit.DAYS).toEpochMilli(),
)
internal val repeatedFee = RawSms(
    "0999 992 0000", "کارمزد:۲٬۰۰۰ ریال\nکارمزد:200 تومان\nمانده:900,000 ریال",
    day.plus(80, ChronoUnit.DAYS).toEpochMilli(),
)
internal val messages = listOf(atm, tejarat, malformed, zeroFee, repeatedFee)
internal const val NOTE = "یادداشت نمونهٔ ارتقا"
internal const val FEE_NOTE = "یادداشت کارمزد نمونه"

/** The seed and verify APKs compile this runner with different checks for their respective app versions. */
class InstalledLedgerProbe : Instrumentation() {
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    override fun onStart() {
        val result = Bundle()
        val code = try {
            waitForIdleSync()
            check(targetContext.packageName == "io.github.abolfazlrwm.hesab.debug")
            val repository = (targetContext.applicationContext as HesabApp).container.repository
            val snapshot = targetContext.getFileStreamPath("installed-upgrade-fixture.json")
            runBlocking { checkLedger(repository, snapshot) }
            result.putString("ledgerCheck", "$PHASE passed")
            Activity.RESULT_OK
        } catch (error: Exception) {
            result.putString("failure", "${error.javaClass.simpleName}: ${error.message}")
            Activity.RESULT_CANCELED
        }
        finish(code, result)
    }
}
