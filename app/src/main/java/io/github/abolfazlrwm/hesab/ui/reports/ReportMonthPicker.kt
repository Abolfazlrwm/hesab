package io.github.abolfazlrwm.hesab.ui.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.toPersianDigits

@Composable
internal fun ReportMonthPicker(selected: JalaliMonth, current: JalaliMonth, onPick: (JalaliMonth) -> Unit, onDismiss: () -> Unit) {
    var yearText by rememberSaveable(selected.year) { mutableStateOf(selected.year.toString().toPersianDigits()) }
    val year = yearText.toIntOrNull()?.takeIf { yearText.all(Char::isDigit) && it in 1..current.year }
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
                Column(Modifier.selectableGroup()) {
                    for (start in 1..12 step 3) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (number in start until start + 3) {
                                val month = year?.let { JalaliMonth(it, number) }
                                FilterChip(
                                    selected = month == selected,
                                    enabled = month != null && month <= current,
                                    onClick = { if (month != null && month <= current) onPick(month) },
                                    label = { Text(JalaliCalendar.MONTHS[number - 1]) },
                                    modifier = Modifier.weight(1f),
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
