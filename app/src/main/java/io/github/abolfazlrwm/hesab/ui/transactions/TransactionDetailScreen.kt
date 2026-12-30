package io.github.abolfazlrwm.hesab.ui.transactions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.JalaliDate
import io.github.abolfazlrwm.hesab.domain.formatToman
import io.github.abolfazlrwm.hesab.ui.AppCard
import io.github.abolfazlrwm.hesab.ui.TransactionsViewModel
import io.github.abolfazlrwm.hesab.ui.channelFa
import io.github.abolfazlrwm.hesab.ui.clockOf
import io.github.abolfazlrwm.hesab.ui.theme.ExpenseRed
import io.github.abolfazlrwm.hesab.ui.theme.IncomeGreen

@Composable
fun TransactionDetailRoute(repository: TransactionRepository, id: Long, onBack: () -> Unit) {
    val viewModel = viewModel { TransactionsViewModel(repository) }
    val row by remember(id) { viewModel.observe(id) }.collectAsStateWithLifecycle(initialValue = null)
    TransactionDetailScreen(
        row = row,
        onBack = onBack,
        onCategory = { tx, category, rememberIt -> viewModel.setCategory(tx, category, rememberIt) },
        onNote = { note -> viewModel.setNote(id, note) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailScreen(
    row: TransactionEntity?,
    onBack: () -> Unit,
    onCategory: (TransactionEntity, Category, Boolean) -> Unit,
    onNote: (String) -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("جزئیات تراکنش", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "بازگشت") }
                },
            )
        },
    ) { padding ->
        if (row == null) return@Scaffold
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val amount = if (row.isTransaction) row.amount else row.balance
                    Text(
                        text = when {
                            amount == null -> "—"
                            !row.isTransaction -> formatToman(amount)
                            row.isIncome -> "+ " + formatToman(amount)
                            else -> "− " + formatToman(amount)
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            !row.isTransaction -> MaterialTheme.colorScheme.onSurface
                            row.isIncome -> IncomeGreen
                            else -> ExpenseRed
                        },
                    )
                    if (row.isTransaction) {
                        AssistChip(
                            onClick = { picking = true },
                            label = { Text("${row.categoryEnum.emoji}  ${row.categoryEnum.fa}  ▾") },
                        )
                    }
                }
            }
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoRow("بانک", row.bankName ?: "—")
                    InfoRow("حساب", row.accountLast4?.let { "…$it" } ?: "—")
                    row.counterpartyLast4?.let { InfoRow("طرف مقابل", "…$it") }
                    InfoRow("نوع", if (row.isTransaction) channelFa(row.channel) else "اعلام موجودی")
                    row.fee?.let { InfoRow("کارمزد", formatToman(it)) }
                    row.balance?.let { InfoRow("مانده پس از تراکنش", formatToman(it)) }
                    InfoRow("زمان", JalaliDate(row.jalaliYear, row.jalaliMonth, row.jalaliDay).format() + " · " + clockOf(row.timestamp))
                }
            }
            NoteEditor(row.note, onNote)
            AppCard {
                Column {
                    Text("پیامک اصلی", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Text(row.body, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(row.sender, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (picking) {
            CategoryPicker(
                row = row,
                onDismiss = { picking = false },
                onPick = { category, rememberForCounterparty ->
                    onCategory(row, category, rememberForCounterparty)
                    picking = false
                },
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun NoteEditor(note: String, onSave: (String) -> Unit) {
    var text by rememberSaveable(note) { mutableStateOf(note) }
    LaunchedEffect(note) { text = note }
    AppCard {
        Column {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("یادداشت") },
                placeholder = { Text("مثلاً: خرید ماهانه، اجاره‌ی آذر…") },
            )
            if (text.trim() != note) {
                TextButton(onClick = { onSave(text) }, modifier = Modifier.align(Alignment.End)) { Text("ذخیره") }
            }
        }
    }
}

@Composable
private fun CategoryPicker(row: TransactionEntity, onDismiss: () -> Unit, onPick: (Category, Boolean) -> Unit) {
    var rememberChoice by remember { mutableStateOf(row.counterpartyLast4 != null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("بستن") } },
        title = { Text("دسته‌بندی") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Category.forDirection(row.isIncome).forEach { category ->
                    Text(
                        text = "${category.emoji}  ${category.fa}",
                        fontWeight = if (category == row.categoryEnum) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(category, rememberChoice) }
                            .padding(vertical = 10.dp),
                    )
                    HorizontalDivider()
                }
                if (row.counterpartyLast4 != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = rememberChoice, onCheckedChange = { rememberChoice = it })
                        Text("برای طرف مقابل …${row.counterpartyLast4} همیشه همین باشد")
                    }
                }
            }
        },
    )
}
