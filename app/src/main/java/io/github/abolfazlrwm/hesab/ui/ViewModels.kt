package io.github.abolfazlrwm.hesab.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.abolfazlrwm.hesab.HesabApp
import io.github.abolfazlrwm.hesab.backup.BackupCrypto
import io.github.abolfazlrwm.hesab.data.AccountBalance
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.ManualEntry
import io.github.abolfazlrwm.hesab.data.ParserPreview
import io.github.abolfazlrwm.hesab.data.PaymentMethod
import io.github.abolfazlrwm.hesab.data.TransactionDetail
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.BudgetProgress
import io.github.abolfazlrwm.hesab.domain.Comparison
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.LedgerQuery
import io.github.abolfazlrwm.hesab.domain.MonthSummary
import io.github.abolfazlrwm.hesab.domain.MonthTotal
import io.github.abolfazlrwm.hesab.domain.Withdrawal
import io.github.abolfazlrwm.hesab.domain.budgetProgress
import io.github.abolfazlrwm.hesab.domain.chartMonths
import io.github.abolfazlrwm.hesab.domain.compare
import io.github.abolfazlrwm.hesab.domain.toPersianDigits
import io.github.abolfazlrwm.hesab.sms.SmsReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant

private const val STOP_TIMEOUT = 5_000L

data class HomeState(
    val month: JalaliMonth,
    val summary: MonthSummary = MonthSummary.EMPTY,
    val balances: List<AccountBalance> = emptyList(),
    val recent: List<TransactionEntity> = emptyList(),
    val budgets: List<BudgetProgress> = emptyList(),
    val hasMessages: Boolean = false,
    val comparison: Comparison? = null,
    val loaded: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(repository: TransactionRepository, clock: () -> Instant = Instant::now) : ViewModel() {
    val state: StateFlow<HomeState> = JalaliCalendar.observeToday(clock)
        .flatMapLatest { today ->
            val month = today.toMonth()
            combine(
                repository.observeSummary(month),
                repository.observeBalances(),
                repository.observeRecent(8),
                repository.observeBudgets(),
                repository.observeHasMessages(),
            ) { summary, balances, recent, budgets, hasMessages ->
                HomeState(month, summary, balances, recent, budgetProgress(summary, budgets), hasMessages, loaded = true)
            }.combine(repository.observeTotals(listOf(month.previous(), month))) { state, totals ->
                state.copy(comparison = compare(totals, month, today))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), HomeState(JalaliCalendar.currentMonth(clock())))
}

enum class DirectionFilter(val fa: String) { ALL("همه"), INCOME("واریز"), EXPENSE("برداشت") }

data class TransactionsState(
    val query: String = "",
    val filter: DirectionFilter = DirectionFilter.ALL,
    val rows: List<TransactionEntity> = emptyList(),
    val loaded: Boolean = false,
)

/** What the ledger offers to the form for an entry. */
data class EntrySuggestions(
    val usual: List<TransactionEntity>,
    val withdrawals: List<Withdrawal>,
    val method: PaymentMethod,
)

class TransactionsViewModel(private val repository: TransactionRepository) : ViewModel() {
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(DirectionFilter.ALL)

    val state: StateFlow<TransactionsState> = combine(repository.observeAll(), query, filter) { rows, q, f ->
        TransactionsState(q, f, applyFilter(rows, q, f), loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), TransactionsState())

    fun setQuery(value: String) = query.update { value }

    fun setFilter(value: DirectionFilter) = filter.update { value }

    fun observe(id: Long): Flow<TransactionDetail?> = repository.observeDetail(id)

    fun setCategory(row: TransactionEntity, category: Category, remember: Boolean) {
        viewModelScope.launch { repository.setCategory(row, category, remember) }
    }

    fun forgetCategory(row: TransactionEntity) {
        viewModelScope.launch { repository.forgetCategory(row) }
    }

    fun setNote(id: Long, note: String) {
        viewModelScope.launch { repository.setNote(id, note) }
    }

    fun observeSuggestions(edited: TransactionEntity?): Flow<EntrySuggestions> = combine(
        repository.observeUsualEntries(),
        repository.observeWithdrawals(edited),
        repository.observeUsualMethod(),
        ::EntrySuggestions,
    )

    // Leaving the screen cancels this scope, so the callers wait until the ledger has changed.
    fun saveManual(entry: ManualEntry, old: TransactionEntity?, onSaved: () -> Unit) {
        viewModelScope.launch {
            repository.saveManual(entry, old)
            onSaved()
        }
    }

    fun deleteManual(id: Long, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteManual(id)
            onDeleted()
        }
    }

    companion object {
        fun applyFilter(rows: List<TransactionEntity>, query: String, filter: DirectionFilter): List<TransactionEntity> {
            val search = LedgerQuery(query)
            return rows.filter { row ->
                val directionOk = when (filter) {
                    DirectionFilter.ALL -> true
                    DirectionFilter.INCOME -> row.isTransaction && row.isIncome
                    DirectionFilter.EXPENSE -> row.isTransaction && !row.isIncome
                }
                directionOk && search.matches(row)
            }
        }
    }
}

