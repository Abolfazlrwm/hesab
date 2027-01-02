package io.github.abolfazlrwm.hesab.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.Counterparty
import io.github.abolfazlrwm.hesab.data.TransactionDetail
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.formatSignedToman
import io.github.abolfazlrwm.hesab.domain.formatToman
import io.github.abolfazlrwm.hesab.domain.hideNumbers
import io.github.abolfazlrwm.hesab.domain.toPersianDigits
import io.github.abolfazlrwm.hesab.ui.AppCard
import io.github.abolfazlrwm.hesab.ui.LocalAmountPrivacy
import io.github.abolfazlrwm.hesab.ui.TransactionRow
import io.github.abolfazlrwm.hesab.ui.TransactionsViewModel
import io.github.abolfazlrwm.hesab.ui.accountFa
import io.github.abolfazlrwm.hesab.ui.channelFa
import io.github.abolfazlrwm.hesab.ui.clockOf
import io.github.abolfazlrwm.hesab.ui.hideable
import io.github.abolfazlrwm.hesab.ui.icon
import io.github.abolfazlrwm.hesab.ui.leftToRight
import io.github.abolfazlrwm.hesab.ui.maskedNumber
import io.github.abolfazlrwm.hesab.ui.theme.ExpenseRed
import io.github.abolfazlrwm.hesab.ui.theme.IncomeGreen

