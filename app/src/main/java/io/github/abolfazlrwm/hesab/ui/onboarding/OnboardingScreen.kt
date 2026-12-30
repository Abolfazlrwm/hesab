package io.github.abolfazlrwm.hesab.ui.onboarding

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.abolfazlrwm.hesab.R
import io.github.abolfazlrwm.hesab.ui.HesabViewModels
import io.github.abolfazlrwm.hesab.ui.SettingsViewModel

@Composable
fun OnboardingRoute(onDone: () -> Unit) {
    val viewModel: SettingsViewModel = viewModel(factory = HesabViewModels.Factory)
    val state by viewModel.state.collectAsStateWithLifecycle()
    var denied by remember { mutableStateOf(false) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted[Manifest.permission.READ_SMS] == true) {
            viewModel.importInbox(onDone)
        } else {
            denied = true
        }
    }
    OnboardingScreen(
        busy = state.busy,
        denied = denied,
        onGrant = { permissions.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)) },
        onDemo = { viewModel.loadDemo(onDone) },
    )
}

@Composable
fun OnboardingScreen(busy: Boolean, denied: Boolean, onGrant: () -> Unit, onDemo: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Text(
                stringResource(R.string.app_name),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
            )
            SmsExplanation("چرا دسترسی به پیامک لازم است؟", stringResource(R.string.sms_access_scope))
            SmsExplanation("چه چیزی ذخیره می‌شود؟", stringResource(R.string.sms_retention))
            Text(
                stringResource(R.string.sms_local_processing),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (denied) {
                Text(
                    "اجازهٔ خواندن پیامک داده نشد. می‌توانید با دادهٔ نمونه ادامه دهید.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val button = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                Button(onClick = onGrant, enabled = !busy, modifier = button) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text(if (denied) "درخواست دوبارهٔ دسترسی" else "درخواست دسترسی به پیامک‌ها")
                    }
                }
                OutlinedButton(onClick = onDemo, enabled = !busy, modifier = button) {
                    Text("ادامه با دادهٔ نمونه، بدون مجوز")
                }
            }
        }
    }
}

@Composable
private fun SmsExplanation(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(body, style = MaterialTheme.typography.bodyMedium)
    }
}
