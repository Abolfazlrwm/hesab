package io.github.abolfazlrwm.hesab.ui.entry

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.toPersianDigits
import io.github.abolfazlrwm.hesab.ui.MonthSwitcher
import java.time.DayOfWeek
import java.time.LocalDate

private const val DAYS_IN_WEEK = 7

// A month can touch six weeks. With room for all of them the dialog keeps its height.
private const val WEEKS = 6
private val WEEKDAYS = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

/** A Persian calendar without the days after [today]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayPickerDialog(selected: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    var month by remember { mutableStateOf(JalaliCalendar.fromLocalDate(selected).toMonth()) }
    val days = month.days()
    // java.time counts from Monday, but the week starts on Saturday.
    val daysBefore = (days.first().dayOfWeek.value + 1) % DAYS_IN_WEEK
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    ) {
        Column(Modifier.padding(start = 12.dp, top = 16.dp, end = 12.dp)) {
            MonthSwitcher(
                month = month,
                onPrevious = { month = month.previous() },
                onNext = { month = month.next() },
                hasNext = month != JalaliCalendar.fromLocalDate(today).toMonth(),
            )
            Week { column ->
                Text(
                    WEEKDAYS[column],
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            for (week in 0 until WEEKS) {
                Week { column ->
                    days.getOrNull(week * DAYS_IN_WEEK + column - daysBefore)?.let { day ->
                        Day(day, isSelected = day == selected, today) { onPick(day) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Week(cell: @Composable (Int) -> Unit) {
    Row {
        for (column in 0 until DAYS_IN_WEEK) {
            Box(Modifier.weight(1f).height(48.dp), contentAlignment = Alignment.Center) { cell(column) }
        }
    }
}

@Composable
private fun Day(day: LocalDate, isSelected: Boolean, today: LocalDate, onClick: () -> Unit) {
    val date = JalaliCalendar.fromLocalDate(day)
    val isPast = day <= today
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .selectable(isSelected, enabled = isPast, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = date.format() },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(if (isSelected) colors.primary else Color.Transparent, CircleShape)
                .border(1.dp, if (day == today) colors.primary else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                date.day.toString().toPersianDigits(),
                color = when {
                    isSelected -> colors.onPrimary
                    !isPast -> colors.onSurface.copy(alpha = 0.38f)
                    day.dayOfWeek == DayOfWeek.FRIDAY -> colors.error
                    else -> colors.onSurface
                },
            )
        }
    }
}
