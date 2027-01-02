package io.github.abolfazlrwm.hesab.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.abolfazlrwm.hesab.data.ReportedFee
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.JalaliDate
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.formatToman
import io.github.abolfazlrwm.hesab.ui.clockOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportedFeesRoute(
    repository: TransactionRepository,
    month: JalaliMonth,
    onBack: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
) {
    val entries by remember(repository, month) { repository.observeReportedFees(month) }
        .collectAsStateWithLifecycle<List<ReportedFee>?>(initialValue = null)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ریز کارمزدها") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "بازگشت") }
                },
            )
        },
    ) { padding ->
        val rows = entries
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(vertical = 8.dp)) {
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(month.format(), style = MaterialTheme.typography.titleMedium)
                    if (!rows.isNullOrEmpty()) {
                        Text("جمع کارمزدهای گزارش‌شده: ${formatToman(rows.sumOf { it.fee })}")
                    }
                }
            }
            when {
                rows == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                rows.isEmpty() -> item { Text("برای این ماه کارمزد جداگانه‌ای گزارش نشده است.", Modifier.padding(16.dp)) }
                else -> items(rows, key = { it.id }) { row ->
                    ListItem(
                        headlineContent = { Text(row.bankName ?: "تراکنش") },
                        supportingContent = {
                            val date = JalaliDate(month.year, month.month, row.jalaliDay)
                            Text("${date.format(withYear = false)} · ${clockOf(row.timestamp)}")
                        },
                        trailingContent = { Text(formatToman(row.fee), style = MaterialTheme.typography.titleSmall) },
                        modifier = Modifier.clickable(role = Role.Button, onClickLabel = "باز کردن تراکنش") { onOpenTransaction(row.id) },
                    )
                }
            }
        }
    }
}