@Composable
fun TransactionDetailRoute(
    repository: TransactionRepository,
    id: Long,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onAddEntry: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
) {
    val viewModel = viewModel { TransactionsViewModel(repository) }
    val detail by remember(id) { viewModel.observe(id) }.collectAsStateWithLifecycle(initialValue = null)
    TransactionDetailScreen(
        detail = detail,
        onBack = onBack,
        onCategory = { tx, category, rememberIt -> viewModel.setCategory(tx, category, rememberIt) },
        onForgetCategory = viewModel::forgetCategory,
        onNote = { note -> viewModel.setNote(id, note) },
        onEdit = onEdit,
        onDelete = { viewModel.deleteManual(id, onBack) },
        onAddEntry = onAddEntry,
        onOpenTransaction = onOpenTransaction,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailScreen(
    detail: TransactionDetail?,
    onBack: () -> Unit,
    onCategory: (TransactionEntity, Category, Boolean) -> Unit,
    onForgetCategory: (TransactionEntity) -> Unit,
    onNote: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddEntry: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("جزئیات تراکنش", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "بازگشت") }
                },
                actions = {
                    if (detail?.row?.isManual == true) {
                        IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = "ویرایش") }
                        IconButton(onClick = { deleting = true }) { Icon(Icons.Outlined.Delete, contentDescription = "حذف") }
                    }
                },
            )
        },
    ) { padding ->
        if (detail == null) return@Scaffold
        val (row, counterparty, matchedWith, paidWithIt, withdrawal) = detail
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
                            !row.isTransaction -> hideable(formatToman(amount))
                            else -> hideable(formatSignedToman(amount, row.isIncome))
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            !row.isTransaction || row.categoryEnum.isOwnTransfer -> MaterialTheme.colorScheme.onSurface
                            row.isIncome -> IncomeGreen
                            else -> ExpenseRed
                        },
                    )
                    if (row.isTransaction) {
                        AssistChip(
                            onClick = { picking = true },
                            label = { Text(row.categoryEnum.fa) },
                            leadingIcon = {
                                Icon(
                                    row.categoryEnum.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(AssistChipDefaults.IconSize),
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    Icons.Outlined.ArrowDropDown,
                                    contentDescription = "تغییر دسته",
                                    modifier = Modifier.size(AssistChipDefaults.IconSize),
                                )
                            },
                        )
                    }
                    if (row.categoryEnum.isOwnTransfer) {
                        Text(ownTransferFa(matchedWith), style = MaterialTheme.typography.bodyMedium)
                    }
                    counterparty?.let { RememberedCategory(row, it, onForget = { onForgetCategory(row) }) }
                    if (row.categoryEnum == Category.CASH) {
                        WithdrawnCash(row.amount ?: 0, recorded = paidWithIt.sumOf { it.amount ?: 0 }, onAddEntry)
                    }
                }
            }
            for (cash in paidWithIt) TransactionRow(cash) { onOpenTransaction(cash.id) }
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!row.isManual) {
                        InfoRow("بانک", row.bankName ?: "—")
                        InfoRow("حساب", row.accountLast4?.let(::maskedNumber) ?: "—")
                    }
                    counterparty?.let { InfoRow("طرف مقابل", accountFa(it.account)) }
                    InfoRow("نوع", row.paymentMethod?.fa ?: if (row.isTransaction) channelFa(row.channel) else "اعلام موجودی")
                    row.fee?.let { InfoRow("کارمزد", hideable(formatToman(it))) }
                    row.balance?.let { InfoRow("مانده پس از تراکنش", hideable(formatToman(it))) }
                    InfoRow("زمان", row.date.format() + if (row.isManual) "" else " · " + clockOf(row.timestamp))
                    withdrawal?.let { InfoRow("از پول", "خودپرداز، ${it.date.format(withYear = false)}") }
                }
            }
            NoteEditor(row.note, onNote)
            if (!row.isManual) {
                AppCard {
                    Column {
                        Text("پیامک اصلی", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (LocalAmountPrivacy.current.isOn) hideNumbers(row.body) else row.body,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(leftToRight(row.sender), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (picking) {
            CategoryPicker(
                row = row,
                counterparty = counterparty,
                onDismiss = { picking = false },
                onPick = { category, rememberForCounterparty ->
                    onCategory(row, category, rememberForCounterparty)
                    picking = false
                },
            )
        }
        if (deleting) {
            AlertDialog(
                onDismissRequest = { deleting = false },
                title = { Text("این تراکنش حذف شود؟") },
                text = { Text("این تراکنش پیامک ندارد و بعد از حذف فقط از پشتیبان برمی‌گردد.") },
                confirmButton = {
                    TextButton(onClick = {
                        deleting = false
                        onDelete()
                    }) { Text("حذف", color = ExpenseRed) }
                },
                dismissButton = { TextButton(onClick = { deleting = false }) { Text("انصراف") } },
            )
        }
    }
}

private fun ownTransferFa(matchedWith: TransactionEntity?): String {
    if (matchedWith == null) return "این جابه‌جایی در جمع خرج و واریز نمی‌آید."
    val account = matchedWith.accountLast4?.let { " (حساب ${maskedNumber(it)})" }.orEmpty()
    val place = (matchedWith.bankName ?: "بانک دیگر") + account
    val move = if (matchedWith.isIncome) "به $place واریز" else "از $place برداشت"
    return "ساعت ${clockOf(matchedWith.timestamp)} همین مبلغ $move شده، پس در جمع خرج و واریز نمی‌آید. " +
        "اگر این دو تراکنش به هم ربطی ندارند، دستهٔ دیگری انتخاب کنید."
}

@Composable
private fun WithdrawnCash(amount: Long, recorded: Long, onAddEntry: () -> Unit) {
    val left = amount - recorded
    Text(
        when {
            recorded == 0L -> "خرج‌هایی را که با این پول کرده‌اید ثبت کنید تا به‌جای «برداشت نقدی» در دستهٔ خودشان بیایند."
            left > 0 -> hideable(
                "خرج ${formatToman(recorded)} از این پول ثبت شده. ${formatToman(left)} بقیه هنوز «برداشت نقدی» حساب می‌شود.",
            )
            else -> "خرج همهٔ این پول ثبت شده و خود برداشت دیگر در جمع خرج‌ها نمی‌آید."
        },
        style = MaterialTheme.typography.bodyMedium,
    )
    if (left > 0) TextButton(onClick = onAddEntry) { Text("ثبت خرج از این پول") }
}

private fun transfersFa(row: TransactionEntity, counterparty: Counterparty): String =
    (if (row.isIncome) "از " else "به ") + accountFa(counterparty.account)

@Composable
private fun RememberedCategory(row: TransactionEntity, counterparty: Counterparty, onForget: () -> Unit) {
    val category = counterparty.remembered ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "انتقال‌های بعدی ${transfersFa(row, counterparty)} خودکار در «${category.fa}» ثبت می‌شوند.",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        TextButton(onClick = onForget) { Text("فراموش کردن") }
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
private fun CategoryPicker(
    row: TransactionEntity,
    counterparty: Counterparty?,
    onDismiss: () -> Unit,
    onPick: (Category, Boolean) -> Unit,
) {
    var applyToAll by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("بستن") } },
        title = { Text("دسته‌بندی") },
        text = {
            Column {
                // Picking a category closes the dialog, so this choice has to come before the list.
                if (counterparty != null) {
                    ApplyToAll(row, counterparty, applyToAll) { applyToAll = it }
                    HorizontalDivider()
                }
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    val categories = if (row.isManual) Category.forManual(row.isIncome) else Category.forDirection(row.isIncome)
                    categories.forEach { category ->
                        CategoryOption(category, category == row.categoryEnum) { onPick(category, applyToAll) }
                        HorizontalDivider()
                    }
                }
            }
        },
    )
}

@Composable
private fun CategoryOption(category: Category, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            category.icon,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(category.fa, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun ApplyToAll(row: TransactionEntity, counterparty: Counterparty, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("اعمال برای همهٔ انتقال‌ها ${transfersFa(row, counterparty)}")
            Text(
                applyToAllEffect(counterparty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun applyToAllEffect(counterparty: Counterparty): String = buildString {
    if (counterparty.otherRows > 0) {
        append(counterparty.otherRows.toString().toPersianDigits())
        append(" تراکنش دیگر هم عوض می‌شود و پیامک‌های بعدی همین دسته را می‌گیرند.")
    } else {
        append("پیامک‌های بعدی هم همین دسته را می‌گیرند.")
    }
    if (counterparty.account.number.count(Char::isDigit) <= 4) {
        append(" بانک فقط ۴ رقم آخر را نوشته، پس شمارهٔ دیگری با همین ۴ رقم هم شامل می‌شود.")
    }
}
