package io.github.abolfazlrwm.hesab.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.abolfazlrwm.hesab.R
import io.github.abolfazlrwm.hesab.ui.SettingsViewModel
import io.github.abolfazlrwm.hesab.ui.SmsAccess
import io.github.abolfazlrwm.hesab.ui.privacy.PrivacyScreen
import io.github.abolfazlrwm.hesab.ui.rememberSmsAccessRequest
import io.github.abolfazlrwm.hesab.ui.settings.rememberBackupRestore
import io.github.abolfazlrwm.hesab.ui.smsBlockedHelp

enum class OnboardingProblem { DENIED, BLOCKED, IMPORT_FAILED }

@Composable
fun OnboardingRoute(onDone: () -> Unit, onOpenDemo: () -> Unit) {
    val viewModel: SettingsViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var settingUpSms by rememberSaveable { mutableStateOf(false) }
    var readingPrivacy by rememberSaveable { mutableStateOf(false) }
    val restoreBackup = rememberBackupRestore { file, password -> viewModel.importBackup(file, password, onDone) }
    fun showSmsSetup(show: Boolean) {
        settingUpSms = show
        // Each of the two screens takes a message for the result of its own task.
        viewModel.consumeMessage()
    }
    BackHandler(enabled = settingUpSms || readingPrivacy) {
        if (readingPrivacy) readingPrivacy = false else showSmsSetup(false)
    }
    when {
        readingPrivacy -> PrivacyScreen(onBack = { readingPrivacy = false })
        settingUpSms -> SmsSetupRoute(
            viewModel = viewModel,
            onBack = { showSmsSetup(false) },
            onDone = onDone,
            onOpenPrivacy = { readingPrivacy = true },
        )
        else -> WelcomeScreen(
            busy = state.busy,
            message = state.message,
            onMessageShown = viewModel::consumeMessage,
            onSms = { showSmsSetup(true) },
            onWithoutSms = onDone,
            onRestore = restoreBackup,
            onDemo = {
                onOpenDemo()
                onDone()
            },
            onOpenPrivacy = { readingPrivacy = true },
        )
    }
}

@Composable
private fun SmsSetupRoute(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onDone: () -> Unit,
    onOpenPrivacy: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var lastAnswer by rememberSaveable { mutableStateOf<SmsAccess?>(null) }
    val smsAccess = rememberSmsAccessRequest { answer ->
        lastAnswer = answer
        if (answer == SmsAccess.GRANTED) viewModel.importInbox(onDone)
    }
    SmsSetupScreen(
        busy = state.busy,
        problem = when {
            lastAnswer == SmsAccess.DENIED -> OnboardingProblem.DENIED
            lastAnswer == SmsAccess.BLOCKED -> OnboardingProblem.BLOCKED
            // A successful import leaves this screen, so a message that is still here reports a failure.
            state.message != null -> OnboardingProblem.IMPORT_FAILED
            else -> null
        },
        onBack = onBack,
        onAsk = smsAccess.ask,
        onOpenAppInfo = smsAccess.openAppInfo,
        onOpenPrivacy = onOpenPrivacy,
        onWithoutSms = onDone,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsSetupScreen(
    busy: Boolean,
    problem: OnboardingProblem?,
    onBack: () -> Unit,
    onAsk: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onWithoutSms: () -> Unit,
    blockedHelp: String = smsBlockedHelp(),
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ثبت خودکار از پیامک", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "بازگشت") }
                },
            )
        },
        // Below the text, so that the next step is always visible, even on a small phone.
        bottomBar = { SmsSetupActions(busy, problem, onAsk, onOpenAppInfo, onWithoutSms) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            if (problem != null) ProblemExplanation(problem, blockedHelp)
            Explanation(Icons.Outlined.Sms, "چرا دسترسی به پیامک لازم است؟", stringResource(R.string.sms_access_scope))
            Explanation(Icons.Outlined.Inventory2, "چه چیزی ذخیره می‌شود؟", stringResource(R.string.sms_retention))
            Explanation(Icons.Outlined.CloudOff, "پیامک‌ها جایی فرستاده می‌شوند؟", stringResource(R.string.sms_local_processing))
            TextButton(onClick = onOpenPrivacy, contentPadding = PaddingValues(0.dp)) { Text("متن کامل حریم خصوصی") }
        }
    }
}

@Composable
private fun SmsSetupActions(
    busy: Boolean,
    problem: OnboardingProblem?,
    onAsk: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onWithoutSms: () -> Unit,
) {
    val button = Modifier.fillMaxWidth().heightIn(min = 52.dp)
    Column(
        Modifier.navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = if (problem == OnboardingProblem.BLOCKED) onOpenAppInfo else onAsk,
            enabled = !busy,
            modifier = button,
        ) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Text(
                    when (problem) {
                        OnboardingProblem.DENIED -> "درخواست دوبارهٔ دسترسی"
                        OnboardingProblem.BLOCKED -> "باز کردن اطلاعات برنامه"
                        OnboardingProblem.IMPORT_FAILED -> "تلاش دوباره"
                        null -> "درخواست دسترسی به پیامک‌ها"
                    },
                )
            }
        }
        OutlinedButton(onClick = onWithoutSms, enabled = !busy, modifier = button) {
            Text("ادامه بدون پیامک")
        }
    }
}

@Composable
private fun ProblemExplanation(problem: OnboardingProblem, blockedHelp: String) {
    val title = when (problem) {
        OnboardingProblem.DENIED -> "اجازهٔ پیامک داده نشد"
        OnboardingProblem.BLOCKED -> stringResource(R.string.sms_blocked_title)
        OnboardingProblem.IMPORT_FAILED -> "خواندن پیامک‌ها انجام نشد"
    }
    val body = when (problem) {
        OnboardingProblem.DENIED -> "می‌توانید دوباره اجازه دهید یا خرج‌ها را خودتان ثبت کنید."
        OnboardingProblem.BLOCKED -> blockedHelp
        OnboardingProblem.IMPORT_FAILED -> "چیزی ثبت نشد. می‌توانید دوباره تلاش کنید یا خرج‌ها را خودتان ثبت کنید."
    }
    Explanation(
        Icons.Outlined.ErrorOutline,
        title,
        body,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error,
    )
}

@Composable
private fun Explanation(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(icon, contentDescription = null, tint = color)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                title,
                modifier = Modifier.semantics { heading() },
                color = color,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(body, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