data class ReportsState(
    val month: JalaliMonth,
    val summary: MonthSummary = MonthSummary.EMPTY,
    val budgets: List<BudgetProgress> = emptyList(),
    val totals: List<MonthTotal> = emptyList(),
    val comparison: Comparison? = null,
    val loaded: Boolean = false,
    val currentMonth: JalaliMonth = month,
)

private const val REPORT_MONTH = "reportMonth"

@OptIn(ExperimentalCoroutinesApi::class)
class ReportsViewModel(
    repository: TransactionRepository,
    private val savedState: SavedStateHandle,
    private val clock: () -> Instant = Instant::now,
) : ViewModel() {
    // A null selection follows Tehran time; only a historical choice has a stored month number.
    private val picked = savedState.getStateFlow<Int?>(REPORT_MONTH, null)

    private fun displayedMonth(number: Int?, current: JalaliMonth) = number?.let { JalaliMonth.ofNumber(it) } ?: current

    val state: StateFlow<ReportsState> =
        combine(picked, JalaliCalendar.observeToday(clock)) { number, today -> displayedMonth(number, today.toMonth()) to today }
            .flatMapLatest { (month, today) ->
                combine(
                    repository.observeSummary(month),
                    repository.observeBudgets(),
                    repository.observeTotals(chartMonths(month, current = today.toMonth())),
                ) { summary, budgets, totals ->
                    val comparison = compare(totals, month, today)
                    ReportsState(month, summary, budgetProgress(summary, budgets), totals, comparison, loaded = true, currentMonth = today.toMonth())
                }
            }
            .stateIn(
                viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT),
                currentMonth().let { ReportsState(displayedMonth(picked.value, it), currentMonth = it) },
            )

    fun show(month: JalaliMonth) {
        savedState[REPORT_MONTH] = month.number.takeUnless { month == currentMonth() }
    }

    fun previousMonth() = show(displayedMonth(picked.value, currentMonth()).previous())

    fun nextMonth() {
        picked.value?.let { show(JalaliMonth.ofNumber(it).next()) }
    }

    private fun currentMonth() = JalaliCalendar.currentMonth(clock())
}

