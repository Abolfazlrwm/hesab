package io.github.abolfazlrwm.hesab.ui.reports

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.BudgetProgress
import io.github.abolfazlrwm.hesab.domain.CategoryTotal
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.formatToman
import io.github.abolfazlrwm.hesab.domain.formatTomanShort
import io.github.abolfazlrwm.hesab.domain.toPersianDigits
import io.github.abolfazlrwm.hesab.ui.AppCard
import io.github.abolfazlrwm.hesab.ui.BudgetText
import io.github.abolfazlrwm.hesab.ui.EmptyState
import io.github.abolfazlrwm.hesab.ui.MonthSwitcher
import io.github.abolfazlrwm.hesab.ui.ReportsState
import io.github.abolfazlrwm.hesab.ui.ReportsViewModel
import io.github.abolfazlrwm.hesab.ui.SectionTitle
import io.github.abolfazlrwm.hesab.ui.ShareBar
import io.github.abolfazlrwm.hesab.ui.TrendCard
import io.github.abolfazlrwm.hesab.ui.icon
import io.github.abolfazlrwm.hesab.ui.theme.ExpenseRed
import io.github.abolfazlrwm.hesab.ui.theme.IncomeGreen
import kotlinx.coroutines.flow.Flow

@Composable
fun ReportsRoute(
    repository: TransactionRepository,
    onOpenCategory: (Category, JalaliMonth) -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenFees: (JalaliMonth) -> Unit,
) {
    val viewModel = viewModel { ReportsViewModel(repository, createSavedStateHandle()) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    ReportsScreen(
        state = state,
        onPrevious = viewModel::previousMonth,
        onNext = viewModel::nextMonth,
        onPick = viewModel::show,
        observeMonths = repository::observeTransactionMonths,
        onOpenCategory = { onOpenCategory(it, state.month) },
        onOpenBudgets = onOpenBudgets,
        onOpenFees = onOpenFees,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    state: ReportsState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onPick: (JalaliMonth) -> Unit,
    observeMonths: (Int) -> Flow<List<Int>>,
    onOpenCategory: (Category) -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenFees: (JalaliMonth) -> Unit,
) {
    val summary = state.summary
    var choosingMonth by rememberSaveable { mutableStateOf(false) }
    if (choosingMonth) {
        ReportMonthPicker(
            selected = state.month,
            current = state.currentMonth,
            observeMonths = observeMonths,
            onPick = { month ->
                choosingMonth = false
                onPick(month)
            },
            onDismiss = { choosingMonth = false },
        )
    }
    Scaffold(topBar = { TopAppBar(title = { Text("گزارش ماهانه", fontWeight = FontWeight.Bold) }) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                MonthSwitcher(
                    state.month, onPrevious, onNext,
                    hasNext = state.month < state.currentMonth,
                    onChoose = { choosingMonth = true },
                )
            }
            item {
                AppCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Total("واریزی", summary.income, IncomeGreen)
                            Total("هزینه", summary.expense, ExpenseRed)
                            Total("خالص", summary.net, MaterialTheme.colorScheme.onSurface)
                        }
                        val reportedFees = summary.reportedFees
                        if (reportedFees != null) {
                            TextButton(onClick = { onOpenFees(state.month) }) {
                                Text("ریز کارمزدهای گزارش‌شده: ${formatToman(reportedFees)}")
                            }
                        } else if (state.loaded && summary.transactionCount > 0) {
                            Text(
                                "کارمزد جداگانه‌ای گزارش نشده است.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (summary.ownTransferCount > 0) {
                            Text(
                                "${summary.ownTransferCount.toString().toPersianDigits()} تراکنش بین حساب‌های خودتان در این جمع‌ها نیست.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item { TrendCard(state.totals, state.month, state.comparison, onPick) }
            if (state.loaded && summary.transactionCount == 0) {
                item { EmptyState(Icons.Outlined.EventBusy, "این ماه تراکنشی ثبت نشده", "ماه دیگری را انتخاب کنید.") }
            }
            if (summary.expenseByCategory.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SectionTitle("هزینه‌ها بر اساس دسته")
                        TextButton(onClick = onOpenBudgets) { Text("بودجه") }
                    }
                }
                items(summary.expenseByCategory, key = { "out-" + it.category.name }) { line ->
                    val budget = state.budgets.find { it.category == line.category }
                    CategoryLine(line, summary.expense, ExpenseRed, onOpenCategory, budget)
                }
            }
            if (summary.incomeByCategory.isNotEmpty()) {
                item { SectionTitle("واریزی‌ها بر اساس دسته") }
                items(summary.incomeByCategory, key = { "in-" + it.category.name }) {
                    CategoryLine(it, summary.income, IncomeGreen, onOpenCategory)
                }
            }
        }
    }
}

@Composable
private fun Total(label: String, value: Long, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(formatTomanShort(value), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun CategoryLine(
    item: CategoryTotal,
    total: Long,
    color: Color,
    onOpen: (Category) -> Unit,
    budget: BudgetProgress? = null,
) {
    val share = if (total > 0) item.total.toFloat() / total else 0f
    Column(Modifier.clickable { onOpen(item.category) }.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                item.category.icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("${item.category.fa} (${item.count.toString().toPersianDigits()})", Modifier.weight(1f))
            Text(
                "${formatToman(item.total)} · ${Math.round(share * 100).toString().toPersianDigits()}٪",
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(6.dp))
        ShareBar(share, color)
        if (budget != null) {
            Spacer(Modifier.height(4.dp))
            BudgetText(budget)
        }
    }
}
