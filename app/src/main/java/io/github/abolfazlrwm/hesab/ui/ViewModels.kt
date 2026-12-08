package io.github.abolfazlrwm.hesab.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.abolfazlrwm.hesab.HesabApp
import io.github.abolfazlrwm.hesab.backup.BackupCrypto
import io.github.abolfazlrwm.hesab.data.AccountBalance
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.MonthSummary
import io.github.abolfazlrwm.hesab.domain.summarize
import io.github.abolfazlrwm.hesab.domain.toPersianDigits
import io.github.abolfazlrwm.hesab.sms.DemoData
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val STOP_TIMEOUT = 5_000L

data class HomeState(
    val month: JalaliMonth,
    val summary: MonthSummary = MonthSummary.EMPTY,
    val balances: List<AccountBalance> = emptyList(),
    val recent: List<TransactionEntity> = emptyList(),
    val loaded: Boolean = false,
)

class HomeViewModel(repository: TransactionRepository) : ViewModel() {
    private val month = JalaliCalendar.currentMonth()

    val state: StateFlow<HomeState> = combine(
        repository.observeMonth(month),
        repository.observeBalances(),
        repository.observeRecent(8),
    ) { monthRows, balances, recent ->
        HomeState(month, summarize(monthRows), balances, recent, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), HomeState(month))
}

enum class DirectionFilter(val fa: String) { ALL("همه"), INCOME("واریز"), EXPENSE("برداشت") }

data class TransactionsState(
    val query: String = "",
    val filter: DirectionFilter = DirectionFilter.ALL,
    val rows: List<TransactionEntity> = emptyList(),
    val loaded: Boolean = false,
)

class TransactionsViewModel(private val repository: TransactionRepository) : ViewModel() {
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(DirectionFilter.ALL)

    val state: StateFlow<TransactionsState> = combine(repository.observeAll(), query, filter) { rows, q, f ->
        TransactionsState(q, f, applyFilter(rows, q, f), loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), TransactionsState())

    fun setQuery(value: String) = query.update { value }

    fun setFilter(value: DirectionFilter) = filter.update { value }

    fun observe(id: Long): Flow<TransactionEntity?> = repository.observe(id)

    fun setCategory(row: TransactionEntity, category: Category, remember: Boolean) {
        viewModelScope.launch { repository.setCategory(row, category, remember) }
    }

    fun setNote(id: Long, note: String) {
        viewModelScope.launch { repository.setNote(id, note) }
    }

    companion object {
        fun applyFilter(rows: List<TransactionEntity>, query: String, filter: DirectionFilter): List<TransactionEntity> {
            val needle = query.trim()
            return rows.filter { row ->
                val directionOk = when (filter) {
                    DirectionFilter.ALL -> true
                    DirectionFilter.INCOME -> row.isTransaction && row.isIncome
                    DirectionFilter.EXPENSE -> row.isTransaction && !row.isIncome
                }
                directionOk && (needle.isEmpty() || matches(row, needle))
            }
        }

        private fun matches(row: TransactionEntity, needle: String): Boolean {
            val digits = needle.filter { it.isDigit() }.map { if (it in '۰'..'۹') '0' + (it - '۰') else it }.joinToString("")
            return row.categoryEnum.fa.contains(needle) ||
                (row.bankName?.contains(needle) == true) ||
                row.note.contains(needle) ||
                row.body.contains(needle) ||
                (digits.isNotEmpty() && (row.amount?.div(10)?.toString()?.contains(digits) == true))
        }
    }
}

data class ReportsState(val month: JalaliMonth, val summary: MonthSummary = MonthSummary.EMPTY, val loaded: Boolean = false)

@OptIn(ExperimentalCoroutinesApi::class)
class ReportsViewModel(repository: TransactionRepository) : ViewModel() {
    private val month = MutableStateFlow(JalaliCalendar.currentMonth())

    val state: StateFlow<ReportsState> = month
        .flatMapLatest { m -> repository.observeMonth(m).map { rows -> ReportsState(m, summarize(rows), loaded = true) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), ReportsState(month.value))

    fun previousMonth() = month.update { it.previous() }

    fun nextMonth() = month.update { if (it == JalaliCalendar.currentMonth()) it else it.next() }
}

data class SettingsState(val busy: Boolean = false, val message: String? = null)

/** Import, demo data, encrypted backup and deletion. Needs the application for content resolver access. */
class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as HesabApp).container
    private val repository = container.repository
    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    fun consumeMessage() = _state.update { it.copy(message = null) }

    private fun launchTask(block: suspend () -> String) {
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
                "خطا: ${error.message ?: error::class.simpleName}"
            }
            _state.update { SettingsState(busy = false, message = message) }
        }
    }

    /** Reads the whole SMS inbox; only verified bank senders are kept. Requires READ_SMS. */
    fun importInbox(onDone: () -> Unit = {}) = launchTask {
        val messages = withContext(Dispatchers.IO) { SmsReader.readInbox(getApplication()) }
        val added = repository.ingest(messages)
        container.settings.lastInboxImport = System.currentTimeMillis()
        withContext(Dispatchers.Main) { onDone() }
        "${messages.size.toString().toPersianDigits()} پیامک بررسی شد؛ ${added.toString().toPersianDigits()} تراکنش جدید ثبت شد."
    }

    fun loadDemo(onDone: () -> Unit = {}) = launchTask {
        val added = repository.ingest(DemoData.messages())
        withContext(Dispatchers.Main) { onDone() }
        "${added.toString().toPersianDigits()} تراکنش نمونه اضافه شد."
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

    fun importBackup(uri: Uri, password: CharArray) = launchTask {
        val bytes = withContext(Dispatchers.IO) {
            getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("فایل باز نشد")
        }
        val added = repository.importBackup(bytes, password)
        password.fill(' ')
        "${added.toString().toPersianDigits()} تراکنش بازگردانی شد."
    }

    fun deleteAll() = launchTask {
        repository.deleteAll()
        "همه‌ی داده‌ها پاک شد."
    }
}

object HesabViewModels {
    private fun CreationExtras.app(): HesabApp = this[APPLICATION_KEY] as HesabApp

    val Factory = viewModelFactory {
        initializer { HomeViewModel(app().container.repository) }
        initializer { TransactionsViewModel(app().container.repository) }
        initializer { ReportsViewModel(app().container.repository) }
        initializer { SettingsViewModel(app()) }
    }
}