data class CategoryState(
    val category: Category,
    val month: JalaliMonth,
    val rows: List<TransactionEntity> = emptyList(),
    val totals: List<MonthTotal> = emptyList(),
    val comparison: Comparison? = null,
    val loaded: Boolean = false,
) {
    val total: Long get() = totals.find { it.month == month }?.total ?: 0
}

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryViewModel(repository: TransactionRepository, category: Category, month: JalaliMonth) : ViewModel() {
    private val shown = MutableStateFlow(month)

    val state: StateFlow<CategoryState> = combine(shown, JalaliCalendar.observeToday(), ::Pair)
        .flatMapLatest { (month, today) ->
            val months = chartMonths(month, current = today.toMonth())
            combine(repository.observeMonth(month), repository.observeTotals(months, category)) { rows, totals ->
                val ofCategory = rows.filter { it.isTransaction && it.categoryEnum == category }
                CategoryState(category, month, ofCategory, totals, compare(totals, month, today), loaded = true)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), CategoryState(category, month))

    fun show(month: JalaliMonth) = shown.update { month }
}

data class BudgetRow(val category: Category, val spent: Long, val limit: Long?)

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetsViewModel(private val repository: TransactionRepository) : ViewModel() {
    /** Every spending category with what has been spent this month. */
    val rows: StateFlow<List<BudgetRow>> = JalaliCalendar.observeCurrentMonth()
        .flatMapLatest { month ->
            combine(repository.observeSummary(month), repository.observeBudgets()) { summary, budgets ->
                val spent = summary.expenseByCategory.associate { it.category to it.total }
                val limits = budgets.associate { it.category to it.amount }
                Category.forDirection(income = false).filterNot { it.isOwnTransfer }
                    .map { BudgetRow(it, spent[it] ?: 0, limits[it.name]) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    fun setBudget(category: Category, amount: Long?) {
        viewModelScope.launch { repository.setBudget(category, amount) }
    }
}

data class SettingsState(val busy: Boolean = false, val message: String? = null)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as HesabApp).container
    private val repository = container.repository
    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()
    val isLockEnabled: StateFlow<Boolean> = container.settings.isLockEnabled

    suspend fun previewParserChanges(): ParserPreview = repository.previewParserChanges()

    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun setLockEnabled(enabled: Boolean) = container.lock.setEnabled(enabled)

    private fun launchTask(failure: String? = null, block: suspend () -> String) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val message = try {
                block()
            } catch (error: BackupCrypto.WrongPasswordException) {
                "رمز اشتباه است یا فایل آسیب دیده."
            } catch (error: BackupCrypto.NotABackupException) {
                "این فایل پشتیبان «حساب» نیست."
            } catch (error: Exception) {
                failure ?: "خطا: ${error.message ?: error::class.simpleName}"
            }
            _state.update { SettingsState(busy = false, message = message) }
        }
    }

    /** Reads the whole SMS inbox; only verified bank senders are kept. Requires READ_SMS. */
    fun importInbox(onDone: () -> Unit = {}) = launchTask("خواندن پیامک‌ها انجام نشد و چیزی ثبت نشد. دوباره تلاش کنید.") {
        val messages = withContext(Dispatchers.IO) { SmsReader.readInbox(getApplication()) }
        val added = repository.ingest(messages)
        withContext(Dispatchers.Main) { onDone() }
        "${messages.size.toString().toPersianDigits()} پیامک بررسی شد؛ ${added.toString().toPersianDigits()} تراکنش جدید ثبت شد."
    }

    fun exportBackup(uri: Uri, password: CharArray) = launchTask {
        val bytes = repository.exportBackup(password)
        withContext(Dispatchers.IO) {
            getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("فایل باز نشد")
        }
        password.fill(' ')
        "پشتیبان رمزدار ذخیره شد."
    }

    fun importBackup(uri: Uri, password: CharArray, onDone: () -> Unit = {}) = launchTask {
        val bytes = withContext(Dispatchers.IO) {
            getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("فایل باز نشد")
        }
        val restored = repository.importBackup(bytes, password)
        password.fill(' ')
        withContext(Dispatchers.Main) { onDone() }
        "${restored.toString().toPersianDigits()} تراکنش بازگردانی شد."
    }

    fun deleteAll() = launchTask {
        repository.deleteAll()
        "همه‌ی داده‌ها پاک شد."
    }
}
