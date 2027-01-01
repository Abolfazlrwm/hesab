package io.github.abolfazlrwm.hesab.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.abolfazlrwm.hesab.BuildConfig
import io.github.abolfazlrwm.hesab.R
import io.github.abolfazlrwm.hesab.data.ParserPreview
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.toPersianDigits
import io.github.abolfazlrwm.hesab.ui.AppCard
import io.github.abolfazlrwm.hesab.ui.AppSwitch
import io.github.abolfazlrwm.hesab.ui.SectionTitle
import io.github.abolfazlrwm.hesab.ui.SettingsViewModel
import io.github.abolfazlrwm.hesab.ui.SmsAccess
import io.github.abolfazlrwm.hesab.ui.lock.rememberOwnerCheck
import io.github.abolfazlrwm.hesab.ui.lock.rememberPhoneIsSecure
import io.github.abolfazlrwm.hesab.ui.rememberSmsAccessRequest
import io.github.abolfazlrwm.hesab.ui.smsBlockedHelp
import io.github.abolfazlrwm.hesab.ui.theme.ExpenseRed
import io.github.abolfazlrwm.hesab.widget.SpendingWidget
import kotlinx.coroutines.launch

private enum class PasswordPurpose { EXPORT, IMPORT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsRoute(onBack: () -> Unit, onOpenDemo: () -> Unit, onOpenPrivacy: () -> Unit) {
    val viewModel: SettingsViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lockEnabled by viewModel.isLockEnabled.collectAsStateWithLifecycle()
    val changeLock = rememberOwnerCheck(if (lockEnabled) "خاموش کردن قفل" else "روشن کردن قفل") {
        viewModel.setLockEnabled(!lockEnabled)
    }
    val context = LocalContext.current
    val canAddWidget = remember { SpendingWidget.canBeAdded(context) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var passwordFor by remember { mutableStateOf<PasswordPurpose?>(null) }
    var pendingPassword by remember { mutableStateOf<CharArray?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var smsBlocked by remember { mutableStateOf(false) }

    val smsAccess = rememberSmsAccessRequest { answer ->
        when (answer) {
            SmsAccess.GRANTED -> viewModel.importInbox()
            SmsAccess.DENIED -> scope.launch { snackbar.showSnackbar("اجازهٔ پیامک داده نشد؛ چیزی وارد نشد.") }
            SmsAccess.BLOCKED -> smsBlocked = true
        }
    }
    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val password = pendingPassword
        if (uri != null && password != null) viewModel.exportBackup(uri, password)
        pendingPassword = null
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val password = pendingPassword
        if (uri != null && password != null) viewModel.importBackup(uri, password)
        pendingPassword = null
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("تنظیمات", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "بازگشت") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            SectionTitle("داده‌ها")
            SettingRow(
                Icons.Outlined.Sms,
                "ثبت تراکنش‌ها از روی پیامک",
                "همهٔ پیامک‌های صندوق ورودی بررسی می‌شوند",
                onClick = smsAccess.ask,
            )
            ParserPreviewSetting(enabled = !state.busy, load = viewModel::previewParserChanges)
            SettingRow(Icons.Outlined.Backup, "تهیه‌ی پشتیبان رمزدار", "AES-256، فقط با رمز شما باز می‌شود") {
                passwordFor = PasswordPurpose.EXPORT
            }
            SettingRow(Icons.Outlined.Restore, "بازگردانی پشتیبان", "تراکنش‌های موجود حفظ می‌شوند") {
                passwordFor = PasswordPurpose.IMPORT
            }
            SettingRow(
                Icons.Outlined.Science,
                "دیدن داده‌های نمونه",
                "جدا از تراکنش‌های شما، فقط تا زمان خروج از نمونه",
                enabled = !state.busy,
                onClick = onOpenDemo,
            )
            SettingRow(Icons.Outlined.DeleteForever, "حذف همه‌ی داده‌ها", "غیرقابل بازگشت", danger = true) {
                confirmDelete = true
            }
            SectionTitle("امنیت")
            LockRow(lockEnabled, phoneIsSecure = rememberPhoneIsSecure(), onChange = changeLock)
            if (canAddWidget) {
                SectionTitle("صفحهٔ اصلی گوشی")
                SettingRow(Icons.Outlined.Widgets, "ویجت خرج این ماه", "افزودن به صفحهٔ اصلی") {
                    SpendingWidget.add(context)
                    // Android doesn't tell whether the home screen reacted, so say how to do it by hand.
                    scope.launch {
                        snackbar.showSnackbar("اگر گوشی چیزی نپرسید، روی صفحهٔ اصلی انگشت را نگه دارید و از ویجت‌ها «حساب» را بردارید.")
                    }
                }
            }
            SectionTitle("درباره")
            SettingRow(
                Icons.Outlined.PrivacyTip,
                "حریم خصوصی",
                "پیامک‌ها روی گوشی بررسی می‌شوند و برنامه مجوز اینترنت ندارد",
                onClick = onOpenPrivacy,
            )
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("حساب · نسخه‌ی ${BuildConfig.VERSION_NAME.toPersianDigits()}")
                    Text(
                        "متن‌باز با مجوز MIT",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "تحلیل پیامک با bank-sms-ir",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    passwordFor?.let { purpose ->
        PasswordDialog(
            title = if (purpose == PasswordPurpose.EXPORT) "رمز پشتیبان" else "رمز فایل پشتیبان",
            requireConfirmation = purpose == PasswordPurpose.EXPORT,
            onDismiss = { passwordFor = null },
            onConfirm = { password ->
                pendingPassword = password
                passwordFor = null
                if (purpose == PasswordPurpose.EXPORT) {
                    val today = JalaliCalendar.today()
                    createBackup.launch("hesab-${today.year}-${"%02d".format(today.month)}-${"%02d".format(today.day)}.hesab")
                } else {
                    openBackup.launch(arrayOf("*/*"))
                }
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف همه‌ی داده‌ها؟") },
            text = { Text("همه‌ی تراکنش‌ها، دسته‌بندی‌ها و بودجه‌های ذخیره‌شده پاک می‌شوند. پیامک‌های گوشی دست نمی‌خورند.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteAll()
                }) { Text("حذف", color = ExpenseRed) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("انصراف") } },
        )
    }

    if (smsBlocked) {
        AlertDialog(
            onDismissRequest = { smsBlocked = false },
            title = { Text(stringResource(R.string.sms_blocked_title)) },
            text = { Text(smsBlockedHelp()) },
            confirmButton = {
                TextButton(onClick = {
                    smsBlocked = false
                    smsAccess.openAppInfo()
                }) { Text("باز کردن اطلاعات برنامه") }
            },
            dismissButton = { TextButton(onClick = { smsBlocked = false }) { Text("انصراف") } },
        )
    }
}

@Composable
internal fun ParserPreviewSetting(enabled: Boolean, load: suspend () -> ParserPreview) {
    var open by remember { mutableStateOf(false) }
    SettingRow(
        Icons.Outlined.History,
        "مقایسهٔ پیامک‌های ذخیره‌شده",
        "روی همین گوشی، بدون خواندن صندوق ورودی یا تغییر تراکنش‌ها",
        enabled = enabled,
    ) { open = true }
    if (open) ParserPreviewDialog(load, onDismiss = { open = false })
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    danger: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title, color = if (danger) ExpenseRed else MaterialTheme.colorScheme.onSurface) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, contentDescription = null, tint = if (danger) ExpenseRed else MaterialTheme.colorScheme.primary) },
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick),
    )
}

