package io.github.abolfazlrwm.hesab.ui.onboarding

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(Modifier.height(24.dp))
            Text("💳", style = MaterialTheme.typography.displayMedium)
            Text("حساب", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text(
                "هزینه‌ها و واریزی‌هایتان را از روی پیامک بانک، خودکار ثبت و دسته‌بندی می‌کند.",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Promise("🔒", "بدون اینترنت", "برنامه اصلاً مجوز اینترنت ندارد؛ هیچ داده‌ای از گوشی خارج نمی‌شود.")
            Promise("🏦", "فقط پیامک بانک", "فقط پیامک‌های فرستنده‌های بانکی تأییدشده خوانده می‌شوند، نه پیام‌های شخصی.")
            Promise("🗓️", "تقویم شمسی", "گزارش ماهانه بر اساس ماه‌های شمسی، با مبالغ به تومان.")
            Promise("💾", "پشتیبان رمزدار", "پشتیبان با رمز خودتان رمزنگاری می‌شود.")
            Spacer(Modifier.height(8.dp))
            if (denied) {
                Text(
                    "بدون دسترسی به پیامک، فقط داده‌ی نمونه قابل نمایش است. هر وقت خواستید از تنظیمات دوباره اجازه دهید.",
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(onClick = onGrant, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                if (busy) {
                    CircularProgressIndicator(Modifier.width(20.dp).height(20.dp), strokeWidth = 2.dp)
                } else {
                    Text("اجازه‌ی خواندن پیامک و شروع")
                }
            }
            OutlinedButton(onClick = onDemo, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("دیدن برنامه با داده‌ی نمونه")
            }
        }
    }
}

@Composable
private fun Promise(emoji: String, title: String, body: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(emoji, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
