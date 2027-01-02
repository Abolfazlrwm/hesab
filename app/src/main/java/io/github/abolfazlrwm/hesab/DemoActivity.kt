package io.github.abolfazlrwm.hesab

import android.app.Application
import android.database.sqlite.SQLiteException
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.HesabDatabase
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.sms.DemoData
import io.github.abolfazlrwm.hesab.ui.AmountPrivacy
import io.github.abolfazlrwm.hesab.ui.LocalAmountPrivacy
import io.github.abolfazlrwm.hesab.ui.theme.HesabTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { HesabTheme { DemoRoute(onExit = ::finish) } }
    }
}

internal enum class DemoStatus { LOADING, READY, FAILED }

// The activity owns this database across rotation. SmsReceiver always uses the application ledger.
internal class DemoViewModel(application: Application) : AndroidViewModel(application) {
    private val database = HesabDatabase.inMemory(application)
    val repository = TransactionRepository(database, BuildConfig.VERSION_NAME)
    private val _status = MutableStateFlow(DemoStatus.LOADING)
    val status = _status.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _status.value = try {
                val added = repository.ingest(DemoData.messages())
                repository.setBudget(Category.PURCHASE, 30_000_000)
                if (added > 0) DemoStatus.READY else DemoStatus.FAILED
            } catch (_: SQLiteException) {
                DemoStatus.FAILED
            }
        }
    }

    override fun onCleared() = database.close()
}

@Composable
internal fun DemoRoute(onExit: () -> Unit) {
    val demo: DemoViewModel = viewModel()
    val status by demo.status.collectAsStateWithLifecycle()
    var amountsHidden by rememberSaveable { mutableStateOf(false) }
    CompositionLocalProvider(LocalAmountPrivacy provides AmountPrivacy(amountsHidden) { amountsHidden = !amountsHidden }) {
        DemoFrame(onExit) {
            when (status) {
                DemoStatus.LOADING -> CircularProgressIndicator()
                DemoStatus.READY -> LedgerNavigation(demo.repository)
                DemoStatus.FAILED -> Text(
                    "نمونه آماده نشد. از نمونه خارج شوید و دوباره تلاش کنید.",
                    modifier = Modifier.padding(24.dp),
                )
            }
        }
    }
}

@Composable
internal fun DemoFrame(onExit: () -> Unit, content: @Composable () -> Unit) {
    Surface {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "تغییرات نمونه موقتی است.",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onClick = onExit) {
                        Text("خروج از نمونه", color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
        }
    }
}