@Composable
private fun LockRow(enabled: Boolean, phoneIsSecure: Boolean, onChange: () -> Unit) {
    val on = enabled && phoneIsSecure
    ListItem(
        headlineContent = { Text("قفل برنامه") },
        supportingContent = {
            Text(
                when {
                    !phoneIsSecure -> "اول در تنظیمات گوشی رمز، الگو یا پین بگذارید"
                    on -> "یک دقیقه بعد از بیرون رفتن دوباره قفل می‌شود. اسکرین‌شات هم بسته است."
                    else -> "با اثر انگشت، چهره یا رمز گوشی باز می‌شود"
                },
            )
        },
        leadingContent = { Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingContent = { AppSwitch(on, enabled = phoneIsSecure) },
        modifier = Modifier.toggleable(on, enabled = phoneIsSecure, role = Role.Switch) { onChange() },
    )
}

@Composable
private fun PasswordDialog(
    title: String,
    requireConfirmation: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (CharArray) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val valid = password.length >= 8 && (!requireConfirmation || password == repeat)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("رمز (حداقل ۸ نویسه)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
                if (requireConfirmation) {
                    OutlinedTextField(
                        value = repeat,
                        onValueChange = { repeat = it },
                        label = { Text("تکرار رمز") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    Text(
                        "این رمز جایی ذخیره نمی‌شود؛ اگر فراموشش کنید پشتیبان قابل بازگردانی نیست.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onConfirm(password.toCharArray()) }) { Text("ادامه") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    )
}
