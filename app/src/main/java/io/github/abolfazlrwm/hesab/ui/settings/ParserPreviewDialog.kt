package io.github.abolfazlrwm.hesab.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.abolfazlrwm.hesab.data.ParserPreview
import io.github.abolfazlrwm.hesab.domain.toPersianDigits
import kotlinx.coroutines.CancellationException

@Composable
internal fun ParserPreviewDialog(load: suspend () -> ParserPreview, onDismiss: () -> Unit) {
    var result by remember { mutableStateOf<ParserPreview?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        try {
            result = load()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("مقایسه با تحلیل‌گر فعلی") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val report = result
                when {
                    failed -> Text("بررسی کامل نشد. می‌توانید دوباره امتحان کنید.")
                    report == null -> {
                        Text("در حال بررسی پیامک‌های ذخیره‌شده…")
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    report.examined == 0 -> Text("هیچ پیامک بانکی ذخیره‌شده‌ای برای بررسی نیست.")
                    else -> {
                        Text("پیامک‌های بررسی‌شده: ${report.examined.toString().toPersianDigits()}")
                        if (report.different == 0) {
                            Text("در پذیرش پیام، نوع یا جهت تراکنش، مبلغ، کارمزد، مانده و حساب تفاوتی دیده نشد.")
                        } else {
                            Text("پیامک‌های متفاوت: ${report.different.toString().toPersianDigits()}", fontWeight = FontWeight.Bold)
                            DifferenceCount("دیگر پذیرفته نمی‌شود", report.rejected)
                            DifferenceCount("نوع یا جهت متفاوت", report.kindOrDirectionChanges)
                            DifferenceCount("مبلغ متفاوت", report.amountChanges)
                            DifferenceCount("کارمزد متفاوت", report.feeChanges)
                            DifferenceCount("ماندهٔ متفاوت", report.balanceChanges)
                            DifferenceCount("شناسهٔ حساب متفاوت", report.accountChanges)
                            Text("یک پیامک ممکن است در چند مورد تفاوت داشته باشد.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Text("این بررسی تراکنش‌ها، یادداشت‌ها و دسته‌بندی‌ها را تغییر نمی‌دهد.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("بستن") } },
    )
}

@Composable
private fun DifferenceCount(label: String, count: Int) {
    if (count > 0) Text("$label: ${count.toString().toPersianDigits()}")
}
