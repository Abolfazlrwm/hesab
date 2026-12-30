package io.github.abolfazlrwm.hesab.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.abolfazlrwm.hesab.R

/** After DENIED the app can ask again. After BLOCKED only Android's App info screen can allow access. */
enum class SmsAccess { GRANTED, DENIED, BLOCKED }

class SmsAccessRequest(val ask: () -> Unit, val openAppInfo: () -> Unit)

@Composable
fun rememberSmsAccessRequest(onResult: (SmsAccess) -> Unit): SmsAccessRequest {
    val activity = LocalContext.current as Activity
    val currentOnResult by rememberUpdatedState(onResult)
    var openedAppInfo by rememberSaveable { mutableStateOf(false) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { answers ->
        // A second tap while the dialog is open comes back empty. The first request still gets its own answer.
        if (answers.isNotEmpty()) {
            currentOnResult(
                when {
                    answers[Manifest.permission.READ_SMS] == true -> SmsAccess.GRANTED
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.READ_SMS) -> SmsAccess.DENIED
                    else -> SmsAccess.BLOCKED
                },
            )
        }
    }
    // App info doesn't report back, so check again when the user returns from it.
    LifecycleResumeEffect(activity) {
        if (openedAppInfo && activity.allows(Manifest.permission.READ_SMS)) {
            openedAppInfo = false
            currentOnResult(SmsAccess.GRANTED)
        }
        onPauseOrDispose { }
    }
    return SmsAccessRequest(
        ask = { permissions.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)) },
        openAppInfo = {
            openedAppInfo = true
            val appInfo = Uri.fromParts("package", activity.packageName, null)
            activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appInfo))
        },
    )
}

/** Turns false when access is revoked in Android settings or reset because the app wasn't opened for months. */
@Composable
fun rememberReceivesSms(): Boolean {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(context.allows(Manifest.permission.RECEIVE_SMS)) }
    LifecycleResumeEffect(context) {
        allowed = context.allows(Manifest.permission.RECEIVE_SMS)
        onPauseOrDispose { }
    }
    return allowed
}

@Composable
fun smsBlockedHelp(sdk: Int = Build.VERSION.SDK_INT): String {
    val steps = stringResource(R.string.sms_blocked_help)
    // Android 15 restricts SMS access for an APK installed from a browser or a local file.
    if (sdk < Build.VERSION_CODES.VANILLA_ICE_CREAM) return steps
    return steps + "\n\n" + stringResource(R.string.sms_restricted_help)
}

private fun Context.allows(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
