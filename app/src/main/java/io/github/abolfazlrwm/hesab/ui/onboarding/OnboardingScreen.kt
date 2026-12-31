package io.github.abolfazlrwm.hesab.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import io.github.abolfazlrwm.hesab.ui.smsBlockedHelp

enum class OnboardingProblem { DENIED, BLOCKED, IMPORT_FAILED }

@Composable
fun OnboardingRoute(onDone: () -> Unit, onOpenDemo: () -> Unit) {
    val viewModel: SettingsViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var lastAnswer by rememberSaveable { mutableStateOf<SmsAccess?>(null) }
    val smsAccess = rememberSmsAccessRequest { answer ->
        lastAnswer = answer
        if (answer == SmsAccess.GRANTED) viewModel.importInbox(onDone)
    }
    var readingPrivacy by rememberSaveable { mutableStateOf(false) }
    if (readingPrivacy) {
        BackHandler { readingPrivacy = false }
        PrivacyScreen(onBack = { readingPrivacy = false })
        return
    }
    OnboardingScreen(
        busy = state.busy,
        problem = when {
            lastAnswer == SmsAccess.DENIED -> OnboardingProblem.DENIED
            lastAnswer == SmsAccess.BLOCKED -> OnboardingProblem.BLOCKED
            // A successful import leaves this screen, so a message that is still here reports a failure.
            state.message != null -> OnboardingProblem.IMPORT_FAILED
            else -> null
        },
        onAsk = smsAccess.ask,
        onOpenAppInfo = smsAccess.openAppInfo,
        onOpenPrivacy = { readingPrivacy = true },
        onDemo = {
            onOpenDemo()
            onDone()
        },
    )
}

@Composable
fun OnboardingScreen(
    busy: Boolean,
    problem: OnboardingProblem?,
    onAsk: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onDemo: () -> Unit,
    blockedHelp: String = smsBlockedHelp(),
) {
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
            // Once something has gone wrong, the next step has to be visible without scrolling on a small phone.
            if (problem != null) {
                ProblemExplanation(problem, blockedHelp)
                OnboardingActions(busy, problem, onAsk, onOpenAppInfo, onDemo)
            }
            SmsExplanation("چرا دسترسی به پیامک لازم است؟", stringResource(R.string.sms_access_scope))
            SmsExplanation("چه چیزی ذخیره می‌شود؟", stringResource(R.string.sms_retention))
            Column {
                Text(
                    stringResource(R.string.sms_local_processing),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onOpenPrivacy, contentPadding = PaddingValues(0.dp)) { Text("متن کامل حریم خصوصی") }
            }
            if (problem == null) OnboardingActions(busy, null, onAsk, onOpenAppInfo, onDemo)
        }
    }
}

@Composable
private fun OnboardingActions(
    busy: Boolean,
    problem: OnboardingProblem?,
    onAsk: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onDemo: () -> Unit,
) {
    val button = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
        OutlinedButton(onClick = onDemo, enabled = !busy, modifier = button) {
            Text("ادامه با دادهٔ نمونه، بدون مجوز")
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
        OnboardingProblem.DENIED -> "می‌توانید دوباره اجازه دهید یا با دادهٔ نمونه ادامه دهید."
        OnboardingProblem.BLOCKED -> blockedHelp
        OnboardingProblem.IMPORT_FAILED -> "چیزی ثبت نشد. می‌توانید دوباره تلاش کنید یا با دادهٔ نمونه ادامه دهید."
    }
    SmsExplanation(
        title,
        body,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        titleColor = MaterialTheme.colorScheme.error,
    )
}

@Composable
private fun SmsExplanation(title: String, body: String, modifier: Modifier = Modifier, titleColor: Color = Color.Unspecified) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            modifier = Modifier.semantics { heading() },
            color = titleColor,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(body, style = MaterialTheme.typography.bodyMedium)
    }
}
