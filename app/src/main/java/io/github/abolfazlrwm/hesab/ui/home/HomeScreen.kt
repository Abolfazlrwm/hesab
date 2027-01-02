package io.github.abolfazlrwm.hesab.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.abolfazlrwm.hesab.data.AccountBalance
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.formatToman
import io.github.abolfazlrwm.hesab.domain.formatTomanShort
import io.github.abolfazlrwm.hesab.ui.ADD_BUTTON_SPACE
import io.github.abolfazlrwm.hesab.ui.AddEntryButton
import io.github.abolfazlrwm.hesab.ui.AppCard
import io.github.abolfazlrwm.hesab.ui.BudgetMeter
import io.github.abolfazlrwm.hesab.ui.EmptyState
import io.github.abolfazlrwm.hesab.ui.HomeState
import io.github.abolfazlrwm.hesab.ui.HomeViewModel
import io.github.abolfazlrwm.hesab.ui.SectionTitle
import io.github.abolfazlrwm.hesab.ui.TransactionRow
import io.github.abolfazlrwm.hesab.ui.TrendIcon
import io.github.abolfazlrwm.hesab.ui.comparisonFa
import io.github.abolfazlrwm.hesab.ui.maskedNumber
import io.github.abolfazlrwm.hesab.ui.rememberReceivesSms
import io.github.abolfazlrwm.hesab.ui.theme.ExpenseRed
import io.github.abolfazlrwm.hesab.ui.theme.IncomeGreen

@Composable
fun HomeRoute(
    repository: TransactionRepository,
    onOpenTransaction: (Long) -> Unit,
    onOpenSettings: (() -> Unit)?,
    onSeeAll: () -> Unit,
    onOpenBudgets: () -> Unit,
    onAddEntry: () -> Unit,
    onOpenFees: (JalaliMonth) -> Unit,
) {
    val viewModel = viewModel { HomeViewModel(repository) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val receivesSms = rememberReceivesSms()
    HomeScreen(state, onOpenTransaction, onOpenSettings, onSeeAll, onOpenBudgets, onAddEntry, smsOff = !receivesSms, onOpenFees = onOpenFees)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeState,
    onOpenTransaction: (Long) -> Unit,
    onOpenSettings: (() -> Unit)?,
    onSeeAll: () -> Unit,
    onOpenBudgets: () -> Unit,
    onAddEntry: () -> Unit,
    smsOff: Boolean = false,
    onOpenFees: ((JalaliMonth) -> Unit)? = null,
) {
    val list = rememberLazyListState()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("حساب", fontWeight = FontWeight.Bold) },
                actions = {
                    if (onOpenSettings != null) {
                        IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, contentDescription = "تنظیمات") }
                    }
                },
            )
        },
        // An empty ledger has a larger button for it.
        floatingActionButton = { if (state.recent.isNotEmpty()) AddEntryButton(list, onAddEntry) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            state = list,
            contentPadding = PaddingValues(bottom = ADD_BUTTON_SPACE),
        ) {
            // The demo has no settings and never waits for real messages.
            if (smsOff && onOpenSettings != null && state.hasMessages) {
                item { SmsOffNotice(onOpenSettings) }
            }
            item { MonthCard(state, onOpenBudgets, onOpenFees) }
            if (state.budgets.isNotEmpty()) {
                item { SectionHeader("بودجهٔ این ماه", "ویرایش", onOpenBudgets) }
                items(state.budgets.take(3), key = { it.category.name }) { budget ->
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        Text(budget.category.fa, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(6.dp))
                        BudgetMeter(budget)
                    }
                }
            }
            if (state.balances.isNotEmpty()) {
                item { SectionTitle("موجودی حساب‌ها") }
                item { BalancesRow(state.balances) }
            }
            item { SectionHeader("آخرین تراکنش‌ها", "همه", onSeeAll.takeIf { state.recent.isNotEmpty() }) }
            if (state.loaded && state.recent.isEmpty()) {
                item { FirstSteps(smsOff, onAddEntry, onOpenSettings) }
            }
            items(state.recent, key = { it.id }) { row -> TransactionRow(row) { onOpenTransaction(row.id) } }
        }
    }
}

