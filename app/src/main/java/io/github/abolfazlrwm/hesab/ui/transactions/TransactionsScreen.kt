package io.github.abolfazlrwm.hesab.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.toPersianDigits
import io.github.abolfazlrwm.hesab.ui.ADD_BUTTON_SPACE
import io.github.abolfazlrwm.hesab.ui.AddEntryButton
import io.github.abolfazlrwm.hesab.ui.DirectionFilter
import io.github.abolfazlrwm.hesab.ui.EmptyState
import io.github.abolfazlrwm.hesab.ui.HideAmountsButton
import io.github.abolfazlrwm.hesab.ui.TransactionRow
import io.github.abolfazlrwm.hesab.ui.TransactionsState
import io.github.abolfazlrwm.hesab.ui.TransactionsViewModel

@Composable
fun TransactionsRoute(repository: TransactionRepository, onOpenTransaction: (Long) -> Unit, onAddEntry: () -> Unit) {
    val viewModel = viewModel { TransactionsViewModel(repository) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    TransactionsScreen(state, viewModel::setQuery, viewModel::setFilter, onOpenTransaction, onAddEntry)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    state: TransactionsState,
    onQuery: (String) -> Unit,
    onFilter: (DirectionFilter) -> Unit,
    onOpenTransaction: (Long) -> Unit,
    onAddEntry: () -> Unit,
) {
    val list = rememberLazyListState()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("تراکنش‌ها", fontWeight = FontWeight.Bold) },
                actions = { HideAmountsButton() },
            )
        },
        floatingActionButton = { AddEntryButton(list, onAddEntry) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            state = list,
            contentPadding = PaddingValues(bottom = ADD_BUTTON_SPACE),
        ) {
            item {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQuery,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    label = { Text("جست‌وجوی تراکنش‌ها") },
                    placeholder = { Text("بانک، دسته، یادداشت یا ۱۲٬۵۰۰ تومان") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { onQuery("") }) {
                                Icon(Icons.Outlined.Clear, contentDescription = "پاک کردن جست‌وجو")
                            }
                        }
                    },
                    singleLine = true,
                )
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DirectionFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = state.filter == filter,
                            onClick = { onFilter(filter) },
                            label = { Text(filter.fa) },
                        )
                    }
                }
            }
            if (state.loaded && state.rows.isEmpty()) {
                item { EmptyState(Icons.Outlined.SearchOff, "چیزی پیدا نشد", "عبارت یا فیلتر دیگری را امتحان کنید.") }
            }
            var lastDay: Triple<Int, Int, Int>? = null
            state.rows.forEach { row ->
                val day = Triple(row.jalaliYear, row.jalaliMonth, row.jalaliDay)
                if (day != lastDay) {
                    lastDay = day
                    item(key = "day-${day.first}-${day.second}-${day.third}") {
                        Text(
                            text = "${day.third.toString().toPersianDigits()} ${JalaliCalendar.MONTHS[day.second - 1]} ${day.first.toString().toPersianDigits()}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 2.dp),
                        )
                    }
                }
                item(key = row.id) { TransactionRow(row) { onOpenTransaction(row.id) } }
            }
        }
    }
}
