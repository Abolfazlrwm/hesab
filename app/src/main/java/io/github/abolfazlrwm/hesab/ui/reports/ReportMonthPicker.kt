package io.github.abolfazlrwm.hesab.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.toPersianDigits
import kotlinx.coroutines.flow.Flow

@Composable
internal fun ReportMonthPicker(
    selected: JalaliMonth,
    current: JalaliMonth,
    observeMonths: (Int) -> Flow<List<Int>>,
    onPick: (JalaliMonth) -> Unit,
    onDismiss: () -> Unit,
) {
    var yearText by rememberSaveable(selected.year) { mutableStateOf(selected.year.toString().toPersianDigits()) }
    val year = yearText.toIntOrNull()?.takeIf { yearText.all(Char::isDigit) && it in 1..current.year }
    val marked = if (year == null) null else key(year) {
        val months = remember(observeMonths) { observeMonths(year) }
        months.collectAsStateWithLifecycle<List<Int>?>(initialValue = null).value
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("انتخاب ماه و سال") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = yearText,
                    onValueChange = { yearText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("سال شمسی") },
                    singleLine = true,
                    isError = year == null && yearText.isNotEmpty(),
                    supportingText = {
                        if (year == null) Text("سال را بین ۱ و ${current.year.toString().toPersianDigits()} وارد کنید.")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                )
                if (year != null) {
                    val hint = when {
                        marked == null -> "در حال بررسی ماه‌ها…"
                        marked.isEmpty() -> "برای این سال تراکنشی ثبت نشده است. ماه دلخواه را انتخاب کنید."
                        else -> "نقطهٔ زیر نام ماه یعنی در آن ماه تراکنش ثبت شده است."
                    }
                    Text(hint, style = MaterialTheme.typography.bodySmall)
                }
                Column(Modifier.selectableGroup()) {
                    for (start in 1..12 step 3) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (number in start until start + 3) {
                                val month = year?.let { JalaliMonth(it, number) }
                                val enabled = month != null && month <= current
                                val hasEntries = if (enabled) marked?.contains(number) else null
                                FilterChip(
                                    selected = month == selected,
                                    enabled = enabled,
                                    onClick = { month?.let(onPick) },
                                    label = {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(JalaliCalendar.MONTHS[number - 1])
                                            val dotColor = if (hasEntries == true) LocalContentColor.current else Color.Transparent
                                            Spacer(Modifier.size(5.dp).background(dotColor, CircleShape))
                                        }
                                    },
                                    modifier = Modifier.weight(1f).semantics {
                                        if (hasEntries != null) stateDescription = if (hasEntries) "دارای تراکنش" else "بدون تراکنش"
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(current) }) { Text("این ماه") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    )
}