@Composable
private fun SectionHeader(title: String, action: String, onAction: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        SectionTitle(title)
        if (onAction != null) TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
private fun FirstSteps(smsOff: Boolean, onAddEntry: () -> Unit, onOpenSettings: (() -> Unit)?) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        EmptyState(
            icon = Icons.Outlined.AccountBalanceWallet,
            title = "هنوز تراکنشی نیست",
            body = if (smsOff) {
                "خرج‌ها را خودتان بنویسید. اگر ثبت خودکار را روشن کنید، «حساب» آن‌ها را از پیامک‌های بانک برمی‌دارد."
            } else {
                "با رسیدن پیامک بانک، تراکنش خودکار ثبت می‌شود. پیامک‌های قبلی و پشتیبان را از تنظیمات وارد کنید."
            },
        )
        Button(onClick = onAddEntry, modifier = Modifier.heightIn(min = 48.dp)) { Text("ثبت اولین خرج") }
        if (onOpenSettings != null) {
            TextButton(onClick = onOpenSettings) { Text(if (smsOff) "روشن کردن ثبت خودکار" else "رفتن به تنظیمات") }
        }
    }
}

@Composable
private fun SmsOffNotice(onOpenSettings: () -> Unit) {
    AppCard {
        Column {
            Text(
                "ثبت خودکار خاموش است",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "پیامک‌های جدید به «حساب» نمی‌رسند و ارقام این صفحه ممکن است قدیمی باشند. از تنظیمات، دسترسی به پیامک را فعال کنید.",
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = onOpenSettings, modifier = Modifier.align(Alignment.End)) { Text("رفتن به تنظیمات") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthCard(state: HomeState, onOpenBudgets: () -> Unit, onOpenFees: ((JalaliMonth) -> Unit)?) {
    val summary = state.summary
    AppCard {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "خرج ${state.month.format()}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = formatToman(summary.expense),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = ExpenseRed,
            )
            state.comparison?.let {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TrendIcon(it, Modifier.size(20.dp))
                    Text(comparisonFa(it), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Stat("واریزی", formatTomanShort(summary.income), IncomeGreen)
                Stat("خالص", formatTomanShort(summary.net), MaterialTheme.colorScheme.onSurface)
                Stat(
                    "کارمزدهای گزارش‌شده",
                    summary.reportedFees?.let(::formatTomanShort) ?: "گزارش نشده",
                    if (summary.reportedFees == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    if (summary.reportedFees != null && onOpenFees != null) {
                        Modifier.clickable(role = Role.Button, onClickLabel = "دیدن ریز کارمزدهای این ماه") {
                            onOpenFees(state.month)
                        }.minimumInteractiveComponentSize()
                    } else Modifier,
                )
            }
            if (state.budgets.isEmpty() && summary.transactionCount > 0) {
                TextButton(onClick = onOpenBudgets, modifier = Modifier.align(Alignment.End)) { Text("تعیین بودجهٔ ماهانه") }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun BalancesRow(balances: List<AccountBalance>) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Without keys the row stays at its start when another account reports and moves to the front.
        items(balances) { account ->
            var exact by rememberSaveable(account.accountKey) { mutableStateOf(false) }
            val fullAmount = formatToman(account.balance)
            val compact = formatTomanShort(account.balance)
            Column(
                Modifier
                    .width(180.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(
                        enabled = fullAmount != compact,
                        onClickLabel = if (exact) "نمایش کوتاه" else "نمایش مبلغ دقیق",
                    ) { exact = !exact }
                    .padding(14.dp),
            ) {
                Text(
                    text = account.bankName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = account.last4?.let(::maskedNumber) ?: " ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (exact) fullAmount else compact,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                if (fullAmount != compact) {
                    Text(
                        text = if (exact) "نمایش کوتاه" else "نمایش مبلغ دقیق",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}
