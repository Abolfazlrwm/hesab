package io.github.abolfazlrwm.hesab.ui.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.formatToman
import io.github.abolfazlrwm.hesab.ui.AppCard
import io.github.abolfazlrwm.hesab.ui.CategoryState
import io.github.abolfazlrwm.hesab.ui.CategoryViewModel
import io.github.abolfazlrwm.hesab.ui.EmptyState
import io.github.abolfazlrwm.hesab.ui.SectionTitle
import io.github.abolfazlrwm.hesab.ui.TransactionRow
import io.github.abolfazlrwm.hesab.ui.TrendCard
import io.github.abolfazlrwm.hesab.ui.hideable
import io.github.abolfazlrwm.hesab.ui.icon
import io.github.abolfazlrwm.hesab.ui.theme.ExpenseRed
import io.github.abolfazlrwm.hesab.ui.theme.IncomeGreen

@Composable
fun CategoryRoute(
    repository: TransactionRepository,
    category: Category,
    month: JalaliMonth,
    onBack: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
) {
    val viewModel = viewModel { CategoryViewModel(repository, category, month) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    CategoryScreen(state, onBack, viewModel::show, onOpenTransaction)
}

/** One category in one month: how much it was, how that changed, and every entry behind it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(
    state: CategoryState,
    onBack: () -> Unit,
    onPick: (JalaliMonth) -> Unit,
    onOpenTransaction: (Long) -> Unit,
) {
    val isIncome = state.category.isIncome
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.category.fa, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "بازگشت") }
                },
            )
        },
    ) { padding ->
        if (!state.loaded) return@Scaffold
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                AppCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "${if (isIncome) "واریز" else "خرج"} ${state.month.format()}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            hideable(formatToman(state.total)),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isIncome) IncomeGreen else ExpenseRed,
                        )
                        if (state.category == Category.CASH && state.total < state.rows.sumOf { it.amount ?: 0 }) {
                            Text(
                                "خرج‌هایی که از این پول ثبت کرده‌اید، در دستهٔ خودشان حساب شده‌اند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item { TrendCard(state.totals, state.month, state.comparison, onPick, isIncome) }
            if (state.rows.isEmpty()) {
                item { EmptyState(state.category.icon, "تراکنشی نیست", "در ${state.month.format()} چیزی در این دسته ثبت نشده.") }
            } else {
                item { SectionTitle("تراکنش‌ها") }
            }
            items(state.rows, key = { it.id }) { row -> TransactionRow(row) { onOpenTransaction(row.id) } }
        }
    }
}
