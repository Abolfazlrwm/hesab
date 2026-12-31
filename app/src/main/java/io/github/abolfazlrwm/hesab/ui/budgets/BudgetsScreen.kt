package io.github.abolfazlrwm.hesab.ui.budgets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.BudgetProgress
import io.github.abolfazlrwm.hesab.domain.formatToman
import io.github.abolfazlrwm.hesab.domain.formatTomanShort
import io.github.abolfazlrwm.hesab.domain.rialToToman
import io.github.abolfazlrwm.hesab.domain.toPersianDigits
import io.github.abolfazlrwm.hesab.ui.BudgetMeter
import io.github.abolfazlrwm.hesab.ui.BudgetRow
import io.github.abolfazlrwm.hesab.ui.BudgetsViewModel
import io.github.abolfazlrwm.hesab.ui.icon

// Enough for 99 billion toman a month, and far from overflowing in rials.
private const val MAX_TOMAN_DIGITS = 11

@Composable
fun BudgetsRoute(repository: TransactionRepository, onBack: () -> Unit) {
    val viewModel = viewModel { BudgetsViewModel(repository) }
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    BudgetsScreen(rows, onBack, viewModel::setBudget)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsScreen(rows: List<BudgetRow>, onBack: () -> Unit, onSave: (Category, Long?) -> Unit) {
    var editing by rememberSaveable { mutableStateOf<Category?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("بودجهٔ ماهانه", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "بازگشت") }
                },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Text(
                    "روی هر دسته بزنید و بیشترین خرج یک ماه آن را بنویسید. اول هر ماه شمسی از نو حساب می‌شود.",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(rows, key = { it.category.name }) { row ->
                CategoryBudget(row) { editing = row.category }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
        }
        rows.find { it.category == editing }?.let { row ->
            BudgetDialog(
                row = row,
                onDismiss = { editing = null },
                onSave = { amount ->
                    onSave(row.category, amount)
                    editing = null
                },
            )
        }
    }
}

@Composable
private fun CategoryBudget(row: BudgetRow, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "تغییر سقف", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(row.category.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(row.category.fa, style = MaterialTheme.typography.bodyLarge)
            if (row.limit != null) {
                BudgetMeter(BudgetProgress(row.category, row.spent, row.limit))
            } else {
                Text(
                    if (row.spent > 0) "بدون سقف · این ماه ${formatTomanShort(row.spent)}" else "بدون سقف",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun BudgetDialog(row: BudgetRow, onDismiss: () -> Unit, onSave: (Long?) -> Unit) {
    var digits by rememberSaveable { mutableStateOf(row.limit?.rialToToman()?.toString().orEmpty()) }
    val rial = (digits.toLongOrNull() ?: 0) * 10
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("سقف ماهانهٔ «${row.category.fa}»") },
        text = {
            OutlinedTextField(
                value = digits.toPersianDigits(),
                onValueChange = { typed ->
                    digits = typed.mapNotNull { it.digitToIntOrNull() }.joinToString("").trimStart('0').take(MAX_TOMAN_DIGITS)
                },
                label = { Text("مبلغ به تومان") },
                supportingText = { Text(if (rial > 0) formatToman(rial) else "مثلاً ۵٬۰۰۰٬۰۰۰ تومان") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
            )
        },
        confirmButton = { TextButton(enabled = rial > 0, onClick = { onSave(rial) }) { Text("ذخیره") } },
        dismissButton = {
            if (row.limit != null) TextButton(onClick = { onSave(null) }) { Text("برداشتن سقف") }
            TextButton(onClick = onDismiss) { Text("انصراف") }
        },
    )
}
